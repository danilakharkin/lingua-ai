package com.lingua.ai.ml

import android.util.JsonReader
import android.util.JsonToken
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import kotlin.math.min

/**
 * Офлайн-токенизатор SentencePiece (Unigram / BPE vocab + HuggingFace tokenizer.json).
 */
class SentencePieceTokenizer {

    companion object {
        private const val SPIECE_UNDERLINE = "\u2581"
        const val PAD_TOKEN = "<pad>"
        const val UNK_TOKEN = "<unk>"
        const val BOS_TOKEN = "<s>"
        const val EOS_TOKEN = "</s>"
    }

    private val tokenToId = HashMap<String, Int>(65536, 0.85f)
    private val idToToken = ArrayList<String>(65536)
    private var tokenScores = FloatArray(65536) { -100.0f }
    private var maxTokenLen: Int = 1

    var padId: Int = 1
        private set
    var unkId: Int = 3
        private set
    var bosId: Int = 0
        private set
    var eosId: Int = 2
        private set

    val isLoaded: Boolean
        get() = idToToken.isNotEmpty()

    @Synchronized
    fun loadFromFile(vocabFile: File) {
        require(vocabFile.exists() && vocabFile.isFile) {
            "SentencePiece vocab file not found: ${vocabFile.absolutePath}"
        }
        clear()
        if (vocabFile.name.endsWith(".json", ignoreCase = true)) {
            loadFromTokenizerJson(vocabFile)
        } else {
            loadFromVocabText(vocabFile)
        }
        padId = tokenToId[PAD_TOKEN] ?: 1
        unkId = tokenToId[UNK_TOKEN] ?: 3
        bosId = tokenToId[BOS_TOKEN] ?: 0
        eosId = tokenToId[EOS_TOKEN] ?: 2
    }

    private fun loadFromVocabText(vocabFile: File) {
        vocabFile.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { rawLine ->
                if (rawLine.isEmpty()) return@forEach
                val tabIdx = rawLine.lastIndexOf('\t')
                val token = if (tabIdx > 0) rawLine.substring(0, tabIdx) else rawLine
                val score = if (tabIdx > 0) {
                    rawLine.substring(tabIdx + 1).trim().toFloatOrNull() ?: -10.0f
                } else {
                    -idToToken.size.toFloat() * 0.001f
                }
                addToken(token, score)
            }
        }
    }

    private fun loadFromTokenizerJson(jsonFile: File) {
        JsonReader(InputStreamReader(FileInputStream(jsonFile), Charsets.UTF_8).buffered(32768)).use { reader ->
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "added_tokens" -> {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            var id = -1
                            var content = ""
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "id" -> id = reader.nextInt()
                                    "content" -> content = reader.nextString()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (content.isNotEmpty() && id >= 0) {
                                setTokenAtId(id, content, -1.0f)
                            }
                        }
                        reader.endArray()
                    }
                    "model" -> {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "vocab" -> {
                                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                        var idx = 0
                                        reader.beginArray()
                                        while (reader.hasNext()) {
                                            reader.beginArray()
                                            val token = reader.nextString()
                                            val score = if (reader.hasNext()) reader.nextDouble().toFloat() else -10.0f
                                            while (reader.hasNext()) reader.skipValue()
                                            reader.endArray()
                                            setTokenAtId(idx, token, score)
                                            idx++
                                        }
                                        reader.endArray()
                                    } else if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            val token = reader.nextName()
                                            val id = reader.nextInt()
                                            setTokenAtId(id, token, -id * 0.001f)
                                        }
                                        reader.endObject()
                                    } else {
                                        reader.skipValue()
                                    }
                                }
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
        }
    }

    private fun ensureScoreCapacity(minCapacity: Int) {
        if (minCapacity > tokenScores.size) {
            val newSize = maxOf(minCapacity, tokenScores.size * 2)
            val oldSize = tokenScores.size
            tokenScores = tokenScores.copyOf(newSize)
            for (i in oldSize until newSize) tokenScores[i] = -100.0f
        }
    }

    private fun addToken(token: String, score: Float) {
        if (!tokenToId.containsKey(token)) {
            val id = idToToken.size
            tokenToId[token] = id
            idToToken.add(token)
            ensureScoreCapacity(id + 1)
            tokenScores[id] = score
            if (token.length > maxTokenLen) {
                maxTokenLen = token.length
            }
        }
    }

    private fun setTokenAtId(id: Int, token: String, score: Float) {
        while (idToToken.size <= id) {
            idToToken.add("")
        }
        ensureScoreCapacity(id + 1)
        idToToken[id] = token
        tokenScores[id] = score
        tokenToId[token] = id
        if (token.length > maxTokenLen) {
            maxTokenLen = token.length
        }
    }

    @Synchronized
    fun clear() {
        tokenToId.clear()
        idToToken.clear()
        tokenScores = FloatArray(1024) { -100.0f }
        maxTokenLen = 1
    }

    fun getTokenId(token: String): Int? = tokenToId[token]

    fun encode(text: String, addBos: Boolean = false, addEos: Boolean = true): IntArray {
        if (!isLoaded) return intArrayOf()
        val normalized = normalizeText(text)
        val result = ArrayList<Int>(normalized.length + 2)
        if (addBos) result.add(bosId)

        if (normalized.isNotEmpty()) {
            val n = normalized.length
            val bestScore = FloatArray(n + 1) { Float.NEGATIVE_INFINITY }
            val bestPrev = IntArray(n + 1) { -1 }
            val bestTokenId = IntArray(n + 1) { unkId }
            bestScore[0] = 0f

            for (i in 0 until n) {
                if (bestScore[i] == Float.NEGATIVE_INFINITY) continue
                val limit = min(n, i + maxTokenLen)
                var matchedAny = false
                for (j in i + 1..limit) {
                    val sub = normalized.substring(i, j)
                    val id = tokenToId[sub]
                    if (id != null) {
                        matchedAny = true
                        val candidate = bestScore[i] + tokenScores[id]
                        if (candidate > bestScore[j]) {
                            bestScore[j] = candidate
                            bestPrev[j] = i
                            bestTokenId[j] = id
                        }
                    }
                }
                if (!matchedAny) {
                    val candidate = bestScore[i] - 100.0f
                    if (candidate > bestScore[i + 1]) {
                        bestScore[i + 1] = candidate
                        bestPrev[i + 1] = i
                        bestTokenId[i + 1] = unkId
                    }
                }
            }

            val reversedIds = ArrayList<Int>()
            var pos = n
            while (pos > 0) {
                reversedIds.add(bestTokenId[pos])
                pos = bestPrev[pos].coerceAtLeast(0)
            }
            for (k in reversedIds.size - 1 downTo 0) {
                result.add(reversedIds[k])
            }
        }

        if (addEos) result.add(eosId)
        return result.toIntArray()
    }

    fun decode(ids: IntArray): String {
        if (!isLoaded || ids.isEmpty()) return ""
        val sb = StringBuilder()
        for (id in ids) {
            if (id == padId || id == bosId || id == eosId) continue
            val token = idToToken.getOrNull(id) ?: continue
            if (token == UNK_TOKEN || token.endsWith("_Latn") || token.endsWith("_Cyrl") ||
                token.endsWith("_Hans") || token.endsWith("_Arab")
            ) continue
            sb.append(token)
        }
        return sb.toString()
            .replace(SPIECE_UNDERLINE, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeText(input: String): String {
        val collapsed = input.trim().replace(Regex("\\s+"), " ")
        if (collapsed.isEmpty()) return ""
        return SPIECE_UNDERLINE + collapsed.replace(" ", SPIECE_UNDERLINE)
    }
}
package com.lingua.ai.ml

import kotlin.math.max
import kotlin.math.min

enum class WordMatchStatus {
    CORRECT,
    CLOSE,
    MISSING,
    EXTRA
}

data class WordFeedback(
    val expected: String,
    val spoken: String,
    val status: WordMatchStatus
)

data class PronunciationEvaluation(
    val accuracyPercent: Int,
    val recognizedText: String,
    val expectedText: String,
    val wordFeedbacks: List<WordFeedback>,
    val errorSummary: String
)

object PronunciationEvaluator {

    fun evaluate(expectedRaw: String, spokenRaw: String): PronunciationEvaluation {
        val expectedWords = tokenize(expectedRaw)
        val spokenWords = tokenize(spokenRaw)

        if (expectedWords.isEmpty() || spokenWords.isEmpty()) {
            return PronunciationEvaluation(
                accuracyPercent = 0,
                recognizedText = spokenRaw,
                expectedText = expectedRaw,
                wordFeedbacks = expectedWords.map { WordFeedback(it, "", WordMatchStatus.MISSING) },
                errorSummary = if (spokenWords.isEmpty()) "Речь не распознана. Попробуйте говорить чётче и ближе к микрофону." else "Нет эталонной фразы."
            )
        }

        val feedbacks = mutableListOf<WordFeedback>()
        val usedSpoken = BooleanArray(spokenWords.size)
        var scoreSum = 0.0

        for (exp in expectedWords) {
            var bestIdx = -1
            var bestSim = -1.0
            for (j in spokenWords.indices) {
                if (usedSpoken[j]) continue
                val sim = wordSimilarity(exp, spokenWords[j])
                if (sim > bestSim) {
                    bestSim = sim
                    bestIdx = j
                }
            }
            if (bestIdx >= 0 && bestSim >= 0.45) {
                usedSpoken[bestIdx] = true
                val status = if (bestSim >= 0.90) WordMatchStatus.CORRECT else WordMatchStatus.CLOSE
                scoreSum += bestSim
                feedbacks.add(WordFeedback(exp, spokenWords[bestIdx], status))
            } else {
                feedbacks.add(WordFeedback(exp, "", WordMatchStatus.MISSING))
            }
        }

        for (j in spokenWords.indices) {
            if (!usedSpoken[j]) {
                feedbacks.add(WordFeedback("", spokenWords[j], WordMatchStatus.EXTRA))
            }
        }

        val penalty = spokenWords.indices.count { !usedSpoken[it] } * 0.1
        val rawPercent = ((scoreSum / expectedWords.size.toDouble()) - penalty).coerceIn(0.0, 1.0) * 100.0
        val accuracy = rawPercent.toInt()

        val missing = feedbacks.filter { it.status == WordMatchStatus.MISSING }.map { it.expected }
        val close = feedbacks.filter { it.status == WordMatchStatus.CLOSE }
        val extra = feedbacks.filter { it.status == WordMatchStatus.EXTRA }.map { it.spoken }

        val summary = buildString {
            when {
                accuracy >= 90 -> append("Отличное произношение!")
                accuracy >= 65 -> append("Хорошо, но есть неточности.")
                else -> append("Нужна дополнительная практика.")
            }
            if (missing.isNotEmpty()) {
                append(" Пропущено/не распознано: ${missing.joinToString(", ")}.")
            }
            if (close.isNotEmpty()) {
                val pairs = close.joinToString(", ") { "${it.expected} → «${it.spoken}»" }
                append(" Искажено произношение: $pairs.")
            }
            if (extra.isNotEmpty()) {
                append(" Лишние слова: ${extra.joinToString(", ")}.")
            }
        }

        return PronunciationEvaluation(
            accuracyPercent = accuracy,
            recognizedText = spokenRaw,
            expectedText = expectedRaw,
            wordFeedbacks = feedbacks,
            errorSummary = summary.trim()
        )
    }

    private fun tokenize(text: String): List<String> {
        return text.lowercase()
            .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
    }

    private fun wordSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val dist = levenshtein(a, b)
        return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceAtLeast(0.0)
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
package com.lingua.ai.ml

import com.lingua.ai.data.local.db.DifficultyLevel
import com.lingua.ai.data.local.db.PersonalWordEntity
import com.lingua.ai.domain.LearningCurriculum
import kotlin.math.max
import kotlin.math.roundToInt

enum class ExerciseType {
    TRANSLATION_CHOICE,
    PRONUNCIATION_PRACTICE
}

data class AdaptiveExercise(
    val id: String,
    val type: ExerciseType,
    val promptText: String,
    val expectedAnswer: String,
    val options: List<String>,
    val personalWordId: Long? = null,
    val level: DifficultyLevel,
    val reason: String
)

object AdaptiveExerciseEngine {

    fun buildPersonalSession(
        personalWords: List<PersonalWordEntity>,
        level: DifficultyLevel,
        sourceLang: String,
        targetLang: String,
        maxCount: Int = 6
    ): List<AdaptiveExercise> {
        val result = mutableListOf<AdaptiveExercise>()
        val now = System.currentTimeMillis()

        // 1. Приоритет — слова из личного словаря с ошибками или подошедшим сроком SM-2
        val prioritized = personalWords
            .filter { !it.isMastered || it.nextReviewAt <= now || it.errorCount > 0 }
            .sortedWith(
                compareByDescending<PersonalWordEntity> { it.errorCount }
                    .thenBy { it.nextReviewAt }
                    .thenBy { it.correctCount }
            )
            .take(maxCount)

        val fallbackPool = LearningCurriculum.lessons
            .flatMap { it.phrases }
            .map { it.text(targetLang) }
            .filter { it.isNotBlank() }
            .distinct()

        for ((idx, word) in prioritized.withIndex()) {
            val distractors = (personalWords.map { it.translation } + fallbackPool)
                .filter { it.isNotBlank() && !it.equals(word.translation, ignoreCase = true) }
                .distinct()
                .shuffled()
                .take(3)

            val options = (listOf(word.translation) + distractors).shuffled()
            val exType = if (idx % 3 == 2) ExerciseType.PRONUNCIATION_PRACTICE else ExerciseType.TRANSLATION_CHOICE
            val reason = when {
                word.errorCount > 0 -> "Частые ошибки (${word.errorCount})"
                word.nextReviewAt <= now -> "Пора повторить (SM-2)"
                else -> "Из личного словаря"
            }
            result.add(
                AdaptiveExercise(
                    id = "pw_${word.id}_$idx",
                    type = exType,
                    promptText = if (exType == ExerciseType.PRONUNCIATION_PRACTICE) word.translation else word.word,
                    expectedAnswer = word.translation,
                    options = options,
                    personalWordId = word.id,
                    level = word.level,
                    reason = reason
                )
            )
        }

        // 2. Добиваем из тематических уроков выбранного уровня сложности
        if (result.size < maxCount) {
            val lessonPhrases = LearningCurriculum.lessons
                .filter { it.level == level }
                .flatMap { it.phrases }
                .shuffled()

            for (phrase in lessonPhrases) {
                if (result.size >= maxCount) break
                val src = phrase.text(sourceLang)
                val trg = phrase.text(targetLang)
                if (src.isBlank() || trg.isBlank()) continue
                val distractors = fallbackPool
                    .filter { !it.equals(trg, ignoreCase = true) }
                    .shuffled()
                    .take(3)
                val options = (listOf(trg) + distractors).shuffled()
                val isVoice = result.size % 3 == 2
                result.add(
                    AdaptiveExercise(
                        id = "les_${phrase.id}_${result.size}",
                        type = if (isVoice) ExerciseType.PRONUNCIATION_PRACTICE else ExerciseType.TRANSLATION_CHOICE,
                        promptText = if (isVoice) trg else src,
                        expectedAnswer = trg,
                        options = options,
                        personalWordId = null,
                        level = level,
                        reason = "По уровню ${level.code}"
                    )
                )
            }
        }

        return result
    }

    fun applySm2Review(word: PersonalWordEntity, isCorrect: Boolean, now: Long = System.currentTimeMillis()): PersonalWordEntity {
        val quality = if (isCorrect) 4 else 1
        var repetition = word.repetition
        var interval = word.intervalDays
        var ease = word.easeFactor

        if (quality >= 3) {
            interval = when (repetition) {
                0 -> 1
                1 -> 6
                else -> (interval * ease).roundToInt().coerceAtLeast(1)
            }
            repetition += 1
        } else {
            repetition = 0
            interval = 1
        }

        ease = max(1.3f, ease + (0.1f - (5 - quality) * (0.08f + (5 - quality) * 0.02f)))
        val nextAt = now + interval * 24L * 60L * 60L * 1000L

        return word.copy(
            errorCount = if (isCorrect) word.errorCount else word.errorCount + 1,
            correctCount = if (isCorrect) word.correctCount + 1 else word.correctCount,
            repetition = repetition,
            intervalDays = interval,
            easeFactor = ease,
            nextReviewAt = nextAt,
            isMastered = repetition >= 4 && isCorrect
        )
    }
}
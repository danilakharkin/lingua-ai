package com.lingua.ai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lingua.ai.data.local.datastore.SettingsDataStore
import com.lingua.ai.data.local.db.AchievementEntity
import com.lingua.ai.data.local.db.DailyQuestEntity
import com.lingua.ai.data.local.db.DifficultyLevel
import com.lingua.ai.data.local.db.LearningDao
import com.lingua.ai.data.local.db.LessonProgressEntity
import com.lingua.ai.data.local.db.PersonalWordEntity
import com.lingua.ai.domain.LearningCurriculum
import com.lingua.ai.domain.LessonQuizQuestion
import com.lingua.ai.domain.ThematicLesson
import com.lingua.ai.domain.TrainingDialogueScenario
import com.lingua.ai.ml.AdaptiveExercise
import com.lingua.ai.ml.AdaptiveExerciseEngine
import com.lingua.ai.ml.AppMode
import com.lingua.ai.ml.MemoryManager
import com.lingua.ai.ml.OfflineTtsEngine
import com.lingua.ai.ml.OnnxTranslationEngine
import com.lingua.ai.ml.PronunciationEvaluation
import com.lingua.ai.ml.PronunciationEvaluator
import com.lingua.ai.ml.SpeechRecognitionState
import com.lingua.ai.ml.VoskSpeechEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class LearnSubTab(val title: String) {
    LESSONS("Уроки"),
    DICTIONARY("Словарь"),
    AI_COACH("ИИ-тренер"),
    PROGRESS("Прогресс")
}

enum class AiCoachMode(val title: String) {
    PRONUNCIATION("Произношение"),
    ADAPTIVE("Упражнения"),
    DIALOGUE("Диалоги")
}

data class LearnUiState(
    val subTab: LearnSubTab = LearnSubTab.LESSONS,
    val aiCoachMode: AiCoachMode = AiCoachMode.PRONUNCIATION,
    val sourceLang: String = "ru",
    val targetLang: String = "kk",
    val ttsSpeed: Float = 1.0f,
    val selectedLevel: DifficultyLevel = DifficultyLevel.A1,

    // Уроки и мини-тест
    val activeLesson: ThematicLesson? = null,
    val quizQuestions: List<LessonQuizQuestion> = emptyList(),
    val quizIndex: Int = 0,
    val quizCorrectCount: Int = 0,
    val quizFinishedScore: Int? = null,

    // Личный словарь
    val dictSearchQuery: String = "",
    val isAutoTranslatingWord: Boolean = false,
    val autoTranslatedDraft: String = "",

    // ИИ-тренер: произношение и ошибки
    val pronunciationTargetText: String = "",
    val pronunciationEvaluation: PronunciationEvaluation? = null,

    // ИИ-тренер: персональный подбор упражнений
    val adaptiveExercises: List<AdaptiveExercise> = emptyList(),
    val adaptiveIndex: Int = 0,
    val adaptiveAnsweredCorrect: Boolean? = null,

    // ИИ-тренер: диалоги для тренировки
    val activeDialogue: TrainingDialogueScenario = LearningCurriculum.dialogues.first(),
    val dialogueTurnIndex: Int = 0,
    val dialoguePartnerTranslation: String = "",
    val dialogueUserInput: String = "",
    val dialogueEvaluation: PronunciationEvaluation? = null,
    val isTranslatingDialogue: Boolean = false,

    val statusMessage: String? = null
)

@HiltViewModel
class LearnViewModel @Inject constructor(
    private val learningDao: LearningDao,
    private val onnxEngine: OnnxTranslationEngine,
    private val voskEngine: VoskSpeechEngine,
    private val ttsEngine: OfflineTtsEngine,
    private val memoryManager: MemoryManager,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val todayKey: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private val _uiState = MutableStateFlow(LearnUiState())
    val uiState: StateFlow<LearnUiState> = _uiState.asStateFlow()

    val speechState: StateFlow<SpeechRecognitionState> = voskEngine.state

    val personalWords: StateFlow<List<PersonalWordEntity>> = learningDao.observePersonalWords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lessonProgress: StateFlow<List<LessonProgressEntity>> = learningDao.observeLessonProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyQuests: StateFlow<List<DailyQuestEntity>> = learningDao.observeDailyQuests(todayKey)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val achievements: StateFlow<List<AchievementEntity>> = learningDao.observeAchievements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            settingsDataStore.settingsFlow.collectLatest { settings ->
                _uiState.update { state ->
                    val defaultPhrase = LearningCurriculum.lessons
                        .firstOrNull { it.level == state.selectedLevel }
                        ?.phrases?.firstOrNull()?.text(settings.targetLang)
                        ?: "Сәлеметсіз бе"
                    state.copy(
                        sourceLang = settings.sourceLang,
                        targetLang = settings.targetLang,
                        ttsSpeed = settings.ttsSpeed,
                        pronunciationTargetText = if (state.pronunciationTargetText.isBlank()) {
                            defaultPhrase
                        } else {
                            state.pronunciationTargetText
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            seedDailyQuestsAndAchievements()
        }
    }

    private suspend fun seedDailyQuestsAndAchievements() {
        val date = todayKey
        if (learningDao.getDailyQuestsOnce(date).isEmpty()) {
            learningDao.upsertDailyQuests(
                listOf(
                    DailyQuestEntity(date, "q_words", "Добавить или повторить 5 слов", 5),
                    DailyQuestEntity(date, "q_lesson", "Пройти 1 тематический урок", 1),
                    DailyQuestEntity(date, "q_speech", "Потренировать произношение 3 раза", 3)
                )
            )
        }
        if (learningDao.getAchievementsOnce().isEmpty()) {
            learningDao.upsertAchievements(
                listOf(
                    AchievementEntity("ach_first_lesson", "Первый шаг", "Завершите 1 тематический урок", 1),
                    AchievementEntity("ach_five_lessons", "Прилежный ученик", "Пройдите 5 тематических уроков", 5),
                    AchievementEntity("ach_words_10", "Словарный запас", "Добавьте 10 слов в личный словарь", 10),
                    AchievementEntity("ach_pronunciation", "Чистая речь", "Оценка произношения 85%+ на 3 фразах", 3),
                    AchievementEntity("ach_dialogue", "Мастер диалогов", "Завершите тренировочный диалог", 1)
                )
            )
        }
    }

    private suspend fun incrementDailyQuest(questId: String, delta: Int = 1) {
        val list = learningDao.getDailyQuestsOnce(todayKey)
        val quest = list.firstOrNull { it.questId == questId } ?: return
        val next = (quest.currentCount + delta).coerceAtMost(quest.targetCount)
        learningDao.upsertDailyQuest(
            quest.copy(
                currentCount = next,
                isCompleted = next >= quest.targetCount
            )
        )
    }

    private suspend fun updateAchievementProgress(id: String, newCount: Int, isAbsolute: Boolean = false) {
        val list = learningDao.getAchievementsOnce()
        val item = list.firstOrNull { it.id == id } ?: return
        val next = if (isAbsolute) newCount else (item.currentCount + newCount)
        val clamped = next.coerceAtMost(item.targetCount)
        val unlocked = clamped >= item.targetCount
        learningDao.upsertAchievement(
            item.copy(
                currentCount = clamped,
                isUnlocked = item.isUnlocked || unlocked,
                unlockedAt = if (!item.isUnlocked && unlocked) System.currentTimeMillis() else item.unlockedAt
            )
        )
    }

    fun selectSubTab(tab: LearnSubTab) {
        _uiState.update { it.copy(subTab = tab) }
    }

    fun selectAiCoachMode(mode: AiCoachMode) {
        _uiState.update { it.copy(aiCoachMode = mode) }
        if (mode == AiCoachMode.ADAPTIVE && _uiState.value.adaptiveExercises.isEmpty()) {
            generateAdaptiveSession()
        }
    }

    fun selectLevel(level: DifficultyLevel) {
        _uiState.update { it.copy(selectedLevel = level, activeLesson = null, quizFinishedScore = null) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun speakPhrase(text: String, langCode: String = _uiState.value.targetLang) {
        if (text.isBlank()) return
        ttsEngine.speak(text, langCode, _uiState.value.ttsSpeed)
    }

    // --- 1. Тематические уроки и мини-тест ---
    fun openLesson(lesson: ThematicLesson) {
        _uiState.update {
            it.copy(
                activeLesson = lesson,
                quizQuestions = emptyList(),
                quizIndex = 0,
                quizCorrectCount = 0,
                quizFinishedScore = null
            )
        }
    }

    fun closeLesson() {
        _uiState.update {
            it.copy(
                activeLesson = null,
                quizQuestions = emptyList(),
                quizFinishedScore = null
            )
        }
    }

    fun startLessonQuiz() {
        val lesson = _uiState.value.activeLesson ?: return
        val questions = lesson.buildQuiz(_uiState.value.sourceLang, _uiState.value.targetLang)
        _uiState.update {
            it.copy(
                quizQuestions = questions,
                quizIndex = 0,
                quizCorrectCount = 0,
                quizFinishedScore = null
            )
        }
    }

    fun answerQuiz(isCorrect: Boolean) {
        val state = _uiState.value
        val nextCorrect = state.quizCorrectCount + if (isCorrect) 1 else 0
        val nextIdx = state.quizIndex + 1
        if (nextIdx >= state.quizQuestions.size) {
            val total = state.quizQuestions.size.coerceAtLeast(1)
            val score = (nextCorrect * 100) / total
            val lesson = state.activeLesson
            _uiState.update {
                it.copy(
                    quizCorrectCount = nextCorrect,
                    quizFinishedScore = score,
                    statusMessage = "Урок завершён: $score%"
                )
            }
            if (lesson != null) {
                viewModelScope.launch {
                    learningDao.upsertLessonProgress(
                        LessonProgressEntity(
                            lessonId = lesson.id,
                            langCode = state.targetLang,
                            level = lesson.level,
                            scorePercent = score
                        )
                    )
                    incrementDailyQuest("q_lesson", 1)
                    val completed = learningDao.getCompletedLessonsCount()
                    updateAchievementProgress("ach_first_lesson", completed, isAbsolute = true)
                    updateAchievementProgress("ach_five_lessons", completed, isAbsolute = true)
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    quizCorrectCount = nextCorrect,
                    quizIndex = nextIdx
                )
            }
        }
    }

    // --- 2. Личный словарь + Автоперевод (NLLB-200) ---
    fun updateDictSearch(query: String) {
        _uiState.update { it.copy(dictSearchQuery = query) }
    }

    fun autoTranslateForDictionary(word: String) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAutoTranslatingWord = true) }
            memoryManager.onModeChanged(AppMode.TEXT)
            val res = onnxEngine.translate(clean, _uiState.value.sourceLang, _uiState.value.targetLang)
            res.onSuccess { output ->
                _uiState.update {
                    it.copy(
                        isAutoTranslatingWord = false,
                        autoTranslatedDraft = output.translatedText
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAutoTranslatingWord = false,
                        statusMessage = err.message ?: "Для автоперевода скачайте NLLB-200 на вкладке Модели"
                    )
                }
            }
        }
    }

    fun clearAutoTranslatedDraft() {
        _uiState.update { it.copy(autoTranslatedDraft = "") }
    }

    fun addWordToPersonalDictionary(
        word: String,
        translation: String,
        transcription: String = "",
        example: String = "",
        level: DifficultyLevel = _uiState.value.selectedLevel
    ) {
        val cleanWord = word.trim()
        val cleanTr = translation.trim()
        if (cleanWord.isEmpty() || cleanTr.isEmpty()) return
        viewModelScope.launch {
            learningDao.upsertPersonalWord(
                PersonalWordEntity(
                    word = cleanWord,
                    translation = cleanTr,
                    transcription = transcription.trim(),
                    sourceLang = _uiState.value.sourceLang,
                    targetLang = _uiState.value.targetLang,
                    example = example.trim(),
                    level = level
                )
            )
            incrementDailyQuest("q_words", 1)
            val count = learningDao.getPersonalWordsCount()
            updateAchievementProgress("ach_words_10", count, isAbsolute = true)
            _uiState.update { it.copy(statusMessage = "Добавлено в личный словарь", autoTranslatedDraft = "") }
        }
    }

    fun reviewPersonalWord(word: PersonalWordEntity, isCorrect: Boolean) {
        viewModelScope.launch {
            val updated = AdaptiveExerciseEngine.applySm2Review(word, isCorrect)
            learningDao.upsertPersonalWord(updated)
            incrementDailyQuest("q_words", 1)
        }
    }

    fun deletePersonalWord(id: Long) {
        viewModelScope.launch {
            learningDao.deletePersonalWord(id)
        }
    }

    // --- 3. ИИ-тренер: Распознавание произношения + определение ошибок ---
    fun setPronunciationTarget(text: String) {
        _uiState.update { it.copy(pronunciationTargetText = text, pronunciationEvaluation = null) }
    }

    fun startPronunciationCheck() {
        val expected = _uiState.value.pronunciationTargetText.trim()
        if (expected.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Введите или выберите фразу для проверки") }
            return
        }
        memoryManager.onModeChanged(AppMode.VOICE)
        voskEngine.startListening(_uiState.value.targetLang) { spoken ->
            val evaluation = PronunciationEvaluator.evaluate(expected, spoken)
            _uiState.update { it.copy(pronunciationEvaluation = evaluation) }
            viewModelScope.launch {
                incrementDailyQuest("q_speech", 1)
                if (evaluation.accuracyPercent >= 85) {
                    updateAchievementProgress("ach_pronunciation", 1, isAbsolute = false)
                }
            }
        }
    }

    fun stopPronunciationCheck() {
        voskEngine.stopListening()
    }

    // --- 3. ИИ-тренер: Персональный подбор упражнений ---
    fun generateAdaptiveSession() {
        val state = _uiState.value
        val session = AdaptiveExerciseEngine.buildPersonalSession(
            personalWords = personalWords.value,
            level = state.selectedLevel,
            sourceLang = state.sourceLang,
            targetLang = state.targetLang,
            maxCount = 6
        )
        _uiState.update {
            it.copy(
                adaptiveExercises = session,
                adaptiveIndex = 0,
                adaptiveAnsweredCorrect = null
            )
        }
    }

    fun submitAdaptiveAnswer(isCorrect: Boolean) {
        val state = _uiState.value
        val exercise = state.adaptiveExercises.getOrNull(state.adaptiveIndex) ?: return
        _uiState.update { it.copy(adaptiveAnsweredCorrect = isCorrect) }
        exercise.personalWordId?.let { wordId ->
            val word = personalWords.value.firstOrNull { it.id == wordId } ?: return@let
            reviewPersonalWord(word, isCorrect)
        }
    }

    fun nextAdaptiveExercise() {
        val state = _uiState.value
        val next = state.adaptiveIndex + 1
        if (next >= state.adaptiveExercises.size) {
            _uiState.update {
                it.copy(
                    adaptiveExercises = emptyList(),
                    adaptiveIndex = 0,
                    adaptiveAnsweredCorrect = null,
                    statusMessage = "Персональная тренировка завершена!"
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    adaptiveIndex = next,
                    adaptiveAnsweredCorrect = null
                )
            }
        }
    }

    // --- 3. ИИ-тренер: Диалоги для тренировки ---
    fun selectDialogueScenario(scenario: TrainingDialogueScenario) {
        _uiState.update {
            it.copy(
                activeDialogue = scenario,
                dialogueTurnIndex = 0,
                dialoguePartnerTranslation = "",
                dialogueUserInput = "",
                dialogueEvaluation = null
            )
        }
    }

    fun translateCurrentDialogueLine() {
        val state = _uiState.value
        val turn = state.activeDialogue.turns.getOrNull(state.dialogueTurnIndex) ?: return
        val partnerText = turn.partnerLine.text(state.targetLang)
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslatingDialogue = true) }
            memoryManager.onModeChanged(AppMode.TEXT)
            val res = onnxEngine.translate(partnerText, state.targetLang, state.sourceLang)
            res.onSuccess { out ->
                _uiState.update {
                    it.copy(
                        isTranslatingDialogue = false,
                        dialoguePartnerTranslation = out.translatedText
                    )
                }
            }.onFailure {
                // Фоллбэк на встроенный перевод из сценария, если NLLB ещё не скачана
                _uiState.update {
                    it.copy(
                        isTranslatingDialogue = false,
                        dialoguePartnerTranslation = turn.partnerLine.text(state.sourceLang)
                    )
                }
            }
        }
    }

    fun updateDialogueUserInput(text: String) {
        _uiState.update { it.copy(dialogueUserInput = text) }
    }

    fun evaluateDialogueReply(replyText: String = _uiState.value.dialogueUserInput) {
        val state = _uiState.value
        val turn = state.activeDialogue.turns.getOrNull(state.dialogueTurnIndex) ?: return
        val expectedVariants = turn.expectedReplies.map { it.text(state.targetLang) }.filter { it.isNotBlank() }
        val bestEval = expectedVariants
            .map { PronunciationEvaluator.evaluate(it, replyText) }
            .maxByOrNull { it.accuracyPercent }
            ?: PronunciationEvaluator.evaluate("", replyText)
        _uiState.update {
            it.copy(
                dialogueUserInput = replyText,
                dialogueEvaluation = bestEval
            )
        }
    }

    fun speakDialogueReplyWithVosk() {
        memoryManager.onModeChanged(AppMode.VOICE)
        voskEngine.startListening(_uiState.value.targetLang) { spoken ->
            evaluateDialogueReply(spoken)
        }
    }

    fun nextDialogueTurn() {
        val state = _uiState.value
        val next = state.dialogueTurnIndex + 1
        if (next >= state.activeDialogue.turns.size) {
            _uiState.update {
                it.copy(
                    dialogueTurnIndex = 0,
                    dialoguePartnerTranslation = "",
                    dialogueUserInput = "",
                    dialogueEvaluation = null,
                    statusMessage = "Диалог «${state.activeDialogue.title}» завершён!"
                )
            }
            viewModelScope.launch {
                updateAchievementProgress("ach_dialogue", 1, isAbsolute = false)
            }
        } else {
            _uiState.update {
                it.copy(
                    dialogueTurnIndex = next,
                    dialoguePartnerTranslation = "",
                    dialogueUserInput = "",
                    dialogueEvaluation = null
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voskEngine.stopListening()
    }
}
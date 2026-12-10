package com.lingua.ai.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.data.local.db.AchievementEntity
import com.lingua.ai.data.local.db.DailyQuestEntity
import com.lingua.ai.data.local.db.DifficultyLevel
import com.lingua.ai.data.local.db.PersonalWordEntity
import com.lingua.ai.domain.LearningCurriculum
import com.lingua.ai.domain.ThematicLesson
import com.lingua.ai.domain.TrainingDialogueScenario
import com.lingua.ai.ml.ExerciseType
import com.lingua.ai.ml.PronunciationEvaluation
import com.lingua.ai.ml.WordMatchStatus
import com.lingua.ai.ui.localization.LearnLocalizedBundle
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.viewmodel.AiCoachMode
import com.lingua.ai.ui.viewmodel.LearnSubTab
import com.lingua.ai.ui.viewmodel.LearnUiState
import com.lingua.ai.ui.viewmodel.LearnViewModel

@Composable
fun LearnScreen(
    viewModel: LearnViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val personalWords by viewModel.personalWords.collectAsStateWithLifecycle()
    val lessonProgress by viewModel.lessonProgress.collectAsStateWithLifecycle()
    val dailyQuests by viewModel.dailyQuests.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()

    val strings = LocalAppStrings.current
    val lb = LearnLocalizedBundle.forCode(com.lingua.ai.ui.localization.SupportedUiLanguages.firstOrNull { l -> strings.tabText == com.lingua.ai.ui.localization.AppStrings.forCode(l.code).tabText }?.code ?: "ru")
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val view = LocalView.current

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
    }

    DisposableEffect(speechState.isListening) {
        view.keepScreenOn = speechState.isListening
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(speechState.error) {
        val err = speechState.error
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val tabTitles = listOf(
        strings.learnLessons,
        strings.learnDictionary,
        strings.learnAiCoach,
        strings.learnProgress
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScrollableTabRow(
                selectedTabIndex = uiState.subTab.ordinal,
                edgePadding = 8.dp
            ) {
                LearnSubTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = uiState.subTab == tab,
                        onClick = { viewModel.selectSubTab(tab) },
                        text = {
                            Text(
                                text = tabTitles.getOrElse(index) { tab.title },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }

            AnimatedContent(
                targetState = uiState.subTab,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 20 }) togetherWith fadeOut(tween(150))
                },
                label = "learnSubTab"
            ) { currentTab ->
                when (currentTab) {
                    LearnSubTab.LESSONS -> LessonsTabContent(
                        lb = lb,
                        uiState = uiState,
                        completedIds = lessonProgress.associate { it.lessonId to it.scorePercent },
                        onSelectLevel = viewModel::selectLevel,
                        onOpenLesson = viewModel::openLesson,
                        onCloseLesson = viewModel::closeLesson,
                        onStartQuiz = viewModel::startLessonQuiz,
                        onAnswerQuiz = viewModel::answerQuiz,
                        onSpeak = { text -> viewModel.speakPhrase(text) },
                        onSaveWord = { src, trg, tr ->
                            viewModel.addWordToPersonalDictionary(src, trg, tr)
                        }
                    )

                    LearnSubTab.DICTIONARY -> DictionaryTabContent(
                        lb = lb,
                        uiState = uiState,
                        words = personalWords,
                        onSearchChange = viewModel::updateDictSearch,
                        onAutoTranslate = viewModel::autoTranslateForDictionary,
                        onClearDraft = viewModel::clearAutoTranslatedDraft,
                        onAddWord = { w, tr, ex ->
                            viewModel.addWordToPersonalDictionary(w, tr, example = ex)
                        },
                        onReviewWord = viewModel::reviewPersonalWord,
                        onDeleteWord = viewModel::deletePersonalWord,
                        onSpeak = { text -> viewModel.speakPhrase(text) }
                    )

                    LearnSubTab.AI_COACH -> AiCoachTabContent(
                        lb = lb,
                        uiState = uiState,
                        isListening = speechState.isListening,
                        partialSpeech = speechState.partialText,
                        hasAudioPermission = hasAudioPermission,
                        onRequestAudioPermission = {
                            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onSelectCoachMode = viewModel::selectAiCoachMode,
                        onPronunciationTargetChange = viewModel::setPronunciationTarget,
                        onStartPronunciation = viewModel::startPronunciationCheck,
                        onStopPronunciation = viewModel::stopPronunciationCheck,
                        onSpeak = { text -> viewModel.speakPhrase(text) },
                        onGenerateAdaptive = viewModel::generateAdaptiveSession,
                        onAnswerAdaptive = viewModel::submitAdaptiveAnswer,
                        onNextAdaptive = viewModel::nextAdaptiveExercise,
                        onSelectDialogue = viewModel::selectDialogueScenario,
                        onTranslateDialogue = viewModel::translateCurrentDialogueLine,
                        onDialogueInputChange = viewModel::updateDialogueUserInput,
                        onEvaluateDialogue = { viewModel.evaluateDialogueReply() },
                        onDialogueSelectOption = { opt -> viewModel.evaluateDialogueReply(opt) },
                        onDialogueSpeak = viewModel::speakDialogueReplyWithVosk,
                        onNextDialogueTurn = viewModel::nextDialogueTurn
                    )

                    LearnSubTab.PROGRESS -> ProgressTabContent(
                        lb = lb,
                        quests = dailyQuests,
                        achievements = achievements
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonsTabContent(
    lb: LearnLocalizedBundle,
    uiState: LearnUiState,
    completedIds: Map<String, Int>,
    onSelectLevel: (DifficultyLevel) -> Unit,
    onOpenLesson: (ThematicLesson) -> Unit,
    onCloseLesson: () -> Unit,
    onStartQuiz: () -> Unit,
    onAnswerQuiz: (Boolean) -> Unit,
    onSpeak: (String) -> Unit,
    onSaveWord: (String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val activeLesson = uiState.activeLesson

    if (activeLesson == null) {
        val filtered = LearningCurriculum.lessons.filter { it.level == uiState.selectedLevel }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(strings.difficultyTitle, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DifficultyLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = uiState.selectedLevel == lvl,
                            onClick = { onSelectLevel(lvl) },
                            label = { Text(lb.levelNames[lvl] ?: lvl.title) }
                        )
                    }
                }
            }
            items(filtered, key = { it.id }) { lesson ->
                val score = completedIds[lesson.id]
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(),
                    onClick = { onOpenLesson(lesson) }
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lb.lessonsText[lesson.id]?.first ?: lesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (score != null) {
                                AssistChip(onClick = {}, label = { Text("$score%") })
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(lb.lessonsText[lesson.id]?.second ?: lesson.description, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            String.format(lb.topicPhrasesFormat, lesson.topic, lesson.phrases.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    } else if (uiState.quizQuestions.isNotEmpty()) {
        val score = uiState.quizFinishedScore
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCloseLesson) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
                Text("${lb.quizHeaderPrefix}: ${lb.lessonsText[activeLesson.id]?.first ?: activeLesson.title}", style = MaterialTheme.typography.titleMedium)
            }
            if (score != null) {
                Card(Modifier.fillMaxWidth().animateContentSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "${lb.resultPrefix}: $score%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(String.format(lb.correctOfFormat, uiState.quizCorrectCount, uiState.quizQuestions.size))
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onCloseLesson) { Text(lb.backToLessonsBtn) }
                    }
                }
            } else {
                val q = uiState.quizQuestions[uiState.quizIndex]
                val prompt = q.promptPhrase.text(uiState.sourceLang)
                val correct = q.promptPhrase.text(uiState.targetLang)
                val options = remember(q.id, uiState.targetLang) {
                    (listOf(correct) + q.distractors.map { it.text(uiState.targetLang) }).distinct().shuffled()
                }
                Text(
                    String.format(lb.questionOfFormat, uiState.quizIndex + 1, uiState.quizQuestions.size),
                    style = MaterialTheme.typography.labelLarge
                )
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(lb.howToTranslateLabel, style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(prompt, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
                options.forEach { option ->
                    OutlinedButton(
                        onClick = { onAnswerQuiz(option == correct) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(option)
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onCloseLesson) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                        Text(lb.lessonsText[activeLesson.id]?.first ?: activeLesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = onStartQuiz) { Text(strings.testBtn) }
                }
            }
            items(activeLesson.phrases, key = { it.id }) { phrase ->
                val src = phrase.text(uiState.sourceLang)
                val trg = phrase.text(uiState.targetLang)
                val trn = phrase.transcription(uiState.targetLang)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(trg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (trn.isNotBlank()) {
                                    Text("[$trn]", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                Text(src, style = MaterialTheme.typography.bodyMedium)
                            }
                            Row {
                                IconButton(onClick = { onSpeak(trg) }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Озвучить")
                                }
                                IconButton(onClick = { onSaveWord(src, trg, trn) }) {
                                    Icon(Icons.Default.Add, contentDescription = "В словарь")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DictionaryTabContent(
    lb: LearnLocalizedBundle,
    uiState: LearnUiState,
    words: List<PersonalWordEntity>,
    onSearchChange: (String) -> Unit,
    onAutoTranslate: (String) -> Unit,
    onClearDraft: () -> Unit,
    onAddWord: (String, String, String) -> Unit,
    onReviewWord: (PersonalWordEntity, Boolean) -> Unit,
    onDeleteWord: (Long) -> Unit,
    onSpeak: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var wordInput by remember { mutableStateOf("") }
    var translationInput by remember { mutableStateOf("") }
    var exampleInput by remember { mutableStateOf("") }

    LaunchedEffect(uiState.autoTranslatedDraft) {
        if (uiState.autoTranslatedDraft.isNotBlank()) {
            translationInput = uiState.autoTranslatedDraft
            onClearDraft()
        }
    }

    val filtered = words.filter {
        uiState.dictSearchQuery.isBlank() ||
            it.word.contains(uiState.dictSearchQuery, ignoreCase = true) ||
            it.translation.contains(uiState.dictSearchQuery, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ElevatedCard(Modifier.fillMaxWidth().animateContentSize()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(lb.addDictTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = wordInput,
                        onValueChange = { wordInput = it },
                        label = { Text(String.format(lb.wordPhraseLabel, uiState.sourceLang.uppercase())) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = translationInput,
                            onValueChange = { translationInput = it },
                            label = { Text(String.format(lb.translationFieldLabel, uiState.targetLang.uppercase())) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedButton(
                            onClick = { onAutoTranslate(wordInput) },
                            enabled = wordInput.isNotBlank() && !uiState.isAutoTranslatingWord
                        ) {
                            Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (uiState.isAutoTranslatingWord) "..." else strings.autoBtn)
                        }
                    }
                    OutlinedTextField(
                        value = exampleInput,
                        onValueChange = { exampleInput = it },
                        label = { Text(lb.noteOptionalLabel) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            onAddWord(wordInput, translationInput, exampleInput)
                            wordInput = ""
                            translationInput = ""
                            exampleInput = ""
                        },
                        enabled = wordInput.isNotBlank() && translationInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.saveWordBtn)
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = uiState.dictSearchQuery,
                onValueChange = onSearchChange,
                label = { Text(String.format(lb.searchDictLabel, words.size)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        items(filtered, key = { it.id }) { item ->
            Card(Modifier.fillMaxWidth().animateContentSize()) {
                Column(Modifier.padding(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.translation, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(item.word, style = MaterialTheme.typography.bodyMedium)
                            if (item.example.isNotBlank()) {
                                Text(item.example, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            Text(
                                String.format(lb.wordMetaFormat, item.repetition, item.errorCount, item.level.code),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Row {
                            IconButton(onClick = { onSpeak(item.translation) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Озвучить")
                            }
                            IconButton(onClick = { onDeleteWord(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Удалить")
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onReviewWord(item, false) }, modifier = Modifier.weight(1f)) {
                            Text(strings.forgotBtn)
                        }
                        Button(onClick = { onReviewWord(item, true) }, modifier = Modifier.weight(1f)) {
                            Text(strings.rememberBtn)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiCoachTabContent(
    lb: LearnLocalizedBundle,
    uiState: LearnUiState,
    isListening: Boolean,
    partialSpeech: String,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    onSelectCoachMode: (AiCoachMode) -> Unit,
    onPronunciationTargetChange: (String) -> Unit,
    onStartPronunciation: () -> Unit,
    onStopPronunciation: () -> Unit,
    onSpeak: (String) -> Unit,
    onGenerateAdaptive: () -> Unit,
    onAnswerAdaptive: (Boolean) -> Unit,
    onNextAdaptive: () -> Unit,
    onSelectDialogue: (TrainingDialogueScenario) -> Unit,
    onTranslateDialogue: () -> Unit,
    onDialogueInputChange: (String) -> Unit,
    onEvaluateDialogue: () -> Unit,
    onDialogueSelectOption: (String) -> Unit,
    onDialogueSpeak: () -> Unit,
    onNextDialogueTurn: () -> Unit
) {
    val strings = LocalAppStrings.current
    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val micScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.06f else 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "micScale"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val modeLabels = listOf(
                strings.coachPronunciation,
                strings.coachExercises,
                strings.coachDialogue
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiCoachMode.entries.forEachIndexed { idx, mode ->
                    FilterChip(
                        selected = uiState.aiCoachMode == mode,
                        onClick = { onSelectCoachMode(mode) },
                        label = { Text(modeLabels.getOrElse(idx) { mode.title }) }
                    )
                }
            }
        }

        when (uiState.aiCoachMode) {
            AiCoachMode.PRONUNCIATION -> {
                item {
                    Card(Modifier.fillMaxWidth().animateContentSize()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                lb.pronunciationHeader,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = uiState.pronunciationTargetText,
                                onValueChange = onPronunciationTargetChange,
                                label = { Text(String.format(lb.expectedPhraseLabel, uiState.targetLang.uppercase())) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onSpeak(uiState.pronunciationTargetText) }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(lb.referenceBtn)
                                }
                                Button(
                                    onClick = {
                                        if (!hasAudioPermission) {
                                            onRequestAudioPermission()
                                        } else if (isListening) {
                                            onStopPronunciation()
                                        } else {
                                            onStartPronunciation()
                                        }
                                    },
                                    colors = if (isListening) {
                                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    } else {
                                        ButtonDefaults.buttonColors()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .scale(micScale)
                                ) {
                                    Icon(if (isListening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isListening) strings.stopBtn else strings.speakBtn)
                                }
                            }
                            if (isListening && partialSpeech.isNotBlank()) {
                                Text("${lb.hearingPrefix}: $partialSpeech", style = MaterialTheme.typography.bodySmall)
                            }
                            uiState.pronunciationEvaluation?.let { eval ->
                                PronunciationResultCard(eval, lb)
                            }
                        }
                    }
                }
            }

            AiCoachMode.ADAPTIVE -> {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.coachExercises, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = onGenerateAdaptive) { Text(strings.updateBtn) }
                    }
                }
                val ex = uiState.adaptiveExercises.getOrNull(uiState.adaptiveIndex)
                if (ex == null) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(String.format(lb.adaptiveEmptyHint, uiState.selectedLevel.code))
                                Button(onClick = onGenerateAdaptive) { Text(lb.pickExercisesBtn) }
                            }
                        }
                    }
                } else {
                    item {
                        Card(Modifier.fillMaxWidth().animateContentSize()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "${lb.taskProgressLabel} ${uiState.adaptiveIndex + 1}/${uiState.adaptiveExercises.size} • ${ex.reason}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(ex.promptText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                if (ex.type == ExerciseType.PRONUNCIATION_PRACTICE) {
                                    OutlinedButton(onClick = { onSpeak(ex.expectedAnswer) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(lb.listenBtn)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onAnswerAdaptive(false) }, modifier = Modifier.weight(1f)) {
                                            Text(lb.hardBtn)
                                        }
                                        Button(onClick = { onAnswerAdaptive(true) }, modifier = Modifier.weight(1f)) {
                                            Text(lb.pronouncedOkBtn)
                                        }
                                    }
                                } else {
                                    ex.options.forEach { opt ->
                                        OutlinedButton(
                                            onClick = { onAnswerAdaptive(opt.equals(ex.expectedAnswer, ignoreCase = true)) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(opt)
                                        }
                                    }
                                }
                                uiState.adaptiveAnsweredCorrect?.let { correct ->
                                    Text(
                                        text = if (correct) lb.correctSm2Msg else "${lb.rightAnswerPrefix}: ${ex.expectedAnswer}",
                                        color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Button(onClick = onNextAdaptive, modifier = Modifier.fillMaxWidth()) {
                                        Text(strings.nextBtn)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AiCoachMode.DIALOGUE -> {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearningCurriculum.dialogues.forEach { dlg ->
                            FilterChip(
                                selected = uiState.activeDialogue.id == dlg.id,
                                onClick = { onSelectDialogue(dlg) },
                                label = { Text("${lb.dialoguesText[dlg.id]?.first ?: dlg.title} (${dlg.level.code})") }
                            )
                        }
                    }
                }
                val turn = uiState.activeDialogue.turns.getOrNull(uiState.dialogueTurnIndex)
                if (turn != null) {
                    val partnerLine = turn.partnerLine.text(uiState.targetLang)
                    item {
                        Card(Modifier.fillMaxWidth().animateContentSize()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "${lb.dialoguesText[uiState.activeDialogue.id]?.second ?: uiState.activeDialogue.roleDescription} (${uiState.dialogueTurnIndex + 1}/${uiState.activeDialogue.turns.size})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(partnerLine, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (uiState.dialoguePartnerTranslation.isNotBlank()) {
                                    Text(
                                        "${lb.translationPrefix}: ${uiState.dialoguePartnerTranslation}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onSpeak(partnerLine) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(lb.speakAudioBtn)
                                    }
                                    OutlinedButton(onClick = onTranslateDialogue, enabled = !uiState.isTranslatingDialogue) {
                                        Text(if (uiState.isTranslatingDialogue) "..." else strings.translateBtn)
                                    }
                                }
                                Text("${lb.hintPrefix}: ${turn.hint}", style = MaterialTheme.typography.bodySmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    turn.expectedReplies.forEach { reply ->
                                        val txt = reply.text(uiState.targetLang)
                                        AssistChip(onClick = { onDialogueSelectOption(txt) }, label = { Text(txt) })
                                    }
                                }
                                OutlinedTextField(
                                    value = uiState.dialogueUserInput,
                                    onValueChange = onDialogueInputChange,
                                    label = { Text(lb.yourReplyLabel) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            if (!hasAudioPermission) {
                                                onRequestAudioPermission()
                                            } else if (isListening) {
                                                onStopPronunciation()
                                            } else {
                                                onDialogueSpeak()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .scale(micScale)
                                    ) {
                                        Icon(if (isListening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isListening) strings.stopBtn else strings.speakBtn)
                                    }
                                    Button(
                                        onClick = onEvaluateDialogue,
                                        enabled = uiState.dialogueUserInput.isNotBlank(),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(strings.checkBtn)
                                    }
                                }
                                uiState.dialogueEvaluation?.let { eval ->
                                    PronunciationResultCard(eval, lb)
                                    Button(onClick = onNextDialogueTurn, modifier = Modifier.fillMaxWidth()) {
                                        Text(lb.nextTurnBtn)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PronunciationResultCard(eval: PronunciationEvaluation, lb: LearnLocalizedBundle) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${lb.accuracyPrefix}: ${eval.accuracyPercent}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (eval.recognizedText.isNotBlank()) {
                Text("${lb.recognizedPrefix}: ${eval.recognizedText}", style = MaterialTheme.typography.bodySmall)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                eval.wordFeedbacks.forEach { fb ->
                    val bg = when (fb.status) {
                        WordMatchStatus.CORRECT -> Color(0xFFD7F2DC)
                        WordMatchStatus.CLOSE -> Color(0xFFFFF1C2)
                        WordMatchStatus.MISSING, WordMatchStatus.EXTRA -> Color(0xFFFFD6D6)
                    }
                    val label = when (fb.status) {
                        WordMatchStatus.CORRECT -> fb.expected
                        WordMatchStatus.CLOSE -> "${fb.expected} (${fb.spoken})"
                        WordMatchStatus.MISSING -> "−${fb.expected}"
                        WordMatchStatus.EXTRA -> "+${fb.spoken}"
                    }
                    Surface(color = bg, shape = MaterialTheme.shapes.small) {
                        Text(
                            text = label,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = Color.Black,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            Text(eval.errorSummary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ProgressTabContent(
    lb: LearnLocalizedBundle,
    quests: List<DailyQuestEntity>,
    achievements: List<AchievementEntity>
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.dailyQuestsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(quests, key = { it.questId }) { q ->
            val targetProgress = (q.currentCount.toFloat() / q.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f)
            val animatedProgress by animateFloatAsState(
                targetValue = targetProgress,
                animationSpec = tween(450),
                label = "questProgress"
            )
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(lb.questsText[q.questId] ?: q.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("${q.currentCount}/${q.targetCount}")
                    }
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Text(strings.achievementsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(achievements, key = { it.id }) { ach ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (ach.isUnlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (ach.isUnlocked) Icons.Default.CheckCircle else Icons.Default.EmojiEvents,
                        contentDescription = null
                    )
                    Column(Modifier.weight(1f)) {
                        Text(lb.achievementsText[ach.id]?.first ?: ach.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(lb.achievementsText[ach.id]?.second ?: ach.description, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${ach.currentCount}/${ach.targetCount}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

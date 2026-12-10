package com.lingua.ai.ui.localization

import com.lingua.ai.data.local.db.DifficultyLevel

data class LearnLocalizedBundle(
    val levelNames: Map<DifficultyLevel, String>,
    val addDictTitle: String,
    val wordPhraseLabel: String,
    val translationFieldLabel: String,
    val noteOptionalLabel: String,
    val searchDictLabel: String,
    val pronunciationHeader: String,
    val expectedPhraseLabel: String,
    val referenceBtn: String,
    val hearingPrefix: String,
    val accuracyPrefix: String,
    val recognizedPrefix: String,
    val adaptiveEmptyHint: String,
    val pickExercisesBtn: String,
    val taskProgressLabel: String,
    val listenBtn: String,
    val hardBtn: String,
    val pronouncedOkBtn: String,
    val correctSm2Msg: String,
    val rightAnswerPrefix: String,
    val hintPrefix: String,
    val translationPrefix: String,
    val yourReplyLabel: String,
    val nextTurnBtn: String,
    val quizHeaderPrefix: String,
    val resultPrefix: String,
    val correctOfFormat: String,
    val backToLessonsBtn: String,
    val questionOfFormat: String,
    val howToTranslateLabel: String,
    val topicPhrasesFormat: String,
    val wordMetaFormat: String,
    val speakAudioBtn: String,
    val lessonsText: Map<String, Pair<String, String>>,
    val dialoguesText: Map<String, Pair<String, String>>,
    val questsText: Map<String, String>,
    val achievementsText: Map<String, Pair<String, String>>
) {
    companion object {
        fun forCode(code: String): LearnLocalizedBundle = when (code) {
            "kk" -> LearnLocalizedBundle(
                levelNames = mapOf(
                    DifficultyLevel.A1 to "A1 • Бастапқы",
                    DifficultyLevel.A2 to "A2 • Негізгі",
                    DifficultyLevel.B1 to "B1 • Орташа",
                    DifficultyLevel.B2 to "B2 • Ортадан жоғары",
                    DifficultyLevel.C1 to "C1 • Жоғары",
                    DifficultyLevel.C2 to "C2 • Еркін меңгеру"
                ),
                addDictTitle = "Жеке сөздікке қосу",
                wordPhraseLabel = "Сөз немесе тіркес (%s)",
                translationFieldLabel = "Аударма (%s)",
                noteOptionalLabel = "Мәтінмән / ескертпе (міндетті емес)",
                searchDictLabel = "Жеке сөздіктен іздеу (%d)",
                pronunciationHeader = "Айтылымды тану және қателерді анықтау",
                expectedPhraseLabel = "Үлгі сөйлем (%s)",
                referenceBtn = "Үлгі",
                hearingPrefix = "Естіп тұрмын",
                accuracyPrefix = "Дәлдік",
                recognizedPrefix = "Танылды",
                adaptiveEmptyHint = "Қателеріңіз бен %s деңгейіне сай жаттығу құру үшін «Жаңарту» батырмасын басыңыз.",
                pickExercisesBtn = "Жаттығу таңдау",
                taskProgressLabel = "Тапсырма",
                listenBtn = "Тыңдау",
                hardBtn = "Қиын",
                pronouncedOkBtn = "Дұрыс айттым",
                correctSm2Msg = "Дұрыс! SM-2 аралығы ұзартылды.",
                rightAnswerPrefix = "Дұрыс жауап",
                hintPrefix = "Кеңес",
                translationPrefix = "Аударма",
                yourReplyLabel = "Сіздің жауабыңыз",
                nextTurnBtn = "Келесі",
                quizHeaderPrefix = "Тест",
                resultPrefix = "Нәтиже",
                correctOfFormat = "Дұрыс жауаптар: %d / %d",
                backToLessonsBtn = "Сабақтар тізіміне",
                questionOfFormat = "Сұрақ %d / %d",
                howToTranslateLabel = "Қалай аударылады:",
                topicPhrasesFormat = "Тақырып: %s • Сөйлемдер: %d",
                wordMetaFormat = "Қайталау: %d • Қате: %d • %s",
                speakAudioBtn = "Дыбыстау",
                lessonsText = mapOf(
                    "lesson_greetings_a1" to ("Танысу және сәлемдесу" to "Сыпайылық сөздері, амандасу және танысу."),
                    "lesson_numbers_a1" to ("Сандар, уақыт және дүкен" to "Баға, дүкендегі қарапайым сұрақтар және есеп."),
                    "lesson_food_a2" to ("Кафе және ұлттық тағам" to "Тағам, сусын тапсырыс беру және сұрау."),
                    "lesson_travel_a2" to ("Қала және саяхат" to "Қалада бағдар алу, көлік және қонақүй."),
                    "lesson_study_b1" to ("Оқу, IT және жұмыс" to "Ойды жеткізу, жобалар мен оқуды талқылау."),
                    "lesson_negotiation_b2" to ("Дәлелдеу және келіссөздер" to "Пікір білдіру, нұсқаларды салыстыру және іскерлік талқылау."),
                    "lesson_academic_c1" to ("Ғылыми және техникалық тіл" to "Күрделі тұжырымдар, деректерді талдау және жоба қорғау."),
                    "lesson_mastery_c2" to ("Еркін сөйлеу және реңктер" to "Мәнерлі оралымдар, идиомалар және мағына реңктері.")
                ),
                dialoguesText = mapOf(
                    "dlg_meet_a1" to ("Алғашқы танысу" to "Сұхбаттасушы амандасып, халіңізді сұрайды."),
                    "dlg_cafe_a2" to ("Кафеде тапсырыс беру" to "Даяшы тапсырысыңызды қабылдайды."),
                    "dlg_project_b1" to ("Жобаны талқылау" to "Әріптесіңіз мобильді қосымшаңыз туралы сұрайды."),
                    "dlg_defense_c1" to ("Жобаны қорғау" to "Сарапшы ЖИ модельдерін құрылғыда іске қосу туралы сұрайды.")
                ),
                questsText = mapOf(
                    "q_words" to "Сөздікке 5 сөз қосу немесе қайталау",
                    "q_lesson" to "1 тақырыптық сабақ өту",
                    "q_speech" to "Айтылымды 3 рет жаттықтыру"
                ),
                achievementsText = mapOf(
                    "ach_first_lesson" to ("Алғашқы қадам" to "1 тақырыптық сабақты аяқтаңыз"),
                    "ach_five_lessons" to ("Ынталы оқушы" to "5 тақырыптық сабақ өтіңіз"),
                    "ach_words_10" to ("Сөздік қор" to "Жеке сөздікке 10 сөз қосыңыз"),
                    "ach_pronunciation" to ("Таза сөйлеу" to "3 сөйлемде 85%+ айтылым бағасын алыңыз"),
                    "ach_dialogue" to ("Диалог шебері" to "Жаттығу диалогын аяқтаңыз")
                )
            )
            "en" -> LearnLocalizedBundle(
                levelNames = mapOf(
                    DifficultyLevel.A1 to "A1 • Beginner",
                    DifficultyLevel.A2 to "A2 • Elementary",
                    DifficultyLevel.B1 to "B1 • Intermediate",
                    DifficultyLevel.B2 to "B2 • Upper-Intermediate",
                    DifficultyLevel.C1 to "C1 • Advanced",
                    DifficultyLevel.C2 to "C2 • Mastery"
                ),
                addDictTitle = "Add to personal dictionary",
                wordPhraseLabel = "Word or phrase (%s)",
                translationFieldLabel = "Translation (%s)",
                noteOptionalLabel = "Context / note (optional)",
                searchDictLabel = "Search personal dictionary (%d)",
                pronunciationHeader = "Pronunciation & error detection",
                expectedPhraseLabel = "Reference phrase (%s)",
                referenceBtn = "Sample",
                hearingPrefix = "Hearing",
                accuracyPrefix = "Accuracy",
                recognizedPrefix = "Recognized",
                adaptiveEmptyHint = "Tap Refresh to build a workout from your mistakes and %s level.",
                pickExercisesBtn = "Build exercises",
                taskProgressLabel = "Task",
                listenBtn = "Listen",
                hardBtn = "Hard",
                pronouncedOkBtn = "Spoke correctly",
                correctSm2Msg = "Correct! SM-2 interval increased.",
                rightAnswerPrefix = "Correct answer",
                hintPrefix = "Hint",
                translationPrefix = "Translation",
                yourReplyLabel = "Your reply",
                nextTurnBtn = "Next",
                quizHeaderPrefix = "Quiz",
                resultPrefix = "Score",
                correctOfFormat = "Correct answers: %d of %d",
                backToLessonsBtn = "Back to lessons",
                questionOfFormat = "Question %d / %d",
                howToTranslateLabel = "How to translate:",
                topicPhrasesFormat = "Topic: %s • Phrases: %d",
                wordMetaFormat = "Reps: %d • Errors: %d • %s",
                speakAudioBtn = "Speak",
                lessonsText = mapOf(
                    "lesson_greetings_a1" to ("Greetings & Introductions" to "Polite phrases, greetings, and introducing yourself."),
                    "lesson_numbers_a1" to ("Numbers, Time & Shopping" to "Prices, simple store questions, and counting."),
                    "lesson_food_a2" to ("Cafe & Cuisine" to "Ordering food, drinks, and asking about dishes."),
                    "lesson_travel_a2" to ("City & Travel" to "Getting around, transport, and hotel check-in."),
                    "lesson_study_b1" to ("Study, IT & Work" to "Expressing ideas, discussing projects and studies."),
                    "lesson_negotiation_b2" to ("Arguments & Negotiations" to "Stating opinions, comparing options, business discussion."),
                    "lesson_academic_c1" to ("Academic & Technical Speech" to "Complex phrasing, data analysis, and project defense."),
                    "lesson_mastery_c2" to ("Fluency & Nuance" to "Idiomatic expressions and subtle shades of meaning.")
                ),
                dialoguesText = mapOf(
                    "dlg_meet_a1" to ("First Meeting" to "A partner greets you and asks how you are."),
                    "dlg_cafe_a2" to ("Ordering at a Cafe" to "A waiter takes your order."),
                    "dlg_project_b1" to ("Project Discussion" to "A colleague asks about your mobile app."),
                    "dlg_defense_c1" to ("Project Defense" to "An expert asks why you run AI models on-device.")
                ),
                questsText = mapOf(
                    "q_words" to "Add or review 5 words",
                    "q_lesson" to "Complete 1 thematic lesson",
                    "q_speech" to "Practice pronunciation 3 times"
                ),
                achievementsText = mapOf(
                    "ach_first_lesson" to ("First Step" to "Complete 1 thematic lesson"),
                    "ach_five_lessons" to ("Diligent Learner" to "Complete 5 thematic lessons"),
                    "ach_words_10" to ("Vocabulary Builder" to "Add 10 words to personal dictionary"),
                    "ach_pronunciation" to ("Clear Speech" to "Score 85%+ on 3 pronunciation checks"),
                    "ach_dialogue" to ("Dialogue Master" to "Complete a training dialogue")
                )
            )
            "fr" -> LearnLocalizedBundle(
                levelNames = mapOf(
                    DifficultyLevel.A1 to "A1 • Débutant", DifficultyLevel.A2 to "A2 • Élémentaire",
                    DifficultyLevel.B1 to "B1 • Intermédiaire", DifficultyLevel.B2 to "B2 • Avancé",
                    DifficultyLevel.C1 to "C1 • Autonome", DifficultyLevel.C2 to "C2 • Maîtrise"
                ),
                addDictTitle = "Ajouter au dictionnaire personnel",
                wordPhraseLabel = "Mot ou phrase (%s)", translationFieldLabel = "Traduction (%s)",
                noteOptionalLabel = "Contexte / note (optionnel)", searchDictLabel = "Rechercher (%d)",
                pronunciationHeader = "Prononciation et détection d'erreurs",
                expectedPhraseLabel = "Phrase modèle (%s)", referenceBtn = "Modèle",
                hearingPrefix = "Écouté", accuracyPrefix = "Précision", recognizedPrefix = "Reconnu",
                adaptiveEmptyHint = "Appuyez sur Actualiser pour créer une séance (%s).",
                pickExercisesBtn = "Générer des exercices", taskProgressLabel = "Exercice",
                listenBtn = "Écouter", hardBtn = "Difficile", pronouncedOkBtn = "Bien prononcé",
                correctSm2Msg = "Exact ! Intervalle SM-2 augmenté.", rightAnswerPrefix = "Bonne réponse",
                hintPrefix = "Indice", translationPrefix = "Traduction", yourReplyLabel = "Votre réponse",
                nextTurnBtn = "Suivant", quizHeaderPrefix = "Quiz", resultPrefix = "Résultat",
                correctOfFormat = "Réponses correctes : %d sur %d", backToLessonsBtn = "Aux leçons",
                questionOfFormat = "Question %d / %d", howToTranslateLabel = "Comment traduire :",
                topicPhrasesFormat = "Thème : %s • Phrases : %d", wordMetaFormat = "Rép : %d • Erreurs : %d • %s",
                speakAudioBtn = "Lire",
                lessonsText = mapOf(
                    "lesson_greetings_a1" to ("Salutations" to "Formules de politesse et présentations."),
                    "lesson_numbers_a1" to ("Nombres et achats" to "Prix et questions simples en magasin."),
                    "lesson_food_a2" to ("Café et cuisine" to "Commander des plats et boissons."),
                    "lesson_travel_a2" to ("Ville et voyage" to "Orientation, transport et hôtel."),
                    "lesson_study_b1" to ("Études, IT et travail" to "Présenter un projet et discuter."),
                    "lesson_negotiation_b2" to ("Argumentation" to "Exprimer son avis et comparer."),
                    "lesson_academic_c1" to ("Discours technique" to "Analyse et soutenance de projet."),
                    "lesson_mastery_c2" to ("Maîtrise et nuances" to "Expressions idiomatiques et style.")
                ),
                dialoguesText = mapOf(
                    "dlg_meet_a1" to ("Première rencontre" to "Votre interlocuteur vous salue."),
                    "dlg_cafe_a2" to ("Au café" to "Le serveur prend votre commande."),
                    "dlg_project_b1" to ("Discussion projet" to "Un collègue s'intéresse à votre app."),
                    "dlg_defense_c1" to ("Soutenance" to "Un expert pose une question sur l'IA locale.")
                ),
                questsText = mapOf("q_words" to "Ajouter ou réviser 5 mots", "q_lesson" to "Terminer 1 leçon", "q_speech" to "Pratiquer la prononciation 3 fois"),
                achievementsText = mapOf(
                    "ach_first_lesson" to ("Premier pas" to "Terminez 1 leçon"),
                    "ach_five_lessons" to ("Élève assidu" to "Terminez 5 leçons"),
                    "ach_words_10" to ("Vocabulaire" to "Ajoutez 10 mots au dictionnaire"),
                    "ach_pronunciation" to ("Voix claire" to "85%+ sur 3 phrases"),
                    "ach_dialogue" to ("Maître du dialogue" to "Terminez un dialogue")
                )
            )
            "es" -> LearnLocalizedBundle(
                levelNames = mapOf(
                    DifficultyLevel.A1 to "A1 • Inicial", DifficultyLevel.A2 to "A2 • Básico",
                    DifficultyLevel.B1 to "B1 • Intermedio", DifficultyLevel.B2 to "B2 • Intermedio alto",
                    DifficultyLevel.C1 to "C1 • Avanzado", DifficultyLevel.C2 to "C2 • Maestría"
                ),
                addDictTitle = "Añadir al diccionario personal",
                wordPhraseLabel = "Palabra o frase (%s)", translationFieldLabel = "Traducción (%s)",
                noteOptionalLabel = "Contexto / nota (opcional)", searchDictLabel = "Buscar en diccionario (%d)",
                pronunciationHeader = "Pronunciación y detección de errores",
                expectedPhraseLabel = "Frase modelo (%s)", referenceBtn = "Modelo",
                hearingPrefix = "Escuchando", accuracyPrefix = "Precisión", recognizedPrefix = "Reconocido",
                adaptiveEmptyHint = "Pulsa Actualizar para crear ejercicios de tu nivel %s.",
                pickExercisesBtn = "Crear ejercicios", taskProgressLabel = "Ejercicio",
                listenBtn = "Escuchar", hardBtn = "Difícil", pronouncedOkBtn = "Bien pronunciado",
                correctSm2Msg = "¡Correcto! Intervalo SM-2 aumentado.", rightAnswerPrefix = "Respuesta correcta",
                hintPrefix = "Pista", translationPrefix = "Traducción", yourReplyLabel = "Tu respuesta",
                nextTurnBtn = "Siguiente", quizHeaderPrefix = "Test", resultPrefix = "Resultado",
                correctOfFormat = "Aciertos: %d de %d", backToLessonsBtn = "Volver a lecciones",
                questionOfFormat = "Pregunta %d / %d", howToTranslateLabel = "¿Cómo se traduce?",
                topicPhrasesFormat = "Tema: %s • Frases: %d", wordMetaFormat = "Rep: %d • Errores: %d • %s",
                speakAudioBtn = "Escuchar",
                lessonsText = mapOf(
                    "lesson_greetings_a1" to ("Saludos y presentación" to "Frases básicas de cortesía."),
                    "lesson_numbers_a1" to ("Números y compras" to "Precios y preguntas en tienda."),
                    "lesson_food_a2" to ("Café y comida" to "Pedir platos y bebidas."),
                    "lesson_travel_a2" to ("Ciudad y viajes" to "Transporte, dirección y hotel."),
                    "lesson_study_b1" to ("Estudio, IT y trabajo" to "Hablar de proyectos."),
                    "lesson_negotiation_b2" to ("Argumentación" to "Opiniones y negociación."),
                    "lesson_academic_c1" to ("Discurso técnico" to "Análisis y defensa de proyecto."),
                    "lesson_mastery_c2" to ("Dominio y matices" to "Modismos y precisión.")
                ),
                dialoguesText = mapOf(
                    "dlg_meet_a1" to ("Primer encuentro" to "Alguien te saluda y pregunta cómo estás."),
                    "dlg_cafe_a2" to ("En el café" to "El camarero toma tu pedido."),
                    "dlg_project_b1" to ("Sobre el proyecto" to "Un colega pregunta por tu app."),
                    "dlg_defense_c1" to ("Defensa" to "Un experto pregunta por IA local.")
                ),
                questsText = mapOf("q_words" to "Añadir o repasar 5 palabras", "q_lesson" to "Completar 1 lección", "q_speech" to "Practicar pronunciación 3 veces"),
                achievementsText = mapOf(
                    "ach_first_lesson" to ("Primer paso" to "Completa 1 lección"),
                    "ach_five_lessons" to ("Buen estudiante" to "Completa 5 lecciones"),
                    "ach_words_10" to ("Vocabulario" to "Añade 10 palabras"),
                    "ach_pronunciation" to ("Voz clara" to "85%+ en 3 frases"),
                    "ach_dialogue" to ("Maestro de diálogo" to "Completa un diálogo")
                )
            )
            "zh" -> LearnLocalizedBundle(
                levelNames = mapOf(
                    DifficultyLevel.A1 to "A1 • 入门", DifficultyLevel.A2 to "A2 • 基础",
                    DifficultyLevel.B1 to "B1 • 中级", DifficultyLevel.B2 to "B2 • 中高级",
                    DifficultyLevel.C1 to "C1 • 高级", DifficultyLevel.C2 to "C2 • 精通"
                ),
                addDictTitle = "添加到个人词典",
                wordPhraseLabel = "单词或短语 (%s)", translationFieldLabel = "翻译 (%s)",
                noteOptionalLabel = "语境/备注（可选）", searchDictLabel = "搜索个人词典 (%d)",
                pronunciationHeader = "发音识别与纠错",
                expectedPhraseLabel = "标准例句 (%s)", referenceBtn = "范例",
                hearingPrefix = "正在识别", accuracyPrefix = "准确度", recognizedPrefix = "识别结果",
                adaptiveEmptyHint = "点击刷新，根据您的错题和 %s 级别生成练习。",
                pickExercisesBtn = "生成练习", taskProgressLabel = "练习",
                listenBtn = "听读", hardBtn = "较难", pronouncedOkBtn = "发音正确",
                correctSm2Msg = "正确！SM-2 复习间隔已延长。", rightAnswerPrefix = "正确答案",
                hintPrefix = "提示", translationPrefix = "翻译", yourReplyLabel = "你的回答",
                nextTurnBtn = "下一步", quizHeaderPrefix = "测验", resultPrefix = "成绩",
                correctOfFormat = "答对 %d / %d 题", backToLessonsBtn = "返回课程列表",
                questionOfFormat = "第 %d / %d 题", howToTranslateLabel = "如何翻译：",
                topicPhrasesFormat = "主题: %s • 例句: %d", wordMetaFormat = "复习: %d • 错误: %d • %s",
                speakAudioBtn = "朗读",
                lessonsText = mapOf(
                    "lesson_greetings_a1" to ("问候与介绍" to "礼貌用语与自我介绍。"),
                    "lesson_numbers_a1" to ("数字与购物" to "价格与商店日常问答。"),
                    "lesson_food_a2" to ("餐厅点餐" to "点菜、饮品与口味沟通。"),
                    "lesson_travel_a2" to ("城市与旅行" to "问路、交通与酒店入住。"),
                    "lesson_study_b1" to ("学习、IT 与工作" to "讨论项目与表达想法。"),
                    "lesson_negotiation_b2" to ("论证与谈判" to "表达观点与方案对比。"),
                    "lesson_academic_c1" to ("学术与技术表达" to "数据分析与项目答辩。"),
                    "lesson_mastery_c2" to ("母语级表达" to "地道惯用语与语境细微差别。")
                ),
                dialoguesText = mapOf(
                    "dlg_meet_a1" to ("初次见面" to "对方问候并询问你的近况。"),
                    "dlg_cafe_a2" to ("咖啡馆点单" to "服务员为你点餐。"),
                    "dlg_project_b1" to ("项目交流" to "同事询问你的移动应用。"),
                    "dlg_defense_c1" to ("项目答辩" to "专家询问本地运行 AI 的优势。")
                ),
                questsText = mapOf("q_words" to "添加或复习 5 个词", "q_lesson" to "完成 1 节主题课", "q_speech" to "练习发音 3 次"),
                achievementsText = mapOf(
                    "ach_first_lesson" to ("第一步" to "完成 1 节主题课"),
                    "ach_five_lessons" to ("勤奋学习" to "完成 5 节主题课"),
                    "ach_words_10" to ("词汇积累" to "添加 10 个词到词典"),
                    "ach_pronunciation" to ("标准发音" to "3 次发音达到 85%+"),
                    "ach_dialogue" to ("对话达人" to "完成 1 次对话训练")
                )
            )
            "ar" -> LearnLocalizedBundle(
                levelNames = mapOf(
                    DifficultyLevel.A1 to "A1 • مبتدئ", DifficultyLevel.A2 to "A2 • أساسي",
                    DifficultyLevel.B1 to "B1 • متوسط", DifficultyLevel.B2 to "B2 • فوق المتوسط",
                    DifficultyLevel.C1 to "C1 • متقدم", DifficultyLevel.C2 to "C2 • إتقان"
                ),
                addDictTitle = "إضافة إلى القاموس الشخصي",
                wordPhraseLabel = "كلمة أو عبارة (%s)", translationFieldLabel = "الترجمة (%s)",
                noteOptionalLabel = "سياق / ملاحظة (اختياري)", searchDictLabel = "البحث في القاموس (%d)",
                pronunciationHeader = "تقييم النطق واكتشاف الأخطاء",
                expectedPhraseLabel = "العبارة المرجعية (%s)", referenceBtn = "نموذج",
                hearingPrefix = "أسمع", accuracyPrefix = "الدقة", recognizedPrefix = "المُتعرف عليه",
                adaptiveEmptyHint = "اضغط تحديث لإنشاء تمارين حسب أخطائك ومستوى %s.",
                pickExercisesBtn = "إنشاء تمارين", taskProgressLabel = "تمرين",
                listenBtn = "استماع", hardBtn = "صعب", pronouncedOkBtn = "نطقتها بشكل صحيح",
                correctSm2Msg = "صحيح! تم تمديد فترة SM-2.", rightAnswerPrefix = "الإجابة الصحيحة",
                hintPrefix = "تلميح", translationPrefix = "الترجمة", yourReplyLabel = "إجابتك",
                nextTurnBtn = "التالي", quizHeaderPrefix = "اختبار", resultPrefix = "النتيجة",
                correctOfFormat = "الإجابات الصحيحة: %d من %d", backToLessonsBtn = "العودة للدروس",
                questionOfFormat = "سؤال %d / %d", howToTranslateLabel = "كيف تترجم:",
                topicPhrasesFormat = "الموضوع: %s • العبارات: %d", wordMetaFormat = "تكرار: %d • أخطاء: %d • %s",
                speakAudioBtn = "نطق",
                lessonsText = mapOf(
                    "lesson_greetings_a1" to ("التحية والتعارف" to "عبارات المجاملة والتعارف الأساسية."),
                    "lesson_numbers_a1" to ("الأرقام والتسوق" to "الأسعار والأسئلة البسيطة في المتجر."),
                    "lesson_food_a2" to ("المقهى والطعام" to "طلب الطعام والمشروبات."),
                    "lesson_travel_a2" to ("المدينة والسفر" to "الاتجاهات والمواصلات والفندق."),
                    "lesson_study_b1" to ("الدراسة والعمل" to "مناقشة المشاريع والتعبير عن الأفكار."),
                    "lesson_negotiation_b2" to ("المناقشة والإقناع" to "إبداء الرأي ومقارنة الحلول."),
                    "lesson_academic_c1" to ("الخطاب العلمي والتقني" to "تحليل البيانات والدفاع عن المشروع."),
                    "lesson_mastery_c2" to ("الإتقان والدقة" to "التعابير الاصطلاحية ودقة المعنى.")
                ),
                dialoguesText = mapOf(
                    "dlg_meet_a1" to ("التعارف الأول" to "يحيك الطرف الآخر ويسأل عن حالك."),
                    "dlg_cafe_a2" to ("في المقهى" to "النادل يأخذ طلبك."),
                    "dlg_project_b1" to ("مناقشة المشروع" to "زميل يسأل عن تطبيقك."),
                    "dlg_defense_c1" to ("مناقشة علمية" to "خبير يسأل عن تشغيل الذكاء محلياً.")
                ),
                questsText = mapOf("q_words" to "إضافة أو مراجعة 5 كلمات", "q_lesson" to "إكمال درس واحد", "q_speech" to "التدرب على النطق 3 مرات"),
                achievementsText = mapOf(
                    "ach_first_lesson" to ("الخطوة الأولى" to "أكمل درساً واحداً"),
                    "ach_five_lessons" to ("متعلم مجتهد" to "أكمل 5 دروس"),
                    "ach_words_10" to ("حصيلة لغوية" to "أضف 10 كلمات للقاموس"),
                    "ach_pronunciation" to ("نطق واضح" to "حقق 85%+ في 3 عبارات"),
                    "ach_dialogue" to ("بطل الحوار" to "أكمل حواراً تدريبياً")
                )
            )
            else -> LearnLocalizedBundle(
                levelNames = DifficultyLevel.entries.associateWith { it.title },
                addDictTitle = "Добавить в личный словарь",
                wordPhraseLabel = "Слово или фраза (%s)",
                translationFieldLabel = "Перевод (%s)",
                noteOptionalLabel = "Контекст / заметка (необязательно)",
                searchDictLabel = "Поиск по личному словарю (%d)",
                pronunciationHeader = "Распознавание произношения и ошибок",
                expectedPhraseLabel = "Эталонная фраза (%s)",
                referenceBtn = "Эталон",
                hearingPrefix = "Слышу",
                accuracyPrefix = "Точность",
                recognizedPrefix = "Распознано",
                adaptiveEmptyHint = "Нажмите «Обновить», чтобы подобрать тренировку по вашим ошибкам и уровню %s.",
                pickExercisesBtn = "Подобрать упражнения",
                taskProgressLabel = "Задание",
                listenBtn = "Прослушать",
                hardBtn = "Сложно",
                pronouncedOkBtn = "Произнёс верно",
                correctSm2Msg = "Верно! Интервал SM-2 увеличен.",
                rightAnswerPrefix = "Правильно",
                hintPrefix = "Подсказка",
                translationPrefix = "Перевод",
                yourReplyLabel = "Ваш ответ",
                nextTurnBtn = "Дальше",
                quizHeaderPrefix = "Тест",
                resultPrefix = "Результат",
                correctOfFormat = "Верных ответов: %d из %d",
                backToLessonsBtn = "К списку уроков",
                questionOfFormat = "Вопрос %d / %d",
                howToTranslateLabel = "Как переводится:",
                topicPhrasesFormat = "Тема: %s • Фраз: %d",
                wordMetaFormat = "Повтор: %d • Ошибок: %d • %s",
                speakAudioBtn = "Озвучить",
                lessonsText = emptyMap(),
                dialoguesText = emptyMap(),
                questsText = emptyMap(),
                achievementsText = emptyMap()
            )
        }
    }
}
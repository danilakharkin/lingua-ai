package com.lingua.ai.domain

import com.lingua.ai.data.local.db.DifficultyLevel

data class LessonPhrase(
    val id: String,
    val phraseByLang: Map<String, String>,
    val transcriptionByLang: Map<String, String> = emptyMap(),
    val note: String = ""
) {
    fun text(langCode: String): String = phraseByLang[langCode] ?: phraseByLang["en"] ?: ""
    fun transcription(langCode: String): String = transcriptionByLang[langCode] ?: ""
}

data class LessonQuizQuestion(
    val id: String,
    val promptPhrase: LessonPhrase,
    val distractors: List<LessonPhrase>
)

data class ThematicLesson(
    val id: String,
    val title: String,
    val topic: String,
    val level: DifficultyLevel,
    val description: String,
    val phrases: List<LessonPhrase>
) {
    fun buildQuiz(sourceLang: String, targetLang: String): List<LessonQuizQuestion> {
        if (phrases.size < 2) return emptyList()
        return phrases.mapIndexed { idx, target ->
            val others = phrases.filterIndexed { i, _ -> i != idx }.shuffled().take(3)
            LessonQuizQuestion(
                id = "${id}_q$idx",
                promptPhrase = target,
                distractors = others
            )
        }
    }
}

data class DialogueTurnTemplate(
    val id: String,
    val partnerLine: LessonPhrase,
    val expectedReplies: List<LessonPhrase>,
    val hint: String
)

data class TrainingDialogueScenario(
    val id: String,
    val title: String,
    val topic: String,
    val level: DifficultyLevel,
    val roleDescription: String,
    val turns: List<DialogueTurnTemplate>
)

object LearningCurriculum {

    val lessons: List<ThematicLesson> = listOf(
        ThematicLesson(
            id = "lesson_greetings_a1",
            title = "Знакомство и приветствия",
            topic = "Общение",
            level = DifficultyLevel.A1,
            description = "Базовые фразы вежливости, приветствия и знакомство.",
            phrases = listOf(
                LessonPhrase(
                    id = "gr_1",
                    phraseByLang = mapOf(
                        "kk" to "Сәлеметсіз бе",
                        "ru" to "Здравствуйте",
                        "en" to "Hello",
                        "fr" to "Bonjour",
                        "es" to "Hola",
                        "zh" to "你好",
                        "ar" to "مرحبا"
                    ),
                    transcriptionByLang = mapOf("kk" to "сә-ле-мет-сіз бе", "en" to "хе-лоу", "zh" to "ни хао")
                ),
                LessonPhrase(
                    id = "gr_2",
                    phraseByLang = mapOf(
                        "kk" to "Қалыңыз қалай",
                        "ru" to "Как ваши дела",
                        "en" to "How are you",
                        "fr" to "Comment allez-vous",
                        "es" to "Cómo estás",
                        "zh" to "你好吗",
                        "ar" to "كيف حالك"
                    ),
                    transcriptionByLang = mapOf("kk" to "қа-лы-ңыз қа-лай", "en" to "хау ар ю")
                ),
                LessonPhrase(
                    id = "gr_3",
                    phraseByLang = mapOf(
                        "kk" to "Менің атым Данил",
                        "ru" to "Меня зовут Данил",
                        "en" to "My name is Danil",
                        "fr" to "Je m'appelle Danil",
                        "es" to "Me llamo Danil",
                        "zh" to "我叫达尼尔",
                        "ar" to "اسمي دانيل"
                    )
                ),
                LessonPhrase(
                    id = "gr_4",
                    phraseByLang = mapOf(
                        "kk" to "Көп рақмет",
                        "ru" to "Большое спасибо",
                        "en" to "Thank you very much",
                        "fr" to "Merci beaucoup",
                        "es" to "Muchas gracias",
                        "zh" to "非常感谢",
                        "ar" to "شكرا جزيلا"
                    )
                ),
                LessonPhrase(
                    id = "gr_5",
                    phraseByLang = mapOf(
                        "kk" to "Сау болыңыз",
                        "ru" to "До свидания",
                        "en" to "Goodbye",
                        "fr" to "Au revoir",
                        "es" to "Adiós",
                        "zh" to "再见",
                        "ar" to "مع السلامة"
                    )
                )
            )
        ),
        ThematicLesson(
            id = "lesson_numbers_a1",
            title = "Числа, время и магазин",
            topic = "Покупки",
            level = DifficultyLevel.A1,
            description = "Цены, простые вопросы в магазине и счёт.",
            phrases = listOf(
                LessonPhrase(
                    id = "num_1",
                    phraseByLang = mapOf(
                        "kk" to "Бұл қанша тұрады",
                        "ru" to "Сколько это стоит",
                        "en" to "How much does this cost",
                        "fr" to "Combien ça coûte",
                        "es" to "Cuánto cuesta esto",
                        "zh" to "这个多少钱",
                        "ar" to "كم سعر هذا"
                    )
                ),
                LessonPhrase(
                    id = "num_2",
                    phraseByLang = mapOf(
                        "kk" to "Маған көмек керек",
                        "ru" to "Мне нужна помощь",
                        "en" to "I need help",
                        "fr" to "J'ai besoin d'aide",
                        "es" to "Necesito ayuda",
                        "zh" to "我需要帮助",
                        "ar" to "أحتاج إلى مساعدة"
                    )
                ),
                LessonPhrase(
                    id = "num_3",
                    phraseByLang = mapOf(
                        "kk" to "Бүгін сағат неше",
                        "ru" to "Который сейчас час",
                        "en" to "What time is it",
                        "fr" to "Quelle heure est-il",
                        "es" to "Qué hora es",
                        "zh" to "现在几点了",
                        "ar" to "كم الساعة الآن"
                    )
                ),
                LessonPhrase(
                    id = "num_4",
                    phraseByLang = mapOf(
                        "kk" to "Картамен төлеуге бола ма",
                        "ru" to "Можно оплатить картой",
                        "en" to "Can I pay by card",
                        "fr" to "Puis-je payer par carte",
                        "es" to "Puedo pagar con tarjeta",
                        "zh" to "可以刷卡吗",
                        "ar" to "هل يمكنني الدفع بالبطاقة"
                    )
                )
            )
        ),
        ThematicLesson(
            id = "lesson_food_a2",
            title = "Кафе и национальная кухня",
            topic = "Еда",
            level = DifficultyLevel.A2,
            description = "Заказ еды, напитков и уточнение состава блюд.",
            phrases = listOf(
                LessonPhrase(
                    id = "fd_1",
                    phraseByLang = mapOf(
                        "kk" to "Мәзірді беріңізші",
                        "ru" to "Дайте пожалуйста меню",
                        "en" to "Please give me the menu",
                        "fr" to "Donnez-moi le menu s'il vous plaît",
                        "es" to "Deme el menú por favor",
                        "zh" to "请给我菜单",
                        "ar" to "أعطني القائمة من فضلك"
                    )
                ),
                LessonPhrase(
                    id = "fd_2",
                    phraseByLang = mapOf(
                        "kk" to "Бір кесе шай әкеліңізші",
                        "ru" to "Принесите пожалуйста чашку чая",
                        "en" to "Please bring a cup of tea",
                        "fr" to "Apportez une tasse de thé s'il vous plaît",
                        "es" to "Tráigame una taza de té por favor",
                        "zh" to "请来一杯茶",
                        "ar" to "أحضر لي كوب شاي من فضلك"
                    )
                ),
                LessonPhrase(
                    id = "fd_3",
                    phraseByLang = mapOf(
                        "kk" to "Тағам өте дәмді екен",
                        "ru" to "Еда очень вкусная",
                        "en" to "The food is very delicious",
                        "fr" to "La nourriture est délicieuse",
                        "es" to "La comida está muy deliciosa",
                        "zh" to "食物非常好吃",
                        "ar" to "الطعام لذيذ جدا"
                    )
                ),
                LessonPhrase(
                    id = "fd_4",
                    phraseByLang = mapOf(
                        "kk" to "Есепшотты әкеліңізші",
                        "ru" to "Принесите пожалуйста счёт",
                        "en" to "Please bring the bill",
                        "fr" to "L'addition s'il vous plaît",
                        "es" to "La cuenta por favor",
                        "zh" to "请结账",
                        "ar" to "الحساب من فضلك"
                    )
                )
            )
        ),
        ThematicLesson(
            id = "lesson_travel_a2",
            title = "Город и путешествия",
            topic = "Путешествия",
            level = DifficultyLevel.A2,
            description = "Ориентирование в городе, транспорт и отель.",
            phrases = listOf(
                LessonPhrase(
                    id = "tr_1",
                    phraseByLang = mapOf(
                        "kk" to "Вокзал қай жерде орналасқан",
                        "ru" to "Где находится вокзал",
                        "en" to "Where is the train station",
                        "fr" to "Où est la gare",
                        "es" to "Dónde está la estación de tren",
                        "zh" to "火车站在哪里",
                        "ar" to "أين محطة القطار"
                    )
                ),
                LessonPhrase(
                    id = "tr_2",
                    phraseByLang = mapOf(
                        "kk" to "Мен бөлме брондадым",
                        "ru" to "Я забронировал номер",
                        "en" to "I booked a room",
                        "fr" to "J'ai réservé une chambre",
                        "es" to "He reservado una habitación",
                        "zh" to "我预订了房间",
                        "ar" to "لقد حجزت غرفة"
                    )
                ),
                LessonPhrase(
                    id = "tr_3",
                    phraseByLang = mapOf(
                        "kk" to "Әуежайға қалай баруға болады",
                        "ru" to "Как добраться до аэропорта",
                        "en" to "How can I get to the airport",
                        "fr" to "Comment aller à l'aéroport",
                        "es" to "Cómo llegar al aeropuerto",
                        "zh" to "怎么去机场",
                        "ar" to "كيف أصل إلى المطار"
                    )
                ),
                LessonPhrase(
                    id = "tr_4",
                    phraseByLang = mapOf(
                        "kk" to "Осы жерде тоқтаңызшы",
                        "ru" to "Остановите пожалуйста здесь",
                        "en" to "Please stop here",
                        "fr" to "Arrêtez-vous ici s'il vous plaît",
                        "es" to "Pare aquí por favor",
                        "zh" to "请在这里停一下",
                        "ar" to "توقف هنا من فضلك"
                    )
                )
            )
        ),
        ThematicLesson(
            id = "lesson_study_b1",
            title = "Учёба, IT и работа",
            topic = "Образование",
            level = DifficultyLevel.B1,
            description = "Выражение мыслей, обсуждение проектов и учёбы.",
            phrases = listOf(
                LessonPhrase(
                    id = "st_1",
                    phraseByLang = mapOf(
                        "kk" to "Мен жаңа жоба жасап жатырмын",
                        "ru" to "Я разрабатываю новый проект",
                        "en" to "I am developing a new project",
                        "fr" to "Je développe un nouveau projet",
                        "es" to "Estoy desarrollando un nuevo proyecto",
                        "zh" to "我正在开发一个新项目",
                        "ar" to "أنا أطور مشروعا جديدا"
                    )
                ),
                LessonPhrase(
                    id = "st_2",
                    phraseByLang = mapOf(
                        "kk" to "Қайталап айта аласыз ба",
                        "ru" to "Можете повторить ещё раз",
                        "en" to "Could you repeat that please",
                        "fr" to "Pouvez-vous répéter s'il vous plaît",
                        "es" to "Puede repetir por favor",
                        "zh" to "请再说一遍好吗",
                        "ar" to "هل يمكنك التكرار من فضلك"
                    )
                ),
                LessonPhrase(
                    id = "st_3",
                    phraseByLang = mapOf(
                        "kk" to "Маған бұл тақырып қызық",
                        "ru" to "Мне интересна эта тема",
                        "en" to "I am interested in this topic",
                        "fr" to "Ce sujet m'intéresse",
                        "es" to "Me interesa este tema",
                        "zh" to "我对这个话题很感兴趣",
                        "ar" to "أنا مهتم بهذا الموضوع"
                    )
                ),
                LessonPhrase(
                    id = "st_4",
                    phraseByLang = mapOf(
                        "kk" to "Ертең кездесуге келісеміз бе",
                        "ru" to "Договоримся о встрече завтра",
                        "en" to "Shall we arrange a meeting tomorrow",
                        "fr" to "Pouvons-nous nous voir demain",
                        "es" to "Quedamos mañana",
                        "zh" to "我们明天见面吧",
                        "ar" to "هل نلتقي غدا"
                    )
                )
            )
                ),
        ThematicLesson(
            id = "lesson_negotiation_b2",
            title = "Аргументация и переговоры",
            topic = "Коммуникация",
            level = DifficultyLevel.B2,
            description = "Выражение мнения, сравнение вариантов и деловое обсуждение.",
            phrases = listOf(
                LessonPhrase(
                    id = "b2_1",
                    phraseByLang = mapOf(
                        "kk" to "Менің ойымша, бұл шешім тиімдірек",
                        "ru" to "По моему мнению, это решение эффективнее",
                        "en" to "In my opinion, this solution is more effective",
                        "fr" to "À mon avis, cette solution est plus efficace",
                        "es" to "En mi opinión, esta solución es más eficaz",
                        "zh" to "在我看来，这个方案更有效",
                        "ar" to "في رأيي هذا الحل أكثر فعالية"
                    )
                ),
                LessonPhrase(
                    id = "b2_2",
                    phraseByLang = mapOf(
                        "kk" to "Осы мәселені егжей-тегжейлі талқылайық",
                        "ru" to "Давайте обсудим этот вопрос подробнее",
                        "en" to "Let us discuss this issue in more detail",
                        "fr" to "Discutons de cette question plus en détail",
                        "es" to "Analicemos este tema con más detalle",
                        "zh" to "让我们更详细地讨论这个问题",
                        "ar" to "دعونا نناقش هذه المسألة بمزيد من التفصيل"
                    )
                ),
                LessonPhrase(
                    id = "b2_3",
                    phraseByLang = mapOf(
                        "kk" to "Бір жағынан бұл тиімді, екінші жағынан тәуекел бар",
                        "ru" to "С одной стороны это выгодно, с другой стороны есть риск",
                        "en" to "On one hand it is beneficial, on the other hand there is a risk",
                        "fr" to "D'un côté c'est avantageux, de l'autre il y a un risque",
                        "es" to "Por un lado es beneficioso, por otro lado hay riesgo",
                        "zh" to "一方面这很有利，另一方面存在风险",
                        "ar" to "من ناحية هذا مفيد ومن ناحية أخرى هناك مخاطرة"
                    )
                ),
                LessonPhrase(
                    id = "b2_4",
                    phraseByLang = mapOf(
                        "kk" to "Қорытындылай келе, ортақ келісімге келдік",
                        "ru" to "Подводя итог, мы пришли к общему соглашению",
                        "en" to "To summarize, we reached a mutual agreement",
                        "fr" to "En résumé, nous sommes parvenus à un accord",
                        "es" to "En resumen, llegamos a un acuerdo mutuo",
                        "zh" to "总而言之，我们达成了共识",
                        "ar" to "خلاصة القول، توصلنا إلى اتفاق مشترك"
                    )
                )
            )
        ),
        ThematicLesson(
            id = "lesson_academic_c1",
            title = "Научная и техническая речь",
            topic = "Наука и ИИ",
            level = DifficultyLevel.C1,
            description = "Сложные формулировки, анализ данных и презентация проектов.",
            phrases = listOf(
                LessonPhrase(
                    id = "c1_1",
                    phraseByLang = mapOf(
                        "kk" to "Жүйе шектеулі жады жағдайында оңтайландырылған",
                        "ru" to "Система оптимизирована для работы в условиях ограниченной памяти",
                        "en" to "The system is optimized to operate under memory constraints",
                        "fr" to "Le système est optimisé pour fonctionner sous contrainte mémoire",
                        "es" to "El sistema está optimizado para operar con memoria limitada",
                        "zh" to "该系统针对内存受限环境进行了优化",
                        "ar" to "تم تحسين النظام للعمل في ظل قيود الذاكرة"
                    )
                ),
                LessonPhrase(
                    id = "c1_2",
                    phraseByLang = mapOf(
                        "kk" to "Зерттеу нәтижелері алгоритмнің дәлдігін растайды",
                        "ru" to "Результаты исследования подтверждают точность алгоритма",
                        "en" to "The research findings confirm the accuracy of the algorithm",
                        "fr" to "Les résultats de la recherche confirment la précision de l'algorithme",
                        "es" to "Los resultados de la investigación confirman la precisión del algoritmo",
                        "zh" to "研究结果证实了该算法的准确性",
                        "ar" to "تؤكد نتائج البحث دقة الخوارزمية"
                    )
                ),
                LessonPhrase(
                    id = "c1_3",
                    phraseByLang = mapOf(
                        "kk" to "Деректерді жергілікті өңдеу құпиялылықты арттырады",
                        "ru" to "Локальная обработка данных повышает уровень конфиденциальности",
                        "en" to "Local data processing enhances user privacy",
                        "fr" to "Le traitement local des données renforce la confidentialité",
                        "es" to "El procesamiento local de datos mejora la privacidad",
                        "zh" to "本地数据处理提高了隐私安全性",
                        "ar" to "تعزز المعالجة المحلية للبيانات خصوصية المستخدم"
                    )
                )
            )
        ),
        ThematicLesson(
            id = "lesson_mastery_c2",
            title = "Свободное владение и нюансы",
            topic = "Риторика",
            level = DifficultyLevel.C2,
            description = "Выразительные обороты, идиомы и точная передача оттенков смысла.",
            phrases = listOf(
                LessonPhrase(
                    id = "c2_1",
                    phraseByLang = mapOf(
                        "kk" to "Көзге көрінбейтін ұсақ-түйектен үлкен нәтиже құралады",
                        "ru" to "Из незаметных на первый взгляд деталей складывается большой результат",
                        "en" to "Subtle details that go unnoticed at first ultimately shape the outcome",
                        "fr" to "Des détails subtils finissent par façonner le résultat final",
                        "es" to "Los detalles sutiles terminan definiendo el resultado final",
                        "zh" to "起初不起眼的细节最终决定了整体成果",
                        "ar" to "التفاصيل الدقيقة هي التي تصنع الفارق في النتيجة النهائية"
                    )
                ),
                LessonPhrase(
                    id = "c2_2",
                    phraseByLang = mapOf(
                        "kk" to "Сөздің астарын түсіну үшін мәнмәтінді ескеру қажет",
                        "ru" to "Чтобы уловить подтекст, необходимо учитывать контекст",
                        "en" to "Capturing the nuance requires careful attention to context",
                        "fr" to "Saisir la nuance exige une attention particulière au contexte",
                        "es" to "Captar el matiz requiere prestar atención al contexto",
                        "zh" to "领会言外之意需要结合语境仔细推敲",
                        "ar" to "فهم المعنى الضمني يتطلب الانتباه الدقيق للسياق"
                    )
                ),
                LessonPhrase(
                    id = "c2_3",
                    phraseByLang = mapOf(
                        "kk" to "Бұл тәсіл теория мен тәжірибенің арасын сәтті байланыстырады",
                        "ru" to "Данный подход органично объединяет теорию с практикой",
                        "en" to "This approach seamlessly bridges theory and real-world practice",
                        "fr" to "Cette approche relie harmonieusement la théorie à la pratique",
                        "es" to "Este enfoque conecta de forma natural la teoría con la práctica",
                        "zh" to "这种方法将理论与实际应用无缝结合",
                        "ar" to "يربط هذا النهج بين النظرية والتطبيق العملي بسلاسة"
                    )
                )
            )
        )
    )

    val dialogues: List<TrainingDialogueScenario> = listOf(
        TrainingDialogueScenario(
            id = "dlg_meet_a1",
            title = "Первое знакомство",
            topic = "Общение",
            level = DifficultyLevel.A1,
            roleDescription = "Собеседник здоровается с вами и спрашивает, как ваши дела.",
            turns = listOf(
                DialogueTurnTemplate(
                    id = "d1_t1",
                    partnerLine = LessonPhrase(
                        id = "d1_p1",
                        phraseByLang = mapOf(
                            "kk" to "Сәлеметсіз бе! Қалыңыз қалай?",
                            "ru" to "Здравствуйте! Как ваши дела?",
                            "en" to "Hello! How are you?",
                            "fr" to "Bonjour ! Comment allez-vous ?",
                            "es" to "¡Hola! ¿Cómo estás?",
                            "zh" to "你好！你好吗？",
                            "ar" to "مرحبا! كيف حالك؟"
                        )
                    ),
                    expectedReplies = listOf(
                        LessonPhrase(
                            id = "d1_r1",
                            phraseByLang = mapOf(
                                "kk" to "Жақсы рақмет",
                                "ru" to "Хорошо спасибо",
                                "en" to "I am fine thank you",
                                "fr" to "Je vais bien merci",
                                "es" to "Estoy bien gracias",
                                "zh" to "我很好谢谢",
                                "ar" to "أنا بخير شكرا"
                            )
                        ),
                        LessonPhrase(
                            id = "d1_r1b",
                            phraseByLang = mapOf(
                                "kk" to "Сәлем бәрі жақсы",
                                "ru" to "Привет всё хорошо",
                                "en" to "Hi everything is good",
                                "fr" to "Salut tout va bien",
                                "es" to "Hola todo bien",
                                "zh" to "你好一切都好",
                                "ar" to "أهلا كل شيء بخير"
                            )
                        )
                    ),
                    hint = "Поздоровайтесь в ответ и скажите, что всё хорошо."
                ),
                DialogueTurnTemplate(
                    id = "d1_t2",
                    partnerLine = LessonPhrase(
                        id = "d1_p2",
                        phraseByLang = mapOf(
                            "kk" to "Сіз қай елден келдіңіз?",
                            "ru" to "Откуда вы приехали?",
                            "en" to "Where are you from?",
                            "fr" to "D'où venez-vous ?",
                            "es" to "¿De dónde eres?",
                            "zh" to "你从哪里来？",
                            "ar" to "من أين أنت؟"
                        )
                    ),
                    expectedReplies = listOf(
                        LessonPhrase(
                            id = "d1_r2",
                            phraseByLang = mapOf(
                                "kk" to "Мен Қазақстаннанмын",
                                "ru" to "Я из Казахстана",
                                "en" to "I am from Kazakhstan",
                                "fr" to "Je viens du Kazakhstan",
                                "es" to "Soy de Kazajistán",
                                "zh" to "我来自哈萨克斯坦",
                                "ar" to "أنا من كازاخستان"
                            )
                        )
                    ),
                    hint = "Ответьте, откуда вы."
                )
            )
        ),
        TrainingDialogueScenario(
            id = "dlg_cafe_a2",
            title = "Заказ в кафе",
            topic = "Еда",
            level = DifficultyLevel.A2,
            roleDescription = "Официант принимает у вас заказ в кафе.",
            turns = listOf(
                DialogueTurnTemplate(
                    id = "d2_t1",
                    partnerLine = LessonPhrase(
                        id = "d2_p1",
                        phraseByLang = mapOf(
                            "kk" to "Қош келдіңіз! Не ішесіз?",
                            "ru" to "Добро пожаловать! Что будете пить?",
                            "en" to "Welcome! What would you like to drink?",
                            "fr" to "Bienvenue ! Que voulez-vous boire ?",
                            "es" to "¡Bienvenido! ¿Qué desea beber?",
                            "zh" to "欢迎！您想喝点什么？",
                            "ar" to "أهلا بك! ماذا تحب أن تشرب؟"
                        )
                    ),
                    expectedReplies = listOf(
                        LessonPhrase(
                            id = "d2_r1",
                            phraseByLang = mapOf(
                                "kk" to "Бір кесе шай беріңізші",
                                "ru" to "Дайте пожалуйста чашку чая",
                                "en" to "Please give me a cup of tea",
                                "fr" to "Une tasse de thé s'il vous plaît",
                                "es" to "Una taza de té por favor",
                                "zh" to "请给我一杯茶",
                                "ar" to "كوب شاي من فضلك"
                            )
                        )
                    ),
                    hint = "Попросите чашку чая."
                ),
                DialogueTurnTemplate(
                    id = "d2_t2",
                    partnerLine = LessonPhrase(
                        id = "d2_p2",
                        phraseByLang = mapOf(
                            "kk" to "Тағы бірдеңе керек пе?",
                            "ru" to "Что-нибудь ещё нужно?",
                            "en" to "Anything else?",
                            "fr" to "Autre chose ?",
                            "es" to "¿Algo más?",
                            "zh" to "还需要别的吗？",
                            "ar" to "هل تريد شيئا آخر؟"
                        )
                    ),
                    expectedReplies = listOf(
                        LessonPhrase(
                            id = "d2_r2",
                            phraseByLang = mapOf(
                                "kk" to "Жоқ рақмет есепшотты әкеліңізші",
                                "ru" to "Нет спасибо принесите счёт",
                                "en" to "No thank you bring the bill",
                                "fr" to "Non merci l'addition s'il vous plaît",
                                "es" to "No gracias la cuenta por favor",
                                "zh" to "不用谢谢请结账",
                                "ar" to "لا شكرا أحضر الحساب"
                            )
                        )
                    ),
                    hint = "Поблагодарите и попросите счёт."
                )
            )
        ),
        TrainingDialogueScenario(
            id = "dlg_project_b1",
            title = "Обсуждение проекта",
            topic = "Работа и учёба",
            level = DifficultyLevel.B1,
            roleDescription = "Коллега интересуется вашим мобильным приложением.",
            turns = listOf(
                DialogueTurnTemplate(
                    id = "d3_t1",
                    partnerLine = LessonPhrase(
                        id = "d3_p1",
                        phraseByLang = mapOf(
                            "kk" to "Қандай жоба жасап жатырсыз?",
                            "ru" to "Какой проект вы разрабатываете?",
                            "en" to "What project are you developing?",
                            "fr" to "Quel projet développez-vous ?",
                            "es" to "¿Qué proyecto estás desarrollando?",
                            "zh" to "你在开发什么项目？",
                            "ar" to "ما المشروع الذي تطوره؟"
                        )
                    ),
                    expectedReplies = listOf(
                        LessonPhrase(
                            id = "d3_r1",
                            phraseByLang = mapOf(
                                "kk" to "Мен офлайн аудармашы жасап жатырмын",
                                "ru" to "Я разрабатываю офлайн переводчик",
                                "en" to "I am developing an offline translator",
                                "fr" to "Je développe un traducteur hors ligne",
                                "es" to "Estoy desarrollando un traductor sin conexión",
                                "zh" to "我正在开发一个离线翻译器",
                                "ar" to "أنا أطور مترجما بدون إنترنت"
                            )
                        )
                    ),
                    hint = "Расскажите, что разрабатываете офлайн-переводчик."
                )
            )
                ),
        TrainingDialogueScenario(
            id = "dlg_defense_c1",
            title = "Защита проекта",
            topic = "Наука и ИИ",
            level = DifficultyLevel.C1,
            roleDescription = "Эксперт спрашивает, зачем переносить модели ИИ на само устройство.",
            turns = listOf(
                DialogueTurnTemplate(
                    id = "d4_t1",
                    partnerLine = LessonPhrase(
                        id = "d4_p1",
                        phraseByLang = mapOf(
                            "kk" to "Нейрожелілерді смартфонда іске қосудың басты артықшылығы неде?",
                            "ru" to "В чём главное преимущество запуска нейросетей на смартфоне?",
                            "en" to "What is the main advantage of running neural networks on a smartphone?",
                            "fr" to "Quel est le principal avantage d'exécuter des réseaux de neurones sur smartphone ?",
                            "es" to "¿Cuál es la principal ventaja de ejecutar redes neuronales en el móvil?",
                            "zh" to "在智能手机上运行神经网络的主要优势是什么？",
                            "ar" to "ما هي الميزة الرئيسية لتشغيل الشبكات العصبية على الهاتف؟"
                        )
                    ),
                    expectedReplies = listOf(
                        LessonPhrase(
                            id = "d4_r1",
                            phraseByLang = mapOf(
                                "kk" to "Интернетсіз жұмыс істейді және деректер құпия сақталады",
                                "ru" to "Работает без интернета и сохраняет конфиденциальность данных",
                                "en" to "It works without internet and preserves data privacy",
                                "fr" to "Cela fonctionne sans internet et préserve la confidentialité",
                                "es" to "Funciona sin internet y protege la privacidad de los datos",
                                "zh" to "它无需联网即可运行并保护数据隐私",
                                "ar" to "يعمل بدون إنترنت ويحافظ على خصوصية البيانات"
                            )
                        )
                    ),
                    hint = "Упомяните автономность (без интернета) и приватность данных."
                )
            )
        )
    )
}
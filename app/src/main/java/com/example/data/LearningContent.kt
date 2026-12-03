package com.example.data

data class VocabItem(
    val word: String,
    val emoji: String,
    val level: String,
    val example: String,
    val malayalam: String
)

data class MicroLesson(
    val id: String,
    val level: String,
    val title: String,
    val emoji: String,
    val phraseToHear: String,
    val malayalamHint: String,
    val usePrompt: String,
    val gameQuestion: String,
    val gameOptions: List<String>,
    val gameAnswerIndex: Int
)

data class GrammarPattern(
    val id: String,
    val level: String,
    val title: String,
    val oneLineTip: String,
    val malayalamTip: String,
    val examples: List<String>,
    val promptToCreate: String
)

data class DialogueLine(
    val speaker: String,
    val isUserTurn: Boolean,
    val text: String,
    val malayalamHint: String
)

data class StoryDialogue(
    val id: String,
    val title: String,
    val emoji: String,
    val level: String,
    val userRole: String,
    val partnerRole: String,
    val lines: List<DialogueLine>
)

data class InterviewScenario(
    val id: String,
    val title: String,
    val emoji: String,
    val description: String,
    val malayalamHint: String,
    val isHard: Boolean = false
)

data class PlacementQuestion(
    val prompt: String,
    val spokenAudio: String,
    val options: List<String>,
    val correctIndex: Int,
    val levelWeight: String
)

object LearningContent {
    val levels = listOf("A1", "A2", "B1", "B2", "C1")

    fun nextLevel(current: String): String? {
        val idx = levels.indexOf(current)
        return if (idx in 0 until levels.lastIndex) levels[idx + 1] else null
    }

    val pictureVocabulary = listOf(
        VocabItem("Greeting", "👋", "A1", "Hello! How are you doing today?", "അഭിവാദ്യം (ഹലോ / സുഖമാണോ)"),
        VocabItem("Appointment", "📅", "A1", "I have a doctor appointment at 10 AM.", "അപ്പോയിന്റ്മെന്റ് / കൂടിക്കാഴ്ച"),
        VocabItem("Delicious", "🍲", "A1", "This homemade meal is very delicious.", "വളരെ രുചികരമായ"),
        VocabItem("Receipt", "🧾", "A2", "Could I please have the receipt?", "രസീത് / ബിൽ"),
        VocabItem("Prescription", "💊", "A2", "The doctor gave me a prescription for fever.", "ഡോക്ടറുടെ മരുന്ന് കുറിപ്പടി"),
        VocabItem("Luggage", "🧳", "A2", "Please place your luggage on the scale.", "യാത്രാ ബാഗുകൾ / ലഗേജ്"),
        VocabItem("Reliable", "🤝", "B1", "She is a reliable colleague at work.", "വിശ്വസിക്കാവുന്ന / ആശ്രയിക്കാവുന്ന"),
        VocabItem("Schedule", "⏰", "B1", "Let us check tomorrow's work schedule.", "സമയക്രമം / ഷെഡ്യൂൾ"),
        VocabItem("Commute", "🚆", "B1", "My daily commute takes thirty minutes.", "ദൈനംദിന യാത്ര"),
        VocabItem("Sustainable", "🌱", "B2", "Solar power is a sustainable energy source.", "സുസ്ഥിരമായ"),
        VocabItem("Negotiate", "💬", "B2", "We need to negotiate a fair deadline.", "ചർച്ച ചെയ്ത് തീരുമാനിക്കുക"),
        VocabItem("Resilient", "💪", "C1", "Communities remain resilient during change.", "പ്രതിസന്ധികളെ അതിജീവിക്കുന്ന"),
        VocabItem("Eloquent", "🎙️", "C1", "Her eloquent speech inspired everyone.", "മനോഹരമായി സംസാരിക്കുന്ന")
    )

    val microLessons = listOf(
        MicroLesson(
            id = "ml_a1_1",
            level = "A1",
            title = "Polite Coffee Order",
            emoji = "☕",
            phraseToHear = "Could I have a warm cup of tea, please?",
            malayalamHint = "ദയവായി ഒരു കപ്പ് ചൂട് ചായ തരാമോ?",
            usePrompt = "Say how you would politely ask for water at a café.",
            gameQuestion = "Which word makes a request polite?",
            gameOptions = listOf("Give me", "Could I have", "Want now"),
            gameAnswerIndex = 1
        ),
        MicroLesson(
            id = "ml_a2_1",
            level = "A2",
            title = "At the Doctor's Clinic",
            emoji = "🩺",
            phraseToHear = "I have had a mild headache since yesterday morning.",
            malayalamHint = "ഇന്നലെ രാവിലെ മുതൽ എനിക്ക് ചെറിയ തലവേദനയുണ്ട്.",
            usePrompt = "Tell the doctor aloud how long you have felt tired.",
            gameQuestion = "Pick the natural phrase for duration:",
            gameOptions = listOf("since yesterday", "from yesterday ago", "during yesterday"),
            gameAnswerIndex = 0
        ),
        MicroLesson(
            id = "ml_b1_1",
            level = "B1",
            title = "Sharing an Opinion",
            emoji = "💡",
            phraseToHear = "From my perspective, remote work improves focus.",
            malayalamHint = "എന്റെ കാഴ്ചപ്പാടിൽ, വീട്ടിലിരുന്ന് ജോലി ചെയ്യുന്നത് ഏകാഗ്രത കൂട്ടുന്നു.",
            usePrompt = "Share your own opinion aloud about online learning.",
            gameQuestion = "Which phrase introduces an opinion politely?",
            gameOptions = listOf("From my perspective", "Listen to me", "You must know"),
            gameAnswerIndex = 0
        ),
        MicroLesson(
            id = "ml_b2_1",
            level = "B2",
            title = "Handling Disagreements",
            emoji = "🤝",
            phraseToHear = "I see your point; however, we should check the budget first.",
            malayalamHint = "നിങ്ങൾ പറയുന്നത് എനിക്ക് മനസ്സിലാകുന്നു; എങ്കിലും നമുക്ക് ആദ്യം ബജറ്റ് നോക്കാം.",
            usePrompt = "Politely disagree with working late tonight using 'I see your point, however...'",
            gameQuestion = "Choose the best connector for polite contrast:",
            gameOptions = listOf("however", "therefore", "moreover"),
            gameAnswerIndex = 0
        ),
        MicroLesson(
            id = "ml_c1_1",
            level = "C1",
            title = "Academic Emphasis",
            emoji = "🎓",
            phraseToHear = "Not only does exercise boost mood, but it also sharpens memory.",
            malayalamHint = "വ്യായാമം മനസ്സിന് സന്തോഷം നൽകുക മാത്രമല്ല, ഓർമ്മശക്തി കൂട്ടുകയും ചെയ്യുന്നു.",
            usePrompt = "Make a 'Not only does..., but it also...' sentence about reading.",
            gameQuestion = "Complete: 'Not only ___ reading fun, but it also builds vocabulary.'",
            gameOptions = listOf("is", "are", "does"),
            gameAnswerIndex = 0
        )
    )

    val grammarPatterns = listOf(
        GrammarPattern(
            id = "gp_1",
            level = "A1",
            title = "Pattern: 'I would like to...'",
            oneLineTip = "Use 'I would like to + action' whenever you politely say what you want.",
            malayalamTip = "'എനിക്ക് ... ചെയ്യാൻ ആഗ്രഹമുണ്ട് / താല്പര്യമുണ്ട്' എന്ന് മാന്യമായി പറയാൻ ഇത് ഉപയോഗിക്കാം.",
            examples = listOf(
                "I would like to book a table for two.",
                "I would like to improve my English speaking.",
                "I would like to check my flight time."
            ),
            promptToCreate = "Make your own sentence aloud starting with 'I would like to...'"
        ),
        GrammarPattern(
            id = "gp_2",
            level = "A2",
            title = "Pattern: 'I have been + -ing'",
            oneLineTip = "Use 'I have been + verb-ing' for things you started earlier and still do.",
            malayalamTip = "കുറച്ചു കാലം മുമ്പ് തുടങ്ങി ഇപ്പോഴും തുടരുന്ന കാര്യങ്ങൾ പറയാൻ ഉപയോഗിക്കുന്നു.",
            examples = listOf(
                "I have been practicing English every morning.",
                "I have been living in Kochi for three years.",
                "I have been working as a nurse since 2021."
            ),
            promptToCreate = "Tell us something you have been doing recently using 'I have been...'"
        ),
        GrammarPattern(
            id = "gp_3",
            level = "B1",
            title = "Pattern: 'If I had..., I would...'",
            oneLineTip = "Use 'If I had + noun, I would + verb' to imagine a different present.",
            malayalamTip = "ഒരു കാര്യം ഉണ്ടായിരുന്നെങ്കിൽ ഞാൻ ഇങ്ങനെ ചെയ്യുമായിരുന്നു എന്ന് ഭാവനയിൽ പറയാൻ.",
            examples = listOf(
                "If I had more free time, I would read every night.",
                "If I had a quiet room, I would record podcasts.",
                "If I had the chance, I would study abroad."
            ),
            promptToCreate = "Say aloud what you would do if you had an extra hour each day."
        )
    )

    val storyDialogues = listOf(
        StoryDialogue(
            id = "story_cafe",
            title = "Ordering Breakfast at a Café",
            emoji = "🥐",
            level = "A1",
            userRole = "Customer (You)",
            partnerRole = "Barista",
            lines = listOf(
                DialogueLine("Barista", false, "Good morning! Welcome to Sunny Café. What can I get for you today?", "സുപ്രഭാതം! ഇന്ന് നിങ്ങൾക്ക് എന്താണ് വേണ്ടത്?"),
                DialogueLine("You", true, "Good morning! Could I have a masala tea and a warm sandwich, please?", "ഒരു മസാല ചായയും ചൂടുള്ള സാൻഡ്‌വിച്ചും തരാമോ?"),
                DialogueLine("Barista", false, "Of course! Would you like to eat here or take away?", "തീർച്ചയായും! ഇവിടെ ഇരുന്ന് കഴിക്കാനാണോ അതോ കൊണ്ടുപോകാനാണോ?"),
                DialogueLine("You", true, "I will eat here, thank you. How much is that?", "ഞാൻ ഇവിടെ ഇരുന്ന് കഴിക്കാം. എത്ര രൂപയായി?")
            )
        ),
        StoryDialogue(
            id = "story_clinic",
            title = "Visiting the Family Clinic",
            emoji = "🏥",
            level = "A2",
            userRole = "Patient (You)",
            partnerRole = "Doctor",
            lines = listOf(
                DialogueLine("Doctor", false, "Hello! Please have a seat. What brings you in today?", "ഹലോ! ദയവായി ഇരിക്കൂ. ഇന്ന് എന്താണ് അസുഖം?"),
                DialogueLine("You", true, "Thank you, doctor. I have had a sore throat and a mild fever since yesterday.", "ഇന്നലെ മുതൽ എനിക്ക് തൊണ്ടവേദനയും ചെറിയ പനിയും ഉണ്ട്."),
                DialogueLine("Doctor", false, "I see. Are you allergic to any medication?", "ശരി. നിങ്ങൾക്ക് ഏതെങ്കിലും മരുന്നിനോട് അലർജി ഉണ്ടോ?"),
                DialogueLine("You", true, "No, I do not have any allergies. Should I take this after meals?", "ഇല്ല, അലർജി ഒന്നുമില്ല. മരുന്ന് ഭക്ഷണത്തിന് ശേഷമാണോ കഴിക്കേണ്ടത്?")
            )
        ),
        StoryDialogue(
            id = "story_team",
            title = "Morning Team Stand-up",
            emoji = "💻",
            level = "B1",
            userRole = "Team Member (You)",
            partnerRole = "Project Lead",
            lines = listOf(
                DialogueLine("Lead", false, "Hi! How is the client report progressing this week?", "ഹായ്! ഈ ആഴ്ച ക്ലയന്റ് റിപ്പോർട്ട് എവിടെ വരെ ആയി?"),
                DialogueLine("You", true, "I completed the data charts yesterday, and today I am finalizing the summary.", "ഇന്നലെ ഡാറ്റ ചാർട്ടുകൾ പൂർത്തിയാക്കി, ഇന്ന് സമ്മറി തയ്യാറാക്കുകയാണ്."),
                DialogueLine("Lead", false, "Great work. Do you need any support before Friday's review?", "നല്ലത്. വെള്ളിയാഴ്ചയ്ക്ക് മുമ്പ് എന്തെങ്കിലും സഹായം ആവശ്യമുണ്ടോ?"),
                DialogueLine("You", true, "If someone could proofread the final draft tomorrow afternoon, that would really help.", "നാളെ ഉച്ചയ്ക്ക് ശേഷം ആരെങ്കിലും ഡ്രാഫ്റ്റ് ഒന്ന് പരിശോധിച്ചാൽ വലിയ സഹായമാകും.")
            )
        )
    )

    val shadowingSentences = listOf(
        "I am practicing my English pronunciation for five minutes every day.",
        "Could you please repeat that a little more slowly?",
        "Technology has transformed how people communicate across borders.",
        "Although the journey was tiring, the scenery made it worthwhile."
    )

    val interviewScenarios = listOf(
        InterviewScenario("everyday", "Everyday Situations", "🛒", "Bank, doctor, shop & daily conversations", "ബാങ്ക്, ഡോക്ടർ, കട എന്നിവിടങ്ങളിലെ സംസാരം", isHard = false),
        InterviewScenario("general", "General Job Interview", "💼", "Strengths, teamwork, goals & work habits", "ജോലി അഭിമുഖത്തിലെ സാധാരണ ചോദ്യങ്ങൾ", isHard = false),
        InterviewScenario("ielts", "IELTS Speaking (Part 1/2/3)", "🎯", "Hometown, cue card & abstract follow-ups", "IELTS സ്പീക്കിംഗ് പ്രാക്ടീസ്", isHard = false),
        InterviewScenario("hospital", "Hospital / Nursing Interview", "🩺", "Patient care, triage & clinical empathy", "നഴ്സിംഗ് / ഹോസ്പിറ്റൽ ഇന്റർവ്യൂ", isHard = true),
        InterviewScenario("it", "IT Job Interview", "💻", "Projects, problem solving & system design", "ഐടി ജോലി അഭിമുഖം", isHard = true),
        InterviewScenario("visa", "Visa / Embassy Interview", "🛂", "Travel purpose, ties home & clarity", "വിസ / എംബസി അഭിമുഖം", isHard = true),
        InterviewScenario("university", "University Admission", "🎓", "Course choice, goals & academic readiness", "യൂണിവേഴ്സിറ്റി അഡ്മിഷൻ അഭിമുഖം", isHard = true)
    )

    val placementQuestions = listOf(
        PlacementQuestion(
            prompt = "Listen and pick the polite greeting:",
            spokenAudio = "Good morning! How are you today?",
            options = listOf("I am fine, thank you.", "Yes, yesterday.", "Blue color."),
            correctIndex = 0,
            levelWeight = "A1"
        ),
        PlacementQuestion(
            prompt = "Choose the natural reply when shopping:",
            spokenAudio = "Excuse me, how much does this jacket cost?",
            options = listOf("It costs forty dollars.", "I am walking home.", "Monday morning."),
            correctIndex = 0,
            levelWeight = "A2"
        ),
        PlacementQuestion(
            prompt = "Pick the best sentence for past experience:",
            spokenAudio = "Have you ever worked in a hospital before?",
            options = listOf("Yes, I have worked there for two years.", "Yes, I am working tomorrow.", "No, I will went there."),
            correctIndex = 0,
            levelWeight = "B1"
        ),
        PlacementQuestion(
            prompt = "Choose the formal connector:",
            spokenAudio = "Public transport reduces traffic; furthermore, it lowers pollution.",
            options = listOf("furthermore", "despite of", "because so"),
            correctIndex = 0,
            levelWeight = "B2"
        ),
        PlacementQuestion(
            prompt = "Pick the natural C1 inversion sentence:",
            spokenAudio = "Seldom have I seen such dedication from a student.",
            options = listOf("Seldom have I seen such dedication.", "Seldom I have seen such dedication.", "Seldom did I saw such dedication."),
            correctIndex = 0,
            levelWeight = "C1"
        )
    )

    val sayItDrills = listOf(
        SayItDrillItem(
            id = "ml_en_1",
            level = "A1",
            grammarPattern = "I can",
            malayalamSentence = "എനിക്ക് നീന്താൻ കഴിയും.",
            englishSentence = "I can swim.",
            blankSentence = "I ___ swim.",
            blankOptions = listOf("can", "am", "is", "do"),
            correctOptionIndex = 0,
            topicHint = "Talking about abilities"
        ),
        SayItDrillItem(
            id = "ml_en_2",
            level = "A1",
            grammarPattern = "Present continuous",
            malayalamSentence = "ഞാൻ പോകുകയാണ്.",
            englishSentence = "I am going.",
            blankSentence = "I ___ going.",
            blankOptions = listOf("am", "is", "can", "will"),
            correctOptionIndex = 0,
            topicHint = "Action happening right now"
        ),
        SayItDrillItem(
            id = "ml_en_3",
            level = "A1",
            grammarPattern = "I am going to",
            malayalamSentence = "ഞാൻ നാളെ പഠിക്കാൻ പോവുകയാണ്.",
            englishSentence = "I am going to study tomorrow.",
            blankSentence = "I am ___ to study tomorrow.",
            blankOptions = listOf("go", "going", "will", "want"),
            correctOptionIndex = 1,
            topicHint = "Planned future action"
        ),
        SayItDrillItem(
            id = "ml_en_4",
            level = "A1",
            grammarPattern = "I will",
            malayalamSentence = "ഞാൻ നിങ്ങളെ ഉടൻ വിളിക്കാം.",
            englishSentence = "I will call you soon.",
            blankSentence = "I ___ call you soon.",
            blankOptions = listOf("will", "am", "have", "did"),
            correctOptionIndex = 0,
            topicHint = "Promising or deciding right now"
        ),
        SayItDrillItem(
            id = "ml_en_5",
            level = "A1",
            grammarPattern = "I have",
            malayalamSentence = "എനിക്ക് ഇന്ന് ഒരു മീറ്റിംഗ് ഉണ്ട്.",
            englishSentence = "I have a meeting today.",
            blankSentence = "I ___ a meeting today.",
            blankOptions = listOf("am", "have", "do", "can"),
            correctOptionIndex = 1,
            topicHint = "Scheduled event or possession"
        ),
        SayItDrillItem(
            id = "ml_en_6",
            level = "A2",
            grammarPattern = "I want to",
            malayalamSentence = "എനിക്ക് ഇംഗ്ലീഷ് നന്നായി സംസാരിക്കാൻ ആഗ്രഹമുണ്ട്.",
            englishSentence = "I want to speak English well.",
            blankSentence = "I ___ to speak English well.",
            blankOptions = listOf("want", "can", "going", "am"),
            correctOptionIndex = 0,
            topicHint = "Expressing a personal wish"
        ),
        SayItDrillItem(
            id = "ml_en_7",
            level = "A2",
            grammarPattern = "I need to",
            malayalamSentence = "എനിക്ക് ഇന്ന് കുറച്ച് വിശ്രമിക്കേണ്ടതുണ്ട്.",
            englishSentence = "I need to rest a little today.",
            blankSentence = "I ___ to rest a little today.",
            blankOptions = listOf("need", "will", "have been", "must to"),
            correctOptionIndex = 0,
            topicHint = "Expressing necessity"
        ),
        SayItDrillItem(
            id = "ml_en_8",
            level = "A2",
            grammarPattern = "Question forms",
            malayalamSentence = "നിങ്ങൾ എവിടെയാണ് താമസിക്കുന്നത്?",
            englishSentence = "Where do you live?",
            blankSentence = "Where ___ you live?",
            blankOptions = listOf("are", "do", "is", "can"),
            correctOptionIndex = 1,
            topicHint = "Asking about someone's home"
        ),
        SayItDrillItem(
            id = "ml_en_9",
            level = "B1",
            grammarPattern = "Past tense",
            malayalamSentence = "ഞാൻ ഇന്നലെ രാത്രി ഒരു പുതിയ പുസ്തകം വായിച്ചു.",
            englishSentence = "I read a new book last night.",
            blankSentence = "I ___ a new book last night.",
            blankOptions = listOf("read", "reading", "will read", "am read"),
            correctOptionIndex = 0,
            topicHint = "Completed past action"
        ),
        SayItDrillItem(
            id = "ml_en_10",
            level = "B1",
            grammarPattern = "Everyday phrases",
            malayalamSentence = "ദയവായി അത് ഒരിക്കൽ കൂടി പറയാമോ?",
            englishSentence = "Could you please say that again?",
            blankSentence = "___ you please say that again?",
            blankOptions = listOf("Could", "Are", "Have", "Did"),
            correctOptionIndex = 0,
            topicHint = "Polite everyday clarification"
        ),
        SayItDrillItem(
            id = "ml_en_11",
            level = "B2",
            grammarPattern = "IELTS: In my opinion",
            malayalamSentence = "എന്റെ അഭിപ്രായത്തിൽ, സ്ഥിരമായ പരിശീലനമാണ് ഏറ്റവും പ്രധാനം.",
            englishSentence = "In my opinion, consistent practice is the most important factor.",
            blankSentence = "In my ___, consistent practice is the most important factor.",
            blankOptions = listOf("opinion", "thinking", "mind", "speak"),
            correctOptionIndex = 0,
            topicHint = "IELTS Part 3 opinion framing"
        ),
        SayItDrillItem(
            id = "ml_en_12",
            level = "B2",
            grammarPattern = "IELTS: It depends on",
            malayalamSentence = "അത് ആളുകളുടെ ദൈനംദിന ജീവിതശൈലിയെയും മുൻഗണനകളെയും ആശ്രയിച്ചിരിക്കുന്നു.",
            englishSentence = "It depends on people's daily lifestyle and priorities.",
            blankSentence = "It ___ on people's daily lifestyle and priorities.",
            blankOptions = listOf("depends", "depending", "relies of", "decides"),
            correctOptionIndex = 0,
            topicHint = "Balanced IELTS answer structure"
        )
    )

    fun defaultFlashcards(): List<FlashcardEntity> = pictureVocabulary.mapIndexed { idx, v ->
        FlashcardEntity(
            id = "fc_$idx",
            word = v.word,
            emoji = v.emoji,
            level = v.level,
            exampleSentence = v.example,
            malayalamMeaning = v.malayalam
        )
    }
}

data class SayItDrillItem(
    val id: String,
    val level: String,
    val grammarPattern: String,
    val malayalamSentence: String,
    val englishSentence: String,
    val blankSentence: String,
    val blankOptions: List<String>,
    val correctOptionIndex: Int,
    val topicHint: String
)

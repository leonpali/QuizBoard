package projects.kotlin.quizabfahrt.model

typealias QuestionContent = Content<EQuestionTypes>

typealias AnswerContent = Content<EAnswerTypes>

data class Question(val content: QuestionContent, val answer: AnswerContent, val settings: QuestionSettings) {

    val points: Int get() = settings[QuestionSetting.Points]

    val input: EInputTypes get() = settings[QuestionSetting.Input]

    init {
        input.requireFields(content.values.keys, "die Eingabe")
        requireCompanion("Eingabe", input) { it.input }
        requireCompanion("Antwort", answer.type) { it.answer }
    }

    private fun <T : KeyedType> requireCompanion(kind: String, actual: T, companionOf: (EQuestionTypes) -> T?) {
        val required = companionOf(content.type)
        if (required != null && actual != required) {
            throw ContentException("Der Fragetyp „${content.type.label}“ braucht die $kind „${required.label}“")
        }
        val reservedFor = EQuestionTypes.entries.filter { companionOf(it) == actual }
        if (reservedFor.isNotEmpty() && content.type !in reservedFor) {
            throw ContentException("Die $kind „${actual.label}“ geht nur mit dem Fragetyp ${reservedFor.joinToString { "„${it.label}“" }}")
        }
    }

    fun getTypeKey(): String = content.type.key

    fun getTypeLabel(): String = content.type.label

    fun getAnswerTypeKey(): String = answer.type.key

    fun getPenalty(): Int = points / 2

    fun getInputLabel(): String = input.label

    fun hasInputValues(): Boolean = input.takesValue

    fun getValue(key: String): String? = content.getValue(key)

    fun getList(key: String): List<String> = content.getList(key)

    fun getAnswerValue(key: String): String? = answer.getValue(key)

    fun getSummary(): String = content.getSummary()

    fun getAnswerSummary(): String = answer.getSummary()

    fun getFiles(): List<String> = content.getFiles() + answer.getFiles()
}

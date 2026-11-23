package projects.kotlin.quizabfahrt.model

enum class EInputTypes(
    override val key: String,
    override val label: String,
    val maxLength: Int = 0,
    override val fields: Set<ContentField> = emptySet(),
    val oncePerPlayer: Boolean = true,
) : UsesFields {
    BUZZER("buzzer", "Buzzer"),
    TEXT("text", "Texteingabe", maxLength = 100),
    SORT("sort", "Sortieren", fields = setOf(ContentField.TEXT, ContentField.START), oncePerPlayer = false) {
        override val takesValue = true
        override fun startRound(question: Question): InputRound = SortRound(question)
    };

    open val takesValue: Boolean get() = maxLength > 0

    open fun startRound(question: Question): InputRound = SimpleRound(this, question)

    // Returns the value to store, or null if it isn't a valid answer to this question
    open fun readValue(value: String, question: Question): String? = value.trim().take(maxLength).takeIf { it.isNotEmpty() }

    // Sent to the participants' phones, so it must never contain the answer
    open fun getPlayerData(question: Question): Map<String, Any?> = emptyMap()

    companion object {
        val DEFAULT = BUZZER
    }
}

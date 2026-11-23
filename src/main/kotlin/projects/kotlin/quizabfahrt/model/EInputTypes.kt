package projects.kotlin.quizabfahrt.model

enum class EInputTypes(
    override val key: String,
    override val label: String,
    val maxLength: Int = 0,
    override val fields: Set<ContentField> = emptySet(),
) : UsesFields {
    BUZZER("buzzer", "Buzzer") {
        override fun startRound(question: Question) = BuzzRound()
    },
    TEXT("text", "Texteingabe", maxLength = 100) {
        override fun startRound(question: Question) = ValueRound { it.trim().take(maxLength).ifEmpty { null } }
    },
    SORT("sort", "Sortieren", fields = setOf(ContentField.TEXT, ContentField.START)) {
        override fun startRound(question: Question) = SortRound(question)
    };

    abstract fun startRound(question: Question): InputRound

    companion object {
        val DEFAULT = BUZZER
    }
}

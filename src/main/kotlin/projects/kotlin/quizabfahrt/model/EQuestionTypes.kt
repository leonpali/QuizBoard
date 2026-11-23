package projects.kotlin.quizabfahrt.model

enum class EQuestionTypes(
    override val key: String,
    override val label: String,
    override val fields: Set<ContentField>,
    override val hint: String? = null,
    val input: EInputTypes? = null,
    val answer: EAnswerTypes? = null,
) : ContentType {
    TEXT("text", "Text", setOf(ContentField.TEXT)),
    IMAGE("img", "Bild", setOf(ContentField.IMAGE)),
    LINEUP("lineup", "Lineup", setOf(ContentField.TEXT), "Einträge im Text mit Komma trennen, sie werden nacheinander aufgedeckt"),
    SORT(
        "sort", "Sortieren", setOf(ContentField.TEXT, ContentField.START),
        "Werte im Text mit Komma trennen, in der richtigen Reihenfolge. " +
            "Der Startwert ist einer davon und steht am Anfang in der Mitte. Eingabe und Antwort werden passend gesetzt.",
        input = EInputTypes.SORT,
        answer = EAnswerTypes.SORT,
    ) {
        override fun validate(values: Map<ContentField, String>) {
            val items = splitList(values[ContentField.TEXT])
            if (items.size < 2) throw ContentException("Der Text braucht mindestens zwei Werte")
            if (items.toSet().size != items.size) throw ContentException("Der Text enthält einen Wert doppelt")
            if (values[ContentField.START] !in items) throw ContentException("„${ContentField.START.label}“ muss einer der Werte sein")
        }
    };

    companion object {
        fun reservesInput(input: EInputTypes) = entries.any { it.input == input }

        fun reservesAnswer(answer: EAnswerTypes) = entries.any { it.answer == answer }
    }
}

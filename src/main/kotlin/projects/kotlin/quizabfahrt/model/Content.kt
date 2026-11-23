package projects.kotlin.quizabfahrt.model

class ContentException(message: String) : RuntimeException(message)

fun splitList(value: String?): List<String> = value.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }

@ConsistentCopyVisibility
data class Content<T : ContentType> private constructor(val type: T, val values: Map<ContentField, String>) {

    fun getValue(key: String): String? = values.entries.firstOrNull { it.key.key == key }?.value

    fun getList(key: String): List<String> = splitList(getValue(key))

    fun getFiles(): List<String> = values.filterKeys { it.isFile }.values.toList()

    fun getSummary(): String = type.fields.mapNotNull { values[it] }.joinToString(" · ").ifEmpty { type.label }

    companion object {
        fun <T : ContentType> of(type: T, values: Map<ContentField, String?>): Content<T> {
            val present = ContentField.entries
                .mapNotNull { field -> values[field]?.trim()?.takeIf { it.isNotEmpty() }?.let { field to it } }
                .toMap()
            type.requireFields(present.keys, "den Typ")
            type.validate(present)
            return Content(type, present)
        }
    }
}

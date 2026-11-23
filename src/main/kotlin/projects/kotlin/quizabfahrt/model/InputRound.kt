package projects.kotlin.quizabfahrt.model

data class Accepted(val value: String?)

// Round data is sent to the pages as JSON, its property names are the keys the page scripts read
interface RoundData

data class SortPlayerData(val remaining: List<String>, val placed: List<String>, val finished: Boolean, val failed: Boolean) : RoundData

data class SortHostData(val placed: List<String>, val finished: Boolean, val complete: Boolean, val wrong: String?) : RoundData

interface InputRound {
    val isFinished: Boolean

    // Returns what to record for the submitting participant, or null to reject the submission
    fun accept(raw: String?): Accepted?

    // Sent to the participants' phones, so it must never contain the answer
    fun getPlayerData(): RoundData? = null

    // Shown on the projected question screen, so it must never contain the answer either
    fun getHostData(): RoundData? = null
}

class SimpleRound(private val type: EInputTypes, private val question: Question) : InputRound {
    override val isFinished = false

    override fun accept(raw: String?): Accepted? {
        if (!type.takesValue) return Accepted(null)
        return raw?.let { type.readValue(it, question) }?.let(::Accepted)
    }

    override fun getPlayerData() = type.getPlayerData(question)
}

class SortRound(question: Question) : InputRound {
    private val solution = question.getList(ContentField.TEXT.key)
    private val placed = mutableListOf(question.getValue(ContentField.START.key)!!)
    private val shuffled = (solution - placed.toSet()).shuffled()
    private var wrong: String? = null

    override val isFinished get() = wrong != null || placed.size == solution.size

    // Expects "item,left,reference" or "item,right,reference"; values can't contain commas, they separate the list
    override fun accept(raw: String?): Accepted? {
        val (item, side, reference) = raw?.split(",")?.map { it.trim() }?.takeIf { it.size == 3 } ?: return null
        if (isFinished || item !in shuffled || item in placed || reference !in placed) return null
        val index = placed.indexOf(reference) + when (side) {
            "left" -> 0
            "right" -> 1
            else -> return null
        }
        if (fitsAt(item, index)) placed.add(index, item) else wrong = item
        return Accepted(if (wrong == item) "$item ✘" else "$item ✔")
    }

    override fun getPlayerData() = SortPlayerData(
        remaining = shuffled.filter { it !in placed },
        placed = placed.toList(),
        finished = isFinished,
        failed = wrong != null,
    )

    override fun getHostData() = SortHostData(
        placed = placed.toList(),
        finished = isFinished,
        complete = placed.size == solution.size,
        wrong = wrong,
    )

    private fun fitsAt(item: String, index: Int): Boolean {
        val rank = solution.indexOf(item)
        val leftOk = placed.getOrNull(index - 1)?.let { solution.indexOf(it) < rank } ?: true
        val rightOk = placed.getOrNull(index)?.let { rank < solution.indexOf(it) } ?: true
        return leftOk && rightOk
    }
}

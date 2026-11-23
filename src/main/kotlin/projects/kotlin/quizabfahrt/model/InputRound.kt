package projects.kotlin.quizabfahrt.model

// correct is null when the input can't judge the value itself
data class Accepted(val value: String?, val correct: Boolean? = null)

// Round data is sent to the pages as JSON, its property names are the keys the page scripts read
interface RoundData

data class SortPlayerData(val remaining: List<String>, val placed: List<String>, val finished: Boolean, val failed: Boolean) : RoundData

data class SortHostData(val placed: List<String>, val finished: Boolean, val complete: Boolean, val wrong: String?) : RoundData

interface InputRound {
    val isFinished: Boolean get() = false

    // Whether a participant can submit more than once per question
    val allowsRepeats: Boolean get() = false

    // Gets the form fields the phone sent, returns what to record for the participant or null to reject the submission
    fun accept(fields: Map<String, String>): Accepted?

    // Sent to the participants' phones, so it must never contain the answer
    fun getPlayerData(): RoundData? = null

    // Shown on the projected question screen, so it must never contain the answer either
    fun getHostData(): RoundData? = null
}

class BuzzRound : InputRound {
    override fun accept(fields: Map<String, String>) = Accepted(null)
}

// For inputs that send one value; read returns the value to record, or null if it isn't a valid answer
class ValueRound(private val playerData: RoundData? = null, private val read: (String) -> String?) : InputRound {
    override fun accept(fields: Map<String, String>) = fields["value"]?.let(read)?.let(::Accepted)

    override fun getPlayerData() = playerData
}

private enum class Side(val key: String, val offset: Int) {
    LEFT("left", 0),
    RIGHT("right", 1),
}

class SortRound(question: Question) : InputRound {
    private val solution = question.getList(ContentField.TEXT.key)
    private val placed = mutableListOf(question.getValue(ContentField.START.key)!!)
    private val shuffled = (solution - placed.toSet()).shuffled()
    private var wrong: String? = null

    override val isFinished get() = wrong != null || placed.size == solution.size

    override val allowsRepeats = true

    override fun accept(fields: Map<String, String>): Accepted? {
        val item = fields["item"] ?: return null
        val reference = fields["reference"] ?: return null
        val side = Side.entries.firstOrNull { it.key == fields["side"] } ?: return null
        if (isFinished || item !in shuffled || item in placed || reference !in placed) return null
        val index = placed.indexOf(reference) + side.offset
        val fits = fitsAt(item, index)
        if (fits) placed.add(index, item) else wrong = item
        return Accepted(item, correct = fits)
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

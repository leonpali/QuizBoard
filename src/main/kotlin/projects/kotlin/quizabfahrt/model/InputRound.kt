package projects.kotlin.quizabfahrt.model

// correct is null when the input can't judge the value itself
data class Accepted(val value: String?, val correct: Boolean? = null)

// Round data is sent to the pages as JSON, its property names are the keys the page scripts read
interface RoundData

data class SortPlayerData(val remaining: List<String>, val placed: List<String>, val finished: Boolean) : RoundData

data class SortEntry(val value: String, val wrong: Boolean)

data class SortHostData(val row: List<SortEntry>, val finished: Boolean, val mistakes: List<String>) : RoundData {
    fun hasMistake(value: String) = value in mistakes
}

interface InputRound {
    val isFinished: Boolean get() = false

    // Whether a participant can submit more than once per question
    val allowsRepeats: Boolean get() = false

    // Whether a submission recorded as wrong keeps that participant from submitting again for this question
    val locksOutOnMistake: Boolean get() = false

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

private data class Spot(val side: Side, val reference: String)

class SortRound(question: Question) : InputRound {
    private val solution = question.getList(ContentField.TEXT.key)
    private val placed = mutableListOf(question.getValue(ContentField.START.key)!!)
    private val shuffled = (solution - placed.toSet()).shuffled()
    private val wrongSpots = LinkedHashMap<String, Spot>()
    private val mistakes = LinkedHashSet<String>()

    override val isFinished get() = placed.size == solution.size

    override val allowsRepeats = true

    override val locksOutOnMistake = true

    override fun accept(fields: Map<String, String>): Accepted? {
        val item = fields["item"] ?: return null
        val reference = fields["reference"] ?: return null
        val side = Side.entries.firstOrNull { it.key == fields["side"] } ?: return null
        if (isFinished || item !in shuffled || item in placed || reference !in placed) return null
        val index = placed.indexOf(reference) + side.offset
        val fits = fitsAt(item, index)
        if (fits) {
            placed.add(index, item)
            wrongSpots.remove(item)
        } else {
            wrongSpots[item] = Spot(side, reference)
            mistakes.add(item)
        }
        return Accepted(item, correct = fits)
    }

    override fun getPlayerData() = SortPlayerData(
        remaining = shuffled.filter { it !in placed },
        placed = placed.toList(),
        finished = isFinished,
    )

    override fun getHostData() = SortHostData(getRow(), isFinished, mistakes.toList())

    // Correctly placed values, with the latest wrong attempt of each value still to place shown where it was put
    private fun getRow(): List<SortEntry> = placed.flatMap { value ->
        fun wrongAt(side: Side) = wrongSpots.filterValues { it == Spot(side, value) }.keys.map { SortEntry(it, wrong = true) }
        wrongAt(Side.LEFT) + SortEntry(value, wrong = false) + wrongAt(Side.RIGHT)
    }

    private fun fitsAt(item: String, index: Int): Boolean {
        val rank = solution.indexOf(item)
        val leftOk = placed.getOrNull(index - 1)?.let { solution.indexOf(it) < rank } ?: true
        val rightOk = placed.getOrNull(index)?.let { rank < solution.indexOf(it) } ?: true
        return leftOk && rightOk
    }
}

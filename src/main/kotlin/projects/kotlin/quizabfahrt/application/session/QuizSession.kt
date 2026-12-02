package projects.kotlin.quizabfahrt.application.session

import projects.kotlin.quizabfahrt.model.Board
import projects.kotlin.quizabfahrt.model.EInputTypes
import projects.kotlin.quizabfahrt.model.InputRound
import projects.kotlin.quizabfahrt.model.RoundData
import projects.kotlin.quizabfahrt.model.Question
import projects.kotlin.quizabfahrt.model.QuestionRef
import java.nio.file.Path
import java.time.Instant

class Player(val id: Int, val token: String, val name: String)

enum class Outcome { CORRECT, WRONG }

class QuizSession(
    val code: String,
    val hostToken: String,
    val boards: List<Board>,
    val imageDir: Path,
    val expiresAt: Instant,
) {
    private val players = LinkedHashMap<String, Player>()
    private val askedQuestions = HashSet<QuestionRef>()
    private val input = QuestionInput()
    private val scores = Scores()
    private var nextPlayerId = 1

    fun isExpired(now: Instant = Instant.now()) = now.isAfter(expiresAt)

    @Synchronized
    fun findPlayer(token: String): Player? = players[token]

    @Synchronized
    fun hasPlayers(): Boolean = players.isNotEmpty()

    @Synchronized
    fun addPlayer(name: String, token: String, maxPlayers: Int): Player {
        if (players.values.any { it.name.equals(name, ignoreCase = true) }) {
            throw QuizSessionException("Der Name \"$name\" ist in diesem Quiz schon vergeben.")
        }
        if (players.size >= maxPlayers) throw QuizSessionException("Das Quiz ist voll.")
        return Player(nextPlayerId++, token, name).also { players[token] = it }
    }

    @Synchronized
    fun openQuestion(ref: QuestionRef, question: Question) {
        askedQuestions.add(ref)
        input.open(ref, question)
    }

    @Synchronized
    fun closeInput(): Boolean = input.close()

    @Synchronized
    fun isAsked(ref: QuestionRef): Boolean = ref in askedQuestions

    @Synchronized
    fun submit(player: Player, fields: Map<String, String>): Boolean {
        val accepted = input.submit(player, fields)
        if (accepted && players.values.all(input::isLockedOut)) input.close()
        return accepted
    }

    @Synchronized
    fun toggleResult(ref: QuestionRef, playerId: Int, outcome: Outcome, question: Question) {
        val player = players.values.firstOrNull { it.id == playerId } ?: throw QuizSessionException("Unbekannter Teilnehmer.")
        scores.toggle(ref, player, outcome, question)
    }

    @Synchronized
    fun getScoringRows(ref: QuestionRef): List<ScoringRow> {
        val answers = input.getAnswers(ref)
        val answered = answers.mapIndexed { index, it -> getScoringRow(ref, it.player, index + 1, it.values) }
        val waiting = players.values.filter { player -> answers.none { it.player == player } }
        return answered + waiting.map { getScoringRow(ref, it, null, emptyList()) }
    }

    @Synchronized
    fun getHostState() = HostState(
        code = code,
        players = getPlayerScores(),
        inputLabel = input.type.label,
        questionPath = input.getCurrentRef()?.toPath(),
        inputData = input.getHostData(),
        inputOpen = input.isOpen,
        submissions = input.getCurrentAnswers().map { it.player.name },
    )

    @Synchronized
    fun getPlayerState(player: Player): PlayerState {
        val answers = input.getCurrentAnswers()
        val index = answers.indexOfFirst { it.player == player }
        return PlayerState(
            name = player.name,
            score = scores.getScore(player),
            inputKey = input.type.key,
            inputData = input.getPlayerData(),
            inputOpen = input.isOpen,
            lockedOut = input.isLockedOut(player),
            submitted = index >= 0,
            position = if (index >= 0) index + 1 else null,
            value = answers.getOrNull(index)?.values?.joinToString(", ") { it.value }?.ifEmpty { null },
        )
    }

    @Synchronized
    fun getRoundData(ref: QuestionRef): RoundData? = input.getHostData(ref)

    @Synchronized
    fun getRanking(): List<RankedPlayer> {
        val sorted = getPlayerScores()
        return sorted.map { player ->
            RankedPlayer(sorted.indexOfFirst { it.score == player.score } + 1, player.name, player.score)
        }
    }

    private fun getPlayerScores(): List<PlayerScore> =
        players.values.map { PlayerScore(it.name, scores.getScore(it)) }.sortedByDescending { it.score }

    private fun getScoringRow(ref: QuestionRef, player: Player, position: Int?, values: List<SubmittedValue>) =
        ScoringRow(player.id, player.name, position, values, scores.getOutcome(ref, player), scores.getScore(player))
}

private data class Submission(val player: Player, val value: String?, val correct: Boolean?)

private data class PlayerAnswer(val player: Player, val values: List<SubmittedValue>)

private class QuestionInput {
    private var currentRef: QuestionRef? = null
    private var currentQuestion: Question? = null
    private val rounds = HashMap<QuestionRef, InputRound>()
    private val submissions = HashMap<QuestionRef, MutableList<Submission>>()
    private val lockedOut = HashMap<QuestionRef, MutableSet<Player>>()

    val type: EInputTypes get() = currentQuestion?.input ?: EInputTypes.DEFAULT
    var isOpen = false
        private set

    fun open(ref: QuestionRef, question: Question) {
        currentRef = ref
        currentQuestion = question
        isOpen = !rounds.getOrPut(ref) { question.input.startRound(question) }.isFinished
    }

    fun close(): Boolean = isOpen.also { isOpen = false }

    fun submit(player: Player, fields: Map<String, String>): Boolean {
        val ref = currentRef ?: return false
        val round = rounds[ref] ?: return false
        if (!isOpen || isLockedOut(player)) return false
        val questionSubmissions = submissions.getOrPut(ref) { mutableListOf() }
        if (!round.allowsRepeats && questionSubmissions.any { it.player == player }) return false
        val accepted = round.accept(fields) ?: return false
        questionSubmissions.add(Submission(player, accepted.value, accepted.correct))
        if (accepted.correct == false && round.locksOutOnMistake) lockedOut.getOrPut(ref) { mutableSetOf() }.add(player)
        if (round.isFinished) isOpen = false
        return true
    }

    fun isLockedOut(player: Player): Boolean = currentRef?.let { lockedOut[it] }.orEmpty().contains(player)

    fun getPlayerData(): RoundData? = currentRef?.let { rounds[it] }?.getPlayerData()

    fun getCurrentRef(): QuestionRef? = currentRef

    fun getHostData(): RoundData? = currentRef?.let(::getHostData)

    fun getHostData(ref: QuestionRef): RoundData? = rounds[ref]?.getHostData()

    fun getAnswers(ref: QuestionRef): List<PlayerAnswer> = submissions[ref].orEmpty()
        .groupBy { it.player }
        .map { (player, submitted) -> PlayerAnswer(player, submitted.mapNotNull { s -> s.value?.let { SubmittedValue(it, s.correct) } }) }

    fun getCurrentAnswers(): List<PlayerAnswer> = currentRef?.let(::getAnswers).orEmpty()
}

private data class QuestionResult(val outcome: Outcome, val points: Int)

private class Scores {
    private val results = HashMap<QuestionRef, HashMap<Int, QuestionResult>>()

    fun toggle(ref: QuestionRef, player: Player, outcome: Outcome, question: Question) {
        val questionResults = results.getOrPut(ref) { HashMap() }
        if (questionResults[player.id]?.outcome == outcome) {
            questionResults.remove(player.id)
        } else {
            val points = if (outcome == Outcome.CORRECT) question.points else -question.getPenalty()
            questionResults[player.id] = QuestionResult(outcome, points)
        }
    }

    fun getScore(player: Player): Int = results.values.sumOf { it[player.id]?.points ?: 0 }

    fun getOutcome(ref: QuestionRef, player: Player): Outcome? = results[ref]?.get(player.id)?.outcome
}

data class PlayerScore(val name: String, val score: Int)

data class RankedPlayer(val place: Int, val name: String, val score: Int)

data class HostState(
    val code: String,
    val players: List<PlayerScore>,
    val inputLabel: String,
    val questionPath: String?,
    val inputData: RoundData?,
    val inputOpen: Boolean,
    val submissions: List<String>,
)

data class PlayerState(
    val name: String,
    val score: Int,
    val inputKey: String,
    val inputData: RoundData?,
    val inputOpen: Boolean,
    val lockedOut: Boolean,
    val submitted: Boolean,
    val position: Int?,
    val value: String?,
)

data class ScoringRow(
    val playerId: Int,
    val name: String,
    val position: Int?,
    val values: List<SubmittedValue>,
    val outcome: Outcome?,
    val score: Int,
) {
    fun hasValues() = values.isNotEmpty()

    fun isCorrect() = outcome == Outcome.CORRECT

    fun isWrong() = outcome == Outcome.WRONG
}

data class SubmittedValue(val value: String, private val correct: Boolean?) {
    fun isCorrect() = correct == true

    fun isWrong() = correct == false
}

data class SessionChangedEvent(val session: QuizSession)

data class SessionEndedEvent(val code: String)

class QuizSessionException(message: String) : RuntimeException(message)

class NoSessionException : RuntimeException()

package projects.kotlin.quizabfahrt.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SortQuestionTest {

    private fun content(items: String, start: String) = Content.of(
        EQuestionTypes.SORT,
        mapOf(ContentField.TEXT to items, ContentField.START to start),
    )

    private fun question(items: String = "1, 3, 5, 7, 9, 11, 20", start: String = "5", input: String = "sort") = Question(
        content(items, start),
        Content.of(EAnswerTypes.SORT, emptyMap()),
        QuestionSettings.of(mapOf("points" to "100", "input" to input)),
    )

    private fun SortRound.place(item: String, side: String, reference: String): Accepted? =
        accept(mapOf("item" to item, "side" to side, "reference" to reference))

    @Test
    fun `values need at least two entries, no duplicates and the start value among them`() {
        assertEquals("Der Text braucht mindestens zwei Werte", assertFailsWith<ContentException> { content("5", "5") }.message)
        assertEquals("Der Text enthält einen Wert doppelt", assertFailsWith<ContentException> { content("1, 5, 1", "5") }.message)
        assertEquals("„Startwert“ muss einer der Werte sein", assertFailsWith<ContentException> { content("1, 3", "5") }.message)
    }

    @Test
    fun `sort questions, the sort input and the sort answer only work together`() {
        assertEquals(
            "Der Fragetyp „Sortieren“ braucht die Eingabe „Sortieren“",
            assertFailsWith<ContentException> { question(input = "buzzer") }.message,
        )
        val textWithSortFields = Content.of(
            EQuestionTypes.TEXT,
            mapOf(ContentField.TEXT to "1, 2", ContentField.START to "1"),
        )
        val e = assertFailsWith<ContentException> {
            Question(textWithSortFields, Content.of(EAnswerTypes.TEXT, mapOf(ContentField.TEXT to "A")), QuestionSettings.of(mapOf("points" to "1", "input" to "sort")))
        }
        assertEquals("Die Eingabe „Sortieren“ geht nur mit dem Fragetyp „Sortieren“", e.message)

        val textAnswer = assertFailsWith<ContentException> {
            Question(content("1, 2", "1"), Content.of(EAnswerTypes.TEXT, mapOf(ContentField.TEXT to "A")), QuestionSettings.of(mapOf("points" to "1", "input" to "sort")))
        }
        assertEquals("Der Fragetyp „Sortieren“ braucht die Antwort „Richtige Reihenfolge“", textAnswer.message)
        val sortAnswer = assertFailsWith<ContentException> {
            Question(Content.of(EQuestionTypes.TEXT, mapOf(ContentField.TEXT to "F")), Content.of(EAnswerTypes.SORT, emptyMap()), QuestionSettings.of(mapOf("points" to "1")))
        }
        assertEquals("Die Antwort „Richtige Reihenfolge“ geht nur mit dem Fragetyp „Sortieren“", sortAnswer.message)
    }

    private fun SortRound.row() = getHostData().row.map { if (it.wrong) "${it.value}!" else it.value }

    @Test
    fun `a value fits anywhere between the placed values it belongs between`() {
        val round = SortRound(question())

        assertEquals(Accepted("11", correct = true), round.place("11", "right", "5"))
        assertEquals(Accepted("1", correct = true), round.place("1", "left", "5"))
        assertEquals(Accepted("20", correct = true), round.place("20", "right", "11"))
        assertEquals(Accepted("7", correct = true), round.place("7", "left", "11"))
        assertEquals(Accepted("3", correct = true), round.place("3", "right", "1"))

        assertEquals(listOf("1", "3", "5", "7", "11", "20"), round.row())
        assertFalse(round.isFinished)
    }

    @Test
    fun `a wrong placement stays where it was put, marked, and the value can still be placed correctly`() {
        val round = SortRound(question())
        round.place("11", "right", "5")

        assertEquals(Accepted("7", correct = false), round.place("7", "right", "11"))

        assertFalse(round.isFinished)
        assertEquals(listOf("5", "11", "7!"), round.row())
        assertTrue("7" in round.getPlayerData().remaining)
        assertEquals(listOf("5", "11"), round.getPlayerData().placed)

        round.place("1", "left", "5")
        assertEquals(listOf("1", "5", "11", "7!"), round.row())

        assertEquals(Accepted("7", correct = true), round.place("7", "left", "11"))
        assertEquals(listOf("1", "5", "7", "11"), round.row())
        assertEquals(listOf("7"), round.getHostData().mistakes)
    }

    @Test
    fun `only the latest wrong attempt of a value is shown`() {
        val round = SortRound(question())
        round.place("20", "left", "5")
        round.place("20", "left", "5")
        round.place("1", "right", "5")

        assertEquals(listOf("20!", "5", "1!"), round.row())
        assertEquals(listOf("20", "1"), round.getHostData().mistakes)
    }

    @Test
    fun `the round finishes once every value is placed correctly`() {
        val round = SortRound(question(items = "a, b, c", start = "b"))
        round.place("c", "left", "b")
        round.place("a", "left", "b")
        assertFalse(round.isFinished)

        round.place("c", "right", "b")

        assertTrue(round.isFinished)
        assertTrue(round.getPlayerData().finished)
        assertEquals(listOf("a", "b", "c"), round.row())
        assertTrue(round.getHostData().hasMistake("c"))
        assertFalse(round.getHostData().hasMistake("a"))
        assertNull(round.place("a", "left", "b"))
    }

    @Test
    fun `a mistake locks the participant out, the round decides that`() {
        assertTrue(SortRound(question()).locksOutOnMistake)
        assertFalse(BuzzRound().locksOutOnMistake)
    }

    @Test
    fun `invalid placements are rejected`() {
        val round = SortRound(question())

        listOf(listOf("13", "left", "5"), listOf("11", "left", "7"), listOf("11", "above", "5"), listOf("5", "left", "5"))
            .forEach { (item, side, reference) -> assertNull(round.place(item, side, reference), "$item $side $reference") }
        assertNull(round.accept(mapOf("item" to "11", "side" to "left")))
        assertNull(round.accept(emptyMap()))
        round.place("11", "right", "5")
        assertNull(round.place("11", "left", "5"))
        assertNull(round.place("3", "left", "7"), "a wrongly placed value is no reference")
    }

    @Test
    fun `phones get the remaining values and what has been placed, nothing more`() {
        val round = SortRound(question())
        round.place("11", "right", "5")

        assertEquals(SortPlayerData(round.getPlayerData().remaining, listOf("5", "11"), finished = false), round.getPlayerData())
        assertEquals(setOf("1", "3", "7", "9", "20"), round.getPlayerData().remaining.toSet())
    }
}

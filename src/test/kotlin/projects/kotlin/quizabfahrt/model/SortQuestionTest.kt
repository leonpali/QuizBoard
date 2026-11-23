package projects.kotlin.quizabfahrt.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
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

    private fun SortRound.place(item: String, side: String, reference: String): String? = accept("$item,$side,$reference")?.value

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

    @Test
    fun `a value fits anywhere between the placed values it belongs between`() {
        val round = SortRound(question())

        assertEquals("11 ✔", round.place("11", "right", "5"))
        assertEquals("1 ✔", round.place("1", "left", "5"))
        assertEquals("20 ✔", round.place("20", "right", "11"))
        assertEquals("7 ✔", round.place("7", "left", "11"))
        assertEquals("3 ✔", round.place("3", "right", "1"))

        assertEquals(listOf("1", "3", "5", "7", "11", "20"), round.getHostData()["placed"])
        assertFalse(round.isFinished)
    }

    @Test
    fun `a wrong placement ends the round and is remembered`() {
        val round = SortRound(question())
        round.place("11", "right", "5")

        assertEquals("7 ✘", round.place("7", "right", "11"))

        assertTrue(round.isFinished)
        assertEquals("7", round.getHostData()["wrong"])
        assertEquals(false, round.getHostData()["complete"])
        assertEquals(listOf("5", "11"), round.getHostData()["placed"])
        assertNull(round.place("1", "left", "5"))
        assertEquals(true, round.getPlayerData()["failed"])
    }

    @Test
    fun `placing every value correctly finishes the round without a mistake`() {
        val round = SortRound(question(items = "a, b, c", start = "b"))
        round.place("a", "left", "b")
        round.place("c", "right", "b")

        assertTrue(round.isFinished)
        assertNull(round.getHostData()["wrong"])
        assertEquals(true, round.getHostData()["complete"])
        assertEquals(false, round.getPlayerData()["failed"])
    }

    @Test
    fun `invalid placements are rejected without ending the round`() {
        val round = SortRound(question())

        listOf("13,left,5", "11,left,7", "11,above,5", "11,left", "", "5,left,5").forEach { assertNull(round.accept(it), it) }
        assertNull(round.accept(null))
        round.place("11", "right", "5")
        assertNull(round.place("11", "left", "5"))
        assertFalse(round.isFinished)
    }

    @Test
    fun `neither phones nor the host's question screen get the solution`() {
        val round = SortRound(question())
        round.place("11", "right", "5")

        val data = round.getPlayerData()
        assertEquals(setOf("1", "3", "7", "9", "20"), (data["remaining"] as List<*>).toSet())
        assertEquals(listOf("5", "11"), data["placed"])
        assertFalse("solution" in data)
        assertFalse("solution" in round.getHostData())
        assertNotNull(round.getHostData()["placed"])
    }
}

package com.kma.quiz_game.ui.screens.review

import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChallengeOptionDto
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import com.kma.quiz_game.data.remote.dto.RemediationItemDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemediationQueueTest {
    private fun question(id: String, type: ChallengeTypeDto = ChallengeTypeDto.SELECT) = ChallengeDto(
        id = id,
        lessonId = "lesson",
        type = type,
        question = "Question $id",
        difficulty = "EASY",
        orderIndex = 0,
        options = listOf(
            ChallengeOptionDto("$id-a", "I", 0),
            ChallengeOptionDto("$id-b", "am", 1),
        ),
    )

    private fun item(id: String) = RemediationItemDto(question(id), cleared = false)

    private val q1 = item("q1")
    private val q2 = item("q2")
    private val q3 = item("q3")
    private val other = item("other")

    @Test
    fun `a right answer takes the question out of the queue`() {
        assertEquals(listOf(q2, q3), advanceQueue(listOf(q1, q2, q3), correct = true, retry = null))
    }

    @Test
    fun `a wrong answer puts the question the server asks instead at the back`() {
        assertEquals(listOf(q2, q3, other), advanceQueue(listOf(q1, q2, q3), correct = false, retry = other))
    }

    @Test
    fun `the last question answered wrong is followed by its replacement`() {
        assertEquals(listOf(other), advanceQueue(listOf(q1), correct = false, retry = other))
        assertEquals(emptyList<RemediationItemDto>(), advanceQueue(listOf(q1), correct = true, retry = null))
    }

    @Test
    fun `a single choice answer is sent as one option`() {
        val draft = AnswerDraft(selectedOptionId = "q1-b")
        assertTrue(draft.isComplete(q1.challenge))
        val request = draft.toRequest(q1.challenge)
        assertEquals("q1", request.challengeId)
        assertEquals("q1-b", request.selectedOptionId)
        assertNull(request.selectedOptionIds)
    }

    @Test
    fun `a word to spell out is answered by typing, not by its options`() {
        val chosen = AnswerDraft(selectedOptionId = "q1-b")
        assertFalse(chosen.isComplete(q1.challenge, isTyped = true))
        val request = AnswerDraft(typed = " love ").toRequest(q1.challenge, isTyped = true)
        assertEquals("love", request.typedText)
        assertNull(request.selectedOptionId)
    }

    @Test
    fun `a word order answer needs every tile and is sent in order`() {
        val order = question("o1", ChallengeTypeDto.ORDER)
        val partial = AnswerDraft().place("o1-b")
        assertFalse(partial.isComplete(order))
        val full = partial.place("o1-a").place("o1-a")
        assertTrue(full.isComplete(order))
        assertEquals(listOf("o1-b", "o1-a"), full.toRequest(order).selectedOptionIds)
        assertEquals(listOf("o1-a"), full.remove("o1-b").placedIds)
    }
}

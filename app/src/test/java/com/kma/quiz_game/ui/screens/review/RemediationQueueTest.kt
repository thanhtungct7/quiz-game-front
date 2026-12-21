package com.kma.quiz_game.ui.screens.review

import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChallengeOptionDto
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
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

    private val q1 = question("q1")
    private val q2 = question("q2")
    private val q3 = question("q3")

    @Test
    fun `a right answer takes the question out of the queue`() {
        assertEquals(listOf(q2, q3), advanceQueue(listOf(q1, q2, q3), correct = true))
    }

    @Test
    fun `a wrong answer sends the question to the back to be tried again`() {
        assertEquals(listOf(q2, q3, q1), advanceQueue(listOf(q1, q2, q3), correct = false))
    }

    @Test
    fun `the last question answered wrong comes straight back`() {
        assertEquals(listOf(q1), advanceQueue(listOf(q1), correct = false))
        assertEquals(emptyList<ChallengeDto>(), advanceQueue(listOf(q1), correct = true))
    }

    @Test
    fun `a single choice answer is sent as one option`() {
        val draft = AnswerDraft(selectedOptionId = "q1-b")
        assertTrue(draft.isComplete(q1))
        val request = draft.toRequest(q1)
        assertEquals("q1", request.challengeId)
        assertEquals("q1-b", request.selectedOptionId)
        assertNull(request.selectedOptionIds)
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

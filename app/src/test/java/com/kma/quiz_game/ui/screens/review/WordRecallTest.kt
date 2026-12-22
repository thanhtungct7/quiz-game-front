package com.kma.quiz_game.ui.screens.review

import com.kma.quiz_game.data.remote.NetworkModule
import com.kma.quiz_game.data.remote.dto.ReviewAnswerRequest
import com.kma.quiz_game.data.remote.dto.ReviewSessionDto
import com.kma.quiz_game.data.remote.dto.TypingHintDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordRecallTest {

    private fun item(extra: String) =
        """{"challenge":{"id":"c","lesson_id":"l","type":"SELECT","question":"q","difficulty":"EASY",
            "order_index":1,"options":[]},"box":4,"kind":"WORD","review_key":"word:1","ask_as":"CHOICE"$extra}"""

    private fun items() = NetworkModule.json.decodeFromString<ReviewSessionDto>(
        """{"due_count":3,"items":[
            ${item(""","spoken":"love","typing":null""")},
            ${item(""","spoken":null,"typing":{"meaning_vi":"yêu","pattern":"l___"}""")},
            ${item("")}
        ]}""",
    ).items

    @Test
    fun `each item says how it is asked`() {
        val (listen, type, choice) = items()
        assertEquals("love", listen.spoken)
        assertEquals("l _ _ _", spacedPattern(type.typing!!.pattern))
        assertNull(choice.spoken)
        assertNull(choice.typing)
    }

    @Test
    fun `only the hints a question has are shown`() {
        assertEquals(listOf("Nghĩa: yêu"), hintLines(TypingHintDto("l___", meaningVi = "yêu")))
        assertEquals(
            listOf("Ngữ pháp: Quá khứ tiếp diễn", "Sửa lại cho đúng: drove"),
            hintLines(TypingHintDto("___ _______", topic = "Quá khứ tiếp diễn", fix = "drove")),
        )
        assertEquals(emptyList<String>(), hintLines(TypingHintDto("i___")))
    }

    @Test
    fun `a typed item is ready once something is written`() {
        val state = ReviewSessionUiState(isLoading = false, items = listOf(items()[1]))
        assertFalse(state.copy(draft = AnswerDraft(typed = "  ")).canCheck)
        assertTrue(state.copy(draft = AnswerDraft(typed = "love")).canCheck)
    }

    @Test
    fun `the typed word goes out under the name the server reads`() {
        val body = NetworkModule.json.encodeToString(ReviewAnswerRequest("c", typedText = "love"))
        assertTrue(body, body.contains("\"typed_text\":\"love\""))
    }
}

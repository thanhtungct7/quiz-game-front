package com.kma.quiz_game.ui.screens.review

import com.kma.quiz_game.data.remote.NetworkModule
import com.kma.quiz_game.data.remote.dto.ReviewAnswerRequest
import com.kma.quiz_game.data.remote.dto.ReviewSessionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewSessionTextTest {

    private val challenge = """{"id":"c1","lesson_id":"l1","type":"SELECT","difficulty":"EASY","question":"q","order_index":1,"options":[]}"""

    @Test
    fun `a session item says what it reviews and an old server's item is a mistake`() {
        val session = NetworkModule.json.decodeFromString<ReviewSessionDto>(
            """{"due_count":2,"items":[
                {"challenge":$challenge,"box":2,"kind":"WORD","review_key":"word:1"},
                {"challenge":$challenge,"box":1}]}""",
        )
        assertEquals(listOf("WORD", "MISTAKE"), session.items.map { it.kind })
        assertEquals("word:1", session.items[0].reviewKey)
        assertNull(session.items[1].reviewKey)
    }

    @Test
    fun `the review key is sent back only when there is one`() {
        val json = NetworkModule.json
        val request = ReviewAnswerRequest("c1", selectedOptionId = "a")
        assertFalse(json.encodeToString(request).contains("review_key"))
        assertTrue(json.encodeToString(request.copy(reviewKey = "word:1")).contains("\"review_key\":\"word:1\""))
    }

    @Test
    fun `the note names the thing being reviewed`() {
        assertEquals("Từ này về mức 1 và sẽ quay lại vào ngày mai.", scheduleNote("WORD", false, 1, false))
        assertEquals("Mức nhớ 3/5 — điểm ngữ pháp này sẽ quay lại muộn hơn.", scheduleNote("GRAMMAR", true, 3, false))
        assertEquals("Bạn đã thuộc câu này, nó sẽ không quay lại nữa.", scheduleNote("MISTAKE", true, 5, true))
    }
}

package com.kma.quiz_game.ui.screens.review

import com.kma.quiz_game.data.remote.NetworkModule
import com.kma.quiz_game.data.remote.dto.ReviewSessionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WordRecallTest {

    private fun item(extra: String) =
        """{"challenge":{"id":"c","lesson_id":"l","type":"SELECT","question":"q","difficulty":"EASY",
            "order_index":1,"options":[]},"box":4,"kind":"WORD","review_key":"word:1","ask_as":"CHOICE"$extra}"""

    private fun items() = NetworkModule.json.decodeFromString<ReviewSessionDto>(
        """{"due_count":2,"items":[
            ${item(""","spoken":"love"""")},
            ${item("")}
        ]}""",
    ).items

    @Test
    fun `each item says how it is asked`() {
        val (listen, choice) = items()
        assertEquals("love", listen.spoken)
        assertNull(choice.spoken)
    }
}

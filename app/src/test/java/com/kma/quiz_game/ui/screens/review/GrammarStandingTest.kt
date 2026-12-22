package com.kma.quiz_game.ui.screens.review

import com.kma.quiz_game.data.remote.NetworkModule
import com.kma.quiz_game.data.remote.dto.GrammarOverviewDto
import org.junit.Assert.assertEquals
import org.junit.Test

class GrammarStandingTest {

    @Test
    fun `the server's overview reads as the standing shown on each card`() {
        val points = NetworkModule.json.decodeFromString<GrammarOverviewDto>(
            """{"points":[
                {"review_key":"grammar:can","title":"Can","cefr_level":"A1","recent_correct":2,"recent_total":5,
                 "weak":true,"box":1,"mastered":false,"tip":{"title":"Can","rule":"r"}},
                {"review_key":"grammar:be","title":"Be","cefr_level":"A1","recent_correct":9,"recent_total":10,
                 "weak":false,"box":5,"mastered":true,"tip":null},
                {"review_key":"grammar:a","title":"A","cefr_level":"A1","recent_correct":0,"recent_total":0,
                 "weak":false,"box":2,"mastered":false,"tip":null}]}""",
        ).points

        assertEquals(
            listOf(
                "Cần luyện thêm · Đúng 2/5 câu gần nhất · Mức nhớ 1/5",
                "Đúng 9/10 câu gần nhất · Đã thuộc",
                "Chưa có câu trả lời nào · Mức nhớ 2/5",
            ),
            points.map(::grammarStanding),
        )
        assertEquals("r", points[0].tip?.rule)
    }
}

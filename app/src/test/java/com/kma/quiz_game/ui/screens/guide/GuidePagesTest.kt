package com.kma.quiz_game.ui.screens.guide

import com.kma.quiz_game.data.remote.NetworkModule
import com.kma.quiz_game.data.remote.dto.GrammarTipDto
import com.kma.quiz_game.data.remote.dto.LessonGuideDto
import com.kma.quiz_game.data.remote.dto.WordCardDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidePagesTest {
    private val tip = GrammarTipDto(title = "Can", rule = "can + V")
    private val phrase = WordCardDto(text = "good at", meaningVi = "giỏi về")
    private val leg = WordCardDto(text = "leg", meaningVi = "chân", meaningEn = "A leg is...")
    private val arm = WordCardDto(text = "arm", meaningVi = "tay", imageSrc = "a.jpg")

    @Test
    fun `nothing to teach has no page, so the battle opens at once`() {
        assertTrue(guidePages(LessonGuideDto("l")).isEmpty())
    }

    @Test
    fun `tips and phrases share a page each, every word gets its own`() {
        val pages = guidePages(LessonGuideDto("l", listOf(tip, tip), listOf(phrase, leg, phrase, arm)))
        assertEquals(
            listOf(
                GuidePage.Tips(listOf(tip, tip)),
                GuidePage.Phrases(listOf(phrase, phrase)),
                GuidePage.Word(leg),
                GuidePage.Word(arm),
            ),
            pages,
        )
    }

    @Test
    fun `reads the server payload`() {
        val json = """{"lesson_id":"l","tips":[{"title":"Can","rule":"can + V","signal":"","examples":[],
            "mistakes":[{"wrong":"a","right":"b","why":"c"}]}],"words":[{"text":"leg","meaning_vi":"chân",
            "ipa":null,"meaning_en":"A leg","example":null,"example_vi":null,"image_src":"x.jpg","audio_src":null}]}"""
        val guide = NetworkModule.json.decodeFromString<LessonGuideDto>(json)
        assertEquals("c", guide.tips.single().mistakes.single().why)
        assertEquals("x.jpg", guide.words.single().imageSrc)
    }
}

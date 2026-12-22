package com.kma.quiz_game.ui.components

import com.kma.quiz_game.data.speech.SpeakerState
import com.kma.quiz_game.data.speech.SpeechSpeaker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OptionAudioPlayerTest {

    private class Speaker(state: SpeakerState) : SpeechSpeaker {
        override val state = MutableStateFlow(state)
        override val speakingId = MutableStateFlow<String?>(null)
        val spoken = mutableListOf<String>()
        override fun speak(id: String, text: String) { spoken += text }
        override fun stop() = Unit
        override fun setRate(rate: Float) = Unit
        override fun release() = Unit
    }

    private val recordings = mutableListOf<String>()

    private fun TestScope.playerOn(speaker: Speaker) =
        OptionAudioPlayer(backgroundScope, { speaker }, { recordings += it })

    @Test
    fun `the phone's own voice says the word`() = runTest {
        val speaker = Speaker(SpeakerState.READY)
        playerOn(speaker).play("love", "love.mp3")
        runCurrent()
        assertEquals(listOf("love"), speaker.spoken)
        assertEquals(emptyList<String>(), recordings)
    }

    @Test
    fun `a phone without an English voice plays the recording`() = runTest {
        val speaker = Speaker(SpeakerState.INITIALIZING)
        playerOn(speaker).play("love", "love.mp3")
        runCurrent()
        assertEquals(emptyList<String>(), recordings)

        speaker.state.value = SpeakerState.UNAVAILABLE
        runCurrent()
        assertEquals(listOf("love.mp3"), recordings)
    }

    @Test
    fun `only the last word tapped while the voice starts up is said`() = runTest {
        val speaker = Speaker(SpeakerState.INITIALIZING)
        val player = playerOn(speaker)
        player.play("love", "love.mp3")
        player.play("week", "week.mp3")
        speaker.state.value = SpeakerState.READY
        runCurrent()
        assertEquals(listOf("week"), speaker.spoken)
    }
}

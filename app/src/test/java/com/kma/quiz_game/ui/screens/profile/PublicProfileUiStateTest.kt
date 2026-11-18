package com.kma.quiz_game.ui.screens.profile

import com.kma.quiz_game.data.remote.dto.LearningStatsDto
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.dto.PvpStatsDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cái luật gieo-mầm-rồi-thay cho phép cái sheet mở ra là có nội dung chứ không phải một vòng xoay.
 *
 * Làm sai chuyện này thì không phải một lần sập, mà là một modal nháy ra trống trơn một thoáng ở
 * mỗi cú bấm, mà đó đúng là cái ấn tượng mà một endpoint dưới 100ms vốn được dựng để tránh.
 */
class PublicProfileUiStateTest {

    private fun card(id: String, rating: Int = 1000, level: Int = 1) = PublicProfileDto(
        id = id,
        username = "Player",
        level = level,
        pvp = PvpStatsDto(rating = rating, tier = "BRONZE"),
        learning = LearningStatsDto(),
    )

    @Test
    fun `the seed is drawn while the full card is still in flight`() {
        val state = PublicProfileUiState(seed = card("them", rating = 1420), isLoading = true)

        assertEquals(1420, state.visible?.pvp?.rating)
    }

    @Test
    fun `the full card replaces the seed once it lands`() {
        val state = PublicProfileUiState(
            seed = card("them", rating = 1420, level = 1),
            profile = card("them", rating = 1420, level = 34),
            isLoading = false,
        )

        assertEquals(34, state.visible?.level)
    }

    @Test
    fun `nothing is drawn when there is no seed and no card yet`() {
        assertNull(PublicProfileUiState(isLoading = true).visible)
    }

    @Test
    fun `a failure with nothing on screen shows the error`() {
        val state = PublicProfileUiState(isLoading = false, errorMessage = "Mất mạng")

        assertTrue(state.showsError)
    }

    /**
     * Một thất bại *trên một hạt mầm* thì không đáng một banner lỗi: người chơi đang nhìn một cái
     * tên thật, một avatar và một rating, và card chỉ là chưa đầy đủ chứ không phải hỏng.
     */
    @Test
    fun `a failure over a seed keeps drawing the seed`() {
        val state = PublicProfileUiState(
            seed = card("them", rating = 1420),
            isLoading = false,
            errorMessage = "Mất mạng",
        )

        assertFalse(state.showsError)
        assertEquals(1420, state.visible?.pvp?.rating)
    }
}

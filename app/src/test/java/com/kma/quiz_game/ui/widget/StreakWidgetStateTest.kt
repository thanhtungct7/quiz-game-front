package com.kma.quiz_game.ui.widget

import com.kma.quiz_game.data.local.StreakSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Logic thật duy nhất của widget: một snapshot đã lưu có nghĩa gì ở một thời điểm cho trước. Thuần
 * khiết, nên mọi nhánh đều được test ở đây chứ không phải bằng cách cài một launcher rồi chờ tới 20:00.
 */
class StreakWidgetStateTest {

    /** Một thời điểm theo đồng hồ hệ thống trong múi giờ của chuỗi ngày, mà đó là đồng hồ duy nhất
     * mà quyết định này dùng. */
    private fun at(date: String, hour: Int): Long =
        LocalDate.parse(date).atTime(hour, 0).toInstant(ZoneOffset.ofHours(7)).toEpochMilli()

    private fun snapshot(
        signedIn: Boolean = true,
        dayStreak: Int = 0,
        lastActiveDate: String? = null,
        level: Int = 0,
        cefr: String = "",
        levelFraction: Float = 0f,
    ) = StreakSnapshot(
        signedIn = signedIn,
        dayStreak = dayStreak,
        bestDayStreak = dayStreak,
        level = level,
        cefr = cefr,
        levelFraction = levelFraction,
        lastActiveDate = lastActiveDate,
    )

    @Test
    fun `signed out asks for a sign-in and shows no streak`() {
        val ui = streakWidgetUi(snapshot(signedIn = false, dayStreak = 30), at("2026-09-18", 10))

        assertEquals(StreakMood.SIGNED_OUT, ui.mood)
        assertFalse(ui.showStreak)
    }

    @Test
    fun `no streak yet invites a first day`() {
        val ui = streakWidgetUi(snapshot(dayStreak = 0), at("2026-09-18", 10))

        assertEquals(StreakMood.FRESH_START, ui.mood)
        assertEquals("Bắt đầu chuỗi hôm nay!", ui.message)
        assertFalse(ui.showStreak)
    }

    @Test
    fun `studied today is done for the day`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 85, lastActiveDate = "2026-09-18"),
            at("2026-09-18", 9),
        )

        assertEquals(StreakMood.DONE_TODAY, ui.mood)
        assertEquals("Hẹn gặp lại nhé!", ui.message)
        assertEquals(85, ui.streak)
        assertTrue(ui.showStreak)
    }

    @Test
    fun `morning with the day still open`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 86, lastActiveDate = "2026-09-17"),
            at("2026-09-18", 7),
        )

        assertEquals(StreakMood.MORNING, ui.mood)
        assertEquals("Học sớm nhé?", ui.message)
        assertEquals(86, ui.streak)
    }

    @Test
    fun `afternoon names the streak it is protecting`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 86, lastActiveDate = "2026-09-17"),
            at("2026-09-18", 15),
        )

        assertEquals(StreakMood.DAYTIME, ui.mood)
        assertEquals("Giữ chuỗi 86 ngày nhé!", ui.message)
    }

    @Test
    fun `noon and the reminder hour are the two boundaries`() {
        val stale = snapshot(dayStreak = 5, lastActiveDate = "2026-09-17")

        assertEquals(StreakMood.MORNING, streakWidgetUi(stale, at("2026-09-18", 11)).mood)
        assertEquals(StreakMood.DAYTIME, streakWidgetUi(stale, at("2026-09-18", 12)).mood)
        assertEquals(StreakMood.DAYTIME, streakWidgetUi(stale, at("2026-09-18", 19)).mood)
        assertEquals(StreakMood.AT_RISK, streakWidgetUi(stale, at("2026-09-18", 20)).mood)
    }

    @Test
    fun `after the evening reminder the card is urgent`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 86, lastActiveDate = "2026-09-17"),
            at("2026-09-18", 22),
        )

        assertEquals(StreakMood.AT_RISK, ui.mood)
        assertEquals("Sắp mất chuỗi rồi!", ui.message)
        assertEquals(86, ui.streak)
    }

    /** Con số sống lâu hơn cái chuỗi ngày mà nó mô tả. Hiện ra 86 hai ngày sau sẽ là một con số mà
     * app phải rút lại ngay khi một lesson bắt đầu đếm lại từ 1. */
    @Test
    fun `a streak whose day has passed is shown as gone`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 86, lastActiveDate = "2026-09-15"),
            at("2026-09-18", 21),
        )

        assertEquals(StreakMood.FRESH_START, ui.mood)
        assertFalse(ui.showStreak)
    }

    /** Một chiếc điện thoại bị đẩy đồng hồ lùi lại. Một khoảng trống không rõ thì không phải bằng
     * chứng của một chuỗi ngày còn sống, và nó không được đọc thành "đã học ngày mai". */
    @Test
    fun `a last active day in the future does not keep the streak alive`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 86, lastActiveDate = "2026-09-20"),
            at("2026-09-18", 10),
        )

        assertEquals(StreakMood.FRESH_START, ui.mood)
    }

    /** Một bản cài mới đăng nhập vào một tài khoản có chuỗi ngày: con số là của server, cái ngày
     * thì không rõ, và không ai bị nói rằng chuỗi ngày của họ đang có nguy cơ vào một ngày mà có
     * thể họ đã làm xong. */
    @Test
    fun `an unknown last active day shows the streak without a warning`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 86, lastActiveDate = null),
            at("2026-09-18", 22),
        )

        assertEquals(StreakMood.UNVERIFIED, ui.mood)
        assertEquals("Vào học tiếp nhé!", ui.message)
        assertEquals(86, ui.streak)
    }

    @Test
    fun `a stored date this build cannot parse reads as unknown`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 86, lastActiveDate = "18-09-2026"),
            at("2026-09-18", 10),
        )

        assertEquals(StreakMood.UNVERIFIED, ui.mood)
    }

    @Test
    fun `level and band are carried through for the wide layout`() {
        val ui = streakWidgetUi(
            snapshot(dayStreak = 3, lastActiveDate = "2026-09-18", level = 34, cefr = "B1", levelFraction = 0.4f),
            at("2026-09-18", 10),
        )

        assertEquals(34, ui.level)
        assertEquals("B1", ui.cefr)
        assertEquals(0.4f, ui.levelFraction, 0.001f)
    }
}

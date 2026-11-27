package com.kma.quiz_game.data.security

import com.kma.quiz_game.BuildConfig
import com.kma.quiz_game.data.security.SecurityGuard.ThreatReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bảng chân lý của [ThreatReport].
 *
 * Đây là chỗ quyết định app có tự đóng hay không, nên nó đáng được khoá lại bằng test: một lần
 * đổi `isFatal` thành `hasAnyThreat` là đủ để bản release tự tắt trên mọi emulator -- tức trên
 * đúng cái máy mà buổi demo đang chạy.
 */
class SecurityGuardThreatReportTest {

    @Test
    fun `a clean device reports nothing`() {
        val report = ThreatReport()
        assertFalse(report.hasAnyThreat)
        assertFalse(report.isFatal)
    }

    @Test
    fun `root, debugger and hooking each close the app on their own`() {
        assertTrue(ThreatReport(isRooted = true).isFatal)
        assertTrue(ThreatReport(isDebuggerAttached = true).isFatal)
        assertTrue(ThreatReport(isHookingDetected = true).isFatal)
    }

    @Test
    fun `an emulator is recorded but only closes the app when the build opts in`() {
        val report = ThreatReport(isEmulator = true)
        // Vẫn phải xuất hiện trong báo cáo kiểm thử...
        assertTrue(report.hasAnyThreat)
        // ...nhưng chỉ đóng app khi cờ build bật, nên test này đúng ở cả hai cấu hình.
        assertEquals(BuildConfig.RASP_BLOCK_EMULATOR, report.isFatal)
    }

    @Test
    fun `an emulator that is also rooted closes the app regardless of the flag`() {
        assertTrue(ThreatReport(isEmulator = true, isRooted = true).isFatal)
    }

    @Test
    fun `anything fatal is also reportable`() {
        val fatal = listOf(
            ThreatReport(isRooted = true),
            ThreatReport(isDebuggerAttached = true),
            ThreatReport(isHookingDetected = true),
        )
        fatal.forEach { assertTrue(it.hasAnyThreat) }
    }
}

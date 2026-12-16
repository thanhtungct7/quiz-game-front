package com.kma.quiz_game.ui.screens.auth

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Kiểm tra hàm xử lý mã xác thực [resetCodeFrom] khi người dùng nhập hoặc dán vào ô nhập mã.
 */
class ResetCodeFromTest {

    @Test
    fun `a bare 6 digit code is left alone`() {
        assertEquals("123456", resetCodeFrom("123456"))
    }

    @Test
    fun `surrounding whitespace is dropped`() {
        assertEquals("123456", resetCodeFrom("  123456\n"))
    }

    @Test
    fun `non digits are filtered out`() {
        assertEquals("123456", resetCodeFrom("123-456"))
    }

    @Test
    fun `pasting a query string with code extracts the digits`() {
        assertEquals("123456", resetCodeFrom("code=123456"))
        assertEquals("123456", resetCodeFrom("token=123456"))
    }

    @Test
    fun `more than 6 digits are capped at 6`() {
        assertEquals("123456", resetCodeFrom("1234567890"))
    }

    @Test
    fun `an empty paste stays empty`() {
        assertEquals("", resetCodeFrom("   "))
    }
}

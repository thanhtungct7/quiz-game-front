package com.kma.quiz_game.ui.screens.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Các luật cho phép nộp phản chiếu ResetPasswordRequest của backend (email không rỗng,
 * mã gồm đúng 6 chữ số, mật khẩu 8-128 ký tự).
 */
class ResetPasswordUiStateTest {
    private val validEmail = "test@example.com"
    private val validCode = "123456"

    private fun state(
        email: String = validEmail,
        code: String = validCode,
        password: String = "brand-new-password",
        confirmPassword: String = "brand-new-password",
        isSubmitting: Boolean = false,
    ) = ResetPasswordUiState(
        email = email,
        code = code,
        password = password,
        confirmPassword = confirmPassword,
        isSubmitting = isSubmitting,
    )

    @Test
    fun `a matching password of the right length can be submitted`() {
        assertTrue(state().canSubmit)
    }

    @Test
    fun `a password shorter than eight characters cannot be submitted`() {
        assertFalse(state(password = "short12", confirmPassword = "short12").canSubmit)
    }

    @Test
    fun `a password longer than the backend allows cannot be submitted`() {
        val tooLong = "p".repeat(129)
        assertFalse(state(password = tooLong, confirmPassword = tooLong).canSubmit)
    }

    @Test
    fun `mismatched passwords cannot be submitted and are flagged`() {
        val mismatched = state(confirmPassword = "something-else")

        assertFalse(mismatched.canSubmit)
        assertTrue(mismatched.passwordsMismatch)
    }

    @Test
    fun `an empty confirmation is not yet a mismatch`() {
        assertFalse(state(confirmPassword = "").passwordsMismatch)
    }

    @Test
    fun `a code shorter or longer than 6 digits cannot be submitted`() {
        assertFalse(state(code = "12345").canSubmit)
        assertFalse(state(code = "1234567").canSubmit)
    }

    @Test
    fun `a non-numeric code cannot be submitted`() {
        assertFalse(state(code = "12345a").canSubmit)
    }

    @Test
    fun `a blank email cannot be submitted`() {
        assertFalse(state(email = "").canSubmit)
        assertFalse(state(email = "   ").canSubmit)
    }

    @Test
    fun `a request already in flight cannot be submitted again`() {
        assertFalse(state(isSubmitting = true).canSubmit)
    }
}

package com.kma.quiz_game.ui.screens.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifyEmailTest {
    @Test
    fun `the password can be taken only once`() {
        val pending = PendingVerification()
        pending.put("a@example.com", "strong-password")

        assertEquals("a@example.com" to "strong-password", pending.take())
        assertNull(pending.take())
    }

    @Test
    fun `only a full code can be submitted, and only once at a time`() {
        assertFalse(VerifyEmailUiState(code = "12345").canSubmit)
        assertTrue(VerifyEmailUiState(code = "123456").canSubmit)
        assertFalse(VerifyEmailUiState(code = "123456", isSubmitting = true).canSubmit)
    }
}

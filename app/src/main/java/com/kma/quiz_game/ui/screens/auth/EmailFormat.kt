package com.kma.quiz_game.ui.screens.auth

/**
 * Một phép kiểm lỏng, chỉ để bắt một địa chỉ gõ sai trước khi nó tốn một lượt đi về và một lỗi
 * 422: EmailStr của backend mới là quan toà thật. Không dùng `android.util.Patterns`, thứ là null
 * trong unit test.
 */
internal fun looksLikeEmail(value: String): Boolean = EMAIL_SHAPE.matches(value.trim())

internal const val INVALID_EMAIL_MESSAGE = "Email chưa đúng định dạng."

private val EMAIL_SHAPE = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

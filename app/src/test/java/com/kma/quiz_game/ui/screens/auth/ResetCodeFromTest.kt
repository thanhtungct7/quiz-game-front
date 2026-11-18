package com.kma.quiz_game.ui.screens.auth

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Ô nhập mã hiểu thế nào về thứ được dán vào nó.
 *
 * Trường hợp đáng quan tâm là cả cái dòng gửi qua email. Server băm đúng cái chuỗi được đưa cho
 * nó, nên một URL thì không phải một mã mà nó từng nghe tới -- và nó đáp lại bằng đúng lỗi 400 đó,
 * và đúng câu "mã không hợp lệ hoặc đã hết hạn" đó, như với một mã thật sự đã hết hạn. Chẳng có gì
 * ở đâu nói "bạn vừa dán một cái link".
 */
class ResetCodeFromTest {

    private val code = "mg0BFfh3O_JhILXgLxpChww7IHOi4mmlwjJqt01UhrA"

    @Test
    fun `a bare code is left alone`() {
        assertEquals(code, resetCodeFrom(code))
    }

    @Test
    fun `the whole emailed link yields the code`() {
        assertEquals(code, resetCodeFrom("quizgame://reset-password?token=$code"))
    }

    /** `PASSWORD_RESET_URL` có thể mang theo query của riêng nó, và token được nối thêm vào đó. */
    @Test
    fun `a link with other query parameters yields the code`() {
        assertEquals(code, resetCodeFrom("https://example.com/reset?lang=vi&token=$code"))
        assertEquals(code, resetCodeFrom("https://example.com/reset?token=$code&lang=vi"))
    }

    /** Sao chép ra từ một email thì nhặt theo cả dấu cách và ký tự xuống dòng ở hai đầu. */
    @Test
    fun `surrounding whitespace is dropped`() {
        assertEquals(code, resetCodeFrom("  $code\n"))
        assertEquals(code, resetCodeFrom("\n quizgame://reset-password?token=$code  "))
    }

    @Test
    fun `an empty paste stays empty`() {
        assertEquals("", resetCodeFrom("   "))
    }
}

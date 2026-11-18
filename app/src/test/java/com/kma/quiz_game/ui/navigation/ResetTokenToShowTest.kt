package com.kma.quiz_game.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Cái luật quyết định một link đặt lại mật khẩu có tới được màn hình hay không.
 *
 * Nó là một dòng, và nó được test vì cái lỗi nó sửa thì vô hình khi nhìn từ trong app: nav graph
 * được dựng một lần với cái token mà nó được mở cùng, nên một link thứ hai chẳng đổi gì cả và mọi
 * lần nộp đều về "mã không hợp lệ hoặc đã hết hạn" -- trong khi server thì đang từ chối rất đúng
 * một token mà người học đã thay rồi.
 */
class ResetTokenToShowTest {

    private val first = "mg0BFfh3O_JhILXgLxpChww7IHOi4mmlwjJqt01UhrA"
    private val second = "Zx1kQ2p8rT4vB7nM0sL9wE3yU6iO5aG2hJ1dF8cK4bQ"

    /** Khởi động lạnh từ một link: graph vốn đã bắt đầu ở màn hình đặt lại với nó. */
    @Test
    fun `the token the screen already shows does not navigate again`() {
        assertNull(resetTokenToShow(incoming = first, shown = first))
    }

    /** Trường hợp từng bị lỗi. Một email thứ hai, bấm vào trong lúc app đang chạy. */
    @Test
    fun `a different token has to be navigated to`() {
        assertEquals(second, resetTokenToShow(incoming = second, shown = first))
    }

    /** App được mở bình thường, rồi sau đó một link tới. */
    @Test
    fun `a first token on a graph that started at login navigates`() {
        assertEquals(first, resetTokenToShow(incoming = first, shown = null))
    }

    /** Việc tiêu dùng đặt nó về lại null; điều đó không được điều hướng đi đâu cả. */
    @Test
    fun `no token means stay put`() {
        assertNull(resetTokenToShow(incoming = null, shown = first))
        assertNull(resetTokenToShow(incoming = null, shown = null))
    }
}

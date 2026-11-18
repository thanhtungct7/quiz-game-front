package com.kma.quiz_game.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * Thứ mà chỗ này quyết định chính là khác biệt giữa "Hẹn gặp lại nhé!" và một lời nhắc. Server giờ
 * đã công bố `last_active_date`, nên những trường hợp đáng quan tâm là nó được tin, và việc phép
 * suy luận cũ vẫn phủ được một card đến từ một deployment có trước trường đó.
 */
class LastActiveAfterCardTest {

    private val today = LocalDate.parse("2026-09-18")

    /** Một bản cài mới, hoặc card đầu tiên sau một lần đăng xuất. Chuỗi ngày là của server; còn
     * hôm nay có được tính vào đó hay không thì không phải thứ máy này biết được lúc này. */
    @Test
    fun `nothing stored claims nothing`() {
        assertNull(
            lastActiveAfterCard(
                reportedDate = null,
                previousStreak = null,
                incomingStreak = 86,
                storedDate = null,
                today = today,
            )
        )
    }

    /** Toàn bộ cốt lõi của việc công bố cái cột đó: không có chuỗi ngày đã lưu, không thấy lần kết
     * toán nào trên máy này, mà widget vẫn biết người học đã học sáng nay. */
    @Test
    fun `the day the server reports is taken as it comes`() {
        val result = lastActiveAfterCard(
            reportedDate = "2026-09-18",
            previousStreak = null,
            incomingStreak = 86,
            storedDate = null,
            today = today,
        )

        assertEquals("2026-09-18", result)
    }

    /** Và nó lấn quyền một ngày mà máy này suy ra: server sở hữu cái cột mà chuỗi ngày được đếm
     * theo, và một phỏng đoán cục bộ đã cũ chính là cách một widget đi tới chỗ chậm một ngày. */
    @Test
    fun `the reported day wins over a stored one`() {
        val result = lastActiveAfterCard(
            reportedDate = "2026-09-16",
            previousStreak = 86,
            incomingStreak = 86,
            storedDate = "2026-09-17",
            today = today,
        )

        assertEquals("2026-09-16", result)
    }

    @Test
    fun `a streak the server has raised means the learner studied since this device looked`() {
        val result = lastActiveAfterCard(
            reportedDate = null,
            previousStreak = 85,
            incomingStreak = 86,
            storedDate = "2026-09-17",
            today = today,
        )

        assertEquals("2026-09-18", result)
    }

    /** Không thì mọi lần làm mới màn hình học sẽ bị đọc thành một lesson. */
    @Test
    fun `an unchanged streak leaves the stored day alone`() {
        val result = lastActiveAfterCard(
            reportedDate = null,
            previousStreak = 86,
            incomingStreak = 86,
            storedDate = "2026-09-17",
            today = today,
        )

        assertEquals("2026-09-17", result)
    }

    /** Một chuỗi ngày đã đứt rồi bắt đầu lại ở nơi khác. Khẳng định thiếu là hướng an toàn: widget
     * cứ tiếp tục đòi một lesson cho tới khi máy này kết toán được một cái. */
    @Test
    fun `a lower streak claims nothing new`() {
        val result = lastActiveAfterCard(
            reportedDate = null,
            previousStreak = 86,
            incomingStreak = 1,
            storedDate = "2026-09-15",
            today = today,
        )

        assertEquals("2026-09-15", result)
    }
}

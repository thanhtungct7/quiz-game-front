package com.kma.quiz_game.data.widget

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Một thời điểm thuộc về ngày nào theo lịch, xét cho mục đích chuỗi ngày.
 *
 * Độ lệch múi giờ không phải của điện thoại: server đếm ngày theo UTC+7
 * (`services/game/streak.py`, `STREAK_TZ`), và một widget dùng múi giờ của máy sẽ nói với một
 * người học đang ở nước ngoài rằng chuỗi ngày của họ vẫn an toàn vào một ngày server đã đóng rồi
 * -- hoặc điều ngược lại, mà cái đó còn tệ hơn.
 *
 * Ngày được lưu và so sánh dưới dạng chuỗi ISO `yyyy-MM-dd`, đúng dạng của cột `last_active_date`
 * ở backend, nên một snapshot do bản build này ghi ra thì bản kế tiếp vẫn đọc được.
 */
object StreakClock {

    val ZONE: ZoneOffset = ZoneOffset.ofHours(7)

    fun today(nowMillis: Long): LocalDate =
        Instant.ofEpochMilli(nowMillis).atZone(ZONE).toLocalDate()

    /** Giờ trong ngày của người học, 0..23 -- thứ quyết định widget hiện câu nào. */
    fun hourOfDay(nowMillis: Long): Int =
        Instant.ofEpochMilli(nowMillis).atZone(ZONE).hour

    /** Null với một ngày đã lưu bị thiếu hoặc hỏng dạng chứ không throw: store sống lâu hơn một
     * bản build, và một entry xấu không được làm widget không dựng lên được. */
    fun parseOrNull(value: String?): LocalDate? =
        value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}

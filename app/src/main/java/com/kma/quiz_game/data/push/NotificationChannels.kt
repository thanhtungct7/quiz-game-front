package com.kma.quiz_game.data.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/**
 * Mỗi loại push một channel, để người học có thể tắt tiếng tin tức mùa giải trong cài đặt hệ
 * thống mà vẫn giữ lời nhắc chuỗi ngày -- hoặc ngược lại. Hiện tại đó là toàn bộ phần cài đặt
 * push của app.
 */
object NotificationChannels {
    /** Phải khớp `STREAK_CHANNEL`, `SEASON_CHANNEL`, `QUEST_CHANNEL` và `REVIEW_CHANNEL` trong
     * `messages.py` của backend. */
    const val STREAK = "streak"
    const val SEASON = "season"
    const val QUEST = "quest"
    const val REVIEW = "review"

    /** An toàn ở mọi lần khởi động: tạo một channel đã tồn tại chỉ làm mới tên và mô tả của nó. */
    fun createAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(STREAK, "Nhắc học mỗi ngày", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Nhắc bạn vào học để giữ chuỗi ngày học." },
                NotificationChannel(SEASON, "Mùa giải", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Báo khi mùa giải xếp hạng mới bắt đầu." },
                NotificationChannel(QUEST, "Nhiệm vụ ngày", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Nhắc buổi tối khi còn nhiệm vụ hoặc rương chưa nhận." },
                NotificationChannel(REVIEW, "Nhắc ôn tập", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Nhắc buổi trưa khi có từ và ngữ pháp đến hạn ôn." },
            ),
        )
    }
}

package com.kma.quiz_game.data.push

/**
 * Nơi một push notification được bấm vào nên dẫn tới.
 *
 * Backend đặt một trong các giá trị này vào trường data `route` của message -- xem
 * `duo-game-back/app/services/notification/messages.py`. Khi hệ thống tự vẽ notification (app ở
 * background), FCM đưa các trường data cho activity được khởi chạy dưới dạng intent extra, và
 * [DuoMessagingService] cũng đặt đúng extra đó lên những notification nó tự vẽ, nên dù đường nào
 * thì một cú bấm cũng tới `MainActivity` theo cùng một lối.
 */
enum class PushRoute(val wireName: String) {
    LEARN("learn"),
    LEADERBOARD("leaderboard"),
    QUESTS("quests"),
    REVIEW("review"),
    ;

    companion object {
        const val EXTRA_KEY = "route"

        /** Null cho route thiếu hoặc lạ: một server mới hơn không được làm sập một app cũ hơn. */
        fun fromWire(value: String?): PushRoute? = entries.firstOrNull { it.wireName == value }
    }
}

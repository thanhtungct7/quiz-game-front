package com.kma.quiz_game.ui.widget

import com.kma.quiz_game.data.local.StreakSnapshot
import com.kma.quiz_game.data.widget.StreakClock
import java.time.temporal.ChronoUnit

/**
 * Widget đang mang bộ mặt nào. Bảng màu và linh vật đi theo giá trị này chứ không theo phần chữ,
 * nên một câu mới không bao giờ âm thầm đổi màu của cái card.
 */
enum class StreakMood {
    SIGNED_OUT,
    FRESH_START,
    DONE_TODAY,
    MORNING,
    DAYTIME,
    AT_RISK,
    UNVERIFIED,
}

/** Mọi thứ widget vẽ ra, không còn đồng hồ và không còn phần lưu trữ nào trong đó. */
data class StreakWidgetUi(
    val streak: Int,
    val message: String,
    val mood: StreakMood,
    val level: Int = 0,
    val cefr: String = "",
    val levelFraction: Float = 0f,
) {
    /** Một chuỗi ngày bằng không thì chẳng đáng một ngọn lửa -- cùng quyết định mà
     * `UserProgressBar` đưa ra trong app. */
    val showStreak: Boolean get() = streak > 0
}

/** Từ lúc lời nhắc buổi tối được gửi đi. Cố ý dùng đúng giá trị mặc định `streak_reminder_hour`
 * của backend, để widget trở nên gấp gáp đúng vào giờ mà push tới chứ không vào một giờ riêng
 * của nó. */
private const val REMINDER_HOUR = 20
private const val MORNING_ENDS_HOUR = 12

/**
 * Vẽ gì, dựa trên những gì app biết lần cuối và bây giờ là mấy giờ.
 *
 * Thuần khiết là cố ý -- logic thật duy nhất của widget chính là cái quyết định này, và nó đáng
 * được kiểm thử ở mọi nhánh mà không cần một launcher, một DataStore hay một cái đồng hồ.
 *
 * Có hai điều làm nó ít hiển nhiên hơn một `when` trên con số chuỗi ngày:
 *
 * - **Một chuỗi ngày đã lưu thì hết hiệu lực.** Con số đó là bất cứ thứ gì server nói lần cuối, và
 *   nó nằm trong store trong khi ngày tháng vẫn trôi. Một chuỗi ngày mà ngày hoạt động cuối còn cũ
 *   hơn hôm qua thì đã đứt rồi -- server sẽ bắt đầu lại nó ở mức 1 ở lesson kế tiếp
 *   (`streak_after`) -- nên nó được hiện ra là đã mất chứ không phải một con số mà app rồi sẽ phải rút lại.
 * - **Ngày hoạt động cuối có thể không rõ.** Chỉ một lần kết toán được thấy trên máy này mới ghi
 *   nhận nó, nên một bản cài mới đăng nhập vào một tài khoản có chuỗi ngày dài thì có con số mà
 *   chẳng biết hôm nay có được tính hay không. Đó là [StreakMood.UNVERIFIED]: chuỗi ngày vẫn được
 *   hiện, nhưng không ai bị nói rằng chuỗi ngày của họ đang có nguy cơ vào một ngày mà có thể họ đã
 *   làm xong rồi.
 */
fun streakWidgetUi(snapshot: StreakSnapshot, nowMillis: Long): StreakWidgetUi {
    val base = StreakWidgetUi(
        streak = 0,
        message = "",
        mood = StreakMood.SIGNED_OUT,
        level = snapshot.level,
        cefr = snapshot.cefr,
        levelFraction = snapshot.levelFraction,
    )
    if (!snapshot.signedIn) {
        return base.copy(message = "Đăng nhập để học")
    }

    val today = StreakClock.today(nowMillis)
    val lastActive = StreakClock.parseOrNull(snapshot.lastActiveDate)
    val daysSince = lastActive?.let { ChronoUnit.DAYS.between(it, today) }

    // Một chuỗi ngày mà store không còn bảo đảm được nữa. Tính cả trường hợp đồng hồ bị đẩy lùi, khi
    // `daysSince` âm: một khoảng trống không rõ thì không phải bằng chứng của một chuỗi ngày còn sống.
    val expired = daysSince != null && (daysSince > 1 || daysSince < 0)
    if (snapshot.dayStreak <= 0 || expired) {
        return base.copy(mood = StreakMood.FRESH_START, message = "Bắt đầu chuỗi hôm nay!")
    }

    val streak = snapshot.dayStreak
    return when {
        daysSince == null ->
            base.copy(streak = streak, mood = StreakMood.UNVERIFIED, message = "Vào học tiếp nhé!")

        daysSince == 0L ->
            base.copy(streak = streak, mood = StreakMood.DONE_TODAY, message = "Hẹn gặp lại nhé!")

        StreakClock.hourOfDay(nowMillis) < MORNING_ENDS_HOUR ->
            base.copy(streak = streak, mood = StreakMood.MORNING, message = "Học sớm nhé?")

        StreakClock.hourOfDay(nowMillis) < REMINDER_HOUR ->
            base.copy(streak = streak, mood = StreakMood.DAYTIME, message = "Giữ chuỗi $streak ngày nhé!")

        else ->
            base.copy(streak = streak, mood = StreakMood.AT_RISK, message = "Sắp mất chuỗi rồi!")
    }
}

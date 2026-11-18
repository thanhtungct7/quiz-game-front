package com.kma.quiz_game.data.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.kma.quiz_game.data.local.WidgetStateStore
import com.kma.quiz_game.data.remote.dto.SelfProfileDto
import com.kma.quiz_game.ui.widget.StreakWidget
import kotlin.coroutines.cancellation.CancellationException

/**
 * Nơi duy nhất app nói cho màn hình chính biết nó vừa học được gì.
 *
 * Mọi thứ có thể làm widget dịch chuyển đều đi qua đây -- một card profile, một lần kết toán, một
 * lần đăng xuất -- để snapshot và lần vẽ lại không bao giờ trôi lệch khỏi nhau: ghi mà không vẽ
 * lại thì để một card cũ nằm trên màn hình chính tới lượt cập nhật nửa giờ kế tiếp, còn vẽ lại mà
 * không ghi thì vẽ đúng thứ cũ ra lần nữa.
 *
 * Nó với tay lên `ui.widget` để lấy [StreakWidget], hướng đi sai với một class ở tầng dữ liệu và
 * đó là cố ý: `updateAll` là cách duy nhất Glance hỗ trợ để xin một lần vẽ lại, và nó nhận vào
 * chính instance của widget. Phương án kia -- tự tay phát một broadcast `APPWIDGET_UPDATE` -- sẽ
 * đánh đổi một dòng import để lấy một lối cập nhật thứ hai chưa được kiểm thử.
 */
class WidgetSync(
    private val context: Context,
    private val store: WidgetStateStore,
) {

    /** `GET /profile/me` đã về. Mang theo level và bậc mà layout rộng vẽ ra, chuỗi ngày đúng như
     * server tính ngay lúc này, và ngày nó được giữ gìn lần cuối -- đó mới là thứ cho phép widget
     * phân biệt "hôm nay xong rồi" với "vẫn còn nợ một lesson" mà không cần thấy lần kết toán.
     * Xem [WidgetStateStore.writeCard] để biết nó vẫn phải đoán với những deployment cũ nào. */
    suspend fun onCard(card: SelfProfileDto) = bestEffort {
        val now = System.currentTimeMillis()
        store.writeCard(
            dayStreak = card.dayStreak,
            bestDayStreak = card.bestDayStreak,
            level = card.level,
            cefr = card.cefr,
            levelFraction = card.levelFraction,
            lastActiveDate = card.lastActiveDate,
            today = StreakClock.today(now),
            nowMillis = now,
        )
        redraw()
    }

    /**
     * Một battle trong bài học hoặc một match duo vừa kết toán.
     *
     * Đây là bằng chứng trực tiếp duy nhất app có được rằng hôm nay đã học, và đó là lý do widget
     * có thể nói "Hẹn gặp lại nhé!" ngay khi một trận đấu kết thúc thay vì chờ màn hình học làm
     * mới card.
     */
    suspend fun onSettlement(dayStreak: Int, bestDayStreak: Int) = bestEffort {
        val now = System.currentTimeMillis()
        store.writeStreak(
            dayStreak = dayStreak,
            bestDayStreak = bestDayStreak,
            today = StreakClock.today(now),
            nowMillis = now,
        )
        redraw()
    }

    suspend fun onSignedOut() = bestEffort {
        store.clear()
        redraw()
    }

    private suspend fun redraw() {
        StreakWidget().updateAll(context)
    }

    /**
     * Nuốt hết mọi thứ, mà đó chính là chủ ý: những hàm này được gọi từ trong một lần làm mới
     * profile và từ trong các collector của socket đang dẫn một trận đấu. Một lần ghi DataStore
     * thất bại vì đĩa đầy, hay một `updateAll` đúng lúc launcher đang phục hồi, không được biến
     * một lần làm mới tốt đẹp thành một lỗi trên màn hình -- và càng không được huỷ cái collector
     * đang chuyển giao một match.
     *
     * Việc bị huỷ là điều duy nhất vẫn lan tiếp: nuốt nó sẽ để lại công việc vẫn chạy trong một
     * scope đã bị dẹp rồi, mà đó đúng là điều một lần đăng xuất gây ra cho chúng.
     */
    private suspend fun bestEffort(block: suspend () -> Unit) {
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            // Cố ý bỏ qua.
        }
    }
}

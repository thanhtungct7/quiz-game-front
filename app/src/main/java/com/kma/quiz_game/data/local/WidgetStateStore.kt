package com.kma.quiz_game.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

// Store riêng chứ không thêm vài key nữa vào `settings`: chỗ này bị đọc trong lượt cập nhật của
// launcher, lúc app có thể không chạy, và nó bị xoá khi đăng xuất -- cả hai điều đó đều không
// đúng với theme.
private val Context.widgetDataStore by preferencesDataStore(name = "widget_state")

/**
 * Toàn bộ những gì widget ngoài màn hình chính vẽ ra, tính tới lần cuối app còn biết.
 *
 * Widget không bao giờ gọi mạng: launcher có thể xin vẽ lại khi không có session, không có mạng
 * và app không chạy, mà một widget đi ra server thì hoặc làm nghẽn lượt đó hoặc hiện một vòng
 * xoay ngay trên màn hình chính. Nên app ghi vào đây mỗi lần nó biết thêm điều gì -- xem
 * `WidgetSync` -- còn widget thì chỉ đọc.
 *
 * [lastActiveDate] là `last_active_date` của server khi có, còn không thì được suy ra ở local từ
 * các lần kết toán mà máy này thấy -- nên nó vẫn có thể null trên bản cài mới nói chuyện với một
 * deployment có trước khi trường đó ra đời. [StreakWidgetUi] coi đó là "không rõ" chứ không đoán.
 */
data class StreakSnapshot(
    val signedIn: Boolean = false,
    val dayStreak: Int = 0,
    val bestDayStreak: Int = 0,
    val level: Int = 0,
    val cefr: String = "",
    val levelFraction: Float = 0f,
    /** ISO `yyyy-MM-dd` theo UTC+7, hoặc null nếu bản cài này chưa từng ghi nhận một ngày học nào. */
    val lastActiveDate: String? = null,
    val updatedAtMillis: Long = 0L,
)

/**
 * Chuỗi ngày trên card nói người học hoạt động lần cuối vào ngày nào.
 *
 * [reportedDate] là `last_active_date` của `GET /profile/me` và nó chốt hạ luôn: đây chính là cột
 * mà server dùng để đếm chuỗi ngày, nên không có gì phải suy ra và không có máy nào khác để mà
 * tranh chấp.
 *
 * Mọi thứ bên dưới nó là nhánh dự phòng cho một card về mà không có trường đó -- app này nói
 * chuyện với một deployment cũ hơn trường đó. Một chuỗi ngày server báo *cao hơn* con số lưu ở
 * đây thì chỉ có thể nghĩa là người học đã học thêm kể từ lần máy này nhìn vào, nên ghi nhận là
 * hôm nay. Mọi trường hợp khác thì để nguyên ngày đã lưu:
 *
 * - **Không có chuỗi ngày nào đã lưu** ([previousStreak] null) là bản cài mới hoặc card đầu tiên
 *   sau một lần đăng xuất. Con số là của server và máy này không biết hôm nay có được tính vào
 *   đó hay không, nên không khẳng định gì; widget thể hiện điều đó bằng trạng thái chưa xác thực
 *   của [StreakWidgetUi] chứ không nói với ai rằng họ đã học xong trong ngày.
 * - **Chuỗi ngày bằng hoặc thấp hơn** thì chẳng nói lên điều gì mới. Cứ thế ghi hôm nay vào sẽ
 *   biến mọi lần làm mới profile thành "đã học hôm nay", và widget sẽ chẳng bao giờ gọi ai quay lại.
 *
 * Trường hợp duy nhất nó khẳng định ít hơn thực tế là chuỗi ngày vừa bắt đầu lại ở mức 1 trên một
 * máy khác hôm nay: widget vẫn tiếp tục hiện "bắt đầu chuỗi ngày" cho tới khi máy này kết toán
 * được điều gì. Khẳng định thiếu là cái sai an toàn hơn -- cái sai ngược lại nói với người học
 * rằng chuỗi ngày của họ vẫn an toàn trong khi nó sắp đứt.
 */
internal fun lastActiveAfterCard(
    reportedDate: String?,
    previousStreak: Int?,
    incomingStreak: Int,
    storedDate: String?,
    today: LocalDate,
): String? = when {
    reportedDate != null -> reportedDate
    previousStreak == null -> storedDate
    incomingStreak > previousStreak -> today.toString()
    else -> storedDate
}

class WidgetStateStore(private val context: Context) {

    private object Keys {
        val SIGNED_IN = booleanPreferencesKey("signed_in")
        val DAY_STREAK = intPreferencesKey("day_streak")
        val BEST_DAY_STREAK = intPreferencesKey("best_day_streak")
        val LEVEL = intPreferencesKey("level")
        val CEFR = stringPreferencesKey("cefr")
        val LEVEL_FRACTION = floatPreferencesKey("level_fraction")
        val LAST_ACTIVE_DATE = stringPreferencesKey("last_active_date")
        val UPDATED_AT = longPreferencesKey("updated_at")
    }

    val snapshot: Flow<StreakSnapshot> = context.widgetDataStore.data.map { it.toSnapshot() }

    /** Một lần đọc duy nhất, cho lượt cập nhật của widget -- nơi không thể ngồi quan sát một flow. */
    suspend fun current(): StreakSnapshot = snapshot.first()

    /** Card profile, đúng như `GET /profile/me` vừa trả về. Xem [lastActiveAfterCard] để biết
     * phần duy nhất trong đó được suy ra chứ không phải đọc thẳng. */
    suspend fun writeCard(
        dayStreak: Int,
        bestDayStreak: Int,
        level: Int,
        cefr: String,
        levelFraction: Float,
        lastActiveDate: String?,
        today: LocalDate,
        nowMillis: Long,
    ) {
        context.widgetDataStore.edit { prefs ->
            val lastActive = lastActiveAfterCard(
                reportedDate = lastActiveDate,
                previousStreak = prefs[Keys.DAY_STREAK],
                incomingStreak = dayStreak,
                storedDate = prefs[Keys.LAST_ACTIVE_DATE],
                today = today,
            )
            prefs[Keys.SIGNED_IN] = true
            prefs[Keys.DAY_STREAK] = dayStreak
            prefs[Keys.BEST_DAY_STREAK] = bestDayStreak
            prefs[Keys.LEVEL] = level
            prefs[Keys.CEFR] = cefr
            prefs[Keys.LEVEL_FRACTION] = levelFraction
            prefs[Keys.UPDATED_AT] = nowMillis
            if (lastActive != null) prefs[Keys.LAST_ACTIVE_DATE] = lastActive
        }
    }

    /**
     * Một lần kết toán vừa trả thưởng, và đó là bằng chứng trực tiếp duy nhất máy này có được về
     * việc người học đã học hôm nay -- nên khác với [writeCard], nó luôn ghi nhận ngày.
     */
    suspend fun writeStreak(dayStreak: Int, bestDayStreak: Int, today: LocalDate, nowMillis: Long) {
        context.widgetDataStore.edit { prefs ->
            prefs[Keys.SIGNED_IN] = true
            prefs[Keys.DAY_STREAK] = dayStreak
            prefs[Keys.BEST_DAY_STREAK] = maxOf(bestDayStreak, dayStreak)
            prefs[Keys.LAST_ACTIVE_DATE] = today.toString()
            prefs[Keys.UPDATED_AT] = nowMillis
        }
    }

    /** Đăng xuất. Mọi thứ đều đi, không riêng cờ session: một chuỗi ngày còn nằm trên màn hình
     * chính là của tài khoản trước, và nó sẽ cứ hiện ra cho người đăng nhập kế tiếp. */
    suspend fun clear() {
        context.widgetDataStore.edit { it.clear() }
    }

    private fun Preferences.toSnapshot() = StreakSnapshot(
        signedIn = this[Keys.SIGNED_IN] == true,
        dayStreak = this[Keys.DAY_STREAK] ?: 0,
        bestDayStreak = this[Keys.BEST_DAY_STREAK] ?: 0,
        level = this[Keys.LEVEL] ?: 0,
        cefr = this[Keys.CEFR].orEmpty(),
        levelFraction = this[Keys.LEVEL_FRACTION] ?: 0f,
        lastActiveDate = this[Keys.LAST_ACTIVE_DATE],
        updatedAtMillis = this[Keys.UPDATED_AT] ?: 0L,
    )
}

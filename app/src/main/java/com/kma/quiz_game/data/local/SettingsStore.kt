package com.kma.quiz_game.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// File riêng chứ không phải một key trong `auth_tokens`: đăng xuất là xoá sạch store đó, mà một
// người chơi đăng xuất thì không nên bị reset luôn cả lựa chọn màu sắc cùng với session.
private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** App vẽ theo bộ màu nào, và có để điện thoại tự quyết hay không. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    /**
     * Phân giải theo đúng thiết lập hiện tại của điện thoại.
     *
     * [SYSTEM] là mặc định vì nó là lựa chọn duy nhất còn tiếp tục đi theo điện thoại sau khi
     * người chơi thôi nghĩ về nó -- hai lựa chọn kia là cố ý ghi đè.
     */
    fun isDark(systemInDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemInDark
        LIGHT -> false
        DARK -> true
    }

    val label: String
        get() = when (this) {
            SYSTEM -> "Theo hệ thống"
            LIGHT -> "Sáng"
            DARK -> "Tối"
        }

    companion object {
        /** Giá trị lưu bị lạ hoặc không có thì đọc ra [SYSTEM] chứ không throw: store sống lâu
         * hơn một bản build, và một entry bị đổi tên không được làm app không mở lên được. */
        fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

/**
 * Các tuỳ chọn thuộc về bản cài chứ không thuộc về tài khoản.
 *
 * Cùng dạng với `TokenStore`: một DataStore, một object chứa key, mỗi giá trị một `Flow`. Không
 * thứ gì ở đây được gửi lên server -- theme là thuộc tính của chiếc điện thoại này, và đồng bộ nó
 * sẽ có nghĩa là một người chơi dùng hai máy không thể để tablet tối và điện thoại sáng.
 */
class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LEARN_INTRO_SEEN = booleanPreferencesKey("learn_intro_seen")
        val CONVERSATION_VOICE_ON = booleanPreferencesKey("conversation_voice_on")
    }

    val themeMode: Flow<ThemeMode> =
        context.settingsDataStore.data.map { ThemeMode.fromStored(it[Keys.THEME_MODE]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    /**
     * Người học đã xem lời giải thích một lần cho dải header hay chưa.
     *
     * Không có thì đọc ra false, nên một tài khoản nâng cấp lên bản build này sẽ được xem một
     * lần. Giữ ở đây thay vì trên server vì nó nói về bản cài này: cùng một người nhưng trên
     * chiếc điện thoại thứ hai thì *ở đó* họ chưa xem, và đó mới là lúc đáng hiện nó ra.
     */
    val hasSeenLearnIntro: Flow<Boolean> =
        context.settingsDataStore.data.map { it[Keys.LEARN_INTRO_SEEN] == true }

    suspend fun markLearnIntroSeen() {
        context.settingsDataStore.edit { prefs -> prefs[Keys.LEARN_INTRO_SEEN] = true }
    }

    /**
     * AI có đọc thành tiếng lời của nó trong một buổi hội thoại luyện tập hay không. Bật, trừ khi
     * người học đã tắt tiếng -- chẳng hạn ở nơi cần yên lặng -- và nó tắt cho tới khi họ bật lại.
     */
    val conversationVoiceOn: Flow<Boolean> =
        context.settingsDataStore.data.map { it[Keys.CONVERSATION_VOICE_ON] != false }

    suspend fun setConversationVoiceOn(on: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.CONVERSATION_VOICE_ON] = on }
    }
}

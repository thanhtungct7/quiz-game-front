package com.kma.quiz_game.data.remote

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kma.quiz_game.data.remote.dto.TokenResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.authDataStore by preferencesDataStore(name = "auth_tokens")

/** Lưu token + user id của session hiện tại để sống qua những lần khởi động lại app. */
class TokenStore(private val context: Context) {
    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val USER_ID = stringPreferencesKey("user_id")
    }

    val accessToken: Flow<String?> = context.authDataStore.data.map { it[Keys.ACCESS_TOKEN] }
    val refreshToken: Flow<String?> = context.authDataStore.data.map { it[Keys.REFRESH_TOKEN] }
    val currentUserId: Flow<String?> = context.authDataStore.data.map { it[Keys.USER_ID] }

    /** Session đầy đủ của lần đăng nhập/đăng ký: các token cùng người dùng sở hữu chúng. */
    suspend fun saveSession(tokens: TokenResponse, userId: String) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = tokens.accessToken
            prefs[Keys.REFRESH_TOKEN] = tokens.refreshToken
            prefs[Keys.USER_ID] = userId
        }
    }

    /** Do [AuthInterceptor] gọi sau một lần refresh âm thầm -- không chạm tới user id. */
    suspend fun saveTokens(tokens: TokenResponse) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = tokens.accessToken
            prefs[Keys.REFRESH_TOKEN] = tokens.refreshToken
        }
    }

    suspend fun clear() {
        context.authDataStore.edit { it.clear() }
    }
}

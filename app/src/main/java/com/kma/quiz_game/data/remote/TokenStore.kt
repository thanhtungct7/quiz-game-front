package com.kma.quiz_game.data.remote

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.kma.quiz_game.data.remote.dto.TokenResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow


/** Lưu token + user id của session hiện tại để sống qua những lần khởi động lại app. */
class TokenStore(private val context: Context) {
    private val masterKey: MasterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()
        
    private val securePrefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "auth_data_store",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    private val _accessToken = MutableStateFlow(securePrefs.getString(KEY_ACCESS_TOKEN, null))
    val accessToken: StateFlow<String?> = _accessToken.asStateFlow()
    
    private val _refreshToken = MutableStateFlow(securePrefs.getString(KEY_REFRESH_TOKEN, null))
    val refreshToken: StateFlow<String?> = _refreshToken.asStateFlow()
    
    private val _currentUserId = MutableStateFlow(securePrefs.getString(KEY_USER_ID, null))
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()

    /** Session đầy đủ của lần đăng nhập/đăng ký: các token cùng người dùng sở hữu chúng. */
    fun saveSession(tokens: TokenResponse, userId: String) {
        securePrefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokens.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .putString(KEY_USER_ID, userId)
            .apply()

        _accessToken.value = tokens.accessToken
        _refreshToken.value = tokens.refreshToken
        _currentUserId.value = userId
    }

    /** Do [AuthInterceptor] gọi sau một lần refresh âm thầm -- không chạm tới user id. */
    fun saveTokens(tokens: TokenResponse) {
        securePrefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokens.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .apply()

        _accessToken.value = tokens.accessToken
        _refreshToken.value = tokens.refreshToken
    }

    fun clear() {
        securePrefs.edit().clear().apply()
        _accessToken.value = null
        _refreshToken.value = null
        _currentUserId.value = null
    }
    
    companion object {
        private const val KEY_ACCESS_TOKEN = "enc_access_token"
        private const val KEY_REFRESH_TOKEN = "enc_refresh_token"
        private const val KEY_USER_ID = "enc_user_id"
    }
}

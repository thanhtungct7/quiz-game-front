package com.kma.quiz_game.data.remote

import com.kma.quiz_game.data.remote.api.AuthApi
import com.kma.quiz_game.data.remote.dto.RefreshTokenRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Gắn access token hiện tại vào mọi request và, khi gặp 401, âm thầm làm mới nó qua
 * [AuthApi.refresh] rồi thử lại một lần. [authApiProvider] phải trỏ tới một instance Retrofit
 * không xác thực, để chính lời gọi refresh không bao giờ đệ quy ngược vào interceptor này.
 *
 * Chạy trên dispatcher nền của OkHttp (không bao giờ là UI thread), nên việc block chờ các Flow
 * token ở đây là khuôn mẫu chuẩn và được chấp nhận -- không phải chuyện block main thread.
 */
class AuthInterceptor(
    private val tokenStore: TokenStore,
    private val authApiProvider: () -> AuthApi,
) : Interceptor {
    private val refreshMutex = Mutex()

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val accessToken = runBlocking { tokenStore.accessToken.first() }
        val authorizedRequest = if (accessToken != null) {
            originalRequest.newBuilder().header("Authorization", "Bearer $accessToken").build()
        } else {
            originalRequest
        }

        val response = chain.proceed(authorizedRequest)
        if (response.code != 401 || accessToken == null) return response
        response.close()

        val newAccessToken = runBlocking { refreshAccessToken(accessToken) }
            ?: return response // refresh thất bại/không có refresh token -- phía gọi thấy đúng lỗi 401 ban đầu

        val retryRequest = originalRequest.newBuilder()
            .header("Authorization", "Bearer $newAccessToken")
            .build()
        return chain.proceed(retryRequest)
    }

    /** Refresh kiểu single-flight: các lỗi 401 xảy ra đồng thời đều chờ trên cùng một mutex, và
     * mọi kẻ chờ sau người đầu tiên thấy token đã đổi nên dùng lại nó thay vì refresh lần nữa. */
    private suspend fun refreshAccessToken(staleAccessToken: String): String? =
        refreshMutex.withLock {
            val current = tokenStore.accessToken.first()
            if (current != staleAccessToken) return@withLock current

            val refreshToken = tokenStore.refreshToken.first() ?: return@withLock null
            try {
                val tokens = authApiProvider().refresh(RefreshTokenRequest(refreshToken))
                tokenStore.saveTokens(tokens)
                tokens.accessToken
            } catch (e: Exception) {
                tokenStore.clear()
                null
            }
        }
}

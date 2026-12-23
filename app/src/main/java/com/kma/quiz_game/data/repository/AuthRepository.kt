package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.remote.TokenStore
import com.kma.quiz_game.data.remote.api.AuthApi
import com.kma.quiz_game.data.remote.api.UsersApi
import com.kma.quiz_game.data.remote.dto.ForgotPasswordRequest
import com.kma.quiz_game.data.remote.dto.GoogleLoginRequest
import com.kma.quiz_game.data.remote.dto.LoginRequest
import com.kma.quiz_game.data.remote.dto.RefreshTokenRequest
import com.kma.quiz_game.data.remote.dto.RegisterRequest
import com.kma.quiz_game.data.remote.dto.ResendVerificationRequest
import com.kma.quiz_game.data.remote.dto.ResetPasswordRequest
import com.kma.quiz_game.data.remote.dto.TokenResponse
import com.kma.quiz_game.data.remote.dto.VerifyEmailRequest
import com.kma.quiz_game.data.remote.throwIfUnsuccessful
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class AuthRepository(
    private val authApi: AuthApi,
    private val usersApi: UsersApi,
    private val tokenStore: TokenStore,
) {
    val currentUserId: Flow<String?> = tokenStore.currentUserId
    val isLoggedIn: Flow<Boolean> = currentUserId.map { it != null }

    /** Tạo tài khoản và gửi mã xác minh. Chưa có session nào cho tới [verifyEmail]. */
    suspend fun register(email: String, password: String, username: String?): Result<Unit> =
        runCatching {
            authApi.register(RegisterRequest(email, password, username)).throwIfUnsuccessful()
        }

    /** Xác minh email bằng mã đã gửi, rồi đăng nhập luôn. */
    suspend fun verifyEmail(email: String, password: String, code: String): Result<Unit> =
        runCatching {
            establishSession { authApi.verifyEmail(VerifyEmailRequest(email, password, code)) }
        }

    suspend fun resendVerification(email: String): Result<Unit> = runCatching {
        authApi.resendVerification(ResendVerificationRequest(email)).throwIfUnsuccessful()
    }

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        establishSession { authApi.login(LoginRequest(email, password)) }
    }

    /** [idToken] là một Google ID token lấy qua Google Sign-In, có audience giới hạn vào web
     * client id mà backend đã cấu hình (xem BuildConfig.GOOGLE_WEB_CLIENT_ID). */
    suspend fun loginWithGoogle(idToken: String): Result<Unit> = runCatching {
        establishSession { authApi.google(GoogleLoginRequest(idToken)) }
    }

    /**
     * Xin một link đặt lại mật khẩu. Thành công kể cả với địa chỉ không có tài khoản -- backend
     * đằng nào cũng trả 202 để endpoint này không bị dùng để dò xem email nào đã đăng ký, và UI
     * phải giữ lời hứa đó bằng cách hiện đúng một thông báo xác nhận như nhau.
     */
    suspend fun requestPasswordReset(email: String): Result<Unit> = runCatching {
        authApi.forgotPassword(ForgotPasswordRequest(email)).throwIfUnsuccessful()
    }

    /**
     * Tiêu dùng token một lần từ email đặt lại mật khẩu. Không có session nào được lập: backend
     * thu hồi mọi refresh token như một phần của việc đặt lại, nên người dùng tự đăng nhập lại.
     */
    suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit> = runCatching {
        authApi.resetPassword(ResetPasswordRequest(email, code, newPassword)).throwIfUnsuccessful()
    }

    private suspend fun establishSession(obtainTokens: suspend () -> TokenResponse) {
        val tokens = obtainTokens()
        // TokenResponse không có user id -- nên lưu token trước, để lời gọi có xác thực bên dưới
        // (đi qua AuthInterceptor) thực sự xác thực được.
        tokenStore.saveTokens(tokens)
        val user = usersApi.getCurrentUser()
        tokenStore.saveSession(tokens, user.id)
    }

    suspend fun logout() {
        val refreshToken = tokenStore.refreshToken.first()
        if (refreshToken != null) {
            runCatching { authApi.logout(RefreshTokenRequest(refreshToken)) }
        }
        tokenStore.clear()
    }
}

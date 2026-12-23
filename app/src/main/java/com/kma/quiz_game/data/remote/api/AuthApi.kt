package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.ForgotPasswordRequest
import com.kma.quiz_game.data.remote.dto.GoogleLoginRequest
import com.kma.quiz_game.data.remote.dto.LoginRequest
import com.kma.quiz_game.data.remote.dto.RefreshTokenRequest
import com.kma.quiz_game.data.remote.dto.RegisterRequest
import com.kma.quiz_game.data.remote.dto.ResendVerificationRequest
import com.kma.quiz_game.data.remote.dto.ResetPasswordRequest
import com.kma.quiz_game.data.remote.dto.TokenResponse
import com.kma.quiz_game.data.remote.dto.VerifyEmailRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/** Các endpoint không cần xác thực -- phục vụ từ một instance Retrofit không có AuthInterceptor,
 * nên gọi [refresh] ở đây không bao giờ đệ quy vào một lần refresh khác. */
interface AuthApi {
    /** 202: tài khoản đã tạo và mã xác minh đang được gửi. Chưa đăng nhập được cho tới
     * [verifyEmail]. */
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<Unit>

    /** Trả luôn một cặp token khi mã đúng; 400 khi mã sai hoặc đã hết hạn. */
    @POST("auth/verify-email")
    suspend fun verifyEmail(@Body body: VerifyEmailRequest): TokenResponse

    @POST("auth/resend-verification")
    suspend fun resendVerification(@Body body: ResendVerificationRequest): Response<Unit>

    /** 403 khi mật khẩu đúng nhưng email chưa xác minh. */
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): TokenResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshTokenRequest): TokenResponse

    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshTokenRequest): Response<Unit>

    @POST("auth/google")
    suspend fun google(@Body body: GoogleLoginRequest): TokenResponse

    /** Luôn trả 202, dù địa chỉ đó có tài khoản hay không -- backend từ chối nói là đằng nào,
     * nên app cũng không được nói. */
    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequest): Response<Unit>

    /** 204 khi thành công; 400 kèm thông điệp `detail` khi token lạ, đã dùng hoặc đã hết hạn. */
    @POST("auth/reset-password")
    suspend fun resetPassword(@Body body: ResetPasswordRequest): Response<Unit>
}

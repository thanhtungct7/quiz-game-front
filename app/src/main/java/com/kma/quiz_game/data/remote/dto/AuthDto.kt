package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val username: String? = null,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "bearer",
    val expiresIn: Int,
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String,
)

@Serializable
data class GoogleLoginRequest(
    val idToken: String,
)

@Serializable
data class ForgotPasswordRequest(
    val email: String,
)

@Serializable
data class ResendVerificationRequest(
    val email: String,
)

/** Cần cả mật khẩu lẫn [code]: chỉ người đã đăng ký mới biết mật khẩu, chỉ chủ hộp thư mới có mã. */
@Serializable
data class VerifyEmailRequest(
    val email: String,
    val password: String,
    val code: String,
)

/** [code] là mã 6 số dùng một lần gửi qua email. */
@Serializable
data class ResetPasswordRequest(
    val email: String,
    val code: String,
    val newPassword: String,
)

@Serializable
data class UserRead(
    val id: String,
    val email: String,
    val username: String? = null,
    val bio: String? = null,
    /** Hoặc là một link googleusercontent tuyệt đối (đăng nhập Google), hoặc là một đường dẫn
     * trên API này (avatar tải lên). Cho nó qua `toAbsoluteMediaUrl()` trước khi tải. */
    val avatarUrl: String? = null,
    /** [avatarUrl] có phải là một ảnh tải lên mà app này xoá được hay không. Ảnh của một tài
     * khoản Google đi kèm với tài khoản đó và không xoá được ở đây. */
    val hasUploadedAvatar: Boolean = false,
    val isActive: Boolean,
    val createdAt: String,
)

/** Body của PATCH. Một trường để `null` sẽ bị `explicitNulls = false` bỏ đi, mà đó đúng là nghĩa
 * "cứ để yên" mà backend mong đợi -- nên muốn xoá bio thì phải dùng `""`, không phải null. */
@Serializable
data class UpdateProfileRequest(
    val username: String? = null,
    val bio: String? = null,
)

package com.kma.quiz_game.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ResetPasswordUiState(
    val token: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isSubmitting: Boolean = false,
    val isReset: Boolean = false,
    val errorMessage: String? = null,
    /** True khi màn hình được mở từ cái link gửi qua email, nên cái mã tới là đã điền sẵn. Nó vẫn
     * true trong lúc mã được sửa: thứ nó mô tả là màn hình đến từ đâu, mà đó mới là điều mà dòng
     * gợi ý dưới ô nhập phải giải thích. */
    val fromLink: Boolean = false,
) {
    /** Phản chiếu ResetPasswordRequest của backend: token >= 32 ký tự, mật khẩu 8-128. */
    val canSubmit: Boolean
        get() = !isSubmitting && token.length >= MIN_TOKEN_LENGTH &&
            password.length in 8..128 && password == confirmPassword

    val passwordsMismatch: Boolean
        get() = confirmPassword.isNotEmpty() && password != confirmPassword

    private companion object {
        const val MIN_TOKEN_LENGTH = 32
    }
}

/**
 * Lấy cái mã ra từ bất cứ thứ gì được dán vào ô nhập.
 *
 * Dán cả dòng `quizgame://reset-password?token=...` ra từ email là điều hiển nhiên người ta sẽ
 * làm, và trước đây nó thất bại theo đúng cái cách mà không ai chẩn đoán được: server băm đúng thứ
 * được đưa cho nó, nên một URL đơn giản không phải một mã nó biết, và màn hình thì nói "mã không
 * hợp lệ hoặc đã hết hạn" -- đúng cái câu nó nói với một mã thật sự đã hết hạn.
 *
 * `token=` không thể xuất hiện bên trong một mã (`secrets.token_urlsafe` chỉ phát ra
 * `A-Za-z0-9-_`), nên tìm nó là an toàn kể cả khi có người đang gõ một mã vào bằng tay.
 */
internal fun resetCodeFrom(pasted: String): String {
    val trimmed = pasted.trim()
    val marker = "token="
    val start = trimmed.lastIndexOf(marker)
    if (start < 0) return trimmed
    return trimmed.substring(start + marker.length).substringBefore('&').trim()
}

class ResetPasswordViewModel(
    private val authRepository: AuthRepository,
    /** Rỗng khi người dùng tới màn hình mà không qua cái link gửi email. */
    token: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        ResetPasswordUiState(token = token, fromLink = token.isNotBlank())
    )
    val uiState: StateFlow<ResetPasswordUiState> = _uiState.asStateFlow()

    fun onTokenChange(value: String) {
        _uiState.value = _uiState.value.copy(token = resetCodeFrom(value), errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(password = value, errorMessage = null)
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(confirmPassword = value, errorMessage = null)
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        _uiState.value = state.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val result = authRepository.resetPassword(state.token, state.password)
            result.onSuccess {
                _uiState.value = _uiState.value.copy(isSubmitting = false, isReset = true)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = e.toUserMessage(
                        mapOf(400 to "Mã đặt lại không hợp lệ hoặc đã hết hạn."),
                    ),
                )
            }
        }
    }
}

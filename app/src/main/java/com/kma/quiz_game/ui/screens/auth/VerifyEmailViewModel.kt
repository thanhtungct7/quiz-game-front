package com.kma.quiz_game.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Email và mật khẩu đang chờ mã xác minh, trao tay từ màn đăng ký hay đăng nhập sang
 * [VerifyEmailViewModel].
 *
 * Chỉ nằm trong bộ nhớ, và chỉ lấy ra được một lần: mật khẩu không được đi vào route của navigation,
 * vì route bị ghi xuống đĩa cùng saved state.
 */
class PendingVerification : ViewModel() {
    private var credentials: Pair<String, String>? = null

    fun put(email: String, password: String) {
        credentials = email to password
    }

    fun take(): Pair<String, String>? = credentials.also { credentials = null }
}

data class VerifyEmailUiState(
    val email: String = "",
    val code: String = "",
    val isSubmitting: Boolean = false,
    val notice: String? = null,
    val errorMessage: String? = null,
    /** App bị hệ thống tắt giữa chừng nên mật khẩu không còn: phải đăng nhập lại để tiếp tục. */
    val isLost: Boolean = false,
) {
    val canSubmit: Boolean
        get() = !isSubmitting && code.length == 6
}

class VerifyEmailViewModel(
    private val authRepository: AuthRepository,
    credentials: Pair<String, String>?,
) : ViewModel() {
    private val password = credentials?.second.orEmpty()
    private val _uiState = MutableStateFlow(
        VerifyEmailUiState(email = credentials?.first.orEmpty(), isLost = credentials == null),
    )
    val uiState: StateFlow<VerifyEmailUiState> = _uiState.asStateFlow()

    fun onCodeChange(value: String) {
        _uiState.value = _uiState.value.copy(code = resetCodeFrom(value), errorMessage = null)
    }

    /** Thành công thì có session, và RootNavHost tự đổi sang màn hình chính. */
    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        _uiState.value = state.copy(isSubmitting = true, notice = null, errorMessage = null)
        viewModelScope.launch {
            authRepository.verifyEmail(state.email, password, state.code).onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = e.toUserMessage(
                        mapOf(400 to "Mã xác minh không đúng hoặc đã hết hạn."),
                    ),
                )
            }
        }
    }

    fun resend() {
        val state = _uiState.value
        if (state.isSubmitting) return
        _uiState.value = state.copy(isSubmitting = true, notice = null, errorMessage = null)
        viewModelScope.launch {
            val result = authRepository.resendVerification(state.email)
            _uiState.value = result.fold(
                onSuccess = {
                    _uiState.value.copy(
                        isSubmitting = false,
                        code = "",
                        notice = "Đã gửi mã mới. Mã cũ không còn dùng được.",
                    )
                },
                onFailure = { e ->
                    _uiState.value.copy(isSubmitting = false, errorMessage = e.toUserMessage())
                },
            )
        }
    }
}

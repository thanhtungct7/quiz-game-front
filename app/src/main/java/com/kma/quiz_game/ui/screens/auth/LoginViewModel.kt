package com.kma.quiz_game.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    /** Mật khẩu đúng nhưng email chưa xác minh: phải nhập mã trước. */
    val needsVerification: Boolean = false,
    val errorMessage: String? = null,
) {
    val canSubmit: Boolean
        get() = !isSubmitting && email.isNotBlank() && password.isNotBlank()
}

/** Mật khẩu sai và tài khoản bị vô hiệu đều là 401, và đó là cố ý: server không nói là cái nào. */
private val LOGIN_ERRORS = mapOf(401 to "Email hoặc mật khẩu không đúng.")

private val GOOGLE_LOGIN_ERRORS = mapOf(
    401 to "Không đăng nhập được bằng tài khoản Google này.",
    503 to "Đăng nhập Google đang tạm gián đoạn. Vui lòng thử lại sau.",
)

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.value = _uiState.value.copy(email = value, errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(password = value, errorMessage = null)
    }

    fun onVerificationOpened() {
        _uiState.value = _uiState.value.copy(needsVerification = false)
    }

    fun login() {
        val state = _uiState.value
        if (!state.canSubmit) return
        if (!looksLikeEmail(state.email)) {
            _uiState.value = state.copy(errorMessage = INVALID_EMAIL_MESSAGE)
            return
        }
        _uiState.value = state.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val result = authRepository.login(state.email.trim(), state.password)
            result.onSuccess {
                _uiState.value = _uiState.value.copy(isSubmitting = false)
            }.onFailure { e ->
                _uiState.value = if (e is HttpException && e.code() == 403) {
                    _uiState.value.copy(isSubmitting = false, needsVerification = true)
                } else {
                    _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = e.toUserMessage(LOGIN_ERRORS),
                    )
                }
            }
        }
    }

    /** [idToken] đến từ Google Sign-In -- lấy nó cần một Activity Context, nên phần đó xảy ra
     * trong composable; chỗ này chỉ lo việc đem nó đổi với backend. */
    fun loginWithGoogle(idToken: String) {
        // Ở đây isSubmitting vốn đã true -- do onGoogleSignInStarted() đặt lúc cái nút được bấm,
        // từ trước khi màn chọn tài khoản kịp mở ra.
        _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val result = authRepository.loginWithGoogle(idToken)
            result.onSuccess {
                _uiState.value = _uiState.value.copy(isSubmitting = false)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = e.toUserMessage(GOOGLE_LOGIN_ERRORS),
                )
            }
        }
    }

    /** Đưa ra một thất bại của Credential Manager (ví dụ máy không có tài khoản Google nào) mà
     * không phải đi qua một lời gọi mạng. */
    fun onGoogleSignInFailed(message: String) {
        _uiState.value = _uiState.value.copy(isSubmitting = false, errorMessage = message)
    }

    /** Người dùng đóng màn chọn tài khoản -- không phải một lỗi đáng hiện ra. */
    fun onGoogleSignInCancelled() {
        _uiState.value = _uiState.value.copy(isSubmitting = false)
    }

    fun onGoogleSignInStarted() {
        _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null)
    }
}

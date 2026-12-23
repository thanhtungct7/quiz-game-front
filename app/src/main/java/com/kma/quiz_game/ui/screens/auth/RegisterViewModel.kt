package com.kma.quiz_game.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val username: String = "",
    val isSubmitting: Boolean = false,
    val isRegistered: Boolean = false,
    val errorMessage: String? = null,
) {
    /** Phản chiếu các ràng buộc của RegisterRequest ở backend: mật khẩu 8-128 ký tự, username tuỳ
     * chọn 1-50. */
    val canSubmit: Boolean
        get() = !isSubmitting && email.isNotBlank() && password.length in 8..128 &&
            username.length <= 50
}

class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.value = _uiState.value.copy(email = value, errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(password = value, errorMessage = null)
    }

    fun onUsernameChange(value: String) {
        _uiState.value = _uiState.value.copy(username = value, errorMessage = null)
    }

    /** Đã chuyển sang màn nhập mã; Back về đây thì form lại dùng được bình thường. */
    fun onVerificationOpened() {
        _uiState.value = _uiState.value.copy(isRegistered = false)
    }

    fun register() {
        val state = _uiState.value
        if (!state.canSubmit) return
        if (!looksLikeEmail(state.email)) {
            _uiState.value = state.copy(errorMessage = INVALID_EMAIL_MESSAGE)
            return
        }
        _uiState.value = state.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val result = authRepository.register(
                email = state.email.trim(),
                password = state.password,
                username = state.username.trim().ifBlank { null },
            )
            result.onSuccess {
                _uiState.value = _uiState.value.copy(isSubmitting = false, isRegistered = true)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = e.toUserMessage(mapOf(409 to "Email này đã được đăng ký.")),
                )
            }
        }
    }
}

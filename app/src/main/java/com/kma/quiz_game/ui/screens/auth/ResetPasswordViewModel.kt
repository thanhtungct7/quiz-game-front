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
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isSubmitting: Boolean = false,
    val isReset: Boolean = false,
    val errorMessage: String? = null,
) {
    /** Phản chiếu ResetPasswordRequest của backend: email hợp lệ, mã đúng 6 số, mật khẩu 8-128. */
    val canSubmit: Boolean
        get() = !isSubmitting &&
            email.isNotBlank() &&
            code.length == CODE_LENGTH && code.all { it.isDigit() } &&
            password.length in 8..128 &&
            password == confirmPassword

    val passwordsMismatch: Boolean
        get() = confirmPassword.isNotEmpty() && password != confirmPassword

    private companion object {
        const val CODE_LENGTH = 6
    }
}

/**
 * Chuẩn hoá mã xác thực nhận được khi người dùng gõ hoặc dán vào ô nhập:
 * Lọc bỏ khoảng trắng thừa, chỉ giữ các ký tự số và lấy tối đa 6 chữ số.
 */
internal fun resetCodeFrom(pasted: String): String {
    val trimmed = pasted.trim()
    val marker = "token="
    val codeMarker = "code="
    val extracted = when {
        trimmed.contains(codeMarker) -> trimmed.substringAfter(codeMarker).substringBefore('&').trim()
        trimmed.contains(marker) -> trimmed.substringAfter(marker).substringBefore('&').trim()
        else -> trimmed
    }
    return extracted.filter { it.isDigit() }.take(6)
}

class ResetPasswordViewModel(
    private val authRepository: AuthRepository,
    initialEmail: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        ResetPasswordUiState(email = initialEmail)
    )
    val uiState: StateFlow<ResetPasswordUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.value = _uiState.value.copy(email = value.trim(), errorMessage = null)
    }

    fun onCodeChange(value: String) {
        _uiState.value = _uiState.value.copy(code = resetCodeFrom(value), errorMessage = null)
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
            val result = authRepository.resetPassword(state.email, state.code, state.password)
            result.onSuccess {
                _uiState.value = _uiState.value.copy(isSubmitting = false, isReset = true)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = e.toUserMessage(
                        mapOf(400 to "Mã xác thực không hợp lệ hoặc đã hết hạn."),
                    ),
                )
            }
        }
    }
}

package com.kma.quiz_game.ui.screens.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import com.kma.quiz_game.ui.components.shakeOnTrigger
import com.kma.quiz_game.ui.theme.ShapeXl
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.PasswordField
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * Đặt mật khẩu mới bằng mã OTP 6 chữ số gửi qua email.
 *
 * [email] được truyền từ màn hình [ForgotPasswordScreen], hoặc có thể nhập tay nếu mở trực tiếp.
 */
@Composable
fun ResetPasswordScreen(
    email: String,
    onResetComplete: () -> Unit,
    onRequestNewCode: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: ResetPasswordViewModel = viewModel(
        key = email,
        factory = viewModelFactory {
            initializer { ResetPasswordViewModel(app.authRepository, email) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    // Backend đã thu hồi mọi session như một phần của việc đặt lại, nên ở đây đưa người dùng
    // về màn hình đăng nhập bằng mật khẩu mới họ vừa đặt.
    LaunchedEffect(uiState.isReset) {
        if (uiState.isReset) onResetComplete()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.info)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(48.dp))
        Text(text = "Đặt lại mật khẩu", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Nhập mã xác thực gồm 6 chữ số và mật khẩu mới. Mọi thiết bị đang đăng nhập sẽ bị đăng xuất.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = uiState.email,
            onValueChange = viewModel::onEmailChange,
            label = { Text("Email") },
            singleLine = true,
            shape = ShapeXl,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                errorContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = uiState.code,
            onValueChange = viewModel::onCodeChange,
            label = { Text("Mã xác thực (6 số)") },
            placeholder = { Text("VD: 123456") },
            supportingText = {
                Text("Nhập 6 chữ số trong email đặt lại mật khẩu")
            },
            singleLine = true,
            shape = ShapeXl,
            isError = uiState.errorMessage != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                errorContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .shakeOnTrigger(
                    trigger = uiState.errorMessage != null,
                    resetKey = uiState.errorMessage,
                ),
        )
        Spacer(modifier = Modifier.height(12.dp))

        PasswordField(
            value = uiState.password,
            onValueChange = viewModel::onPasswordChange,
            label = "Mật khẩu mới",
            supportingText = { Text("Ít nhất 8 ký tự") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        PasswordField(
            value = uiState.confirmPassword,
            onValueChange = viewModel::onConfirmPasswordChange,
            label = "Nhập lại mật khẩu mới",
            isError = uiState.passwordsMismatch,
            supportingText = {
                if (uiState.passwordsMismatch) Text("Hai mật khẩu chưa khớp")
            },
            modifier = Modifier.fillMaxWidth(),
        )

        uiState.errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = message, color = Rose500, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(modifier = Modifier.height(24.dp))
        DuoButton(
            text = if (uiState.isSubmitting) "Đang lưu..." else "Đặt lại mật khẩu",
            onClick = viewModel::submit,
            enabled = uiState.canSubmit,
            isLoading = uiState.isSubmitting,
        )

        Spacer(modifier = Modifier.height(16.dp))
        TextButton(onClick = onRequestNewCode) {
            Text("Chưa nhận được mã? Gửi lại mã mới")
        }
    }
}

package com.kma.quiz_game.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material3.Icon
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.theme.Rose500

@Composable
fun ForgotPasswordScreen(
    onNavigateToLogin: () -> Unit,
    onCodeSent: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: ForgotPasswordViewModel = viewModel(
        factory = viewModelFactory { initializer { ForgotPasswordViewModel(app.authRepository) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    val ext = MaterialTheme.extendedColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .ambientWash(ext.info)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(ext.infoContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.LockReset,
                contentDescription = null,
                tint = ext.info,
                modifier = Modifier.size(38.dp),
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(text = "Quên mật khẩu", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.isSent) {
            SentConfirmation(
                email = uiState.email.trim(),
                isSubmitting = uiState.isSubmitting,
                onResend = viewModel::submit,
                onEditEmail = viewModel::editEmail,
                onEnterCode = { onCodeSent(uiState.email.trim()) },
            )
        } else {
            Text(
                text = "Nhập email của tài khoản. Chúng tôi sẽ gửi cho bạn mã xác thực gồm 6 chữ số " +
                    "để đặt lại mật khẩu.",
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

            uiState.errorMessage?.let { message ->
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = message,
                    color = ext.error,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            DuoButton(
                text = if (uiState.isSubmitting) "Đang gửi..." else "Gửi mã xác thực",
                onClick = viewModel::submit,
                enabled = uiState.canSubmit,
                isLoading = uiState.isSubmitting,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        TextButton(onClick = onNavigateToLogin) {
            Text("Quay lại đăng nhập")
        }
    }
}

@Composable
private fun SentConfirmation(
    email: String,
    isSubmitting: Boolean,
    onResend: () -> Unit,
    onEditEmail: () -> Unit,
    onEnterCode: () -> Unit,
) {
    // Cố ý không xác nhận rằng [email] có một tài khoản -- nói ra điều đó sẽ biến màn hình này
    // thành cỗ máy dò tài khoản mà backend từ chối làm.
    Text(
        text = "Nếu $email có tài khoản, một mã xác thực 6 số đã được gửi tới hộp thư " +
            "đó. Mã có hiệu lực trong 15 phút.",
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(24.dp))
    DuoButton(
        text = "Nhập mã xác thực",
        onClick = onEnterCode,
    )
    Spacer(modifier = Modifier.height(12.dp))
    DuoButton(
        text = if (isSubmitting) "Đang gửi lại..." else "Gửi lại mã",
        variant = DuoButtonVariant.Outline,
        onClick = onResend,
        enabled = !isSubmitting,
    )
    Spacer(modifier = Modifier.height(12.dp))
    TextButton(onClick = onEditEmail) {
        Text("Nhập email khác")
    }
}

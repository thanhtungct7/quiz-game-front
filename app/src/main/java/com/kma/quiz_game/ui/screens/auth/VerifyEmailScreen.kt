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
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material3.Icon
import com.kma.quiz_game.ui.components.shakeOnTrigger
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors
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
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Rose500

/** Bước cuối của đăng ký: nhập mã 6 số đã gửi tới email. */
@Composable
fun VerifyEmailScreen(
    pending: PendingVerification,
    onLost: () -> Unit,
    onNavigateToLogin: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: VerifyEmailViewModel = viewModel(
        factory = viewModelFactory {
            initializer { VerifyEmailViewModel(app.authRepository, pending.take()) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isLost) {
        if (uiState.isLost) onLost()
    }

    val ext = MaterialTheme.extendedColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .ambientWash(ext.success)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(ext.successContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MarkEmailRead,
                contentDescription = null,
                tint = ext.success,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(text = "Xác minh email", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Nhập mã 6 chữ số đã gửi tới ${uiState.email}. " +
                "Không thấy thư thì hãy kiểm tra cả mục thư rác.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = uiState.code,
            onValueChange = viewModel::onCodeChange,
            label = { Text("Mã xác minh (6 số)") },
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

        uiState.notice?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = message, color = ext.success, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        uiState.errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = message, color = ext.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }

        Spacer(modifier = Modifier.height(24.dp))
        DuoButton(
            text = if (uiState.isSubmitting) "Đang xử lý..." else "Xác minh",
            onClick = viewModel::submit,
            enabled = uiState.canSubmit,
            isLoading = uiState.isSubmitting,
        )
        Spacer(modifier = Modifier.height(16.dp))
        TextButton(onClick = viewModel::resend, enabled = !uiState.isSubmitting) {
            Text("Chưa nhận được mã? Gửi lại")
        }
        TextButton(onClick = onNavigateToLogin) {
            Text("Về màn hình đăng nhập")
        }
    }
}

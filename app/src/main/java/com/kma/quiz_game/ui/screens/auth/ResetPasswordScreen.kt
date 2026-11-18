package com.kma.quiz_game.ui.screens.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.PasswordField
import com.kma.quiz_game.ui.theme.Rose500

/**
 * Đặt mật khẩu mới bằng token dùng một lần trong email đặt lại.
 *
 * [token] tới từ deep link `quizgame://reset-password?token=...`, hoặc rỗng khi người dùng tự mở
 * màn hình.
 *
 * Đằng nào thì cái mã cũng được hiện ra, và sửa được. Ẩn nó đi khi cái link đã cung cấp một mã thì
 * đọc ra như thiết kế gọn gàng hơn mà hoá ra lại ngược: một người học có mã đã bị thay thế -- xin
 * email thứ hai là thu hồi cái thứ nhất -- chẳng có cách nào thấy được màn hình đang sắp nộp mã
 * nào, và cũng không có cách nào thay nó mà không phải làm lại từ đầu.
 */
@Composable
fun ResetPasswordScreen(
    token: String,
    onResetComplete: () -> Unit,
    onRequestNewLink: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: ResetPasswordViewModel = viewModel(
        key = token,
        factory = viewModelFactory {
            initializer { ResetPasswordViewModel(app.authRepository, token) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    // Backend đã thu hồi mọi session như một phần của việc đặt lại, nên ở đây chẳng còn gì làm
    // ngoài việc đưa người dùng về đăng nhập bằng mật khẩu họ vừa chọn.
    LaunchedEffect(uiState.isReset) {
        if (uiState.isReset) onResetComplete()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(64.dp))
        Text(text = "Đặt lại mật khẩu", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Chọn mật khẩu mới. Mọi thiết bị đang đăng nhập sẽ bị đăng xuất.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = uiState.token,
            onValueChange = viewModel::onTokenChange,
            label = { Text("Mã đặt lại") },
            supportingText = {
                Text(
                    if (uiState.fromLink) {
                        "Đã điền sẵn từ liên kết trong email. Nếu bạn vừa yêu cầu mã mới, " +
                            "hãy dán mã trong email mới nhất vào đây."
                    } else {
                        "Dán mã trong email đặt lại mật khẩu"
                    }
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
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
        )

        Spacer(modifier = Modifier.height(16.dp))
        // Token đã dùng hoặc đã hết hạn là thất bại phổ biến ở đây, và đường ra duy nhất là một
        // cái mới.
        TextButton(onClick = onRequestNewLink) {
            Text("Mã hết hạn? Yêu cầu liên kết mới")
        }
    }
}

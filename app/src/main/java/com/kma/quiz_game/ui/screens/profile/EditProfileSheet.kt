package com.kma.quiz_game.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.UserAvatar
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Rose500

/**
 * Tên, bio và avatar, chỉnh mà không phải rời profile.
 *
 * Là một sheet chứ không phải cái màn hình mà nó thay thế. Tự đổi tên mình là việc mười giây, mà
 * một route được đẩy lên thì làm việc đó tốn một hiệu ứng chuyển màn hình mỗi chiều -- và, tệ hơn,
 * đem cái card mà bạn đang chỉnh *về* nó ra khỏi màn hình trong lúc bạn gõ.
 *
 * Avatar được xử lý khác hai ô chữ, và đó là cố ý: chọn một bức ảnh là tải nó lên ngay, còn tên và
 * bio là một bản nháp phải được nộp. Lần tải lên thì chẳng có gì để kiểm và chẳng có trường nào
 * khác phải nhất quán cùng, mà buộc một người chơi chọn ảnh rồi phải nhớ bấm lưu chính là cách
 * avatar bị mất.
 *
 * Giới tính không có ở đây. Tài khoản không có trường nào như thế -- không trong `users`, không
 * trong schema profile, không trong các kiểu dữ liệu đường truyền -- nên cái sheet sẽ chẳng có chỗ
 * nào để gửi nó. Thêm một bộ chọn rồi âm thầm bỏ rơi câu trả lời thì còn tệ hơn là không hỏi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    state: ProfileUiState,
    onUsernameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onPickAvatar: () -> Unit,
    onRemoveAvatar: () -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Lần lưu rơi vào đây nhưng là để được đọc trên cái card phía sau, nên việc đóng được dẫn bởi
    // kết quả chứ không bởi onClick của cái nút -- một lần lưu thất bại thì giữ lại cả sheet lẫn chữ.
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onDismiss()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Chỉnh sửa hồ sơ",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(16.dp))
            Box(contentAlignment = Alignment.Center) {
                UserAvatar(
                    userId = state.userId,
                    username = state.username,
                    avatarUrl = state.avatarUrl,
                    size = 96.dp,
                )
                if (state.isUploadingAvatar) {
                    CircularProgressIndicator(modifier = Modifier.size(96.dp))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onPickAvatar, enabled = !state.isUploadingAvatar) {
                    Text(if (state.hasAvatar) "Đổi ảnh" else "Thêm ảnh")
                }
                // Chỉ một avatar tải lên mới xoá được: ảnh của một tài khoản Google đi kèm với tài
                // khoản đó và không phải thứ app này được quyền xoá.
                if (state.hasUploadedAvatar) {
                    TextButton(onClick = onRemoveAvatar, enabled = state.canRemoveAvatar) {
                        Text("Xoá ảnh", color = Rose500)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.draftUsername,
                onValueChange = onUsernameChange,
                label = { Text("Tên hiển thị") },
                singleLine = true,
                isError = state.draftUsername.trim().length > MAX_USERNAME_LENGTH,
                supportingText = {
                    Text("${state.draftUsername.trim().length}/$MAX_USERNAME_LENGTH")
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.draftBio,
                onValueChange = onBioChange,
                label = { Text("Tiểu sử") },
                minLines = 3,
                isError = state.draftBio.trim().length > MAX_BIO_LENGTH,
                supportingText = { Text("${state.draftBio.trim().length}/$MAX_BIO_LENGTH") },
                modifier = Modifier.fillMaxWidth(),
            )

            state.errorMessage?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(text = message, color = Rose500, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(16.dp))
            DuoButton(
                text = if (state.isSaving) "Đang lưu..." else "Lưu thay đổi",
                onClick = onSubmit,
                enabled = state.canSubmit,
            )

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss) { Text("Huỷ", color = Neutral500) }
        }
    }
}

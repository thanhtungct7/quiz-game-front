package com.kma.quiz_game.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.profile.LearningStatsBlock
import com.kma.quiz_game.ui.components.profile.PvpStatsBlock
import com.kma.quiz_game.ui.components.profile.RpgProfileCard
import com.kma.quiz_game.ui.theme.Neutral500

/**
 * Card của một người chơi khác, mở từ một hàng bảng xếp hạng hay từ phòng chờ PvP.
 *
 * Là một sheet chứ không phải một màn hình, và đó là cố ý: tra cứu ai đó là một cái nhìn lướt qua
 * giữa lúc đang làm việc khác, mà đẩy lên một route sẽ làm người chơi mất chỗ của mình trên bảng.
 *
 * [seed] là bất cứ thứ gì phía gọi vốn đã có -- một hàng bảng xếp hạng mang theo tên, avatar,
 * rating và bậc -- nên cái sheet mở ra là đã có những thứ đó được vẽ rồi, và điền phần còn lại khi
 * request về tới. Người chơi thấy nội dung ngay, không phải một vòng xoay.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicProfileSheet(
    userId: String,
    onDismiss: () -> Unit,
    seed: PublicProfileDto? = null,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: PublicProfileViewModel = viewModel(
        // Khoá theo người chơi: bấm vào một hàng thứ hai thì không được dùng lại card của hàng thứ nhất.
        key = "public-profile-$userId",
        factory = PublicProfileViewModel.factory(app.profileRepository, userId, seed),
    )
    val state by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val card = state.visible

            when {
                state.showsError -> SheetMessage(
                    message = state.errorMessage.orEmpty(),
                    onRetry = viewModel::load,
                )

                card == null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                else -> {
                    RpgProfileCard(profile = card, avatarSize = 72.dp)
                    PvpStatsBlock(card.pvp)
                    LearningStatsBlock(card.learning)
                    // Hạt mầm mang theo một rating và một cái tên nhưng không có tổng lượng học,
                    // nên trong lúc card đầy đủ còn trên đường thì các khối đó đọc ra toàn số
                    // không. Hãy nói điều đó ra.
                    if (state.isLoading) {
                        Text(
                            text = "Đang tải đầy đủ hồ sơ…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Neutral500,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetMessage(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Không tải được hồ sơ",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Neutral500,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        DuoButton(text = "Thử lại", onClick = onRetry, variant = DuoButtonVariant.Primary)
    }
}

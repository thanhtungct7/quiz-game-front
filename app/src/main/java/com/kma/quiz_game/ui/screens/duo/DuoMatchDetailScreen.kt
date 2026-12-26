package com.kma.quiz_game.ui.screens.duo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.kma.quiz_game.ui.components.TactileIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.remote.dto.DuoMatchDetailDto
import com.kma.quiz_game.data.remote.dto.DuoSkillUseDto
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Sky500

/**
 * Một match đã xong: tỷ số, lượng máu mà cả hai phía còn lại, và mọi skill đã bắn ra.
 *
 * Không có bản phát lại từng câu trả lời, và không thể có. Hai người chơi đi qua bộ câu hỏi của
 * riêng mình theo nhịp của riêng mình, nên chẳng có vòng đấu chung nào để một danh sách làm danh
 * sách của nó -- thứ phân định một match là thanh máu và việc ai giải xong bộ câu hỏi, và đó mới
 * là thứ chỗ này hiện ra.
 */
@Composable
fun DuoMatchDetailScreen(
    matchId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: DuoMatchDetailViewModel = viewModel(
        key = "duo_match_$matchId",
        factory = viewModelFactory {
            initializer { DuoMatchDetailViewModel(matchId, app.duoRepository) }
        },
    )
    val state by viewModel.uiState.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val haptic = LocalHapticFeedback.current
            TactileIconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
            }
            Text(text = "Chi tiết trận", style = MaterialTheme.typography.headlineMedium)
        }

        val match = state.match
        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

            match == null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(
                    text = state.errorMessage ?: "Không tải được trận đấu.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp),
                )
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { DetailHeader(match) }
                if (match.skillUses.isNotEmpty()) {
                    item { SkillLog(match.skillUses) }
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(match: DuoMatchDetailDto) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "${match.myScore} - ${match.opponentScore}",
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "vs ${match.opponent?.username ?: "đối thủ"}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${match.myCorrect}/${match.questionCount} đúng · " +
                (match.durationSeconds?.let { "${it}s" } ?: "chưa kết thúc"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Máu, không phải điểm, mới là thứ match được phân định theo -- nên bản phát lại mở đầu bằng nó.
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${match.myHpLeft}",
                    style = MaterialTheme.typography.titleLarge,
                    color = Green500,
                    fontWeight = FontWeight.Bold,
                )
                Text(text = "máu của bạn", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${match.opponentHpLeft}",
                    style = MaterialTheme.typography.titleLarge,
                    color = Sky500,
                    fontWeight = FontWeight.Bold,
                )
                Text(text = "máu đối thủ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Mọi skill mà cả hai người chơi đã bắn ra, theo đúng thứ tự họ bắn.
 *
 * Là chỗ duy nhất giải thích được một match bị thua bởi một lá khiên dựng đúng lúc: các thanh máu
 * nói điều gì đã xảy ra, còn chỗ này nói vì sao.
 */
@Composable
private fun SkillLog(skillUses: List<DuoSkillUseDto>) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = "Kỹ năng đã dùng",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            skillUses.forEach { use ->
                Text(
                    text = "${if (use.mine) "Bạn" else "Đối thủ"} dùng ${use.skillCode} " +
                        "(${use.manaSpent} mana, sau ${use.roundIndex} câu)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (use.mine) Indigo500 else Sky500,
                )
            }
        }
    }
}

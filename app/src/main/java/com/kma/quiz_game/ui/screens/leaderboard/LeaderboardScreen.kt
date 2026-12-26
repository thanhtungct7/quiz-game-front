package com.kma.quiz_game.ui.screens.leaderboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.remote.dto.DuoLeaderboardEntryDto
import com.kma.quiz_game.data.remote.dto.LeaderboardScope
import com.kma.quiz_game.data.remote.dto.LearningStatsDto
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.dto.PvpStatsDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.MotionDuration
import com.kma.quiz_game.ui.components.UserAvatar
import com.kma.quiz_game.ui.components.game.TierBadge
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.screens.profile.PublicProfileSheet
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral100
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Sky500
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors

private val PODIUM_HEIGHTS = listOf(96.dp, 72.dp, 56.dp)
private val PODIUM_COLORS = listOf(Orange400, Neutral100, Color(0xFFCD7F32))

/** Những người chơi đứng đầu theo Elo. Chỉ người chơi có một match đã xong mới có trên bảng. */
@Composable
fun LeaderboardScreen(
    onPlayDuo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: LeaderboardViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()
    // Card của người chơi nào đang mở, hoặc null. Giữ ở đây chứ không trong ViewModel: nó là state
    // của màn hình và chết cùng màn hình, còn cái sheet thì tự lo phần tải của nó.
    var openedPlayer by remember { mutableStateOf<DuoLeaderboardEntryDto?>(null) }

    openedPlayer?.let { entry ->
        PublicProfileSheet(
            userId = entry.userId,
            onDismiss = { openedPlayer = null },
            // Cái hàng vốn đã mang theo tên, avatar, rating và bậc, nên cái sheet mở ra là đã có
            // những thứ đó được vẽ rồi, và điền phần còn lại khi request về tới.
            seed = entry.asProfileSeed(),
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.warning),
    ) {
        Text(
            text = "Bảng xếp hạng",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
        )

        ScopeTabs(
            scope = state.scope,
            seasonCode = state.seasonCode,
            onSelect = viewModel::selectScope,
        )

        AnimatedContent(
            targetState = state.scope,
            transitionSpec = {
                val dir = if (targetState == LeaderboardScope.ALL_TIME) 1 else -1
                val easing = MotionDuration.EmphasizedDecelerate
                (fadeIn(tween(160, easing = easing)) +
                    slideInHorizontally(tween(160, easing = easing)) { dir * (it / 12) })
                    .togetherWith(fadeOut(tween(90, easing = easing)))
                    .using(null)
            },
            label = "leaderboardScope",
            modifier = Modifier.weight(1f),
        ) { _ ->
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

                state.errorMessage != null && state.entries.isEmpty() -> LeaderboardMessage(
                    title = "Không tải được bảng xếp hạng",
                    subtitle = state.errorMessage.orEmpty(),
                    actionLabel = "Thử lại",
                    onAction = viewModel::refresh,
                )

                state.entries.isEmpty() -> LeaderboardMessage(
                    title = "Chưa có ai lên bảng",
                    subtitle = "Bảng xếp hạng chỉ tính người đã đấu ít nhất một trận. Đấu trận đầu tiên đi!",
                    actionLabel = "Vào đấu",
                    onAction = onPlayDuo,
                )

                else -> LeaderboardList(state, onOpenPlayer = { openedPlayer = it })
            }
        }
    }
}

/**
 * Hai cái bảng, gọi tên theo đúng bản chất của chúng.
 *
 * Sự phân biệt ở đây quan trọng hơn mức một cái tab thường thấy: mỗi mùa mới mở ra ở mức 70%
 * rating trước đó của mọi người chơi, nên một người chơi thấy con số của mình tụt mà không thua
 * match nào cần phải thấy được rằng bảng mùa giải không phải cùng một thứ với rating của họ.
 */
@Composable
private fun ScopeTabs(scope: String, seasonCode: String?, onSelect: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScopeChip(
                label = "Mùa này",
                selected = scope == LeaderboardScope.CURRENT,
                onClick = { onSelect(LeaderboardScope.CURRENT) },
            )
            ScopeChip(
                label = "Mọi thời đại",
                selected = scope == LeaderboardScope.ALL_TIME,
                onClick = { onSelect(LeaderboardScope.ALL_TIME) },
            )
        }
        Text(
            text = if (scope == LeaderboardScope.CURRENT) {
                seasonCode?.let { "Mùa $it · điểm mùa được reset mềm mỗi mùa" }
                    ?: "Điểm mùa được reset mềm mỗi mùa"
            } else {
                "Điểm tích luỹ, không bao giờ bị reset"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun ScopeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Sky500 else MaterialTheme.colorScheme.surfaceContainerHighest)
            .tactileClickable(targetScale = 0.93f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun LeaderboardList(
    state: LeaderboardUiState,
    onOpenPlayer: (DuoLeaderboardEntryDto) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.podium.isNotEmpty()) {
                item { Podium(state.podium, state.myUserId, onOpenPlayer) }
            }
            items(state.rest, key = { it.userId }) { entry ->
                LeaderboardRow(
                    entry = entry,
                    isMe = entry.userId == state.myUserId,
                    onClick = { onOpenPlayer(entry) },
                )
            }
            if (state.errorMessage != null) {
                item {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Có xếp hạng nhưng nằm ngoài trang -- hãy ghim cái hàng đó lại để người chơi luôn tìm
        // thấy chính mình.
        if (state.needsPinnedSelfRow) {
            HorizontalDivider()
            Text(
                text = "Hạng của bạn: #${state.myRank}",
                style = MaterialTheme.typography.titleMedium,
                color = Green500,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(20.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Ba người đứng đầu, người ở giữa cao nhất. */
@Composable
private fun Podium(
    top: List<DuoLeaderboardEntryDto>,
    myUserId: String?,
    onOpenPlayer: (DuoLeaderboardEntryDto) -> Unit,
) {
    val ordered = listOfNotNull(top.getOrNull(1), top.getOrNull(0), top.getOrNull(2))
    val heights = listOf(PODIUM_HEIGHTS[1], PODIUM_HEIGHTS[0], PODIUM_HEIGHTS[2])
    val colors = listOf(PODIUM_COLORS[1], PODIUM_COLORS[0], PODIUM_COLORS[2])

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        ordered.forEachIndexed { slot, entry ->
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .tactileClickable(targetScale = 0.94f) { onOpenPlayer(entry) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                UserAvatar(
                    userId = entry.userId,
                    username = entry.username,
                    avatarUrl = entry.avatarUrl,
                    size = if (slot == 1) 64.dp else 52.dp,
                    highlighted = entry.userId == myUserId,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = entry.username ?: "Người chơi",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${entry.rating}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Sky500,
                    fontWeight = FontWeight.Bold,
                )
                TierBadge(tier = entry.tier, compact = true)
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heights[slot])
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(colors[slot]),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRow(
    entry: DuoLeaderboardEntryDto,
    isMe: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (isMe) Green500.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tactileClickable(targetScale = 0.97f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${entry.rank}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(36.dp),
            )
            UserAvatar(entry.userId, entry.username, entry.avatarUrl, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.username ?: "Người chơi",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TierBadge(tier = entry.tier, compact = true)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${entry.matchesPlayed} trận · ${entry.wins} thắng",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = "${entry.rating}",
                style = MaterialTheme.typography.titleLarge,
                color = Sky500,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LeaderboardMessage(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        DuoButton(text = actionLabel, onClick = onAction, variant = DuoButtonVariant.Primary)
    }
}

/**
 * Những gì một hàng bảng xếp hạng vốn đã biết, ở dạng mà card profile vẽ.
 *
 * Mọi thứ cái hàng đó không mang theo -- level, bậc, tổng lượng học -- đều giữ giá trị mặc định và
 * được thay khi card đầy đủ tới một lát sau. Thứ này tồn tại để cái sheet mở ra là đã có nội dung
 * chứ không phải một vòng xoay; nó không bao giờ được trình ra như một profile hoàn chỉnh.
 */
private fun DuoLeaderboardEntryDto.asProfileSeed() = PublicProfileDto(
    id = userId,
    username = username,
    avatarUrl = avatarUrl,
    pvp = PvpStatsDto(
        rating = rating,
        tier = tier,
        matchesPlayed = matchesPlayed,
        wins = wins,
    ),
    learning = LearningStatsDto(),
)

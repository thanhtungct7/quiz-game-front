package com.kma.quiz_game.ui.screens.quests

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.R
import com.kma.quiz_game.data.remote.dto.ActivityChestDto
import com.kma.quiz_game.data.remote.dto.DailyQuestDto
import com.kma.quiz_game.data.remote.dto.DailyQuestsDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonSize
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.components.game.ProgressTrack
import com.kma.quiz_game.ui.components.game.RewardCelebrationDialog
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.Sky500
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * Bốn nhiệm vụ của hôm nay và ba cái hòm mà điểm hoạt động của chúng mở ra.
 *
 * Thanh hòm ngồi trên cùng vì nó là mục tiêu: các nhiệm vụ là con đường tới đó. Tiến độ được server
 * đếm ở cuối mỗi battle, match, lesson và cuộc hội thoại với AI, nên màn hình này không bao giờ tự
 * dịch một con số nào -- nó tải lại khi vào tầm nhìn và sau mỗi lần nhận thưởng.
 */
@Composable
fun DailyQuestsScreen(onBack: () -> Unit) {
    val viewModel: DailyQuestsViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()

    // Có cache sẵn từ questRepository.today.value nên trì hoãn refresh 350ms cho xong cú trượt.
    LaunchedEffect(Unit) {
        delay(350)
        viewModel.load()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.warning),
    ) {
        QuestTopBar(
            onBack = onBack,
            resetsAt = state.day?.resetsAt,
            onExpired = viewModel::load,
        )

        val day = state.day
        when {
            day == null && state.isLoading ->
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

            day == null -> Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = state.errorMessage ?: "Chưa tải được nhiệm vụ hôm nay.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    DuoButton(text = "Thử lại", onClick = viewModel::load)
                }
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "chests") {
                    ActivityCard(
                        day = day,
                        claiming = state.claiming,
                        onOpenChest = viewModel::claimChest,
                    )
                }
                item(key = "heading") {
                    Text(
                        text = "Nhiệm vụ hôm nay",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 8.dp, start = 2.dp),
                    )
                }
                items(day.quests, key = { it.id }) { quest ->
                    QuestCard(
                        quest = quest,
                        claiming = state.claiming == quest.id,
                        onClaim = { viewModel.claimQuest(quest) },
                    )
                }
                item(key = "hint") {
                    Text(
                        text = "Tiến độ được tính khi kết thúc ải, trận đấu, bài học, hội thoại AI " +
                            "và ôn tập đến hạn. Quà chưa nhận sẽ làm mới lúc 0 giờ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp, start = 2.dp, end = 2.dp),
                    )
                }
            }
        }
    }

    state.celebration?.let { celebration ->
        RewardCelebrationDialog(
            title = celebration.title,
            prize = {
                val tier = celebration.chestTier
                if (tier != null) {
                    Image(
                        painter = painterResource(chestDrawable(tier)),
                        contentDescription = celebration.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(120.dp),
                    )
                } else {
                    Text(text = "🏅", fontSize = 80.sp)
                }
            },
            reward = celebration.reward,
            onDismiss = viewModel::dismissCelebration,
        )
    }

    // Chỉ khi cái ngày đã có trên màn hình: trước đó thì lỗi chính là cả trang.
    if (state.day != null) {
        state.errorMessage?.let { message ->
            AlertDialog(
                onDismissRequest = viewModel::dismissError,
                confirmButton = { TextButton(onClick = viewModel::dismissError) { Text("Đóng") } },
                text = { Text(message) },
            )
        }
    }
}

@Composable
private fun QuestTopBar(onBack: () -> Unit, resetsAt: String?, onExpired: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val haptic = LocalHapticFeedback.current
        val backIx = remember { MutableInteractionSource() }
        val backPressed by backIx.collectIsPressedAsState()
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onBack()
            },
            interactionSource = backIx,
            modifier = Modifier.pressScale(backPressed, targetScale = 0.90f),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Nhiệm vụ ngày",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (resetsAt != null) {
                QuestCountdownSubtitle(resetsAt = resetsAt, onExpired = onExpired)
            }
        }
    }
}

/** Cô lập đồng hồ đếm ngược 1s thành composable lá để không recompose cả LazyColumn mỗi giây. */
@Composable
private fun QuestCountdownSubtitle(resetsAt: String, onExpired: () -> Unit) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(resetsAt) {
        while (true) {
            now = Instant.now()
            if (hasExpired(resetsAt, now)) {
                onExpired()
                break
            }
            delay(1_000)
        }
    }
    Text(
        text = "Làm mới sau ${countdown(resetsAt, now)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@DrawableRes
private fun chestDrawable(tier: String): Int = when (tier.uppercase()) {
    "GOLD" -> R.drawable.chest_gold
    "SILVER" -> R.drawable.chest_silver
    else -> R.drawable.chest_bronze
}

private fun chestTierLabel(tier: String, fallback: String): String = when (tier.uppercase()) {
    "GOLD" -> "Rương Vàng"
    "SILVER" -> "Rương Bạc"
    "BRONZE" -> "Rương Đồng"
    else -> fallback
}

private fun chestTierAccent(tier: String): Color = when (tier.uppercase()) {
    "GOLD" -> Color(0xFFD97706)
    "SILVER" -> Color(0xFF475569)
    else -> Color(0xFFB45309)
}

/** Thẻ rương hằng ngày: phẳng sạch chuẩn thẻ học, 3 rương vector Đồng / Bạc / Vàng rõ ràng. */
@Composable
private fun ActivityCard(
    day: DailyQuestsDto,
    claiming: String?,
    onOpenChest: (ActivityChestDto) -> Unit,
) {
    val shadowDepth = 3.dp
    Box(modifier = Modifier.fillMaxWidth().padding(bottom = shadowDepth)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(ShapeXl)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        )
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = ShapeXl,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Rương hằng ngày",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${day.activityPoints}/${day.maxActivityPoints} điểm",
                        style = MaterialTheme.typography.titleSmall,
                        color = Orange400,
                        fontWeight = FontWeight.Bold,
                    )
                }

                ProgressTrack(fraction = day.fraction, color = Orange400, height = 12)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    day.chests.forEach { chest ->
                        ChestTile(
                            chest = chest,
                            claiming = claiming == chestKey(chest.milestone),
                            onOpen = { onOpenChest(chest) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** Một ô rương Đồng / Bạc / Vàng rõ màu thật; chỉ nhún khi READY (0 recomposition/s). */
@Composable
private fun ChestTile(
    chest: ActivityChestDto,
    claiming: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = chest.state()
    val bobState = if (state == ChestState.READY) {
        rememberInfiniteTransition(label = "chest").animateFloat(
            initialValue = 1f,
            targetValue = 1.09f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 620), RepeatMode.Reverse),
            label = "chest-bob",
        )
    } else {
        null
    }
    val tierColor = chestTierAccent(chest.tier)
    val borderColor = when (state) {
        ChestState.READY -> Orange400
        ChestState.OPENED -> Green500.copy(alpha = 0.65f)
        ChestState.LOCKED -> MaterialTheme.colorScheme.outline
    }
    val containerColor = when (state) {
        ChestState.READY -> Orange400.copy(alpha = 0.14f)
        ChestState.OPENED -> Green500.copy(alpha = 0.08f)
        ChestState.LOCKED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val enabled = state == ChestState.READY && !claiming

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpen()
        },
        interactionSource = interactionSource,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (state == ChestState.READY) 2.dp else 1.dp, borderColor),
        modifier = modifier.pressScale(pressed && enabled, targetScale = 0.94f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .then(
                        if (bobState != null) {
                            Modifier.graphicsLayer {
                                val s = bobState.value
                                scaleX = s
                                scaleY = s
                            }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(chestDrawable(chest.tier)),
                    contentDescription = chestTierLabel(chest.tier, chest.name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(60.dp),
                    alpha = when (state) {
                        ChestState.READY -> 1f
                        ChestState.OPENED -> 0.72f
                        ChestState.LOCKED -> 0.94f
                    },
                )
                when (state) {
                    ChestState.LOCKED -> ChestBadge(
                        icon = Icons.Filled.Lock,
                        color = tierColor,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )

                    ChestState.OPENED -> ChestBadge(
                        icon = Icons.Filled.Check,
                        color = Green500,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )

                    ChestState.READY -> Unit
                }
            }
            Text(
                text = chestTierLabel(chest.tier, chest.name),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = when {
                    claiming -> "Đang mở..."
                    state == ChestState.READY -> "Chạm mở"
                    state == ChestState.OPENED -> "Đã mở"
                    else -> "${chest.milestone} điểm"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when (state) {
                    ChestState.READY -> Orange400
                    ChestState.OPENED -> Green500
                    ChestState.LOCKED -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (state == ChestState.READY) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

/** Dấu nhỏ gọn ở góc rương: ổ khoá trước mốc, dấu tích khi đã mở. */
@Composable
private fun ChestBadge(icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .offset(x = 2.dp, y = (-2).dp)
            .size(20.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
    }
}

/**
 * Thẻ nhiệm vụ phẳng gọn kiểu thẻ học hiện đại: không sọc dọc màu, không chồng pill rối mắt.
 * Khi xong chờ nhận sẽ nổi viền xanh lá + nút Nhận rõ ràng.
 */
@Composable
private fun QuestCard(quest: DailyQuestDto, claiming: Boolean, onClaim: () -> Unit) {
    val ext = MaterialTheme.extendedColors
    val borderColor = if (quest.claimable) Green500 else MaterialTheme.colorScheme.outline
    val ledgeColor = if (quest.claimable) {
        Green500.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }
    val progressColor = when {
        quest.completed -> Green500
        else -> Sky500
    }
    val shadowDepth = 3.dp

    Box(modifier = Modifier.fillMaxWidth().padding(bottom = shadowDepth)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(ShapeXl)
                .background(ledgeColor),
        )
        Surface(
            color = if (quest.claimable) {
                ext.successContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(if (quest.claimable) 2.dp else 1.5.dp, borderColor),
            shape = ShapeXl,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = quest.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (quest.claimed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${quest.progress}/${quest.target}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (quest.completed) Green500 else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                ProgressTrack(
                    fraction = quest.fraction,
                    color = progressColor,
                    height = 10,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RewardInline(
                            icon = Icons.Rounded.Bolt,
                            value = "+${quest.activityPoints}",
                            tint = Orange400,
                        )
                        RewardInline(
                            icon = Icons.Rounded.MonetizationOn,
                            value = "+${quest.rewardGold}",
                            tint = Color(0xFFD97706),
                        )
                        RewardInline(
                            icon = Icons.Rounded.Star,
                            value = "+${quest.rewardExp}",
                            tint = Sky500,
                        )
                    }
                    when {
                        quest.claimed -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Green500,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Đã nhận",
                                style = MaterialTheme.typography.labelLarge,
                                color = Green500,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        quest.completed -> DuoButton(
                            text = if (claiming) "..." else "Nhận",
                            onClick = onClaim,
                            modifier = Modifier.width(86.dp),
                            enabled = !claiming,
                            size = DuoButtonSize.Small,
                            variant = DuoButtonVariant.Primary,
                            fullWidth = false,
                        )

                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardInline(icon: ImageVector, value: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

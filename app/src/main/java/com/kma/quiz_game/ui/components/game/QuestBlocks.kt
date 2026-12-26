package com.kma.quiz_game.ui.components.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Flag
import com.kma.quiz_game.ui.theme.extendedColors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kma.quiz_game.data.remote.dto.DailyQuestsDto
import com.kma.quiz_game.data.remote.dto.QuestCompletedDto
import com.kma.quiz_game.data.remote.dto.QuestRewardDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.ShapeXxl
import com.kma.quiz_game.ui.theme.Sky500
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Nhiệm vụ hằng ngày theo cách lộ trình học hiện chúng ra: hôm nay đã đi tới đâu, và một chấm đỏ
 * khi có thứ gì đang chờ được nhận. Bấm vào nó là mở màn hình nhiệm vụ.
 *
 * Cũng được vẽ cả khi ngày hôm đó chưa tải xong, như một đường vào đơn thuần, để lộ trình không
 * bị dịch khi request về tới.
 */
@Composable
fun QuestBanner(day: DailyQuestsDto?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val ext = MaterialTheme.extendedColors
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = ShapeXl,
        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(
            containerColor = ext.warningContainer,
            contentColor = ext.onWarningContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ext.warning.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = ext.warning,
                        modifier = Modifier.size(26.dp),
                    )
                }
                val claimable = day?.claimableCount ?: 0
                if (claimable > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(ext.error),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$claimable",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Nhiệm vụ ngày", style = MaterialTheme.typography.titleMedium)
                if (day == null) {
                    Text(
                        text = "Hoàn thành nhiệm vụ để mở rương mỗi ngày.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        text = "${day.questsDone}/${day.quests.size} nhiệm vụ · " +
                            "${day.activityPoints}/${day.maxActivityPoints} điểm",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    ProgressTrack(fraction = day.fraction, color = Orange400)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/** Một thanh tiến độ bo góc chạy hoạt ảnh tới [fraction], vẽ qua drawBehind (0 relayout, đầu bo luôn nét). */
@Composable
fun ProgressTrack(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Int = 8) {
    val animated = animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "progress",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp)
            .drawBehind {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(color = trackColor, size = size, cornerRadius = radius)
                val f = animated.value.coerceIn(0f, 1f)
                if (f > 0f) {
                    val fillW = (size.width * f).coerceAtLeast(minOf(size.width, size.height))
                    drawRoundRect(
                        color = color,
                        size = Size(fillW, size.height),
                        cornerRadius = radius,
                    )
                }
            },
    )
}

/**
 * Những nhiệm vụ mà một battle hay một match vừa làm xong, trên màn hình kết quả của nó.
 *
 * Chỉ có tên và số điểm: vàng và kinh nghiệm thì được nhận ở màn hình nhiệm vụ, và nói chúng ra ở
 * đây sẽ đọc ra như là đã trả rồi.
 */
@Composable
fun QuestsCompletedCard(quests: List<QuestCompletedDto>, onOpenQuests: (() -> Unit)? = null) {
    if (quests.isEmpty()) return
    RewardCard {
        Text(
            text = "Nhiệm vụ hoàn thành",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Green500,
        )
        quests.forEach { quest ->
            RewardRow(label = "✅ ${quest.title}", value = "+${quest.activityPoints} điểm", color = Orange400)
        }
        if (onOpenQuests != null) {
            DuoButton(
                text = "Nhận thưởng",
                onClick = onOpenQuests,
                variant = DuoButtonVariant.Secondary,
            )
        }
    }
}

/**
 * Cái toast trong game: một banner trượt xuống từ trên trong ba giây khi một battle hay một match
 * làm xong một nhiệm vụ, để khoảnh khắc đó được để ý trước khi người học cuộn xuống tới card.
 *
 * Đặt nó cuối cùng trong một [Box] phủ lên phần nội dung của màn hình.
 */
@Composable
fun QuestToast(quests: List<QuestCompletedDto>, modifier: Modifier = Modifier) {
    var visible by remember(quests) { mutableStateOf(false) }
    LaunchedEffect(quests) {
        if (quests.isEmpty()) return@LaunchedEffect
        visible = true
        delay(TOAST_MILLIS)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = ShapeXl,
            color = Green500,
            shadowElevation = 6.dp,
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = "🎉", fontSize = 24.sp)
                Text(
                    text = if (quests.size == 1) {
                        "Hoàn thành nhiệm vụ: ${quests.first().title}"
                    } else {
                        "Hoàn thành ${quests.size} nhiệm vụ ngày!"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private const val TOAST_MILLIS = 3_000L

/**
 * Những gì một lần nhận thưởng đã trả, dựng thành một khoảnh khắc: cái hòm (hoặc tấm huân chương)
 * bật ra trên những tia sáng đang quay, giấy hoa rơi xuống, và vàng cùng kinh nghiệm đếm lên từ 0.
 *
 * Chỉ dùng hoạt ảnh của Compose -- không có file Lottie nào phải đóng kèm. [prize] vẽ ra thứ đang
 * được mở: sprite của một cái hòm, hoặc một tấm huân chương cho một nhiệm vụ.
 */
@Composable
fun RewardCelebrationDialog(
    title: String,
    prize: @Composable () -> Unit,
    reward: QuestRewardDto,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(shape = ShapeXxl, color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                        TurningRays(color = Orange400, modifier = Modifier.fillMaxSize())
                        PopIn(prize)
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    CountUpRow(label = "Vàng", value = reward.gold.delta, color = Orange400)
                    CountUpRow(label = "Kinh nghiệm", value = reward.exp.delta, color = Sky500)
                    if (reward.exp.leveledUp) {
                        Text(
                            text = "Lên cấp ${reward.exp.levelBefore} → ${reward.exp.levelAfter}!",
                            style = MaterialTheme.typography.titleMedium,
                            color = Indigo500,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    reward.loot?.let { loot -> LootReward(name = loot.name, rarity = loot.rarity) }
                    Spacer(Modifier.height(4.dp))
                    DuoButton(text = "Tuyệt vời!", onClick = onDismiss)
                }
            }
            // Phủ lên card, to bằng card; một Canvas trần thì không nhận cú chạm nào, nên cái nút
            // vẫn hoạt động.
            ConfettiBurst(modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
private fun CountUpRow(label: String, value: Int, color: Color) {
    if (value <= 0) return
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) { target = value }
    val shown by animateIntAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 900),
        label = "count-up",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.titleMedium)
        Text(
            text = "+$shown",
            style = MaterialTheme.typography.headlineSmall,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PopIn(content: @Composable () -> Unit) {
    val scale = remember { Animatable(0.2f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 300f))
    }
    Box(
        modifier = Modifier.graphicsLayer {
            val s = scale.value
            scaleX = s
            scaleY = s
        },
    ) { content() }
}

/** Vầng sáng phía sau phần thưởng: mười hai cái nêm mềm đang quay chậm (cache Path, GPU rotate/alpha). */
@Composable
private fun TurningRays(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "rays")
    val angle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 9_000, easing = LinearEasing)),
        label = "rays-angle",
    )
    val pulse = transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.32f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "rays-pulse",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = angle.value
                alpha = pulse.value
            }
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f
                val wedge = (Math.PI * 2 / RAY_COUNT / 2).toFloat()
                val combined = Path().apply {
                    repeat(RAY_COUNT) { index ->
                        val start = (Math.PI * 2 * index / RAY_COUNT).toFloat()
                        moveTo(center.x, center.y)
                        lineTo(center.x + radius * cos(start), center.y + radius * sin(start))
                        lineTo(center.x + radius * cos(start + wedge), center.y + radius * sin(start + wedge))
                        close()
                    }
                }
                onDrawBehind {
                    drawPath(combined, color)
                }
            },
    )
}

private const val RAY_COUNT = 12

private data class Confetto(
    val x: Float,
    val drift: Float,
    val speed: Float,
    val spin: Float,
    val color: Color,
)

/** Một đợt giấy rơi, vẽ một lần rồi để nó lắng xuống dưới card. */
@Composable
private fun ConfettiBurst(modifier: Modifier = Modifier) {
    val pieces = remember {
        val palette = listOf(Orange400, Sky500, Green500, Rose500, Indigo500)
        List(CONFETTI_COUNT) {
            Confetto(
                x = Random.nextFloat(),
                drift = Random.nextFloat() * 0.3f - 0.15f,
                speed = 0.7f + Random.nextFloat() * 0.6f,
                spin = Random.nextFloat() * 720f - 360f,
                color = palette[it % palette.size],
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis = 1_800, easing = LinearEasing)) }
    Canvas(modifier = modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        pieces.forEach { piece ->
            val x = (piece.x + piece.drift * t) * size.width
            val y = (-0.1f + piece.speed * t * 1.2f) * size.height
            rotate(degrees = piece.spin * t, pivot = Offset(x, y)) {
                drawRect(
                    color = piece.color.copy(alpha = 1f - t * 0.6f),
                    topLeft = Offset(x - 4f, y - 8f),
                    size = Size(8.dp.toPx() / 1.2f, 14.dp.toPx() / 1.6f),
                )
            }
        }
    }
}

private const val CONFETTI_COUNT = 40

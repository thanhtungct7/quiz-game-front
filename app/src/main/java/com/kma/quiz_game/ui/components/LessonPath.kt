package com.kma.quiz_game.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kma.quiz_game.ui.components.battle.monsterArt
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Green600
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * [NEEDS_REVIEW]: quái đã bị hạ nhưng trận đó còn câu sai, nên bài chưa hoàn thành cho tới khi
 * người học sửa đúng hết các câu đó. Bài sau nó vẫn khoá.
 */
enum class LessonNodeStatus { LOCKED, ACTIVE, NEEDS_REVIEW, COMPLETE }

/**
 * Một cửa ải trên lộ trình.
 *
 * [monsterArtCode] đến từ `GET /battles/courses/{id}/monsters` -- một request cho cả bản đồ -- và
 * là null cho tới khi nó về, hoặc khi danh mục không có monster nào cho cửa ải này. Nút vẫn vẽ ra
 * trong trường hợp đó: một monster bị thiếu không bao giờ được làm người chơi mất đường vào một lesson.
 */
data class LessonPathItem(
    val id: String,
    val title: String,
    val status: LessonNodeStatus,
    val monsterArtCode: String? = null,
    val isBoss: Boolean = false,
    /** True khi monster của cửa ải này đã bị hạ ít nhất một lần. */
    val cleared: Boolean = false,
)

/** Lộ trình lesson hình zic-zắc: một chu kỳ 8 độ lệch ngang, so le trái/phải. */
private val CYCLE_OFFSETS_DP = listOf(0, 40, 64, 40, 0, -40, -64, -40)

@Composable
fun LessonPath(
    lessons: List<LessonPathItem>,
    onLessonClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MaterialTheme.extendedColors
    val lineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.78f)
    val backdropColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    val backdropBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.46f)
    val accentGlowGreen = ext.success.copy(alpha = 0.14f)
    val accentGlowSky = ext.info.copy(alpha = 0.13f)
    val accentGlowGold = ext.warning.copy(alpha = 0.12f)
    val shape = RoundedCornerShape(24.dp)

    // Đặt lộ trình trong một khung bản đồ dịu mắt kèm họa tiết mờ cache bằng drawWithCache
    // để không vẽ lại hàng trăm chấm/gradient mỗi frame khi cuộn hoặc chuyển màn.
    Box(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(backdropColor)
            .border(1.dp, backdropBorder, shape)
            .drawWithCache {
                val canvasW = size.width
                val canvasH = size.height
                val step = 32.dp.toPx()
                val dotColor = lineColor.copy(alpha = 0.34f)
                val dotRadius = 1.5.dp.toPx()
                val dotPoints = buildList {
                    var y = step / 2f
                    while (y < canvasH) {
                        var x = step / 2f
                        while (x < canvasW) {
                            add(Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
                val glowStep = 210.dp.toPx()
                val glowRadius = 92.dp.toPx()
                val ringRadius = 42.dp.toPx()
                val ringStroke = Stroke(width = 1.dp.toPx())
                data class GlowSpec(val center: Offset, val brush: Brush, val ringColor: Color)
                val glows = buildList {
                    var gy = 72.dp.toPx()
                    var idx = 0
                    while (gy < canvasH) {
                        val leftSide = idx % 2 == 0
                        val cx = if (leftSide) canvasW * 0.14f else canvasW * 0.86f
                        val center = Offset(cx, gy)
                        val color = when (idx % 3) {
                            0 -> accentGlowGreen
                            1 -> accentGlowSky
                            else -> accentGlowGold
                        }
                        add(
                            GlowSpec(
                                center = center,
                                brush = Brush.radialGradient(
                                    colors = listOf(color, Color.Transparent),
                                    center = center,
                                    radius = glowRadius,
                                ),
                                ringColor = color.copy(alpha = color.alpha * 1.1f),
                            ),
                        )
                        gy += glowStep
                        idx++
                    }
                }
                onDrawBehind {
                    for (pt in dotPoints) {
                        drawCircle(color = dotColor, radius = dotRadius, center = pt)
                    }
                    for (g in glows) {
                        drawCircle(brush = g.brush, radius = glowRadius, center = g.center)
                        drawCircle(color = g.ringColor, radius = ringRadius, center = g.center, style = ringStroke)
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            lessons.forEachIndexed { index, item ->
                val offsetX = CYCLE_OFFSETS_DP[index % CYCLE_OFFSETS_DP.size].dp
                val nextOffsetX = if (index < lessons.lastIndex) {
                    CYCLE_OFFSETS_DP[(index + 1) % CYCLE_OFFSETS_DP.size].dp
                } else {
                    null
                }
                Box(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .offset(x = offsetX),
                ) {
                    LessonNode(
                        status = item.status,
                        onClick = { onLessonClick(item.id) },
                        monsterArtCode = item.monsterArtCode,
                        isBoss = item.isBoss,
                        cleared = item.cleared,
                    )
                }
                // Đường nét đứt uốn lượn nối giữa hai node liên tiếp (cache Path/Stroke để không cấp phát mỗi frame)
                if (nextOffsetX != null) {
                    Box(
                        modifier = Modifier
                            .size(width = 200.dp, height = 26.dp)
                            .drawWithCache {
                                val startX = size.width / 2f + offsetX.toPx()
                                val endX = size.width / 2f + nextOffsetX.toPx()
                                val path = Path().apply {
                                    moveTo(startX, 0f)
                                    cubicTo(
                                        startX, size.height * 0.65f,
                                        endX, size.height * 0.35f,
                                        endX, size.height,
                                    )
                                }
                                val stroke = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
                                )
                                onDrawBehind {
                                    drawPath(path = path, color = lineColor, style = stroke)
                                }
                            },
                    )
                }
            }
        }
    }
}

@Composable
fun LessonNode(
    status: LessonNodeStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    monsterArtCode: String? = null,
    isBoss: Boolean = false,
    cleared: Boolean = false,
) {
    val size = if (isBoss) 78.dp else 66.dp
    val interactive = status != LessonNodeStatus.LOCKED
    // Không tạo InteractionSource / animation state cho hàng chục node bị khoá để vào màn Học nhẹ hơn.
    val interactionSource = if (interactive) remember { MutableInteractionSource() } else null
    val pressed = if (interactionSource != null) {
        val state by interactionSource.collectIsPressedAsState()
        state
    } else {
        false
    }
    val ext = MaterialTheme.extendedColors
    // Monster ngồi trên một cái đĩa trơn có vành xanh chứ không phải trên nền xanh đặc: một số
    // hình vẽ vốn đã xanh (con slime là 🟢), và trên một cái đĩa xanh thì nó biến mất luôn.
    val showsMonster = interactive && monsterArtCode != null
    val beckons = status == LessonNodeStatus.ACTIVE || status == LessonNodeStatus.NEEDS_REVIEW
    val ringColor = if (status == LessonNodeStatus.NEEDS_REVIEW) ext.warning else ext.success
    val rimColor = when {
        !interactive -> ext.lockedBorder
        status == LessonNodeStatus.NEEDS_REVIEW -> ext.warningShadow
        else -> ext.successShadow
    }
    val depth = 5.dp
    val beaconProgress = if (beckons) rememberBeacon() else null
    Box(contentAlignment = Alignment.TopCenter, modifier = modifier) {
        if (status == LessonNodeStatus.ACTIVE) {
            StartTooltip(
                color = ext.success,
                modifier = Modifier.offset(y = (-6).dp),
            )
        } else if (status == LessonNodeStatus.NEEDS_REVIEW) {
            StartTooltip(
                label = "SỬA LỖI",
                color = ext.warning,
                modifier = Modifier.offset(y = (-6).dp),
            )
        }
        Box(
            modifier = Modifier
                .padding(top = if (beckons) 28.dp else 0.dp)
                .then(if (interactive) Modifier.pressScale(pressed, targetScale = 0.94f) else Modifier)
                .padding(bottom = depth)
                .drawBehind {
                    // Focus Beacon: vẽ ngoài khung layout để không đẩy tooltip hay đường nét đứt.
                    val progress = beaconProgress?.value ?: return@drawBehind
                    val baseR = size.toPx() / 2f
                    val radius = baseR + progress * 12.dp.toPx()
                    drawCircle(
                        color = ringColor.copy(alpha = (1f - progress) * 0.55f),
                        radius = radius,
                        center = Offset(this.size.width / 2f, this.size.height / 2f),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            // Đế nổi 3D dưới từng node bài học
            Box(
                modifier = Modifier
                    .size(size)
                    .offset(y = depth)
                    .clip(ShapeFull)
                    .background(rimColor),
            )
            Box(
                modifier = Modifier
                    .size(size)
                    .offset(y = if (pressed && interactive) 3.dp else 0.dp)
                    .clip(ShapeFull)
                    .background(if (showsMonster) MaterialTheme.colorScheme.surface else nodeBackground(status))
                    .then(
                        nodeBorderWidth(status, showsMonster).let { width ->
                            if (width > 0.dp) {
                                Modifier.border(
                                    width = width,
                                    color = when {
                                        showsMonster -> ringColor
                                        status == LessonNodeStatus.NEEDS_REVIEW -> ext.warningShadow.copy(alpha = 0.5f)
                                        else -> Color.White.copy(alpha = 0.25f)
                                    },
                                    shape = CircleShape,
                                )
                            } else {
                                Modifier
                            }
                        },
                    )
                    .then(
                        if (interactionSource != null) {
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = onClick,
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    status == LessonNodeStatus.LOCKED ->
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "đã khoá",
                            tint = ext.lockedContent,
                            modifier = Modifier.size(24.dp),
                        )

                    monsterArtCode != null -> Text(
                        text = monsterArt(monsterArtCode),
                        fontSize = if (isBoss) 34.sp else 28.sp,
                    )

                    status == LessonNodeStatus.COMPLETE ->
                        Icon(Icons.Filled.Check, contentDescription = "đã hoàn thành", tint = Color.White, modifier = Modifier.size(28.dp))

                    status == LessonNodeStatus.NEEDS_REVIEW ->
                        Icon(Icons.Filled.Edit, contentDescription = "cần sửa lỗi", tint = Color.White, modifier = Modifier.size(28.dp))

                    else ->
                        Icon(Icons.Filled.Star, contentDescription = "bắt đầu", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }

        // Căn chỉnh nhẹ badge khi có Focus Beacon
        if (status == LessonNodeStatus.NEEDS_REVIEW && showsMonster) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = "cần sửa lỗi",
                tint = Color.White,
                modifier = Modifier
                    .offset(x = (-22).dp, y = 46.dp)
                    .size(20.dp)
                    .clip(ShapeFull)
                    .background(Orange400)
                    .padding(3.dp),
            )
        }
        if (cleared && status != LessonNodeStatus.LOCKED) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "đã hạ",
                tint = Color.White,
                modifier = Modifier
                    .offset(x = 22.dp, y = 26.dp)
                    .size(20.dp)
                    .clip(ShapeFull)
                    .background(Green600)
                    .padding(2.dp),
            )
        }
    }
}

/** Cửa ải đáng chơi kế tiếp thì phập phồng, nên nó đọc ra là cái đáng bấm mà không cần dán nhãn
 * lên mọi nút. */
@Composable
private fun rememberBeacon(): State<Float> =
    rememberInfiniteTransition(label = "focusBeacon").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 2000), RepeatMode.Restart),
        label = "focusBeaconProgress",
    )

@Composable
private fun StartTooltip(
    modifier: Modifier = Modifier,
    label: String = "BẮT ĐẦU",
    color: Color = Color.Unspecified,
) {
    val bg = if (color == Color.Unspecified) MaterialTheme.colorScheme.primary else color
    Box(
        modifier = modifier
            .clip(ShapeFull)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
        )
    }
}

/**
 * Một cửa ải bị khoá thì đọc màu từ theme chứ không từ một màu xám sáng cố định.
 *
 * `Neutral200` là một màu xám *sáng*: trên lộ trình tối thì mọi nút bị khoá hoá ra lại là thứ sáng
 * nhất trên màn hình, trái ngược hoàn toàn với dáng vẻ của "bị khoá". Hai trạng thái đã mở thì giữ
 * màu xanh thương hiệu ở cả hai theme -- đó là dấu ấn của lộ trình, và nó đọc được trên nền nào
 * cũng vậy.
 */
@Composable
private fun nodeBackground(status: LessonNodeStatus): Color = when (status) {
    LessonNodeStatus.COMPLETE -> Green500
    LessonNodeStatus.ACTIVE -> Green500
    LessonNodeStatus.NEEDS_REVIEW -> Orange400
    LessonNodeStatus.LOCKED -> MaterialTheme.colorScheme.surfaceContainerHighest
}

private fun nodeBorderWidth(status: LessonNodeStatus, showsMonster: Boolean) = when {
    status == LessonNodeStatus.ACTIVE || status == LessonNodeStatus.NEEDS_REVIEW -> 4.dp
    status == LessonNodeStatus.COMPLETE && showsMonster -> 3.dp
    else -> 0.dp
}

@Preview(showBackground = true)
@Composable
private fun LessonPathPreview() {
    Quiz_gameTheme {
        LessonPath(
            lessons = listOf(
                LessonPathItem("1", "Lesson 1", LessonNodeStatus.COMPLETE, "SLIME", cleared = true),
                LessonPathItem("2", "Lesson 2", LessonNodeStatus.ACTIVE, "GOBLIN"),
                LessonPathItem("3", "Lesson 3", LessonNodeStatus.LOCKED, "DIRE_WOLF"),
                LessonPathItem("4", "Lesson 4", LessonNodeStatus.LOCKED, "DRAGON", isBoss = true),
            ),
            onLessonClick = {},
        )
    }
}

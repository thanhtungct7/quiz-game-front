package com.kma.quiz_game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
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
    unitIndex: Int = 0,
    accentColor: Color = MaterialTheme.extendedColors.success,
    accentShadow: Color = MaterialTheme.extendedColors.successShadow,
) {
    val lineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.9f)
    val buddyIndex = lessons.indexOfFirst {
        it.status == LessonNodeStatus.ACTIVE || it.status == LessonNodeStatus.NEEDS_REVIEW
    }
    var decorCount = 0

    // Lộ trình nổi trực tiếp trên nền tổng (#EEF3F8 Light / #0E1720 Dark) -- các Slime biến thể
    // neo theo tâm hàng (±76dp) để không bao giờ bị cắt mép trên máy hẹp 360dp.
    Box(modifier = modifier.padding(horizontal = 16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            lessons.forEachIndexed { index, item ->
                val rawOffset = CYCLE_OFFSETS_DP[index % CYCLE_OFFSETS_DP.size]
                val offsetX = rawOffset.dp
                val nextOffsetX = if (index < lessons.lastIndex) {
                    CYCLE_OFFSETS_DP[(index + 1) % CYCLE_OFFSETS_DP.size].dp
                } else {
                    null
                }
                val isBuddyRow = item.status == LessonNodeStatus.ACTIVE || item.status == LessonNodeStatus.NEEDS_REVIEW
                val isPeak = index % 8 == 2 || index % 8 == 6
                val showDecor = !isBuddyRow &&
                    isPeak &&
                    decorCount < MAX_DECOR_PER_UNIT &&
                    (buddyIndex == -1 || kotlin.math.abs(index - buddyIndex) > 1)
                val currentDecorSlot = if (showDecor) decorCount++ else -1

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBuddyRow) {
                        val buddyX = if (rawOffset >= 0) (-84).dp else 84.dp
                        RimuruSlime(
                            accessory = SlimeAccessory.GradCap,
                            expression = if (item.status == LessonNodeStatus.NEEDS_REVIEW) {
                                SlimeExpression.Sad
                            } else {
                                SlimeExpression.Happy
                            },
                            idleStyle = SlimeIdleStyle.Hop,
                            idleDurationMs = 1_550,
                            isSleeping = false,
                            size = 82.dp,
                            modifier = Modifier.offset(x = buddyX, y = 8.dp),
                        )
                    } else if (showDecor) {
                        val locked = item.status == LessonNodeStatus.LOCKED
                        val variantSeed = unitIndex * 3 + currentDecorSlot
                        val decorX = if (rawOffset >= 0) (-80).dp else 80.dp
                        RimuruSlime(
                            accessory = DECOR_ACCESSORIES[variantSeed % DECOR_ACCESSORIES.size],
                            expression = if (locked) {
                                SlimeExpression.SleepyZzz
                            } else {
                                CHEER_EXPRESSIONS[(unitIndex + currentDecorSlot) % CHEER_EXPRESSIONS.size]
                            },
                            idleStyle = SlimeIdleStyle.entries[(unitIndex + currentDecorSlot) % SlimeIdleStyle.entries.size],
                            idleDurationMs = 2_300 + ((unitIndex + currentDecorSlot) % 3) * 350,
                            isSleeping = locked,
                            size = 86.dp,
                            modifier = Modifier.offset(x = decorX, y = 2.dp),
                        )
                    }
                    LessonNode(
                        status = item.status,
                        onClick = { onLessonClick(item.id) },
                        monsterArtCode = item.monsterArtCode,
                        isBoss = item.isBoss,
                        cleared = item.cleared,
                        lessonIndex = index,
                        accentColor = accentColor,
                        accentShadow = accentShadow,
                        modifier = Modifier.offset(x = offsetX),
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
    lessonIndex: Int = 0,
    accentColor: Color = MaterialTheme.extendedColors.success,
    accentShadow: Color = MaterialTheme.extendedColors.successShadow,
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
    // Quái thường `SLIME` đang dùng emoji chấm xanh 🟢 khá đơn điệu; thay bằng bộ icon bài học
    // phong phú kiểu Duolingo (và giữ emoji riêng cho các quái đặc biệt như Goblin, Sói, Rồng...).
    val showSpecialMonster = interactive && monsterArtCode != null && monsterArtCode != "SLIME"
    val showsMonster = showSpecialMonster
    val beckons = status == LessonNodeStatus.ACTIVE || status == LessonNodeStatus.NEEDS_REVIEW
    val ringColor = when {
        status == LessonNodeStatus.NEEDS_REVIEW -> ext.warning
        isBoss && interactive -> Color(0xFFF59E0B)
        else -> accentColor
    }
    val rimColor = when {
        !interactive -> ext.lockedBorder
        status == LessonNodeStatus.NEEDS_REVIEW -> ext.warningShadow
        isBoss -> Color(0xFFB45309)
        else -> accentShadow
    }
    val nodeIcon = lessonNodeIcon(lessonIndex, isBoss)
    val depth = 5.dp
    val pressDepthPx = with(LocalDensity.current) { depth.toPx() }
    val pressAnim = remember { Animatable(0f) }
    val pressProgress = if (interactive) pressAnim else null
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var firing by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, interactive) {
        if (!interactive) return@LaunchedEffect
        if (pressed) {
            pressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MotionDuration.PRESS_MS,
                    easing = MotionDuration.EmphasizedDecelerate,
                ),
            )
        } else if (!firing) {
            pressAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = MotionDuration.RELEASE_MS,
                    easing = MotionDuration.EmphasizedDecelerate,
                ),
            )
        }
    }
    val beaconProgress = if (beckons) rememberBeacon() else null
    Box(contentAlignment = Alignment.TopCenter, modifier = modifier) {
        if (status == LessonNodeStatus.ACTIVE) {
            StartTooltip(
                color = accentColor,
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
                .then(
                    if (pressProgress != null) {
                        Modifier.graphicsLayer {
                            val s = 1f - 0.05f * pressProgress.value
                            scaleX = s
                            scaleY = s
                        }
                    } else {
                        Modifier
                    },
                )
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
                    .then(
                        if (pressProgress != null) {
                            Modifier.graphicsLayer { translationY = pressDepthPx * pressProgress.value }
                        } else {
                            Modifier
                        },
                    )
                    .clip(ShapeFull)
                    .background(if (showsMonster) MaterialTheme.colorScheme.surface else nodeBackground(status, accentColor))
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
                        if (interactionSource != null && pressProgress != null) {
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    if (firing) return@clickable
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    firing = true
                                    scope.launch {
                                        try {
                                            if (pressProgress.value < 0.99f) {
                                                pressProgress.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(
                                                        durationMillis = MotionDuration.PRESS_MS,
                                                        easing = MotionDuration.EmphasizedDecelerate,
                                                    ),
                                                )
                                            }
                                            delay(45L)
                                            onClick()
                                            pressProgress.animateTo(
                                                targetValue = 0f,
                                                animationSpec = tween(
                                                    durationMillis = MotionDuration.RELEASE_MS,
                                                    easing = MotionDuration.EmphasizedDecelerate,
                                                ),
                                            )
                                        } finally {
                                            firing = false
                                        }
                                    }
                                },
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
                            imageVector = nodeIcon,
                            contentDescription = "đã khoá",
                            tint = ext.lockedContent,
                            modifier = Modifier.size(if (isBoss) 32.dp else 26.dp),
                        )

                    showSpecialMonster -> Text(
                        text = monsterArt(monsterArtCode),
                        fontSize = if (isBoss) 34.sp else 28.sp,
                    )

                    status == LessonNodeStatus.COMPLETE ->
                        Icon(
                            imageVector = if (isBoss) Icons.Rounded.EmojiEvents else nodeIcon,
                            contentDescription = "đã hoàn thành",
                            tint = Color.White,
                            modifier = Modifier.size(if (isBoss) 34.dp else 28.dp),
                        )

                    status == LessonNodeStatus.NEEDS_REVIEW ->
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "cần sửa lỗi",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )

                    else ->
                        Icon(
                            imageVector = if (isBoss) Icons.Rounded.EmojiEvents else nodeIcon,
                            contentDescription = "bắt đầu",
                            tint = Color.White,
                            modifier = Modifier.size(if (isBoss) 36.dp else 30.dp),
                        )
                }
            }
            // Huy hiệu nhỏ ở góc dưới phải cho node đã khoá (ổ khoá) hoặc hoàn thành (dấu tick vàng/xanh)
            // để mỗi node vẫn mang icon bài học sinh động như Duolingo mà không mất trạng thái.
            if (status == LessonNodeStatus.LOCKED) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.5.dp, ext.lockedBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = ext.lockedContent,
                        modifier = Modifier.size(12.dp),
                    )
                }
            } else if (status == LessonNodeStatus.COMPLETE && !showSpecialMonster) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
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
private const val MAX_DECOR_PER_UNIT = 4

private enum class SlimeAccessory {
    GradCap,
    BookGlasses,
    Headphones,
    KnightCrown,
    RedScarf,
    StarFlag,
    NonLa,
    LiXi,
    PeachBlossom,
    ApricotBlossom,
}
private enum class SlimeExpression { Happy, Smart, Starry, SleepyZzz, Sad }
private enum class SlimeIdleStyle { Squish, Tilt, Hop }

/** Ưu tiên phụ kiện Tết (lì xì, nón lá, hoa đào, hoa mai) xuất hiện dày ở các khúc cua. */
private val DECOR_ACCESSORIES = listOf(
    SlimeAccessory.LiXi,
    SlimeAccessory.NonLa,
    SlimeAccessory.PeachBlossom,
    SlimeAccessory.ApricotBlossom,
    SlimeAccessory.LiXi,
    SlimeAccessory.PeachBlossom,
    SlimeAccessory.GradCap,
    SlimeAccessory.KnightCrown,
    SlimeAccessory.RedScarf,
    SlimeAccessory.StarFlag,
)

private val CHEER_EXPRESSIONS = listOf(
    SlimeExpression.Happy,
    SlimeExpression.Smart,
    SlimeExpression.Starry,
)

private val BLOSSOM_PETAL_OFFSETS = listOf(
    Offset(0f, -6.5f), Offset(6.2f, -2f), Offset(3.8f, 5.2f),
    Offset(-3.8f, 5.2f), Offset(-6.2f, -2f),
)

/**
 * Linh vật Slime Rimuru lắp ghép dùng chung cho cả bài đang mở lẫn tiểu cảnh cổ vũ dọc lộ trình:
 * 6 phụ kiện × 5 biểu cảm trên cùng hệ tọa độ 96×96 (chừa ~28% phía trên cho mũ, vương miện, cờ, zZ).
 * Toàn bộ Path & Brush được cache trong `drawWithCache`; animation chạy thẳng trên `graphicsLayer`.
 */
@Composable
private fun RimuruSlime(
    accessory: SlimeAccessory,
    expression: SlimeExpression,
    idleStyle: SlimeIdleStyle,
    idleDurationMs: Int,
    isSleeping: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    // Chỉ khởi tạo infinite transition cho Slime đang thức để tiết kiệm GPU trên chặng bị khoá.
    val idleState = if (!isSleeping) {
        rememberInfiniteTransition(label = "slimeIdle").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = idleDurationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "slimeIdleT",
        )
    } else {
        null
    }
    val bounceAnim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val hopPx = with(LocalDensity.current) { 5.dp.toPx() }
    val baseAlpha = if (isSleeping) 0.52f else 1f
    val sleepTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                alpha = baseAlpha
                transformOrigin = TransformOrigin(0.5f, 0.90f)
                val t = idleState?.value ?: 0f
                val b = bounceAnim.value
                var sx = 1f
                var sy = 1f
                var ty = 0f
                var rot = 0f
                if (!isSleeping) {
                    when (idleStyle) {
                        SlimeIdleStyle.Squish -> {
                            sx = 1f + 0.06f * t
                            sy = 1f - 0.07f * t
                        }
                        SlimeIdleStyle.Tilt -> {
                            rot = -4f + 8f * t
                        }
                        SlimeIdleStyle.Hop -> {
                            ty = -hopPx * t
                            sx = 1.03f - 0.05f * t
                            sy = 0.96f + 0.07f * t
                        }
                    }
                }
                // Cộng hưởng nhấn dẻo khi chạm (squish bounce)
                sx *= 1f + 0.14f * b
                sy *= 1f - 0.13f * b
                scaleX = sx
                scaleY = sy
                translationY = ty
                rotationZ = rot
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        bounceAnim.snapTo(0f)
                        bounceAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = keyframes {
                                durationMillis = 280
                                1f at 70
                                -0.45f at 165
                                0.15f at 225
                                0f at 280
                            },
                        )
                    }
                },
            )
            .drawWithCache {
                val u = minOf(this.size.width, this.size.height) / 96f
                val bodyBrush = Brush.verticalGradient(
                    0f to Color(0xFF81D4FA),
                    0.52f to Color(0xFF29B6F6),
                    1f to Color(0xFF0288D1),
                    startY = 28f * u,
                    endY = 82f * u,
                )
                val bodyPath = Path().apply {
                    moveTo(48f * u, 30f * u)
                    cubicTo(28f * u, 30f * u, 14f * u, 47f * u, 14f * u, 65f * u)
                    cubicTo(14f * u, 76f * u, 28f * u, 82f * u, 48f * u, 82f * u)
                    cubicTo(68f * u, 82f * u, 82f * u, 76f * u, 82f * u, 65f * u)
                    cubicTo(82f * u, 47f * u, 68f * u, 30f * u, 48f * u, 30f * u)
                    close()
                }
                val bottomGlowPath = Path().apply {
                    moveTo(23f * u, 69f * u)
                    cubicTo(29f * u, 77f * u, 67f * u, 77f * u, 73f * u, 69f * u)
                    cubicTo(70f * u, 77f * u, 60f * u, 80f * u, 48f * u, 80f * u)
                    cubicTo(36f * u, 80f * u, 26f * u, 77f * u, 23f * u, 69f * u)
                    close()
                }
                val highlightPath = Path().apply {
                    moveTo(28f * u, 47f * u)
                    cubicTo(29f * u, 40f * u, 36f * u, 35f * u, 41f * u, 35f * u)
                    cubicTo(38f * u, 39f * u, 34f * u, 43f * u, 32f * u, 49f * u)
                    close()
                }
                val eyeStroke = Stroke(width = 3.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val leftEye = Path().apply {
                    when (expression) {
                        SlimeExpression.Happy -> {
                            moveTo(29f * u, 61f * u)
                            quadraticTo(35.5f * u, 56f * u, 42f * u, 61f * u)
                        }
                        SlimeExpression.Sad -> {
                            moveTo(29f * u, 59f * u)
                            quadraticTo(35.5f * u, 63.5f * u, 42f * u, 61.5f * u)
                        }
                        SlimeExpression.SleepyZzz -> {
                            moveTo(29f * u, 60f * u)
                            quadraticTo(35.5f * u, 63.5f * u, 42f * u, 60f * u)
                        }
                        SlimeExpression.Smart -> {
                            moveTo(30f * u, 59.5f * u)
                            lineTo(41f * u, 59.5f * u)
                        }
                        SlimeExpression.Starry -> {
                            // Ngôi sao 4 cánh lấp lánh
                            val cx = 36f * u
                            val cy = 59.5f * u
                            moveTo(cx, cy - 6.2f * u)
                            lineTo(cx + 2f * u, cy - 2f * u)
                            lineTo(cx + 6.2f * u, cy)
                            lineTo(cx + 2f * u, cy + 2f * u)
                            lineTo(cx, cy + 6.2f * u)
                            lineTo(cx - 2f * u, cy + 2f * u)
                            lineTo(cx - 6.2f * u, cy)
                            lineTo(cx - 2f * u, cy - 2f * u)
                            close()
                        }
                    }
                }
                val rightEye = Path().apply {
                    when (expression) {
                        SlimeExpression.Happy -> {
                            moveTo(54f * u, 61f * u)
                            quadraticTo(60.5f * u, 56f * u, 67f * u, 61f * u)
                        }
                        SlimeExpression.Sad -> {
                            moveTo(54f * u, 61.5f * u)
                            quadraticTo(60.5f * u, 63.5f * u, 67f * u, 59f * u)
                        }
                        SlimeExpression.SleepyZzz -> {
                            moveTo(54f * u, 60f * u)
                            quadraticTo(60.5f * u, 63.5f * u, 67f * u, 60f * u)
                        }
                        SlimeExpression.Smart -> {
                            moveTo(55f * u, 59.5f * u)
                            lineTo(66f * u, 59.5f * u)
                        }
                        SlimeExpression.Starry -> {
                            val cx = 60f * u
                            val cy = 59.5f * u
                            moveTo(cx, cy - 6.2f * u)
                            lineTo(cx + 2f * u, cy - 2f * u)
                            lineTo(cx + 6.2f * u, cy)
                            lineTo(cx + 2f * u, cy + 2f * u)
                            lineTo(cx, cy + 6.2f * u)
                            lineTo(cx - 2f * u, cy + 2f * u)
                            lineTo(cx - 6.2f * u, cy)
                            lineTo(cx - 2f * u, cy - 2f * u)
                            close()
                        }
                    }
                }
                val sadMouth = Path().apply {
                    moveTo(43.5f * u, 69f * u)
                    quadraticTo(48f * u, 65.5f * u, 52.5f * u, 69f * u)
                }
                val smileMouth = Path().apply {
                    moveTo(44.5f * u, 66.5f * u)
                    quadraticTo(48f * u, 69.5f * u, 51.5f * u, 66.5f * u)
                }
                val zSmall = Path().apply {
                    moveTo(73f * u, 21f * u)
                    lineTo(79f * u, 21f * u)
                    lineTo(73f * u, 27f * u)
                    lineTo(79f * u, 27f * u)
                }
                val zBig = Path().apply {
                    moveTo(81f * u, 11f * u)
                    lineTo(89f * u, 11f * u)
                    lineTo(81f * u, 19f * u)
                    lineTo(89f * u, 19f * u)
                }
                val zStrokeSmall = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val zStrokeBig = Stroke(width = 2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

                // Cache toàn bộ Path phụ kiện
                val capBand = Path().apply {
                    moveTo(33f * u, 26f * u)
                    lineTo(63f * u, 26f * u)
                    lineTo(61f * u, 35f * u)
                    cubicTo(56f * u, 37.5f * u, 40f * u, 37.5f * u, 35f * u, 35f * u)
                    close()
                }
                val capRim = Path().apply {
                    moveTo(35.5f * u, 34f * u)
                    cubicTo(40.5f * u, 36.2f * u, 55.5f * u, 36.2f * u, 60.5f * u, 34f * u)
                }
                val capDiamond = Path().apply {
                    moveTo(48f * u, 10f * u)
                    lineTo(78f * u, 21f * u)
                    lineTo(48f * u, 32f * u)
                    lineTo(18f * u, 21f * u)
                    close()
                }
                val capBrush = Brush.linearGradient(
                    listOf(Color(0xFF3B4B61), Color(0xFF0F172A)),
                    start = Offset(18f * u, 10f * u),
                    end = Offset(78f * u, 32f * u),
                )
                val capTassel = Path().apply {
                    moveTo(48f * u, 21f * u)
                    lineTo(69f * u, 23.5f * u)
                    lineTo(71f * u, 35f * u)
                }
                val capTasselTip = Path().apply {
                    moveTo(69f * u, 34.5f * u)
                    lineTo(73f * u, 34.5f * u)
                    lineTo(74.5f * u, 44f * u)
                    lineTo(67.5f * u, 44f * u)
                    close()
                }
                val crownPath = Path().apply {
                    moveTo(30f * u, 32f * u)
                    lineTo(27f * u, 15f * u)
                    lineTo(39f * u, 23f * u)
                    lineTo(48f * u, 10f * u)
                    lineTo(57f * u, 23f * u)
                    lineTo(69f * u, 15f * u)
                    lineTo(66f * u, 32f * u)
                    close()
                }
                val crownBrush = Brush.verticalGradient(
                    listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFB45309)),
                    startY = 10f * u,
                    endY = 33f * u,
                )
                val headphoneArc = Path().apply {
                    moveTo(15f * u, 56f * u)
                    cubicTo(15f * u, 19f * u, 81f * u, 19f * u, 81f * u, 56f * u)
                }
                val scarfBand = Path().apply {
                    moveTo(18f * u, 68f * u)
                    quadraticTo(48f * u, 79f * u, 78f * u, 68f * u)
                    lineTo(76f * u, 75.5f * u)
                    quadraticTo(48f * u, 86f * u, 20f * u, 75.5f * u)
                    close()
                }
                val scarfTail = Path().apply {
                    moveTo(58f * u, 73f * u)
                    lineTo(68f * u, 71f * u)
                    lineTo(73f * u, 85f * u)
                    lineTo(61f * u, 85f * u)
                    close()
                }
                val flagCloth = Path().apply {
                    moveTo(74f * u, 12f * u)
                    lineTo(93f * u, 20f * u)
                    lineTo(74f * u, 28f * u)
                    close()
                }
                val flagStar = Path().apply {
                    val cx = 80.5f * u
                    val cy = 20f * u
                    moveTo(cx, cy - 3.6f * u)
                    lineTo(cx + 1.2f * u, cy - 1.2f * u)
                    lineTo(cx + 3.6f * u, cy)
                    lineTo(cx + 1.2f * u, cy + 1.2f * u)
                    lineTo(cx, cy + 3.6f * u)
                    lineTo(cx - 1.2f * u, cy + 1.2f * u)
                    lineTo(cx - 3.6f * u, cy)
                    lineTo(cx - 1.2f * u, cy - 1.2f * u)
                    close()
                }
                val bookLeft = Path().apply {
                    moveTo(56f * u, 70f * u)
                    lineTo(69f * u, 67f * u)
                    lineTo(69f * u, 82f * u)
                    lineTo(56f * u, 84f * u)
                    close()
                }
                val bookRight = Path().apply {
                    moveTo(69f * u, 67f * u)
                    lineTo(82f * u, 70f * u)
                    lineTo(82f * u, 84f * u)
                    lineTo(69f * u, 82f * u)
                    close()
                }
                val nonLaCone = Path().apply {
                    moveTo(48f * u, 8f * u)
                    lineTo(84f * u, 33f * u)
                    quadraticTo(48f * u, 42f * u, 12f * u, 33f * u)
                    close()
                }
                val nonLaBrush = Brush.linearGradient(
                    listOf(Color(0xFFFEF3C7), Color(0xFFF3C97A), Color(0xFFD49A4A)),
                    start = Offset(18f * u, 12f * u),
                    end = Offset(78f * u, 38f * u),
                )
                val nonLaRibbonLeft = Path().apply {
                    moveTo(27f * u, 37f * u)
                    quadraticTo(24f * u, 50f * u, 28f * u, 63f * u)
                }
                val nonLaRibbonRight = Path().apply {
                    moveTo(69f * u, 37f * u)
                    quadraticTo(72f * u, 50f * u, 68f * u, 63f * u)
                }
                val glassStroke = Stroke(width = 2.4f * u, cap = StrokeCap.Round)
                val arcStroke = Stroke(width = 5.2f * u, cap = StrokeCap.Round)
                val rimStroke = Stroke(width = 1.8f * u, cap = StrokeCap.Round)
                val tasselStroke = Stroke(width = 2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val starOutline = Stroke(width = 1.6f * u, join = StrokeJoin.Round)

                onDrawBehind {
                    // Bóng mềm dưới thân
                    drawOval(
                        color = Color(0x36000000),
                        topLeft = Offset(20f * u, 76.5f * u),
                        size = Size(56f * u, 11f * u),
                    )
                    // Thân Slime xanh bóng bẩy
                    drawPath(bodyPath, bodyBrush)
                    drawPath(bottomGlowPath, Color(0x3DB3E5FC))
                    drawPath(highlightPath, Color(0xC4FFFFFF))
                    drawCircle(Color(0xAAFFFFFF), radius = 2.6f * u, center = Offset(26.6f * u, 55.6f * u))

                    // Má hồng
                    drawOval(Color(0x88FF80AB), Offset(23.5f * u, 64.5f * u), Size(9.6f * u, 5f * u))
                    drawOval(Color(0x88FF80AB), Offset(62.9f * u, 64.5f * u), Size(9.6f * u, 5f * u))

                    // Biểu cảm mắt & miệng
                    val eyeColor = Color(0xFF0D2538)
                    if (expression == SlimeExpression.Starry) {
                        drawPath(leftEye, Color(0xFFFDE047))
                        drawPath(leftEye, eyeColor, style = starOutline)
                        drawPath(rightEye, Color(0xFFFDE047))
                        drawPath(rightEye, eyeColor, style = starOutline)
                        drawPath(smileMouth, eyeColor, style = Stroke(width = 2.6f * u, cap = StrokeCap.Round))
                    } else {
                        drawPath(leftEye, eyeColor, style = eyeStroke)
                        drawPath(rightEye, eyeColor, style = eyeStroke)
                        if (expression == SlimeExpression.Sad) {
                            drawPath(sadMouth, eyeColor, style = Stroke(width = 2.8f * u, cap = StrokeCap.Round))
                        } else if (expression == SlimeExpression.Smart) {
                            drawPath(smileMouth, eyeColor, style = Stroke(width = 2.4f * u, cap = StrokeCap.Round))
                        }
                    }

                    // Phụ kiện lắp ghép
                    when (accessory) {
                        SlimeAccessory.GradCap -> {
                            withTransform({ rotate(degrees = -9f, pivot = Offset(48f * u, 28f * u)) }) {
                                drawPath(capBand, Color(0xFF1E293B))
                                drawPath(capRim, Color(0xFFFBBF24), style = rimStroke)
                                drawPath(capDiamond, capBrush)
                                drawPath(capTassel, Color(0xFFFBBF24), style = tasselStroke)
                                drawPath(capTasselTip, Color(0xFFF59E0B))
                                drawCircle(Color(0xFFFBBF24), radius = 2.6f * u, center = Offset(48f * u, 21f * u))
                            }
                        }
                        SlimeAccessory.BookGlasses -> {
                            drawCircle(Color(0xFF1E293B), radius = 9.5f * u, center = Offset(35.5f * u, 59.5f * u), style = glassStroke)
                            drawCircle(Color(0xFF1E293B), radius = 9.5f * u, center = Offset(60.5f * u, 59.5f * u), style = glassStroke)
                            drawLine(Color(0xFF1E293B), Offset(45f * u, 59.5f * u), Offset(51f * u, 59.5f * u), strokeWidth = 2.4f * u)
                            drawPath(bookLeft, Color(0xFF10B981))
                            drawPath(bookRight, Color(0xFF059669))
                            drawLine(Color(0xFFFEF9C3), Offset(58.5f * u, 73f * u), Offset(67f * u, 71f * u), strokeWidth = 1.6f * u)
                            drawLine(Color(0xFFFEF9C3), Offset(58.5f * u, 77f * u), Offset(67f * u, 75f * u), strokeWidth = 1.6f * u)
                            drawLine(Color(0xFFFEF9C3), Offset(71f * u, 71f * u), Offset(79.5f * u, 73f * u), strokeWidth = 1.6f * u)
                            drawLine(Color(0xFFFEF9C3), Offset(71f * u, 75f * u), Offset(79.5f * u, 77f * u), strokeWidth = 1.6f * u)
                        }
                        SlimeAccessory.Headphones -> {
                            drawPath(headphoneArc, Color(0xFF1E293B), style = arcStroke)
                            drawRoundRect(
                                color = Color(0xFFF97316),
                                topLeft = Offset(8f * u, 49f * u),
                                size = Size(11f * u, 19f * u),
                                cornerRadius = CornerRadius(5f * u, 5f * u),
                            )
                            drawRoundRect(
                                color = Color(0xFFF97316),
                                topLeft = Offset(77f * u, 49f * u),
                                size = Size(11f * u, 19f * u),
                                cornerRadius = CornerRadius(5f * u, 5f * u),
                            )
                            drawRoundRect(
                                color = Color(0xFF1E293B),
                                topLeft = Offset(10f * u, 52f * u),
                                size = Size(7f * u, 13f * u),
                                cornerRadius = CornerRadius(3f * u, 3f * u),
                            )
                            drawRoundRect(
                                color = Color(0xFF1E293B),
                                topLeft = Offset(79f * u, 52f * u),
                                size = Size(7f * u, 13f * u),
                                cornerRadius = CornerRadius(3f * u, 3f * u),
                            )
                        }
                        SlimeAccessory.KnightCrown -> {
                            withTransform({ rotate(degrees = -5f, pivot = Offset(48f * u, 30f * u)) }) {
                                drawPath(crownPath, crownBrush)
                                drawPath(crownPath, Color(0xFF78350F), style = Stroke(width = 1.6f * u, join = StrokeJoin.Round))
                                drawCircle(Color(0xFFEF4444), radius = 2.6f * u, center = Offset(48f * u, 26f * u))
                                drawCircle(Color(0xFF38BDF8), radius = 1.9f * u, center = Offset(37f * u, 26.5f * u))
                                drawCircle(Color(0xFF38BDF8), radius = 1.9f * u, center = Offset(59f * u, 26.5f * u))
                            }
                        }
                        SlimeAccessory.RedScarf -> {
                            drawPath(scarfTail, Color(0xFFB91C1C))
                            drawPath(scarfBand, Color(0xFFEF4444))
                            drawCircle(Color(0xFFFBBF24), radius = 3.2f * u, center = Offset(61f * u, 74f * u))
                        }
                        SlimeAccessory.StarFlag -> {
                            drawLine(
                                color = Color(0xFF78350F),
                                start = Offset(74f * u, 11f * u),
                                end = Offset(74f * u, 76f * u),
                                strokeWidth = 3.0f * u,
                                cap = StrokeCap.Round,
                            )
                            drawPath(flagCloth, Color(0xFFF59E0B))
                            drawPath(flagStar, Color(0xFFFEF9C3))
                            drawCircle(Color(0xFFFDE047), radius = 2.5f * u, center = Offset(74f * u, 11f * u))
                        }
                        SlimeAccessory.NonLa -> {
                            withTransform({ rotate(degrees = -5f, pivot = Offset(48f * u, 32f * u)) }) {
                                drawPath(nonLaRibbonLeft, Color(0xFFDC2626), style = rimStroke)
                                drawPath(nonLaRibbonRight, Color(0xFFDC2626), style = rimStroke)
                                drawPath(nonLaCone, nonLaBrush)
                                drawPath(nonLaCone, Color(0xFFB47B32), style = Stroke(width = 1.6f * u, join = StrokeJoin.Round))
                                drawLine(Color(0xFFD97706), Offset(48f * u, 9f * u), Offset(26f * u, 35f * u), strokeWidth = 1.1f * u)
                                drawLine(Color(0xFFD97706), Offset(48f * u, 9f * u), Offset(40f * u, 37f * u), strokeWidth = 1.1f * u)
                                drawLine(Color(0xFFD97706), Offset(48f * u, 9f * u), Offset(56f * u, 37f * u), strokeWidth = 1.1f * u)
                                drawLine(Color(0xFFD97706), Offset(48f * u, 9f * u), Offset(70f * u, 35f * u), strokeWidth = 1.1f * u)
                            }
                        }
                        SlimeAccessory.LiXi -> {
                            withTransform({ rotate(degrees = 10f, pivot = Offset(70f * u, 65f * u)) }) {
                                drawRoundRect(
                                    color = Color(0xFFDC2626),
                                    topLeft = Offset(58f * u, 49f * u),
                                    size = Size(24f * u, 32f * u),
                                    cornerRadius = CornerRadius(4f * u, 4f * u),
                                )
                                drawRoundRect(
                                    color = Color(0xFFFACC15),
                                    topLeft = Offset(58f * u, 49f * u),
                                    size = Size(24f * u, 32f * u),
                                    cornerRadius = CornerRadius(4f * u, 4f * u),
                                    style = Stroke(width = 1.7f * u),
                                )
                                // Nắp bao lì xì cong viền vàng
                                drawArc(
                                    color = Color(0xFFFACC15),
                                    startAngle = 0f,
                                    sweepAngle = 180f,
                                    useCenter = false,
                                    topLeft = Offset(58f * u, 45f * u),
                                    size = Size(24f * u, 16f * u),
                                    style = Stroke(width = 1.6f * u),
                                )
                                // Đồng xu vàng ở giữa bao
                                drawCircle(Color(0xFFFACC15), radius = 5.4f * u, center = Offset(70f * u, 64f * u))
                                drawCircle(Color(0xFFB45309), radius = 2.6f * u, center = Offset(70f * u, 64f * u), style = Stroke(width = 1.3f * u))
                            }
                        }
                        SlimeAccessory.PeachBlossom -> {
                            // Cành + lá non + bông hoa đào 5 cánh hồng (Tết miền Bắc)
                            drawLine(Color(0xFF78350F), Offset(50f * u, 34f * u), Offset(78f * u, 21f * u), strokeWidth = 2.6f * u, cap = StrokeCap.Round)
                            drawOval(Color(0xFF22C55E), Offset(54f * u, 21f * u), Size(9f * u, 5f * u))
                            val cx = 67f * u
                            val cy = 28f * u
                            BLOSSOM_PETAL_OFFSETS.forEach { p ->
                                drawCircle(Color(0xFFF472B6), radius = 5.2f * u, center = Offset(cx + p.x * u, cy + p.y * u))
                            }
                            drawCircle(Color(0xFFFDE047), radius = 3.2f * u, center = Offset(cx, cy))
                            // Nụ nhỏ bên cạnh
                            drawCircle(Color(0xFFF9A8D4), radius = 4f * u, center = Offset(79f * u, 21f * u))
                        }
                        SlimeAccessory.ApricotBlossom -> {
                            // Cành + lá non + bông hoa mai vàng 5 cánh (Tết miền Nam)
                            drawLine(Color(0xFF78350F), Offset(50f * u, 34f * u), Offset(78f * u, 21f * u), strokeWidth = 2.6f * u, cap = StrokeCap.Round)
                            drawOval(Color(0xFF16A34A), Offset(54f * u, 21f * u), Size(9f * u, 5f * u))
                            val cx = 67f * u
                            val cy = 28f * u
                            BLOSSOM_PETAL_OFFSETS.forEach { p ->
                                drawCircle(Color(0xFFFACC15), radius = 5.2f * u, center = Offset(cx + p.x * u, cy + p.y * u))
                            }
                            drawCircle(Color(0xFFEA580C), radius = 3.2f * u, center = Offset(cx, cy))
                            // Nụ nhỏ bên cạnh
                            drawCircle(Color(0xFFFEF08A), radius = 4f * u, center = Offset(79f * u, 21f * u))
                        }
                    }

                    // Chữ zZ nhỏ cho Slime đang ngủ trên chặng khoá
                    if (expression == SlimeExpression.SleepyZzz) {
                        drawPath(zSmall, sleepTextColor, style = zStrokeSmall)
                        drawPath(zBig, sleepTextColor, style = zStrokeBig)
                    }
                }
            },
    )
}

private val LESSON_ICONS: List<ImageVector> = listOf(
    Icons.Filled.Star,
    Icons.AutoMirrored.Rounded.MenuBook,
    Icons.Rounded.Translate,
    Icons.Rounded.Edit,
    Icons.Rounded.Quiz,
    Icons.Rounded.AutoStories,
    Icons.Rounded.Bolt,
    Icons.Rounded.Psychology,
    Icons.Rounded.LocalFireDepartment,
)

private fun lessonNodeIcon(index: Int, isBoss: Boolean): ImageVector =
    if (isBoss) Icons.Rounded.EmojiEvents else LESSON_ICONS[index % LESSON_ICONS.size]

@Composable
private fun nodeBackground(status: LessonNodeStatus, accentColor: Color = Green500): Color = when (status) {
    LessonNodeStatus.COMPLETE -> accentColor
    LessonNodeStatus.ACTIVE -> accentColor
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

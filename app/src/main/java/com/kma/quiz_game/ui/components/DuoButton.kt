package com.kma.quiz_game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Green600
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Indigo600
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.Rose600
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.Sky500
import com.kma.quiz_game.ui.theme.Sky600

enum class DuoButtonVariant { Primary, Secondary, Danger, Super, Locked, Outline, DangerOutline }
enum class DuoButtonSize { Default, Small, Large, Pill }

private data class DuoButtonColors(val background: Color, val shadow: Color, val content: Color, val border: Color? = null)

/**
 * Bốn biến thể nền đặc giữ màu thương hiệu của chúng ở cả hai theme: một nút "TIẾP TỤC" màu xanh
 * là dấu ấn của app, và một phông nền tối không làm nó thành một cái nút khác.
 *
 * Ba biến thể vốn được vẽ *trên nền trắng* thì đọc màu từ theme. `Color.White` làm mặt một cái nút
 * là chỗ duy nhất mà bảng màu cố định đơn giản là sai -- ở chế độ tối, một nút Outline là một
 * phiến trắng với chữ xám trên đó.
 */
@Composable
private fun colorsFor(variant: DuoButtonVariant): DuoButtonColors {
    val scheme = MaterialTheme.colorScheme
    return when (variant) {
        DuoButtonVariant.Primary -> DuoButtonColors(Green500, Green600, Color.White)
        DuoButtonVariant.Secondary -> DuoButtonColors(Sky500, Sky600, Color.White)
        DuoButtonVariant.Danger -> DuoButtonColors(Rose500, Rose600, Color.White)
        DuoButtonVariant.Super -> DuoButtonColors(Indigo500, Indigo600, Color.White)
        DuoButtonVariant.Locked -> DuoButtonColors(
            background = scheme.surfaceContainerHighest,
            shadow = scheme.outline,
            content = scheme.onSurfaceVariant,
        )
        DuoButtonVariant.Outline -> DuoButtonColors(
            background = scheme.surface,
            shadow = scheme.outline.copy(alpha = 0.65f),
            content = scheme.onSurface,
            border = scheme.outline.copy(alpha = 0.75f),
        )
        DuoButtonVariant.DangerOutline ->
            DuoButtonColors(scheme.surface, Rose500, Rose500, border = Rose500)
    }
}

private fun heightFor(size: DuoButtonSize): Dp = when (size) {
    DuoButtonSize.Small -> 40.dp
    DuoButtonSize.Large -> 56.dp
    DuoButtonSize.Pill -> 48.dp
    DuoButtonSize.Default -> 48.dp
}

/**
 * Dựng lại cái nút "3D nhấn xuống" đặc trưng của duolingo-clone (border-2 border-b-4, thứ sập
 * xuống thành border-b-0 khi nhấn): một lớp bóng tối màu nằm dưới một lớp mặt sáng hơn; nhấn vào
 * thì lớp mặt dịch xuống chồng lên lớp bóng.
 */
@Composable
fun DuoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: DuoButtonVariant = DuoButtonVariant.Primary,
    size: DuoButtonSize = DuoButtonSize.Default,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    fullWidth: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactive = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val colors = colorsFor(variant)
    val shape: RoundedCornerShape = if (size == DuoButtonSize.Pill) ShapeFull else ShapeXl
    val minHeight = heightFor(size)
    val shadowDepth = 4.dp
    val shadowDepthPx = with(LocalDensity.current) { shadowDepth.toPx() }
    // Giữ nhịp nhấn tối thiểu 80ms để kể cả chạm lướt 20ms hay khi nút chuyển isLoading (vd nút Huỷ)
    // vẫn thấy rõ độ lún 3D; onClick() vẫn bắn ngay lập tức (0ms trễ).
    val pressProgress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var pressedAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressedAtMs = android.os.SystemClock.uptimeMillis()
                    isHolding = true
                    pressProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = MotionDuration.PRESS_MS,
                            easing = MotionDuration.EmphasizedDecelerate,
                        ),
                    )
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    val elapsed = android.os.SystemClock.uptimeMillis() - pressedAtMs
                    val holdLeft = (MIN_PRESS_MS - elapsed).coerceAtLeast(0L)
                    if (holdLeft > 0L) delay(holdLeft)
                    isHolding = false
                    pressProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = MotionDuration.RELEASE_MS,
                            easing = MotionDuration.EmphasizedDecelerate,
                        ),
                    )
                }
            }
        }
    }

    val widthModifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier
    val borderModifier = if (colors.border != null && enabled) {
        Modifier.border(BorderStroke(1.5.dp, colors.border), shape)
    } else {
        Modifier
    }

    // Dùng IntrinsicSize.Min + heightIn(min = ...) thay vì height cứng để không cắt chữ ở
    // Font Scale 1.3x.
    Box(
        modifier = modifier
            .then(widthModifier)
            .height(IntrinsicSize.Min)
            .graphicsLayer {
                val s = 1f - 0.045f * pressProgress.value
                scaleX = s
                scaleY = s
            }
            .padding(bottom = shadowDepth),
    ) {
        // Lớp "bóng" ở dưới, lộ ra dải cao shadowDepth ở cạnh đáy.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(shape)
                .background(if (enabled) colors.shadow else MaterialTheme.colorScheme.surfaceContainerHigh),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .graphicsLayer { translationY = shadowDepthPx * pressProgress.value }
                .clip(shape)
                .background(if (enabled) colors.background else MaterialTheme.colorScheme.surfaceContainerHighest)
                .then(borderModifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = interactive,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                )
                .then(
                    if (isHolding && enabled) {
                        Modifier.background(
                            if (colors.border != null) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                Color.White.copy(alpha = 0.22f)
                            },
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val contentColor = if (enabled) {
                colors.content
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            }
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.5.dp,
                            color = contentColor,
                        )
                        Spacer(Modifier.width(8.dp))
                    } else if (leadingIcon != null) {
                        leadingIcon()
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private const val MIN_PRESS_MS = 80L

@Preview(showBackground = true)
@Composable
private fun DuoButtonPreview() {
    Quiz_gameTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            DuoButton(text = "Continue", onClick = {})
        }
    }
}

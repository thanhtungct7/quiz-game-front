package com.kma.quiz_game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

/**
 * Các mốc thời gian chuyển động dùng chung để toàn app giữ nhịp nhanh, gọn (không làm chậm thao
 * tác học/trả lời câu hỏi).
 */
object MotionDuration {
    const val NAV_TRANSITION_MS = 180
    const val QUESTION_TRANSITION_MS = 180
    const val FEEDBACK_COLOR_MS = 150
    const val SHAKE_MS = 240
    const val BOUNCE_MS = 240
    const val PRESS_MS = 60
    const val RELEASE_MS = 120
    val EmphasizedDecelerate = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/**
 * Thu nhỏ nhẹ khi nhấn mà không dùng `Modifier.composed {}` (tránh chặn Compose skip recomposition)
 * và đọc state ngay bên trong `graphicsLayer { ... }` để chạy thẳng trên GPU/RenderNode ở 60/90/120Hz.
 * Press-in 60ms / release 120ms giúp máy 60Hz vẫn thấy rõ độ lún mượt.
 */
@Composable
fun Modifier.pressScale(
    pressed: Boolean,
    targetScale: Float = 0.96f,
): Modifier {
    val scale = animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) MotionDuration.PRESS_MS else MotionDuration.RELEASE_MS,
            easing = MotionDuration.EmphasizedDecelerate,
        ),
        label = "pressScale",
    )
    return graphicsLayer {
        val s = scale.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Clickable dùng chung có đủ phản hồi: thu nhẹ theo lò xo + ripple M3 + rung haptic nhẹ.
 */
@Composable
fun Modifier.tactileClickable(
    enabled: Boolean = true,
    targetScale: Float = 0.95f,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    return this
        .pressScale(pressed && enabled, targetScale = targetScale)
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}

/**
 * Rung ngang ngắn khi xảy ra lỗi/chọn sai. Đọc `offsetX.value` bên trong `graphicsLayer { ... }`
 * để không gây recomposition khi đang rung, và chỉ kích hoạt khi [trigger] đổi từ `false -> true`.
 */
@Composable
fun Modifier.shakeOnTrigger(
    trigger: Boolean,
    resetKey: Any? = Unit,
    distanceDp: Float = 7f,
): Modifier {
    val offsetX = remember { Animatable(0f) }
    val distancePx = with(LocalDensity.current) { distanceDp.dp.toPx() }
    var previousTrigger by remember(resetKey) { mutableStateOf(trigger) }

    LaunchedEffect(trigger, resetKey) {
        if (trigger && !previousTrigger) {
            offsetX.snapTo(0f)
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = MotionDuration.SHAKE_MS
                    -distancePx at 40
                    distancePx at 85
                    -distancePx * 0.7f at 130
                    distancePx * 0.7f at 170
                    -distancePx * 0.3f at 205
                    0f at MotionDuration.SHAKE_MS
                },
            )
        }
        previousTrigger = trigger
    }

    return graphicsLayer { translationX = offsetX.value }
}

/**
 * Bật nảy nhẹ khi chọn đúng / mở khoá. Đọc `scale.value` bên trong `graphicsLayer { ... }`
 * để chạy trực tiếp ở pha vẽ trên GPU, không recompose nội dung bên trong card.
 */
@Composable
fun Modifier.bounceOnTrigger(
    trigger: Boolean,
    resetKey: Any? = Unit,
    peakScale: Float = 1.04f,
): Modifier {
    val scale = remember { Animatable(1f) }
    var previousTrigger by remember(resetKey) { mutableStateOf(trigger) }

    LaunchedEffect(trigger, resetKey) {
        if (trigger && !previousTrigger) {
            scale.snapTo(1f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = MotionDuration.BOUNCE_MS
                    peakScale at 90
                    0.985f at 165
                    1f at MotionDuration.BOUNCE_MS
                },
            )
        }
        previousTrigger = trigger
    }

    return graphicsLayer {
        val s = scale.value
        scaleX = s
        scaleY = s
    }
}

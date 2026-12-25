package com.kma.quiz_game.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * [REMOVED] là một option mà một skill đã gạt khỏi bàn, và chỉ với riêng người chơi này.
 *
 * Nó là một trạng thái chứ không phải một phép lọc: bỏ cái card ra khỏi danh sách sẽ làm lưới chảy
 * lại giữa vòng đấu, ngay dưới một ngón tay đang trên đường bấm vào một đáp án.
 */
enum class ChallengeOptionState { NONE, SELECTED, CORRECT, WRONG, REMOVED }

private data class OptionColors(
    val border: Color,
    val shadow: Color,
    val background: Color,
    val content: Color,
)

@Composable
private fun colorsFor(state: ChallengeOptionState): OptionColors {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.extendedColors
    return when (state) {
        ChallengeOptionState.NONE -> OptionColors(
            border = scheme.outline,
            shadow = scheme.outline,
            background = scheme.surface,
            content = scheme.onSurface,
        )
        ChallengeOptionState.SELECTED -> OptionColors(
            border = ext.info,
            shadow = ext.infoShadow,
            background = ext.infoContainer,
            content = ext.onInfoContainer,
        )
        ChallengeOptionState.CORRECT -> OptionColors(
            border = ext.success,
            shadow = ext.successShadow,
            background = ext.successContainer,
            content = ext.onSuccessContainer,
        )
        ChallengeOptionState.WRONG -> OptionColors(
            border = ext.error,
            shadow = ext.errorShadow,
            background = ext.errorContainer,
            content = ext.onErrorContainer,
        )
        ChallengeOptionState.REMOVED -> OptionColors(
            border = ext.lockedBorder,
            shadow = ext.lockedBorder,
            background = ext.locked,
            content = ext.lockedContent,
        )
    }
}

/**
 * Một option trả lời đơn lẻ, dùng cho cả challenge SELECT (lưới) lẫn ASSIST (một cột).
 *
 * Một option có [imagePath] thì được trả lời bằng hình của nó, và từ của nó vẫn ẩn cho tới khi câu
 * trả lời được chấm. [onPlayAudio] thêm một cái loa vào option nào mang theo bản ghi âm.
 */
@Composable
fun ChallengeOptionCard(
    text: String,
    state: ChallengeOptionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imagePath: String? = null,
    onPlayAudio: (() -> Unit)? = null,
    animationKey: Any? = text,
) {
    val targetColors = colorsFor(state)
    val borderColor by animateColorAsState(
        targetValue = targetColors.border,
        animationSpec = tween(MotionDuration.FEEDBACK_COLOR_MS),
        label = "optBorder",
    )
    val backgroundColor by animateColorAsState(
        targetValue = targetColors.background,
        animationSpec = tween(MotionDuration.FEEDBACK_COLOR_MS),
        label = "optBg",
    )
    val shadowColor = targetColors.shadow
    val contentColor = targetColors.content
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val graded = state == ChallengeOptionState.CORRECT || state == ChallengeOptionState.WRONG
    val shadowDepth = 3.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressed && enabled, targetScale = 0.975f)
            .bounceOnTrigger(trigger = state == ChallengeOptionState.CORRECT, resetKey = animationKey)
            .shakeOnTrigger(trigger = state == ChallengeOptionState.WRONG, resetKey = animationKey)
            .padding(bottom = shadowDepth),
    ) {
        // Viền bóng 3D mảnh ở cạnh đáy
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(ShapeXl)
                .background(shadowColor),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = if (pressed && enabled) 2.dp else 0.dp)
                .clip(ShapeXl)
                .background(backgroundColor)
                .border(width = 2.dp, color = borderColor, shape = ShapeXl)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                )
                .alpha(if (state == ChallengeOptionState.REMOVED) 0.55f else 1f)
                .padding(if (imagePath != null) 8.dp else 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val statusIcon: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = graded,
                    enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                    exit = scaleOut(tween(120)) + fadeOut(tween(120)),
                ) {
                    val icon = if (state == ChallengeOptionState.CORRECT) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.Cancel
                    }
                    val iconTint = if (state == ChallengeOptionState.CORRECT) {
                        MaterialTheme.extendedColors.success
                    } else {
                        MaterialTheme.extendedColors.error
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = if (state == ChallengeOptionState.CORRECT) "Đúng" else "Sai",
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            val label: @Composable () -> Unit = {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    textDecoration = if (state == ChallengeOptionState.REMOVED) TextDecoration.LineThrough else null,
                )
            }
            when {
                imagePath != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    OptionImage(
                        path = imagePath,
                        contentDescription = if (graded) text else null,
                        modifier = Modifier.clip(ShapeXl),
                        fallback = label,
                    )
                    if (graded) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            label()
                            statusIcon()
                        }
                    }
                }
                onPlayAudio != null -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.weight(1f)) { label() }
                    SpeakerButton(onClick = onPlayAudio, tint = contentColor)
                    statusIcon()
                }
                else -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        label()
                    }
                    statusIcon()
                }
            }
        }
    }
}

/** Bong bóng thoại dùng phía trên các challenge kiểu ASSIST. */
@Composable
fun QuestionBubble(question: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
    ) {
        Text(text = question, style = MaterialTheme.typography.titleLarge)
    }
}

@Preview(showBackground = true)
@Composable
private fun ChallengeOptionCardPreview() {
    Quiz_gameTheme {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            ChallengeOptionCard(text = "el hombre", state = ChallengeOptionState.NONE, onClick = {})
            ChallengeOptionCard(text = "la mujer", state = ChallengeOptionState.SELECTED, onClick = {})
            ChallengeOptionCard(text = "el niño", state = ChallengeOptionState.CORRECT, onClick = {})
            ChallengeOptionCard(text = "la niña", state = ChallengeOptionState.WRONG, onClick = {})
        }
    }
}

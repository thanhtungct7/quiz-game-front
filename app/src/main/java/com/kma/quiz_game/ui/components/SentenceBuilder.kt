package com.kma.quiz_game.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.extendedColors

/** Một từ của challenge ORDER: một id ổn định (thứ được nộp lên) và chính cái từ đó. */
data class WordTile(val id: String, val text: String)

/**
 * Mặt trả lời của dạng xếp từ ("ghép câu"), đồng bộ Light / Dark Mode qua `colorScheme` &
 * `extendedColors`, kèm phản hồi nhấn lún 3D, nảy khi đúng và rung ngang khi sai.
 */
@Composable
fun SentenceBuilder(
    tiles: List<WordTile>,
    placedIds: List<String>,
    status: SentenceStatus,
    onPlace: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tilesById = remember(tiles) { tiles.associateBy(WordTile::id) }
    val enabled = status == SentenceStatus.OPEN
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.extendedColors

    val targetBorder = when (status) {
        SentenceStatus.OPEN -> scheme.outline
        SentenceStatus.CORRECT -> ext.success
        SentenceStatus.WRONG -> ext.error
    }
    val targetContent = when (status) {
        SentenceStatus.OPEN -> scheme.onSurface
        SentenceStatus.CORRECT -> ext.onSuccessContainer
        SentenceStatus.WRONG -> ext.onErrorContainer
    }
    val targetBg = when (status) {
        SentenceStatus.OPEN -> scheme.surfaceContainer
        SentenceStatus.CORRECT -> ext.successContainer
        SentenceStatus.WRONG -> ext.errorContainer
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(MotionDuration.FEEDBACK_COLOR_MS),
        label = "sentenceBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(MotionDuration.FEEDBACK_COLOR_MS),
        label = "sentenceBg",
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 96.dp)
                .bounceOnTrigger(trigger = status == SentenceStatus.CORRECT, resetKey = tiles, peakScale = 1.025f)
                .shakeOnTrigger(trigger = status == SentenceStatus.WRONG, resetKey = tiles)
                .clip(ShapeXl)
                .background(bgColor)
                .border(width = 2.dp, color = borderColor, shape = ShapeXl)
                .padding(12.dp),
        ) {
            if (placedIds.isEmpty()) {
                Text(
                    text = "Chạm vào các từ bên dưới để ghép thành câu",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    placedIds.forEach { id ->
                        val tile = tilesById[id] ?: return@forEach
                        WordChip(
                            text = tile.text,
                            contentColor = targetContent,
                            borderColor = borderColor,
                            enabled = enabled,
                            onClick = { onRemove(id) },
                        )
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tiles.forEach { tile ->
                val used = tile.id in placedIds
                // Giữ nguyên ô trống vô hình cho từ đã dùng để kho từ không bị nhảy vị trí.
                Box {
                    WordChip(
                        text = tile.text,
                        contentColor = scheme.onSurface,
                        borderColor = scheme.outline,
                        enabled = enabled && !used,
                        onClick = { onPlace(tile.id) },
                        modifier = if (used) Modifier.alpha(0f) else Modifier,
                    )
                    if (used) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(bottom = 2.dp)
                                .clip(ShapeXl)
                                .background(scheme.surfaceContainerHighest),
                        )
                    }
                }
            }
        }
    }
}

/** Câu đã dựng nên đọc ra thế nào: vẫn đang được trả lời, hay đã được chấm. */
enum class SentenceStatus { OPEN, CORRECT, WRONG }

@Composable
private fun WordChip(
    text: String,
    contentColor: Color,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val shadowDepth = 2.dp

    Box(
        modifier = modifier
            .pressScale(pressed && enabled, targetScale = 0.95f)
            .padding(bottom = shadowDepth),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(ShapeXl)
                .background(borderColor.copy(alpha = 0.7f)),
        )
        Box(
            modifier = Modifier
                .offset(y = if (pressed && enabled) 1.5.dp else 0.dp)
                .clip(ShapeXl)
                .background(scheme.surface)
                .border(width = 1.5.dp, color = borderColor, shape = ShapeXl)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(text = text, style = MaterialTheme.typography.titleMedium, color = contentColor)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SentenceBuilderPreview() {
    val tiles = listOf(
        WordTile("1", "ngủ"),
        WordTile("2", "Tôi"),
        WordTile("3", "đi"),
        WordTile("4", "phải"),
    )
    Quiz_gameTheme {
        SentenceBuilder(
            tiles = tiles,
            placedIds = listOf("2", "4"),
            status = SentenceStatus.OPEN,
            onPlace = {},
            onRemove = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

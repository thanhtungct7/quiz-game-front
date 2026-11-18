package com.kma.quiz_game.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
            shadow = scheme.outline,
            content = scheme.onSurface,
            border = scheme.outline,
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
    fullWidth: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = colorsFor(variant)
    val shape: RoundedCornerShape = if (size == DuoButtonSize.Pill) ShapeFull else ShapeXl
    val height = heightFor(size)
    val shadowDepth = 4.dp

    val widthModifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier

    Box(modifier = modifier.then(widthModifier).height(height + shadowDepth)) {
        // Lớp "bóng" ở dưới, phủ kín cả container; lớp mặt trên che hết trừ một dải cao
        // shadowDepth của nó, tạo ra ảo giác về một đường viền dưới dày.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clip(shape)
                .background(if (enabled) colors.shadow else MaterialTheme.colorScheme.surfaceContainerHigh)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = if (pressed && enabled) shadowDepth else 0.dp)
                .clip(shape)
                .background(if (enabled) colors.background else MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val disabledContent = MaterialTheme.colorScheme.outline
            CompositionLocalProvider(LocalContentColor provides if (enabled) colors.content else disabledContent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    leadingIcon?.invoke()
                    Text(
                        text = text.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (enabled) colors.content else disabledContent,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DuoButtonPreview() {
    Quiz_gameTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            DuoButton(text = "Continue", onClick = {})
        }
    }
}

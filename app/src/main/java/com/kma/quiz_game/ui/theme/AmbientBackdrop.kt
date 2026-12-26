package com.kma.quiz_game.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Giữ nền tổng phẳng sạch đồng nhất theo Light `#EEF3F8` / Dark `#0E1720` (bỏ vầng gradient mờ
 * để giao diện sắc nét, không bị loang màu hay tốn GPU).
 */
@Composable
fun Modifier.ambientWash(accent: Color): Modifier = background(MaterialTheme.colorScheme.background)

/**
 * Bảng màu gradient cho `UnitBanner` xoay vòng theo chặng. Tất cả đều giữ độ đậm đủ cao để chữ
 * trắng rõ nét cả trên máy chiếu lẫn điện thoại OLED.
 */
@Immutable
data class UnitBannerPalette(
    val top: Color,
    val bottom: Color,
    val shadow: Color,
)

val UnitBannerPalettes = listOf(
    UnitBannerPalette(top = Color(0xFF3FA800), bottom = Color(0xFF2E8500), shadow = Color(0xFF226600)),
    UnitBannerPalette(top = Color(0xFF0284C7), bottom = Color(0xFF0369A1), shadow = Color(0xFF075985)),
    UnitBannerPalette(top = Color(0xFF6366F1), bottom = Color(0xFF4F46E5), shadow = Color(0xFF3730A3)),
    UnitBannerPalette(top = Color(0xFFD97706), bottom = Color(0xFFB45309), shadow = Color(0xFF92400E)),
)

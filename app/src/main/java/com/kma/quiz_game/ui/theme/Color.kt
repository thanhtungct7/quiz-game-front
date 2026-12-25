package com.kma.quiz_game.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Màu xanh thương hiệu chính (các nút, banner unit, điểm nhấn của linh vật)
val Green500 = Color(0xFF58CC02)
val Green600 = Color(0xFF58A700)
val Green700 = Color(0xFF4B9500)
val Green100 = Color(0xFFD7FFB8)
val Green900 = Color(0xFF1F3D00)

// Màu xanh dương phụ (bong bóng assist, liên kết, năng lượng)
val Sky100 = Color(0xFFDDF4FF)
val Sky900 = Color(0xFF0B3A52)
val Sky500 = Color(0xFF1CB0F6)
val Sky600 = Color(0xFF1899D6)

// Nguy hiểm / câu trả lời sai
val Rose100 = Color(0xFFFFDFE0)
val Rose900 = Color(0xFF4A181A)
val Rose500 = Color(0xFFFF4B4B)
val Rose600 = Color(0xFFEA2B2B)

// Điểm nhấn mời nâng cấp "Super"/Pro
val Indigo100 = Color(0xFFF3E4FF)
val Indigo900 = Color(0xFF341852)
val Indigo500 = Color(0xFFCE82FF)
val Indigo600 = Color(0xFFA568F5)

// Điểm nhấn cho điểm số / cảnh báo
val Orange100 = Color(0xFFFFF0D5)
val Orange900 = Color(0xFF4A2E00)
val Orange400 = Color(0xFFFF9600)
val Orange500 = Color(0xFFFF9600)
val Orange600 = Color(0xFFE07B00)

// Màu nền Dark Mode xanh đêm dịu (đồng bộ màn Battle và giúp bộ màu Duolingo nổi bật)
val NightBg = Color(0xFF131F24)
val NightSurface = Color(0xFF1B2B34)
val NightSurfaceHigh = Color(0xFF21333D)
val NightSurfaceHighest = Color(0xFF273B47)
val NightBorder = Color(0xFF2B3E4A)

// Màu chữ & các mặt trung tính (Light Mode giữ nguyên; Dark Mode phối hợp NightBg)
val Neutral050 = Color(0xFFF7F7F7)
val Neutral100 = Color(0xFFE5E5E5)
val Neutral200 = Color(0xFFCCCCCC)
val Neutral300 = Color(0xFFAFAFAF)
val Neutral400 = Color(0xFF94A8B3)
val Neutral500 = Color(0xFF6B7C87)
val Neutral600 = Color(0xFF4B4B4B)
val Neutral700 = Color(0xFF3C3C3C)
val Neutral800 = Color(0xFF2B2B2B)

val SurfaceLight = Color(0xFFFFFFFF)
val BackgroundLight = Color(0xFFFFFFFF)

/**
 * Bảng màu ngữ nghĩa mở rộng theo Light / Dark mode để các màn hình không phải hardcode màu
 * trạng thái (tránh chói ở Dark Mode và dễ đồng bộ toàn app).
 */
@Immutable
data class ExtendedColors(
    val success: Color,
    val successShadow: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val error: Color,
    val errorShadow: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val warning: Color,
    val warningShadow: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoShadow: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val premium: Color,
    val premiumShadow: Color,
    val premiumContainer: Color,
    val onPremiumContainer: Color,
    val locked: Color,
    val lockedContent: Color,
    val lockedBorder: Color,
    val link: Color,
)

val LightExtendedColors = ExtendedColors(
    success = Green500,
    successShadow = Green600,
    successContainer = Green100,
    onSuccessContainer = Green900,
    error = Rose500,
    errorShadow = Rose600,
    errorContainer = Rose100,
    onErrorContainer = Rose900,
    warning = Orange500,
    warningShadow = Orange600,
    warningContainer = Orange100,
    onWarningContainer = Orange900,
    info = Sky500,
    infoShadow = Sky600,
    infoContainer = Sky100,
    onInfoContainer = Sky900,
    premium = Indigo500,
    premiumShadow = Indigo600,
    premiumContainer = Indigo100,
    onPremiumContainer = Indigo900,
    locked = Neutral100,
    lockedContent = Neutral400,
    lockedBorder = Neutral200,
    link = Green700,
)

val DarkExtendedColors = ExtendedColors(
    success = Green500,
    successShadow = Green700,
    successContainer = Color(0xFF1A3224),
    onSuccessContainer = Green100,
    error = Rose500,
    errorShadow = Rose600,
    errorContainer = Color(0xFF3A1E24),
    onErrorContainer = Rose100,
    warning = Orange400,
    warningShadow = Orange600,
    warningContainer = Color(0xFF3A2A14),
    onWarningContainer = Orange100,
    info = Sky500,
    infoShadow = Sky600,
    infoContainer = Color(0xFF142F3E),
    onInfoContainer = Sky100,
    premium = Indigo500,
    premiumShadow = Indigo600,
    premiumContainer = Color(0xFF282040),
    onPremiumContainer = Indigo100,
    locked = NightSurfaceHigh,
    lockedContent = Neutral400,
    lockedBorder = NightBorder,
    link = Green500,
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

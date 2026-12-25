package com.kma.quiz_game.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.data.remote.dto.EnergyDto
import com.kma.quiz_game.ui.components.profile.CefrBadge
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * Dải header phía trên lộ trình học: người chơi là ai, gói trong bốn con số.
 * Dùng FlowRow để khi bật Font Scale 1.3x các chip tự xuống dòng gọn thay vì bị cắt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProgressBar(
    energy: EnergyDto?,
    modifier: Modifier = Modifier,
    level: Int? = null,
    cefr: String = "",
    dayStreak: Int = 0,
) {
    val ext = MaterialTheme.extendedColors
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (cefr.isNotBlank()) {
            CefrBadge(cefr = cefr, compact = true)
        }
        if (level != null) {
            LabelledStat(
                symbol = "Lv",
                value = "$level",
                tint = ext.success,
                container = ext.successContainer,
            )
        }
        // Luôn hiển thị 🔥 0 (tông xám trung tính khi chưa có chuỗi) để khớp với hộp thoại
        // giới thiệu và tạo động lực duy trì thói quen học mỗi ngày.
        val streakActive = dayStreak > 0
        LabelledStat(
            symbol = "🔥",
            value = "$dayStreak",
            tint = if (streakActive) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            container = if (streakActive) ext.warningContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        energy?.let { EnergyChip(it) }
    }
}

@Composable
private fun LabelledStat(symbol: String, value: String, tint: Color, container: Color) {
    Row(
        modifier = Modifier
            .clip(ShapeFull)
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = symbol, style = MaterialTheme.typography.labelMedium, color = tint)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = tint,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

/** Hiện tại trên cực đại: xếp hàng một match duo thì tiêu một điểm, xong một lesson thì đầy lại. */
@Composable
private fun EnergyChip(energy: EnergyDto) {
    val ext = MaterialTheme.extendedColors
    LabelledStat(
        symbol = "⚡",
        value = "${energy.current}/${energy.maximum}",
        tint = ext.info,
        container = ext.infoContainer,
    )
}

@Preview(showBackground = true)
@Composable
private fun UserProgressBarPreview() {
    Quiz_gameTheme {
        UserProgressBar(energy = EnergyDto(current = 3, maximum = 5), level = 34, cefr = "B1", dayStreak = 12)
    }
}

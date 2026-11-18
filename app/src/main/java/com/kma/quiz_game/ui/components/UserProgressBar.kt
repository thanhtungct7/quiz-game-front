package com.kma.quiz_game.ui.components

import com.kma.quiz_game.data.remote.dto.EnergyDto
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.components.profile.CefrBadge
import com.kma.quiz_game.ui.theme.Green600
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Sky500

/**
 * Dải header phía trên lộ trình học: người chơi là ai, gói trong bốn con số.
 *
 * Mọi giá trị ở đây đều đến từ server. Trước đây nó vẽ một lá cờ Tây Ban Nha và một tổng điểm
 * đếm cục bộ, nghĩa là cái dải duy nhất lúc nào cũng có trên màn hình lại là thứ duy nhất trong
 * app không nói thật về tài khoản.
 *
 * [level] và [cefr] đến từ profile tổng hợp, [energy] đến từ game profile. [level] hay [energy]
 * null nghĩa là profile đó chưa tải xong, và các chip của nó đơn giản là bị bỏ ra chứ không hiện
 * một chỗ giữ tạm sẽ thấy rõ là đổi ngay sau đó một lát.
 */
@Composable
fun UserProgressBar(
    energy: EnergyDto?,
    modifier: Modifier = Modifier,
    level: Int? = null,
    cefr: String = "",
    dayStreak: Int = 0,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cefr.isNotBlank()) {
            CefrBadge(cefr = cefr, compact = true)
        }
        if (level != null) {
            // Xanh lá chứ không phải xanh dương: xanh dương là năng lượng, ở đây và ở phòng chờ duo.
            LabelledStat(symbol = "Lv", value = "$level", tint = Green600)
        }
        // Một chuỗi ngày bằng không thì chẳng đáng một cái chip: đó là trạng thái của mọi tài
        // khoản chưa học hôm nay, và vẽ nó ra chỉ làm cái dải rậm hơn mà không nói lên điều gì.
        if (dayStreak > 0) {
            LabelledStat(symbol = "🔥", value = "$dayStreak", tint = Orange400)
        }
        Spacer(Modifier.width(0.dp))
        energy?.let { EnergyChip(it) }
    }
}

@Composable
private fun LabelledStat(symbol: String, value: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = symbol, style = MaterialTheme.typography.labelMedium, color = tint)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = tint,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Hiện tại trên cực đại: xếp hàng một match duo thì tiêu một điểm, xong một lesson thì đầy lại. */
@Composable
private fun EnergyChip(energy: EnergyDto) {
    LabelledStat(symbol = "⚡", value = "${energy.current}/${energy.maximum}", tint = Sky500)
}

@Preview(showBackground = true)
@Composable
private fun UserProgressBarPreview() {
    Quiz_gameTheme {
        UserProgressBar(energy = EnergyDto(current = 3, maximum = 5), level = 34, cefr = "B1", dayStreak = 12)
    }
}

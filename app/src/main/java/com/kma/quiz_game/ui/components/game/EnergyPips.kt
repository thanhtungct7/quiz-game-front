package com.kma.quiz_game.ui.components.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.data.remote.dto.EnergyDto
import com.kma.quiz_game.ui.theme.Neutral100
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Sky500

/**
 * Thanh năng lượng, dưới dạng các hạt rời rạc chứ không phải một thanh liền.
 *
 * Năng lượng bị tiêu trọn một điểm trên năm cho mỗi match, nên một phân số sẽ là một lời nói dối:
 * thứ người chơi cần biết là "còn đánh được mấy match nữa", mà đó là một số đếm.
 *
 * Phần phụ đề mới là điểm cốt yếu của component này. Một thanh rỗng thì tự đầy lại ở mức một điểm
 * mỗi ba mươi phút, nhưng xong một lesson thì đầy lại hai -- đó là vòng lặp mà ta muốn, và nói ra
 * điều đó ở đây mới là thứ biến một đường cùng thành một lời mời.
 */
@Composable
fun EnergyPips(
    energy: EnergyDto?,
    modifier: Modifier = Modifier,
    showHint: Boolean = true,
) {
    val current = energy?.current ?: 0
    val maximum = (energy?.maximum ?: DEFAULT_MAX_ENERGY).coerceAtLeast(1)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(maximum) { index ->
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (index < current) Sky500 else Neutral100),
                )
            }
        }
        if (showHint) {
            // Vẫn ⚡ đó và vẫn màu xanh đó như cái chip trên lộ trình học: nó là một con số duy nhất.
            Text(
                text = if (current <= 0) {
                    "⚡ Hết lượt. Học xong một bài được +2 lượt."
                } else {
                    "⚡ $current/$maximum lượt chơi"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Neutral500,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Chỉ dùng trước khi profile tải xong, để cái hàng này không bật ra đột ngột. */
private const val DEFAULT_MAX_ENERGY = 5

@Preview(showBackground = true)
@Composable
private fun EnergyPipsPreview() {
    Quiz_gameTheme {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EnergyPips(EnergyDto(current = 3, maximum = 5))
            EnergyPips(EnergyDto(current = 0, maximum = 5))
        }
    }
}

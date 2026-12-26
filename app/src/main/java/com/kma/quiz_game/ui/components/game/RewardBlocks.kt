package com.kma.quiz_game.ui.components.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Neutral050
import com.kma.quiz_game.ui.theme.Neutral100
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Neutral700
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.Sky500

/**
 * Các khối phần thưởng mà một trận đấu đã xong trả ra, dùng chung cho cả hai màn hình kết quả.
 *
 * Một match duo và một battle trong bài học kết toán qua cùng một tầng game -- cùng đường cong
 * kinh nghiệm, cùng sổ vàng, cùng phép quay hòm, cùng chuỗi ngày -- nên chúng cũng phải *trông*
 * giống nhau. Hai màn hình vẽ "+45 kinh nghiệm" thành hai hình dáng khác nhau sẽ gợi ra hai nền
 * kinh tế khác nhau cho một người chơi mà mỗi lần chỉ thấy được một cái.
 *
 * Mọi khối đều nhận vào các giá trị nguyên thuỷ chứ không nhận một DTO: hai chế độ mang theo cùng
 * những con số nhưng trong các payload tên khác nhau, và truyền chúng rời ra ở đây thì rẻ hơn là
 * một kiểu dữ liệu đường truyền dùng chung mà thật ra chẳng giao thức nào có.
 */
@Composable
fun RewardCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), ShapeXl)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun RewardRow(label: String, value: String, color: Color = Color.Unspecified) {
    val resolvedColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Nhãn lấy phần còn lại, nên một nhãn dài (tiêu đề của một nhiệm vụ) sẽ xuống dòng thay vì
        // bóp lại giá trị.
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = resolvedColor,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Kinh nghiệm, với thanh level ở bên dưới.
 *
 * Chính cái thanh mới là thứ làm cho một lần trả thưởng có ý nghĩa: "+45" là một con số, còn "+45,
 * và cái thanh thì gần đầy" là một lý do để chơi match kế tiếp. Lên level được gọi tên riêng vì đó
 * là khoảnh khắc một bậc skill mở ra.
 *
 * Bỏ dở một match là lần trả thưởng duy nhất có thể âm, và nó bị chặn sàn ở level hiện tại -- nên
 * cái thanh có thể đứng im, nhưng không bao giờ tụt lùi một level.
 */
@Composable
fun ExpReward(
    delta: Int,
    levelBefore: Int,
    levelAfter: Int,
    leveledUp: Boolean,
    levelFraction: Float? = null,
) {
    RewardRow(
        label = "Kinh nghiệm",
        value = when {
            delta > 0 -> "+$delta"
            delta < 0 -> "$delta"
            else -> "0"
        },
        color = when {
            delta > 0 -> Green500
            delta < 0 -> com.kma.quiz_game.ui.theme.Rose500
            else -> Neutral500
        },
    )
    if (leveledUp) {
        RewardRow("Lên cấp", "$levelBefore → $levelAfter", Sky500)
    }
    if (levelFraction != null) {
        val animated by animateFloatAsState(
            targetValue = levelFraction.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 700),
            label = "level",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Sky500),
            )
        }
    }
}

@Composable
fun GoldReward(delta: Int) {
    RewardRow(
        label = "Vàng",
        value = if (delta > 0) "+$delta" else "0",
        color = if (delta > 0) Orange400 else Neutral500,
    )
}

/**
 * Cái hòm, chỉ vẽ ra khi có một cái rơi.
 *
 * Độ hiếm chính là toàn bộ nội dung của phần thưởng -- trang bị dịch đúng ba con số mà một class
 * dịch, còn một skin thì chẳng dịch gì -- nên nó là màu đường viền chứ không phải một chữ vùi
 * trong một hàng chữ.
 */
@Composable
fun LootReward(name: String, rarity: String) {
    val color = rarityColor(rarity)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(width = 2.dp, color = color, shape = RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "🎁", style = MaterialTheme.typography.titleMedium)
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = Neutral700,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = rarityLabel(rarity),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
    }
}

@Composable
fun StreakReward(dayStreak: Int, extended: Boolean) {
    RewardRow(
        label = if (extended) "Chuỗi ngày (+1)" else "Chuỗi ngày",
        value = "$dayStreak",
        color = if (extended) Orange400 else Neutral500,
    )
}

/**
 * Bảng xếp hạng mùa giải, thứ nhích riêng so với rating mọi thời đại và có thể thăng bậc.
 *
 * Một lần soft reset ở đầu mùa chỉ mang 70% rating của mùa trước sang, nên một người chơi thấy con
 * số của mình tụt mà không thua trận nào cần được thấy rằng đây là hàng *mùa giải*, không phải
 * rating của họ.
 */
@Composable
fun SeasonReward(
    seasonCode: String,
    ratingBefore: Int,
    ratingAfter: Int,
    tierAfter: String,
    promoted: Boolean,
) {
    RewardRow(
        label = "Mùa $seasonCode",
        value = "$ratingBefore → $ratingAfter",
        color = Neutral700,
    )
    if (promoted) {
        val style = tierStyle(tierAfter)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(style.color.copy(alpha = 0.15f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = style.symbol, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Thăng hạng ${style.label}!",
                style = MaterialTheme.typography.titleMedium,
                color = style.color,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

fun rarityColor(rarity: String): Color = when (rarity.uppercase()) {
    "RARE" -> Sky500
    "EPIC" -> Indigo500
    "LEGENDARY" -> Orange400
    else -> Neutral500
}

fun rarityLabel(rarity: String): String = when (rarity.uppercase()) {
    "RARE" -> "Hiếm"
    "EPIC" -> "Sử thi"
    "LEGENDARY" -> "Huyền thoại"
    "COMMON" -> "Thường"
    else -> rarity
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RewardBlocksPreview() {
    Quiz_gameTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RewardCard {
                ExpReward(delta = 75, levelBefore = 4, levelAfter = 5, leveledUp = true, levelFraction = 0.3f)
                GoldReward(delta = 41)
                StreakReward(dayStreak = 6, extended = true)
            }
            RewardCard {
                LootReward(name = "Kiếm Bão Tố", rarity = "EPIC")
                Spacer(Modifier.height(4.dp))
                SeasonReward("S3", 1180, 1214, "GOLD", promoted = true)
            }
        }
    }
}

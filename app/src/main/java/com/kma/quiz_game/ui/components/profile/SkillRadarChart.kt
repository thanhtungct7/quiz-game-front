package com.kma.quiz_game.ui.components.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kma.quiz_game.data.remote.dto.LearningStatsDto
import com.kma.quiz_game.data.remote.dto.PvpStatsDto
import com.kma.quiz_game.ui.theme.Neutral100
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Sky500
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Một trục của biểu đồ radar: nó được gọi là gì, và người chơi đã đi tới đâu trên nó.
 *
 * [raw] là chính con số đó, giữ bên cạnh [fraction] đã chuẩn hoá để cái nhãn có thể nói "58%" chứ
 * không bỏ người chơi lại mà tự đoán hai phần ba của một cái trục không tên nghĩa là gì.
 */
data class RadarAxis(val label: String, val raw: String, val fraction: Float)

/**
 * Bốn thước đo về một người chơi, trên một hình.
 *
 * Đây **không phải** bốn kỹ năng ngôn ngữ. App không ghi nhận riêng nghe, đọc, nói hay viết --
 * `user_challenge_progress` giữ một kết quả tốt nhất từng đạt cho mỗi câu hỏi và chẳng giữ gì về
 * việc câu hỏi đó rèn kỹ năng nào -- nên một radar L/R/S/W ở đây sẽ là bốn con số bịa ra nhưng vẽ
 * với vẻ uy tín của một phép đo. Bốn trục này là những thứ server thực sự có đếm. Khi module nội
 * dung bắt đầu gắn thẻ kỹ năng cho challenge thì composable này nhận lấy đúng các trục được đưa
 * cho và không gì khác phải đổi.
 */
@Composable
fun SkillRadarChart(
    axes: List<RadarAxis>,
    modifier: Modifier = Modifier,
) {
    if (axes.size < 3) return
    val measurer = rememberTextMeasurer()
    // Một hoạt ảnh cho cả hình chứ không phải mỗi trục một cái: đa giác phải còn là đa giác trong
    // lúc nó lớn lên, mà bốn đỉnh tính giờ độc lập nhau thì sẽ gợn sóng.
    val grown by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700),
        label = "radar",
    )

    Canvas(modifier = modifier) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        // Chừa chỗ cho các nhãn vẽ ở ngoài cái vành ngoài cùng.
        val radius = (size.minDimension / 2f) - LABEL_ROOM.toPx()

        drawWeb(centre, radius, axes.size)
        drawValues(centre, radius, axes, grown)
        drawLabels(centre, radius, axes, measurer)
    }
}

/** Phần lưới: bốn cái vành và mỗi trục một nan hoa. */
private fun DrawScope.drawWeb(centre: Offset, radius: Float, axisCount: Int) {
    repeat(RING_COUNT) { ring ->
        val ringRadius = radius * (ring + 1) / RING_COUNT
        val path = Path()
        for (index in 0 until axisCount) {
            val point = vertex(centre, ringRadius, index, axisCount)
            if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        path.close()
        drawPath(path, color = Neutral100, style = Stroke(width = 1f))
    }
    for (index in 0 until axisCount) {
        drawLine(
            color = Neutral100,
            start = centre,
            end = vertex(centre, radius, index, axisCount),
            strokeWidth = 1f,
        )
    }
}

private fun DrawScope.drawValues(
    centre: Offset,
    radius: Float,
    axes: List<RadarAxis>,
    grown: Float,
) {
    val path = Path()
    axes.forEachIndexed { index, axis ->
        val reach = radius * axis.fraction.coerceIn(0f, 1f) * grown
        val point = vertex(centre, reach, index, axes.size)
        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    path.close()

    drawPath(path, color = Sky500.copy(alpha = 0.22f))
    drawPath(path, color = Sky500, style = Stroke(width = 2.5f))
    axes.forEachIndexed { index, axis ->
        val reach = radius * axis.fraction.coerceIn(0f, 1f) * grown
        drawCircle(color = Sky500, radius = 4f, center = vertex(centre, reach, index, axes.size))
    }
}

/**
 * Tên các trục, hẩy ra khỏi vành để chúng ngồi cạnh nan hoa của mình chứ không đè lên nó.
 *
 * Mỗi nhãn được đo rồi dịch đi nửa cái hộp của chính nó, và đó là thứ giữ cho các nhãn bên trái và
 * bên phải khỏi thò ra ngoài hai rìa đối diện của canvas.
 */
private fun DrawScope.drawLabels(
    centre: Offset,
    radius: Float,
    axes: List<RadarAxis>,
    measurer: TextMeasurer,
) {
    axes.forEachIndexed { index, axis ->
        val anchor = vertex(centre, radius + LABEL_GAP.toPx(), index, axes.size)
        val name = measurer.measure(
            text = axis.label,
            style = TextStyle(fontSize = 11.sp, color = Neutral500, fontWeight = FontWeight.Medium),
        )
        val value = measurer.measure(
            text = axis.raw,
            style = TextStyle(fontSize = 12.sp, color = Sky500, fontWeight = FontWeight.Bold),
        )
        val blockHeight = name.size.height + value.size.height
        drawText(
            textLayoutResult = name,
            topLeft = Offset(anchor.x - name.size.width / 2f, anchor.y - blockHeight / 2f),
        )
        drawText(
            textLayoutResult = value,
            topLeft = Offset(
                x = anchor.x - value.size.width / 2f,
                y = anchor.y - blockHeight / 2f + name.size.height,
            ),
        )
    }
}

/** Đỉnh thứ [index] của một đa giác đều, cái đầu tiên chỉ thẳng lên. */
private fun vertex(centre: Offset, radius: Float, index: Int, count: Int): Offset {
    val angle = -PI / 2 + 2.0 * PI * index / count
    return Offset(
        x = centre.x + radius * cos(angle).toFloat(),
        y = centre.y + radius * sin(angle).toFloat(),
    )
}

/**
 * Bốn cái trục, dựng từ những gì server thực sự có đếm.
 *
 * Các mẫu số là chỗ mà chuyện này thôi còn là số học và bắt đầu thành một phán định, nên chúng
 * được gọi tên ra: một trục đầy nghĩa là "xa hết mức app này trông đợi ai đó đi tới", không phải
 * "thành tích tốt nhất mà ai đó từng đạt". Độ chính xác là cái duy nhất vốn đã là phần trăm.
 */
fun defaultRadarAxes(learning: LearningStatsDto, pvp: PvpStatsDto, bestDayStreak: Int): List<RadarAxis> =
    listOf(
        RadarAxis(
            label = "Chính xác",
            raw = "${learning.accuracy.toInt()}%",
            fraction = (learning.accuracy / 100.0).toFloat(),
        ),
        RadarAxis(
            label = "Vốn câu",
            raw = "${learning.challengesMastered}",
            fraction = learning.challengesMastered.toFloat() / MASTERED_FULL,
        ),
        RadarAxis(
            label = "Đấu trường",
            raw = "${pvp.rating}",
            fraction = (pvp.rating - RATING_FLOOR).toFloat() / (RATING_FULL - RATING_FLOOR),
        ),
        RadarAxis(
            label = "Chuyên cần",
            raw = "$bestDayStreak ngày",
            fraction = bestDayStreak.toFloat() / STREAK_FULL,
        ),
    ).map { it.copy(fraction = it.fraction.coerceIn(0f, 1f)) }

/** Khoảng bằng lượng câu hỏi của trọn một khoá học. */
private const val MASTERED_FULL = 500f

/** Chính mức sàn của bảng xếp hạng và mức rating mà bậc cao nhất mở ra, lấy từ `services/game/season.py`. */
private const val RATING_FLOOR = 1000f
private const val RATING_FULL = 2000f

/** Một tháng học không đứt đoạn, tức là chuỗi ngày dài nhất mà danh mục thành tích đòi tới. */
private const val STREAK_FULL = 30f

private const val RING_COUNT = 4
private val LABEL_ROOM = 34.dp
private val LABEL_GAP = 18.dp

@Preview(showBackground = true, widthDp = 320, heightDp = 320)
@Composable
private fun SkillRadarChartPreview() {
    Quiz_gameTheme {
        Box(Modifier.fillMaxWidth().height(300.dp).padding(12.dp)) {
            SkillRadarChart(
                axes = defaultRadarAxes(
                    learning = LearningStatsDto(420, 355, 610, 58.2),
                    pvp = PvpStatsDto(rating = 1420, tier = "GOLD", matchesPlayed = 30, wins = 19, losses = 9, draws = 2, winRate = 63.3),
                    bestDayStreak = 40,
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

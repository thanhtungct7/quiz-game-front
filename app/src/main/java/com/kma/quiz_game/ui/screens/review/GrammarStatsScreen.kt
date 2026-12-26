package com.kma.quiz_game.ui.screens.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.kma.quiz_game.ui.components.TactileIconButton
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.remote.dto.GrammarOverviewDto
import com.kma.quiz_game.data.remote.dto.GrammarPointDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.game.ProgressTrack
import com.kma.quiz_game.ui.screens.guide.TipBody
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * Từng điểm ngữ pháp đã học đang vững tới đâu, điểm yếu lên đầu, và nút luyện riêng điểm đó.
 * Tải lại mỗi lần quay lại, vì vừa luyện xong là con số đã khác.
 */
@Composable
fun GrammarStatsScreen(onBack: () -> Unit, onPractice: (GrammarPointDto) -> Unit) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    var loaded by remember { mutableStateOf<Result<GrammarOverviewDto>?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var slideSettled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(280)
        slideSettled = true
    }
    LaunchedEffect(attempt) { loaded = app.reviewRepository.grammar() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.premium),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            TactileIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
            Text("Ngữ pháp của tôi", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        val result = loaded
        val points = result?.getOrNull()?.points.orEmpty()
        when {
            result == null || !slideSettled -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            points.isEmpty() -> {
                val ext = MaterialTheme.extendedColors
                val error = result.exceptionOrNull()
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(ext.infoContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = ext.info,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Text(
                        text = if (error != null) "Không tải được dữ liệu" else "Chưa có điểm ngữ pháp nào",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = error?.toUserMessage()
                            ?: "Qua bài ngữ pháp đầu tiên, thống kê và mẹo ôn tập của bài đó sẽ hiện ở đây.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (error != null) DuoButton(text = "Thử lại", onClick = { loaded = null; attempt++ })
                }
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(points, key = GrammarPointDto::reviewKey) { point ->
                    GrammarPointCard(point, onPractice = { onPractice(point) })
                }
            }
        }
    }
}

@Composable
private fun GrammarPointCard(point: GrammarPointDto, onPractice: () -> Unit) {
    val ext = MaterialTheme.extendedColors
    var showTip by rememberSaveable(point.reviewKey) { mutableStateOf(false) }
    val color = if (point.weak) ext.warning else ext.success
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, ShapeXl),
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .fillMaxHeight()
                .background(color),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(color.copy(alpha = 0.14f))
                        .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    point.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    point.cefrLevel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.info,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(ShapeFull)
                        .background(ext.infoContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            if (point.recentTotal > 0) {
                ProgressTrack(fraction = point.recentCorrect.toFloat() / point.recentTotal, color = color)
            }
            Text(
                grammarStanding(point),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val tip = point.tip
            if (tip != null) {
                TextButton(onClick = { showTip = !showTip }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (showTip) "Ẩn mẹo" else "Xem lại mẹo")
                }
                AnimatedVisibility(visible = showTip) {
                    TipBody(tip)
                }
            }
            DuoButton(
                text = "Luyện điểm này",
                onClick = onPractice,
                variant = if (point.weak) DuoButtonVariant.Primary else DuoButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun grammarStanding(point: GrammarPointDto): String {
    val memory = if (point.mastered) "Đã thuộc" else "Mức nhớ ${point.box}/5"
    if (point.recentTotal == 0) return "Chưa có câu trả lời nào · $memory"
    val recent = "Đúng ${point.recentCorrect}/${point.recentTotal} câu gần nhất · $memory"
    return if (point.weak) "Cần luyện thêm · $recent" else recent
}

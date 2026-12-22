package com.kma.quiz_game.ui.screens.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.ShapeXl

/**
 * Từng điểm ngữ pháp đã học đang vững tới đâu, điểm yếu lên đầu, và nút luyện riêng điểm đó.
 * Tải lại mỗi lần quay lại, vì vừa luyện xong là con số đã khác.
 */
@Composable
fun GrammarStatsScreen(onBack: () -> Unit, onPractice: (GrammarPointDto) -> Unit) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    var loaded by remember { mutableStateOf<Result<GrammarOverviewDto>?>(null) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(attempt) { loaded = app.reviewRepository.grammar() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
            Text("Ngữ pháp của tôi", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        val result = loaded
        val points = result?.getOrNull()?.points.orEmpty()
        when {
            result == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            points.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val error = result.exceptionOrNull()
                Text(
                    text = error?.toUserMessage()
                        ?: "Qua bài ngữ pháp đầu tiên, điểm ngữ pháp của bài đó sẽ hiện ở đây.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Neutral500,
                    textAlign = TextAlign.Center,
                )
                if (error != null) DuoButton(text = "Thử lại", onClick = { loaded = null; attempt++ })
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
    var showTip by rememberSaveable(point.reviewKey) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                point.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(point.cefrLevel, style = MaterialTheme.typography.labelLarge, color = Neutral500)
        }
        val color = if (point.weak) Orange400 else Green500
        if (point.recentTotal > 0) {
            ProgressTrack(fraction = point.recentCorrect.toFloat() / point.recentTotal, color = color)
        }
        Text(grammarStanding(point), style = MaterialTheme.typography.bodyMedium)
        val tip = point.tip
        if (tip != null) {
            TextButton(onClick = { showTip = !showTip }, contentPadding = PaddingValues(0.dp)) {
                Text(if (showTip) "Ẩn mẹo" else "Xem lại mẹo")
            }
            if (showTip) TipBody(tip)
        }
        DuoButton(
            text = "Luyện điểm này",
            onClick = onPractice,
            variant = if (point.weak) DuoButtonVariant.Primary else DuoButtonVariant.Outline,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun grammarStanding(point: GrammarPointDto): String {
    val memory = if (point.mastered) "Đã thuộc" else "Mức nhớ ${point.box}/5"
    if (point.recentTotal == 0) return "Chưa có câu trả lời nào · $memory"
    val recent = "Đúng ${point.recentCorrect}/${point.recentTotal} câu gần nhất · $memory"
    return if (point.weak) "Cần luyện thêm · $recent" else recent
}

package com.kma.quiz_game.ui.screens.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import com.kma.quiz_game.data.remote.dto.MistakeDto
import com.kma.quiz_game.data.repository.MistakeFilter
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ShapeXl

/** Sổ lỗi sai: xem lại từng câu đã sai, đáp án đúng và lời giải thích. */
@Composable
fun MistakeNotebookScreen(onBack: () -> Unit, onStartReview: () -> Unit) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: MistakeNotebookViewModel = viewModel(
        factory = viewModelFactory { initializer { MistakeNotebookViewModel(app.reviewRepository) } },
    )
    val state by viewModel.uiState.collectAsState()
    val summary by app.reviewRepository.summary.collectAsState()
    LaunchedEffect(Unit) { app.reviewRepository.refresh() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
            Text("Sổ lỗi sai", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            FilterOption("Đang ôn", summary?.activeCount, MistakeFilter.ACTIVE, state.filter, viewModel::setFilter)
            FilterOption("Đã thuộc", summary?.masteredCount, MistakeFilter.MASTERED, state.filter, viewModel::setFilter)
            FilterOption("Tất cả", null, MistakeFilter.ALL, state.filter, viewModel::setFilter)
        }
        val due = summary?.dueCount ?: 0
        if (due > 0) {
            DuoButton(
                text = "Ôn $due câu đến hạn hôm nay",
                onClick = onStartReview,
                variant = DuoButtonVariant.Secondary,
                modifier = Modifier.padding(16.dp),
            )
        }

        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            state.items.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = state.errorMessage ?: when (state.filter) {
                        MistakeFilter.MASTERED -> "Chưa có câu nào được thuộc hẳn. Cứ ôn đều mỗi ngày nhé!"
                        else -> "Sổ đang trống — bạn chưa sai câu nào. Tuyệt vời!"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Neutral500,
                )
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = MistakeDto::challengeId) { mistake ->
                    MistakeCard(
                        mistake = mistake,
                        expanded = state.expandedId == mistake.challengeId,
                        onToggle = { viewModel.toggle(mistake.challengeId) },
                    )
                }
                if (state.items.size < state.total) {
                    item {
                        LaunchedEffect(state.items.size) { viewModel.loadMore() }
                        Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterOption(
    label: String,
    count: Int?,
    filter: MistakeFilter,
    current: MistakeFilter,
    onSelect: (MistakeFilter) -> Unit,
) {
    FilterChip(
        selected = filter == current,
        onClick = { onSelect(filter) },
        label = { Text(if (count != null) "$label ($count)" else label) },
    )
}

@Composable
private fun MistakeCard(mistake: MistakeDto, expanded: Boolean, onToggle: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onToggle)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = mistake.lessonTitle,
                style = MaterialTheme.typography.labelMedium,
                color = Neutral500,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (mistake.mastered) "Đã thuộc" else "Mức ${mistake.box}/5",
                style = MaterialTheme.typography.labelMedium,
                color = if (mistake.mastered) Green500 else Orange400,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(mistake.question, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text("Sai ${mistake.wrongCount} lần", style = MaterialTheme.typography.bodySmall, color = Rose500)

        if (expanded) {
            Spacer(Modifier.height(4.dp))
            val answer = correctAnswer(mistake)
            if (answer == null) {
                Text(
                    "Câu này đang nằm trong bài thi sát hạch chưa nộp, nên đáp án tạm ẩn.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Neutral500,
                )
            } else {
                Text("Đáp án đúng: $answer", style = MaterialTheme.typography.bodyMedium, color = Green500, fontWeight = FontWeight.Bold)
            }
            mistake.explanation?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Text("Chạm để xem đáp án", style = MaterialTheme.typography.labelSmall, color = Neutral500)
        }
    }
}

/** Câu ghép từ: các ô theo đúng thứ tự (server gửi theo thứ tự đáp án). Câu chọn: các lựa chọn đúng. */
private fun correctAnswer(mistake: MistakeDto): String? {
    if (mistake.options.any { it.correct == null }) return null
    mistake.correctText?.takeIf { it.isNotBlank() }?.let { return it }
    val right = mistake.options.filter { it.correct == true }.map { it.text }
    if (right.isEmpty()) return null
    return if (mistake.type == ChallengeTypeDto.ORDER) right.joinToString(" ") else right.joinToString(", ")
}

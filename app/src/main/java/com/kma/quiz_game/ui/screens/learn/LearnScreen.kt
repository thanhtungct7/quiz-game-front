package com.kma.quiz_game.ui.screens.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.ui.AppViewModelFactory
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.LearnIntroDialog
import com.kma.quiz_game.ui.components.LessonNodeStatus
import com.kma.quiz_game.ui.components.LessonPath
import com.kma.quiz_game.ui.components.PracticeDialog
import com.kma.quiz_game.ui.components.UserProgressBar
import com.kma.quiz_game.ui.components.game.QuestBanner
import com.kma.quiz_game.ui.screens.benchmark.BenchmarkExam
import com.kma.quiz_game.ui.rememberAppViewModelFactory

@Composable
fun LearnScreen(
    onLessonClick: (String) -> Unit,
    onStartBenchmark: (Int) -> Unit,
    onOpenConversation: () -> Unit,
    onOpenQuests: () -> Unit,
    onOpenRemediation: (String) -> Unit,
    onOpenReview: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenGrammar: () -> Unit,
    factory: AppViewModelFactory = rememberAppViewModelFactory(),
    viewModel: LearnViewModel = viewModel(factory = factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    val quests by viewModel.quests.collectAsState()
    val reviewSummary by viewModel.reviewSummary.collectAsState()
    var practiceLessonId by remember { mutableStateOf<String?>(null) }

    // Chạy lại khi màn hình vào lại composition trên đường về từ một lesson, làm mới các dấu
    // hoàn thành/đang học. Bản thân lộ trình thì phục vụ từ cache và kiểm tra lại bằng một ETag.
    LaunchedEffect(Unit) { viewModel.sync() }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Không có gì trong cache mà lần làm mới cũng thất bại -- trường hợp duy nhất không có lộ
    // trình nào để vẽ.
    if (uiState.units.isEmpty()) {
        EmptyPath(message = uiState.errorMessage, onRetry = viewModel::sync)
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(shadowElevation = 2.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                UserProgressBar(
                    energy = uiState.energy,
                    level = uiState.level,
                    cefr = uiState.cefr,
                    dayStreak = uiState.dayStreak,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Trên lộ trình chứ không cạnh cái chip level: một người học bị chặn vẫn tiếp tục kiếm
            // kinh nghiệm mà kinh nghiệm thì thôi biến thành level, và cái banner là thứ duy nhất
            // trên cả màn hình giải thích vì sao.
            uiState.pendingBenchmarkLevel?.let { capLevel ->
                item(key = "benchmark-$capLevel") {
                    BenchmarkBanner(
                        capLevel = capLevel,
                        onStart = { onStartBenchmark(capLevel) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            item(key = "quests") {
                QuestBanner(
                    day = quests,
                    onOpen = onOpenQuests,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item(key = "review") {
                ReviewBanner(
                    dueCount = reviewSummary?.dueCount ?: 0,
                    activeCount = reviewSummary?.activeCount ?: 0,
                    openRemediations = reviewSummary?.openRemediations ?: 0,
                    onReview = onOpenReview,
                    onNotebook = onOpenNotebook,
                    onGrammar = onOpenGrammar,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item(key = "conversation") {
                ConversationBanner(
                    onOpen = onOpenConversation,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(uiState.units) { unit ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    UnitBanner(title = unit.title, description = unit.description)
                    LessonPath(
                        lessons = unit.lessons,
                        onLessonClick = { lessonId ->
                            val lesson = unit.lessons.first { it.id == lessonId }
                            when (lesson.status) {
                                LessonNodeStatus.ACTIVE -> onLessonClick(lessonId)
                                // Quái đã gục, còn câu sai: vào thẳng phần sửa lỗi chứ không đánh lại.
                                LessonNodeStatus.NEEDS_REVIEW -> onOpenRemediation(lessonId)
                                LessonNodeStatus.COMPLETE -> practiceLessonId = lessonId
                                LessonNodeStatus.LOCKED -> Unit
                            }
                        },
                        // Chừa chỗ cho tooltip "BẮT ĐẦU", thứ ngồi phía trên nút đầu tiên.
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 32.dp),
                    )
                    HorizontalDivider(modifier = Modifier.padding(top = 24.dp))
                }
            }
        }
    }

    // Đặt trước hộp thoại luyện tập: một người học lần đầu thì chưa hoàn thành gì cả, nên hai cái
    // không bao giờ có thể cùng lên một lúc -- nhưng nếu điều đó có bao giờ đổi, thì cái giải thích
    // màn hình nên là cái thắng.
    if (uiState.showIntro) {
        LearnIntroDialog(onDismiss = viewModel::dismissIntro)
    }

    practiceLessonId?.let { lessonId ->
        PracticeDialog(
            onDismiss = { practiceLessonId = null },
            onPractice = {
                practiceLessonId = null
                onLessonClick(lessonId)
            },
        )
    }
}

/**
 * Lời mời thi Benchmark Exam: hiện ra đúng khi một mốc trần đang giữ level lại.
 *
 * Gọi tên cái bậc đang được mời chứ không gọi con số mốc trần -- "bậc B1" là thứ người học đang
 * hướng tới, còn "level 25" là chi tiết hiện thực tình cờ đang chắn đường nó.
 */
@Composable
private fun BenchmarkBanner(capLevel: Int, onStart: () -> Unit, modifier: Modifier = Modifier) {
    val band = BenchmarkExam.bandUnlockedBy(capLevel)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = band?.let { "Đã tới mốc bậc $it" } ?: "Đã tới mốc năng lực",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Cấp độ đang dừng ở $capLevel. Kinh nghiệm vẫn được cộng, nhưng cần vượt " +
                    "bài thi sát hạch (${BenchmarkExam.QUESTION_COUNT} câu, đúng " +
                    "${BenchmarkExam.PASS_PERCENT}%) mới lên cấp tiếp được.",
                style = MaterialTheme.typography.bodyMedium,
            )
            DuoButton(text = "Vào thi", onClick = onStart)
        }
    }
}

/**
 * Đường vào phần ôn tập: số từ, ngữ pháp và câu từng sai đến hạn hôm nay, và Sổ lỗi sai. Nổi bật khi có câu cần
 * ôn; khi không có thì chỉ còn là một lối nhỏ vào sổ.
 */
@Composable
private fun ReviewBanner(
    dueCount: Int,
    activeCount: Int,
    openRemediations: Int,
    onReview: () -> Unit,
    onNotebook: () -> Unit,
    onGrammar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (dueCount > 0) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(32.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (dueCount > 0) "Ôn tập hôm nay ($dueCount câu)" else "Ôn tập & Sổ lỗi sai",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = when {
                            openRemediations > 0 ->
                                "Có $openRemediations bài đang chờ sửa lỗi — bấm vào bài màu cam trên lộ trình."
                            dueCount > 0 -> "Từ, ngữ pháp đã học và câu từng sai đã đến lúc ôn lại."
                            activeCount > 0 -> "$activeCount câu sai đang ôn. Hôm nay không có câu đến hạn."
                            else -> "Học xong bài nào, từ và ngữ pháp của bài đó sẽ quay lại đây để ôn."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (dueCount > 0) {
                    DuoButton(text = "Ôn ngay", onClick = onReview, modifier = Modifier.weight(1f))
                }
                DuoButton(
                    text = "Sổ lỗi sai",
                    onClick = onNotebook,
                    variant = DuoButtonVariant.Outline,
                    modifier = Modifier.weight(1f),
                )
            }
            DuoButton(
                text = "Ngữ pháp của tôi",
                onClick = onGrammar,
                variant = DuoButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Đường vào phần luyện hội thoại với AI: tiếng Anh thường ngày, rời khỏi lộ trình lesson. */
@Composable
private fun ConversationBanner(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(36.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Luyện hội thoại với AI", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Gọi đồ, hỏi đường, phỏng vấn... nói tiếng Anh và nhận nhận xét.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun EmptyPath(message: String?, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Text(
                text = message ?: "Chưa có bài học nào.",
                style = MaterialTheme.typography.bodyLarge,
            )
            DuoButton(text = "Thử lại", onClick = onRetry)
        }
    }
}

@Composable
private fun UnitBanner(title: String, description: String) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimary)
            Text(
                text = unitSubtitle(title, description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

/**
 * Phần mô tả bỏ đi cái bậc mà tiêu đề vốn đã gọi tên: các unit về từ server dưới dạng
 * "TOEIC 250-450 · Chặng 1" thay cho "TOEIC 250-450 · CEFR A1-A2 · …", vì cái banner đã nói bậc đó
 * hai lần.
 */
internal fun unitSubtitle(title: String, description: String): String {
    val band = title.substringBefore(UNIT_SEPARATOR, missingDelimiterValue = "")
    val repeated = band + UNIT_SEPARATOR
    return if (band.isNotEmpty() && description.startsWith(repeated)) {
        description.removePrefix(repeated)
    } else {
        description
    }
}

private const val UNIT_SEPARATOR = " · "

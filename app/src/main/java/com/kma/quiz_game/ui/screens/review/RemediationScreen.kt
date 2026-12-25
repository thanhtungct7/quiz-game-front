package com.kma.quiz_game.ui.screens.review

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import com.kma.quiz_game.ui.components.MotionDuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Rose500

/**
 * Sửa lỗi sau trận: cửa giữa một trận thắng và việc qua bài.
 *
 * Không đếm giờ, không tốn năng lượng. Mỗi chỗ sai được hỏi bằng câu khác về cùng điều đó, tự gõ
 * khi có thể. Lại sai thì thấy đáp án và lời giải thích ngay, rồi hỏi tiếp ở cuối hàng;
 * đúng hết là bài hoàn thành.
 */
@Composable
fun RemediationScreen(
    lessonId: String,
    onExit: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: RemediationViewModel = viewModel(
        key = "remediation_$lessonId",
        factory = viewModelFactory { initializer { RemediationViewModel(lessonId, app.reviewRepository) } },
    )
    val state by viewModel.uiState.collectAsState()

    when {
        state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        state.completed -> RemediationDone(total = state.total, onExit = onExit)

        state.current == null -> RemediationBlocked(
            message = state.errorMessage
                ?: "Các câu còn lại đang nằm trong bài thi sát hạch chưa nộp. Hãy nộp bài thi rồi quay lại sửa tiếp.",
            onRetry = viewModel::load,
            onExit = onExit,
        )

        else -> {
            val item = state.current!!
            val question = item.challenge
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
                ReviewHeader(
                    title = "Sửa lỗi",
                    subtitle = "Đã sửa ${state.fixed}/${state.total} lỗi",
                    progress = if (state.total == 0) 0f else state.fixed.toFloat() / state.total,
                    onClose = onExit,
                )
                AnimatedContent(
                    targetState = "${item.challenge.id}:${state.fixed}",
                    transitionSpec = {
                        (slideInHorizontally(tween(MotionDuration.QUESTION_TRANSITION_MS)) { it / 6 } +
                            fadeIn(tween(MotionDuration.QUESTION_TRANSITION_MS))) togetherWith
                            (slideOutHorizontally(tween(MotionDuration.QUESTION_TRANSITION_MS / 2)) { -it / 8 } +
                                fadeOut(tween(MotionDuration.QUESTION_TRANSITION_MS / 2)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "remediationQuestionTransition",
                ) {
                    val bodyModifier = Modifier.fillMaxSize().padding(16.dp)
                    if (item.typing != null) {
                        TypedWordBody(
                            question = question.question,
                            hint = item.typing,
                            typed = state.draft.typed,
                            feedback = state.feedback,
                            enabled = !state.isSubmitting,
                            onType = viewModel::type,
                            onDone = viewModel::check,
                            modifier = bodyModifier,
                        )
                    } else {
                        ReviewQuestionBody(
                            question = question,
                            draft = state.draft,
                            feedback = state.feedback,
                            enabled = !state.isSubmitting,
                            onSelect = viewModel::select,
                            onPlace = viewModel::place,
                            onRemove = viewModel::remove,
                            modifier = bodyModifier,
                        )
                    }
                }
                val feedback = state.feedback
                AnimatedVisibility(
                    visible = feedback != null,
                    enter = slideInVertically(tween(200)) { it / 2 } + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(140)) { it / 2 } + fadeOut(tween(140)),
                ) {
                    if (feedback != null) {
                        FeedbackPanel(
                            question = question,
                            feedback = feedback,
                            continueLabel = when {
                                state.remaining == 0 -> "Hoàn thành"
                                feedback.correct -> "Tiếp tục"
                                else -> "Đã hiểu, thử lại sau"
                            },
                            onContinue = viewModel::next,
                        )
                    }
                }
                if (feedback == null) {
                    CheckBar(
                        errorMessage = state.errorMessage,
                        isSubmitting = state.isSubmitting,
                        enabled = state.canCheck,
                        onCheck = viewModel::check,
                    )
                }
            }
        }
    }
}

/** Thanh trên cùng của màn sửa lỗi và phiên ôn: nút đóng, tiêu đề, tiến độ. */
@Composable
internal fun ReviewHeader(title: String, subtitle: String, progress: Float, onClose: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Thoát") }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Neutral500)
            }
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = Green500,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun CheckBar(errorMessage: String?, isSubmitting: Boolean, enabled: Boolean, onCheck: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        errorMessage?.let {
            Text(it, color = Rose500, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
        }
        DuoButton(
            text = if (isSubmitting) "Đang chấm..." else "Kiểm tra",
            onClick = onCheck,
            enabled = enabled,
        )
    }
}

@Composable
private fun RemediationDone(total: Int, onExit: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🎉", fontSize = 72.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Đã sửa hết lỗi!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Green500,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (total > 0) {
                "Bạn đã sửa xong cả $total lỗi. Bài học đã hoàn thành và bài kế tiếp đã mở."
            } else {
                "Bài này không còn câu nào cần sửa."
            },
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Các câu này sẽ quay lại trong phần Ôn tập để bạn nhớ lâu hơn.",
            style = MaterialTheme.typography.bodyMedium,
            color = Neutral500,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        DuoButton(text = "Về lộ trình", onClick = onExit)
    }
}

@Composable
private fun RemediationBlocked(message: String, onRetry: () -> Unit, onExit: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Row {
            DuoButton(text = "Thử lại", onClick = onRetry, fullWidth = false)
            Spacer(Modifier.width(12.dp))
            DuoButton(text = "Thoát", onClick = onExit, variant = DuoButtonVariant.Outline, fullWidth = false)
        }
    }
}

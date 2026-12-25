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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral500
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/** Ôn tập hôm nay: từ, ngữ pháp đã học và câu từng sai đã đến hạn, không đếm giờ, có giải thích sau mỗi câu. */
@Composable
fun ReviewSessionScreen(onExit: () -> Unit, onOpenNotebook: () -> Unit) =
    SessionScreen(practice = null, onExit = onExit, onOpenNotebook = onOpenNotebook)

/** Luyện riêng một điểm ngữ pháp đã học: câu từng sai trước, rồi câu chưa gặp. */
@Composable
fun GrammarPracticeScreen(reviewKey: String, title: String, onExit: () -> Unit) =
    SessionScreen(practice = Practice(reviewKey, title), onExit = onExit, onOpenNotebook = {})

private data class Practice(val reviewKey: String, val title: String)

@Composable
private fun SessionScreen(practice: Practice?, onExit: () -> Unit, onOpenNotebook: () -> Unit) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: ReviewSessionViewModel = viewModel(
        factory = viewModelFactory { initializer { ReviewSessionViewModel(app.reviewRepository, practice?.reviewKey) } },
    )
    val state by viewModel.uiState.collectAsState()

    when {
        state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        state.items.isEmpty() && practice != null -> CenteredMessage(
            emoji = "📭",
            title = "Chưa có câu để luyện",
            body = state.errorMessage ?: "Các câu về điểm này đang nằm trong bài thi chưa nộp.",
            primary = "Quay lại" to onExit,
        )

        state.items.isEmpty() -> CenteredMessage(
            emoji = "✅",
            title = "Hôm nay không có câu cần ôn",
            body = state.errorMessage ?: "Từ và ngữ pháp bạn đã học sẽ quay lại đây đúng lúc bạn sắp quên chúng.",
            primary = "Về lộ trình" to onExit,
            secondary = "Xem sổ lỗi sai" to onOpenNotebook,
        )

        state.finished && practice != null -> CenteredMessage(
            emoji = "💪",
            title = "Xong lượt luyện!",
            body = "Đúng ${state.correctCount}/${state.items.size} câu về “${practice.title}”.",
            primary = "Luyện tiếp" to viewModel::load,
            secondary = "Quay lại" to onExit,
        )

        state.finished -> CenteredMessage(
            emoji = "🧠",
            title = "Xong phiên ôn!",
            body = "Đúng ${state.correctCount}/${state.items.size} câu" +
                if (state.masteredCount > 0) " · ${state.masteredCount} câu đã thuộc hẳn." else ".",
            primary = "Về lộ trình" to onExit,
            secondary = "Xem sổ lỗi sai" to onOpenNotebook,
        )

        else -> {
            val item = state.current!!
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
                ReviewHeader(
                    title = practice?.title ?: reviewTitle(item.kind),
                    subtitle = "Câu ${state.index + 1}/${state.items.size}" +
                        if (practice == null) " · Mức nhớ ${item.box}/5" else "",
                    progress = state.index.toFloat() / state.items.size,
                    onClose = onExit,
                )
                AnimatedContent(
                    targetState = state.index,
                    transitionSpec = {
                        (slideInHorizontally(tween(MotionDuration.QUESTION_TRANSITION_MS)) { it / 6 } +
                            fadeIn(tween(MotionDuration.QUESTION_TRANSITION_MS))) togetherWith
                            (slideOutHorizontally(tween(MotionDuration.QUESTION_TRANSITION_MS / 2)) { -it / 8 } +
                                fadeOut(tween(MotionDuration.QUESTION_TRANSITION_MS / 2)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "reviewQuestionTransition",
                ) { targetIndex ->
                    val currentItem = state.items.getOrNull(targetIndex) ?: item
                    val bodyModifier = Modifier.fillMaxSize().padding(16.dp)
                    val typing = currentItem.typing
                    val spoken = currentItem.spoken
                    if (typing != null) {
                        TypedWordBody(
                            question = currentItem.challenge.question,
                            hint = typing,
                            typed = state.draft.typed,
                            feedback = state.feedback,
                            enabled = !state.isSubmitting,
                            onType = viewModel::type,
                            onDone = viewModel::check,
                            modifier = bodyModifier,
                        )
                    } else {
                        ReviewQuestionBody(
                            question = currentItem.challenge,
                            draft = state.draft,
                            feedback = state.feedback,
                            enabled = !state.isSubmitting,
                            onSelect = viewModel::select,
                            onPlace = viewModel::place,
                            onRemove = viewModel::remove,
                            modifier = bodyModifier,
                            prompt = spoken?.let { word ->
                                {
                                    key(targetIndex) {
                                        ListenPrompt(
                                            word = word,
                                            writtenQuestion = currentItem.challenge.question,
                                            answered = state.feedback != null,
                                        )
                                    }
                                }
                            },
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
                            question = item.challenge,
                            feedback = feedback.copy(
                                explanation = listOfNotNull(
                                    // Luyện đúng khi chưa tới hạn không dời lịch, nên chỉ báo lúc sai.
                                    scheduleNote(item.kind, feedback.correct, state.lastBox, state.lastMastered)
                                        .takeUnless { practice != null && feedback.correct },
                                    feedback.explanation,
                                ).joinToString("\n\n"),
                            ),
                            continueLabel = if (state.index + 1 >= state.items.size) "Xem kết quả" else "Tiếp tục",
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

internal fun reviewTitle(kind: String): String = when (kind) {
    "WORD" -> "Ôn từ đã học"
    "PHRASE" -> "Ôn cụm từ đã học"
    "GRAMMAR" -> "Ôn ngữ pháp đã học"
    else -> "Ôn câu từng sai"
}

internal fun scheduleNote(kind: String, correct: Boolean, box: Int?, mastered: Boolean): String? {
    val subject = when (kind) {
        "WORD" -> "từ này"
        "PHRASE" -> "cụm từ này"
        "GRAMMAR" -> "điểm ngữ pháp này"
        else -> "câu này"
    }
    return when {
        mastered -> "Bạn đã thuộc $subject, nó sẽ không quay lại nữa."
        box == null -> null
        correct -> "Mức nhớ $box/5 — $subject sẽ quay lại muộn hơn."
        else -> "${subject.replaceFirstChar { it.uppercase() }} về mức 1 và sẽ quay lại vào ngày mai."
    }
}

@Composable
internal fun CenteredMessage(
    emoji: String,
    title: String,
    body: String,
    primary: Pair<String, () -> Unit>,
    secondary: Pair<String, () -> Unit>? = null,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 64.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Green500,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Neutral500, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        DuoButton(text = primary.first, onClick = primary.second)
        secondary?.let { (label, action) ->
            Spacer(Modifier.height(12.dp))
            DuoButton(text = label, onClick = action, variant = DuoButtonVariant.Outline)
        }
    }
}

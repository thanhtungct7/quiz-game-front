package com.kma.quiz_game.ui.screens.review

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.kma.quiz_game.ui.theme.extendedColors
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
            val density = LocalDensity.current
            var dockHeightPx by remember { mutableIntStateOf(0) }
            val contentBottomPadding = if (dockHeightPx > 0) {
                with(density) { dockHeightPx.toDp() } + 16.dp
            } else {
                96.dp
            }
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
                ReviewHeader(
                    title = practice?.title ?: reviewTitle(item.kind),
                    subtitle = "Câu ${state.index + 1}/${state.items.size}" +
                        if (practice == null) " · Mức nhớ ${item.box}/5" else "",
                    progress = state.index.toFloat() / state.items.size,
                    onClose = onExit,
                )
                val softGlow = MaterialTheme.extendedColors.info.copy(alpha = 0.07f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .drawWithCache {
                            val center = Offset(size.width * 0.5f, size.height * 0.26f)
                            val radius = size.minDimension * 0.75f
                            val brush = Brush.radialGradient(
                                colors = listOf(softGlow, Color.Transparent),
                                center = center,
                                radius = radius,
                            )
                            onDrawBehind { drawCircle(brush = brush, radius = radius, center = center) }
                        },
                ) {
                    val easing = CubicBezierEasing(0.22f, 0f, 0.12f, 1f)
                    AnimatedContent(
                        targetState = Pair(state.index, item),
                        contentKey = { it.first },
                        transitionSpec = {
                            (slideInHorizontally(tween(340, easing = easing)) { it } +
                                fadeIn(tween(260, easing = easing))) togetherWith
                                (slideOutHorizontally(tween(260, easing = easing)) { -it } +
                                    fadeOut(tween(180, easing = easing))) using null
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "reviewQuestionTransition",
                    ) { (targetIndex, currentItem) ->
                        val isCurrent = targetIndex == state.index
                        // Giữ lại draft & feedback cuối của câu đang trượt ra trái để không bị chớp
                        // trắng ngược về mặc định ngay giữa frame trượt đầu.
                        val snapshotHolder = remember(targetIndex) {
                            object {
                                var draft: AnswerDraft = AnswerDraft()
                                var feedback: AnswerFeedback? = null
                            }
                        }
                        if (isCurrent) {
                            snapshotHolder.draft = state.draft
                            snapshotHolder.feedback = state.feedback
                        }
                        val shownDraft = if (isCurrent) state.draft else snapshotHolder.draft
                        val shownFeedback = if (isCurrent) state.feedback else snapshotHolder.feedback
                        val bodyModifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)
                        val typing = currentItem.typing
                        val spoken = currentItem.spoken
                        if (typing != null) {
                            TypedWordBody(
                                question = currentItem.challenge.question,
                                hint = typing,
                                typed = shownDraft.typed,
                                feedback = shownFeedback,
                                enabled = isCurrent && !state.isSubmitting,
                                onType = viewModel::type,
                                onDone = viewModel::check,
                                modifier = bodyModifier.padding(bottom = contentBottomPadding),
                            )
                        } else {
                            ReviewQuestionBody(
                                question = currentItem.challenge,
                                draft = shownDraft,
                                feedback = shownFeedback,
                                enabled = isCurrent && !state.isSubmitting,
                                onSelect = viewModel::select,
                                onPlace = viewModel::place,
                                onRemove = viewModel::remove,
                                bottomPadding = contentBottomPadding,
                                modifier = bodyModifier,
                                prompt = spoken?.let { word ->
                                    {
                                        key(targetIndex) {
                                            ListenPrompt(
                                                word = word,
                                                writtenQuestion = currentItem.challenge.question,
                                                answered = shownFeedback != null,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }

                    // Overlay ở đáy (không tranh weight(1f) với vùng câu hỏi)
                    val feedback = state.feedback
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .onSizeChanged { if (it.height > 0) dockHeightPx = it.height },
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = feedback == null,
                            enter = fadeIn(tween(120)),
                            exit = fadeOut(tween(100)),
                        ) {
                            CheckBar(
                                errorMessage = state.errorMessage,
                                isSubmitting = state.isSubmitting,
                                enabled = state.canCheck,
                                onCheck = viewModel::check,
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = feedback != null,
                            enter = slideInVertically(tween(240, easing = easing)) { it } + fadeIn(tween(180)),
                            exit = slideOutVertically(tween(180, easing = easing)) { it } + fadeOut(tween(140)),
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
                    }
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
    val glowPrimary = MaterialTheme.extendedColors.success.copy(alpha = 0.20f)
    val glowInfo = MaterialTheme.extendedColors.info.copy(alpha = 0.14f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val c1 = Offset(size.width * 0.5f, size.height * 0.30f)
                val r1 = size.minDimension * 0.72f
                val b1 = Brush.radialGradient(listOf(glowPrimary, Color.Transparent), center = c1, radius = r1)
                val c2 = Offset(size.width * 0.15f, size.height * 0.15f)
                val r2 = size.minDimension * 0.45f
                val b2 = Brush.radialGradient(listOf(glowInfo, Color.Transparent), center = c2, radius = r2)
                onDrawBehind {
                    drawCircle(brush = b1, radius = r1, center = c1)
                    drawCircle(brush = b2, radius = r2, center = c2)
                }
            }
            .padding(24.dp),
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

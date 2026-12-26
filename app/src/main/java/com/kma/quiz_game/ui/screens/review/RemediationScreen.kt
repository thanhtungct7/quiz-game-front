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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.TactileIconButton
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.extendedColors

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
            val density = LocalDensity.current
            var dockHeightPx by remember { mutableIntStateOf(0) }
            val contentBottomPadding = if (dockHeightPx > 0) {
                with(density) { dockHeightPx.toDp() } + 16.dp
            } else {
                96.dp
            }
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
                ReviewHeader(
                    title = "Sửa lỗi",
                    subtitle = "Đã sửa ${state.fixed}/${state.total} lỗi",
                    progress = if (state.total == 0) 0f else state.fixed.toFloat() / state.total,
                    onClose = onExit,
                )
                val softGlow = MaterialTheme.extendedColors.warning.copy(alpha = 0.07f)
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
                    // Chụp item hiện tại vào targetState và giữ lại draft/feedback cuối của câu đang
                    // trượt ra trái để không bị chớp trắng giữa cú trượt.
                    AnimatedContent(
                        targetState = Pair("${item.challenge.id}:${state.fixed}:${state.remaining}", item),
                        contentKey = { it.first },
                        transitionSpec = {
                            (slideInHorizontally(tween(340, easing = easing)) { it } +
                                fadeIn(tween(260, easing = easing))) togetherWith
                                (slideOutHorizontally(tween(260, easing = easing)) { -it } +
                                    fadeOut(tween(180, easing = easing))) using null
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "remediationQuestionTransition",
                    ) { (slideKey, slideItem) ->
                        val slideQuestion = slideItem.challenge
                        val isCurrent = slideQuestion.id == question.id
                        val snapshotHolder = remember(slideKey) {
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
                        if (slideItem.typing != null) {
                            TypedWordBody(
                                question = slideQuestion.question,
                                hint = slideItem.typing,
                                typed = shownDraft.typed,
                                feedback = shownFeedback,
                                enabled = isCurrent && !state.isSubmitting,
                                onType = viewModel::type,
                                onDone = viewModel::check,
                                modifier = bodyModifier.padding(bottom = contentBottomPadding),
                            )
                        } else {
                            ReviewQuestionBody(
                                question = slideQuestion,
                                draft = shownDraft,
                                feedback = shownFeedback,
                                enabled = isCurrent && !state.isSubmitting,
                                onSelect = viewModel::select,
                                onPlace = viewModel::place,
                                onRemove = viewModel::remove,
                                bottomPadding = contentBottomPadding,
                                modifier = bodyModifier,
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
                    }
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
            TactileIconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Thoát") }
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
    val glowPrimary = MaterialTheme.extendedColors.success.copy(alpha = 0.22f)
    val glowGold = MaterialTheme.extendedColors.warning.copy(alpha = 0.14f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val c1 = Offset(size.width * 0.5f, size.height * 0.28f)
                val r1 = size.minDimension * 0.75f
                val b1 = Brush.radialGradient(listOf(glowPrimary, Color.Transparent), center = c1, radius = r1)
                val c2 = Offset(size.width * 0.85f, size.height * 0.12f)
                val r2 = size.minDimension * 0.5f
                val b2 = Brush.radialGradient(listOf(glowGold, Color.Transparent), center = c2, radius = r2)
                onDrawBehind {
                    drawCircle(brush = b1, radius = r1, center = c1)
                    drawCircle(brush = b2, radius = r2, center = c2)
                }
            }
            .padding(24.dp),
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

package com.kma.quiz_game.ui.screens.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import com.kma.quiz_game.data.remote.dto.ReviewAnswerRequest
import com.kma.quiz_game.ui.components.ChallengeOptionCard
import com.kma.quiz_game.ui.theme.extendedColors
import com.kma.quiz_game.ui.components.ChallengeOptionState
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.QuestionBubble
import com.kma.quiz_game.ui.components.SentenceBuilder
import com.kma.quiz_game.ui.components.SentenceStatus
import com.kma.quiz_game.ui.components.WordTile
import com.kma.quiz_game.ui.components.rememberOptionAudioPlayer
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ShapeXl

/** Kết quả server chấm cho một câu, đủ để tô màu đáp án và hiện lời giải thích. */
data class AnswerFeedback(
    val correct: Boolean,
    val correctOptionIds: List<String>,
    val explanation: String?,
)

/**
 * Câu trả lời đang được chọn cho một câu: một lựa chọn với SELECT/ASSIST, một trình tự ô từ với
 * ORDER. Dùng chung cho màn sửa lỗi và phiên ôn, để hai chỗ không bao giờ gửi lên hai dạng khác nhau.
 */
data class AnswerDraft(
    val selectedOptionId: String? = null,
    val placedIds: List<String> = emptyList(),
    /** Chữ tự gõ, chỉ dùng cho câu gõ từ. */
    val typed: String = "",
) {
    /** [isTyped]: câu này được trả lời bằng cách gõ từ, không phải bằng các lựa chọn của nó. */
    fun isComplete(question: ChallengeDto, isTyped: Boolean = false): Boolean = when {
        isTyped -> typed.isNotBlank()
        question.type == ChallengeTypeDto.ORDER -> placedIds.size == question.options.size
        else -> selectedOptionId != null
    }

    fun toRequest(question: ChallengeDto, isTyped: Boolean = false): ReviewAnswerRequest = when {
        isTyped -> ReviewAnswerRequest(question.id, typedText = typed.trim())
        question.type == ChallengeTypeDto.ORDER -> ReviewAnswerRequest(question.id, selectedOptionIds = placedIds)
        else -> ReviewAnswerRequest(question.id, selectedOptionId = selectedOptionId)
    }

    fun place(id: String): AnswerDraft = if (id in placedIds) this else copy(placedIds = placedIds + id)

    fun remove(id: String): AnswerDraft = copy(placedIds = placedIds - id)
}

/**
 * Thân một câu hỏi không đếm giờ: đoạn văn (nếu có), đề bài và mặt trả lời. Khi đã có [feedback],
 * mặt trả lời bị khoá và được tô màu: đáp án đúng màu xanh, lựa chọn sai màu đỏ.
 *
 * [prompt] thay cho dòng đề bài của câu SELECT, dùng cho câu nghe: đề bài ở đó viết sẵn từ cần nghe.
 */
@Composable
fun ReviewQuestionBody(
    question: ChallengeDto,
    draft: AnswerDraft,
    feedback: AnswerFeedback?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    onPlace: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
    prompt: (@Composable () -> Unit)? = null,
    bottomPadding: Dp = 16.dp,
) {
    val interactive = enabled && feedback == null
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        question.passage?.let { passage ->
            Text(
                text = passage.content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeXl)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(12.dp),
            )
        }
        when (question.type) {
            ChallengeTypeDto.ORDER -> {
                QuestionBubble(question = question.question, modifier = Modifier.fillMaxWidth())
                SentenceBuilder(
                    tiles = question.options.map { WordTile(id = it.id, text = it.text) },
                    placedIds = draft.placedIds,
                    status = when {
                        feedback == null -> SentenceStatus.OPEN
                        feedback.correct -> SentenceStatus.CORRECT
                        else -> SentenceStatus.WRONG
                    },
                    onPlace = { if (interactive) onPlace(it) },
                    onRemove = { if (interactive) onRemove(it) },
                )
            }

            ChallengeTypeDto.SELECT, ChallengeTypeDto.ASSIST -> {
                val audio = rememberOptionAudioPlayer(question.options.any { it.audioSrc != null })
                if (prompt != null) {
                    prompt()
                } else if (question.type == ChallengeTypeDto.ASSIST) {
                    QuestionBubble(question = question.question, modifier = Modifier.fillMaxWidth())
                } else {
                    Text(text = question.question, style = MaterialTheme.typography.headlineSmall)
                }
                question.options.forEachIndexed { index, option ->
                    ChallengeOptionCard(
                        text = option.text,
                        state = optionState(option.id, draft.selectedOptionId, feedback),
                        onClick = { if (interactive) onSelect(option.id) },
                        enabled = interactive,
                        imagePath = option.imageSrc,
                        onPlayAudio = option.audioSrc?.let { src -> { audio.play(option.text, src) } },
                        animationKey = "${question.id}:${option.id}",
                    )
                }
            }
        }
    }
}

/**
 * Dải dưới màn hình sau khi một câu đã được chấm: đúng hay sai, đáp án đúng của câu ghép từ, lời
 * giải thích, và nút đi tiếp.
 */
@Composable
fun FeedbackPanel(
    question: ChallengeDto,
    feedback: AnswerFeedback,
    continueLabel: String,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MaterialTheme.extendedColors
    val containerColor = if (feedback.correct) ext.successContainer else ext.errorContainer
    val contentColor = if (feedback.correct) ext.onSuccessContainer else ext.onErrorContainer
    val accentColor = if (feedback.correct) ext.success else ext.error
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = if (feedback.correct) "Chính xác!" else "Chưa đúng",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = accentColor,
        )
        if (!feedback.correct) {
            correctAnswerText(question, feedback)?.let { answer ->
                Text(
                    text = "Đáp án đúng: $answer",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
            }
        }
        feedback.explanation?.takeIf { it.isNotBlank() }?.let { explanation ->
            Text(text = explanation, style = MaterialTheme.typography.bodyMedium, color = contentColor)
        }
        Spacer(Modifier.height(4.dp))
        DuoButton(
            text = continueLabel,
            onClick = onContinue,
            variant = if (feedback.correct) DuoButtonVariant.Primary else DuoButtonVariant.Danger,
        )
    }
}

/** Đáp án đúng viết thành chữ: câu ghép từ theo đúng trình tự, hoặc nội dung lựa chọn đúng. */
internal fun correctAnswerText(question: ChallengeDto, feedback: AnswerFeedback): String? {
    val byId = question.options.associateBy { it.id }
    val texts = feedback.correctOptionIds.mapNotNull { byId[it]?.text }
    if (texts.isEmpty()) return null
    return if (question.type == ChallengeTypeDto.ORDER) texts.joinToString(" ") else texts.joinToString(", ")
}

private fun optionState(
    optionId: String,
    selectedOptionId: String?,
    feedback: AnswerFeedback?,
): ChallengeOptionState = when {
    feedback == null -> if (optionId == selectedOptionId) ChallengeOptionState.SELECTED else ChallengeOptionState.NONE
    optionId in feedback.correctOptionIds -> ChallengeOptionState.CORRECT
    optionId == selectedOptionId -> ChallengeOptionState.WRONG
    else -> ChallengeOptionState.NONE
}

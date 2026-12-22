package com.kma.quiz_game.ui.screens.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kma.quiz_game.data.remote.dto.TypingHintDto
import com.kma.quiz_game.data.speech.AndroidSpeechSpeaker
import com.kma.quiz_game.data.speech.SpeakerState
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.theme.Neutral500

/*
 * Hai cách hỏi khó hơn trắc nghiệm, dành cho thứ đã nhớ khá: nghe rồi chọn hình, và tự gõ.
 */

/**
 * Đề bài của câu nghe: đọc [word] một lần khi mở câu, và cái nút để nghe lại.
 *
 * Từ chỉ hiện thành chữ khi đã trả lời, khi người học xin xem (đang ở chỗ không nghe được), hoặc
 * khi máy không có giọng tiếng Anh -- lúc đó câu này trở lại là câu chọn hình bình thường.
 */
@Composable
internal fun ListenPrompt(word: String, writtenQuestion: String, answered: Boolean) {
    val context = LocalContext.current
    val speaker = remember { AndroidSpeechSpeaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.release() } }
    LaunchedEffect(speaker) { speaker.speak(word, word) }
    val speakerState by speaker.state.collectAsStateWithLifecycle()
    var revealed by rememberSaveable { mutableStateOf(false) }

    val silent = speakerState == SpeakerState.UNAVAILABLE
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (silent || revealed || answered) writtenQuestion else "Nghe và chọn hình đúng",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.fillMaxWidth(),
        )
        if (silent) {
            Text(
                text = "Máy chưa có giọng đọc tiếng Anh nên từ được hiện thành chữ.",
                style = MaterialTheme.typography.bodyMedium,
                color = Neutral500,
            )
        } else {
            DuoButton(
                text = "🔊 Nghe lại",
                onClick = { speaker.speak(word, word) },
                variant = DuoButtonVariant.Outline,
            )
            if (!revealed && !answered) {
                TextButton(onClick = { revealed = true }) { Text("Không nghe được? Hiện từ") }
            }
        }
    }
}

/** Câu tự gõ: câu có chỗ trống, các gợi ý của [hint], và ô để gõ. */
@Composable
internal fun TypedWordBody(
    question: String,
    hint: TypingHintDto,
    typed: String,
    feedback: AnswerFeedback?,
    enabled: Boolean,
    onType: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    // Bàn phím che mất lời giải thích nếu còn mở sau khi chấm.
    LaunchedEffect(feedback) { if (feedback != null) focus.clearFocus() }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Gõ phần còn thiếu", style = MaterialTheme.typography.titleMedium, color = Neutral500)
        Text(question, style = MaterialTheme.typography.headlineSmall)
        hintLines(hint).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        Text(
            text = spacedPattern(hint.pattern),
            style = MaterialTheme.typography.titleLarge,
            fontFamily = FontFamily.Monospace,
        )
        OutlinedTextField(
            value = typed,
            onValueChange = { onType(it.take(MAX_TYPED_LENGTH)) },
            readOnly = feedback != null || !enabled,
            isError = feedback?.correct == false,
            singleLine = true,
            label = { Text("Câu trả lời") },
            // Bàn phím không được viết hộ hay sửa hộ từ. `autoCorrectEnabled = false` chỉ là lời đề
            // nghị và Gboard vẫn sửa; kiểu Password thì bàn phím nào cũng tắt gợi ý. Chữ vẫn hiện
            // rõ, vì che chữ là việc của visualTransformation.
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun hintLines(hint: TypingHintDto): List<String> = listOfNotNull(
    hint.meaningVi.takeIf { it.isNotBlank() }?.let { "Nghĩa: $it" },
    hint.topic?.let { "Ngữ pháp: $it" },
    hint.fix?.let { "Sửa lại cho đúng: $it" },
)

/** Server từ chối câu trả lời dài hơn mức này. */
private const val MAX_TYPED_LENGTH = 100

/** `l___` viết thành `l _ _ _`: các gạch dưới liền nhau trông như một nét, không đếm được. */
internal fun spacedPattern(pattern: String): String = pattern.toList().joinToString(" ")

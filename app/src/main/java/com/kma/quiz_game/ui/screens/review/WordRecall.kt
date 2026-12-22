package com.kma.quiz_game.ui.screens.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kma.quiz_game.data.speech.AndroidSpeechSpeaker
import com.kma.quiz_game.data.speech.SpeakerState
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.theme.Neutral500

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

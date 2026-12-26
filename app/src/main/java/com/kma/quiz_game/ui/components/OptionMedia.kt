package com.kma.quiz_game.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageScope
import com.kma.quiz_game.data.remote.BUNDLED_IMAGE_DIR
import com.kma.quiz_game.data.remote.bundledImageAsset
import com.kma.quiz_game.data.remote.storageMediaUrl
import com.kma.quiz_game.data.speech.AndroidSpeechSpeaker
import com.kma.quiz_game.data.speech.SpeakerState
import com.kma.quiz_game.data.speech.SpeechSpeaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Ảnh của bộ từ vựng có kích thước 390x260. */
private const val OPTION_IMAGE_ASPECT_RATIO = 3f / 2f

/**
 * Các file ảnh mà bản build đóng kèm dưới [BUNDLED_IMAGE_DIR], liệt kê đúng một lần.
 *
 * Ảnh được đóng kèm vì Firebase phục vụ chúng từ us-east1, khoảng một giây mỗi ảnh tính từ Việt
 * Nam, mà một câu hỏi đang chạy đồng hồ thì không chờ được như thế. Ảnh nào bản build không có thì
 * vẫn tải từ Firebase.
 */
private object BundledImages {
    @Volatile
    private var names: Set<String>? = null

    fun contains(context: Context, asset: String): Boolean {
        val shipped = names
            ?: context.assets.list(BUNDLED_IMAGE_DIR).orEmpty().toHashSet().also { names = it }
        return asset.substringAfterLast('/') in shipped
    }
}

private val remoteLoading: @Composable SubcomposeAsyncImageScope.(AsyncImagePainter.State.Loading) -> Unit = {
    CircularProgressIndicator(
        strokeWidth = 2.dp,
        modifier = Modifier.align(Alignment.Center).size(24.dp),
    )
}

/**
 * Một đáp án vẽ ra bằng hình, dựng từ đường dẫn storage mà option của nó mang theo.
 *
 * Một ảnh đóng kèm thì giải mã trong một frame, nên nó không cần vòng xoay nào để mà nháy lên.
 * [fallback] thay cho một ảnh không tải được chút nào: một vòng đấu chạy trên đồng hồ, nên option
 * vẫn phải trả lời được.
 */
@Composable
fun OptionImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val asset = remember(path) {
        bundledImageAsset(path)?.takeIf { BundledImages.contains(context, it) }
    }
    SubcomposeAsyncImage(
        model = if (asset != null) "file:///android_asset/$asset" else storageMediaUrl(path),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        loading = remoteLoading.takeIf { asset == null },
        error = {
            Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                fallback()
            }
        },
        modifier = modifier.fillMaxWidth().aspectRatio(OPTION_IMAGE_ASPECT_RATIO),
    )
}

/**
 * Đọc từ của một option. Giọng đọc của máy đi trước vì nó không cần mạng; bản ghi âm trên Firebase
 * chỉ dùng khi máy không có giọng tiếng Anh.
 *
 * Mỗi màn hình một cái, và [rememberOptionAudioPlayer] giải phóng nó khi màn hình đi.
 */
class OptionAudioPlayer(
    private val scope: CoroutineScope,
    private val newSpeaker: () -> SpeechSpeaker,
    private val playRecording: (String) -> Unit,
) {
    private var speaker: SpeechSpeaker? = null
    private var waiting: Job? = null

    /** Dựng engine giọng nói trước khi cần: nó mất vài giây, mà trận đấu thì đang đếm giờ. */
    fun warmUp(): SpeechSpeaker = speaker ?: newSpeaker().also { speaker = it }

    fun play(word: String, recordingPath: String) {
        val speaker = warmUp()
        waiting?.cancel()
        waiting = scope.launch {
            when (speaker.state.first { it != SpeakerState.INITIALIZING }) {
                SpeakerState.READY -> speaker.speak(recordingPath, word)
                else -> playRecording(recordingPath)
            }
        }
    }

    fun release() {
        waiting?.cancel()
        speaker?.release()
        speaker = null
    }
}

/** Phát bản ghi âm từ Firebase. Bắt đầu một bản ghi là dừng bản trước đó. */
private class RecordingPlayer {
    private var player: MediaPlayer? = null

    fun play(path: String) {
        release()
        val next = MediaPlayer()
        next.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        next.setOnPreparedListener { it.start() }
        next.setOnCompletionListener { done -> if (player === done) release() }
        // Một bản ghi không chịu phát thì chẳng đáng một thông báo lỗi giữa một vòng đấu có đồng hồ.
        next.setOnErrorListener { failed, _, _ ->
            if (player === failed) release()
            true
        }
        try {
            next.setDataSource(storageMediaUrl(path))
            next.prepareAsync()
        } catch (_: Exception) {
            next.release()
            return
        }
        player = next
    }

    fun release() {
        player?.release()
        player = null
    }
}

/** [hasAudio]: câu đang hiện có loa để bấm. Phần lớn câu không có, và chúng không cần engine nào. */
@Composable
fun rememberOptionAudioPlayer(hasAudio: Boolean): OptionAudioPlayer {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recordings = remember { RecordingPlayer() }
    val player = remember {
        OptionAudioPlayer(
            scope = scope,
            newSpeaker = { AndroidSpeechSpeaker(context) },
            playRecording = recordings::play,
        )
    }
    LaunchedEffect(player, hasAudio) { if (hasAudio) player.warmUp() }
    DisposableEffect(player) {
        onDispose {
            player.release()
            recordings.release()
        }
    }
    return player
}

/**
 * Phát một từ. Là một vùng chạm riêng, nên nghe một option không bao giờ đồng thời chọn nó.
 *
 * 48dp vì đó là vùng chạm nhỏ nhất mà Material còn coi là với tới được, mà cái này lại nằm trong
 * một option người chơi đang cố *không* bấm vào. Phần hình icon vẫn ở 20dp, nên cái nút to lên mà
 * icon không ồn ào hơn.
 */
@Composable
fun SpeakerButton(onClick: () -> Unit, tint: Color, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        modifier = modifier
            .size(48.dp)
            .pressScale(pressed, targetScale = 0.90f),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = "Nghe phát âm",
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

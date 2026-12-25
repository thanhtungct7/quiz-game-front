package com.kma.quiz_game.ui.screens.duo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.extendedColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.remote.dto.DuoDifficulty
import com.kma.quiz_game.data.remote.dto.DuoPlayerDto
import com.kma.quiz_game.data.remote.dto.LearningStatsDto
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.dto.PvpStatsDto
import com.kma.quiz_game.data.remote.dto.DuoSettingsDto
import com.kma.quiz_game.data.repository.ConnectionState
import com.kma.quiz_game.data.repository.DuoPhase
import com.kma.quiz_game.data.repository.DuoRepository
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.components.duo.DuoStatsCard
import com.kma.quiz_game.ui.components.duo.InitialsAvatar
import com.kma.quiz_game.ui.screens.profile.PublicProfileSheet
import com.kma.quiz_game.ui.components.duo.RoomCodeCard
import com.kma.quiz_game.ui.components.game.EnergyPips
import com.kma.quiz_game.ui.components.game.TierBadge
import com.kma.quiz_game.ui.components.duo.toUserMessage
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500

/**
 * Phòng chờ PvP: rating của bạn, đường vào một match, và các trạng thái chờ theo sau đó.
 *
 * Việc xếp hàng và phòng chờ của phòng bạn bè được vẽ ở đây chứ không trên route riêng của chúng --
 * chúng là cùng một màn hình với các nút được đổi ra, và giữ chúng ở đây nghĩa là việc huỷ không
 * bao giờ phải tháo một back stack.
 */
@Composable
fun DuoHomeScreen(
    onMatchStarting: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenClasses: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenLoadout: () -> Unit,
    onOpenInventory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: DuoHomeViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()
    val session = state.session
    // Đối thủ mà card của họ đang mở, hoặc null. Là state của màn hình, nên nó chết cùng màn hình.
    var openedOpponent by remember { mutableStateOf<DuoPlayerDto?>(null) }

    openedOpponent?.let { opponent ->
        PublicProfileSheet(
            userId = opponent.id,
            onDismiss = { openedOpponent = null },
            seed = opponent.asProfileSeed(),
        )
    }

    // Chính socket, không phải một cú bấm nút, mới quyết định khi nào một match tồn tại.
    LaunchedEffect(session.phase) {
        if (session.isInMatch) onMatchStarting()
    }

    // Chạy lại mỗi lần vào lại tab, và đó là thứ giữ cho rating, thanh năng lượng cùng bảng xếp
    // hạng là mới sau một match thay vì hiện những giá trị chúng có từ trước đó.
    LaunchedEffect(Unit) {
        viewModel.refreshStats()
        viewModel.refreshProfile()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Đấu 1 vs 1",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))

        PlayerCard(state)
        Spacer(Modifier.height(10.dp))

        EnergyPips(state.profile?.energy)
        Spacer(Modifier.height(12.dp))

        DuoStatsCard(state.stats)
        Spacer(Modifier.height(12.dp))

        GameEntryRow(
            onOpenClasses = onOpenClasses,
            onOpenSkills = onOpenSkills,
            onOpenLoadout = onOpenLoadout,
            onOpenInventory = onOpenInventory,
        )
        Spacer(Modifier.height(14.dp))

        ConnectionNotice(session.connection, onRetry = viewModel::reconnect)

        when (session.phase) {
            DuoPhase.QUEUEING -> QueueingPanel(
                position = session.queuePosition,
                waitedSeconds = session.queueWaitedSeconds,
                onCancel = viewModel::cancelQueue,
            )

            DuoPhase.ROOM_WAITING -> RoomLobbyPanel(
                roomCode = session.roomCode.orEmpty(),
                opponent = session.opponent,
                isHost = session.isHost,
                onStart = viewModel::startMatch,
                onLeave = viewModel::leaveRoom,
                onOpenOpponent = { openedOpponent = it },
            )

            else -> LobbyActions(
                settingsSummary = state.settings.summary(),
                onFindMatch = viewModel::findMatch,
                onCreateRoom = viewModel::createRoomChecked,
                onJoinRoom = viewModel::openJoinDialog,
                onOpenSettings = viewModel::openSettings,
                onOpenHistory = onOpenHistory,
            )
        }

        val errorText = session.lastError?.toUserMessage() ?: state.errorMessage
        if (errorText != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = Rose500,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = viewModel::dismissError) { Text("Đã hiểu") }
        }

        if (state.showOutOfEnergy) {
            OutOfEnergyDialog(onDismiss = viewModel::dismissOutOfEnergy)
        }

        if (session.queueTimedOut) {
            QueueTimeoutDialog(onDismiss = viewModel::dismissError, onRetry = {
                viewModel.dismissError()
                viewModel.findMatch()
            })
        }
    }

    if (state.showSettingsSheet) {
        MatchSettingsSheet(
            settings = state.settings,
            onChange = viewModel::updateSettings,
            onDismiss = viewModel::closeSettings,
        )
    }

    if (state.showJoinDialog) {
        JoinRoomDialog(state = state, viewModel = viewModel)
    }
}

@Composable
private fun ConnectionNotice(connection: ConnectionState, onRetry: () -> Unit) {
    val text = when (connection) {
        ConnectionState.CONNECTING -> "Đang kết nối máy chủ…"
        ConnectionState.RECONNECTING -> "Mất kết nối. Đang thử lại…"
        ConnectionState.DISCONNECTED -> "Chưa kết nối được tới máy chủ."
        ConnectionState.CONNECTED -> null
    } ?: return

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 12.dp)) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = Orange400)
        // Socket bỏ cuộc sau các lần thử lại của nó, nên không có đoạn này thì cách duy nhất để
        // lên mạng lại là rời tab rồi quay vào.
        if (connection == ConnectionState.DISCONNECTED) {
            val haptic = LocalHapticFeedback.current
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRetry()
            }) { Text("Kết nối lại") }
        }
    }
}

@Composable
private fun LobbyActions(
    settingsSummary: String,
    onFindMatch: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        DuoButton(text = "Tìm trận", onClick = onFindMatch, variant = DuoButtonVariant.Primary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            DuoButton(
                text = "Tạo phòng",
                onClick = onCreateRoom,
                variant = DuoButtonVariant.Secondary,
                modifier = Modifier.weight(1f),
            )
            DuoButton(
                text = "Nhập mã",
                onClick = onJoinRoom,
                variant = DuoButtonVariant.Outline,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val haptic = LocalHapticFeedback.current
            val settingsIx = remember { MutableInteractionSource() }
            val settingsPressed by settingsIx.collectIsPressedAsState()
            val historyIx = remember { MutableInteractionSource() }
            val historyPressed by historyIx.collectIsPressedAsState()
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSettings()
                },
                interactionSource = settingsIx,
                modifier = Modifier.pressScale(settingsPressed, targetScale = 0.94f),
            ) {
                Text(text = "Thể thức: $settingsSummary", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenHistory()
                },
                interactionSource = historyIx,
                modifier = Modifier.pressScale(historyPressed, targetScale = 0.94f),
            ) {
                Text(text = "Lịch sử đấu", color = MaterialTheme.extendedColors.info)
            }
        }
    }
}

@Composable
private fun QueueingPanel(position: Int, waitedSeconds: Int, onCancel: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(text = "Đang tìm đối thủ…", style = MaterialTheme.typography.titleMedium)
        Text(
            text = if (position > 0) "Vị trí $position · đã chờ ${waitedSeconds}s" else "Đã chờ ${waitedSeconds}s",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        // Cái dải nới rộng thêm 50 Elo mỗi 5 giây, nên chờ thì thực sự có ích.
        Text(
            text = "Càng chờ lâu, khoảng chênh lệch trình độ càng được nới rộng.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        var cancelling by remember { mutableStateOf(false) }
        LaunchedEffect(cancelling) {
            if (cancelling) {
                kotlinx.coroutines.delay(3_000)
                cancelling = false
            }
        }
        DuoButton(
            text = if (cancelling) "Đang huỷ…" else "Huỷ",
            onClick = {
                cancelling = true
                onCancel()
            },
            isLoading = cancelling,
            variant = DuoButtonVariant.DangerOutline,
        )
    }
}

/**
 * Phòng bạn bè, khi đã có một mã.
 *
 * Đối thủ được vẽ ra bằng card đầy đủ của họ chứ không phải một cái tên: rank và level mới là thứ
 * nói cho một người chơi biết người bạn vừa bước vào có sắp nghiền nát họ hay không, và đây là
 * khoảnh khắc cuối cùng trước khi match bắt đầu còn thấy được điều đó.
 */
@Composable
private fun RoomLobbyPanel(
    roomCode: String,
    opponent: DuoPlayerDto?,
    isHost: Boolean,
    onStart: () -> Unit,
    onLeave: () -> Unit,
    onOpenOpponent: (DuoPlayerDto) -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        RoomCodeCard(roomCode)
        Spacer(Modifier.height(16.dp))

        if (opponent == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Đang chờ người thứ hai…",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                // Khoảnh khắc cuối cùng trước khi match bắt đầu còn tra cứu được đối thủ.
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .tactileClickable(targetScale = 0.96f) { onOpenOpponent(opponent) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                InitialsAvatar(
                    userId = opponent.id,
                    username = opponent.username ?: "Đối thủ",
                    size = 36.dp,
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "${opponent.username ?: "Đối thủ"} đã vào phòng",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TierBadge(tier = opponent.tier, compact = true)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Cấp ${opponent.level} · ${opponent.rating} điểm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        if (isHost) {
            DuoButton(
                text = "Bắt đầu",
                onClick = onStart,
                variant = DuoButtonVariant.Primary,
                enabled = opponent != null,
            )
        } else {
            Text(
                text = "Chờ chủ phòng bắt đầu trận.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        DuoButton(text = "Rời phòng", onClick = onLeave, variant = DuoButtonVariant.DangerOutline)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchSettingsSheet(
    settings: DuoSettingsDto,
    onChange: (DuoSettingsDto) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text(text = "Thể thức trận", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            // Cái luật làm một người chơi quay lại bất ngờ nhất, nói một lần và nói thẳng.
            Text(
                text = "Hai bên chạy song song: trả lời xong là sang câu tiếp, không phải chờ " +
                    "đối thủ. Đúng thì chém ngay, sai thì mất chuỗi và câu đó bị đẩy xuống cuối " +
                    "để làm lại. Hết máu hoặc xong sạch bộ câu trước là kết thúc.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            // Ghép cặp ngẫu nhiên so thiết lập theo kiểu bằng nhau tuyệt đối, nên đây là một sự
            // đánh đổi thật.
            Text(
                text = "Ghép trận ngẫu nhiên chỉ ghép hai người chọn thể thức giống hệt nhau. " +
                    "Đổi thông số ở đây sẽ khiến bạn khó tìm được đối thủ hơn.",
                style = MaterialTheme.typography.bodyMedium,
                color = Orange400,
            )
            Spacer(Modifier.height(20.dp))

            Text("Số câu mỗi bộ: ${settings.questionCount}", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = settings.questionCount.toFloat(),
                onValueChange = { onChange(settings.copy(questionCount = it.toInt())) },
                valueRange = DuoSettingsDto.MIN_QUESTION_COUNT.toFloat()..DuoSettingsDto.MAX_QUESTION_COUNT.toFloat(),
                steps = DuoSettingsDto.MAX_QUESTION_COUNT - DuoSettingsDto.MIN_QUESTION_COUNT - 1,
            )

            Spacer(Modifier.height(12.dp))
            // Không còn là một hạn chót nữa: không gì cắt ngang một người chơi giữa câu hỏi. Đây
            // là cái mốc mà một câu trả lời đúng được chấm theo, nên con số nhỏ hơn làm tốc độ có
            // giá hơn.
            Text(
                "Mốc tính tốc độ: ${settings.timePerQuestion}s",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Trả lời trong mốc này thì đòn nặng nhất; chậm hơn vẫn tính đúng, chỉ nhẹ đòn.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = settings.timePerQuestion.toFloat(),
                onValueChange = { onChange(settings.copy(timePerQuestion = it.toInt())) },
                valueRange = DuoSettingsDto.MIN_TIME_PER_QUESTION.toFloat()..DuoSettingsDto.MAX_TIME_PER_QUESTION.toFloat(),
            )

            Spacer(Modifier.height(16.dp))
            Text("Độ khó", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DifficultyChip("Bất kỳ", settings.difficulty == null) { onChange(settings.copy(difficulty = null)) }
                DuoDifficulty.entries.forEach { level ->
                    DifficultyChip(level.label(), settings.difficulty == level) {
                        onChange(settings.copy(difficulty = level))
                    }
                }
            }
        }
    }
}

@Composable
private fun DifficultyChip(label: String, selected: Boolean, onClick: () -> Unit) {
    DuoButton(
        text = label,
        onClick = onClick,
        variant = if (selected) DuoButtonVariant.Primary else DuoButtonVariant.Outline,
        size = com.kma.quiz_game.ui.components.DuoButtonSize.Small,
        fullWidth = false,
    )
}

@Composable
private fun JoinRoomDialog(state: DuoHomeUiState, viewModel: DuoHomeViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::closeJoinDialog,
        title = { Text("Vào phòng của bạn bè") },
        text = {
            Column {
                OutlinedTextField(
                    value = state.roomCodeInput,
                    onValueChange = viewModel::updateRoomCode,
                    label = { Text("Mã phòng") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 6.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                when {
                    state.isPreviewingRoom -> Text("Đang kiểm tra phòng…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.joinErrorMessage != null -> Text(state.joinErrorMessage, color = Rose500)
                    state.roomPreview != null -> Text(
                        text = "Phòng của ${state.roomPreview.host.username ?: "người chơi"} · " +
                            "${state.roomPreview.settings.questionCount} câu · " +
                            "mốc ${state.roomPreview.settings.timePerQuestion}s",
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    else -> Text(
                        text = "Nhập ${DuoRepository.ROOM_CODE_LENGTH} ký tự chủ phòng đọc cho bạn.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::confirmJoinRoom, enabled = state.canJoinRoom) {
                Text("Vào phòng")
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::closeJoinDialog) { Text("Huỷ") }
        },
    )
}

@Composable
private fun QueueTimeoutDialog(onDismiss: () -> Unit, onRetry: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Không tìm được đối thủ") },
        text = {
            Text(
                "Đã chờ hết thời gian mà chưa có ai cùng thể thức. Thử lại, hoặc rủ bạn bè " +
                    "vào phòng riêng.",
            )
        },
        confirmButton = { TextButton(onClick = onRetry) { Text("Tìm lại") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
    )
}

private fun DuoDifficulty.label(): String = when (this) {
    DuoDifficulty.EASY -> "Dễ"
    DuoDifficulty.MEDIUM -> "Vừa"
    DuoDifficulty.HARD -> "Khó"
}

private fun DuoSettingsDto.summary(): String {
    val level = difficulty?.label() ?: "Bất kỳ"
    return "$questionCount câu · mốc ${timePerQuestion}s · $level"
}

/**
 * Người chơi là ai, nói theo đúng cách mà một đối thủ thấy họ: rank, level, chuỗi ngày.
 *
 * Cố ý đặt trên card Elo. Rating là một con số chỉ có ý nghĩa khi đặt cạnh một rating khác; còn
 * bậc rank là phiên bản của nó mà một người chơi giữ được trong đầu.
 */
@Composable
private fun PlayerCard(state: DuoHomeUiState) {
    val me = state.session.me
    val profile = state.profile
    val ext = MaterialTheme.extendedColors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InitialsAvatar(
            userId = me?.id ?: "me",
            username = me?.username ?: "Bạn",
            size = 48.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = me?.username ?: "Bạn",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(ShapeFull)
                        .background(ext.warningContainer)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = null,
                        tint = ext.warning,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "${profile?.gold ?: 0}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.warning,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TierBadge(tier = me?.tier.orEmpty())
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Cấp ${profile?.level ?: me?.level ?: 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val streak = profile?.dayStreak ?: me?.dayStreak ?: 0
            if (streak > 0) {
                Text(
                    text = "🔥 $streak ngày liên tiếp · khởi đầu mạnh hơn",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.warning,
                )
            }
            state.season?.let { season ->
                Text(
                    text = "${season.name} · ${season.rating} điểm" +
                        (season.ratingToNextTier?.let { " · còn $it điểm lên hạng" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Bốn màn hình quyết định một người chơi đánh nhau thế nào, dùng icon vector đồng bộ. */
@Composable
private fun GameEntryRow(
    onOpenClasses: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenLoadout: () -> Unit,
    onOpenInventory: () -> Unit,
) {
    val ext = MaterialTheme.extendedColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GameEntry(Icons.Rounded.Shield, "Lớp", ext.info, ext.infoContainer, onOpenClasses, Modifier.weight(1f))
        GameEntry(Icons.Rounded.AccountTree, "Kỹ năng", ext.success, ext.successContainer, onOpenSkills, Modifier.weight(1f))
        GameEntry(Icons.Rounded.AutoAwesome, "Gắn KN", ext.premium, ext.premiumContainer, onOpenLoadout, Modifier.weight(1f))
        GameEntry(Icons.Rounded.Backpack, "Đồ", ext.warning, ext.warningContainer, onOpenInventory, Modifier.weight(1f))
    }
}

@Composable
private fun GameEntry(
    icon: ImageVector,
    label: String,
    tint: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = if (pressed) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (pressed) 1.5.dp else 1.dp,
            color = if (pressed) tint.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        ),
        modifier = modifier.pressScale(pressed, targetScale = 0.92f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Hộp thoại hết năng lượng.
 *
 * Nó tồn tại để gọi tên đường ra. Năng lượng nhỏ giọt về ở mức một điểm mỗi ba mươi phút, nhưng
 * một lesson thì cho hai điểm ngay lập tức -- nên hành động chính ở đây là đi học, còn việc chờ
 * thì là phương án dự phòng chứ không phải thông điệp.
 */
@Composable
private fun OutOfEnergyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hết lượt chơi") },
        text = {
            Text(
                "Mỗi trận tốn 1 lượt. Lượt tự hồi 1 điểm mỗi 30 phút — nhưng học xong một bài " +
                    "được thẳng 2 lượt, nhanh hơn nhiều.",
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đã hiểu") } },
    )
}

/**
 * Những gì phòng chờ đã biết về người chơi vừa bước vào, ở dạng mà card profile vẽ. Mọi thứ khác
 * giữ giá trị mặc định cho tới khi card đầy đủ về tới một lát sau.
 */
private fun DuoPlayerDto.asProfileSeed() = PublicProfileDto(
    id = id,
    username = username,
    avatarUrl = avatarUrl,
    level = level,
    classCode = classCode,
    dayStreak = dayStreak,
    pvp = PvpStatsDto(rating = rating, tier = tier),
    learning = LearningStatsDto(),
)

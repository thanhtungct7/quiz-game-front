package com.kma.quiz_game.ui.screens.duo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.remote.dto.DuoDifficulty
import com.kma.quiz_game.data.remote.dto.DuoPlayerDto
import com.kma.quiz_game.data.remote.dto.EnergyDto
import com.kma.quiz_game.data.remote.dto.LearningStatsDto
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.dto.PvpStatsDto
import com.kma.quiz_game.data.remote.dto.DuoSettingsDto
import com.kma.quiz_game.data.repository.ConnectionState
import com.kma.quiz_game.data.repository.DuoPhase
import com.kma.quiz_game.data.repository.DuoRepository
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonSize
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.MotionDuration
import com.kma.quiz_game.ui.components.TactileIconButton
import com.kma.quiz_game.ui.components.duo.InitialsAvatar
import com.kma.quiz_game.ui.components.duo.RoomCodeCard
import com.kma.quiz_game.ui.components.duo.toUserMessage
import com.kma.quiz_game.ui.components.game.TierBadge
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.screens.profile.PublicProfileSheet
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.Sky500
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * Phòng chờ PvP: gộp gọn thông tin hạng & thống kê, đưa cụm tìm trận lên trung tâm màn hình
 * và đặt lối tắt chuẩn bị trước trận ở dưới cùng để không chắn mạch hành động chính.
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
    var openedOpponent by remember { mutableStateOf<DuoPlayerDto?>(null) }
    var showEnergyInfo by remember { mutableStateOf(false) }

    openedOpponent?.let { opponent ->
        PublicProfileSheet(
            userId = opponent.id,
            onDismiss = { openedOpponent = null },
            seed = opponent.asProfileSeed(),
        )
    }

    LaunchedEffect(session.phase) {
        if (session.isInMatch) onMatchStarting()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStats()
        viewModel.refreshProfile()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.info)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuoHeader(
            energy = state.profile?.energy,
            onEnergyClick = { showEnergyInfo = true },
            onOpenHistory = onOpenHistory,
        )
        Spacer(Modifier.height(14.dp))

        RankSummaryCard(state)
        Spacer(Modifier.height(16.dp))

        ConnectionNotice(session.connection, onRetry = viewModel::reconnect)

        val lobbyPhase = when (session.phase) {
            DuoPhase.QUEUEING -> DuoPhase.QUEUEING
            DuoPhase.ROOM_WAITING -> DuoPhase.ROOM_WAITING
            else -> DuoPhase.IDLE
        }
        AnimatedContent(
            targetState = lobbyPhase,
            transitionSpec = {
                val easing = MotionDuration.EmphasizedDecelerate
                (fadeIn(tween(170, easing = easing)) +
                    scaleIn(tween(170, easing = easing), initialScale = 0.97f))
                    .togetherWith(fadeOut(tween(110, easing = easing)))
                    .using(null)
            },
            label = "duoLobbyPhase",
            modifier = Modifier.fillMaxWidth(),
        ) { phase ->
            when (phase) {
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
                )
            }
        }

        val errorText = session.lastError?.toUserMessage() ?: state.errorMessage
        if (errorText != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = Rose500,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = viewModel::dismissError) { Text("Đã hiểu") }
        }

        Spacer(Modifier.height(22.dp))
        PrepSection(
            onOpenClasses = onOpenClasses,
            onOpenSkills = onOpenSkills,
            onOpenLoadout = onOpenLoadout,
            onOpenInventory = onOpenInventory,
        )
        Spacer(Modifier.height(12.dp))
    }

    if (showEnergyInfo) {
        EnergyInfoDialog(
            energy = state.profile?.energy,
            onDismiss = { showEnergyInfo = false },
        )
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

/** Header 1 hàng gọn, chịu được Font Scale 1.3x: tiêu đề trái, pill lượt đấu + lịch sử phải. */
@Composable
private fun DuoHeader(
    energy: EnergyDto?,
    onEnergyClick: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val current = energy?.current ?: 0
    val maximum = (energy?.maximum ?: 5).coerceAtLeast(1)
    val energyTint = if (current > 0) Sky500 else Rose500
    val energyIx = remember { MutableInteractionSource() }
    val energyPressed by energyIx.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Đấu 1 vs 1",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onEnergyClick()
            },
            interactionSource = energyIx,
            shape = ShapeFull,
            color = energyTint.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, energyTint.copy(alpha = 0.35f)),
            modifier = Modifier.pressScale(energyPressed, targetScale = 0.93f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Lượt đấu",
                    tint = energyTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "$current/$maximum",
                    style = MaterialTheme.typography.labelLarge,
                    color = energyTint,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
        TactileIconButton(onClick = onOpenHistory) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = "Lịch sử đấu",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Thẻ gộp thông tin người chơi + điểm xếp hạng + 3 cột số liệu thoáng. */
@Composable
private fun RankSummaryCard(state: DuoHomeUiState) {
    val me = state.session.me
    val profile = state.profile
    val stats = state.stats
    val ext = MaterialTheme.extendedColors
    val rating = stats?.rating ?: state.season?.rating ?: DEFAULT_RATING
    val shadowDepth = 3.dp

    Box(modifier = Modifier.fillMaxWidth().padding(bottom = shadowDepth)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(ShapeXl)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        )
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = ShapeXl,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InitialsAvatar(
                        userId = me?.id ?: "me",
                        username = me?.username ?: "Bạn",
                        size = 48.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = me?.username ?: "Bạn",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(ShapeFull)
                                    .background(ext.warningContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = null,
                                    tint = ext.warning,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${profile?.gold ?: 0}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.warning,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TierBadge(tier = me?.tier.orEmpty(), compact = true)
                            Text(
                                text = "Cấp ${profile?.level ?: me?.level ?: 1} · $rating điểm",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        val progressLine = state.season?.let { season ->
                            season.ratingToNextTier?.let { "${season.name} · còn $it điểm lên hạng" }
                                ?: season.name
                        }
                        if (progressLine != null) {
                            Text(
                                text = progressLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    SummaryStatCell("Thắng", "${stats?.wins ?: 0}", Green500)
                    SummaryStatCell("Tỉ lệ thắng", "${stats?.winRate ?: 0.0}%", Sky500)
                    SummaryStatCell("Chuỗi thắng", "${stats?.currentStreak ?: 0}", Orange400)
                }

                if ((stats?.matchesPlayed ?: 0) > 0 && stats != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tổng ${stats.matchesPlayed} trận · ${stats.losses} thua · ${stats.draws} hoà",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        if (connection == ConnectionState.DISCONNECTED) {
            val haptic = LocalHapticFeedback.current
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRetry()
            }) { Text("Kết nối lại") }
        }
    }
}

/** Cụm hành động chính ngay trung tâm: thanh chọn thể thức rõ ràng + Tìm trận + Tạo phòng / Nhập mã. */
@Composable
private fun LobbyActions(
    settingsSummary: String,
    onFindMatch: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val settingsIx = remember { MutableInteractionSource() }
    val settingsPressed by settingsIx.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenSettings()
            },
            interactionSource = settingsIx,
            shape = RoundedCornerShape(14.dp),
            color = if (settingsPressed) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(settingsPressed, targetScale = 0.98f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Thể thức: $settingsSummary",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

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
    }
}

/** Lưới 2×2 gọn (icon tròn trái + chữ 1 dòng phải): không cắt chữ kể cả ở Font Scale 1.3x. */
@Composable
private fun PrepSection(
    onOpenClasses: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenLoadout: () -> Unit,
    onOpenInventory: () -> Unit,
) {
    val ext = MaterialTheme.extendedColors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Chuẩn bị trước trận",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            PrepTile(Icons.Rounded.Shield, "Trường phái", ext.info, onOpenClasses, Modifier.weight(1f))
            PrepTile(Icons.Rounded.AccountTree, "Kỹ năng", ext.success, onOpenSkills, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            PrepTile(Icons.Rounded.AutoAwesome, "Bộ kỹ năng", ext.premium, onOpenLoadout, Modifier.weight(1f))
            PrepTile(Icons.Rounded.Backpack, "Trang bị", ext.warning, onOpenInventory, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PrepTile(
    icon: ImageVector,
    label: String,
    tint: Color,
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
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (pressed) 1.5.dp else 1.dp,
            color = if (pressed) tint.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier.pressScale(pressed, targetScale = 0.96f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QueueingPanel(position: Int, waitedSeconds: Int, onCancel: () -> Unit) {
    Surface(
        shape = ShapeXl,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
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
}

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
            Text(
                text = "Hai bên chạy song song: trả lời xong là sang câu tiếp, không phải chờ " +
                    "đối thủ. Đúng thì chém ngay, sai thì mất chuỗi và câu đó bị đẩy xuống cuối " +
                    "để làm lại. Hết máu hoặc xong sạch bộ câu trước là kết thúc.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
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
        size = DuoButtonSize.Small,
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
private fun EnergyInfoDialog(energy: EnergyDto?, onDismiss: () -> Unit) {
    val current = energy?.current ?: 0
    val maximum = (energy?.maximum ?: 5).coerceAtLeast(1)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lượt đấu ($current/$maximum)") },
        text = {
            Text(
                "Mỗi trận đấu tốn 1 lượt. Lượt tự hồi 1 điểm mỗi 30 phút — học xong một bài " +
                    "sẽ được nhận ngay 2 lượt.",
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đã hiểu") } },
    )
}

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

private const val DEFAULT_RATING = 1000

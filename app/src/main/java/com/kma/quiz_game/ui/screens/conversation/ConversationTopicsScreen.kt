package com.kma.quiz_game.ui.screens.conversation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.remote.dto.ScenarioDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.TactileIconButton
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.Sky500
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors
import kotlinx.coroutines.delay

/** Các tình huống thường ngày để luyện hội thoại trong đó, nhóm theo chủ đề. */
@Composable
fun ConversationTopicsScreen(
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onStarted: (sessionId: String) -> Unit,
) {
    val viewModel: ConversationTopicsViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()

    var slideSettled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(280)
        slideSettled = true
    }

    LaunchedEffect(state.startedSessionId) {
        val sessionId = state.startedSessionId ?: return@LaunchedEffect
        viewModel.consumeStarted()
        onStarted(sessionId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.info),
    ) {
        ConversationTopBar(
            title = "Luyện hội thoại",
            subtitle = "Chọn tình huống để nói cùng AI",
            onBack = onBack,
            actions = {
                TactileIconButton(onClick = onOpenHistory) {
                    Icon(Icons.Filled.History, contentDescription = "Lịch sử hội thoại")
                }
            },
        )

        when {
            state.scenarios.isEmpty() && (state.isLoading || !slideSettled) ->
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

            state.scenarios.isEmpty() -> CenteredMessage(
                message = state.errorMessage ?: "Chưa có chủ đề nào.",
                actionLabel = "Thử lại",
                onAction = viewModel::load,
            )

            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                state.groups.forEach { (category, scenarios) ->
                    val (catIcon, catTint) = categoryStyle(category)
                    item(key = "group-$category") {
                        ScenarioGroup(
                            category = category,
                            scenarios = scenarios,
                            icon = catIcon,
                            tint = catTint,
                            onSelect = viewModel::select,
                        )
                    }
                }
            }
        }
    }

    state.selected?.let { scenario ->
        ScenarioBriefDialog(
            scenario = scenario,
            isStarting = state.isStarting,
            errorMessage = state.startErrorMessage,
            onStart = viewModel::start,
            onDismiss = viewModel::dismissSelection,
        )
    }
}

/** Một nhóm chủ đề: tiêu đề chữ sạch + 1 thẻ trắng/tối bo góc gộp các tình huống bên trong. */
@Composable
private fun ScenarioGroup(
    category: String,
    scenarios: List<ScenarioDto>,
    icon: ImageVector,
    tint: Color,
    onSelect: (ScenarioDto) -> Unit,
) {
    val shadowDepth = 3.dp
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = category,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    scenarios.forEachIndexed { index, scenario ->
                        ScenarioRow(
                            scenario = scenario,
                            icon = icon,
                            tint = tint,
                            onClick = { onSelect(scenario) },
                        )
                        if (index < scenarios.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                modifier = Modifier.padding(start = 68.dp, end = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioRow(
    scenario: ScenarioDto,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (pressed) MaterialTheme.colorScheme.surfaceContainerHigh
                else Color.Transparent,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .pressScale(pressed, targetScale = 0.985f)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = scenario.titleVi,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                levelLabel(scenario.suggestedLevels)?.let { level ->
                    Text(
                        text = level,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = scenario.goalVi ?: "Trò chuyện tự nhiên về cuộc sống hằng ngày.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Chỉ xoay vòng đúng 4 màu chủ đạo của app (không dùng cầu vồng rời rạc). */
private fun categoryStyle(category: String): Pair<ImageVector, Color> {
    val lower = category.lowercase()
    return when {
        "ăn" in lower || "nhà hàng" in lower || "cà phê" in lower ->
            Icons.Rounded.Restaurant to Orange400
        "đi lại" in lower || "giao thông" in lower || "xe" in lower ->
            Icons.Rounded.DirectionsBus to Sky500
        "mua" in lower || "cửa hàng" in lower ->
            Icons.Rounded.ShoppingBag to Green500
        "du lịch" in lower || "sân bay" in lower || "khách sạn" in lower ->
            Icons.Rounded.Flight to Sky500
        "sức khỏe" in lower || "bệnh" in lower || "y tế" in lower ->
            Icons.Rounded.LocalHospital to Orange400
        "làm quen" in lower || "bạn" in lower || "giao tiếp" in lower ->
            Icons.Rounded.WavingHand to Indigo500
        "công việc" in lower || "phỏng vấn" in lower || "văn phòng" in lower ->
            Icons.Rounded.Work to Indigo500
        else -> Icons.Rounded.Forum to Green500
    }
}

@Composable
internal fun LevelChip(label: String, tint: Color = MaterialTheme.extendedColors.info) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        contentColor = tint,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** Cuộc hội thoại sẽ là gì, trước khi nó bắt đầu và bị tính vào hạn mức hôm nay. */
@Composable
private fun ScenarioBriefDialog(
    scenario: ScenarioDto,
    isStarting: Boolean,
    errorMessage: String?,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(scenario.titleVi) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ScenarioBrief(scenario)
                Text(
                    text = "Tối đa ${scenario.maxTurns} lượt nói.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                errorMessage?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (isStarting) {
                CircularProgressIndicator(modifier = Modifier.padding(8.dp))
            } else {
                TextButton(onClick = onStart) { Text("Bắt đầu") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isStarting) { Text("Để sau") }
        },
    )
}

/** Bối cảnh, hai vai, mục tiêu và một vài câu để dựa vào. Dùng chung với màn hình chat. */
@Composable
internal fun ScenarioBrief(scenario: ScenarioDto) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BriefRow(label = "Bối cảnh", value = scenario.setting)
        BriefRow(label = "AI đóng vai", value = scenario.aiRole)
        BriefRow(label = "Bạn là", value = scenario.userRole)
        scenario.goalVi?.let { BriefRow(label = "Mục tiêu", value = it) }
        if (scenario.usefulPhrases.isNotEmpty()) {
            BriefRow(label = "Mẫu câu", value = scenario.usefulPhrases.joinToString("\n") { "• $it" })
        }
    }
}

@Composable
private fun BriefRow(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun ConversationTopBar(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TactileIconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        actions()
    }
}

@Composable
internal fun CenteredMessage(message: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Text(text = message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            if (actionLabel != null) DuoButton(text = actionLabel, onClick = onAction, fullWidth = false)
        }
    }
}

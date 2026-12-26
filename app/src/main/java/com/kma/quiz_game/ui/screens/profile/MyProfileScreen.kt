package com.kma.quiz_game.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.AvatarImage
import com.kma.quiz_game.data.local.ThemeMode
import com.kma.quiz_game.data.remote.dto.AchievementCategory
import com.kma.quiz_game.data.remote.dto.ItemDto
import com.kma.quiz_game.data.remote.dto.SelfProfileDto
import com.kma.quiz_game.ui.AppViewModelFactory
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.MotionDuration
import com.kma.quiz_game.ui.components.SegmentedTabRow
import com.kma.quiz_game.ui.components.game.ItemIcon
import com.kma.quiz_game.ui.components.game.rarityColor
import com.kma.quiz_game.ui.components.game.rarityLabel
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.components.profile.AchievementBadge
import com.kma.quiz_game.ui.components.profile.AchievementProgressRow
import com.kma.quiz_game.ui.components.profile.CombatBreakdownSheet
import com.kma.quiz_game.ui.components.profile.LearningStatsBlock
import com.kma.quiz_game.ui.components.profile.PvpStatsBlock
import com.kma.quiz_game.ui.components.profile.RpgIdentityCard
import com.kma.quiz_game.ui.components.profile.SkillRadarChart
import com.kma.quiz_game.ui.components.profile.StatCellData
import com.kma.quiz_game.ui.components.profile.StatRow
import com.kma.quiz_game.ui.components.profile.categoryLabel
import com.kma.quiz_game.ui.components.profile.defaultRadarAxes
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.Sky500
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors
import kotlinx.coroutines.launch

/**
 * Profile của chính người chơi: header gọn kèm nút Sửa, thẻ nhân vật gọn, 3 tab hiện ngay trên
 * màn hình đầu tiên (Tổng quan · Thống kê · Bộ sưu tập), giao diện và đăng xuất ở cuối trang.
 */
@Composable
fun MyProfileScreen(
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    factory: AppViewModelFactory = rememberAppViewModelFactory(),
    viewModel: ProfileViewModel = viewModel(factory = factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.load() }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            runCatching { AvatarImage.readScaledJpeg(context, uri) }
                .onSuccess { viewModel.uploadAvatar(it, AvatarImage.MIME_TYPE) }
                .onFailure { viewModel.onAvatarReadFailed() }
        }
    }
    val pickAvatar = {
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    if (uiState.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.success),
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            ProfileHeader(onEdit = viewModel::openEditor)
        }

        item(key = "card") {
            uiState.card?.let { card ->
                RpgIdentityCard(
                    profile = card.asPublic(),
                    onOpenBreakdown = viewModel::openBreakdown,
                )
            }
        }

        uiState.errorMessage?.let { message ->
            item(key = "error") {
                SectionCard(title = "Kết nối máy chủ") {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    DuoButton(
                        text = "Thử lại",
                        onClick = viewModel::load,
                        variant = DuoButtonVariant.Outline,
                    )
                }
            }
        }

        item(key = "tabs") {
            ProfileTabRow(selected = uiState.selectedTab, onSelect = viewModel::onTabSelected)
        }

        when (uiState.selectedTab) {
            ProfileTab.OVERVIEW -> overviewTab(uiState)
            ProfileTab.STATISTICS -> statisticsTab(uiState)
            ProfileTab.WARDROBE -> wardrobeTab(uiState)
        }

        item(key = "theme") {
            SectionCard(title = "Giao diện") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeChip(
                            label = mode.label,
                            selected = uiState.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                        )
                    }
                }
            }
        }

        item(key = "logout") {
            DuoButton(
                text = "Đăng xuất",
                onClick = { showLogoutConfirm = true },
                variant = DuoButtonVariant.DangerOutline,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                },
            )
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Đăng xuất?") },
            text = { Text("Bạn sẽ cần đăng nhập lại để tiếp tục học và đấu hạng.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                ) {
                    Text("Đăng xuất", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Huỷ")
                }
            },
        )
    }

    uiState.breakdownStat?.let { stat ->
        CombatBreakdownSheet(
            stat = stat,
            breakdown = uiState.combat,
            fallbackTotal = uiState.card?.combat ?: com.kma.quiz_game.data.remote.dto.CombatStatsDto(),
            isLoading = uiState.isLoadingCombat,
            onDismiss = viewModel::closeBreakdown,
        )
    }

    if (uiState.isEditing) {
        EditProfileSheet(
            state = uiState,
            onUsernameChange = viewModel::onUsernameChange,
            onBioChange = viewModel::onBioChange,
            onPickAvatar = { pickAvatar() },
            onRemoveAvatar = viewModel::removeAvatar,
            onSubmit = viewModel::save,
            onDismiss = viewModel::closeEditor,
        )
    }
}

/** Header 1 hàng gọn: tiêu đề trái + nút "✏️ Sửa" rõ nghĩa cho người lớn tuổi. */
@Composable
private fun ProfileHeader(onEdit: () -> Unit) {
    val editIx = remember { MutableInteractionSource() }
    val editPressed by editIx.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Hồ sơ",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onEdit()
            },
            interactionSource = editIx,
            shape = ShapeFull,
            color = if (editPressed) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.pressScale(editPressed, targetScale = 0.93f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Sửa",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

// --- tab 1: tổng quan -------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.overviewTab(state: ProfileUiState) {
    val card = state.card ?: return

    item(key = "level") {
        SectionCard(title = "Cấp độ & EXP") {
            LevelProgress(card)
        }
    }

    item(key = "pvp") {
        SectionCard(title = null) {
            PvpStatsBlock(card.pvp)
        }
    }

    item(key = "featured") {
        SectionCard(
            title = "Thành tựu tiêu biểu",
            trailing = if (card.totalAchievementsUnlocked > 0) {
                "${card.totalAchievementsUnlocked} huy hiệu"
            } else {
                null
            },
        ) {
            val featured = state.featuredAchievements
            if (featured.isEmpty()) {
                EmptyNote("Chưa mở được huy hiệu nào. Học đều tay vài ngày là có cái đầu tiên.")
                return@SectionCard
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                featured.forEach { AchievementBadge(it) }
            }
        }
    }
}

@Composable
private fun LevelProgress(card: SelfProfileDto) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Lv.${card.level}",
                style = MaterialTheme.typography.headlineSmall,
                color = Sky500,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "Còn ${card.expToNextLevel} EXP tới Lv.${card.level + 1}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(10.dp))
        val levelProgress = animateFloatAsState(
            targetValue = card.levelFraction.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 500, easing = MotionDuration.EmphasizedDecelerate),
            label = "levelProgress",
        )
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .drawBehind {
                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(color = trackColor, size = size, cornerRadius = radius)
                    val f = levelProgress.value.coerceIn(0f, 1f)
                    if (f > 0f) {
                        val fillW = (size.width * f).coerceAtLeast(minOf(size.width, size.height))
                        drawRoundRect(
                            color = Green500,
                            size = Size(fillW, size.height),
                            cornerRadius = radius,
                        )
                    }
                },
        )

        Spacer(Modifier.height(14.dp))
        StatRow(
            StatCellData("Tổng EXP", "${card.totalExp}", Sky500),
            StatCellData("Vàng", "${card.gold}", Orange400),
            StatCellData("Chuỗi ngày", "${card.dayStreak}", Orange400),
        )

        card.nextCefr?.let { band ->
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Đạt bậc $band ở cấp ${card.nextCefrAtLevel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// --- tab 2: thống kê --------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.statisticsTab(state: ProfileUiState) {
    val card = state.card ?: return

    item(key = "learning") {
        SectionCard(title = null) { LearningStatsBlock(card.learning) }
    }

    item(key = "radar") {
        SectionCard(title = "Biểu đồ năng lực") {
            val axes = remember(card) {
                defaultRadarAxes(card.learning, card.pvp, card.bestDayStreak)
            }
            SkillRadarChart(
                axes = axes,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp),
            )
            Text(
                text = "Bốn trục là số liệu máy chủ thực sự đếm được. Tách theo bốn kỹ năng " +
                    "nghe/nói/đọc/viết cần dữ liệu gắn nhãn kỹ năng cho từng câu hỏi — hệ thống " +
                    "chưa lưu điều đó.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    item(key = "figures") {
        SectionCard(title = "Số liệu chi tiết") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FigureRow("Bậc CEFR", card.cefr)
                FigureRow("TOEIC ước tính", "~${card.toeicEstimate}")
                FigureRow("Câu đã làm", "${card.learning.challengesAttempted}")
                FigureRow("Câu đã thuộc", "${card.learning.challengesMastered}")
                FigureRow("Lượt trả lời", "${card.learning.totalAttempts}")
                FigureRow("Độ chính xác", "${card.learning.accuracy}%")
                FigureRow("Kỷ lục chuỗi ngày", "${card.bestDayStreak}")
            }
        }
    }
}

@Composable
private fun FigureRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
    }
}

// --- tab 3: bộ sưu tập ------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.wardrobeTab(state: ProfileUiState) {
    val equippedTitle = state.card?.title?.takeIf { it.isNotBlank() }
    if (equippedTitle != null) {
        item(key = "title") {
            SectionCard(title = "Danh hiệu đang đeo") {
                Text(
                    text = equippedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = Orange400,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    item(key = "skins") {
        SectionCard(title = "Trang phục") {
            when {
                state.isLoadingInventory -> LoadingNote()
                state.skins.isEmpty() -> EmptyNote("Chưa có trang phục nào. Mua bằng Vàng ở tab Nhân vật.")
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.skins.forEach { OwnedItemRow(it) }
                }
            }
        }
    }

    if (state.collectibleCards.isNotEmpty()) {
        item(key = "cards") {
            SectionCard(title = "Thẻ sưu tầm") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.collectibleCards.forEach { OwnedItemRow(it) }
                }
            }
        }
    }

    item(key = "achievements-heading") {
        val shelf = state.achievements
        SectionCard(
            title = "Huy hiệu",
            trailing = shelf?.let { "${it.unlockedCount}/${it.total}" },
        ) {
            if (state.isLoadingAchievements && shelf == null) LoadingNote()
            else if (shelf == null) EmptyNote("Chưa tải được danh sách huy hiệu.")
            else EmptyNote("Huy hiệu mở khoá khi con số phía sau nó vượt ngưỡng.")
        }
    }

    state.achievements?.let { shelf ->
        ACHIEVEMENT_CATEGORIES.forEach { category ->
            val items = shelf.byCategory(category)
            if (items.isEmpty()) return@forEach
            item(key = "ach-heading-$category") {
                Text(
                    text = categoryLabel(category),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            items(items = items, key = { "ach-${it.code}" }) { AchievementProgressRow(it) }
        }
    }
}

@Composable
private fun OwnedItemRow(item: ItemDto) {
    val rarityTint = rarityColor(item.rarity)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(rarityTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            ItemIcon(code = item.code, size = 36.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = rarityLabel(item.rarity),
                style = MaterialTheme.typography.labelSmall,
                color = rarityTint,
            )
        }
        if (item.quantity > 1) {
            Text(
                text = "x${item.quantity}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val ACHIEVEMENT_CATEGORIES = listOf(
    AchievementCategory.PROGRESSION,
    AchievementCategory.LEARNING,
    AchievementCategory.PVP,
    AchievementCategory.PVE,
)

// --- phần khung dùng chung --------------------------------------------------

@Composable
private fun ProfileTabRow(selected: ProfileTab, onSelect: (ProfileTab) -> Unit) {
    SegmentedTabRow(
        labels = ProfileTab.entries.map { it.label },
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(ProfileTab.entries[it]) },
    )
}

private val ProfileTab.label: String
    get() = when (this) {
        ProfileTab.OVERVIEW -> "Tổng quan"
        ProfileTab.STATISTICS -> "Thống kê"
        ProfileTab.WARDROBE -> "Bộ sưu tập"
    }

/** Khung thẻ phẳng sạch đồng bộ toàn app: nền `surface` + viền mảnh `1.dp outline`. */
@Composable
private fun SectionCard(
    title: String?,
    trailing: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = ShapeXl,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            if (title != null) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    if (trailing != null) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = trailing,
                            style = MaterialTheme.typography.labelLarge,
                            color = Sky500,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) Sky500 else MaterialTheme.colorScheme.surfaceVariant,
            )
            .tactileClickable(targetScale = 0.92f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun EmptyNote(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LoadingNote() {
    Box(
        modifier = Modifier.fillMaxWidth().height(80.dp),
        contentAlignment = Alignment.Center,
    ) { CircularProgressIndicator() }
}

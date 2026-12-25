package com.kma.quiz_game.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.AvatarImage
import com.kma.quiz_game.data.local.ThemeMode
import com.kma.quiz_game.data.remote.dto.AchievementCategory
import com.kma.quiz_game.data.remote.dto.ItemDto
import com.kma.quiz_game.data.remote.dto.SelfProfileDto
import com.kma.quiz_game.ui.AppViewModelFactory
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.components.game.rarityColor
import com.kma.quiz_game.ui.components.game.rarityLabel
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
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.Sky500
import kotlinx.coroutines.launch

/**
 * Profile của chính người chơi: một card RPG, và ba tab của những gì đứng sau nó.
 *
 * Dựng thành một [LazyColumn] duy nhất chứ không phải một card bên trên một pager. Cả card danh
 * tính lẫn phần thân tab đều cuộn như một cột, mà đó là điều thiết kế đòi, còn một pager thì sẽ
 * phải lồng một container cuộn vào trong một cha đang cuộn để có được điều đó -- chính là cách bày
 * biện làm một cú đẩy bị dừng ngay ở đường ghép.
 *
 * Lựa chọn đó cũng là thứ làm cho việc đổi tab trở nên rẻ. Cái card, hàng tab và phần header là các
 * item riêng với khoá ổn định, nên đổi tab chỉ tái sử dụng những item bên dưới cái hàng đó: nhân
 * vật vẫn tiếp tục đứng im nhún nhịp, các thanh của nó giữ các giá trị hoạt ảnh của chúng, và không
 * gì phía trên hàng tab bị đo lại.
 *
 * Dữ liệu cũng theo đúng cái luật đó. Card tới cùng với profile; bản chi tiết được tải khi một
 * thanh bị bấm và cái giá thành tích thì khi tủ đồ được mở. Một tab không ai ghé thì chẳng tốn gì.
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

    // Đọc lại ở mỗi lần vào: một skin mặc vào ở tab Nhân vật là thứ tô màu cho nhân vật bên dưới,
    // mà view model này thì sống sót qua cú đổi tab vốn sẽ tải lại nó.
    LaunchedEffect(Unit) { viewModel.load() }

    // Bộ chọn ảnh của hệ thống: nó trả về đúng một bức ảnh mà app chưa bao giờ phải giữ
    // READ_MEDIA_IMAGES, nên chẳng có quyền lúc chạy nào phải xin.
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
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "card") {
            // Vắng mặt cho tới khi card tổng hợp tới, và vắng mặt luôn nếu nó thất bại: danh tính
            // đến từ một endpoint khác, và một người chơi mà card không tải được thì vẫn phải thấy
            // được tên mình và chỉnh được nó.
            uiState.card?.let { card ->
                RpgIdentityCard(
                    profile = card.asPublic(),
                    onOpenBreakdown = viewModel::openBreakdown,
                )
            }
        }

        // Trên hàng tab chứ không nằm trong tab tổng quan. Level, cái thanh hướng tới level kế tiếp
        // và bậc CEFR đang được mời chính là những gì `android.md` §3A nói màn hình này tồn tại để
        // làm, nên chúng không được nằm cách một tab, phía sau một cái card nói về chiến đấu.
        item(key = "level") {
            uiState.card?.let { card ->
                SectionCard(title = "Cấp độ") {
                    LevelProgress(card)
                }
            }
        }

        item(key = "actions") {
            DuoButton(
                text = "Chỉnh sửa hồ sơ",
                onClick = viewModel::openEditor,
                variant = DuoButtonVariant.Outline,
                leadingIcon = {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                },
            )
        }

        // App không có màn hình cài đặt, và đây là màn hình duy nhất nói về chính người chơi. Nó
        // cũng xứng đáng có chỗ ở một buổi demo: cả hai bảng màu đều được trình ra mà không phải
        // rời app sang cài đặt hệ thống.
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

        // Chỉ những item này đổi khi một tab đổi. Mọi thứ phía trên giữ ô của mình, mà đó là lý do
        // cú đổi chỉ tốn một lần dàn lại phần thân chứ không phải cả màn hình.
        when (uiState.selectedTab) {
            ProfileTab.OVERVIEW -> overviewTab(uiState)
            ProfileTab.STATISTICS -> statisticsTab(uiState)
            ProfileTab.WARDROBE -> wardrobeTab(uiState)
        }

        // Tách Đăng xuất xuống cuối trang để tránh bấm nhầm khi thao tác ở giữa màn hình.
        item(key = "logout") {
            DuoButton(
                text = "Đăng xuất",
                onClick = onLogout,
                variant = DuoButtonVariant.DangerOutline,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                },
            )
        }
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

// --- tab 1: tổng quan -------------------------------------------------------

/**
 * Level, cái thanh hướng tới level kế tiếp, bảng xếp hạng, và ba badge gần đây nhất.
 *
 * Câu trả lời cho "tôi đang làm ăn thế nào", theo đúng thứ tự một người chơi hỏi nó.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.overviewTab(state: ProfileUiState) {
    val card = state.card ?: return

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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(card.levelFraction)
                    .height(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Green500),
            )
        }

        Spacer(Modifier.height(14.dp))
        StatRow(
            StatCellData("Tổng EXP", "${card.totalExp}", Sky500),
            StatCellData("Vàng", "${card.gold}", Orange400),
            StatCellData("Chuỗi ngày", "${card.dayStreak}", Orange400),
        )

        card.nextCefr?.let { band ->
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Đạt bậc $band ở cấp ${card.nextCefrAtLevel}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// --- tab 2: thống kê --------------------------------------------------------

/** Thành tích học tập dưới dạng các con số, rồi cũng tài khoản đó dưới dạng một hình. */
private fun androidx.compose.foundation.lazy.LazyListScope.statisticsTab(state: ProfileUiState) {
    val card = state.card ?: return

    item(key = "learning") {
        SectionCard(title = null) { LearningStatsBlock(card.learning) }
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
                FigureRow("Chuỗi ngày hiện tại", "${card.dayStreak}")
                FigureRow("Kỷ lục chuỗi ngày", "${card.bestDayStreak}")
                FigureRow("Trận đã đấu", "${card.pvp.matchesPlayed}")
                FigureRow("Tỉ lệ thắng", if (card.pvp.hasPlayed) "${card.pvp.winRate}%" else "—")
            }
        }
    }

    item(key = "radar") {
        SectionCard(title = "Biểu đồ năng lực") {
            // Dựng một lần cho mỗi card chứ không ở mỗi lần recomposition: các trục là số học
            // thuần trên bốn trường, và biểu đồ thì chạy hoạt ảnh trên các giá trị được đưa cho nó.
            val axes = remember(card) {
                defaultRadarAxes(card.learning, card.pvp, card.bestDayStreak)
            }
            SkillRadarChart(
                axes = axes,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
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

// --- tab 3: tủ đồ -----------------------------------------------------------

/**
 * Những gì người chơi sở hữu, chứ không phải những gì họ đã làm.
 *
 * Skin và card sưu tập đến từ cùng cái túi đồ với trang bị -- đây là nửa được mặc chứ không phải
 * nửa được dùng để đánh nhau, nên màn hình trang bị và cái tab này không bao giờ hiện cùng một vật
 * phẩm. Danh hiệu thì chưa có nguồn nào và nói thẳng ra như vậy; không gì được bịa ra để lấp phần đó.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.wardrobeTab(state: ProfileUiState) {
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

    item(key = "titles") {
        SectionCard(title = "Danh hiệu") {
            val title = state.card?.title
            if (title.isNullOrBlank()) {
                EmptyNote("Chưa sở hữu danh hiệu nào.")
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Orange400,
                    fontWeight = FontWeight.Bold,
                )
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

    // Dàn phẳng vào danh sách chứ không lồng trong một cột bên trong một item: một cái giá hai mươi
    // badge đúng là loại việc mà layout kiểu lazy tồn tại để làm.
    state.achievements?.let { shelf ->
        ACHIEVEMENT_CATEGORIES.forEach { category ->
            val items = shelf.byCategory(category)
            if (items.isEmpty()) return@forEach
            item(key = "ach-heading-$category") {
                Text(
                    text = categoryLabel(category),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(items = items, key = { "ach-${it.code}" }) { AchievementProgressRow(it) }
        }
    }
}

@Composable
private fun OwnedItemRow(item: ItemDto) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                color = rarityColor(item.rarity),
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
    TabRow(
        selectedTabIndex = selected.ordinal,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)),
    ) {
        ProfileTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (tab == selected) FontWeight.Bold else FontWeight.Normal,
                    )
                },
            )
        }
    }
}

private val ProfileTab.label: String
    get() = when (this) {
        ProfileTab.OVERVIEW -> "Tổng quan"
        ProfileTab.STATISTICS -> "Thống kê"
        ProfileTab.WARDROBE -> "Tủ đồ"
    }

/** Cái vỏ duy nhất mà mọi khối trên màn hình này ngồi trong, để một tab là một danh sách của cùng
 * một loại card. */
@Composable
private fun SectionCard(
    title: String?,
    trailing: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
    ) {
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
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

/** Một trong ba lựa chọn bảng màu. Cùng hình dáng với các chip chọn phạm vi của bảng xếp hạng, và
 * đó là cố ý. */
@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) Sky500 else MaterialTheme.colorScheme.surfaceContainerHighest,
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

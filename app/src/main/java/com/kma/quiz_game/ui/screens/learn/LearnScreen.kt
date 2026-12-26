package com.kma.quiz_game.ui.screens.learn

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import com.kma.quiz_game.ui.components.MotionDuration
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.ui.AppViewModelFactory
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.LearnIntroDialog
import com.kma.quiz_game.ui.components.LessonNodeStatus
import com.kma.quiz_game.ui.components.LessonPath
import com.kma.quiz_game.ui.components.PracticeDialog
import com.kma.quiz_game.ui.components.UserProgressBar
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.screens.benchmark.BenchmarkExam
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.UnitBannerPalette
import com.kma.quiz_game.ui.theme.UnitBannerPalettes
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnScreen(
    onLessonClick: (String) -> Unit,
    onStartBenchmark: (Int) -> Unit,
    onOpenConversation: () -> Unit,
    onOpenQuests: () -> Unit,
    onOpenRemediation: (String) -> Unit,
    onOpenReview: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenGrammar: () -> Unit,
    factory: AppViewModelFactory = rememberAppViewModelFactory(),
    viewModel: LearnViewModel = viewModel(factory = factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    val quests by viewModel.quests.collectAsState()
    val reviewSummary by viewModel.reviewSummary.collectAsState()
    var practiceLessonId by remember { mutableStateOf<String?>(null) }
    var showReviewSheet by remember { mutableStateOf(false) }

    // Chạy lại khi màn hình vào lại composition trên đường về từ một lesson, làm mới các dấu
    // hoàn thành/đang học. Bản thân lộ trình thì phục vụ từ cache và kiểm tra lại bằng một ETag.
    LaunchedEffect(Unit) { viewModel.sync() }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Không có gì trong cache mà lần làm mới cũng thất bại -- trường hợp duy nhất không có lộ
    // trình nào để vẽ.
    if (uiState.units.isEmpty()) {
        EmptyPath(message = uiState.errorMessage, onRetry = viewModel::sync)
        return
    }

    val listState = rememberLazyListState()
    val quickDockIndex = if (uiState.pendingBenchmarkLevel != null) 1 else 0
    val showCompactDock by remember(quickDockIndex) {
        derivedStateOf { listState.firstVisibleItemIndex > quickDockIndex }
    }
    val claimable = quests?.claimableCount ?: 0
    val questsDone = quests?.quests?.count { it.completed } ?: 0
    val questsTotal = quests?.quests?.size ?: 0
    val dueCount = reviewSummary?.dueCount ?: 0
    val openRemediations = reviewSummary?.openRemediations ?: 0
    val reviewBadge = dueCount + openRemediations

    Column(
        modifier = Modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.info),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    UserProgressBar(
                        energy = uiState.energy,
                        level = uiState.level,
                        cefr = uiState.cefr,
                        dayStreak = uiState.dayStreak,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Trên lộ trình chứ không cạnh cái chip level: một người học bị chặn vẫn tiếp tục kiếm
                // kinh nghiệm mà kinh nghiệm thì thôi biến thành level, và cái banner là thứ duy nhất
                // trên cả màn hình giải thích vì sao.
                uiState.pendingBenchmarkLevel?.let { capLevel ->
                    item(key = "benchmark-$capLevel") {
                        BenchmarkBanner(
                            capLevel = capLevel,
                            onStart = { onStartBenchmark(capLevel) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                item(key = "quick_dock") {
                    QuickDockRow(
                        questSubtitle = if (questsTotal > 0) "$questsDone/$questsTotal xong" else "Hằng ngày",
                        questBadge = claimable,
                        reviewSubtitle = when {
                            openRemediations > 0 -> "$openRemediations cần sửa"
                            dueCount > 0 -> "$dueCount đến hạn"
                            else -> "Sổ & Ngữ pháp"
                        },
                        reviewBadge = reviewBadge,
                        onOpenQuests = onOpenQuests,
                        onOpenReviewSheet = { showReviewSheet = true },
                        onOpenConversation = onOpenConversation,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                itemsIndexed(uiState.units, key = { _, unit -> unit.id }) { unitIndex, unit ->
                    val palette = UnitBannerPalettes[unitIndex % UnitBannerPalettes.size]
                    val completedCount = unit.lessons.count { it.status == LessonNodeStatus.COMPLETE }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        UnitBanner(
                            title = unit.title,
                            description = unit.description,
                            completed = completedCount,
                            total = unit.lessons.size,
                            palette = palette,
                        )
                        LessonPath(
                            lessons = unit.lessons,
                            unitIndex = unitIndex,
                            accentColor = palette.top,
                            accentShadow = palette.shadow,
                            onLessonClick = { lessonId ->
                                val lesson = unit.lessons.first { it.id == lessonId }
                                when (lesson.status) {
                                    LessonNodeStatus.ACTIVE -> onLessonClick(lessonId)
                                    // Quái đã gục, còn câu sai: vào thẳng phần sửa lỗi chứ không đánh lại.
                                    LessonNodeStatus.NEEDS_REVIEW -> onOpenRemediation(lessonId)
                                    LessonNodeStatus.COMPLETE -> practiceLessonId = lessonId
                                    LessonNodeStatus.LOCKED -> Unit
                                }
                            },
                            // Chừa chỗ cho tooltip "BẮT ĐẦU", thứ ngồi phía trên nút đầu tiên.
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                        )
                        if (unitIndex < uiState.units.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                modifier = Modifier.padding(top = 18.dp, start = 28.dp, end = 28.dp),
                            )
                        }
                    }
                }
            }

            // Thanh mini 44dp phủ gọn phía trên khi cuộn qua 3 ô lớn (không đẩy LazyColumn, 0 giật cuộn).
            androidx.compose.animation.AnimatedVisibility(
                visible = showCompactDock,
                enter = slideInVertically(
                    animationSpec = tween(180, easing = MotionDuration.EmphasizedDecelerate),
                ) { -it } + fadeIn(tween(150)),
                exit = slideOutVertically(
                    animationSpec = tween(140, easing = MotionDuration.EmphasizedDecelerate),
                ) { -it } + fadeOut(tween(110)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                CompactQuickDockBar(
                    questBadge = claimable,
                    reviewBadge = reviewBadge,
                    onOpenQuests = onOpenQuests,
                    onOpenReviewSheet = { showReviewSheet = true },
                    onOpenConversation = onOpenConversation,
                )
            }
        }
    }

    // Đặt trước hộp thoại luyện tập: một người học lần đầu thì chưa hoàn thành gì cả, nên hai cái
    // không bao giờ có thể cùng lên một lúc -- nhưng nếu điều đó có bao giờ đổi, thì cái giải thích
    // màn hình nên là cái thắng.
    if (uiState.showIntro) {
        LearnIntroDialog(onDismiss = viewModel::dismissIntro)
    }

    practiceLessonId?.let { lessonId ->
        PracticeDialog(
            onDismiss = { practiceLessonId = null },
            onPractice = {
                practiceLessonId = null
                onLessonClick(lessonId)
            },
        )
    }

    if (showReviewSheet) {
        val dueCount = reviewSummary?.dueCount ?: 0
        val activeCount = reviewSummary?.activeCount ?: 0
        val openRemediations = reviewSummary?.openRemediations ?: 0
        val ext = MaterialTheme.extendedColors
        ModalBottomSheet(onDismissRequest = { showReviewSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ext.premium.copy(alpha = 0.14f))
                            .border(1.dp, ext.premium.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = ext.premium,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (dueCount > 0) "Ôn tập hôm nay ($dueCount câu)" else "Ôn tập & Sổ lỗi sai",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = when {
                                openRemediations > 0 ->
                                    "Có $openRemediations bài đang chờ sửa lỗi."
                                dueCount > 0 -> "Từ vựng, ngữ pháp và câu sai đã đến lúc ôn."
                                activeCount > 0 -> "$activeCount câu sai đang ôn. Hôm nay không có câu đến hạn."
                                else -> "Học xong bài nào, nội dung ôn sẽ hiện ở đây."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (dueCount > 0) {
                    DuoButton(
                        text = "Ôn ngay ($dueCount câu)",
                        onClick = { showReviewSheet = false; onOpenReview() },
                    )
                }
                DuoButton(
                    text = "Sổ lỗi sai",
                    variant = DuoButtonVariant.Outline,
                    onClick = { showReviewSheet = false; onOpenNotebook() },
                )
                DuoButton(
                    text = "Ngữ pháp của tôi",
                    variant = DuoButtonVariant.Outline,
                    onClick = { showReviewSheet = false; onOpenGrammar() },
                )
            }
        }
    }
}

/**
 * Lời mời thi Benchmark Exam: hiện ra đúng khi một mốc trần đang giữ level lại.
 *
 * Gọi tên cái bậc đang được mời chứ không gọi con số mốc trần -- "bậc B1" là thứ người học đang
 * hướng tới, còn "level 25" là chi tiết hiện thực tình cờ đang chắn đường nó.
 */
@Composable
private fun BenchmarkBanner(capLevel: Int, onStart: () -> Unit, modifier: Modifier = Modifier) {
    val band = BenchmarkExam.bandUnlockedBy(capLevel)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = band?.let { "Đã tới mốc bậc $it" } ?: "Đã tới mốc năng lực",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Cấp độ đang dừng ở $capLevel. Kinh nghiệm vẫn được cộng, nhưng cần vượt " +
                    "bài thi sát hạch (${BenchmarkExam.QUESTION_COUNT} câu, đúng " +
                    "${BenchmarkExam.PASS_PERCENT}%) mới lên cấp tiếp được.",
                style = MaterialTheme.typography.bodyMedium,
            )
            DuoButton(text = "Vào thi", onClick = onStart)
        }
    }
}

/**
 * Hàng lối tắt 3 ô gọn (Quick-Dock) thay cho 3 banner lớn để UnitBanner và nút bài học hiện tại
 * xuất hiện ngay trong khung hình đầu tiên mà không cần cuộn.
 */
@Composable
private fun CompactQuickDockBar(
    questBadge: Int,
    reviewBadge: Int,
    onOpenQuests: () -> Unit,
    onOpenReviewSheet: () -> Unit,
    onOpenConversation: () -> Unit,
) {
    val ext = MaterialTheme.extendedColors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactDockChip(
                    icon = Icons.Rounded.Flag,
                    label = "Nhiệm vụ",
                    tint = ext.warning,
                    badgeCount = questBadge,
                    onClick = onOpenQuests,
                    modifier = Modifier.weight(1f),
                )
                CompactDockChip(
                    icon = Icons.Rounded.Psychology,
                    label = "Ôn tập",
                    tint = ext.premium,
                    badgeCount = reviewBadge,
                    onClick = onOpenReviewSheet,
                    modifier = Modifier.weight(1f),
                )
                CompactDockChip(
                    icon = Icons.Rounded.Forum,
                    label = "Nói AI",
                    tint = ext.info,
                    badgeCount = 0,
                    onClick = onOpenConversation,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun CompactDockChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val sinkAnim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var firing by remember { mutableStateOf(false) }
    val visuallyPressed = pressed || firing
    LaunchedEffect(pressed) {
        if (pressed) {
            sinkAnim.animateTo(1f, tween(MotionDuration.PRESS_MS, easing = MotionDuration.EmphasizedDecelerate))
        } else if (!firing) {
            sinkAnim.animateTo(0f, tween(MotionDuration.RELEASE_MS, easing = MotionDuration.EmphasizedDecelerate))
        }
    }
    val dropPx = with(LocalDensity.current) { 2.dp.toPx() }
    Surface(
        onClick = {
            if (firing) return@Surface
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            firing = true
            scope.launch {
                try {
                    if (sinkAnim.value < 0.99f) {
                        sinkAnim.animateTo(1f, tween(MotionDuration.PRESS_MS, easing = MotionDuration.EmphasizedDecelerate))
                    }
                    delay(45L)
                    onClick()
                    sinkAnim.animateTo(0f, tween(MotionDuration.RELEASE_MS, easing = MotionDuration.EmphasizedDecelerate))
                } finally {
                    firing = false
                }
            }
        },
        interactionSource = interactionSource,
        shape = ShapeFull,
        color = if (visuallyPressed) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            tint.copy(alpha = 0.10f)
        },
        border = BorderStroke(
            width = if (visuallyPressed) 1.5.dp else 1.dp,
            color = if (visuallyPressed) tint.copy(alpha = 0.72f) else tint.copy(alpha = 0.28f),
        ),
        modifier = modifier.graphicsLayer {
            val p = sinkAnim.value
            val s = 1f - 0.04f * p
            scaleX = s
            scaleY = s
            translationY = dropPx * p
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (badgeCount > 0) {
                Spacer(Modifier.size(4.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.extendedColors.error),
                )
            }
        }
    }
}

@Composable
private fun QuickDockRow(
    questSubtitle: String,
    questBadge: Int,
    reviewSubtitle: String,
    reviewBadge: Int,
    onOpenQuests: () -> Unit,
    onOpenReviewSheet: () -> Unit,
    onOpenConversation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MaterialTheme.extendedColors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickDockTile(
            icon = Icons.Rounded.Flag,
            title = "Nhiệm vụ",
            subtitle = questSubtitle,
            tint = ext.warning,
            container = ext.warningContainer,
            badgeCount = questBadge,
            onClick = onOpenQuests,
            modifier = Modifier.weight(1f),
        )
        QuickDockTile(
            icon = Icons.Rounded.Psychology,
            title = "Ôn tập",
            subtitle = reviewSubtitle,
            tint = ext.premium,
            container = ext.premiumContainer,
            badgeCount = reviewBadge,
            onClick = onOpenReviewSheet,
            modifier = Modifier.weight(1f),
        )
        QuickDockTile(
            icon = Icons.Rounded.Forum,
            title = "Nói AI",
            subtitle = "Thực hành",
            tint = ext.info,
            container = ext.infoContainer,
            badgeCount = 0,
            onClick = onOpenConversation,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun QuickDockTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    container: Color,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val washAlpha = if (isDark) 0.16f else 0.09f
    val shadowDepth = 3.dp
    val sinkPx = with(LocalDensity.current) { shadowDepth.toPx() }
    val sinkProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var firing by remember { mutableStateOf(false) }
    val visuallyPressed = pressed || firing
    LaunchedEffect(pressed) {
        if (pressed) {
            sinkProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MotionDuration.PRESS_MS,
                    easing = MotionDuration.EmphasizedDecelerate,
                ),
            )
        } else if (!firing) {
            sinkProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = MotionDuration.RELEASE_MS,
                    easing = MotionDuration.EmphasizedDecelerate,
                ),
            )
        }
    }
    Box(
        modifier = modifier
            .padding(bottom = shadowDepth),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(ShapeXl)
                .background(tint.copy(alpha = if (isDark) 0.36f else 0.28f)),
        )
        Surface(
            onClick = {
                if (firing) return@Surface
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                firing = true
                scope.launch {
                    try {
                        if (sinkProgress.value < 0.99f) {
                            sinkProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = MotionDuration.PRESS_MS,
                                    easing = MotionDuration.EmphasizedDecelerate,
                                ),
                            )
                        }
                        delay(45L)
                        onClick()
                        sinkProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = MotionDuration.RELEASE_MS,
                                easing = MotionDuration.EmphasizedDecelerate,
                            ),
                        )
                    } finally {
                        firing = false
                    }
                }
            },
            interactionSource = interactionSource,
            shape = ShapeXl,
            color = if (visuallyPressed) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                width = if (visuallyPressed) 1.5.dp else 1.dp,
                color = if (visuallyPressed) tint.copy(alpha = 0.78f) else tint.copy(alpha = if (isDark) 0.36f else 0.28f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = sinkProgress.value
                    val s = 1f - 0.03f * p
                    scaleX = s
                    scaleY = s
                    translationY = sinkPx * p
                },
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
            ) {
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(MaterialTheme.extendedColors.error)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = if (badgeCount > 9) "9+" else "$badgeCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tint.copy(alpha = if (isDark) 0.20f else 0.14f))
                            .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badgeCount > 0) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(tint.copy(alpha = if (badgeCount > 0) 0.16f else 0.09f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPath(message: String?, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Text(
                text = message ?: "Chưa có bài học nào.",
                style = MaterialTheme.typography.bodyLarge,
            )
            DuoButton(text = "Thử lại", onClick = onRetry)
        }
    }
}

@Composable
private fun UnitBanner(
    title: String,
    description: String,
    completed: Int,
    total: Int,
    palette: UnitBannerPalette,
) {
    val fraction = if (total > 0) (completed.toFloat() / total).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 360),
        label = "unitProgress",
    )
    val shadowDepth = 4.dp
    val bannerIx = remember { MutableInteractionSource() }
    val bannerPressed by bannerIx.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val bannerBrush = remember(palette) {
        Brush.linearGradient(colors = listOf(palette.top, palette.bottom))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = shadowDepth)
            .pressScale(bannerPressed, targetScale = 0.98f),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowDepth)
                .clip(ShapeXl)
                .background(palette.shadow),
        )
        Surface(
            color = Color.Transparent,
            shape = ShapeXl,
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeXl)
                .background(bannerBrush)
                .clickable(
                    interactionSource = bannerIx,
                    indication = null,
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithCache {
                        val c1 = Offset(size.width * 0.94f, size.height * 0.15f)
                        val r1 = size.height * 0.85f
                        val c2 = Offset(size.width * 0.80f, size.height * 1.05f)
                        val r2 = size.height * 0.55f
                        val c3 = Offset(size.width * 0.10f, size.height * 0.95f)
                        val r3 = size.height * 0.30f
                        onDrawBehind {
                            drawCircle(color = Color.White.copy(alpha = 0.10f), radius = r1, center = c1)
                            drawCircle(color = Color.White.copy(alpha = 0.07f), radius = r2, center = c2)
                            drawCircle(color = Color.White.copy(alpha = 0.06f), radius = r3, center = c3)
                        }
                    },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        if (total > 0) {
                            Text(
                                text = "$completed/$total bài",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(ShapeFull)
                                    .background(Color.Black.copy(alpha = 0.20f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = unitSubtitle(title, description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    if (total > 0) {
                        Spacer(Modifier.height(2.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = Color.White,
                            trackColor = Color.Black.copy(alpha = 0.20f),
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(ShapeFull),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Phần mô tả bỏ đi cái bậc mà tiêu đề vốn đã gọi tên: các unit về từ server dưới dạng
 * "TOEIC 250-450 · Chặng 1" thay cho "TOEIC 250-450 · CEFR A1-A2 · …", vì cái banner đã nói bậc đó
 * hai lần.
 */
internal fun unitSubtitle(title: String, description: String): String {
    val band = title.substringBefore(UNIT_SEPARATOR, missingDelimiterValue = "")
    val repeated = band + UNIT_SEPARATOR
    return if (band.isNotEmpty() && description.startsWith(repeated)) {
        description.removePrefix(repeated)
    } else {
        description
    }
}

private const val UNIT_SEPARATOR = " · "

package com.kma.quiz_game.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.kma.quiz_game.ui.screens.battle.BattleTheme
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.push.PushRoute
import com.kma.quiz_game.data.remote.dto.ConversationStatus
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.screens.battle.BattleResultScreen
import com.kma.quiz_game.ui.screens.battle.BattleScreen
import com.kma.quiz_game.ui.screens.benchmark.BenchmarkExamScreen
import com.kma.quiz_game.ui.screens.conversation.ConversationChatScreen
import com.kma.quiz_game.ui.screens.conversation.ConversationFeedbackScreen
import com.kma.quiz_game.ui.screens.conversation.ConversationHistoryScreen
import com.kma.quiz_game.ui.screens.conversation.ConversationTopicsScreen
import com.kma.quiz_game.ui.screens.duo.DuoHistoryScreen
import com.kma.quiz_game.ui.screens.duo.DuoHomeScreen
import com.kma.quiz_game.ui.screens.duo.DuoMatchDetailScreen
import com.kma.quiz_game.ui.screens.duo.DuoMatchScreen
import com.kma.quiz_game.ui.screens.duo.DuoResultScreen
import com.kma.quiz_game.ui.screens.game.CharacterHubScreen
import com.kma.quiz_game.ui.screens.game.ClassPickerScreen
import com.kma.quiz_game.ui.screens.game.LoadoutScreen
import com.kma.quiz_game.ui.screens.game.SkillTreeScreen
import com.kma.quiz_game.ui.screens.guide.LessonGuideScreen
import com.kma.quiz_game.ui.screens.leaderboard.LeaderboardScreen
import com.kma.quiz_game.ui.screens.learn.LearnScreen
import com.kma.quiz_game.ui.screens.profile.MyProfileScreen
import com.kma.quiz_game.ui.screens.quests.DailyQuestsScreen
import com.kma.quiz_game.ui.screens.review.GrammarPracticeScreen
import com.kma.quiz_game.ui.screens.review.GrammarStatsScreen
import com.kma.quiz_game.ui.screens.review.MistakeNotebookScreen
import com.kma.quiz_game.ui.screens.review.RemediationScreen
import com.kma.quiz_game.ui.screens.review.ReviewSessionScreen
import kotlinx.coroutines.launch

/**
 * Chuyển cảnh đồng bộ, mượt tuyệt đối và 0% lỗi đè/chớp màn:
 * - 5 tab đáy & màn chi tiết (Nhiệm vụ, Ôn tập, Nói AI, Battle...): fadeIn(200ms) / fadeOut(140ms)
 *   êm ái theo curve CubicBezier(0.22, 0, 0.12, 1), không trượt chồng hay giật thanh tab đáy.
 */
internal val A15EmphasizedDecelerate = CubicBezierEasing(0.22f, 0f, 0.12f, 1f)
private const val TAB_ENTER_MS = 200
private const val TAB_EXIT_MS = 140
private const val DETAIL_ENTER_MS = 200
private const val DETAIL_EXIT_MS = 140
private const val GL_FADE_IN_MS = 180
private const val GL_FADE_OUT_MS = 130

/**
 * Phần app ở trạng thái đã đăng nhập.
 *
 * [pushRoute] là nơi một push notification được bấm muốn đi tới, đi theo một lần rồi báo lại qua
 * [onPushRouteConsumed] để nó không bị đi theo lần nữa lúc recomposition.
 */
@Composable
fun DuoNavHost(pushRoute: PushRoute? = null, onPushRouteConsumed: () -> Unit = {}) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val coroutineScope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isDarkBg = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val view = LocalView.current
    // Luôn giữ đồng bộ dải thanh trạng thái Android (màu nền app + màu icon chuẩn Light/Dark)
    // kể cả khi vào Battle/DuoMatch, không kéo tối #12101A lên đè sát cạnh trên màn hình.
    DisposableEffect(view, isDarkBg) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = !isDarkBg
        onDispose { }
    }

    // Từ đây trở đi là đã đăng nhập: nói cho server biết nơi liên lạc với bản cài này. Cố gắng hết
    // sức thôi; app vẫn chạy y thế khi không có push. Quyền thì được xin sau, sau một battle thắng:
    // xem [BattleResultScreen].
    LaunchedEffect(Unit) { app.pushRepository.syncToken() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        NavHost(
            navController = navController,
            startDestination = Destination.Learn,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .background(MaterialTheme.colorScheme.background)
                .clipToBounds(),
            enterTransition = { windowEnterTransition() },
            exitTransition = { windowExitTransition() },
            popEnterTransition = { windowEnterTransition() },
            popExitTransition = { windowExitTransition() },
        ) {
            composable<Destination.Learn> {
                TabScreenWindow(selectedTab = Destination.Learn, navController = navController) {
                    LearnScreen(
                        // Một cửa ải trên lộ trình là một monster, và trước nó là phần học của chính nó.
                        onLessonClick = { lessonId -> navController.navigateSingleTop(Destination.LessonGuide(lessonId)) },
                        onStartBenchmark = { capLevel ->
                            navController.navigateSingleTop(Destination.BenchmarkExam(capLevel))
                        },
                        onOpenConversation = { navController.navigateSingleTop(Destination.ConversationTopics) },
                        onOpenQuests = { navController.navigateSingleTop(Destination.DailyQuests) },
                        onOpenRemediation = { lessonId -> navController.navigateSingleTop(Destination.Remediation(lessonId)) },
                        onOpenReview = { navController.navigateSingleTop(Destination.ReviewSession) },
                        onOpenNotebook = { navController.navigateSingleTop(Destination.MistakeNotebook) },
                        onOpenGrammar = { navController.navigateSingleTop(Destination.GrammarStats) },
                    )
                }
            }
            composable<Destination.Remediation> { entry ->
                val route = entry.toRoute<Destination.Remediation>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    RemediationScreen(
                        lessonId = route.lessonId,
                        onExit = {
                            if (!navController.popBackStack<Destination.Learn>(inclusive = false)) {
                                navController.navigateToTab(Destination.Learn)
                            }
                        },
                    )
                }
            }
            composable<Destination.MistakeNotebook> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    MistakeNotebookScreen(
                        onBack = { navController.popBackStack() },
                        onStartReview = { navController.navigate(Destination.ReviewSession) { launchSingleTop = true } },
                    )
                }
            }
            composable<Destination.ReviewSession> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    ReviewSessionScreen(
                        onExit = { navController.popBackStack() },
                        onOpenNotebook = {
                            navController.navigate(Destination.MistakeNotebook) {
                                popUpTo<Destination.ReviewSession> { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
            }
            composable<Destination.GrammarStats> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    GrammarStatsScreen(
                        onBack = { navController.popBackStack() },
                        onPractice = { point ->
                            navController.navigate(Destination.GrammarPractice(point.reviewKey, point.title)) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
            }
            composable<Destination.GrammarPractice> { entry ->
                val route = entry.toRoute<Destination.GrammarPractice>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    GrammarPracticeScreen(
                        reviewKey = route.reviewKey,
                        title = route.title,
                        onExit = { navController.popBackStack() },
                    )
                }
            }
            composable<Destination.DailyQuests> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    DailyQuestsScreen(onBack = { navController.popBackStack() })
                }
            }
            composable<Destination.ConversationTopics> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    ConversationTopicsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenHistory = { navController.navigateSingleTop(Destination.ConversationHistory) },
                        onStarted = { sessionId -> navController.navigateSingleTop(Destination.ConversationChat(sessionId)) },
                    )
                }
            }
            composable<Destination.ConversationHistory> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    ConversationHistoryScreen(
                        onBack = { navController.popBackStack() },
                        onOpen = { conversation ->
                            navController.navigate(
                                if (conversation.status == ConversationStatus.FINISHED) {
                                    Destination.ConversationFeedback(conversation.id)
                                } else {
                                    Destination.ConversationChat(conversation.id)
                                },
                            )
                        },
                    )
                }
            }
            composable<Destination.ConversationChat> { entry ->
                val route = entry.toRoute<Destination.ConversationChat>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    ConversationChatScreen(
                        sessionId = route.sessionId,
                        onBack = { navController.popBackStack() },
                        // Một cuộc hội thoại đã xong thì không nhận thêm câu nào, nên Back từ phần
                        // nhận xét sẽ bỏ qua nó.
                        onFinished = { sessionId ->
                            navController.navigate(Destination.ConversationFeedback(sessionId)) {
                                popUpTo<Destination.ConversationChat> { inclusive = true }
                            }
                        },
                    )
                }
            }
            composable<Destination.ConversationFeedback> { entry ->
                val route = entry.toRoute<Destination.ConversationFeedback>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    ConversationFeedbackScreen(
                        sessionId = route.sessionId,
                        onBack = { navController.popBackStack() },
                        onPracticeAgain = { sessionId ->
                            navController.navigate(Destination.ConversationChat(sessionId)) {
                                popUpTo<Destination.ConversationFeedback> { inclusive = true }
                            }
                        },
                        onOtherTopics = {
                            // Về lại cái danh sách nó đến từ đó, hoặc sang một cái mới khi nó đến từ
                            // lịch sử.
                            if (!navController.popBackStack<Destination.ConversationTopics>(inclusive = false)) {
                                navController.navigate(Destination.ConversationTopics) {
                                    popUpTo<Destination.ConversationFeedback> { inclusive = true }
                                }
                            }
                        },
                    )
                }
            }
            composable<Destination.Leaderboard> {
                TabScreenWindow(selectedTab = Destination.Leaderboard, navController = navController) {
                    LeaderboardScreen(onPlayDuo = { navController.navigateToTab(Destination.Duo) })
                }
            }
            composable<Destination.Duo> {
                TabScreenWindow(selectedTab = Destination.Duo, navController = navController) {
                    DuoHomeScreen(
                        // Socket mới quyết định khi nào một match tồn tại, nên phòng chờ chỉ phát tín
                        // hiệu ở đây.
                        onMatchStarting = { navController.navigateToMatch() },
                        onOpenHistory = { navController.navigateSingleTop(Destination.DuoHistory) },
                        onOpenClasses = { navController.navigateSingleTop(Destination.GameClass) },
                        onOpenSkills = { navController.navigateSingleTop(Destination.GameSkills) },
                        onOpenLoadout = { navController.navigateSingleTop(Destination.GameLoadout) },
                        onOpenInventory = { navController.navigateToTab(Destination.Shop) },
                    )
                }
            }
            composable<Destination.DuoMatch> {
                ScreenWindow(bottomPadding = navBarBottom) {
                    DuoMatchScreen(
                        onFinished = { navController.replaceMatchWith(Destination.DuoResult) },
                        onLeft = { navController.replaceMatchWith(Destination.Duo) },
                        // Một thanh skill rỗng là chỗ duy nhất một người chơi biết được rằng cái thanh
                        // đó tồn tại, nên nó mở loadout *chồng lên* match chứ không rời match.
                        onOpenLoadout = { navController.navigate(Destination.GameLoadout) },
                    )
                }
            }
            composable<Destination.DuoResult> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    DuoResultScreen(
                        onPlayAgain = { navController.replaceResultWith(Destination.Duo) },
                        onBackToLobby = { navController.replaceResultWith(Destination.Duo) },
                        onOpenQuests = { navController.navigate(Destination.DailyQuests) },
                    )
                }
            }
            composable<Destination.DuoHistory> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    DuoHistoryScreen(
                        onBack = { navController.popBackStack() },
                        onOpenMatch = { matchId -> navController.navigate(Destination.DuoMatchDetail(matchId)) },
                    )
                }
            }
            composable<Destination.DuoMatchDetail> { entry ->
                val route = entry.toRoute<Destination.DuoMatchDetail>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    DuoMatchDetailScreen(
                        matchId = route.matchId,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable<Destination.Profile> {
                TabScreenWindow(selectedTab = Destination.Profile, navController = navController) {
                    // Việc chỉnh sửa giờ là một sheet bên trong màn hình này, không phải một route:
                    // xem [EditProfileSheet].
                    MyProfileScreen(onLogout = { coroutineScope.launch { app.logout() } })
                }
            }
            composable<Destination.Shop> {
                TabScreenWindow(selectedTab = Destination.Shop, navController = navController) {
                    CharacterHubScreen(onPlayDuo = { navController.navigateToTab(Destination.Duo) })
                }
            }
            composable<Destination.GameClass> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    ClassPickerScreen(onBack = { navController.popBackStack() })
                }
            }
            composable<Destination.GameSkills> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    SkillTreeScreen(
                        onBack = { navController.popBackStack() },
                        onOpenLoadout = { navController.navigate(Destination.GameLoadout) },
                    )
                }
            }
            composable<Destination.GameLoadout> {
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    LoadoutScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSkillTree = { navController.navigate(Destination.GameSkills) },
                    )
                }
            }
            composable<Destination.BenchmarkExam> { entry ->
                val route = entry.toRoute<Destination.BenchmarkExam>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    BenchmarkExamScreen(
                        capLevel = route.capLevel,
                        // Đằng nào cũng về lại lộ trình. Một lần đỗ thì đã cập nhật game profile trong
                        // cache rồi, nên cái banner nó đến từ đó đã mất vào lúc màn hình vẽ lại.
                        onExit = { navController.popBackStack() },
                    )
                }
            }
            composable<Destination.LessonGuide> { entry ->
                val route = entry.toRoute<Destination.LessonGuide>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    LessonGuideScreen(
                        lessonId = route.lessonId,
                        // Thay chỗ phần học: Back từ trận là về lộ trình.
                        onStartBattle = {
                            navController.navigate(Destination.Battle(route.lessonId)) {
                                popUpTo<Destination.LessonGuide> { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onExit = { navController.popBackStack() },
                    )
                }
            }
            composable<Destination.Battle> { entry ->
                val route = entry.toRoute<Destination.Battle>()
                ScreenWindow(bottomPadding = navBarBottom) {
                    BattleScreen(
                        lessonId = route.lessonId,
                        onFinished = {
                            navController.replaceBattleWith(Destination.BattleResult(route.lessonId))
                        },
                        onLeft = { navController.popBackStack() },
                    )
                }
            }
            composable<Destination.BattleResult> { entry ->
                val route = entry.toRoute<Destination.BattleResult>()
                ScreenWindow(bottomPadding = navBarBottom, elevated = true) {
                    BattleResultScreen(
                        lessonId = route.lessonId,
                        onBackToPath = { navController.replaceBattleResultWith(Destination.Learn) },
                        // Thay chỗ màn kết quả: Back từ phần sửa lỗi là về lộ trình, không về một
                        // trận đã xong.
                        onFixMistakes = { lessonId ->
                            navController.replaceBattleResultWith(Destination.Remediation(lessonId))
                        },
                        onOpenQuests = { navController.navigate(Destination.DailyQuests) },
                        onFightAgain = { lessonId ->
                            navController.navigate(Destination.Battle(lessonId)) {
                                popUpTo(Destination.BattleResult(lessonId)) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
            }
        }

        // Đặt sau NavHost trong cùng phần content, để graph của nó đã tại chỗ vào lúc đoạn này
        // chạy. Mở ra như một cú bấm thanh dưới: tab mà push gọi tên, với back stack của các tab
        // khác được lưu lại chứ không bỏ đi.
        LaunchedEffect(pushRoute) {
            val route = pushRoute ?: return@LaunchedEffect
            navController.navigateToTab(route.destination())
            // Màn nhiệm vụ và phiên ôn không phải tab: chúng mở chồng lên tab mà chúng được tới từ đó,
            // nên Back rơi vào lộ trình chứ không rơi ra khỏi app.
            if (route == PushRoute.QUESTS) navController.navigateSingleTop(Destination.DailyQuests)
            if (route == PushRoute.REVIEW) {
                navController.navigateSingleTop(Destination.ReviewSession)
            }
            onPushRouteConsumed()
        }
    }
}

/**
 * Bọc 5 tab chính kèm `NavigationBar` gắn trực tiếp vào từng cửa sổ tab: khi trượt mở màn chi
 * tiết hay bấm `<-` quay về, màn chi tiết trượt sạch phía trên — `NavigationBar` không còn chớp
 * hay nhảy đè lên màn đang trượt ra.
 */
@Composable
private fun TabScreenWindow(
    selectedTab: Destination,
    navController: NavController,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content()
            }
            NavigationBar {
                val haptic = LocalHapticFeedback.current
                BOTTOM_NAV_ITEMS.forEach { item ->
                    val selected = item.destination::class == selectedTab::class
                    val tabIx = remember { MutableInteractionSource() }
                    val tabPressed by tabIx.collectIsPressedAsState()
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!selected) navController.navigateToTab(item.destination)
                        },
                        interactionSource = tabIx,
                        icon = {
                            BouncingTabIcon(
                                selected = selected,
                                icon = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                            )
                        },
                        label = { Text(item.label) },
                        modifier = Modifier.pressScale(tabPressed, targetScale = 0.92f),
                    )
                }
            }
        }
    }
}

/**
 * Bọc mỗi màn hình trong một nền đục để hiệu ứng cửa sổ trượt hiện rõ mép, không bị trong suốt
 * chồng lên nhau. [elevated] vẽ đường viền mảnh bên trái thay cho shadowElevation để giữ 120 FPS.
 */
@Composable
private fun ScreenWindow(
    bottomPadding: Dp,
    elevated: Boolean = false,
    content: @Composable () -> Unit,
) {
    val edgeColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (elevated) {
                    Modifier.drawWithContent {
                        drawContent()
                        drawLine(
                            color = edgeColor,
                            start = Offset(0f, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomPadding),
        ) {
            content()
        }
    }
}

/** Icon tab đáy nảy nhẹ một nhịp (0.86 → 1.06 → 1.0) trên GPU khi vừa được chọn. */
@Composable
private fun BouncingTabIcon(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
) {
    val scale = remember { Animatable(1f) }
    var wasSelected by remember { androidx.compose.runtime.mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            scale.snapTo(0.86f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 200
                    1.06f at 110
                    1f at 200
                },
            )
        }
        wasSelected = selected
    }
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = Modifier.graphicsLayer {
            val s = scale.value
            scaleX = s
            scaleY = s
        },
    )
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.windowEnterTransition(): EnterTransition {
    val easing = A15EmphasizedDecelerate
    val fromTab = initialState.destination.tabIndex()
    val toTab = targetState.destination.tabIndex()
    if (fromTab != null && toTab != null && fromTab == toTab) return EnterTransition.None
    val duration = when {
        initialState.destination.hasGlSurface() || targetState.destination.hasGlSurface() -> GL_FADE_IN_MS
        fromTab != null && toTab != null -> TAB_ENTER_MS
        else -> DETAIL_ENTER_MS
    }
    return fadeIn(tween(duration, easing = easing))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.windowExitTransition(): ExitTransition {
    val easing = A15EmphasizedDecelerate
    val fromTab = initialState.destination.tabIndex()
    val toTab = targetState.destination.tabIndex()
    if (fromTab != null && toTab != null && fromTab == toTab) return ExitTransition.None
    val duration = when {
        initialState.destination.hasGlSurface() || targetState.destination.hasGlSurface() -> GL_FADE_OUT_MS
        fromTab != null && toTab != null -> TAB_EXIT_MS
        else -> DETAIL_EXIT_MS
    }
    return fadeOut(tween(duration, easing = easing))
}

private fun NavDestination?.hasGlSurface(): Boolean =
    this?.hierarchy?.any {
        it.hasRoute(Destination.Battle::class) || it.hasRoute(Destination.DuoMatch::class)
    } == true

private fun NavDestination?.isTab(destination: Destination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination::class) } == true

private fun NavDestination?.tabIndex(): Int? =
    BOTTOM_NAV_ITEMS.indexOfFirst { isTab(it.destination) }.takeIf { it >= 0 }

/** Tab mà một push mở ra. */
private fun PushRoute.destination(): Destination = when (this) {
    PushRoute.LEARN, PushRoute.QUESTS, PushRoute.REVIEW -> Destination.Learn
    PushRoute.LEADERBOARD -> Destination.Leaderboard
}

private fun NavController.navigateSingleTop(destination: Destination) {
    navigate(destination) { launchSingleTop = true }
}

private fun NavController.navigateToTab(destination: Destination) {
    navigate(destination) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

/** Phòng chờ có thể bắn cái này hơn một lần khi pha đang ổn định dần; [launchSingleTop] giữ nó còn một. */
private fun NavController.navigateToMatch() {
    navigate(Destination.DuoMatch) { launchSingleTop = true }
}

/** Một match đã xong hoặc bị bỏ dở thì không được còn với tới được bằng Back. */
private fun NavController.replaceMatchWith(destination: Destination) {
    navigate(destination) {
        popUpTo(Destination.DuoMatch) { inclusive = true }
        launchSingleTop = true
    }
}

/** Một battle đã xong thì không được còn với tới được bằng Back. */
private fun NavController.replaceBattleWith(destination: Destination) {
    navigate(destination) {
        popUpTo<Destination.Battle> { inclusive = true }
        launchSingleTop = true
    }
}

private fun NavController.replaceBattleResultWith(destination: Destination) {
    navigate(destination) {
        popUpTo<Destination.BattleResult> { inclusive = true }
        launchSingleTop = true
    }
}

private fun NavController.replaceResultWith(destination: Destination) {
    navigate(destination) {
        popUpTo(Destination.DuoResult) { inclusive = true }
        launchSingleTop = true
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

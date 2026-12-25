package com.kma.quiz_game.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
 * Chuyển cảnh trượt cửa sổ sắc nét:
 * - 5 tab đáy: màn cũ fadeOut siêu nhanh (55ms) không trượt để bấm liên tiếp vẫn 0% đè nhau;
 *   màn mới trượt nhẹ đúng hướng it/6 + fadeIn 160ms mượt mắt.
 * - Màn chi tiết & nút `<-`: trượt toàn màn hình 240ms vào / 220ms ra.
 * - Battle / DuoMatch: fade 160ms/120ms (không kéo trượt GLSurfaceView).
 */
private const val TAB_ENTER_MS = 170
private const val TAB_EXIT_MS = 55
private const val DETAIL_ENTER_MS = 240
private const val DETAIL_EXIT_MS = 220
private const val GL_FADE_IN_MS = 160
private const val GL_FADE_OUT_MS = 120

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
    val showBottomBar = BOTTOM_NAV_ITEMS.any { item ->
        currentDestination.isTab(item.destination)
    }

    // Giữ NavHost luôn đủ chiều cao toàn màn hình để thanh dưới trượt ẩn/hiện mượt mà
    // (không bóp lại chiều cao NavHost giữa chừng làm giật hoạt ảnh mở Nhiệm vụ/Ôn tập/Nói AI).
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val tabBottomPadding = if (bottomBarHeightPx > 0) {
        with(density) { bottomBarHeightPx.toDp() }
    } else {
        80.dp + navBarBottom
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
                .clipToBounds(),
            enterTransition = { windowEnterTransition(isPop = false) },
            exitTransition = { windowExitTransition(isPop = false) },
            popEnterTransition = { windowEnterTransition(isPop = true) },
            popExitTransition = { windowExitTransition(isPop = true) },
        ) {
            composable<Destination.Learn> {
                ScreenWindow(bottomPadding = tabBottomPadding) {
                    LearnScreen(
                        // Một cửa ải trên lộ trình là một monster, và trước nó là phần học của chính nó.
                        onLessonClick = { lessonId -> navController.navigate(Destination.LessonGuide(lessonId)) },
                        onStartBenchmark = { capLevel ->
                            navController.navigate(Destination.BenchmarkExam(capLevel))
                        },
                        onOpenConversation = { navController.navigate(Destination.ConversationTopics) },
                        onOpenQuests = { navController.navigate(Destination.DailyQuests) },
                        onOpenRemediation = { lessonId -> navController.navigate(Destination.Remediation(lessonId)) },
                        onOpenReview = { navController.navigate(Destination.ReviewSession) },
                        onOpenNotebook = { navController.navigate(Destination.MistakeNotebook) },
                        onOpenGrammar = { navController.navigate(Destination.GrammarStats) },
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
                        onOpenHistory = { navController.navigate(Destination.ConversationHistory) },
                        onStarted = { sessionId -> navController.navigate(Destination.ConversationChat(sessionId)) },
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
                ScreenWindow(bottomPadding = tabBottomPadding) {
                    LeaderboardScreen(onPlayDuo = { navController.navigateToTab(Destination.Duo) })
                }
            }
            composable<Destination.Duo> {
                ScreenWindow(bottomPadding = tabBottomPadding) {
                    DuoHomeScreen(
                        // Socket mới quyết định khi nào một match tồn tại, nên phòng chờ chỉ phát tín
                        // hiệu ở đây.
                        onMatchStarting = { navController.navigateToMatch() },
                        onOpenHistory = { navController.navigate(Destination.DuoHistory) },
                        onOpenClasses = { navController.navigate(Destination.GameClass) },
                        onOpenSkills = { navController.navigate(Destination.GameSkills) },
                        onOpenLoadout = { navController.navigate(Destination.GameLoadout) },
                        onOpenInventory = { navController.navigate(Destination.Shop) },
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
                ScreenWindow(bottomPadding = tabBottomPadding) {
                    // Việc chỉnh sửa giờ là một sheet bên trong màn hình này, không phải một route:
                    // xem [EditProfileSheet].
                    MyProfileScreen(onLogout = { coroutineScope.launch { app.logout() } })
                }
            }
            composable<Destination.Shop> {
                ScreenWindow(bottomPadding = tabBottomPadding) {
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

        // Ẩn/hiện trực tiếp (không chạy AnimatedVisibility song song đúng frame trượt vào Nhiệm vụ/Nói AI)
        if (showBottomBar) {
            NavigationBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { bottomBarHeightPx = it.height },
            ) {
                BOTTOM_NAV_ITEMS.forEach { item ->
                    val selected = currentDestination.isTab(item.destination)
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) navController.navigateToTab(item.destination)
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                            )
                        },
                        label = { Text(item.label) },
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
            if (route == PushRoute.QUESTS) navController.navigate(Destination.DailyQuests)
            if (route == PushRoute.REVIEW) {
                navController.navigate(Destination.ReviewSession) { launchSingleTop = true }
            }
            onPushRouteConsumed()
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

private fun AnimatedContentTransitionScope<NavBackStackEntry>.windowEnterTransition(
    isPop: Boolean,
): EnterTransition {
    val fromTab = initialState.destination.tabIndex()
    val toTab = targetState.destination.tabIndex()
    if (fromTab != null && toTab != null) {
        if (fromTab == toTab) return EnterTransition.None
        val dir = if (toTab > fromTab) {
            AnimatedContentTransitionScope.SlideDirection.Start
        } else {
            AnimatedContentTransitionScope.SlideDirection.End
        }
        return slideIntoContainer(dir, tween(TAB_ENTER_MS, easing = FastOutSlowInEasing)) { it / 6 } +
            fadeIn(tween(TAB_ENTER_MS, easing = FastOutSlowInEasing), initialAlpha = 0.2f)
    }
    if (initialState.destination.hasGlSurface() || targetState.destination.hasGlSurface()) {
        return fadeIn(tween(GL_FADE_IN_MS, easing = FastOutSlowInEasing))
    }
    return if (isPop) {
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.End,
            animationSpec = tween(DETAIL_EXIT_MS, easing = FastOutSlowInEasing),
        ) { it / 4 }
    } else {
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Start,
            animationSpec = tween(DETAIL_ENTER_MS, easing = FastOutSlowInEasing),
        ) { it }
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.windowExitTransition(
    isPop: Boolean,
): ExitTransition {
    val fromTab = initialState.destination.tabIndex()
    val toTab = targetState.destination.tabIndex()
    if (fromTab != null && toTab != null) {
        if (fromTab == toTab) return ExitTransition.None
        return fadeOut(tween(TAB_EXIT_MS, easing = FastOutSlowInEasing))
    }
    if (initialState.destination.hasGlSurface() || targetState.destination.hasGlSurface()) {
        return fadeOut(tween(GL_FADE_OUT_MS, easing = FastOutSlowInEasing))
    }
    return if (isPop) {
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.End,
            animationSpec = tween(DETAIL_EXIT_MS, easing = FastOutSlowInEasing),
        ) { it }
    } else {
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Start,
            animationSpec = tween(DETAIL_ENTER_MS, easing = FastOutSlowInEasing),
        ) { it / 4 }
    }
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

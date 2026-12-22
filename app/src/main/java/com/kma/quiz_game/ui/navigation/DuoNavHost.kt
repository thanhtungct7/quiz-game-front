package com.kma.quiz_game.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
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
import com.kma.quiz_game.ui.screens.battle.BattleResultScreen
import com.kma.quiz_game.ui.screens.battle.BattleScreen
import com.kma.quiz_game.ui.screens.guide.LessonGuideScreen
import com.kma.quiz_game.data.remote.dto.ConversationStatus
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
        currentDestination?.hierarchy?.any { it.hasRoute(item.destination::class) } == true
    }

    // Từ đây trở đi là đã đăng nhập: nói cho server biết nơi liên lạc với bản cài này. Cố gắng hết
    // sức thôi; app vẫn chạy y thế khi không có push. Quyền thì được xin sau, sau một battle thắng:
    // xem [BattleResultScreen].
    LaunchedEffect(Unit) { app.pushRepository.syncToken() }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BOTTOM_NAV_ITEMS.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.hasRoute(item.destination::class)
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTab(item.destination) },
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
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Learn,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<Destination.Learn> {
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
            composable<Destination.Remediation> { entry ->
                val route = entry.toRoute<Destination.Remediation>()
                RemediationScreen(
                    lessonId = route.lessonId,
                    onExit = {
                        if (!navController.popBackStack<Destination.Learn>(inclusive = false)) {
                            navController.navigateToTab(Destination.Learn)
                        }
                    },
                )
            }
            composable<Destination.MistakeNotebook> {
                MistakeNotebookScreen(
                    onBack = { navController.popBackStack() },
                    onStartReview = { navController.navigate(Destination.ReviewSession) { launchSingleTop = true } },
                )
            }
            composable<Destination.ReviewSession> {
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
            composable<Destination.GrammarStats> {
                GrammarStatsScreen(
                    onBack = { navController.popBackStack() },
                    onPractice = { point ->
                        navController.navigate(Destination.GrammarPractice(point.reviewKey, point.title)) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable<Destination.GrammarPractice> { entry ->
                val route = entry.toRoute<Destination.GrammarPractice>()
                GrammarPracticeScreen(
                    reviewKey = route.reviewKey,
                    title = route.title,
                    onExit = { navController.popBackStack() },
                )
            }
            composable<Destination.DailyQuests> {
                DailyQuestsScreen(onBack = { navController.popBackStack() })
            }
            composable<Destination.ConversationTopics> {
                ConversationTopicsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenHistory = { navController.navigate(Destination.ConversationHistory) },
                    onStarted = { sessionId -> navController.navigate(Destination.ConversationChat(sessionId)) },
                )
            }
            composable<Destination.ConversationHistory> {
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
            composable<Destination.ConversationChat> { entry ->
                val route = entry.toRoute<Destination.ConversationChat>()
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
            composable<Destination.ConversationFeedback> { entry ->
                val route = entry.toRoute<Destination.ConversationFeedback>()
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
            composable<Destination.Leaderboard> {
                LeaderboardScreen(onPlayDuo = { navController.navigate(Destination.Duo) })
            }
            composable<Destination.Duo> {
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
            composable<Destination.DuoMatch> {
                DuoMatchScreen(
                    onFinished = { navController.replaceMatchWith(Destination.DuoResult) },
                    onLeft = { navController.replaceMatchWith(Destination.Duo) },
                    // Một thanh skill rỗng là chỗ duy nhất một người chơi biết được rằng cái thanh
                    // đó tồn tại, nên nó mở loadout *chồng lên* match chứ không rời match.
                    onOpenLoadout = { navController.navigate(Destination.GameLoadout) },
                )
            }
            composable<Destination.DuoResult> {
                DuoResultScreen(
                    onPlayAgain = { navController.replaceResultWith(Destination.Duo) },
                    onBackToLobby = { navController.replaceResultWith(Destination.Duo) },
                    onOpenQuests = { navController.navigate(Destination.DailyQuests) },
                )
            }
            composable<Destination.DuoHistory> {
                DuoHistoryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenMatch = { matchId -> navController.navigate(Destination.DuoMatchDetail(matchId)) },
                )
            }
            composable<Destination.DuoMatchDetail> { entry ->
                val route = entry.toRoute<Destination.DuoMatchDetail>()
                DuoMatchDetailScreen(
                    matchId = route.matchId,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<Destination.Profile> {
                // Việc chỉnh sửa giờ là một sheet bên trong màn hình này, không phải một route:
                // xem [EditProfileSheet].
                MyProfileScreen(onLogout = { coroutineScope.launch { app.logout() } })
            }
            composable<Destination.Shop> {
                CharacterHubScreen(onPlayDuo = { navController.navigateToTab(Destination.Duo) })
            }
            composable<Destination.GameClass> {
                ClassPickerScreen(onBack = { navController.popBackStack() })
            }
            composable<Destination.GameSkills> {
                SkillTreeScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLoadout = { navController.navigate(Destination.GameLoadout) },
                )
            }
            composable<Destination.GameLoadout> {
                LoadoutScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSkillTree = { navController.navigate(Destination.GameSkills) },
                )
            }
            composable<Destination.BenchmarkExam> { entry ->
                val route = entry.toRoute<Destination.BenchmarkExam>()
                BenchmarkExamScreen(
                    capLevel = route.capLevel,
                    // Đằng nào cũng về lại lộ trình. Một lần đỗ thì đã cập nhật game profile trong
                    // cache rồi, nên cái banner nó đến từ đó đã mất vào lúc màn hình vẽ lại.
                    onExit = { navController.popBackStack() },
                )
            }
            composable<Destination.LessonGuide> { entry ->
                val route = entry.toRoute<Destination.LessonGuide>()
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
            composable<Destination.Battle> { entry ->
                val route = entry.toRoute<Destination.Battle>()
                BattleScreen(
                    lessonId = route.lessonId,
                    onFinished = {
                        navController.replaceBattleWith(Destination.BattleResult(route.lessonId))
                    },
                    onLeft = { navController.popBackStack() },
                )
            }
            composable<Destination.BattleResult> { entry ->
                val route = entry.toRoute<Destination.BattleResult>()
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

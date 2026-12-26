package com.kma.quiz_game.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kma.quiz_game.ui.screens.auth.ForgotPasswordScreen
import com.kma.quiz_game.ui.screens.auth.LoginScreen
import com.kma.quiz_game.ui.screens.auth.PendingVerification
import com.kma.quiz_game.ui.screens.auth.RegisterScreen
import com.kma.quiz_game.ui.screens.auth.ResetPasswordScreen
import com.kma.quiz_game.ui.screens.auth.VerifyEmailScreen

/**
 * Đăng nhập, Đăng ký (kèm xác minh email) và luồng đặt lại mật khẩu. Bị [RootNavHost] đổi sang [DuoNavHost] khi đã có
 * một session.
 *
 * Cố ý không có deep link nào dẫn vào đây: một scheme riêng như `quizgame://` thì trang web hay app
 * nào cũng gọi được, và app khác cũng khai báo được. Mã đặt lại 6 số được gõ hoặc dán bằng tay.
 */
@Composable
fun AuthNavHost() {
    val navController = rememberNavController()
    // Thuộc về Activity, nên sống qua lần xoay màn hình; VerifyEmailScreen lấy ra là hết.
    val pending: PendingVerification = viewModel()
    val verifyEmail = { email: String, password: String ->
        pending.put(email, password)
        navController.navigate(Destination.VerifyEmail)
    }
    var loginNotice by remember { mutableStateOf<String?>(null) }

    val easing = A15EmphasizedDecelerate
    val isDarkBg = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scrimAlpha = if (isDarkBg) 0.82f else 0.90f
    Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Destination.Login,
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(400, easing = easing),
                ) { it }
            },
            exitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(400, easing = easing),
                ) { (it * 0.28f).toInt() } + fadeOut(tween(400, easing = easing), targetAlpha = scrimAlpha)
            },
            popEnterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(340, easing = easing),
                ) { (it * 0.28f).toInt() } + fadeIn(tween(340, easing = easing), initialAlpha = scrimAlpha)
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(340, easing = easing),
                ) { it }
            },
        ) {
            composable<Destination.Login> {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    LoginScreen(
                        onNavigateToRegister = { navController.navigate(Destination.Register) },
                        onNavigateToForgotPassword = { navController.navigate(Destination.ForgotPassword) },
                        onVerifyEmail = verifyEmail,
                        notice = loginNotice,
                    )
                }
            }
            composable<Destination.Register> {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    RegisterScreen(
                        onNavigateToLogin = { navController.popBackStack() },
                        onVerifyEmail = verifyEmail,
                    )
                }
            }
            composable<Destination.VerifyEmail> {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    VerifyEmailScreen(
                        pending = pending,
                        onLost = {
                            loginNotice = "Hãy đăng nhập để tiếp tục xác minh email."
                            navController.backToLogin()
                        },
                        onNavigateToLogin = {
                            loginNotice = null
                            navController.backToLogin()
                        },
                    )
                }
            }
            composable<Destination.ForgotPassword> {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    ForgotPasswordScreen(
                        onNavigateToLogin = { navController.popBackStack() },
                        onCodeSent = { email ->
                            navController.navigate(Destination.ResetPassword(email = email))
                        },
                    )
                }
            }
            composable<Destination.ResetPassword> { entry ->
                val route = entry.toRoute<Destination.ResetPassword>()
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    ResetPasswordScreen(
                        email = route.email,
                        onResetComplete = {
                            loginNotice = "Đã đổi mật khẩu. Hãy đăng nhập bằng mật khẩu mới."
                            navController.backToLogin()
                        },
                        onRequestNewCode = { navController.navigate(Destination.ForgotPassword) },
                    )
                }
            }
        }
    }
}

/** Xoá cả stack, để Back không quay về một màn hình đang giữ mã đã tiêu hay mật khẩu đã gõ. */
private fun NavController.backToLogin() {
    navigate(Destination.Login) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

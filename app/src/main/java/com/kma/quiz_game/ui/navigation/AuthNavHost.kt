package com.kma.quiz_game.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

    NavHost(
        navController = navController,
        startDestination = Destination.Login,
    ) {
        composable<Destination.Login> {
            LoginScreen(
                onNavigateToRegister = { navController.navigate(Destination.Register) },
                onNavigateToForgotPassword = { navController.navigate(Destination.ForgotPassword) },
                onVerifyEmail = verifyEmail,
                notice = loginNotice,
            )
        }
        composable<Destination.Register> {
            RegisterScreen(
                onNavigateToLogin = { navController.popBackStack() },
                onVerifyEmail = verifyEmail,
            )
        }
        composable<Destination.VerifyEmail> {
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
        composable<Destination.ForgotPassword> {
            ForgotPasswordScreen(
                onNavigateToLogin = { navController.popBackStack() },
                onCodeSent = { email ->
                    navController.navigate(Destination.ResetPassword(email = email))
                },
            )
        }
        composable<Destination.ResetPassword> { entry ->
            val route = entry.toRoute<Destination.ResetPassword>()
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

/** Xoá cả stack, để Back không quay về một màn hình đang giữ mã đã tiêu hay mật khẩu đã gõ. */
private fun NavController.backToLogin() {
    navigate(Destination.Login) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

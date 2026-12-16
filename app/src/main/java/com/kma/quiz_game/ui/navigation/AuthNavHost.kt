package com.kma.quiz_game.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kma.quiz_game.ui.screens.auth.ForgotPasswordScreen
import com.kma.quiz_game.ui.screens.auth.LoginScreen
import com.kma.quiz_game.ui.screens.auth.RegisterScreen
import com.kma.quiz_game.ui.screens.auth.ResetPasswordScreen

/**
 * Đăng nhập, Đăng ký và luồng đặt lại mật khẩu. Bị [RootNavHost] đổi sang [DuoNavHost] khi đã có
 * một session.
 *
 * [resetToken] được đặt khi app mở ra bởi một link `quizgame://reset-password?token=...`; khi đó
 * luồng bắt đầu ở màn hình đặt lại thay vì màn hình Đăng nhập. Nó được báo lại qua
 * [onResetTokenConsumed] khi graph đã được dựng với nó, nên một lần quay máy hay một lần đăng nhập
 * về sau không làm người dùng rơi lại vào màn hình đặt lại.
 *
 * Cái link *thứ hai* mới là trường hợp đáng nói rõ, vì nó là trường hợp phổ biến: email đầu đã hết
 * hạn -- token sống mười lăm phút -- nên người học xin một cái nữa rồi bấm vào đó. Activity là
 * `singleTask`, nên nó tới qua `onNewIntent` dưới dạng một [resetToken] đã đổi trên một graph đã
 * dựng xong, và [startDestination] thì chỉ được đọc đúng một lần. Vì thế nó phải được điều hướng
 * tới; xem [resetTokenToShow].
 */
@Composable
fun AuthNavHost(resetToken: String? = null, onResetTokenConsumed: () -> Unit = {}) {
    val navController = rememberNavController()
    var loginNotice by remember { mutableStateOf<String?>(null) }

    // NavHost đọc startDestination một lần, nên ghim nó ở đây giúp việc điều hướng bên trong graph
    // vẫn chạy sau khi token bị xoá ở dưới.
    val startDestination = remember {
        if (resetToken != null) Destination.ResetPassword(resetToken) else Destination.Login
    }

    // Màn hình đặt lại hiện đang hiện token nào. Lưu lại (saved) chứ không chỉ remember: một
    // activity bị tạo lại sẽ đọc lại cái link đã khởi chạy nó, và lần phát lại đó không được tính
    // là một token mới rồi điều hướng lần nữa.
    var shownToken by rememberSaveable { mutableStateOf(resetToken) }

    LaunchedEffect(resetToken) {
        resetTokenToShow(incoming = resetToken, shown = shownToken)?.let { token ->
            shownToken = token
            navController.navigate(Destination.ResetPassword(token)) {
                // Thay cái màn hình đặt lại đã cũ thay vì xếp một cái thứ hai lên nó: bấm Back từ
                // một link mới thì không nên rơi vào một màn hình đang giữ một token server đã thu hồi.
                popUpTo<Destination.ResetPassword> { inclusive = true }
                launchSingleTop = true
            }
        }
        onResetTokenConsumed()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable<Destination.Login> {
            LoginScreen(
                onNavigateToRegister = { navController.navigate(Destination.Register) },
                onNavigateToForgotPassword = { navController.navigate(Destination.ForgotPassword) },
                notice = loginNotice,
            )
        }
        composable<Destination.Register> {
            RegisterScreen(onNavigateToLogin = { navController.popBackStack() })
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

/**
 * Token mà màn hình đặt lại phải được dịch tới, hoặc null để để nó ở nguyên chỗ.
 *
 * Chỉ có hai điều đáng quan tâm, và cả hai đều từng gây lỗi: một token không phải cái đang trên
 * màn hình thì phải được điều hướng tới, vì graph chỉ dựng một lần và nếu không thì nó sẽ cứ nộp
 * cái link đầu tiên mãi mãi -- mọi email mới đều bị từ chối là đã hết hạn, mà trong app không có
 * gì giải thích điều đó. Và *cùng* một token thì không bao giờ được điều hướng hai lần, không thì
 * một lần quay máy phát lại cái intent khởi chạy sẽ dựng lại màn hình ngay dưới những gì người học
 * đã gõ.
 */
internal fun resetTokenToShow(incoming: String?, shown: String?): String? =
    incoming?.takeIf { it != shown }

/**
 * Một token đã tiêu dùng thì không được còn với tới được bằng Back, mà cái deep link có thể đã làm
 * màn hình đặt lại thành điểm đến đầu tiên -- nên hãy xoá cả stack thay vì pop.
 */
private fun NavController.backToLogin() {
    navigate(Destination.Login) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

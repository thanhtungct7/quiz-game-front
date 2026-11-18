package com.kma.quiz_game.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.push.PushRoute

/**
 * Cái công tắc trên cùng giữa graph auth và graph app chính, điều khiển bởi việc có một session
 * nào được lưu trong [com.kma.quiz_game.data.remote.TokenStore] hay không. `null` là trạng thái
 * ngắn ngủi "chưa đọc DataStore", khác với "đã đăng xuất", nên một session đã lưu không bị nháy ra
 * thành màn hình Đăng nhập ở lần khởi động lạnh.
 *
 * [resetToken] là token từ một link `quizgame://reset-password?token=...`. Nó giữ graph auth mở
 * trong lúc session đang bị dẹp (MainActivity đăng xuất khi gặp một link như thế), nên màn hình
 * đặt lại không bao giờ nháy qua trên đường vào phòng chờ.
 *
 * [pushRoute] là nơi một push notification được bấm muốn đi tới. Chỉ graph chính mới đi theo được
 * nó, nên một người học đã đăng xuất thì giữ nó lại chờ và rơi vào đó khi họ đăng nhập.
 *
 * [AuthNavHost] được gọi từ đúng một chỗ, và đó là cố ý: hai chỗ gọi sẽ là hai composable với
 * Compose, và di chuyển qua lại giữa chúng sẽ dựng lại nav graph và làm mất state của nó.
 */
@Composable
fun RootNavHost(
    resetToken: String? = null,
    onResetTokenConsumed: () -> Unit = {},
    pushRoute: PushRoute? = null,
    onPushRouteConsumed: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val isLoggedIn by app.authRepository.isLoggedIn.collectAsState(initial = null)

    when {
        isLoggedIn == null && resetToken == null -> SplashScreen()
        isLoggedIn == false || resetToken != null ->
            AuthNavHost(resetToken = resetToken, onResetTokenConsumed = onResetTokenConsumed)
        else -> DuoNavHost(pushRoute = pushRoute, onPushRouteConsumed = onPushRouteConsumed)
    }
}

@Composable
private fun SplashScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

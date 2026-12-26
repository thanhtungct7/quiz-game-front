package com.kma.quiz_game.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import com.kma.quiz_game.ui.components.MotionDuration

/**
 * Cái công tắc trên cùng giữa graph auth và graph app chính, điều khiển bởi việc có một session
 * nào được lưu trong [com.kma.quiz_game.data.remote.TokenStore] hay không. `null` là trạng thái
 * ngắn ngủi "chưa đọc DataStore", khác với "đã đăng xuất", nên một session đã lưu không bị nháy ra
 * thành màn hình Đăng nhập ở lần khởi động lạnh.
 *
 * [pushRoute] là nơi một push notification được bấm muốn đi tới. Chỉ graph chính mới đi theo được
 * nó, nên một người học đã đăng xuất thì giữ nó lại chờ và rơi vào đó khi họ đăng nhập.
 */
@Composable
fun RootNavHost(
    pushRoute: PushRoute? = null,
    onPushRouteConsumed: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val isLoggedIn by app.authRepository.isLoggedIn.collectAsState(initial = null)

    Crossfade(
        targetState = isLoggedIn,
        animationSpec = tween(220, easing = MotionDuration.EmphasizedDecelerate),
        label = "rootNavCrossfade",
    ) { loggedIn ->
        when (loggedIn) {
            null -> SplashScreen()
            false -> AuthNavHost()
            true -> DuoNavHost(pushRoute = pushRoute, onPushRouteConsumed = onPushRouteConsumed)
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

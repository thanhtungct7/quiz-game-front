package com.kma.quiz_game

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import com.badlogic.gdx.backends.android.AndroidFragmentApplication
import com.kma.quiz_game.data.local.ThemeMode
import com.kma.quiz_game.data.push.PushRoute
import com.kma.quiz_game.data.security.SecurityGuard
import com.kma.quiz_game.data.security.SignatureVerifier
import com.kma.quiz_game.ui.navigation.RootNavHost
import com.kma.quiz_game.ui.theme.Quiz_gameTheme

private const val RESET_PASSWORD_SCHEME = "quizgame"
private const val RESET_PASSWORD_HOST = "reset-password"

/**
 * Là `FragmentActivity` chứ không phải `ComponentActivity` chỉ vì một lẽ: đấu trường battle chạy
 * trên libGDX, mà cách duy nhất libGDX hỗ trợ để sống trong một Activity nó không sở hữu là
 * `AndroidFragmentApplication` -- một Fragment, nên cần fragment manager để commit vào. Ngoài chỗ
 * này app không dùng fragment ở đâu nữa, và toàn bộ UI vẫn là Compose.
 *
 * [AndroidFragmentApplication.Callbacks] không phải thứ tuỳ chọn: khi đấu trường gắn vào, backend
 * của libGDX tìm nó trên activity chủ và sẽ throw nếu không thấy.
 */
class MainActivity : FragmentActivity(), AndroidFragmentApplication.Callbacks {
    /**
     * Token từ link `quizgame://reset-password?token=...`, giữ ở đây chứ không định tuyến như một
     * deep link của navigation: [RootNavHost] đổi qua lại giữa hai nav graph với NavController
     * riêng của mỗi bên, và một deep link không thể băng qua cú đổi đó một cách chắc chắn.
     */
    private val resetToken = mutableStateOf<String?>(null)

    /** Nơi mà push notification vừa được bấm muốn đi tới. Giữ và truyền xuống như [resetToken]. */
    private val pushRoute = mutableStateOf<PushRoute?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Trên bản release, phát hiện can thiệp chủ động (root / Frida / debugger / APK đã bị
        // ký lại) thì đóng app. Chỉ `isFatal`, không phải `hasAnyThreat`: xem SecurityGuard.
        // Và chỉ `MISMATCH`, không phải "không VALID": một bản release build thiếu keystore
        // chưa có gì để đối soát, đóng app lúc đó là tự hại mình chứ không chặn được ai.
        val threatReport = SecurityGuard.inspectThreats()
        val isRepackaged = SignatureVerifier.verify(this) == SignatureVerifier.Result.MISMATCH
        if (!BuildConfig.DEBUG && (threatReport.isFatal || isRepackaged)) {
            Toast.makeText(
                this,
                "Phát hiện môi trường không an toàn. Ứng dụng sẽ đóng.",
                Toast.LENGTH_LONG
            ).show()
            finishAffinity()
            return
        }

        // Bật FLAG_SECURE để chặn chụp ảnh/quay video màn hình và xoá cả ảnh xem trước trong
        // task switcher. Chỉ ở release: bản debug còn phải chụp màn hình để làm báo cáo.
        if (!BuildConfig.DEBUG) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        resetToken.value = intent?.resetTokenOrNull()
        // Một activity bị tạo lại vẫn mang theo intent đã khởi chạy nó; cú bấm sinh ra intent đó
        // thì đã được xử lý xong rồi.
        if (savedInstanceState == null) pushRoute.value = intent?.pushRouteOrNull()
        enableEdgeToEdge()
        setContent {
            val app = applicationContext as DuoGameApplication
            // Đọc ở ngoài theme, vì chính nó là thứ quyết định theme. Giá trị mặc định lưu trong
            // store là ThemeMode.SYSTEM, phân giải ra đúng hành vi mà Quiz_gameTheme vẫn tự làm
            // trước đây -- nên bản cài nào không chạm vào cái switch thì vẫn như cũ.
            val themeMode by app.settingsStore.themeMode.collectAsState(initial = ThemeMode.SYSTEM)

            Quiz_gameTheme(darkTheme = themeMode.isDark(isSystemInDarkTheme())) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val token by resetToken
                    val route by pushRoute

                    // Đặt lại mật khẩu xong là server thu hồi mọi refresh token, nên session trên
                    // máy này kiểu gì cũng hết giá trị -- kết thúc nó ngay từ đầu giúp app không
                    // chạy tiếp bằng chứng danh sắp hết tác dụng.
                    LaunchedEffect(token) {
                        if (token != null) app.logout()
                    }

                    RootNavHost(
                        resetToken = token,
                        onResetTokenConsumed = { resetToken.value = null },
                        pushRoute = route,
                        onPushRouteConsumed = { pushRoute.value = null },
                    )
                }
            }
        }
    }

    /**
     * Đấu trường xin được tắt -- trong thực tế là do khởi tạo GL thất bại.
     *
     * Cố ý bỏ qua. Trong một game libGDX thì đây là lúc kết thúc tiến trình, nhưng ở đây đấu
     * trường chỉ là phông nền cho một màn hình vẫn chơi tốt khi không có nó, và giết app vì một
     * sự cố đồ hoạ thì sẽ làm mất luôn trận đấu người chơi đang dở.
     */
    override fun exit() = Unit

    /** Activity là `singleTask`, nên một link hay notification được bấm trong lúc app đang mở sẽ
     * rơi vào đây. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.resetTokenOrNull()?.let { resetToken.value = it }
        intent.pushRouteOrNull()?.let { pushRoute.value = it }
    }
}

private fun Intent.resetTokenOrNull(): String? = data
    ?.takeIf { it.scheme == RESET_PASSWORD_SCHEME && it.host == RESET_PASSWORD_HOST }
    ?.getQueryParameter("token")
    ?.takeIf { it.isNotBlank() }

private fun Intent.pushRouteOrNull(): PushRoute? = PushRoute.fromWire(extras?.getString(PushRoute.EXTRA_KEY))

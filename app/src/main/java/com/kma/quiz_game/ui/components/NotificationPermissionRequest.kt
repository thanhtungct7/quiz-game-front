package com.kma.quiz_game.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.kma.quiz_game.R
import com.kma.quiz_game.data.push.PushRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Mời bật push notification, đúng một lần, ở lần đầu [ask] là true -- sau một battle thắng, khi
 * một lời nhắc giữ chuỗi ngày đã bắt đầu có ý nghĩa, chứ không phải lúc đăng nhập. Lý do đi trước;
 * hộp thoại hệ thống chỉ mở ra cho người học nào đồng ý với lý do đó.
 *
 * Được ghi nhận là đã hỏi bất kể người học trả lời thế nào: lời mời không nên quay lại sau mỗi
 * lesson. Người từ chối thì bật nó sau trong cài đặt hệ thống. Không mời gì cả khi bản build không
 * có Firebase project, vì sẽ chẳng có gì được gửi đi.
 */
@Composable
fun NotificationPermissionRequest(pushRepository: PushRepository, ask: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var offering by remember { mutableStateOf(false) }

    LaunchedEffect(ask) {
        if (!ask) return@LaunchedEffect
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted || !pushRepository.isAvailable || pushRepository.hasAskedForPermission.first()) {
            return@LaunchedEffect
        }
        offering = true
    }

    if (!offering) return

    val answer: (Boolean) -> Unit = { enable ->
        offering = false
        scope.launch { pushRepository.markPermissionAsked() }
        if (enable) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    BaseMascotDialog(
        mascotRes = R.drawable.mascot,
        title = "Nhắc bạn giữ chuỗi?",
        description = "Bật thông báo để được nhắc lúc 20h vào hôm bạn chưa học, " +
            "và biết ngay khi mùa giải mới bắt đầu.",
        onDismiss = { answer(false) },
        actions = {
            DuoButton(text = "Bật thông báo", onClick = { answer(true) })
            DuoButton(text = "Để sau", onClick = { answer(false) }, variant = DuoButtonVariant.Outline)
        },
    )
}

package com.kma.quiz_game.ui.game

import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.kma.quiz_game.ui.components.MotionDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.badlogic.gdx.backends.android.AndroidFragmentApplication

/**
 * Mặt vẽ của libGDX, nhúng trong cây Compose.
 *
 * libGDX cho đúng một cách để chạy bên trong một Activity nó không sở hữu -- một
 * [AndroidFragmentApplication] -- nên chỗ này dựng một [FragmentContainerView] và commit một cái
 * vào đó. Đó là lý do [com.kma.quiz_game.MainActivity] là một `FragmentActivity`, và là lý do nó
 * hiện thực [AndroidFragmentApplication.Callbacks].
 *
 * Mặt vẽ thì trong suốt và nằm *phía sau* HUD Compose: đấu trường vẽ trận đấu, còn câu hỏi, các
 * thanh và các nút thì do Compose vẽ chồng lên nó.
 */
@Composable
fun ArenaSurface(
    bridge: ArenaBridge,
    modifier: Modifier = Modifier,
    overlayColor: Color = Color(0xFF12101A),
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    // Không có FragmentActivity thì chẳng có chỗ nào để đặt cái mặt vẽ. HUD tự nó đã là một màn
    // hình trọn vẹn và chơi được, nên trận đấu cứ tiếp tục mà không có đấu trường chứ không sập.
    if (activity == null) return

    val containerId = remember { View.generateViewId() }
    val tag = remember { "$FRAGMENT_TAG-$containerId" }
    // Màn phủ Compose đè trên GLSurfaceView: không gắn alpha trực tiếp lên SurfaceView (dễ nháy đen
    // trên Android), chỉ fade màn phủ 1f -> 0f sau khi GL đã attach và vẽ frame đầu tiên.
    val veilAlpha = remember { Animatable(1f) }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                FragmentContainerView(viewContext).apply { id = containerId }
            },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = veilAlpha.value }
                .background(overlayColor),
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val isActive = remember(lifecycleOwner) { AtomicBoolean(false) }
    val initialDelayDone = remember(lifecycleOwner, bridge) { AtomicBoolean(false) }

    fun attachIfReady(manager: androidx.fragment.app.FragmentManager) {
        if (!isActive.get() || manager.isStateSaved || manager.findFragmentByTag(tag) != null) return
        ArenaFragment.pending = bridge
        manager.commitNow { add(containerId, ArenaFragment(), tag) }
        ArenaFragment.pending = null
    }

    // Đẩy attach sang 200ms (sau hẳn GL_FADE_IN_MS = 160ms), chờ frame thứ 2 (timeout 600ms)
    // rồi fade màn phủ tối 240ms theo curve cân đối để không còn giật mắt khi vào trận.
    LaunchedEffect(activity, containerId, lifecycleOwner, bridge) {
        withFrameNanos { }
        delay(200)
        initialDelayDone.set(true)
        bridge.firstFrameReady.set(false)
        attachIfReady(activity.supportFragmentManager)
        withTimeoutOrNull(600L) {
            while (!bridge.firstFrameReady.get()) {
                withFrameNanos { }
            }
        }
        if (isActive.get()) {
            veilAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 240, easing = CubicBezierEasing(0.22f, 0f, 0.12f, 1f)),
            )
        }
    }

    DisposableEffect(activity, containerId, lifecycleOwner, bridge) {
        val manager = activity.supportFragmentManager
        isActive.set(true)

        fun attach() {
            if (initialDelayDone.get()) attachIfReady(manager)
        }

        fun detach() {
            val existing = manager.findFragmentByTag(tag) ?: return
            if (activity.isFinishing) return
            manager.commitNow(allowStateLoss = true) { remove(existing) }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    isActive.set(true)
                    attach()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isActive.set(false)
                    if (activity.lifecycle.currentState == Lifecycle.State.RESUMED) detach()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            isActive.set(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
            ArenaFragment.pending = null
            detach()
        }
    }
}

/**
 * Ứng dụng libGDX, dưới dạng một Fragment.
 *
 * [AndroidFragmentApplication] *chính là* một Fragment -- nó nắm mặt GL, luồng render và các
 * callback vòng đời để tạm nghỉ chúng -- nên chỗ này kế thừa nó chứ không bọc nó. Bọc lại sẽ để
 * luồng render không có vòng đời nào để đi theo và giữ nó xoay tiếp sau khi màn hình đã đi.
 *
 * Cái bridge tới qua [pending] chứ không qua một tham số constructor vì framework tự dựng fragment
 * và đòi một constructor không tham số. Nó được đặt ngay trước cái transaction tạo ra fragment này
 * và bị xoá khi fragment đi, nên khoảng thời gian nó khác null là đúng một `commitNow` đồng bộ.
 */
class ArenaFragment : AndroidFragmentApplication() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        val bridge = pending ?: return null
        val config = AndroidApplicationConfiguration().apply {
            // Đấu trường là một phông nền, không phải một thế giới game: không cảm biến nào, giữ
            // nguyên thanh trạng thái Android (wifi, pin, đồng hồ) vì libGDX 1.13 mặc định bật
            // useImmersiveMode = true, và có kênh alpha để mặt Compose phía sau hiện xuyên qua.
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
            useImmersiveMode = false
            r = 8
            g = 8
            b = 8
            a = 8
        }
        return initializeForView(BattleArena(bridge), config)
    }

    companion object {
        var pending: ArenaBridge? = null
    }
}

private const val FRAGMENT_TAG = "battle-arena"

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

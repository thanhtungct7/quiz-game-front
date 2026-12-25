package com.kma.quiz_game.ui.game

import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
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
fun ArenaSurface(bridge: ArenaBridge, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    // Không có FragmentActivity thì chẳng có chỗ nào để đặt cái mặt vẽ. HUD tự nó đã là một màn
    // hình trọn vẹn và chơi được, nên trận đấu cứ tiếp tục mà không có đấu trường chứ không sập.
    if (activity == null) return

    val containerId = remember { View.generateViewId() }
    val tag = remember { "$FRAGMENT_TAG-$containerId" }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            FragmentContainerView(viewContext).apply { id = containerId }
        },
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    val isActive = remember(lifecycleOwner) { AtomicBoolean(false) }
    val initialDelayDone = remember(lifecycleOwner, bridge) { AtomicBoolean(false) }

    fun attachIfReady(manager: androidx.fragment.app.FragmentManager) {
        if (!isActive.get() || manager.isStateSaved || manager.findFragmentByTag(tag) != null) return
        ArenaFragment.pending = bridge
        manager.commitNow { add(containerId, ArenaFragment(), tag) }
        ArenaFragment.pending = null
    }

    // Trì hoãn attach() tới sau khi hiệu ứng fade-in 160ms hoàn tất để vào trận không khựng
    // bởi việc khởi tạo OpenGL context ngay giữa lúc màn hình đang hiện ra.
    LaunchedEffect(activity, containerId, lifecycleOwner, bridge) {
        withFrameNanos { }
        delay(200)
        initialDelayDone.set(true)
        attachIfReady(activity.supportFragmentManager)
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
            // Đấu trường là một phông nền, không phải một thế giới game: không cảm biến nào, và có
            // kênh alpha để mặt Compose phía sau nó vẫn hiện xuyên qua.
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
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

package com.kma.quiz_game.data.push

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.kma.quiz_game.data.remote.api.NotificationsApi
import com.kma.quiz_game.data.remote.dto.DEVICE_TYPE_ANDROID
import com.kma.quiz_game.data.remote.dto.DeviceRegistrationRequest
import com.kma.quiz_game.data.remote.dto.DeviceUnregistrationRequest
import com.kma.quiz_game.data.remote.throwIfUnsuccessful
import com.kma.quiz_game.data.repository.AuthRepository
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine

private val Context.pushDataStore by preferencesDataStore(name = "push")

/**
 * Phần đăng ký push của bản cài này với backend.
 *
 * Mọi lời gọi đều là cố gắng hết sức và không làm gì cả trong bản build không có Firebase project
 * (thiếu google-services.json): push là phần thêm, và không thứ gì khác trong app phải chờ nó.
 */
class PushRepository(
    private val context: Context,
    private val notificationsApi: NotificationsApi,
    private val authRepository: AuthRepository,
) {
    private object Keys {
        val ASKED_FOR_PERMISSION = booleanPreferencesKey("asked_for_notification_permission")
    }

    /** False khi bản build không mang google-services.json, nên Firebase chưa từng được khởi tạo. */
    val isAvailable: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    val hasAskedForPermission: Flow<Boolean> =
        context.pushDataStore.data.map { it[Keys.ASKED_FOR_PERMISSION] == true }

    suspend fun markPermissionAsked() {
        context.pushDataStore.edit { it[Keys.ASKED_FOR_PERMISSION] = true }
    }

    /** Gửi token hiện tại của bản cài này lên server. Gọi mỗi lần app khởi động ở trạng thái đã đăng nhập. */
    suspend fun syncToken(): Result<Unit> = runCatching {
        if (isAvailable) register(FirebaseMessaging.getInstance().token.await())
    }

    /** Token mà Firebase vừa cấp lại, chỉ có ý nghĩa khi đang có một tài khoản đăng nhập. */
    suspend fun registerIfSignedIn(token: String): Result<Unit> = runCatching {
        if (isAvailable && authRepository.isLoggedIn.first()) register(token)
    }

    /**
     * Chặn server push về bản cài này. Gọi lúc đăng xuất, khi session vẫn còn dùng được.
     *
     * Bản thân token được giữ chứ không xoá: xoá là Firebase đúc ngay một token mới, và
     * [registerIfSignedIn] có thể đem nó giao cho tài khoản vẫn đang đăng xuất. Lần đăng nhập kế
     * tiếp sẽ đăng ký đúng token đó cho người sở hữu nó vào lúc ấy.
     */
    suspend fun unregister(): Result<Unit> = runCatching {
        if (!isAvailable) return@runCatching
        val token = FirebaseMessaging.getInstance().token.await()
        notificationsApi.unregisterDevice(DeviceUnregistrationRequest(token)).throwIfUnsuccessful()
    }

    private suspend fun register(token: String) {
        notificationsApi
            .registerDevice(DeviceRegistrationRequest(fcmToken = token, deviceType = DEVICE_TYPE_ANDROID))
            .throwIfUnsuccessful()
    }
}

/** [Task] kiểu callback của Play services, gói lại thành một lời gọi suspend. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            error != null -> continuation.resumeWithException(error)
            task.isCanceled -> continuation.cancel()
            else -> continuation.resume(task.result)
        }
    }
}

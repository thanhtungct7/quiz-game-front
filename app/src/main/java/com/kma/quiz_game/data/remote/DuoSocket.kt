package com.kma.quiz_game.data.remote

import android.os.SystemClock
import android.util.Log
import com.kma.quiz_game.BuildConfig
import com.kma.quiz_game.data.remote.dto.DuoEvent
import com.kma.quiz_game.data.remote.dto.decodeDuoEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

private const val TAG = "DuoSocket"

/** Backoff khi kết nối lại. Server xử thua người chơi mất kết nối sau 30 giây, nên mọi lần thử --
 * 1 + 2 + 4 + 8 = 15 giây chờ cộng với các lần handshake -- đều phải nằm trong cửa sổ đó. */
private val RETRY_DELAYS_MS = longArrayOf(1_000, 2_000, 4_000, 8_000)

/**
 * Socket của match 1v1, bọc quanh [okhttp3.WebSocket].
 *
 * Access token đi trong header `Authorization` của handshake, không bao giờ trên URL: URL bị ghi vào
 * log của mọi proxy trên đường, và backend cũng từ chối `?token=`.
 *
 * @param tokenProvider phải trả về access token *còn mới*; nó được gọi lại trước mỗi lần kết nối
 *   lại, vì access token 30 phút có thể hết hạn trong lúc một socket đang mở.
 */
class DuoSocket(
    private val client: OkHttpClient,
    private val json: Json,
    private val tokenProvider: suspend () -> String?,
    baseUrl: String = BuildConfig.API_BASE_URL,
) {
    /** `API_BASE_URL` đã kết thúc bằng `/api/v1/`. OkHttp tự nâng cấp một URL http(s) lên
     * WebSocket, nên không cần thêm trường BuildConfig ws:// riêng. */
    private val endpoint = baseUrl.trimEnd('/') + "/duo/ws"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _events = MutableSharedFlow<DuoEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<DuoEvent> = _events.asSharedFlow()

    private var socket: WebSocket? = null
    private var connectJob: Job? = null

    /** Bật trong lúc một lệnh [close] do phía gọi chủ động vẫn đang diễn ra, để listener không kết nối lại. */
    @Volatile
    private var closedByUs = false

    val isConnected: Boolean get() = socket != null

    /** Mở socket nếu nó chưa mở. Gọi nhiều lần vẫn an toàn. */
    fun connect() {
        if (socket != null || connectJob?.isActive == true) return
        closedByUs = false
        connectJob = scope.launch { openWithRetries() }
    }

    /** Đóng hẳn: không kết nối lại, và listener thấy [DuoEvent.SocketClosed] với willRetry=false. */
    fun close() {
        closedByUs = true
        connectJob?.cancel()
        connectJob = null
        socket?.close(1000, "client closed")
        socket = null
    }

    /** Gửi một envelope. Không làm gì ngoài một cảnh báo khi socket đã chết -- phía gọi là những
     * cú bấm trên UI, và với một thất bại thì chẳng có gì hay hơn là đừng sập. */
    fun send(type: String, data: JsonObject = JsonObject(emptyMap())) {
        val target = socket
        if (target == null) {
            Log.w(TAG, "Dropping '$type': socket is not open")
            return
        }
        val frame = buildString {
            append("""{"type":"""")
            append(type)
            append("""","data":""")
            append(json.encodeToString(JsonObject.serializer(), data))
            append("}")
        }
        target.send(frame)
    }

    private suspend fun openWithRetries() {
        var attempt = 0
        while (true) {
            val token = tokenProvider()
            if (token == null) {
                Log.w(TAG, "No access token available; not connecting")
                _events.emit(DuoEvent.SocketClosed(willRetry = false))
                return
            }
            if (open(token)) return

            if (closedByUs || attempt >= RETRY_DELAYS_MS.size) {
                _events.emit(DuoEvent.SocketClosed(willRetry = false))
                return
            }
            _events.emit(DuoEvent.SocketClosed(willRetry = true))
            delay(RETRY_DELAYS_MS[attempt])
            attempt++
        }
    }

    /**
     * Mở một socket rồi suspend cho tới khi nó chết.
     *
     * @return true khi socket đóng vì chính ta yêu cầu, false khi nó tự rớt và phía gọi nên thử lại.
     */
    private suspend fun open(token: String): Boolean {
        val request = Request.Builder()
        .url(endpoint)
        .header("Authorization", "Bearer $token")
        .build()
        val closedCleanly = suspendCancellableCoroutine<Boolean> { continuation ->
            var resumed = false
            fun finish(clean: Boolean) {
                if (resumed) return
                resumed = true
                socket = null
                if (continuation.isActive) continuation.resumeWith(Result.success(clean))
            }

            val ws = client.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        socket = webSocket
                        _events.tryEmit(DuoEvent.SocketOpen)
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        // Đóng dấu thời gian ở đây, tại điểm sớm nhất mà frame tồn tại trên máy
                        // này, để độ lệch đồng hồ suy ra từ một snapshot không bị nhiễu bởi việc
                        // reducer hay UI mất bao lâu mới tới được nó. Dùng `elapsedRealtime` chứ
                        // không phải đồng hồ hệ thống: một match không được nhảy khi máy đồng bộ
                        // lại giờ.
                        val now = SystemClock.elapsedRealtime()
                        json.decodeDuoEvent(text, now)?.let { _events.tryEmit(it) }
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        webSocket.close(1000, null)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        Log.i(TAG, "Socket closed ($code) $reason")
                        // 1008 là server từ chối token -- thử lại với đúng token đó thì chỉ lặp
                        // vòng, nên coi đây là dứt điểm.
                        finish(closedByUs || code == 1008)
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        Log.w(TAG, "Socket failed (${response?.code})", t)
                        finish(closedByUs)
                    }
                },
            )
            continuation.invokeOnCancellation {
                runCatching { ws.close(1000, "cancelled") }
                socket = null
            }
        }
        return closedCleanly
    }
}

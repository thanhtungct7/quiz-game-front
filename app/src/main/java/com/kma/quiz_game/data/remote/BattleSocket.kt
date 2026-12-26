package com.kma.quiz_game.data.remote

import android.os.SystemClock
import android.util.Log
import com.kma.quiz_game.BuildConfig
import com.kma.quiz_game.data.remote.dto.BattleEvent
import com.kma.quiz_game.data.remote.dto.decodeBattleEvent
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


private const val TAG = "BattleSocket"

/**
 * Backoff khi kết nối lại, có chặn trên chứ không cạn kiệt.
 *
 * Socket rớt là kết thúc ngay một battle trong bài học -- server không giữ chỗ và không cho khoảng
 * thời gian ân hạn nào -- nên mấy lần thử lại này chỉ để đưa người chơi về được một trận *mới*.
 * Trước đây chúng dừng sau ba lần thử, tức là bảy giây: một server lâu hơn thế mới quay lại sẽ để
 * socket này chết suốt phần còn lại của session mà không có gì hồi sinh nó, và màn hình battle thì
 * ngồi với vòng xoay mãi mãi. Giờ cái thang đó phẳng ra ở [MAX_RETRY_DELAY_MS] và cứ thế tiếp tục;
 * [close] mới là thứ kết thúc nó, và đăng xuất là thứ gọi hàm đó.
 */
private val RETRY_DELAYS_MS = longArrayOf(1_000, 2_000, 4_000, 8_000)

/** Nơi cái thang ở trên phẳng ra, và nằm ở đó. */
private const val MAX_RETRY_DELAY_MS = 15_000L

/**
 * Socket của battle trong bài học, bọc quanh [okhttp3.WebSocket].
 *
 * Access token đi trong header `Authorization` của handshake, không bao giờ trên URL: URL bị ghi vào
 * log của mọi proxy trên đường, và backend cũng từ chối `?token=`.
 *
 * @param tokenProvider phải trả về access token *còn mới*; nó được gọi lại trước mỗi lần kết nối
 *   lại, vì access token 30 phút có thể hết hạn trong lúc một socket đang mở.
 */
class BattleSocket(
    private val client: OkHttpClient,
    private val json: Json,
    private val tokenProvider: suspend () -> String?,
    baseUrl: String = BuildConfig.API_BASE_URL,
) {
    /** `API_BASE_URL` đã kết thúc bằng `/api/v1/`. OkHttp tự nâng cấp một URL http(s) lên
     * WebSocket, nên không cần thêm trường BuildConfig ws:// riêng. */
    private val endpoint = baseUrl.trimEnd('/') + "/battles/ws"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _events = MutableSharedFlow<BattleEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<BattleEvent> = _events.asSharedFlow()

    @Volatile
    private var socket: WebSocket? = null
    private var connectJob: Job? = null

    /** Bật trong lúc một lệnh [close] do phía gọi chủ động vẫn đang diễn ra, để listener không kết nối lại. */
    @Volatile
    private var closedByUs = false

    /**
     * Chỉ true khi [openWithRetries] đang ngủ giữa hai lần thử.
     *
     * Đó là trạng thái duy nhất mà một lệnh [connect] mới có thể cắt ngang một cách hữu ích: có
     * người gọi xin socket là lý do thử ngay tốt hơn là ngồi hết phần còn lại của backoff mười
     * lăm giây. Một lần thử đang diễn ra thì được để yên, nên việc vào màn hình battle -- nơi kết
     * nối rồi bắt đầu, liền nhau -- không thể tự huỷ handshake của chính nó.
     */
    @Volatile
    private var waitingToRetry = false

    val isConnected: Boolean get() = socket != null

    /** Mở socket nếu nó chưa mở. Gọi nhiều lần vẫn an toàn. */
    fun connect() {
        if (socket != null) return
        closedByUs = false
        if (connectJob?.isActive == true && !waitingToRetry) return
        connectJob?.cancel()
        connectJob = scope.launch { openWithRetries() }
    }

    /** Đóng hẳn: không kết nối lại, và listener thấy [BattleEvent.SocketClosed] với
     * willRetry=false. */
    fun close() {
        closedByUs = true
        waitingToRetry = false
        connectJob?.cancel()
        connectJob = null
        socket?.close(1000, "client closed")
        socket = null
    }

    /** Gửi một envelope. Trả về false khi socket chưa mở hoặc hàng đợi gửi từ chối frame --
     * phía gọi cần biết để không khoá UI chờ một phản hồi sẽ không bao giờ tới. */
    fun send(type: String, data: JsonObject = JsonObject(emptyMap())): Boolean {
        val target = socket
        if (target == null) {
            Log.w(TAG, "Dropping '$type': socket is not open")
            return false
        }
        val frame = buildString {
            append("""{"type":"""")
            append(type)
            append("""","data":""")
            append(json.encodeToString(JsonObject.serializer(), data))
            append("}")
        }
        return target.send(frame)
    }

    private suspend fun openWithRetries() {
        var attempt = 0
        try {
            while (true) {
                val token = tokenProvider()
                // Không có token nghĩa là đã đăng xuất, mà thử lại bao nhiêu lần cũng không sửa được.
                if (token == null) {
                    Log.w(TAG, "No access token available; not connecting")
                    _events.emit(BattleEvent.SocketClosed(willRetry = false))
                    return
                }
                if (open(token)) return

                if (closedByUs) {
                    _events.emit(BattleEvent.SocketClosed(willRetry = false))
                    return
                }
                _events.emit(BattleEvent.SocketClosed(willRetry = true))
                waitingToRetry = true
                delay(RETRY_DELAYS_MS.getOrElse(attempt) { MAX_RETRY_DELAY_MS })
                waitingToRetry = false
                attempt++
            }
        } finally {
            waitingToRetry = false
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

        val closedCleanly = suspendCancellableCoroutine { continuation ->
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
                        _events.tryEmit(BattleEvent.SocketOpen)
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        // Đóng dấu thời gian ở đây, tại điểm sớm nhất mà frame tồn tại trên máy
                        // này, để độ lệch đồng hồ suy ra từ một snapshot không bị nhiễu bởi việc
                        // reducer hay UI mất bao lâu mới tới được nó. Dùng `elapsedRealtime` chứ
                        // không phải đồng hồ hệ thống: một trận đấu không được nhảy khi máy đồng
                        // bộ lại giờ.
                        val now = SystemClock.elapsedRealtime()
                        json.decodeBattleEvent(text, now)?.let { _events.tryEmit(it) }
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

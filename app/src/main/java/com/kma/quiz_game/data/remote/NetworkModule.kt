package com.kma.quiz_game.data.remote

import com.kma.quiz_game.BuildConfig
import com.kma.quiz_game.data.remote.api.AuthApi
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import okhttp3.CertificatePinner
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Dựng stack Retrofit/OkHttp. JSON của backend là snake_case; khớp với nó bằng một
 * [JsonNamingStrategy.SnakeCase] dùng chung toàn app giúp khỏi phải chú thích tay từng trường DTO. */
object NetworkModule {
    @OptIn(ExperimentalSerializationApi::class)
    val json = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    /**
     * SPKI pin của backend, bơm vào từ `app/build.gradle.kts`.
     *
     * Rỗng -- ví dụ khi trỏ về LAN để demo offline -- thì không ghim gì cả. Thà không có
     * pinning còn hơn ghim một pin sai: `CertificatePinner` không có chế độ "chỉ cảnh báo",
     * một pin lệch là mọi request đều chết bằng `SSLPeerUnverifiedException`.
     */
    private val certificatePins: List<String> =
        BuildConfig.CERTIFICATE_PINS.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        // BASIC thay cho BODY: tránh spam 344KB JSON lên logcat gây GC/khựng mỗi lần quay về tab Học.
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
    }

    private fun baseClientBuilder(): OkHttpClient.Builder {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)

        // Chỉ ghim ở bản release: bản debug còn phải đi qua Burp để lấy minh chứng kiểm thử,
        // và `debug-overrides` trong network_security_config đã mở sẵn user CA cho việc đó.
        if (!BuildConfig.DEBUG && BuildConfig.PINNED_HOST.isNotEmpty() && certificatePins.isNotEmpty()) {
            val pinner = CertificatePinner.Builder()
                .apply {
                    certificatePins.forEach { pin -> add(BuildConfig.PINNED_HOST, pin) }
                }
                .build()
            builder.certificatePinner(pinner)
        }
        return builder
    }
    private fun retrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    /** Không có AuthInterceptor -- chỉ dùng để dựng [AuthApi], nên lời gọi refresh không đệ quy. */
    fun buildAuthRetrofit(): Retrofit = retrofit(baseClientBuilder().build())

    /** Mang AuthInterceptor -- dùng cho mọi endpoint ngoài AuthApi. */
    fun buildAuthenticatedRetrofit(tokenStore: TokenStore, authApiProvider: () -> AuthApi): Retrofit {
        val client = baseClientBuilder()
            .addInterceptor(AuthInterceptor(tokenStore, authApiProvider))
            .build()
        return retrofit(client)
    }

    /**
     * Chính là [authenticated] nhưng nới chỗ cho một lời gọi AI chạy xong.
     *
     * Server cho nhà cung cấp AI 30 giây và thử lại một lần, nên một câu trả lời có thể mất tới cả
     * phút một cách hợp lý; read timeout 15 giây sẽ bỏ cuộc với một lượt hội thoại mà server vẫn
     * sắp trả lời -- và sắp lưu lại.
     *
     * Dẫn xuất từ client đã xác thực chứ không dựng mới, để hai bên dùng chung một
     * [AuthInterceptor]: cái lock của nó mới là thứ giữ cho nhiều lỗi 401 đồng thời chỉ dẫn tới
     * một lần refresh token, và một interceptor thứ hai sẽ tranh chấp với cái thứ nhất bằng một
     * refresh token đã bị thay rồi.
     */
    fun buildAiRetrofit(authenticated: Retrofit): Retrofit {
        val client = (authenticated.callFactory() as OkHttpClient).newBuilder()
            .readTimeout(AI_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
        return retrofit(client)
    }

    private const val AI_READ_TIMEOUT_SECONDS = 75L

    /**
     * Một client riêng cho socket của match duo.
     *
     * Read timeout 15 giây ở trên sẽ giết một socket chỉ đơn thuần đang rảnh -- chờ trong hàng đợi
     * ghép cặp có thể mất tới 300 giây một cách hợp lý -- nên ở đây việc đọc không bao giờ hết
     * giờ, và chính các gói ping của OkHttp mới là thứ phát hiện một kết nối đã chết thật.
     *
     * Nó cũng không mang AuthInterceptor: handshake tự gắn header `Authorization` bằng token
     * lấy ngay trước lúc kết nối (xem DuoSocket, BattleSocket), nên không có gì cho một
     * interceptor xen vào.
     */
    fun buildWebSocketClient(): OkHttpClient = baseClientBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
}

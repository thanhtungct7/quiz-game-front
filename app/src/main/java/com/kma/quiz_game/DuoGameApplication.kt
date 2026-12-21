package com.kma.quiz_game

import android.app.Application
import com.kma.quiz_game.data.local.AppDatabase
import com.kma.quiz_game.data.local.SettingsStore
import com.kma.quiz_game.data.local.WidgetStateStore
import com.kma.quiz_game.data.push.NotificationChannels
import com.kma.quiz_game.data.push.PushRepository
import com.kma.quiz_game.data.remote.BattleSocket
import com.kma.quiz_game.data.remote.DuoSocket
import com.kma.quiz_game.data.remote.FreshTokenProvider
import com.kma.quiz_game.data.remote.NetworkModule
import com.kma.quiz_game.data.remote.TokenStore
import com.kma.quiz_game.data.remote.api.AuthApi
import com.kma.quiz_game.data.remote.api.BattleApi
import com.kma.quiz_game.data.remote.api.ContentApi
import com.kma.quiz_game.data.remote.api.ConversationApi
import com.kma.quiz_game.data.remote.api.DuoApi
import com.kma.quiz_game.data.remote.api.GameApi
import com.kma.quiz_game.data.remote.api.NotificationsApi
import com.kma.quiz_game.data.remote.api.ProfileApi
import com.kma.quiz_game.data.remote.api.ProgressApi
import com.kma.quiz_game.data.remote.api.QuestApi
import com.kma.quiz_game.data.remote.api.ReviewApi
import com.kma.quiz_game.data.remote.api.UsersApi
import com.kma.quiz_game.data.repository.AuthRepository
import com.kma.quiz_game.data.repository.BattleRepository
import com.kma.quiz_game.data.repository.ConversationRepository
import com.kma.quiz_game.data.repository.DuoRepository
import com.kma.quiz_game.data.repository.GameRepository
import com.kma.quiz_game.data.repository.LearnRepository
import com.kma.quiz_game.data.repository.ProfileRepository
import com.kma.quiz_game.data.repository.QuestRepository
import com.kma.quiz_game.data.repository.ReviewRepository
import com.kma.quiz_game.data.security.LegacyTokenCleanup
import com.kma.quiz_game.data.widget.WidgetSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class DuoGameApplication : Application() {

    /** Sống lâu hơn mọi màn hình: FCM token khi được cấp lại phải về tới server dù không có UI nào. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    private val tokenStore: TokenStore by lazy { TokenStore(this) }

    /** Public, khác với [tokenStore]: activity đọc theme trước khi có màn hình nào tồn tại, còn
     * màn hình profile thì ghi vào nó. Cố ý sống sót qua lần đăng xuất -- xem [SettingsStore]. */
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }

    /** Thứ mà widget ngoài màn hình chính vẽ ra, và là nơi duy nhất ghi vào nó. Bị xoá khi đăng
     * xuất, khác với [settingsStore]: chuỗi ngày thuộc về tài khoản, không thuộc về bản cài. */
    private val widgetStateStore: WidgetStateStore by lazy { WidgetStateStore(this) }
    private val widgetSync: WidgetSync by lazy { WidgetSync(this, widgetStateStore) }

    // Không xác thực -- không mang AuthInterceptor, nên AuthApi.refresh() không bao giờ gọi đệ quy.
    private val authRetrofit by lazy { NetworkModule.buildAuthRetrofit() }
    private val authApi: AuthApi by lazy { authRetrofit.create(AuthApi::class.java) }

    private val authenticatedRetrofit by lazy {
        NetworkModule.buildAuthenticatedRetrofit(tokenStore) { authApi }
    }
    private val usersApi: UsersApi by lazy { authenticatedRetrofit.create(UsersApi::class.java) }
    private val contentApi: ContentApi by lazy { authenticatedRetrofit.create(ContentApi::class.java) }
    private val progressApi: ProgressApi by lazy { authenticatedRetrofit.create(ProgressApi::class.java) }

    val authRepository: AuthRepository by lazy { AuthRepository(authApi, usersApi, tokenStore) }

    private val profileApi: ProfileApi by lazy { authenticatedRetrofit.create(ProfileApi::class.java) }

    /** Nắm cả tài khoản (tên, bio, avatar) và cái card tổng hợp mà profile RPG cùng modal công
     * khai vẽ ra. Xem [ProfileRepository] để biết vì sao hai thứ này ở cùng một chỗ. */
    val profileRepository: ProfileRepository by lazy {
        ProfileRepository(usersApi, profileApi, widgetSync)
    }

    val learnRepository: LearnRepository by lazy {
        LearnRepository(contentApi, progressApi, database.courseContentDao())
    }

    private val gameApi: GameApi by lazy { authenticatedRetrofit.create(GameApi::class.java) }

    /**
     * Dùng chung cho cả hai chế độ chơi, không riêng duo: battle trong bài học và match duo đều
     * lấy thanh skill cùng chỉ số class từ đúng ba endpoint này.
     */
    val gameRepository: GameRepository by lazy { GameRepository(gameApi) }

    private val questApi: QuestApi by lazy { authenticatedRetrofit.create(QuestApi::class.java) }

    /** Nhiệm vụ hằng ngày của hôm nay, dùng chung cho banner trên lộ trình và màn hình nhiệm vụ. */
    val questRepository: QuestRepository by lazy {
        QuestRepository(questApi, gameRepository, profileRepository)
    }

    private val duoApi: DuoApi by lazy { authenticatedRetrofit.create(DuoApi::class.java) }

    /** OkHttp client riêng: socket của match phải được phép nằm im lâu hơn nhiều so với read
     * timeout 15 giây mà stack REST dùng. */
    private val duoSocket: DuoSocket by lazy {
        val freshToken = FreshTokenProvider(usersApi, tokenStore)
        DuoSocket(
            client = NetworkModule.buildWebSocketClient(),
            json = NetworkModule.json,
            tokenProvider = freshToken::invoke,
        )
    }

    val duoRepository: DuoRepository by lazy {
        DuoRepository(duoApi, duoSocket, NetworkModule.json, widgetSync)
    }

    private val battleApi: BattleApi by lazy { authenticatedRetrofit.create(BattleApi::class.java) }

    /** Một socket riêng, không dùng của duo: hai giao thức, hai engine phía server, và một
     * battle không được phép bị dẹp bởi bất cứ chuyện gì xảy ra trong một match. */
    private val battleSocket: BattleSocket by lazy {
        val freshToken = FreshTokenProvider(usersApi, tokenStore)
        BattleSocket(
            client = NetworkModule.buildWebSocketClient(),
            json = NetworkModule.json,
            tokenProvider = freshToken::invoke,
        )
    }

    val battleRepository: BattleRepository by lazy {
        BattleRepository(battleApi, battleSocket, widgetSync)
    }

    /** Retrofit riêng: một câu trả lời của AI có thể lâu hơn read timeout 15 giây của stack REST. */
    private val conversationApi: ConversationApi by lazy {
        NetworkModule.buildAiRetrofit(authenticatedRetrofit).create(ConversationApi::class.java)
    }

    val conversationRepository: ConversationRepository by lazy { ConversationRepository(conversationApi) }

    private val reviewApi: ReviewApi by lazy { authenticatedRetrofit.create(ReviewApi::class.java) }

    /** Cổng sửa lỗi sau trận, sổ lỗi sai và ôn tập ngắt quãng. */
    val reviewRepository: ReviewRepository by lazy { ReviewRepository(reviewApi) }

    private val notificationsApi: NotificationsApi by lazy {
        authenticatedRetrofit.create(NotificationsApi::class.java)
    }

    val pushRepository: PushRepository by lazy {
        PushRepository(this, notificationsApi, authRepository)
    }

    override fun onCreate() {
        super.onCreate()
        // Trước khi bất cứ thứ gì đọc tới token: trên một bản cài nâng cấp từ phiên bản cũ,
        // token plaintext của store cũ vẫn còn nằm trên đĩa. Xem LegacyTokenCleanup.
        LegacyTokenCleanup.purge(this)
        // Trước khi có push nào kịp tới: một notification gửi vào channel chưa tồn tại sẽ bị
        // bỏ rơi.
        NotificationChannels.createAll(this)
    }

    /**
     * Push token được trả lại trước tiên, lúc session còn xác thực được lời gọi đó -- không thì
     * bản cài này cứ tiếp tục nhận nhắc nhở của tài khoản vừa đăng xuất.
     *
     * Đăng xuất sẽ thu hồi refresh token, nên socket cũng phải đi trước việc đó -- không thì nó
     * giữ một kết nối mở bằng chứng danh mà server vừa ném đi, rồi lại lấy đó mà kết nối lại.
     */
    suspend fun logout() {
        pushRepository.unregister()
        duoRepository.disconnect()
        battleRepository.disconnect()
        authRepository.logout()
        profileRepository.clear()
        reviewRepository.clear()
        gameRepository.clear()
        questRepository.clear()
        // Cuối cùng, và sau khi session đã mất: widget là mảnh duy nhất của tài khoản này còn
        // nằm trên màn hình khi app đã đóng, nên nó không được tiếp tục hiện chuỗi ngày của
        // người vừa đăng xuất.
        widgetSync.onSignedOut()
    }
}

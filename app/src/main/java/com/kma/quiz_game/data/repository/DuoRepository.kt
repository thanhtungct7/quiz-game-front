package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.remote.DuoSocket
import com.kma.quiz_game.data.remote.api.DuoApi
import com.kma.quiz_game.data.remote.dto.AnswerResultDto
import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChatMessageDto
import com.kma.quiz_game.data.remote.dto.DuoActiveEffectDto
import com.kma.quiz_game.data.remote.dto.DuoClientEvent
import com.kma.quiz_game.data.remote.dto.DuoErrorCode
import com.kma.quiz_game.data.remote.dto.DuoEvent
import com.kma.quiz_game.data.remote.dto.DuoLeaderboardDto
import com.kma.quiz_game.data.remote.dto.DuoMatchDetailDto
import com.kma.quiz_game.data.remote.dto.DuoMatchSummaryDto
import com.kma.quiz_game.data.remote.dto.DuoPlayerDto
import com.kma.quiz_game.data.remote.dto.DuoRoomPreviewDto
import com.kma.quiz_game.data.remote.dto.DuoSettingsDto
import com.kma.quiz_game.data.remote.dto.DuoSkillUsedDto
import com.kma.quiz_game.data.remote.dto.DuoStatsDto
import com.kma.quiz_game.data.remote.dto.LeaderboardScope
import com.kma.quiz_game.data.remote.dto.MatchFinishedDto
import com.kma.quiz_game.data.remote.dto.OpponentAnsweredDto
import com.kma.quiz_game.data.widget.WidgetSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING }

/**
 * Trần mana, lấy từ `app/services/game/combat.py`.
 *
 * Nhân đôi ở đây chỉ để vẽ một cái thanh dưới dạng phân số: mọi con số mana có ý nghĩa đều được
 * tính trên server và về theo đường truyền, và không hành vi nào của client bị chặn theo giá trị này.
 */
const val MAX_MANA = 100

/**
 * Một session duo hiện đang ở đâu.
 *
 * Năm trạng thái, không phải bảy: cặp IN_ROUND / ROUND_REVEAL cũ mô tả xem đang tới lượt ai, mà
 * giờ chẳng còn ai chơi theo lượt nữa. Việc có câu hỏi trên màn hình hay không là
 * [DuoSession.hasQuestion], và nó đảo rất nhiều lần trong cùng một pha FIGHTING, độc lập với việc
 * đối thủ đang làm gì.
 */
enum class DuoPhase { IDLE, QUEUEING, ROOM_WAITING, MATCHED, FIGHTING, FINISHED }

/**
 * Toàn bộ góc nhìn phía client về một session duo.
 *
 * Cố ý là một snapshot phẳng, bất biến chứ không phải state riêng cho từng màn hình: việc ghép
 * cặp, bản thân match và màn hình kết quả là ba điểm đến cùng đọc một session đang diễn ra, và
 * session phải sống sót qua việc chuyển qua lại giữa chúng.
 *
 * Mọi mốc thời gian ở đây -- [deadlineAt], [lockoutEndsAt], [stunnedUntil] -- đều nằm trên đồng hồ
 * của *server*, và [serverOffsetMs] là thứ chuyển một số đọc `elapsedRealtime` cục bộ sang thang
 * đó. Lưu các hạn chót chứ không lưu đồng hồ đếm ngược chính là thứ cho phép đấu trường vẽ ở 60
 * fps từ một luồng về mười lần mỗi giây.
 */
data class DuoSession(
    val connection: ConnectionState = ConnectionState.DISCONNECTED,
    val phase: DuoPhase = DuoPhase.IDLE,
    val me: DuoPlayerDto? = null,
    val opponent: DuoPlayerDto? = null,
    val settings: DuoSettingsDto = DuoSettingsDto(),
    val matchId: String? = null,
    val roomCode: String? = null,
    val hostId: String? = null,
    /** False trong phòng bạn bè, nơi chủ phòng vẫn phải gửi `match.start`. */
    val autoStart: Boolean = true,
    val queuePosition: Int = 0,
    val queueWaitedSeconds: Int = 0,
    val queueTimedOut: Boolean = false,

    // --- bộ câu hỏi --------------------------------------------------------
    /** Match được rút ra với bao nhiêu câu hỏi. Cả hai bộ đều bắt đầu dài bằng con số này. */
    val deckSize: Int = 0,
    /** Người chơi này còn phải trả lời đúng bao nhiêu câu, tính cả câu đang trên màn hình. */
    val myDeckRemaining: Int = 0,
    val opponentDeckRemaining: Int = 0,
    /** Token dùng để trả lời câu hỏi đang trên màn hình. Null khi đang ở giữa hai câu hỏi. */
    val questionToken: String? = null,
    val question: ChallengeDto? = null,
    /** True khi câu hỏi này đến lượt lại sau một câu trả lời sai. */
    val questionRetry: Boolean = false,
    val myOptionId: String? = null,
    val answerResult: AnswerResultDto? = null,

    // --- chiến đấu ---------------------------------------------------------
    val myScore: Int = 0,
    val opponentScore: Int = 0,
    val myHp: Int = 0,
    val opponentHp: Int = 0,
    val myMaxHp: Int = 0,
    val opponentMaxHp: Int = 0,
    val mana: Int = 0,
    val combo: Int = 0,
    val opponentCombo: Int = 0,
    /**
     * Cú đánh gần nhất đối thủ giáng lên ta, kèm một bộ đếm bên cạnh.
     *
     * Chính bộ đếm là thứ làm nó thành một sự kiện chứ không phải một trạng thái: hai cú đánh y
     * như nhau liên tiếp là hai thứ phải dựng hoạt ảnh, mà chỉ so payload với nhau thì sẽ bỏ sót
     * cái thứ hai.
     */
    val lastIncoming: OpponentAnsweredDto? = null,
    val incomingSeq: Int = 0,
    /** Lần niệm gần nhất của bên nào cũng được, và cùng cái mẹo bộ đếm đó. */
    val lastSkill: DuoSkillUsedDto? = null,
    val skillSeq: Int = 0,
    /** Các option sai mà một skill REMOVE_OPTIONS đã ẩn khỏi mắt ta. Xoá ở mỗi câu hỏi mới. */
    val removedOptionIds: List<String> = emptyList(),
    val effects: List<DuoActiveEffectDto> = emptyList(),

    // --- đồng hồ -----------------------------------------------------------
    /** Cộng vào một số đọc `elapsedRealtime` cục bộ để ra đồng hồ của server. */
    val serverOffsetMs: Long = 0,
    /** Khi nào match được phân định bằng máu nếu không ai gục hay giải xong bộ câu hỏi của mình. */
    val deadlineAt: Long = 0,
    /** Khi mốc này còn ở tương lai thì người chơi đang đọc kết quả vừa rồi. */
    val lockoutEndsAt: Long = 0,
    /** Khi mốc này còn ở tương lai thì người chơi không trả lời hay niệm skill được. */
    val stunnedUntil: Long = 0,
    val roundTripMs: Long = 0,

    val opponentConnected: Boolean = true,
    val opponentGraceSeconds: Int = 0,
    val finished: MatchFinishedDto? = null,
    val chat: List<ChatMessageDto> = emptyList(),
    val lastError: DuoErrorCode? = null,
    /**
     * Tăng lên ở mỗi frame lỗi.
     *
     * Cùng một mã hai lần liên tiếp -- hai cú bấm vào một skill khi không còn mana -- là hai sự
     * kiện mà màn hình phải nháy hai lần, nhưng chỉ [lastError] thì không đổi, nên một phép so
     * trạng thái sẽ bỏ sót cái thứ hai. Giữ thuần khiết (một bộ đếm, không phải một cái đồng hồ)
     * để reducer vẫn test được.
     */
    val errorSeq: Int = 0,
) {
    val isHost: Boolean get() = me != null && me.id == hostId

    val hasQuestion: Boolean get() = questionToken != null

    /** True khi một câu trả lời đã được chốt, hoặc khi kết quả của câu vừa rồi còn trên màn hình. */
    val hasAnswered: Boolean get() = myOptionId != null

    val isInMatch: Boolean
        get() = phase == DuoPhase.MATCHED || phase == DuoPhase.FIGHTING

    val myHpFraction: Float get() = if (myMaxHp <= 0) 0f else myHp.toFloat() / myMaxHp

    val opponentHpFraction: Float
        get() = if (opponentMaxHp <= 0) 0f else opponentHp.toFloat() / opponentMaxHp

    val manaFraction: Float get() = (mana.toFloat() / MAX_MANA).coerceIn(0f, 1f)

    /** Người chơi này đã bỏ lại sau lưng bao nhiêu câu hỏi của mình. */
    val myCleared: Int get() = (deckSize - myDeckRemaining).coerceAtLeast(0)

    val opponentCleared: Int get() = (deckSize - opponentDeckRemaining).coerceAtLeast(0)

    /** Đồng hồ của server, suy ra từ một số đọc `elapsedRealtime` cục bộ. */
    fun serverNowMs(localNowMs: Long): Long = localNowMs + serverOffsetMs

    /** True khi người chơi đang đọc kết quả vừa rồi và chưa có câu hỏi nào lên. */
    fun inLockout(localNowMs: Long): Boolean =
        lockoutEndsAt > 0 && serverNowMs(localNowMs) < lockoutEndsAt

    fun isStunned(localNowMs: Long): Boolean =
        stunnedUntil > 0 && serverNowMs(localNowMs) < stunnedUntil

    /** Số milli giây còn lại trên đồng hồ match. Bằng không khi đã hết giờ, hoặc khi chưa rõ. */
    fun matchRemainingMs(localNowMs: Long): Long =
        if (deadlineAt <= 0) 0 else (deadlineAt - serverNowMs(localNowMs)).coerceAtLeast(0)

    /** True khi một skill còn có thể niệm được -- một match đang chạy mà ta không ngồi ngoài. */
    fun canCastSkill(localNowMs: Long): Boolean =
        phase == DuoPhase.FIGHTING && !isStunned(localNowMs)
}

/**
 * Nắm WebSocket duo và state session mà nó sinh ra, cộng thêm lớp bọc mỏng quanh các endpoint REST
 * của duo.
 *
 * Phạm vi toàn application: socket sống lâu hơn bất cứ ViewModel đơn lẻ nào, nên rời màn hình
 * match (hay để nó bị tạo lại vì một lần đổi cấu hình) không bao giờ làm rơi một match đang diễn ra.
 */
class DuoRepository(
    private val duoApi: DuoApi,
    private val socket: DuoSocket,
    private val json: Json,
    private val widgetSync: WidgetSync,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val _session = MutableStateFlow(DuoSession())
    val session: StateFlow<DuoSession> = _session.asStateFlow()

    init {
        scope.launch {
            socket.events.collect { event ->
                _session.update { reduce(it, event) }
                // Cả hai chế độ đều kết toán qua cùng một chuỗi ngày, nên một match được tính cho
                // widget ngoài màn hình chính đúng như một battle trong bài học.
                if (event is DuoEvent.MatchFinished) {
                    event.data.streak?.let { widgetSync.onSettlement(it.dayStreak, it.bestDayStreak) }
                }
            }
        }
    }

    // --- Vòng đời của socket -----------------------------------------------

    fun connect() {
        if (_session.value.connection == ConnectionState.CONNECTED) return
        _session.update {
            it.copy(
                connection = if (it.isInMatch) ConnectionState.RECONNECTING
                else ConnectionState.CONNECTING,
            )
        }
        socket.connect()
    }

    /** Dẹp hoàn toàn -- dùng lúc đăng xuất, khi token mà socket đã xác thực bằng nó bị thu hồi. */
    fun disconnect() {
        socket.close()
        _session.value = DuoSession()
    }

    // --- Các hành động -----------------------------------------------------

    fun joinQueue(settings: DuoSettingsDto) {
        val safe = settings.coerced()
        _session.update {
            it.copy(
                phase = DuoPhase.QUEUEING,
                settings = safe,
                queuePosition = 0,
                queueWaitedSeconds = 0,
                queueTimedOut = false,
                lastError = null,
            )
        }
        socket.send(DuoClientEvent.QUEUE_JOIN, safe.toJsonObject())
    }

    fun leaveQueue() {
        socket.send(DuoClientEvent.QUEUE_LEAVE)
    }

    fun createRoom(settings: DuoSettingsDto) {
        val safe = settings.coerced()
        _session.update { it.copy(settings = safe, lastError = null) }
        socket.send(DuoClientEvent.ROOM_CREATE, safe.toJsonObject())
    }

    fun joinRoom(roomCode: String) {
        _session.update { it.copy(lastError = null) }
        socket.send(DuoClientEvent.ROOM_JOIN, buildJsonObject { put("room_code", roomCode.normalizeRoomCode()) })
    }

    /** Chỉ chủ phòng; bất cứ ai khác sẽ nhận lại một frame lỗi `NOT_HOST`. */
    fun startMatch() {
        socket.send(DuoClientEvent.MATCH_START)
    }

    /**
     * Trả lời câu hỏi đang trên màn hình.
     *
     * Bắn ngay ở chính cú bấm: server tính giờ câu trả lời từ lúc nó đẩy câu hỏi cho *người chơi
     * này* và trả lời nhanh hơn thì đánh mạnh hơn, nên một bước xác nhận sẽ tiêu điểm thưởng tốc
     * độ vào một lần đổi ý. Token là token của chính session -- phía gọi không thể trả lời một câu
     * hỏi đã đóng.
     */
    fun submitAnswer(optionId: String) {
        val current = _session.value
        val token = current.questionToken ?: return
        if (current.myOptionId != null) return
        _session.update { it.copy(myOptionId = optionId) }
        socket.send(
            DuoClientEvent.ANSWER_SUBMIT,
            buildJsonObject {
                put("token", token)
                put("option_id", optionId)
            },
        )
    }

    /**
     * Niệm một skill đã trang bị.
     *
     * Khác với việc trả lời, chuyện này không gắn với một câu hỏi: một lá khiên hay một lần hồi
     * máu vẫn đáng niệm trong lúc người chơi đang đọc phần giải thích vừa rồi và đối thủ thì vẫn
     * đang vung tay.
     */
    fun useSkill(skillCode: String) {
        if (_session.value.phase != DuoPhase.FIGHTING) return
        socket.send(
            DuoClientEvent.SKILL_USE,
            buildJsonObject { put("skill_code", skillCode) },
        )
    }

    /** Đo một lượt đi về và giữ cho độ lệch đồng hồ trung thực giữa các snapshot. */
    fun ping(nowMs: Long) {
        socket.send(
            DuoClientEvent.PING,
            buildJsonObject { put("client_time_ms", nowMs) },
        )
    }

    /**
     * Rời một phòng, hoặc bỏ dở một match đang diễn ra -- mà server thì luôn tính đó là một lần
     * thua, bất kể tỷ số lúc ấy là bao nhiêu.
     *
     * Huỷ một phòng *đang chờ* thì im lặng trên đường truyền: server dẹp phòng mà không phát đi
     * gì cả, nên phòng chờ phải tự đưa mình về trạng thái rảnh ở đây.
     */
    fun leaveMatch() {
        socket.send(DuoClientEvent.MATCH_LEAVE)
        _session.update {
            if (it.phase == DuoPhase.ROOM_WAITING) {
                it.copy(phase = DuoPhase.IDLE, roomCode = null, opponent = null, matchId = null)
            } else {
                it
            }
        }
    }

    fun sendChat(message: String) {
        val trimmed = message.trim().take(MAX_CHAT_LENGTH)
        if (trimmed.isEmpty()) return
        socket.send(DuoClientEvent.CHAT_SEND, buildJsonObject { put("message", trimmed) })
    }

    /**
     * Gọi khi màn hình kết quả đã được xem, trả session về phòng chờ.
     *
     * Dựng lại từ một [DuoSession] mới chứ không sao chép chính là cách xoá sạch state chiến đấu:
     * máu, mana, combo, bộ câu hỏi và các hiệu ứng đang có đều thuộc về match vừa kết thúc, và
     * mang bất cứ thứ nào trong số đó sang phòng chờ kế tiếp sẽ vẽ một thanh máu vơi một nửa trên
     * một match còn chưa bắt đầu.
     */
    fun acknowledgeResult() {
        _session.update {
            DuoSession(
                connection = it.connection,
                me = it.me,
                settings = it.settings,
            )
        }
    }

    fun clearError() {
        _session.update { it.copy(lastError = null, queueTimedOut = false) }
    }

    // --- REST --------------------------------------------------------------

    suspend fun stats(): Result<DuoStatsDto> = runCatching { duoApi.getMyStats() }

    suspend fun leaderboard(
        limit: Int = DEFAULT_LEADERBOARD_LIMIT,
        scope: String = LeaderboardScope.CURRENT,
    ): Result<DuoLeaderboardDto> = runCatching { duoApi.getLeaderboard(limit, scope) }

    suspend fun matches(limit: Int = DEFAULT_HISTORY_PAGE, offset: Int = 0): Result<List<DuoMatchSummaryDto>> =
        runCatching { duoApi.listMatches(limit, offset) }

    suspend fun match(matchId: String): Result<DuoMatchDetailDto> =
        runCatching { duoApi.getMatch(matchId) }

    suspend fun previewRoom(roomCode: String): Result<DuoRoomPreviewDto> =
        runCatching { duoApi.previewRoom(roomCode.normalizeRoomCode()) }

    private fun DuoSettingsDto.toJsonObject(): JsonObject =
        json.encodeToJsonElement(DuoSettingsDto.serializer(), this).jsonObject

    companion object {
        const val MAX_CHAT_LENGTH = 200
        const val DEFAULT_LEADERBOARD_LIMIT = 50
        const val DEFAULT_HISTORY_PAGE = 20

        /** Mã phòng gồm 6 ký tự từ một bộ chữ không có I/O/0/1, và server thì viết hoa bất cứ thứ
         * gì nó nhận được -- nên ở đây cũng làm thế và bỏ mọi thứ không thể có trong một mã. */
        const val ROOM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        const val ROOM_CODE_LENGTH = 6

        fun String.normalizeRoomCode(): String =
            uppercase().filter { it in ROOM_CODE_ALPHABET }.take(ROOM_CODE_LENGTH)

        /**
         * Mẩu logic thật duy nhất trong file này, giữ thuần khiết để có thể unit-test trên JVM mà
         * không cần socket, không cần server và không cần framework Android.
         */
        fun reduce(state: DuoSession, event: DuoEvent): DuoSession = when (event) {
            DuoEvent.SocketOpen -> state.copy(connection = ConnectionState.CONNECTED)

            is DuoEvent.SocketClosed -> state.copy(
                connection = if (event.willRetry) ConnectionState.RECONNECTING
                else ConnectionState.DISCONNECTED,
            )

            // Mang theo `active_match_id` khi server vẫn còn giữ một match cho ta; cái
            // `match.resume` dựng lại nó thì tự tới sau.
            is DuoEvent.Connected -> state.copy(
                connection = ConnectionState.CONNECTED,
                me = event.data.user,
                matchId = event.data.activeMatchId ?: state.matchId,
            )

            is DuoEvent.QueueWaiting -> state.copy(
                phase = DuoPhase.QUEUEING,
                queuePosition = event.data.position,
                queueWaitedSeconds = event.data.waitedSeconds,
            )

            DuoEvent.QueueLeft -> state.copy(phase = DuoPhase.IDLE, queuePosition = 0, queueWaitedSeconds = 0)

            DuoEvent.QueueTimeout -> state.copy(phase = DuoPhase.IDLE, queueTimedOut = true)

            is DuoEvent.RoomCreated -> state.copy(
                phase = DuoPhase.ROOM_WAITING,
                matchId = event.data.matchId,
                roomCode = event.data.roomCode,
                settings = event.data.settings,
                hostId = state.me?.id,
            )

            // Một match từ hàng đợi ngẫu nhiên thì đã chạy rồi, nên nó vào thẳng màn hình match.
            // Một phòng bạn bè thì không: cả hai người chơi ở lại phòng chờ tới khi chủ phòng bắt
            // đầu, không thì chủ phòng sẽ thấy một màn hình match mà chẳng có cách nào khai mở.
            is DuoEvent.MatchFound -> state.copy(
                phase = if (event.data.autoStart) DuoPhase.MATCHED else DuoPhase.ROOM_WAITING,
                autoStart = event.data.autoStart,
                matchId = event.data.matchId,
                roomCode = event.data.roomCode ?: state.roomCode,
                opponent = event.data.opponent,
                settings = event.data.settings,
                hostId = event.data.hostId,
                myScore = 0,
                opponentScore = 0,
                opponentConnected = true,
                finished = null,
                chat = emptyList(),
                // Mọi thứ match trước để lại. Một cặp thanh cũ vẽ lên mặt một đối thủ mới thì còn
                // tệ hơn là một cặp thanh rỗng.
                deckSize = 0,
                myDeckRemaining = 0,
                opponentDeckRemaining = 0,
                questionToken = null,
                question = null,
                questionRetry = false,
                myOptionId = null,
                answerResult = null,
                myHp = 0,
                opponentHp = 0,
                myMaxHp = 0,
                opponentMaxHp = 0,
                mana = 0,
                combo = 0,
                opponentCombo = 0,
                lastIncoming = null,
                lastSkill = null,
                removedOptionIds = emptyList(),
                effects = emptyList(),
                deadlineAt = 0,
                lockoutEndsAt = 0,
                stunnedUntil = 0,
            )

            // Frame duy nhất nói thẳng ra cả hai giá trị cực đại, và là frame đầu tiên mang theo
            // đồng hồ của server -- đấu trường không vẽ được một hạn chót trước khi nó biết độ lệch.
            is DuoEvent.MatchStarted -> state.copy(
                phase = DuoPhase.FIGHTING,
                matchId = event.data.matchId,
                serverOffsetMs = event.data.serverTimeMs - event.receivedAtMs,
                deckSize = event.data.deckSize,
                myDeckRemaining = event.data.deckSize,
                opponentDeckRemaining = event.data.deckSize,
                deadlineAt = event.data.deadlineAt,
                myHp = event.data.yourHp,
                myMaxHp = event.data.yourMaxHp,
                opponentHp = event.data.opponentHp,
                opponentMaxHp = event.data.opponentMaxHp,
                mana = event.data.yourMana,
                combo = 0,
                opponentCombo = 0,
                lockoutEndsAt = 0,
                stunnedUntil = 0,
            )

            is DuoEvent.QuestionPush -> state.copy(
                phase = DuoPhase.FIGHTING,
                questionToken = event.data.token,
                question = event.data.question,
                questionRetry = event.data.retry,
                myDeckRemaining = event.data.deckRemaining,
                myOptionId = null,
                answerResult = null,
                // Phần hé lộ của một skill chỉ áp cho đúng câu hỏi nó được niệm lên.
                removedOptionIds = emptyList(),
            )

            /**
             * Đóng câu hỏi ngay khi kết quả về tới. Hãy để ý thứ không được sao lại: máu của chính
             * ta. Một câu trả lời không còn làm mất máu nữa, mà lấy nó từ đây sẽ cho phép một frame
             * cũ xoá bỏ một cú đánh đối thủ đã giáng xuống rồi.
             */
            is DuoEvent.AnswerResult -> state.copy(
                questionToken = null,
                answerResult = event.data,
                myOptionId = event.data.optionId,
                myScore = event.data.yourScore,
                mana = event.data.yourMana,
                combo = event.data.yourCombo,
                myDeckRemaining = event.data.yourDeckRemaining,
                opponentHp = event.data.opponentHp,
                lockoutEndsAt = event.data.lockoutEndsAt,
            )

            // Cú đánh đã giáng xuống trên server rồi; đây không phải một dự đoán.
            is DuoEvent.OpponentAnswered -> state.copy(
                myHp = event.data.yourHp,
                opponentScore = event.data.opponentScore,
                opponentCombo = event.data.opponentCombo,
                opponentDeckRemaining = event.data.opponentDeckRemaining,
                stunnedUntil = maxOf(state.stunnedUntil, event.data.yourStunnedUntil),
                lastIncoming = event.data,
                incomingSeq = state.incomingSeq + 1,
            )

            /**
             * Snapshot là nguồn chân lý cho mọi thanh trên màn hình, và nó cũng là nơi độ lệch
             * đồng hồ đến từ đó -- tính lại ở mỗi frame chứ không đàm phán một lần, nên một chiếc
             * máy ngủ giữa match sẽ tự chỉnh lại trong vòng một phần mười giây.
             */
            is DuoEvent.StateTick -> state.copy(
                phase = if (state.phase == DuoPhase.FINISHED) state.phase else DuoPhase.FIGHTING,
                serverOffsetMs = event.data.t - event.receivedAtMs,
                myHp = event.data.yourHp,
                myMaxHp = event.data.yourMaxHp,
                mana = event.data.yourMana,
                combo = event.data.yourCombo,
                myScore = event.data.yourScore,
                myDeckRemaining = event.data.yourDeckRemaining,
                opponentHp = event.data.opponentHp,
                opponentMaxHp = event.data.opponentMaxHp,
                opponentCombo = event.data.opponentCombo,
                opponentScore = event.data.opponentScore,
                opponentDeckRemaining = event.data.opponentDeckRemaining,
                deadlineAt = event.data.deadlineAt,
                lockoutEndsAt = event.data.lockoutEndsAt,
                stunnedUntil = event.data.stunnedUntil,
                effects = event.data.effects,
            )

            // Kết nối lại giữa match: dựng lại màn hình từ phiên bản chân lý của server, tính cả
            // câu hỏi đang trên màn hình.
            is DuoEvent.MatchResume -> state.copy(
                connection = ConnectionState.CONNECTED,
                phase = DuoPhase.FIGHTING,
                matchId = event.data.matchId,
                opponent = event.data.opponent,
                settings = event.data.settings,
                serverOffsetMs = event.data.serverTimeMs - event.receivedAtMs,
                deckSize = event.data.deckSize,
                myDeckRemaining = event.data.yourDeckRemaining,
                opponentDeckRemaining = event.data.opponentDeckRemaining,
                deadlineAt = event.data.deadlineAt,
                questionToken = event.data.token,
                question = event.data.question,
                questionRetry = false,
                // Option không được gửi lại, nên một câu hỏi được giao về mà vẫn còn mở là câu
                // người chơi này còn chưa trả lời.
                myOptionId = null,
                answerResult = null,
                myScore = event.data.yourScore,
                opponentScore = event.data.opponentScore,
                myHp = event.data.yourHp,
                myMaxHp = event.data.yourMaxHp,
                opponentHp = event.data.opponentHp,
                opponentMaxHp = event.data.opponentMaxHp,
                mana = event.data.yourMana,
                combo = event.data.yourCombo,
                opponentCombo = event.data.opponentCombo,
                lockoutEndsAt = event.data.lockoutEndsAt,
                stunnedUntil = event.data.stunnedUntil,
                effects = event.data.effects,
                removedOptionIds = emptyList(),
                lastIncoming = null,
                lastSkill = null,
                finished = null,
            )

            is DuoEvent.OpponentDisconnected -> state.copy(
                opponentConnected = false,
                opponentGraceSeconds = event.data.graceSeconds,
            )

            DuoEvent.OpponentReconnected -> state.copy(opponentConnected = true, opponentGraceSeconds = 0)

            is DuoEvent.MatchFinished -> state.copy(
                phase = DuoPhase.FINISHED,
                finished = event.data,
                myScore = event.data.yourScore,
                opponentScore = event.data.opponentScore,
                myHp = event.data.yourHpLeft,
                opponentHp = event.data.opponentHpLeft,
                questionToken = null,
                stunnedUntil = 0,
            )

            // Gửi cho cả hai người chơi. `private` chỉ về cho người niệm, và đó là thứ mang theo
            // các option mà một lần hé lộ đã ẩn khỏi mắt ta.
            is DuoEvent.SkillUsed -> state.copy(
                myHp = event.data.yourHp,
                opponentHp = event.data.opponentHp,
                mana = event.data.yourMana,
                // Một TIME_PENALTY giáng lên ta sẽ đẩy mốc này ra xa, và màn hình phải nói ra ngay
                // thay vì chờ tới một phần mười giây cho snapshot kế tiếp.
                lockoutEndsAt = if (event.data.lockoutEndsAt > 0) event.data.lockoutEndsAt
                else state.lockoutEndsAt,
                lastSkill = event.data,
                skillSeq = state.skillSeq + 1,
                removedOptionIds = event.data.private?.removedOptionIds
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { state.removedOptionIds + it }
                    ?: state.removedOptionIds,
            )

            is DuoEvent.Chat -> state.copy(chat = state.chat + event.data)

            is DuoEvent.Pong -> state.copy(
                roundTripMs = (event.receivedAtMs - event.data.clientTimeMs).coerceAtLeast(0),
            )

            is DuoEvent.Failed -> when (val code = event.data.errorCode) {
                // Bấm một option trễ một nhịp sau khi câu hỏi đã đóng là chuyện thường ngày, không
                // phải thứ để cắt ngang người chơi -- nhưng cú bấm phải được nhả ra, không thì màn
                // hình ngồi với một đáp án đã chọn mà chẳng có gì phân định nó.
                DuoErrorCode.QUESTION_CLOSED, DuoErrorCode.INVALID_OPTION ->
                    state.copy(myOptionId = null)

                // Server đóng một phòng nằm im bằng lỗi này rồi dẹp nó đi, nên ngồi lại trong
                // phòng chờ sau đó là chờ một phòng không còn tồn tại.
                DuoErrorCode.ROOM_NOT_FOUND -> if (state.phase == DuoPhase.ROOM_WAITING) {
                    state.copy(
                        phase = DuoPhase.IDLE,
                        roomCode = null,
                        opponent = null,
                        lastError = code,
                        errorSeq = state.errorSeq + 1,
                    )
                } else {
                    state.copy(lastError = code, errorSeq = state.errorSeq + 1)
                }

                // Năng lượng được kiểm tra lúc ta vào hàng đợi, nên lần từ chối này nghĩa là match
                // chưa bao giờ mở. Nằm lại QUEUEING sẽ là chờ một lượt xếp hàng server đã bỏ đi.
                DuoErrorCode.NOT_ENOUGH_ENERGY -> state.copy(
                    phase = DuoPhase.IDLE,
                    lastError = code,
                    errorSeq = state.errorSeq + 1,
                )

                else -> state.copy(lastError = code, errorSeq = state.errorSeq + 1)
            }
        }
    }
}

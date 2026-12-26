package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.remote.BattleSocket
import com.kma.quiz_game.data.remote.api.BattleApi
import com.kma.quiz_game.data.remote.dto.BattleClientEvent
import com.kma.quiz_game.data.remote.dto.BattleErrorCode
import com.kma.quiz_game.data.remote.dto.BattleEvent
import com.kma.quiz_game.data.remote.dto.BattleFinishedDto
import com.kma.quiz_game.data.remote.dto.BattleHistoryDto
import com.kma.quiz_game.data.remote.dto.BattleSkillUsedDto
import com.kma.quiz_game.data.remote.dto.BattleActiveEffectDto
import com.kma.quiz_game.data.remote.dto.BattleAnswerResultDto
import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import com.kma.quiz_game.data.remote.dto.CourseMonstersDto
import com.kma.quiz_game.data.remote.dto.MonsterCatalogDto
import com.kma.quiz_game.data.remote.dto.MonsterDto
import com.kma.quiz_game.data.remote.dto.MonsterPreviewDto
import com.kma.quiz_game.data.remote.dto.MonsterSwingDto
import com.kma.quiz_game.data.widget.WidgetSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Một battle trong bài học hiện đang ở đâu.
 *
 * Bốn trạng thái, không phải sáu: cặp IN_ROUND / ROUND_REVEAL cũ mô tả xem đang tới lượt ai, mà
 * giờ chẳng còn ai chơi theo lượt nữa. Việc có câu hỏi trên màn hình hay không là
 * [BattleSession.hasQuestion], và nó có thể đảo nhiều lần trong cùng một pha FIGHTING.
 */
enum class BattlePhase { IDLE, STARTING, FIGHTING, FINISHED }

/**
 * Toàn bộ góc nhìn phía client về một battle trong bài học.
 *
 * Một snapshot phẳng, bất biến, giống [DuoSession]: màn hình battle và màn hình kết quả là hai
 * điểm đến cùng đọc một trận đấu đang diễn ra, và trận đấu phải sống sót qua việc chuyển qua lại
 * giữa chúng.
 *
 * Mọi mốc thời gian ở đây -- [castEndsAt], [lockoutEndsAt] -- đều nằm trên đồng hồ của *server*,
 * và [serverOffsetMs] là thứ chuyển một số đọc cục bộ sang thang đó. Lưu các hạn chót chứ không
 * lưu tiến độ chính là thứ cho phép đấu trường vẽ một cái vòng mượt ở 60 fps từ một luồng về mười
 * lần mỗi giây.
 */
data class BattleSession(
    val connection: ConnectionState = ConnectionState.DISCONNECTED,
    val phase: BattlePhase = BattlePhase.IDLE,
    val battleId: String? = null,
    val lessonId: String? = null,
    val lessonTitle: String = "",
    val monster: MonsterDto? = null,
    val monsterHp: Int = 0,
    val monsterMaxHp: Int = 0,
    val hp: Int = 0,
    val maxHp: Int = 0,
    val mana: Int = 0,
    val combo: Int = 0,
    /** Lesson có bao nhiêu câu hỏi -- không phải trận đấu sẽ hỏi bao nhiêu câu. */
    val questionsInPool: Int = 0,
    /** Lớn hơn không khi bộ câu hỏi đã đi hết một vòng; lặp lại thì không còn làm tiến độ lesson nhích. */
    val poolPass: Int = 0,
    /** Token dùng để trả lời câu hỏi đang trên màn hình. Null khi đang ở giữa hai câu hỏi. */
    val questionToken: String? = null,
    val question: ChallengeDto? = null,
    /** Những gì người chơi này đã trả lời: một option, hoặc các ô của một câu hỏi ORDER theo thứ
     * tự chúng được xếp xuống. Rỗng cho tới khi một câu trả lời được chốt. */
    val myOptionIds: List<String> = emptyList(),
    val answerResult: BattleAnswerResultDto? = null,
    /** Các option sai mà một skill REMOVE_OPTIONS đã ẩn đi. Xoá ở mỗi câu hỏi mới. */
    val removedOptionIds: List<String> = emptyList(),
    val effects: List<BattleActiveEffectDto> = emptyList(),

    // --- đồng hồ -----------------------------------------------------------
    /** Cộng vào một số đọc `elapsedRealtime` cục bộ để ra đồng hồ của server. */
    val serverOffsetMs: Long = 0,
    val castEndsAt: Long = 0,
    val nextSwing: String = "",
    val nextSwingDamage: Int = 0,
    val lockoutEndsAt: Long = 0,
    /** Cú đánh gần nhất monster giáng được, để đấu trường phản ứng theo. */
    val lastSwing: MonsterSwingDto? = null,
    /** Lần niệm skill gần nhất, để đấu trường phản ứng theo và thanh skill bắt đầu đếm hồi chiêu. */
    val lastSkill: BattleSkillUsedDto? = null,
    val roundTripMs: Long = 0,

    val finished: BattleFinishedDto? = null,
    val lastError: BattleErrorCode? = null,
) {
    val hasQuestion: Boolean get() = questionToken != null

    /** True khi một câu trả lời đã được chốt, hoặc khi kết quả của câu vừa rồi còn trên màn hình. */
    val hasAnswered: Boolean get() = myOptionIds.isNotEmpty()

    val isFighting: Boolean
        get() = phase == BattlePhase.STARTING || phase == BattlePhase.FIGHTING

    val hpFraction: Float get() = if (maxHp <= 0) 0f else hp.toFloat() / maxHp
    val monsterHpFraction: Float
        get() = if (monsterMaxHp <= 0) 0f else monsterHp.toFloat() / monsterMaxHp

    val enragedNext: Boolean get() = nextSwing == "ENRAGED_ATTACK"

    /** Đồng hồ của server, suy ra từ một số đọc `elapsedRealtime` cục bộ. */
    fun serverNowMs(localNowMs: Long): Long = localNowMs + serverOffsetMs

    /** Số milli giây cho tới khi cú đánh của monster giáng xuống. Bằng không khi đã tới hạn. */
    fun castRemainingMs(localNowMs: Long): Long =
        (castEndsAt - serverNowMs(localNowMs)).coerceAtLeast(0)

    /**
     * Lần lấy đà đã đầy tới đâu, 0..1.
     *
     * Nội suy cục bộ dựa theo chính nhịp của monster, nên nó leo lên mượt giữa hai snapshot thay
     * vì giật từng bước mười lần mỗi giây.
     */
    fun castFraction(localNowMs: Long): Float {
        val interval = monster?.castIntervalMs ?: 0
        if (interval <= 0 || castEndsAt <= 0) return 0f
        val remaining = castRemainingMs(localNowMs).toFloat()
        return (1f - remaining / interval).coerceIn(0f, 1f)
    }

    /** True khi người chơi đang đọc kết quả vừa rồi và chưa có câu hỏi nào lên. */
    fun inLockout(localNowMs: Long): Boolean =
        lockoutEndsAt > 0 && serverNowMs(localNowMs) < lockoutEndsAt
}

/**
 * Nắm WebSocket PvE và session mà nó sinh ra, cộng thêm lớp bọc mỏng quanh các endpoint REST
 * `/battles`.
 *
 * Phạm vi toàn application, như [DuoRepository]: socket sống lâu hơn bất cứ ViewModel đơn lẻ nào,
 * nên một lần đổi cấu hình không thể làm rơi một trận đấu đang diễn ra. Nó là một socket *riêng*
 * so với của duo -- hai giao thức, hai engine, và không dùng chung gì ngoài phần toán chiến đấu
 * trên server.
 */
class BattleRepository(
    private val battleApi: BattleApi,
    private val socket: BattleSocket,
    private val widgetSync: WidgetSync,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val _session = MutableStateFlow(BattleSession())
    val session: StateFlow<BattleSession> = _session.asStateFlow()

    /**
     * Một `battle.start` được xin trước khi socket mở xong.
     *
     * Màn hình điều hướng tới trận đấu và xin bắt đầu nó trong cùng một nhịp, nên gần như lúc nào
     * yêu cầu cũng tới trước. Giữ nó ở đây rồi xả ra khi `SocketOpen` chính là thứ làm cho "bấm
     * một cửa ải, rơi vào một trận đấu" hoạt động được trên một socket còn lạnh.
     */
    private var pendingStart: String? = null

    /**
     * Bỏ cuộc với một `battle.start` chưa bao giờ được trả lời.
     *
     * Không có nó, một socket không lên được sẽ để màn hình ở STARTING mãi mãi -- một vòng xoay mà
     * phía sau không có trận đấu nào và không có đường ra, mà đó đúng là điều một lần khởi động
     * lại server vẫn gây ra trước đây.
     */
    private var startWatchdog: Job? = null

    /**
     * Nhả trạng thái chọn đáp án nếu `answer.submit` không bao giờ nhận được `answer.result`
     * (frame rớt hoặc server từ chối âm thầm), tránh kẹt cứng nút đáp án ở màu vàng.
     */
    private var answerWatchdog: Job? = null

    init {
        scope.launch {
            socket.events.collect { event ->
                if (event is BattleEvent.SocketOpen) flushPendingStart()
                // Trận đấu đã mở; không còn gì đang chờ để phải bỏ cuộc nữa.
                if (event is BattleEvent.Started) {
                    cancelStartWatchdog()
                    cancelAnswerWatchdog()
                }
                if (event is BattleEvent.QuestionPush ||
                    event is BattleEvent.AnswerResult ||
                    event is BattleEvent.Finished ||
                    event is BattleEvent.SocketClosed ||
                    event is BattleEvent.Failed
                ) {
                    cancelAnswerWatchdog()
                }
                _session.update { reduce(it, event) }
                // Một trận đấu đã xong là bằng chứng trực tiếp rằng hôm nay đã học, và đó là thứ
                // cho phép widget ngoài màn hình chính thôi đòi một lesson ngay khi màn hình kết
                // quả xuất hiện -- xem WidgetSync.onSettlement.
                if (event is BattleEvent.Finished) {
                    event.data.streak?.let { widgetSync.onSettlement(it.dayStreak, it.bestDayStreak) }
                }
            }
        }
    }

    // --- Vòng đời của socket -----------------------------------------------

    /**
     * Xin socket, trừ khi nó đã lên rồi.
     *
     * Canh theo chính socket chứ không theo [BattleSession.connection]: trường trong session là
     * một bản sao của những gì event cuối nói, và một bản sao đã trôi khỏi thực tại -- một socket
     * chết mà không ai thấy event đóng của nó -- thì không được là thứ chặn một lần kết nối lại.
     */
    fun connect() {
        if (socket.isConnected) return
        _session.update { it.copy(connection = ConnectionState.CONNECTING) }
        socket.connect()
    }

    /** Dẹp hoàn toàn -- dùng lúc đăng xuất, khi token mà socket đã xác thực bằng nó bị thu hồi. */
    fun disconnect() {
        pendingStart = null
        cancelStartWatchdog()
        cancelAnswerWatchdog()
        socket.close()
        _session.value = BattleSession()
    }

    // --- Các hành động -----------------------------------------------------

    /**
     * Mở một trận đấu với bất cứ ai canh lesson này.
     *
     * Gửi ngay khi socket lên; cho tới lúc đó nó được giữ lại dưới dạng [pendingStart]. Không còn
     * giới hạn thời gian cho mỗi câu hỏi nào để mà xin nữa: đồng hồ duy nhất trong trận đấu thuộc
     * về monster.
     */
    fun startBattle(lessonId: String) {
        cancelAnswerWatchdog()
        _session.value = BattleSession(
            connection = _session.value.connection,
            phase = BattlePhase.STARTING,
            lessonId = lessonId,
        )
        pendingStart = lessonId
        if (socket.isConnected) flushPendingStart() else connect()

        cancelStartWatchdog()
        startWatchdog = scope.launch {
            delay(START_TIMEOUT_MS)
            // Mọi thứ khác đều đã đẩy session đi tiếp -- trận đấu đã mở, server đã từ chối nó,
            // hoặc người chơi đã bỏ đi -- và không cái nào trong số đó là việc của con chó canh này.
            if (_session.value.phase != BattlePhase.STARTING) return@launch
            pendingStart = null
            _session.update {
                it.copy(phase = BattlePhase.IDLE, lastError = BattleErrorCode.CONNECTION_LOST)
            }
        }
    }

    /**
     * Trả lời câu hỏi đang trên màn hình.
     *
     * [optionIds] là một option với câu hỏi chọn một, và là mọi ô từ theo thứ tự đã xếp xuống với
     * câu hỏi ORDER. Dạng nào trong hai dạng đó lên đường truyền thì do chính kiểu của câu hỏi
     * quyết định, chứ không do có bao nhiêu id đi vào: một câu một từ thì vẫn là một câu, và server
     * nhận dạng nào cũng được nhưng không bao giờ nhận cả hai một lúc.
     *
     * Bắn ngay ở cú bấm hoàn tất câu trả lời: server tính giờ từ lúc nó đẩy câu hỏi ra, nên một
     * bước xác nhận sẽ tiêu điểm thưởng tốc độ vào một lần đổi ý. Token là token của chính session
     * -- phía gọi không thể trả lời một câu hỏi đã đóng.
     */
    fun submitAnswer(optionIds: List<String>) {
        val current = _session.value
        val token = current.questionToken ?: return
        if (optionIds.isEmpty() || current.hasAnswered) return
        _session.update { it.copy(myOptionIds = optionIds) }
        val isOrder = current.question?.type == ChallengeTypeDto.ORDER
        val sent = socket.send(
            BattleClientEvent.ANSWER_SUBMIT,
            buildJsonObject {
                put("token", token)
                if (isOrder) {
                    putJsonArray("option_ids") { optionIds.forEach { add(it) } }
                } else {
                    put("option_id", optionIds.first())
                }
            },
        )
        if (!sent) {
            // Không gửi được frame -> nhả ngay để người chơi không bị khoá ở màu vàng.
            _session.update {
                if (it.questionToken == token && it.answerResult == null) it.copy(myOptionIds = emptyList())
                else it
            }
            return
        }
        cancelAnswerWatchdog()
        answerWatchdog = scope.launch {
            delay(ANSWER_TIMEOUT_MS)
            _session.update {
                if (it.questionToken == token && it.answerResult == null && it.myOptionIds.isNotEmpty()) {
                    it.copy(myOptionIds = emptyList())
                } else {
                    it
                }
            }
        }
    }

    /**
     * Niệm một skill đã trang bị.
     *
     * Khác với việc trả lời, chuyện này không gắn với một câu hỏi: một lá khiên hay một lần hồi
     * máu vẫn đáng niệm trong lúc người chơi đang đọc phần giải thích vừa rồi và thanh niệm của
     * monster thì vẫn đang đầy lên.
     */
    fun useSkill(skillCode: String) {
        if (!_session.value.isFighting) return
        socket.send(
            BattleClientEvent.SKILL_USE,
            buildJsonObject { put("skill_code", skillCode) },
        )
    }

    /** Đo một lượt đi về. Vòng niệm không cần tới nó; một cảnh báo kết nối thì cần. */
    fun ping(nowMs: Long) {
        socket.send(
            BattleClientEvent.PING,
            buildJsonObject { put("client_time_ms", nowMs) },
        )
    }

    /**
     * Bỏ đi khỏi một trận đấu đang diễn ra.
     *
     * Server đánh dấu nó ABANDONED và không trả gì cả -- nhưng mọi câu trả lời đã đưa ra thì vẫn
     * giữ phần tiến độ nó kiếm được, mà đó mới là điều đáng nói với người chơi trước khi họ xác nhận.
     */
    fun leaveBattle() {
        pendingStart = null
        cancelStartWatchdog()
        cancelAnswerWatchdog()
        socket.send(BattleClientEvent.BATTLE_LEAVE)
    }

    /** Gọi khi màn hình kết quả đã được xem, trả session về trạng thái rảnh. */
    fun acknowledgeResult() {
        cancelStartWatchdog()
        cancelAnswerWatchdog()
        _session.update { BattleSession(connection = it.connection) }
    }

    fun clearError() {
        _session.update { it.copy(lastError = null) }
    }

    private fun cancelStartWatchdog() {
        startWatchdog?.cancel()
        startWatchdog = null
    }

    private fun cancelAnswerWatchdog() {
        answerWatchdog?.cancel()
        answerWatchdog = null
    }

    private fun flushPendingStart() {
        val lessonId = pendingStart ?: return
        pendingStart = null
        socket.send(
            BattleClientEvent.BATTLE_START,
            buildJsonObject { put("lesson_id", lessonId) },
        )
    }

    // --- REST --------------------------------------------------------------

    suspend fun monsters(): Result<List<MonsterCatalogDto>> = runCatching { battleApi.listMonsters() }

    suspend fun previewLesson(lessonId: String): Result<MonsterPreviewDto> =
        runCatching { battleApi.previewLesson(lessonId) }

    suspend fun courseMonsters(courseId: String): Result<CourseMonstersDto> =
        runCatching { battleApi.courseMonsters(courseId) }

    suspend fun history(limit: Int = DEFAULT_HISTORY_PAGE, offset: Int = 0): Result<List<BattleHistoryDto>> =
        runCatching { battleApi.listBattles(limit, offset) }

    companion object {
        const val DEFAULT_HISTORY_PAGE = 20

        /**
         * Một `battle.start` được phép không ai trả lời trong bao lâu trước khi màn hình được thả ra.
         *
         * Cố ý rộng tay: hai bậc đầu của backoff của socket nằm gọn trong đó, nên một server chớp
         * một nhịp thì vẫn được chịu qua chứ không bị báo là một thất bại.
         */
        const val START_TIMEOUT_MS = 12_000L
        /** Thời gian chờ tối đa cho `answer.result` trước khi nhả đáp án màu vàng cho phép chọn lại. */
        const val ANSWER_TIMEOUT_MS = 4_000L

        /**
         * Mẩu logic thật duy nhất trong file này, giữ thuần khiết để có thể unit-test trên JVM mà
         * không cần socket, không cần server và không cần framework Android.
         */
        fun reduce(state: BattleSession, event: BattleEvent): BattleSession = when (event) {
            BattleEvent.SocketOpen -> state.copy(connection = ConnectionState.CONNECTED)

            is BattleEvent.SocketClosed -> state.copy(
                connection = if (event.willRetry) ConnectionState.RECONNECTING
                else ConnectionState.DISCONNECTED,
                // Nhả đáp án đang chờ kết quả nếu socket rớt giữa chừng.
                myOptionIds = if (state.answerResult == null) emptyList() else state.myOptionIds,
            )

            is BattleEvent.Connected -> state.copy(connection = ConnectionState.CONNECTED)

            is BattleEvent.Started -> state.copy(
                phase = BattlePhase.STARTING,
                battleId = event.data.battleId,
                lessonId = event.data.lessonId,
                lessonTitle = event.data.lessonTitle,
                monster = event.data.monster,
                monsterHp = event.data.monsterHp,
                monsterMaxHp = event.data.monster.maxHp,
                hp = event.data.yourHp,
                maxHp = event.data.yourMaxHp,
                mana = event.data.yourMana,
                combo = 0,
                questionsInPool = event.data.questionsInPool,
                poolPass = 0,
                questionToken = null,
                question = null,
                myOptionIds = emptyList(),
                answerResult = null,
                removedOptionIds = emptyList(),
                effects = emptyList(),
                lastSwing = null,
                lastSkill = null,
                finished = null,
                lastError = null,
            )

            /**
             * Snapshot là nguồn chân lý cho mọi thanh trên màn hình, và nó cũng là nơi độ lệch
             * đồng hồ đến từ đó -- tính lại ở mỗi frame chứ không đàm phán một lần, nên một chiếc
             * máy ngủ giữa trận sẽ tự chỉnh lại trong vòng một phần mười giây.
             */
            is BattleEvent.StateTick -> state.copy(
                phase = if (state.phase == BattlePhase.FINISHED) state.phase
                else BattlePhase.FIGHTING,
                serverOffsetMs = event.data.t - event.receivedAtMs,
                hp = event.data.yourHp,
                maxHp = event.data.yourMaxHp,
                mana = event.data.yourMana,
                combo = event.data.combo,
                monsterHp = event.data.monsterHp,
                monsterMaxHp = event.data.monsterMaxHp,
                castEndsAt = event.data.castEndsAt,
                nextSwing = event.data.nextSwing,
                nextSwingDamage = event.data.nextSwingDamage,
                lockoutEndsAt = event.data.lockoutEndsAt,
                effects = event.data.effects,
            )

            is BattleEvent.QuestionPush -> state.copy(
                phase = BattlePhase.FIGHTING,
                questionToken = event.data.token,
                question = event.data.question,
                poolPass = event.data.poolPass,
                myOptionIds = emptyList(),
                answerResult = null,
                // Phần hé lộ của một skill chỉ áp cho đúng câu hỏi nó được niệm lên.
                removedOptionIds = emptyList(),
            )

            /**
             * Đóng câu hỏi ngay khi kết quả về tới. Hãy để ý thứ không được sao lại: máu. Một câu
             * trả lời không còn làm mất máu nữa, mà lấy nó từ đây sẽ cho phép một frame cũ xoá bỏ
             * một cú đánh đã giáng xuống rồi.
             */
            is BattleEvent.AnswerResult -> state.copy(
                questionToken = null,
                answerResult = event.data,
                myOptionIds = event.data.optionIds,
                mana = event.data.yourMana,
                combo = event.data.combo,
                monsterHp = event.data.monsterHp,
                lockoutEndsAt = event.data.lockoutEndsAt,
            )

            is BattleEvent.MonsterSwing -> state.copy(
                hp = event.data.yourHp,
                castEndsAt = event.data.castEndsAt,
                lastSwing = event.data,
            )

            is BattleEvent.SkillUsed -> state.copy(
                hp = event.data.yourHp,
                mana = event.data.yourMana,
                monsterHp = event.data.monsterHp,
                // Một skill ăn cắp đồng hồ sẽ dịch con số này, và cái vòng phải đi theo ngay thay
                // vì chờ tới một phần mười giây cho snapshot kế tiếp nói ra điều đó.
                castEndsAt = if (event.data.castEndsAt > 0) event.data.castEndsAt
                else state.castEndsAt,
                lastSkill = event.data,
                removedOptionIds = event.data.private?.removedOptionIds
                    ?: state.removedOptionIds,
            )

            is BattleEvent.Finished -> state.copy(
                phase = BattlePhase.FINISHED,
                finished = event.data,
                hp = event.data.yourHpLeft,
                monsterHp = event.data.monsterHpLeft,
                questionToken = null,
                question = null,
            )

            is BattleEvent.Pong -> state.copy(
                roundTripMs = (event.receivedAtMs - event.data.clientTimeMs).coerceAtLeast(0),
            )

            // Một `battle.start` bị từ chối thì chẳng để lại gì đang chạy, nên session về lại
            // trạng thái rảnh thay vì ngồi trên một màn hình STARTING sẽ không bao giờ nhận được
            // câu hỏi nào.
            is BattleEvent.Failed -> state.copy(
                phase = if (state.phase == BattlePhase.STARTING) BattlePhase.IDLE else state.phase,
                // Một câu trả lời bị từ chối thì chưa từng giáng xuống, nên phải nhả option ra
                // không thì người chơi mắc kẹt với một đáp án đã chọn mà chẳng có gì phân định nó.
                myOptionIds = if (state.answerResult == null &&
                    event.data.errorCode in ANSWER_UNLOCK_ERRORS
                ) emptyList() else state.myOptionIds,
                lastError = event.data.errorCode,
            )
        }

        private val ANSWER_UNLOCK_ERRORS = setOf(
            BattleErrorCode.INVALID_OPTION,
            BattleErrorCode.QUESTION_CLOSED,
            BattleErrorCode.INVALID_PAYLOAD,
            BattleErrorCode.NOT_IN_BATTLE,
            BattleErrorCode.RATE_LIMITED,
            BattleErrorCode.UNKNOWN_EVENT,
        )

        /** Giữ ngoài các composable để phần chữ cảnh báo có một chỗ ở duy nhất. */
        fun swingText(session: BattleSession): String = when {
            session.nextSwingDamage <= 0 -> ""
            session.enragedNext -> "Đang nổi giận: đòn tới ăn ${session.nextSwingDamage}"
            else -> "Đòn tới ăn ${session.nextSwingDamage}"
        }
    }
}

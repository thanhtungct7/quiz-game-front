package com.kma.quiz_game.ui.screens.duo

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.DuoErrorCode
import com.kma.quiz_game.data.remote.dto.LoadoutSlotDto
import com.kma.quiz_game.data.remote.dto.PVP_LIFELINE_EFFECTS
import com.kma.quiz_game.data.repository.DuoPhase
import com.kma.quiz_game.data.repository.DuoRepository
import com.kma.quiz_game.data.repository.DuoSession
import com.kma.quiz_game.data.repository.GameRepository
import com.kma.quiz_game.ui.game.ArenaBridge
import com.kma.quiz_game.ui.game.ArenaEvent
import com.kma.quiz_game.ui.game.ArenaState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Lượt đi về được đo bao lâu một lần. Đấu trường không cần ping; một banner cảnh báo thì cần. */
private const val PING_INTERVAL_MS = 5_000L

/**
 * Những gì màn hình match duo vẽ: session đang sống cộng với chút ít thứ chỉ thuộc về phần trình bày.
 *
 * Ở đây không còn đồng hồ đếm ngược nào nữa. Đồng hồ duy nhất trong một match là cái hạn chót mà
 * nó được phân định theo nếu không ai gục, nó được công bố dưới dạng một mốc thời gian chứ không
 * phải một khoảng, và phần header thì nội suy nó -- nên ở phía này không có gì phải đếm ngược một
 * vòng đấu.
 */
data class DuoMatchUiState(
    val session: DuoSession = DuoSession(),
    val showExitDialog: Boolean = false,
    val showChat: Boolean = false,
    /** Ba skill đã trang bị. Rỗng cho tới khi `/game/loadout` trả lời, hoặc nếu chưa trang bị cái nào. */
    val loadout: List<LoadoutSlotDto> = emptyList(),
    /**
     * Mỗi skill đã niệm thì khi nào niệm lại được, theo đồng hồ của server.
     *
     * Tích lại ở phía client từ `skill.used`, vì server chỉ báo thời gian hồi cho đúng cái skill
     * vừa niệm. Thuần để làm xám một cái nút: server từ chối một lần niệm quá sớm bất kể cái map
     * này nói gì.
     */
    val skillReadyAt: Map<String, Long> = emptyMap(),
    /** Skill mà ô của nó nên nháy, và một bộ đếm để hai lần từ chối liên tiếp thì nháy hai lần. */
    val rejectedSkillCode: String? = null,
    val rejectedSeq: Int = 0,
    /** Một dòng dưới thanh skill giải thích lần từ chối, bị xoá ở câu hỏi kế tiếp. */
    val castNudge: String? = null,
) {
    /** Skill này có niệm được ngay lúc này hay không, tại đúng thời điểm này trên đồng hồ của server. */
    fun canCast(code: String, manaCost: Int, serverNowMs: Long): Boolean =
        session.phase == DuoPhase.FIGHTING &&
            serverNowMs >= session.stunnedUntil &&
            session.mana >= manaCost &&
            serverNowMs >= (skillReadyAt[code] ?: 0L)

    fun rechargingCodes(serverNowMs: Long): Set<String> =
        skillReadyAt.filterValues { it > serverNowMs }.keys
}

/**
 * Dẫn màn hình match đang diễn ra từ [DuoRepository.session], và dẫn đấu trường từ cùng cái flow đó.
 *
 * Nó không sở hữu state match nào của riêng mình -- repository mới sở hữu, nên màn hình này có thể
 * bị tạo lại (hoặc bị rời rồi quay lại) giữa match mà không làm mất trận đấu.
 *
 * Thứ duy nhất nó sở hữu là [arena]: cái cầu nối tới luồng GL. Mỗi lần session cập nhật là nó được
 * công bố lại cả khối sang đó, còn một nhúm thứ chỉ xảy ra *một lần* -- một cú đánh giáng xuống,
 * một cú chịu đòn, một lần niệm skill -- thì được so hiệu giữa các session liên tiếp rồi phát ra
 * thành sự kiện, vì một snapshot không diễn tả được "điều này vừa xảy ra" và một lần nháy bị bỏ
 * sót là một lần nháy chưa bao giờ xảy ra.
 */
class DuoMatchViewModel(
    private val duoRepository: DuoRepository,
    private val gameRepository: GameRepository,
) : ViewModel() {

    val arena = ArenaBridge()

    private val local = MutableStateFlow(DuoMatchUiState())

    val uiState: StateFlow<DuoMatchUiState> =
        combine(duoRepository.session, local, gameRepository.loadout) { session, state, loadout ->
            state.copy(session = session, loadout = loadout?.slots.orEmpty())
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            // Gieo mầm từ session đang sống, không bao giờ từ một cái trống: pha của cái trống là
            // IDLE, mà màn hình này đọc IDLE thành "match đã xong" rồi rời đi. Vào giữa match thì
            // sẽ bị dội thẳng về phòng chờ trước khi phép combine kịp phát ra dù chỉ một lần.
            DuoMatchUiState(session = duoRepository.session.value),
        )

    init {
        // Chỉ một skill đã trang bị mới niệm được, nên thanh skill phải được biết trước câu hỏi đầu
        // tiên. Đã cache trong repository, nên vào lại màn hình giữa match thì chẳng tốn gì.
        viewModelScope.launch { gameRepository.refreshLoadout() }

        viewModelScope.launch {
            var previous: DuoSession? = null
            duoRepository.session.collect { session ->
                emitArenaEvents(previous, session)
                trackCooldown(previous, session)
                clearNudgeOnNewQuestion(previous, session)
                arena.publish(session.toArenaState())
                previous = session
            }
        }

        // Một lần niệm bị server từ chối: nháy cái ô vừa được bấm thay vì dựng một hộp thoại.
        // Đây là chuyện chơi bình thường -- một thanh mana rỗng, một skill đang hồi -- và một
        // match thì có rất nhiều.
        viewModelScope.launch {
            var lastSeq = 0
            duoRepository.session.collect { session ->
                val code = session.lastError ?: return@collect
                if (session.errorSeq == lastSeq) return@collect
                lastSeq = session.errorSeq
                if (code.isInMatchNudge) nudge(lastCastCode, code)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                duoRepository.ping(SystemClock.elapsedRealtime())
                delay(PING_INTERVAL_MS)
            }
        }
    }

    /**
     * Những thứ xảy ra chứ không phải nằm đó.
     *
     * Mỗi cái được nhận ra bằng một danh tính chỉ đi về phía trước -- token đã trả lời, bộ đếm đòn
     * tới, bộ đếm lần niệm -- nên một snapshot được chuyển lại vì bất cứ lý do nào khác cũng không
     * thể phát lại một lần nháy vốn đã nháy rồi. Mười snapshot mỗi giây làm cho bảo đảm đó thành
     * điều cần thiết chứ không phải điều gọn gàng.
     */
    private fun emitArenaEvents(previous: DuoSession?, session: DuoSession) {
        val result = session.answerResult
        if (result != null && result.token != previous?.answerResult?.token) {
            val blow = result.blow
            if (blow != null) {
                arena.emit(ArenaEvent.LeftHit(blow.damage, blow.isCritical))
            } else {
                arena.emit(ArenaEvent.Miss(onLeft = true))
            }
        }

        val incoming = session.lastIncoming
        if (incoming != null && session.incomingSeq != previous?.incomingSeq) {
            if (incoming.damage > 0) {
                arena.emit(ArenaEvent.RightHit(incoming.damage, heavy = incoming.isCritical))
            } else if (!incoming.correct) {
                arena.emit(ArenaEvent.Miss(onLeft = false))
            }
        }

        val skill = session.lastSkill
        if (skill != null && session.skillSeq != previous?.skillSeq) {
            arena.emit(ArenaEvent.SkillCast(skill.skillName, onLeft = skill.userId == session.me?.id))
        }

        val fell = (session.opponentHp <= 0 && (previous?.opponentHp ?: 1) > 0) ||
            (session.myHp <= 0 && (previous?.myHp ?: 1) > 0)
        if (fell && session.deckSize > 0) arena.emit(ArenaEvent.Down)
    }

    private fun trackCooldown(previous: DuoSession?, session: DuoSession) {
        val skill = session.lastSkill ?: return
        if (session.skillSeq == previous?.skillSeq) return
        // Chỉ lần niệm của chính ta mới mang theo dấu thời gian hồi chiêu; của đối thủ thì về bằng không.
        if (skill.readyAgainAt <= 0) return
        local.update { it.copy(skillReadyAt = it.skillReadyAt + (skill.skillCode to skill.readyAgainAt)) }
    }

    /** Một lần từ chối thuộc về đúng câu hỏi mà nó xảy ra trên đó. */
    private fun clearNudgeOnNewQuestion(previous: DuoSession?, session: DuoSession) {
        val token = session.questionToken ?: return
        if (token == previous?.questionToken) return
        local.update { it.copy(castNudge = null, rejectedSkillCode = null) }
    }

    /** Trả lời câu hỏi đang trên màn hình. Token là của repository, nên một cú bấm cũ không giáng được. */
    fun selectOption(optionId: String) = duoRepository.submitAnswer(optionId)

    private var lastCastCode: String? = null

    /**
     * Niệm một skill, hoặc giải thích ngay tại chỗ vì sao nó không niệm được.
     *
     * Cái ô vẫn bấm được ở mọi trạng thái, và đó là cố ý: một cú bấm là cách một người chơi hỏi
     * "sao lại không", mà trả lời điều đó ở cục bộ thì tức thì, còn một lượt đi về để bị từ chối
     * thì không.
     */
    fun castSkill(slot: LoadoutSlotDto) {
        val state = uiState.value
        val session = state.session
        val serverNow = session.serverNowMs(SystemClock.elapsedRealtime())
        lastCastCode = slot.code

        // Các skill chiến đấu dựng cho PvE thì hoàn toàn không bao giờ được gửi lên đây: một trận
        // đấu chỉ mang tính học tập (xem duo-game-back/android.md §6.3), và thanh skill vốn đã hiện
        // cái ô bị khoá, nhưng một cú bấm vẫn là cách một người chơi hỏi "sao lại không" -- nên nó
        // được một lần nháy cục bộ, không lượt đi về nào tới server.
        if (slot.effect !in PVP_LIFELINE_EFFECTS) {
            flashRejection(slot.code, "Kỹ năng này chỉ dùng được khi luyện tập, không dùng được trong Đấu 1v1.")
            return
        }

        val refusal = when {
            serverNow < session.stunnedUntil -> DuoErrorCode.STUNNED
            session.phase != DuoPhase.FIGHTING -> DuoErrorCode.NOT_IN_MATCH
            serverNow < (state.skillReadyAt[slot.code] ?: 0L) -> DuoErrorCode.SKILL_ON_COOLDOWN
            session.mana < slot.manaCost -> DuoErrorCode.NOT_ENOUGH_MANA
            else -> null
        }
        if (refusal != null) {
            nudge(slot.code, refusal)
            return
        }
        duoRepository.useSkill(slot.code)
    }

    private fun nudge(code: String?, error: DuoErrorCode) = flashRejection(code, error.nudgeText())

    private fun flashRejection(code: String?, message: String) {
        local.update {
            it.copy(
                rejectedSkillCode = code,
                rejectedSeq = it.rejectedSeq + 1,
                castNudge = message,
            )
        }
    }

    fun setExitDialogVisible(visible: Boolean) = local.update { it.copy(showExitDialog = visible) }

    fun setChatVisible(visible: Boolean) = local.update { it.copy(showChat = visible) }

    /** Server phát tin đó về lại cho cả người gửi, nên không có gì được thêm vào ở cục bộ. */
    fun sendChat(message: String) = duoRepository.sendChat(message)

    /** Bỏ đi thì luôn bị tính là một lần thua, bất kể bảng tỷ số nói gì. */
    fun forfeit() {
        setExitDialogVisible(false)
        duoRepository.leaveMatch()
    }
}

/** Match ở dạng mà bộ render cần: không DTO nào, không null nào, không gì mà luồng GL phải mở ra. */
private fun DuoSession.toArenaState(): ArenaState = ArenaState(
    // Hai người chơi, không phải một người chơi và một monster. Ở đây không gì lấy đà theo đồng hồ,
    // nên thanh niệm được để trống và không bao giờ được vẽ.
    rightIsHero = true,
    // Lấy thẳng từ các card người chơi mà server vốn đã gửi, nên mỗi phía đánh nhau với tư cách
    // môn phái của mình. Các card không mang theo skin, nên ở đây cả hai mặc màu áo của chính môn
    // phái mình -- một bộ trang phục thì hiện trong một battle bài học và trên profile, không hiện
    // xuyên qua một trận duo.
    leftClassCode = me?.classCode.orEmpty(),
    rightClassCode = opponent?.classCode.orEmpty(),
    serverOffsetMs = serverOffsetMs,
    leftCombo = combo,
    rightCombo = opponentCombo,
    finished = finished != null,
)

/** Cố ý cô đọng: dòng này hiện ra giữa match, dưới một thanh skill, trong lúc đối thủ vẫn đang trả lời. */
private fun DuoErrorCode.nudgeText(): String = when (this) {
    DuoErrorCode.STUNNED -> "Đang choáng — chờ tỉnh lại"
    DuoErrorCode.NOT_ENOUGH_MANA -> "Không đủ mana"
    DuoErrorCode.SKILL_ON_COOLDOWN -> "Kỹ năng đang hồi"
    DuoErrorCode.SKILL_NOT_EQUIPPED -> "Kỹ năng chưa được trang bị"
    DuoErrorCode.QUESTION_CLOSED -> "Chưa có câu hỏi nào đang mở"
    else -> "Không dùng được lúc này"
}

package com.kma.quiz_game.ui.screens.battle

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.LoadoutSlotDto
import com.kma.quiz_game.data.repository.BattlePhase
import com.kma.quiz_game.data.repository.BattleRepository
import com.kma.quiz_game.data.repository.BattleSession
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
 * [BattleViewModel.leave] chờ server xác nhận việc bỏ đi trong bao lâu.
 *
 * Đủ dài để một socket còn khoẻ trả lời bằng `battle.finished`, mà đó là đường ra tốt hơn -- nó
 * mang theo cả màn hình kết quả. Đủ ngắn để một socket đã chết không giam người chơi lại.
 */
private const val LEAVE_GRACE_MS = 2_000L

/**
 * Dẫn màn hình battle từ [BattleRepository.session], và dẫn đấu trường từ cùng cái flow đó.
 *
 * Nó không sở hữu state trận đấu nào của riêng mình -- repository mới sở hữu -- nên màn hình có thể
 * bị tạo lại vì một lần đổi cấu hình mà không làm rơi trận đấu. Tạo riêng cho mỗi lesson id, vì
 * trận đấu nó khởi động chính là trận đấu của cửa ải đó.
 *
 * Thứ duy nhất nó sở hữu là [arena]: cái cầu nối tới luồng GL. Mỗi lần session cập nhật là nó được
 * công bố lại cả khối sang đó, còn một nhúm thứ chỉ xảy ra *một lần* -- một cú đánh giáng xuống,
 * một cú chịu đòn, một lần niệm skill -- thì được so hiệu giữa các session liên tiếp rồi phát ra
 * thành sự kiện, vì một snapshot không diễn tả được "điều này vừa xảy ra" và một lần nháy bị bỏ
 * sót là một lần nháy chưa bao giờ xảy ra.
 */
class BattleViewModel(
    private val lessonId: String,
    private val battleRepository: BattleRepository,
    private val gameRepository: GameRepository,
) : ViewModel() {

    val arena = ArenaBridge()

    private val local = MutableStateFlow(BattleUiState())

    val uiState: StateFlow<BattleUiState> =
        combine(battleRepository.session, local, gameRepository.loadout) { session, state, loadout ->
            state.copy(session = session, loadout = loadout?.slots.orEmpty())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BattleUiState())

    init {
        battleRepository.connect()
        battleRepository.startBattle(lessonId)
        // Đúng ba skill đã trang bị mà một match duo đánh nhau với -- một tầng game, hai chế độ.
        viewModelScope.launch { gameRepository.refreshLoadout() }

        viewModelScope.launch {
            var previous: BattleSession? = null
            battleRepository.session.collect { session ->
                emitArenaEvents(previous, session)
                trackCooldown(previous, session)
                // Một câu hỏi mới là một cái câu mới: bất cứ thứ gì đã xếp ra cho câu trước đều
                // phải đi, không thì các ô của nó sẽ nằm chờ dưới kho từ của câu hỏi kế tiếp.
                val token = session.questionToken
                if (token != null && token != previous?.questionToken) {
                    local.update { it.copy(placedOptionIds = emptyList()) }
                }
                // Đọc ở thời điểm công bố chứ không combine vào flow: profile là một StateFlow ít
                // khi đổi, mà gộp nó vào sẽ khởi động lại cái collector này -- và cùng với nó là
                // phép so hiệu sự kiện ở trên -- mỗi lần số vàng nhích lên.
                val profile = gameRepository.profile.value
                arena.publish(
                    session.toArenaState(
                        classCode = profile?.classCode.orEmpty(),
                        skinCode = profile?.skinCode.orEmpty(),
                    )
                )
                previous = session
            }
        }

        viewModelScope.launch {
            while (isActive) {
                battleRepository.ping(SystemClock.elapsedRealtime())
                delay(PING_INTERVAL_MS)
            }
        }
    }

    /**
     * Ba thứ xảy ra chứ không phải nằm đó.
     *
     * Mỗi cái được nhận ra bằng một danh tính chỉ đi về phía trước -- token đã trả lời, chỉ số cú
     * vung, chính dấu thời gian hồi chiêu của skill -- nên một snapshot được chuyển lại vì bất cứ
     * lý do nào khác cũng không thể phát lại một lần nháy vốn đã nháy rồi.
     */
    private fun emitArenaEvents(previous: BattleSession?, session: BattleSession) {
        val result = session.answerResult
        if (result != null && result.token != previous?.answerResult?.token) {
            val blow = result.blow
            if (blow != null) {
                arena.emit(ArenaEvent.LeftHit(blow.finalDamage, blow.isCritical))
            } else if (!result.correct) {
                arena.emit(ArenaEvent.Miss(onLeft = true))
            }
        }

        val swing = session.lastSwing
        if (swing != null && swing.swingIndex != previous?.lastSwing?.swingIndex) {
            arena.emit(ArenaEvent.RightHit(swing.damage, heavy = swing.enraged))
        }

        val skill = session.lastSkill
        if (skill != null && skill.readyAgainAt != previous?.lastSkill?.readyAgainAt) {
            arena.emit(ArenaEvent.SkillCast(skill.skillName, onLeft = true))
        }

        if (session.monsterHp <= 0 && (previous?.monsterHp ?: 0) > 0) {
            arena.emit(ArenaEvent.Down)
        }
    }

    private fun trackCooldown(previous: BattleSession?, session: BattleSession) {
        val skill = session.lastSkill ?: return
        if (skill.readyAgainAt == previous?.lastSkill?.readyAgainAt) return
        local.update { it.copy(skillReadyAt = it.skillReadyAt + (skill.skillCode to skill.readyAgainAt)) }
    }

    /** Trả lời câu hỏi đang trên màn hình. Token là của repository, nên một cú bấm cũ không giáng được. */
    fun selectOption(optionId: String) = battleRepository.submitAnswer(listOf(optionId))

    /** Câu hỏi ORDER: đặt một ô từ xuống ở cuối câu. */
    fun placeWord(optionId: String) {
        val session = battleRepository.session.value
        if (!session.hasQuestion || session.hasAnswered) return
        if (optionId in local.value.placedOptionIds) return
        local.update { it.copy(placedOptionIds = it.placedOptionIds + optionId) }
    }

    /**
     * Câu hỏi ORDER: lấy một từ ra khỏi câu.
     *
     * Các ô sau nó giữ thứ tự tương đối của mình, nên rút nhầm một từ ở giữa ra thì không mất luôn
     * phần còn lại của câu.
     */
    fun removeWord(optionId: String) {
        val session = battleRepository.session.value
        if (!session.hasQuestion || session.hasAnswered) return
        local.update { it.copy(placedOptionIds = it.placedOptionIds - optionId) }
    }

    /**
     * Câu hỏi ORDER: trả lời bằng cái câu ở trạng thái hiện tại.
     *
     * Canh theo việc câu đã dựng xong vì đúng cái lý do mà cái nút bị xám đi cho tới lúc đó: một
     * câu dở dang thì không phải một câu trả lời, và server từ chối nó chứ không chấm nó là sai --
     * nên gửi nó đi sẽ làm người chơi tốn một lượt đi về mà chẳng biết thêm gì.
     */
    fun checkSentence() {
        val session = battleRepository.session.value
        val question = session.question ?: return
        val placed = local.value.placedOptionIds
        if (placed.size != question.options.size) return
        battleRepository.submitAnswer(placed)
    }

    /**
     * Niệm một skill đã trang bị.
     *
     * Canh cục bộ theo mana và theo thời gian hồi mà client này đã thấy, vì đúng cái lý do duo
     * canh: lần từ chối sẽ là tức thì và chắc chắn, mà một lượt đi về chỉ có thể về dưới dạng một
     * lỗi là thời gian bị phí trong một trận đấu đo bằng giây. Mọi thứ khác vẫn là quyền của server
     * -- và khác với engine cũ, một lần niệm không cần có câu hỏi trên màn hình: một lá khiên vẫn
     * đáng dựng lên trong lúc đọc phần giải thích vừa rồi.
     */
    fun castSkill(slot: LoadoutSlotDto) {
        val state = uiState.value
        val serverNow = state.session.serverNowMs(SystemClock.elapsedRealtime())
        if (!state.canCast(slot.code, slot.manaCost, serverNow)) return
        battleRepository.useSkill(slot.code)
    }

    fun setExitDialogVisible(visible: Boolean) = local.update { it.copy(showExitDialog = visible) }

    /** Bỏ đi thì bị tính là bỏ dở -- và không trả gì cả, dù những câu trả lời đã đưa ra vẫn giữ
     * phần tiến độ chúng kiếm được. */
    fun leave() {
        setExitDialogVisible(false)
        battleRepository.leaveBattle()
        viewModelScope.launch {
            delay(LEAVE_GRACE_MS)
            // Một server đã trả lời thì đã đẩy session sang FINISHED rồi, và cái màn hình kết quả
            // mà chủ của ViewModel này điều hướng tới đang hiện nó ra. Còn nếu không ai trả lời thì
            // việc bỏ đi phải được tôn trọng ngay ở đây.
            if (uiState.value.session.phase != BattlePhase.FINISHED) {
                local.update { it.copy(hasLeft = true) }
            }
        }
    }
}

/** Trận đấu ở dạng mà bộ render cần: không DTO nào, không null nào, không gì mà luồng GL phải mở ra. */
private fun BattleSession.toArenaState(classCode: String, skinCode: String): ArenaState = ArenaState(
    artCode = monster?.artCode.orEmpty(),
    leftClassCode = classCode,
    leftSkinCode = skinCode,
    isBoss = monster?.isBoss == true,
    castEndsAt = castEndsAt,
    castIntervalMs = monster?.castIntervalMs ?: 0,
    serverOffsetMs = serverOffsetMs,
    enragedNext = enragedNext,
    leftCombo = combo,
    finished = finished != null,
)

package com.kma.quiz_game.ui.screens.duo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.DuoRoomPreviewDto
import com.kma.quiz_game.data.remote.dto.DuoSettingsDto
import com.kma.quiz_game.data.remote.dto.DuoStatsDto
import com.kma.quiz_game.data.remote.dto.GameProfileDto
import com.kma.quiz_game.data.remote.dto.SeasonDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.DuoRepository
import com.kma.quiz_game.data.repository.DuoRepository.Companion.normalizeRoomCode
import com.kma.quiz_game.data.repository.DuoSession
import com.kma.quiz_game.data.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DuoHomeUiState(
    val session: DuoSession = DuoSession(),
    val stats: DuoStatsDto? = null,
    val profile: GameProfileDto? = null,
    val season: SeasonDto? = null,
    val showOutOfEnergy: Boolean = false,
    val isLoadingStats: Boolean = true,
    /** Thiết lập nháp mà match kế tiếp sẽ được mở với. */
    val settings: DuoSettingsDto = DuoSettingsDto(),
    val showSettingsSheet: Boolean = false,
    val showJoinDialog: Boolean = false,
    val roomCodeInput: String = "",
    val roomPreview: DuoRoomPreviewDto? = null,
    val isPreviewingRoom: Boolean = false,
    val joinErrorMessage: String? = null,
    val errorMessage: String? = null,
) {
    val canJoinRoom: Boolean
        get() = roomCodeInput.length == DuoRepository.ROOM_CODE_LENGTH && !isPreviewingRoom

    /**
     * Chỉ false khi profile thực sự đã tải xong và nói rằng thanh năng lượng rỗng.
     *
     * Nghiêng về phía "cứ để họ thử" là cố ý: năng lượng bị trừ phía server sau khi rút câu hỏi
     * thành công, nên một client đoán sai thì chẳng tốn gì, còn một client chặn lại vì một profile
     * nó tải thất bại sẽ khoá người chơi khỏi một match mà họ hoàn toàn trả được.
     */
    val hasEnergy: Boolean get() = profile?.energy?.isEmpty != true
}

class DuoHomeViewModel(
    private val duoRepository: DuoRepository,
    private val gameRepository: GameRepository,
) : ViewModel() {

    private val local = MutableStateFlow(DuoHomeUiState())

    val uiState: StateFlow<DuoHomeUiState> =
        combine(duoRepository.session, local, gameRepository.profile) { session, state, profile ->
            state.copy(session = session, profile = profile)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            // Cùng lý do như DuoMatchViewModel: một hạt mầm trống báo IDLE trong một frame, thứ
            // khoá lại cái effect theo pha của phòng chờ và bắn `onMatchStarting` lần thứ hai.
            DuoHomeUiState(
                session = duoRepository.session.value,
                profile = gameRepository.profile.value,
            ),
        )

    init {
        // Mở socket ngay từ đầu nghĩa là phòng chờ đã biết ta là ai, và nhặt được một
        // `active_match_id` nếu một match từ một lần chạy app trước vẫn còn đang chờ ta.
        duoRepository.connect()
        refreshStats()
    }

    /** Đọc lại ở mỗi lần vào: một match vừa chơi sẽ dịch năng lượng, level, vàng và bảng xếp hạng. */
    fun refreshProfile() {
        viewModelScope.launch {
            gameRepository.refreshProfile()
            gameRepository.currentSeason()
                .onSuccess { season -> local.update { it.copy(season = season) } }
        }
    }

    fun refreshStats() {
        viewModelScope.launch {
            local.update { it.copy(isLoadingStats = true) }
            duoRepository.stats()
                .onSuccess { stats -> local.update { it.copy(stats = stats, isLoadingStats = false) } }
                .onFailure { cause ->
                    local.update { it.copy(isLoadingStats = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    /** Thử lại bằng tay sau khi socket đã dùng hết các lần tự kết nối lại của nó. */
    fun reconnect() = duoRepository.connect()

    /**
     * Xếp hàng tốn một điểm năng lượng trên năm.
     *
     * Từ chối ở đây chứ không để server làm, để câu trả lời là tức thì và, quan trọng hơn, để nó
     * mang theo được đường *ra* khỏi một thanh rỗng: xong một lesson thì đầy lại hai điểm, mà đó
     * chính là vòng lặp mà cả hệ thống năng lượng tồn tại để đẩy tới.
     */
    fun findMatch() {
        if (!uiState.value.hasEnergy) {
            local.update { it.copy(showOutOfEnergy = true) }
            return
        }
        duoRepository.joinQueue(uiState.value.settings)
    }

    fun createRoomChecked() {
        if (!uiState.value.hasEnergy) {
            local.update { it.copy(showOutOfEnergy = true) }
            return
        }
        createRoom()
    }

    fun dismissOutOfEnergy() = local.update { it.copy(showOutOfEnergy = false) }

    fun cancelQueue() = duoRepository.leaveQueue()

    fun createRoom() = duoRepository.createRoom(uiState.value.settings)

    fun startMatch() = duoRepository.startMatch()

    /** Rời một phòng bạn bè theo đúng cách như mọi match khác -- cái phòng chính là một match đang WAITING. */
    fun leaveRoom() = duoRepository.leaveMatch()

    // --- Sheet thiết lập ---------------------------------------------------

    fun openSettings() = local.update { it.copy(showSettingsSheet = true) }

    fun closeSettings() = local.update { it.copy(showSettingsSheet = false) }

    fun updateSettings(settings: DuoSettingsDto) =
        local.update { it.copy(settings = settings.coerced()) }

    // --- Vào phòng bằng mã ------------------------------------------------

    fun openJoinDialog() =
        local.update { it.copy(showJoinDialog = true, roomCodeInput = "", roomPreview = null, joinErrorMessage = null) }

    fun closeJoinDialog() = local.update { it.copy(showJoinDialog = false) }

    fun updateRoomCode(raw: String) {
        val code = raw.normalizeRoomCode()
        local.update { it.copy(roomCodeInput = code, roomPreview = null, joinErrorMessage = null) }
        if (code.length == DuoRepository.ROOM_CODE_LENGTH) previewRoom(code)
    }

    /** Cho thấy ai đang chủ phòng và với thiết lập nào, trước khi dấn thân vào phòng đó. */
    private fun previewRoom(code: String) {
        viewModelScope.launch {
            local.update { it.copy(isPreviewingRoom = true) }
            duoRepository.previewRoom(code)
                .onSuccess { preview ->
                    local.update { it.copy(isPreviewingRoom = false, roomPreview = preview) }
                }
                .onFailure { cause ->
                    local.update {
                        it.copy(isPreviewingRoom = false, roomPreview = null, joinErrorMessage = cause.toUserMessage())
                    }
                }
        }
    }

    fun confirmJoinRoom() {
        val code = uiState.value.roomCodeInput
        if (code.length != DuoRepository.ROOM_CODE_LENGTH) return
        duoRepository.joinRoom(code)
        local.update { it.copy(showJoinDialog = false) }
    }

    fun dismissError() {
        duoRepository.clearError()
        local.update { it.copy(errorMessage = null) }
    }
}

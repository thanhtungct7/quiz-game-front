package com.kma.quiz_game.ui.screens.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.DuoLeaderboardEntryDto
import com.kma.quiz_game.data.remote.dto.LeaderboardScope
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.AuthRepository
import com.kma.quiz_game.data.repository.DuoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LeaderboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** Bảng nào đang trên màn hình. Bảng mùa giải thì reset; bảng mọi thời đại thì không bao giờ. */
    val scope: String = LeaderboardScope.CURRENT,
    val seasonCode: String? = null,
    val entries: List<DuoLeaderboardEntryDto> = emptyList(),
    /** Null cho tới khi người chơi hoàn thành ít nhất một match -- bảng chỉ liệt kê những người đó. */
    val myRank: Int? = null,
    val myUserId: String? = null,
    val errorMessage: String? = null,
) {
    val podium: List<DuoLeaderboardEntryDto> get() = entries.take(PODIUM_SIZE)
    val rest: List<DuoLeaderboardEntryDto> get() = entries.drop(PODIUM_SIZE)

    /** True khi người chơi có xếp hạng nhưng rơi ra ngoài trang, nên hàng của họ phải được ghim lại. */
    val needsPinnedSelfRow: Boolean
        get() = myRank != null && entries.none { it.userId == myUserId }

    companion object {
        const val PODIUM_SIZE = 3
    }
}

class LeaderboardViewModel(
    private val duoRepository: DuoRepository,
    authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LeaderboardUiState())
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.update { it.copy(myUserId = authRepository.currentUserId.first()) }
        }
        load(isRefresh = false)
    }

    fun refresh() = load(isRefresh = true)

    /**
     * Đổi bảng là một lần tải mới, không phải một phép lọc: hai bảng được xếp hạng riêng trên
     * server, và vị trí của một người chơi ở bảng này chẳng nói gì về vị trí của họ ở bảng kia.
     */
    fun selectScope(scope: String) {
        if (scope == _uiState.value.scope) return
        _uiState.update { it.copy(scope = scope, entries = emptyList()) }
        load(isRefresh = false)
    }

    private fun load(isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = !isRefresh, isRefreshing = isRefresh, errorMessage = null) }
            duoRepository.leaderboard(scope = _uiState.value.scope)
                .onSuccess { board ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            entries = board.entries,
                            myRank = board.myRank,
                            seasonCode = board.seasonCode,
                        )
                    }
                }
                .onFailure { cause ->
                    _uiState.update {
                        it.copy(isLoading = false, isRefreshing = false, errorMessage = cause.toUserMessage())
                    }
                }
        }
    }
}

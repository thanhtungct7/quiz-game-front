package com.kma.quiz_game.ui.screens.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.SkillNodeDto
import com.kma.quiz_game.data.remote.dto.SkillTreeDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SkillTreeUiState(
    val isLoading: Boolean = true,
    val tree: SkillTreeDto? = null,
    val unlocking: String? = null,
    val errorMessage: String? = null,
    val justUnlocked: String? = null,
) {
    /**
     * Các nút chia dải theo bậc.
     *
     * Một bậc đúng là độ sâu của một nút trong cây, nên chia dải theo nó sẽ dàn cây ra từ trên
     * xuống mà không cần dàn các cạnh: nút cha của bất cứ thứ gì ở dải N thì ở dải N-1, và đằng
     * nào mỗi nút cũng tự gọi tên nút cha của mình.
     */
    val tiers: List<Pair<Int, List<SkillNodeDto>>>
        get() = tree?.skills.orEmpty()
            .groupBy { it.tier }
            .toSortedMap()
            .map { (tier, nodes) -> tier to nodes.sortedBy { it.name } }
}

class SkillTreeViewModel(private val gameRepository: GameRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SkillTreeUiState())
    val uiState: StateFlow<SkillTreeUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            gameRepository.skillTree()
                .onSuccess { tree -> _uiState.update { it.copy(isLoading = false, tree = tree) } }
                .onFailure { cause ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    /**
     * Mở khoá thì tốn vàng, nên cả cây được đọc lại sau đó chứ không vá ở cục bộ: một lần mua có
     * thể mở ra vài nút con một lúc, mà đoán xem là những nút nào thì sẽ trôi lệch.
     */
    fun unlock(node: SkillNodeDto) {
        if (!node.unlockable || node.owned) return
        viewModelScope.launch {
            _uiState.update { it.copy(unlocking = node.id) }
            gameRepository.unlockSkill(node.id)
                .onSuccess {
                    _uiState.update { it.copy(unlocking = null, justUnlocked = node.name) }
                    load()
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(unlocking = null, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null, justUnlocked = null) }
}

package com.kma.quiz_game.ui.screens.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.LOADOUT_SLOTS
import com.kma.quiz_game.data.remote.dto.SkillNodeDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoadoutUiState(
    val isLoading: Boolean = true,
    val owned: List<SkillNodeDto> = emptyList(),
    /** Thanh skill nháp, theo thứ tự ô. Chỉ được lưu khi người chơi yêu cầu. */
    val selectedIds: List<String> = emptyList(),
    val savedIds: List<String> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
) {
    val isFull: Boolean get() = selectedIds.size >= LOADOUT_SLOTS

    val isDirty: Boolean get() = selectedIds != savedIds

    fun selected(): List<SkillNodeDto> = selectedIds.mapNotNull { id -> owned.firstOrNull { it.id == id } }

    /** Một thanh đầy sẽ tốn bao nhiêu để bắn hết trong một vòng -- con số duy nhất đáng tính trước. */
    val totalManaCost: Int get() = selected().sumOf { it.manaCost }
}

/**
 * Thanh skill đang trang bị: ba skill trong số mọi thứ đang sở hữu.
 *
 * Được chỉnh dưới dạng bản nháp và lưu một cách tường minh chứ không ghi ở mỗi cú bấm. Đổi một
 * thanh là vài cú bấm -- tháo một cái ra, gắn hai cái vào -- và một lượt đi về server cho mỗi cú
 * bấm sẽ để một thanh dựng nửa vời có hiệu lực trong một match mà người chơi có thể sắp bắt đầu.
 */
class LoadoutViewModel(private val gameRepository: GameRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoadoutUiState())
    val uiState: StateFlow<LoadoutUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            gameRepository.skillTree()
                .onSuccess { tree ->
                    val owned = tree.skills.filter { it.owned }
                    // Cây skill vốn đã nói mỗi skill ngồi ở ô nào, nên bản nháp bắt đầu từ chính
                    // thứ tự của server chứ không từ lời gọi loadout.
                    val equipped = owned
                        .filter { it.equippedSlot != null }
                        .sortedBy { it.equippedSlot }
                        .map { it.id }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            owned = owned,
                            selectedIds = equipped,
                            savedIds = equipped,
                        )
                    }
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    /** Bấm một skill đã trang bị là tháo nó ra; bấm một skill dự bị là gắn nó vào nếu còn chỗ. */
    fun toggle(node: SkillNodeDto) {
        _uiState.update { state ->
            val current = state.selectedIds
            when {
                node.id in current -> state.copy(selectedIds = current - node.id)
                current.size >= LOADOUT_SLOTS -> state
                else -> state.copy(selectedIds = current + node.id)
            }
        }
    }

    fun save(onDone: () -> Unit) {
        val ids = _uiState.value.selectedIds
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            gameRepository.setLoadout(ids)
                .onSuccess {
                    _uiState.update { it.copy(isSaving = false, savedIds = ids) }
                    onDone()
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isSaving = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }
}

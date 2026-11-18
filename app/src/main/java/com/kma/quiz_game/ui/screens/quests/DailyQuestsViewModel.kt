package com.kma.quiz_game.ui.screens.quests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.ActivityChestDto
import com.kma.quiz_game.data.remote.dto.DailyQuestDto
import com.kma.quiz_game.data.remote.dto.QuestClaimDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.QuestRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Bốn nhiệm vụ và ba cái hòm của hôm nay, cùng hai cái nút nhận thưởng.
 *
 * Bản thân cái ngày thì sống trong [QuestRepository] -- cái banner trên lộ trình đọc cùng flow đó
 * -- nên chỗ này chỉ thêm những gì màn hình cần ở trên: lần nhận thưởng nào đang diễn ra, cái popup
 * sau một lần nhận, và một lỗi. Phản hồi của một lần nhận thưởng mang theo cái ngày ở trạng thái
 * sau đó, nên không có gì được vá ở cục bộ.
 */
class DailyQuestsViewModel(private val questRepository: QuestRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(DailyQuestsUiState(day = questRepository.today.value))
    val uiState: StateFlow<DailyQuestsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            questRepository.today.collect { day ->
                _uiState.update { it.copy(day = day, isLoading = it.isLoading && day == null) }
            }
        }
    }

    /** Do màn hình tải lúc vào composition: nhiệm vụ nhích mỗi khi một battle kết thúc. */
    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.day == null, errorMessage = null) }
            questRepository.refresh().onFailure { cause ->
                _uiState.update { it.copy(errorMessage = cause.toUserMessage()) }
            }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun claimQuest(quest: DailyQuestDto) {
        if (!quest.claimable) return
        claim(key = quest.id, title = quest.title, chestTier = null) {
            questRepository.claimQuest(quest.id)
        }
    }

    fun claimChest(chest: ActivityChestDto) {
        if (!chest.claimable) return
        claim(key = chestKey(chest.milestone), title = chest.name, chestTier = chest.tier) {
            questRepository.claimChest(chest.milestone)
        }
    }

    fun dismissCelebration() {
        _uiState.update { it.copy(celebration = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun claim(
        key: String,
        title: String,
        chestTier: String?,
        request: suspend () -> Result<QuestClaimDto>,
    ) {
        if (_uiState.value.claiming != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(claiming = key, errorMessage = null) }
            request()
                .onSuccess { claim ->
                    _uiState.update {
                        it.copy(
                            claiming = null,
                            celebration = QuestCelebration(title, claim.reward, chestTier),
                        )
                    }
                }
                .onFailure { cause ->
                    _uiState.update {
                        it.copy(claiming = null, errorMessage = cause.toUserMessage(CLAIM_ERRORS))
                    }
                    // Server bất đồng về chuyện gì cũng vậy, góc nhìn của nó về cái ngày mới là
                    // thứ nên hiện ra.
                    questRepository.refresh()
                }
        }
    }
}

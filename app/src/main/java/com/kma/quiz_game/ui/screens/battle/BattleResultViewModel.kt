package com.kma.quiz_game.ui.screens.battle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.BattleFinishedDto
import com.kma.quiz_game.data.repository.BattleRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Đọc battle đã xong ra từ session đang sống.
 *
 * Repository giữ pha FINISHED cho tới khi nó được xác nhận, nên màn hình này có thể được vào, quay
 * máy rồi vào lại mà kết quả không bốc hơi dưới chân nó.
 */
class BattleResultViewModel(private val battleRepository: BattleRepository) : ViewModel() {

    val result: StateFlow<BattleFinishedDto?> = battleRepository.session
        .map { it.finished }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val monsterName: StateFlow<String> = battleRepository.session
        .map { it.monster?.name.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val monsterArtCode: StateFlow<String> = battleRepository.session
        .map { it.monster?.artCode.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** Trả session về trạng thái rảnh. Gọi khi kết quả đã thực sự được xem. */
    fun acknowledge() = battleRepository.acknowledgeResult()
}

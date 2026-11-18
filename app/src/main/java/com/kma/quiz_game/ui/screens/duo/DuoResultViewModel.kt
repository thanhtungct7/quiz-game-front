package com.kma.quiz_game.ui.screens.duo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.MatchFinishedDto
import com.kma.quiz_game.data.repository.DuoRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Đọc match đã xong ra từ session đang sống.
 *
 * Repository giữ pha FINISHED cho tới khi nó được xác nhận, nên màn hình này có thể được vào, quay
 * máy rồi vào lại mà kết quả không bốc hơi dưới chân nó.
 */
class DuoResultViewModel(private val duoRepository: DuoRepository) : ViewModel() {

    val result: StateFlow<MatchFinishedDto?> = duoRepository.session
        .map { it.finished }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Trả session về phòng chờ. Gọi khi kết quả đã thực sự được xem. */
    fun acknowledge() = duoRepository.acknowledgeResult()

    /** Vào thẳng lại hàng đợi với đúng thiết lập mà match vừa xong đã dùng. */
    fun playAgain() {
        val settings = duoRepository.session.value.settings
        duoRepository.acknowledgeResult()
        duoRepository.joinQueue(settings)
    }
}

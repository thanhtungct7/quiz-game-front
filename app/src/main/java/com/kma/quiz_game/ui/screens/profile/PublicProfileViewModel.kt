package com.kma.quiz_game.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * [seed] là những gì phía gọi vốn đã biết về người chơi này -- cái hàng bảng xếp hạng hay mục
 * phòng chờ mà họ đã bấm. Nó được vẽ ra ngay để modal mở lên là có nội dung chứ không phải một
 * vòng xoay, và bị thay ngay khi card đầy đủ tới.
 *
 * Đó là toàn bộ lý do state này có cả [seed] lẫn [profile]: lượt đi về thì nhanh, nhưng không tức
 * thì, và một cái sheet trống trơn trượt lên là thứ duy nhất làm một endpoint nhanh cảm giác chậm.
 */
data class PublicProfileUiState(
    val userId: String = "",
    val seed: PublicProfileDto? = null,
    val profile: PublicProfileDto? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    /** Vẽ gì ngay lúc này: card đầy đủ khi nó về tới, còn trước đó là hạt mầm. */
    val visible: PublicProfileDto? get() = profile ?: seed

    /** Một thất bại chỉ có ý nghĩa khi hoàn toàn không có gì để hiện; với một hạt mầm trên màn
     * hình thì card chỉ là chưa đầy đủ, và một banner lỗi phủ lên nó sẽ là nhiễu. */
    val showsError: Boolean get() = errorMessage != null && visible == null
}

class PublicProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val userId: String,
    seed: PublicProfileDto? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PublicProfileUiState(userId = userId, seed = seed, isLoading = true),
    )
    val uiState: StateFlow<PublicProfileUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            profileRepository.publicProfile(userId)
                .onSuccess { card ->
                    _uiState.update { it.copy(profile = card, isLoading = false) }
                }
                .onFailure { cause ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = cause.toUserMessage())
                    }
                }
        }
    }

    companion object {
        /**
         * Khoá theo người chơi đang được xem, nên mở một card thứ hai thì không dùng lại state của
         * card thứ nhất. Dựng thẳng tại chỗ chứ không liệt kê trong `AppViewModelFactory` vì đúng
         * cái lý do mà factory đó đã ghi: nó chỉ dựng những ViewModel mà phụ thuộc của chúng đều ở
         * phạm vi application, còn cái này thì nhận một tham số route.
         */
        fun factory(
            repository: ProfileRepository,
            userId: String,
            seed: PublicProfileDto?,
        ) = viewModelFactory {
            initializer { PublicProfileViewModel(repository, userId, seed) }
        }
    }
}

package com.kma.quiz_game.ui.screens.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.ShopDto
import com.kma.quiz_game.data.remote.dto.ShopItemDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Cái nút mua trên một hàng được phép nói những gì. */
enum class ShopItemAction { BUY, OWNED, TOO_EXPENSIVE }

data class ShopUiState(
    val isLoading: Boolean = true,
    val shop: ShopDto? = null,
    val buying: String? = null,
    val errorMessage: String? = null,
    val justBought: String? = null,
) {
    val gold: Int get() = shop?.gold ?: 0
    val items: List<ShopItemDto> get() = shop?.items.orEmpty()

    fun actionFor(item: ShopItemDto): ShopItemAction = when {
        item.owned -> ShopItemAction.OWNED
        item.goldPrice > gold -> ShopItemAction.TOO_EXPENSIVE
        else -> ShopItemAction.BUY
    }
}

/**
 * Các món trang trí đang bán, và cái nút duy nhất tiêu vàng ở ngoài cây skill.
 *
 * Mọi thứ trên kệ đều là skin có bonus bằng không, nên ở đây chẳng có phép toán "cái này có đáng
 * không" nào phải làm: một hàng thì hoặc đã sở hữu, hoặc mua nổi, hoặc không, và server quyết định
 * là cái nào bằng cách trả về kệ hàng và số dư cùng nhau. Vì thế một lần mua thay cả state bằng
 * phản hồi thay vì vá riêng cái hàng vừa mua rồi đoán số dư mới.
 */
class ShopViewModel(private val gameRepository: GameRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ShopUiState())
    val uiState: StateFlow<ShopUiState> = _uiState.asStateFlow()

    /**
     * Do màn hình tải lúc vào composition chứ không ở đây trong `init`: số dư mà kệ hàng này định
     * giá theo thì dịch mỗi lần một lesson hay một match trả thưởng, và view model này sống lâu hơn
     * cú đổi tab vốn sẽ tải lại nó.
     */
    fun load() {
        viewModelScope.launch {
            // Stale-While-Revalidate: đã có dữ liệu thì làm mới âm thầm ở nền, không xoay che kệ hàng.
            _uiState.update { it.copy(isLoading = it.shop == null, errorMessage = null) }
            gameRepository.shop()
                .onSuccess { shop -> _uiState.update { it.copy(isLoading = false, shop = shop) } }
                .onFailure { cause ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    fun buy(item: ShopItemDto) {
        if (_uiState.value.actionFor(item) != ShopItemAction.BUY) return
        if (_uiState.value.buying != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(buying = item.id, errorMessage = null) }
            gameRepository.purchaseItem(item.id)
                .onSuccess { shop ->
                    _uiState.update {
                        it.copy(buying = null, shop = shop, justBought = item.name)
                    }
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(buying = null, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null, justBought = null) }
}

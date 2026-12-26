package com.kma.quiz_game.ui.screens.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.EquipmentSlot
import com.kma.quiz_game.data.remote.dto.InventoryDto
import com.kma.quiz_game.data.remote.dto.ItemDto
import com.kma.quiz_game.data.remote.dto.ItemKind
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InventoryUiState(
    val isLoading: Boolean = true,
    val inventory: InventoryDto? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
) {
    private val items: List<ItemDto> get() = inventory?.items.orEmpty()

    fun forSlot(slot: String): List<ItemDto> =
        items.filter { it.kind == ItemKind.EQUIPMENT && it.slot == slot }

    fun equipped(slot: String): ItemDto? = forSlot(slot).firstOrNull { it.equipped }

    /** Mặc được: món trang trí duy nhất đổi được điều gì mà người chơi thấy. */
    val skins: List<ItemDto> get() = items.filter { it.kind == ItemKind.SKIN }

    /** Chỉ để sưu tập -- một cái card thì chẳng có chỗ nào để mặc, nên nó được liệt kê, không được mời. */
    val cards: List<ItemDto> get() = items.filter { it.kind == ItemKind.CARD }

    fun isWorn(item: ItemDto): Boolean =
        inventory?.skinCode != null && inventory.skinCode == item.code
}

/**
 * Ba ô trang bị và những gì một cái hòm đã rơi vào đó.
 *
 * Trang bị dịch đúng ba con số mà một class dịch và không gì khác, và cả bộ thì bị chặn trần phía
 * server -- nên các con số tổng hiện ở đây là thứ một match sẽ dùng thật, không phải một tổng mà
 * client tự tính ra cho mình.
 */
class InventoryViewModel(private val gameRepository: GameRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(InventoryUiState())
    val uiState: StateFlow<InventoryUiState> = _uiState.asStateFlow()

    /**
     * Do màn hình tải lúc vào composition chứ không ở đây trong `init`, vì view model này sống lâu
     * hơn cái tab của nó: mua một skin ở tab Cửa hàng bên cạnh sẽ đổi những gì thuộc về danh sách
     * này, và một lần tải chỉ có trong `init` thì sẽ vẫn hiện bộ sưu tập ở trạng thái trước lần mua đó.
     */
    fun load() {
        viewModelScope.launch {
            // Stale-While-Revalidate: đã có dữ liệu thì làm mới âm thầm ở nền, không xoay che đồ.
            _uiState.update { it.copy(isLoading = it.inventory == null, errorMessage = null) }
            gameRepository.inventory()
                .onSuccess { inventory -> _uiState.update { it.copy(isLoading = false, inventory = inventory) } }
                .onFailure { cause ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    /**
     * Trang bị một vật phẩm, hoặc tháo nó ra khi nó đang được mặc.
     *
     * Endpoint nhận cả ba ô một lượt, nên hai ô còn lại được gửi lại y như hiện trạng: một payload
     * thiếu sẽ bị đọc thành "hãy dọn trống những ô tôi không nhắc tới".
     */
    fun toggle(item: ItemDto) {
        val slot = item.slot ?: return
        val state = _uiState.value
        val next = if (state.equipped(slot)?.id == item.id) null else item.id

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            gameRepository.setEquipment(
                weaponId = if (slot == EquipmentSlot.WEAPON) next else state.equipped(EquipmentSlot.WEAPON)?.id,
                armorId = if (slot == EquipmentSlot.ARMOR) next else state.equipped(EquipmentSlot.ARMOR)?.id,
                trinketId = if (slot == EquipmentSlot.TRINKET) next else state.equipped(EquipmentSlot.TRINKET)?.id,
            )
                .onSuccess { inventory ->
                    _uiState.update { it.copy(isSaving = false, inventory = inventory) }
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isSaving = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    /**
     * Mặc một skin vào, hoặc cởi nó ra khi nó chính là cái đang mặc.
     *
     * Bật tắt chứ không có một nút "cởi ra" riêng: mỗi lần chỉ một cái mặc được, nên bấm vào đúng
     * cái bạn đang mặc thì chẳng còn nghĩa nào khác hợp lý hơn.
     */
    fun toggleSkin(item: ItemDto) {
        val next = if (_uiState.value.isWorn(item)) null else item.code

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            gameRepository.wearSkin(next)
                .onSuccess { inventory ->
                    _uiState.update { it.copy(isSaving = false, inventory = inventory) }
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isSaving = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }
}

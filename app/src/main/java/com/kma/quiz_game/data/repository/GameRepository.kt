package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.remote.api.GameApi
import com.kma.quiz_game.data.remote.dto.BenchmarkAnswerAckDto
import com.kma.quiz_game.data.remote.dto.BenchmarkAnswerRequest
import com.kma.quiz_game.data.remote.dto.BenchmarkAttemptDto
import com.kma.quiz_game.data.remote.dto.BenchmarkAttemptStartRequest
import com.kma.quiz_game.data.remote.dto.BenchmarkResultDto
import com.kma.quiz_game.data.remote.dto.ChooseClassRequest
import com.kma.quiz_game.data.remote.dto.EquipmentRequest
import com.kma.quiz_game.data.remote.dto.GameClassDto
import com.kma.quiz_game.data.remote.dto.GameProfileDto
import com.kma.quiz_game.data.remote.dto.InventoryDto
import com.kma.quiz_game.data.remote.dto.LoadoutDto
import com.kma.quiz_game.data.remote.dto.LoadoutRequest
import com.kma.quiz_game.data.remote.dto.SeasonDto
import com.kma.quiz_game.data.remote.dto.ShopDto
import com.kma.quiz_game.data.remote.dto.SkillNodeDto
import com.kma.quiz_game.data.remote.dto.SkillTreeDto
import com.kma.quiz_game.data.remote.dto.WearSkinRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Vị thế của người chơi ở tầng game, dùng chung cho mọi màn hình có vẽ nó.
 *
 * Có hai thứ được cache trong flow chứ không tải riêng cho từng màn hình:
 *
 * - **profile**, vì phòng chờ đọc năng lượng từ đó trước mỗi match, tab profile đọc level và vàng
 *   từ đó, còn cây skill thì đọc vàng từ đó;
 * - **loadout**, vì cả màn hình match duo lẫn màn hình battle trong bài học đều cần nó để vẽ
 *   thanh skill, và không bên nào chịu nổi một lượt đi về khi vòng đấu đã bắt đầu.
 *
 * Cả hai đều được làm mới chứ không sửa cục bộ. Riêng năng lượng thì bị trừ phía server sau khi
 * rút câu hỏi thành công, nên bất cứ phỏng đoán cục bộ nào về giá trị đáng lẽ của nó cũng sẽ sai
 * với mọi lần vào phòng chờ mà không mở được match.
 */
class GameRepository(private val gameApi: GameApi) {

    private val _profile = MutableStateFlow<GameProfileDto?>(null)
    val profile: StateFlow<GameProfileDto?> = _profile.asStateFlow()

    private val _loadout = MutableStateFlow<LoadoutDto?>(null)
    val loadout: StateFlow<LoadoutDto?> = _loadout.asStateFlow()

    suspend fun refreshProfile(): Result<GameProfileDto> =
        runCatching { gameApi.getProfile() }.onSuccess { _profile.value = it }

    suspend fun refreshLoadout(): Result<LoadoutDto> =
        runCatching { gameApi.getLoadout() }.onSuccess { _loadout.value = it }

    suspend fun startBenchmark(capLevel: Int): Result<BenchmarkAttemptDto> =
        runCatching { gameApi.startBenchmarkAttempt(BenchmarkAttemptStartRequest(capLevel)) }

    suspend fun answerBenchmark(
        attemptId: String,
        challengeId: String,
        selectedOptionId: String?,
        selectedOptionIds: List<String>?,
    ): Result<BenchmarkAnswerAckDto> =
        runCatching {
            gameApi.answerBenchmarkQuestion(
                attemptId,
                BenchmarkAnswerRequest(challengeId, selectedOptionId, selectedOptionIds),
            )
        }

    /**
     * Nộp một bài thi.
     *
     * Phản hồi mang theo profile ở trạng thái sau khi chấm, nên nó thay thẳng bản đang cache: khi
     * đỗ thì level nó mang theo chính là level vốn đang bị giữ lại, và mọi màn hình đang đọc
     * [profile] -- header lộ trình, tab profile -- đều đang hiện con số bị chặn cho tới khi cái
     * này về tới.
     */
    suspend fun submitBenchmark(attemptId: String): Result<BenchmarkResultDto> =
        runCatching { gameApi.submitBenchmarkAttempt(attemptId) }
            .onSuccess { _profile.value = it.profile }

    suspend fun classes(): Result<List<GameClassDto>> = runCatching { gameApi.listClasses() }

    /** Đổi class là xoá sạch thanh skill đang trang bị phía server, nên loadout đang cache đi theo. */
    suspend fun chooseClass(classCode: String): Result<GameProfileDto> =
        runCatching { gameApi.chooseClass(ChooseClassRequest(classCode)) }
            .onSuccess {
                _profile.value = it
                refreshLoadout()
            }

    suspend fun skillTree(): Result<SkillTreeDto> = runCatching { gameApi.getSkillTree() }

    /** Tốn vàng, nên profile đã cũ ngay lúc hàm này trả về. */
    suspend fun unlockSkill(skillId: String): Result<SkillNodeDto> =
        runCatching { gameApi.unlockSkill(skillId) }.onSuccess { refreshProfile() }

    suspend fun setLoadout(skillIds: List<String>): Result<LoadoutDto> =
        runCatching { gameApi.setLoadout(LoadoutRequest(skillIds)) }.onSuccess { _loadout.value = it }

    suspend fun inventory(): Result<InventoryDto> = runCatching { gameApi.getInventory() }

    suspend fun setEquipment(
        weaponId: String?,
        armorId: String?,
        trinketId: String?,
    ): Result<InventoryDto> =
        runCatching { gameApi.setEquipment(EquipmentRequest(weaponId, armorId, trinketId)) }

    /**
     * Đổi cách nhân vật của người chơi này được vẽ ra, mà card profile lại đọc chuyện đó từ
     * endpoint riêng của nó -- nên card đó cũ cho tới khi nó tự tải lại, chứ không phải thứ hàm
     * này vá được.
     */
    suspend fun wearSkin(skinCode: String?): Result<InventoryDto> =
        runCatching { gameApi.wearSkin(WearSkinRequest(skinCode)) }

    suspend fun shop(): Result<ShopDto> = runCatching { gameApi.getShop() }

    /**
     * Tốn vàng, nên profile đang cache đã cũ ngay lúc hàm này trả về -- cả phòng chờ lẫn tab
     * profile đều vẽ số dư từ đó.
     */
    suspend fun purchaseItem(itemId: String): Result<ShopDto> =
        runCatching { gameApi.purchaseItem(itemId) }.onSuccess { refreshProfile() }

    suspend fun currentSeason(): Result<SeasonDto> = runCatching { gameApi.getCurrentSeason() }

    /** Đăng xuất: tài khoản kế tiếp không được thừa hưởng thanh năng lượng hay thanh skill của tài khoản này. */
    fun clear() {
        _profile.value = null
        _loadout.value = null
    }
}

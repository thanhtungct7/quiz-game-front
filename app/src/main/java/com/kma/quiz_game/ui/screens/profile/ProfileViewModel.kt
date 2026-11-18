package com.kma.quiz_game.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.local.SettingsStore
import com.kma.quiz_game.data.local.ThemeMode
import com.kma.quiz_game.data.remote.dto.AchievementListDto
import com.kma.quiz_game.data.remote.dto.CombatBreakdownDto
import com.kma.quiz_game.data.remote.dto.InventoryDto
import com.kma.quiz_game.data.remote.dto.ItemDto
import com.kma.quiz_game.data.remote.dto.ItemKind
import com.kma.quiz_game.data.remote.dto.SelfProfileDto
import com.kma.quiz_game.data.remote.dto.UserRead
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.GameRepository
import com.kma.quiz_game.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val MAX_USERNAME_LENGTH = 50
const val MAX_BIO_LENGTH = 300

/** Ba bộ mặt của profile. Cái nào đang hiện là state, không phải điều hướng: một tab không phải
 * một nơi mà người chơi có thể bị gửi về, và đặt nó lên back stack sẽ làm cử chỉ back của hệ thống
 * đi qua các tab thay vì rời màn hình. */
enum class ProfileTab { OVERVIEW, STATISTICS, WARDROBE }

/**
 * Cái thanh mà một người chơi đã bấm để hỏi một con số từ đâu ra.
 *
 * Mana cũng được phân định và mang theo cùng ba cái kia, nhưng nó không phải một trong ba cái thanh
 * -- card hiện ra những gì một trận đấu được thắng hay thua bởi, còn mana là một ngân sách chứ
 * không phải một thước đo phần build. Nó vẫn xuất hiện như một cột bên trong bản chi tiết.
 */
enum class CombatStat { HP, ATK, DEFENCE }

data class ProfileUiState(
    val userId: String = "",
    val email: String = "",
    val avatarUrl: String? = null,
    val hasUploadedAvatar: Boolean = false,
    val isLoading: Boolean = true,
    val isUploadingAvatar: Boolean = false,
    val errorMessage: String? = null,
    /** Những gì đang được lưu, giữ riêng khỏi bản nháp để màn hình chỉnh sửa biết cái gì đã đổi. */
    val username: String = "",
    val bio: String = "",
    val draftUsername: String = "",
    val draftBio: String = "",
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    /**
     * Card tổng hợp: level, bậc CEFR, thành tích PvP và tổng lượng học trong một payload.
     *
     * Null trong lúc nó còn đang trên đường, hoặc khi nó thất bại. Cố ý không bắt buộc phải có để
     * màn hình vẽ ra được -- danh tính thì tải từ một endpoint khác, và một người chơi mà card
     * không tới được thì vẫn phải thấy tên mình và chỉnh được nó.
     */
    val card: SelfProfileDto? = null,

    // --- các tab ---
    val selectedTab: ProfileTab = ProfileTab.OVERVIEW,

    /**
     * Phần build chi tiết, tải ở lần đầu một cái thanh bị bấm.
     *
     * Giữ lại sau khi modal đóng để mở lại nó là tức thì; nó không thể cũ đi trong lúc màn hình
     * còn mở, vì không gì trên màn hình này đổi được một phần build.
     */
    val combat: CombatBreakdownDto? = null,
    val isLoadingCombat: Boolean = false,
    /** Modal đang mở nói về cái thanh nào. Null nghĩa là modal đã đóng. */
    val breakdownStat: CombatStat? = null,

    /** Cả cái giá thành tích, tải khi tab tủ đồ được mở lần đầu chứ không tải cùng card: nó là
     * payload nặng nhất ở đây và phần lớn các phiên thì không bao giờ mở nó. */
    val achievements: AchievementListDto? = null,
    val isLoadingAchievements: Boolean = false,

    /** Skin và card sống trong cùng cái túi đồ với trang bị; tủ đồ hiện ra cái nửa được mặc chứ
     * không phải nửa dùng để đánh nhau. */
    val inventory: InventoryDto? = null,
    val isLoadingInventory: Boolean = false,

    /** Sheet chỉnh sửa. Là một modal chứ không phải một màn hình, nên một lần đổi tên không tốn
     * một lần điều hướng. */
    val isEditing: Boolean = false,

    /** Bảng màu mà bản cài này vẽ theo. Đọc từ `SettingsStore`, không từ tài khoản: nó là thuộc
     * tính của chiếc điện thoại, nên nó ở đây chứ không ở trong payload profile. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
) {
    val hasAvatar: Boolean get() = avatarUrl != null

    /** Chỉ một avatar tải lên mới xoá được -- xem [ProfileUiState.hasUploadedAvatar]. */
    val canRemoveAvatar: Boolean get() = hasUploadedAvatar && !isUploadingAvatar

    /**
     * Phản chiếu đúng các giới hạn của backend: username nhiều nhất 50, bio nhiều nhất 300. Việc
     * để trống một tên hiển thị vốn đã được đặt thì bị từ chối ở đây vì backend cũng từ chối nó --
     * bắt nó ở UI là khác biệt giữa một thông báo và một lần không làm gì cả trong im lặng.
     */
    val isDraftValid: Boolean
        get() {
            val name = draftUsername.trim()
            val nameIsValid = name.length <= MAX_USERNAME_LENGTH &&
                (name.isNotEmpty() || username.isEmpty())
            return nameIsValid && draftBio.trim().length <= MAX_BIO_LENGTH
        }

    val hasChanges: Boolean
        get() = draftUsername.trim() != username || draftBio.trim() != bio

    val canSubmit: Boolean get() = !isSaving && isDraftValid && hasChanges

    /** Được mặc, không dùng để đánh nhau: tủ đồ vẽ những cái này và màn hình trang bị vẽ phần còn lại. */
    val skins: List<ItemDto>
        get() = inventory?.items.orEmpty().filter { it.kind == ItemKind.SKIN }

    /** Các card sưu tập, hiện cạnh các skin -- chúng là thứ còn lại mà một người chơi sở hữu và
     * chẳng làm gì trong một trận đấu. */
    val collectibleCards: List<ItemDto>
        get() = inventory?.items.orEmpty().filter { it.kind == ItemKind.CARD }

    /**
     * Các badge mà tab tổng quan hiện ra.
     *
     * Lấy từ card chứ không từ [achievements], để ba cái đó có mặt ngay ở lần vẽ đầu tiên mà không
     * phải chờ cái giá thành tích -- cái giá chỉ được tải nếu tab tủ đồ được mở.
     */
    val featuredAchievements get() = card?.featuredAchievements.orEmpty()
}

/**
 * Đứng sau nó là profile đang cache của [ProfileRepository] chứ không phải một bản sao của riêng
 * nó: màn hình profile và các màn hình chỉnh sửa mỗi bên có một instance riêng của ViewModel này,
 * và việc cùng thu một flow dùng chung chính là thứ giữ chúng khỏi trôi lệch khỏi nhau sau một lần lưu.
 */
class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val gameRepository: GameRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            profileRepository.profile.filterNotNull().collect { user ->
                _uiState.update { it.applyProfile(user) }
            }
        }
        // Một collector thứ hai, không phải một lần tải thứ hai: repository làm mới card sau mỗi
        // lần đổi tên và đổi avatar, và đây là thứ đem điều đó tới được màn hình.
        viewModelScope.launch {
            profileRepository.selfProfile.collect { card ->
                _uiState.update { it.copy(card = card) }
            }
        }
        // Cái switch trên màn hình này không phải thứ duy nhất đổi được giá trị đó -- activity đọc
        // cùng cái flow -- nên màn hình đi theo store chứ không theo lần ghi cuối của chính nó.
        viewModelScope.launch {
            settingsStore.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
    }

    /**
     * Do màn hình gọi lúc vào composition chứ không từ `init`: view model này sống lâu hơn cái tab
     * của nó, và những gì card vẽ có thể bị đổi từ một tab khác -- mặc một skin vào ở Nhân vật
     * chính là thứ thắp sáng cái bệ của nhân vật ở đây.
     */
    fun load() {
        // Chỉ một lần tải đầu, chưa có cache, mới đáng một vòng xoay; một lần kiểm tra lại thì nên
        // để yên bất cứ thứ gì vốn đã nằm trên màn hình.
        _uiState.update {
            it.copy(isLoading = profileRepository.profile.value == null, errorMessage = null)
        }
        viewModelScope.launch {
            profileRepository.refresh().onFailure { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.toUserMessage()) }
            }
        }
        // Thất bại ở đây không đáng một thông báo lỗi: phần danh tính ở trên mới là thứ màn hình
        // cần để dùng được, còn card là phần làm giàu thêm và nó đơn giản là vắng mặt.
        viewModelScope.launch { profileRepository.refreshSelfProfile() }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(draftUsername = value, errorMessage = null, isSaved = false) }
    }

    fun onBioChange(value: String) {
        _uiState.update { it.copy(draftBio = value, errorMessage = null, isSaved = false) }
    }

    /** Ném đi một lần chỉnh sửa bị bỏ dở, để mở lại màn hình là bắt đầu từ những gì đang được lưu. */
    fun discardDraft() {
        _uiState.update {
            it.copy(
                draftUsername = it.username,
                draftBio = it.bio,
                errorMessage = null,
                isSaved = false,
            )
        }
    }

    fun save() {
        val state = _uiState.value
        if (!state.canSubmit) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null, isSaved = false) }
        viewModelScope.launch {
            val username = state.draftUsername.trim()
            profileRepository.updateProfile(
                // Chỉ gửi những gì đã đổi: một trường bị bỏ ra nghĩa là "cứ để yên" với backend,
                // mà đó là một cách ít hơn để đè mất cái trường kia.
                username = username.takeIf { it != state.username && it.isNotEmpty() },
                // "" là xoá bio; null thì sẽ bị bỏ khỏi body và chẳng đổi gì cả.
                bio = state.draftBio.trim().takeIf { it != state.bio },
            )
                .onSuccess { _uiState.update { it.copy(isSaved = true) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.toUserMessage())
                    }
                }
        }
    }

    fun uploadAvatar(content: ByteArray, mimeType: String) {
        _uiState.update { it.copy(isUploadingAvatar = true, errorMessage = null) }
        viewModelScope.launch {
            profileRepository.uploadAvatar(content, mimeType).onFailure { error ->
                _uiState.update {
                    it.copy(isUploadingAvatar = false, errorMessage = error.toUserMessage())
                }
            }
        }
    }

    fun removeAvatar() {
        _uiState.update { it.copy(isUploadingAvatar = true, errorMessage = null) }
        viewModelScope.launch {
            profileRepository.removeAvatar().onFailure { error ->
                _uiState.update {
                    it.copy(isUploadingAvatar = false, errorMessage = error.toUserMessage())
                }
            }
        }
    }

    /** Đưa ra một thất bại xảy ra từ trước mọi request -- một bức ảnh được chọn mà không đọc được. */
    fun onAvatarReadFailed() {
        _uiState.update {
            it.copy(
                isUploadingAvatar = false,
                errorMessage = "Không đọc được ảnh đã chọn. Hãy thử ảnh khác.",
            )
        }
    }

    /**
     * Đổi tab, và tải những gì tab đó cần nếu chúng chưa được tải.
     *
     * Việc tải là theo từng tab và chỉ một lần. Tải cả ba ngay từ đầu sẽ làm lần vẽ đầu tiên phải
     * chờ hai payload mà phần lớn các phiên không bao giờ nhìn tới; còn tải lại ở mỗi lần đổi tab
     * sẽ làm các tab cảm giác chậm dần đi khi màn hình càng mở lâu.
     */
    fun onTabSelected(tab: ProfileTab) {
        if (_uiState.value.selectedTab == tab) return
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == ProfileTab.WARDROBE) loadWardrobe()
    }

    /**
     * Lưu bảng màu đã chọn. UI không được cập nhật ở đây: store là nguồn duy nhất, và cái collector
     * trong `init` mới là thứ đem thay đổi đó về lại cả màn hình này lẫn activity.
     */
    fun setThemeMode(mode: ThemeMode) {
        if (_uiState.value.themeMode == mode) return
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    /** Mở bản chi tiết cho một cái thanh, tải các dòng ở lần đầu. */
    fun openBreakdown(stat: CombatStat) {
        _uiState.update { it.copy(breakdownStat = stat) }
        loadCombatBreakdown()
    }

    fun closeBreakdown() {
        _uiState.update { it.copy(breakdownStat = null) }
    }

    /** Mở sheet chỉnh sửa trên những gì đang được lưu, bỏ đi mọi bản nháp dở dang. */
    fun openEditor() {
        _uiState.update {
            it.copy(
                isEditing = true,
                draftUsername = it.username,
                draftBio = it.bio,
                errorMessage = null,
                isSaved = false,
            )
        }
    }

    fun closeEditor() {
        _uiState.update { it.copy(isEditing = false) }
        discardDraft()
    }

    private fun loadCombatBreakdown() {
        val state = _uiState.value
        if (state.combat != null || state.isLoadingCombat) return
        _uiState.update { it.copy(isLoadingCombat = true) }
        viewModelScope.launch {
            profileRepository.combatBreakdown()
                .onSuccess { breakdown ->
                    _uiState.update { it.copy(combat = breakdown, isLoadingCombat = false) }
                }
                // Modal lùi về các con số tổng mà card vốn đã mang theo, nên một bản chi tiết thất
                // bại chỉ mất phần chi tiết chứ không mất cả cái sheet.
                .onFailure { _uiState.update { it.copy(isLoadingCombat = false) } }
        }
    }

    /**
     * Hai payload đứng sau tab tủ đồ, tải cùng nhau ở lần đầu nó được mở.
     *
     * Chẳng thất bại nào trong hai cái đáng một banner lỗi: mỗi phần tự nói nó đang rỗng, mà đó
     * cũng là thứ một tài khoản chẳng có gì trong đó sẽ hiện ra.
     */
    private fun loadWardrobe() {
        val state = _uiState.value
        if (state.achievements == null && !state.isLoadingAchievements) {
            _uiState.update { it.copy(isLoadingAchievements = true) }
            viewModelScope.launch {
                profileRepository.achievements()
                    .onSuccess { list ->
                        _uiState.update {
                            it.copy(achievements = list, isLoadingAchievements = false)
                        }
                    }
                    .onFailure { _uiState.update { it.copy(isLoadingAchievements = false) } }
            }
        }
        if (state.inventory == null && !state.isLoadingInventory) {
            _uiState.update { it.copy(isLoadingInventory = true) }
            viewModelScope.launch {
                gameRepository.inventory()
                    .onSuccess { held ->
                        _uiState.update { it.copy(inventory = held, isLoadingInventory = false) }
                    }
                    .onFailure { _uiState.update { it.copy(isLoadingInventory = false) } }
            }
        }
    }

    private fun ProfileUiState.applyProfile(user: UserRead) = copy(
        userId = user.id,
        email = user.email,
        avatarUrl = user.avatarUrl,
        hasUploadedAvatar = user.hasUploadedAvatar,
        username = user.username.orEmpty(),
        bio = user.bio.orEmpty(),
        draftUsername = user.username.orEmpty(),
        draftBio = user.bio.orEmpty(),
        isLoading = false,
        isUploadingAvatar = false,
        isSaving = false,
        errorMessage = null,
    )
}

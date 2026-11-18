package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Các kiểu dữ liệu trên đường truyền của các endpoint `game` -- vị thế của người chơi ở ngoài mọi
 * match đơn lẻ: level, vàng, năng lượng, class, cây skill, loadout, túi đồ và bảng xếp hạng mùa giải.
 *
 * Đây là lớp mà cả hai chế độ chơi đều đọc từ đó. Một match duo và một battle trong bài học đều
 * đánh nhau bằng chỉ số class, các skill đã trang bị và các bonus trang bị được phân định ở đây,
 * nên không màn hình nào vẽ được thanh skill mà thiếu nó.
 *
 * Những giá trị có dáng danh mục (`effect`, `rarity`, `kind`, `slot`, `tier`, `unlockKind`,
 * `lockedReason`) vẫn để chuỗi thô vì đúng cái lý do đã nói ở [DuoPlayerDto]: server có thể thêm
 * một dòng vào bất cứ bảng nào trong số đó, và một dòng mới không được phép làm hỏng việc giải mã.
 */

// --- Profile --------------------------------------------------------------

/**
 * Thanh năng lượng. Năng lượng hồi theo kiểu lười -- không có gì chạy ở nền, giá trị đã lưu được
 * đọc đối chiếu với việc nó đã nằm đó bao lâu -- nên [nextRegenAt] là null đúng vào lúc thanh đã
 * đầy và không có gì đang dồn lên.
 */
@Serializable
data class EnergyDto(
    val current: Int,
    val maximum: Int,
    val nextRegenAt: String? = null,
) {
    val isEmpty: Boolean get() = current <= 0

    val fraction: Float get() = if (maximum <= 0) 0f else current.toFloat() / maximum
}

@Serializable
data class GameProfileDto(
    val userId: String,
    val level: Int,
    val totalExp: Int,
    val expForCurrentLevel: Int,
    val expForNextLevel: Int,
    val expToNextLevel: Int,
    val gold: Int,
    val classCode: String? = null,
    val className: String? = null,
    /** Bộ trang phục mặc vào trận; null là mặc màu áo của chính môn phái. */
    val skinCode: String? = null,
    val energy: EnergyDto,
    val dayStreak: Int,
    val bestDayStreak: Int,
    /**
     * Chốt chặn năng lực mà [level] đang bị giữ lại ở đó, hoặc null khi không có gì giữ nó.
     *
     * Kinh nghiệm vẫn dồn lên khi đã qua một mốc trần nhưng *level* thì không, nên một người học
     * bị chặn mà không được nói gì sẽ ngồi nhìn thanh của mình đầy lên trong khi level thì đứng im
     * mà chẳng có lời giải thích nào. Khác null chính là đúng điều kiện để mời thi Benchmark Exam
     * -- xem `duo-game-back/app/schemas/game/game.py`, nơi nói đúng điều này từ phía bên kia.
     */
    val pendingBenchmarkLevel: Int? = null,
) {
    /** Người chơi đã đi được bao xa trong level hiện tại, để vẽ thanh dưới tên họ. */
    val levelFraction: Float
        get() {
            val span = expForNextLevel - expForCurrentLevel
            return if (span <= 0) 0f else ((totalExp - expForCurrentLevel).toFloat() / span).coerceIn(0f, 1f)
        }
}

// --- Các class ------------------------------------------------------------

/**
 * Một class trong màn chọn.
 *
 * [atk] là sát thương mà một câu trả lời đúng thực sự gây ra -- con số duy nhất có thể đặt cạnh
 * [maxHp] bên nó để so -- và là thứ màn chọn vẽ ra. Server suy nó ra trong
 * `combat_stats.attack_for`, nên ở đây không có gì hiện thực lại phép chuyển đổi đó và màn chọn
 * cũng không thể trôi lệch khỏi card profile.
 *
 * [damagePermille] là đúng dữ kiện đó nhưng ở dạng phần nghìn (900 là x0.9, 1250 là x1.25): chính
 * xác, và được giữ trên đường truyền vì API có công bố nó, nhưng không hiện ra -- một hệ số nhân
 * không phải thứ mà một người chơi đang chọn class có thể đem ra so.
 */
@Serializable
data class GameClassDto(
    val code: String,
    val name: String,
    val description: String,
    val maxHp: Int,
    val atk: Int,
    val damagePermille: Int,
    val startingMana: Int,
    val defence: Int,
    val isCurrent: Boolean,
)

@Serializable
data class ChooseClassRequest(val classCode: String)

// --- Benchmark Exam ---------------------------------------------------------

/**
 * Dự một lượt thi Benchmark Exam gắn với một mốc trần. Server rút đề và chấm bài; không con số
 * nào client đếm được tin cậy cả.
 */
@Serializable
data class BenchmarkAttemptStartRequest(val capLevel: Int)

/**
 * Một đề vừa rút. [questions] không mang theo đáp án. [startedAt] và [expiresAt] là các mốc thời
 * gian của server; client chỉ dùng *khoảng cách* giữa hai mốc đó, nên một đồng hồ máy bị lệch
 * cũng không dịch được hạn chót.
 */
@Serializable
data class BenchmarkAttemptDto(
    val attemptId: String,
    val capLevel: Int,
    val questions: List<ChallengeDto>,
    val total: Int,
    val passPercent: Int,
    val startedAt: String,
    val expiresAt: String,
)

/** Một câu trả lời. Đúng một trong hai trường option được đặt, như ở [AnswerCheckRequest]. */
@Serializable
data class BenchmarkAnswerRequest(
    val challengeId: String,
    val selectedOptionId: String? = null,
    val selectedOptionIds: List<String>? = null,
)

/** Rằng một câu trả lời đã được nhận -- cố ý không nói nó đúng hay sai. */
@Serializable
data class BenchmarkAnswerAckDto(
    val attemptId: String,
    val answeredCount: Int,
    val total: Int,
)

/** Điểm, và profile sau khi có điểm: một lần đỗ về tới là mốc trần đã được nhấc lên rồi. */
@Serializable
data class BenchmarkResultDto(
    val attemptId: String,
    val capLevel: Int,
    val status: String,
    val correctCount: Int,
    val total: Int,
    val percent: Int,
    val passPercent: Int,
    val passed: Boolean,
    val submittedAt: String? = null,
    val profile: GameProfileDto,
)

// --- Các skill ------------------------------------------------------------

/**
 * Một nút của cây skill. [parentCode] là cạnh nối: một nút mở ra khi nút cha đã sở hữu, level đủ
 * cao và có đủ vàng.
 *
 * [lockedReason] là null đúng vào lúc nút đó mở khoá được ngay. `NEEDS_UNIT` là cái đáng chú ý --
 * một chiêu cuối mua bằng việc học chứ không bằng vàng, mở ra khi mọi lesson của [unlockUnitId]
 * đã hoàn thành.
 */
@Serializable
data class SkillNodeDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String,
    val effect: String = "",
    val classCode: String? = null,
    val tier: Int = 1,
    val parentCode: String? = null,
    val manaCost: Int = 0,
    val magnitude: Int = 0,
    val durationRounds: Int = 0,
    val unlockKind: String = "",
    val unlockLevel: Int = 1,
    val goldPrice: Int = 0,
    val unlockUnitId: String? = null,
    val owned: Boolean = false,
    val unlockable: Boolean = false,
    val lockedReason: String? = null,
    /** 0..2 khi skill này nằm trên thanh, null khi nó đã sở hữu nhưng chưa trang bị. */
    val equippedSlot: Int? = null,
)

@Serializable
data class SkillTreeDto(
    val level: Int,
    val gold: Int,
    val classCode: String? = null,
    val loadoutSlots: Int = LOADOUT_SLOTS,
    val skills: List<SkillNodeDto> = emptyList(),
)

/** Vì sao một nút chưa mở khoá được. Không có nghĩa là mở được. */
object SkillLockReason {
    const val WRONG_CLASS = "WRONG_CLASS"
    const val NEEDS_PARENT = "NEEDS_PARENT"
    const val NEEDS_LEVEL = "NEEDS_LEVEL"
    const val NEEDS_GOLD = "NEEDS_GOLD"
    const val NEEDS_UNIT = "NEEDS_UNIT"
}

object SkillUnlockKind {
    const val STARTER = "STARTER"
    const val LEVEL_GOLD = "LEVEL_GOLD"
    const val UNIT_COMPLETION = "UNIT_COMPLETION"
}

/** Một skill làm gì. Danh mục nắm các con số; chỗ này chọn icon và cách diễn đạt. */
object SkillEffect {
    const val DOUBLE_DAMAGE = "DOUBLE_DAMAGE"
    const val DAMAGE_REDUCTION = "DAMAGE_REDUCTION"
    const val HEAL = "HEAL"
    const val TIME_PENALTY = "TIME_PENALTY"
    const val REMOVE_OPTIONS = "REMOVE_OPTIONS"
    const val MANA_BURN = "MANA_BURN"
    const val COMBO_KEEP = "COMBO_KEEP"
    const val EXECUTE = "EXECUTE"

    /**
     * Cộng thêm giây vào mốc thời gian mà câu trả lời đúng kế tiếp của người niệm được chấm theo,
     * nên đọc kỹ một câu hỏi khó không còn phải trả giá bằng điểm thưởng tốc độ.
     *
     * Cái tên phải giữ đúng là `TIME_BONUS`: đây là các giá trị trên đường truyền, đem so với
     * chuỗi `effect` mà một ô loadout mang về, không phải một bộ từ vựng riêng của app. Viết nó
     * thành bất cứ gì khác sẽ làm [PVP_LIFELINE_EFFECTS] bỏ sót một trợ lực thật và thanh skill
     * PvP khoá nó lại thành "chỉ PvE".
     */
    const val TIME_BONUS = "TIME_BONUS"
}

/**
 * Ba "Trợ Lực Tri Thức" mà một trận đấu cho phép: chỉ giúp về mặt học tập, không có hiệu ứng
 * chiến đấu. Mọi thứ khác trong [SkillEffect] vẫn dùng được ở PvE, nơi các con số RPG vẫn là thật
 * -- xem `duo-game-back/android.md` §1.3 và §6.3 để biết vì sao PvP hẹp hơn.
 */
val PVP_LIFELINE_EFFECTS = setOf(SkillEffect.REMOVE_OPTIONS, SkillEffect.COMBO_KEEP, SkillEffect.TIME_BONUS)

/** Ba cái một lúc, và chỉ một skill đã trang bị mới niệm được. */
const val LOADOUT_SLOTS = 3

@Serializable
data class LoadoutSlotDto(
    val slotIndex: Int,
    val skillId: String,
    val code: String,
    val name: String,
    val effect: String = "",
    val manaCost: Int = 0,
)

@Serializable
data class LoadoutDto(val slots: List<LoadoutSlotDto> = emptyList())

/** Ít hơn ba cũng được; danh sách rỗng là xoá sạch thanh skill. */
@Serializable
data class LoadoutRequest(val skillIds: List<String> = emptyList())

// --- Vật phẩm -------------------------------------------------------------

@Serializable
data class ItemDto(
    val id: String,
    val code: String,
    val name: String,
    /** EQUIPMENT / SKIN / CARD. Chỉ EQUIPMENT mới mang bonus. */
    val kind: String = "",
    /** WEAPON / ARMOR / TRINKET, null với bất cứ thứ gì không phải trang bị. */
    val slot: String? = null,
    val rarity: String = "",
    /** Phần nghìn trên EXP mà một match hay lesson trả ra: 45 là +4.5%. */
    val bonusExpPermille: Int = 0,
    /** Phần nghìn trên Vàng mà một match hay lesson trả ra. */
    val bonusGoldPermille: Int = 0,
    val quantity: Int = 1,
    val equipped: Boolean = false,
)

/**
 * Trang bị không còn dịch một con số chiến đấu nào nữa: thứ nó mua được là một tỷ lệ phần trăm
 * cộng lên phần mà một match hay lesson *trả ra*, không bao giờ là cộng lên cơ hội thắng nó. Các
 * bonus ở đây đã được server chặn trần, nên đây đúng là thứ lần trả thưởng kế tiếp sẽ dùng.
 */
@Serializable
data class InventoryDto(
    val items: List<ItemDto> = emptyList(),
    val bonusExpPermille: Int = 0,
    val bonusGoldPermille: Int = 0,
    /** Skin đang khoe, hoặc null để lấy màu của chính bậc CEFR. Xem `heroGlowFor`. */
    val skinCode: String? = null,
)

/** Code null là bỏ skin hiện tại xuống; nó không phải một trường bị bỏ sót. */
@Serializable
data class WearSkinRequest(
    val skinCode: String? = null,
)

/**
 * Một dòng trên kệ của shop.
 *
 * Không có trường bonus nào, mà đó là chủ ý chứ không phải sơ suất: chỉ những món trang trí có
 * bonus bằng không mới có giá phía server, nên vàng mua được dáng vẻ chứ không bao giờ mua được
 * lợi thế. Trang bị thì vẫn chỉ ra từ hòm.
 */
@Serializable
data class ShopItemDto(
    val id: String,
    val code: String,
    val name: String,
    /** Hôm nay thì luôn là SKIN; giữ lại để một loại trang trí trong tương lai không cần sửa client. */
    val kind: String = "",
    val rarity: String = "",
    val goldPrice: Int = 0,
    val owned: Boolean = false,
)

/** Kệ hàng và số dư cùng nhau, nên phản hồi của một lần mua không để lại gì cũ phải tải lại. */
@Serializable
data class ShopDto(
    val gold: Int = 0,
    val items: List<ShopItemDto> = emptyList(),
)

@Serializable
data class EquipmentRequest(
    val weaponId: String? = null,
    val armorId: String? = null,
    val trinketId: String? = null,
)

object EquipmentSlot {
    const val WEAPON = "WEAPON"
    const val ARMOR = "ARMOR"
    const val TRINKET = "TRINKET"
}

object ItemKind {
    const val EQUIPMENT = "EQUIPMENT"
    const val SKIN = "SKIN"
    const val CARD = "CARD"
}

// --- Mùa giải -------------------------------------------------------------

/**
 * Bảng xếp hạng mùa giải. `duo_ratings` là rating mọi thời đại và không bao giờ bị reset; đây là
 * phần phóng chiếu có reset, mở mỗi mùa mới ở mức 70% của mùa trước.
 */
@Serializable
data class SeasonDto(
    val code: String,
    val name: String,
    val startsAt: String,
    val endsAt: String,
    val rating: Int,
    val peakRating: Int,
    val tier: String = "",
    val nextTier: String? = null,
    val ratingToNextTier: Int? = null,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
)

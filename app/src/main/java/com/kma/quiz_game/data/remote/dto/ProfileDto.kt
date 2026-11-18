package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Các kiểu dữ liệu trên đường truyền của các endpoint `profile` -- trọn một người chơi trong một
 * lời gọi.
 *
 * Đây là phần tổng hợp mà server lắp lại từ `users`, `user_game_profiles`, `duo_ratings` và các
 * bảng học tập. Trước đây client phải gọi ba endpoint rồi tự khâu chúng lại; giờ thì không, và nó
 * không được quay lại làm thế: một card chỉ tải được một nửa chính là cách hai màn hình đi tới chỗ
 * bất đồng về cùng một người chơi.
 *
 * Hai dạng, và sự khác biệt là có chủ ý. [SelfProfileDto] là thứ `GET /profile/me` trả lời và mang
 * theo nửa riêng tư; [PublicProfileDto] là thứ `GET /profile/{id}` trả lời về bất cứ ai khác và
 * trong đó không có email, vàng hay năng lượng gì cả.
 *
 * [PublicProfileDto.cefr] và [PvpStatsDto.tier] vẫn để chuỗi thô vì đúng cái lý do đã nói ở
 * [DuoPlayerDto]: chúng có dáng danh mục, server có thể mọc thêm một giá trị, và một bậc mới không
 * được phép làm hỏng việc giải mã của mọi màn hình có vẽ một card.
 */

@Serializable
data class PvpStatsDto(
    val rating: Int,
    val tier: String = "",
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    /** Vốn đã là phần trăm, làm tròn phía server tới một chữ số thập phân. */
    val winRate: Double = 0.0,
) {
    /** True trước match đầu tiên hoàn thành, khi mọi con số ở đây là giá trị mặc định chứ không
     * phải một phép đo -- điều đáng nói thẳng ra thay vì vẽ một tỷ lệ thắng 0%. */
    val hasPlayed: Boolean get() = matchesPlayed > 0
}

/**
 * Phía học tập.
 *
 * [accuracy] là số câu trả lời trúng trên số câu đã trả lời. Nó trung thực với những gì server lưu
 * chứ không phải chính xác: tiến độ được giữ dưới dạng kết quả tốt nhất từng đạt cho mỗi câu hỏi,
 * không phải một sổ ghi các câu trả lời, nên luyện lại thứ đã thuần thục sẽ kéo nó xuống. Nó không
 * bao giờ nói quá.
 */
@Serializable
data class LearningStatsDto(
    val challengesAttempted: Int = 0,
    val challengesMastered: Int = 0,
    val totalAttempts: Int = 0,
    val accuracy: Double = 0.0,
) {
    val hasAnswered: Boolean get() = totalAttempts > 0
}

/**
 * Bốn con số mà một người chơi mang vào trận, đã được phân định xong phía server.
 *
 * Class, trang bị và chuỗi ngày được `services/game/combat_stats.py` cộng lại, nên đây là những
 * con số mà một match sẽ dùng thật chứ không phải một phần gốc mà client còn phải tự lắp -- và đó
 * chính là toàn bộ lý do card có thể vẽ chúng thành các thanh mà vẫn trung thực.
 *
 * [atk] là sát thương một câu trả lời đúng gây ra, không phải hệ số nhân đứng sau nó:
 * [damagePermille] mang con số chính xác, nhưng chỉ [atk] mới đặt cạnh [hp] mà so được.
 */
@Serializable
data class CombatStatsDto(
    val hp: Int = 0,
    val atk: Int = 0,
    val defence: Int = 0,
    val mana: Int = 0,
    val damagePermille: Int = 0,
)

/**
 * Một dòng của câu hỏi "con số này từ đâu ra", lấy từ `GET /profile/me/combat`.
 *
 * Mọi con số đều là một lượng chênh, và các dòng cộng lại khớp đúng
 * [CombatBreakdownDto.total] -- kể cả trường hợp trần trang bị cắt bớt phần tổng, mà server quy
 * phần cắt đó về một dòng cụ thể một cách tham lam chứ không để nó không có chủ. Một bản chi tiết
 * mà cộng không khớp thì còn tệ hơn là không có.
 */
@Serializable
data class StatSourceDto(
    /** CLASS / EQUIPMENT / STREAK. Thô vì cái lý do danh mục nói ở trên. */
    val kind: String = "",
    val code: String = "",
    val label: String = "",
    val hp: Int = 0,
    val atk: Int = 0,
    val defence: Int = 0,
    val mana: Int = 0,
) {
    /** Dòng này có dịch được thứ gì hay không -- một class chẳng góp gì vào phòng thủ, và một dòng
     * toàn số không trong modal là nhiễu chứ không phải thông tin. */
    val isEmpty: Boolean get() = hp == 0 && atk == 0 && defence == 0 && mana == 0
}

object StatSourceKind {
    const val CLASS = "CLASS"
    const val EQUIPMENT = "EQUIPMENT"
    const val STREAK = "STREAK"
}

@Serializable
data class CombatBreakdownDto(
    val total: CombatStatsDto = CombatStatsDto(),
    val sources: List<StatSourceDto> = emptyList(),
)

/**
 * Một thành tích đã mở, ở dạng mà card hiện ra.
 *
 * [iconCode] được phân giải thành hình vẽ ở phía client, đúng như `artCode` của một monster: danh
 * mục có thể mọc thêm một thành tích trước khi có ai vẽ icon cho nó, nên một code lạ phải lùi về
 * một phương án dự phòng chứ không được để trống cái badge.
 */
@Serializable
data class AchievementDto(
    val code: String,
    val name: String = "",
    val description: String = "",
    /** PROGRESSION / LEARNING / PVP / PVE. */
    val category: String = "",
    val iconCode: String = "",
    val unlockedAt: String? = null,
)

/** Vẫn thế, cộng thêm còn cách bao xa -- tức thứ `GET /profile/me/achievements` trả về cho những
 * cái còn phải đạt. [current] bị chặn trần phía server, nên một thanh đã xong không thể đọc ra 130%. */
@Serializable
data class AchievementProgressDto(
    val code: String,
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val iconCode: String = "",
    val unlockedAt: String? = null,
    val threshold: Int = 0,
    val current: Int = 0,
    val unlocked: Boolean = false,
) {
    val fraction: Float
        get() = if (threshold <= 0) 0f else (current.toFloat() / threshold).coerceIn(0f, 1f)
}

@Serializable
data class AchievementListDto(
    val unlockedCount: Int = 0,
    val total: Int = 0,
    val items: List<AchievementProgressDto> = emptyList(),
) {
    /** Một badge thuộc về tab nào của cái giá, theo đúng thứ tự server đã sắp. */
    fun byCategory(category: String): List<AchievementProgressDto> =
        items.filter { it.category == category }
}

object AchievementCategory {
    const val PROGRESSION = "PROGRESSION"
    const val LEARNING = "LEARNING"
    const val PVP = "PVP"
    const val PVE = "PVE"
}

@Serializable
data class PublicProfileDto(
    val id: String,
    val username: String? = null,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val joinedAt: String? = null,
    val level: Int = 1,
    /** Bậc CEFR: "A1".."C2". */
    val cefr: String = "",
    val toeicEstimate: Int = 0,
    val classCode: String? = null,
    val dayStreak: Int = 0,
    val bestDayStreak: Int = 0,
    val pvp: PvpStatsDto,
    val learning: LearningStatsDto,
    val combat: CombatStatsDto = CombatStatsDto(),
    // Module nhân vật chưa tồn tại. Server khai báo các trường này và trả null cho tới khi nó có,
    // để card này không phải viết lại khi module đó tới -- và mọi composable có vẽ chúng đều phải
    // coi việc vắng mặt là chuyện bình thường chứ không phải một lỗi.
    val title: String? = null,
    val companionCharacter: String? = null,
    val skinCode: String? = null,
    /** Ba cái mở gần đây nhất, tức là thứ tab tổng quan vẽ ra. Không phải cả cái giá: payload này
     * được tải cho mỗi dòng bảng xếp hạng, còn danh sách đầy đủ thì có endpoint riêng của nó. */
    val featuredAchievements: List<AchievementDto> = emptyList(),
    val totalAchievementsUnlocked: Int = 0,
)

@Serializable
data class SelfProfileDto(
    val id: String,
    val username: String? = null,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val joinedAt: String? = null,
    val level: Int = 1,
    val cefr: String = "",
    val toeicEstimate: Int = 0,
    val classCode: String? = null,
    val dayStreak: Int = 0,
    val bestDayStreak: Int = 0,
    val pvp: PvpStatsDto,
    val learning: LearningStatsDto,
    val combat: CombatStatsDto = CombatStatsDto(),
    val title: String? = null,
    val companionCharacter: String? = null,
    val skinCode: String? = null,
    val featuredAchievements: List<AchievementDto> = emptyList(),
    val totalAchievementsUnlocked: Int = 0,

    // --- nửa riêng tư, không bao giờ có mặt trên card của người chơi khác ---
    val email: String = "",
    val hasUploadedAvatar: Boolean = false,
    val gold: Int = 0,
    val energy: EnergyDto? = null,
    val totalExp: Int = 0,
    val expForCurrentLevel: Int = 0,
    val expForNextLevel: Int = 0,
    val expToNextLevel: Int = 0,
    /** Null khi đã tới bậc cao nhất -- trên C2 thì không còn gì nữa. */
    val nextCefr: String? = null,
    val nextCefrAtLevel: Int? = null,
    /**
     * Ngày người học này học lần cuối, ISO `yyyy-MM-dd` theo UTC+7 (`StreakClock`), hoặc null nếu
     * họ chưa từng học.
     *
     * [dayStreak] một mình không trả lời được "hôm nay xong chưa?": nó đọc ra như nhau cả buổi tối
     * sau một lesson và sáng hôm sau. Đây mới là thứ phân biệt hai điều đó -- xem `WidgetStateStore`,
     * nơi đã phải đoán trước khi server công bố trường này.
     */
    val lastActiveDate: String? = null,
) {
    /** Đã đi được bao xa trong level hiện tại, để vẽ thanh dưới tên. Phản chiếu
     * [GameProfileDto.levelFraction]; hai bên đọc cùng những con số. */
    val levelFraction: Float
        get() {
            val span = expForNextLevel - expForCurrentLevel
            return if (span <= 0) 0f else ((totalExp - expForCurrentLevel).toFloat() / span).coerceIn(0f, 1f)
        }

    /** Đúng những trường mà card công khai mang theo, để vẽ cả hai bằng một composable. */
    fun asPublic(): PublicProfileDto = PublicProfileDto(
        id = id,
        username = username,
        bio = bio,
        avatarUrl = avatarUrl,
        joinedAt = joinedAt,
        level = level,
        cefr = cefr,
        toeicEstimate = toeicEstimate,
        classCode = classCode,
        dayStreak = dayStreak,
        bestDayStreak = bestDayStreak,
        pvp = pvp,
        learning = learning,
        combat = combat,
        title = title,
        companionCharacter = companionCharacter,
        skinCode = skinCode,
        featuredAchievements = featuredAchievements,
        totalAchievementsUnlocked = totalAchievementsUnlocked,
    )
}

package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Các kiểu dữ liệu trên đường truyền của phần PvE -- các endpoint REST dưới `/battles` và payload
 * WebSocket của một battle trong bài học.
 *
 * Tên trường để camelCase thuần: [com.kma.quiz_game.data.remote.NetworkModule.json] ánh xạ chúng
 * sang snake_case của backend, nên ở đây không cần `@SerialName` nào.
 *
 * Mọi tên đều mang tiền tố `Battle`/`Monster` kể cả ở chỗ duo đã có đúng khái niệm đó: hai tính
 * năng dùng chung một package `dto` nhưng không dùng chung một giao thức, và một `RoundStartDto`
 * dùng chung sẽ âm thầm ràng chúng lại với nhau.
 *
 * Câu hỏi mà `question.push` mang theo là một `ChallengePublicRead`, tức đúng là [ChallengeDto]
 * đang có -- dùng lại chứ không khai báo lần nữa.
 *
 * Ở đây không có vòng (round). Một battle là một cái đồng hồ: `question.push` mở một câu hỏi,
 * `answer.result` đóng nó lại, `state.tick` báo cáo toàn bộ trận đấu mười lần mỗi giây, và
 * `monster.swing` loan tin một cú đánh mà người chơi chẳng làm gì để gây ra.
 */

// --- Các kiểu giá trị dùng chung ------------------------------------------

enum class BattleStatusDto { IN_PROGRESS, WON, LOST, ABANDONED }

enum class BattleEndReasonDto { MONSTER_DOWN, PLAYER_DOWN, OUT_OF_QUESTIONS, LEFT, CANCELLED }

/** Monster ở dạng mà trận đấu cần; phần văn mô tả thì nằm ở khung nhìn danh mục. */
@Serializable
data class MonsterDto(
    val code: String,
    val name: String,
    val tier: Int,
    val maxHp: Int,
    val attackDamage: Int,
    val isBoss: Boolean,
    val artCode: String,
    /** Một lần lấy đà mất bao lâu. Đấu trường vẽ cái vòng dựa vào con số này. */
    val castIntervalMs: Int = 0,
)

// --- REST: /battles/* -----------------------------------------------------

@Serializable
data class MonsterCatalogDto(
    val code: String,
    val name: String,
    val description: String,
    val tier: Int,
    val maxHp: Int,
    val attackDamage: Int,
    val isBoss: Boolean,
    val artCode: String,
)

/** Ai canh một lesson, và người chơi này đã đối đầu với họ ra sao. */
@Serializable
data class MonsterPreviewDto(
    val lessonId: String,
    val lessonTitle: String,
    val monster: MonsterCatalogDto,
    val cleared: Boolean,
    val bestHpLeft: Int? = null,
    val lastPlayedAt: String? = null,
)

/** Một cửa ải trên bản đồ khoá học. */
@Serializable
data class CourseMonsterDto(
    val unitId: String,
    val lessonId: String,
    val monsterCode: String,
    val isBoss: Boolean,
    val artCode: String,
    val cleared: Boolean,
)

/** Mọi cửa ải của một khoá học trong một payload -- bản đồ vẽ hàng trăm cái một lúc. */
@Serializable
data class CourseMonstersDto(
    val courseId: String,
    val lessons: List<CourseMonsterDto> = emptyList(),
)

@Serializable
data class BattleHistoryDto(
    val id: String,
    val lessonId: String,
    val monsterCode: String,
    val status: BattleStatusDto,
    val endReason: BattleEndReasonDto? = null,
    val playerHpLeft: Int,
    val monsterHpLeft: Int,
    val roundsPlayed: Int,
    val correctCount: Int,
    val bestCombo: Int,
    val expAwarded: Int,
    val goldAwarded: Int,
    val firstClear: Boolean,
    val startedAt: String,
    val finishedAt: String? = null,
)

// --- Các payload WebSocket ------------------------------------------------

@Serializable
data class BattleConnectedDto(
    val userId: String,
    val activeBattleId: String? = null,
    val serverTimeMs: Long = 0,
)

@Serializable
data class BattleStartedDto(
    val battleId: String,
    val lessonId: String,
    val lessonTitle: String,
    /** Lesson có bao nhiêu câu hỏi. Không phải độ dài: bộ câu hỏi sẽ quay lại từ đầu. */
    val questionsInPool: Int,
    val monster: MonsterDto,
    val monsterHp: Int,
    val yourHp: Int,
    val yourMaxHp: Int,
    val yourMana: Int,
    val tickHz: Int = 0,
    val snapshotHz: Int = 0,
    val serverTimeMs: Long = 0,
)

/** Một hiệu ứng đang đứng trên người chơi, ở dạng mà HUD cần để vẽ nó. */
@Serializable
data class BattleActiveEffectDto(
    val code: String = "",
    /** Tên hiệu ứng lấy từ danh mục của server; chỉ để hiện, không bao giờ để rẽ nhánh. */
    val effect: String = "",
    val magnitude: Int = 0,
    val expiresAt: Long = 0,
)

/**
 * Toàn bộ trận đấu, mười lần mỗi giây.
 *
 * [t] là đồng hồ của chính server ở thời điểm snapshot được tạo, và mọi mốc thời gian khác ở đây
 * đều nằm trên cùng thang đó. Chính việc ghép chúng lại là thứ cho phép client suy ra độ lệch của
 * mình chỉ từ một frame và dựng hoạt ảnh vòng niệm 60 fps từ một luồng 10 Hz, mà không cần tự
 * đồng bộ đồng hồ.
 *
 * [nextSwing] là chuỗi thô chứ không phải enum, và đó là cố ý: một giá trị server thêm về sau sẽ
 * làm kotlinx throw, mà bỏ rơi *đúng* frame này thì sẽ làm đấu trường đóng băng giữa trận.
 */
@Serializable
data class BattleStateTickDto(
    val t: Long,
    val yourHp: Int,
    val yourMaxHp: Int,
    val yourMana: Int,
    val combo: Int,
    val monsterHp: Int,
    val monsterMaxHp: Int,
    val castEndsAt: Long,
    val nextSwing: String = "",
    val nextSwingDamage: Int = 0,
    /** Bằng không khi không có câu hỏi nào trên màn hình và cũng không có câu nào đang chờ. */
    val lockoutEndsAt: Long = 0,
    val effects: List<BattleActiveEffectDto> = emptyList(),
)

/**
 * Một câu hỏi, mở ra cùng với cái token dùng để trả lời nó.
 *
 * Dùng token chứ không phải chỉ số vì bộ câu hỏi được dùng lại: cùng một câu có thể đến lượt hai
 * lần một cách hợp lý, và lúc đó một chỉ số không còn nói được câu trả lời thuộc về lần hiện nào.
 * [poolPass] lớn hơn không nghĩa là người chơi đã xem hết một vòng và những lần lặp lại không còn
 * làm tiến độ lesson nhích lên -- điều đáng nói ra trên màn hình hơn là để nó trông như một lỗi.
 */
@Serializable
data class BattleQuestionPushDto(
    val token: String,
    val question: ChallengeDto,
    val pushedAt: Long = 0,
    val poolPass: Int = 0,
)

/** Cú đánh của người chơi. Null với một câu trả lời sai. */
@Serializable
data class BattleBlowDto(
    val finalDamage: Int,
    /** QUICK / NORMAL / HEAVY. Để chuỗi thô, để một kiểu đánh mới không thể làm hỏng bộ giải mã. */
    val strike: String = "",
    val comboCount: Int = 0,
    val comboMultiplier: Float = 1f,
    val isCritical: Boolean = false,
    val elementMultiplier: Float = 1f,
)

/**
 * Một câu trả lời đã làm được gì.
 *
 * Hãy để ý thứ vắng mặt: máu của người chơi. Một câu trả lời không còn làm mất máu nữa -- trả lời
 * sai thì mất combo và mất nhịp vì [lockoutEndsAt], còn sát thương của monster thì tới theo đồng
 * hồ riêng của nó qua [MonsterSwingDto].
 */
@Serializable
data class BattleAnswerResultDto(
    val token: String,
    val correct: Boolean,
    /** Lựa chọn duy nhất đã được trả lời, hoặc null với câu hỏi ORDER, nơi không có ô nào là "cái"
     * đáp án. [optionIds] mang phần đã nộp trong cả hai trường hợp. */
    val optionId: String? = null,
    /** Những gì đã nộp: một option, hoặc các ô của câu hỏi ORDER theo thứ tự chúng được xếp. */
    val optionIds: List<String> = emptyList(),
    /** Đo trên server kể từ lúc nó đẩy câu hỏi ra. */
    val elapsedMs: Int = 0,
    val correctOptionIds: List<String> = emptyList(),
    val explanation: String? = null,
    val blow: BattleBlowDto? = null,
    val yourMana: Int,
    val combo: Int,
    val monsterHp: Int,
    val lockoutEndsAt: Long = 0,
)

/** Một cú đánh mà người chơi chẳng làm gì để phải nhận -- chỉ là lần niệm đã xong. */
@Serializable
data class MonsterSwingDto(
    val damage: Int,
    val enraged: Boolean = false,
    val yourHp: Int,
    val swingIndex: Int = 0,
    /** Lần lấy đà kế tiếp giờ kết thúc ở đâu, để cái vòng nạp lại mà không phải chờ một snapshot. */
    val castEndsAt: Long = 0,
)

@Serializable
data class BattleSkillUsedDto(
    val skillCode: String,
    val skillName: String,
    /** Tên hiệu ứng lấy từ danh mục của server; chỉ để hiện, không bao giờ để rẽ nhánh. */
    val effect: String = "",
    val magnitude: Int = 0,
    val manaSpent: Int = 0,
    val yourHp: Int,
    val yourMana: Int,
    val monsterHp: Int,
    /** Một skill ăn cắp đồng hồ sẽ dịch con số này, và đó là toàn bộ lý do nó đáng để niệm. */
    val castEndsAt: Long = 0,
    val readyAgainAt: Long = 0,
    /** Phần thêm chỉ người niệm thấy, chẳng hạn `removed_option_ids` của một skill REMOVE_OPTIONS. */
    val private: BattleSkillPrivateDto? = null,
)

@Serializable
data class BattleSkillPrivateDto(
    val removedOptionIds: List<String> = emptyList(),
)

@Serializable
data class BattleExpChangeDto(
    val before: Int,
    val after: Int,
    val delta: Int,
    val levelBefore: Int,
    val levelAfter: Int,
    val leveledUp: Boolean,
)

@Serializable
data class BattleGoldChangeDto(
    val before: Int,
    val after: Int,
    val delta: Int,
)

@Serializable
data class BattleLootDto(
    val code: String,
    val name: String,
    /** COMMON / RARE / EPIC / LEGENDARY, giữ ở dạng chuỗi để một độ hiếm mới không làm hỏng việc giải mã. */
    val rarity: String = "",
)

@Serializable
data class BattleStreakDto(
    val dayStreak: Int,
    val bestDayStreak: Int,
    val extended: Boolean,
)

/** Lesson giờ đứng ở đâu khi các câu trả lời của battle đã vào -- bằng chứng cả hai lớp đã nhích. */
@Serializable
data class BattleLessonProgressDto(
    val status: LessonProgressStatusDto,
    val correct: Int,
    val total: Int,
)

@Serializable
data class BattleFinishedDto(
    val battleId: String,
    val outcome: BattleStatusDto,
    val endReason: BattleEndReasonDto,
    val yourHpLeft: Int,
    val monsterHpLeft: Int,
    val answersGiven: Int,
    val correctCount: Int,
    val bestCombo: Int,
    val durationMs: Long = 0,
    /** Monster niệm xong được bao nhiêu lần. Số không chính là chuẩn hoàn hảo mới. */
    val monsterSwings: Int = 0,
    val firstClear: Boolean,
    val exp: BattleExpChangeDto,
    val gold: BattleGoldChangeDto,
    val lessonProgress: BattleLessonProgressDto,
    val loot: BattleLootDto? = null,
    val streak: BattleStreakDto? = null,
    /** Những nhiệm vụ hằng ngày mà battle này làm xong, tính cả lesson nó hoàn thành. */
    val questsCompleted: List<QuestCompletedDto> = emptyList(),
    /** Khác null khi thắng mà còn câu sai: bài chỉ hoàn thành sau khi sửa đúng hết các câu đó. */
    val remediation: RemediationBriefDto? = null,
)

/** Dấu thời gian được dội lại cộng với dấu của chính server, để ước lượng một lượt đi về. */
@Serializable
data class BattlePongDto(
    val clientTimeMs: Long = 0,
    val serverTimeMs: Long = 0,
)

/** [code] vẫn là chuỗi thô trên đường truyền, để một mã lỗi server thêm về sau thì xuống thành
 * [BattleErrorCode.UNKNOWN] chứ không làm sập bộ giải mã. */
@Serializable
data class BattleErrorDto(
    val code: String = "",
    val message: String = "",
) {
    val errorCode: BattleErrorCode
        get() = BattleErrorCode.entries.firstOrNull { it.name == code } ?: BattleErrorCode.UNKNOWN
}

/** Các mã lỗi ổn định lấy từ `app/schemas/pve/events.py`, cộng thêm một mã hứng tất ở phía client. */
enum class BattleErrorCode {
    INVALID_PAYLOAD,

    /** Frame tới nhanh hơn mức một con người gửi được; server đã bỏ những cái thừa. */
    RATE_LIMITED,
    UNKNOWN_EVENT,
    BATTLE_ALREADY_ACTIVE,
    LESSON_NOT_FOUND,
    NO_QUESTIONS_AVAILABLE,
    MONSTER_UNAVAILABLE,
    NOT_IN_BATTLE,
    QUESTION_CLOSED,
    INVALID_OPTION,
    SKILL_NOT_EQUIPPED,
    NOT_ENOUGH_MANA,
    SKILL_ON_COOLDOWN,
    SKILL_NO_TARGET,

    /** Phía client: socket chưa bao giờ lên, nên `battle.start` chưa từng được trả lời. Không bao
     * giờ xuất hiện trên đường truyền -- server không thể báo về một kết nối nó không có. */
    CONNECTION_LOST,
    UNKNOWN,
}

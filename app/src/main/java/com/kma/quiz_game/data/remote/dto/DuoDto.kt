package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Các kiểu dữ liệu trên đường truyền của PvP 1v1 -- cả các endpoint REST dưới `/duo` lẫn payload
 * WebSocket.
 *
 * Tên trường để camelCase thuần: [com.kma.quiz_game.data.remote.NetworkModule.json] ánh xạ chúng
 * sang snake_case của backend, nên ở đây không cần `@SerialName` ở đâu cả.
 *
 * Câu hỏi mà `question.push` mang theo là một `ChallengePublicRead`, tức đúng là [ChallengeDto]
 * đang có -- dùng lại chứ không khai báo lần nữa.
 *
 * Trên đường truyền này không có vòng (round). Mỗi người chơi được đẩy câu hỏi riêng của mình,
 * trả lời theo đồng hồ của riêng mình, và được báo riêng rằng phía bên kia vừa giáng lên họ điều
 * gì. Mọi mốc thời gian đều là dấu milli giây tuyệt đối trên đồng hồ của chính server, nên client
 * có thể nội suy ở 60 fps từ một luồng về mười lần mỗi giây.
 *
 * Bất cứ thứ gì server có thể thêm giá trị vào về sau -- một bậc rank, một kiểu đánh, một hiệu
 * ứng skill, một độ hiếm vật phẩm -- đều để [String] thô ở đây chứ không phải enum. kotlinx throw
 * khi gặp một hằng enum lạ, mà một dòng cân bằng mới trên server thì không bao giờ được phép làm
 * một match đang diễn ra trở nên không giải mã được. Enum chỉ dùng ở chỗ nào mà chính giao thức
 * đã đóng kín tập giá trị.
 */

// --- Các kiểu giá trị dùng chung ------------------------------------------

enum class DuoMatchMode { RANDOM, FRIEND }

enum class DuoMatchStatus { WAITING, IN_PROGRESS, FINISHED, ABANDONED, CANCELLED }

/**
 * Match đã kết thúc như thế nào.
 *
 * `KNOCKOUT` là một cú đánh đưa ai đó về 0 HP, `DECK_CLEARED` là một người chơi trả lời đúng mọi
 * câu trong bộ của mình, và `TIME_UP` là đồng hồ match hết giờ mà không có cái nào trong hai cái
 * trên. `COMPLETED` thuộc về engine lock-step và chỉ còn xuất hiện ở các dòng cũ trong lịch sử.
 */
enum class DuoMatchEndReason {
    COMPLETED,
    OPPONENT_LEFT,
    OPPONENT_TIMEOUT,
    CANCELLED,
    KNOCKOUT,
    DECK_CLEARED,
    TIME_UP,
}

enum class MatchOutcome { WIN, LOSE, DRAW }

enum class DuoDifficulty { EASY, MEDIUM, HARD }

/**
 * Bộ mặt công khai của một người chơi, gửi y như nhau ở mọi nơi có ai đó được vẽ ra: phòng chờ,
 * một match đang diễn ra, một dòng lịch sử, một bản xem trước của phòng.
 *
 * [tier] được suy ra trên server từ [rating], nên hai thứ không bao giờ có thể bất đồng; một
 * người chơi chưa có game profile thì vẫn có card, ở level 1 và không có class.
 */
@Serializable
data class DuoPlayerDto(
    val id: String,
    val username: String? = null,
    val avatarUrl: String? = null,
    val rating: Int,
    /** BRONZE / SILVER / GOLD / PLATINUM / DIAMOND / MASTER. */
    val tier: String = "",
    val level: Int = 1,
    /** Code của class, không phải tên của nó -- tên thì lấy từ `GET /game/classes`. */
    val classCode: String? = null,
    val dayStreak: Int = 0,
)

/**
 * Thiết lập của match. Các giới hạn phản chiếu `DuoSettingsRequest` phía backend; client cũng áp
 * chúng để một cái slider không bao giờ tạo ra được `INVALID_PAYLOAD`.
 *
 * Ghép cặp ngẫu nhiên chỉ nối những người chơi có thiết lập *giống hệt nhau*, nên đổi bất cứ thứ
 * gì ở đây là thu hẹp lại tập người bạn có thể được ghép với.
 */
@Serializable
data class DuoSettingsDto(
    val questionCount: Int = DEFAULT_QUESTION_COUNT,
    val timePerQuestion: Int = DEFAULT_TIME_PER_QUESTION,
    val topicIds: List<String>? = null,
    val difficulty: DuoDifficulty? = null,
) {
    companion object {
        const val MIN_QUESTION_COUNT = 3
        const val MAX_QUESTION_COUNT = 20
        const val DEFAULT_QUESTION_COUNT = 10
        const val MIN_TIME_PER_QUESTION = 5
        const val MAX_TIME_PER_QUESTION = 60
        const val DEFAULT_TIME_PER_QUESTION = 15
    }

    fun coerced(): DuoSettingsDto = copy(
        questionCount = questionCount.coerceIn(MIN_QUESTION_COUNT, MAX_QUESTION_COUNT),
        timePerQuestion = timePerQuestion.coerceIn(MIN_TIME_PER_QUESTION, MAX_TIME_PER_QUESTION),
    )
}

// --- REST: /duo/* ---------------------------------------------------------

/** Một dòng lịch sử match, đã được kể từ phía người chơi gửi request. */
@Serializable
data class DuoMatchSummaryDto(
    val matchId: String,
    val mode: DuoMatchMode,
    val status: DuoMatchStatus,
    val endReason: DuoMatchEndReason? = null,
    val outcome: MatchOutcome? = null,
    val opponent: DuoPlayerDto? = null,
    val myScore: Int,
    val opponentScore: Int,
    val myCorrect: Int,
    val opponentCorrect: Int,
    val questionCount: Int,
    val durationSeconds: Int? = null,
    val finishedAt: String? = null,
    val createdAt: String,
)

/**
 * Một lần niệm skill, theo cách lịch sử thuật lại. [mine] tách các lần niệm của tôi khỏi của đối thủ.
 *
 * [roundIndex] giữ cái tên từ thời engine lock-step và vẫn mang đúng nghĩa cũ -- chuyện này xảy ra
 * ở đoạn nào của match -- mà khi không còn vòng nào để đếm thì nó là số câu trả lời của người niệm.
 */
@Serializable
data class DuoSkillUseDto(
    val roundIndex: Int,
    val skillCode: String,
    val manaSpent: Int,
    val mine: Boolean,
)

@Serializable
data class DuoMatchDetailDto(
    val matchId: String,
    val mode: DuoMatchMode,
    val status: DuoMatchStatus,
    val endReason: DuoMatchEndReason? = null,
    val outcome: MatchOutcome? = null,
    val opponent: DuoPlayerDto? = null,
    val myScore: Int,
    val opponentScore: Int,
    val myCorrect: Int,
    val opponentCorrect: Int,
    val questionCount: Int,
    val durationSeconds: Int? = null,
    val finishedAt: String? = null,
    val createdAt: String,
    val myHpLeft: Int = 0,
    val opponentHpLeft: Int = 0,
    val skillUses: List<DuoSkillUseDto> = emptyList(),
)

/** Toàn số không với `rating = 1000` cho một người chơi chưa từng hoàn thành một match nào. */
@Serializable
data class DuoStatsDto(
    val rating: Int,
    val matchesPlayed: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val winRate: Double,
    val currentStreak: Int,
    val bestStreak: Int,
)

@Serializable
data class DuoLeaderboardEntryDto(
    val rank: Int,
    val userId: String,
    val username: String? = null,
    val avatarUrl: String? = null,
    val rating: Int,
    val matchesPlayed: Int,
    val wins: Int,
    val tier: String = "",
)

/**
 * [scope] nói bảng nào vừa về: bảng mùa giải thì reset, bảng mọi thời đại thì không bao giờ, và
 * một người chơi vừa bị soft-reset rating cần được nói cho biết họ đang nhìn cái nào trong hai cái.
 */
@Serializable
data class DuoLeaderboardDto(
    val entries: List<DuoLeaderboardEntryDto> = emptyList(),
    val myRank: Int? = null,
    val scope: String = LeaderboardScope.ALL_TIME,
    val seasonCode: String? = null,
)

/** Hai giá trị mà `GET /duo/leaderboard?season=` nhận. */
object LeaderboardScope {
    const val CURRENT = "current"
    const val ALL_TIME = "all_time"
}

/** Đọc sổ phòng *trong bộ nhớ*, nên nó chỉ trả lời khi phòng còn sống và đang WAITING. */
@Serializable
data class DuoRoomPreviewDto(
    val roomCode: String,
    val host: DuoPlayerDto,
    val settings: DuoSettingsDto,
    val playerCount: Int,
)

// --- Các payload WebSocket ------------------------------------------------

@Serializable
data class ConnectedDto(
    val user: DuoPlayerDto,
    val activeMatchId: String? = null,
    val serverTimeMs: Long = 0,
)

@Serializable
data class QueueWaitingDto(
    val position: Int,
    val waitedSeconds: Int,
)

@Serializable
data class RoomCreatedDto(
    val matchId: String,
    val roomCode: String,
    val settings: DuoSettingsDto,
)

@Serializable
data class MatchFoundDto(
    val matchId: String,
    val roomCode: String? = null,
    val mode: DuoMatchMode,
    val opponent: DuoPlayerDto,
    val settings: DuoSettingsDto,
    val hostId: String,
    /** True với hàng đợi ngẫu nhiên (vòng lặp match đã chạy rồi); false trong phòng bạn bè, nơi
     * chủ phòng phải gửi `match.start`. */
    val autoStart: Boolean,
)

/**
 * Dựng riêng cho từng người chơi: máu và mana khác nhau giữa hai bên.
 *
 * [deadlineAt] là lúc match được phân định bằng máu nếu tới đó không ai gục hay giải xong bộ câu
 * hỏi của mình, còn [speedReferenceSeconds] là mốc để chấm một câu trả lời đúng -- không phải một
 * hạn chót. Không còn gì cắt ngang một người chơi giữa câu hỏi nữa.
 */
@Serializable
data class MatchStartedDto(
    val matchId: String,
    val deckSize: Int = 0,
    val speedReferenceSeconds: Int = 0,
    val tickHz: Int = 0,
    val snapshotHz: Int = 0,
    val serverTimeMs: Long = 0,
    val deadlineAt: Long = 0,
    val yourHp: Int = 0,
    val yourMaxHp: Int = 0,
    val yourMana: Int = 0,
    val opponentHp: Int = 0,
    val opponentMaxHp: Int = 0,
)

/**
 * Một câu hỏi, mở ra cùng với cái token dùng để trả lời nó.
 *
 * Dùng token chứ không phải chỉ số vì một câu trả lời sai sẽ đẩy chính câu hỏi đó về lại bộ: nó có
 * thể đến lượt hai lần một cách hợp lý, và lúc đó một chỉ số không còn nói được câu trả lời thuộc
 * về lần hiện nào. [retry] đánh dấu lần hiện thứ hai đó, để lần lặp lại đọc ra như một luật chơi
 * đúng bản chất nó chứ không như một lỗi.
 */
@Serializable
data class QuestionPushDto(
    val token: String,
    val question: ChallengeDto,
    val pushedAt: Long = 0,
    /** Người chơi này còn phải trả lời đúng bao nhiêu câu nữa, tính cả câu này. */
    val deckRemaining: Int = 0,
    val retry: Boolean = false,
)

/** Một hiệu ứng đang đứng trên một người chơi, ở dạng mà HUD cần để vẽ nó. */
@Serializable
data class DuoActiveEffectDto(
    val code: String = "",
    /** Tên hiệu ứng lấy từ danh mục của server; chỉ để hiện, không bao giờ để rẽ nhánh. */
    val effect: String = "",
    val magnitude: Int = 0,
    val expiresAt: Long = 0,
)

/**
 * Cú tấn công của một người chơi, đã được server phân định trọn vẹn.
 *
 * [strike] là QUICK / NORMAL / HEAVY và [damage] thì đã được nhân lên theo combo, chí mạng, nguyên
 * tố của chủ đề cùng mọi mức giảm sát thương đang có -- client chỉ việc vẽ con số ra.
 */
@Serializable
data class DuoBlowDto(
    val damage: Int = 0,
    val strike: String = "",
    val comboCount: Int = 0,
    val comboMultiplier: Float = 1f,
    val isCritical: Boolean = false,
    val stunsOpponent: Boolean = false,
    val elementMultiplier: Float = 1f,
)

/**
 * Một câu trả lời đã làm được gì, chỉ gửi cho người đã trả lời nó.
 *
 * Hãy để ý thứ vắng mặt: máu của chính người chơi. Một câu trả lời không thể làm mất máu -- trả
 * lời sai thì mất combo và mất một nhịp tempo, còn thứ duy nhất lấy máu của bạn là một cú đánh đối
 * thủ giáng được, mà cái đó tới dưới dạng [OpponentAnsweredDto].
 */
@Serializable
data class AnswerResultDto(
    val token: String,
    val correct: Boolean,
    val optionId: String = "",
    /** Đo trên server kể từ lúc nó đẩy câu hỏi cho người chơi này. */
    val elapsedMs: Int = 0,
    val correctOptionIds: List<String> = emptyList(),
    val explanation: String? = null,
    val points: Int = 0,
    /** Null với một câu trả lời sai: trả lời sai thì chẳng giáng được gì cả. */
    val blow: DuoBlowDto? = null,
    val yourScore: Int = 0,
    val yourMana: Int = 0,
    val yourCombo: Int = 0,
    val yourDeckRemaining: Int = 0,
    val opponentHp: Int = 0,
    val lockoutEndsAt: Long = 0,
)

/**
 * Phía bên kia đã trả lời, và cái giá của nó thì đã được áp vào rồi.
 *
 * Đây là cách một cú đánh được thấy ngay lúc nó giáng xuống chứ không phải ở cuối một vòng; không
 * có gì ở đây là dự đoán. [yourStunnedUntil] được đặt khi combo của câu trả lời đó làm choáng
 * người chơi này.
 */
@Serializable
data class OpponentAnsweredDto(
    val correct: Boolean = false,
    val damage: Int = 0,
    val isCritical: Boolean = false,
    val yourHp: Int = 0,
    val opponentScore: Int = 0,
    val opponentCombo: Int = 0,
    val opponentDeckRemaining: Int = 0,
    val yourStunnedUntil: Long = 0,
)

/**
 * Toàn bộ match, mười lần mỗi giây.
 *
 * [t] là đồng hồ của chính server ở thời điểm snapshot được tạo, và mọi mốc thời gian khác ở đây
 * đều nằm trên cùng thang đó. Chính việc ghép chúng lại là thứ cho phép client suy ra độ lệch của
 * mình chỉ từ một frame và dựng hoạt ảnh ở 60 fps từ một luồng 10 Hz, mà không cần tự đồng bộ đồng hồ.
 */
@Serializable
data class DuoStateTickDto(
    val t: Long = 0,
    val yourHp: Int = 0,
    val yourMaxHp: Int = 0,
    val yourMana: Int = 0,
    val yourCombo: Int = 0,
    val yourScore: Int = 0,
    val yourDeckRemaining: Int = 0,
    val opponentHp: Int = 0,
    val opponentMaxHp: Int = 0,
    val opponentCombo: Int = 0,
    val opponentScore: Int = 0,
    val opponentDeckRemaining: Int = 0,
    val deadlineAt: Long = 0,
    /** Bằng không khi không có câu hỏi nào trên màn hình và cũng không có câu nào đang chờ. */
    val lockoutEndsAt: Long = 0,
    val stunnedUntil: Long = 0,
    val effects: List<DuoActiveEffectDto> = emptyList(),
)

/**
 * Mọi thứ cần có để dựng lại màn hình match sau khi kết nối lại.
 *
 * [token] và [question] về cùng nhau: câu hỏi đang trên màn hình được giao lại kèm cái token dùng
 * để trả lời nó, nên một client rớt giữa câu hỏi thì tiếp tục từ đúng chỗ nó bỏ dở. Cả hai đều
 * null khi người chơi đang ở giữa hai câu hỏi.
 */
@Serializable
data class MatchResumeDto(
    val matchId: String,
    val opponent: DuoPlayerDto,
    val settings: DuoSettingsDto,
    val deckSize: Int = 0,
    val serverTimeMs: Long = 0,
    val deadlineAt: Long = 0,
    val token: String? = null,
    val question: ChallengeDto? = null,
    val pushedAt: Long = 0,
    val yourDeckRemaining: Int = 0,
    val opponentDeckRemaining: Int = 0,
    val yourScore: Int = 0,
    val opponentScore: Int = 0,
    val yourHp: Int = 0,
    val yourMaxHp: Int = 0,
    val opponentHp: Int = 0,
    val opponentMaxHp: Int = 0,
    val yourMana: Int = 0,
    val yourCombo: Int = 0,
    val opponentCombo: Int = 0,
    val lockoutEndsAt: Long = 0,
    val stunnedUntil: Long = 0,
    val effects: List<DuoActiveEffectDto> = emptyList(),
)

@Serializable
data class OpponentDisconnectedDto(val graceSeconds: Int)

@Serializable
data class RatingChangeDto(
    val before: Int,
    val after: Int,
    val delta: Int,
)

@Serializable
data class DuoExpChangeDto(
    val before: Int,
    val after: Int,
    val delta: Int,
    val levelBefore: Int,
    val levelAfter: Int,
    val leveledUp: Boolean,
)

@Serializable
data class DuoGoldChangeDto(
    val before: Int,
    val after: Int,
    val delta: Int,
)

@Serializable
data class DuoLootDto(
    val code: String,
    val name: String,
    /** COMMON / RARE / EPIC / LEGENDARY, giữ ở dạng chuỗi để một độ hiếm mới không làm hỏng việc giải mã. */
    val rarity: String = "",
)

/** Bảng xếp hạng mùa giải nhích riêng so với rating mọi thời đại, và có thể thăng bậc một người chơi. */
@Serializable
data class DuoSeasonChangeDto(
    val seasonCode: String,
    val ratingBefore: Int,
    val ratingAfter: Int,
    val tierBefore: String = "",
    val tierAfter: String = "",
    val promoted: Boolean = false,
)

@Serializable
data class DuoStreakDto(
    val dayStreak: Int,
    val bestDayStreak: Int,
    val extended: Boolean,
)

@Serializable
data class MatchFinishedDto(
    val matchId: String,
    val result: MatchOutcome,
    val endReason: DuoMatchEndReason,
    val yourScore: Int,
    val opponentScore: Int,
    val yourCorrect: Int,
    val opponentCorrect: Int,
    val deckSize: Int = 0,
    val yourDeckCleared: Boolean = false,
    val opponentDeckCleared: Boolean = false,
    val durationSeconds: Int,
    val rating: RatingChangeDto,
    val exp: DuoExpChangeDto? = null,
    val gold: DuoGoldChangeDto? = null,
    val yourHpLeft: Int = 0,
    val opponentHpLeft: Int = 0,
    val loot: DuoLootDto? = null,
    val season: DuoSeasonChangeDto? = null,
    val streak: DuoStreakDto? = null,
    val energyLeft: Int? = null,
    /** Những nhiệm vụ hằng ngày mà match này làm xong cho người chơi được gửi tới. */
    val questsCompleted: List<QuestCompletedDto> = emptyList(),
)

/**
 * Gửi cho *cả hai* người chơi, để mỗi bên thấy bên kia niệm gì. [private] chỉ được điền cho người
 * niệm -- vẽ nó cho phía sai thì sẽ đem phần hé lộ của đối thủ ra dâng cho người kia.
 */
@Serializable
data class DuoSkillUsedDto(
    val userId: String,
    val skillCode: String,
    val skillName: String,
    /** Tên hiệu ứng lấy từ danh mục của server; chỉ để hiện, không bao giờ để rẽ nhánh tính đúng sai. */
    val effect: String = "",
    val magnitude: Int = 0,
    val manaSpent: Int = 0,
    val yourHp: Int = 0,
    val opponentHp: Int = 0,
    val yourMana: Int = 0,
    /** Khi nào người niệm được bắn lại cái này. Bằng không với phía bên kia, vì họ chẳng có việc
     * gì phải biết -- và là mốc mà thanh skill làm xám ô đó cho tới lúc đấy. */
    val readyAgainAt: Long = 0,
    /** Thời gian khoá của chính người chơi này, bị một TIME_PENALTY giáng lên họ đẩy ra xa thêm. */
    val lockoutEndsAt: Long = 0,
    val private: DuoSkillPrivateDto? = null,
)

@Serializable
data class DuoSkillPrivateDto(
    val removedOptionIds: List<String> = emptyList(),
)

/** Dội lại cạnh đồng hồ của chính server, để client suy ra được độ lệch của mình. */
@Serializable
data class DuoPongDto(
    val clientTimeMs: Long = 0,
    val serverTimeMs: Long = 0,
)

/** Phát cho cả hai người chơi, kể cả người đã gửi nó. */
@Serializable
data class ChatMessageDto(
    val userId: String,
    val message: String,
    val sentAt: String,
)

/** [code] vẫn là chuỗi thô trên đường truyền, để một mã lỗi server thêm về sau thì xuống thành
 * [DuoErrorCode.UNKNOWN] chứ không làm sập bộ giải mã. */
@Serializable
data class ErrorDto(
    val code: String = "",
    val message: String = "",
) {
    val errorCode: DuoErrorCode
        get() = DuoErrorCode.entries.firstOrNull { it.name == code } ?: DuoErrorCode.UNKNOWN
}

/** Các mã lỗi ổn định lấy từ `app/schemas/duo/events.py`, cộng thêm một mã hứng tất ở phía client. */
enum class DuoErrorCode {
    INVALID_PAYLOAD,

    /** Frame tới nhanh hơn mức một con người gửi được; server đã bỏ những cái thừa. */
    RATE_LIMITED,
    UNKNOWN_EVENT,
    ALREADY_IN_MATCH,
    ALREADY_IN_QUEUE,
    NOT_IN_QUEUE,
    ROOM_NOT_FOUND,
    ROOM_FULL,
    NOT_HOST,
    NOT_ENOUGH_PLAYERS,
    MATCH_ALREADY_STARTED,
    NOT_IN_MATCH,

    /**
     * Đã trả lời một câu hỏi không còn là câu đang trên màn hình -- một frame tới muộn, một cú bấm
     * bị phát lại, hoặc một cú bấm trong lúc tạm nghỉ sau câu trả lời trước. Thay cho cặp
     * ROUND_CLOSED / ALREADY_ANSWERED của engine lock-step, mà cả hai đều vô nghĩa khi không có vòng.
     */
    QUESTION_CLOSED,
    INVALID_OPTION,
    NO_QUESTIONS_AVAILABLE,
    STUNNED,
    SKILL_NOT_EQUIPPED,
    SKILL_ON_COOLDOWN,
    NOT_ENOUGH_MANA,
    NOT_ENOUGH_ENERGY,
    UNKNOWN,
    ;

    /**
     * True với những mã thuộc về chuyện chơi bình thường chứ không phải chuyện đáng mở một hộp
     * thoại: một skill đang hồi, một thanh mana rỗng, một cú choáng. Màn hình match nháy chúng
     * ngay trên skill vừa được bấm thay vì cắt ngang trận đấu.
     */
    val isInMatchNudge: Boolean
        get() = this == STUNNED || this == SKILL_ON_COOLDOWN ||
            this == NOT_ENOUGH_MANA || this == SKILL_NOT_EQUIPPED || this == QUESTION_CLOSED
}

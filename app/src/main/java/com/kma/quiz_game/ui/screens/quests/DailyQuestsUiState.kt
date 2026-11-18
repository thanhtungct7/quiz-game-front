package com.kma.quiz_game.ui.screens.quests

import com.kma.quiz_game.data.remote.dto.ActivityChestDto
import com.kma.quiz_game.data.remote.dto.DailyQuestsDto
import com.kma.quiz_game.data.remote.dto.QuestRewardDto
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime

/** Một cái hòm trên thanh hoạt động trông thế nào ngay lúc này. */
enum class ChestState { LOCKED, READY, OPENED }

fun ActivityChestDto.state(): ChestState = when {
    claimed -> ChestState.OPENED
    reached -> ChestState.READY
    else -> ChestState.LOCKED
}

/**
 * Cái popup mà một lần nhận thưởng mở ra: đã nhận được gì và nó trả những gì. [chestTier] được đặt
 * với một cái hòm, thứ sẽ vẽ ra cảnh mở hòm; còn một nhiệm vụ thì vẽ tiêu đề của nó.
 */
data class QuestCelebration(
    val title: String,
    val reward: QuestRewardDto,
    val chestTier: String? = null,
)

data class DailyQuestsUiState(
    val isLoading: Boolean = true,
    val day: DailyQuestsDto? = null,
    /** Id nhiệm vụ hoặc [chestKey] đang được nhận thưởng, để cái nút của nó hiện ra điều đó và một
     * cú bấm thứ hai thì chẳng làm gì. */
    val claiming: String? = null,
    val celebration: QuestCelebration? = null,
    val errorMessage: String? = null,
)

fun chestKey(milestone: Int): String = "chest-$milestone"

/** Các code độ khó của server, nói theo cách card nhiệm vụ nói chúng. Code lạ thì đọc ra là dễ. */
fun difficultyLabel(difficulty: String): String = when (difficulty.uppercase()) {
    "HARD" -> "Khó"
    "MEDIUM" -> "Vừa"
    else -> "Dễ"
}

/** Sprite của cái hòm dưới `assets/`. Bậc lạ thì vẽ thành hòm đồng, cái hòm đơn sơ nhất. */
fun chestArt(tier: String): String = when (tier.uppercase()) {
    "GOLD" -> "chests/gold.png"
    "SILVER" -> "chests/silver.png"
    else -> "chests/bronze.png"
}

/**
 * Thời gian còn lại tới khi bộ nhiệm vụ hết hạn, dạng `h:mm:ss`. Bằng không khi đã hết -- lúc đó
 * màn hình tải lại và server giao sang bộ của ngày mới.
 */
fun countdown(resetsAt: String, now: Instant): String {
    val end = runCatching { OffsetDateTime.parse(resetsAt).toInstant() }.getOrNull() ?: return ""
    val left = Duration.between(now, end).coerceAtLeast(Duration.ZERO)
    val seconds = left.seconds
    return "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
}

fun hasExpired(resetsAt: String, now: Instant): Boolean {
    val end = runCatching { OffsetDateTime.parse(resetsAt).toInstant() }.getOrNull() ?: return false
    return !now.isBefore(end)
}

/** Thông điệp cho những thất bại khi nhận thưởng mà một người học thực sự có thể gây ra, thay cho
 * phần tiếng Anh của server. */
val CLAIM_ERRORS: Map<Int, String> = mapOf(
    400 to "Chưa đủ điều kiện nhận thưởng này.",
    404 to "Không tìm thấy phần thưởng này.",
    409 to "Phần thưởng này đã được nhận, hoặc đã sang ngày mới.",
)

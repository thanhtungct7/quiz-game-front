package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Các kiểu dữ liệu trên đường truyền của các endpoint `quests`: bốn nhiệm vụ hằng ngày của hôm nay
 * và ba hòm hoạt động mà điểm của chúng mở ra.
 *
 * `questType`, `difficulty` và `tier` vẫn để chuỗi thô vì cùng cái lý do của các giá trị danh mục
 * ở [GameProfileDto]: server thêm một loại nhiệm vụ bằng một dòng trong danh mục của nó, và một
 * dòng mới không được làm hỏng việc giải mã trong một app còn chưa nghe nói về nó.
 */

@Serializable
data class DailyQuestDto(
    val id: String,
    val code: String,
    val questType: String,
    val difficulty: String,
    /** Sẵn sàng để hiện, đã gồm cả chỉ tiêu: "Trả lời đúng 15 câu". */
    val title: String,
    val progress: Int,
    val target: Int,
    val activityPoints: Int,
    val rewardGold: Int,
    val rewardExp: Int,
    val completed: Boolean,
    val claimed: Boolean,
) {
    val fraction: Float get() = if (target <= 0) 0f else (progress.toFloat() / target).coerceIn(0f, 1f)

    val claimable: Boolean get() = completed && !claimed
}

@Serializable
data class ActivityChestDto(
    val tier: String,
    val name: String,
    val milestone: Int,
    val rewardGold: Int,
    val rewardExp: Int,
    /** Hòm vàng còn quay thêm một vật phẩm từ bảng rơi đồ. */
    val rollsItem: Boolean = false,
    val reached: Boolean,
    val claimed: Boolean,
) {
    val claimable: Boolean get() = reached && !claimed
}

@Serializable
data class DailyQuestsDto(
    /** Ngày theo lịch của người học (giờ Việt Nam) mà bộ nhiệm vụ này thuộc về, `YYYY-MM-DD`. */
    val questDate: String,
    /** Khi nào bộ nhiệm vụ hết hạn, ISO-8601 UTC: nửa đêm giờ địa phương kế tiếp. */
    val resetsAt: String,
    val activityPoints: Int,
    val maxActivityPoints: Int,
    val quests: List<DailyQuestDto> = emptyList(),
    val chests: List<ActivityChestDto> = emptyList(),
    /** Nhiệm vụ đã xong và hòm đã tới mốc mà chưa nhận -- cái chấm đỏ ở đường vào. */
    val claimableCount: Int = 0,
) {
    val questsDone: Int get() = quests.count { it.completed }

    val fraction: Float
        get() = if (maxActivityPoints <= 0) 0f else (activityPoints.toFloat() / maxActivityPoints).coerceIn(0f, 1f)
}

@Serializable
data class QuestExpChangeDto(
    val before: Int,
    val after: Int,
    val delta: Int,
    val levelBefore: Int,
    val levelAfter: Int,
    val leveledUp: Boolean,
)

@Serializable
data class QuestGoldChangeDto(
    val before: Int,
    val after: Int,
    val delta: Int,
)

@Serializable
data class QuestLootDto(
    val code: String,
    val name: String,
    val rarity: String,
)

@Serializable
data class QuestRewardDto(
    val exp: QuestExpChangeDto,
    val gold: QuestGoldChangeDto,
    val loot: QuestLootDto? = null,
)

/** Một lần nhận thưởng đã trả những gì, và ngày hôm đó ra sao sau khi nhận -- nên không còn gì phải tải lại. */
@Serializable
data class QuestClaimDto(
    val reward: QuestRewardDto,
    val quests: DailyQuestsDto,
)

/** Một nhiệm vụ mà battle hoặc match vừa chơi đã làm xong, với cái tên mà màn hình kết quả gọi nó. */
@Serializable
data class QuestCompletedDto(
    val id: String,
    val title: String,
    val activityPoints: Int,
)

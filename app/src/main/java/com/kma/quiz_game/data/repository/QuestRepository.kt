package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.remote.api.QuestApi
import com.kma.quiz_game.data.remote.dto.DailyQuestsDto
import com.kma.quiz_game.data.remote.dto.QuestClaimDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Nhiệm vụ hằng ngày của hôm nay, cache trong một flow cho hai chỗ có vẽ chúng: banner trên lộ
 * trình học và chính màn hình nhiệm vụ.
 *
 * Không có gì được đếm ở đây. Server dịch tiến độ nhiệm vụ ở cuối mỗi battle, match, lesson và
 * cuộc hội thoại với AI, nên ngày đang cache được làm mới chứ không vá -- sau một lần nhận thưởng
 * thì lấy từ chính phản hồi của lần nhận đó, còn lại thì mỗi khi một màn hình có hiện nó trở lại
 * tầm nhìn.
 *
 * Một lần nhận thưởng trả vàng và kinh nghiệm, nên hai vị thế đang cache có hiện những thứ đó --
 * game profile (vàng, mốc trần level) và card tổng hợp (level, bậc CEFR trên header lộ trình) --
 * đều được làm mới sau đó, theo kiểu cố gắng hết sức.
 */
class QuestRepository(
    private val questApi: QuestApi,
    private val gameRepository: GameRepository,
    private val profileRepository: ProfileRepository,
) {

    private val _today = MutableStateFlow<DailyQuestsDto?>(null)
    val today: StateFlow<DailyQuestsDto?> = _today.asStateFlow()

    suspend fun refresh(): Result<DailyQuestsDto> =
        runCatching { questApi.getDaily() }.onSuccess { _today.value = it }

    suspend fun claimQuest(questId: String): Result<QuestClaimDto> =
        runCatching { questApi.claimQuest(questId) }.onSuccess { onClaimed(it) }

    suspend fun claimChest(milestone: Int): Result<QuestClaimDto> =
        runCatching { questApi.claimChest(milestone) }.onSuccess { onClaimed(it) }

    private suspend fun onClaimed(claim: QuestClaimDto) {
        _today.value = claim.quests
        gameRepository.refreshProfile()
        profileRepository.refreshSelfProfile()
    }

    /** Đăng xuất: tài khoản kế tiếp không được thấy nhiệm vụ của tài khoản này. */
    fun clear() {
        _today.value = null
    }
}

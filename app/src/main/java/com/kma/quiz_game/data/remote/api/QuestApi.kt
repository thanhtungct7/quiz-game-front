package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.DailyQuestsDto
import com.kma.quiz_game.data.remote.dto.QuestClaimDto
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Nhiệm vụ hằng ngày. Server rút bốn nhiệm vụ của một người chơi ở lần nhìn đầu tiên trong ngày
 * và tự đếm tiến độ ở cuối mỗi battle, match, lesson và cuộc hội thoại với AI -- app chỉ đọc và
 * nhận thưởng. Mọi endpoint đều cần bearer token.
 */
interface QuestApi {
    @GET("quests/daily")
    suspend fun getDaily(): DailyQuestsDto

    /** 400 khi nhiệm vụ chưa xong, 409 khi đã nhận thưởng hoặc khi nó thuộc về một ngày trước đó. */
    @POST("quests/daily/{questId}/claim")
    suspend fun claimQuest(@Path("questId") questId: String): QuestClaimDto

    /** [milestone] là 30, 60 hoặc 100. 400 khi điểm hôm nay chưa tới mốc, 409 khi đã mở. */
    @POST("quests/daily/chests/{milestone}/claim")
    suspend fun claimChest(@Path("milestone") milestone: Int): QuestClaimDto
}

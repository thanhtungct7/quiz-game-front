package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.ConversationDetailDto
import com.kma.quiz_game.data.remote.dto.ConversationHintDto
import com.kma.quiz_game.data.remote.dto.ConversationMessageRequest
import com.kma.quiz_game.data.remote.dto.ConversationStartRequest
import com.kma.quiz_game.data.remote.dto.ConversationSummaryDto
import com.kma.quiz_game.data.remote.dto.ConversationTranslationDto
import com.kma.quiz_game.data.remote.dto.ConversationTurnDto
import com.kma.quiz_game.data.remote.dto.ScenarioDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Luyện hội thoại với AI. Mọi endpoint đều cần bearer token.
 *
 * Những status mà một màn hình phải phân biệt: 503 khi AI không khả dụng (server không có key,
 * hoặc nhà cung cấp lỗi), 429 cho cả hạn mức hội thoại hằng ngày lẫn việc giới hạn tần suất thông
 * thường, 409 khi một cuộc hội thoại đã đóng hoặc câu cuối của nó vẫn đang chờ trả lời.
 */
interface ConversationApi {
    @GET("conversations/scenarios")
    suspend fun listScenarios(): List<ScenarioDto>

    /** Mở một cuộc hội thoại. Câu mở đầu của AI về trong `messages`; không gọi AI lần nào. */
    @POST("conversations")
    suspend fun start(@Body body: ConversationStartRequest): ConversationDetailDto

    /** Mới nhất trước. [before] là `started_at` của dòng cuối, để lấy trang kế tiếp. */
    @GET("conversations")
    suspend fun list(
        @Query("limit") limit: Int,
        @Query("before") before: String? = null,
    ): List<ConversationSummaryDto>

    @GET("conversations/{sessionId}")
    suspend fun get(@Path("sessionId") sessionId: String): ConversationDetailDto

    /** Một câu và lời đáp của AI. Khi 503 thì câu đó vẫn được lưu: gọi [retry] cho nó. */
    @POST("conversations/{sessionId}/messages")
    suspend fun send(
        @Path("sessionId") sessionId: String,
        @Body body: ConversationMessageRequest,
    ): ConversationTurnDto

    @POST("conversations/{sessionId}/retry")
    suspend fun retry(@Path("sessionId") sessionId: String): ConversationTurnDto

    @POST("conversations/{sessionId}/hint")
    suspend fun hint(@Path("sessionId") sessionId: String): ConversationHintDto

    @POST("conversations/{sessionId}/messages/{messageId}/translate")
    suspend fun translate(
        @Path("sessionId") sessionId: String,
        @Path("messageId") messageId: String,
    ): ConversationTranslationDto

    /** Kết thúc cuộc hội thoại và trả nó về kèm nhận xét. Gọi lại vẫn an toàn: không gọi AI lần hai. */
    @POST("conversations/{sessionId}/finish")
    suspend fun finish(@Path("sessionId") sessionId: String): ConversationDetailDto

    /** 204. */
    @DELETE("conversations/{sessionId}")
    suspend fun delete(@Path("sessionId") sessionId: String): Response<Unit>
}

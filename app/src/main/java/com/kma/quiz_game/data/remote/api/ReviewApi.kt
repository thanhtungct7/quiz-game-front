package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.GrammarOverviewDto
import com.kma.quiz_game.data.remote.dto.MistakePageDto
import com.kma.quiz_game.data.remote.dto.RemediationAnswerResultDto
import com.kma.quiz_game.data.remote.dto.RemediationBriefDto
import com.kma.quiz_game.data.remote.dto.RemediationDto
import com.kma.quiz_game.data.remote.dto.ReviewAnswerRequest
import com.kma.quiz_game.data.remote.dto.ReviewAnswerResultDto
import com.kma.quiz_game.data.remote.dto.ReviewSessionDto
import com.kma.quiz_game.data.remote.dto.ReviewSummaryDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Cần xác thực: cổng sửa lỗi sau trận, sổ lỗi sai và ôn tập ngắt quãng. Server chấm mọi câu. */
interface ReviewApi {
    @GET("review/summary")
    suspend fun getSummary(): ReviewSummaryDto

    @GET("review/remediations")
    suspend fun getOpenRemediations(): List<RemediationBriefDto>

    @GET("review/remediations/{lessonId}")
    suspend fun getRemediation(@Path("lessonId") lessonId: String): RemediationDto

    @POST("review/remediations/{lessonId}/answer")
    suspend fun answerRemediation(
        @Path("lessonId") lessonId: String,
        @Body body: ReviewAnswerRequest,
    ): RemediationAnswerResultDto

    @GET("review/mistakes")
    suspend fun getMistakes(
        @Query("status") status: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): MistakePageDto

    @GET("review/session")
    suspend fun getSession(@Query("limit") limit: Int = 20): ReviewSessionDto

    @GET("review/grammar")
    suspend fun getGrammar(): GrammarOverviewDto

    /** Câu trả lời của phiên luyện cũng gửi về [answerReview]. */
    @GET("review/grammar/{reviewKey}/practice")
    suspend fun getGrammarPractice(@Path("reviewKey") reviewKey: String): ReviewSessionDto

    @POST("review/session/answer")
    suspend fun answerReview(@Body body: ReviewAnswerRequest): ReviewAnswerResultDto
}

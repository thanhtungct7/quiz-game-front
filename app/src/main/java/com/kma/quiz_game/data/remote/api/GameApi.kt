package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.BenchmarkAnswerAckDto
import com.kma.quiz_game.data.remote.dto.BenchmarkAnswerRequest
import com.kma.quiz_game.data.remote.dto.BenchmarkAttemptDto
import com.kma.quiz_game.data.remote.dto.BenchmarkAttemptStartRequest
import com.kma.quiz_game.data.remote.dto.BenchmarkResultDto
import com.kma.quiz_game.data.remote.dto.ChooseClassRequest
import com.kma.quiz_game.data.remote.dto.EquipmentRequest
import com.kma.quiz_game.data.remote.dto.GameClassDto
import com.kma.quiz_game.data.remote.dto.GameProfileDto
import com.kma.quiz_game.data.remote.dto.InventoryDto
import com.kma.quiz_game.data.remote.dto.LoadoutDto
import com.kma.quiz_game.data.remote.dto.LoadoutRequest
import com.kma.quiz_game.data.remote.dto.SeasonDto
import com.kma.quiz_game.data.remote.dto.ShopDto
import com.kma.quiz_game.data.remote.dto.SkillNodeDto
import com.kma.quiz_game.data.remote.dto.SkillTreeDto
import com.kma.quiz_game.data.remote.dto.WearSkinRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Vị thế của người chơi ở ngoài một match: level, vàng, năng lượng, class, skill, trang bị, mùa giải.
 *
 * Cả hai chế độ chơi đều đọc từ đây -- một match duo và một battle trong bài học đánh nhau bằng
 * cùng chỉ số class và cùng ba skill đã trang bị -- nên đây không phải API của riêng "duo" dù nó
 * nằm cạnh một cái như vậy. Mọi endpoint đều cần bearer token.
 */
interface GameApi {
    @GET("game/profile")
    suspend fun getProfile(): GameProfileDto

    /**
     * Mở một lượt thi Benchmark Exam cho một mốc trần, trên đề mà server rút ra.
     *
     * 400 với mốc trần mà level thô chưa tới, 409 với mốc đã vượt qua hoặc khi khoá học còn quá
     * ít nội dung để rút đề.
     */
    @POST("game/benchmark-exam/attempts")
    suspend fun startBenchmarkAttempt(@Body body: BenchmarkAttemptStartRequest): BenchmarkAttemptDto

    /** Một câu trả lời. 409 khi lượt thi đã đóng hoặc câu hỏi đã được trả lời rồi. */
    @POST("game/benchmark-exam/attempts/{attemptId}/answers")
    suspend fun answerBenchmarkQuestion(
        @Path("attemptId") attemptId: String,
        @Body body: BenchmarkAnswerRequest,
    ): BenchmarkAnswerAckDto

    /** Nộp bài và lấy điểm. Thử lại vẫn an toàn: một lượt thi đã chấm thì không bao giờ chấm lại. */
    @POST("game/benchmark-exam/attempts/{attemptId}/submit")
    suspend fun submitBenchmarkAttempt(@Path("attemptId") attemptId: String): BenchmarkResultDto

    @GET("game/classes")
    suspend fun listClasses(): List<GameClassDto>

    /** Class đầu tiên miễn phí; đổi về sau tốn vàng và xoá sạch thanh skill đang trang bị. */
    @POST("game/class")
    suspend fun chooseClass(@Body body: ChooseClassRequest): GameProfileDto

    @GET("game/skills")
    suspend fun getSkillTree(): SkillTreeDto

    @POST("game/skills/{skillId}/unlock")
    suspend fun unlockSkill(@Path("skillId") skillId: String): SkillNodeDto

    @GET("game/loadout")
    suspend fun getLoadout(): LoadoutDto

    /** Nhiều nhất ba id; danh sách rỗng là xoá sạch thanh skill. */
    @PUT("game/loadout")
    suspend fun setLoadout(@Body body: LoadoutRequest): LoadoutDto

    @GET("game/items")
    suspend fun getInventory(): InventoryDto

    /** Cả ba ô một lượt -- id null thì ô đó trống. */
    @PUT("game/equipment")
    suspend fun setEquipment(@Body body: EquipmentRequest): InventoryDto

    /** Đem một skin đang sở hữu ra khoe. Code null thì bỏ skin hiện tại xuống. */
    @PUT("game/skin")
    suspend fun wearSkin(@Body body: WearSkinRequest): InventoryDto

    @GET("game/shop")
    suspend fun getShop(): ShopDto

    /** Mua một lần rồi giữ luôn. Mua lại cùng một vật phẩm là 409, không phải trừ tiền lần hai. */
    @POST("game/shop/{itemId}/purchase")
    suspend fun purchaseItem(@Path("itemId") itemId: String): ShopDto

    @GET("game/season/current")
    suspend fun getCurrentSeason(): SeasonDto
}

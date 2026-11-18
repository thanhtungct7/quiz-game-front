package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.BattleHistoryDto
import com.kma.quiz_game.data.remote.dto.CourseMonstersDto
import com.kma.quiz_game.data.remote.dto.MonsterCatalogDto
import com.kma.quiz_game.data.remote.dto.MonsterPreviewDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Nửa REST của phần PvE -- danh mục, bản đồ và lịch sử. Còn việc đánh nhau thì diễn ra qua
 * [com.kma.quiz_game.data.remote.BattleSocket]. Mọi endpoint đều cần bearer token.
 */
interface BattleApi {
    /** Mọi monster đang hoạt động, để vẽ phần tranh mà bản đồ và màn hình battle dùng chung. */
    @GET("battles/monsters")
    suspend fun listMonsters(): List<MonsterCatalogDto>

    /** Ai canh một lesson, và bạn đã vượt qua nó chưa. 404 với bank hoặc lesson không có. */
    @GET("battles/lessons/{lessonId}")
    suspend fun previewLesson(@Path("lessonId") lessonId: String): MonsterPreviewDto

    /** Mọi cửa ải của một khoá học trong một request -- bản đồ học xin hàng trăm cái một lúc. */
    @GET("battles/courses/{courseId}/monsters")
    suspend fun courseMonsters(@Path("courseId") courseId: String): CourseMonstersDto

    /** Các trận của chính bạn, mới nhất trước. */
    @GET("battles/history")
    suspend fun listBattles(
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
    ): List<BattleHistoryDto>
}

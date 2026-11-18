package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.DuoLeaderboardDto
import com.kma.quiz_game.data.remote.dto.DuoMatchDetailDto
import com.kma.quiz_game.data.remote.dto.DuoMatchSummaryDto
import com.kma.quiz_game.data.remote.dto.DuoRoomPreviewDto
import com.kma.quiz_game.data.remote.dto.DuoStatsDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Nửa REST của phần PvP 1v1 -- lịch sử, thống kê và bảng xếp hạng. Còn việc chơi một match thì
 * diễn ra qua [com.kma.quiz_game.data.remote.DuoSocket]. Mọi endpoint ở đây đều cần bearer token.
 */
interface DuoApi {
    /** Lịch sử match của chính bạn, mới nhất trước, đã được kể từ phía bạn. */
    @GET("duo/matches")
    suspend fun listMatches(
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
    ): List<DuoMatchSummaryDto>

    /** 403 nếu bạn không có chơi trong match đó. */
    @GET("duo/matches/{matchId}")
    suspend fun getMatch(@Path("matchId") matchId: String): DuoMatchDetailDto

    @GET("duo/me/stats")
    suspend fun getMyStats(): DuoStatsDto

    /**
     * Chỉ những người chơi có ít nhất một match đã xong mới xuất hiện, sắp theo rating rồi tới số thắng.
     *
     * [season] là `current` (bảng xếp hạng có reset, mặc định của server) hoặc `all_time` (rating
     * không bao giờ reset). Truyền null là lấy mặc định của server thay vì tự đoán một giá trị.
     */
    @GET("duo/leaderboard")
    suspend fun getLeaderboard(
        @Query("limit") limit: Int? = null,
        @Query("season") season: String? = null,
    ): DuoLeaderboardDto

    /** Đọc sổ phòng nằm trong bộ nhớ -- 404 khi phòng đã mất hoặc match đã bắt đầu. */
    @GET("duo/rooms/{roomCode}")
    suspend fun previewRoom(@Path("roomCode") roomCode: String): DuoRoomPreviewDto
}

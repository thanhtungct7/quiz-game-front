package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.AchievementListDto
import com.kma.quiz_game.data.remote.dto.CombatBreakdownDto
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.dto.SelfProfileDto
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * Profile tổng hợp của người chơi: danh tính, level, bậc CEFR, thành tích PvP và tổng lượng học,
 * tất cả trong một lượt đi về.
 *
 * Khác với [UsersApi], nơi nắm tài khoản -- đọc và *đổi* tên, bio cùng avatar. Chỗ này chỉ đọc,
 * và nó đọc xuyên qua mọi module.
 */
interface ProfileApi {
    @GET("profile/me")
    suspend fun getMyProfile(): SelfProfileDto

    /**
     * Mỗi con số trong bốn chỉ số chiến đấu trên card đến từ đâu.
     *
     * Chỉ cho chính mình, và cố ý không gộp vào card: phần tổng thì đi kèm mọi profile, còn bản
     * chi tiết là chuyện của một người chơi vừa bấm vào một thanh để hỏi về build của họ.
     */
    @GET("profile/me/combat")
    suspend fun getMyCombatBreakdown(): CombatBreakdownDto

    /**
     * Cả cái giá -- đã đạt và còn phải đạt, mỗi cái kèm theo còn cách bao xa.
     *
     * Là lối đọc duy nhất trên server đồng thời cũng đồng bộ, nên một tài khoản có trước một
     * thành tích sẽ nhận được nó ngay lần đầu mở chỗ này. Ba badge nổi bật trên card thì không
     * bao giờ đồng bộ, và đó là lý do mở tab này có thể làm lộ ra những badge mà card chưa hiện.
     */
    @GET("profile/me/achievements")
    suspend fun getMyAchievements(): AchievementListDto

    /**
     * Card công khai của một người chơi khác. Cần bearer token như mọi thứ khác, nhưng người chơi
     * nào đã đăng nhập cũng được đọc nửa công khai của bất cứ người chơi nào.
     */
    @GET("profile/{userId}")
    suspend fun getPublicProfile(@Path("userId") userId: String): PublicProfileDto
}

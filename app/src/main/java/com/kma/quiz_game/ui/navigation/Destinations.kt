package com.kma.quiz_game.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

sealed interface Destination {
    @Serializable
    data object Learn : Destination

    @Serializable
    data object Leaderboard : Destination

    /** Phòng chờ PvP: rating, ghép cặp, phòng bạn bè và đường vào lịch sử match. */
    @Serializable
    data object Duo : Destination

    /** Match đang diễn ra. Toàn màn hình -- thanh dưới bị ẩn ở đây. */
    @Serializable
    data object DuoMatch : Destination

    @Serializable
    data object DuoResult : Destination

    @Serializable
    data object DuoHistory : Destination

    @Serializable
    data class DuoMatchDetail(val matchId: String) : Destination

    /**
     * Character Hub: tủ trang phục, shop và class gộp sau một tab, ba tab con -- xem
     * `duo-game-back/android.md` §3B / §6.2. Vẫn để tên `Shop` chứ không đổi tên, để khỏi phải
     * chạm vào mọi chỗ gọi điều hướng đang có cho một route mà màn hình đích của nó thì đã đổi
     * thành [com.kma.quiz_game.ui.screens.game.CharacterHubScreen].
     */
    @Serializable
    data object Shop : Destination

    /**
     * Deep link vào tab con class từ ngoài hub (ví dụ từ phòng chờ Duo). Layout của màn chọn chính
     * là cái hàng gọn mà hub dùng ở bên trong -- xem §6.2 -- nên đây là một đường tắt tới nội dung
     * đó, không phải một thiết kế thứ hai.
     */
    @Serializable
    data object GameClass : Destination

    @Serializable
    data object GameSkills : Destination

    /**
     * Thanh skill đang trang bị. Tới được từ cây skill, từ phòng chờ, *và* từ một thanh skill rỗng
     * giữa match, mà đó đúng là khoảnh khắc một người chơi phát hiện ra họ cần nó.
     */
    @Serializable
    data object GameLoadout : Destination

    @Serializable
    data object Profile : Destination

    /**
     * Lesson được đánh chứ không được học. Toàn màn hình -- thanh dưới sẽ ngồi lên các thanh máu.
     */
    @Serializable
    data class Battle(val lessonId: String) : Destination

    /** Học trước trận: mẹo và thẻ từ của lesson, rồi nhường chỗ cho [Battle]. Toàn màn hình. */
    @Serializable
    data class LessonGuide(val lessonId: String) : Destination

    @Serializable
    data class BattleResult(val lessonId: String) : Destination

    /**
     * Bài Thi Sát Hạch cho một chốt chặn năng lực -- xem `duo-game-back/android.md` §1.6. Toàn màn
     * hình: đó là một bài thi, mà một thanh dưới mời bốn đường ra khỏi nó thì không phải là thi.
     *
     * [capLevel] là mốc trần đang được thi (10, 25, 50, 75 hoặc 92), mang trên route chứ không suy
     * lại, để màn hình không thể đi tới chỗ báo một lần đỗ cho một mốc khác với mốc mà banner đã mời.
     */
    @Serializable
    data class BenchmarkExam(val capLevel: Int) : Destination

    /**
     * Sửa lỗi sau trận: làm lại đúng hết các câu đã sai trong trận thắng thì bài mới hoàn thành.
     * Toàn màn hình, như chính trận đánh nó nối tiếp.
     */
    @Serializable
    data class Remediation(val lessonId: String) : Destination

    /** Sổ lỗi sai: mọi câu từng trả lời sai, kèm đáp án và giải thích. Tới được từ tab Học. */
    @Serializable
    data object MistakeNotebook : Destination

    /** Phiên ôn tập ngắt quãng của hôm nay. Toàn màn hình. */
    @Serializable
    data object ReviewSession : Destination

    /** Từng điểm ngữ pháp đã học đang vững tới đâu. Tới được từ tab Học. */
    @Serializable
    data object GrammarStats : Destination

    /** Luyện riêng một điểm ngữ pháp. Toàn màn hình. */
    @Serializable
    data class GrammarPractice(val reviewKey: String, val title: String) : Destination

    /** Nhiệm vụ hằng ngày và các hòm hoạt động của hôm nay. Tới được từ tab Học, từ một màn hình
     * kết quả hoặc từ push buổi tối; toàn màn hình, như những chỗ khác tới được từ trong một tab. */
    @Serializable
    data object DailyQuests : Destination

    /** Luyện hội thoại với AI: các tình huống để chọn. Tới được từ tab Học. */
    @Serializable
    data object ConversationTopics : Destination

    @Serializable
    data object ConversationHistory : Destination

    /** Toàn màn hình: bàn phím cần đúng chỗ mà thanh dưới sẽ chiếm. */
    @Serializable
    data class ConversationChat(val sessionId: String) : Destination

    @Serializable
    data class ConversationFeedback(val sessionId: String) : Destination

    @Serializable
    data object Login : Destination

    @Serializable
    data object Register : Destination

    @Serializable
    data object ForgotPassword : Destination

    /** Nhập mã xác minh email. Không mang tham số: route bị lưu xuống đĩa cùng saved state, mà màn
     * này cần cả mật khẩu -- xem PendingVerification. */
    @Serializable
    data object VerifyEmail : Destination

    /** Màn hình đặt lại mật khẩu bằng mã OTP 6 chữ số. [email] được truyền từ ForgotPassword sang. */
    @Serializable
    data class ResetPassword(val email: String = "") : Destination
}

data class BottomNavItem(
    val destination: Destination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/** Cũng quyết định thanh dưới hiện ở đâu: mọi route ngoài danh sách này đều là toàn màn hình. */
val BOTTOM_NAV_ITEMS = listOf(
    BottomNavItem(Destination.Learn, "Học", Icons.Filled.School, Icons.Outlined.School),
    BottomNavItem(Destination.Duo, "Đấu", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
    BottomNavItem(Destination.Leaderboard, "Xếp hạng", Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard),
    BottomNavItem(Destination.Shop, "Nhân vật", Icons.Filled.Storefront, Icons.Outlined.Storefront),
    BottomNavItem(Destination.Profile, "Hồ sơ", Icons.Filled.Person, Icons.Outlined.Person),
)

package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.remote.api.ProfileApi
import com.kma.quiz_game.data.remote.api.UsersApi
import com.kma.quiz_game.data.remote.dto.AchievementListDto
import com.kma.quiz_game.data.remote.dto.CombatBreakdownDto
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.dto.SelfProfileDto
import com.kma.quiz_game.data.remote.dto.UpdateProfileRequest
import com.kma.quiz_game.data.remote.dto.UserRead
import com.kma.quiz_game.data.widget.WidgetSync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Profile của người dùng đang đăng nhập. Tách khỏi [AuthRepository], nơi nắm session chứ không
 * nắm việc tài khoản trông ra sao.
 *
 * Có hai góc nhìn về cùng một con người được cache ở đây, và chúng không dư thừa:
 *
 * - [profile] là **tài khoản** -- tên, bio, avatar, email. Đó là thứ màn hình chỉnh sửa ghi vào,
 *   và mọi phép đổi bên dưới đều trả về bản mới của server rồi công bố lại, nên một lần đổi tên
 *   hay một avatar mới sẽ tới được mọi nơi đang quan sát nó mà không cần tải lại.
 * - [selfProfile] là **card tổng hợp** -- danh tính đó cộng với level, bậc CEFR, thành tích PvP
 *   và tổng lượng học, lắp lại phía server trong một lượt đi về.
 *
 * Chúng ở cùng nhau chứ không nằm trong hai repository vì card có nhúng phần danh tính: một lần
 * đổi tên mà chỉ làm mới [profile] sẽ để card RPG hiện tên cũ cho tới lần khởi động lạnh kế tiếp.
 * Nên mọi phép đổi đều làm mới cả hai.
 */
class ProfileRepository(
    private val usersApi: UsersApi,
    private val profileApi: ProfileApi,
    /** Nơi snapshot của widget ngoài màn hình chính được ghi ra từ đó. Card là request duy nhất
     * mang theo chuỗi ngày, level và bậc mà widget vẽ, nên mỗi lần làm mới nó cũng là cơ hội để
     * widget thôi bị cũ. */
    private val widgetSync: WidgetSync,
) {

    private val _profile = MutableStateFlow<UserRead?>(null)
    val profile: StateFlow<UserRead?> = _profile.asStateFlow()

    private val _selfProfile = MutableStateFlow<SelfProfileDto?>(null)
    val selfProfile: StateFlow<SelfProfileDto?> = _selfProfile.asStateFlow()

    suspend fun refresh(): Result<UserRead> = runCatching {
        usersApi.getCurrentUser().also { _profile.value = it }
    }

    suspend fun refreshSelfProfile(): Result<SelfProfileDto> = runCatching {
        profileApi.getMyProfile().also {
            _selfProfile.value = it
            widgetSync.onCard(it)
        }
    }

    /**
     * Phần chi tiết đứng sau bốn con số chiến đấu, tải khi cần.
     *
     * Không cache và không tải cùng với card: đó là thứ một người chơi thấy sau khi bấm vào một
     * thanh để hỏi một con số từ đâu ra, mà đằng nào cũng là đúng một request đó -- cache nó chỉ
     * thêm một cách để hiện một bản chi tiết cộng lại không còn khớp với phần tổng bên cạnh.
     */
    suspend fun combatBreakdown(): Result<CombatBreakdownDto> =
        runCatching { profileApi.getMyCombatBreakdown() }

    /**
     * Cả cái giá thành tích.
     *
     * Request này đồng bộ phía server, và đó là lý do nó đáng thực hiện kể cả khi card đã mang
     * theo ba badge nổi bật: một tài khoản vượt qua một ngưỡng từ trước khi thành tích đó tồn tại
     * sẽ mở được nó ở đây.
     */
    suspend fun achievements(): Result<AchievementListDto> =
        runCatching { profileApi.getMyAchievements() }

    /**
     * Card của một người chơi khác, tải mới mỗi lần và cố ý không cache.
     *
     * Nó được mở từ một dòng bảng xếp hạng hay một phòng chờ, nơi điều đáng quan tâm là người chơi
     * đó trông ra sao *ngay lúc này*; một bản cache sẽ hiện một rating cũ cho đúng người có khả
     * năng xem lại nó nhất ngay sau một match với họ.
     */
    suspend fun publicProfile(userId: String): Result<PublicProfileDto> =
        runCatching { profileApi.getPublicProfile(userId) }

    /**
     * [bio] phải là `""` để xoá nó, không phải null: các trường null bị bỏ khỏi body của request,
     * mà backend đọc điều đó thành "cứ để yên trường này".
     */
    suspend fun updateProfile(username: String?, bio: String?): Result<UserRead> = runCatching {
        usersApi.updateProfile(UpdateProfileRequest(username = username, bio = bio))
            .also { _profile.value = it; refreshSelfProfile() }
    }

    suspend fun uploadAvatar(content: ByteArray, mimeType: String): Result<UserRead> = runCatching {
        // Tên của part buộc phải là "file" -- đó là tên tham số của endpoint.
        val part = MultipartBody.Part.createFormData(
            "file",
            "avatar.jpg",
            content.toRequestBody(mimeType.toMediaType()),
        )
        usersApi.uploadAvatar(part).also { _profile.value = it; refreshSelfProfile() }
    }

    suspend fun removeAvatar(): Result<UserRead> = runCatching {
        usersApi.deleteAvatar().also { _profile.value = it; refreshSelfProfile() }
    }

    fun clear() {
        _profile.value = null
        _selfProfile.value = null
    }
}

package com.kma.quiz_game.data.remote

import com.kma.quiz_game.data.remote.api.UsersApi
import kotlinx.coroutines.flow.first

/**
 * Phát ra một access token biết chắc là dùng được *ngay lúc này*.
 *
 * Socket duo xác thực đúng một lần, ở lúc handshake, qua query parameter `token` -- nó không thể
 * xác thực lại sau đó như một request HTTP. Với access token 30 phút và một match có thể được mở
 * rất lâu sau khi đăng nhập, kết nối bằng bất cứ thứ gì đang nằm trong [TokenStore] đôi khi sẽ bị
 * từ chối thẳng.
 *
 * Nên hãy thực hiện trước một lời gọi có xác thực thật nhẹ: [AuthInterceptor] âm thầm refresh khi
 * gặp 401 rồi ghi cặp token mới về store, nghĩa là đọc token *sau* lời gọi đó sẽ cho ra một token
 * mà server vừa chấp nhận. Dùng lại lối đó cũng là lý do không có phần hiện thực refresh thứ hai
 * nào phải giữ cho đồng bộ.
 */
class FreshTokenProvider(
    private val usersApi: UsersApi,
    private val tokenStore: TokenStore,
) {
    suspend operator fun invoke(): String? {
        runCatching { usersApi.getCurrentUser() }
        return tokenStore.accessToken.first()
    }
}

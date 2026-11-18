package com.kma.quiz_game.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.HttpException
import retrofit2.Response

/** `detail` là một chuỗi với lỗi do route tự raise, nhưng lại là danh sách lỗi theo trường với
 * request bị FastAPI từ chối trước khi route chạy (422), nên đọc nó mà không giả định bên nào. */
@Serializable
private data class ErrorDetail(val detail: JsonElement? = null)

/** Dạng lỗi chuẩn của FastAPI là `{"detail": "..."}` -- hiện thông điệp đó khi có, còn không thì
 * lùi về một thông điệp chung theo status/mạng. */
fun Throwable.toUserMessage(): String = toUserMessage(byStatus = emptyMap())

/**
 * Như [toUserMessage], nhưng với các mã trong [byStatus] thì nói câu của mình thay cho `detail`
 * của server. Phần detail của backend là tiếng Anh; còn một màn hình thì biết 401 hay 409 nghĩa
 * là gì với chính nó.
 */
fun Throwable.toUserMessage(byStatus: Map<Int, String>): String = when (this) {
    // Bị giới hạn tần suất. Nói ở đây thay vì đẩy nguyên phần detail tiếng Anh của server ra, kèm
    // theo thời gian chờ mà server yêu cầu khi nó có gửi.
    is HttpException if code() == 429 -> {
        val seconds = response()?.headers()?.get("Retry-After")?.toLongOrNull()
        if (seconds != null && seconds > 0) {
            "Bạn thao tác quá nhanh. Vui lòng thử lại sau $seconds giây."
        } else {
            "Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút."
        }
    }
    is HttpException if code() in byStatus -> byStatus.getValue(code())
    is HttpException -> {
        val body = response()?.errorBody()?.string()
        val detail = body?.let { runCatching { NetworkModule.json.decodeFromString<ErrorDetail>(it) }.getOrNull()?.detail }
        when {
            detail is JsonPrimitive && detail.isString -> detail.content
            // Danh sách lỗi theo trường, bằng tiếng Anh và dành cho dev: không có gì trong đó để hiện.
            code() == 422 -> "Thông tin chưa hợp lệ. Vui lòng kiểm tra lại."
            else -> "Yêu cầu thất bại (mã lỗi ${code()})"
        }
    }
    else -> "Không thể kết nối tới máy chủ. Kiểm tra kết nối mạng và thử lại."
}

/**
 * Retrofit chỉ raise [HttpException] với những method trả về body; một `Response<Unit>` lại trả
 * 4xx về dưới dạng response không thành công. Ném lại nó để phía gọi thấy cùng một thất bại bất
 * kể endpoint dùng dạng nào, và [toUserMessage] vẫn tìm thấy `detail`.
 */
fun Response<Unit>.throwIfUnsuccessful() {
    if (!isSuccessful) throw HttpException(this)
}

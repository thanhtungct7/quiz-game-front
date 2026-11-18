package com.kma.quiz_game.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Biến một ảnh vừa chọn thành thứ đáng để tải lên.
 *
 * Ảnh vừa chụp từ camera nặng vài megabyte và rộng hàng nghìn pixel, trong khi nó được hiển thị ở
 * 96dp. Từng byte đó đều tốn quota Drive trên server và tốn pin trên đường đi lên, nên ảnh được
 * thu nhỏ ở đây chứ không phải phía server -- nhờ vậy backend cũng không cần đến một thư viện xử
 * lý ảnh.
 *
 * Dùng [ImageDecoder] thay cho [android.graphics.BitmapFactory] vì nó tự áp hướng EXIF; không có
 * cái đó, ảnh chụp dọc sẽ tải lên trong trạng thái nằm ngang.
 */
object AvatarImage {
    const val MIME_TYPE = "image/jpeg"

    private const val MAX_DIMENSION = 512
    private const val JPEG_QUALITY = 85

    suspend fun readScaledJpeg(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val longestSide = maxOf(info.size.width, info.size.height)
            if (longestSide > MAX_DIMENSION) {
                val scale = MAX_DIMENSION.toFloat() / longestSide
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
            }
            // compress() không đọc được bitmap HARDWARE, mà đó lại là thứ decoder trả về theo mặc định.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            bitmap.recycle()
            output.toByteArray()
        }
    }
}

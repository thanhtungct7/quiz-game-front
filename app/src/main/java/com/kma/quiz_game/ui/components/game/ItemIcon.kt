package com.kma.quiz_game.ui.components.game

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Hình cho một vật phẩm trong danh mục, tra theo `code` của nó.
 *
 * Đóng kèm trong assets và khoá theo code chứ không tải từ `game_items.image_src`: danh mục là một
 * tập cố định đi cùng app, nên một URL sẽ chẳng mua được gì ngoài một lượt đi về và một ô vuông
 * trống mỗi khi mạng chết.
 *
 * Vẽ trên một Canvas với [FilterQuality.None] vì đúng cái lý do của [HeroPortrait] -- đây là các ô
 * pixel-art 32x32, và để cho bộ máy mật độ điểm ảnh lấy mẫu lại chúng thì một thanh kiếm sắc nét
 * sẽ thành một vệt nhoè. Skin là ngoại lệ ở 50x50: icon của nó là frame 0 của chính trang hình mà
 * nhân vật sẽ được vẽ ra từ đó, nên shop cho bạn thấy đúng thứ bạn đang mua.
 */
@Composable
fun ItemIcon(code: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    PixelTile(path = "items/$code.png", modifier = modifier, size = size)
}

/**
 * Bất cứ ô pixel-art nào được đóng kèm dưới `assets/`, vẽ theo cách [ItemIcon] vẽ vật phẩm.
 * [alpha] và [colorFilter] dành cho những trạng thái mà một ô phải trông như không dùng được, ví
 * dụ một cái hòm bị khoá.
 */
@Composable
fun PixelTile(
    path: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    alpha: Float = 1f,
    colorFilter: ColorFilter? = null,
) {
    val context = LocalContext.current
    // Đọc cache trước để ảnh đã tải hiện tức thì ở frame 0 (0ms, không chớp);
    // chỉ giải mã trên Dispatchers.IO khi lần đầu chưa có trong cache.
    val tile by produceState(initialValue = PixelTiles.peek(path), key1 = context, key2 = path) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { PixelTiles.load(context, path) }
        }
    }

    Canvas(modifier = modifier.size(size)) {
        tile?.let { drawTile(it, alpha, colorFilter) }
    }
}

private fun DrawScope.drawTile(tile: ImageBitmap, alpha: Float, colorFilter: ColorFilter?) {
    // Contain chứ không kéo giãn: các ô trong pack thì vuông, còn ô của một skin thì không.
    val scale = minOf(size.width / tile.width, size.height / tile.height)
    val width = (tile.width * scale).roundToInt()
    val height = (tile.height * scale).roundToInt()
    drawImage(
        image = tile,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(tile.width, tile.height),
        dstOffset = IntOffset(
            ((size.width - width) / 2f).roundToInt(),
            ((size.height - height) / 2f).roundToInt(),
        ),
        dstSize = IntSize(width, height),
        alpha = alpha,
        colorFilter = colorFilter,
        filterQuality = FilterQuality.None,
    )
}

private object PixelTiles {
    private val cached = ConcurrentHashMap<String, ImageBitmap>()
    private val missing = ConcurrentHashMap.newKeySet<String>()

    fun peek(path: String): ImageBitmap? = cached[path]

    fun load(context: Context, path: String): ImageBitmap? {
        cached[path]?.let { return it }
        // Một vật phẩm không có hình vẽ thì vẽ ra chẳng gì cả chứ không làm sập một danh sách:
        // danh mục có thể mọc thêm phía server mà app không cần ra kèm một ô hình cho dòng mới
        // ngay trong ngày.
        if (path in missing) return null

        val decoded = runCatching {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(
                    stream,
                    null,
                    BitmapFactory.Options().apply { inScaled = false },
                )
            }
        }.getOrNull()

        if (decoded == null) {
            missing.add(path)
            return null
        }
        return decoded.asImageBitmap().also { cached[path] = it }
    }
}

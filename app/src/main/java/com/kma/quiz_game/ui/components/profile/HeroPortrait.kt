package com.kma.quiz_game.ui.components.profile

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.kma.quiz_game.ui.game.art.BattleArt
import com.kma.quiz_game.ui.game.art.HeroArt
import com.kma.quiz_game.ui.game.art.HeroClip
import kotlin.math.roundToInt

/**
 * Nhân vật của người chơi, đứng trên một cái bệ được chiếu sáng, vẽ từ đúng trang sprite mà đấu
 * trường dùng để đánh nhau.
 *
 * Dùng Compose chứ không libGDX, và đó là cố ý. Đấu trường cần một mặt GL vì nó dựng hoạt ảnh cho
 * hai đấu sĩ, các đòn phóng và một phông nền parallax cùng lúc; một card profile thì cần một vòng
 * lặp đứng im, mà trả giá bằng một [com.kma.quiz_game.ui.game.ArenaSurface] -- một fragment, một
 * GL context và một luồng render thứ hai -- để có được nó sẽ làm việc mở một tab tốn kém hơn cả mở
 * một trận đấu.
 *
 * Có ba thứ giữ cho nó vừa nét vừa nhẹ:
 *
 * - Trang hình được giải mã với `inScaled = false` và dán ra với [FilterQuality.None], nên một
 *   hiệp sĩ 81x50 phóng lên bằng một cái card thì vẫn là pixel art chứ không nhoè đi.
 * - Chỉ cắt riêng người hiệp sĩ ra khỏi khung, không cắt cả khung. Mọi frame dùng chung một cái
 *   hộp rộng đủ cho một thanh kiếm phóng ra, nên canh giữa cái hộp sẽ làm anh ta trượt sang một
 *   bên -- đúng phép hiệu chỉnh mà [HeroArt.bodyCentre] tồn tại để làm trong đấu trường.
 * - Bộ đếm frame được đọc *bên trong* lambda vẽ. Tăng nó chỉ làm pha vẽ bị vô hiệu chứ không ảnh
 *   hưởng gì ở trên nó, nên một hiệp sĩ đang đứng im không làm compose lại cái card, cái hàng tab
 *   hay cái danh sách cuộn mà anh ta nằm trong.
 */
@Composable
fun HeroPortrait(
    modifier: Modifier = Modifier,
    /** Nửa "ánh sáng" của cặp "skin & vầng sáng" -- xem [heroGlowFor]. */
    glow: Color,
    /** Vẽ họ trong bộ trang phục nào. Null là mặc bộ mặc định. */
    skinCode: String? = null,
    /** Vẽ môn phái nào. Null thì vẽ cái mặc định, như một tài khoản chưa có class. */
    classCode: String? = null,
    animated: Boolean = true,
) {
    val context = LocalContext.current
    val art = BattleArt.heroFor(classCode, skinCode)
    val sheet by produceState(initialValue = HeroSheet.peek(art.page), key1 = context, key2 = art.page) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { HeroSheet.load(context, art.page) }
        }
    }
    val idle = art.clip(HeroClip.IDLE)
    val frame = remember(art) { mutableIntStateOf(idle.start) }

    if (animated && idle.count > 1) {
        val frameMs = (1000f / idle.fps.coerceAtLeast(1f)).toLong().coerceAtLeast(16L)
        LaunchedEffect(art) {
            var step = 0
            while (true) {
                delay(frameMs)
                step = if (idle.looping) (step + 1) % idle.count else (step + 1).coerceAtMost(idle.count - 1)
                val nextFrame = idle.start + step
                if (frame.intValue != nextFrame) {
                    frame.intValue = nextFrame
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        drawPlinth(glow)
        // Đọc ở đây chứ không phải trong lúc composition: đây chính là thứ giữ vòng lặp đứng im
        // nằm trong pha vẽ. Xem comment của class.
        val index = frame.intValue
        val loaded = sheet
        if (loaded == null) drawSilhouette(glow) else drawHeroFrame(loaded, index, art)
    }
}

/** Vũng sáng anh ta đứng trong đó, và cái bóng anh ta đổ vào nó. */
private fun DrawScope.drawPlinth(glow: Color) {
    val radius = size.minDimension * 0.66f
    val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.72f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.52f), glow.copy(alpha = 0.16f), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
    drawOval(
        color = Color.Black.copy(alpha = 0.20f),
        topLeft = androidx.compose.ui.geometry.Offset(
            x = size.width * 0.5f - size.width * SHADOW_HALF_WIDTH,
            y = size.height * GROUND_Y - size.height * SHADOW_HALF_HEIGHT,
        ),
        size = androidx.compose.ui.geometry.Size(
            width = size.width * SHADOW_HALF_WIDTH * 2f,
            height = size.height * SHADOW_HALF_HEIGHT * 2f,
        ),
    )
}

/**
 * Một frame của vòng lặp đứng im, cắt sát người hiệp sĩ và dựng đứng trên vạch mặt đất.
 *
 * Đích vẽ được tính kích thước theo chính tỷ lệ của phần cắt nên anh ta không bao giờ bị kéo giãn,
 * và được làm tròn về số pixel nguyên: một sprite rơi vào nửa pixel đúng là chỗ mà phép phóng
 * nearest-neighbour bắt đầu lung linh khi danh sách cuộn.
 */
private fun DrawScope.drawHeroFrame(sheet: ImageBitmap, frameIndex: Int, art: HeroArt) {
    val column = frameIndex % art.columns
    val row = frameIndex / art.columns
    val bodyLeft = (art.bodyCentre - art.bodyHalfWidth) * art.frameWidth
    val bodyWidth = 2f * art.bodyHalfWidth * art.frameWidth

    val srcX = column * art.frameWidth + bodyLeft.roundToInt()
    val srcY = row * art.frameHeight
    val srcWidth = bodyWidth.roundToInt()
    val srcHeight = art.frameHeight

    // Khớp theo chiều cao; phần cắt cao hơn là rộng, nên chiều cao là thứ hết trước.
    val drawHeight = size.height * FIGURE_HEIGHT
    val drawWidth = drawHeight * srcWidth / srcHeight
    val left = (size.width - drawWidth) / 2f
    val top = size.height * GROUND_Y - drawHeight

    drawImage(
        image = sheet,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcWidth, srcHeight),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(drawWidth.roundToInt(), drawHeight.roundToInt()),
        filterQuality = FilterQuality.None,
    )
}

/**
 * Thứ được vẽ ra khi không đọc được trang sprite.
 *
 * Đấu trường cũng có đúng cái luật này cho một monster thiếu hình vẽ: một card với sân khấu trống
 * trơn sẽ đọc ra như một màn hình bị lỗi, còn một cái bóng người thì đọc ra như một nhân vật mà
 * chân dung chưa tải xong.
 */
private fun DrawScope.drawSilhouette(glow: Color) {
    val body = glow.copy(alpha = 0.45f)
    val height = size.height * FIGURE_HEIGHT
    val width = height * 0.42f
    val centreX = size.width / 2f
    val feet = size.height * GROUND_Y

    drawCircle(color = body, radius = width * 0.32f, center = androidx.compose.ui.geometry.Offset(centreX, feet - height * 0.82f))
    drawRoundRect(
        color = body,
        topLeft = androidx.compose.ui.geometry.Offset(centreX - width / 2f, feet - height * 0.62f),
        size = androidx.compose.ui.geometry.Size(width, height * 0.62f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(width * 0.35f),
    )
}

/**
 * Trang sprite, giải mã một lần cho mỗi tiến trình.
 *
 * Giữ suốt đời app chứ không phải suốt một lần composition: nó nặng 12KB, và giải mã lại nó mỗi
 * lần mở tab profile sẽ đặt một lần đọc file lên đúng cái frame mở tab đó.
 */
private object HeroSheet {
    // Mỗi skin một mục chứ không phải một trang duy nhất: một bảng xếp hạng vẽ nhiều người chơi
    // cùng lúc và họ không nhất thiết mặc cùng một thứ. Tổng cộng có bảy trang, mỗi trang vài KB.
    private val cached = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

    fun peek(page: String): ImageBitmap? = cached[page]

    fun load(context: Context, page: String): ImageBitmap? {
        cached[page]?.let { return it }
        // Một asset thiếu hoặc không đọc được thì chẳng đáng một lần sập trên màn hình profile;
        // phía gọi sẽ lùi về một cái bóng người.
        val decoded = runCatching {
            context.assets.open(page).use { stream ->
                // inScaled = false: trang hình là một atlas pixel-art, và để cho bộ máy mật độ
                // điểm ảnh lấy mẫu lại nó thì sẽ phá đúng cái lý do ta vẽ nó mà không lọc.
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inScaled = false })
            }
        }.getOrNull() ?: return null
        return decoded.asImageBitmap().also { cached[page] = it }
    }
}

/** Chân của hiệp sĩ nằm ở đâu, tính theo tỷ lệ chiều cao của bức chân dung. */
private const val GROUND_Y = 0.86f

/** Anh ta chiếm bao nhiêu phần bức chân dung. Phần còn lại là khoảng trống trên đầu, để vầng sáng
 * đọc ra như một sân khấu. */
private const val FIGURE_HEIGHT = 0.72f

private const val SHADOW_HALF_WIDTH = 0.17f
private const val SHADOW_HALF_HEIGHT = 0.022f

package com.kma.quiz_game.ui.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kma.quiz_game.MainActivity
import com.kma.quiz_game.R
import com.kma.quiz_game.data.local.WidgetStateStore
import com.kma.quiz_game.data.push.PushRoute

/** 2x1, cỡ mà widget được mời ra: chuỗi ngày, một dòng, linh vật dọc cạnh dưới. */
private val SHORT = DpSize(140.dp, 70.dp)

/** 2x2 sau một lần kéo giãn theo chiều dọc: chuỗi ngày, một dòng, và một linh vật to hơn. */
private val COMPACT = DpSize(140.dp, 140.dp)

/**
 * 2x2 ở những launcher có hàng cao -- One UI cho hai hàng của nó khoảng 250dp, vượt xa mức 140dp mà
 * một ô 2x2 vuông gợi ra.
 *
 * Không có một lớp kích thước cao thế này thì cái card bị compose cho [COMPACT] rồi bị kéo giãn:
 * phần chữ ngồi ở trên, một linh vật tính cỡ theo 140dp ngồi ở dưới, và một phần ba cái card ở giữa
 * là gradient trống trơn. Các kích thước ở đây tồn tại để linh vật và con số chuỗi ngày được đo
 * theo đúng chiều cao mà cái card thực sự có.
 */
private val TALL = DpSize(140.dp, 200.dp)

/** 4x2. Phần rộng thêm được dùng cho badge level và thanh EXP, không dùng để chữ to hơn. */
private val WIDE = DpSize(250.dp, 140.dp)

private const val CARD_RADIUS_DP = 24

/**
 * Card chuỗi ngày ngoài màn hình chính.
 *
 * Đọc một snapshot mà app đã ghi ([com.kma.quiz_game.data.widget.WidgetSync] ->
 * [WidgetStateStore]) và không bao giờ nói chuyện với server: một lượt cập nhật có thể xảy ra khi
 * không có session, không có mạng và app không chạy, mà màn hình chính là nơi cuối cùng nên hiện
 * một vòng xoay.
 *
 * Đồng hồ được đọc một lần mỗi lượt chứ không được quan sát. Mọi thứ phụ thuộc thời gian đều sống
 * trong [streakWidgetUi], còn `updatePeriodMillis` trong `res/xml/streak_widget_info.xml` là thứ
 * đem lượt kế tiếp tới khi chỉ có giờ là đã đổi.
 */
class StreakWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SHORT, COMPACT, TALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Dựng trên cái context được đưa vào chứ không lôi ra từ Application: launcher có thể khởi
        // động tiến trình này chỉ để cập nhật, và widget không được phụ thuộc vào bất cứ thứ gì
        // app dựng lên trên đường tới một màn hình.
        val snapshot = WidgetStateStore(context.applicationContext).current()
        val ui = streakWidgetUi(snapshot, System.currentTimeMillis())
        provideContent { StreakCard(ui) }
    }
}

/**
 * Một cột duy nhất trên nền gradient: phần chữ, rồi linh vật ở cạnh dưới, nơi cái card cắt nó theo
 * đúng cách các hộp thoại của chính app cắt nó.
 *
 * Ở 2x1 thì phần chữ ngồi trên và linh vật ở dưới, cả hai canh giữa. Khi kéo giãn cao hơn thì phần
 * thừa được chia bởi hai spacer có trọng số, để phần chữ nằm giữa cạnh trên và linh vật chứ không
 * dính vào một trong hai cái khi launcher kéo layout vượt quá lớp kích thước mà Glance đã compose
 * cho (ô 2x2 của One UI khoảng 250dp).
 */
@Composable
private fun StreakCard(ui: StreakWidgetUi) {
    val context = LocalContext.current
    val size = LocalSize.current
    val wide = size.width >= WIDE.width
    val tall = size.height >= TALL.height
    val short = size.height < COMPACT.height
    // Gắn với chiều cao của card chứ không cố định: một người học kéo widget xuống còn một hàng thì
    // không được kết thúc với linh vật in đè lên thông điệp, còn người kéo nó to lên thì nên có một
    // linh vật lớn lên vào chỗ trống đó chứ không phải một cái lỗ để gradient lộ ra.
    val mascotSize = if (short) {
        56.dp
    } else {
        (size.height * 0.40f).coerceIn(40.dp, 92.dp)
    }
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(CARD_RADIUS_DP.dp)
            // Cả cái card, không phải một cái nút: một widget trước hết là một đường tắt, và cú
            // bấm rơi vào lộ trình học qua đúng cái extra mà một push notification dùng.
            .clickable(actionStartActivity(learnIntent(context))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(backgroundFor(ui.mood)),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )
        Column(
            // Không có đệm dưới: linh vật vốn được định là chạm vào cạnh của card.
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(start = 10.dp, top = 10.dp, end = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!short) {
                Spacer(modifier = GlanceModifier.defaultWeight())
            }
            if (ui.showStreak) {
                Text(
                    text = "🔥 ${ui.streak}",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = when {
                            short -> 18.sp
                            tall -> 32.sp
                            wide -> 30.sp
                            else -> 26.sp
                        },
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
            Text(
                text = ui.message,
                // Một dòng trên một cái card cao một hàng: không có chỗ cho dòng thứ hai, mà một
                // thông điệp bị cắt làm đôi thì đọc ra tệ hơn một thông điệp kết thúc bằng ba chấm.
                maxLines = if (short) 1 else 2,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = when {
                        short -> 12.sp
                        wide || tall -> 15.sp
                        else -> 13.sp
                    },
                    fontWeight = if (ui.showStreak) FontWeight.Medium else FontWeight.Bold,
                    textAlign = TextAlign.Center,
                ),
            )
            if (wide && ui.level > 0) {
                Spacer(modifier = GlanceModifier.height(8.dp))
                LevelStrip(ui)
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Image(
                provider = ImageProvider(mascotFor(ui.mood)),
                contentDescription = null,
                modifier = GlanceModifier.size(mascotSize),
            )
        }
    }
}

/**
 * `Lv.34 · B1` trên thanh EXP -- đúng hai con số mà header học và card RPG hiện ra, nên màn hình
 * chính không thể bất đồng với app về việc người học đang ở level nào.
 */
@Composable
private fun LevelStrip(ui: StreakWidgetUi) {
    Text(
        text = if (ui.cefr.isBlank()) "Lv.${ui.level}" else "Lv.${ui.level} · ${ui.cefr}",
        style = TextStyle(
            color = ColorProvider(Color.White),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        ),
    )
    Spacer(modifier = GlanceModifier.height(4.dp))
    LinearProgressIndicator(
        ui.levelFraction,
        GlanceModifier.fillMaxWidth().height(6.dp),
        ColorProvider(Color.White),
        ColorProvider(Color(0x40FFFFFF)),
    )
}

/** Một cú bấm đi đâu. `MainActivity` là `singleTask` và vốn đã định tuyến cái extra này, từ các push. */
private fun learnIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(PushRoute.EXTRA_KEY, PushRoute.LEARN.wireName)
    }

private fun backgroundFor(mood: StreakMood): Int = when (mood) {
    StreakMood.SIGNED_OUT, StreakMood.FRESH_START -> R.drawable.widget_bg_green
    StreakMood.MORNING -> R.drawable.widget_bg_pink
    StreakMood.AT_RISK -> R.drawable.widget_bg_red
    StreakMood.DONE_TODAY, StreakMood.DAYTIME, StreakMood.UNVERIFIED -> R.drawable.widget_bg_purple
}

/** Linh vật buồn được giữ lại cho đúng cái trạng thái thực sự đã có gì sai; dùng nó cho mọi lời
 * nhắc sẽ làm nó chẳng còn nghĩa gì. */
private fun mascotFor(mood: StreakMood): Int =
    if (mood == StreakMood.AT_RISK) R.drawable.mascot_sad else R.drawable.mascot

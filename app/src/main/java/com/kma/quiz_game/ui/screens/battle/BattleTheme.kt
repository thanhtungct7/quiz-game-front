package com.kma.quiz_game.ui.screens.battle

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Bảng màu của riêng màn hình battle: đá, giấy da và ánh lửa.
 *
 * Cố ý bó trong màn hình này, và không gộp vào [com.kma.quiz_game.ui.theme] -- phần còn lại của
 * app là một khoá học ngôn ngữ xanh tươi, còn một trận đấu là chỗ duy nhất đọc ra đẹp hơn khi tối.
 * Mọi thứ ở đây đều cục bộ, nên việc chỉnh lại kiểu dáng phần chiến đấu không bao giờ với tới được
 * các màn hình lesson, match duo hay các component dùng chung dưới `ui/components/game`, thứ mà
 * duo vẽ bằng theme sáng.
 */
object BattleTheme {

    /** Các mặt, tối nhất trước: màn hình nằm sau mọi thứ, cái panel, một phiến nổi lên. */
    val Night = Color(0xFF12101A)
    val Stone = Color(0xFF1C1826)
    val StoneRaised = Color(0xFF272134)
    val StoneSunken = Color(0xFF0C0A12)

    /** Các đường viền. [Edge] vẽ viền một phiến đang nghỉ, [EdgeLit] vẽ viền phiến mà người chơi
     * được ngắm tới. */
    val Edge = Color(0xFF3D3450)
    val EdgeLit = Color(0xFF6B5A87)

    /** Chữ, sáng nhất trước. */
    val Parchment = Color(0xFFEDE3CC)
    val ParchmentDim = Color(0xFFA1957C)
    val ParchmentFaint = Color(0xFF6E6555)

    /** Ý nghĩa: vàng là của bạn, màu máu là của monster, màu than hồng là một lời cảnh báo. */
    val Gold = Color(0xFFE9B84C)
    val Blood = Color(0xFFC03A32)
    val Ember = Color(0xFFE8763A)
    val Mana = Color(0xFF43A9CC)
    val Venom = Color(0xFF74B84A)

    /** Máu, theo lượng còn lại -- cùng cách đọc mà thanh dùng chung cho, chỉ tối hơn. */
    val HealthHigh = Color(0xFF5FA83C)
    val HealthMid = Color(0xFFD9962F)
    val HealthLow = Color(0xFFC03A32)

    /** Góc cắt vát chứ không bo tròn: một cạnh khiên, không phải một bong bóng chat. */
    val TileShape: Shape = RoundedCornerShape(6.dp)
    val BarShape: Shape = RoundedCornerShape(3.dp)
    val PanelShape: Shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)

    /** Cái panel mà câu hỏi và các skill đứng trên. */
    val panelBrush: Brush = Brush.verticalGradient(listOf(Stone, Night))

    /** Một phiến đang nghỉ, và cũng phiến đó khi nó là cái đáng bấm. */
    val tileBrush: Brush = Brush.verticalGradient(listOf(StoneRaised, Stone))
    val tileLitBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF3A3050), Color(0xFF241E31)))

    /** Tô một cái thanh bằng một dải sáng-tới-tối của một màu, để nó đọc ra như một mặt có ánh sáng. */
    fun barBrush(color: Color): Brush = Brush.verticalGradient(
        listOf(
            color.copy(alpha = 1f).lighten(0.28f),
            color,
            color.lighten(-0.22f),
        )
    )

    fun healthColor(fraction: Float): Color = when {
        fraction <= 0.25f -> HealthLow
        fraction <= 0.5f -> HealthMid
        else -> HealthHigh
    }
}

private fun Color.lighten(amount: Float): Color {
    val target = if (amount >= 0f) 1f else 0f
    val t = kotlin.math.abs(amount)
    return Color(
        red = red + (target - red) * t,
        green = green + (target - green) * t,
        blue = blue + (target - blue) * t,
        alpha = alpha,
    )
}

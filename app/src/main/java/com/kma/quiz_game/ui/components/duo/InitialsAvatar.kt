package com.kma.quiz_game.ui.components.duo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Neutral100
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.Sky500

private val AVATAR_PALETTE = listOf(Green500, Sky500, Orange400, Indigo500, Rose500)

/**
 * Avatar của một người chơi, dưới dạng chữ cái đầu của họ trên một màu chọn ra từ id của họ.
 *
 * Là nửa dự phòng của [com.kma.quiz_game.ui.components.UserAvatar]: thứ mà một người dùng không
 * có ảnh sẽ nhận được, và thứ được hiện trong lúc một ảnh đang tải. Ở các chỗ gọi thì nên ưu tiên
 * `UserAvatar` -- cái này chỉ là thứ đúng đắn khi gọi trực tiếp nếu chẳng có URL avatar nào để mà dùng.
 */
@Composable
fun InitialsAvatar(
    userId: String,
    username: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    highlighted: Boolean = false,
) {
    val label = username?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val color = AVATAR_PALETTE[(userId.hashCode().mod(AVATAR_PALETTE.size))]

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .then(
                if (highlighted) Modifier.border(3.dp, Neutral100, CircleShape) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

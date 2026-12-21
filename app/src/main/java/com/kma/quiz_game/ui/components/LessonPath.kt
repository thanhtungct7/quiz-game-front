package com.kma.quiz_game.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kma.quiz_game.ui.components.battle.monsterArt
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Green600
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.ShapeFull

/**
 * [NEEDS_REVIEW]: quái đã bị hạ nhưng trận đó còn câu sai, nên bài chưa hoàn thành cho tới khi
 * người học sửa đúng hết các câu đó. Bài sau nó vẫn khoá.
 */
enum class LessonNodeStatus { LOCKED, ACTIVE, NEEDS_REVIEW, COMPLETE }

/**
 * Một cửa ải trên lộ trình.
 *
 * [monsterArtCode] đến từ `GET /battles/courses/{id}/monsters` -- một request cho cả bản đồ -- và
 * là null cho tới khi nó về, hoặc khi danh mục không có monster nào cho cửa ải này. Nút vẫn vẽ ra
 * trong trường hợp đó: một monster bị thiếu không bao giờ được làm người chơi mất đường vào một lesson.
 */
data class LessonPathItem(
    val id: String,
    val title: String,
    val status: LessonNodeStatus,
    val monsterArtCode: String? = null,
    val isBoss: Boolean = false,
    /** True khi monster của cửa ải này đã bị hạ ít nhất một lần. */
    val cleared: Boolean = false,
)

/** Lộ trình lesson hình zic-zắc: một chu kỳ 8 độ lệch ngang, so le trái/phải. */
private val CYCLE_OFFSETS_DP = listOf(0, 40, 64, 40, 0, -40, -64, -40)

@Composable
fun LessonPath(
    lessons: List<LessonPathItem>,
    onLessonClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        lessons.forEachIndexed { index, item ->
            val offsetX = CYCLE_OFFSETS_DP[index % CYCLE_OFFSETS_DP.size].dp
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .offset(x = offsetX),
            ) {
                LessonNode(
                    status = item.status,
                    onClick = { onLessonClick(item.id) },
                    monsterArtCode = item.monsterArtCode,
                    isBoss = item.isBoss,
                    cleared = item.cleared,
                )
            }
        }
    }
}

@Composable
fun LessonNode(
    status: LessonNodeStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    monsterArtCode: String? = null,
    isBoss: Boolean = false,
    cleared: Boolean = false,
) {
    val size = if (isBoss) 76.dp else 64.dp
    val interactionSource = remember { MutableInteractionSource() }
    // Monster ngồi trên một cái đĩa trơn có vành xanh chứ không phải trên nền xanh đặc: một số
    // hình vẽ vốn đã xanh (con slime là 🟢), và trên một cái đĩa xanh thì nó biến mất luôn.
    val showsMonster = status != LessonNodeStatus.LOCKED && monsterArtCode != null
    val beckons = status == LessonNodeStatus.ACTIVE || status == LessonNodeStatus.NEEDS_REVIEW
    val pulse = if (beckons) rememberPulse() else null
    val ringColor = if (status == LessonNodeStatus.NEEDS_REVIEW) Orange400 else Green500
    Box(contentAlignment = Alignment.TopCenter, modifier = modifier) {
        if (status == LessonNodeStatus.ACTIVE) {
            StartTooltip(modifier = Modifier.offset(y = (-28).dp))
        } else if (status == LessonNodeStatus.NEEDS_REVIEW) {
            StartTooltip(
                label = "SỬA LỖI",
                color = Orange400,
                modifier = Modifier.offset(y = (-28).dp),
            )
        }
        Box(
            modifier = Modifier
                .padding(top = if (beckons) 20.dp else 0.dp)
                .graphicsLayer {
                    val scale = pulse?.value ?: 1f
                    scaleX = scale
                    scaleY = scale
                }
                .size(size)
                .clip(ShapeFull)
                .background(if (showsMonster) MaterialTheme.colorScheme.surface else nodeBackground(status))
                // Bỏ qua chứ không vẽ ở 0.dp: một đường viền rộng bằng không vẫn tô ra một sợi chỉ.
                .then(
                    nodeBorderWidth(status, showsMonster).let { width ->
                        if (width > 0.dp) {
                            Modifier.border(
                                width = width,
                                color = when {
                                    showsMonster -> ringColor
                                    status == LessonNodeStatus.NEEDS_REVIEW -> Orange400.copy(alpha = 0.5f)
                                    else -> Green600.copy(alpha = 0.4f)
                                },
                                shape = CircleShape,
                            )
                        } else {
                            Modifier
                        }
                    },
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = status != LessonNodeStatus.LOCKED,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                // Một cửa ải bị khoá thì giữ cái ổ khoá của nó: cho thấy monster nào đang chờ sau
                // một cánh cửa người chơi còn chưa mở được thì chỉ là trêu ngươi.
                status == LessonNodeStatus.LOCKED ->
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "đã khoá",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )

                monsterArtCode != null -> Text(
                    text = monsterArt(monsterArtCode),
                    fontSize = if (isBoss) 34.sp else 28.sp,
                )

                status == LessonNodeStatus.COMPLETE ->
                    Icon(Icons.Filled.Check, contentDescription = "đã hoàn thành", tint = Color.White, modifier = Modifier.size(28.dp))

                status == LessonNodeStatus.NEEDS_REVIEW ->
                    Icon(Icons.Filled.Edit, contentDescription = "cần sửa lỗi", tint = Color.White, modifier = Modifier.size(28.dp))

                else ->
                    Icon(Icons.Filled.Star, contentDescription = "bắt đầu", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }

        // Một cửa ải mà monster đã gục thì giữ dấu tích của nó, vẽ chồng lên monster chứ không
        // phải vẽ thay cho nó.
        if (status == LessonNodeStatus.NEEDS_REVIEW && showsMonster) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = "cần sửa lỗi",
                tint = Color.White,
                modifier = Modifier
                    .offset(x = (-22).dp, y = 46.dp)
                    .size(20.dp)
                    .clip(ShapeFull)
                    .background(Orange400)
                    .padding(3.dp),
            )
        }
        if (cleared && status != LessonNodeStatus.LOCKED) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "đã hạ",
                tint = Color.White,
                modifier = Modifier
                    .offset(x = 22.dp, y = 26.dp)
                    .size(20.dp)
                    .clip(ShapeFull)
                    .background(Green600)
                    .padding(2.dp),
            )
        }
    }
}

/** Cửa ải đáng chơi kế tiếp thì phập phồng, nên nó đọc ra là cái đáng bấm mà không cần dán nhãn
 * lên mọi nút. */
@Composable
private fun rememberPulse(): State<Float> =
    rememberInfiniteTransition(label = "activeNode").animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "activeNodeScale",
    )

@Composable
private fun StartTooltip(
    modifier: Modifier = Modifier,
    label: String = "BẮT ĐẦU",
    color: Color = Color.Unspecified,
) {
    Box(
        modifier = modifier
            .clip(ShapeFull)
            .background(MaterialTheme.colorScheme.surface)
            .border(width = 2.dp, color = MaterialTheme.colorScheme.outline, shape = ShapeFull)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        // Dùng `primary` chứ không phải Green600: cái viên thuốc này giờ lấy nền từ theme, và cùng
        // một token đó phải đọc được trên cả theme sáng lẫn theme tối.
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.primary else color,
        )
    }
}

/**
 * Một cửa ải bị khoá thì đọc màu từ theme chứ không từ một màu xám sáng cố định.
 *
 * `Neutral200` là một màu xám *sáng*: trên lộ trình tối thì mọi nút bị khoá hoá ra lại là thứ sáng
 * nhất trên màn hình, trái ngược hoàn toàn với dáng vẻ của "bị khoá". Hai trạng thái đã mở thì giữ
 * màu xanh thương hiệu ở cả hai theme -- đó là dấu ấn của lộ trình, và nó đọc được trên nền nào
 * cũng vậy.
 */
@Composable
private fun nodeBackground(status: LessonNodeStatus): Color = when (status) {
    LessonNodeStatus.COMPLETE -> Green500
    LessonNodeStatus.ACTIVE -> Green500
    LessonNodeStatus.NEEDS_REVIEW -> Orange400
    LessonNodeStatus.LOCKED -> MaterialTheme.colorScheme.surfaceContainerHighest
}

private fun nodeBorderWidth(status: LessonNodeStatus, showsMonster: Boolean) = when {
    status == LessonNodeStatus.ACTIVE || status == LessonNodeStatus.NEEDS_REVIEW -> 4.dp
    status == LessonNodeStatus.COMPLETE && showsMonster -> 3.dp
    else -> 0.dp
}

@Preview(showBackground = true)
@Composable
private fun LessonPathPreview() {
    Quiz_gameTheme {
        LessonPath(
            lessons = listOf(
                LessonPathItem("1", "Lesson 1", LessonNodeStatus.COMPLETE, "SLIME", cleared = true),
                LessonPathItem("2", "Lesson 2", LessonNodeStatus.ACTIVE, "GOBLIN"),
                LessonPathItem("3", "Lesson 3", LessonNodeStatus.LOCKED, "DIRE_WOLF"),
                LessonPathItem("4", "Lesson 4", LessonNodeStatus.LOCKED, "DRAGON", isBoss = true),
            ),
            onLessonClick = {},
        )
    }
}

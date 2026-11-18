package com.kma.quiz_game.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral050
import com.kma.quiz_game.ui.theme.Neutral100
import com.kma.quiz_game.ui.theme.Neutral200
import com.kma.quiz_game.ui.theme.Neutral700
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ShapeXl

/** Một từ của challenge ORDER: một id ổn định (thứ được nộp lên) và chính cái từ đó. */
data class WordTile(val id: String, val text: String)

/**
 * Mặt trả lời của dạng xếp từ ("ghép câu").
 *
 * Hai vùng: câu đang được dựng ở trên, và kho các từ chưa dùng ở dưới. Bấm một từ trong kho là
 * thêm nó vào cuối câu; bấm một từ trong câu là gửi nó về lại kho.
 *
 * Một từ đã dùng thì không bị bỏ khỏi kho -- nó được để nguyên tại chỗ dưới dạng một ô trống. Bỏ
 * nó đi sẽ làm mọi từ sau nó chảy lại, ngay dưới một ngón tay đang trên đường tới từ kế tiếp, và
 * sẽ làm cái kho đổi hình ở mỗi một cú bấm.
 *
 * @param placedIds câu dựng được tới giờ, theo thứ tự; mọi id đều phải là một trong [tiles].
 * @param status tô màu câu đã dựng xong khi câu trả lời đã được kiểm; khi còn là
 *   [SentenceStatus.OPEN] thì cái mặt này còn tương tác được.
 */
@Composable
fun SentenceBuilder(
    tiles: List<WordTile>,
    placedIds: List<String>,
    status: SentenceStatus,
    onPlace: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tilesById = remember(tiles) { tiles.associateBy(WordTile::id) }
    val enabled = status == SentenceStatus.OPEN

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 96.dp)
                .clip(ShapeXl)
                .background(Neutral050)
                .border(width = 2.dp, color = borderFor(status), shape = ShapeXl)
                .padding(12.dp),
        ) {
            if (placedIds.isEmpty()) {
                Text(
                    text = "Chạm vào các từ bên dưới để ghép thành câu",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Neutral200,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    placedIds.forEach { id ->
                        val tile = tilesById[id] ?: return@forEach
                        WordChip(
                            text = tile.text,
                            contentColor = contentFor(status),
                            borderColor = borderFor(status),
                            enabled = enabled,
                            onClick = { onRemove(id) },
                        )
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tiles.forEach { tile ->
                val used = tile.id in placedIds
                // Từ đã dùng thì giữ ô của nó -- vô hình, nhưng vẫn được đo -- nên cái kho không
                // bao giờ chảy lại giữa lúc đang trả lời.
                Box {
                    WordChip(
                        text = tile.text,
                        contentColor = Neutral700,
                        borderColor = Neutral200,
                        enabled = enabled && !used,
                        onClick = { onPlace(tile.id) },
                        modifier = if (used) Modifier.alpha(0f) else Modifier,
                    )
                    if (used) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(ShapeXl)
                                .background(Neutral100),
                        )
                    }
                }
            }
        }
    }
}

/** Câu đã dựng nên đọc ra thế nào: vẫn đang được trả lời, hay đã được chấm. */
enum class SentenceStatus { OPEN, CORRECT, WRONG }

private fun borderFor(status: SentenceStatus): Color = when (status) {
    SentenceStatus.OPEN -> Neutral200
    SentenceStatus.CORRECT -> Green500
    SentenceStatus.WRONG -> Rose500
}

private fun contentFor(status: SentenceStatus): Color = when (status) {
    SentenceStatus.OPEN -> Neutral700
    SentenceStatus.CORRECT -> Green500
    SentenceStatus.WRONG -> Rose500
}

@Composable
private fun WordChip(
    text: String,
    contentColor: Color,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(ShapeXl)
            .background(Color.White)
            .border(width = 2.dp, color = borderColor, shape = ShapeXl)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium, color = contentColor)
    }
}

@Preview(showBackground = true)
@Composable
private fun SentenceBuilderPreview() {
    val tiles = listOf(
        WordTile("1", "ngủ"),
        WordTile("2", "Tôi"),
        WordTile("3", "đi"),
        WordTile("4", "phải"),
    )
    Quiz_gameTheme {
        SentenceBuilder(
            tiles = tiles,
            placedIds = listOf("2", "4"),
            status = SentenceStatus.OPEN,
            onPlace = {},
            onRemove = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

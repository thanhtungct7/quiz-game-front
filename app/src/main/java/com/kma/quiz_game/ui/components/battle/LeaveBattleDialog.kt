package com.kma.quiz_game.ui.components.battle

import androidx.compose.runtime.Composable
import com.kma.quiz_game.R
import com.kma.quiz_game.ui.components.BaseMascotDialog
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant

/**
 * Xác nhận việc bỏ đi khỏi một battle trong bài học.
 *
 * Tách khỏi [com.kma.quiz_game.ui.components.duo.ForfeitDialog] vì mức đặt cược thì trái ngược:
 * bỏ dở một match duo bị tính là một lần thua và mất rating, còn bỏ dở một battle thì chỉ mất
 * chính cái battle đó. Phần chữ nói thẳng điều đó ra -- những câu trả lời đã đưa ra vẫn giữ phần
 * tiến độ chúng kiếm được, mà một người chơi nghĩ khác đi sẽ cày lại một lesson họ vốn đã xong.
 */
@Composable
fun LeaveBattleDialog(
    onDismiss: () -> Unit,
    onConfirmLeave: () -> Unit,
) {
    BaseMascotDialog(
        mascotRes = R.drawable.mascot_sad,
        title = "Bỏ trận?",
        description = "Bạn sẽ mất tiến trình của trận này và không nhận thưởng. Những câu đã trả " +
            "lời vẫn được ghi vào bài học.",
        onDismiss = onDismiss,
        actions = {
            DuoButton(text = "Đánh tiếp", onClick = onDismiss, variant = DuoButtonVariant.Primary)
            DuoButton(text = "Bỏ trận", onClick = onConfirmLeave, variant = DuoButtonVariant.DangerOutline)
        },
    )
}

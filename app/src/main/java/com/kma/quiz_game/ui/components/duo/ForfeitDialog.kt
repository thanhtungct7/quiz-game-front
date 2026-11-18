package com.kma.quiz_game.ui.components.duo

import androidx.compose.runtime.Composable
import com.kma.quiz_game.R
import com.kma.quiz_game.ui.components.BaseMascotDialog
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant

/**
 * Xác nhận việc bỏ đi khỏi một match đang diễn ra.
 *
 * Tách khỏi [com.kma.quiz_game.ui.components.ExitDialog] vì mức đặt cược thì khác: bỏ dở một
 * lesson thì chẳng mất gì, còn server tính một match bỏ dở là một lần thua và lấy Elo cho điều đó
 * bất kể tỷ số lúc ấy là bao nhiêu.
 */
@Composable
fun ForfeitDialog(
    onDismiss: () -> Unit,
    onConfirmForfeit: () -> Unit,
) {
    BaseMascotDialog(
        mascotRes = R.drawable.mascot_sad,
        title = "Bỏ trận?",
        description = "Rời trận giữa chừng sẽ bị xử thua và trừ điểm xếp hạng, dù bạn đang " +
            "dẫn trước đi nữa.",
        onDismiss = onDismiss,
        actions = {
            DuoButton(text = "Chơi tiếp", onClick = onDismiss, variant = DuoButtonVariant.Primary)
            DuoButton(text = "Bỏ trận", onClick = onConfirmForfeit, variant = DuoButtonVariant.DangerOutline)
        },
    )
}

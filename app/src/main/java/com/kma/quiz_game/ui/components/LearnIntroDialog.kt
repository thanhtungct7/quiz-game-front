package com.kma.quiz_game.ui.components

import androidx.compose.runtime.Composable
import com.kma.quiz_game.R

/**
 * Lời giải thích một lần cho dải chip phía trên lộ trình học.
 *
 * Nó tồn tại vì chẳng có gì khác trên màn hình nói ⚡, 🔥 hay A1 nghĩa là gì, mà cả ba đều bị tiêu
 * hoặc được kiếm bởi chính các lựa chọn của người học -- một người chơi không biết rằng một lesson
 * làm đầy lại năng lượng sẽ cứ xếp hàng đấu duo cho tới khi hết, rồi đọc điều đó thành app bị lỗi.
 *
 * Cố ý là một modal chứ không phải một tour: cái dải đó có bốn chip, và một lớp phủ nhiều bước sẽ
 * tốn nhiều chú ý hơn cả thứ nó giải thích. Nó được hiện một lần cho mỗi bản cài (xem
 * `SettingsStore.hasSeenLearnIntro`) và đóng nó là đường ra duy nhất, nên nó không bao giờ có thể
 * đứng giữa một người học quay lại và lesson đầu tiên của họ.
 */
@Composable
fun LearnIntroDialog(onDismiss: () -> Unit) {
    BaseMascotDialog(
        mascotRes = R.drawable.mascot,
        title = "Ba thứ trên đầu màn hình",
        description = "⚡ Lượt chơi — mỗi trận Đấu tốn 1 lượt. Lượt tự hồi 1 điểm mỗi 30 phút, " +
            "nhưng học xong một bài được thẳng 2 lượt.\n\n" +
            "🔥 Chuỗi ngày — học ít nhất một bài mỗi ngày thì chuỗi tăng. Chuỗi càng dài, bạn " +
            "vào trận với càng nhiều máu.\n\n" +
            "A1 và Lv — bậc năng lực theo chuẩn CEFR và cấp độ của bạn. Cấp lên bằng EXP, còn " +
            "bậc thì phải thi đỗ bài kiểm tra cuối chặng mới được công nhận.",
        onDismiss = onDismiss,
        actions = {
            DuoButton(text = "Bắt đầu học", onClick = onDismiss)
        },
    )
}

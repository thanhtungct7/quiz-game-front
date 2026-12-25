package com.kma.quiz_game.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kma.quiz_game.R
import com.kma.quiz_game.ui.theme.ShapeXxl
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * Lời giải thích một lần cho các chip phía trên lộ trình học.
 * Căn lề trái theo 3 hàng có icon tròn để dễ quét nhanh hơn một đoạn chữ căn giữa.
 */
@Composable
fun LearnIntroDialog(onDismiss: () -> Unit) {
    val ext = MaterialTheme.extendedColors
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = ShapeXxl, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.mascot),
                    contentDescription = null,
                    modifier = Modifier.size(92.dp),
                )
                Text(
                    text = "Các chỉ số trên đầu màn hình",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IntroRow(
                        icon = Icons.Rounded.Bolt,
                        tint = ext.info,
                        container = ext.infoContainer,
                        title = "Lượt chơi",
                        body = "Mỗi trận Đấu tốn 1 lượt. Tự hồi 1 lượt mỗi 30 phút, học xong 1 bài được thưởng 2 lượt.",
                    )
                    IntroRow(
                        icon = Icons.Rounded.LocalFireDepartment,
                        tint = ext.warning,
                        container = ext.warningContainer,
                        title = "Chuỗi ngày",
                        body = "Học ít nhất 1 bài mỗi ngày để giữ lửa. Chuỗi càng dài, vào trận càng nhiều máu.",
                    )
                    IntroRow(
                        icon = Icons.Rounded.MilitaryTech,
                        tint = ext.success,
                        container = ext.successContainer,
                        title = "Bậc A1 và cấp Lv",
                        body = "Cấp lên bằng EXP, còn bậc CEFR cần vượt bài kiểm tra cuối chặng để công nhận.",
                    )
                }
                DuoButton(
                    text = "Bắt đầu học",
                    onClick = onDismiss,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun IntroRow(
    icon: ImageVector,
    tint: Color,
    container: Color,
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

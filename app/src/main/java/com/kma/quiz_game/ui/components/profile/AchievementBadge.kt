package com.kma.quiz_game.ui.components.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.data.remote.dto.AchievementCategory
import com.kma.quiz_game.data.remote.dto.AchievementDto
import com.kma.quiz_game.data.remote.dto.AchievementProgressDto
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.Sky500

/**
 * Một badge đã đạt, theo cách tab tổng quan của card danh tính hiện nó ra.
 *
 * Hình vẽ được chọn theo `icon_code` chứ không theo `code`, và đó là thứ cho phép server thêm một
 * thành tích mà không cần app ra bản mới trước: một code mới mà danh mục mọc thêm sẽ rơi xuống
 * ngôi sao dự phòng và vẫn đọc ra là một badge. Cùng cái luật mà đấu trường áp cho `art_code` của
 * một monster.
 */
@Composable
fun AchievementBadge(
    achievement: AchievementDto,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val accent = categoryColor(achievement.category)
    Column(
        modifier = modifier.width(size + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.15f))
                .border(width = 2.dp, color = accent.copy(alpha = 0.55f), shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = achievementIcon(achievement.iconCode),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(size / 2),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = achievement.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Một badge trên giá, đã đạt hay chưa.
 *
 * Một badge chưa đạt thì vẽ xám kèm thanh tiến độ của nó chứ không ẩn đi, vì cái thanh đó là thứ
 * duy nhất trên màn hình này nói nên làm gì tiếp. Thành tích ẩn thì không bao giờ tới được client
 * cho tới khi được mở, nên ở đây không có gì làm lộ cái nào cả.
 */
@Composable
fun AchievementProgressRow(item: AchievementProgressDto, modifier: Modifier = Modifier) {
    val catColor = categoryColor(item.category)
    val iconTint = if (item.unlocked) catColor else MaterialTheme.colorScheme.onSurfaceVariant
    val iconBg = if (item.unlocked) {
        catColor.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val cardBorder = if (item.unlocked) {
        catColor.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (item.unlocked) catColor.copy(alpha = 0.07f)
                else MaterialTheme.colorScheme.surface,
            )
            .border(
                width = if (item.unlocked) 1.5.dp else 1.dp,
                color = cardBorder,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = achievementIcon(item.iconCode),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (item.unlocked) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.unlocked) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.fraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(catColor.copy(alpha = 0.85f)),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${item.current}/${item.threshold}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Mười `icon_code` trong `services/game/catalog.py`, và một ngôi sao cho bất cứ cái nào nó mọc thêm về sau. */
fun achievementIcon(iconCode: String): ImageVector = when (iconCode.uppercase()) {
    "LEVEL" -> Icons.Filled.MilitaryTech
    "CROWN" -> Icons.Filled.WorkspacePremium
    "FLAME" -> Icons.Filled.LocalFireDepartment
    "BOOK" -> Icons.Filled.MenuBook
    "TARGET" -> Icons.Filled.GpsFixed
    "PATH" -> Icons.Filled.Route
    "SWORD" -> Icons.Filled.SportsMartialArts
    "TROPHY" -> Icons.Filled.EmojiEvents
    "BOLT" -> Icons.Filled.Bolt
    "SKULL" -> Icons.Filled.Pets
    else -> Icons.Filled.Star
}

/** Bốn nhóm của `models/game/achievement.py`, khớp màu với những màn hình chúng đến từ đó: học tập
 * xanh lá, bảng xếp hạng đỏ, monster tím, lên cấp xanh dương. */
fun categoryColor(category: String): Color = when (category.uppercase()) {
    AchievementCategory.PROGRESSION -> Sky500
    AchievementCategory.LEARNING -> Green500
    AchievementCategory.PVP -> Rose500
    AchievementCategory.PVE -> Indigo500
    else -> Neutral500
}

fun categoryLabel(category: String): String = when (category.uppercase()) {
    AchievementCategory.PROGRESSION -> "Thăng tiến"
    AchievementCategory.LEARNING -> "Học tập"
    AchievementCategory.PVP -> "Đấu trường"
    AchievementCategory.PVE -> "Săn quái"
    else -> category
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun AchievementPreview() {
    Quiz_gameTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AchievementBadge(AchievementDto("STREAK_7", "Trọn một tuần", "", "LEARNING", "FLAME"))
                AchievementBadge(AchievementDto("PVP_WINS_10", "Tay đấu", "", "PVP", "SWORD"))
                AchievementBadge(AchievementDto("LEVEL_20", "Lão luyện", "", "PROGRESSION", "LEVEL"))
            }
            AchievementProgressRow(
                AchievementProgressDto(
                    code = "LEVEL_50",
                    name = "Bậc thầy",
                    description = "Đạt cấp 50.",
                    category = "PROGRESSION",
                    iconCode = "CROWN",
                    threshold = 50,
                    current = 34,
                ),
            )
        }
    }
}

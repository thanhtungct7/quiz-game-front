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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.data.remote.dto.CombatStatsDto
import com.kma.quiz_game.data.remote.dto.LearningStatsDto
import com.kma.quiz_game.data.remote.dto.PublicProfileDto
import com.kma.quiz_game.data.remote.dto.PvpStatsDto
import com.kma.quiz_game.ui.components.UserAvatar
import com.kma.quiz_game.ui.components.game.TierBadge
import com.kma.quiz_game.ui.components.game.tierStyle
import com.kma.quiz_game.ui.screens.profile.CombatStat
import com.kma.quiz_game.ui.theme.Neutral400
import com.kma.quiz_game.ui.theme.Neutral800
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Quiz_gameTheme
import com.kma.quiz_game.ui.theme.Sky500

/**
 * Cái card trên cùng của profile: người chơi là ai, và họ bước vào một trận đấu với những gì.
 *
 * Một card tối trong một app vốn sáng màu, mà đó chính là chủ ý -- nó là mặt duy nhất ở đây *là
 * một thứ người chơi sở hữu* chứ không phải một trang viết về họ, và cái đấu trường mà nó vay nhân
 * vật cùng bảng màu từ đó cũng tối.
 *
 * Mọi thứ mà module nhân vật chưa ra thì vắng mặt chứ không giả lập. Không có danh hiệu giữ tạm,
 * không có ô khung rỗng và không có màn khoe skin bị khoá: hôm nay server trả null cho những
 * trường đó, và một card vẽ ra một cái ô cho từng cái sẽ là quảng cáo những tính năng không tồn
 * tại. Thay vào đó, chính những gì đã kiếm được mới quyết định dáng vẻ -- bậc rank tô màu vành
 * avatar và bậc CEFR thắp sáng cái sân khấu.
 */
@Composable
fun RpgIdentityCard(
    profile: PublicProfileDto,
    modifier: Modifier = Modifier,
    /** Bấm vào một cái thanh. Vắng mặt trên card của người chơi khác: bản chi tiết là chuyện riêng. */
    onOpenBreakdown: ((CombatStat) -> Unit)? = null,
    // Giảm từ 190dp: với ba thanh chỉ số đã co lại thành một dòng chip, cái card không còn được
    // phép ăn hết nửa cái profile nữa -- các con số học tập bên dưới nó mới là thứ đi trước.
    portraitHeight: Dp = 112.dp,
) {
    val glow = heroGlowFor(profile.skinCode, profile.cefr)
    val ring = tierStyle(profile.pvp.tier).color

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CARD_SHAPE)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Neutral800,
                        // Một chút màu của riêng người chơi ở nửa dưới, để card của hai người chơi
                        // không phải cùng một phiến xám.
                        lerpToward(Neutral800, glow, 0.22f),
                    ),
                ),
            )
            .border(width = 1.dp, color = glow.copy(alpha = 0.35f), shape = CARD_SHAPE)
            .padding(14.dp),
    ) {
        IdentityHeader(profile = profile, ring = ring)

        Spacer(Modifier.height(6.dp))
        HeroPortrait(
            modifier = Modifier
                .fillMaxWidth()
                .height(portraitHeight),
            glow = glow,
            skinCode = profile.skinCode,
            classCode = profile.classCode,
        )

        Spacer(Modifier.height(6.dp))
        CombatStatSummary(
            combat = profile.combat,
            // Card của một người chơi khác hiện đúng ba con số đó và đơn giản là không phản ứng
            // với một cú bấm -- phần build chi tiết đứng sau chúng là chuyện của chủ tài khoản.
            onOpenBreakdown = { stat -> onOpenBreakdown?.invoke(stat) },
        )
        if (profile.combat.mana > 0) {
            Spacer(Modifier.height(10.dp))
            ManaChip(mana = profile.combat.mana)
        }
    }
}

/** Avatar trong cái vành của nó, tên, danh hiệu, và hai badge nói người chơi đã đi được bao xa. */
@Composable
private fun IdentityHeader(profile: PublicProfileDto, ring: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvatarInFrame(profile = profile, ring = ring)
        Spacer(Modifier.size(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.username ?: "Người chơi",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Vắng mặt cho tới khi module nhân vật trang bị được một cái. Xem comment của class.
            profile.title?.takeIf { it.isNotBlank() }?.let { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Orange400,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LevelBadge(level = profile.level)
                CefrBadge(cefr = profile.cefr, compact = true)
                TierBadge(tier = profile.pvp.tier, compact = true)
            }
        }
    }
}

/**
 * Avatar, viền quanh bằng màu rank của người chơi.
 *
 * Đây chính là cái ô "khung" mà bản đặc tả đòi, lấp bằng thứ duy nhất mà tài khoản thực sự mang
 * theo tới hôm nay. Khi module nhân vật ra những cái khung thật thì nó thay cho cái vành ở đây và
 * không thứ gì khác trên card phải dịch đi.
 */
@Composable
private fun AvatarInFrame(profile: PublicProfileDto, ring: Color) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(AVATAR_SIZE + FRAME_WIDTH * 2)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(ring, ring.copy(alpha = 0.25f), ring, ring.copy(alpha = 0.25f), ring),
                    ),
                ),
        )
        UserAvatar(
            userId = profile.id,
            username = profile.username,
            avatarUrl = profile.avatarUrl,
            size = AVATAR_SIZE,
        )
    }
}

@Composable
private fun LevelBadge(level: Int) {
    Text(
        text = "Lv.$level",
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Sky500)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/**
 * Thứ thắp sáng cái sân khấu mà nhân vật đứng trên đó.
 *
 * Skin đang mặc quyết định nó, còn bậc CEFR quyết định nó khi không mặc skin nào -- cái bậc đó là
 * thứ duy nhất trên card mà người chơi kiếm được một cách rõ ràng bằng việc học, mà đó chính là lý
 * do app này tồn tại. Dùng lại [cefrStyle] cho nhánh dự phòng đó nghĩa là vầng sáng, badge bậc và
 * thanh level không thể trôi thành ba ý kiến khác nhau về chuyện B1 trông như thế nào.
 *
 * Chỉ có một `hero.png`, nên một skin không đổi được sprite -- vầng sáng là toàn bộ những gì nó
 * mua được. Vì thế mọi code mà shop bán ra đều cần một màu ở đây: thiếu một cái là nó rơi xuống
 * nhánh CEFR, và người chơi đã trả vàng cho một nhân vật trông y như cũ.
 */
fun heroGlowFor(skinCode: String?, cefr: String): Color = when (skinCode?.uppercase()) {
    null, "" -> cefrStyle(cefr).color
    "SKIN_ROOKIE" -> Neutral400
    "SKIN_SCHOLAR" -> Sky500
    "SKIN_OFFICE" -> Color(0xFF1F9E86)
    "SKIN_NIGHT" -> Color(0xFF7C5CFF)
    "SKIN_ORATOR" -> Color(0xFFE2568D)
    "SKIN_LAUREATE" -> Orange400
    else -> cefrStyle(cefr).color
}

/** Pha trộn theo đường thẳng, để gradient của card mang được một chút sắc của vầng sáng mà không
 * cần cả một hệ màu chỉ cho một cái nền. */
private fun lerpToward(from: Color, to: Color, amount: Float): Color = Color(
    red = from.red + (to.red - from.red) * amount,
    green = from.green + (to.green - from.green) * amount,
    blue = from.blue + (to.blue - from.blue) * amount,
    alpha = from.alpha,
)

private val CARD_SHAPE = RoundedCornerShape(24.dp)
private val AVATAR_SIZE = 56.dp
private val FRAME_WIDTH = 3.dp

@Preview(showBackground = true, heightDp = 520)
@Composable
private fun RpgIdentityCardPreview() {
    val card = PublicProfileDto(
        id = "user-1",
        username = "Tùng",
        bio = "Đang cày B2.",
        level = 34,
        cefr = "B1",
        toeicEstimate = 620,
        dayStreak = 12,
        bestDayStreak = 40,
        pvp = PvpStatsDto(rating = 1420, tier = "GOLD", matchesPlayed = 30, wins = 19, losses = 9, draws = 2, winRate = 63.3),
        learning = LearningStatsDto(420, 355, 610, 58.2),
        combat = CombatStatsDto(hp = 118, atk = 27, defence = 6, mana = 14, damagePermille = 1350),
    )
    Quiz_gameTheme {
        Box(Modifier.padding(16.dp)) { RpgIdentityCard(profile = card) }
    }
}

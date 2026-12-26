package com.kma.quiz_game.ui.screens.duo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.random.Random
import com.kma.quiz_game.R
import com.kma.quiz_game.data.remote.dto.DuoMatchEndReason
import com.kma.quiz_game.data.remote.dto.MatchFinishedDto
import com.kma.quiz_game.data.remote.dto.MatchOutcome
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.duo.RatingDeltaBadge
import com.kma.quiz_game.ui.components.game.ExpReward
import com.kma.quiz_game.ui.components.game.GoldReward
import com.kma.quiz_game.ui.components.game.HpBar
import com.kma.quiz_game.ui.components.game.LootReward
import com.kma.quiz_game.ui.components.game.QuestToast
import com.kma.quiz_game.ui.components.game.QuestsCompletedCard
import com.kma.quiz_game.ui.components.game.RewardCard
import com.kma.quiz_game.ui.components.game.RewardRow
import com.kma.quiz_game.ui.components.game.SeasonReward
import com.kma.quiz_game.ui.components.game.StreakReward
import com.kma.quiz_game.ui.components.game.TierBadge
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.Sky500
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * Match đã kết thúc ra sao, và nó đã trả những gì.
 *
 * Thứ tự là có chủ ý và khớp với cách một match thực sự được kết toán: điều gì đã xảy ra (kết cục
 * và máu), rồi nó được tính điểm thế nào, rồi nó đã dịch được những gì -- rating, kinh nghiệm,
 * vàng, hòm, mùa giải, chuỗi ngày, năng lượng. Rating đứng đầu trong các phần thưởng vì nó là thứ
 * duy nhất mà một đối thủ cũng cảm nhận được.
 */
@Composable
fun DuoResultScreen(
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit,
    onOpenQuests: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: DuoResultViewModel = viewModel(factory = rememberAppViewModelFactory())
    val result by viewModel.result.collectAsState()

    val finished = result
    if (finished == null) {
        // Không có gì để hiện (một lần khởi động lạnh vào thẳng route này) -- đưa người chơi về phòng chờ.
        DuoButton(text = "Về sảnh", onClick = onBackToLobby, modifier = modifier.padding(24.dp))
        return
    }

    val won = finished.result == MatchOutcome.WIN
    val ext = MaterialTheme.extendedColors
    val glowPrimary = when (finished.result) {
        MatchOutcome.WIN -> ext.success.copy(alpha = 0.24f)
        MatchOutcome.LOSE -> ext.error.copy(alpha = 0.20f)
        MatchOutcome.DRAW -> ext.info.copy(alpha = 0.18f)
    }
    val glowSecondary = when (finished.result) {
        MatchOutcome.WIN -> ext.warning.copy(alpha = 0.16f)
        MatchOutcome.LOSE -> ext.premium.copy(alpha = 0.14f)
        MatchOutcome.DRAW -> ext.premium.copy(alpha = 0.12f)
    }
    val confettiProgress = remember { Animatable(if (won) 0f else 1f) }
    val confettiPieces = remember(won) {
        if (!won) emptyList()
        else {
            val palette = listOf(Green500, Orange400, Sky500, Indigo500, Rose500)
            List(30) {
                Triple(
                    Offset(Random.nextFloat(), Random.nextFloat() * 0.35f - 0.15f),
                    Pair(Random.nextFloat() * 0.18f - 0.09f, 0.5f + Random.nextFloat() * 0.5f),
                    palette[it % palette.size],
                )
            }
        }
    }
    LaunchedEffect(won) {
        if (won) confettiProgress.animateTo(1f, tween(durationMillis = 1_600, easing = LinearEasing))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val c1 = Offset(size.width * 0.5f, size.height * 0.16f)
                val r1 = size.minDimension * 0.78f
                val b1 = Brush.radialGradient(listOf(glowPrimary, Color.Transparent), center = c1, radius = r1)
                val c2 = Offset(size.width * 0.85f, size.height * 0.06f)
                val r2 = size.minDimension * 0.55f
                val b2 = Brush.radialGradient(listOf(glowSecondary, Color.Transparent), center = c2, radius = r2)
                onDrawBehind {
                    drawCircle(brush = b1, radius = r1, center = c1)
                    drawCircle(brush = b2, radius = r2, center = c2)
                    val t = confettiProgress.value
                    if (t < 1f) {
                        val sz = Size(7.dp.toPx(), 11.dp.toPx())
                        confettiPieces.forEachIndexed { i, (origin, vel, color) ->
                            val x = (origin.x + vel.first * t) * size.width
                            val y = (origin.y + vel.second * t * 1.15f) * size.height
                            rotate(degrees = (i * 47f + t * 360f), pivot = Offset(x, y)) {
                                drawRect(color = color.copy(alpha = (1f - t) * 0.9f), topLeft = Offset(x, y), size = sz)
                            }
                        }
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(136.dp)
                    .background(glowPrimary.copy(alpha = 0.22f), CircleShape)
                    .border(2.dp, glowPrimary.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(
                        if (finished.result == MatchOutcome.LOSE) R.drawable.slime_grad_sad else R.drawable.slime_grad_happy,
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(110.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = finished.title(),
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = finished.result.color(),
            )
            finished.endReason.note()?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(20.dp))
            HealthBoard(finished)

            Spacer(Modifier.height(16.dp))
            ScoreBoard(finished)

            Spacer(Modifier.height(16.dp))
            RatingPanel(finished)

            Spacer(Modifier.height(16.dp))
            RewardCard {
                finished.exp?.let { exp ->
                    ExpReward(
                        delta = exp.delta,
                        levelBefore = exp.levelBefore,
                        levelAfter = exp.levelAfter,
                        leveledUp = exp.leveledUp,
                    )
                }
                finished.gold?.let { gold -> GoldReward(delta = gold.delta) }
                finished.streak?.let { streak ->
                    StreakReward(dayStreak = streak.dayStreak, extended = streak.extended)
                }
                // Năng lượng bị match tiêu đi, nên phần còn lại là phần mà phòng chờ sẽ mời ở lần tới.
                finished.energyLeft?.let { left -> RewardRow("Lượt còn lại", "$left", Orange400) }
            }

            finished.season?.let { season ->
                Spacer(Modifier.height(12.dp))
                RewardCard {
                    SeasonReward(
                        seasonCode = season.seasonCode,
                        ratingBefore = season.ratingBefore,
                        ratingAfter = season.ratingAfter,
                        tierAfter = season.tierAfter,
                        promoted = season.promoted,
                    )
                }
            }

            finished.loot?.let { loot ->
                Spacer(Modifier.height(12.dp))
                LootReward(name = loot.name, rarity = loot.rarity)
            }

            if (finished.questsCompleted.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                QuestsCompletedCard(finished.questsCompleted, onOpenQuests = onOpenQuests)
            }

            Spacer(Modifier.height(24.dp))
            DuoButton(
                text = "Đấu tiếp",
                onClick = {
                    viewModel.playAgain()
                    onPlayAgain()
                },
                variant = DuoButtonVariant.Primary,
            )
            Spacer(Modifier.height(12.dp))
            DuoButton(
                text = "Về sảnh",
                onClick = {
                    viewModel.acknowledge()
                    onBackToLobby()
                },
                variant = DuoButtonVariant.Outline,
            )
        }
        // Phủ lên phần nội dung, để khoảnh khắc đó được thấy trước khi người học cuộn xuống tới card.
        QuestToast(quests = finished.questsCompleted, modifier = Modifier.align(Alignment.TopCenter))
    }
}

/**
 * Lượng máu còn lại ở cả hai phía.
 *
 * Đứng đầu trong các bảng vì máu chính là thứ match được phân định theo: một cú hạ đối thủ là kết
 * thúc thẳng, và mọi trường hợp bằng điểm đều được phân định bằng máu trước khi nó nhìn tới điểm.
 */
@Composable
private fun HealthBoard(finished: MatchFinishedDto) {
    val total = maxOf(finished.yourHpLeft, finished.opponentHpLeft, 1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HealthRow("Máu của bạn", finished.yourHpLeft, finished.yourHpLeft.toFloat() / total, Green500)
        HealthRow("Máu đối thủ", finished.opponentHpLeft, finished.opponentHpLeft.toFloat() / total, Sky500)
    }
}

@Composable
private fun HealthRow(label: String, hp: Int, fraction: Float, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "$hp",
                style = MaterialTheme.typography.titleMedium,
                color = color,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(4.dp))
        HpBar(fraction = fraction, color = color)
    }
}

@Composable
private fun ScoreBoard(finished: MatchFinishedDto) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(20.dp),
    ) {
        ScoreRow("Điểm", "${finished.yourScore}", "${finished.opponentScore}")
        Spacer(Modifier.height(8.dp))
        ScoreRow(
            // Mỗi phía thực sự giải xong bao nhiêu phần bộ câu hỏi. Một người chơi chỉ giải xong
            // một câu khi trả lời đúng, nên đây là cuộc đua ở trạng thái lúc nó kết thúc.
            label = "Đã xong",
            mine = "${finished.yourCorrect}/${finished.deckSize}",
            theirs = "${finished.opponentCorrect}/${finished.deckSize}",
        )
        Spacer(Modifier.height(8.dp))
        ScoreRow("Thời lượng", "${finished.durationSeconds}s", "")
    }
}

@Composable
private fun ScoreRow(label: String, mine: String, theirs: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(text = mine, style = MaterialTheme.typography.titleMedium, color = Green500, fontWeight = FontWeight.Bold)
        if (theirs.isNotEmpty()) {
            Text(text = "  vs  ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = theirs, style = MaterialTheme.typography.titleMedium, color = Sky500, fontWeight = FontWeight.Bold)
        }
    }
}

/** Elo là tổng không ở K=32, nên con số ở đây đúng bằng những gì đối thủ mất hay được. */
@Composable
private fun RatingPanel(finished: MatchFinishedDto) {
    val animatedRating by animateIntAsState(targetValue = finished.rating.after, label = "rating")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "Điểm xếp hạng", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "${finished.rating.before}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = "→", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "$animatedRating",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            RatingDeltaBadge(finished.rating.delta)
        }
        finished.season?.let { season ->
            Spacer(Modifier.height(8.dp))
            TierBadge(tier = season.tierAfter)
        }
    }
}

/** Một cú hạ đối thủ là một kiểu thắng khác và xứng đáng có một từ riêng. */
private fun MatchFinishedDto.title(): String = when {
    result == MatchOutcome.WIN && endReason == DuoMatchEndReason.KNOCKOUT -> "Hạ gục!"
    result == MatchOutcome.LOSE && endReason == DuoMatchEndReason.KNOCKOUT -> "Bị hạ gục"
    result == MatchOutcome.WIN -> "Chiến thắng!"
    result == MatchOutcome.LOSE -> "Thua rồi"
    else -> "Hoà"
}

@Composable
private fun MatchOutcome.color(): Color = when (this) {
    MatchOutcome.WIN -> Green500
    MatchOutcome.LOSE -> Rose500
    MatchOutcome.DRAW -> MaterialTheme.colorScheme.onSurface
}

/**
 * Match đã kết thúc ra sao, trong một câu.
 *
 * COMPLETED thuộc về engine lock-step và chỉ có thể xuất hiện ở một dòng cũ trong lịch sử; giờ
 * chẳng còn gì kết thúc theo lối đó.
 */
private fun DuoMatchEndReason.note(): String? = when (this) {
    DuoMatchEndReason.COMPLETED -> null
    DuoMatchEndReason.OPPONENT_LEFT -> "Đối thủ đã bỏ trận."
    DuoMatchEndReason.OPPONENT_TIMEOUT -> "Đối thủ mất kết nối quá lâu."
    DuoMatchEndReason.CANCELLED -> "Trận bị huỷ."
    // Bản thân cú đánh thì đã được hiện ra trong đấu trường ngay lúc nó giáng xuống.
    DuoMatchEndReason.KNOCKOUT -> "Một bên đã hết máu — trận kết thúc ngay tại đòn đó."
    DuoMatchEndReason.DECK_CLEARED -> "Có người trả lời đúng hết cả bộ câu hỏi trước."
    DuoMatchEndReason.TIME_UP -> "Hết giờ — ai còn nhiều máu hơn thì thắng."
}

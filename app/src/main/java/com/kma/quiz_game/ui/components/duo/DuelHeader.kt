package com.kma.quiz_game.ui.components.duo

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.data.remote.dto.DuoPlayerDto
import com.kma.quiz_game.ui.components.UserAvatar
import com.kma.quiz_game.ui.screens.battle.BattleHpBar
import com.kma.quiz_game.ui.screens.battle.BattleTheme

/**
 * Hai đấu sĩ, máu của họ, và mỗi người còn nợ bao nhiêu phần bộ câu hỏi của mình.
 *
 * Bộ đếm câu hỏi là con số thay cho cái nhãn vòng đấu cũ, và chính việc đổi trọng tâm đó mới là
 * điều đáng nói: chẳng còn vòng đấu chung nào để mà đang ở trong nữa. "còn 4" đặt cạnh "còn 7" là
 * cả cuộc đua trong một cái nhìn, và đó là cách duy nhất để thấy một đối thủ đang bứt lên trong
 * lúc bạn đọc một câu hỏi.
 *
 * Vẽ trong [BattleTheme] chứ không phải bảng màu sáng của app, vì nó nằm ngay trên đấu trường và
 * một card trắng trên một sân khấu đêm thì đọc ra như hai màn hình khâu lại với nhau.
 */
@Composable
fun DuelHeader(
    me: DuoPlayerDto?,
    opponent: DuoPlayerDto?,
    myHp: Int,
    myMaxHp: Int,
    opponentHp: Int,
    opponentMaxHp: Int,
    myDeckRemaining: Int,
    opponentDeckRemaining: Int,
    clockLabel: String,
    modifier: Modifier = Modifier,
    opponentConnected: Boolean = true,
    impactDelayMillis: Int = 0,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Duellist(
            player = me,
            fallbackName = "Bạn",
            hp = myHp,
            maxHp = myMaxHp,
            deckRemaining = myDeckRemaining,
            accent = BattleTheme.Venom,
            impactDelayMillis = impactDelayMillis,
            modifier = Modifier.weight(1f),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Text(
                text = "VS",
                style = MaterialTheme.typography.labelLarge,
                color = BattleTheme.ParchmentFaint,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = clockLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = BattleTheme.ParchmentDim,
            )
        }

        Duellist(
            player = opponent,
            fallbackName = "Đối thủ",
            hp = opponentHp,
            maxHp = opponentMaxHp,
            deckRemaining = opponentDeckRemaining,
            accent = if (opponentConnected) BattleTheme.Ember else BattleTheme.ParchmentFaint,
            impactDelayMillis = impactDelayMillis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Duellist(
    player: DuoPlayerDto?,
    fallbackName: String,
    hp: Int,
    maxHp: Int,
    deckRemaining: Int,
    accent: Color,
    impactDelayMillis: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .border(1.dp, BattleTheme.Edge, CircleShape),
            ) {
                UserAvatar(
                    userId = player?.id.orEmpty(),
                    username = player?.username ?: fallbackName,
                    avatarUrl = player?.avatarUrl,
                    size = 28.dp,
                )
            }
            Text(
                text = player?.username ?: fallbackName,
                style = MaterialTheme.typography.bodyMedium,
                color = BattleTheme.Parchment,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(4.dp))
        BattleHpBar(
            fraction = if (maxHp <= 0) 0f else hp.toFloat() / maxHp,
            height = 10.dp,
            impactDelayMillis = impactDelayMillis,
        )
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$hp",
                style = MaterialTheme.typography.bodyMedium,
                color = BattleTheme.ParchmentDim,
            )
            Text(
                // Cuộc đua, không phải tiến độ: đây là phần còn nợ, và nó đi *lên* khi một câu hỏi
                // bị trả lời sai.
                text = "còn $deckRemaining",
                style = MaterialTheme.typography.bodyMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
            )
        }
    }
}

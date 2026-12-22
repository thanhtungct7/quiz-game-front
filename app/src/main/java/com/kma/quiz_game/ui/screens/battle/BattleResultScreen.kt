package com.kma.quiz_game.ui.screens.battle

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.remote.dto.BattleEndReasonDto
import com.kma.quiz_game.data.remote.dto.BattleFinishedDto
import com.kma.quiz_game.data.remote.dto.BattleStatusDto
import com.kma.quiz_game.data.remote.dto.LessonProgressStatusDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.NotificationPermissionRequest
import com.kma.quiz_game.ui.components.battle.monsterArt
import com.kma.quiz_game.ui.components.game.ExpReward
import com.kma.quiz_game.ui.components.game.GoldReward
import com.kma.quiz_game.ui.components.game.LootReward
import com.kma.quiz_game.ui.components.game.QuestToast
import com.kma.quiz_game.ui.components.game.QuestsCompletedCard
import com.kma.quiz_game.ui.components.game.RewardCard
import com.kma.quiz_game.ui.components.game.RewardRow
import com.kma.quiz_game.ui.components.game.StreakReward
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Neutral500
import com.kma.quiz_game.ui.theme.Neutral700
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500

/**
 * Battle đã kết thúc ra sao, và nó đáng giá những gì.
 *
 * Có hai thứ ở đây mà một kết quả duo không bao giờ hiện, vì chúng chính là cốt lõi của tính năng:
 * lesson giờ đứng ở đâu, và đây có phải lần vượt qua đầu tiên hay không -- lần chơi được trả giá
 * đầy đủ, một lần và mãi mãi.
 */
@Composable
fun BattleResultScreen(
    lessonId: String,
    onBackToPath: () -> Unit,
    onFightAgain: (String) -> Unit,
    onOpenQuests: () -> Unit,
    onFixMistakes: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: BattleResultViewModel = viewModel(
        factory = viewModelFactory { initializer { BattleResultViewModel(app.battleRepository) } },
    )
    val result by viewModel.result.collectAsState()
    val monsterName by viewModel.monsterName.collectAsState()
    val artCode by viewModel.monsterArtCode.collectAsState()

    val finished = result
    if (finished == null) {
        // Không có gì để hiện (một lần khởi động lạnh vào thẳng route này) -- đưa người chơi về lộ trình.
        DuoButton(text = "Về lộ trình", onClick = onBackToPath, modifier = modifier.padding(24.dp))
        return
    }

    NotificationPermissionRequest(
        pushRepository = app.pushRepository,
        ask = finished.outcome == BattleStatusDto.WON,
    )

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Text(text = monsterArt(artCode), fontSize = 72.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = finished.outcome.title(),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = finished.outcome.color(),
            )
            finished.endReason.note(monsterName)?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Neutral500,
                    textAlign = TextAlign.Center,
                )
            }

            if (finished.firstClear) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Lần đầu hạ cửa này — thưởng đầy đủ!",
                    style = MaterialTheme.typography.titleMedium,
                    color = Orange400,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(24.dp))
            StatsCard(finished)

            Spacer(Modifier.height(16.dp))
            BattleRewards(finished)

            Spacer(Modifier.height(16.dp))
            LessonCard(finished)

            finished.remediation?.let { gate ->
                Spacer(Modifier.height(16.dp))
                RemediationCard(remaining = gate.remaining)
            }

            if (finished.lessonNotRecorded) {
                Spacer(Modifier.height(16.dp))
                RewardCard {
                    Text(
                        text = "Chưa lưu được bài học này",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Orange400,
                    )
                    Text(
                        text = "Máy chủ gặp lỗi khi ghi các câu sai nên bài chưa được tính hoàn thành. " +
                            "Phần thưởng trận vẫn giữ nguyên; hãy đánh lại để qua bài.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (finished.questsCompleted.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                QuestsCompletedCard(finished.questsCompleted, onOpenQuests = onOpenQuests)
            }

            Spacer(Modifier.height(24.dp))
            val gate = finished.remediation
            if (gate != null) {
                // Thắng mà còn câu sai: bước kế tiếp duy nhất đưa người học qua bài là sửa lỗi.
                DuoButton(
                    text = "Sửa ${gate.remaining} câu sai",
                    onClick = {
                        viewModel.acknowledge()
                        onFixMistakes(gate.lessonId)
                    },
                    variant = DuoButtonVariant.Super,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
            }
            DuoButton(
                text = "Về lộ trình",
                onClick = {
                    viewModel.acknowledge()
                    onBackToPath()
                },
                variant = if (gate != null) DuoButtonVariant.Outline else DuoButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth(),
            )
            if (gate == null) {
                Spacer(Modifier.height(12.dp))
                DuoButton(
                    text = if (finished.outcome == BattleStatusDto.WON) "Đánh lại" else "Thử lại",
                    onClick = {
                        viewModel.acknowledge()
                        onFightAgain(lessonId)
                    },
                    variant = DuoButtonVariant.Outline,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        // Phủ lên phần nội dung, để khoảnh khắc đó được thấy trước khi người học cuộn xuống tới card.
        QuestToast(quests = finished.questsCompleted, modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun StatsCard(finished: BattleFinishedDto) {
    RewardCard {
        RewardRow("Câu đúng", "${finished.correctCount}/${finished.answersGiven}")
        RewardRow("Chuỗi dài nhất", "x${finished.bestCombo}")
        RewardRow("Thời gian", formatDuration(finished.durationMs))
        // Số không chính là chuẩn hoàn hảo mới: monster chưa kịp lấy đà lần nào.
        RewardRow("Đòn quái đánh trúng", "${finished.monsterSwings}")
        RewardRow("Máu còn lại", "${finished.yourHpLeft}")
        RewardRow("Máu quái còn lại", "${finished.monsterHpLeft}")
    }
}

/**
 * Phần trả thưởng, vẽ bằng đúng những khối mà màn hình kết quả duo dùng.
 *
 * Cả hai chế độ kết toán qua cùng một tầng game -- một đường cong kinh nghiệm, một sổ vàng, một
 * bảng hòm, một chuỗi ngày -- nên một người chơi cả hai thì không được bị hiện cho hai nền kinh tế.
 */
@Composable
private fun BattleRewards(finished: BattleFinishedDto) {
    RewardCard {
        ExpReward(
            delta = finished.exp.delta,
            levelBefore = finished.exp.levelBefore,
            levelAfter = finished.exp.levelAfter,
            leveledUp = finished.exp.leveledUp,
        )
        GoldReward(delta = finished.gold.delta)
        finished.streak?.let { streak ->
            StreakReward(dayStreak = streak.dayStreak, extended = streak.extended)
        }
        finished.loot?.let { loot ->
            LootReward(name = loot.name, rarity = loot.rarity)
        }
    }
}

/** Quái đã gục, nhưng bài chỉ qua khi các chỗ sai trong trận được sửa cho đúng. */
@Composable
private fun RemediationCard(remaining: Int) {
    RewardCard {
        Text(
            text = "Còn $remaining câu cần sửa",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Orange400,
        )
        Text(
            text = "Mỗi câu sai được hỏi lại bằng một câu khác về cùng điều đó, và bạn sẽ phải tự gõ đáp án khi có thể. " +
                "Không tính giờ, có giải thích. Sửa hết thì bài mới hoàn thành và bài kế tiếp mới mở.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Toàn bộ cốt lõi của tính năng: trận đấu đã làm lộ trình học nhích lên, không phải một bảng điểm
 * song song. */
@Composable
private fun LessonCard(finished: BattleFinishedDto) {
    RewardCard {
        RewardRow(
            label = "Bài học",
            value = if (finished.remediation != null) "Cần sửa lỗi" else finished.lessonProgress.status.label(),
            color = if (finished.lessonProgress.status == LessonProgressStatusDto.COMPLETED) {
                Green500
            } else {
                Neutral700
            },
        )
        RewardRow(
            "Đã thuộc",
            "${finished.lessonProgress.correct}/${finished.lessonProgress.total}",
        )
    }
}

/** Thắng, không có câu cần sửa, mà bài vẫn chưa xong: server đã không ghi được các câu sai. */
internal val BattleFinishedDto.lessonNotRecorded: Boolean
    get() = outcome == BattleStatusDto.WON && remediation == null &&
        lessonProgress.status != LessonProgressStatusDto.COMPLETED

private fun BattleStatusDto.title(): String = when (this) {
    BattleStatusDto.WON -> "Hạ gục!"
    BattleStatusDto.LOST -> "Thua rồi"
    BattleStatusDto.ABANDONED -> "Đã bỏ trận"
    BattleStatusDto.IN_PROGRESS -> "Đang đánh"
}

private fun BattleStatusDto.color(): androidx.compose.ui.graphics.Color = when (this) {
    BattleStatusDto.WON -> Green500
    BattleStatusDto.LOST -> Rose500
    else -> Neutral500
}

private fun BattleEndReasonDto.note(monsterName: String): String? = when (this) {
    BattleEndReasonDto.MONSTER_DOWN -> if (monsterName.isBlank()) null else "$monsterName đã gục."
    BattleEndReasonDto.PLAYER_DOWN -> "Bạn hết máu. Thua không mất gì cả — đánh lại thôi."
    BattleEndReasonDto.OUT_OF_QUESTIONS -> "Hết câu hỏi mà quái vẫn còn đứng."
    BattleEndReasonDto.LEFT -> "Bạn đã rời trận. Câu đã trả lời vẫn được ghi."
    BattleEndReasonDto.CANCELLED -> "Trận bị huỷ."
}

private fun LessonProgressStatusDto.label(): String = when (this) {
    LessonProgressStatusDto.COMPLETED -> "Hoàn thành"
    LessonProgressStatusDto.IN_PROGRESS -> "Đang học"
    LessonProgressStatusDto.NOT_STARTED -> "Chưa bắt đầu"
}

/** `1:04` -- một trận đấu dài một hai phút, nên phút và giây là trọn cái khoảng đáng quan tâm. */
private fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}

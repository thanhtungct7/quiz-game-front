package com.kma.quiz_game.ui.screens.duo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.kma.quiz_game.ui.components.TactileIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import com.kma.quiz_game.data.repository.ConnectionState
import com.kma.quiz_game.data.repository.DuoPhase
import com.kma.quiz_game.data.repository.DuoSession
import com.kma.quiz_game.ui.components.ChallengeOptionState
import com.kma.quiz_game.ui.components.rememberOptionAudioPlayer
import com.kma.quiz_game.ui.components.duo.DuelHeader
import com.kma.quiz_game.ui.components.duo.ForfeitDialog
import com.kma.quiz_game.ui.components.duo.MatchChatSheet
import com.kma.quiz_game.ui.components.game.effectSymbol
import com.kma.quiz_game.ui.game.ArenaSurface
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.screens.battle.BattleManaBar
import com.kma.quiz_game.ui.screens.battle.BattleOptionCard
import androidx.compose.foundation.lazy.grid.itemsIndexed
import com.kma.quiz_game.ui.screens.battle.BattleSkillDock
import com.kma.quiz_game.ui.screens.battle.BattleTheme
import kotlinx.coroutines.delay

/**
 * Hai người chơi, mỗi người một bộ câu hỏi, đánh nhau trong thời gian thực.
 *
 * Vẫn hai lớp như một battle trong bài học. Cái sân khấu ở dải trên là libGDX và vẽ lại ở sáu mươi
 * frame mỗi giây -- phông nền, cả hai hiệp sĩ, các con số sát thương -- còn mọi thứ bên dưới nó là
 * Compose: câu hỏi, các option, các thanh, các skill. Khác biệt duy nhất là ai đứng bên phải: một
 * hiệp sĩ thứ hai chứ không phải một monster.
 *
 * Không ai chờ ai. Bấm một option là nộp ngay, câu trả lời được chấm tại chỗ, và câu kế tiếp tới
 * sau một nhịp -- trong lúc đối thủ đi qua bộ câu hỏi của riêng họ theo nhịp của riêng họ. Một câu
 * trả lời đúng giáng cú đánh của nó ngay lúc được đưa ra, và đó là lý do đấu trường mới là nơi một
 * match thực sự được xem, không phải cái panel.
 *
 * Trả lời sai không mất máu. Nó làm mất combo, mất một giây rưỡi tempo, và mất chính câu hỏi đó --
 * câu hỏi sẽ về cuối bộ để gặp lại.
 */
@Composable
fun DuoMatchScreen(
    onFinished: () -> Unit,
    onLeft: () -> Unit,
    onOpenLoadout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: DuoMatchViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()
    val session = state.session
    val now = rememberHudClock()
    val serverNow = session.serverNowMs(now)

    LaunchedEffect(session.phase) {
        when (session.phase) {
            // Một cú hạ đối thủ giáng xuống trong lúc đấu trường còn đang hiện nó ra. Đi sang màn
            // kết quả ngay khi frame đó tới sẽ cắt mất cú đánh thắng cả match; một nhịp là đủ để
            // thấy cái thanh về không.
            DuoPhase.FINISHED -> {
                delay(RESULT_HANDOVER_MILLIS)
                onFinished()
            }
            // Về lại phòng chờ: phòng đã bị rời, hoặc hàng đợi đã bị huỷ từ chỗ khác.
            DuoPhase.IDLE, DuoPhase.QUEUEING, DuoPhase.ROOM_WAITING -> onLeft()
            else -> Unit
        }
    }

    BackHandler { viewModel.setExitDialogVisible(true) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(BattleTheme.Night)) {
        val stageHeight = maxHeight * STAGE_FRACTION
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                session = session,
                onExit = { viewModel.setExitDialogVisible(true) },
                onChat = { viewModel.setChatVisible(true) },
            )

            DuelHeader(
                me = session.me,
                opponent = session.opponent,
                myHp = session.myHp,
                myMaxHp = session.myMaxHp,
                opponentHp = session.opponentHp,
                opponentMaxHp = session.opponentMaxHp,
                myDeckRemaining = session.myDeckRemaining,
                opponentDeckRemaining = session.opponentDeckRemaining,
                clockLabel = clockLabel(session, now),
                opponentConnected = session.opponentConnected,
                impactDelayMillis = IMPACT_DELAY_MS,
            )

            // Cái sân khấu. Không gì được vẽ chồng lên nó ngoài việc lần niệm vừa rồi đã làm gì.
            Box(modifier = Modifier.height(stageHeight).fillMaxWidth()) {
                ArenaSurface(bridge = viewModel.arena, modifier = Modifier.fillMaxSize())
                CastFeed(
                    session = session,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(BattleTheme.PanelShape)
                    .background(BattleTheme.panelBrush)
                    .border(1.dp, BattleTheme.Edge, BattleTheme.PanelShape),
            ) {
                ResourceStrip(session)
                StatusBanners(session, serverNow)

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val question = session.question
                    when {
                        session.phase == DuoPhase.MATCHED -> WaitingForMatch(session)
                        serverNow < session.stunnedUntil -> StunnedPanel()
                        question == null -> BetweenQuestions(session)
                        else -> QuestionBody(
                            session = session,
                            question = question,
                            onSelect = viewModel::selectOption,
                        )
                    }
                }

                state.castNudge?.let { nudge ->
                    Text(
                        text = nudge,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BattleTheme.Ember,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        textAlign = TextAlign.Center,
                    )
                }

                BattleSkillDock(
                    slots = state.loadout,
                    mana = session.mana,
                    // Một skill không gắn với một câu hỏi: dựng một lá khiên trong lúc đọc phần
                    // giải thích vừa rồi đúng là lúc nó xứng với số mana đó.
                    canCast = session.phase == DuoPhase.FIGHTING && serverNow >= session.stunnedUntil,
                    usedCodes = state.rechargingCodes(serverNow),
                    onCast = viewModel::castSkill,
                    // Các trận đấu giữ tính học tập: chỉ ba trợ lực tri thức mới niệm được ở đây,
                    // xem duo-game-back/android.md §6.3.
                    isPvp = true,
                )
                // Chỗ duy nhất một người chơi biết được rằng thanh skill tồn tại, nên nó mở
                // loadout *chồng lên* match thay vì buộc họ rời match.
                if (state.loadout.isEmpty()) {
                    Text(
                        text = "Trang bị kỹ năng",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BattleTheme.Mana,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenLoadout)
                            .padding(bottom = 10.dp),
                    )
                }
            }
        }
    }

    if (state.showChat) {
        MatchChatSheet(
            messages = session.chat,
            myUserId = session.me?.id,
            onSend = viewModel::sendChat,
            onDismiss = { viewModel.setChatVisible(false) },
        )
    }

    if (state.showExitDialog) {
        ForfeitDialog(
            onDismiss = { viewModel.setExitDialogVisible(false) },
            onConfirmForfeit = viewModel::forfeit,
        )
    }
}

/**
 * Một cái đồng hồ thô cho HUD.
 *
 * Mười lần mỗi giây, không phải mỗi frame một lần: ở phía này, những thứ duy nhất dịch chuyển theo
 * thời gian là đồng hồ đếm ngược của match, một cái nút skill bị xám đi và một dòng gợi ý về thời
 * gian khoá, mà compose lại cái lưới option ở 60 Hz để dựng hoạt ảnh cho chúng thì chỉ là phí. Mọi
 * thứ thực sự buộc phải mượt đều do đấu trường vẽ trên luồng GL, hoàn toàn ngoài cái đồng hồ này.
 */
@Composable
private fun rememberHudClock(): Long {
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(HUD_TICK_MS)
            now = android.os.SystemClock.elapsedRealtime()
        }
    }
    return now
}

@Composable
private fun TopBar(session: DuoSession, onExit: () -> Unit, onChat: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TactileIconButton(onClick = onExit) {
            Icon(Icons.Filled.Close, contentDescription = "Thoát trận", tint = BattleTheme.ParchmentDim)
        }
        Text(
            text = scoreLabel(session),
            style = MaterialTheme.typography.bodyMedium,
            color = BattleTheme.ParchmentFaint,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        TactileIconButton(onClick = onChat) {
            Icon(
                Icons.AutoMirrored.Filled.Chat,
                contentDescription = "Trò chuyện",
                tint = if (session.chat.isEmpty()) BattleTheme.ParchmentDim else BattleTheme.Mana,
            )
        }
    }
}

/** Mana và combo: một dòng mảnh duy nhất, vì chẳng cái nào đáng một hàng riêng. */
@Composable
private fun ResourceStrip(session: DuoSession) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "${session.mana}",
            style = MaterialTheme.typography.bodyMedium,
            color = BattleTheme.Mana,
            fontWeight = FontWeight.Bold,
        )
        BattleManaBar(mana = session.mana, modifier = Modifier.weight(1f))
        if (session.combo >= 2) {
            Text(
                text = "Chuỗi x${session.combo}",
                style = MaterialTheme.typography.bodyMedium,
                color = BattleTheme.Gold,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun StatusBanners(session: DuoSession, serverNowMs: Long) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        // Mất socket giữa match thì vẫn sống được: server giữ chỗ trong 30 giây.
        if (session.connection == ConnectionState.RECONNECTING) {
            Banner("Mất kết nối. Đang vào lại trận…", BattleTheme.Ember)
        }
        if (!session.opponentConnected) {
            Banner(
                "Đối thủ mất kết nối. Còn ${session.opponentGraceSeconds}s để họ quay lại.",
                BattleTheme.Ember,
            )
        }
        // Đáng nói thẳng ra: một câu hỏi đến lượt lần thứ hai là luật chơi, không phải một lỗi.
        if (session.questionRetry && session.hasQuestion && serverNowMs >= session.stunnedUntil) {
            Banner("Câu này bạn từng trả lời sai — làm lại nào.", BattleTheme.Gold)
        }
    }
}

/**
 * Những gì đã được niệm, cả hai phía.
 *
 * Các lần niệm của đối thủ quan trọng không kém của chính ta: mana biến mất hay một câu hỏi tới
 * muộn mà chẳng có lời giải thích nào thì đọc ra như một lỗi, và cái dòng này chính là lời giải
 * thích đó.
 */
@Composable
private fun CastFeed(session: DuoSession, modifier: Modifier = Modifier) {
    val cast = session.lastSkill ?: return
    val mine = cast.userId == session.me?.id
    Text(
        text = "${effectSymbol(cast.effect)} ${if (mine) "Bạn" else "Đối thủ"} dùng ${cast.skillName}",
        style = MaterialTheme.typography.bodyMedium,
        color = if (mine) BattleTheme.Mana else BattleTheme.Ember,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(BattleTheme.TileShape)
            .background(BattleTheme.Night.copy(alpha = 0.82f))
            .border(1.dp, BattleTheme.Edge, BattleTheme.TileShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun Banner(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun WaitingForMatch(session: DuoSession) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = BattleTheme.Gold)
        Spacer(Modifier.height(16.dp))
        Text(
            text = session.opponent?.username?.let { "Đã ghép với $it. Chuẩn bị!" }
                ?: "Đang chuẩn bị trận…",
            style = MaterialTheme.typography.titleMedium,
            color = BattleTheme.Parchment,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Một cú choáng chiếm cả vùng trả lời, không phải một dòng chữ.
 *
 * Năm câu trả lời đúng liên tiếp làm đối thủ đóng băng vài giây: họ không trả lời được và không
 * niệm được, trong khi đồng hồ của chính họ thì vẫn chạy. Để các option trên màn hình mà trơ ra sẽ
 * đọc ra như một app bị treo -- những giây đó thực sự không phải của họ, và màn hình nên nói thế.
 */
@Composable
private fun StunnedPanel() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "💫", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Bạn bị choáng",
            style = MaterialTheme.typography.headlineSmall,
            color = BattleTheme.Ember,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Đối thủ ăn 5 câu liên tiếp. Chờ tỉnh lại rồi đánh tiếp.",
            style = MaterialTheme.typography.bodyLarge,
            color = BattleTheme.ParchmentDim,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Cái nhịp giữa hai câu hỏi.
 *
 * Hiện phần giải thích của câu trả lời vừa rồi chứ không hiện một vòng xoay, vì cái nhịp đó dài
 * đúng bằng thời gian khoá của server và đối thủ thì vẫn đang trả lời xuyên qua nó -- chẳng có gì
 * để chờ, chỉ có một thứ để đọc.
 */
@Composable
private fun BetweenQuestions(session: DuoSession) {
    val result = session.answerResult
    if (result == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(color = BattleTheme.Gold)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Đang vào trận…",
                style = MaterialTheme.typography.titleMedium,
                color = BattleTheme.Parchment,
            )
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        AnswerReveal(session)
    }
}

@Composable
private fun QuestionBody(
    session: DuoSession,
    question: ChallengeDto,
    onSelect: (String) -> Unit,
) {
    // Một câu trả lời gõ vào một socket đã chết là một câu trả lời server không bao giờ tính giờ,
    // nên các option bị khoá cho tới khi kết nối thực sự trở lại.
    val enabled = session.hasQuestion &&
        !session.hasAnswered &&
        session.connection == ConnectionState.CONNECTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        question.passage?.let { passage ->
            Text(
                text = passage.content,
                style = MaterialTheme.typography.bodyLarge,
                color = BattleTheme.ParchmentDim,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .clip(BattleTheme.TileShape)
                    .background(BattleTheme.StoneSunken)
                    .border(1.dp, BattleTheme.Edge, BattleTheme.TileShape)
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(12.dp))
        }

        if (question.type == ChallengeTypeDto.ASSIST) {
            QuestionBubble(question.question)
        } else {
            Text(
                text = question.question,
                style = MaterialTheme.typography.headlineSmall,
                color = BattleTheme.Parchment,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(16.dp))

        val audio = rememberOptionAudioPlayer(question.options.any { it.audioSrc != null })
        if (question.type == ChallengeTypeDto.ASSIST) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                question.options.forEach { option ->
                    BattleOptionCard(
                        text = option.text,
                        state = optionState(option.id, session),
                        onClick = { onSelect(option.id) },
                        enabled = enabled && option.id !in session.removedOptionIds,
                        imagePath = option.imageSrc,
                        onPlayAudio = option.audioSrc?.let { src -> { audio.play(option.text, src) } },
                        animationKey = "${question.id}:${option.id}",
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.heightIn(max = 400.dp),
            ) {
                itemsIndexed(question.options, key = { _, option -> "${question.id}:${option.id}" }) { _, option ->
                    BattleOptionCard(
                        text = option.text,
                        state = optionState(option.id, session),
                        onClick = { onSelect(option.id) },
                        enabled = enabled && option.id !in session.removedOptionIds,
                        imagePath = option.imageSrc,
                        onPlayAudio = option.audioSrc?.let { src -> { audio.play(option.text, src) } },
                        animationKey = "${question.id}:${option.id}",
                    )
                }
            }
        }
    }
}

/**
 * Phần đề cho một challenge ASSIST.
 *
 * Là một bản sao cục bộ của bong bóng thoại dùng chung chứ không phải chính nó: cái kia được màn
 * hình lesson vẽ trong theme sáng, còn một match thì được đánh trong đá.
 */
@Composable
private fun QuestionBubble(question: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp))
            .background(BattleTheme.StoneRaised)
            .border(
                1.dp,
                BattleTheme.Edge,
                RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp),
            )
            .padding(16.dp),
    ) {
        Text(
            text = question,
            style = MaterialTheme.typography.titleLarge,
            color = BattleTheme.Parchment,
        )
    }
}

/** Câu trả lời đã làm được gì, cộng với phần giải thích mà server hé lộ kèm theo. */
@Composable
private fun AnswerReveal(session: DuoSession) {
    val result = session.answerResult ?: return
    val blow = result.blow

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BattleTheme.TileShape)
            .background(BattleTheme.StoneSunken)
            .border(1.dp, BattleTheme.Edge, BattleTheme.TileShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (blow != null) {
            Text(
                text = buildString {
                    append("Bạn gây ${blow.damage} sát thương")
                    if (blow.comboCount >= 3) append(" (chuỗi x${blow.comboMultiplier})")
                    if (blow.isCritical) append(" — chí mạng!")
                    if (blow.stunsOpponent) append(" — đối thủ choáng!")
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (blow.isCritical) BattleTheme.Ember else BattleTheme.Venom,
                fontWeight = FontWeight.Bold,
            )
        } else {
            // Cố ý không viết "bạn trúng đòn": một câu trả lời sai không lấy máu. Cái nó lấy là
            // chuỗi combo, một nhịp tempo, và chính câu hỏi -- câu hỏi sẽ quay lại ở cuối.
            Text(
                text = "Sai rồi — mất chuỗi, câu này sẽ quay lại cuối bộ.",
                style = MaterialTheme.typography.titleMedium,
                color = BattleTheme.Blood,
                fontWeight = FontWeight.Bold,
            )
        }

        result.explanation?.let { explanation ->
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = BattleTheme.ParchmentDim,
            )
        }
    }
}

/** Các option giữ trung tính cho tới khi `answer.result` tới -- `question.push` không bao giờ mang
 * theo đáp án. */
private fun optionState(optionId: String, session: DuoSession): ChallengeOptionState {
    val result = session.answerResult
    if (result == null || session.hasQuestion) {
        return when {
            optionId in session.removedOptionIds -> ChallengeOptionState.REMOVED
            session.myOptionId == optionId -> ChallengeOptionState.SELECTED
            else -> ChallengeOptionState.NONE
        }
    }
    return when {
        optionId in result.correctOptionIds -> ChallengeOptionState.CORRECT
        optionId == result.optionId -> ChallengeOptionState.WRONG
        else -> ChallengeOptionState.NONE
    }
}

/** Tỷ số, thứ không còn tự mình quyết định điều gì nữa nhưng vẫn đáng một cái nhìn. */
private fun scoreLabel(session: DuoSession): String =
    if (session.deckSize <= 0) "—" else "${session.myScore} — ${session.opponentScore}"

/** Match còn bao lâu trước khi máu phân định nó. Để trống cho tới khi server nói. */
private fun clockLabel(session: DuoSession, localNowMs: Long): String {
    val remaining = session.matchRemainingMs(localNowMs)
    if (session.deadlineAt <= 0) return "—"
    val totalSeconds = remaining / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

/** Đủ dài để xem cú đánh cuối giáng xuống, đủ ngắn để không cảm thấy như bị treo. */
private const val RESULT_HANDOVER_MILLIS = 800L

/** Cái sân khấu lấy một phần ba màn hình; panel câu hỏi được phần còn lại. */
private const val STAGE_FRACTION = 1f / 3f
private const val HUD_TICK_MS = 100L
/** Khớp với thời gian lao tới của đấu trường, nên một cái thanh vơi đi đúng lúc cú đánh giáng xuống. */
private const val IMPACT_DELAY_MS = 180

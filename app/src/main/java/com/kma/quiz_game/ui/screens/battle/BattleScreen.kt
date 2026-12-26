package com.kma.quiz_game.ui.screens.battle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import com.kma.quiz_game.data.repository.BattlePhase
import com.kma.quiz_game.data.repository.BattleRepository
import com.kma.quiz_game.data.repository.BattleSession
import com.kma.quiz_game.data.repository.ConnectionState
import com.kma.quiz_game.ui.components.ChallengeOptionState
import com.kma.quiz_game.ui.components.MotionDuration
import com.kma.quiz_game.ui.components.bounceOnTrigger
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.components.rememberOptionAudioPlayer
import com.kma.quiz_game.ui.components.battle.LeaveBattleDialog
import com.kma.quiz_game.ui.game.ArenaSurface
import kotlinx.coroutines.delay

/**
 * Một lesson, được đánh chứ không được học -- trong thời gian thực.
 *
 * Hai lớp. Cái sân khấu ở dải trên là libGDX và vẽ lại ở sáu mươi frame mỗi giây: phông nền, hiệp
 * sĩ, monster, thanh lấy đà đang đầy lên trên đầu nó, các con số sát thương. Mọi thứ bên dưới nó là
 * Compose: câu hỏi, các option, các thanh, các skill.
 *
 * Đấu trường bị bó trong cái dải đó chứ không phủ kín màn hình, và đó mới là thứ làm cho trận đấu
 * đứng yên một chỗ. Một mặt GL phủ kín bất cứ view nào được đưa cho nó, nên một mặt vẽ nằm sau cả
 * màn hình sẽ đặt vạch mặt đất vào bất cứ đâu mà cái panel phía trên nó tình cờ kết thúc trên máy
 * đó; một mặt vẽ nằm trong cái dải thì đặt nó vào cùng một chỗ trên mọi điện thoại.
 *
 * Bảng màu là [BattleTheme] và dừng lại ở màn hình này. Không thứ gì ở đây vẽ một component dùng
 * chung từ `ui/components/game` -- duo dùng những cái đó, trong theme sáng của app, và chúng cứ
 * giữ nguyên như thế.
 *
 * Bấm một option là nộp ngay, vì server tính giờ câu trả lời từ lúc nó đẩy câu hỏi ra và trả lời
 * nhanh hơn thì đánh mạnh hơn. Trả lời sai không còn làm mất máu nữa -- nó làm mất combo và một
 * nhịp tempo, trong khi đồng hồ riêng của monster thì đằng nào cũng cứ chạy.
 */
@Composable
fun BattleScreen(
    lessonId: String,
    onFinished: () -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: BattleViewModel = viewModel(
        // Khoá theo lesson: một cửa ải khác là một trận đấu khác, không phải một ViewModel dùng lại.
        key = lessonId,
        factory = viewModelFactory {
            initializer { BattleViewModel(lessonId, app.battleRepository, app.gameRepository) }
        },
    )
    val state by viewModel.uiState.collectAsState()
    val session = state.session

    // Một lần rung cho mỗi câu trả lời được chấm, bắn ra cho cả màn hình chứ không từ từng card
    // option: việc chấm làm card đúng thành CORRECT *và* card vừa bấm thành WRONG, nên một cú rung
    // cho mỗi card sẽ bắn hai lần cho một câu trả lời.
    //
    // Khoá theo `token` của kết quả -- id của lần đẩy câu hỏi mà nó trả lời -- chứ không theo chính
    // cái kết quả, nên cùng một câu hỏi đến lượt lại ở một vòng bộ câu hỏi sau thì vẫn rung thay vì
    // so ra bằng với câu trả lời trước đó rồi bị bỏ qua.
    val haptics = LocalHapticFeedback.current
    val graded = session.answerResult
    LaunchedEffect(graded?.token) {
        if (graded != null) {
            haptics.performHapticFeedback(
                if (graded.correct) HapticFeedbackType.Confirm else HapticFeedbackType.Reject,
            )
        }
    }

    LaunchedEffect(session.phase) {
        when (session.phase) {
            BattlePhase.FINISHED -> onFinished()
            // Bị từ chối trước khi bắt đầu -- một lesson bị thiếu, một lesson không có câu hỏi nào,
            // hoặc một socket chưa bao giờ lên và đã để lần bắt đầu hết giờ.
            BattlePhase.IDLE -> if (session.lastError != null) onLeft()
            else -> Unit
        }
    }

    // Server chưa bao giờ xác nhận việc bỏ đi. Nó không thể, trên một socket đã chết.
    LaunchedEffect(state.hasLeft) { if (state.hasLeft) onLeft() }

    BackHandler { viewModel.setExitDialogVisible(true) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(BattleTheme.Night)) {
        val stageHeight = maxHeight * STAGE_FRACTION
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                session = session,
                onExit = { viewModel.setExitDialogVisible(true) },
            )

            // Sân khấu gọn hơn (~24% màn hình), đặt thanh máu Slime gọn ngay mép trên trong sân
            // để tiết kiệm tối đa diện tích cho câu hỏi và đáp án.
            Box(
                modifier = Modifier
                    .height(stageHeight)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BattleTheme.Night)
                    .border(1.dp, BattleTheme.Edge, RoundedCornerShape(18.dp)),
            ) {
                ArenaSurface(
                    bridge = viewModel.arena,
                    overlayColor = BattleTheme.Night,
                    modifier = Modifier.fillMaxSize(),
                )
                MonsterOverlayBar(
                    session = session,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                SwingWarning(
                    session = session,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(BattleTheme.PanelShape)
                    .background(BattleTheme.panelBrush)
                    .drawWithCache {
                        val center = Offset(size.width * 0.5f, size.height * 0.28f)
                        val radius = size.minDimension * 0.72f
                        val glow = Brush.radialGradient(
                            colors = listOf(BattleTheme.Mana.copy(alpha = 0.08f), Color.Transparent),
                            center = center,
                            radius = radius,
                        )
                        onDrawBehind { drawCircle(brush = glow, radius = radius, center = center) }
                    }
                    .border(1.dp, BattleTheme.Edge, BattleTheme.PanelShape),
            ) {
                PlayerBar(session = session)
                StatusBanners(session = session)

                val lastTokenHolder = remember { object { var value: String? = null } }
                val activeQuestion = session.question
                val liveToken = session.questionToken
                if (liveToken != null) {
                    lastTokenHolder.value = liveToken
                }
                // Khoá ổn định qua pha chấm điểm: khi answer.result về, questionToken chuyển null
                // nhưng answerResult.token (hoặc lastTokenHolder) vẫn trùng đúng token câu đang hiện
                // nên không trượt mất đáp án xanh/đỏ đang nảy/rung.
                val contentKey: Any = if (activeQuestion == null) {
                    "between"
                } else {
                    liveToken ?: session.answerResult?.token ?: lastTokenHolder.value ?: activeQuestion.id
                }
                AnimatedContent(
                    targetState = contentKey,
                    transitionSpec = {
                        val easing = MotionDuration.EmphasizedDecelerate
                        (fadeIn(tween(130, easing = easing)) +
                            slideInHorizontally(tween(130, easing = easing)) { it / 12 })
                            .togetherWith(fadeOut(tween(70, easing = easing)))
                            .using(null)
                    },
                    label = "battleQuestionSwap",
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { key ->
                    val question = session.question
                    if (key == "between" || question == null) {
                        BetweenQuestions(session = session)
                    } else {
                        QuestionBody(
                            session = session,
                            question = question,
                            placedOptionIds = state.placedOptionIds,
                            onSelect = viewModel::selectOption,
                            onPlace = viewModel::placeWord,
                            onRemove = viewModel::removeWord,
                            onCheck = viewModel::checkSentence,
                        )
                    }
                }

                LiveBattleSkillDock(
                    state = state,
                    session = session,
                    onCast = viewModel::castSkill,
                )
            }
        }
    }

    if (state.showExitDialog) {
        LeaveBattleDialog(
            onDismiss = { viewModel.setExitDialogVisible(false) },
            onConfirmLeave = viewModel::leave,
        )
    }
}

/**
 * Cô lập đồng hồ HUD 10Hz xuống duy nhất thanh skill, và chỉ cập nhật state khi tập `usedCodes`
 * thực sự thay đổi -- giúp câu hỏi, đáp án và cả thanh skill đạt 0 recomposition/giây khi rảnh.
 */
@Composable
private fun LiveBattleSkillDock(
    state: BattleUiState,
    session: BattleSession,
    onCast: (com.kma.quiz_game.data.remote.dto.LoadoutSlotDto) -> Unit,
) {
    val usedCodesState = remember {
        androidx.compose.runtime.mutableStateOf(
            state.rechargingCodes(session.serverNowMs(android.os.SystemClock.elapsedRealtime())),
        )
    }
    LaunchedEffect(state.skillReadyAt, session.serverOffsetMs, session.isFighting) {
        while (true) {
            val now = android.os.SystemClock.elapsedRealtime()
            val next = state.rechargingCodes(session.serverNowMs(now))
            if (next != usedCodesState.value) {
                usedCodesState.value = next
            }
            if (next.isEmpty()) break
            delay(HUD_TICK_MS)
        }
    }
    BattleSkillDock(
        slots = state.loadout,
        mana = session.mana,
        canCast = session.isFighting,
        usedCodes = usedCodesState.value,
        onCast = onCast,
    )
}

@Composable
private fun TopBar(session: BattleSession, onExit: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val haptics = LocalHapticFeedback.current
        val closeIx = remember { MutableInteractionSource() }
        val closePressed by closeIx.collectIsPressedAsState()
        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onExit()
            },
            interactionSource = closeIx,
            modifier = Modifier.pressScale(closePressed, targetScale = 0.90f),
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Thoát trận", tint = BattleTheme.ParchmentDim)
        }
        Text(
            text = session.lessonTitle,
            style = MaterialTheme.typography.titleMedium,
            color = BattleTheme.Parchment,
            modifier = Modifier.weight(1f),
        )
        // Giữ nguyên ngữ nghĩa pool câu hỏi lặp vòng theo máu quái (không phải tiến độ 1/10)
        Text(
            text = "Bộ ${poolLabel(session)}",
            style = MaterialTheme.typography.labelMedium,
            color = BattleTheme.ParchmentDim,
            modifier = Modifier
                .padding(end = 12.dp)
                .clip(BattleTheme.TileShape)
                .background(BattleTheme.StoneSunken)
                .border(1.dp, BattleTheme.Edge, BattleTheme.TileShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** Thanh máu quái gọn đặt chồng mép trên sân đấu (nền tối bán trong suốt) cho đỡ tốn chỗ. */
@Composable
private fun MonsterOverlayBar(session: BattleSession, modifier: Modifier = Modifier) {
    val monster = session.monster ?: return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(BattleTheme.Night.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (monster.isBoss) "${monster.name} · Trùm" else monster.name,
                style = MaterialTheme.typography.labelLarge,
                color = if (monster.isBoss) BattleTheme.Ember else BattleTheme.Gold,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${session.monsterHp}/${session.monsterMaxHp}",
                style = MaterialTheme.typography.labelMedium,
                color = BattleTheme.Parchment,
            )
        }
        BattleHpBar(
            fraction = session.monsterHpFraction,
            color = BattleTheme.Blood,
            height = 9.dp,
            impactDelayMillis = IMPACT_DELAY_MS,
        )
    }
}

/** Lần lấy đà đang đầy lên trên đầu monster sẽ gây giá gì khi nó giáng xuống. */
@Composable
private fun SwingWarning(session: BattleSession, modifier: Modifier = Modifier) {
    val raw = BattleRepository.swingText(session)
    if (raw.isEmpty() || !session.isFighting) return
    val text = raw.replace(Regex("^Đòn tới ăn (\\d+)$"), "Quái sắp đánh: -$1 HP")
    // Chỉ khởi tạo rememberInfiniteTransition khi quái thực sự nổi giận; đọc alpha trong graphicsLayer.
    val pulseAlpha = if (session.enragedNext) {
        rememberInfiniteTransition(label = "enragedWarning").animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 520), RepeatMode.Reverse),
            label = "enragedAlpha",
        )
    } else {
        null
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (session.enragedNext) BattleTheme.Blood else BattleTheme.Ember,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .then(
                if (pulseAlpha != null) {
                    Modifier.graphicsLayer { alpha = pulseAlpha.value }
                } else {
                    Modifier
                },
            )
            .clip(BattleTheme.TileShape)
            .background(BattleTheme.Night.copy(alpha = 0.86f))
            .border(1.dp, BattleTheme.Edge, BattleTheme.TileShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** Máu & Mana người chơi đặt song song trên 1 hàng gọn để nhường tối đa chỗ cho câu hỏi. */
@Composable
private fun PlayerBar(session: BattleSession) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (session.combo >= 2) {
            Text(
                text = "🔥 Combo x${session.combo}",
                style = MaterialTheme.typography.labelMedium,
                color = BattleTheme.Gold,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceOnTrigger(
                        trigger = session.combo >= 2,
                        resetKey = session.combo,
                        peakScale = 1.16f,
                    ),
                textAlign = TextAlign.Center,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Máu ${session.hp}/${session.maxHp}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BattleTheme.Parchment,
                )
                BattleHpBar(
                    fraction = session.hpFraction,
                    height = 9.dp,
                    impactDelayMillis = IMPACT_DELAY_MS,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Mana ${session.mana}/100",
                    style = MaterialTheme.typography.labelMedium,
                    color = BattleTheme.Mana,
                )
                BattleManaBar(mana = session.mana, height = 9.dp)
            }
        }
    }
}

@Composable
private fun StatusBanners(session: BattleSession) {
    Column(Modifier.padding(horizontal = 14.dp)) {
        if (session.poolPass > 0) {
            Text(
                text = "Vòng lặp câu hỏi (không cộng thêm tiến độ bài)",
                style = MaterialTheme.typography.labelSmall,
                color = BattleTheme.ParchmentDim,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .clip(BattleTheme.TileShape)
                    .background(BattleTheme.StoneSunken)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                textAlign = TextAlign.Center,
            )
        }

        // Khác với một match duo, ở đây không có chỗ nào đang được giữ: một socket rớt là trận đấu
        // đã kết thúc trên server rồi, nên câu này nói điều đã xảy ra chứ không hứa một lần trở
        // lại. Chỉ dành cho một trận đấu thực sự đang chạy -- chẳng có gì để mà kết thúc khi lần
        // bắt đầu còn đang được thử lại, và nói thế ở đó thì ngược với cái vòng xoay.
        if (session.connection == ConnectionState.RECONNECTING &&
            session.phase == BattlePhase.FIGHTING
        ) {
            Text(
                text = "Mất kết nối. Trận này đã kết thúc.",
                style = MaterialTheme.typography.bodyMedium,
                color = BattleTheme.Ember,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Cái nhịp giữa hai câu hỏi.
 *
 * Hiện phần giải thích của câu trả lời vừa rồi chứ không hiện một vòng xoay, vì cái nhịp đó dài
 * đúng bằng thời gian khoá của server và monster thì vẫn đang lấy đà xuyên qua nó -- chẳng có gì
 * để chờ, chỉ có một thứ để đọc.
 */
@Composable
private fun BetweenQuestions(session: BattleSession) {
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
                text = session.monster?.let { "${it.name} chặn cửa. Chuẩn bị!" } ?: "Đang vào trận…",
                style = MaterialTheme.typography.titleMedium,
                color = BattleTheme.Parchment,
                textAlign = TextAlign.Center,
            )
            // Một vòng xoay chẳng nói gì trong lúc socket đã chết thì đọc ra như app bị treo. Hãy
            // nói đây là cái chờ nào trong hai cái; đằng nào lần bắt đầu cũng tự hết giờ.
            if (session.connection != ConnectionState.CONNECTED) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Mất kết nối tới máy chủ. Đang thử lại…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BattleTheme.Ember,
                    textAlign = TextAlign.Center,
                )
            }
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
    session: BattleSession,
    question: ChallengeDto,
    placedOptionIds: List<String>,
    onSelect: (String) -> Unit,
    onPlace: (String) -> Unit,
    onRemove: (String) -> Unit,
    onCheck: () -> Unit,
) {
    val enabled = session.hasQuestion && !session.hasAnswered
    // Giữ nguyên mọi đáp án (cả chữ lẫn ảnh) đúng vị trí A/B/C/D hoặc lưới 2×2 như DuoMatchScreen;
    // ô bị phao REMOVE_OPTIONS loại sẽ biến mất hẳn (alpha = 0f, giữ nguyên khoảng trống) để các ô
    // còn lại đứng yên đúng chỗ và không phóng to.
    val hasImages = question.options.any { it.imageSrc != null }
    val options = question.options

    // Dựng một câu thì cần phần đề, các dòng kẻ để trả lời, cái kho và nút kiểm tra cùng lúc trên
    // màn hình -- cuộn qua lại giữa chúng giữa lúc trả lời là mất phần đề -- nên cái đó chạy sát nhau.
    val ordering = question.type == ChallengeTypeDto.ORDER

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = if (ordering) 10.dp else 16.dp),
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
            BattleQuestionBubble(question = question.question)
        } else {
            Text(
                text = question.question,
                style = if (ordering) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.headlineSmall
                },
                color = BattleTheme.Parchment,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(if (ordering) 10.dp else 16.dp))

        val audio = rememberOptionAudioPlayer(question.options.any { it.audioSrc != null })
        // Giữ khoá ổn định khi answer.result về (questionToken chuyển null) để BattleOptionCard
        // không bị reset animation flash/bounce/shake giữa lúc chuyển từ vàng -> xanh/đỏ.
        val stableKeyToken = session.questionToken ?: session.answerResult?.token ?: question.id

        if (ordering) {
            // Cái câu chính là câu trả lời, nên cả cái kho từ là cái mặt trả lời -- không có lưới
            // option nào để vẽ và không có option đơn lẻ nào để chọn.
            BattleSentenceBuilder(
                tiles = options,
                placedIds = placedOptionIds,
                state = sentenceState(session),
                onPlace = onPlace,
                onRemove = onRemove,
                onCheck = onCheck,
                enabled = enabled,
            )
        } else if (question.type == ChallengeTypeDto.ASSIST ||
            (!hasImages && question.options.size == 3) ||
            options.any { it.text.length > 16 && it.imageSrc == null }
        ) {
            // Bỏ staggerEnter ở màn Battle tốc độ cao để đáp án luôn hiện tức thì, không nhấp nháy.
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEachIndexed { index, option ->
                    val letter = ('A' + index).toString()
                    BattleOptionCard(
                        text = option.text,
                        state = optionState(option.id, session),
                        onClick = { onSelect(option.id) },
                        enabled = enabled && option.id !in session.removedOptionIds,
                        imagePath = option.imageSrc,
                        onPlayAudio = option.audioSrc?.let { src -> { audio.play(option.text, src) } },
                        animationKey = "$stableKeyToken:${option.id}",
                        choiceLabel = if (option.imageSrc == null) letter else null,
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
                itemsIndexed(options, key = { _, option -> "$stableKeyToken:${option.id}" }) { _, option ->
                    BattleOptionCard(
                        text = option.text,
                        state = optionState(option.id, session),
                        onClick = { onSelect(option.id) },
                        enabled = enabled && option.id !in session.removedOptionIds,
                        imagePath = option.imageSrc,
                        onPlayAudio = option.audioSrc?.let { src -> { audio.play(option.text, src) } },
                        animationKey = "$stableKeyToken:${option.id}",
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
 * hình lesson vẽ trong theme sáng, và màn hình này là chỗ duy nhất mà một bong bóng buộc phải là đá.
 */
@Composable
private fun BattleQuestionBubble(question: String) {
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
private fun AnswerReveal(session: BattleSession) {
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
                    append("Bạn gây ${blow.finalDamage} sát thương")
                    if (blow.comboCount >= 3) append(" (chuỗi x${blow.comboMultiplier})")
                    if (blow.isCritical) append(" — chí mạng!")
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (blow.isCritical) BattleTheme.Ember else BattleTheme.Venom,
                fontWeight = FontWeight.Bold,
            )
        } else {
            // Cố ý không viết "bạn trúng đòn": một câu trả lời sai không còn lấy máu nữa. Cái nó
            // lấy là chuỗi combo và những giây mà monster đằng nào cũng dùng để lấy đà.
            Text(
                text = "Sai rồi — mất chuỗi, và quái vẫn đang lên đòn.",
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

        // Báo rõ đang chờ server đẩy câu tiếp (tránh cảm giác đứng hình khi trả lời sai).
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            color = if (blow != null) BattleTheme.Venom else BattleTheme.Blood,
            trackColor = BattleTheme.Edge.copy(alpha = 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50)),
        )
        Text(
            text = "Đang chuyển sang câu tiếp theo…",
            style = MaterialTheme.typography.labelSmall,
            color = BattleTheme.ParchmentDim,
        )
    }
}

/**
 * Câu đã dựng nên đọc ra thế nào: vẫn đang được trả lời, hay đã được chấm.
 *
 * Một cái câu thì đúng hoặc sai như một khối -- không ô nào của nó đúng một cách riêng lẻ -- nên
 * khác với [optionState], chỗ này chỉ nhìn vào việc câu trả lời có trúng hay không.
 */
private fun sentenceState(session: BattleSession): ChallengeOptionState {
    val result = session.answerResult
    if (result == null || session.hasQuestion) return ChallengeOptionState.NONE
    return if (result.correct) ChallengeOptionState.CORRECT else ChallengeOptionState.WRONG
}

/** Các option giữ trung tính cho tới khi `answer.result` tới -- `question.push` không bao giờ mang
 * theo đáp án. */
private fun optionState(optionId: String, session: BattleSession): ChallengeOptionState {
    val result = session.answerResult
    if (result == null || session.hasQuestion) {
        return when {
            optionId in session.removedOptionIds -> ChallengeOptionState.REMOVED
            optionId in session.myOptionIds -> ChallengeOptionState.SELECTED
            else -> ChallengeOptionState.NONE
        }
    }
    return when {
        optionId in result.correctOptionIds -> ChallengeOptionState.CORRECT
        optionId == result.optionId -> ChallengeOptionState.WRONG
        else -> ChallengeOptionState.NONE
    }
}

private fun poolLabel(session: BattleSession): String = when {
    session.questionsInPool <= 0 -> "—"
    session.poolPass > 0 -> "${session.questionsInPool} câu · vòng ${session.poolPass + 1}"
    else -> "${session.questionsInPool} câu"
}

/** Sân khấu gọn ~24% chiều cao màn hình để ưu tiên không gian cho câu hỏi và đáp án. */
private const val STAGE_FRACTION = 0.24f
private const val HUD_TICK_MS = 100L
/** Khớp với thời gian lao tới của đấu trường, nên một cái thanh vơi đi đúng lúc cú đánh giáng xuống. */
private const val IMPACT_DELAY_MS = 180

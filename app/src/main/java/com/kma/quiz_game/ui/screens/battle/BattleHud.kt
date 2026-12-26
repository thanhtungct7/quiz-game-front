package com.kma.quiz_game.ui.screens.battle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.State
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import com.kma.quiz_game.ui.components.MotionDuration
import com.kma.quiz_game.ui.components.bounceOnTrigger
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.components.shakeOnTrigger
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kma.quiz_game.data.remote.dto.ChallengeOptionDto
import com.kma.quiz_game.data.remote.dto.LoadoutSlotDto
import com.kma.quiz_game.data.remote.dto.PVP_LIFELINE_EFFECTS
import com.kma.quiz_game.ui.components.ChallengeOptionState
import com.kma.quiz_game.ui.components.OptionImage
import com.kma.quiz_game.ui.components.SpeakerButton
import com.kma.quiz_game.ui.components.game.effectDescription
import com.kma.quiz_game.ui.components.game.effectSymbol

/**
 * HUD của riêng trận đấu: đúng những điều khiển mà bộ dùng chung cung cấp, nhưng tạc từ đá thay vì
 * từ giấy.
 *
 * Đây là các bản sao chứ không phải thêm tham số vào các component dùng chung dưới
 * `ui/components/game`, và đó chính là chủ ý. Những cái đó được match duo, bảng xếp hạng và màn
 * hình duo home vẽ trong theme sáng của app; luồn một bảng màu xuyên qua chúng sẽ đặt từng màn hình
 * đó chỉ cách một giá trị mặc định cẩu thả là hoá tối. Không thứ gì trong file này được dùng ngoài
 * một trận đấu PVE.
 */

/**
 * Còn lại bao nhiêu máu, có khung + Ghost HP Bar (vệt sáng trễ đuổi theo khi bị đánh, kiểu game RPG).
 */
@Composable
fun BattleHpBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color? = null,
    height: Dp = 14.dp,
    impactDelayMillis: Int = 0,
) {
    val safe = fraction.coerceIn(0f, 1f)
    val animated = animateFloatAsState(
        targetValue = safe,
        animationSpec = tween(durationMillis = 220, delayMillis = impactDelayMillis),
        label = "battleHp",
    )
    // Lớp ghost trễ thêm 180ms rồi trượt mượt đuổi theo để cảm giác đòn đánh "đã mắt" hơn.
    val ghost = animateFloatAsState(
        targetValue = safe,
        animationSpec = tween(durationMillis = 360, delayMillis = impactDelayMillis + 180),
        label = "battleHpGhost",
    )
    BattleMeter(
        fraction = animated,
        ghostFraction = ghost,
        color = color ?: BattleTheme.healthColor(safe),
        height = height,
        modifier = modifier,
    )
}

/** Mana, trên mức một trăm mà server chặn trần. Dày rõ 10dp để dễ đọc ngang với thanh máu. */
@Composable
fun BattleManaBar(mana: Int, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val safe = (mana.toFloat() / MAX_MANA).coerceIn(0f, 1f)
    val animated = animateFloatAsState(
        targetValue = safe,
        animationSpec = tween(durationMillis = 260),
        label = "battleMana",
    )
    BattleMeter(
        fraction = animated,
        color = BattleTheme.Mana,
        height = height,
        modifier = modifier,
    )
}

/**
 * Một cái thanh: vẽ trực tiếp qua `drawBehind` (0 relayout, 0 recomposition khi máu/mana chạy,
 * đầu bo tròn sắc nét ở mọi mức %).
 */
@Composable
private fun BattleMeter(
    fraction: State<Float>,
    color: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    ghostFraction: State<Float>? = null,
) {
    val fillBrush = remember(color) { BattleTheme.barBrush(color) }
    val ghostColor = remember { Color(0xFFFFE082).copy(alpha = 0.72f) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val outerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                val inset = 1.5.dp.toPx()
                val innerRadius = CornerRadius(
                    (3.dp.toPx() - inset).coerceAtLeast(1.dp.toPx()),
                    (3.dp.toPx() - inset).coerceAtLeast(1.dp.toPx()),
                )
                drawRoundRect(
                    color = BattleTheme.StoneSunken,
                    size = size,
                    cornerRadius = outerRadius,
                )
                val innerW = (size.width - inset * 2f).coerceAtLeast(0f)
                val innerH = (size.height - inset * 2f).coerceAtLeast(0f)
                val f = fraction.value.coerceIn(0f, 1f)
                val g = (ghostFraction?.value ?: 0f).coerceIn(0f, 1f)
                if (g > f && innerW > 0f && innerH > 0f) {
                    val gw = (innerW * g).coerceAtLeast(minOf(innerW, innerH))
                    drawRoundRect(
                        color = ghostColor,
                        topLeft = Offset(inset, inset),
                        size = Size(gw, innerH),
                        cornerRadius = innerRadius,
                    )
                }
                if (f > 0f && innerW > 0f && innerH > 0f) {
                    val fw = (innerW * f).coerceAtLeast(minOf(innerW, innerH))
                    drawRoundRect(
                        brush = fillBrush,
                        topLeft = Offset(inset, inset),
                        size = Size(fw, innerH),
                        cornerRadius = innerRadius,
                    )
                }
                val stroke = 1.dp.toPx()
                drawRoundRect(
                    color = BattleTheme.Edge,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = outerRadius,
                    style = Stroke(width = stroke),
                )
            },
    )
}

/**
 * Một đáp án, dưới dạng một phiến đá. Vẫn năm trạng thái mà card dùng chung có, đọc được bằng màu
 * trong một cái nhìn.
 *
 * Một option có [imagePath] thì được trả lời bằng hình của nó, và từ của nó vẫn ẩn cho tới khi câu
 * trả lời được chấm -- từ đó chính là thứ câu hỏi đang gọi tên. [onPlayAudio] thêm một cái loa vào
 * option nào mang theo bản ghi âm.
 */
@Composable
fun BattleOptionCard(
    text: String,
    state: ChallengeOptionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imagePath: String? = null,
    onPlayAudio: (() -> Unit)? = null,
    animationKey: Any? = text,
    choiceLabel: String? = null,
) {
    val targetBorder = when (state) {
        ChallengeOptionState.NONE -> BattleTheme.Edge
        ChallengeOptionState.SELECTED -> BattleTheme.Gold
        ChallengeOptionState.CORRECT -> BattleTheme.Venom
        ChallengeOptionState.WRONG -> BattleTheme.Blood
        ChallengeOptionState.REMOVED -> BattleTheme.Edge
    }
    val targetContent = when (state) {
        ChallengeOptionState.NONE -> BattleTheme.Parchment
        ChallengeOptionState.SELECTED -> BattleTheme.Gold
        ChallengeOptionState.CORRECT -> BattleTheme.Venom
        ChallengeOptionState.WRONG -> BattleTheme.Blood
        ChallengeOptionState.REMOVED -> BattleTheme.ParchmentFaint
    }
    // Đổi màu tức thì khi server trả CORRECT/WRONG để cắt độ trễ cảm giác từ vàng -> xanh/đỏ.
    val border = targetBorder
    val content = targetContent
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val lit = state != ChallengeOptionState.NONE && state != ChallengeOptionState.REMOVED
    val graded = state == ChallengeOptionState.CORRECT || state == ChallengeOptionState.WRONG
    // Ô bị phao REMOVE_OPTIONS loại mờ biến mất hẳn (alpha = 0f, giữ nguyên slot để các đáp án
    // còn lại không nhảy vị trí hay phóng to), chạy hoàn toàn trên GPU qua graphicsLayer.
    val visibilityAlpha = animateFloatAsState(
        targetValue = if (state == ChallengeOptionState.REMOVED) 0f else 1f,
        animationSpec = tween(durationMillis = 180, easing = MotionDuration.EmphasizedDecelerate),
        label = "optRemovedAlpha",
    )
    val clickableEnabled = enabled && state != ChallengeOptionState.REMOVED
    // Hiệu ứng GPU nhẹ: nhún khi chọn (NONE -> SELECTED), nháy sáng mềm khi chấm đúng/sai.
    val selectPop = remember(animationKey) { Animatable(1f) }
    val flashAlpha = remember(animationKey) { Animatable(0f) }
    var prevState by remember(animationKey) { mutableStateOf(state) }
    LaunchedEffect(state, animationKey) {
        if (state == ChallengeOptionState.SELECTED && prevState == ChallengeOptionState.NONE) {
            selectPop.snapTo(1f)
            selectPop.animateTo(
                1f,
                keyframes {
                    durationMillis = 160
                    0.97f at 50
                    1.015f at 110
                    1f at 160
                },
            )
        } else if (state == ChallengeOptionState.CORRECT && prevState != ChallengeOptionState.CORRECT) {
            flashAlpha.snapTo(0.24f)
            flashAlpha.animateTo(0f, tween(280))
        } else if (state == ChallengeOptionState.WRONG && prevState != ChallengeOptionState.WRONG) {
            flashAlpha.snapTo(0.22f)
            flashAlpha.animateTo(0f, tween(220))
        }
        prevState = state
    }
    val flashColor = if (state == ChallengeOptionState.WRONG) BattleTheme.Blood else BattleTheme.Venom

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = selectPop.value
                scaleX = s
                scaleY = s
                alpha = visibilityAlpha.value
            }
            .pressScale(pressed && clickableEnabled, targetScale = 0.945f)
            .bounceOnTrigger(trigger = state == ChallengeOptionState.CORRECT, resetKey = animationKey)
            .shakeOnTrigger(trigger = state == ChallengeOptionState.WRONG, resetKey = animationKey)
            .clip(BattleTheme.TileShape)
            .background(if (lit || (pressed && clickableEnabled)) BattleTheme.tileLitBrush else BattleTheme.tileBrush)
            .drawBehind {
                val a = flashAlpha.value
                if (a > 0f) {
                    drawRoundRect(
                        color = flashColor.copy(alpha = a),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                }
            }
            .border(
                2.dp,
                if (pressed && clickableEnabled && !lit) BattleTheme.Gold else border,
                BattleTheme.TileShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = clickableEnabled,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(if (imagePath != null) 6.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val statusIcon: @Composable () -> Unit = {
            AnimatedVisibility(
                visible = graded,
                enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                exit = scaleOut(tween(120)) + fadeOut(tween(120)),
            ) {
                Icon(
                    imageVector = if (state == ChallengeOptionState.CORRECT) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.Cancel
                    },
                    contentDescription = if (state == ChallengeOptionState.CORRECT) "Đúng" else "Sai",
                    tint = content,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        val label: @Composable () -> Unit = {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = content,
                textAlign = if (choiceLabel != null) TextAlign.Start else TextAlign.Center,
                textDecoration =
                    if (state == ChallengeOptionState.REMOVED) TextDecoration.LineThrough else null,
            )
        }
        when {
            imagePath != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OptionImage(
                    path = imagePath,
                    contentDescription = if (graded) text else null,
                    modifier = Modifier.clip(BattleTheme.TileShape),
                    fallback = label,
                )
                if (graded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        label()
                        statusIcon()
                    }
                }
            }
            choiceLabel != null -> Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(end = 24.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (lit) border.copy(alpha = 0.22f) else BattleTheme.StoneSunken)
                            .border(1.dp, border, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = choiceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = content,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) { label() }
                    if (onPlayAudio != null) SpeakerButton(onClick = onPlayAudio, tint = content)
                }
                Box(modifier = Modifier.align(Alignment.CenterEnd)) { statusIcon() }
            }
            onPlayAudio != null -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(modifier = Modifier.weight(1f, fill = false)) { label() }
                SpeakerButton(onClick = onPlayAudio, tint = content)
                statusIcon()
            }
            else -> Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) { label() }
                Box(modifier = Modifier.align(Alignment.CenterEnd)) { statusIcon() }
            }
        }
    }
}

/**
 * Ba skill đã trang bị, dưới dạng các ô rune dọc chân panel.
 *
 * Hành vi cố ý giống hệt thanh skill dùng chung: một cú bấm luôn tới được phía gọi kể cả khi skill
 * không niệm được, vì chính cú bấm đó là cách một người chơi hỏi vì sao, và một lần nhấn giữ thì
 * giải thích skill đó làm gì.
 *
 * [isPvp] thu hẹp phần thực sự niệm được lại còn ba "Trợ Lực Tri Thức"
 * ([PVP_LIFELINE_EFFECTS]) mà không ẩn các skill đã trang bị khác -- một ô ngoài tập đó thì vẫn
 * hiện, xám đi kèm một cái ổ khoá, để một người chơi đã dựng một loadout chiến đấu cho PvE thấy nó
 * đi đâu chứ không thấy một cái thanh teo lại một cách bí ẩn. PvE (`BattleScreen`) để tham số này
 * ở mặc định và giữ cả tám hiệu ứng niệm được, theo `duo-game-back/android.md` §6.3.
 */
@Composable
fun BattleSkillDock(
    slots: List<LoadoutSlotDto>,
    mana: Int,
    canCast: Boolean,
    usedCodes: Set<String>,
    onCast: (LoadoutSlotDto) -> Unit,
    modifier: Modifier = Modifier,
    isPvp: Boolean = false,
) {
    var explained by remember { mutableStateOf<LoadoutSlotDto?>(null) }

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (isPvp && slots.isNotEmpty()) {
            Text(
                text = "Trợ Lực Tri Thức",
                style = MaterialTheme.typography.labelMedium,
                color = BattleTheme.ParchmentDim,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                textAlign = TextAlign.Center,
            )
        }

        if (slots.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(BattleTheme.TileShape)
                    .background(BattleTheme.StoneSunken)
                    .border(1.dp, BattleTheme.Edge, BattleTheme.TileShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Chưa trang bị kỹ năng nào",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BattleTheme.ParchmentDim,
                )
            }
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            slots.forEach { slot ->
                val lifeline = !isPvp || slot.effect in PVP_LIFELINE_EFFECTS
                val ready = lifeline && canCast && slot.code !in usedCodes && mana >= slot.manaCost
                val spent = slot.code in usedCodes
                BattleSkillSlot(
                    slot = slot,
                    ready = ready,
                    spent = spent,
                    starved = lifeline && !spent && canCast && mana < slot.manaCost,
                    blocked = !lifeline,
                    onClick = { onCast(slot) },
                    onLongClick = { explained = if (explained == slot) null else slot },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        explained?.let { slot ->
            val blocked = isPvp && slot.effect !in PVP_LIFELINE_EFFECTS
            Text(
                text = if (blocked) {
                    "${slot.name}: chỉ dùng được khi luyện tập, không dùng được trong Đấu 1v1."
                } else {
                    "${slot.name}: ${effectDescription(slot.effect)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = BattleTheme.ParchmentDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun BattleSkillSlot(
    slot: LoadoutSlotDto,
    ready: Boolean,
    spent: Boolean,
    starved: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    blocked: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val border by animateColorAsState(
        targetValue = when {
            pressed -> BattleTheme.Gold
            ready -> BattleTheme.Gold
            else -> BattleTheme.Edge
        },
        label = "battleSkillBorder",
    )

    Column(
        modifier = modifier
            .pressScale(pressed, targetScale = 0.93f)
            .clip(BattleTheme.TileShape)
            .background(if (ready || pressed) BattleTheme.tileLitBrush else BattleTheme.tileBrush)
            .border(2.dp, border, BattleTheme.TileShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .alpha(if (ready) 1f else if (blocked) 0.35f else 0.55f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .height(34.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(50))
                .background(BattleTheme.StoneSunken)
                .border(1.dp, if (ready) BattleTheme.EdgeLit else BattleTheme.Edge, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = if (blocked) "🔒" else effectSymbol(slot.effect), fontSize = 18.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = slot.name,
            style = MaterialTheme.typography.labelMedium,
            color = BattleTheme.Parchment,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = if (blocked) "chỉ PvE" else if (spent) "đã dùng" else "${slot.manaCost} Mana",
            style = MaterialTheme.typography.labelMedium,
            color = when {
                blocked -> BattleTheme.ParchmentFaint
                spent -> BattleTheme.ParchmentFaint
                starved -> Color(0xFF7DD3FC)
                else -> BattleTheme.Mana
            },
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Mặt trả lời của dạng xếp từ ("ghép câu"), bằng đá.
 *
 * Là một bản tương ứng cục bộ của `ui/components/SentenceBuilder`, không phải một lời gọi vào đó:
 * cái kia được màn hình lesson vẽ trong theme sáng của app, và cùng cái luật mà bong bóng thoại ở
 * trên tuân theo cũng áp ở đây -- màn hình này là chỗ duy nhất mà một ô từ buộc phải là đá.
 *
 * Ba dải, theo đúng hình dáng mà mọi app học ngôn ngữ dựng một câu. Câu trả lời ngồi trên các dòng
 * kẻ, dàn ra phía sau các từ chứ không phải quanh chúng: các dòng kẻ lúc nào cũng ở đó, nên một
 * câu trả lời trống vẫn đọc ra là một chỗ để đặt từ vào, và cái câu không đổi hình khi nó đầy dần.
 * Kho từ nằm dưới nó, và một từ đã dùng thì giữ ô của nó ở đó -- một đường viền rỗng -- nên không
 * gì chảy lại dưới một ngón tay đang trên đường tới từ kế tiếp. Nút kiểm tra đóng câu trả lời, và
 * chỉ sáng lên khi mọi ô đã được đặt xuống: một câu dở dang thì không phải một câu, và server từ
 * chối nó chứ không chấm nó là sai.
 */
@Composable
fun BattleSentenceBuilder(
    tiles: List<ChallengeOptionDto>,
    placedIds: List<String>,
    state: ChallengeOptionState,
    onPlace: (String) -> Unit,
    onRemove: (String) -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tilesById = remember(tiles) { tiles.associateBy(ChallengeOptionDto::id) }
    val accent = when (state) {
        ChallengeOptionState.CORRECT -> BattleTheme.Venom
        ChallengeOptionState.WRONG -> BattleTheme.Blood
        else -> BattleTheme.Edge
    }
    val ink = when (state) {
        ChallengeOptionState.CORRECT -> BattleTheme.Venom
        ChallengeOptionState.WRONG -> BattleTheme.Blood
        else -> BattleTheme.Parchment
    }
    val complete = placedIds.size == tiles.size && tiles.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .bounceOnTrigger(trigger = state == ChallengeOptionState.CORRECT, resetKey = tiles, peakScale = 1.02f)
            .shakeOnTrigger(trigger = state == ChallengeOptionState.WRONG, resetKey = tiles),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Các dòng kẻ, nằm sau các từ: vẽ cao đúng bằng một từ mỗi dòng, nên một từ đặt xuống
            // sẽ rơi đúng lên một dòng thay vì lơ lửng giữa hai dòng.
            Column(modifier = Modifier.fillMaxWidth()) {
                repeat(SENTENCE_LINES) {
                    Box(modifier = Modifier.fillMaxWidth().height(SENTENCE_LINE_HEIGHT)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(accent),
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(SENTENCE_LINE_GAP),
            ) {
                placedIds.forEach { id ->
                    val tile = tilesById[id] ?: return@forEach
                    BattleWordChip(
                        text = tile.text,
                        contentColor = ink,
                        borderColor = accent,
                        enabled = enabled,
                        onClick = { onRemove(id) },
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(SENTENCE_LINE_GAP),
        ) {
            tiles.forEach { tile ->
                val used = tile.id in placedIds
                // Từ đã dùng thì giữ ô của nó -- vô hình, nhưng vẫn được đo -- nên cái kho không
                // bao giờ chảy lại giữa lúc đang trả lời.
                Box {
                    BattleWordChip(
                        text = tile.text,
                        contentColor = BattleTheme.Parchment,
                        borderColor = BattleTheme.Edge,
                        enabled = enabled && !used,
                        onClick = { onPlace(tile.id) },
                        modifier = if (used) Modifier.alpha(0f) else Modifier,
                    )
                    if (used) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(BattleTheme.TileShape)
                                .background(BattleTheme.StoneSunken)
                                .border(1.dp, BattleTheme.Edge, BattleTheme.TileShape),
                        )
                    }
                }
            }
        }

        BattleCheckButton(
            enabled = enabled && complete,
            onClick = onCheck,
        )
    }
}

/** Đóng một câu đã dựng. Tối và chưa sáng cho tới khi mọi từ đã xuống. */
@Composable
private fun BattleCheckButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .pressScale(pressed && enabled, targetScale = 0.97f)
            .clip(BattleTheme.TileShape)
            .background(if (enabled) BattleTheme.tileLitBrush else BattleTheme.tileBrush)
            .border(2.dp, if (enabled) BattleTheme.Gold else BattleTheme.Edge, BattleTheme.TileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "KIỂM TRA",
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) BattleTheme.Gold else BattleTheme.ParchmentFaint,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun BattleWordChip(
    text: String,
    contentColor: Color,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .height(SENTENCE_WORD_HEIGHT)
            .pressScale(pressed && enabled, targetScale = 0.94f)
            .clip(BattleTheme.TileShape)
            .background(BattleTheme.tileBrush)
            .border(2.dp, borderColor, BattleTheme.TileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = contentColor)
    }
}

/** Một ô từ, và dòng kẻ nó ngồi trên: dòng kẻ cao bằng một từ cộng với khoảng trống dưới nó. */
private val SENTENCE_WORD_HEIGHT = 38.dp
private val SENTENCE_LINE_GAP = 6.dp
private val SENTENCE_LINE_HEIGHT = SENTENCE_WORD_HEIGHT + SENTENCE_LINE_GAP

/** Câu trả lời được kẻ bao nhiêu dòng. Hai dòng là đủ cho câu dài nhất trong kho. */
private const val SENTENCE_LINES = 2

/** Mốc trần mana của server; cái thanh cần một giá trị cực đại mà session thì chỉ mang theo lượng
 * hiện có. */
private const val MAX_MANA = 100

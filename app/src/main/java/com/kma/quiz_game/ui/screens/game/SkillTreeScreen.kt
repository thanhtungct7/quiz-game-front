package com.kma.quiz_game.ui.screens.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.remote.dto.SkillLockReason
import com.kma.quiz_game.data.remote.dto.SkillNodeDto
import com.kma.quiz_game.data.remote.dto.SkillUnlockKind
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonSize
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.bounceOnTrigger
import com.kma.quiz_game.ui.components.pressScale
import com.kma.quiz_game.ui.components.game.effectDescription
import com.kma.quiz_game.ui.components.game.effectSymbol
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.ShapeFull
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.extendedColors

/**
 * Cây skill.
 *
 * Dàn ra thành các dải theo bậc chứ không phải thành một đồ thị vẽ ra với các cạnh. Một bậc *chính
 * là* độ sâu của một nút, nên chia dải đã đặt mọi nút cha lên trên các nút con của nó rồi; rồi mỗi
 * nút tự gọi tên nút cha mà nó mở ra từ đó. Trên một chiếc điện thoại thì cách đó đọc tốt hơn một
 * canvas kéo qua lại được, và nó giữ các phần mô tả dài -- thứ vốn là nội dung thật -- ở trọn
 * chiều rộng.
 *
 * Năm lý do khoá được viết thành năm câu khác nhau, và đó là cố ý. Dùng "Chưa mở khoá" cho tất cả
 * sẽ ẩn đi cái quan trọng nhất: một chiêu cuối mua bằng việc học chứ không bằng vàng, thứ cần một
 * unit đã hoàn thành và không mua được ở bất cứ giá nào.
 */
@Composable
fun SkillTreeScreen(
    onBack: () -> Unit,
    onOpenLoadout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SkillTreeViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()
    val ext = MaterialTheme.extendedColors

    Column(modifier = modifier.fillMaxSize()) {
        // Header chuẩn có nút Quay lại thay cho nút XONG dưới đáy
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val haptic = LocalHapticFeedback.current
            val loadoutIx = remember { MutableInteractionSource() }
            val loadoutPressed by loadoutIx.collectIsPressedAsState()
            IconButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
            }
            Text(
                text = "Cây kỹ năng",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenLoadout()
                },
                interactionSource = loadoutIx,
                modifier = Modifier.pressScale(loadoutPressed, targetScale = 0.93f),
            ) { Text("Gắn kỹ năng") }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Cấp ${state.tree?.level ?: 1}",
                style = MaterialTheme.typography.labelMedium,
                color = ext.success,
                modifier = Modifier
                    .clip(ShapeFull)
                    .background(ext.successContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Text(
                text = "${state.tree?.gold ?: 0} vàng",
                style = MaterialTheme.typography.labelMedium,
                color = ext.warning,
                modifier = Modifier
                    .clip(ShapeFull)
                    .background(ext.warningContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

            state.tree == null -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = state.errorMessage ?: "Không tải được cây kỹ năng.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(16.dp))
                DuoButton(text = "Thử lại", onClick = viewModel::load)
            }

            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val tierList = state.tiers.toList()
                tierList.forEachIndexed { tierIndex, (tier, nodes) ->
                    if (tierIndex > 0) {
                        val connectorColor = if (nodes.any { it.owned || it.unlockable }) {
                            ext.success
                        } else {
                            ext.lockedBorder
                        }
                        item(key = "connector-$tier") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 34.dp),
                            ) {
                                Canvas(modifier = Modifier.height(22.dp).width(4.dp)) {
                                    drawLine(
                                        color = connectorColor,
                                        start = Offset(size.width / 2f, 0f),
                                        end = Offset(size.width / 2f, size.height),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = if (nodes.any { it.owned || it.unlockable }) {
                                            null
                                        } else {
                                            PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item(key = "tier-$tier") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                        ) {
                            Text(
                                text = "Bậc $tier",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.premium,
                                modifier = Modifier
                                    .clip(ShapeFull)
                                    .background(ext.premiumContainer)
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    items(nodes.size, key = { nodes[it].id }) { index ->
                        SkillNodeCard(
                            node = nodes[index],
                            isUnlocking = state.unlocking == nodes[index].id,
                            onUnlock = { viewModel.unlock(nodes[index]) },
                        )
                    }
                }
            }
        }

        state.justUnlocked?.let { name ->
            Text(
                text = "Đã mở khoá $name. Nhớ trang bị nó vào thanh kỹ năng!",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.success,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(ShapeXl)
                    .background(ext.successContainer)
                    .padding(12.dp),
            )
        }
        state.errorMessage?.takeIf { state.tree != null }?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.error,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            TextButton(onClick = viewModel::dismissError) { Text("Đã hiểu") }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SkillNodeCard(node: SkillNodeDto, isUnlocking: Boolean, onUnlock: () -> Unit) {
    val ext = MaterialTheme.extendedColors
    val accent = when {
        node.owned -> ext.success
        node.unlockable -> ext.premium
        else -> ext.lockedBorder
    }
    val cardBg = when {
        node.owned -> ext.successContainer.copy(alpha = 0.45f)
        node.unlockable -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val badgeBg = when {
        node.owned -> ext.successContainer
        node.unlockable -> ext.premiumContainer
        else -> ext.locked
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bounceOnTrigger(trigger = node.owned, resetKey = node.id, peakScale = 1.03f)
            .clip(ShapeXl)
            .background(cardBg)
            .border(width = 2.dp, color = accent, shape = ShapeXl)
            .padding(14.dp)
            .alpha(if (node.owned || node.unlockable) 1f else 0.78f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = effectSymbol(node.effect), fontSize = 22.sp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = node.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(ext.infoContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = ext.info,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "${node.manaCost} Mana",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.info,
                        )
                    }
                    Text(
                        text = effectDescription(node.effect),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (node.equippedSlot != null) {
                Text(
                    text = "Ô ${node.equippedSlot + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.success,
                    modifier = Modifier
                        .clip(ShapeFull)
                        .background(ext.successContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = node.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        node.parentCode?.let { parent ->
            Text(
                text = "↳ mở từ $parent",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Spacer(Modifier.height(10.dp))
        when {
            node.owned -> Text(
                text = "Đã sở hữu",
                style = MaterialTheme.typography.labelMedium,
                color = ext.success,
                modifier = Modifier
                    .clip(ShapeFull)
                    .background(ext.successContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )

            node.unlockable -> DuoButton(
                text = if (node.goldPrice > 0) "Mở khoá · ${node.goldPrice} vàng" else "Mở khoá",
                onClick = onUnlock,
                isLoading = isUnlocking,
                size = DuoButtonSize.Small,
            )

            else -> Text(
                text = node.lockNote(),
                style = MaterialTheme.typography.bodySmall,
                color = if (node.unlockKind == SkillUnlockKind.UNIT_COMPLETION) ext.info else ext.warning,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Vì sao nút này đang đóng, nói theo đúng ngôn từ của người chơi.
 *
 * `NEEDS_UNIT` là cái không được phép gộp chung với những cái khác: nó không phải một cái giá, nó
 * là một unit của khoá học, và đường tới nó là việc học chứ không phải vàng.
 */
private fun SkillNodeDto.lockNote(): String = when (lockedReason) {
    SkillLockReason.WRONG_CLASS -> "Chỉ dành cho lớp khác"
    SkillLockReason.NEEDS_PARENT -> "Cần mở khoá ${parentCode ?: "kỹ năng trước"} trước"
    SkillLockReason.NEEDS_LEVEL -> "Cần đạt cấp $unlockLevel"
    SkillLockReason.NEEDS_GOLD -> "Cần $goldPrice vàng"
    SkillLockReason.NEEDS_UNIT -> "Học xong toàn bộ một unit để mở — không mua được bằng vàng"
    else -> "Chưa mở khoá được"
}

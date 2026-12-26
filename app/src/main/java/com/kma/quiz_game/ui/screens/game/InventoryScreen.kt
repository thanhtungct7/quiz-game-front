package com.kma.quiz_game.ui.screens.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.R
import com.kma.quiz_game.data.remote.dto.EquipmentSlot
import com.kma.quiz_game.data.remote.dto.ItemDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.components.game.ItemIcon
import com.kma.quiz_game.ui.components.game.RewardCard
import com.kma.quiz_game.ui.components.game.RewardRow
import com.kma.quiz_game.ui.components.game.rarityColor
import com.kma.quiz_game.ui.components.game.rarityLabel
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ShapeXl

/**
 * Trang bị: ba ô, và những cái hòm đã lấp chúng.
 *
 * Card tổng ngồi trên các ô vì nó là thứ duy nhất ở đây có tác dụng gì -- các con số của riêng một
 * vật phẩm chỉ có ý nghĩa thông qua phần tổng bị chặn trần mà lần trả thưởng kế tiếp được tính ra
 * từ đó. Skin mua ở shop cũng rơi vào đây, trong bộ sưu tập bên dưới các ô.
 */
@Composable
fun InventoryScreen(onPlayDuo: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: InventoryViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()

    // Đọc lại ở mỗi lần vào: một lần mua trong tab Cửa hàng là thêm vào bộ sưu tập này, mà view
    // model thì sống sót qua cú đổi tab vốn sẽ tải lại nó.
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        Text(text = "Trang bị", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Rương rơi ra sau mỗi trận. Trang bị cộng thêm % EXP và Vàng cho mỗi bài học " +
                "hay trận đấu bạn hoàn thành — không đổi kết quả trận đấu.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        if (state.isLoading && state.inventory == null) {
            Box(Modifier.fillMaxWidth().height(200.dp), Alignment.Center) { CircularProgressIndicator() }
        }

        val inventory = state.inventory
        if (inventory != null && inventory.items.isEmpty()) {
            EmptyWardrobe(onPlayDuo = onPlayDuo)
        } else if (inventory != null) {
            RewardCard {
                RewardRow("EXP thưởng", "+${percent(inventory.bonusExpPermille)}", Green500)
                RewardRow("Vàng thưởng", "+${percent(inventory.bonusGoldPermille)}", Indigo500)
            }
            Spacer(Modifier.height(20.dp))

            SlotSection("Vũ khí", state.forSlot(EquipmentSlot.WEAPON), viewModel::toggle)
            SlotSection("Giáp", state.forSlot(EquipmentSlot.ARMOR), viewModel::toggle)
            SlotSection("Phụ kiện", state.forSlot(EquipmentSlot.TRINKET), viewModel::toggle)

            if (state.skins.isNotEmpty()) {
                SectionTitle("Trang phục")
                Text(
                    text = "Đổi bộ đồ của nhân vật trên thẻ hồ sơ. " +
                        "Không mặc gì thì về bộ mặc định, màu theo bậc CEFR.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.skins.forEach { item ->
                    SkinRow(
                        item = item,
                        worn = state.isWorn(item),
                        onClick = { viewModel.toggleSkin(item) },
                    )
                }
            }

            if (state.cards.isNotEmpty()) {
                SectionTitle("Sưu tầm")
                state.cards.forEach { item ->
                    Text(
                        text = "${item.name} · ${rarityLabel(item.rarity)}" +
                            if (item.quantity > 1) " ×${item.quantity}" else "",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }

        state.errorMessage?.let { message ->
            Spacer(Modifier.height(12.dp))
            Text(text = message, color = Rose500, style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton(onClick = viewModel::dismissError) { Text("Đã hiểu") }
                TextButton(onClick = viewModel::load) { Text("Tải lại") }
            }
        }
    }
}

/**
 * Một trạng thái rỗng duy nhất cho cả tủ đồ chứ không phải một dòng rỗng dưới từng ô trong ba ô, và
 * lấy đường vào một match làm hành động của nó: tải lại thì không bao giờ lấp đầy một cái tủ rỗng,
 * một cái hòm thì có.
 */
@Composable
private fun EmptyWardrobe(onPlayDuo: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.mascot),
            contentDescription = null,
            modifier = Modifier.size(88.dp),
        )
        Text(
            text = "Tủ đồ còn trống",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Đánh xong một trận là có rương. Mở rương đầu tiên để nhận trang bị.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        DuoButton(text = "Vào đấu", onClick = onPlayDuo)
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** Một skin thì được mặc, không phải được trang bị: không ô nào, không bonus nào, và mỗi lần chỉ một cái. */
@Composable
private fun SkinRow(item: ItemDto, worn: Boolean, onClick: () -> Unit) {
    val color = rarityColor(item.rarity)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(width = 2.dp, color = if (worn) Green500 else color, shape = ShapeXl)
            .tactileClickable(targetScale = 0.96f, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ItemIcon(code = item.code, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = rarityLabel(item.rarity),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
        Text(
            text = if (worn) "Đang mặc" else "Mặc",
            style = MaterialTheme.typography.labelLarge,
            color = if (worn) Green500 else Indigo500,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SlotSection(title: String, items: List<ItemDto>, onToggle: (ItemDto) -> Unit) {
    SectionTitle(title)
    if (items.isEmpty()) {
        Text(
            text = "Trống",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    items.forEach { item -> ItemRow(item = item, onClick = { onToggle(item) }) }
}

@Composable
private fun ItemRow(item: ItemDto, onClick: () -> Unit) {
    val color = rarityColor(item.rarity)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                width = 2.dp,
                color = if (item.equipped) Green500 else color,
                shape = ShapeXl,
            )
            .tactileClickable(targetScale = 0.96f, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ItemIcon(code = item.code)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = rarityLabel(item.rarity) + " · " + item.bonusLine(),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
        Text(
            text = if (item.equipped) "Đang dùng" else "Trang bị",
            style = MaterialTheme.typography.labelLarge,
            color = if (item.equipped) Green500 else Indigo500,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Chỉ những con số mà vật phẩm này thực sự dịch được -- một bonus bằng không thì bỏ ra chứ không
 * hiện thành +0. */
private fun ItemDto.bonusLine(): String {
    val parts = buildList {
        if (bonusExpPermille != 0) add("+${percent(bonusExpPermille)} EXP")
        if (bonusGoldPermille != 0) add("+${percent(bonusGoldPermille)} Vàng")
    }
    return if (parts.isEmpty()) "đồ sưu tầm" else parts.joinToString(", ")
}

private fun percent(permille: Int): String = "${"%.1f".format(permille / 10f)}%"

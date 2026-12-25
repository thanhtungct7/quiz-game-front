package com.kma.quiz_game.ui.screens.game

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Tab thứ 4 của thanh điều hướng dưới, "Nhân vật": người bạn đồng hành nhân vật và mọi thứ đang sở
 * hữu hay đang mặc.
 *
 * Ba tab con sau một hàng chia đoạn chứ không phải ba route, theo `duo-game-back/android.md` §3B /
 * §6.2 -- trang bị, các món đã mua và class đều là "nhân vật của tôi ngay lúc này là ai", không
 * phải ba điểm đến riêng để điều hướng qua lại.
 *
 * [InventoryScreen], [ShopScreen] và [ClassPickerScreen] được dùng lại y nguyên: mỗi cái vốn đã là
 * một `Column` cuộn duy nhất mà không có `Scaffold` riêng, nên chúng rơi vào một tab con mà không
 * cần sửa gì. Tủ đồ và Cửa hàng là hai góc nhìn của cùng một bộ sưu tập -- thứ một cái hòm đã rơi
 * ra và thứ vàng còn có thể thêm vào đó -- mà đó là lý do còn lại để chúng thuộc về sau một hàng tab.
 */
@Composable
fun CharacterHubScreen(onPlayDuo: () -> Unit, modifier: Modifier = Modifier) {
    var selectedTab by remember { mutableStateOf(CharacterHubTab.WARDROBE) }

    Column(modifier = modifier.fillMaxSize()) {
        CharacterHubTabRow(
            selected = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        when (selectedTab) {
            CharacterHubTab.WARDROBE -> InventoryScreen(onPlayDuo = onPlayDuo, modifier = Modifier.weight(1f))
            CharacterHubTab.CLASS -> ClassPickerScreen(onBack = null, modifier = Modifier.weight(1f))
            CharacterHubTab.SHOP -> ShopScreen(modifier = Modifier.weight(1f))
        }
    }
}

private enum class CharacterHubTab { WARDROBE, SHOP, CLASS }

@Composable
private fun CharacterHubTabRow(
    selected: CharacterHubTab,
    onSelect: (CharacterHubTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    TabRow(
        selectedTabIndex = selected.ordinal,
        modifier = modifier.clip(RoundedCornerShape(14.dp)),
    ) {
        CharacterHubTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(tab)
                },
                text = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (tab == selected) FontWeight.Bold else FontWeight.Normal,
                    )
                },
            )
        }
    }
}

private val CharacterHubTab.label: String
    get() = when (this) {
        CharacterHubTab.WARDROBE -> "Tủ đồ"
        CharacterHubTab.SHOP -> "Cửa hàng"
        CharacterHubTab.CLASS -> "Trường phái"
    }

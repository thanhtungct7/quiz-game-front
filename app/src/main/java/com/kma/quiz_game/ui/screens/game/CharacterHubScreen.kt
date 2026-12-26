package com.kma.quiz_game.ui.screens.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kma.quiz_game.ui.components.MotionDuration
import com.kma.quiz_game.ui.components.SegmentedTabRow
import com.kma.quiz_game.ui.theme.ambientWash
import com.kma.quiz_game.ui.theme.extendedColors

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .ambientWash(MaterialTheme.extendedColors.premium),
    ) {
        SegmentedTabRow(
            labels = CharacterHubTab.entries.map { it.label },
            selectedIndex = selectedTab.ordinal,
            onSelect = { selectedTab = CharacterHubTab.entries[it] },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                val easing = MotionDuration.EmphasizedDecelerate
                (fadeIn(tween(160, easing = easing)) +
                    slideInHorizontally(tween(160, easing = easing)) { dir * (it / 12) })
                    .togetherWith(fadeOut(tween(90, easing = easing)))
                    .using(null)
            },
            label = "characterHubTab",
            modifier = Modifier.weight(1f),
        ) { tab ->
            when (tab) {
                CharacterHubTab.WARDROBE -> InventoryScreen(onPlayDuo = onPlayDuo, modifier = Modifier.fillMaxSize())
                CharacterHubTab.CLASS -> ClassPickerScreen(onBack = null, modifier = Modifier.fillMaxSize())
                CharacterHubTab.SHOP -> ShopScreen(modifier = Modifier.fillMaxSize())
            }
        }
    }
}

private enum class CharacterHubTab { WARDROBE, SHOP, CLASS }

private val CharacterHubTab.label: String
    get() = when (this) {
        CharacterHubTab.WARDROBE -> "Tủ đồ"
        CharacterHubTab.SHOP -> "Cửa hàng"
        CharacterHubTab.CLASS -> "Trường phái"
    }

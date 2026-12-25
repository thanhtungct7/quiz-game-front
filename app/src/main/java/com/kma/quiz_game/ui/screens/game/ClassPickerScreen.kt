package com.kma.quiz_game.ui.screens.game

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kma.quiz_game.data.remote.dto.GameClassDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.DuoButtonVariant
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.rememberAppViewModelFactory
import androidx.compose.ui.graphics.Color
import com.kma.quiz_game.ui.components.profile.HeroPortrait
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Indigo500
import com.kma.quiz_game.ui.theme.Orange400
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.ShapeXl
import com.kma.quiz_game.ui.theme.Sky500

/**
 * Màn chọn class: khối chỉ số mà một người chơi mang vào mọi trận đấu, PvP và PvE như nhau.
 *
 * Ba class được hiện cạnh nhau chứ không phải mỗi lần một cái vì lựa chọn này hoàn toàn là một
 * phép so sánh -- nhiều máu hơn, so với nhiều sát thương hơn, so với nhiều mana mở đầu hơn -- và
 * một băng chuyền sẽ ẩn đi đúng những con số đang được đem ra đánh đổi. Giờ chúng nằm trên một
 * hàng (không xếp dọc) để cùng một layout vừa với cả cái deep link toàn màn hình cũ lẫn tab con
 * "Trường phái" của Character Hub (xem `duo-game-back/android.md` §6.2) mà không phải bảo trì hai
 * thiết kế.
 *
 * Phần xác nhận không phải thủ tục cho có. Lần chọn đầu thì miễn phí, nhưng mọi lần sau đều tốn
 * vàng *và xoá sạch các skill đã trang bị*, mà mất một thanh skill dựng công phu vì một cú bấm lỡ
 * thì không phải thứ một lệnh hoàn tác sửa được.
 *
 * [onBack] là `null` khi cái này được nhúng trong một tab chứ không phải được đẩy lên như một route
 * riêng: không có back stack nào để pop, nên cái nút "Xong" ở cuối -- thứ chỉ tồn tại để rời khỏi
 * route đó -- được bỏ ra chứ không nối vào một hàm rỗng.
 */
@Composable
fun ClassPickerScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val viewModel: ClassPickerViewModel = viewModel(factory = rememberAppViewModelFactory())
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        Text(text = "Trường phái", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Trường phái quyết định máu, sát thương, giáp và mana khởi đầu của bạn trong mọi trận đấu.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        if (state.isLoading) {
            Box(Modifier.fillMaxWidth().height(200.dp), Alignment.Center) { CircularProgressIndicator() }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.classes.forEach { gameClass ->
                ClassCard(
                    gameClass = gameClass,
                    onClick = { viewModel.select(gameClass) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (state.hasClass) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Đổi trường phái tốn $CLASS_CHANGE_COST vàng và xoá thanh kỹ năng đang trang bị. " +
                    "Kỹ năng đã mở khoá thì không mất.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Vàng hiện có: ${state.profile?.gold ?: 0}",
                style = MaterialTheme.typography.titleMedium,
                color = Orange400,
                fontWeight = FontWeight.Bold,
            )
        }

        state.errorMessage?.let { message ->
            Spacer(Modifier.height(12.dp))
            Text(text = message, color = Rose500, style = MaterialTheme.typography.bodyMedium)
            // Có cả "Tải lại" chứ không chỉ "Đã hiểu", đúng cặp nút mà shop và tủ đồ cung cấp:
            // thất bại rơi vào đây là một lần tải thất bại, và đóng nó đi sẽ để màn hình trống
            // trơn mà không có đường về nào khác ngoài rời tab.
            Row {
                TextButton(onClick = viewModel::dismissError) { Text("Đã hiểu") }
                TextButton(onClick = viewModel::load) { Text("Tải lại") }
            }
        }

        if (onBack != null) {
            Spacer(Modifier.height(20.dp))
            DuoButton(text = "Xong", onClick = onBack, variant = DuoButtonVariant.Outline)
        }
    }

    state.pending?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissConfirm,
            title = { Text(if (state.hasClass) "Đổi sang ${pending.name}?" else "Chọn ${pending.name}?") },
            text = {
                Text(
                    if (!state.hasClass) {
                        "Lần chọn đầu tiên miễn phí."
                    } else if (state.canAfford) {
                        "Tốn $CLASS_CHANGE_COST vàng và thanh kỹ năng sẽ bị xoá sạch."
                    } else {
                        "Bạn không đủ $CLASS_CHANGE_COST vàng."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = state.canAfford && !state.isSaving,
                    onClick = { viewModel.confirm { onBack?.invoke() } },
                ) { Text("Xác nhận") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissConfirm) { Text("Huỷ") } },
        )
    }
}

@Composable
private fun ClassCard(gameClass: GameClassDto, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(ShapeXl)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                width = 2.dp,
                color = if (gameClass.isCurrent) Green500 else MaterialTheme.colorScheme.outline,
                shape = ShapeXl,
            )
            .tactileClickable(enabled = !gameClass.isCurrent, targetScale = 0.95f, onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (gameClass.isCurrent) {
            Text(
                text = "Đang dùng",
                style = MaterialTheme.typography.labelSmall,
                color = Green500,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
        }
        // Nhân vật, không chỉ là các con số. Một môn phái là một sprite trước khi nó là một khối
        // chỉ số, và tới khi có đoạn này thì cách duy nhất để biết mình đã chọn gì là bắt đầu một
        // trận đấu.
        HeroPortrait(
            modifier = Modifier
                .fillMaxWidth()
                .height(PORTRAIT_HEIGHT),
            glow = classGlow(gameClass.code),
            classCode = gameClass.code,
            // Chỉ cái đang chọn mới chạy vòng lặp đứng im: ba vòng lặp sprite trên một màn hình là
            // quá nhiều chuyển động cho một quyết định cần được đọc trong tĩnh lặng.
            animated = gameClass.isCurrent,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = gameClass.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = gameClass.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatCell("Máu", "${gameClass.maxHp}", Green500)
            // Sát thương mà một câu trả lời đúng thực sự gây ra, không phải hệ số nhân đứng sau nó:
            // đây là con số mà người chơi đem cân với HP ở dòng trên, mà "x0,90" thì chẳng cân được
            // với gì cả. Cùng màu và cùng cách ghép đôi như card profile, để hai màn hình đọc ra
            // như một hệ thống. `damagePermille` cố ý không được vẽ: nó là cùng dữ kiện đó nhưng ở
            // một dạng mà không ai đang chọn class dùng được.
            //
            // Các nhãn mỗi cái chỉ một từ ngắn vì ba cái card chia nhau chiều rộng một chiếc điện
            // thoại: khoảng 76dp chữ cho mỗi card, mà "Sát thương" thì tràn, xuống dòng thứ hai và
            // để cái hàng đó cao hơn ba hàng quanh nó. Câu ở đầu màn hình gọi tên cả bốn chỉ số
            // theo đúng thứ tự này, nên các từ ngắn vẫn có một chỗ để đọc ra đầy đủ.
            StatCell("Công", "${gameClass.atk}", Rose500)
            StatCell("Giáp", "${gameClass.defence}", Sky500)
            StatCell("Mana", "${gameClass.startingMana}", Indigo500)
        }
    }
}

/** Mỗi môn phái một màu, để ba cái bệ không cùng phát ra một thứ ánh sáng. */
private fun classGlow(code: String): Color = when (code.uppercase()) {
    "WARRIOR" -> Rose500
    "MAGE" -> Indigo500
    else -> Green500
}

/**
 * Một chỉ số, nhãn bên trái và con số bên phải.
 *
 * Cả hai nửa đều bị giữ trong một dòng. Trong một cái card rộng một phần ba chiếc điện thoại thì
 * chẳng có chiều rộng nào để thừa, và một cái nhãn xuống dòng thì không chỉ trông chật chội: nó
 * đẩy chính cái hàng của mình cao hơn ba hàng bên cạnh, nên bốn con số thôi thẳng hàng với nhau
 * qua ba cái card và cái phép so sánh mà màn hình này tồn tại để làm thì trở nên khó đọc hơn. Nhãn
 * là nửa chịu nhường -- nó lấy phần mà con số để lại (`fill = false`, nên một nhãn ngắn vẫn tựa
 * vào rìa bên trái) và bị cắt bằng dấu ba chấm chứ không xuống dòng, vì một từ bị cắt thì vẫn đọc
 * được khi đặt cạnh một con số còn nguyên, còn một con số bị cắt thì sẽ là một lời nói dối.
 */
@Composable
private fun StatCell(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/** Đủ cao để đọc được cái bóng người, đủ thấp để ba cái vừa một hàng trên một chiếc điện thoại. */
private val PORTRAIT_HEIGHT = 96.dp

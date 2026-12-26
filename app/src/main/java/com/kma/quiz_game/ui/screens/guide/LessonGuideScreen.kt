package com.kma.quiz_game.ui.screens.guide

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.kma.quiz_game.ui.components.TactileIconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kma.quiz_game.DuoGameApplication
import com.kma.quiz_game.data.remote.dto.GrammarTipDto
import com.kma.quiz_game.data.remote.dto.WordCardDto
import com.kma.quiz_game.ui.components.DuoButton
import com.kma.quiz_game.ui.components.OptionImage
import com.kma.quiz_game.ui.components.SpeakerButton
import com.kma.quiz_game.ui.components.rememberOptionAudioPlayer
import com.kma.quiz_game.ui.components.tactileClickable
import com.kma.quiz_game.ui.theme.Green500
import com.kma.quiz_game.ui.theme.Rose500
import com.kma.quiz_game.ui.theme.Sky500
import kotlinx.coroutines.launch

/**
 * Học trước trận: mẹo và thẻ từ của đúng những gì trận sắp tới sẽ hỏi.
 *
 * Luôn bỏ qua được, và tự bỏ qua khi lesson không có gì để dạy hoặc khi không tải được -- nó giúp
 * cho trận đánh chứ không bao giờ được chặn đường vào trận.
 */
@Composable
fun LessonGuideScreen(lessonId: String, onStartBattle: () -> Unit, onExit: () -> Unit) {
    val app = LocalContext.current.applicationContext as DuoGameApplication
    val viewModel: LessonGuideViewModel = viewModel(
        key = "guide-$lessonId",
        factory = viewModelFactory { initializer { LessonGuideViewModel(lessonId, app.learnRepository) } },
    )
    val state by viewModel.uiState.collectAsState()

    when (val current = state) {
        is LessonGuideUiState.Ready -> GuidePager(current.pages, onStartBattle, onExit)

        else -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            if (current == LessonGuideUiState.Skip) LaunchedEffect(Unit) { onStartBattle() }
        }
    }
}

@Composable
private fun GuidePager(pages: List<GuidePage>, onStartBattle: () -> Unit, onExit: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == pages.lastIndex

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TactileIconButton(onClick = onExit) { Icon(Icons.Filled.Close, contentDescription = "Thoát") }
            Column(Modifier.weight(1f)) {
                Text("Học trước trận", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Những gì trận sắp tới sẽ dùng đến",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!isLast) TextButton(onClick = onStartBattle) { Text("Bỏ qua") }
        }
        if (pages.size > 1) {
            LinearProgressIndicator(
                progress = { (pager.currentPage + 1f) / pages.size },
                color = Green500,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (val page = pages[index]) {
                    is GuidePage.Tips -> TipsPage(page.tips)
                    is GuidePage.Phrases -> PhrasesPage(page.phrases)
                    is GuidePage.Word -> WordPage(page.card)
                }
            }
        }
        DuoButton(
            text = if (isLast) "Vào trận" else "Tiếp",
            onClick = {
                if (isLast) onStartBattle() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun GuideCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** Một mẹo thì mở sẵn. Bài ôn tập có nhiều mẹo, nên chỉ mở cái đầu và để người học chọn cái cần. */
@Composable
private fun TipsPage(tips: List<GrammarTipDto>) {
    tips.forEachIndexed { index, tip ->
        var expanded by rememberSaveable(tip.title) { mutableStateOf(index == 0) }
        GuideCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (tips.size > 1) {
                    Modifier.tactileClickable(targetScale = 0.98f) { expanded = !expanded }
                } else {
                    Modifier
                },
            ) {
                Text(
                    tip.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (tips.size > 1) {
                    Icon(
                        if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) "Thu gọn" else "Mở ra",
                    )
                }
            }
            if (expanded) TipBody(tip)
        }
    }
}

/** Nội dung một mẹo ngữ pháp. Dùng lại ở màn thống kê ngữ pháp. */
@Composable
internal fun TipBody(tip: GrammarTipDto) {
    Text(tip.rule, style = MaterialTheme.typography.bodyLarge)
    if (tip.signal.isNotBlank()) {
        Text(
            "Dấu hiệu: ${tip.signal}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (tip.examples.isNotEmpty()) {
        Text("Ví dụ", style = MaterialTheme.typography.labelLarge, color = Sky500, fontWeight = FontWeight.Bold)
        tip.examples.forEach { Bilingual(it.en, it.vi) }
    }
    if (tip.mistakes.isNotEmpty()) {
        Text("Hay nhầm", style = MaterialTheme.typography.labelLarge, color = Rose500, fontWeight = FontWeight.Bold)
        tip.mistakes.forEach {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("✗ ${it.wrong}", style = MaterialTheme.typography.bodyLarge, color = Rose500)
                Text("✓ ${it.right}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    it.why,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Bilingual(english: String, vietnamese: String?) {
    Column {
        Text(english, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        if (!vietnamese.isNullOrBlank()) {
            Text(
                vietnamese,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PhrasesPage(phrases: List<WordCardDto>) {
    GuideCard {
        Text("Các cụm sẽ gặp", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        phrases.forEachIndexed { index, phrase ->
            if (index > 0) HorizontalDivider()
            Bilingual(phrase.text, phrase.meaningVi)
        }
    }
}

@Composable
private fun WordPage(card: WordCardDto) {
    val audio = rememberOptionAudioPlayer(card.audioSrc != null)
    GuideCard {
        card.imageSrc?.let { OptionImage(path = it, contentDescription = null) {} }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(card.text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            card.audioSrc?.let { SpeakerButton(onClick = { audio.play(card.text, it) }, tint = Sky500) }
        }
        card.ipa?.let {
            Text(
                "/$it/",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            card.meaningVi,
            style = MaterialTheme.typography.titleMedium,
            color = Green500,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        card.meaningEn?.let {
            HorizontalDivider()
            Text(it, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        }
        card.example?.let {
            HorizontalDivider()
            Bilingual(it, card.exampleVi)
        }
    }
}

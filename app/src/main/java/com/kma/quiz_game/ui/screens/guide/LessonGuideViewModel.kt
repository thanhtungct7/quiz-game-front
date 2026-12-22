package com.kma.quiz_game.ui.screens.guide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.GrammarTipDto
import com.kma.quiz_game.data.remote.dto.LessonGuideDto
import com.kma.quiz_game.data.remote.dto.WordCardDto
import com.kma.quiz_game.data.repository.LearnRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Người học đang chờ vào trận, nên phần học không được giữ họ lại lâu hơn mức này. */
private const val LOAD_TIMEOUT_MILLIS = 6_000L

sealed interface GuidePage {
    data class Tips(val tips: List<GrammarTipDto>) : GuidePage

    /** Các cụm chỉ có chữ và nghĩa: đọc gọn trong một trang, không đáng một lần vuốt mỗi cụm. */
    data class Phrases(val phrases: List<WordCardDto>) : GuidePage

    data class Word(val card: WordCardDto) : GuidePage
}

/** Mẹo trước, rồi tới các cụm từ, rồi mỗi từ một thẻ. */
internal fun guidePages(guide: LessonGuideDto): List<GuidePage> {
    val (cards, phrases) = guide.words.partition { it.meaningEn != null || it.imageSrc != null }
    return buildList {
        if (guide.tips.isNotEmpty()) add(GuidePage.Tips(guide.tips))
        if (phrases.isNotEmpty()) add(GuidePage.Phrases(phrases))
        cards.forEach { add(GuidePage.Word(it)) }
    }
}

sealed interface LessonGuideUiState {
    data object Loading : LessonGuideUiState

    data class Ready(val pages: List<GuidePage>) : LessonGuideUiState

    /** Không có gì để dạy, hoặc không tải được: vào thẳng trận. */
    data object Skip : LessonGuideUiState
}

class LessonGuideViewModel(
    private val lessonId: String,
    private val learnRepository: LearnRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LessonGuideUiState>(LessonGuideUiState.Loading)
    val uiState: StateFlow<LessonGuideUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val guide = withTimeoutOrNull(LOAD_TIMEOUT_MILLIS) {
                learnRepository.loadGuide(lessonId).getOrNull()
            }
            val pages = guide?.let(::guidePages).orEmpty()
            _uiState.value =
                if (pages.isEmpty()) LessonGuideUiState.Skip else LessonGuideUiState.Ready(pages)
        }
    }
}

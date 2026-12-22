package com.kma.quiz_game.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.ReviewSessionItemDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.ReviewRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewSessionUiState(
    val isLoading: Boolean = true,
    val items: List<ReviewSessionItemDto> = emptyList(),
    val index: Int = 0,
    val draft: AnswerDraft = AnswerDraft(),
    val feedback: AnswerFeedback? = null,
    /** Mức ghi nhớ mới của câu vừa chấm, để nói cho người học nó đi đâu. */
    val lastBox: Int? = null,
    val lastMastered: Boolean = false,
    val correctCount: Int = 0,
    val masteredCount: Int = 0,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
) {
    val current: ReviewSessionItemDto? get() = items.getOrNull(index)
    val finished: Boolean get() = !isLoading && items.isNotEmpty() && index >= items.size
    val canCheck: Boolean
        get() = current?.let { draft.isComplete(it.challenge, it.typing != null) } == true &&
            feedback == null && !isSubmitting
}

/**
 * Một phiên ôn tập: tối đa 20 câu đến hạn, mỗi câu hỏi một lần, gồm từ và ngữ pháp đã học lẫn
 * những câu từng sai. Server dời lịch từng thứ theo hộp
 * Leitner -- đúng thì lên một mức và hẹn xa hơn, sai thì về mức 1 và hẹn ngày mai.
 *
 * Có [grammarKey] thì là phiên luyện riêng điểm ngữ pháp đó, không cần tới hạn.
 */
class ReviewSessionViewModel(
    private val reviewRepository: ReviewRepository,
    private val grammarKey: String? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewSessionUiState())
    val uiState: StateFlow<ReviewSessionUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = ReviewSessionUiState(isLoading = true)
            val loaded = if (grammarKey == null) {
                reviewRepository.session()
            } else {
                reviewRepository.grammarPractice(grammarKey)
            }
            loaded
                .onSuccess { session -> _uiState.value = ReviewSessionUiState(isLoading = false, items = session.items) }
                .onFailure { error ->
                    _uiState.value = ReviewSessionUiState(isLoading = false, errorMessage = error.toUserMessage())
                }
        }
    }

    fun select(optionId: String) = _uiState.update { it.copy(draft = it.draft.copy(selectedOptionId = optionId)) }

    fun type(text: String) = _uiState.update { it.copy(draft = it.draft.copy(typed = text)) }

    fun place(optionId: String) = _uiState.update { it.copy(draft = it.draft.place(optionId)) }

    fun remove(optionId: String) = _uiState.update { it.copy(draft = it.draft.remove(optionId)) }

    fun check() {
        val state = _uiState.value
        val item = state.current ?: return
        if (!state.canCheck) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val request = state.draft.toRequest(item.challenge, item.typing != null)
            reviewRepository.answerReview(request.copy(reviewKey = item.reviewKey))
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            feedback = AnswerFeedback(result.correct, result.correctOptionIds, result.explanation),
                            lastBox = result.box,
                            lastMastered = result.mastered,
                            correctCount = it.correctCount + if (result.correct) 1 else 0,
                            masteredCount = it.masteredCount + if (result.mastered) 1 else 0,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = error.toUserMessage()) }
                }
        }
    }

    fun next() {
        _uiState.update { state ->
            if (state.feedback == null) return@update state
            state.copy(index = state.index + 1, draft = AnswerDraft(), feedback = null)
        }
        if (_uiState.value.finished) viewModelScope.launch { reviewRepository.refresh() }
    }
}

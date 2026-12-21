package com.kma.quiz_game.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.ReviewRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class RemediationUiState(
    val isLoading: Boolean = true,
    val total: Int = 0,
    val remaining: Int = 0,
    /** Các câu chưa sửa, theo thứ tự sẽ hỏi; câu đang hỏi là phần tử đầu. */
    val queue: List<ChallengeDto> = emptyList(),
    val draft: AnswerDraft = AnswerDraft(),
    val feedback: AnswerFeedback? = null,
    val isSubmitting: Boolean = false,
    /** Mọi câu đã được sửa đúng: bài đã hoàn thành và bài kế tiếp đã mở. */
    val completed: Boolean = false,
    val errorMessage: String? = null,
) {
    val current: ChallengeDto? get() = queue.firstOrNull()
    val fixed: Int get() = total - remaining
    val canCheck: Boolean
        get() = current?.let { draft.isComplete(it) } == true && feedback == null && !isSubmitting
}

/**
 * Câu vừa trả lời đi đâu trong hàng đợi: đúng thì ra khỏi hàng, sai thì xuống cuối hàng để làm lại
 * sau các câu còn lại -- người học thấy đáp án ngay, nhưng phải tự trả lời đúng nó thêm một lần.
 */
internal fun advanceQueue(queue: List<ChallengeDto>, correct: Boolean): List<ChallengeDto> {
    if (queue.isEmpty()) return queue
    val rest = queue.drop(1)
    return if (correct) rest else rest + queue.first()
}

/**
 * Phần Sửa lỗi của một bài: làm lại từng câu đã sai trong trận, không đếm giờ, cho tới khi đúng hết.
 *
 * Server mới là nơi biết câu nào đã sửa: mở lại màn hình (kể cả trên máy khác) là tải lại đúng các
 * câu còn thiếu, và câu trả lời cuối cùng đúng là chính nó hoàn thành bài.
 */
class RemediationViewModel(
    private val lessonId: String,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RemediationUiState())
    val uiState: StateFlow<RemediationUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            reviewRepository.remediation(lessonId)
                .onSuccess { gate ->
                    _uiState.value = RemediationUiState(
                        isLoading = false,
                        total = gate.total,
                        remaining = gate.remaining,
                        queue = gate.items.filterNot { it.cleared }.map { it.challenge },
                        completed = gate.remaining == 0,
                    )
                }
                .onFailure { error ->
                    // Không còn cổng nào mở: bài đã được sửa xong từ trước (ví dụ trên máy khác).
                    if (error is HttpException && error.code() == 404) {
                        _uiState.value = RemediationUiState(isLoading = false, completed = true)
                    } else {
                        _uiState.update { it.copy(isLoading = false, errorMessage = error.toUserMessage()) }
                    }
                }
        }
    }

    fun select(optionId: String) = _uiState.update { it.copy(draft = it.draft.copy(selectedOptionId = optionId)) }

    fun place(optionId: String) = _uiState.update { it.copy(draft = it.draft.place(optionId)) }

    fun remove(optionId: String) = _uiState.update { it.copy(draft = it.draft.remove(optionId)) }

    fun check() {
        val state = _uiState.value
        val question = state.current ?: return
        if (!state.canCheck) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            reviewRepository.answerRemediation(lessonId, state.draft.toRequest(question))
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            remaining = result.remaining,
                            feedback = AnswerFeedback(result.correct, result.correctOptionIds, result.explanation),
                        )
                    }
                    if (result.completed) reviewRepository.refresh()
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = error.toUserMessage()) }
                }
        }
    }

    /** Sau khi đã xem kết quả: sang câu kế tiếp, hoặc màn hoàn thành khi không còn câu nào. */
    fun next() {
        _uiState.update { state ->
            val feedback = state.feedback ?: return@update state
            state.copy(
                queue = advanceQueue(state.queue, feedback.correct),
                draft = AnswerDraft(),
                feedback = null,
                completed = state.remaining == 0,
            )
        }
    }
}

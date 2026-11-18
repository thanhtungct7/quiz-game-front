package com.kma.quiz_game.ui.screens.benchmark

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.GameRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import retrofit2.HttpException

/**
 * Dự Bài Thi Sát Hạch cho một chốt chặn năng lực.
 *
 * Server sở hữu cái đề. Nó rút câu hỏi, nhận từng câu trả lời và chấm mà không nói kết quả ra sao,
 * và chỉ hé lộ kết quả khi bài được nộp -- nên ở phía này không có gì một người học có thể can
 * thiệp để được cho qua. Một câu trả lời sai chỉ mất đúng câu đó và không mất gì khác, và cả bài
 * mới là thứ đỗ hay trượt.
 *
 * Thi lại thì miễn phí và không hạn số lần, và mỗi lượt thi là một lần rút đề mới. Mở một lượt mới
 * là bỏ dở mọi lượt còn mở trên server.
 */
class BenchmarkExamViewModel(
    private val capLevel: Int,
    private val gameRepository: GameRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BenchmarkExamUiState(capLevel = capLevel))
    val uiState: StateFlow<BenchmarkExamUiState> = _uiState.asStateFlow()

    private var ticker: Job? = null

    init {
        draw()
    }

    /** Mở một lượt thi mới. Cũng là lối thi lại, nên nó reset mọi thứ đã hiện ra tới giờ. */
    fun draw() {
        ticker?.cancel()
        viewModelScope.launch {
            _uiState.value = BenchmarkExamUiState(isLoading = true, capLevel = capLevel)
            gameRepository.startBenchmark(capLevel)
                .onSuccess { paper ->
                    val now = clock()
                    _uiState.value = BenchmarkExamUiState(
                        isLoading = false,
                        capLevel = capLevel,
                        attemptId = paper.attemptId,
                        questions = paper.questions,
                        deadlineMillis = now + BenchmarkExam.durationMillis(paper.startedAt, paper.expiresAt),
                        nowMillis = now,
                    )
                    startTicker()
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = cause.toUserMessage()) }
                }
        }
    }

    fun selectOption(optionId: String) = _uiState.update { state ->
        if (state.isSubmitting) state else state.copy(selectedOptionId = optionId)
    }

    /** Câu hỏi ORDER: thêm một ô từ từ kho vào cuối câu đang dựng. */
    fun placeOption(optionId: String) = _uiState.update { state ->
        if (state.isSubmitting || optionId in state.placedOptionIds) {
            state
        } else {
            state.copy(placedOptionIds = state.placedOptionIds + optionId)
        }
    }

    /** Câu hỏi ORDER: lấy một từ ra, để phần còn lại nguyên theo thứ tự chúng đã được đặt. */
    fun removePlacedOption(optionId: String) = _uiState.update { state ->
        if (state.isSubmitting) state else state.copy(placedOptionIds = state.placedOptionIds - optionId)
    }

    /**
     * Gửi câu trả lời hiện tại rồi đi tiếp -- hoặc, ở câu cuối, nộp bài.
     *
     * Một lần không tới được server thì để câu hỏi lại trên màn hình để gửi lần nữa: bỏ qua nó sẽ
     * âm thầm tính nó là sai. Một lỗi 409 thì khác -- server sẽ không nhận câu trả lời cho câu hỏi
     * này nữa (đã trả lời rồi, hoặc lượt thi đã đóng), nên đường duy nhất là đi tiếp.
     */
    fun submitAnswer() {
        val state = _uiState.value
        val question = state.currentQuestion ?: return
        val attemptId = state.attemptId ?: return
        if (!state.hasAnswer || state.isSubmitting || state.handedIn) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            val isOrder = question.type == ChallengeTypeDto.ORDER
            val outcome = gameRepository.answerBenchmark(
                attemptId = attemptId,
                challengeId = question.id,
                selectedOptionId = if (isOrder) null else state.selectedOptionId,
                selectedOptionIds = if (isOrder) state.placedOptionIds else null,
            )
            val failure = outcome.exceptionOrNull()
            if (failure != null && !(failure is HttpException && failure.code() == 409)) {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = failure.toUserMessage()) }
                return@launch
            }

            val answered = _uiState.updateAndGet {
                it.copy(
                    isSubmitting = false,
                    answeredIds = it.answeredIds + question.id,
                    selectedOptionId = null,
                    placedOptionIds = emptyList(),
                )
            }
            if (answered.isLastQuestion) {
                handIn()
            } else {
                _uiState.update { it.copy(currentIndex = it.currentIndex + 1) }
            }
        }
    }

    /** Nộp bài lần nữa sau khi lần đầu không tới được server. */
    fun retrySubmitResult() {
        val state = _uiState.value
        if (state.handedIn && state.result == null && !state.isSubmitting) handIn()
    }

    fun setExitDialogVisible(visible: Boolean) =
        _uiState.update { it.copy(showExitDialog = visible) }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }

    /**
     * Nộp bài. Những câu chưa trả lời được server tính là sai. Gọi nhiều lần vẫn an toàn: một lượt
     * thi đã được chấm thì trả lời bằng đúng cái điểm đó.
     */
    private fun handIn() {
        val attemptId = _uiState.value.attemptId ?: return
        ticker?.cancel()
        _uiState.update { it.copy(handedIn = true, isSubmitting = true, submitErrorMessage = null) }
        viewModelScope.launch {
            gameRepository.submitBenchmark(attemptId)
                .onSuccess { graded ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            result = BenchmarkResult(
                                correctCount = graded.correctCount,
                                total = graded.total,
                                percent = graded.percent,
                                passPercent = graded.passPercent,
                                passed = graded.passed,
                            ),
                        )
                    }
                }
                .onFailure { cause ->
                    _uiState.update {
                        it.copy(isSubmitting = false, submitErrorMessage = cause.toUserMessage())
                    }
                }
        }
    }

    /** Tích đồng hồ mỗi giây một lần, và nộp bài ngay khi nó hết giờ. */
    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                val state = _uiState.updateAndGet { it.copy(nowMillis = clock()) }
                if (state.isTimeUp && !state.handedIn) {
                    handIn()
                    return@launch
                }
                delay(1_000)
            }
        }
    }
}

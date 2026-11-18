package com.kma.quiz_game.ui.screens.benchmark

import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.ChallengeTypeDto
import java.time.OffsetDateTime

/**
 * Bài Thi Sát Hạch đứng giữa một người học và bậc CEFR kế tiếp.
 *
 * Đề thi, điểm đỗ và điểm số giờ đều sống trên server -- `POST game/benchmark-exam/attempts` rút
 * đề, mọi câu trả lời được chấm ở đó mà phán quyết thì không về, và nộp bài thì trả về kết quả.
 * Thứ còn lại ở đây là phần trình bày: một mốc trần mở ra bậc nào, và một lượt thi chạy bao lâu.
 */
object BenchmarkExam {

    /** Các chốt chặn năng lực, phản chiếu `cefr.LEVEL_CAPS` ở backend. Mỗi mốc nằm thấp hơn một
     * bậc sàn đúng một level, nên vượt qua một mốc chính là thứ mở ra A2 / B1 / B2 / C1 / C2. */
    val LEVEL_CAPS = listOf(10, 25, 50, 75, 92)

    /**
     * Đề dài bao nhiêu và được chấm theo mức nào, để cái banner mời thi đọc ra trước khi có một
     * lượt thi nào tồn tại. Chỉ để hiện: phản chiếu `benchmark_exam.QUESTION_COUNT` và
     * `PASS_PERCENT` ở backend, còn các con số của chính một lượt thi thì về từ server.
     */
    const val QUESTION_COUNT = 30
    const val PASS_PERCENT = 80

    /** Chỉ dùng nếu không đọc được các dấu thời gian của server; phản chiếu `benchmark_exam.TIME_LIMIT`. */
    const val FALLBACK_DURATION_MILLIS = 45 * 60 * 1000L

    /** Bậc mà việc vượt qua [capLevel] mở ra, để người học đọc. Null với một level vốn chẳng phải
     * một mốc trần nào. */
    fun bandUnlockedBy(capLevel: Int): String? = when (capLevel) {
        10 -> "A2"
        25 -> "B1"
        50 -> "B2"
        75 -> "C1"
        92 -> "C2"
        else -> null
    }

    /**
     * Lượt thi chạy bao lâu, tính từ hai mốc thời gian của server chặn hai đầu nó.
     *
     * Chỉ dùng khoảng cách giữa hai mốc: hạn chót cục bộ là "bây giờ cộng với khoảng này", nên một
     * đồng hồ máy lệch vài phút thì vẫn đếm ngược đúng lượng thời gian đó. Server giữ một khoảng ân
     * hạn ngắn sau hạn chót cho lượt đi về của một câu trả lời ở giây cuối.
     */
    fun durationMillis(startedAt: String, expiresAt: String): Long =
        runCatching {
            OffsetDateTime.parse(expiresAt).toInstant().toEpochMilli() -
                OffsetDateTime.parse(startedAt).toInstant().toEpochMilli()
        }.getOrNull()?.takeIf { it > 0 } ?: FALLBACK_DURATION_MILLIS

    /** `mm:ss`, cho cái đồng hồ ở phần header. */
    fun formatClock(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0)
        return "%02d:%02d".format(safe / 60, safe % 60)
    }
}

/** Điểm, đúng như server đã trả về. */
data class BenchmarkResult(
    val correctCount: Int,
    val total: Int,
    val percent: Int,
    val passPercent: Int,
    val passed: Boolean,
)

data class BenchmarkExamUiState(
    val isLoading: Boolean = true,
    /** Mốc trần đang được thi. */
    val capLevel: Int = 0,
    val attemptId: String? = null,
    val questions: List<ChallengeDto> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionId: String? = null,
    /** Chỉ với câu hỏi ORDER: các ô từ đã đặt xuống tới giờ, theo thứ tự. */
    val placedOptionIds: List<String> = emptyList(),
    /** Những câu hỏi mà server đã nhận một câu trả lời cho. Chúng đúng hay không thì ở đây không biết. */
    val answeredIds: Set<String> = emptySet(),
    /** Mốc cục bộ mà lượt thi đóng lại, và mốc mà đồng hồ được tích lần cuối. */
    val deadlineMillis: Long? = null,
    val nowMillis: Long = 0,
    /** True trong lúc một câu trả lời đang được gửi, hoặc trong lúc bài đang được nộp. */
    val isSubmitting: Boolean = false,
    /** Bài đã được nộp -- câu trả lời cuối đã được nhận, hoặc đã hết giờ. */
    val handedIn: Boolean = false,
    /** Vì sao việc nộp bài thất bại. Cái đề vẫn còn trên server; nộp lại là đủ. */
    val submitErrorMessage: String? = null,
    val result: BenchmarkResult? = null,
    val showExitDialog: Boolean = false,
    val errorMessage: String? = null,
) {
    val band: String? get() = BenchmarkExam.bandUnlockedBy(capLevel)

    val currentQuestion: ChallengeDto? get() = questions.getOrNull(currentIndex)

    val progressPercent: Float
        get() = if (questions.isEmpty()) 0f else currentIndex / questions.size.toFloat()

    val remainingSeconds: Long?
        get() = deadlineMillis?.let { ((it - nowMillis + 999) / 1000).coerceAtLeast(0) }

    val isTimeUp: Boolean get() = remainingSeconds == 0L

    /**
     * Một bài thi không hiện phản hồi theo từng câu, nên đây là thứ duy nhất canh cái nút: một câu
     * hỏi ORDER cần mọi ô đã đặt xuống, còn mọi dạng khác thì cần một lựa chọn.
     */
    val hasAnswer: Boolean
        get() {
            val question = currentQuestion ?: return false
            return if (question.type == ChallengeTypeDto.ORDER) {
                question.options.isNotEmpty() && placedOptionIds.size == question.options.size
            } else {
                selectedOptionId != null
            }
        }

    val isLastQuestion: Boolean get() = currentIndex >= questions.size - 1
}

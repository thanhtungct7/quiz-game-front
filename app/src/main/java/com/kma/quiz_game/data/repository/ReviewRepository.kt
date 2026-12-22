package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.remote.api.ReviewApi
import com.kma.quiz_game.data.remote.dto.GrammarOverviewDto
import com.kma.quiz_game.data.remote.dto.MistakePageDto
import com.kma.quiz_game.data.remote.dto.RemediationAnswerResultDto
import com.kma.quiz_game.data.remote.dto.RemediationBriefDto
import com.kma.quiz_game.data.remote.dto.RemediationDto
import com.kma.quiz_game.data.remote.dto.ReviewAnswerRequest
import com.kma.quiz_game.data.remote.dto.ReviewAnswerResultDto
import com.kma.quiz_game.data.remote.dto.ReviewSessionDto
import com.kma.quiz_game.data.remote.dto.ReviewSummaryDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Bộ lọc của sổ lỗi sai, đúng như giá trị query `status` mà server nhận. */
enum class MistakeFilter(val wire: String) { ACTIVE("active"), MASTERED("mastered"), ALL("all") }

/**
 * Cổng sửa lỗi, sổ lỗi sai và phiên ôn.
 *
 * Giữ trong cache hai thứ mà màn Học vẽ: các bài đang đứng sau một cổng sửa lỗi (để tô trạng thái
 * "Cần sửa lỗi" trên lộ trình) và con số câu đến hạn ôn hôm nay. Cả hai được làm mới mỗi lần màn
 * Học đồng bộ, và ngay khi một cổng vừa được sửa xong -- để đường về lộ trình đã thấy bài kế tiếp mở.
 */
class ReviewRepository(private val api: ReviewApi) {

    private val _openRemediations = MutableStateFlow<Map<String, RemediationBriefDto>>(emptyMap())
    val openRemediations: StateFlow<Map<String, RemediationBriefDto>> = _openRemediations.asStateFlow()

    private val _summary = MutableStateFlow<ReviewSummaryDto?>(null)
    val summary: StateFlow<ReviewSummaryDto?> = _summary.asStateFlow()

    /** Cố gắng hết sức: lộ trình vẫn vẽ được khi không có hai thứ này. */
    suspend fun refresh() {
        runCatching { api.getOpenRemediations() }
            .onSuccess { list -> _openRemediations.value = list.associateBy { it.lessonId } }
        runCatching { api.getSummary() }.onSuccess { _summary.value = it }
    }

    suspend fun remediation(lessonId: String): Result<RemediationDto> =
        runCatching { api.getRemediation(lessonId) }

    suspend fun answerRemediation(
        lessonId: String,
        request: ReviewAnswerRequest,
    ): Result<RemediationAnswerResultDto> =
        runCatching { api.answerRemediation(lessonId, request) }.onSuccess { result ->
            _openRemediations.value = if (result.completed) {
                _openRemediations.value - lessonId
            } else {
                _openRemediations.value[lessonId]?.let { brief ->
                    _openRemediations.value + (lessonId to brief.copy(remaining = result.remaining))
                } ?: _openRemediations.value
            }
        }

    suspend fun mistakes(filter: MistakeFilter, limit: Int, offset: Int): Result<MistakePageDto> =
        runCatching { api.getMistakes(filter.wire, limit, offset) }

    suspend fun session(limit: Int = 20): Result<ReviewSessionDto> = runCatching { api.getSession(limit) }

    suspend fun grammar(): Result<GrammarOverviewDto> = runCatching { api.getGrammar() }

    suspend fun grammarPractice(reviewKey: String): Result<ReviewSessionDto> =
        runCatching { api.getGrammarPractice(reviewKey) }

    suspend fun answerReview(request: ReviewAnswerRequest): Result<ReviewAnswerResultDto> =
        runCatching { api.answerReview(request) }

    /** Đăng xuất: tài khoản kế tiếp không được thấy cổng hay sổ của tài khoản này. */
    fun clear() {
        _openRemediations.value = emptyMap()
        _summary.value = null
    }
}

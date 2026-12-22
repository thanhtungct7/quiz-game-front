package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Cổng sửa lỗi của một bài: thắng trận mà còn câu sai thì bài chưa được tính hoàn thành, cho tới
 * khi [remaining] về 0. Đi kèm `battle.finished` và trả về từ `GET /review/remediations`.
 */
@Serializable
data class RemediationBriefDto(
    val lessonId: String,
    val total: Int,
    val remaining: Int,
)

/**
 * Một chỗ cần sửa. [challenge] thường không phải câu đã sai mà là câu khác về cùng từ hay cùng điểm
 * ngữ pháp, vì đáp án của câu đã sai vừa được cho xem.
 */
@Serializable
data class RemediationItemDto(
    val challenge: ChallengeDto,
    val cleared: Boolean,
    val attempts: Int = 0,
    /** Khác null thì phải tự gõ từ thay vì chọn. */
    val typing: TypingHintDto? = null,
)

@Serializable
data class RemediationDto(
    val lessonId: String,
    val total: Int,
    val remaining: Int,
    val items: List<RemediationItemDto> = emptyList(),
)

/** Một câu trả lời, ở dạng như [AnswerCheckRequest] hoặc là chữ tự gõ, kèm câu nào. */
@Serializable
data class ReviewAnswerRequest(
    val challengeId: String,
    val selectedOptionId: String? = null,
    val selectedOptionIds: List<String>? = null,
    /** Từ người học tự gõ, cho câu có [ReviewSessionItemDto.typing]. */
    val typedText: String? = null,
    /** Gửi lại [ReviewSessionItemDto.reviewKey], để server biết câu này được hỏi để ôn thứ gì. */
    val reviewKey: String? = null,
)

@Serializable
data class RemediationAnswerResultDto(
    val challengeId: String,
    val correct: Boolean,
    val correctOptionIds: List<String> = emptyList(),
    val explanation: String? = null,
    val remaining: Int,
    val completed: Boolean,
    /** Trả lời sai thì đây là câu sẽ hỏi thay, sau các câu còn lại. */
    val retry: RemediationItemDto? = null,
)

/** Một lựa chọn trong sổ lỗi sai. [correct] là null khi câu đang nằm trong bài thi chưa nộp. */
@Serializable
data class MistakeOptionDto(
    val id: String,
    val text: String,
    val correct: Boolean? = null,
    val imageSrc: String? = null,
    val audioSrc: String? = null,
)

@Serializable
data class MistakeDto(
    val challengeId: String,
    val lessonId: String,
    val lessonTitle: String = "",
    val question: String,
    val type: ChallengeTypeDto,
    val options: List<MistakeOptionDto> = emptyList(),
    val correctText: String? = null,
    val explanation: String? = null,
    val wrongCount: Int,
    val box: Int,
    val mastered: Boolean,
    val lastWrongAt: String,
    val dueAt: String? = null,
)

@Serializable
data class MistakePageDto(
    val total: Int,
    val items: List<MistakeDto> = emptyList(),
)

@Serializable
data class ReviewSummaryDto(
    val dueCount: Int = 0,
    val activeCount: Int = 0,
    val masteredCount: Int = 0,
    val openRemediations: Int = 0,
)

/**
 * Một câu trong phiên ôn. [kind] cho biết đang ôn gì: `WORD` (từ), `PHRASE` (cụm từ), `GRAMMAR`
 * (điểm ngữ pháp) đã học, mỗi lần hỏi bằng một câu khác; hay `MISTAKE`, đúng câu đã từng sai.
 */
@Serializable
data class ReviewSessionItemDto(
    val challenge: ChallengeDto,
    val box: Int,
    val kind: String = "MISTAKE",
    val reviewKey: String? = null,
    /** Từ cần đọc thành tiếng: nghe rồi chọn hình. Null với câu không phải dạng nghe. */
    val spoken: String? = null,
    /** Gợi ý để tự gõ từ. Null với câu không phải dạng gõ. */
    val typing: TypingHintDto? = null,
)

/** Gợi ý vừa đủ để câu tự gõ chỉ còn một đáp án hợp lý. */
@Serializable
data class TypingHintDto(
    /** Mỗi chữ cái một gạch dưới, chữ đầu có thể được cho sẵn: `f_____ ___`. */
    val pattern: String,
    /** Nghĩa của từ vựng; trống với ngữ pháp và cụm từ. */
    val meaningVi: String = "",
    /** Tên điểm ngữ pháp. */
    val topic: String? = null,
    /** Một dạng sai của đáp án, để sửa lại cho đúng. */
    val fix: String? = null,
)

@Serializable
data class ReviewSessionDto(
    val dueCount: Int,
    val items: List<ReviewSessionItemDto> = emptyList(),
)

@Serializable
data class ReviewAnswerResultDto(
    val challengeId: String,
    val correct: Boolean,
    val correctOptionIds: List<String> = emptyList(),
    val explanation: String? = null,
    val box: Int,
    val mastered: Boolean,
    val nextDueAt: String? = null,
)

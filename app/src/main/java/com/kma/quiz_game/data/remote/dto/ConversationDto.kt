package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/*
 * Luyện hội thoại với AI: `duo-game-back/app/schemas/conversation/conversation.py`.
 *
 * Tên trường ở đây là camelCase còn trên đường truyền là snake_case, nhờ
 * `JsonNamingStrategy.SnakeCase` dùng chung toàn app -- `translationVi` là `translation_vi`.
 */

enum class ConversationMessageRole { USER, ASSISTANT }

enum class ConversationStatus { ACTIVE, FINISHED }

/** Một tình huống thường ngày để luyện tập. Phần chữ `setting`/`aiRole`/`userRole` là tiếng Anh:
 * đó là những gì được nói cho AI, hiện ra nguyên bản để người học đọc. */
@Serializable
data class ScenarioDto(
    val code: String,
    val titleVi: String,
    val categoryVi: String,
    val suggestedLevels: List<String> = emptyList(),
    val setting: String,
    val aiRole: String,
    val userRole: String,
    /** Null với hội thoại mở, vì nó chẳng có gì để hoàn thành. */
    val goalVi: String? = null,
    val usefulPhrases: List<String> = emptyList(),
    val maxTurns: Int,
)

/** Cố ý không có giá trị mặc định: cấu hình JSON của app không mã hoá các giá trị mặc định. */
@Serializable
data class ConversationStartRequest(val scenarioCode: String)

@Serializable
data class ConversationMessageRequest(val content: String)

@Serializable
data class ConversationMessageDto(
    val id: String,
    val seq: Int,
    val role: ConversationMessageRole,
    val content: String,
    /** Được điền vào lần đầu người học xin nó, rồi sau đó phục vụ từ bản lưu của server. */
    val translationVi: String? = null,
    val createdAt: String,
)

@Serializable
data class ConversationSummaryDto(
    val id: String,
    val scenarioCode: String,
    val titleVi: String,
    val status: ConversationStatus,
    val userTurns: Int,
    val maxTurns: Int,
    val score: Int? = null,
    val startedAt: String,
    val finishedAt: String? = null,
)

@Serializable
data class CorrectionDto(
    val original: String,
    val corrected: String,
    val explanationVi: String,
)

@Serializable
data class BetterPhraseDto(
    val original: String,
    val natural: String,
    val noteVi: String,
)

@Serializable
data class ConversationFeedbackDto(
    val score: Int,
    /** Null với hội thoại mở. */
    val goalCompleted: Boolean? = null,
    val summaryVi: String,
    val corrections: List<CorrectionDto> = emptyList(),
    val betterPhrases: List<BetterPhraseDto> = emptyList(),
    val newWords: List<String> = emptyList(),
)

@Serializable
data class ConversationDetailDto(
    val id: String,
    val scenario: ScenarioDto,
    val cefr: String,
    val status: ConversationStatus,
    val userTurns: Int,
    val maxTurns: Int,
    /** AI đã đánh dấu mục tiêu là xong, hoặc đã hết lượt: tới lúc xin nhận xét. */
    val shouldFinish: Boolean,
    /** Tin cuối là của người học và chưa có lời đáp: chỉ có thể thử lại nó. */
    val awaitingReply: Boolean,
    val messages: List<ConversationMessageDto>,
    val feedback: ConversationFeedbackDto? = null,
    val startedAt: String,
    val finishedAt: String? = null,
)

/** Một lượt trao đổi: câu của người học như đã lưu, và lời AI đáp lại nó. */
@Serializable
data class ConversationTurnDto(
    val userMessage: ConversationMessageDto,
    val assistantMessage: ConversationMessageDto,
    val userTurns: Int,
    val maxTurns: Int,
    val shouldFinish: Boolean,
)

@Serializable
data class HintSuggestionDto(val en: String, val vi: String)

@Serializable
data class ConversationHintDto(val suggestions: List<HintSuggestionDto>)

@Serializable
data class ConversationTranslationDto(val messageId: String, val translationVi: String)

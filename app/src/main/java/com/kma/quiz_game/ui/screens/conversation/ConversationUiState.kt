package com.kma.quiz_game.ui.screens.conversation

import com.kma.quiz_game.data.remote.dto.ConversationDetailDto
import com.kma.quiz_game.data.remote.dto.ConversationMessageDto
import com.kma.quiz_game.data.remote.dto.ConversationMessageRole
import com.kma.quiz_game.data.remote.dto.ConversationStatus
import com.kma.quiz_game.data.remote.dto.ConversationSummaryDto
import com.kma.quiz_game.data.remote.dto.ConversationTurnDto
import com.kma.quiz_game.data.remote.dto.HintSuggestionDto
import com.kma.quiz_game.data.remote.dto.ScenarioDto
import com.kma.quiz_game.data.remote.toUserMessage
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import retrofit2.HttpException

/** Phản chiếu `MAX_MESSAGE_LENGTH` trong schema conversation của backend. */
const val MAX_MESSAGE_LENGTH = 500

/**
 * Một request hội thoại thất bại thì nói gì với người học.
 *
 * Mã 429 ở đây là hai chuyện khác nhau: giới hạn tần suất theo phút, thứ mang theo một
 * `Retry-After` và được [toUserMessage] diễn đạt, và hạn mức hội thoại hằng ngày, thứ thì không.
 */
fun Throwable.toConversationMessage(): String =
    if (this is HttpException && code() == 429 && response()?.headers()?.get("Retry-After") == null) {
        "Bạn đã dùng hết lượt luyện hội thoại hôm nay. Hãy quay lại vào ngày mai nhé."
    } else {
        toUserMessage(
            byStatus = mapOf(
                400 to "Hãy nói ít nhất một câu trước khi kết thúc.",
                404 to "Không tìm thấy cuộc hội thoại này.",
                409 to "Cuộc hội thoại đã thay đổi, đã tải lại.",
                503 to "AI đang bận hoặc tạm thời không khả dụng. Vui lòng thử lại sau.",
            ),
        )
    }

/** Các tình huống nằm dưới nhóm của chúng, các nhóm theo đúng thứ tự server liệt kê. */
fun groupScenarios(scenarios: List<ScenarioDto>): List<Pair<String, List<ScenarioDto>>> =
    scenarios.groupBy { it.categoryVi }.toList()

/** "A1–A2", hoặc null với một tình huống mở cho mọi trình độ. */
fun levelLabel(levels: List<String>): String? = when (levels.size) {
    0 -> null
    1 -> levels.first()
    else -> "${levels.first()}–${levels.last()}"
}

private val DATE_FORMAT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")

/** Một dấu thời gian của server theo giờ của chính máy, hoặc chuỗi thô nếu không đọc được. */
fun formatTimestamp(iso: String, zone: ZoneId = ZoneId.systemDefault()): String =
    runCatching { OffsetDateTime.parse(iso).atZoneSameInstant(zone).format(DATE_FORMAT) }.getOrDefault(iso)

// --- các chủ đề ---------------------------------------------------------------------------------

data class ConversationTopicsUiState(
    val isLoading: Boolean = true,
    val scenarios: List<ScenarioDto> = emptyList(),
    val errorMessage: String? = null,
    /** Tình huống mà phần giới thiệu của nó đang mở, đang chờ "Bắt đầu". */
    val selected: ScenarioDto? = null,
    val isStarting: Boolean = false,
    val startErrorMessage: String? = null,
    /** Được đặt khi một cuộc hội thoại đã mở, để màn hình điều hướng tới rồi tiêu dùng nó. */
    val startedSessionId: String? = null,
) {
    val groups: List<Pair<String, List<ScenarioDto>>> get() = groupScenarios(scenarios)
}

// --- chat ---------------------------------------------------------------------------------------

/** Một bong bóng. [isLocal] là một câu của người học hiện ra trước khi server xác nhận nó. */
data class ChatLine(
    val id: String,
    val role: ConversationMessageRole,
    val content: String,
    val translationVi: String? = null,
    val isLocal: Boolean = false,
)

private fun ConversationMessageDto.toLine() =
    ChatLine(id = id, role = role, content = content, translationVi = translationVi)

/**
 * Phía tiếng nói của một cuộc hội thoại: AI đọc câu của nó thành tiếng, và người học đáp bằng
 * giọng nói. Tách khỏi phần còn lại để state của phần chat vẫn đọc ra như một cuộc chat.
 */
data class VoiceUiState(
    /** Điện thoại có một giọng tiếng Anh để đọc. */
    val canSpeak: Boolean = false,
    /** Người học chưa tắt tiếng AI. */
    val voiceOn: Boolean = true,
    /** Bong bóng nào đang được đọc, để đúng cái đó đổi icon loa thành icon dừng. Null khi đang im. */
    val speakingLineId: String? = null,
    /** Điện thoại có một dịch vụ nhận dạng giọng nói nào đó. */
    val micAvailable: Boolean = false,
    /** Micro đang mở. Trong lúc này ô nhập bị khoá: một câu nói ra được gửi ngay khi nghe xong,
     * nên gõ thêm vào đó chỉ dẫn tới chuyện hai câu cùng đi. */
    val isListening: Boolean = false,
    /** Phần nghe được tới lúc này, chỉ để hiện trong bong bóng "đang nghe" -- chưa bao giờ được
     * gửi đi, vì dịch vụ nhận dạng vẫn còn đang viết lại nó. */
    val partialText: String = "",
    /** Độ to trong lúc đang nghe, 0..1. */
    val level: Float = 0f,
)

data class ConversationChatUiState(
    val isLoading: Boolean = true,
    val loadErrorMessage: String? = null,
    val scenario: ScenarioDto? = null,
    val cefr: String = "",
    val status: ConversationStatus = ConversationStatus.ACTIVE,
    val lines: List<ChatLine> = emptyList(),
    val userTurns: Int = 0,
    val maxTurns: Int = 0,
    val shouldFinish: Boolean = false,
    /** Server đang giữ câu cuối của người học mà không có lời đáp cho nó: chỉ một lần thử lại mới
     * đi tiếp được. */
    val awaitingReply: Boolean = false,
    /** Một câu gửi thất bại mà không rõ số phận, vì cũng không đọc lại được từ server. Thử lại sẽ
     * tìm ra nó có tới hay không trước khi gửi lần nữa. */
    val unsentContent: String? = null,
    val input: String = "",
    val isSending: Boolean = false,
    val showBrief: Boolean = true,
    val shownTranslationIds: Set<String> = emptySet(),
    val translatingIds: Set<String> = emptySet(),
    /** Khác null trong lúc sheet gợi ý đang mở. */
    val hints: List<HintSuggestionDto>? = null,
    val isLoadingHints: Boolean = false,
    val showFinishDialog: Boolean = false,
    val isFinishing: Boolean = false,
    val errorMessage: String? = null,
    /** Được đặt khi đã có phần nhận xét, để màn hình điều hướng tới rồi tiêu dùng nó. */
    val finishedSessionId: String? = null,
    val voice: VoiceUiState = VoiceUiState(),
) {
    val isClosed: Boolean get() = status == ConversationStatus.FINISHED || shouldFinish

    /** Ô nhập dùng được: không gì đang mắc và cuộc hội thoại vẫn nhận câu. */
    val canType: Boolean
        get() = !isLoading && scenario != null && !isClosed && !awaitingReply && unsentContent == null

    val canSend: Boolean
        get() = canType && !isSending && input.isNotBlank() && input.trim().length <= MAX_MESSAGE_LENGTH

    /** Một câu nói ra được gửi ngay khi nghe được, nên micro tuân theo đúng cái luật của việc gửi. */
    val canListen: Boolean get() = voice.micAvailable && canType && !isSending && !isFinishing

    val needsRetry: Boolean get() = !isSending && (awaitingReply || unsentContent != null)

    val canAskHint: Boolean get() = canType && !isSending && !isLoadingHints

    /** Server từ chối nhận xét một cuộc hội thoại mà người học chưa nói gì trong đó. */
    val canFinish: Boolean get() = userTurns > 0 && !isSending && !isFinishing

    val turnsLabel: String get() = "$userTurns/$maxTurns lượt"

    /** Mọi thứ server biết, giữ lại những gì chỉ màn hình này biết (bản nháp, các bản dịch đang mở). */
    fun withDetail(detail: ConversationDetailDto): ConversationChatUiState = copy(
        isLoading = false,
        loadErrorMessage = null,
        scenario = detail.scenario,
        cefr = detail.cefr,
        status = detail.status,
        lines = detail.messages.sortedBy { it.seq }.map { it.toLine() },
        userTurns = detail.userTurns,
        maxTurns = detail.maxTurns,
        shouldFinish = detail.shouldFinish,
        awaitingReply = detail.awaitingReply,
        unsentContent = null,
        // Một cuộc hội thoại đang dở thì không cần phần giới thiệu của nó chắn đường.
        showBrief = showBrief && detail.userTurns == 0,
    )

    /**
     * Câu mở đầu của AI, khi cuộc hội thoại vừa mới bắt đầu: người học chưa nói gì và AI cũng chưa
     * nói gì khác. Một cuộc hội thoại mở lại về sau thì không đọc lần nữa.
     */
    val openingLine: ChatLine?
        get() = lines.singleOrNull()?.takeIf { userTurns == 0 && it.role == ConversationMessageRole.ASSISTANT }

    fun withVoice(change: VoiceUiState.() -> VoiceUiState): ConversationChatUiState = copy(voice = voice.change())

    fun withLocalLine(content: String, localId: String): ConversationChatUiState = copy(
        lines = lines + ChatLine(localId, ConversationMessageRole.USER, content, isLocal = true),
    )

    /**
     * Một lượt trao đổi hoàn tất. Câu của người học thay cho bản lạc quan của nó ([localId]) --
     * hoặc cho câu đã lưu cùng id, khi đây là lời đáp cho một câu đã thử lại.
     */
    fun withTurn(turn: ConversationTurnDto, localId: String? = null): ConversationChatUiState {
        val replaced = setOf(localId, turn.userMessage.id, turn.assistantMessage.id)
        return copy(
            lines = lines.filterNot { it.id in replaced } +
                turn.userMessage.toLine() +
                turn.assistantMessage.toLine(),
            userTurns = turn.userTurns,
            maxTurns = turn.maxTurns,
            shouldFinish = turn.shouldFinish,
            awaitingReply = false,
            unsentContent = null,
        )
    }

    fun withTranslation(messageId: String, translation: String): ConversationChatUiState = copy(
        lines = lines.map { if (it.id == messageId) it.copy(translationVi = translation) else it },
        shownTranslationIds = shownTranslationIds + messageId,
        translatingIds = translatingIds - messageId,
    )
}

// --- nhận xét -----------------------------------------------------------------------------------

data class ConversationFeedbackUiState(
    val isLoading: Boolean = true,
    val detail: ConversationDetailDto? = null,
    val errorMessage: String? = null,
    val showTranscript: Boolean = false,
    val isStartingAgain: Boolean = false,
    val startedSessionId: String? = null,
)

/** Một từ cho điểm số, để một con số trơ không phải một mình cõng cả phán quyết. */
fun scoreLabel(score: Int): String = when {
    score >= 85 -> "Xuất sắc"
    score >= 70 -> "Tốt"
    score >= 50 -> "Khá"
    else -> "Cần luyện thêm"
}

// --- lịch sử ------------------------------------------------------------------------------------

const val HISTORY_PAGE_SIZE = 20

data class ConversationHistoryUiState(
    val isLoading: Boolean = true,
    val items: List<ConversationSummaryDto> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val errorMessage: String? = null,
    val pendingDelete: ConversationSummaryDto? = null,
)

package com.kma.quiz_game.data.remote.dto

import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Mọi frame duo, theo cả hai chiều, đều là envelope `{"type": "<name>", "data": {...}}`.
 *
 * Khi giải mã thì đọc `type` trước rồi chọn tay bộ serializer cho payload thay vì dùng
 * serialization đa hình của kotlinx: cái discriminator nằm ngoài `data`, và một `when` trên chuỗi
 * thuần thì dễ theo dõi hơn nhiều khi một payload hoá ra không khớp với server.
 */
sealed interface DuoEvent {

    /** Ở tầng socket, do [com.kma.quiz_game.data.remote.DuoSocket] tổng hợp ra -- không phải frame từ server. */
    data object SocketOpen : DuoEvent

    /** [willRetry] false nghĩa là socket mất hẳn và UI phải nói ra điều đó. */
    data class SocketClosed(val willRetry: Boolean) : DuoEvent

    data class Connected(val data: ConnectedDto) : DuoEvent
    data class QueueWaiting(val data: QueueWaitingDto) : DuoEvent
    data object QueueLeft : DuoEvent
    data object QueueTimeout : DuoEvent
    data class RoomCreated(val data: RoomCreatedDto) : DuoEvent
    data class MatchFound(val data: MatchFoundDto) : DuoEvent
    data class MatchStarted(val data: MatchStartedDto, val receivedAtMs: Long) : DuoEvent
    data class QuestionPush(val data: QuestionPushDto) : DuoEvent
    data class AnswerResult(val data: AnswerResultDto) : DuoEvent
    data class OpponentAnswered(val data: OpponentAnsweredDto) : DuoEvent

    /**
     * Toàn bộ match, mười lần mỗi giây.
     *
     * [receivedAtMs] là `SystemClock.elapsedRealtime()` ở thời điểm frame về tới máy này, do
     * socket đóng dấu chứ không phải reducer. `data.t - receivedAtMs` là độ lệch của máy này so
     * với đồng hồ của server, và đó mới là thứ biến mọi dấu thời gian tuyệt đối trên đường truyền
     * thành cái mà đấu trường vẽ dựa vào được.
     */
    data class StateTick(val data: DuoStateTickDto, val receivedAtMs: Long) : DuoEvent
    data class MatchResume(val data: MatchResumeDto, val receivedAtMs: Long) : DuoEvent
    data class OpponentDisconnected(val data: OpponentDisconnectedDto) : DuoEvent
    data object OpponentReconnected : DuoEvent
    data class MatchFinished(val data: MatchFinishedDto) : DuoEvent
    data class SkillUsed(val data: DuoSkillUsedDto) : DuoEvent
    data class Chat(val data: ChatMessageDto) : DuoEvent
    data class Pong(val data: DuoPongDto, val receivedAtMs: Long) : DuoEvent
    data class Failed(val data: ErrorDto) : DuoEvent
}

/** Tên các frame mà client được phép gửi. */
object DuoClientEvent {
    const val QUEUE_JOIN = "queue.join"
    const val QUEUE_LEAVE = "queue.leave"
    const val ROOM_CREATE = "room.create"
    const val ROOM_JOIN = "room.join"
    const val MATCH_START = "match.start"
    const val ANSWER_SUBMIT = "answer.submit"
    const val MATCH_LEAVE = "match.leave"
    const val CHAT_SEND = "chat.send"
    const val SKILL_USE = "skill.use"
    const val PING = "ping"
}

private const val TAG = "DuoEvent"

/**
 * Biến một frame văn bản thô thành một [DuoEvent], hoặc null với bất cứ thứ gì không nhận ra hoặc
 * hỏng dạng.
 *
 * Một frame xấu thì ghi log rồi bỏ chứ không throw: server cũng làm đúng thế với dữ liệu hỏng dạng
 * của ta, và dẹp một match đang diễn ra chỉ vì một frame không parse được thì còn tệ hơn là bỏ nó.
 */
fun Json.decodeDuoEvent(raw: String, receivedAtMs: Long = 0L): DuoEvent? {
    val envelope = runCatching { parseToJsonElement(raw).jsonObject }.getOrElse {
        Log.w(TAG, "Dropping unparseable frame: ${raw.take(200)}")
        return null
    }
    val type = envelope["type"]?.jsonPrimitive?.content ?: return null
    val data = envelope["data"] as? JsonObject ?: JsonObject(emptyMap())

    return runCatching {
        when (type) {
            "connected" -> DuoEvent.Connected(decodeFromJsonElement(ConnectedDto.serializer(), data))
            "queue.waiting" -> DuoEvent.QueueWaiting(decodeFromJsonElement(QueueWaitingDto.serializer(), data))
            "queue.left" -> DuoEvent.QueueLeft
            "queue.timeout" -> DuoEvent.QueueTimeout
            "room.created" -> DuoEvent.RoomCreated(decodeFromJsonElement(RoomCreatedDto.serializer(), data))
            "match.found" -> DuoEvent.MatchFound(decodeFromJsonElement(MatchFoundDto.serializer(), data))
            "match.started" -> DuoEvent.MatchStarted(
                decodeFromJsonElement(MatchStartedDto.serializer(), data),
                receivedAtMs,
            )
            "question.push" -> DuoEvent.QuestionPush(decodeFromJsonElement(QuestionPushDto.serializer(), data))
            "answer.result" -> DuoEvent.AnswerResult(decodeFromJsonElement(AnswerResultDto.serializer(), data))
            "opponent.answered" -> DuoEvent.OpponentAnswered(decodeFromJsonElement(OpponentAnsweredDto.serializer(), data))
            "state.tick" -> DuoEvent.StateTick(
                decodeFromJsonElement(DuoStateTickDto.serializer(), data),
                receivedAtMs,
            )
            "match.resume" -> DuoEvent.MatchResume(
                decodeFromJsonElement(MatchResumeDto.serializer(), data),
                receivedAtMs,
            )
            "opponent.disconnected" -> DuoEvent.OpponentDisconnected(decodeFromJsonElement(OpponentDisconnectedDto.serializer(), data))
            "opponent.reconnected" -> DuoEvent.OpponentReconnected
            "match.finished" -> DuoEvent.MatchFinished(decodeFromJsonElement(MatchFinishedDto.serializer(), data))
            "skill.used" -> DuoEvent.SkillUsed(decodeFromJsonElement(DuoSkillUsedDto.serializer(), data))
            "chat.message" -> DuoEvent.Chat(decodeFromJsonElement(ChatMessageDto.serializer(), data))
            "pong" -> DuoEvent.Pong(
                decodeFromJsonElement(DuoPongDto.serializer(), data),
                receivedAtMs,
            )
            "error" -> DuoEvent.Failed(decodeFromJsonElement(ErrorDto.serializer(), data))
            else -> {
                Log.w(TAG, "Ignoring unknown event type '$type'")
                null
            }
        }
    }.getOrElse { cause ->
        Log.w(TAG, "Dropping '$type' frame that did not match its schema", cause)
        null
    }
}

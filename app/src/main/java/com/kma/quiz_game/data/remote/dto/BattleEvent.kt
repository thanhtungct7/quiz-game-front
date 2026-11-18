package com.kma.quiz_game.data.remote.dto

import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Mọi frame PvE, theo cả hai chiều, đều là envelope `{"type": "<name>", "data": {...}}`.
 *
 * Khi giải mã thì đọc `type` trước rồi chọn tay bộ serializer cho payload, đúng như
 * [decodeDuoEvent] làm: cái discriminator nằm ngoài `data`, và một `when` trên chuỗi thuần thì dễ
 * theo dõi hơn nhiều khi một payload hoá ra không khớp với server.
 */
sealed interface BattleEvent {

    /** Ở tầng socket, do [com.kma.quiz_game.data.remote.BattleSocket] tự tổng hợp ra. */
    data object SocketOpen : BattleEvent

    /** [willRetry] false nghĩa là socket mất hẳn và UI phải nói ra điều đó. */
    data class SocketClosed(val willRetry: Boolean) : BattleEvent

    data class Connected(val data: BattleConnectedDto) : BattleEvent
    data class Started(val data: BattleStartedDto) : BattleEvent

    /**
     * Một snapshot, cộng với số đọc của đồng hồ máy vào lúc nó về tới.
     *
     * Cặp này chính là toàn bộ cơ chế đồng bộ đồng hồ. `data.t` là đồng hồ của server ở thời điểm
     * nó dựng frame, nên `data.t - receivedAtMs` là độ lệch của máy này so với server -- tính lại
     * mười lần mỗi giây, mà không cần ping, không cần handshake và không cần tin vào đồng hồ hệ
     * thống của máy.
     */
    data class StateTick(val data: BattleStateTickDto, val receivedAtMs: Long) : BattleEvent

    data class QuestionPush(val data: BattleQuestionPushDto) : BattleEvent
    data class AnswerResult(val data: BattleAnswerResultDto) : BattleEvent
    data class MonsterSwing(val data: MonsterSwingDto) : BattleEvent
    data class SkillUsed(val data: BattleSkillUsedDto) : BattleEvent
    data class Finished(val data: BattleFinishedDto) : BattleEvent
    data class Pong(val data: BattlePongDto, val receivedAtMs: Long) : BattleEvent
    data class Failed(val data: BattleErrorDto) : BattleEvent
}

/** Tên các frame mà client được phép gửi. */
object BattleClientEvent {
    const val BATTLE_START = "battle.start"
    const val ANSWER_SUBMIT = "answer.submit"
    const val SKILL_USE = "skill.use"
    const val BATTLE_LEAVE = "battle.leave"
    const val PING = "ping"
}

private const val TAG = "BattleEvent"

/**
 * Biến một frame văn bản thô thành một [BattleEvent], hoặc null với bất cứ thứ gì không nhận ra
 * hoặc hỏng dạng.
 *
 * Một frame xấu thì ghi log rồi bỏ chứ không throw: server cũng làm đúng thế với dữ liệu hỏng dạng
 * của ta, và dẹp một battle đang diễn ra chỉ vì một frame không parse được thì còn tệ hơn là bỏ nó.
 */
fun Json.decodeBattleEvent(raw: String, receivedAtMs: Long = 0L): BattleEvent? {
    val envelope = runCatching { parseToJsonElement(raw).jsonObject }.getOrElse {
        Log.w(TAG, "Dropping unparseable frame: ${raw.take(200)}")
        return null
    }
    val type = envelope["type"]?.jsonPrimitive?.content ?: return null
    val data = envelope["data"] as? JsonObject ?: JsonObject(emptyMap())

    return runCatching {
        when (type) {
            "connected" -> BattleEvent.Connected(decodeFromJsonElement(BattleConnectedDto.serializer(), data))
            "battle.started" -> BattleEvent.Started(decodeFromJsonElement(BattleStartedDto.serializer(), data))
            "state.tick" -> BattleEvent.StateTick(
                decodeFromJsonElement(BattleStateTickDto.serializer(), data),
                receivedAtMs,
            )
            "question.push" -> BattleEvent.QuestionPush(decodeFromJsonElement(BattleQuestionPushDto.serializer(), data))
            "answer.result" -> BattleEvent.AnswerResult(decodeFromJsonElement(BattleAnswerResultDto.serializer(), data))
            "monster.swing" -> BattleEvent.MonsterSwing(decodeFromJsonElement(MonsterSwingDto.serializer(), data))
            "skill.used" -> BattleEvent.SkillUsed(decodeFromJsonElement(BattleSkillUsedDto.serializer(), data))
            "battle.finished" -> BattleEvent.Finished(decodeFromJsonElement(BattleFinishedDto.serializer(), data))
            "pong" -> BattleEvent.Pong(
                decodeFromJsonElement(BattlePongDto.serializer(), data),
                receivedAtMs,
            )
            "error" -> BattleEvent.Failed(decodeFromJsonElement(BattleErrorDto.serializer(), data))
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

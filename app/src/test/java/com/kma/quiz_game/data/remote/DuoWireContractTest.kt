package com.kma.quiz_game.data.remote

import com.kma.quiz_game.data.remote.dto.DuoEvent
import com.kma.quiz_game.data.remote.dto.DuoLeaderboardDto
import com.kma.quiz_game.data.remote.dto.DuoMatchDetailDto
import com.kma.quiz_game.data.remote.dto.DuoMatchSummaryDto
import com.kma.quiz_game.data.remote.dto.DuoStatsDto
import com.kma.quiz_game.data.remote.dto.decodeDuoEvent
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Giải mã `app/src/test/resources/duo_wire_capture.json` với đúng cấu hình serializer mà app dùng.
 *
 * Cốt lõi là bắt một DTO trôi lệch khỏi schema của server. Các test reducer thì tự dựng event bằng
 * tay, nên chúng sẽ cứ vui vẻ tiếp tục pass sau khi server đổi tên một trường; còn chỗ này thì
 * fail, vì [decodeDuoEvent] bỏ một frame nó không parse được và các phép assert ở đây đòi mọi frame
 * trong fixture phải sống sót.
 *
 * Điều đó chỉ hoạt động được vì bộ fixture cũng không phải gõ tay. Nó được sinh ra từ chính các
 * model phản hồi của backend -- cùng cái `envelope(...)` mà engine gửi và cùng những model mà các
 * route trả về -- nên đổi tên một trường trên server rồi sinh lại chính là thứ làm cái này fail:
 *
 *     cd duo-game-back
 *     conda run -n backend python -m scripts.duo_wire_capture
 */
class DuoWireContractTest {

    /** Phản chiếu `NetworkModule.json`, dựng lại ở đây để test không kéo vào class Android nào. */
    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val capture: JsonObject by lazy {
        val raw = checkNotNull(javaClass.getResourceAsStream("/duo_wire_capture.json")) {
            "duo_wire_capture.json is missing from test resources"
        }.bufferedReader().readText()
        json.parseToJsonElement(raw).jsonObject
    }

    private fun wsFrames(): List<Pair<String, String>> =
        capture.getValue("ws").jsonArray.map { element ->
            val type = element.jsonObject.getValue("type").jsonPrimitive.content
            type to element.toString()
        }

    @Test
    fun `every captured server frame decodes`() {
        val frames = wsFrames()
        assertTrue("fixture should hold real frames", frames.size >= 8)

        val undecodable = frames.filter { (_, raw) -> json.decodeDuoEvent(raw) == null }.map { it.first }
        assertEquals("frames the client cannot parse", emptyList<String>(), undecodable)
    }

    @Test
    fun `the frames that drive the match screen decode into the right events`() {
        val byType = wsFrames().associate { (type, raw) -> type to json.decodeDuoEvent(raw) }

        // Một câu hỏi tới cùng các option của nó nhưng không bao giờ cùng với đáp án.
        val push = byType["question.push"] as DuoEvent.QuestionPush
        assertTrue(push.data.question.options.isNotEmpty())
        assertTrue(push.data.token.isNotEmpty())
        assertTrue(push.data.deckRemaining > 0)

        // Đáp án chỉ được hé lộ cùng với kết quả, và chỉ cho người chơi đã trả lời.
        val answer = byType["answer.result"] as DuoEvent.AnswerResult
        assertTrue(answer.data.correctOptionIds.isNotEmpty())
        assertEquals(push.data.token, answer.data.token)
        assertNotNull(answer.data.blow)

        // Một cú đánh mà đối thủ giáng xuống thì tới chỗ ta dưới dạng một frame riêng, đã được áp vào rồi.
        val incoming = byType["opponent.answered"] as DuoEvent.OpponentAnswered
        assertTrue(incoming.data.damage > 0)

        // Mọi dấu thời gian tuyệt đối đều nằm trên một đồng hồ, và snapshot là thứ ghim nó vào đồng
        // hồ của ta.
        val tick = byType["state.tick"] as DuoEvent.StateTick
        assertTrue(tick.data.t > 0)
        assertTrue(tick.data.deadlineAt > tick.data.t)
        assertTrue(tick.data.yourDeckRemaining >= 0)

        val started = byType["match.started"] as DuoEvent.MatchStarted
        assertEquals(started.data.deckSize, tick.data.yourDeckRemaining + 1)

        val found = byType["match.found"] as DuoEvent.MatchFound
        assertNotNull(found.data.opponent)
        // Bắt được từ một phòng bạn bè, nơi chủ phòng vẫn còn phải bắt đầu match.
        assertEquals(false, found.data.autoStart)

        val finished = byType["match.finished"] as DuoEvent.MatchFinished
        assertEquals(
            "Elo is zero-sum, so the delta must be the difference it reports",
            finished.data.rating.after - finished.data.rating.before,
            finished.data.rating.delta,
        )

        val error = byType["error"] as DuoEvent.Failed
        assertEquals(
            "a real server error code must map to a known enum value, not the fallback",
            error.data.code,
            error.data.errorCode.name,
        )
    }

    @Test
    fun `every captured REST body decodes`() {
        val rest = capture.getValue("rest").jsonObject

        val matches = json.decodeFromString(
            ListSerializer(DuoMatchSummaryDto.serializer()),
            rest.getValue("MATCHES").toString(),
        )
        assertTrue(matches.isNotEmpty())

        val detail = json.decodeFromString(DuoMatchDetailDto.serializer(), rest.getValue("MATCH_DETAIL").toString())
        // Không còn bản phát lại từng câu trả lời nữa -- thứ mà một trang chi tiết còn nợ màn hình
        // là lượng máu mà cả hai phía kết thúc với, và mọi skill mà bên nào đã bắn ra.
        assertTrue(detail.myHpLeft >= 0)
        assertTrue(detail.skillUses.isNotEmpty())

        val stats = json.decodeFromString(DuoStatsDto.serializer(), rest.getValue("STATS").toString())
        assertEquals(stats.matchesPlayed, stats.wins + stats.losses + stats.draws)

        val board = json.decodeFromString(DuoLeaderboardDto.serializer(), rest.getValue("LEADERBOARD").toString())
        assertTrue(board.entries.isNotEmpty())
        // Sắp theo rating, thứ mà cái hàng tự ghim của chính mình trên bảng xếp hạng dựa vào.
        assertEquals(
            board.entries.sortedByDescending { it.rating }.map { it.userId },
            board.entries.map { it.userId },
        )
    }
}

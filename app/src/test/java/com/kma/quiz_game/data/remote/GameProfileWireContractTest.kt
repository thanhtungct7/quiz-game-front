package com.kma.quiz_game.data.remote

import com.kma.quiz_game.data.remote.dto.BenchmarkAnswerRequest
import com.kma.quiz_game.data.remote.dto.BenchmarkAttemptDto
import com.kma.quiz_game.data.remote.dto.BenchmarkAttemptStartRequest
import com.kma.quiz_game.data.remote.dto.BenchmarkResultDto
import com.kma.quiz_game.data.remote.dto.GameProfileDto
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `GET /game/profile` và các endpoint Benchmark Exam, xét tới mức tên từng trường.
 *
 * App giải mã với `ignoreUnknownKeys`, nghĩa là một trường mà DTO viết khác với server thì không
 * fail -- nó âm thầm lùi về giá trị mặc định. Đó đúng là cách `pending_benchmark_level` bị bỏ
 * không đọc lâu như thế: server vẫn gửi nó, app giải mã ra một null, và một người học bị chặn ở
 * level 10 thì chẳng thấy lời mời nào và chẳng thấy lời giải thích nào. Các phép assert này kiểm
 * tra giá trị, không kiểm tra việc giải mã có thành công.
 *
 * Các payload phản chiếu `duo-game-back/app/schemas/game/game.py` (`GameProfileRead`) và
 * `duo-game-back/app/schemas/game/benchmark_exam.py`.
 */
class GameProfileWireContractTest {

    /** Phản chiếu `NetworkModule.json`, dựng lại ở đây để test không kéo vào class Android nào. */
    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private fun profileJson(pendingBenchmarkLevel: String) = """
        {
          "user_id": "user-1",
          "level": 10,
          "total_exp": 4800,
          "exp_for_current_level": 4500,
          "exp_for_next_level": 5500,
          "exp_to_next_level": 700,
          "gold": 320,
          "class_code": "ASSASSIN",
          "class_name": "Xạ thủ",
          "energy": {"current": 4, "maximum": 5, "next_regen_at": "2026-09-12T10:00:00Z"},
          "day_streak": 6,
          "best_day_streak": 11,
          "pending_benchmark_level": $pendingBenchmarkLevel
        }
    """.trimIndent()

    @Test
    fun `a capped profile carries the cap holding it back`() {
        val profile = json.decodeFromString(GameProfileDto.serializer(), profileJson("10"))

        assertEquals(10, profile.pendingBenchmarkLevel)
    }

    @Test
    fun `an uncapped profile reports nothing pending`() {
        val profile = json.decodeFromString(GameProfileDto.serializer(), profileJson("null"))

        assertNull(profile.pendingBenchmarkLevel)
    }

    /** Các server cũ thì có trước cả cái trường đó; vắng mặt phải đọc ra như null, không được sập. */
    @Test
    fun `a payload without the field decodes as nothing pending`() {
        val withoutField = profileJson("null")
            .lines()
            .filterNot { it.contains("pending_benchmark_level") }
            .joinToString("\n")
            .replace("\"best_day_streak\": 11,", "\"best_day_streak\": 11")

        val profile = json.decodeFromString(GameProfileDto.serializer(), withoutField)

        assertNull(profile.pendingBenchmarkLevel)
    }

    @Test
    fun `the rest of the profile still decodes alongside it`() {
        val profile = json.decodeFromString(GameProfileDto.serializer(), profileJson("25"))

        assertEquals(10, profile.level)
        assertEquals(4800, profile.totalExp)
        assertEquals(320, profile.gold)
        assertEquals(6, profile.dayStreak)
        assertEquals(4, profile.energy.current)
    }

    /** Trường của server là `cap_level`; gửi `capLevel` sẽ là một lỗi 422 ở mọi lượt thi. */
    @Test
    fun `a sitting is started with cap_level`() {
        val body = json.encodeToString(
            BenchmarkAttemptStartRequest.serializer(),
            BenchmarkAttemptStartRequest(capLevel = 25),
        )

        assertEquals("""{"cap_level":25}""", body)
    }

    /** Đúng một trường option đi ra, và cái không dùng thì bị bỏ đi chứ không gửi dưới dạng null. */
    @Test
    fun `an answer carries only the shape its question takes`() {
        val single = json.encodeToString(
            BenchmarkAnswerRequest.serializer(),
            BenchmarkAnswerRequest(challengeId = "c1", selectedOptionId = "o1"),
        )
        val ordered = json.encodeToString(
            BenchmarkAnswerRequest.serializer(),
            BenchmarkAnswerRequest(challengeId = "c2", selectedOptionIds = listOf("t2", "t1")),
        )

        assertEquals("""{"challenge_id":"c1","selected_option_id":"o1"}""", single)
        assertEquals("""{"challenge_id":"c2","selected_option_ids":["t2","t1"]}""", ordered)
    }

    @Test
    fun `a drawn paper decodes its id, bar and clock`() {
        val paper = json.decodeFromString(
            BenchmarkAttemptDto.serializer(),
            """
            {
              "attempt_id": "a1",
              "cap_level": 25,
              "questions": [],
              "total": 30,
              "pass_percent": 80,
              "started_at": "2026-09-13T12:00:00Z",
              "expires_at": "2026-09-13T12:45:00Z"
            }
            """.trimIndent(),
        )

        assertEquals("a1", paper.attemptId)
        assertEquals(80, paper.passPercent)
        assertEquals("2026-09-13T12:45:00Z", paper.expiresAt)
    }

    /** Điểm và profile đã được nhấc trần tới cùng nhau; profile không được giải mã ra toàn giá trị
     * mặc định. */
    @Test
    fun `a graded paper decodes the grade and the profile after it`() {
        val result = json.decodeFromString(
            BenchmarkResultDto.serializer(),
            """
            {
              "attempt_id": "a1",
              "cap_level": 10,
              "status": "PASSED",
              "correct_count": 24,
              "total": 30,
              "percent": 80,
              "pass_percent": 80,
              "passed": true,
              "submitted_at": "2026-09-13T12:30:00Z",
              "profile": ${profileJson("null")}
            }
            """.trimIndent(),
        )

        assertEquals(24, result.correctCount)
        assertEquals(80, result.passPercent)
        assertEquals(true, result.passed)
        assertEquals(4800, result.profile.totalExp)
        assertNull(result.profile.pendingBenchmarkLevel)
    }
}

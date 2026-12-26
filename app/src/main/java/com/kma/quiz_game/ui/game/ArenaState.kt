package com.kma.quiz_game.ui.game

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Những gì đấu trường vẽ ra, gói thành một giá trị bất biến duy nhất.
 *
 * Nghĩ theo phía chứ không theo vai. Sân khấu có một đấu sĩ bên trái và một đấu sĩ bên phải, còn
 * thứ đứng bên phải thì tuỳ chế độ: một monster trong một battle bài học, một hiệp sĩ thứ hai
 * trong một match duo. Bộ render chỉ biết đúng sự phân biệt đó ([rightIsHero]); mọi thứ khác -- ai
 * đang thắng, có thể đang tới lượt ai -- đều thuộc về màn hình phía trên nó.
 *
 * Lưu hạn chót chứ không lưu tiến độ: [castEndsAt] là một mốc trên đồng hồ của server và
 * [serverOffsetMs] chuyển một số đọc `elapsedRealtime` cục bộ sang thang đó, nên luồng GL tự tính
 * lần lấy đà đã đầy tới đâu ở mỗi frame thay vì giật từng bước mười lần mỗi giây theo các snapshot.
 * Một match duo thì chẳng có lần lấy đà nào cả -- không bên nào tấn công theo đồng hồ -- nên nó để
 * trống những trường đó và không có thanh nào được vẽ.
 */
data class ArenaState(
    /** Monster ở bên phải. Bỏ qua khi [rightIsHero]. */
    val artCode: String = "",
    val isBoss: Boolean = false,
    /**
     * Mỗi phía đánh nhau với tư cách môn phái nào, và mặc skin nào, lấy thẳng từ card người chơi
     * của server. Cặp bên phải chỉ được đọc khi [rightIsHero]: một monster có hình vẽ riêng.
     *
     * Rỗng nghĩa là "chưa biết", và nó vẽ ra môn phái mặc định chứ không vẽ gì cả -- một trận đấu
     * bắt đầu sớm hơn profile một frame thì vẫn phải có ai đó đứng trong đó.
     */
    val leftClassCode: String = "",
    val leftSkinCode: String = "",
    val rightClassCode: String = "",
    val rightSkinCode: String = "",
    /**
     * True trong một match duo: đấu sĩ bên phải là một người chơi thứ hai, vẽ từ trang hình của
     * môn phái họ, lật lại để đối mặt người bên trái và nhuộm màu để hai bên không bao giờ đọc ra
     * thành một -- không thì hai người chơi cùng môn phái sẽ là cùng một bức hình hai lần.
     */
    val rightIsHero: Boolean = false,
    val castEndsAt: Long = 0,
    val castIntervalMs: Int = 0,
    val serverOffsetMs: Long = 0,
    val enragedNext: Boolean = false,
    val leftCombo: Int = 0,
    val rightCombo: Int = 0,
    val finished: Boolean = false,
) {
    /** Lần lấy đà đã đầy tới đâu, 0..1, ở thời điểm cục bộ này. Bằng không khi chẳng có gì đang lấy đà. */
    fun castFraction(localNowMs: Long): Float {
        if (castIntervalMs <= 0 || castEndsAt <= 0) return 0f
        val remaining = (castEndsAt - (localNowMs + serverOffsetMs)).coerceAtLeast(0L)
        return (1f - remaining.toFloat() / castIntervalMs).coerceIn(0f, 1f)
    }
}

/** Một thứ đã xảy ra một lần và nên được thấy một lần: một cú trúng, một cú chịu đòn, một lần niệm. */
sealed interface ArenaEvent {
    /** Cú đánh của đấu sĩ bên trái đã giáng lên người bên phải. */
    data class LeftHit(val damage: Int, val critical: Boolean = false) : ArenaEvent

    /**
     * Cú đánh của đấu sĩ bên phải đã giáng lên người bên trái.
     *
     * [heavy] làm camera rung mạnh gấp đôi: một monster đang nổi điên ở PvE, một cú chí mạng ở duo.
     */
    data class RightHit(val damage: Int, val heavy: Boolean = false) : ArenaEvent

    data class SkillCast(val effect: String, val onLeft: Boolean = true) : ArenaEvent

    /** Một câu trả lời sai: không cú đánh nào giáng xuống, chỉ một nhịp loạng choạng cho người đã trả lời. */
    data class Miss(val onLeft: Boolean = true) : ArenaEvent

    /** Có ai đó về không. Mọi thứ đang bay đều bị bỏ. */
    data object Down : ArenaEvent
}

/**
 * Thứ duy nhất mà luồng UI và luồng GL dùng chung.
 *
 * State là một tham chiếu duy nhất mà bên ghi thay cả khối và bên đọc đọc cả khối, nên một frame
 * không bao giờ có thể được vẽ từ nửa snapshot này và nửa snapshot kế tiếp. Các sự kiện thì đi qua
 * một hàng đợi vì chúng không được bỏ sót: một cú trúng xảy ra giữa hai frame thì vẫn phải nháy lên.
 *
 * Không thứ gì ở đây chạm tới Compose, một ViewModel hay một coroutine. Luồng GL không phải main
 * thread, và với tay từ đó về bất cứ bên nào trong hai bên đó chính là cách kinh điển để làm một
 * bộ render sập trên một chiếc máy mà trong bản xem trước chưa từng sập.
 */
class ArenaBridge {
    private val current = AtomicReference(ArenaState())
    private val events = ConcurrentLinkedQueue<ArenaEvent>()
    /** Đặt true bởi GLThread sau khi render xong frame thứ 2; Compose chờ cờ này để hé màn phủ. */
    val firstFrameReady = AtomicBoolean(false)

    fun publish(state: ArenaState) {
        current.set(state)
    }

    fun emit(event: ArenaEvent) {
        // Tự tay chặn trần: một bộ render đang tạm nghỉ (màn hình tắt, app ở nền) thì thôi hút
        // hàng đợi, và một hàng đợi không chặn trần sẽ phình ra suốt thời gian trận đấu còn chạy.
        while (events.size >= MAX_PENDING_EVENTS) events.poll()
        events.add(event)
    }

    fun state(): ArenaState = current.get()

    fun drainEvents(): List<ArenaEvent> {
        if (events.isEmpty()) return emptyList()
        val drained = ArrayList<ArenaEvent>(events.size)
        while (true) drained.add(events.poll() ?: break)
        return drained
    }

    private companion object {
        const val MAX_PENDING_EVENTS = 32
    }
}

package com.kma.quiz_game.ui.screens.battle

import com.kma.quiz_game.data.remote.dto.LoadoutSlotDto
import com.kma.quiz_game.data.repository.BattleSession

/**
 * Những gì màn hình battle vẽ: session đang sống cộng với chút ít thứ chỉ thuộc về phần trình bày.
 *
 * Ở đây không còn đồng hồ đếm ngược nào nữa. Đồng hồ duy nhất trong một trận đấu thuộc về monster,
 * nó được công bố dưới dạng một hạn chót chứ không phải một khoảng thời gian, và đấu trường thì nội
 * suy nó trên luồng GL -- nên ở phía này không có gì phải tích tắc.
 */
data class BattleUiState(
    val session: BattleSession = BattleSession(),
    val showExitDialog: Boolean = false,
    /** Ba skill đã trang bị, dùng chung với duo -- một tầng game, hai chế độ. */
    val loadout: List<LoadoutSlotDto> = emptyList(),
    /**
     * Mỗi skill đã niệm thì khi nào niệm lại được, theo đồng hồ của server.
     *
     * Tích lại ở phía client từ `skill.used`, vì server chỉ báo thời gian hồi cho đúng cái skill
     * vừa niệm. Thuần để làm xám một cái nút: server từ chối một lần niệm quá sớm bất kể cái map
     * này nói gì.
     */
    val skillReadyAt: Map<String, Long> = emptyMap(),
    /**
     * Được đặt khi người chơi đã bỏ đi mà server thì chưa nói gì.
     *
     * Việc rời đi thường là lời của server -- nó trả lời `battle.leave` bằng `battle.finished` và
     * màn hình kết quả tiếp quản. Trên một socket đã chết thì chẳng có câu trả lời nào để chờ, mà
     * một người chơi đã xác nhận muốn ra thì không được bị nó giữ lại trong trận đấu.
     */
    val hasLeft: Boolean = false,
    /**
     * Chỉ với câu hỏi ORDER: các ô từ đã đặt vào câu tới giờ, theo đúng thứ tự đó.
     *
     * Cục bộ trong màn hình vì một cái câu dựng nửa vời thì không phải một câu trả lời -- không gì
     * đi lên server cho tới khi ô cuối cùng hạ xuống. Bị xoá mỗi khi một câu hỏi mới được đẩy ra.
     */
    val placedOptionIds: List<String> = emptyList(),
) {
    /** Skill này có niệm được ngay lúc này hay không, tại đúng thời điểm này trên đồng hồ của server. */
    fun canCast(code: String, manaCost: Int, serverNowMs: Long): Boolean =
        session.isFighting &&
            session.mana >= manaCost &&
            serverNowMs >= (skillReadyAt[code] ?: 0L)

    fun rechargingCodes(serverNowMs: Long): Set<String> =
        skillReadyAt.filterValues { it > serverNowMs }.keys
}

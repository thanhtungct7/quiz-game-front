package com.kma.quiz_game.ui.components.battle

/**
 * Một ký tự hình cho một monster, khoá theo `art_code` của danh mục.
 *
 * Dành cho những chỗ một monster được *gọi tên* chứ không phải bị đánh: cửa ải trên lộ trình học,
 * và màn hình kết quả sau trận đấu. Còn trong trận đấu thì monster do
 * [com.kma.quiz_game.ui.game.BattleArena] vẽ trên mặt GL -- một ký tự hình thì không bẹp xuống
 * được khi bị đánh.
 *
 * Dùng ký tự hình chứ không dùng drawable: danh mục có thể mọc thêm một monster bất cứ lúc nào, và
 * một code không có hình vẽ thì vẫn nên vẽ ra *một thứ gì đó* chứ không phải một cửa ải trống.
 * Đổi chúng sang asset thật về sau là một thay đổi chỉ gói trong cái map này.
 */
private val ART_BY_CODE = mapOf(
    "SLIME" to "🟢",
    "SLIME_KING" to "👑",
    "GOBLIN" to "👺",
    "GOBLIN_CHIEF" to "🗿",
    "DIRE_WOLF" to "🐺",
    "ALPHA_WOLF" to "🐺",
    "GOLEM" to "🪨",
    "STONE_TITAN" to "🗿",
    "WRAITH" to "👻",
    "LICH" to "💀",
    "DRAKE" to "🐉",
    "DRAGON" to "🐲",
)

private const val FALLBACK_ART = "👾"

fun monsterArt(artCode: String): String = ART_BY_CODE[artCode] ?: FALLBACK_ART

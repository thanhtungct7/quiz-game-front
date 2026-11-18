package com.kma.quiz_game.ui.game.art

/**
 * Mỗi sprite nằm ở đâu bên trong hai trang hình mà đấu trường nạp vào.
 *
 * Sinh ra bởi `tools/battle-art/build_battle_art.py` và được check-in chứ không đọc từ một
 * manifest lúc chạy: các con số chỉ đổi khi hình vẽ đổi, và một cái bảng mà trình biên dịch thấy
 * được thì hơn một file mà bộ render phải parse trên luồng GL trước khi nó vẽ được một frame.
 *
 * Cố ý là dữ liệu thuần -- không có kiểu nào của libGDX -- để phép tra có ý nghĩa thật (sprite nào
 * cho `art_code` nào, và làm gì khi chẳng có cái nào) test được mà không cần một GL context.
 */
object BattleArt {

    /** Mũi tên của cung thủ, đòn phóng duy nhất có hình vẽ riêng. Một phép thuật thì được vẽ ra, không cắt. */
    const val ARROW = "battle/arrow.png"

    const val MONSTER_PAGE = "battle/monsters.png"
    const val BACKDROP = "battle/backdrop.png"

    /**
     * Mỗi môn phái một trang, mỗi trang có lưới và thời lượng clip của cái pack nó đến từ đó.
     *
     * Cố ý không dùng một lưới chung. Ba pack được vẽ ở các độ phân giải khác nhau, và ép chúng
     * vào một cỡ frame chung sẽ có nghĩa là lấy mẫu lại pixel art -- nên mỗi cái giữ hộp frame
     * riêng của mình và đấu trường thì phóng nó trên màn hình (xem [HeroArt.bodyHeight]).
     *
     * Sinh ra bởi `tools/battle-art/build_battle_art.py`; dán kết quả của nó lên cái map này.
     */
    val HEROES: Map<String, HeroArt> = mapOf(
        "WARRIOR" to HeroArt(
            page = "battle/hero.png",
            columns = 8, frameWidth = 81, frameHeight = 50,
            feet = 50, bodyHeight = 40,
            bodyCentre = 0.284f, bodyHalfWidth = 0.284f,
            clips = mapOf(
                HeroClip.IDLE to Clip(0, 8, 8.0f, looping = true),
                HeroClip.ATTACK to Clip(8, 6, 14.0f),
                HeroClip.HURT to Clip(14, 3, 11.0f),
                HeroClip.CAST to Clip(17, 5, 12.0f),
            ),
        ),
        "MAGE" to HeroArt(
            page = "battle/hero_mage.png",
            columns = 8, frameWidth = 93, frameHeight = 68,
            feet = 68, bodyHeight = 43,
            bodyCentre = 0.3548f, bodyHalfWidth = 0.1505f,
            clips = mapOf(
                HeroClip.IDLE to Clip(0, 6, 8.0f, looping = true),
                HeroClip.ATTACK to Clip(6, 8, 14.0f),
                HeroClip.HURT to Clip(14, 4, 11.0f),
                HeroClip.CAST to Clip(18, 8, 12.0f),
            ),
            attack = AttackStyle.SPELL,
        ),
        "ARCHER" to HeroArt(
            page = "battle/hero_archer.png",
            columns = 8, frameWidth = 46, frameHeight = 45,
            feet = 45, bodyHeight = 36,
            bodyCentre = 0.3478f, bodyHalfWidth = 0.3478f,
            clips = mapOf(
                HeroClip.IDLE to Clip(0, 10, 8.0f, looping = true),
                HeroClip.ATTACK to Clip(10, 6, 14.0f),
                HeroClip.HURT to Clip(16, 3, 11.0f),
                // Huntress 2 chỉ dựng hoạt ảnh cho một đòn tấn công, nên giương cung chính là dáng
                // vẻ của việc niệm phép.
                HeroClip.CAST to Clip(19, 6, 12.0f),
            ),
            attack = AttackStyle.ARROW,
        ),
    )

    /** Môn phái mà một người chơi chưa có class sẽ đánh nhau với tư cách đó, và là phương án dự
     * phòng cho một code lạ. */
    val DEFAULT_HERO: HeroArt = HEROES.getValue("WARRIOR")

    /** Một bộ trang phục: nó thuộc môn phái nào, và trang hình để vẽ môn phái đó khi đang mặc nó. */
    private data class Costume(val school: String, val page: String)

    /**
     * Mọi bộ trang phục mà shop bán, theo code vật phẩm.
     *
     * Một bộ trang phục thuộc về đúng một môn phái, vì nó chính là trang hình của môn phái đó với
     * các sắc màu áo được xoay đi -- chẳng có cách nào khoác áo chiến của hiệp sĩ lên người cung thủ.
     *
     * Hôm nay chẳng có gì chặn một người chơi mua và mặc trang phục của môn phái khác: shop không
     * lọc theo class và `wear_skin` chỉ kiểm tra quyền sở hữu. Nên chỗ này lùi về chính trang hình
     * của môn phái đó chứ không vẽ sai nhân vật -- một bộ trang phục chẳng làm gì thì là một món
     * mua tệ, nhưng một pháp sư hoá thành một hiệp sĩ đổi màu giữa match thì là một lỗi.
     */
    private val COSTUMES: Map<String, Costume> = mapOf(
        "SKIN_ROOKIE" to Costume("WARRIOR", "battle/hero_rookie.png"),
        "SKIN_SCHOLAR" to Costume("WARRIOR", "battle/hero_scholar.png"),
        "SKIN_OFFICE" to Costume("WARRIOR", "battle/hero_office.png"),
        "SKIN_NIGHT" to Costume("WARRIOR", "battle/hero_night.png"),
        "SKIN_ORATOR" to Costume("WARRIOR", "battle/hero_orator.png"),
        "SKIN_LAUREATE" to Costume("WARRIOR", "battle/hero_laureate.png"),
        "SKIN_MAGE_INK" to Costume("MAGE", "battle/hero_mage_ink.png"),
        "SKIN_MAGE_EMBER" to Costume("MAGE", "battle/hero_mage_ember.png"),
        "SKIN_MAGE_JADE" to Costume("MAGE", "battle/hero_mage_jade.png"),
        "SKIN_ARCHER_DUSK" to Costume("ARCHER", "battle/hero_archer_dusk.png"),
        "SKIN_ARCHER_AZURE" to Costume("ARCHER", "battle/hero_archer_azure.png"),
        "SKIN_ARCHER_PLUM" to Costume("ARCHER", "battle/hero_archer_plum.png"),
    )

    /**
     * Một `class_code` của server thì vẽ ra môn phái nào.
     *
     * `ASSASSIN` là cái code mà cung thủ vẫn còn đáp lời: môn phái đó đã bị đổi tên hai lần mà cái
     * code thì chưa từng dịch đi, nên đây là chỗ duy nhất phải biết điều đó.
     */
    private fun schoolFor(classCode: String?): String = when (classCode?.uppercase()) {
        "MAGE" -> "MAGE"
        "ASSASSIN", "ARCHER", "SCHOLAR" -> "ARCHER"
        else -> "WARRIOR"
    }

    /** Hình vẽ cho một đấu sĩ: môn phái của họ, đang mặc bộ trang phục của họ. */
    fun heroFor(classCode: String?, skinCode: String? = null): HeroArt {
        val school = schoolFor(classCode)
        val art = HEROES[school] ?: DEFAULT_HERO
        val costume = COSTUMES[skinCode?.uppercase()] ?: return art
        return if (costume.school == school) art.copy(page = costume.page) else art
    }

    /**
     * Mỗi `art_code` trong danh mục một mục.
     *
     * Các bậc `_KING`/`_CHIEF`/`ALPHA_`/`STONE_` được một ô hình riêng chứ không phải một bản sao
     * nhuộm màu của con vật gốc: bộ CC0 có một người em họ to hơn cho từng cái trong số đó, và một
     * con hobgoblin đọc ra là một con goblin được thăng cấp theo cách mà một con goblin to hơn thì không.
     */
    val MONSTERS: Map<String, MonsterArt> = mapOf(
        "SLIME" to MonsterArt(1, 53, 64, 44, 74f),
        "SLIME_KING" to MonsterArt(66, 1, 64, 96, 92f),
        "GOBLIN" to MonsterArt(131, 45, 50, 52, 88f),
        "GOBLIN_CHIEF" to MonsterArt(182, 35, 60, 62, 98f),
        "DIRE_WOLF" to MonsterArt(243, 35, 62, 62, 74f),
        "ALPHA_WOLF" to MonsterArt(306, 33, 64, 64, 84f),
        "GOLEM" to MonsterArt(371, 35, 62, 62, 100f),
        "STONE_TITAN" to MonsterArt(434, 35, 62, 62, 112f),
        "WRAITH" to MonsterArt(497, 35, 56, 62, 92f),
        "LICH" to MonsterArt(554, 33, 58, 64, 96f),
        "DRAKE" to MonsterArt(613, 33, 64, 64, 96f),
        "DRAGON" to MonsterArt(678, 33, 64, 64, 116f),
    )

    /**
     * Sprite cho một code, hoặc null với cái nào mà danh mục mọc thêm sau khi trang này đã đóng gói.
     *
     * Một giá trị null không phải một thất bại: đấu trường lùi về cái bóng người vẽ sẵn mà nó dùng
     * từ thời chưa có sprite nào cả, nên một monster thêm vào phía server thì vẫn xuất hiện trong
     * một trận đấu chứ không để lại một sân khấu trống.
     */
    fun monster(artCode: String): MonsterArt? = MONSTERS[artCode]
}

/**
 * Một con vật trên trang hình monster.
 *
 * [worldHeight] là nó đứng cao bao nhiêu theo đơn vị riêng của đấu trường, không phải cái ô hình
 * cao bao nhiêu: các ô hình đều xấp xỉ vuông 32 pixel, và vẽ một con slime với một con rồng cùng
 * chiều cao sẽ ném đi cảm giác tỷ lệ duy nhất mà trận đấu có.
 */
data class MonsterArt(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val worldHeight: Float,
)

/**
 * Một đấu sĩ đang làm gì. Đó là những frame nào thì tuỳ môn phái của họ -- xem [HeroArt.clips].
 */
enum class HeroClip { IDLE, ATTACK, HURT, CAST }

/**
 * Một môn phái tới được chỗ đối thủ bằng cách nào.
 *
 * [MELEE] thì rút ngắn khoảng cách: đấu sĩ trượt ngang sân khấu, đánh, rồi về. Đó là lối duy nhất
 * đấu trường có hồi mà ai cũng là hiệp sĩ.
 *
 * Hai lối kia thì ở nhà và gửi một thứ gì đó đi thay cho mình, vì một pháp sư chạy hết chiều dài
 * sân khấu để vung một cây trượng -- hay một cung thủ làm thế trong lúc tay đang giương cung -- thì
 * đọc ra là một lỗi, không phải một đòn tấn công. Đòn phóng bay qua đúng trong khoảng thời gian mà
 * một cú lao vẫn cần, nên thời điểm cú đánh giáng xuống thì không đổi và không gì phía trên bộ
 * render phải biết một đấu sĩ dùng lối nào.
 */
enum class AttackStyle { MELEE, ARROW, SPELL }

/** Một chuỗi frame trên một trang hình anh hùng, ở tốc độ frame mà chính pack của nó dựng hoạt ảnh. */
data class Clip(
    val start: Int,
    val count: Int,
    val fps: Float,
    val looping: Boolean = false,
) {
    val seconds: Float get() = count / fps

    /** Frame nào của clip này đang hiện ở giây thứ [elapsed]. Một clip đã hết thì giữ nguyên frame cuối. */
    fun frameAt(elapsed: Float): Int {
        val step = (elapsed * fps).toInt()
        val index = if (looping) step % count else step.coerceAtMost(count - 1)
        return start + index
    }
}

/**
 * Trang hình của một môn phái: lưới của nó, đấu sĩ đứng ở đâu bên trong một frame, và bốn clip của nó.
 *
 * [bodyHeight] là thứ làm cho ba pack vẽ ở ba độ phân giải đứng cùng chiều cao trên một sân khấu.
 * Đấu trường phóng một frame sao cho [bodyHeight] -- chính người đấu sĩ, không phải cái hộp quanh
 * anh ta -- ra đúng một số đơn vị thế giới cố định, nên một pack vẽ sprite cao hơn thì không tạo ra
 * một đấu sĩ cao hơn.
 *
 * [bodyCentre] và [bodyHalfWidth] là các tỷ lệ của [frameWidth]. Cái hộp rộng hơn người đấu sĩ, vì
 * một đòn tấn công phóng một thanh kiếm hay một phép thuật băng qua nó và mọi frame dùng chung một
 * cái hộp; không có hai giá trị này thì đấu trường sẽ canh giữa cái hộp chứ không canh giữa con
 * người, và anh ta sẽ trượt sang một bên ngay khi vung tay.
 */
data class HeroArt(
    val page: String,
    val columns: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    /** Mặt đất nằm ở đâu bên trong một frame, tính theo pixel frame kể từ đỉnh của nó. */
    val feet: Int,
    /** Chính người đấu sĩ cao bao nhiêu, theo pixel frame, khi đứng im. */
    val bodyHeight: Int,
    val bodyCentre: Float,
    val bodyHalfWidth: Float,
    val clips: Map<HeroClip, Clip>,
    val attack: AttackStyle = AttackStyle.MELEE,
) {
    val isRanged: Boolean get() = attack != AttackStyle.MELEE

    /** Anh ta ở đâu khi frame đã được lật, dành cho đấu sĩ hướng về phía ngược lại. */
    val bodyCentreMirrored: Float get() = 1f - bodyCentre

    /** Lùi về clip đứng im: một pack thiếu một clip thì không được làm dừng trận đấu. */
    fun clip(clip: HeroClip): Clip = clips[clip] ?: clips.getValue(HeroClip.IDLE)
}

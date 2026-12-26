package com.kma.quiz_game.ui.game.art

import android.util.Log
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable

/**
 * Hình vẽ của đấu trường, nạp một lần và giữ suốt đời trận đấu.
 *
 * Một nhúm trang hình, không có file atlas nào. Một
 * [com.badlogic.gdx.graphics.g2d.TextureAtlas] sẽ chẳng mua được gì ở đây -- một trận đấu có nhiều
 * nhất bốn texture, mỗi cái bind một lần mỗi frame, và cái bảng region thì vốn đã là một hằng số
 * biên dịch trong [BattleArt] -- trong khi phải trả giá bằng một manifest sinh tự động có thể trôi
 * lệch khỏi các trang hình nó mô tả.
 *
 * [load] trả về null chứ không throw. Một trang hình thiếu hoặc hỏng là lý do để vẽ lại những cái
 * bóng người cũ, không phải lý do để dẹp một trận đấu người chơi đang dở.
 */
class BattleSprites private constructor(
    private val monsterPage: Texture,
    private val backdropPage: Texture,
) : Disposable {

    val backdrop: TextureRegion = TextureRegion(backdropPage)

    /**
     * Các trang hình anh hùng, nạp vào ở lần đầu một đấu sĩ cần tới một cái và giữ suốt phần còn
     * lại của trận đấu.
     *
     * Nạp kiểu lười chứ không nạp sẵn vì một trận đấu dùng nhiều nhất hai cái trong số đó -- mỗi
     * phía một môn phái -- và lúc mặt vẽ được tạo ra thì chưa biết là hai cái nào. Một trang nạp
     * thất bại thì được ghi nhớ là thất bại, để một file hỏng không bị giải mã lại ở từng frame.
     *
     * Chỉ bao giờ được chạm tới từ luồng GL, bên trong `render`, mà đó cũng là luồng duy nhất được
     * phép tạo một [Texture].
     */
    private val heroPages = HashMap<String, HeroPage?>()

    private class HeroPage(val texture: Texture, val art: HeroArt) {
        val frames: List<TextureRegion> = buildList {
            val cells = (texture.width / art.frameWidth) * (texture.height / art.frameHeight)
            repeat(cells) { index ->
                add(
                    TextureRegion(
                        texture,
                        (index % art.columns) * art.frameWidth,
                        (index / art.columns) * art.frameHeight,
                        art.frameWidth,
                        art.frameHeight,
                    )
                )
            }
        }

        /**
         * Các frame lật lại để hướng về phía ngược lại.
         *
         * Dựng một lần chứ không lật ngay lúc cần: một phép flip trên [TextureRegion] làm thay đổi
         * UV của region, và làm thế với một frame dùng chung giữa lúc đang vẽ sẽ để đấu sĩ nào
         * được vẽ kế tiếp quay mặt ra sau.
         */
        val mirrored: List<TextureRegion> =
            frames.map { frame -> TextureRegion(frame).apply { flip(true, false) } }
    }

    private val monsterRegions: Map<String, TextureRegion> =
        BattleArt.MONSTERS.mapValues { (_, art) ->
            TextureRegion(monsterPage, art.x, art.y, art.width, art.height)
        }

    /**
     * Một frame của một đấu sĩ. [mirrored] quay họ lại, dành cho đối thủ duo.
     *
     * Null khi trang hình của môn phái đó không nạp được -- phía gọi sẽ vẽ một cái bóng người, đúng
     * như nó đã làm hồi cả bộ hình vẽ còn thiếu.
     */
    fun hero(
        art: HeroArt,
        clip: HeroClip,
        elapsed: Float,
        mirrored: Boolean = false,
    ): TextureRegion? {
        val page = heroPages.getOrPut(art.page) { loadHeroPage(art) } ?: return null
        val frames = if (mirrored) page.mirrored else page.frames
        return frames.getOrNull(art.clip(clip).frameAt(elapsed))
    }

    /** Nạp sẵn trang hình anh hùng ngay trong `create()` để frame đầu không bị khựng vì giải mã texture. */
    fun preloadHero(art: HeroArt) {
        heroPages.getOrPut(art.page) { loadHeroPage(art) }
    }

    private fun loadHeroPage(art: HeroArt): HeroPage? = try {
        val texture = Texture(Gdx.files.internal(art.page)).apply {
            setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        }
        HeroPage(texture, art)
    } catch (error: Throwable) {
        Log.w(TAG, "Hero page missing: ${art.page}", error)
        null
    }

    /** Null với một `art_code` mà trang này được đóng gói mà không có nó -- phía gọi sẽ vẽ một cái bóng người. */
    fun monster(artCode: String): TextureRegion? = monsterRegions[artCode]

    /**
     * Mũi tên của cung thủ, nạp ở lần dùng đầu tiên như một trang hình anh hùng.
     *
     * Có texture riêng của nó chứ không nằm ở một góc của một trong các trang hình: nó thuộc về
     * pack huntress, có kích thước 24x5, và nhồi một mảnh mỏng thế vào một lưới các frame 46x45 sẽ
     * phí nhiều chỗ hơn là cái giá của một lần bind thêm. Null nghĩa là file bị thiếu, và phía gọi
     * lùi về việc vẽ một cái lao.
     */
    fun arrow(mirrored: Boolean): TextureRegion? {
        if (!arrowLoaded) {
            arrowLoaded = true
            runCatching {
                val texture = Texture(Gdx.files.internal(BattleArt.ARROW)).apply {
                    setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                }
                arrowTexture = texture
                arrowRegion = TextureRegion(texture)
                arrowMirrored = TextureRegion(texture).apply { flip(true, false) }
            }.onFailure { Log.w(TAG, "Arrow sprite missing", it) }
        }
        return if (mirrored) arrowMirrored else arrowRegion
    }

    private var arrowLoaded = false
    private var arrowTexture: Texture? = null
    private var arrowRegion: TextureRegion? = null
    private var arrowMirrored: TextureRegion? = null

    override fun dispose() {
        heroPages.values.forEach { it?.texture?.dispose() }
        arrowTexture?.dispose()
        monsterPage.dispose()
        backdropPage.dispose()
    }

    companion object {
        private const val TAG = "BattleSprites"

        fun load(): BattleSprites? = try {
            // Nearest cho sprite và linear cho phông nền, vì chúng là hai loại tranh khác nhau:
            // sprite là pixel art vẽ to gấp mười lần và buộc phải giữ nét, còn phông nền là một
            // bức tranh mượt và sẽ bị vằn nếu không được lọc. Các trang hình anh hùng thì không
            // nạp ở đây -- xem [heroPages].
            val monsters = Texture(Gdx.files.internal(BattleArt.MONSTER_PAGE)).apply {
                setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
            }
            val backdrop = Texture(Gdx.files.internal(BattleArt.BACKDROP)).apply {
                setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
            BattleSprites(monsters, backdrop)
        } catch (error: Throwable) {
            Log.w(TAG, "Battle artwork missing; falling back to drawn shapes", error)
            null
        }
    }
}

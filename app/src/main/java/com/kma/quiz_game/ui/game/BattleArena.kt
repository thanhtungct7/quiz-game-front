package com.kma.quiz_game.ui.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.kma.quiz_game.ui.game.art.AttackStyle
import com.kma.quiz_game.ui.game.art.BattleArt
import com.kma.quiz_game.ui.game.art.BattleSprites
import com.kma.quiz_game.ui.game.art.HeroArt
import com.kma.quiz_game.ui.game.art.HeroClip
import kotlin.math.max
import kotlin.math.min

/**
 * Đấu trường battle: mọi thứ trên màn hình chuyển động ở sáu mươi frame mỗi giây.
 *
 * Cố ý *không phải* cả màn hình battle. Câu hỏi, các nút option, các thanh máu và thanh skill là
 * Compose, vẽ chồng lên cái mặt này -- chúng là chữ và điều khiển, mà dựng lại chúng ở đây sẽ trả
 * giá bằng khả năng tiếp cận, phép dàn chữ và theme để chẳng được gì. Thứ sống ở đây là thứ
 * Compose làm dở: một vòng lấy đà buộc phải mượt, một đấu sĩ bẹp xuống khi bị đánh, và những con số
 * sát thương bay lên rồi tan đi.
 *
 * Hai đấu sĩ, một bên trái và một bên phải, và một bộ render cho cả hai chế độ. Trong một battle
 * bài học thì bên phải là một monster; trong một match duo thì đó là một hiệp sĩ thứ hai, vẽ từ
 * cùng trang sprite, lật lại để đối mặt người thứ nhất và nhuộm màu để hai bên không bao giờ đọc
 * ra thành một. Mọi thứ bên dưới đó -- những cú lao, những cái giật mình, những con số bay, cú rung
 * -- vốn đã đối xứng rồi và được dùng chung y nguyên.
 *
 * Phông nền được vẽ ở đây chứ không do Compose vẽ phía sau cái mặt này, và đó không phải một sở
 * thích. Một mặt GL là một lớp riêng mà window đục một lỗ cho nó; bất cứ thứ gì Compose tô phía
 * sau nó sẽ bị ghép *chồng lên* nó, không phải ở dưới. Nên cái sân khấu thuộc về đấu trường.
 *
 * Sprite đến từ [BattleSprites], thứ trả về null khi các trang hình của nó bị thiếu -- khi đó mọi
 * lệnh vẽ ở đây lùi về những hình khối mà màn hình này ra mắt cùng, và trận đấu cứ tiếp tục.
 */
class BattleArena(private val bridge: ArenaBridge) : ApplicationAdapter() {

    private lateinit var shapes: ShapeRenderer
    private lateinit var batch: SpriteBatch
    private lateinit var font: BitmapFont
    private lateinit var camera: OrthographicCamera
    private var sprites: BattleSprites? = null

    private val floaters = ArrayList<Floater>()
    private val tint = Color()

    /** Số giây còn lại của cái giật mình ở mỗi đấu sĩ, và của cú rung màn hình mà một cú đánh gây ra. */
    private var rightFlinch = 0f
    private var leftFlinch = 0f
    private var shake = 0f
    /** Số giây còn lại của cú loạng choạng mà một câu trả lời sai gây ra, theo từng phía. */
    private var leftStagger = 0f
    private var rightStagger = 0f
    /** Chạy mãi mãi; dẫn nhịp nhún đứng im để một trận đấu tĩnh không phải một bức ảnh tĩnh. */
    private var clock = 0f

    /** Mỗi hiệp sĩ đang làm gì, và đã làm tới đâu. */
    private var leftClip = HeroClip.IDLE
    private var leftElapsed = 0f
    private var rightClip = HeroClip.IDLE
    private var rightElapsed = 0f

    /** Cú đánh đang bay nếu có, cộng với bất cứ thứ gì giáng xuống trong lúc đã có một cú đang bay. */
    private var leftLunge: Lunge? = null
    private var rightLunge: Lunge? = null
    private val pendingLeft = ArrayDeque<Lunge>()
    private val pendingRight = ArrayDeque<Lunge>()
    private var renderedFrames = 0

    override fun create() {
        renderedFrames = 0
        bridge.firstFrameReady.set(false)
        shapes = ShapeRenderer()
        batch = SpriteBatch()
        // Font đóng kèm trong gdx.jar: các con số sát thương là thứ duy nhất ở đây là chữ.
        font = BitmapFont()
        camera = OrthographicCamera()
        val loaded = BattleSprites.load()
        sprites = loaded
        // Nạp sẵn sprite anh hùng ngay trong create() thay vì đợi tới frame đầu trong render().
        val initial = bridge.state()
        if (loaded != null) {
            loaded.preloadHero(leftArt(initial))
            if (initial.rightIsHero) loaded.preloadHero(rightArt(initial))
        }
        resize(Gdx.graphics.width, Gdx.graphics.height)
    }

    override fun resize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        // Một chiều cao thế giới cố định giữ các đấu sĩ cùng cỡ trên mọi máy; chiều rộng thì đi
        // theo tỷ lệ khung hình, nên một máy cao sẽ có một đấu trường cao hơn chứ không bị kéo giãn.
        val worldWidth = WORLD_HEIGHT * (width.toFloat() / height.toFloat())
        camera.setToOrtho(false, worldWidth, WORLD_HEIGHT)
        camera.update()
        font.data.setScale(WORLD_HEIGHT / height.toFloat() * FONT_SCALE)
    }

    override fun render() {
        val delta = min(Gdx.graphics.deltaTime, MAX_DELTA)
        val state = bridge.state()
        val now = android.os.SystemClock.elapsedRealtime()

        advance(delta, state)
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        applyShake()
        shapes.projectionMatrix = camera.combined
        batch.projectionMatrix = camera.combined

        val worldWidth = camera.viewportWidth
        val ground = WORLD_HEIGHT * GROUND_Y
        // Một hiệp sĩ có hoạt ảnh đứng im riêng của mình; chỉ monster mới cần nhịp nhún để trông
        // như còn sống.
        val bob = if (state.rightIsHero) 0f else MathUtils.sin(clock * IDLE_SPEED) * IDLE_BOB

        val right = rightSize(state)
        val leftA = leftArt(state)
        val rightA = rightArt(state)
        val left = heroSize(leftA)
        // Monster thì luôn áp sát; chỉ môn phái của người chơi mới quyết định khác đi.
        val rightCloses = !state.rightIsHero || !rightA.isRanged
        val rightHomeX = worldWidth * RIGHT_X
        if (renderedFrames < 2) {
            renderedFrames++
            if (renderedFrames >= 2) bridge.firstFrameReady.set(true)
        }
        val leftHomeX = worldWidth * LEFT_X

        // Dừng lại trước mục tiêu chứ không dừng chồng lên nó: hai sprite đè nhau thì đọc ra như
        // một lỗi vẽ, không phải một cú đánh.
        var leftX = leftHomeX
        var leftY = ground
        leftLunge?.let {
            if (!leftA.isRanged) {
                val reach = lungeReach(it.elapsed)
                val touch = rightHomeX - right.halfWidth - left.halfWidth - LUNGE_GAP
                leftX = MathUtils.lerp(leftHomeX, touch, reach)
                leftY = ground + MathUtils.sin(reach * MathUtils.PI) * LUNGE_ARC
            }
        }
        if (leftLunge == null && leftStagger > 0f) {
            leftX -= leftStagger / STAGGER_SECONDS * STAGGER_SHIFT
        }

        var rightX = rightHomeX
        var rightY = ground + bob
        rightLunge?.let {
            if (rightCloses) {
                val reach = lungeReach(it.elapsed)
                val touch = leftHomeX + left.halfWidth + right.halfWidth + LUNGE_GAP
                rightX = MathUtils.lerp(rightHomeX, touch, reach)
                rightY = ground + bob + MathUtils.sin(reach * MathUtils.PI) * LUNGE_ARC
            }
        }
        if (rightLunge == null && rightStagger > 0f) {
            rightX += rightStagger / STAGGER_SECONDS * STAGGER_SHIFT
        }

        drawBackdrop(worldWidth)

        blend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawGround(worldWidth, ground)
        drawShadow(rightX, ground, right.halfWidth)
        drawShadow(leftX, ground, left.halfWidth)
        shapes.end()

        batch.begin()
        if (state.rightIsHero) {
            drawKnight(
                rightX, rightY, mirrored = true, clip = rightClip, elapsed = rightElapsed,
                art = rightArt(state),
            )
        } else {
            drawMonster(state, right, rightX, rightY)
        }
        drawKnight(
            leftX, leftY, mirrored = false, clip = leftClip, elapsed = leftElapsed,
            art = leftA,
        )

        val leftShot = shotFor(
            leftLunge, leftA, leftX + left.halfWidth, rightX - right.halfWidth,
            ground + HERO_BODY_WORLD * SHOT_HEIGHT, toRight = true,
        )
        val rightShot = if (state.rightIsHero) {
            shotFor(
                rightLunge, rightA, rightX - right.halfWidth, leftX + left.halfWidth,
                ground + HERO_BODY_WORLD * SHOT_HEIGHT, toRight = false,
            )
        } else {
            null
        }
        drawArrow(leftShot)
        drawArrow(rightShot)
        batch.end()

        blend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawCastBar(state, now, rightX, rightY, right)
        drawComboGlow(state.leftCombo, leftX, ground)
        drawComboGlow(state.rightCombo, rightX, ground)
        drawSpell(leftShot)
        drawSpell(rightShot)
        shapes.end()

        batch.begin()
        drawFloaters()
        batch.end()
    }

    // --- mô phỏng -----------------------------------------------------------

    /** Làm già các hiệu ứng tức thời, rồi nhận vào bất cứ gì đã xảy ra từ frame trước. */
    private fun advance(delta: Float, state: ArenaState) {
        clock += delta
        leftElapsed += delta
        rightElapsed += delta
        rightFlinch = max(0f, rightFlinch - delta)
        leftFlinch = max(0f, leftFlinch - delta)
        shake = max(0f, shake - delta)
        leftStagger = max(0f, leftStagger - delta)
        rightStagger = max(0f, rightStagger - delta)

        // Thời lượng các clip thuộc về pack, nên một clip đã hết thì được hỏi ở chính hình vẽ của
        // đấu sĩ đó chứ không hỏi ở một cái bảng dùng chung cho cả ba môn phái.
        val leftPlaying = leftArt(state).clip(leftClip)
        val rightPlaying = rightArt(state).clip(rightClip)
        if (!leftPlaying.looping && leftElapsed >= leftPlaying.seconds) playLeft(HeroClip.IDLE)
        if (!rightPlaying.looping && rightElapsed >= rightPlaying.seconds) playRight(HeroClip.IDLE)

        val iterator = floaters.iterator()
        while (iterator.hasNext()) {
            val floater = iterator.next()
            floater.age += delta
            if (floater.age >= FLOATER_LIFE) iterator.remove()
        }

        val worldWidth = if (camera.viewportWidth > 0f) camera.viewportWidth else WORLD_HEIGHT
        for (event in bridge.drainEvents()) {
            when (event) {
                is ArenaEvent.LeftHit ->
                    enqueue(pendingLeft, Lunge(event.damage, critical = event.critical))

                is ArenaEvent.RightHit ->
                    enqueue(pendingRight, Lunge(event.damage, heavy = event.heavy))

                is ArenaEvent.SkillCast -> {
                    if (event.onLeft) playLeft(HeroClip.CAST) else playRight(HeroClip.CAST)
                    val caster = if (event.onLeft) leftArt(state) else rightArt(state)
                    addFloater(
                        text = event.effect,
                        x = worldWidth * (if (event.onLeft) LEFT_X else RIGHT_X),
                        y = WORLD_HEIGHT * GROUND_Y + heroSize(caster).height,
                        color = COLOR_SKILL,
                        scale = SKILL_TEXT_SCALE,
                    )
                }

                ArenaEvent.Down -> {
                    rightFlinch = FLINCH_SECONDS * 3f
                    shake = SHAKE_SECONDS * 2f
                    leftLunge = null
                    rightLunge = null
                    pendingLeft.clear()
                    pendingRight.clear()
                }

                is ArenaEvent.Miss ->
                    if (event.onLeft) leftStagger = STAGGER_SECONDS
                    else rightStagger = STAGGER_SECONDS
            }
        }

        // Cú vung bắt đầu lúc đòn đánh rời đi, không phải lúc nó giáng xuống: clip phải đi được gần
        // hết đường vào thời điểm thanh kiếm tới được đấu sĩ kia.
        if (leftLunge == null && pendingLeft.isNotEmpty()) playLeft(HeroClip.ATTACK)
        if (state.rightIsHero && rightLunge == null && pendingRight.isNotEmpty()) {
            playRight(HeroClip.ATTACK)
        }

        // Mọi thứ trước đây bắn ra ngay khi một event tới (giật mình, số bay, rung) thì giờ bắn ra
        // lúc cú lao mà nó thuộc về thực sự tới được vạch chạm.
        val rightLabelY = WORLD_HEIGHT * GROUND_Y +
            if (state.rightIsHero) heroSize(rightArt(state)).height else MONSTER_LABEL_LIFT
        leftLunge = stepLunge(leftLunge, pendingLeft, delta) { lunge ->
            rightFlinch = FLINCH_SECONDS
            if (state.rightIsHero) playRight(HeroClip.HURT)
            addFloater(
                text = "-${lunge.damage}",
                x = worldWidth * RIGHT_X,
                y = rightLabelY,
                color = if (lunge.critical) COLOR_CRIT else COLOR_HIT,
                scale = if (lunge.critical) CRIT_TEXT_SCALE else 1f,
            )
        }
        rightLunge = stepLunge(rightLunge, pendingRight, delta) { lunge ->
            leftFlinch = FLINCH_SECONDS
            playLeft(HeroClip.HURT)
            shake = if (lunge.heavy) SHAKE_SECONDS * 2f else SHAKE_SECONDS
            addFloater(
                text = "-${lunge.damage}",
                x = worldWidth * LEFT_X,
                y = WORLD_HEIGHT * GROUND_Y + heroSize(leftArt(state)).height,
                color = COLOR_TAKEN,
                scale = 1f,
            )
        }

        if (state.finished) {
            floaters.clear()
            leftLunge = null
            rightLunge = null
            pendingLeft.clear()
            pendingRight.clear()
        }
    }

    private fun playLeft(clip: HeroClip) {
        leftClip = clip
        leftElapsed = 0f
    }

    private fun playRight(clip: HeroClip) {
        rightClip = clip
        rightElapsed = 0f
    }

    private fun enqueue(queue: ArrayDeque<Lunge>, lunge: Lunge) {
        // Chặn trần theo đúng cách ArenaBridge.emit làm: một bộ render đang tạm nghỉ không được
        // tích lại một hàng tồn không chặn trần những cú đánh để rồi đuổi bù khi nó chạy lại.
        while (queue.size >= MAX_PENDING_LUNGES) queue.removeFirst()
        queue.addLast(lunge)
    }

    /** Đẩy một cú lao đi trước một frame và bắn [onImpact] ngay khi nó vượt qua vạch chạm. */
    private fun stepLunge(
        current: Lunge?,
        queue: ArrayDeque<Lunge>,
        delta: Float,
        onImpact: (Lunge) -> Unit,
    ): Lunge? {
        val lunge = current ?: queue.removeFirstOrNull() ?: return null
        lunge.elapsed += delta
        if (!lunge.impacted && lunge.elapsed >= LUNGE_ADVANCE) {
            lunge.impacted = true
            onImpact(lunge)
        }
        return if (lunge.elapsed >= LUNGE_TOTAL) null else lunge
    }

    /**
     * Một cú lao đã đi được bao xa, 0..1, qua ba chặng của nó.
     *
     * Đoạn tiến thì nhanh và dứt khoát (ease-out); đoạn về thì ung dung (ease-in-out) -- một cú
     * đánh buộc phải đi ra nhanh hơn lúc nó về, không thì nó đọc ra như đi bộ cả hai lượt.
     */
    private fun lungeReach(elapsed: Float): Float = when {
        elapsed < LUNGE_ADVANCE -> {
            val p = elapsed / LUNGE_ADVANCE
            1f - (1f - p) * (1f - p)
        }
        elapsed < LUNGE_ADVANCE + LUNGE_HOLD -> 1f
        else -> {
            val p = ((elapsed - LUNGE_ADVANCE - LUNGE_HOLD) / LUNGE_RETURN).coerceIn(0f, 1f)
            1f - MathUtils.sin(p * MathUtils.PI / 2f)
        }
    }

    private fun addFloater(text: String, x: Float, y: Float, color: Color, scale: Float) {
        // Dàn cạnh nhau chứ không xếp chồng, để hai con số trong cùng một khoảnh khắc vẫn đọc được
        // thay vì vẽ đè lên nhau.
        val offset = (floaters.size % FLOATER_SPREAD) * FLOATER_SPACING
        floaters.add(Floater(text, x + offset - FLOATER_SPACING, y, color, scale))
    }

    /**
     * Hẩy camera đi một nhịp sau một cú đánh.
     *
     * Áp lên camera chứ không lên từng hình khối, nên không thứ gì có thể trôi lệch khỏi thứ khác,
     * và một dòng là đưa nó về lại.
     */
    private fun applyShake() {
        val worldWidth = camera.viewportWidth
        camera.position.set(worldWidth / 2f, WORLD_HEIGHT / 2f, 0f)
        if (shake > 0f) {
            val strength = shake / SHAKE_SECONDS * SHAKE_PIXELS
            camera.position.add(
                MathUtils.random(-strength, strength),
                MathUtils.random(-strength, strength),
                0f,
            )
        }
        camera.update()
    }

    // --- vẽ -----------------------------------------------------------------

    /**
     * SpriteBatch tắt blending khi nó kết thúc, nên mọi lượt vẽ hình khối đều phải bật lại nó --
     * và cái hàm blend phải được đặt ít nhất một lần, vì mặc định của GL thì nhân alpha đi mất.
     */
    private fun blend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    /** Hình vẽ mà mỗi phía đánh nhau trong đó. Một monster bên phải thì để [rightArt] không được đọc. */
    private fun leftArt(state: ArenaState): HeroArt =
        BattleArt.heroFor(state.leftClassCode, state.leftSkinCode)

    private fun rightArt(state: ArenaState): HeroArt =
        BattleArt.heroFor(state.rightClassCode, state.rightSkinCode)

    /**
     * Một đấu sĩ chiếm bao nhiêu chỗ. Cái khung rộng hơn người họ rất nhiều; [halfWidth] mới là
     * con người.
     *
     * Phóng theo thân người chứ không theo khung, nên ba pack vẽ ở ba độ phân giải sẽ đặt ba đấu
     * sĩ cùng chiều cao lên sân khấu. Phóng theo khung sẽ làm người đến từ cái pack có nhiều
     * khoảng trống quanh mình nhất thành đấu sĩ nhỏ nhất.
     */
    private fun heroSize(art: HeroArt): FighterSize {
        val height = HERO_BODY_WORLD * art.frameHeight / art.bodyHeight
        val width = height * art.frameWidth / art.frameHeight
        return FighterSize(width, height, width * art.bodyHalfWidth)
    }

    private fun rightSize(state: ArenaState): FighterSize =
        if (state.rightIsHero) heroSize(rightArt(state)) else monsterSize(state)

    /** Monster của trận đấu này đứng rộng và cao bao nhiêu, dù là sprite hay cái bóng. */
    private fun monsterSize(state: ArenaState): FighterSize {
        val scale = MONSTER_SCALE * if (state.isBoss) BOSS_SCALE else 1f
        val art = BattleArt.monster(state.artCode)
        val height = (art?.worldHeight ?: FALLBACK_HEIGHT) * scale
        val width = if (art == null) height else height * art.width / art.height
        return FighterSize(width, height, width / 2f)
    }

    /**
     * Sân khấu, phủ kín viewport theo cách một tấm hình nền phủ một bức tường: phóng theo cạnh nào
     * cần hơn rồi canh giữa, nên một máy rộng sẽ cắt bớt mấy quả đồi thay vì kéo giãn chúng.
     */
    private fun drawBackdrop(worldWidth: Float) {
        val backdrop = sprites?.backdrop ?: return
        val scale = max(
            worldWidth / backdrop.regionWidth,
            WORLD_HEIGHT / backdrop.regionHeight,
        )
        val width = backdrop.regionWidth * scale
        val height = backdrop.regionHeight * scale
        batch.begin()
        batch.setColor(Color.WHITE)
        batch.draw(backdrop, (worldWidth - width) / 2f, (WORLD_HEIGHT - height) / 2f, width, height)
        batch.end()
    }

    private fun drawGround(worldWidth: Float, ground: Float) {
        // Chỉ làm thứ mà phông nền không làm được: một vùng tối mềm dưới chân các đấu sĩ, buộc họ
        // vào cái sàn mà bức tranh vốn đã vẽ ra.
        shapes.rect(
            0f,
            0f,
            worldWidth,
            ground,
            COLOR_GROUND_LOW,
            COLOR_GROUND_LOW,
            COLOR_GROUND_HIGH,
            COLOR_GROUND_HIGH,
        )
    }

    private fun drawShadow(x: Float, ground: Float, halfWidth: Float) {
        shapes.color = COLOR_SHADOW
        shapes.ellipse(
            x - halfWidth,
            ground - halfWidth * SHADOW_FLATNESS / 2f,
            halfWidth * 2f,
            halfWidth * SHADOW_FLATNESS,
        )
    }

    private fun drawMonster(state: ArenaState, size: FighterSize, x: Float, y: Float) {
        val hurt = rightFlinch / FLINCH_SECONDS
        // Bẹp theo chiều ngang và giãn theo chiều dọc cùng một lượng, để một cú trúng đọc ra là
        // lực đập chứ không phải monster đang đổi kích cỡ.
        val squash = 1f + hurt * SQUASH
        val width = size.width * squash
        val height = size.height / squash

        val region = sprites?.monster(state.artCode)
        if (region == null) {
            batch.end()
            blend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            drawSilhouette(state.artCode, x, y, width, height, hurt)
            shapes.end()
            batch.begin()
            return
        }

        // Một cú trúng làm trắng sprite ra chứ không tô lại màu nó: cái ô hình vốn đã mang màu của
        // con vật, và nhuộm nó về phía vàng sẽ biến một con sói thành một con sói khác.
        tint.set(Color.WHITE).lerp(COLOR_HIT, hurt * HIT_TINT)
        batch.color = tint
        batch.draw(region, x - width / 2f, y, width, height)
        batch.setColor(Color.WHITE)
    }

    /** Một monster trông thế nào khi `art_code` của nó tới sau lúc trang sprite đã được đóng gói. */
    private fun drawSilhouette(
        artCode: String,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        hurt: Float,
    ) {
        val body = fallbackPalette(artCode)
        shapes.color = if (hurt > 0f) body.cpy().lerp(COLOR_HIT, hurt) else body
        shapes.ellipse(x - width / 2f, y, width, height)
        shapes.color = COLOR_EYE
        val eyeOffset = width * EYE_OFFSET
        val eyeHeight = y + height * EYE_HEIGHT
        shapes.circle(x - eyeOffset, eyeHeight, width * EYE_RADIUS)
        shapes.circle(x + eyeOffset, eyeHeight, width * EYE_RADIUS)
    }

    /**
     * Một phát bắn đang bay, hoặc null khi kẻ tấn công đánh cận chiến, đang đứng im, hoặc phát bắn
     * đã giáng xuống rồi.
     *
     * Bay qua trong [LUNGE_ADVANCE] -- đúng cái khoảng mà một cú lao cần để tới vạch chạm -- và
     * biến mất ngay khi nó tới, mà đó chính là khoảnh khắc `stepLunge` bắn ra cú đập. Nên mũi tên
     * trúng đích ngay trước mắt ở đúng cái frame con số sát thương hiện ra, mà chẳng bên nào biết
     * gì về bên kia.
     */
    private fun shotFor(
        lunge: Lunge?,
        art: HeroArt,
        fromX: Float,
        toX: Float,
        y: Float,
        toRight: Boolean,
    ): Shot? {
        if (!art.isRanged) return null
        val flying = lunge ?: return null
        if (flying.elapsed >= LUNGE_ADVANCE) return null
        val progress = (flying.elapsed / LUNGE_ADVANCE).coerceIn(0f, 1f)
        return Shot(
            x = MathUtils.lerp(fromX, toX, progress),
            y = y,
            toRight = toRight,
            style = art.attack,
            progress = progress,
        )
    }

    /** Mũi tên của cung thủ. Lùi về một cái lao bằng màu khi thiếu sprite. */
    private fun drawArrow(shot: Shot?) {
        if (shot == null || shot.style != AttackStyle.ARROW) return
        // Lật chứ không quay: sprite được vẽ nằm ngang và hai đấu sĩ thì chỉ bao giờ bắn vào nhau
        // dọc theo vạch mặt đất.
        val sprite = sprites?.arrow(mirrored = !shot.toRight) ?: return
        val width = ARROW_WIDTH
        val height = width * sprite.regionHeight / sprite.regionWidth
        val left = if (shot.toRight) shot.x else shot.x - width
        batch.draw(sprite, left, shot.y - height / 2f, width, height)
    }

    /**
     * Quả cầu phép của pháp sư, vẽ ra chứ không cắt từ một trang hình.
     *
     * Pack wizard dựng hoạt ảnh phép thuật ngay trong các frame tấn công và không ra kèm đòn phóng
     * nào của riêng nó, mà một vòng tròn ánh sáng thì là thứ bộ render này vốn đã vẽ ra được một
     * cách trung thực. Nó lớn lên trong lúc bay, nên một quả cầu đọc ra là đang hội tụ chứ không
     * phải đang trượt đi.
     */
    private fun drawSpell(shot: Shot?) {
        if (shot == null || shot.style != AttackStyle.SPELL) return
        val radius = SPELL_RADIUS * (0.6f + 0.4f * shot.progress)
        shapes.color = COLOR_SPELL_HALO
        shapes.circle(shot.x, shot.y, radius * 1.7f)
        shapes.color = COLOR_SPELL
        shapes.circle(shot.x, shot.y, radius)
    }

    /**
     * Một hiệp sĩ, mặt hướng về bên nào cũng được.
     *
     * Người được lật thì nhuộm sắc chứ không tô lại màu: cùng bộ giáp dưới một thứ ánh sáng khác
     * thì vẫn đọc ra là một người thứ hai, còn hai hiệp sĩ y như nhau thì đọc ra là một lỗi vẽ.
     */
    private fun drawKnight(
        x: Float,
        y: Float,
        mirrored: Boolean,
        clip: HeroClip,
        elapsed: Float,
        art: HeroArt,
    ) {
        val size = heroSize(art)
        // Chính đôi chân của cái frame, phòng khi một lần đóng gói lại có bao giờ chừa khoảng trống
        // bên dưới chúng.
        val sink = size.height * (1f - art.feet.toFloat() / art.frameHeight)
        val centre = if (mirrored) art.bodyCentreMirrored else art.bodyCentre
        val left = x - size.width * centre

        val frame = sprites?.hero(art, clip, elapsed, mirrored)
        if (frame == null) {
            batch.end()
            blend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            shapes.color = if (mirrored) COLOR_RIVAL else COLOR_PLAYER
            shapes.rect(
                x - FALLBACK_PLAYER_WIDTH / 2f,
                y,
                FALLBACK_PLAYER_WIDTH,
                size.height * 0.7f,
            )
            shapes.end()
            batch.begin()
            return
        }

        // Hiệp sĩ có các frame chịu đòn riêng của mình, nên phần nhuộm màu chỉ còn phải cõng câu
        // trả lời sai -- một nhịp xám, thứ mà clip chẳng có gì để nói -- và, với người đối thủ, cái
        // lớp màu phân biệt hai người với nhau.
        val miss = (if (mirrored) rightStagger else leftStagger) / STAGGER_SECONDS
        tint.set(if (mirrored) COLOR_RIVAL_WASH else Color.WHITE).lerp(COLOR_STAGGER, miss * STAGGER_TINT)
        batch.color = tint
        batch.draw(frame, left, y - sink, size.width, size.height)
        batch.setColor(Color.WHITE)
    }

    /**
     * Lần lấy đà, dưới dạng một thanh vòng cung phía trên monster.
     *
     * Đây là thứ duy nhất trên màn hình buộc phải mượt, và là lý do đấu trường mới là GL: nó được
     * nội suy từ một hạn chót ở mỗi frame, nên nó leo lên liên tục dù server chỉ nói mười lần mỗi
     * giây. Một match duo thì không có lần lấy đà nào -- không đấu sĩ nào tấn công theo đồng hồ --
     * và để `castIntervalMs` ở không, thứ vẽ ra chẳng gì cả.
     */
    private fun drawCastBar(
        state: ArenaState,
        nowMs: Long,
        x: Float,
        y: Float,
        size: FighterSize,
    ) {
        if (state.finished || state.castIntervalMs <= 0) return
        val fraction = state.castFraction(nowMs)
        val width = size.width * CAST_BAR_WIDTH
        val height = CAST_BAR_HEIGHT
        val top = y + size.height + CAST_BAR_LIFT

        shapes.color = COLOR_CAST_FRAME
        shapes.rect(
            x - width / 2f - CAST_BAR_EDGE,
            top - CAST_BAR_EDGE,
            width + CAST_BAR_EDGE * 2f,
            height + CAST_BAR_EDGE * 2f,
        )
        shapes.color = COLOR_CAST_TRACK
        shapes.rect(x - width / 2f, top, width, height)
        shapes.color = if (state.enragedNext) COLOR_CAST_ENRAGED else COLOR_CAST
        shapes.rect(x - width / 2f, top, width * fraction, height)
    }

    /** Một combo đáng được thấy ngay trên người đấu sĩ đã kiếm ra nó. */
    private fun drawComboGlow(combo: Int, x: Float, ground: Float) {
        if (combo < COMBO_GLOW_FROM) return
        val pulse = 1f + MathUtils.sin(clock * COMBO_PULSE_SPEED) * COMBO_PULSE
        shapes.color = COLOR_COMBO
        shapes.ellipse(
            x - COMBO_GLOW * pulse,
            ground - COMBO_GLOW * SHADOW_FLATNESS / 2f,
            COMBO_GLOW * 2f * pulse,
            COMBO_GLOW * SHADOW_FLATNESS,
        )
    }

    private fun drawFloaters() {
        for (floater in floaters) {
            val progress = floater.age / FLOATER_LIFE
            font.data.setScale(font.data.scaleX * floater.scale)
            font.color = floater.color.cpy().also { it.a = 1f - progress }
            font.draw(batch, floater.text, floater.x, floater.y + progress * FLOATER_RISE)
            font.data.setScale(font.data.scaleX / floater.scale)
        }
        font.color = Color.WHITE
    }

    override fun dispose() {
        if (this::shapes.isInitialized) shapes.dispose()
        if (this::batch.isInitialized) batch.dispose()
        if (this::font.isInitialized) font.dispose()
        sprites?.dispose()
        sprites = null
    }

    private class Floater(
        val text: String,
        val x: Float,
        val y: Float,
        val color: Color,
        val scale: Float,
        var age: Float = 0f,
    )

    /** Một đấu sĩ chiếm bao nhiêu chỗ, theo đơn vị thế giới. [halfWidth] là mốc mà một cú đánh dừng
     * lại trước đó. */
    private class FighterSize(val width: Float, val height: Float, val halfWidth: Float)

    /**
     * Một cú đánh đang bay: lao vào, chạm, lao về.
     *
     * Sát thương thì đã được phân định xong phía server; chỗ này chỉ giữ đủ để biết vẽ con số nào
     * và rung mạnh bao nhiêu lúc chạm. [impacted] là một cái chốt một chiều, nên một frame bị kéo
     * dài không bao giờ có thể bắn ra cú chạm hai lần.
     */
    /** Một đòn phóng đang giữa đường bay: nó ở đâu, chỉ về hướng nào và đã đi được bao xa. */
    private class Shot(
        val x: Float,
        val y: Float,
        val toRight: Boolean,
        val style: AttackStyle,
        val progress: Float,
    )

    private class Lunge(
        val damage: Int,
        val critical: Boolean = false,
        val heavy: Boolean = false,
        var elapsed: Float = 0f,
        var impacted: Boolean = false,
    )

    private companion object {
        /** Đơn vị thế giới. Mọi thứ khác đều được diễn tả dựa theo cái này, nên đấu trường phóng to
         * thu nhỏ như một khối. */
        const val WORLD_HEIGHT = 270f
        const val MAX_DELTA = 0.05f

        /** Vạch mà cả hai đấu sĩ đứng trên, tính theo tỷ lệ chiều cao thế giới. */
        const val GROUND_Y = 0.13f
        const val LEFT_X = 0.26f
        const val RIGHT_X = 0.72f

        /**
         * Một đấu sĩ đứng cao bao nhiêu, theo đơn vị thế giới -- con người, không phải cái khung
         * quanh họ.
         *
         * Vốn là một chiều cao khung (165) từ thời một pack phục vụ tất cả; giờ một cái khung có
         * hình dáng khác nhau theo từng môn phái, nên hằng số buộc phải giữ cố định là thân người.
         * 132 là con số mà hiệp sĩ đo được ở mức cũ, nên sân khấu không đổi kích cỡ khi con số này đổi.
         */
        const val HERO_BODY_WORLD = 132f
        /**
         * Mọi con vật, phóng cùng một mức.
         *
         * Các chiều cao theo từng monster trong [BattleArt] đặt chúng cạnh nhau mà so -- một con
         * rồng cạnh một con slime -- còn cái này đặt tất cả chúng so với cái dải mà chúng đứng
         * trong đó. Tinh chỉnh sao cho con boss cao nhất cộng thanh lấy đà của nó vẫn chưa chạm
         * nóc sân khấu.
         */
        const val MONSTER_SCALE = 1.25f
        const val FALLBACK_HEIGHT = 92f
        const val FALLBACK_PLAYER_WIDTH = 36f
        const val BOSS_SCALE = 1.28f
        const val SQUASH = 0.18f
        const val HIT_TINT = 0.75f
        const val STAGGER_TINT = 0.6f
        const val EYE_OFFSET = 0.17f
        const val EYE_HEIGHT = 0.62f
        const val EYE_RADIUS = 0.055f

        const val SHADOW_FLATNESS = 0.34f
        const val COMBO_GLOW_FROM = 3
        const val COMBO_GLOW = 26f
        const val COMBO_PULSE = 0.12f
        const val COMBO_PULSE_SPEED = 5f

        const val CAST_BAR_WIDTH = 1.15f
        const val CAST_BAR_HEIGHT = 7f
        const val CAST_BAR_LIFT = 10f
        const val CAST_BAR_EDGE = 1.6f

        const val FLINCH_SECONDS = 0.28f
        const val SHAKE_SECONDS = 0.18f
        const val SHAKE_PIXELS = 6f
        const val IDLE_SPEED = 1.8f
        const val IDLE_BOB = 3f
        const val MONSTER_LABEL_LIFT = 120f

        /**
         * Một cú đánh bay tới: tiến vào, giữ ở lúc chạm, lao về. Thoải mái nằm dưới mốc khoá 600ms
         * sau câu trả lời của server, nên hai cú lao không bao giờ gối lên nhau.
         */
        const val LUNGE_ADVANCE = 0.18f
        const val LUNGE_HOLD = 0.10f
        const val LUNGE_RETURN = 0.24f
        const val LUNGE_TOTAL = LUNGE_ADVANCE + LUNGE_HOLD + LUNGE_RETURN
        /**
         * Một phát bắn rời đi và tới đích ở đâu, tính theo tỷ lệ thân người đấu sĩ -- ngang ngực.
         *
         * Đo theo [HERO_BODY_WORLD] chứ không theo cái khung, vì một cái khung có hình dáng khác
         * nhau theo từng môn phái: hộp của pháp sư cao hơn hộp của cung thủ một phần ba với cùng
         * cỡ đấu sĩ, và lấy tỷ lệ của *cái đó* sẽ phóng quả cầu của anh ta qua khỏi đầu mình.
         */
        const val SHOT_HEIGHT = 0.55f
        const val ARROW_WIDTH = 34f
        const val SPELL_RADIUS = 10f

        const val LUNGE_ARC = 14f
        const val LUNGE_GAP = 6f
        const val MAX_PENDING_LUNGES = 3
        const val STAGGER_SECONDS = 0.2f
        const val STAGGER_SHIFT = 5f

        const val FLOATER_LIFE = 1.1f
        const val FLOATER_RISE = 42f
        const val FLOATER_SPREAD = 3
        const val FLOATER_SPACING = 22f
        const val FONT_SCALE = 2.6f
        const val CRIT_TEXT_SCALE = 1.5f
        const val SKILL_TEXT_SCALE = 0.75f

        val COLOR_GROUND_LOW: Color = Color(0.04f, 0.03f, 0.06f, 0.55f)
        val COLOR_GROUND_HIGH: Color = Color(0.04f, 0.03f, 0.06f, 0f)
        val COLOR_SHADOW: Color = Color(0f, 0f, 0f, 0.34f)
        val COLOR_EYE: Color = Color(0.97f, 0.97f, 0.94f, 1f)
        val COLOR_PLAYER: Color = Color(0.35f, 0.62f, 0.9f, 1f)
        /** Đối thủ duo, khi không có trang sprite nào để vẽ anh ta ra. */
        val COLOR_RIVAL: Color = Color(0.86f, 0.42f, 0.38f, 1f)
        /** Và khi có: vẫn hiệp sĩ đó dưới một thứ ánh sáng ấm hơn, không bao giờ là một hiệp sĩ khác. */
        val COLOR_RIVAL_WASH: Color = Color(1f, 0.72f, 0.66f, 1f)
        val COLOR_COMBO: Color = Color(1f, 0.78f, 0.28f, 0.3f)
        val COLOR_HIT: Color = Color(1f, 0.95f, 0.75f, 1f)
        val COLOR_CRIT: Color = Color(1f, 0.5f, 0.2f, 1f)
        val COLOR_TAKEN: Color = Color(0.93f, 0.32f, 0.29f, 1f)
        val COLOR_SKILL: Color = Color(0.55f, 0.85f, 0.98f, 1f)

        /** Quả cầu của pháp sư: một lõi sáng nằm trong một vầng mềm hơn, vẽ ra chứ không cắt. */
        val COLOR_SPELL: Color = Color(0.85f, 0.80f, 1f, 1f)
        val COLOR_SPELL_HALO: Color = Color(0.55f, 0.35f, 0.95f, 0.45f)
        val COLOR_CAST_FRAME: Color = Color(0.05f, 0.04f, 0.07f, 0.85f)
        val COLOR_CAST_TRACK: Color = Color(1f, 1f, 1f, 0.18f)
        val COLOR_CAST: Color = Color(0.95f, 0.62f, 0.25f, 0.95f)
        val COLOR_CAST_ENRAGED: Color = Color(0.95f, 0.25f, 0.25f, 0.95f)
        val COLOR_STAGGER: Color = Color(0.55f, 0.55f, 0.58f, 1f)

        /** Một code mà trang sprite chưa từng nghe tới thì vẫn vẽ ra một thứ gì đó, chứ không vẽ gì cả. */
        fun fallbackPalette(artCode: String): Color = when {
            artCode.contains("SLIME") -> Color(0.42f, 0.82f, 0.45f, 1f)
            artCode.contains("GOBLIN") -> Color(0.55f, 0.7f, 0.3f, 1f)
            artCode.contains("WOLF") -> Color(0.55f, 0.57f, 0.62f, 1f)
            artCode.contains("GOLEM") || artCode.contains("STONE") -> Color(0.55f, 0.48f, 0.4f, 1f)
            artCode.contains("WRAITH") || artCode.contains("LICH") -> Color(0.6f, 0.55f, 0.85f, 1f)
            artCode.contains("DRAKE") || artCode.contains("DRAGON") -> Color(0.85f, 0.45f, 0.3f, 1f)
            else -> Color(0.6f, 0.6f, 0.65f, 1f)
        }
    }
}

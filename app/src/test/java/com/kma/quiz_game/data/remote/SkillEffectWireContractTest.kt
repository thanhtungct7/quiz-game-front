package com.kma.quiz_game.data.remote

import com.kma.quiz_game.data.remote.dto.PVP_LIFELINE_EFFECTS
import com.kma.quiz_game.data.remote.dto.SkillEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ghim các code hiệu ứng vào đúng những chuỗi mà server thực sự gửi.
 *
 * Đây là các giá trị trên đường truyền, không phải một bộ từ vựng riêng của app: một ô loadout tới
 * mang theo `effect` dưới dạng chuỗi và thanh skill quyết định cho phép gì bằng cách đem so nó.
 * Chẳng có gì throw khi app viết một cái khác đi -- phép so chỉ là không bao giờ khớp, và một trợ
 * lực thật thì hiện ra trong thanh skill PvP ở trạng thái khoá là "chỉ PvE" mà chẳng có gì trong
 * bất cứ log nào nói vì sao. Đó đúng là điều đã xảy ra khi tập này gọi cái trợ lực cộng thời gian
 * là `ADD_TIME` trong khi backend gọi nó là `TIME_BONUS`.
 *
 * Các hằng chuỗi bên dưới được sao từ `duo-game-back/app/models/game/skill.py`. Đổi tên một cái ở
 * đó thì buộc phải làm test này fail.
 */
class SkillEffectWireContractTest {

    @Test
    fun `the three knowledge lifelines carry the server's own codes`() {
        assertEquals(
            setOf("REMOVE_OPTIONS", "COMBO_KEEP", "TIME_BONUS"),
            PVP_LIFELINE_EFFECTS,
        )
    }

    @Test
    fun `combat effects stay out of the duel`() {
        val combatOnly = listOf(
            SkillEffect.DOUBLE_DAMAGE,
            SkillEffect.DAMAGE_REDUCTION,
            SkillEffect.HEAL,
            SkillEffect.MANA_BURN,
            SkillEffect.EXECUTE,
            SkillEffect.TIME_PENALTY,
        )

        combatOnly.forEach { effect ->
            assertTrue("$effect must not be castable in PvP", effect !in PVP_LIFELINE_EFFECTS)
        }
    }
}

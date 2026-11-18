package com.kma.quiz_game.ui.components.game

import com.kma.quiz_game.data.remote.dto.SkillEffect

// Cách mà hai màn hình có gọi tên một skill gọi hiệu ứng của nó: thanh loadout trong một trận đấu
// và cây skill. Cái thanh skill mà chúng từng nằm cạnh đã bị bỏ khi cả hai chế độ chơi chuyển
// sang HUD riêng của mình.

/** Mỗi hiệu ứng một ký tự hình, nên một thanh ba cái thì đọc được mà không cần đọc chữ. */
fun effectSymbol(effect: String): String = when (effect) {
    SkillEffect.DOUBLE_DAMAGE -> "⚡"
    SkillEffect.DAMAGE_REDUCTION -> "🛡"
    SkillEffect.HEAL -> "💧"
    SkillEffect.TIME_PENALTY -> "⏳"
    SkillEffect.REMOVE_OPTIONS -> "👁"
    SkillEffect.MANA_BURN -> "🔥"
    SkillEffect.COMBO_KEEP -> "🔗"
    SkillEffect.EXECUTE -> "🗡"
    else -> "✨"
}

/**
 * Một hiệu ứng làm gì, trong một mệnh đề.
 *
 * Độ lớn thì cố ý vắng mặt: nó được đọc tuỳ theo hiệu ứng (phần trăm, phần nghìn, máu, giây) mà
 * payload loadout lại không mang nó theo, nên một con số ở đây sẽ là phỏng đoán. Màn hình cây
 * skill, nơi thực sự có nó, mới là chỗ của những con số chính xác.
 */
fun effectDescription(effect: String): String = when (effect) {
    SkillEffect.DOUBLE_DAMAGE -> "tăng mạnh sát thương đòn tới"
    SkillEffect.DAMAGE_REDUCTION -> "giảm sát thương phải chịu"
    SkillEffect.HEAL -> "hồi máu cho bạn"
    SkillEffect.TIME_PENALTY -> "rút ngắn thời gian của đối thủ"
    SkillEffect.REMOVE_OPTIONS -> "loại bớt đáp án sai (chỉ bạn thấy)"
    SkillEffect.MANA_BURN -> "đốt mana của đối thủ"
    SkillEffect.COMBO_KEEP -> "giữ chuỗi combo khi trả lời sai"
    SkillEffect.EXECUTE -> "kết liễu đối thủ đang kiệt máu"
    else -> "hiệu ứng đặc biệt"
}

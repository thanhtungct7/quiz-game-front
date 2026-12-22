package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Người học đang nắm một điểm ngữ pháp đã học tới đâu. [recentCorrect]/[recentTotal] chỉ tính
 * những câu trả lời gần nhất, và [weak] là kết luận của server từ hai số đó.
 */
@Serializable
data class GrammarPointDto(
    val reviewKey: String,
    val title: String,
    val cefrLevel: String,
    val recentCorrect: Int,
    val recentTotal: Int,
    val weak: Boolean,
    val box: Int,
    val mastered: Boolean,
    val tip: GrammarTipDto? = null,
)

@Serializable
data class GrammarOverviewDto(val points: List<GrammarPointDto> = emptyList())

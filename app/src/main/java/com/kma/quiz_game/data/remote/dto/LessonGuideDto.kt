package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/** Phần học trước trận của một lesson. Hai danh sách cùng rỗng nghĩa là không có gì để dạy. */
@Serializable
data class LessonGuideDto(
    val lessonId: String,
    val tips: List<GrammarTipDto> = emptyList(),
    val words: List<WordCardDto> = emptyList(),
)

@Serializable
data class GrammarTipDto(
    val title: String,
    val rule: String,
    val signal: String = "",
    val examples: List<GuideExampleDto> = emptyList(),
    val mistakes: List<GuideMistakeDto> = emptyList(),
)

@Serializable
data class GuideExampleDto(val en: String, val vi: String)

@Serializable
data class GuideMistakeDto(val wrong: String, val right: String, val why: String)

/** Một từ, hoặc một cụm cố định (chỉ có chữ và nghĩa), mà trận đánh sẽ hỏi tới. */
@Serializable
data class WordCardDto(
    val text: String,
    val meaningVi: String,
    val ipa: String? = null,
    val meaningEn: String? = null,
    val example: String? = null,
    val exampleVi: String? = null,
    val imageSrc: String? = null,
    val audioSrc: String? = null,
)

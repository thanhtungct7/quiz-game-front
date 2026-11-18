package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class CourseDto(
    val id: String,
    val title: String,
    val imageSrc: String,
)

@Serializable
data class UnitDto(
    val id: String,
    val courseId: String,
    val title: String,
    val description: String,
    val orderIndex: Int,
)

@Serializable
data class LessonDto(
    val id: String,
    val unitId: String,
    val title: String,
    val orderIndex: Int,
)

/**
 * Toàn bộ lộ trình học trong một payload, do `GET courses/{id}/tree` phục vụ kèm một ETag.
 *
 * Thay cho việc đi lần lượt `/courses` -> `/courses/{id}/units` -> `/units/{id}/lessons`, cách
 * vốn tốn một request cho mỗi unit ở mỗi lần mở app. Các lesson dạng bank (phần câu hỏi nhập vào
 * bị tràn ra) không thuộc về nó.
 */
@Serializable
data class CourseTreeDto(
    val id: String,
    val title: String,
    val imageSrc: String,
    val units: List<UnitTreeDto>,
)

@Serializable
data class UnitTreeDto(
    val id: String,
    val title: String,
    val description: String,
    val orderIndex: Int,
    val lessons: List<LessonTreeDto>,
)

@Serializable
data class LessonTreeDto(
    val id: String,
    val title: String,
    val orderIndex: Int,
    val challengeCount: Int,
)

@Serializable
data class PassageDto(
    val id: String,
    val content: String,
    val levelGrade: String? = null,
)

/** Option ở dạng người học thấy -- backend không bao giờ gửi kèm option nào là đúng. */
@Serializable
data class ChallengeOptionDto(
    val id: String,
    val text: String,
    val orderIndex: Int,
    val imageSrc: String? = null,
    val audioSrc: String? = null,
)

/**
 * Câu trả lời được đưa ra bằng cách nào, mà đó cũng là cách nó được chấm.
 *
 * SELECT và ASSIST là chọn một. ORDER ("ghép câu") thì không: mỗi option là một ô từ của cùng một
 * câu, tất cả đều thuộc về đáp án, và thứ được chấm là *trình tự* chúng được xếp xuống. Backend
 * phục vụ các ô của một challenge ORDER ở dạng đã xáo trước --
 * [ChallengeOptionDto.orderIndex] của chúng là vị trí hiển thị, không phải đáp án.
 */
enum class ChallengeTypeDto { SELECT, ASSIST, ORDER }

/** Challenge ở dạng người học thấy -- tính đúng sai chỉ được tiết lộ qua ProgressApi.checkAnswer. */
@Serializable
data class ChallengeDto(
    val id: String,
    val lessonId: String,
    val type: ChallengeTypeDto,
    val question: String,
    val difficulty: String,
    val topicId: String? = null,
    val orderIndex: Int,
    val passage: PassageDto? = null,
    val options: List<ChallengeOptionDto>,
)

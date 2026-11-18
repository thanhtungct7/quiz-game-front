package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Một câu trả lời đã nộp, ở dạng nào trong hai dạng mà challenge nhận.
 *
 * Challenge SELECT/ASSIST thì gửi [selectedOptionId]. Challenge ORDER ("ghép câu") thì gửi
 * [selectedOptionIds] -- mọi ô từ, theo thứ tự người học đã xếp xuống. Luôn chỉ đúng một trong hai
 * được đặt; cái còn lại bị `explicitNulls = false` bỏ khỏi payload.
 */
@Serializable
data class AnswerCheckRequest(
    val selectedOptionId: String? = null,
    val selectedOptionIds: List<String>? = null,
)

/**
 * Câu trả lời đã được chấm.
 *
 * [correctOptionIds] là một tập hợp với challenge chọn một, nhưng là một *trình tự* với challenge
 * ORDER -- các ô theo thứ tự viết nên câu đúng, để một câu trả lời sai có thể được chỉ cho thấy
 * đáp án của nó.
 */
@Serializable
data class AnswerCheckResult(
    val challengeId: String,
    val selectedOptionId: String? = null,
    val selectedOptionIds: List<String> = emptyList(),
    val correct: Boolean,
    val correctOptionIds: List<String>,
    val explanation: String? = null,
)

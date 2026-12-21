package com.kma.quiz_game.ui.screens.learn

import com.kma.quiz_game.data.remote.dto.LessonProgressDto
import com.kma.quiz_game.data.remote.dto.LessonProgressStatusDto
import com.kma.quiz_game.data.repository.CourseTree
import com.kma.quiz_game.data.repository.LessonNode
import com.kma.quiz_game.data.repository.UnitNode
import com.kma.quiz_game.ui.components.LessonNodeStatus
import com.kma.quiz_game.ui.components.LessonNodeStatus.ACTIVE
import com.kma.quiz_game.ui.components.LessonNodeStatus.COMPLETE
import com.kma.quiz_game.ui.components.LessonNodeStatus.LOCKED
import com.kma.quiz_game.ui.components.LessonNodeStatus.NEEDS_REVIEW
import org.junit.Assert.assertEquals
import org.junit.Test

class LessonUnlockTest {
    /** Hai unit mỗi unit ba lesson: a1 a2 a3 | b1 b2 b3. */
    private val tree = CourseTree(
        courseId = "course",
        courseTitle = "Course",
        units = listOf("a", "b").map { unit ->
            UnitNode(
                id = unit,
                title = unit,
                description = "",
                lessons = (1..3).map { LessonNode(id = "$unit$it", title = "$unit$it", challengeCount = 10) },
            )
        },
    )

    private fun statuses(
        vararg completed: String,
        remediations: Set<String> = emptySet(),
    ): List<LessonNodeStatus> {
        val progress = completed.associateWith {
            LessonProgressDto(it, LessonProgressStatusDto.COMPLETED, 10, 10)
        }
        return toUnitUi(tree, progress, emptyMap(), remediations)
            .flatMap { unit -> unit.lessons.map { it.status } }
    }

    @Test
    fun `a new learner can only open the first lesson`() {
        assertEquals(listOf(ACTIVE, LOCKED, LOCKED, LOCKED, LOCKED, LOCKED), statuses())
    }

    @Test
    fun `unbroken progress opens exactly the next lesson, across a unit boundary too`() {
        assertEquals(
            listOf(COMPLETE, COMPLETE, COMPLETE, ACTIVE, LOCKED, LOCKED),
            statuses("a1", "a2", "a3"),
        )
    }

    @Test
    fun `lessons woven in behind the learner open without locking what they already finished`() {
        // a2 và a3 tới sau khi người học đã vượt qua a1 và cả unit b.
        assertEquals(
            listOf(COMPLETE, ACTIVE, LOCKED, COMPLETE, COMPLETE, COMPLETE),
            statuses("a1", "b1", "b2", "b3"),
        )
    }

    @Test
    fun `a finished course is complete throughout`() {
        assertEquals(List(6) { COMPLETE }, statuses("a1", "a2", "a3", "b1", "b2", "b3"))
    }

    @Test
    fun `a won lesson with mistakes left to fix keeps the next one locked`() {
        assertEquals(
            listOf(COMPLETE, NEEDS_REVIEW, LOCKED, LOCKED, LOCKED, LOCKED),
            statuses("a1", remediations = setOf("a2")),
        )
    }

    @Test
    fun `fixing the mistakes completes the lesson and opens the next`() {
        assertEquals(
            listOf(COMPLETE, COMPLETE, ACTIVE, LOCKED, LOCKED, LOCKED),
            statuses("a1", "a2"),
        )
    }

    @Test
    fun `a completed lesson is never shown as needing review`() {
        assertEquals(
            listOf(COMPLETE, ACTIVE, LOCKED, LOCKED, LOCKED, LOCKED),
            statuses("a1", remediations = setOf("a1")),
        )
    }
}

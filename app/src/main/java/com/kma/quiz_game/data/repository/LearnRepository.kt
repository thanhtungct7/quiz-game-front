package com.kma.quiz_game.data.repository

import com.kma.quiz_game.data.local.dao.CourseContentDao
import com.kma.quiz_game.data.local.entities.CachedCourseEntity
import com.kma.quiz_game.data.local.entities.CachedLessonEntity
import com.kma.quiz_game.data.local.entities.CachedUnitEntity
import com.kma.quiz_game.data.remote.api.ContentApi
import com.kma.quiz_game.data.remote.api.ProgressApi
import com.kma.quiz_game.data.remote.dto.CourseTreeDto
import com.kma.quiz_game.data.remote.dto.LessonGuideDto
import com.kma.quiz_game.data.remote.dto.LessonProgressDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class LessonNode(val id: String, val title: String, val challengeCount: Int)

data class UnitNode(
    val id: String,
    val title: String,
    val description: String,
    val lessons: List<LessonNode>,
)

data class CourseTree(val courseId: String, val courseTitle: String, val units: List<UnitNode>)

private const val HTTP_NOT_MODIFIED = 304
private const val HTTP_NOT_FOUND = 404

/**
 * Lộ trình học, cache trên đĩa và kiểm tra lại ở nền.
 *
 * Lộ trình giống hệt nhau với mọi người dùng và chỉ đổi khi nội dung được sửa, nên nó được đọc từ
 * Room -- màn hình vẽ ra ngay lúc mở app, kể cả khi offline -- trong lúc [refreshTree] đi hỏi
 * server kèm ETag đã lưu. Một khoá học không đổi thì trả 304 và không có gì bị viết lại. Tiến độ
 * là của riêng từng người và cố ý không cache: [loadProgress] luôn đi hỏi server, trong một
 * request phủ cả khoá học.
 */
class LearnRepository(
    private val contentApi: ContentApi,
    private val progressApi: ProgressApi,
    private val dao: CourseContentDao,
) {
    /** Lộ trình đang cache, hoặc null cho tới lần [refreshTree] thành công đầu tiên. */
    fun observeTree(): Flow<CourseTree?> =
        combine(
            dao.observeCourse(),
            dao.observeUnits(),
            dao.observeLessons(),
        ) { course, units, lessons ->
            if (course == null) return@combine null
            val lessonsByUnit = lessons.groupBy { it.unitId }
            CourseTree(
                courseId = course.id,
                courseTitle = course.title,
                units = units.map { unit ->
                    UnitNode(
                        id = unit.id,
                        title = unit.title,
                        description = unit.description,
                        lessons = lessonsByUnit[unit.id].orEmpty().map {
                            LessonNode(it.id, it.title, it.challengeCount)
                        },
                    )
                },
            )
        }

    /**
     * Kiểm tra lại lộ trình đang cache với server, thay nó nếu có đổi. Trả về id của khoá học
     * (null chỉ khi server chẳng có khoá học nào).
     *
     * Thất bại thì trả về chứ không throw: mạng không tới được không phải một lỗi khi đã có một lộ
     * trình cache dùng được nằm trên màn hình.
     */
    suspend fun refreshTree(): Result<String?> = runCatching {
        val cached = dao.getCourse()
        var response = cached?.let { contentApi.getCourseTree(it.id, it.etag) }
        if (response?.code() == HTTP_NOT_MODIFIED) return@runCatching cached!!.id

        // Chưa có cache, hoặc khoá học trong cache đã mất (một lần nhập lại sẽ cho khoá học một id
        // mới, và không có đoạn này thì app sẽ cứ đòi cái id cũ mãi mãi). Hãy dò lại nó: phía
        // server chỉ bao giờ gieo đúng một khoá học, nên cái đầu tiên chính là khoá học đó.
        if (response == null || response.code() == HTTP_NOT_FOUND) {
            val courseId = contentApi.getCourses().firstOrNull()?.id ?: return@runCatching null
            response = contentApi.getCourseTree(courseId, null)
        }

        val tree = response.body() ?: error("Empty course tree response (${response.code()})")
        dao.replaceTree(
            course = CachedCourseEntity(
                id = tree.id,
                title = tree.title,
                imageSrc = tree.imageSrc,
                etag = response.headers()["ETag"],
                fetchedAtMillis = System.currentTimeMillis(),
            ),
            units = tree.toUnitEntities(),
            lessons = tree.toLessonEntities(),
        )
        tree.id
    }

    /** Phần học trước trận của một lesson: mẹo và thẻ từ cho đúng các câu nó sẽ hỏi. */
    suspend fun loadGuide(lessonId: String): Result<LessonGuideDto> =
        runCatching { contentApi.getLessonGuide(lessonId) }

    /** Tiến độ lesson của cả khoá học, khoá theo id lesson. Rỗng nếu lời gọi thất bại. */
    suspend fun loadProgress(courseId: String): Map<String, LessonProgressDto> =
        runCatching { progressApi.getCourseProgress(courseId) }
            .getOrNull()
            ?.lessons
            ?.associateBy { it.lessonId }
            .orEmpty()
}

private fun CourseTreeDto.toUnitEntities(): List<CachedUnitEntity> = units.map { unit ->
    CachedUnitEntity(
        id = unit.id,
        courseId = id,
        title = unit.title,
        description = unit.description,
        orderIndex = unit.orderIndex,
    )
}

private fun CourseTreeDto.toLessonEntities(): List<CachedLessonEntity> = units.flatMap { unit ->
    unit.lessons.map { lesson ->
        CachedLessonEntity(
            id = lesson.id,
            unitId = unit.id,
            title = lesson.title,
            orderIndex = lesson.orderIndex,
            challengeCount = lesson.challengeCount,
        )
    }
}

package com.kma.quiz_game.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.kma.quiz_game.data.local.entities.CachedCourseEntity
import com.kma.quiz_game.data.local.entities.CachedLessonEntity
import com.kma.quiz_game.data.local.entities.CachedUnitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseContentDao {
    @Query("SELECT * FROM cached_course LIMIT 1")
    fun observeCourse(): Flow<CachedCourseEntity?>

    @Query("SELECT * FROM cached_course LIMIT 1")
    suspend fun getCourse(): CachedCourseEntity?

    @Query("SELECT * FROM cached_unit ORDER BY orderIndex")
    fun observeUnits(): Flow<List<CachedUnitEntity>>

    @Query("SELECT * FROM cached_lesson ORDER BY orderIndex")
    fun observeLessons(): Flow<List<CachedLessonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CachedCourseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnits(units: List<CachedUnitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<CachedLessonEntity>)

    @Query("DELETE FROM cached_course")
    suspend fun clearCourses()

    @Query("DELETE FROM cached_unit")
    suspend fun clearUnits()

    @Query("DELETE FROM cached_lesson")
    suspend fun clearLessons()

    /**
     * Thay vào một cây vừa tải về.
     *
     * Xoá sạch trước mới là cách loại bỏ các unit và lesson server không còn phục vụ nữa -- chỉ
     * insert thôi thì chúng vẫn nằm lại. Một transaction duy nhất, nên người đọc không bao giờ
     * thấy một lộ trình mới thay được nửa.
     */
    @Transaction
    suspend fun replaceTree(
        course: CachedCourseEntity,
        units: List<CachedUnitEntity>,
        lessons: List<CachedLessonEntity>,
    ) {
        clearLessons()
        clearUnits()
        clearCourses()
        insertCourse(course)
        insertUnits(units)
        insertLessons(lessons)
    }
}

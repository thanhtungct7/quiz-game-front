package com.kma.quiz_game.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Bản cache của lộ trình học lấy từ `GET courses/{id}/tree`.
 *
 * Lộ trình giống nhau với mọi người dùng và chỉ đổi khi admin sửa nội dung, nên lúc mở app sẽ vẽ
 * thẳng từ các bảng này rồi kiểm tra lại ở nền. Chỉ hình dáng của lộ trình được cache --
 * challenge vẫn được tải khi mở một lesson, còn tiến độ là của riêng từng người và luôn lấy từ mạng.
 */
@Entity(tableName = "cached_course")
data class CachedCourseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val imageSrc: String,
    /** ETag của payload mà các dòng này được dựng từ đó; phát lại dưới dạng `If-None-Match`. */
    val etag: String?,
    val fetchedAtMillis: Long,
)

@Entity(tableName = "cached_unit", indices = [Index("courseId")])
data class CachedUnitEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val title: String,
    val description: String,
    val orderIndex: Int,
)

@Entity(tableName = "cached_lesson", indices = [Index("unitId")])
data class CachedLessonEntity(
    @PrimaryKey val id: String,
    val unitId: String,
    val title: String,
    val orderIndex: Int,
    val challengeCount: Int,
)

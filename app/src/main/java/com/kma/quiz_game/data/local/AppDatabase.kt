package com.kma.quiz_game.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.kma.quiz_game.data.local.dao.CourseContentDao
import com.kma.quiz_game.data.local.entities.CachedCourseEntity
import com.kma.quiz_game.data.local.entities.CachedLessonEntity
import com.kma.quiz_game.data.local.entities.CachedUnitEntity

@Database(
    entities = [
        CachedCourseEntity::class,
        CachedUnitEntity::class,
        CachedLessonEntity::class,
    ],
    // 1 -> 2: bỏ các bảng course/unit/lesson/challenge/challenge_progress khi nội dung chuyển
    // sang API của backend. 2 -> 3: thêm các bảng cached_* để lộ trình học vẽ được từ đĩa lúc mở
    // app thay vì phải tải lại mỗi lần. Không cần migration thật (chưa phát hành, dữ liệu chỉ để
    // dev) -- bỏ cache chỉ tốn thêm một lần tải ở lần mở app kế tiếp. 3 -> 4: bỏ bảng
    // user_progress chỉ tồn tại ở local (hearts/points/pro) cùng với hệ thống hearts; nhánh dự
    // phòng destructive xoá nó đi, và cache khoá học tải lại một lần.
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseContentDao(): CourseContentDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "duo_game.db",
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}

package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.ChallengeDto
import com.kma.quiz_game.data.remote.dto.CourseDto
import com.kma.quiz_game.data.remote.dto.CourseTreeDto
import com.kma.quiz_game.data.remote.dto.LessonDto
import com.kma.quiz_game.data.remote.dto.LessonGuideDto
import com.kma.quiz_game.data.remote.dto.UnitDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/** Nội dung khoá học chỉ để đọc, phía backend không cần xác thực. */
interface ContentApi {
    @GET("courses")
    suspend fun getCourses(): List<CourseDto>

    /**
     * Toàn bộ lộ trình học -- khoá, unit và lesson -- trong một lời gọi.
     *
     * Truyền ETag lưu cạnh bản cache vào [ifNoneMatch]: một khoá học không đổi sẽ về dưới dạng
     * 304 rỗng, nên một lần mở app với cache còn ấm không tải gì cả. Trả về [Response] chứ không
     * phải body để mã 304 vẫn hiện diện thay vì lộ ra như một lỗi parse.
     */
    @GET("courses/{courseId}/tree")
    suspend fun getCourseTree(
        @Path("courseId") courseId: String,
        @Header("If-None-Match") ifNoneMatch: String? = null,
    ): Response<CourseTreeDto>

    @GET("courses/{courseId}")
    suspend fun getCourse(@Path("courseId") courseId: String): CourseDto

    @GET("courses/{courseId}/units")
    suspend fun getUnits(@Path("courseId") courseId: String): List<UnitDto>

    @GET("units/{unitId}/lessons")
    suspend fun getLessons(@Path("unitId") unitId: String): List<LessonDto>

    /** Phân trang phía server; trang mặc định phủ hết một lesson trên lộ trình. */
    @GET("lessons/{lessonId}/challenges")
    suspend fun getChallenges(
        @Path("lessonId") lessonId: String,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
    ): List<ChallengeDto>

    /** Mẹo và thẻ từ để học trước trận của lesson. */
    @GET("lessons/{lessonId}/guide")
    suspend fun getLessonGuide(@Path("lessonId") lessonId: String): LessonGuideDto

    @GET("challenges/{challengeId}")
    suspend fun getChallenge(@Path("challengeId") challengeId: String): ChallengeDto
}

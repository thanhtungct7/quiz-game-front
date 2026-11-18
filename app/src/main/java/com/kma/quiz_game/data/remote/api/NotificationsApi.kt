package com.kma.quiz_game.data.remote.api

import com.kma.quiz_game.data.remote.dto.DeviceRegistrationRequest
import com.kma.quiz_game.data.remote.dto.DeviceUnregistrationRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/** Cần xác thực: nơi server có thể gửi push notification của bản cài này. */
interface NotificationsApi {
    /** 204. Gọi lại vẫn an toàn: server upsert theo token. */
    @POST("notifications/register-device")
    suspend fun registerDevice(@Body body: DeviceRegistrationRequest): Response<Unit>

    /** 204, kể cả với một token server không biết. */
    @POST("notifications/unregister-device")
    suspend fun unregisterDevice(@Body body: DeviceUnregistrationRequest): Response<Unit>
}

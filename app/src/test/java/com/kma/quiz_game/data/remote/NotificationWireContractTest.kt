package com.kma.quiz_game.data.remote

import com.kma.quiz_game.data.remote.dto.DEVICE_TYPE_ANDROID
import com.kma.quiz_game.data.remote.dto.DeviceRegistrationRequest
import com.kma.quiz_game.data.remote.dto.DeviceUnregistrationRequest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Các body request của `POST /notifications/register-device` và `/unregister-device`, mã hoá bằng
 * thiết lập serializer của app. `DeviceRegistrationRequest` của backend từ chối một body không có
 * `fcm_token`, nên một key mã hoá ra dưới một cái tên khác sẽ làm mọi lần đăng ký thất bại.
 */
class NotificationWireContractTest {

    /** Phản chiếu `NetworkModule.json`, dựng lại ở đây để test không kéo vào class Android nào. */
    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun `registering sends the token and the device type in snake case`() {
        val body = json.encodeToString(
            DeviceRegistrationRequest.serializer(),
            DeviceRegistrationRequest(fcmToken = "token-1", deviceType = DEVICE_TYPE_ANDROID),
        )

        assertEquals("""{"fcm_token":"token-1","device_type":"ANDROID"}""", body)
    }

    @Test
    fun `unregistering sends only the token`() {
        val body = json.encodeToString(
            DeviceUnregistrationRequest.serializer(),
            DeviceUnregistrationRequest(fcmToken = "token-1"),
        )

        assertEquals("""{"fcm_token":"token-1"}""", body)
    }
}

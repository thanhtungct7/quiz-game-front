package com.kma.quiz_game.data.remote.dto

import kotlinx.serialization.Serializable

/** `DeviceType` của backend. Ở phía này thì chỉ có Android. */
const val DEVICE_TYPE_ANDROID = "ANDROID"

/**
 * Cố ý không có giá trị mặc định: cấu hình JSON của app không mã hoá các giá trị mặc định, nên một
 * trường có mặc định sẽ âm thầm biến mất khỏi body của request.
 */
@Serializable
data class DeviceRegistrationRequest(
    val fcmToken: String,
    val deviceType: String,
)

@Serializable
data class DeviceUnregistrationRequest(
    val fcmToken: String,
)

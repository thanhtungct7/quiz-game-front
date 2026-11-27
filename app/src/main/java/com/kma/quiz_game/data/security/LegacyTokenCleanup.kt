package com.kma.quiz_game.data.security

import android.content.Context
import java.io.File

/**
 * Xoá dấu vết của [com.kma.quiz_game.data.remote.TokenStore] bản cũ.
 *
 * Trước đây token nằm trong một Preferences DataStore tên `auth_tokens`, tức một file protobuf
 * **không mã hoá** trong sandbox của app. Bản hiện tại lưu qua `EncryptedSharedPreferences`,
 * nhưng nâng cấp app không tự xoá file cũ: trên mọi máy từng cài bản trước, access token và
 * refresh token vẫn còn nguyên ở đó dưới dạng đọc được.
 *
 * Nên đây là một phần của chính biện pháp mã hoá, không phải việc dọn rác: thiếu nó thì
 * MASVS-STORAGE vẫn hở đúng cái lỗ mà `EncryptedSharedPreferences` được thêm vào để bịt, và
 * một lần `adb` vào máy đã nâng cấp là đủ để phản bác kịch bản TC-01.
 */
object LegacyTokenCleanup {
    private const val LEGACY_DATASTORE = "datastore/auth_tokens.preferences_pb"

    fun purge(context: Context) {
        val legacy = File(context.filesDir, LEGACY_DATASTORE)
        if (legacy.exists()) {
            // Ghi đè trước khi unlink. Trên flash có wear levelling thì đây không phải một lần
            // xoá thật sự, nhưng nó lấy đi bản sao mà `adb pull` hay một trình đọc file đọc
            // được -- tức đúng con đường khai thác trong kịch bản kiểm thử.
            runCatching {
                val size = legacy.length().toInt()
                legacy.outputStream().use { it.write(ByteArray(size)) }
            }
            legacy.delete()
        }
        // DataStore để lại một file tạm cùng tên khi tiến trình chết giữa lúc đang ghi.
        File(context.filesDir, LEGACY_DATASTORE + ".tmp").delete()
    }
}

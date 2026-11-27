package com.kma.quiz_game.data.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [LegacyTokenCleanup] trên một bản cài nâng cấp từ phiên bản cũ.
 *
 * Test này dựng lại đúng cái file mà bản trước để lại -- một Preferences DataStore chưa mã hoá
 * có token nằm trong đó -- rồi kiểm rằng nó không còn sống qua một lần khởi động app. Thiếu
 * bước này thì `EncryptedSharedPreferences` chỉ bảo vệ máy cài mới, còn máy nâng cấp vẫn hở.
 */
@RunWith(AndroidJUnit4::class)
class LegacyTokenCleanupTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val legacyFile: File
        get() = File(context.filesDir, "datastore/auth_tokens.preferences_pb")

    /** Protobuf của DataStore là nhị phân, nhưng giá trị chuỗi nằm trong đó ở dạng đọc được. */
    private fun writeLegacyStore(token: String) {
        legacyFile.parentFile?.mkdirs()
        legacyFile.writeBytes(
            byteArrayOf(0x0A, 0x2A, 0x0A, 0x0C) + "access_token".toByteArray() +
                byteArrayOf(0x12, token.length.toByte()) + token.toByteArray()
        )
    }

    @Test
    fun the_plaintext_store_left_by_the_previous_version_is_gone() {
        val token = "LEGACY-PLAINTEXT-ACCESS-TOKEN-0099"
        writeLegacyStore(token)

        LegacyTokenCleanup.purge(context)

        assertFalse("store cu van con tren dia", legacyFile.exists())
    }

    @Test
    fun a_half_written_temp_file_is_cleaned_up_too() {
        val temp = File(legacyFile.path + ".tmp")
        temp.parentFile?.mkdirs()
        temp.writeText("INTERRUPTED-WRITE-TOKEN")

        LegacyTokenCleanup.purge(context)

        assertFalse(temp.exists())
    }

    @Test
    fun a_fresh_install_with_nothing_to_clean_is_a_no_op() {
        legacyFile.delete()
        File(legacyFile.path + ".tmp").delete()

        // Chạy trên một bản cài mới: không được ném, vì nó nằm trong Application.onCreate.
        LegacyTokenCleanup.purge(context)

        assertFalse(legacyFile.exists())
    }
}

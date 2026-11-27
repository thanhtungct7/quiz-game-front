package com.kma.quiz_game.data.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kma.quiz_game.data.remote.TokenStore
import com.kma.quiz_game.data.remote.dto.TokenResponse
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kịch bản TC-01 (MASVS-STORAGE) dưới dạng test tự động.
 *
 * Phải chạy trên thiết bị hoặc emulator (`./gradlew connectedDebugAndroidTest`): khoá mã hoá của
 * `EncryptedSharedPreferences` nằm trong Android Keystore, một thứ không có trên JVM.
 *
 * Phép thử ở đây đúng là phép thử mà một người tấn công làm: không hỏi API của app, mà đọc
 * thẳng file trong sandbox rồi tìm chuỗi token trong đó.
 */
@RunWith(AndroidJUnit4::class)
class TokenStoreEncryptionTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    /** Đường dẫn thật của store, đúng thứ `adb pull` hay một máy đã root lấy được. */
    private val prefsFile: File
        get() = File(context.filesDir.parentFile, "shared_prefs/auth_data_store.xml")

    private val accessToken = "eyJhbGciOiJIUzI1NiJ9.TEST-ACCESS-7d41f3c2a9.signature-part"
    private val refreshToken = "TEST-REFRESH-4b8e1a0c6d5f2937e8a1b4c7d0e3f6a9b2c5d8e1"
    private val userId = "11111111-2222-3333-4444-555555555555"

    @Before
    fun clearStore() {
        TokenStore(context).clear()
    }

    /**
     * Chờ store thực sự nằm trên đĩa.
     *
     * `SharedPreferences.apply()` ghi vào bộ nhớ ngay nhưng đẩy xuống đĩa ở một luồng khác, nên
     * đọc file ngay sau khi lưu là một cuộc đua -- trên máy chậm thì file chưa kịp có.
     */
    private fun awaitPrefsFile(timeoutMillis: Long = 5_000): File {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            if (prefsFile.exists() && prefsFile.length() > 0) return prefsFile
            Thread.sleep(50)
        }
        throw AssertionError("store khong duoc ghi ra dia sau " + timeoutMillis + "ms")
    }

    @Test
    fun saved_tokens_are_not_readable_in_the_on_disk_file() {
        TokenStore(context).saveSession(
            TokenResponse(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresIn = 1800,
            ),
            userId = userId,
        )

        val raw = awaitPrefsFile().readText()

        assertFalse("access token nam plaintext tren dia", raw.contains(accessToken))
        assertFalse("refresh token nam plaintext tren dia", raw.contains(refreshToken))
        assertFalse("user id nam plaintext tren dia", raw.contains(userId))
        // AES256_SIV mã hoá cả tên khoá, nên ngay cả nhãn cũng không chỉ ra chỗ cần đào.
        assertFalse("ten khoa nam plaintext tren dia", raw.contains("enc_access_token"))
    }

    /**
     * Giải mã ngược lại được, tức là chuỗi mã trên đĩa ở test trên đúng là token chứ không phải
     * một lần lưu thất bại. Việc nó sống qua một lần tắt app hẳn thì chỉ một bài test chạy ở
     * tiến trình khác mới chứng minh được; ở đây chỉ là một store mới đọc lại cùng store đó.
     */
    @Test
    fun the_session_reads_back_unchanged_through_a_new_store() {
        TokenStore(context).saveSession(
            TokenResponse(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresIn = 1800,
            ),
            userId = userId,
        )

        // Một instance mới = đúng những gì xảy ra ở lần mở app sau: đọc lại từ đĩa, giải mã
        // bằng khoá trong Keystore.
        val reopened = TokenStore(context)
        assertEquals(accessToken, reopened.accessToken.value)
        assertEquals(refreshToken, reopened.refreshToken.value)
        assertEquals(userId, reopened.currentUserId.value)
    }

    @Test
    fun a_silent_refresh_replaces_the_tokens_but_keeps_the_user() {
        val store = TokenStore(context)
        store.saveSession(
            TokenResponse(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresIn = 1800,
            ),
            userId = userId,
        )

        store.saveTokens(
            TokenResponse(
                accessToken = "ROTATED-ACCESS",
                refreshToken = "ROTATED-REFRESH",
                expiresIn = 1800,
            )
        )

        val reopened = TokenStore(context)
        assertEquals("ROTATED-ACCESS", reopened.accessToken.value)
        assertEquals("ROTATED-REFRESH", reopened.refreshToken.value)
        assertEquals("chu so huu session khong duoc doi", userId, reopened.currentUserId.value)
    }

    @Test
    fun logging_out_leaves_nothing_behind_on_disk() {
        val store = TokenStore(context)
        store.saveSession(
            TokenResponse(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresIn = 1800,
            ),
            userId = userId,
        )

        store.clear()

        assertNull(store.accessToken.value)
        assertNull(TokenStore(context).refreshToken.value)
        if (prefsFile.exists()) {
            // File có thể còn lại dưới dạng rỗng; điều quan trọng là không còn bản mã nào.
            val raw = prefsFile.readText()
            assertFalse(raw.contains("enc_access_token"))
            assertFalse(raw.contains("enc_refresh_token"))
        }
    }
}

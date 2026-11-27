package com.kma.quiz_game.data.security

import com.kma.quiz_game.data.security.SignatureVerifier.Result
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Chốt chống đóng gói lại ([SignatureVerifier]), kiểm ở tầng thuần.
 *
 * Việc tách [Result.NOT_CONFIGURED] khỏi [Result.MISMATCH] là điều quan trọng nhất ở đây: lần
 * `assembleRelease` đầu tiên chưa thể có fingerprint nào trong `keystore.properties` -- phải ký
 * xong mới đọc được fingerprint của APK đã ký -- nên nếu trạng thái đó bị coi là "chữ ký sai"
 * thì app tự đóng và không bao giờ ra được bản release.
 */
class SignatureVerifierTest {

    private val release = "39:B5:CA:01:59:9A:81:A1:BB:2D:7D:5E:1C:03:3E:B1:" +
        "0A:EB:3B:63:28:AF:62:3D:26:65:D7:7F:AA:4B:7F:CD"
    private val attacker = "11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:" +
        "11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00"

    @Test
    fun `the release keystore passes`() {
        assertEquals(Result.VALID, SignatureVerifier.evaluate(release, listOf(release)))
    }

    @Test
    fun `an APK signed with another keystore is rejected`() {
        assertEquals(Result.MISMATCH, SignatureVerifier.evaluate(release, listOf(attacker)))
    }

    @Test
    fun `a build with no expected fingerprint reports not configured, not a mismatch`() {
        assertEquals(Result.NOT_CONFIGURED, SignatureVerifier.evaluate("", listOf(release)))
        assertEquals(Result.NOT_CONFIGURED, SignatureVerifier.evaluate("   ", listOf(release)))
    }

    @Test
    fun `an unsigned APK is a mismatch once a fingerprint is configured`() {
        assertEquals(Result.MISMATCH, SignatureVerifier.evaluate(release, emptyList()))
    }

    @Test
    fun `every signer is checked, not just the first`() {
        // APK ký hai khoá: khoá của kẻ tấn công đứng trước, khoá thật đứng sau.
        assertEquals(
            Result.VALID,
            SignatureVerifier.evaluate(release, listOf(attacker, release)),
        )
    }

    @Test
    fun `the keytool colon form and the plain hex form are the same fingerprint`() {
        val plain = release.replace(":", "").lowercase()
        assertEquals(Result.VALID, SignatureVerifier.evaluate(release, listOf(plain)))
        assertEquals(Result.VALID, SignatureVerifier.evaluate(plain, listOf(release)))
    }

    @Test
    fun `surrounding whitespace from a copy-paste does not break the check`() {
        assertEquals(
            Result.VALID,
            SignatureVerifier.evaluate("  " + release + "\n", listOf(release)),
        )
    }

    @Test
    fun `a fingerprint that is merely a prefix of the real one is rejected`() {
        val truncated = SignatureVerifier.normalize(release).dropLast(2)
        assertEquals(Result.MISMATCH, SignatureVerifier.evaluate(truncated, listOf(release)))
    }

    @Test
    fun `the digest helper matches the published SHA-256 of an empty input`() {
        assertEquals(
            "E3B0C44298FC1C149AFBF4C8996FB92427AE41E4649B934CA495991B7852B855",
            SignatureVerifier.sha256Hex(ByteArray(0)),
        )
    }

    @Test
    fun `the digest helper matches the published SHA-256 of abc`() {
        assertEquals(
            "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD",
            SignatureVerifier.sha256Hex("abc".toByteArray()),
        )
    }
}

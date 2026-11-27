package com.kma.quiz_game.data.security

import android.content.Context
import android.content.pm.PackageManager
import com.kma.quiz_game.BuildConfig
import java.security.MessageDigest

/**
 * Đối soát chữ ký số của APK đang chạy với fingerprint của keystore phát hành
 * (MASVS-RESILIENCE): kẻ dịch ngược, sửa logic rồi đóng gói lại buộc phải ký bằng keystore của
 * chính hắn, nên fingerprint sẽ lệch.
 *
 * Fingerprint mong đợi không nằm trong mã nguồn mà đi qua `BuildConfig`, bơm vào từ
 * `keystore.properties` -- file không được commit. Hệ quả có chủ ý: một bản build không có
 * keystore cho ra [Result.NOT_CONFIGURED] chứ không phải [Result.MISMATCH], vì đóng app khi
 * chẳng có gì để so sánh chỉ làm mất bản demo mà không chặn được ai.
 */
object SignatureVerifier {

    enum class Result {
        /** Chữ ký khớp keystore phát hành. */
        VALID,

        /** Chữ ký lệch -- APK đã bị ký lại. Đây là trường hợp duy nhất đáng đóng app. */
        MISMATCH,

        /** Bản debug, hoặc bản release build mà không có fingerprint để đối soát. */
        NOT_CONFIGURED,
    }

    fun verify(context: Context): Result {
        if (BuildConfig.DEBUG) return Result.NOT_CONFIGURED
        return evaluate(BuildConfig.RELEASE_SIGNATURE_SHA256, signingFingerprints(context))
    }

    /**
     * Phần ra quyết định, tách khỏi mọi thứ thuộc Android để test được trên JVM thuần.
     *
     * @param expectedRaw fingerprint mong đợi, dạng `keytool` in ra hay dạng chuỗi liền đều được.
     * @param actualFingerprints SHA-256 của *từng* chứng chỉ đã ký APK đang chạy.
     */
    internal fun evaluate(expectedRaw: String, actualFingerprints: List<String>): Result {
        val expected = normalize(expectedRaw)
        if (expected.isEmpty()) return Result.NOT_CONFIGURED
        if (actualFingerprints.isEmpty()) return Result.MISMATCH

        // Xét *mọi* signer chứ không chỉ cái đầu tiên: một APK ký bằng nhiều khoá sẽ lọt qua
        // nếu chỉ kiểm khoá đầu. So bằng `isEqual` để thời gian so sánh không phụ thuộc vào
        // việc hai chuỗi giống nhau được tới đâu.
        val matches = actualFingerprints.any { candidate ->
            MessageDigest.isEqual(normalize(candidate).toByteArray(), expected.toByteArray())
        }
        return if (matches) Result.VALID else Result.MISMATCH
    }

    /**
     * SHA-256 của từng chứng chỉ đã ký APK này.
     *
     * `minSdk` là 33 nên chỉ còn nhánh `GET_SIGNING_CERTIFICATES`; `GET_SIGNATURES` của thời
     * trước API 28 không còn đường nào chạy tới.
     */
    private fun signingFingerprints(context: Context): List<String> = try {
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNING_CERTIFICATES,
        )
        val signers = packageInfo.signingInfo?.apkContentsSigners
        if (signers == null) emptyList() else signers.map { sha256Hex(it.toByteArray()) }
    } catch (_: Exception) {
        emptyList()
    }

    internal fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02X".format(it) }

    /** `keytool` in ra dạng `AB:CD:...`, chỗ khác lại là chuỗi liền -- so sánh thì gộp về một dạng. */
    internal fun normalize(fingerprint: String): String =
        fingerprint.replace(":", "").replace(" ", "").trim().uppercase()
}

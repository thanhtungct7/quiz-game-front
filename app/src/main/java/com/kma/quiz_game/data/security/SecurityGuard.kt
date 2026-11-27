package com.kma.quiz_game.data.security

import android.os.Build
import android.os.Debug
import com.kma.quiz_game.BuildConfig
import java.io.File

/**
 * Tự vệ tại thời điểm chạy (RASP, MASVS-RESILIENCE): dò những dấu hiệu cho thấy app đang bị
 * mở ra để can thiệp chứ không phải đang được dùng.
 *
 * Mỗi phép dò tách làm hai tầng: một hàm thuần nhận vào đúng thứ nó cần đọc, và một lớp mỏng
 * đi lấy giá trị đó từ Android. Tầng thuần mới là tầng được test -- `android.os.Build` trong
 * unit test là stub với mọi trường bằng null, nên logic nào bám trực tiếp vào nó thì không có
 * cách nào kiểm được ngoài việc bày cả một emulator ra. Xem `SecurityGuardDetectionTest`.
 *
 * Giới hạn phải nói thẳng: đây là phòng vệ phía client, và Frida hoàn toàn hook được chính
 * [inspectThreats] để nó trả về một báo cáo sạch. Nó làm việc khai thác đắt hơn, không làm việc
 * đó bất khả thi; chốt chặn thật sự phải nằm ở server (Play Integrity / attestation).
 */
object SecurityGuard {

    data class ThreatReport(
        val isRooted: Boolean = false,
        val isEmulator: Boolean = false,
        val isDebuggerAttached: Boolean = false,
        val isHookingDetected: Boolean = false,
    ) {
        /** Có dấu hiệu nào đáng ghi vào báo cáo kiểm thử hay không. */
        val hasAnyThreat: Boolean
            get() = isRooted || isEmulator || isDebuggerAttached || isHookingDetected

        /**
         * Những gì đủ để chủ động đóng app.
         *
         * Không phải mọi dấu hiệu đều là bằng chứng can thiệp: chạy trên emulator là chuyện
         * bình thường của chính người phát triển và của một nửa buổi demo, nên nó chỉ tính khi
         * được bật riêng (`-PblockEmulator=true`, xem app/build.gradle.kts). Root, debugger và
         * Frida/Xposed thì khác -- không có lý do lương thiện nào để chúng có mặt ở bản release.
         */
        val isFatal: Boolean
            get() = isRooted ||
                isDebuggerAttached ||
                isHookingDetected ||
                (isEmulator && BuildConfig.RASP_BLOCK_EMULATOR)
    }

    /** Đường dẫn của các binary `su` mà một máy đã root hầu như luôn để lại. */
    internal val ROOT_BINARY_PATHS = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/system/xbin/daemonsu",
    )

    /** Tên thư viện của các framework hooking, tìm trong bảng phân bổ bộ nhớ của tiến trình. */
    internal val HOOKING_MARKERS = listOf("frida", "xposed")

    private const val MAPS_PATH = "/proc/self/maps"

    fun inspectThreats(enforceReleaseOnly: Boolean = !BuildConfig.DEBUG): ThreatReport {
        if (BuildConfig.DEBUG && enforceReleaseOnly) {
            return ThreatReport()
        }

        return ThreatReport(
            isRooted = isDeviceRooted(),
            isEmulator = isRunningOnEmulator(),
            isDebuggerAttached = isDebuggerAttached(),
            isHookingDetected = isHookingFrameworkDetected(),
        )
    }

    /** 1. Dấu hiệu thiết bị đã bị root. */
    fun isDeviceRooted(): Boolean =
        rootBinaryPresent() || tagsIndicateRoot(Build.TAGS) || canExecuteSu()

    /**
     * Một bản ROM build bằng khoá ký của chính Google thì `TAGS` là `release-keys`.
     * `test-keys` nghĩa là nó được ký bằng khoá công khai của AOSP -- tức ROM tự build.
     */
    internal fun tagsIndicateRoot(tags: String?): Boolean =
        tags != null && tags.contains("test-keys")

    /** [exists] mở ra để test thay được, chứ không phải để gọi với tham số khác lúc chạy thật. */
    internal fun rootBinaryPresent(
        paths: List<String> = ROOT_BINARY_PATHS,
        exists: (String) -> Boolean = { File(it).exists() },
    ): Boolean = paths.any(exists)

    private fun canExecuteSu(): Boolean = try {
        val process = Runtime.getRuntime().exec(arrayOf("/system/xbin/which", "su"))
        val hasOutput = process.inputStream.bufferedReader().use { it.readLine() != null }
        process.destroy()
        hasOutput
    } catch (_: Exception) {
        false
    }

    /** 2. Máy ảo Android -- nơi một con bot cày vàng/EXP tự động thường sống. */
    fun isRunningOnEmulator(): Boolean = looksLikeEmulator(
        fingerprint = Build.FINGERPRINT,
        model = Build.MODEL,
        manufacturer = Build.MANUFACTURER,
        hardware = Build.HARDWARE,
        product = Build.PRODUCT,
    )

    internal fun looksLikeEmulator(
        fingerprint: String?,
        model: String?,
        manufacturer: String?,
        hardware: String?,
        product: String?,
    ): Boolean {
        val f = fingerprint.orEmpty()
        val m = model.orEmpty()
        val h = hardware.orEmpty()
        val p = product.orEmpty()
        return f.startsWith("generic") ||
            f.startsWith("unknown") ||
            m.contains("google_sdk") ||
            m.contains("Emulator") ||
            m.contains("Android SDK built for x86") ||
            manufacturer.orEmpty().contains("Genymotion") ||
            h.contains("goldfish") ||
            h.contains("ranchu") ||
            h.contains("vbox86") ||
            // `sdk` một mình là đã đủ, nên hai điều kiện trước nó chỉ còn để đọc cho rõ ý.
            p.contains("sdk_google") ||
            p.contains("google_sdk") ||
            p.contains("sdk") ||
            p.contains("vbox86p")
    }

    /** 3. Đang bị gắn debugger. */
    fun isDebuggerAttached(): Boolean =
        Debug.isDebuggerConnected() || Debug.waitingForDebugger()

    /**
     * 4. Framework hooking động (Frida / Xposed), nhận ra qua bảng phân bổ bộ nhớ: muốn hook
     * thì thư viện của chúng phải được nạp vào chính tiến trình này, và `/proc/self/maps` liệt
     * kê mọi thứ đã nạp.
     */
    fun isHookingFrameworkDetected(): Boolean = try {
        val mapsFile = File(MAPS_PATH)
        if (!mapsFile.exists()) false else mapsFile.useLines { mapsIndicateHooking(it) }
    } catch (_: Exception) {
        false
    }

    internal fun mapsIndicateHooking(lines: Sequence<String>): Boolean = lines.any { line ->
        val lowercase = line.lowercase()
        HOOKING_MARKERS.any { marker -> lowercase.contains(marker) }
    }
}

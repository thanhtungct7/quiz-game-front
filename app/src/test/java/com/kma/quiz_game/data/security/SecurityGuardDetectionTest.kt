package com.kma.quiz_game.data.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Các phép dò của [SecurityGuard], gọi ở tầng thuần: tầng này nhận thẳng những giá trị mà trên
 * máy thật nó đọc từ `android.os.Build` và `/proc/self/maps`, nên kiểm được không cần thiết bị.
 */
class SecurityGuardDetectionTest {

    // --- emulator ---------------------------------------------------------------------

    /**
     * Giá trị của một chiếc Pixel thật; mỗi test ghi đè đúng một trường để chỉ rõ chính trường
     * đó là thứ làm lộ máy ảo.
     */
    private fun device(
        fingerprint: String? = "google/lynx/lynx:14/UQ1A.240205.004/11269751:user/release-keys",
        model: String? = "Pixel 7a",
        manufacturer: String? = "Google",
        hardware: String? = "lynx",
        product: String? = "lynx",
    ) = SecurityGuard.looksLikeEmulator(fingerprint, model, manufacturer, hardware, product)

    @Test
    fun `a real phone is not taken for an emulator`() {
        assertFalse(device())
    }

    @Test
    fun `the Android Studio emulator is caught by its hardware name`() {
        assertTrue(device(hardware = "ranchu"))
        assertTrue(device(hardware = "goldfish"))
    }

    @Test
    fun `a generic or unknown build fingerprint is caught`() {
        assertTrue(device(fingerprint = "generic/vbox86p/vbox86p:9/PI/x:user/test-keys"))
        assertTrue(device(fingerprint = "unknown"))
    }

    @Test
    fun `third-party emulators are caught by manufacturer or hardware`() {
        assertTrue(device(manufacturer = "Genymotion"))
        assertTrue(device(hardware = "vbox86"))
    }

    @Test
    fun `an sdk product name is caught, which is what flags the AVD itself`() {
        assertTrue(device(product = "sdk_gphone64_x86_64"))
        assertTrue(device(model = "Android SDK built for x86"))
    }

    @Test
    fun `missing Build values are treated as a clean device, not a crash`() {
        // Chính tình huống trong unit test và trên một ROM cắt gọt: mọi trường đều null.
        assertFalse(SecurityGuard.looksLikeEmulator(null, null, null, null, null))
    }

    // --- root -------------------------------------------------------------------------

    @Test
    fun `test-keys in the build tags flags a self-built ROM`() {
        assertTrue(SecurityGuard.tagsIndicateRoot("release-keys,test-keys"))
        assertTrue(SecurityGuard.tagsIndicateRoot("test-keys"))
    }

    @Test
    fun `release-keys and a missing tag string are both clean`() {
        assertFalse(SecurityGuard.tagsIndicateRoot("release-keys"))
        assertFalse(SecurityGuard.tagsIndicateRoot(null))
    }

    @Test
    fun `an su binary anywhere in the list flags the device`() {
        val present = setOf("/system/xbin/su")
        assertTrue(SecurityGuard.rootBinaryPresent(exists = { it in present }))
    }

    @Test
    fun `no su binary anywhere is clean`() {
        assertFalse(SecurityGuard.rootBinaryPresent(exists = { false }))
    }

    @Test
    fun `the su path list covers the usual Magisk and SuperSU locations`() {
        assertTrue(SecurityGuard.ROOT_BINARY_PATHS.contains("/system/bin/su"))
        assertTrue(SecurityGuard.ROOT_BINARY_PATHS.contains("/system/app/Superuser.apk"))
    }

    // --- hooking ----------------------------------------------------------------------

    /** Vài dòng thật của `/proc/self/maps` trên một tiến trình bình thường. */
    private val cleanMaps = sequenceOf(
        "12c00000-12c01000 rw-p 00000000 00:00 0                                  [anon:dalvik-main space]",
        "7f3a1c000000-7f3a1c021000 r--p 00000000 fd:00 1234    /apex/com.android.art/lib64/libart.so",
        "7f3a1d000000-7f3a1d004000 r-xp 00000000 fd:00 5678    /system/lib64/libc.so",
    )

    @Test
    fun `an ordinary process map shows no hooking framework`() {
        assertFalse(SecurityGuard.mapsIndicateHooking(cleanMaps))
    }

    @Test
    fun `a loaded frida agent is caught`() {
        val withFrida = cleanMaps + sequenceOf(
            "7f3a2e000000-7f3a2e9c0000 r-xp 00000000 fd:00 9999    /data/local/tmp/re.frida.server/frida-agent-64.so"
        )
        assertTrue(SecurityGuard.mapsIndicateHooking(withFrida))
    }

    @Test
    fun `frida-gadget injected into the app itself is caught too`() {
        val withGadget = sequenceOf(
            "7f10a0000000-7f10a0800000 r-xp 00000000 fd:00 4242    /data/app/~~abc==/lib/arm64/libfrida-gadget.so"
        )
        assertTrue(SecurityGuard.mapsIndicateHooking(withGadget))
    }

    @Test
    fun `Xposed is caught, whatever the casing`() {
        assertTrue(
            SecurityGuard.mapsIndicateHooking(
                sequenceOf("7f00-7f01 r-xp 0 fd:00 1 /system/framework/XposedBridge.jar")
            )
        )
    }

    @Test
    fun `an empty map file is not read as a threat`() {
        assertFalse(SecurityGuard.mapsIndicateHooking(emptySequence()))
    }
}

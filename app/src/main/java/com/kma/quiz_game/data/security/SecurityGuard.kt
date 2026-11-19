package com.kma.quiz_game.data.security

import android.os.Build
import android.os.Debug
import com.kma.quiz_game.BuildConfig
import java.io.File

object SecurityGuard {


    data class ThreatReport(
        val isRooted: Boolean = false,
        val isEmulator: Boolean = false,
        val isDebuggerAttached: Boolean = false,
        val isHookingDetected: Boolean = false
    ) {
        val hasAnyThreat: Boolean
            get() = isRooted || isEmulator || isDebuggerAttached || isHookingDetected
    }
    
    fun inspectThreats(enforceReleaseOnly: Boolean = !BuildConfig.DEBUG): ThreatReport {
        val isRooted = isDeviceRooted()
        val isEmulator = isRunningOnEmulator()
        val isDebuggerAttached = isDebuggerAttached()
        val isHookingDetected = isHookingFrameworkDetected()

        if (BuildConfig.DEBUG && enforceReleaseOnly) {
            return ThreatReport()
        }

        return ThreatReport(
            isRooted = isRooted,
            isEmulator = isEmulator,
            isDebuggerAttached = isDebuggerAttached,
            isHookingDetected = isHookingDetected
        )
    }

    /** 1. Kiem tra dau hieu thiet bi da bi root */
    fun isDeviceRooted(): Boolean {
        return checkRootPaths() || checkBuildTags() || checkSuExecution()
    }
    
    private fun checkBuildTags(): Boolean {
        val tags =  Build.TAGS
        return tags != null && tags.contains("test-keys")
    }
    
    private fun checkRootPaths(): Boolean {
        val paths = arrayOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
            "/system/xbin/daemonsu"
        )
        
        return paths.any { File(it).exists() }

    }
    
    private fun checkSuExecution(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("/system/xbin/which", "su"))
            val hasOutput = process.inputStream.bufferedReader().use { it.readLine() != null }
            process.destroy()
            hasOutput
        } catch (_: Exception) {
            false
        }
    }

    /** 2. Phát hiện máy ảo Android (Emulator) để ngăn chặn bot tự động */
    fun isRunningOnEmulator(): Boolean {
        return (Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.startsWith("unknown")
                || Build.MODEL.contains("google_sdk")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86")
                || Build.MANUFACTURER.contains("Genymotion")
                || Build.HARDWARE.contains("goldfish")
                || Build.HARDWARE.contains("ranchu")
                || Build.HARDWARE.contains("vbox86")
                || Build.PRODUCT.contains("sdk_google")
                || Build.PRODUCT.contains("google_sdk")
                || Build.PRODUCT.contains("sdk")
                || Build.PRODUCT.contains("vbox86p"))
    }

    /** 3. Phát hiện đang bị gắn Debugger */
    fun isDebuggerAttached(): Boolean {
        return Debug.isDebuggerConnected() || Debug.waitingForDebugger()
    }

    /** 4. Phát hiện Dynamic Hooking framework (Frida / Xposed) qua bảng phân bổ bộ nhớ */
    fun isHookingFrameworkDetected(): Boolean {
        return try {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.exists()) return false
            mapsFile.useLines { lines ->
                lines.any { line ->
                    val lower = line.lowercase()
                    lower.contains("frida") || lower.contains("xposed")
                }
            }
        } catch (_: Exception) {
            false
        }
    }
}


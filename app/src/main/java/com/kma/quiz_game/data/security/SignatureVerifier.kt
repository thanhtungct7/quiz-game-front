package com.kma.quiz_game.data.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.kma.quiz_game.BuildConfig
import java.security.MessageDigest

object SignatureVerifier {
    // Chuoi SHA-256 Fingerprint cua Keystore chinh thuc dung de phat hanh
    private const val EXPECTED_RELEASE_SIGNATURE_SHA256 = "39:B5:CA:01:59:9A:81:A1:BB:2D:7D:5E:1C:03:3E:B1:0A:EB:3B:63:28:AF:62:3D:26:65:D7:7F:AA:4B:7F:CD"

    fun verifyAppSignature(context: Context): Boolean {
        if (BuildConfig.DEBUG) {
            return true
        }
        try {
            val packageName = context.packageName
            val packageManager = context.packageManager

            val currentSignatureSha256 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val packageInfo = packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signers = packageInfo.signingInfo?.apkContentsSigners
                if (signers.isNullOrEmpty()) return false
                computeSha256(signers[0].toByteArray())
            } else {
                @Suppress("DEPRECATION")
                val packageInfo = packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES
                )
                
                @Suppress("DEPRECATION")
                val signatures = packageInfo.signatures
                if (signatures.isNullOrEmpty()) return false
                computeSha256(signatures[0].toByteArray())

            }
            return currentSignatureSha256.equals(EXPECTED_RELEASE_SIGNATURE_SHA256, ignoreCase = true)
        } catch (_: Exception) {
            return false
        }
    }
    
    private fun computeSha256(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.joinToString(":") { String.format("%02X", it) }
    }
}
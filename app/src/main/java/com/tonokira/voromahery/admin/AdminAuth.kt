package com.tonokira.voromahery.admin

import com.tonokira.voromahery.BuildConfig
import com.tonokira.voromahery.data.Prefs
import java.security.MessageDigest

object AdminAuth {

    fun verifyPassword(prefs: Prefs, input: String): Boolean {
        val expected = prefs.adminPasswordHashOverride
            .ifBlank { BuildConfig.ADMIN_PASSWORD_HASH }
            .trim()
            .lowercase()
        if (expected.isEmpty() || input.isEmpty()) return false
        val actual = sha256Hex(input)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            actual.toByteArray(Charsets.UTF_8)
        )
    }

    fun updatePassword(prefs: Prefs, newPassword: String) {
        require(newPassword.length >= 6) { "Password must be at least 6 characters." }
        prefs.adminPasswordHashOverride = sha256Hex(newPassword)
    }

    fun sha256Hex(value: String): String {
        return sha256Hex(value.toByteArray(Charsets.UTF_8))
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

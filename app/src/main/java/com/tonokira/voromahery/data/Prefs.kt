package com.tonokira.voromahery.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class Prefs(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("tk_tev_prefs", Context.MODE_PRIVATE)

    private val securePrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            "tk_tev_admin_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    var contentVersion: Int
        get() = prefs.getInt(KEY_CONTENT_VERSION, 0)
        set(value) {
            prefs.edit().putInt(KEY_CONTENT_VERSION, value).apply()
        }

    var lastSyncAt: Long
        get() = prefs.getLong(KEY_LAST_SYNC_AT, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LAST_SYNC_AT, value).apply()
        }

    var wifiOnlySync: Boolean
        get() = prefs.getBoolean(KEY_WIFI_ONLY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_WIFI_ONLY, value).apply()
        }

    var githubPat: String
        get() = securePrefs.getString(KEY_GITHUB_PAT, "") ?: ""
        set(value) {
            securePrefs.edit().putString(KEY_GITHUB_PAT, value.trim()).apply()
        }

    var adminPasswordHashOverride: String
        get() = securePrefs.getString(KEY_ADMIN_PASSWORD_HASH, "") ?: ""
        set(value) {
            securePrefs.edit().putString(KEY_ADMIN_PASSWORD_HASH, value.trim().lowercase()).apply()
        }

    fun shouldAutoSyncOnOpen(): Boolean {
        val twentyFourHoursMs = 24L * 60L * 60L * 1000L
        return System.currentTimeMillis() - lastSyncAt > twentyFourHoursMs
    }

    companion object {
        const val KEY_CONTENT_VERSION = "content_version"
        private const val KEY_LAST_SYNC_AT = "last_sync_at"
        private const val KEY_WIFI_ONLY = "wifi_only_sync"
        private const val KEY_GITHUB_PAT = "github_pat"
        private const val KEY_ADMIN_PASSWORD_HASH = "admin_password_hash_override"
    }
}

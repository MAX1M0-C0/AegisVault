package com.aegisvault.app.core.security

import android.content.Context
import android.util.Base64

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("aegisvault_prefs", Context.MODE_PRIVATE)

    var isPinConfigured: Boolean
        get() = prefs.contains(KEY_PIN_HASH) && prefs.contains(KEY_PIN_SALT)
        private set(_) {}

    var biometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var blockScreenshots: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, value).apply()

    var amoledMode: Boolean
        get() = prefs.getBoolean(KEY_AMOLED_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_AMOLED_MODE, value).apply()

    var autoLockSeconds: Int
        get() = prefs.getInt(KEY_AUTO_LOCK_SECONDS, 60)
        set(value) = prefs.edit().putInt(KEY_AUTO_LOCK_SECONDS, value).apply()

    /** Language tag: "", "en", or "es". Empty follows system locale. */
    var languageTag: String
        get() = prefs.getString(KEY_LANGUAGE_TAG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LANGUAGE_TAG, value).apply()

    var firewallActive: Boolean
        get() = prefs.getBoolean(KEY_FIREWALL_ACTIVE, false)
        set(value) = prefs.edit().putBoolean(KEY_FIREWALL_ACTIVE, value).apply()

    fun setPin(pin: String) {
        val salt = CryptoManager.generateSalt()
        val hash = CryptoManager.hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return CryptoManager.verifyPin(pin, salt, hash)
    }

    companion object {
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_AMOLED_MODE = "amoled_mode"
        private const val KEY_AUTO_LOCK_SECONDS = "auto_lock_seconds"
        private const val KEY_LANGUAGE_TAG = "language_tag"
        private const val KEY_FIREWALL_ACTIVE = "firewall_active"
    }
}

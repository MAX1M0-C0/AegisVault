package com.aegisvault.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.aegisvault.app.core.security.AppPreferences

class AegisVaultApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = AppPreferences(this)
        if (prefs.languageTag.isNotEmpty()) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(prefs.languageTag))
        }
    }
}

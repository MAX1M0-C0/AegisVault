package com.aegisvault.app.core.firewall

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

data class AppNetworkRule(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isBlocked: Boolean
)

class FirewallRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("aegisvault_firewall", Context.MODE_PRIVATE)

    fun getBlockedPackages(): Set<String> {
        return prefs.getStringSet(KEY_BLOCKED, emptySet())?.toSet() ?: emptySet()
    }

    fun setBlocked(packageName: String, blocked: Boolean) {
        val current = getBlockedPackages().toMutableSet()
        if (blocked) current.add(packageName) else current.remove(packageName)
        prefs.edit().putStringSet(KEY_BLOCKED, current).apply()
    }

    fun setAllBlocked(packages: Collection<String>, blocked: Boolean) {
        val current = if (blocked) packages.toSet() else emptySet()
        prefs.edit().putStringSet(KEY_BLOCKED, current).apply()
    }

    fun loadInstalledApps(includeSystem: Boolean = false): List<AppNetworkRule> {
        val pm = context.packageManager
        val blocked = getBlockedPackages()
        val selfPackage = context.packageName

        return pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.packageName != selfPackage }
            .filter { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                includeSystem || !isSystem
            }
            .map { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                AppNetworkRule(
                    packageName = info.packageName,
                    appName = label,
                    isSystemApp = isSystem,
                    isBlocked = blocked.contains(info.packageName)
                )
            }
            .sortedWith(compareByDescending<AppNetworkRule> { it.isBlocked }.thenBy { it.appName.lowercase() })
    }

    companion object {
        private const val KEY_BLOCKED = "blocked_packages"
    }
}

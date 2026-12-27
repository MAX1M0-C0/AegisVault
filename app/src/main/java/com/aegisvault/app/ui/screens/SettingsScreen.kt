package com.aegisvault.app.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.aegisvault.app.BuildConfig
import com.aegisvault.app.R
import com.aegisvault.app.core.security.AppPreferences

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    biometricAvailable: Boolean,
    amoledMode: Boolean,
    blockScreenshots: Boolean,
    onAmoledChanged: (Boolean) -> Unit,
    onBlockScreenshotsChanged: (Boolean) -> Unit,
    onLockNow: () -> Unit
) {
    var biometricEnabled by remember { mutableStateOf(prefs.biometricEnabled) }
    var currentLang by remember { mutableStateOf(prefs.languageTag) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                stringResource(R.string.settings_security),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.settings_biometric), modifier = Modifier.weight(1f))
                        Switch(
                            enabled = biometricAvailable,
                            checked = biometricEnabled && biometricAvailable,
                            onCheckedChange = {
                                biometricEnabled = it
                                prefs.biometricEnabled = it
                            }
                        )
                    }
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Screenshot, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.settings_block_screenshots), modifier = Modifier.weight(1f))
                        Switch(
                            checked = blockScreenshots,
                            onCheckedChange = {
                                prefs.blockScreenshots = it
                                onBlockScreenshotsChanged(it)
                            }
                        )
                    }
                    HorizontalDivider()
                    TextButton(onClick = onLockNow, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Lock, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_lock_now))
                    }
                }
            }
        }

        item {
            Text(
                stringResource(R.string.settings_appearance),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.settings_amoled), modifier = Modifier.weight(1f))
                        Switch(
                            checked = amoledMode,
                            onCheckedChange = {
                                prefs.amoledMode = it
                                onAmoledChanged(it)
                            }
                        )
                    }
                    HorizontalDivider()
                    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "" to R.string.lang_system,
                            "en" to R.string.lang_en,
                            "es" to R.string.lang_es
                        ).forEach { (tag, labelRes) ->
                            FilterChip(
                                selected = currentLang == tag,
                                onClick = {
                                    currentLang = tag
                                    prefs.languageTag = tag
                                    val localeList = if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList()
                                    else LocaleListCompat.forLanguageTags(tag)
                                    AppCompatDelegate.setApplicationLocales(localeList)
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.settings_privacy_info),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.settings_privacy_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

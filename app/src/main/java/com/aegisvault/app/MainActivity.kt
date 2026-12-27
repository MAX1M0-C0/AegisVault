package com.aegisvault.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.aegisvault.app.core.documents.DocumentsRepository
import com.aegisvault.app.core.firewall.FirewallRepository
import com.aegisvault.app.core.firewall.FirewallVpnService
import com.aegisvault.app.core.security.AppPreferences
import com.aegisvault.app.core.security.BiometricHelper
import com.aegisvault.app.core.totp.SecretsRepository
import com.aegisvault.app.core.vault.MetadataCleaner
import com.aegisvault.app.core.vault.VaultRepository
import com.aegisvault.app.ui.screens.*
import com.aegisvault.app.ui.theme.AegisVaultTheme

private enum class AppTab(val route: String, val labelRes: Int, val icon: ImageVector) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home),
    VAULT("vault", R.string.nav_vault, Icons.Rounded.Lock),
    TOTP("totp", R.string.nav_totp, Icons.Rounded.Key),
    DOCS("docs", R.string.nav_docs, Icons.Rounded.Badge),
    FIREWALL("firewall", R.string.nav_firewall, Icons.Rounded.VpnLock)
}

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: AppPreferences
    private var pausedAtMs: Long = 0L
    private var unlockedState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPreferences(this)
        applySecureFlag(prefs.blockScreenshots)

        // Handle incoming image from Android Share menu to strip metadata offline
        handleIncomingShareIntent(intent)

        val vaultRepo = VaultRepository(this)
        val secretsRepo = SecretsRepository(this)
        val docsRepo = DocumentsRepository(this)
        val firewallRepo = FirewallRepository(this)

        setContent {
            var amoledMode by remember { mutableStateOf(prefs.amoledMode) }
            var blockScreenshots by remember { mutableStateOf(prefs.blockScreenshots) }
            var isUnlocked by remember { unlockedState }
            var isPinConfigured by remember { mutableStateOf(prefs.isPinConfigured) }
            var currentTab by remember { mutableStateOf(AppTab.HOME) }
            var showSettings by remember { mutableStateOf(false) }
            var refreshTick by remember { mutableIntStateOf(0) }

            val biometricAvailable = remember { BiometricHelper.canAuthenticate(this) }
            val firewallRunning by FirewallVpnService.isRunning.collectAsState()

            AegisVaultTheme(amoledMode = amoledMode) {
                if (!isUnlocked) {
                    LockScreen(
                        isSetupMode = !isPinConfigured,
                        biometricAvailable = biometricAvailable && prefs.biometricEnabled,
                        onSetPin = { pin ->
                            prefs.setPin(pin)
                            isPinConfigured = true
                        },
                        onVerifyPin = { pin -> prefs.verifyPin(pin) },
                        onUnlocked = { isUnlocked = true },
                        onRequestBiometric = {
                            BiometricHelper.authenticate(
                                activity = this,
                                title = getString(R.string.biometric_prompt_title),
                                subtitle = getString(R.string.biometric_prompt_subtitle),
                                negativeButtonText = getString(R.string.biometric_cancel),
                                onSuccess = { isUnlocked = true },
                                onError = { msg ->
                                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    )
                } else {
                    val vaultCount = remember(refreshTick) { vaultRepo.listItems().size }
                    val totpAndNotesCount = remember(refreshTick) {
                        secretsRepo.listTotp().size + secretsRepo.listNotes().size
                    }
                    val docsList = remember(refreshTick) { docsRepo.listDocuments() }
                    val expiringSoonCount = remember(docsList) {
                        docsList.count { doc ->
                            val days = doc.daysUntilExpiry()
                            days != null && days <= 30
                        }
                    }
                    val blockedCount = remember(refreshTick) { firewallRepo.getBlockedPackages().size }

                    Scaffold(
                        topBar = {
                            @OptIn(ExperimentalMaterial3Api::class)
                            TopAppBar(
                                title = {
                                    Text(
                                        text = if (showSettings) stringResource(R.string.settings_title)
                                        else stringResource(
                                            when (currentTab) {
                                                AppTab.HOME -> R.string.app_name
                                                AppTab.VAULT -> R.string.vault_title
                                                AppTab.TOTP -> R.string.totp_title
                                                AppTab.DOCS -> R.string.docs_title
                                                AppTab.FIREWALL -> R.string.firewall_title
                                            }
                                        )
                                    )
                                },
                                navigationIcon = {
                                    if (showSettings) {
                                        IconButton(onClick = { showSettings = false }) {
                                            Icon(Icons.Rounded.ArrowBack, contentDescription = null)
                                        }
                                    }
                                },
                                actions = {
                                    if (!showSettings) {
                                        IconButton(onClick = { showSettings = true }) {
                                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.nav_settings))
                                        }
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!showSettings) {
                                NavigationBar {
                                    AppTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = null) },
                                            label = { Text(stringResource(tab.labelRes)) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Surface(modifier = Modifier.padding(innerPadding)) {
                            if (showSettings) {
                                SettingsScreen(
                                    prefs = prefs,
                                    biometricAvailable = biometricAvailable,
                                    amoledMode = amoledMode,
                                    blockScreenshots = blockScreenshots,
                                    onAmoledChanged = { amoledMode = it },
                                    onBlockScreenshotsChanged = {
                                        blockScreenshots = it
                                        applySecureFlag(it)
                                    },
                                    onLockNow = {
                                        showSettings = false
                                        isUnlocked = false
                                    }
                                )
                            } else {
                                when (currentTab) {
                                    AppTab.HOME -> DashboardScreen(
                                        vaultCount = vaultCount,
                                        totpAndNotesCount = totpAndNotesCount,
                                        documentsCount = docsList.size,
                                        expiringSoonCount = expiringSoonCount,
                                        firewallActive = firewallRunning,
                                        blockedAppsCount = blockedCount,
                                        onNavigateVault = { currentTab = AppTab.VAULT },
                                        onNavigateTotp = { currentTab = AppTab.TOTP },
                                        onNavigateDocs = { currentTab = AppTab.DOCS },
                                        onNavigateFirewall = { currentTab = AppTab.FIREWALL }
                                    )
                                    AppTab.VAULT -> VaultScreen(
                                        repository = vaultRepo,
                                        onDataChanged = { refreshTick++ }
                                    )
                                    AppTab.TOTP -> TotpScreen(
                                        repository = secretsRepo,
                                        onDataChanged = { refreshTick++ }
                                    )
                                    AppTab.DOCS -> DocumentsScreen(
                                        repository = docsRepo,
                                        onDataChanged = { refreshTick++ }
                                    )
                                    AppTab.FIREWALL -> FirewallScreen(
                                        repository = firewallRepo,
                                        onDataChanged = { refreshTick++ }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        pausedAtMs = System.currentTimeMillis()
    }

    override fun onResume() {
        super.onResume()
        if (pausedAtMs > 0L && prefs.isPinConfigured) {
            val elapsedSec = (System.currentTimeMillis() - pausedAtMs) / 1000L
            if (elapsedSec >= prefs.autoLockSeconds) {
                unlockedState.value = false
            }
        }
    }

    private fun applySecureFlag(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val type = intent.type ?: return
        if (!type.startsWith("image/")) return

        val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (uri == null) return

        val result = MetadataCleaner.cleanUriToCache(this, uri, "cleaned_${System.currentTimeMillis()}") ?: return
        val (file, report) = result
        Toast.makeText(
            this,
            getString(R.string.share_cleaned_result, report.detectedTags.size),
            Toast.LENGTH_LONG
        ).show()

        val shareUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val outIntent = Intent(Intent.ACTION_SEND).apply {
            this.type = if (file.extension == "png") "image/png" else "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(outIntent, null))
    }
}

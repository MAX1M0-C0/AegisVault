package com.aegisvault.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aegisvault.app.R
import com.aegisvault.app.ui.theme.AccentAmber
import com.aegisvault.app.ui.theme.AccentGreen

@Composable
fun DashboardScreen(
    vaultCount: Int,
    totpAndNotesCount: Int,
    documentsCount: Int,
    expiringSoonCount: Int,
    firewallActive: Boolean,
    blockedAppsCount: Int,
    onNavigateVault: () -> Unit,
    onNavigateTotp: () -> Unit,
    onNavigateDocs: () -> Unit,
    onNavigateFirewall: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.zero_network_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.dashboard_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        if (expiringSoonCount > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AccentAmber.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onNavigateDocs
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = AccentAmber
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.alert_expiring_soon, expiringSoonCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = stringResource(R.string.stat_vault_files),
                    value = vaultCount.toString(),
                    icon = Icons.Rounded.Lock,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateVault
                )
                StatCard(
                    title = stringResource(R.string.stat_totp_codes),
                    value = totpAndNotesCount.toString(),
                    icon = Icons.Rounded.Key,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateTotp
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = stringResource(R.string.stat_documents),
                    value = documentsCount.toString(),
                    icon = Icons.Rounded.Badge,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateDocs
                )
                StatCard(
                    title = stringResource(R.string.stat_firewall),
                    value = if (firewallActive) stringResource(R.string.status_active) else stringResource(R.string.status_inactive),
                    subtitle = stringResource(R.string.status_blocked_apps, blockedAppsCount),
                    icon = Icons.Rounded.VpnLock,
                    highlight = firewallActive,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateFirewall
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.quick_actions),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionRow(
                    icon = Icons.Rounded.CleaningServices,
                    label = stringResource(R.string.action_clean_image),
                    onClick = onNavigateVault
                )
                QuickActionRow(
                    icon = Icons.Rounded.QrCode2,
                    label = stringResource(R.string.action_add_totp),
                    onClick = onNavigateTotp
                )
                QuickActionRow(
                    icon = Icons.Rounded.AddCard,
                    label = stringResource(R.string.action_add_doc),
                    onClick = onNavigateDocs
                )
                QuickActionRow(
                    icon = Icons.Rounded.Security,
                    label = stringResource(R.string.action_toggle_firewall),
                    onClick = onNavigateFirewall
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlight) AccentGreen else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

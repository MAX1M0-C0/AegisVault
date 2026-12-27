package com.aegisvault.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aegisvault.app.R
import com.aegisvault.app.core.totp.SecretNote
import com.aegisvault.app.core.totp.SecretsRepository
import com.aegisvault.app.core.totp.TotpEntry
import com.aegisvault.app.core.totp.TotpGenerator
import kotlinx.coroutines.delay

@Composable
fun TotpScreen(
    repository: SecretsRepository,
    onDataChanged: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var totpList by remember { mutableStateOf(repository.listTotp()) }
    var notesList by remember { mutableStateOf(repository.listNotes()) }
    var showAddTotp by remember { mutableStateOf(false) }
    var showAddNote by remember { mutableStateOf(false) }
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowSeconds = System.currentTimeMillis() / 1000L
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.totp_tab_codes)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.totp_tab_notes)) }
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (selectedTab == 0) {
                if (totpList.isEmpty()) {
                    EmptyCentered(Icons.Rounded.Key, stringResource(R.string.totp_empty))
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(totpList, key = { it.id }) { entry ->
                            TotpCard(
                                entry = entry,
                                nowSeconds = nowSeconds,
                                onCopy = { code ->
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("2FA", code))
                                    Toast.makeText(context, R.string.totp_copied, Toast.LENGTH_SHORT).show()
                                },
                                onDelete = {
                                    repository.deleteTotp(entry.id)
                                    totpList = repository.listTotp()
                                    onDataChanged()
                                }
                            )
                        }
                    }
                }
            } else {
                if (notesList.isEmpty()) {
                    EmptyCentered(Icons.Rounded.Description, stringResource(R.string.notes_empty))
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(notesList, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                onDelete = {
                                    repository.deleteNote(note.id)
                                    notesList = repository.listNotes()
                                    onDataChanged()
                                }
                            )
                        }
                    }
                }
            }

            ExtendedFloatingActionButton(
                onClick = { if (selectedTab == 0) showAddTotp = true else showAddNote = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(if (selectedTab == 0) R.string.totp_add else R.string.totp_add_note)) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            )
        }
    }

    if (showAddTotp) {
        AddTotpDialog(
            onDismiss = { showAddTotp = false },
            onSave = { issuer, account, secret, digits, period, algo ->
                repository.addTotp(issuer, account, secret, digits, period, algo)
                totpList = repository.listTotp()
                showAddTotp = false
                onDataChanged()
            }
        )
    }

    if (showAddNote) {
        AddNoteDialog(
            onDismiss = { showAddNote = false },
            onSave = { title, content, isRecovery ->
                repository.addNote(title, content, isRecovery)
                notesList = repository.listNotes()
                showAddNote = false
                onDataChanged()
            }
        )
    }
}

@Composable
private fun TotpCard(
    entry: TotpEntry,
    nowSeconds: Long,
    onCopy: (String) -> Unit,
    onDelete: () -> Unit
) {
    val code = TotpGenerator.generateCode(
        base32Secret = entry.secret,
        digits = entry.digits,
        periodSeconds = entry.period,
        algorithm = entry.algorithm,
        timeSeconds = nowSeconds
    )
    val remaining = TotpGenerator.secondsRemaining(entry.period, nowSeconds)
    val formatted = if (code.length == 6) "${code.take(3)} ${code.takeLast(3)}" else code
    val progress = remaining.toFloat() / entry.period.coerceAtLeast(1).toFloat()

    ElevatedCard(
        onClick = { onCopy(code) },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.issuer, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (entry.account.isNotBlank()) {
                        Text(entry.account, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = { onCopy(code) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.headlineLarge,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text("${remaining}s", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun NoteCard(note: SecretNote, onDelete: () -> Unit) {
    var revealed by remember { mutableStateOf(false) }
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (note.isRecoveryCode) {
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            stringResource(R.string.note_recovery_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(onClick = { revealed = !revealed }) {
                    Icon(if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (revealed) note.content else "••••••••••••••••••••",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddTotpDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, Int, String) -> Unit
) {
    var issuer by remember { mutableStateOf("") }
    var account by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.totp_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = secret,
                    onValueChange = {
                        secret = it
                        error = false
                    },
                    label = { Text(stringResource(R.string.totp_secret)) },
                    isError = error,
                    supportingText = if (error) ({ Text(stringResource(R.string.totp_invalid_secret)) }) else null,
                    singleLine = true
                )
                OutlinedTextField(
                    value = issuer,
                    onValueChange = { issuer = it },
                    label = { Text(stringResource(R.string.totp_issuer)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text(stringResource(R.string.totp_account)) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = TotpGenerator.parseOtpAuthUri(secret)
                if (parsed != null) {
                    onSave(
                        issuer.ifBlank { parsed.issuer },
                        account.ifBlank { parsed.account },
                        parsed.secret,
                        parsed.digits,
                        parsed.period,
                        parsed.algorithm
                    )
                } else if (TotpGenerator.isValidBase32(secret)) {
                    onSave(issuer.ifBlank { "Account" }, account, secret.uppercase(), 6, 30, "SHA1")
                } else {
                    error = true
                }
            }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun AddNoteDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var isRecovery by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.totp_add_note)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.note_title)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.note_content)) },
                    minLines = 3
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isRecovery, onCheckedChange = { isRecovery = it })
                    Text(stringResource(R.string.note_recovery_toggle))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && content.isNotBlank(),
                onClick = { onSave(title, content, isRecovery) }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
internal fun EmptyCentered(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

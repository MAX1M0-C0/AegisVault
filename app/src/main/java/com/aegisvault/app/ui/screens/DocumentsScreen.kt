package com.aegisvault.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aegisvault.app.R
import com.aegisvault.app.core.documents.DocumentCategory
import com.aegisvault.app.core.documents.DocumentsRepository
import com.aegisvault.app.core.documents.IdentityDocument
import com.aegisvault.app.core.documents.WatermarkHelper
import com.aegisvault.app.ui.theme.AccentAmber
import com.aegisvault.app.ui.theme.AccentRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
fun DocumentsScreen(
    repository: DocumentsRepository,
    onDataChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var docs by remember { mutableStateOf(repository.listDocuments()) }
    var showAddDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (docs.isEmpty()) {
            EmptyCentered(Icons.Rounded.Badge, stringResource(R.string.docs_empty))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(docs, key = { it.id }) { doc ->
                    DocumentCard(
                        doc = doc,
                        onShareWatermarked = {
                            scope.launch {
                                val watermark = context.getString(R.string.doc_watermark_text)
                                val file = withContext(Dispatchers.IO) {
                                    val raw = repository.readImageBytes(doc.id) ?: return@withContext null
                                    WatermarkHelper.createWatermarkedShareFile(context, raw, watermark)
                                }
                                if (file != null) {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/jpeg"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, null))
                                }
                            }
                        },
                        onDelete = {
                            repository.deleteDocument(doc.id)
                            docs = repository.listDocuments()
                            onDataChanged()
                        }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddDialog = true },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.docs_add)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showAddDialog) {
        AddDocumentDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, category, number, holder, expiry, notes, imageUri ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        repository.addDocument(title, category, number, holder, expiry, notes, imageUri)
                    }
                    docs = repository.listDocuments()
                    showAddDialog = false
                    onDataChanged()
                }
            }
        )
    }
}

@Composable
private fun DocumentCard(
    doc: IdentityDocument,
    onShareWatermarked: () -> Unit,
    onDelete: () -> Unit
) {
    val daysLeft = doc.daysUntilExpiry()
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = categoryLabel(doc.category),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                }
            }

            if (doc.number.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(doc.number, style = MaterialTheme.typography.bodyMedium)
            }
            if (doc.holderName.isNotBlank()) {
                Text(doc.holderName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (daysLeft != null) {
                Spacer(Modifier.height(8.dp))
                val (color, text) = when {
                    daysLeft < 0 -> AccentRed to stringResource(R.string.doc_expired, abs(daysLeft).toInt())
                    daysLeft <= 30 -> AccentAmber to stringResource(R.string.doc_expires_in, daysLeft.toInt())
                    else -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.doc_expires_in, daysLeft.toInt())
                }
                Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
            }

            if (doc.hasImage) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onShareWatermarked) {
                    Icon(Icons.Rounded.BrandingWatermark, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.doc_share_watermarked))
                }
            }
        }
    }
}

@Composable
private fun AddDocumentDialog(
    onDismiss: () -> Unit,
    onSave: (String, DocumentCategory, String, String, String, String, Uri?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(DocumentCategory.ID_CARD) }
    var number by remember { mutableStateOf("") }
    var holder by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) imageUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.docs_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DocumentCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(categoryLabel(cat)) }
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.doc_field_title)) }, singleLine = true)
                OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text(stringResource(R.string.doc_field_number)) }, singleLine = true)
                OutlinedTextField(value = holder, onValueChange = { holder = it }, label = { Text(stringResource(R.string.doc_field_holder)) }, singleLine = true)
                OutlinedTextField(value = expiry, onValueChange = { expiry = it }, label = { Text(stringResource(R.string.doc_field_expiry)) }, placeholder = { Text("2028-06-30") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(stringResource(R.string.doc_field_notes)) }, singleLine = true)
                OutlinedButton(onClick = { imagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(if (imageUri != null) Icons.Rounded.CheckCircle else Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (imageUri != null) R.string.doc_image_attached else R.string.doc_attach_image))
                }
            }
        },
        confirmButton = {
            Button(enabled = title.isNotBlank(), onClick = { onSave(title, category, number, holder, expiry, notes, imageUri) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun categoryLabel(category: DocumentCategory): String {
    return when (category) {
        DocumentCategory.ID_CARD -> stringResource(R.string.doc_cat_id)
        DocumentCategory.PASSPORT -> stringResource(R.string.doc_cat_passport)
        DocumentCategory.CARD -> stringResource(R.string.doc_cat_card)
        DocumentCategory.INSURANCE -> stringResource(R.string.doc_cat_insurance)
        DocumentCategory.OTHER -> stringResource(R.string.doc_cat_other)
    }
}

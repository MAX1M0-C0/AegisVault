package com.aegisvault.app.core.vault

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.aegisvault.app.core.security.CryptoManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class VaultItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val metadataStripped: Boolean,
    val tagsRemoved: Int
)

class VaultRepository(private val context: Context) {
    private val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
    private val indexFile = File(vaultDir, "index.enc")

    fun listItems(): List<VaultItem> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val json = CryptoManager.decrypt(indexFile.readBytes()).toString(Charsets.UTF_8)
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                VaultItem(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    mimeType = obj.getString("mimeType"),
                    sizeBytes = obj.getLong("sizeBytes"),
                    createdAt = obj.getLong("createdAt"),
                    metadataStripped = obj.optBoolean("metadataStripped", false),
                    tagsRemoved = obj.optInt("tagsRemoved", 0)
                )
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun importFromUri(uri: Uri, stripMetadata: Boolean): Result<VaultItem> = runCatching {
        val resolver = context.contentResolver
        val raw = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read file")
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val displayName = queryDisplayName(uri) ?: "file_${System.currentTimeMillis()}"

        val isImage = mime.startsWith("image/")
        var tagsRemoved = 0
        val payload: ByteArray
        val stripped: Boolean
        if (stripMetadata && isImage) {
            val (cleaned, report) = MetadataCleaner.stripImageMetadata(
                raw,
                isPng = mime.contains("png", ignoreCase = true)
            )
            payload = cleaned
            tagsRemoved = report.detectedTags.size
            stripped = true
        } else {
            payload = raw
            stripped = false
        }

        val id = UUID.randomUUID().toString()
        val encrypted = CryptoManager.encrypt(payload)
        File(vaultDir, "$id.enc").writeBytes(encrypted)

        val item = VaultItem(
            id = id,
            name = displayName,
            mimeType = mime,
            sizeBytes = payload.size.toLong(),
            createdAt = System.currentTimeMillis(),
            metadataStripped = stripped,
            tagsRemoved = tagsRemoved
        )
        saveIndex(listItems() + item)
        item
    }

    fun readDecrypted(id: String): ByteArray? {
        val file = File(vaultDir, "$id.enc")
        if (!file.exists()) return null
        return runCatching { CryptoManager.decrypt(file.readBytes()) }.getOrNull()
    }

    fun exportToShareCache(item: VaultItem): File? {
        val bytes = readDecrypted(item.id) ?: return null
        val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val safeName = item.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val out = File(shareDir, safeName)
        out.writeBytes(bytes)
        return out
    }

    fun deleteItem(id: String) {
        File(vaultDir, "$id.enc").delete()
        saveIndex(listItems().filterNot { it.id == id })
    }

    private fun saveIndex(items: List<VaultItem>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("mimeType", item.mimeType)
                    put("sizeBytes", item.sizeBytes)
                    put("createdAt", item.createdAt)
                    put("metadataStripped", item.metadataStripped)
                    put("tagsRemoved", item.tagsRemoved)
                }
            )
        }
        val encrypted = CryptoManager.encrypt(arr.toString().toByteArray(Charsets.UTF_8))
        indexFile.writeBytes(encrypted)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }
}

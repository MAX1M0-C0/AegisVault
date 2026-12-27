package com.aegisvault.app.core.documents

import android.content.Context
import android.net.Uri
import com.aegisvault.app.core.security.CryptoManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class DocumentCategory(val key: String) {
    ID_CARD("id"),
    PASSPORT("passport"),
    CARD("card"),
    INSURANCE("insurance"),
    OTHER("other")
}

data class IdentityDocument(
    val id: String,
    val title: String,
    val category: DocumentCategory,
    val number: String,
    val holderName: String,
    val expiryDate: String, // YYYY-MM-DD or empty
    val notes: String,
    val hasImage: Boolean,
    val createdAt: Long
) {
    fun daysUntilExpiry(): Long? {
        if (expiryDate.isBlank()) return null
        return runCatching {
            val target = LocalDate.parse(expiryDate, DateTimeFormatter.ISO_LOCAL_DATE)
            ChronoUnit.DAYS.between(LocalDate.now(), target)
        }.getOrNull()
    }
}

class DocumentsRepository(private val context: Context) {
    private val dir = File(context.filesDir, "documents").apply { mkdirs() }
    private val indexFile = File(dir, "docs.enc")

    fun listDocuments(): List<IdentityDocument> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val json = CryptoManager.decrypt(indexFile.readBytes()).toString(Charsets.UTF_8)
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val catKey = obj.optString("category", "other")
                val category = DocumentCategory.entries.firstOrNull { it.key == catKey } ?: DocumentCategory.OTHER
                IdentityDocument(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    category = category,
                    number = obj.optString("number", ""),
                    holderName = obj.optString("holderName", ""),
                    expiryDate = obj.optString("expiryDate", ""),
                    notes = obj.optString("notes", ""),
                    hasImage = obj.optBoolean("hasImage", false),
                    createdAt = obj.optLong("createdAt", 0L)
                )
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun addDocument(
        title: String,
        category: DocumentCategory,
        number: String,
        holderName: String,
        expiryDate: String,
        notes: String,
        imageUri: Uri?
    ): IdentityDocument {
        val id = UUID.randomUUID().toString()
        var hasImage = false
        if (imageUri != null) {
            val bytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                File(dir, "$id.img.enc").writeBytes(CryptoManager.encrypt(bytes))
                hasImage = true
            }
        }
        val doc = IdentityDocument(
            id = id,
            title = title.trim(),
            category = category,
            number = number.trim(),
            holderName = holderName.trim(),
            expiryDate = expiryDate.trim(),
            notes = notes.trim(),
            hasImage = hasImage,
            createdAt = System.currentTimeMillis()
        )
        saveIndex(listDocuments() + doc)
        return doc
    }

    fun readImageBytes(id: String): ByteArray? {
        val file = File(dir, "$id.img.enc")
        if (!file.exists()) return null
        return runCatching { CryptoManager.decrypt(file.readBytes()) }.getOrNull()
    }

    fun deleteDocument(id: String) {
        File(dir, "$id.img.enc").delete()
        saveIndex(listDocuments().filterNot { it.id == id })
    }

    private fun saveIndex(docs: List<IdentityDocument>) {
        val arr = JSONArray()
        for (d in docs) {
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("title", d.title)
                    put("category", d.category.key)
                    put("number", d.number)
                    put("holderName", d.holderName)
                    put("expiryDate", d.expiryDate)
                    put("notes", d.notes)
                    put("hasImage", d.hasImage)
                    put("createdAt", d.createdAt)
                }
            )
        }
        indexFile.writeBytes(CryptoManager.encrypt(arr.toString().toByteArray(Charsets.UTF_8)))
    }
}

package com.aegisvault.app.core.totp

import android.content.Context
import com.aegisvault.app.core.security.CryptoManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class TotpEntry(
    val id: String,
    val issuer: String,
    val account: String,
    val secret: String,
    val digits: Int = 6,
    val period: Int = 30,
    val algorithm: String = "SHA1"
)

data class SecretNote(
    val id: String,
    val title: String,
    val content: String,
    val isRecoveryCode: Boolean,
    val updatedAt: Long
)

class SecretsRepository(context: Context) {
    private val dir = File(context.filesDir, "secrets").apply { mkdirs() }
    private val totpFile = File(dir, "totp.enc")
    private val notesFile = File(dir, "notes.enc")

    fun listTotp(): List<TotpEntry> {
        if (!totpFile.exists()) return emptyList()
        return runCatching {
            val json = CryptoManager.decrypt(totpFile.readBytes()).toString(Charsets.UTF_8)
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                TotpEntry(
                    id = obj.getString("id"),
                    issuer = obj.getString("issuer"),
                    account = obj.optString("account", ""),
                    secret = obj.getString("secret"),
                    digits = obj.optInt("digits", 6),
                    period = obj.optInt("period", 30),
                    algorithm = obj.optString("algorithm", "SHA1")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun addTotp(issuer: String, account: String, secret: String, digits: Int = 6, period: Int = 30, algorithm: String = "SHA1") {
        val entry = TotpEntry(
            id = UUID.randomUUID().toString(),
            issuer = issuer.trim(),
            account = account.trim(),
            secret = secret.uppercase().replace(" ", ""),
            digits = digits,
            period = period,
            algorithm = algorithm
        )
        saveTotp(listTotp() + entry)
    }

    fun deleteTotp(id: String) {
        saveTotp(listTotp().filterNot { it.id == id })
    }

    fun listNotes(): List<SecretNote> {
        if (!notesFile.exists()) return emptyList()
        return runCatching {
            val json = CryptoManager.decrypt(notesFile.readBytes()).toString(Charsets.UTF_8)
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SecretNote(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    content = obj.getString("content"),
                    isRecoveryCode = obj.optBoolean("isRecoveryCode", false),
                    updatedAt = obj.optLong("updatedAt", 0L)
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun addNote(title: String, content: String, isRecoveryCode: Boolean) {
        val note = SecretNote(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            content = content,
            isRecoveryCode = isRecoveryCode,
            updatedAt = System.currentTimeMillis()
        )
        saveNotes(listNotes() + note)
    }

    fun deleteNote(id: String) {
        saveNotes(listNotes().filterNot { it.id == id })
    }

    private fun saveTotp(entries: List<TotpEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("issuer", e.issuer)
                    put("account", e.account)
                    put("secret", e.secret)
                    put("digits", e.digits)
                    put("period", e.period)
                    put("algorithm", e.algorithm)
                }
            )
        }
        totpFile.writeBytes(CryptoManager.encrypt(arr.toString().toByteArray(Charsets.UTF_8)))
    }

    private fun saveNotes(notes: List<SecretNote>) {
        val arr = JSONArray()
        for (n in notes) {
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("content", n.content)
                    put("isRecoveryCode", n.isRecoveryCode)
                    put("updatedAt", n.updatedAt)
                }
            )
        }
        notesFile.writeBytes(CryptoManager.encrypt(arr.toString().toByteArray(Charsets.UTF_8)))
    }
}

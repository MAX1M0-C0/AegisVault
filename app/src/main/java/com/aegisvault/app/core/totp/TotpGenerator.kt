package com.aegisvault.app.core.totp

import android.net.Uri
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class ParsedOtpAuth(
    val issuer: String,
    val account: String,
    val secret: String,
    val digits: Int = 6,
    val period: Int = 30,
    val algorithm: String = "SHA1"
)

/**
 * Pure-Kotlin RFC 6238 TOTP generator supporting Base32 secrets,
 * HMAC-SHA1 / SHA256 / SHA512, and otpauth:// URI parsing.
 */
object TotpGenerator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun generateCode(
        base32Secret: String,
        digits: Int = 6,
        periodSeconds: Int = 30,
        algorithm: String = "SHA1",
        timeSeconds: Long = System.currentTimeMillis() / 1000L
    ): String {
        val key = decodeBase32(base32Secret)
        if (key.isEmpty()) return "------"

        val counter = timeSeconds / periodSeconds.coerceAtLeast(1)
        val data = ByteBuffer.allocate(8).putLong(counter).array()

        val macAlgo = when (algorithm.uppercase()) {
            "SHA256" -> "HmacSHA256"
            "SHA512" -> "HmacSHA512"
            else -> "HmacSHA1"
        }

        val mac = Mac.getInstance(macAlgo)
        mac.init(SecretKeySpec(key, macAlgo))
        val hash = mac.doFinal(data)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary =
            ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)

        val safeDigits = digits.coerceIn(6, 8)
        val mod = 10.0.pow(safeDigits).toInt()
        val otp = binary % mod
        return otp.toString().padStart(safeDigits, '0')
    }

    fun secondsRemaining(periodSeconds: Int = 30, timeSeconds: Long = System.currentTimeMillis() / 1000L): Int {
        val p = periodSeconds.coerceAtLeast(1)
        return p - (timeSeconds % p).toInt()
    }

    fun parseOtpAuthUri(rawUri: String): ParsedOtpAuth? {
        return runCatching {
            val uri = Uri.parse(rawUri.trim())
            if (uri.scheme != "otpauth" || uri.host?.lowercase() != "totp") return null
            val secret = uri.getQueryParameter("secret")?.trim()?.uppercase() ?: return null
            val pathLabel = uri.path?.removePrefix("/").orEmpty()
            val parts = pathLabel.split(":", limit = 2)
            val issuerFromLabel = if (parts.size == 2) parts[0].trim() else ""
            val account = if (parts.size == 2) parts[1].trim() else pathLabel.trim()
            val issuer = uri.getQueryParameter("issuer")?.trim().orEmpty().ifEmpty { issuerFromLabel }
            val digits = uri.getQueryParameter("digits")?.toIntOrNull() ?: 6
            val period = uri.getQueryParameter("period")?.toIntOrNull() ?: 30
            val algorithm = uri.getQueryParameter("algorithm")?.uppercase() ?: "SHA1"
            ParsedOtpAuth(
                issuer = issuer.ifEmpty { "Account" },
                account = account,
                secret = secret,
                digits = digits.coerceIn(6, 8),
                period = period.coerceIn(15, 120),
                algorithm = algorithm
            )
        }.getOrNull()
    }

    fun isValidBase32(input: String): Boolean {
        val clean = input.uppercase().replace(" ", "").replace("-", "").trimEnd('=')
        return clean.isNotEmpty() && clean.all { it in BASE32_ALPHABET }
    }

    private fun decodeBase32(input: String): ByteArray {
        val clean = input.uppercase().replace(" ", "").replace("-", "").trimEnd('=')
        if (clean.isEmpty()) return ByteArray(0)

        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        for (c in clean) {
            val value = BASE32_ALPHABET.indexOf(c)
            if (value < 0) return ByteArray(0)
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}

package com.aegisvault.app.core.vault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

data class MetadataReport(
    val detectedTags: List<String>,
    val hasGps: Boolean,
    val originalBytes: Int,
    val cleanedBytes: Int
)

object MetadataCleaner {
    private val SENSITIVE_TAGS = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
        ExifInterface.TAG_USER_COMMENT,
        ExifInterface.TAG_BODY_SERIAL_NUMBER,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL
    )

    fun inspectBytes(bytes: ByteArray): Pair<List<String>, Boolean> {
        val found = mutableListOf<String>()
        var hasGps = false
        runCatching {
            val exif = ExifInterface(ByteArrayInputStream(bytes))
            for (tag in SENSITIVE_TAGS) {
                val value = exif.getAttribute(tag)
                if (!value.isNullOrBlank()) {
                    found.add(tag)
                    if (tag.startsWith("GPS")) hasGps = true
                }
            }
        }
        return found to hasGps
    }

    /**
     * Strips all EXIF, GPS, XMP, and camera metadata by decoding pixel data,
     * applying proper orientation, and re-encoding cleanly.
     */
    fun stripImageMetadata(bytes: ByteArray, isPng: Boolean = false): Pair<ByteArray, MetadataReport> {
        val (detected, hasGps) = inspectBytes(bytes)
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return bytes to MetadataReport(detected, hasGps, bytes.size, bytes.size)

        val oriented = rotateIfNeeded(decoded, orientation)
        val out = ByteArrayOutputStream()
        val format = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val quality = if (isPng) 100 else 92
        oriented.compress(format, quality, out)
        val cleaned = out.toByteArray()

        if (oriented !== decoded) oriented.recycle()
        decoded.recycle()

        return cleaned to MetadataReport(
            detectedTags = detected,
            hasGps = hasGps,
            originalBytes = bytes.size,
            cleanedBytes = cleaned.size
        )
    }

    fun cleanUriToCache(context: Context, uri: Uri, outputName: String): Pair<File, MetadataReport>? {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val mime = context.contentResolver.getType(uri).orEmpty()
        val isPng = mime.contains("png", ignoreCase = true)
        val (cleaned, report) = stripImageMetadata(raw, isPng)
        val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val ext = if (isPng) "png" else "jpg"
        val outFile = File(shareDir, "$outputName.$ext")
        outFile.writeBytes(cleaned)
        return outFile to report
    }

    private fun rotateIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}

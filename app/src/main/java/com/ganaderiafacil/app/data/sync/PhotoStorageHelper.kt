package com.ganaderiafacil.app.data.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PhotoStorageHelper {
    private const val PHOTO_DIR = "animal_photos"
    private const val MAX_DIMENSION_PX = 1280
    private const val JPEG_QUALITY = 76

    fun createPhotoFile(context: Context, prefix: String = "ANM"): File {
        val dir = File(context.filesDir, PHOTO_DIR).apply { if (!exists()) mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return File(dir, "${prefix}_${stamp}.jpg")
    }

    /**
     * Compresses and downscales an animal photo to keep mobile uploads fast on rural connections,
     * returning a Base64-encoded JPEG string ready for Google Drive upload via Apps Script.
     */
    fun encodeCompressedBase64(localPath: String): String? {
        val file = File(localPath)
        if (!file.exists() || file.length() == 0L) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > MAX_DIMENSION_PX * 2 ||
            (bounds.outHeight / sampleSize) > MAX_DIMENSION_PX * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

        val maxSide = maxOf(decoded.width, decoded.height)
        val finalBitmap = if (maxSide > MAX_DIMENSION_PX) {
            val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        finalBitmap.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}

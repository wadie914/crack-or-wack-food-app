package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "ExifScrubber"

object ExifScrubber {

    private val SENSITIVE_EXIF_TAGS = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_USER_COMMENT
    )

    suspend fun scrubAndCopyUri(context: Context, sourceUri: Uri, prefix: String = "dish"): File? =
        withContext(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
                val bitmap = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
                saveScrubbedBitmap(context, bitmap, prefix)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to scrub EXIF from URI", e)
                null
            }
        }

    suspend fun saveScrubbedBitmap(context: Context, bitmap: Bitmap, prefix: String = "dish"): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "dish_media").apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${UUID.randomUUID().toString().take(8)}.jpg")
            val scaled = scaleBitmap(bitmap, maxSide = 1280)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            scrubFileInPlace(outFile)
            outFile
        }

    fun scrubFileInPlace(file: File) {
        try {
            val exif = ExifInterface(file.absolutePath)
            for (tag in SENSITIVE_EXIF_TAGS) {
                exif.setAttribute(tag, null)
            }
            exif.saveAttributes()
        } catch (e: Exception) {
            Log.w(TAG, "EXIF scrub warning: ${e.message}")
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxSide: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxSide && h <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}

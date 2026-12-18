package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

private const val TAG = "ExifScrubber"
private const val MAX_PHOTO_SIDE = 1280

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

    /**
     * Creates a FileProvider-backed temp JPEG capture target inside filesDir/dish_media
     * for ActivityResultContracts.TakePicture().
     */
    fun createTempCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val dir = File(context.filesDir, "dish_media").apply { mkdirs() }
        val tempFile = File(dir, "raw_capture_${UUID.randomUUID().toString().take(8)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    /**
     * Safely decodes any Gallery/Photo Picker URI (including Samsung 12MP-200MP HEIC/JPEG/PNG/WebP),
     * applies EXIF rotation, downscales to MAX_PHOTO_SIDE, and strips all GPS/EXIF metadata.
     */
    suspend fun scrubAndCopyUri(context: Context, sourceUri: Uri, prefix: String = "dish"): File? =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeUriSafely(context, sourceUri) ?: return@withContext null
                saveScrubbedBitmap(context, bitmap, prefix)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to scrub EXIF from URI: $sourceUri", e)
                null
            }
        }

    /**
     * Processes a camera photo file captured via TakePicture() or CameraX, fixes EXIF rotation,
     * downscales, scrubs GPS/EXIF tags, and deletes the temporary raw capture file.
     */
    suspend fun scrubCameraFile(
        context: Context,
        tempFile: File,
        prefix: String = "dish",
        maxSide: Int = MAX_PHOTO_SIDE
    ): File? =
        withContext(Dispatchers.IO) {
            try {
                if (!tempFile.exists() || tempFile.length() == 0L) {
                    tempFile.delete()
                    return@withContext null
                }
                val bitmap = decodeFileSafely(tempFile, maxSide) ?: return@withContext null
                val outFile = saveScrubbedBitmap(context, bitmap, prefix, maxSide)
                runCatching { tempFile.delete() }
                outFile
            } catch (e: Exception) {
                Log.e(TAG, "Failed to scrub camera capture file", e)
                runCatching { tempFile.delete() }
                null
            }
        }

    suspend fun saveScrubbedBitmap(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "dish",
        maxSide: Int = MAX_PHOTO_SIDE
    ): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "dish_media").apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${UUID.randomUUID().toString().take(8)}.jpg")
            val scaled = scaleBitmap(bitmap, maxSide = maxSide)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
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
            exif.setAttribute(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL.toString()
            )
            exif.saveAttributes()
        } catch (e: Exception) {
            Log.w(TAG, "EXIF scrub warning: ${e.message}")
        }
    }

    private fun decodeUriSafely(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (w > MAX_PHOTO_SIDE || h > MAX_PHOTO_SIDE) {
                        val ratio = MAX_PHOTO_SIDE.toFloat() / maxOf(w, h).toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "ImageDecoder failed for URI, falling back to BitmapFactory: ${err.message}")
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_PHOTO_SIDE)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        return applyExifOrientation(raw, orientation)
    }

    private fun decodeFileSafely(file: File, maxSide: Int = MAX_PHOTO_SIDE): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(file)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxSide || h > maxSide) {
                        val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "ImageDecoder failed for file, falling back to BitmapFactory: ${err.message}")
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        return applyExifOrientation(raw, orientation)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxSide: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sampleSize = 1
        while ((width / sampleSize) > maxSide * 2 || (height / sampleSize) > maxSide * 2) {
            sampleSize *= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun scaleBitmap(bitmap: Bitmap, maxSide: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxSide && h <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).roundToInt().coerceAtLeast(1),
            (h * ratio).roundToInt().coerceAtLeast(1),
            true
        )
    }
}

package com.example.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.DishMediaResolver
import com.example.data.model.GranularScores
import com.example.data.model.VerdictType
import com.example.data.model.formatScore
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val TAG = "VerdictShareCard"

data class VerdictCardPayload(
    val dishId: String,
    val dishName: String,
    val restaurantName: String,
    val neighborhood: String,
    val coverPhotoRef: String,
    val verdict: VerdictType,
    val compositeScore: Double,
    val granularScores: GranularScores,
    val tags: List<String>,
    val reviewerLabel: String
)

object VerdictShareCardRenderer {

    suspend fun renderToCacheFile(context: Context, payload: VerdictCardPayload): File =
        withContext(Dispatchers.IO) {
            val width = 1080
            val height = 1920
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val accentInt = when (payload.verdict) {
                VerdictType.CRACK -> Color.parseColor("#B8FF3B")
                VerdictType.MID -> Color.parseColor("#FF9F1C")
                VerdictType.WACK -> Color.parseColor("#FF4D6D")
            }
            val onAccentInt = when (payload.verdict) {
                VerdictType.WACK -> Color.parseColor("#F8F7FC")
                else -> Color.parseColor("#14111D")
            }

            // 1. Charred Ube background with subtle radial neon glow
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(
                        Color.parseColor("#14111D"),
                        Color.parseColor("#1F1B2E"),
                        Color.parseColor("#0E0B16")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            // Outer neon frame
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 8f
                color = accentInt
                alpha = 180
            }
            canvas.drawRoundRect(RectF(36f, 36f, width - 36f, height - 36f), 48f, 48f, borderPaint)

            // 2. Top Brand Header with "The Flavor Split" logo
            val logoBmp = BitmapFactory.decodeResource(context.resources, R.drawable.ic_crack_or_wack_logo)
            if (logoBmp != null) {
                val logoDst = RectF(80f, 84f, 208f, 212f)
                canvas.drawBitmap(logoBmp, null, logoDst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8F7FC")
                textSize = 54f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("CRACK OR WACK", 236f, 148f, brandPaint)

            val subBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A5A0B8")
                textSize = 30f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText("Rated by ${payload.reviewerLabel}", 236f, 194f, subBrandPaint)

            // 3. Dish Photo Card
            val photoRect = RectF(80f, 260f, width - 80f, 1020f)
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F1B2E")
            }
            canvas.drawRoundRect(photoRect, 40f, 40f, cardBgPaint)

            val dishBmp = loadDishBitmap(context, payload.coverPhotoRef)
            if (dishBmp != null) {
                canvas.save()
                val clipPath = android.graphics.Path().apply {
                    addRoundRect(photoRect, 40f, 40f, android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
                drawCenterCrop(canvas, dishBmp, photoRect)
                // Dark bottom vignette for pill legibility
                val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, photoRect.bottom - 260f, 0f, photoRect.bottom,
                        Color.TRANSPARENT, Color.argb(210, 20, 17, 29),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(photoRect, vignette)
                canvas.restore()
            }

            // 4. Verdict Stamp + Composite Score Pill overlaid on bottom-left of dish photo
            val stampRect = RectF(112f, 880f, 620f, 988f)
            val stampBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
            canvas.drawRoundRect(stampRect, 54f, 54f, stampBg)

            val stampText = "${payload.verdict.name}  ${formatScore(payload.compositeScore)}/10"
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = onAccentInt
                textSize = 54f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(stampText, stampRect.centerX(), stampRect.centerY() + 19f, stampPaint)

            // 5. Dish Name & Restaurant Pin
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8F7FC")
                textSize = 62f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(ellipsize(payload.dishName, 26), 80f, 1112f, titlePaint)

            val venuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInt
                textSize = 36f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val venueLine = buildString {
                append("PIN: ")
                append(payload.restaurantName)
                if (payload.neighborhood.isNotBlank()) append(" · ${payload.neighborhood}")
            }
            canvas.drawText(ellipsize(venueLine, 42), 80f, 1170f, venuePaint)

            // 6. Top Granular Axis Callout Card
            val axisCard = RectF(80f, 1216f, width - 80f, 1450f)
            canvas.drawRoundRect(axisCard, 32f, 32f, cardBgPaint)

            val axes = listOf(
                "Taste" to payload.granularScores.taste,
                "Doneness" to payload.granularScores.doneness,
                "Freshness" to payload.granularScores.freshness,
                "Presentation" to payload.granularScores.presentation
            ).sortedByDescending { it.second }

            val highlightText = "${formatScore(axes[0].second)}/10 ${axes[0].first}  ·  ${formatScore(axes[1].second)}/10 ${axes[1].first}"
            val axisHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8F7FC")
                textSize = 42f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(highlightText, 116f, 1296f, axisHighlightPaint)

            val subAxisText = "Freshness ${formatScore(payload.granularScores.freshness)}  ·  Presentation ${formatScore(payload.granularScores.presentation)}"
            val subAxisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A5A0B8")
                textSize = 32f
            }
            canvas.drawText(subAxisText, 116f, 1356f, subAxisPaint)

            // Hashtags line
            val tagsText = payload.tags.take(3).joinToString("   ").ifBlank { "#CrackOrWack  #DishVerdict" }
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF9F1C")
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(ellipsize(tagsText, 44), 116f, 1416f, tagPaint)

            // 7. Bottom Footer with Scannable QR Deep Link
            val deepLink = "https://crackorwack.app/dish/${payload.dishId}"
            val qrBmp = generateQrBitmap(deepLink, 220)
            if (qrBmp != null) {
                val qrBg = RectF(width - 316f, 1544f, width - 80f, 1780f)
                canvas.drawRoundRect(qrBg, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                canvas.drawBitmap(qrBmp, null, RectF(width - 302f, 1558f, width - 94f, 1766f), null)
            }

            val ctaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8F7FC")
                textSize = 44f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("Is it Crack or Wack?", 80f, 1620f, ctaPaint)

            val qrHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A5A0B8")
                textSize = 30f
            }
            canvas.drawText("Scan QR to see full 5-axis Flavor DNA", 80f, 1676f, qrHintPaint)
            canvas.drawText("& co-sign or challenge this verdict.", 80f, 1720f, qrHintPaint)

            val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val outFile = File(outDir, "verdict_${payload.dishId.take(16)}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()
            outFile
        }

    fun shareToChooser(context: Context, imageFile: File, dishName: String, verdict: VerdictType) {
        val uri = fileProviderUri(context, imageFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "$dishName got my ${verdict.name} verdict on Crack or Wack!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Verdict Card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareToInstagramStory(context: Context, imageFile: File): Boolean {
        return try {
            val uri = fileProviderUri(context, imageFile)
            val storyIntent = Intent("com.instagram.share.ADD_TO_STORY").apply {
                setDataAndType(uri, "image/png")
                putExtra("interactive_asset_uri", uri)
                putExtra("top_background_color", "#14111D")
                putExtra("bottom_background_color", "#1F1B2E")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.grantUriPermission("com.instagram.android", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (storyIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(storyIntent)
                true
            } else {
                shareToChooser(context, imageFile, "Crack or Wack Verdict", VerdictType.CRACK)
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Instagram Story share fallback to chooser: ${e.message}")
            shareToChooser(context, imageFile, "Crack or Wack Verdict", VerdictType.CRACK)
            false
        }
    }

    private fun fileProviderUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun loadDishBitmap(context: Context, ref: String): Bitmap? {
        val drawableRes = DishMediaResolver.drawableForKey(ref)
        if (drawableRes != null) {
            return BitmapFactory.decodeResource(context.resources, drawableRes)
        }
        return try {
            val file = File(ref.removePrefix("file://"))
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)
            else BitmapFactory.decodeResource(context.resources, R.drawable.img_dish_scallops_1797517155330)
        } catch (_: Exception) {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_dish_scallops_1797517155330)
        }
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        val srcAspect = bmp.width.toFloat() / bmp.height.toFloat()
        val dstAspect = dst.width() / dst.height()
        val srcRect = if (srcAspect > dstAspect) {
            val newW = (bmp.height * dstAspect).toInt()
            val left = (bmp.width - newW) / 2
            Rect(left, 0, left + newW, bmp.height)
        } else {
            val newH = (bmp.width / dstAspect).toInt()
            val top = (bmp.height - newH) / 2
            Rect(0, top, bmp.width, top + newH)
        }
        canvas.drawBitmap(bmp, srcRect, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
        return try {
            val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.parseColor("#14111D") else Color.WHITE)
                }
            }
            bmp
        } catch (e: Exception) {
            Log.w(TAG, "QR generation failed: ${e.message}")
            null
        }
    }

    private fun ellipsize(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
}

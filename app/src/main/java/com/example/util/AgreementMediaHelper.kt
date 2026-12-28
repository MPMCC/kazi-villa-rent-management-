package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class SignatureStroke(
    val points: List<Pair<Float, Float>>,
)

object AgreementMediaHelper {
    private const val MAX_NID_DIM_PX = 860
    private const val MAX_NID_BASE64_CHARS = 220_000
    private const val SIGN_WIDTH = 640
    private const val SIGN_HEIGHT = 240

    suspend fun compressUriToJpegDataUrl(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Could not read selected image."))
            }

            var sample = 1
            while (max(rawW / sample, rawH / sample) > MAX_NID_DIM_PX * 2) {
                sample *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@withContext Result.failure(IllegalArgumentException("Could not decode image."))

            val scaled = scaleDownIfNeeded(decoded, MAX_NID_DIM_PX)
            if (scaled !== decoded) decoded.recycle()

            var quality = 78
            var dataUrl = ""
            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                dataUrl = "data:image/jpeg;base64,$b64"
                if (dataUrl.length <= MAX_NID_BASE64_CHARS) break
                quality -= 10
            }
            scaled.recycle()

            if (dataUrl.length > MAX_NID_BASE64_CHARS) {
                return@withContext Result.failure(IllegalStateException("Image is too large even after compression."))
            }
            Result.success(dataUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun renderStrokesToPngDataUrl(
        strokes: List<SignatureStroke>,
        canvasWidth: Float,
        canvasHeight: Float,
    ): String {
        if (strokes.isEmpty() || canvasWidth <= 1f || canvasHeight <= 1f) return ""
        val bmp = Bitmap.createBitmap(SIGN_WIDTH, SIGN_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 29)
            style = Paint.Style.STROKE
            strokeWidth = 6.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val scaleX = SIGN_WIDTH / canvasWidth
        val scaleY = SIGN_HEIGHT / canvasHeight

        strokes.forEach { stroke ->
            val pts = stroke.points
            if (pts.size == 1) {
                canvas.drawPoint(pts[0].first * scaleX, pts[0].second * scaleY, paint)
            } else if (pts.size > 1) {
                val path = Path()
                path.moveTo(pts[0].first * scaleX, pts[0].second * scaleY)
                for (i in 1 until pts.size) {
                    path.lineTo(pts[i].first * scaleX, pts[i].second * scaleY)
                }
                canvas.drawPath(path, paint)
            }
        }

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
        bmp.recycle()
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "data:image/png;base64,$b64"
    }

    fun decodeDataUrlBitmap(dataUrl: String): Bitmap? {
        if (dataUrl.isBlank()) return null
        return try {
            val base64Part = dataUrl.substringAfter("base64,", dataUrl)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxSide: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val longest = max(w, h)
        if (longest <= maxSide) return bmp
        val ratio = maxSide.toFloat() / longest.toFloat()
        val nw = (w * ratio).roundToInt().coerceAtLeast(1)
        val nh = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, nw, nh, true)
    }
}

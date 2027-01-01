package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.LandlordProfile
import com.example.data.RentAgreement
import com.example.util.AgreementMediaHelper
import com.example.util.AgreementTextBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object AgreementPdfGenerator {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points (72 dpi)
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2f).toInt()

    suspend fun generatePdf(
        context: Context,
        agreement: RentAgreement,
        profile: LandlordProfile,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val currency = profile.currencySymbol.ifBlank { "৳" }
            val docModel = AgreementTextBuilder.build(agreement, currency)
            val document = PdfDocument()

            val emerald = Color.rgb(10, 82, 68)
            val gold = Color.rgb(212, 154, 74)
            val ink = Color.rgb(22, 33, 30)
            val muted = Color.rgb(92, 108, 104)
            val warmBg = Color.rgb(247, 245, 240)
            val hairline = Color.rgb(220, 214, 202)

            val boldText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val mutedText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 8f
            }

            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            var canvas = page.canvas

            fun drawHeader(isFirstPage: Boolean) {
                val h = if (isFirstPage) 78f else 48f
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), h, Paint().apply { color = emerald })
                val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = if (isFirstPage) 18f else 13f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = gold
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(docModel.title, MARGIN, if (isFirstPage) 36f else 30f, titleP)
                if (isFirstPage) {
                    canvas.drawText(docModel.subtitle, MARGIN, 58f, subP)
                }
            }

            fun drawFooter() {
                val fy = PAGE_HEIGHT - 24f
                canvas.drawLine(MARGIN, fy - 10f, PAGE_WIDTH - MARGIN, fy - 10f, Paint().apply { color = hairline; strokeWidth = 0.8f })
                canvas.drawText("${agreement.propertyName.ifBlank { "Kazi Villa" }} • ${agreement.unitNumber}", MARGIN, fy, mutedText)
                val right = Paint(mutedText).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText("Page $pageNum", PAGE_WIDTH - MARGIN, fy, right)
            }

            fun newPage() {
                drawFooter()
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                drawHeader(false)
            }

            fun drawStaticParagraph(text: String, paint: TextPaint, x: Float, yPos: Float, width: Int): Float {
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.05f)
                    .build()
                canvas.save()
                canvas.translate(x, yPos)
                layout.draw(canvas)
                canvas.restore()
                return yPos + layout.height
            }

            drawHeader(true)
            var y = 94f

            // Parties box
            fun drawPartyCard(heading: String, content: String): Float {
                val headingLayout = StaticLayout.Builder.obtain(heading, 0, heading.length, boldText, CONTENT_WIDTH - 20).build()
                val bodyLayout = StaticLayout.Builder.obtain(content, 0, content.length, bodyText, CONTENT_WIDTH - 20)
                    .setLineSpacing(2f, 1.05f).build()
                val boxH = headingLayout.height + bodyLayout.height + 18f
                val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + boxH)
                canvas.drawRoundRect(rect, 8f, 8f, Paint().apply { color = warmBg })
                canvas.drawRoundRect(rect, 8f, 8f, Paint().apply { style = Paint.Style.STROKE; color = hairline; strokeWidth = 0.8f })
                drawStaticParagraph(heading, boldText.apply { color = emerald }, MARGIN + 10f, y + 7f, CONTENT_WIDTH - 20)
                boldText.color = ink
                drawStaticParagraph(content, bodyText, MARGIN + 10f, y + 9f + headingLayout.height, CONTENT_WIDTH - 20)
                return y + boxH + 8f
            }

            y = drawPartyCard(docModel.firstPartyTitle, docModel.firstPartyText)
            y = drawPartyCard(docModel.secondPartyTitle, docModel.secondPartyText)
            y += 4f

            // Terms section
            y = drawStaticParagraph(docModel.termsTitle, boldText.apply { color = emerald; textSize = 11f }, MARGIN, y, CONTENT_WIDTH) + 6f
            boldText.color = ink
            boldText.textSize = 9.5f

            for (clause in docModel.clauses) {
                val layout = StaticLayout.Builder.obtain(clause, 0, clause.length, bodyText, CONTENT_WIDTH)
                    .setLineSpacing(2f, 1.08f).build()
                if (y + layout.height > PAGE_HEIGHT - 60f) {
                    newPage()
                    y = 64f
                }
                y = drawStaticParagraph(clause, bodyText, MARGIN, y, CONTENT_WIDTH) + 6f
            }

            if (docModel.customTermsBody.isNotBlank()) {
                val customCombined = "${docModel.customTermsTitle}: ${docModel.customTermsBody}"
                val layout = StaticLayout.Builder.obtain(customCombined, 0, customCombined.length, bodyText, CONTENT_WIDTH).build()
                if (y + layout.height > PAGE_HEIGHT - 60f) {
                    newPage()
                    y = 64f
                }
                y = drawStaticParagraph(customCombined, bodyText, MARGIN, y, CONTENT_WIDTH) + 8f
            }

            // Witnesses
            val witnessLine = "${docModel.witnessesLabel}: ${docModel.witnessesText}"
            if (y + 36f > PAGE_HEIGHT - 60f) {
                newPage()
                y = 64f
            }
            y = drawStaticParagraph(witnessLine, boldText, MARGIN, y + 4f, CONTENT_WIDTH) + 12f

            // Signatures row
            val sigBoxH = 88f
            if (y + sigBoxH > PAGE_HEIGHT - 48f) {
                newPage()
                y = 64f
            }
            val halfW = (CONTENT_WIDTH - 14f) / 2f
            fun drawSignatureBox(left: Float, label: String, dateSigned: String, sigDataUrl: String) {
                val rect = RectF(left, y, left + halfW, y + sigBoxH)
                canvas.drawRoundRect(rect, 8f, 8f, Paint().apply { style = Paint.Style.STROKE; color = hairline; strokeWidth = 1f })
                val bmp = AgreementMediaHelper.decodeDataUrlBitmap(sigDataUrl)
                if (bmp != null) {
                    val dst = RectF(left + 12f, y + 8f, left + halfW - 12f, y + sigBoxH - 28f)
                    drawBitmapFit(canvas, bmp, dst)
                    bmp.recycle()
                }
                canvas.drawLine(left + 12f, y + sigBoxH - 24f, left + halfW - 12f, y + sigBoxH - 24f, Paint().apply { color = hairline })
                val labelText = if (dateSigned.isNotBlank()) "$label ($dateSigned)" else label
                drawStaticParagraph(labelText, mutedText, left + 8f, y + sigBoxH - 20f, (halfW - 16f).toInt())
            }
            drawSignatureBox(MARGIN, docModel.landlordSignLabel, agreement.landlordSignedAt, agreement.landlordSignatureBase64)
            drawSignatureBox(MARGIN + halfW + 14f, docModel.tenantSignLabel, agreement.tenantSignedAt, agreement.tenantSignatureBase64)

            // Dedicated NID attachment page if either NID image exists
            val frontBmp = AgreementMediaHelper.decodeDataUrlBitmap(agreement.tenantNidFrontBase64)
            val backBmp = AgreementMediaHelper.decodeDataUrlBitmap(agreement.tenantNidBackBase64)
            if (frontBmp != null || backBmp != null) {
                newPage()
                var ny = 68f
                ny = drawStaticParagraph(docModel.nidSectionTitle, boldText.apply { color = emerald; textSize = 12f }, MARGIN, ny, CONTENT_WIDTH) + 12f
                boldText.color = ink
                boldText.textSize = 9.5f

                if (frontBmp != null) {
                    ny = drawStaticParagraph(docModel.nidFrontLabel, boldText, MARGIN, ny, CONTENT_WIDTH) + 6f
                    val dst = RectF(MARGIN, ny, PAGE_WIDTH - MARGIN, ny + 260f)
                    canvas.drawRoundRect(dst, 8f, 8f, Paint().apply { color = warmBg })
                    drawBitmapFit(canvas, frontBmp, RectF(dst.left + 8f, dst.top + 8f, dst.right - 8f, dst.bottom - 8f))
                    frontBmp.recycle()
                    ny += 276f
                }
                if (backBmp != null) {
                    ny = drawStaticParagraph(docModel.nidBackLabel, boldText, MARGIN, ny, CONTENT_WIDTH) + 6f
                    val dst = RectF(MARGIN, ny, PAGE_WIDTH - MARGIN, ny + 260f)
                    canvas.drawRoundRect(dst, 8f, 8f, Paint().apply { color = warmBg })
                    drawBitmapFit(canvas, backBmp, RectF(dst.left + 8f, dst.top + 8f, dst.right - 8f, dst.bottom - 8f))
                    backBmp.recycle()
                }
            }

            drawFooter()
            document.finishPage(page)

            val outDir = File(context.cacheDir, "agreements").apply { mkdirs() }
            val safeUnit = agreement.unitNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "unit" }
            val safeDate = agreement.agreementDate.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "agreement" }
            val file = File(outDir, "Agreement_${safeUnit}_${safeDate}.pdf")
            try {
                FileOutputStream(file).use { document.writeTo(it) }
            } finally {
                document.close()
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawBitmapFit(canvas: Canvas, bmp: Bitmap, bounds: RectF) {
        if (bmp.width <= 0 || bmp.height <= 0) return
        val scale = minOf(bounds.width() / bmp.width, bounds.height() / bmp.height)
        val w = bmp.width * scale
        val h = bmp.height * scale
        val left = bounds.left + (bounds.width() - w) / 2f
        val top = bounds.top + (bounds.height() - h) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG))
    }
}

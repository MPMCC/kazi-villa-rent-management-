package com.example.pdf

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.BillStatus
import com.example.data.LandlordProfile
import com.example.data.RentBill
import com.example.data.RentalUnit
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object RentBillPdfGenerator {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points (72 dpi)
    private const val MARGIN = 40f

    suspend fun generatePdf(
        context: Context,
        bill: RentBill,
        unit: RentalUnit?,
        profile: LandlordProfile,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val emerald = Color.rgb(10, 82, 68)
            val emeraldLight = Color.rgb(213, 236, 231)
            val amber = Color.rgb(194, 109, 45)
            val ink = Color.rgb(22, 33, 30)
            val muted = Color.rgb(92, 108, 104)
            val hairline = Color.rgb(224, 219, 208)
            val warmBg = Color.rgb(247, 245, 240)
            val paidColor = Color.rgb(13, 122, 95)
            val overdueColor = Color.rgb(180, 35, 24)

            val currency = profile.currencySymbol.ifBlank { "৳" }

            // Header band
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald }
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 132f, headerPaint)

            // Property name & subtitle
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val propertyTitle = unit?.buildingName?.ifBlank { profile.propertyName } ?: profile.propertyName
            canvas.drawText(propertyTitle.ifBlank { "Kazi Villa" }, MARGIN, 52f, titlePaint)
            if (profile.propertyAddress.isNotBlank()) {
                canvas.drawText(profile.propertyAddress, MARGIN, 72f, subWhite)
            }
            val landlordLine = listOf(profile.landlordName, profile.landlordPhone, profile.landlordEmail)
                .filter { it.isNotBlank() }
                .joinToString("  •  ")
            if (landlordLine.isNotBlank()) {
                canvas.drawText(landlordLine, MARGIN, 90f, subWhite)
            }

            // Right header label
            val invoiceTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(244, 178, 102)
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
                letterSpacing = 0.14f
            }
            canvas.drawText("MONTHLY RENT BILL", PAGE_WIDTH - MARGIN, 48f, invoiceTagPaint)

            val invNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(bill.invoiceNumber, PAGE_WIDTH - MARGIN, 72f, invNumPaint)

            val monthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 255, 255, 255)
                textSize = 11f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(FormatUtils.monthLabel(bill.billingMonth), PAGE_WIDTH - MARGIN, 92f, monthPaint)

            // Status pill
            val statusColor = when (bill.statusEnum) {
                BillStatus.PAID -> paidColor
                BillStatus.OVERDUE -> overdueColor
                BillStatus.PARTIAL -> amber
                BillStatus.PENDING -> Color.rgb(180, 83, 9)
            }
            val statusLabel = bill.statusEnum.label.uppercase()
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val badgeRect = RectF(PAGE_WIDTH - MARGIN - 96f, 102f, PAGE_WIDTH - MARGIN, 122f)
            canvas.drawRoundRect(badgeRect, 10f, 10f, badgePaint)
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = statusColor
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(statusLabel, badgeRect.centerX(), badgeRect.centerY() + 3.5f, badgeTextPaint)

            // Tenant & Bill metadata cards
            var y = 162f
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = warmBg }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hairline
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val leftCard = RectF(MARGIN, y, MARGIN + 250f, y + 98f)
            val rightCard = RectF(PAGE_WIDTH - MARGIN - 245f, y, PAGE_WIDTH - MARGIN, y + 98f)
            canvas.drawRoundRect(leftCard, 10f, 10f, cardPaint)
            canvas.drawRoundRect(leftCard, 10f, 10f, borderPaint)
            canvas.drawRoundRect(rightCard, 10f, 10f, cardPaint)
            canvas.drawRoundRect(rightCard, 10f, 10f, borderPaint)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.08f
            }
            val valueBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 13f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valueNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 10.5f
            }

            canvas.drawText("BILLED TO TENANT", leftCard.left + 14f, leftCard.top + 22f, labelPaint)
            canvas.drawText(bill.tenantName.ifBlank { "Tenant" }, leftCard.left + 14f, leftCard.top + 44f, valueBold)
            canvas.drawText("Unit ${bill.unitNumber}" + (unit?.floor?.takeIf { it.isNotBlank() }?.let { " • Floor $it" } ?: ""), leftCard.left + 14f, leftCard.top + 63f, valueNormal)
            val phoneLine = bill.tenantPhone.ifBlank { unit?.tenantPhone.orEmpty() }
            if (phoneLine.isNotBlank()) {
                canvas.drawText("Phone: $phoneLine", leftCard.left + 14f, leftCard.top + 80f, valueNormal)
            }

            canvas.drawText("INVOICE DETAILS", rightCard.left + 14f, rightCard.top + 22f, labelPaint)
            canvas.drawText("Due Date: ${bill.dueDate}", rightCard.left + 14f, rightCard.top + 44f, valueBold)
            canvas.drawText("Billing Period: ${FormatUtils.monthLabel(bill.billingMonth)}", rightCard.left + 14f, rightCard.top + 63f, valueNormal)
            if (bill.paidDate.isNotBlank()) {
                canvas.drawText("Paid On: ${bill.paidDate} (${bill.paymentMethodEnum.label})", rightCard.left + 14f, rightCard.top + 80f, valueNormal)
            } else {
                canvas.drawText("Issued: ${FormatUtils.todayIso()}", rightCard.left + 14f, rightCard.top + 80f, valueNormal)
            }

            // Itemized table header
            y = 290f
            val tableHeaderRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 32f)
            val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldLight }
            canvas.drawRoundRect(tableHeaderRect, 6f, 6f, tableHeaderPaint)

            val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = emerald
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("DESCRIPTION", MARGIN + 14f, y + 20f, thPaint)
            canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN - 14f, y + 20f, thRight)

            y += 42f
            val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 11.5f
            }
            val rowSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 9.5f
            }
            val rowAmount = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hairline
                strokeWidth = 0.8f
            }

            data class LineItem(val title: String, val subtitle: String, val amount: Double, val isDiscount: Boolean = false)
            val items = buildList {
                add(LineItem("Monthly Base Rent", "Unit ${bill.unitNumber} • ${FormatUtils.monthLabel(bill.billingMonth)}", bill.baseRent))
                if (bill.serviceCharge > 0.0) add(LineItem("Building Service Charge", "Common area, security & maintenance", bill.serviceCharge))
                if (bill.utilityCharge > 0.0) add(LineItem("Utilities (Water / Gas / Electricity)", "Monthly metered or flat charges", bill.utilityCharge))
                if (bill.otherCharges > 0.0) add(LineItem("Other Charges / Fees", "Parking, waste or miscellaneous", bill.otherCharges))
                if (bill.previousArrears > 0.0) add(LineItem("Previous Arrears Carried Forward", "Unpaid balance from prior billing cycle", bill.previousArrears))
                if (bill.securityDepositApplied > 0.0) add(LineItem("Security Deposit Deducted", "Move-out rent settlement from advance deposit", bill.securityDepositApplied, isDiscount = true))
                if (bill.discount > 0.0) add(LineItem("Discount / Adjustment", "Credit applied to this invoice", bill.discount, isDiscount = true))
            }

            items.forEach { item ->
                canvas.drawText(item.title, MARGIN + 14f, y + 16f, rowText)
                canvas.drawText(item.subtitle, MARGIN + 14f, y + 31f, rowSub)
                val formatted = if (item.isDiscount) {
                    "-${FormatUtils.currencyExact(item.amount, currency)}"
                } else {
                    FormatUtils.currencyExact(item.amount, currency)
                }
                rowAmount.color = if (item.isDiscount) paidColor else ink
                canvas.drawText(formatted, PAGE_WIDTH - MARGIN - 14f, y + 20f, rowAmount)
                y += 46f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 8f
            }

            // Summary Box
            y += 14f
            val summaryRect = RectF(PAGE_WIDTH - MARGIN - 245f, y, PAGE_WIDTH - MARGIN, y + 106f)
            val summaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald }
            canvas.drawRoundRect(summaryRect, 12f, 12f, summaryPaint)

            val sumLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = 10.5f
            }
            val sumValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("Total Billed", summaryRect.left + 16f, summaryRect.top + 26f, sumLabel)
            canvas.drawText(FormatUtils.currencyExact(bill.totalAmount, currency), summaryRect.right - 16f, summaryRect.top + 26f, sumValue)

            canvas.drawText("Amount Paid", summaryRect.left + 16f, summaryRect.top + 48f, sumLabel)
            canvas.drawText(FormatUtils.currencyExact(bill.paidAmount, currency), summaryRect.right - 16f, summaryRect.top + 48f, sumValue)

            val dividerLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(90, 255, 255, 255)
                strokeWidth = 1f
            }
            canvas.drawLine(summaryRect.left + 16f, summaryRect.top + 60f, summaryRect.right - 16f, summaryRect.top + 60f, dividerLight)

            val dueLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(244, 178, 102)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val dueValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 17f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("BALANCE DUE", summaryRect.left + 16f, summaryRect.top + 86f, dueLabel)
            canvas.drawText(FormatUtils.currencyExact(bill.balanceDue, currency), summaryRect.right - 16f, summaryRect.top + 87f, dueValue)

            // Payment Instructions & Notes (left of summary)
            val infoLeft = MARGIN
            val infoWidth = PAGE_WIDTH - MARGIN - 265f - infoLeft
            var iy = y + 8f
            if (bill.securityDepositApplied > 0.0) {
                val heldDeposit = (unit?.securityDeposit ?: 0.0).coerceAtLeast(0.0)
                val depositSummary = buildString {
                    if (heldDeposit > 0.0) {
                        append("Held: ${FormatUtils.currencyExact(heldDeposit, currency)} • ")
                    }
                    append("Deducted: -${FormatUtils.currencyExact(bill.securityDepositApplied, currency)}")
                    if (heldDeposit > bill.securityDepositApplied + 0.009) {
                        append(" • Refundable: ${FormatUtils.currencyExact(heldDeposit - bill.securityDepositApplied, currency)}")
                    } else if (bill.balanceDue > 0.009) {
                        append(" • Tenant Pays Balance: ${FormatUtils.currencyExact(bill.balanceDue, currency)}")
                    }
                }
                canvas.drawText("SECURITY DEPOSIT SETTLEMENT", infoLeft, iy + 10f, labelPaint)
                iy += 22f
                drawWrappedText(canvas, depositSummary, infoLeft, iy, infoWidth, valueNormal, 13f)
                iy += 34f
            }
            if (profile.paymentInstructions.isNotBlank()) {
                canvas.drawText("PAYMENT INSTRUCTIONS", infoLeft, iy + 10f, labelPaint)
                iy += 24f
                drawWrappedText(canvas, profile.paymentInstructions, infoLeft, iy, infoWidth, valueNormal, 14f)
                iy += 48f
            }
            if (bill.notes.isNotBlank()) {
                canvas.drawText("NOTES", infoLeft, iy + 10f, labelPaint)
                iy += 24f
                drawWrappedText(canvas, bill.notes, infoLeft, iy, infoWidth, valueNormal, 14f)
            }

            // Footer
            val footerY = PAGE_HEIGHT - 44f
            canvas.drawLine(MARGIN, footerY - 14f, PAGE_WIDTH - MARGIN, footerY - 14f, linePaint)
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 9.5f
            }
            val footerRight = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("KAZI VILLA RENT MANAGEMENT • Official Rental Invoice", MARGIN, footerY, footerPaint)
            canvas.drawText("Invoice ${bill.invoiceNumber}", PAGE_WIDTH - MARGIN, footerY, footerRight)

            document.finishPage(page)

            val dir = File(context.filesDir, "invoices").apply { mkdirs() }
            val safeName = bill.invoiceNumber.replace(Regex("[^a-zA-Z0-9_\\-]"), "_") + ".pdf"
            val outputFile = File(dir, safeName)
            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }
            document.close()
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float,
    ) {
        val words = text.split(Regex("\\s+"))
        var line = ""
        var y = startY
        var lines = 0
        for (word in words) {
            val testLine = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(testLine) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line, x, y, paint)
                line = word
                y += lineHeight
                lines++
                if (lines >= 5) return
            } else {
                line = testLine
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, x, y, paint)
        }
    }

    fun getUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun openPdf(context: Context, file: File) {
        try {
            val uri = getUri(context, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                clipData = ClipData.newRawUri("PDF Document", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Open PDF").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Could not open PDF viewer: ${e.localizedMessage ?: "No PDF app found"}",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun sharePdf(context: Context, file: File, targetPackage: String? = null, message: String? = null) {
        val uri = try {
            getUri(context, file)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Unable to access PDF file for sharing.",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        if (!message.isNullOrBlank()) {
            try {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Rent Reminder", message))
                Toast.makeText(
                    context,
                    "মেসেজ কপি করা হয়েছে — PDF পাঠিয়ে পেস্ট করুন",
                    Toast.LENGTH_LONG,
                ).show()
            } catch (_: Exception) {
                // Continue sharing PDF even if clipboard is unavailable
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("PDF Document", uri)
            if (!message.isNullOrBlank()) {
                putExtra(Intent.EXTRA_TEXT, message)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("PDF Document", uri)
                if (!message.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                val chooser = Intent.createChooser(fallback, "Share PDF").apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(chooser)
            } catch (_: Exception) {
                Toast.makeText(context, "Unable to share PDF file.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

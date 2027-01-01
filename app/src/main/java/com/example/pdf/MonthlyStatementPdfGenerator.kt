package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.BillStatus
import com.example.data.LandlordProfile
import com.example.data.LedgerTransaction
import com.example.data.RentBill
import com.example.data.TransactionType
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object MonthlyStatementPdfGenerator {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points (72 dpi)
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)
    private const val FOOTER_RESERVED = 58f

    private class Palette {
        val emerald = Color.rgb(10, 82, 68)
        val emeraldLight = Color.rgb(213, 236, 231)
        val gold = Color.rgb(244, 178, 102)
        val amber = Color.rgb(194, 109, 45)
        val amberSoft = Color.rgb(253, 235, 216)
        val ink = Color.rgb(22, 33, 30)
        val muted = Color.rgb(92, 108, 104)
        val hairline = Color.rgb(224, 219, 208)
        val warmBg = Color.rgb(247, 245, 240)
        val paidColor = Color.rgb(13, 122, 95)
        val paidSoft = Color.rgb(221, 245, 236)
        val overdueColor = Color.rgb(180, 35, 24)
        val overdueSoft = Color.rgb(254, 228, 226)
    }

    suspend fun generatePdf(
        context: Context,
        monthKey: String,
        profile: LandlordProfile,
        bills: List<RentBill>,
        transactions: List<LedgerTransaction>,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val c = Palette()
            val currency = profile.currencySymbol.ifBlank { "৳" }
            val monthBills = bills
                .filter { it.billingMonth == monthKey }
                .sortedBy { it.unitNumber }
            val monthTxs = transactions
                .filter { it.monthKey == monthKey }
                .sortedWith(compareBy<LedgerTransaction> { it.date }.thenBy { it.type })

            val rollup = FormatUtils.computeMonthlyFinanceRollup(bills, transactions, monthKey)
            val totalIncome = rollup.totalIncome
            val totalExpense = rollup.totalExpense
            val previousSavedCarry = rollup.previousSavedCarry
            val netBalance = rollup.netIncome

            val expectedRent = monthBills.sumOf { it.totalAmount }
            val collectedRent = monthBills.sumOf { it.paidAmount }
            val pendingRent = monthBills.sumOf { it.balanceDue }
            val defaultDueDate = FormatUtils.nextMonthDueDate(monthKey, FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH)

            val expenseBreakdown = monthTxs
                .filter { it.typeEnum == TransactionType.EXPENSE }
                .groupBy { it.category.ifBlank { "Other" } }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
                .entries
                .sortedByDescending { it.value }

            val document = PdfDocument()
            var pageIndex = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
            var canvas = page.canvas
            var y = 0f

            val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.ink; textSize = 9.5f }
            val paintBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = c.ink
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val paintMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.muted; textSize = 8.5f }
            val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.hairline; strokeWidth = 0.8f }
            val paintRight = Paint(paintText).apply { textAlign = Paint.Align.RIGHT }
            val paintRightBold = Paint(paintBold).apply { textAlign = Paint.Align.RIGHT }

            fun drawFooter() {
                val fy = PAGE_HEIGHT - 30f
                canvas.drawLine(MARGIN, fy - 12f, PAGE_WIDTH - MARGIN, fy - 12f, paintLine)
                val fLeft = Paint(paintMuted).apply { textSize = 8f }
                val fRight = Paint(fLeft).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText("KAZI VILLA RENT MANAGEMENT • Monthly Income & Expense Statement", MARGIN, fy, fLeft)
                canvas.drawText("${FormatUtils.monthLabel(monthKey)} • Page $pageIndex", PAGE_WIDTH - MARGIN, fy, fRight)
            }

            fun finishAndStartNewPage(sectionSubtitle: String) {
                drawFooter()
                document.finishPage(page)
                pageIndex++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
                canvas = page.canvas
                // Compact continuation header
                val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.emerald }
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 52f, bar)
                val hTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 13f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val hRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c.gold
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(profile.propertyName.ifBlank { "Kazi Villa" } + " • Monthly Statement", MARGIN, 32f, hTitle)
                canvas.drawText("${FormatUtils.monthLabel(monthKey)} • $sectionSubtitle", PAGE_WIDTH - MARGIN, 32f, hRight)
                y = 72f
            }

            fun ensureSpace(needed: Float, subtitle: String, onPageBreak: (() -> Unit)? = null) {
                if (y + needed > PAGE_HEIGHT - FOOTER_RESERVED) {
                    finishAndStartNewPage(subtitle)
                    onPageBreak?.invoke()
                }
            }

            fun drawSectionHeader(title: String) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c.emerald
                    textSize = 10.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    letterSpacing = 0.05f
                }
                canvas.drawText(title, MARGIN, y + 12f, p)
                y += 18f
            }

            // ---- PAGE 1 HERO HEADER ----
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.emerald }
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 118f, headerPaint)

            val propTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 19f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 255, 255, 255)
                textSize = 9.5f
            }
            val tagGold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = c.gold
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
                letterSpacing = 0.1f
            }
            val monthBig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val subRight = Paint(subWhite).apply { textAlign = Paint.Align.RIGHT }

            canvas.drawText(profile.propertyName.ifBlank { "Kazi Villa" }, MARGIN, 44f, propTitle)
            if (profile.propertyAddress.isNotBlank()) {
                canvas.drawText(truncate(profile.propertyAddress, 48), MARGIN, 64f, subWhite)
            }
            val ownerLine = listOf(profile.landlordName, profile.landlordPhone)
                .filter { it.isNotBlank() }
                .joinToString("  •  ")
            if (ownerLine.isNotBlank()) {
                canvas.drawText(ownerLine, MARGIN, 80f, subWhite)
            }
            canvas.drawText("KAZI VILLA RENT MANAGEMENT", MARGIN, 98f, Paint(subWhite).apply {
                color = Color.argb(175, 255, 255, 255)
                textSize = 8.5f
            })

            canvas.drawText("INCOME & EXPENSE STATEMENT", PAGE_WIDTH - MARGIN, 40f, tagGold)
            canvas.drawText(FormatUtils.monthLabel(monthKey), PAGE_WIDTH - MARGIN, 62f, monthBig)
            canvas.drawText("Rent Due Date: $defaultDueDate", PAGE_WIDTH - MARGIN, 80f, subRight)
            canvas.drawText("Generated: ${FormatUtils.todayIso()}", PAGE_WIDTH - MARGIN, 96f, subRight)

            // ---- SUMMARY KPI ROW ----
            y = 136f
            val cardGap = 10f
            val cardW = (CONTENT_WIDTH - cardGap * 3f) / 4f
            val cardH = 62f

            fun drawKpi(index: Int, label: String, value: String, sub: String, bgColor: Int, valColor: Int) {
                val left = MARGIN + index * (cardW + cardGap)
                val rect = RectF(left, y, left + cardW, y + cardH)
                canvas.drawRoundRect(rect, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
                canvas.drawRoundRect(
                    rect, 9f, 9f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = c.hairline
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                    },
                )
                val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c.muted
                    textSize = 7.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = valColor
                    textSize = 13f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.muted; textSize = 7.5f }
                canvas.drawText(label, left + 10f, y + 17f, lbl)
                canvas.drawText(truncate(value, 16), left + 10f, y + 37f, valP)
                canvas.drawText(truncate(sub, 20), left + 10f, y + 52f, subP)
            }

            val expCount = monthTxs.count { it.typeEnum == TransactionType.EXPENSE }
            val incSub = if (rollup.extraIncome > 0.0) {
                "Rent: ${FormatUtils.currency(rollup.rentIncome, currency)} + Extra"
            } else {
                "House rent collected"
            }
            drawKpi(0, "RENT & INCOME", FormatUtils.currency(totalIncome, currency), incSub, c.paidSoft, c.paidColor)
            drawKpi(1, "TOTAL EXPENSE", FormatUtils.currency(totalExpense, currency), "$expCount expense entries", c.amberSoft, c.amber)
            drawKpi(
                2,
                "NET INCOME",
                FormatUtils.currency(netBalance, currency),
                when {
                    previousSavedCarry > 0.0 -> "Incl. prev saved ${FormatUtils.currency(previousSavedCarry, currency)}"
                    netBalance >= 0 -> "Net surplus"
                    else -> "Net deficit"
                },
                if (netBalance >= 0) c.emeraldLight else c.overdueSoft,
                if (netBalance >= 0) c.emerald else c.overdueColor,
            )
            drawKpi(
                3,
                if (previousSavedCarry > 0.0) "PREV SAVED" else "RENT COLLECTED",
                FormatUtils.currency(if (previousSavedCarry > 0.0) previousSavedCarry else collectedRent, currency),
                if (previousSavedCarry > 0.0) "Carried from prior mo" else "Due: ${FormatUtils.currency(pendingRent, currency)}",
                c.warmBg,
                c.ink,
            )

            y += cardH + 20f

            // ---- EXPENSE CATEGORY BREAKDOWN ----
            if (expenseBreakdown.isNotEmpty()) {
                drawSectionHeader("EXPENSE SUMMARY BY CATEGORY")
                val boxTop = y
                val rowH = 18f
                val maxBarW = 180f
                val boxH = (expenseBreakdown.size * rowH) + 14f
                val boxRect = RectF(MARGIN, boxTop, PAGE_WIDTH - MARGIN, boxTop + boxH)
                canvas.drawRoundRect(boxRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.warmBg })
                canvas.drawRoundRect(boxRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c.hairline
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                })
                var cy = boxTop + 19f
                expenseBreakdown.forEach { (cat, amt) ->
                    val frac = if (totalExpense > 0) (amt / totalExpense).toFloat().coerceIn(0f, 1f) else 0f
                    val pct = (frac * 100f).toInt()
                    canvas.drawText(truncate(cat, 26), MARGIN + 12f, cy, paintBold)
                    // Bar background & fill
                    val barLeft = MARGIN + 175f
                    val track = RectF(barLeft, cy - 7f, barLeft + maxBarW, cy)
                    canvas.drawRoundRect(track, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.hairline })
                    val fill = RectF(barLeft, cy - 7f, barLeft + (maxBarW * frac).coerceAtLeast(3f), cy)
                    canvas.drawRoundRect(fill, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.amber })
                    canvas.drawText("${FormatUtils.currencyExact(amt, currency)} ($pct%)", PAGE_WIDTH - MARGIN - 12f, cy, paintRightBold)
                    cy += rowH
                }
                y = boxTop + boxH + 18f
            }

            // ---- UNIT-WISE RENT BILLS SUMMARY ----
            fun drawBillTableHeader() {
                val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f)
                canvas.drawRoundRect(rect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.emeraldLight })
                val th = Paint(paintBold).apply { color = c.emerald; textSize = 8.2f }
                val thR = Paint(th).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText("UNIT", MARGIN + 8f, y + 15.5f, th)
                canvas.drawText("TENANT", MARGIN + 72f, y + 15.5f, th)
                canvas.drawText("DUE DATE", MARGIN + 205f, y + 15.5f, th)
                canvas.drawText("TOTAL", MARGIN + 332f, y + 15.5f, thR)
                canvas.drawText("PAID", MARGIN + 402f, y + 15.5f, thR)
                canvas.drawText("BALANCE", MARGIN + 472f, y + 15.5f, thR)
                canvas.drawText("STATUS", PAGE_WIDTH - MARGIN - 8f, y + 15.5f, thR)
                y += 28f
            }

            ensureSpace(70f, "Rent Billing Summary")
            drawSectionHeader("RENT BILLING SUMMARY (${FormatUtils.monthLabel(monthKey)})")
            if (monthBills.isEmpty()) {
                canvas.drawText("No rent bills generated for this month yet.", MARGIN + 6f, y + 12f, paintMuted)
                y += 28f
            } else {
                drawBillTableHeader()
                monthBills.forEachIndexed { idx, bill ->
                    ensureSpace(22f, "Rent Billing Summary") { drawBillTableHeader() }
                    if (idx % 2 == 1) {
                        canvas.drawRect(MARGIN, y - 2f, PAGE_WIDTH - MARGIN, y + 17f, Paint().apply { color = c.warmBg })
                    }
                    canvas.drawText(truncate(bill.unitNumber, 10), MARGIN + 8f, y + 11f, paintBold)
                    val tenantDisplay = if (bill.securityDepositApplied > 0.0) {
                        "${truncate(bill.tenantName, 16)} (Dep)"
                    } else {
                        truncate(bill.tenantName, 22)
                    }
                    canvas.drawText(tenantDisplay, MARGIN + 72f, y + 11f, paintText)
                    canvas.drawText(bill.dueDate, MARGIN + 205f, y + 11f, paintMuted)
                    canvas.drawText(FormatUtils.currency(bill.totalAmount, currency), MARGIN + 332f, y + 11f, paintRight)
                    canvas.drawText(FormatUtils.currency(bill.paidAmount, currency), MARGIN + 402f, y + 11f, Paint(paintRight).apply { color = c.paidColor })
                    canvas.drawText(FormatUtils.currency(bill.balanceDue, currency), MARGIN + 472f, y + 11f, Paint(paintRightBold).apply {
                        color = if (bill.balanceDue > 0) c.overdueColor else c.muted
                    })
                    val statusColor = when (bill.statusEnum) {
                        BillStatus.PAID -> c.paidColor
                        BillStatus.OVERDUE -> c.overdueColor
                        BillStatus.PARTIAL -> c.amber
                        BillStatus.PENDING -> c.muted
                    }
                    canvas.drawText(bill.statusEnum.label.uppercase(), PAGE_WIDTH - MARGIN - 8f, y + 11f, Paint(paintRightBold).apply {
                        color = statusColor
                        textSize = 7.5f
                    })
                    y += 19f
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paintLine)
                    y += 2f
                }
                // Bills subtotal row
                ensureSpace(24f, "Rent Billing Summary")
                y += 3f
                canvas.drawText("TOTAL RENT BILLS (${monthBills.size})", MARGIN + 8f, y + 11f, paintBold)
                canvas.drawText(FormatUtils.currency(expectedRent, currency), MARGIN + 332f, y + 11f, paintRightBold)
                canvas.drawText(FormatUtils.currency(collectedRent, currency), MARGIN + 402f, y + 11f, Paint(paintRightBold).apply { color = c.paidColor })
                canvas.drawText(FormatUtils.currency(pendingRent, currency), MARGIN + 472f, y + 11f, Paint(paintRightBold).apply { color = c.overdueColor })
                y += 24f
            }

            // ---- COMBINED INCOME & EXPENSE LEDGER TABLE ----
            fun drawTxTableHeader() {
                val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f)
                canvas.drawRoundRect(rect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.emeraldLight })
                val th = Paint(paintBold).apply { color = c.emerald; textSize = 8.2f }
                val thR = Paint(th).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText("DATE", MARGIN + 8f, y + 15.5f, th)
                canvas.drawText("TYPE", MARGIN + 78f, y + 15.5f, th)
                canvas.drawText("DESCRIPTION", MARGIN + 136f, y + 15.5f, th)
                canvas.drawText("CATEGORY", MARGIN + 302f, y + 15.5f, th)
                canvas.drawText("UNIT", MARGIN + 394f, y + 15.5f, th)
                canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN - 8f, y + 15.5f, thR)
                y += 28f
            }

            ensureSpace(70f, "Income & Expense Ledger")
            drawSectionHeader("DETAILED INCOME & EXPENSE LEDGER")
            if (monthTxs.isEmpty()) {
                canvas.drawText("No income or expense transactions recorded for this month.", MARGIN + 6f, y + 12f, paintMuted)
                y += 28f
            } else {
                drawTxTableHeader()
                monthTxs.forEachIndexed { idx, tx ->
                    ensureSpace(22f, "Income & Expense Ledger") { drawTxTableHeader() }
                    val isInc = tx.typeEnum == TransactionType.INCOME
                    if (idx % 2 == 1) {
                        canvas.drawRect(MARGIN, y - 2f, PAGE_WIDTH - MARGIN, y + 17f, Paint().apply { color = c.warmBg })
                    }
                    canvas.drawText(tx.date, MARGIN + 8f, y + 11f, paintMuted)
                    canvas.drawText(
                        if (isInc) "INCOME" else "EXPENSE",
                        MARGIN + 78f,
                        y + 11f,
                        Paint(paintBold).apply {
                            color = if (isInc) c.paidColor else c.overdueColor
                            textSize = 7.6f
                        },
                    )
                    canvas.drawText(truncate(tx.title, 28), MARGIN + 136f, y + 11f, paintText)
                    canvas.drawText(truncate(tx.category.ifBlank { "General" }, 16), MARGIN + 302f, y + 11f, paintMuted)
                    canvas.drawText(truncate(tx.unitNumber.ifBlank { "All" }, 9), MARGIN + 394f, y + 11f, paintMuted)
                    val amtStr = (if (isInc) "+" else "-") + FormatUtils.currencyExact(tx.amount, currency)
                    canvas.drawText(
                        amtStr,
                        PAGE_WIDTH - MARGIN - 8f,
                        y + 11f,
                        Paint(paintRightBold).apply { color = if (isInc) c.paidColor else c.overdueColor },
                    )
                    y += 19f
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paintLine)
                    y += 2f
                }
            }

            // ---- FINAL NET SUMMARY BOX & SIGNATURES ----
            val hasCarry = previousSavedCarry > 0.0
            val sumBoxH = if (hasCarry) 102f else 84f
            ensureSpace(sumBoxH + 40f, "Summary")
            y += 14f
            val sumRect = RectF(PAGE_WIDTH - MARGIN - 270f, y, PAGE_WIDTH - MARGIN, y + sumBoxH)
            canvas.drawRoundRect(sumRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.emerald })
            val sumLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 255, 255, 255); textSize = 9.5f }
            val sumVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            var sy = sumRect.top + 22f
            if (hasCarry) {
                canvas.drawText("Previous Month Saved", sumRect.left + 14f, sy, sumLbl)
                canvas.drawText("+${FormatUtils.currencyExact(previousSavedCarry, currency)}", sumRect.right - 14f, sy, sumVal)
                sy += 18f
            }
            canvas.drawText("House Rent & Income", sumRect.left + 14f, sy, sumLbl)
            canvas.drawText(FormatUtils.currencyExact(totalIncome, currency), sumRect.right - 14f, sy, sumVal)
            sy += 18f
            canvas.drawText("Total Monthly Expense", sumRect.left + 14f, sy, sumLbl)
            canvas.drawText("-${FormatUtils.currencyExact(totalExpense, currency)}", sumRect.right - 14f, sy, sumVal)
            val divY = sy + 10f
            canvas.drawLine(
                sumRect.left + 14f,
                divY,
                sumRect.right - 14f,
                divY,
                Paint().apply { color = Color.argb(90, 255, 255, 255); strokeWidth = 0.9f },
            )
            canvas.drawText("NET INCOME", sumRect.left + 14f, divY + 20f, Paint(sumLbl).apply {
                color = c.gold
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            })
            canvas.drawText(FormatUtils.currencyExact(netBalance, currency), sumRect.right - 14f, divY + 21f, Paint(sumVal).apply {
                textSize = 14f
            })

            // Signature area left of summary box
            val sigY = y + (sumBoxH - 22f)
            canvas.drawLine(MARGIN, sigY, MARGIN + 135f, sigY, paintLine)
            canvas.drawText("Prepared By", MARGIN, sigY + 13f, paintMuted)
            canvas.drawLine(MARGIN + 155f, sigY, MARGIN + 290f, sigY, paintLine)
            canvas.drawText("Owner / Manager Signature", MARGIN + 155f, sigY + 13f, paintMuted)

            drawFooter()
            document.finishPage(page)

            val dir = File(context.filesDir, "invoices").apply { mkdirs() }
            val safeName = "Statement_${monthKey.replace("-", "_")}.pdf"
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

    private fun truncate(text: String, maxLen: Int): String =
        if (text.length <= maxLen) text else text.take(maxLen - 1) + "…"
}

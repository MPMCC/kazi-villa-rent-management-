package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object FormatUtils {
    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    /**
     * Post-paid rent is collected after the month ends (e.g., December rent is collected in January).
     * Opens on the previous month for days 1..25, and switches to the current calendar month from the 26th onward
     * when auto-billing unlocks.
     */
    fun defaultBillingMonthKey(cal: Calendar = Calendar.getInstance()): String {
        val current = String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
        )
        return if (cal.get(Calendar.DAY_OF_MONTH) >= AUTO_BILL_MIN_DAY_OF_MONTH) {
            current
        } else {
            shiftMonth(current, -1)
        }
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun recentMonthKeys(anchorMonthKey: String, count: Int = 6): List<String> =
        ((count - 1) downTo 0).map { offset -> shiftMonth(anchorMonthKey, -offset) }

    fun monthLabel(monthKey: String): String {
        val parser = SimpleDateFormat("yyyy-MM", Locale.US)
        val fmt = SimpleDateFormat("MMMM yyyy", Locale.US)
        return try {
            parser.parse(monthKey)?.let { fmt.format(it) } ?: monthKey
        } catch (_: Exception) {
            monthKey
        }
    }

    fun monthShortLabel(monthKey: String): String {
        val parser = SimpleDateFormat("yyyy-MM", Locale.US)
        val fmt = SimpleDateFormat("MMM", Locale.US)
        return try {
            parser.parse(monthKey)?.let { fmt.format(it) } ?: monthKey
        } catch (_: Exception) {
            monthKey
        }
    }

    const val DEFAULT_DUE_DAY_NEXT_MONTH = 10
    const val AUTO_BILL_MIN_DAY_OF_MONTH = 26 // Strictly after the 25th of the billing month

    fun dueDateForMonth(monthKey: String, dueDay: Int): String {
        val safeDay = dueDay.coerceIn(1, 28)
        return String.format(Locale.US, "%s-%02d", monthKey, safeDay)
    }

    /** Post-paid monthly rent due date: e.g., 2026-12 -> 2027-01-10. */
    fun nextMonthDueDate(billingMonthKey: String, dueDay: Int = DEFAULT_DUE_DAY_NEXT_MONTH): String {
        val nextMonth = shiftMonth(billingMonthKey, 1)
        return dueDateForMonth(nextMonth, dueDay)
    }

    /** Returns true if auto-generating bills for [billingMonthKey] is allowed (past month or after the 25th). */
    fun canAutoGenerateForMonth(billingMonthKey: String, todayCal: Calendar = Calendar.getInstance()): Boolean {
        val current = String.format(
            Locale.US,
            "%04d-%02d",
            todayCal.get(Calendar.YEAR),
            todayCal.get(Calendar.MONTH) + 1,
        )
        return when {
            billingMonthKey < current -> true
            billingMonthKey > current -> false
            else -> todayCal.get(Calendar.DAY_OF_MONTH) >= AUTO_BILL_MIN_DAY_OF_MONTH
        }
    }

    fun autoBillUnlockDate(billingMonthKey: String): String =
        dueDateForMonth(billingMonthKey, AUTO_BILL_MIN_DAY_OF_MONTH)

    fun invoiceNumber(monthKey: String, unitNumber: String): String {
        val cleanMonth = monthKey.replace("-", "")
        val cleanUnit = unitNumber.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(8)
        return "INV-$cleanMonth-${cleanUnit.ifBlank { "UNIT" }}"
    }

    fun currency(amount: Double, symbol: String = "৳"): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = 2
        }
        return if (amount < 0) "-$symbol${formatter.format(-amount)}" else "$symbol${formatter.format(amount)}"
    }

    fun currencyExact(amount: Double, symbol: String = "৳"): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return if (amount < 0) "-$symbol${formatter.format(-amount)}" else "$symbol${formatter.format(amount)}"
    }

    fun renderTemplate(
        template: String,
        tenantName: String,
        unitNumber: String,
        propertyName: String,
        monthKey: String,
        amountFormatted: String,
        dueDate: String,
    ): String = template
        .replace("{tenantName}", tenantName.ifBlank { "Tenant" })
        .replace("{unitNumber}", unitNumber)
        .replace("{propertyName}", propertyName.ifBlank { "your residence" })
        .replace("{month}", monthLabel(monthKey))
        .replace("{amount}", amountFormatted)
        .replace("{dueDate}", dueDate)

    fun formatTime12h(hour: Int, minute: Int): String {
        val amPm = if (hour < 12) "AM" else "PM"
        val h12 = when (val h = hour % 12) {
            0 -> 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", h12, minute, amPm)
    }

    fun normalizePhoneDigits(phone: String): String =
        phone.replace(Regex("[^0-9]"), "")

    fun formatEditableAmount(amount: Double): String {
        if (amount <= 0.0) return ""
        return if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
    }

    const val DEFAULT_PUBLIC_CONTACT_PHONE = "+8801820642875"
    const val DEFAULT_PUBLIC_TOLET_URL = "https://mahadi1993.github.io/kazi-villa-rent-management/to-let/"
    val PUBLIC_TOLET_URL: String
        get() = com.example.BuildConfig.PUBLIC_TOLET_URL.ifBlank { DEFAULT_PUBLIC_TOLET_URL }

    /**
     * Builds a short, human-readable share URL for a vacant flat (e.g. .../to-let/?f=2-A).
     * Falls back to the main To-Let house profile URL when [unitNumber] is blank.
     */
    fun vacantUnitShareUrl(unitNumber: String): String {
        val clean = unitNumber.trim().replace(Regex("\\s+"), "-")
        if (clean.isBlank()) return PUBLIC_TOLET_URL
        val encoded = java.net.URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
        return "$PUBLIC_TOLET_URL?f=$encoded"
    }

    fun buildVacantUnitAdText(
        propertyName: String,
        propertyAddress: String,
        contactPhone: String,
        unitNumber: String,
        floor: String,
        unitType: String,
        monthlyRent: Double,
        serviceCharge: Double,
        securityDeposit: Double,
        currencySymbol: String = "৳",
        description: String = "",
        listingId: String = "",
        availableFrom: String = "",
        isUpcoming: Boolean = false,
    ): String {
        val safeProp = propertyName.ifBlank { "Kazi Villa (কাজী ভিলা)" }
        val safePhone = contactPhone.ifBlank { DEFAULT_PUBLIC_CONTACT_PHONE }
        val url = if (unitNumber.isNotBlank()) {
            vacantUnitShareUrl(unitNumber)
        } else if (listingId.isNotBlank()) {
            "$PUBLIC_TOLET_URL?unit=$listingId"
        } else {
            PUBLIC_TOLET_URL
        }
        return buildString {
            appendLine(
                if (isUpcoming) "🏠 আগাম বাসা ভাড়া দেওয়া হবে (UPCOMING TO-LET) — $safeProp"
                else "🏠 বাসা ভাড়া দেওয়া হবে (TO-LET) — $safeProp"
            )
            appendLine("📌 ফ্ল্যাট: $unitNumber" +
                listOfNotNull(
                    floor.takeIf { it.isNotBlank() }?.let { "তলা: $it" },
                    unitType.takeIf { it.isNotBlank() },
                ).joinToString(" • ").let { if (it.isNotBlank()) " ($it)" else "" })
            if (availableFrom.isNotBlank()) {
                appendLine("📅 খালি হবে: $availableFrom")
            } else if (isUpcoming) {
                appendLine("📅 সামনে খালি হবে (আগাম বুকিং চলছে)")
            }
            appendLine("💰 মাসিক ভাড়া: ${currency(monthlyRent, currencySymbol)}")
            if (serviceCharge > 0) {
                appendLine("⚡ সার্ভিস চার্জ: ${currency(serviceCharge, currencySymbol)}")
            }
            if (securityDeposit > 0) {
                appendLine("🔐 অগ্রিম/জামানত: ${currency(securityDeposit, currencySymbol)}")
            }
            if (propertyAddress.isNotBlank()) {
                appendLine("📍 ঠিকানা: $propertyAddress")
            }
            if (description.isNotBlank()) {
                appendLine("📝 বিবরণ: $description")
            }
            appendLine("📞 বিস্তারিত জানতে যোগাযোগ করুন: $safePhone")
            append("🔗 অনলাইনে দেখুন: $url")
        }
    }

    private val MONTH_PREFIX_REGEX = Regex("^\\d{4}-\\d{2}")

    /**
     * Returns true if [unit] was occupied during [monthKey] ("YYYY-MM").
     * A unit is considered vacant for [monthKey] if its status is VACANT, if its `leaseStart`
     * falls in a later month, or if its `leaseEnd` fell in an earlier month.
     */
    fun isUnitOccupiedInMonth(unit: com.example.data.RentalUnit, monthKey: String): Boolean {
        if (!unit.occupied) return false
        if (!MONTH_PREFIX_REGEX.containsMatchIn(monthKey)) return true
        val targetMonth = monthKey.take(7)
        val start = unit.leaseStart.trim()
        if (MONTH_PREFIX_REGEX.containsMatchIn(start) && start.take(7) > targetMonth) {
            return false
        }
        val end = unit.leaseEnd.trim()
        if (MONTH_PREFIX_REGEX.containsMatchIn(end) && end.take(7) < targetMonth) {
            return false
        }
        return true
    }

    /**
     * Computes unpaid arrears from bills prior to [targetMonthKey] for [unitId].
     * When [unit] is provided:
     * - Returns 0.0 if [unit] was vacant during [targetMonthKey].
     * - Ignores prior bills earlier than the current tenant's `leaseStart` month so a previous tenant's
     *   balance before a vacancy does not roll onto a new lease.
     * Walks backwards chronologically and stops once a prior bill with `previousArrears > 0`
     * is encountered, because that bill already rolled older unpaid balances into its total.
     */
    fun calculatePreviousArrears(
        bills: List<com.example.data.RentBill>,
        unitId: String,
        targetMonthKey: String,
        unit: com.example.data.RentalUnit? = null,
    ): Double {
        if (unitId.isBlank() || targetMonthKey.isBlank()) return 0.0
        if (unit != null && !isUnitOccupiedInMonth(unit, targetMonthKey)) return 0.0
        val leaseStartMonth = unit?.takeIf { it.occupied }?.leaseStart?.trim()
            ?.takeIf { MONTH_PREFIX_REGEX.containsMatchIn(it) }
            ?.take(7)
        val priorBills = bills
            .filter { bill ->
                bill.unitId == unitId &&
                    bill.billingMonth < targetMonthKey &&
                    (leaseStartMonth == null || bill.billingMonth >= leaseStartMonth)
            }
            .sortedWith(
                compareByDescending<com.example.data.RentBill> { it.billingMonth }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
        var totalArrears = 0.0
        for (bill in priorBills) {
            totalArrears += bill.balanceDue
            if (bill.previousArrears > 0.0) {
                break
            }
        }
        return totalArrears.coerceAtLeast(0.0)
    }
}

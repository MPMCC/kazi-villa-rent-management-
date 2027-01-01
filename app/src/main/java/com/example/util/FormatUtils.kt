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
    private val STRICT_MONTH_REGEX = Regex("^\\d{4}-\\d{2}$")
    const val BASELINE_MONTH_KEY = "0000-00"
    private const val MAX_HISTORY_JSON_CHARS = 23500

    fun normalizeMonthKeyOrDefault(raw: String, fallback: String = defaultBillingMonthKey()): String {
        val candidate = raw.trim().take(7)
        if (STRICT_MONTH_REGEX.matches(candidate)) return candidate
        val fb = fallback.trim().take(7)
        return if (STRICT_MONTH_REGEX.matches(fb)) fb else currentMonthKey()
    }

    data class UnitMonthSnapshot(
        val buildingName: String = "",
        val monthlyRent: Double = 0.0,
        val serviceCharge: Double = 0.0,
        val securityDeposit: Double = 0.0,
        val dueDay: Long = DEFAULT_DUE_DAY_NEXT_MONTH.toLong(),
        val status: String = com.example.data.UnitOccupancyStatus.VACANT.name,
        val tenantName: String = "",
        val tenantPhone: String = "",
        val tenantEmail: String = "",
        val leaseStart: String = "",
        val leaseEnd: String = "",
    )

    data class ProfileMonthSnapshot(
        val propertyName: String = "Kazi Villa",
        val landlordName: String = "",
        val landlordPhone: String = "",
        val landlordEmail: String = "",
        val propertyAddress: String = "",
        val paymentInstructions: String = "",
    )

    private fun UnitMonthSnapshot.toMap(): Map<String, Any> = mapOf(
        "buildingName" to buildingName,
        "monthlyRent" to monthlyRent,
        "serviceCharge" to serviceCharge,
        "securityDeposit" to securityDeposit,
        "dueDay" to dueDay,
        "status" to status,
        "tenantName" to tenantName,
        "tenantPhone" to tenantPhone,
        "tenantEmail" to tenantEmail,
        "leaseStart" to leaseStart,
        "leaseEnd" to leaseEnd,
    )

    private fun unitSnapshotFromMap(m: Map<String, String>, fallback: com.example.data.RentalUnit): UnitMonthSnapshot =
        UnitMonthSnapshot(
            buildingName = m["buildingName"] ?: fallback.buildingName,
            monthlyRent = m["monthlyRent"]?.toDoubleOrNull()?.coerceIn(0.0, 100_000_000.0) ?: fallback.monthlyRent,
            serviceCharge = m["serviceCharge"]?.toDoubleOrNull()?.coerceIn(0.0, 100_000_000.0) ?: fallback.serviceCharge,
            securityDeposit = m["securityDeposit"]?.toDoubleOrNull()?.coerceIn(0.0, 100_000_000.0) ?: fallback.securityDeposit,
            dueDay = m["dueDay"]?.toLongOrNull()?.coerceIn(1L, 28L) ?: fallback.dueDay.coerceIn(1L, 28L),
            status = com.example.data.UnitOccupancyStatus.safeParse(m["status"] ?: fallback.status).name,
            tenantName = m["tenantName"] ?: fallback.tenantName,
            tenantPhone = m["tenantPhone"] ?: fallback.tenantPhone,
            tenantEmail = m["tenantEmail"] ?: fallback.tenantEmail,
            leaseStart = m["leaseStart"] ?: fallback.leaseStart,
            leaseEnd = m["leaseEnd"] ?: fallback.leaseEnd,
        )

    private fun snapshotFromUnit(unit: com.example.data.RentalUnit): UnitMonthSnapshot =
        UnitMonthSnapshot(
            buildingName = unit.buildingName.trim().take(100),
            monthlyRent = unit.monthlyRent.coerceIn(0.0, 100_000_000.0),
            serviceCharge = unit.serviceCharge.coerceIn(0.0, 100_000_000.0),
            securityDeposit = unit.securityDeposit.coerceIn(0.0, 100_000_000.0),
            dueDay = unit.dueDay.coerceIn(1L, 28L),
            status = com.example.data.UnitOccupancyStatus.safeParse(unit.status).name,
            tenantName = unit.tenantName.trim().take(100),
            tenantPhone = unit.tenantPhone.trim().take(40),
            tenantEmail = unit.tenantEmail.trim().take(120),
            leaseStart = unit.leaseStart.trim().take(20),
            leaseEnd = unit.leaseEnd.trim().take(20),
        )

    private fun applyUnitSnapshot(unit: com.example.data.RentalUnit, s: UnitMonthSnapshot): com.example.data.RentalUnit =
        unit.copy(
            buildingName = s.buildingName,
            monthlyRent = s.monthlyRent,
            serviceCharge = s.serviceCharge,
            securityDeposit = s.securityDeposit,
            dueDay = s.dueDay.coerceIn(1L, 28L),
            status = com.example.data.UnitOccupancyStatus.safeParse(s.status).name,
            tenantName = s.tenantName,
            tenantPhone = s.tenantPhone,
            tenantEmail = s.tenantEmail,
            leaseStart = s.leaseStart,
            leaseEnd = s.leaseEnd,
        )

    private fun ProfileMonthSnapshot.toMap(): Map<String, Any> = mapOf(
        "propertyName" to propertyName,
        "landlordName" to landlordName,
        "landlordPhone" to landlordPhone,
        "landlordEmail" to landlordEmail,
        "propertyAddress" to propertyAddress,
        "paymentInstructions" to paymentInstructions,
    )

    private fun profileSnapshotFromMap(
        m: Map<String, String>,
        fallback: com.example.data.LandlordProfile,
    ): ProfileMonthSnapshot = ProfileMonthSnapshot(
        propertyName = (m["propertyName"] ?: fallback.propertyName).ifBlank { "Kazi Villa" },
        landlordName = m["landlordName"] ?: fallback.landlordName,
        landlordPhone = m["landlordPhone"] ?: fallback.landlordPhone,
        landlordEmail = m["landlordEmail"] ?: fallback.landlordEmail,
        propertyAddress = m["propertyAddress"] ?: fallback.propertyAddress,
        paymentInstructions = m["paymentInstructions"] ?: fallback.paymentInstructions,
    )

    private fun snapshotFromProfile(profile: com.example.data.LandlordProfile): ProfileMonthSnapshot =
        ProfileMonthSnapshot(
            propertyName = profile.propertyName.trim().ifBlank { "Kazi Villa" }.take(100),
            landlordName = profile.landlordName.trim().take(100),
            landlordPhone = profile.landlordPhone.trim().take(40),
            landlordEmail = profile.landlordEmail.trim().take(120),
            propertyAddress = profile.propertyAddress.trim().take(250),
            paymentInstructions = profile.paymentInstructions.trim().take(400),
        )

    private fun applyProfileSnapshot(
        profile: com.example.data.LandlordProfile,
        s: ProfileMonthSnapshot,
    ): com.example.data.LandlordProfile = profile.copy(
        propertyName = s.propertyName.ifBlank { "Kazi Villa" },
        landlordName = s.landlordName,
        landlordPhone = s.landlordPhone,
        landlordEmail = s.landlordEmail,
        propertyAddress = s.propertyAddress,
        paymentInstructions = s.paymentInstructions,
    )

    // Pure-Kotlin nested JSON object-of-objects codec (works in both Android runtime and pure-JVM unit tests).
    private class PureJsonCursor(private val src: String) {
        var pos = 0

        fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun peek(): Char? {
            skipWs()
            return if (pos < src.length) src[pos] else null
        }

        fun readString(): String {
            skipWs()
            if (pos >= src.length || src[pos] != '"') return ""
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') break
                if (ch == '\\' && pos < src.length) {
                    val esc = src[pos++]
                    when (esc) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                if (code != null) {
                                    sb.append(code.toChar())
                                    pos += 4
                                }
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun skipValue() {
            when (peek()) {
                '"' -> readString()
                '{' -> {
                    pos++
                    while (pos < src.length) {
                        if (peek() == '}') {
                            pos++
                            return
                        }
                        readString()
                        skipWs()
                        if (pos < src.length && src[pos] == ':') pos++
                        skipValue()
                        if (peek() == ',') pos++
                    }
                }
                '[' -> {
                    pos++
                    while (pos < src.length) {
                        if (peek() == ']') {
                            pos++
                            return
                        }
                        skipValue()
                        if (peek() == ',') pos++
                    }
                }
                else -> {
                    while (pos < src.length && src[pos] != ',' && src[pos] != '}' && src[pos] != ']' && !src[pos].isWhitespace()) {
                        pos++
                    }
                }
            }
        }

        fun readScalarAsString(): String? {
            return when (peek()) {
                '"' -> readString()
                '{', '[' -> {
                    skipValue()
                    null
                }
                'n' -> {
                    skipValue()
                    null
                }
                else -> {
                    val start = pos
                    while (pos < src.length && src[pos] != ',' && src[pos] != '}' && src[pos] != ']' && !src[pos].isWhitespace()) {
                        pos++
                    }
                    src.substring(start, pos).takeIf { it.isNotEmpty() && it != "null" }
                }
            }
        }

        fun readFlatObject(): Map<String, String> {
            skipWs()
            if (pos >= src.length || src[pos] != '{') {
                skipValue()
                return emptyMap()
            }
            pos++
            val result = linkedMapOf<String, String>()
            while (pos < src.length) {
                val p = peek() ?: break
                if (p == '}') {
                    pos++
                    break
                }
                val key = readString()
                skipWs()
                if (pos < src.length && src[pos] == ':') pos++
                val v = readScalarAsString()
                if (key.isNotEmpty() && v != null) {
                    result[key] = v
                }
                if (peek() == ',') pos++
            }
            return result
        }

        fun readNestedObject(): Map<String, Map<String, String>> {
            skipWs()
            if (pos >= src.length || src[pos] != '{') return emptyMap()
            pos++
            val result = linkedMapOf<String, Map<String, String>>()
            while (pos < src.length) {
                val p = peek() ?: break
                if (p == '}') {
                    pos++
                    break
                }
                val key = readString()
                skipWs()
                if (pos < src.length && src[pos] == ':') pos++
                val inner = readFlatObject()
                if (key.isNotEmpty() && inner.isNotEmpty()) {
                    result[key] = inner
                }
                if (peek() == ',') pos++
            }
            return result
        }
    }

    private fun escapeJsonString(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        sb.append('"')
        for (ch in raw) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun encodeNestedJson(entries: Map<String, Map<String, Any>>): String {
        if (entries.isEmpty()) return ""
        val ordered = entries.toSortedMap()
        fun buildFor(map: Map<String, Map<String, Any>>): String = buildString {
            append('{')
            var firstMonth = true
            for ((mk, fields) in map) {
                if (!firstMonth) append(',')
                firstMonth = false
                append(escapeJsonString(mk)).append(":{")
                var firstField = true
                for ((k, v) in fields) {
                    if (!firstField) append(',')
                    firstField = false
                    append(escapeJsonString(k)).append(':')
                    when (v) {
                        is Number -> {
                            if (v is Double && v % 1.0 == 0.0 && v >= Long.MIN_VALUE.toDouble() && v <= Long.MAX_VALUE.toDouble()) {
                                append(v.toLong())
                            } else {
                                append(v.toString())
                            }
                        }
                        is Boolean -> append(if (v) "true" else "false")
                        else -> append(escapeJsonString(v.toString()))
                    }
                }
                append('}')
            }
            append('}')
        }
        var current = ordered
        var encoded = buildFor(current)
        while (encoded.length > MAX_HISTORY_JSON_CHARS && current.size > 1) {
            val dropKey = current.keys.firstOrNull { it != BASELINE_MONTH_KEY } ?: current.keys.first()
            current = current.filterKeys { it != dropKey }.toSortedMap()
            encoded = buildFor(current)
        }
        return if (encoded.length <= MAX_HISTORY_JSON_CHARS) encoded else ""
    }

    fun parseUnitHistory(unit: com.example.data.RentalUnit): Map<String, UnitMonthSnapshot> {
        val raw = unit.monthlyHistory.trim()
        if (raw.isEmpty() || !raw.startsWith("{")) return emptyMap()
        val parsed = runCatching { PureJsonCursor(raw).readNestedObject() }.getOrDefault(emptyMap())
        val result = linkedMapOf<String, UnitMonthSnapshot>()
        for ((mk, fields) in parsed) {
            if (mk == BASELINE_MONTH_KEY || STRICT_MONTH_REGEX.matches(mk)) {
                result[mk] = unitSnapshotFromMap(fields, unit)
            }
        }
        return result
    }

    fun resolveUnitForMonth(unit: com.example.data.RentalUnit, monthKey: String): com.example.data.RentalUnit {
        if (unit.monthlyHistory.isBlank() || !MONTH_PREFIX_REGEX.containsMatchIn(monthKey)) return unit
        val target = monthKey.trim().take(7)
        val history = parseUnitHistory(unit)
        if (history.isEmpty()) return unit
        val bestKey = history.keys.filter { it <= target }.maxOrNull() ?: return unit
        val snap = history[bestKey] ?: return unit
        return applyUnitSnapshot(unit, snap)
    }

    fun applyUnitUpdateForMonth(
        before: com.example.data.RentalUnit?,
        edited: com.example.data.RentalUnit,
        effectiveMonth: String,
    ): com.example.data.RentalUnit {
        val effMonth = normalizeMonthKeyOrDefault(effectiveMonth)
        val baseForHistory = before ?: edited
        val history = parseUnitHistory(baseForHistory).toMutableMap()
        if (before != null && history.keys.none { it < effMonth }) {
            history[BASELINE_MONTH_KEY] = snapshotFromUnit(before)
        }
        history[effMonth] = snapshotFromUnit(edited)
        val latest = history.maxByOrNull { it.key }?.value ?: snapshotFromUnit(edited)
        val encoded = encodeNestedJson(history.mapValues { it.value.toMap() })
        return applyUnitSnapshot(edited, latest).copy(monthlyHistory = encoded)
    }

    fun parseProfileHistory(profile: com.example.data.LandlordProfile): Map<String, ProfileMonthSnapshot> {
        val raw = profile.monthlyHistory.trim()
        if (raw.isEmpty() || !raw.startsWith("{")) return emptyMap()
        val parsed = runCatching { PureJsonCursor(raw).readNestedObject() }.getOrDefault(emptyMap())
        val result = linkedMapOf<String, ProfileMonthSnapshot>()
        for ((mk, fields) in parsed) {
            if (mk == BASELINE_MONTH_KEY || STRICT_MONTH_REGEX.matches(mk)) {
                result[mk] = profileSnapshotFromMap(fields, profile)
            }
        }
        return result
    }

    fun resolveProfileForMonth(
        profile: com.example.data.LandlordProfile,
        monthKey: String,
    ): com.example.data.LandlordProfile {
        if (profile.monthlyHistory.isBlank() || !MONTH_PREFIX_REGEX.containsMatchIn(monthKey)) return profile
        val target = monthKey.trim().take(7)
        val history = parseProfileHistory(profile)
        if (history.isEmpty()) return profile
        val bestKey = history.keys.filter { it <= target }.maxOrNull() ?: return profile
        val snap = history[bestKey] ?: return profile
        return applyProfileSnapshot(profile, snap)
    }

    fun applyProfileUpdateForMonth(
        before: com.example.data.LandlordProfile?,
        edited: com.example.data.LandlordProfile,
        effectiveMonth: String,
    ): com.example.data.LandlordProfile {
        val effMonth = normalizeMonthKeyOrDefault(effectiveMonth)
        val baseForHistory = before ?: edited
        val history = parseProfileHistory(baseForHistory).toMutableMap()
        if (before != null && history.keys.none { it < effMonth }) {
            history[BASELINE_MONTH_KEY] = snapshotFromProfile(before)
        }
        history[effMonth] = snapshotFromProfile(edited)
        val latest = history.maxByOrNull { it.key }?.value ?: snapshotFromProfile(edited)
        val encoded = encodeNestedJson(history.mapValues { it.value.toMap() })
        return applyProfileSnapshot(edited, latest).copy(monthlyHistory = encoded)
    }

    /**
     * Returns true if [unit] was occupied during [monthKey] ("YYYY-MM").
     * Resolves month-specific snapshot history before checking status and lease dates so
     * future-month changes never alter past months' occupancy.
     */
    fun isUnitOccupiedInMonth(unit: com.example.data.RentalUnit, monthKey: String): Boolean {
        val resolved = resolveUnitForMonth(unit, monthKey)
        if (!resolved.occupied) return false
        if (!MONTH_PREFIX_REGEX.containsMatchIn(monthKey)) return true
        val targetMonth = monthKey.take(7)
        val start = resolved.leaseStart.trim()
        if (MONTH_PREFIX_REGEX.containsMatchIn(start) && start.take(7) > targetMonth) {
            return false
        }
        val end = resolved.leaseEnd.trim()
        if (MONTH_PREFIX_REGEX.containsMatchIn(end) && end.take(7) < targetMonth) {
            return false
        }
        return true
    }

    /**
     * Returns true if [monthKey] ("YYYY-MM") is the tenant's scheduled move-out month
     * (unit is occupied in [monthKey] and `leaseEnd` falls inside [monthKey]).
     */
    fun isMoveOutMonth(unit: com.example.data.RentalUnit?, monthKey: String): Boolean {
        if (unit == null || !MONTH_PREFIX_REGEX.containsMatchIn(monthKey)) return false
        val targetMonth = monthKey.trim().take(7)
        val resolved = resolveUnitForMonth(unit, targetMonth)
        if (!isUnitOccupiedInMonth(resolved, targetMonth)) return false
        val end = resolved.leaseEnd.trim()
        return MONTH_PREFIX_REGEX.containsMatchIn(end) && end.take(7) == targetMonth
    }

    /**
     * Calculates the automatic security deposit deduction for a move-out month,
     * capped at [grossAfterDiscount] and the unit's recorded `securityDeposit`.
     */
    fun suggestedDepositDeduction(
        unit: com.example.data.RentalUnit?,
        monthKey: String,
        grossAfterDiscount: Double,
    ): Double {
        if (unit == null || !MONTH_PREFIX_REGEX.containsMatchIn(monthKey)) return 0.0
        val targetMonth = monthKey.trim().take(7)
        val resolved = resolveUnitForMonth(unit, targetMonth)
        if (!isMoveOutMonth(resolved, targetMonth)) return 0.0
        val heldDeposit = resolved.securityDeposit.coerceAtLeast(0.0)
        if (heldDeposit <= 0.0) return 0.0
        return minOf(heldDeposit, grossAfterDiscount.coerceAtLeast(0.0))
    }

    /**
     * Computes unpaid arrears from bills prior to [targetMonthKey] for [unitId].
     * When [unit] is provided:
     * - Resolves [unit] for [targetMonthKey] so past-month history is preserved.
     * - Returns 0.0 if [unit] was vacant during [targetMonthKey].
     * - Ignores prior bills earlier than the current tenant's `leaseStart` month so a previous tenant's
     *   balance before a vacancy does not roll onto a new lease.
     */
    fun calculatePreviousArrears(
        bills: List<com.example.data.RentBill>,
        unitId: String,
        targetMonthKey: String,
        unit: com.example.data.RentalUnit? = null,
    ): Double {
        if (unitId.isBlank() || targetMonthKey.isBlank()) return 0.0
        val resolvedUnit = unit?.let { resolveUnitForMonth(it, targetMonthKey) }
        if (resolvedUnit != null && !isUnitOccupiedInMonth(resolvedUnit, targetMonthKey)) return 0.0
        val leaseStartMonth = resolvedUnit?.takeIf { it.occupied }?.leaseStart?.trim()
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

    data class MonthlyFinanceRollup(
        val rentIncome: Double,
        val extraIncome: Double,
        val totalIncome: Double,
        val totalExpense: Double,
        val previousSavedCarry: Double,
        val monthlyBalance: Double,
        val netIncome: Double,
    )

    /**
     * Computes monthly income, expenses, and cumulative positive savings carry-forward for [monthKey].
     * - House rent collected (`bills.filter { it.billingMonth == mk }.sumOf { it.paidAmount }`) is the core income.
     * - Non-bill manual `INCOME` ledger entries (`tx.billId.isBlank()`) are added as extra income without double-counting.
     * - All `EXPENSE` ledger entries in the month are deducted.
     * - Any positive saved surplus from prior months carries forward into the next month's net income;
     *   deficits do not carry forward negative savings (`coerceAtLeast(0.0)`).
     */
    fun computeMonthlyFinanceRollup(
        bills: List<com.example.data.RentBill>,
        transactions: List<com.example.data.LedgerTransaction>,
        monthKey: String,
    ): MonthlyFinanceRollup {
        val normalizedTarget = monthKey.trim().take(7)

        fun rentIncomeFor(mk: String): Double = bills
            .filter { it.billingMonth.trim().take(7) == mk }
            .sumOf { it.paidAmount.coerceAtLeast(0.0) }

        fun extraIncomeFor(mk: String): Double = transactions
            .filter {
                it.monthKey.trim().take(7) == mk &&
                    it.typeEnum == com.example.data.TransactionType.INCOME &&
                    it.billId.isBlank()
            }
            .sumOf { it.amount.coerceAtLeast(0.0) }

        fun expenseFor(mk: String): Double = transactions
            .filter {
                it.monthKey.trim().take(7) == mk &&
                    it.typeEnum == com.example.data.TransactionType.EXPENSE
            }
            .sumOf { it.amount.coerceAtLeast(0.0) }

        val priorMonths = (
            bills.map { it.billingMonth.trim() } +
                transactions.map { it.monthKey.trim() }
            )
            .filter { MONTH_PREFIX_REGEX.containsMatchIn(it) }
            .map { it.take(7) }
            .distinct()
            .filter { MONTH_PREFIX_REGEX.containsMatchIn(normalizedTarget) && it < normalizedTarget }
            .sorted()

        var runningSaved = 0.0
        for (mk in priorMonths) {
            val inc = rentIncomeFor(mk) + extraIncomeFor(mk)
            val exp = expenseFor(mk)
            runningSaved = (runningSaved + inc - exp).coerceAtLeast(0.0)
        }

        val rentInc = rentIncomeFor(normalizedTarget)
        val extraInc = extraIncomeFor(normalizedTarget)
        val totalInc = rentInc + extraInc
        val totalExp = expenseFor(normalizedTarget)
        val monthlyBalance = totalInc - totalExp
        val netInc = runningSaved + monthlyBalance

        return MonthlyFinanceRollup(
            rentIncome = rentInc,
            extraIncome = extraInc,
            totalIncome = totalInc,
            totalExpense = totalExp,
            previousSavedCarry = runningSaved,
            monthlyBalance = monthlyBalance,
            netIncome = netInc,
        )
    }
}


package com.example

import com.example.util.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun versionComparison_detectsNewerReleases() {
        assertTrue(AppUpdateChecker.isVersionNewer("1.0", "v1.0.5"))
        assertTrue(AppUpdateChecker.isVersionNewer("1.0.9", "v1.0.10"))
        assertTrue(AppUpdateChecker.isVersionNewer("1.0.5", "v1.1"))
        assertTrue(AppUpdateChecker.isVersionNewer("1.0", "2.0.0"))
        assertFalse(AppUpdateChecker.isVersionNewer("1.0", "v1.0"))
        assertFalse(AppUpdateChecker.isVersionNewer("1.0.10", "v1.0.9"))
        assertFalse(AppUpdateChecker.isVersionNewer("1.0.5", "v1.0.5-beta"))
        assertFalse(AppUpdateChecker.isVersionNewer("1.0", ""))
    }

    @Test
    fun normalizeVersionLabel_stripsLeadingPrefix() {
        assertEquals("1.0.12", AppUpdateChecker.normalizeVersionLabel("v1.0.12"))
        assertEquals("2.0", AppUpdateChecker.normalizeVersionLabel(" V2.0 "))
    }

    @Test
    fun normalizeWhatsAppPhone_handlesBangladeshNumbers() {
        assertEquals("8801712345678", com.example.notifications.MessagingDispatcher.normalizeWhatsAppPhone("01712-345678"))
        assertEquals("8801712345678", com.example.notifications.MessagingDispatcher.normalizeWhatsAppPhone("+8801712345678"))
        assertEquals("8801712345678", com.example.notifications.MessagingDispatcher.normalizeWhatsAppPhone("008801712345678"))
    }

    @Test
    fun calculatePreviousArrears_carriesUnpaidWithoutDoubleCounting() {
        val novBill = com.example.data.RentBill(
            id = "b1",
            unitId = "u1",
            billingMonth = "2026-11",
            baseRent = 5000.0,
            previousArrears = 0.0,
            totalAmount = 5000.0,
            paidAmount = 2000.0,
        )
        // Dec carried 3000 from Nov, so Dec total is 8000 (none paid yet)
        val decBill = com.example.data.RentBill(
            id = "b2",
            unitId = "u1",
            billingMonth = "2026-12",
            baseRent = 5000.0,
            previousArrears = 3000.0,
            totalAmount = 8000.0,
            paidAmount = 0.0,
        )
        // Different unit should be ignored
        val otherUnitBill = com.example.data.RentBill(
            id = "b3",
            unitId = "u2",
            billingMonth = "2026-12",
            totalAmount = 9000.0,
            paidAmount = 0.0,
        )
        val decTarget = com.example.util.FormatUtils.calculatePreviousArrears(listOf(novBill, otherUnitBill), "u1", "2026-12")
        assertEquals(3000.0, decTarget, 0.01)

        // Jan should carry 8000 from Dec, NOT 8000 + 3000 = 11000
        val janTarget = com.example.util.FormatUtils.calculatePreviousArrears(listOf(novBill, decBill, otherUnitBill), "u1", "2027-01")
        assertEquals(8000.0, janTarget, 0.01)

        // If Dec was paid in full (8000), Jan arrears should be 0 even if Nov still had balanceDue recorded
        val decPaid = decBill.copy(paidAmount = 8000.0)
        val janPaidTarget = com.example.util.FormatUtils.calculatePreviousArrears(listOf(novBill, decPaid), "u1", "2027-01")
        assertEquals(0.0, janPaidTarget, 0.01)

        // Two prior bills where neither carried arrears yet -> sum both
        val decWithoutRollover = decBill.copy(previousArrears = 0.0, totalAmount = 5000.0, paidAmount = 1000.0)
        val janSummed = com.example.util.FormatUtils.calculatePreviousArrears(listOf(novBill, decWithoutRollover), "u1", "2027-01")
        assertEquals(7000.0, janSummed, 0.01)
    }

    @Test
    fun defaultBillingMonthKey_usesPreviousMonthBeforeDay26() {
        fun calOf(year: Int, month1Based: Int, day: Int) = java.util.Calendar.getInstance().apply {
            set(year, month1Based - 1, day, 12, 0, 0)
        }
        assertEquals("2026-12", com.example.util.FormatUtils.defaultBillingMonthKey(calOf(2027, 1, 1)))
        assertEquals("2026-12", com.example.util.FormatUtils.defaultBillingMonthKey(calOf(2027, 1, 25)))
        assertEquals("2027-01", com.example.util.FormatUtils.defaultBillingMonthKey(calOf(2027, 1, 26)))
        assertEquals("2026-12", com.example.util.FormatUtils.defaultBillingMonthKey(calOf(2026, 12, 26)))
        assertEquals("2026-11", com.example.util.FormatUtils.defaultBillingMonthKey(calOf(2026, 12, 10)))
    }

    @Test
    fun vacantUnitShareUrl_producesShortReadableLink() {
        val url = com.example.util.FormatUtils.vacantUnitShareUrl("2-A")
        assertEquals("${com.example.util.FormatUtils.PUBLIC_TOLET_URL}?f=2-A", url)

        val ad = com.example.util.FormatUtils.buildVacantUnitAdText(
            propertyName = "Kazi Villa",
            propertyAddress = "Dhaka",
            contactPhone = "+8801820642875",
            unitNumber = "3-B",
            floor = "3rd",
            unitType = "2 Bed",
            monthlyRent = 8000.0,
            serviceCharge = 500.0,
            securityDeposit = 16000.0,
            listingId = "veryLongOwnerUid1234567890_unitDocId987654321",
        )
        assertTrue(ad.contains("?f=3-B"))
        assertFalse(ad.contains("veryLongOwnerUid1234567890"))
    }

    @Test
    fun updateChecker_validatesRepoAndClassifiesHttpErrors() {
        assertTrue(AppUpdateChecker.isValidRepoFormat("mpmcc/kazi-villa-rent-management"))
        assertTrue(AppUpdateChecker.isValidRepoFormat("mahadi1993/kazi-villa-rent-management"))
        assertFalse(AppUpdateChecker.isValidRepoFormat(""))
        assertFalse(AppUpdateChecker.isValidRepoFormat("no-slash-here"))
        assertFalse(AppUpdateChecker.isValidRepoFormat("owner/repo/extra"))
        assertFalse(AppUpdateChecker.isValidRepoFormat("owner/bad repo"))

        assertEquals(com.example.util.UnavailableReason.NOT_FOUND, AppUpdateChecker.classifyHttpError(404))
        assertEquals(com.example.util.UnavailableReason.RATE_LIMITED, AppUpdateChecker.classifyHttpError(403))
        assertEquals(com.example.util.UnavailableReason.RATE_LIMITED, AppUpdateChecker.classifyHttpError(429))
        assertEquals(com.example.util.UnavailableReason.NETWORK, AppUpdateChecker.classifyHttpError(500))
    }

    @Test
    fun isUnitOccupiedInMonth_excludesVacantStatusAndOutOfRangeLeases() {
        val vacantUnit = com.example.data.RentalUnit(
            id = "u_vac",
            status = com.example.data.UnitOccupancyStatus.VACANT.name,
            monthlyRent = 5000.0,
        )
        assertFalse(com.example.util.FormatUtils.isUnitOccupiedInMonth(vacantUnit, "2026-12"))

        // Tenant moved in January 2027 -> flat was vacant in December 2026
        val futureStartUnit = com.example.data.RentalUnit(
            id = "u_fut",
            status = com.example.data.UnitOccupancyStatus.OCCUPIED.name,
            leaseStart = "2027-01-01",
            monthlyRent = 6000.0,
        )
        assertFalse(com.example.util.FormatUtils.isUnitOccupiedInMonth(futureStartUnit, "2026-12"))
        assertTrue(com.example.util.FormatUtils.isUnitOccupiedInMonth(futureStartUnit, "2027-01"))

        // Tenant left November 2026 -> flat was vacant in December 2026
        val endedLeaseUnit = com.example.data.RentalUnit(
            id = "u_end",
            status = com.example.data.UnitOccupancyStatus.OCCUPIED.name,
            leaseStart = "2026-01-01",
            leaseEnd = "2026-11-30",
            monthlyRent = 6000.0,
        )
        assertTrue(com.example.util.FormatUtils.isUnitOccupiedInMonth(endedLeaseUnit, "2026-11"))
        assertFalse(com.example.util.FormatUtils.isUnitOccupiedInMonth(endedLeaseUnit, "2026-12"))

        // Unpaid bill from previous tenant before vacancy should not roll onto vacant month or new tenant
        val oldTenantUnpaid = com.example.data.RentBill(
            id = "old_b1",
            unitId = "u_fut",
            billingMonth = "2026-10",
            totalAmount = 6000.0,
            paidAmount = 0.0,
        )
        assertEquals(
            0.0,
            com.example.util.FormatUtils.calculatePreviousArrears(listOf(oldTenantUnpaid), "u_fut", "2026-12", futureStartUnit),
            0.01,
        )
        assertEquals(
            0.0,
            com.example.util.FormatUtils.calculatePreviousArrears(listOf(oldTenantUnpaid), "u_fut", "2027-01", futureStartUnit),
            0.01,
        )

        // New tenant's own unpaid Jan bill SHOULD roll into Feb
        val janUnpaid = com.example.data.RentBill(
            id = "new_b1",
            unitId = "u_fut",
            billingMonth = "2027-01",
            totalAmount = 6000.0,
            paidAmount = 2000.0,
        )
        assertEquals(
            4000.0,
            com.example.util.FormatUtils.calculatePreviousArrears(listOf(oldTenantUnpaid, janUnpaid), "u_fut", "2027-02", futureStartUnit),
            0.01,
        )
    }

    @Test
    fun computeMonthlyFinanceRollup_usesHouseRentAsIncomeAndCarriesPositiveSavings() {
        val bills = listOf(
            // Oct: 10,000 rent collected, 4,000 expense -> 6,000 saved
            com.example.data.RentBill(id = "b_oct", billingMonth = "2026-10", totalAmount = 10000.0, paidAmount = 10000.0),
            // Nov: 5,000 rent collected, 7,000 expense -> net this month -2,000, but 6,000 saved -> 4,000 remains
            com.example.data.RentBill(id = "b_nov", billingMonth = "2026-11", totalAmount = 8000.0, paidAmount = 5000.0),
            // Dec: 12,000 rent collected, 2,000 expense -> 4,000 carried + 10,000 = 14,000 net income
            com.example.data.RentBill(id = "b_dec", billingMonth = "2026-12", totalAmount = 12000.0, paidAmount = 12000.0),
        )
        val txs = listOf(
            // Bill-linked income (even if logged in wrong calendar monthKey!) must NOT double count
            com.example.data.LedgerTransaction(
                id = "tx_rent_oct",
                type = com.example.data.TransactionType.INCOME.name,
                category = "Rent",
                amount = 10000.0,
                monthKey = "2026-10",
                billId = "b_oct",
            ),
            com.example.data.LedgerTransaction(
                id = "tx_rent_dec_late",
                type = com.example.data.TransactionType.INCOME.name,
                category = "Rent",
                amount = 12000.0,
                monthKey = "2027-01",
                billId = "b_dec",
            ),
            // Extra manual income without billId SHOULD add
            com.example.data.LedgerTransaction(
                id = "tx_parking_dec",
                type = com.example.data.TransactionType.INCOME.name,
                category = "Parking",
                amount = 1000.0,
                monthKey = "2026-12",
                billId = "",
            ),
            com.example.data.LedgerTransaction(
                id = "tx_exp_oct",
                type = com.example.data.TransactionType.EXPENSE.name,
                category = "Repairs",
                amount = 4000.0,
                monthKey = "2026-10",
            ),
            com.example.data.LedgerTransaction(
                id = "tx_exp_nov",
                type = com.example.data.TransactionType.EXPENSE.name,
                category = "Utilities",
                amount = 7000.0,
                monthKey = "2026-11",
            ),
            com.example.data.LedgerTransaction(
                id = "tx_exp_dec",
                type = com.example.data.TransactionType.EXPENSE.name,
                category = "Cleaning",
                amount = 2000.0,
                monthKey = "2026-12",
            ),
        )

        val oct = com.example.util.FormatUtils.computeMonthlyFinanceRollup(bills, txs, "2026-10")
        assertEquals(0.0, oct.previousSavedCarry, 0.01)
        assertEquals(10000.0, oct.totalIncome, 0.01)
        assertEquals(4000.0, oct.totalExpense, 0.01)
        assertEquals(6000.0, oct.netIncome, 0.01)

        val nov = com.example.util.FormatUtils.computeMonthlyFinanceRollup(bills, txs, "2026-11")
        assertEquals(6000.0, nov.previousSavedCarry, 0.01)
        assertEquals(5000.0, nov.totalIncome, 0.01)
        assertEquals(7000.0, nov.totalExpense, 0.01)
        assertEquals(-2000.0, nov.monthlyBalance, 0.01)
        assertEquals(4000.0, nov.netIncome, 0.01)

        val dec = com.example.util.FormatUtils.computeMonthlyFinanceRollup(bills, txs, "2026-12")
        assertEquals(4000.0, dec.previousSavedCarry, 0.01)
        assertEquals(12000.0, dec.rentIncome, 0.01)
        assertEquals(1000.0, dec.extraIncome, 0.01)
        assertEquals(13000.0, dec.totalIncome, 0.01)
        assertEquals(2000.0, dec.totalExpense, 0.01)
        assertEquals(15000.0, dec.netIncome, 0.01)

        // Jan has no Dec bill double-counting; carries 15,000 from Dec
        val jan = com.example.util.FormatUtils.computeMonthlyFinanceRollup(bills, txs, "2027-01")
        assertEquals(15000.0, jan.previousSavedCarry, 0.01)
        assertEquals(0.0, jan.totalIncome, 0.01)
        assertEquals(15000.0, jan.netIncome, 0.01)

        // Unrelated deficit month before any savings should NOT carry negative balance forward
        val deficitFirst = com.example.util.FormatUtils.computeMonthlyFinanceRollup(
            bills = emptyList(),
            transactions = listOf(
                com.example.data.LedgerTransaction(
                    id = "d1",
                    type = com.example.data.TransactionType.EXPENSE.name,
                    amount = 3000.0,
                    monthKey = "2026-08",
                )
            ),
            monthKey = "2026-09",
        )
        assertEquals(0.0, deficitFirst.previousSavedCarry, 0.01)
    }

    @Test
    fun unitMonthlyTimeline_preservesEarlierMonthsWhenFutureMonthUpdated() {
        val originalDec = com.example.data.RentalUnit(
            id = "u_2a",
            unitNumber = "2-A",
            buildingName = "কাজী ভিলা",
            monthlyRent = 8000.0,
            serviceCharge = 500.0,
            status = com.example.data.UnitOccupancyStatus.OCCUPIED.name,
            tenantName = "কামাল উদ্দিন",
            tenantPhone = "01711000000",
            leaseStart = "2026-01-01",
        )

        // Increase rent + switch tenant starting January 2027
        val editedForJan = originalDec.copy(
            monthlyRent = 10000.0,
            serviceCharge = 700.0,
            tenantName = "নতুন ভাড়াটিয়া (জামাল)",
            tenantPhone = "01811000000",
            leaseStart = "2027-01-01",
        )
        val storedAfterJanUpdate = com.example.util.FormatUtils.applyUnitUpdateForMonth(
            before = originalDec,
            edited = editedForJan,
            effectiveMonth = "2027-01",
        )

        // Top-level carries latest (2027-01)
        assertEquals(10000.0, storedAfterJanUpdate.monthlyRent, 0.01)
        assertEquals("নতুন ভাড়াটিয়া (জামাল)", storedAfterJanUpdate.tenantName)

        // December 2026 MUST retain the old rent, service charge, and tenant!
        val decResolved = com.example.util.FormatUtils.resolveUnitForMonth(storedAfterJanUpdate, "2026-12")
        assertEquals(8000.0, decResolved.monthlyRent, 0.01)
        assertEquals(500.0, decResolved.serviceCharge, 0.01)
        assertEquals("কামাল উদ্দিন", decResolved.tenantName)
        assertTrue(com.example.util.FormatUtils.isUnitOccupiedInMonth(storedAfterJanUpdate, "2026-12"))

        // January & February 2027 reflect the new rent & tenant
        val janResolved = com.example.util.FormatUtils.resolveUnitForMonth(storedAfterJanUpdate, "2027-01")
        assertEquals(10000.0, janResolved.monthlyRent, 0.01)
        assertEquals(700.0, janResolved.serviceCharge, 0.01)
        val febResolved = com.example.util.FormatUtils.resolveUnitForMonth(storedAfterJanUpdate, "2027-02")
        assertEquals(10000.0, febResolved.monthlyRent, 0.01)
        assertEquals("নতুন ভাড়াটিয়া (জামাল)", febResolved.tenantName)

        // Editing December 2026 later MUST NOT clobber January 2027's scheduled update
        val decPatch = decResolved.copy(monthlyRent = 8500.0)
        val afterDecBackEdit = com.example.util.FormatUtils.applyUnitUpdateForMonth(
            before = storedAfterJanUpdate,
            edited = decPatch,
            effectiveMonth = "2026-12",
        )
        assertEquals(8500.0, com.example.util.FormatUtils.resolveUnitForMonth(afterDecBackEdit, "2026-12").monthlyRent, 0.01)
        assertEquals(8000.0, com.example.util.FormatUtils.resolveUnitForMonth(afterDecBackEdit, "2026-11").monthlyRent, 0.01)
        assertEquals(10000.0, com.example.util.FormatUtils.resolveUnitForMonth(afterDecBackEdit, "2027-01").monthlyRent, 0.01)
    }

    @Test
    fun profileMonthlyTimeline_preservesEarlierMonthsWhenOwnerChangesForNextMonth() {
        val originalProfile = com.example.data.LandlordProfile(
            userId = "ws1",
            propertyName = "KAZI VILLA",
            landlordName = "কাজী বশির আহমেদ",
            landlordPhone = "+8801820642875",
            propertyAddress = "Cumilla",
            paymentInstructions = "bKash 01820642875",
        )

        // Next month (2027-01) landlord changes
        val nextOwner = originalProfile.copy(
            landlordName = "কাজী সিয়াম",
            landlordPhone = "01812238476",
            paymentInstructions = "Nagad 01812238476",
        )
        val savedAfterChange = com.example.util.FormatUtils.applyProfileUpdateForMonth(
            before = originalProfile,
            edited = nextOwner,
            effectiveMonth = "2027-01",
        )

        // Earlier month (2026-12) still shows previous owner & phone in bills/PDFs
        val decProfile = com.example.util.FormatUtils.resolveProfileForMonth(savedAfterChange, "2026-12")
        assertEquals("কাজী বশির আহমেদ", decProfile.landlordName)
        assertEquals("+8801820642875", decProfile.landlordPhone)
        assertEquals("bKash 01820642875", decProfile.paymentInstructions)

        // Effective month (2027-01) & future month (2027-03) show new owner
        val janProfile = com.example.util.FormatUtils.resolveProfileForMonth(savedAfterChange, "2027-01")
        assertEquals("কাজী সিয়াম", janProfile.landlordName)
        assertEquals("01812238476", janProfile.landlordPhone)
        val marProfile = com.example.util.FormatUtils.resolveProfileForMonth(savedAfterChange, "2027-03")
        assertEquals("কাজী সিয়াম", marProfile.landlordName)
    }

    @Test
    fun moveOutDepositDeduction_handlesFullCoverageAndShortfall() {
        val unitWithLargeDeposit = com.example.data.RentalUnit(
            id = "u_move1",
            unitNumber = "2-A",
            monthlyRent = 8000.0,
            serviceCharge = 500.0,
            securityDeposit = 12000.0,
            status = com.example.data.UnitOccupancyStatus.OCCUPIED.name,
            leaseStart = "2026-01-01",
            leaseEnd = "2026-12-31",
        )
        // Not move-out month (Nov 2026) -> 0 deduction
        assertFalse(com.example.util.FormatUtils.isMoveOutMonth(unitWithLargeDeposit, "2026-11"))
        assertEquals(
            0.0,
            com.example.util.FormatUtils.suggestedDepositDeduction(unitWithLargeDeposit, "2026-11", 8500.0),
            0.01,
        )

        // Move-out month (Dec 2026) -> deposit (12,000) covers full bill (8,500); net total = 0, refundable = 3,500
        assertTrue(com.example.util.FormatUtils.isMoveOutMonth(unitWithLargeDeposit, "2026-12"))
        val decDeduction = com.example.util.FormatUtils.suggestedDepositDeduction(unitWithLargeDeposit, "2026-12", 8500.0)
        assertEquals(8500.0, decDeduction, 0.01)
        assertEquals(0.0, (8500.0 - decDeduction).coerceAtLeast(0.0), 0.01)
        assertEquals(3500.0, (unitWithLargeDeposit.securityDeposit - decDeduction).coerceAtLeast(0.0), 0.01)

        // Shortfall case: deposit (5,000) < gross bill with arrears/charges (9,500) -> deducts 5,000, balance due = 4,500
        val unitWithShortDeposit = unitWithLargeDeposit.copy(securityDeposit = 5000.0)
        val shortDeduction = com.example.util.FormatUtils.suggestedDepositDeduction(unitWithShortDeposit, "2026-12", 9500.0)
        assertEquals(5000.0, shortDeduction, 0.01)
        assertEquals(4500.0, (9500.0 - shortDeduction).coerceAtLeast(0.0), 0.01)

        // Vacant month after leaseEnd (Jan 2027) -> not occupied, no deduction
        assertFalse(com.example.util.FormatUtils.isMoveOutMonth(unitWithLargeDeposit, "2027-01"))
        assertEquals(
            0.0,
            com.example.util.FormatUtils.suggestedDepositDeduction(unitWithLargeDeposit, "2027-01", 8500.0),
            0.01,
        )
    }
}



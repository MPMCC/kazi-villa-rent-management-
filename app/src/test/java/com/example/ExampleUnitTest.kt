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
}

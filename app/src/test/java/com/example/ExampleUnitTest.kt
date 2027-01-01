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
}

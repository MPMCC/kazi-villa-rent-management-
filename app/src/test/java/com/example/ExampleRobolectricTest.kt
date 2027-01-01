package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.pdf.RentBillPdfGenerator
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `fileProvider resolves agreement and invoice pdf paths`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val agreementsDir = File(context.cacheDir, "agreements").apply { mkdirs() }
    val agreementFile = File(agreementsDir, "Agreement_test.pdf").apply { writeText("%PDF-1.4") }
    val agreementUri = RentBillPdfGenerator.getUri(context, agreementFile)
    assertTrue("Expected content URI for agreement PDF", agreementUri.scheme == "content")

    val invoicesDir = File(context.filesDir, "invoices").apply { mkdirs() }
    val invoiceFile = File(invoicesDir, "Invoice_test.pdf").apply { writeText("%PDF-1.4") }
    val invoiceUri = RentBillPdfGenerator.getUri(context, invoiceFile)
    assertTrue("Expected content URI for invoice PDF", invoiceUri.scheme == "content")
  }
}

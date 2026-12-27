package com.example.notifications

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.pdf.RentBillPdfGenerator
import com.example.util.FormatUtils
import java.io.File
import java.net.URLEncoder

object MessagingDispatcher {
    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    private val IMO_PACKAGES = listOf("com.imo.android.imoim", "com.imo.android.imoimbeta")

    fun sendViaWhatsApp(
        context: Context,
        phone: String,
        message: String,
        pdfFile: File? = null,
    ) {
        val installedPackage = findInstalledPackage(context, WHATSAPP_PACKAGES)
        if (pdfFile != null && pdfFile.exists()) {
            RentBillPdfGenerator.sharePdf(context, pdfFile, installedPackage, message)
            return
        }

        val digits = FormatUtils.normalizePhoneDigits(phone)
        val encoded = try {
            URLEncoder.encode(message, "UTF-8")
        } catch (_: Exception) {
            message
        }

        if (digits.isNotBlank()) {
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (installedPackage != null) setPackage(installedPackage)
            }
            if (tryStart(context, intent)) return
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            if (installedPackage != null) setPackage(installedPackage)
        }
        if (tryStart(context, shareIntent)) return

        shareGenericText(context, message, "Send via WhatsApp")
    }

    fun sendViaImo(
        context: Context,
        message: String,
        pdfFile: File? = null,
    ) {
        val installedPackage = findInstalledPackage(context, IMO_PACKAGES)
        if (pdfFile != null && pdfFile.exists()) {
            RentBillPdfGenerator.sharePdf(context, pdfFile, installedPackage, message)
            return
        }

        if (installedPackage != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(installedPackage)
            }
            if (tryStart(context, intent)) return
        }

        Toast.makeText(
            context,
            "Imo not installed — choose a messaging app to send.",
            Toast.LENGTH_SHORT,
        ).show()
        shareGenericText(context, message, "Send Rent Reminder")
    }

    fun dialPhone(context: Context, phone: String) {
        if (phone.isBlank()) {
            Toast.makeText(context, "No phone number saved for this tenant.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        if (!tryStart(context, intent)) {
            Toast.makeText(context, "Unable to open dialer.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareGenericText(context: Context, message: String, chooserTitle: String) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        try {
            context.startActivity(Intent.createChooser(fallback, chooserTitle))
        } catch (_: Exception) {
            Toast.makeText(context, "No compatible messaging app found.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun findInstalledPackage(context: Context, candidates: List<String>): String? {
        val pm = context.packageManager
        return candidates.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

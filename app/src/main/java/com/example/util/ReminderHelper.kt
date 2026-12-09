package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.BillingInvoiceEntity
import com.example.data.local.CustomerSummary
import com.example.data.local.HisabCalculator
import com.example.data.local.WorkerSummary
import com.example.data.prefs.BusinessDetails

object ReminderHelper {

    private const val CHANNEL_ID = "abaya_bill_reminders"

    fun openWhatsAppText(context: Context, phone: String, message: String) {
        val digits = phone.filter { it.isDigit() }
        val uri = if (digits.isNotEmpty()) {
            Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
        } else {
            Uri.parse("https://wa.me/?text=${Uri.encode(message)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(share, "Share via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openSms(context: Context, phone: String, body: String) {
        val uri = Uri.parse("sms:${phone.filter { it.isDigit() || it == '+' }}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("sms:${phone}?body=${Uri.encode(body)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
        }
    }

    fun openDialer(context: Context, phone: String) {
        val digits = phone.filter { it.isDigit() || it == '+' }
        if (digits.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openEmail(context: Context, email: String, subject: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun customerReminderText(summary: CustomerSummary, business: BusinessDetails): String {
        val biz = business.name.ifBlank { "Abaya Bill" }
        val amt = HisabCalculator.formatInr(summary.absoluteBalance)
        return when {
            summary.isPending ->
                "Hello ${summary.customer.name}, friendly reminder from $biz: your pending balance is $amt. Please settle at your earliest convenience. Thank you."
            summary.isAdvance ->
                "Hello ${summary.customer.name}, update from $biz: you have an advance credit of $amt with us."
            else ->
                "Hello ${summary.customer.name}, your account with $biz is settled (₹0 balance). Thank you!"
        }
    }

    fun workerSummaryText(summary: WorkerSummary, business: BusinessDetails): String {
        val biz = business.name.ifBlank { "Abaya Bill" }
        val balText = when {
            summary.isPending -> "Balance to pay: ${HisabCalculator.formatInr(summary.balanceToPay)}"
            summary.isAdvance -> "Advance given: ${HisabCalculator.formatInr(summary.absoluteBalance)}"
            else -> "Balance: Settled (₹0)"
        }
        return "$biz – Worker Summary (${summary.worker.name}, ${summary.worker.role}): " +
            "Total Earned ${HisabCalculator.formatInr(summary.totalEarned)}, " +
            "Paid ${HisabCalculator.formatInr(summary.totalPaid)}, $balText."
    }

    fun invoiceSmsText(invoice: BillingInvoiceEntity, business: BusinessDetails): String {
        val seller = invoice.sellerName.ifBlank { business.name.ifBlank { "Invoice" } }
        return "$seller – Invoice #${invoice.invoiceNo} – ${HisabCalculator.formatQty(invoice.totalQty)} pcs – Total ${HisabCalculator.formatInr(invoice.totalAmount)}"
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Abaya Bill Reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Weekly backup reminders and payment alerts."
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(ch)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun notifyLocal(context: Context, title: String, body: String, id: Int = 1001): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(id, n)
            true
        }.getOrDefault(false)
    }
}

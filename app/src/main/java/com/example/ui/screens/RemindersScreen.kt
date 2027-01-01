package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BillStatus
import com.example.data.DEFAULT_OVERDUE_TEMPLATE
import com.example.data.DEFAULT_RECEIPT_TEMPLATE
import com.example.data.DEFAULT_RENT_TEMPLATE
import com.example.data.LandlordProfile
import com.example.data.LogChannel
import com.example.data.ReminderChannel
import com.example.data.ReminderLog
import com.example.data.ReminderType
import com.example.data.RentBill
import com.example.data.RentalUnit
import com.example.notifications.MessagingDispatcher
import com.example.notifications.ReminderScheduler
import com.example.pdf.RentBillPdfGenerator
import androidx.compose.material3.FilterChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.StatusBadge
import com.example.ui.components.Tone
import com.example.ui.theme.ImoBlue
import com.example.ui.theme.WhatsAppGreen
import com.example.BuildConfig
import com.example.util.AppLanguage
import com.example.util.FormatUtils
import com.example.util.LocalAppLanguage
import com.example.util.appStrings
import kotlinx.coroutines.launch

@Composable
fun RemindersScreen(
    profile: LandlordProfile,
    monthKey: String,
    units: List<RentalUnit>,
    bills: List<RentBill>,
    reminders: List<ReminderLog>,
    canEdit: Boolean = true,
    onSaveProfile: (LandlordProfile, () -> Unit) -> Unit,
    onLogReminder: (String, String, String, String, String, LogChannel, ReminderType, String) -> Unit,
    onDeleteLog: (String) -> Unit,
    onDeleteAllLogs: () -> Unit = {},
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val monthProfile = remember(profile, monthKey) { FormatUtils.resolveProfileForMonth(profile, monthKey) }
    val currency = monthProfile.currencySymbol.ifBlank { "৳" }

    var enabled by remember(profile.reminderEnabled) { mutableStateOf(profile.reminderEnabled) }
    var dayOfMonth by remember(profile.reminderDayOfMonth) { mutableStateOf(profile.reminderDayOfMonth.toString()) }
    var channel by remember(profile.defaultChannel) { mutableStateOf(profile.channelEnum) }
    var showTemplates by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            ReminderScheduler.showReminderNotification(
                context,
                "Monthly Reminders Enabled",
                "Kazi Villa Rent Management will remind you on day ${dayOfMonth.toIntOrNull() ?: 1} each month.",
            )
        } else {
            Toast.makeText(context, "Notifications disabled — you can still send manually via WhatsApp & Imo.", Toast.LENGTH_LONG).show()
        }
    }

    val resolvedUnits = remember(units, monthKey) { units.map { FormatUtils.resolveUnitForMonth(it, monthKey) } }
    val unitsMap = remember(resolvedUnits) { resolvedUnits.associateBy { it.id } }
    val pendingQueue = remember(resolvedUnits, bills, monthKey) {
        val monthBills = bills.filter {
            it.billingMonth == monthKey && it.statusEnum != BillStatus.PAID && it.balanceDue > 0.0
        }
        if (monthBills.isNotEmpty()) {
            monthBills.map { b ->
                QueueItem(
                    unitId = b.unitId,
                    unitNumber = b.unitNumber,
                    tenantName = b.tenantName,
                    tenantPhone = b.tenantPhone.ifBlank { unitsMap[b.unitId]?.tenantPhone.orEmpty() },
                    amount = b.balanceDue,
                    dueDate = b.dueDate,
                    isOverdue = b.statusEnum == BillStatus.OVERDUE || b.dueDate < FormatUtils.todayIso(),
                    bill = b,
                )
            }
        } else {
            resolvedUnits.filter { FormatUtils.isUnitOccupiedInMonth(it, monthKey) }.map { u ->
                QueueItem(
                    unitId = u.id,
                    unitNumber = u.unitNumber,
                    tenantName = u.tenantName.ifBlank { "Tenant" },
                    tenantPhone = u.tenantPhone,
                    amount = u.monthlyRent + u.serviceCharge,
                    dueDate = FormatUtils.nextMonthDueDate(
                        monthKey,
                        if (u.dueDay in 1L..28L && u.dueDay != 5L) u.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH,
                    ),
                    isOverdue = false,
                    bill = null,
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.remindersTitle, style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = s.remindersSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("reminders_settings_button")) {
                    Icon(Icons.Rounded.Settings, contentDescription = s.settingsTitle)
                }
            }
        }

        // Automated Monthly Schedule Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(s.monthlyAutoReminder, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (enabled) s.scheduleDayText(
                                        profile.reminderDayOfMonth,
                                        FormatUtils.formatTime12h(profile.reminderHour.toInt(), profile.reminderMinute.toInt()),
                                    ) else s.paused,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { if (canEdit) enabled = it },
                            enabled = canEdit,
                            modifier = Modifier.testTag("auto_reminder_switch"),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = dayOfMonth,
                            onValueChange = { dayOfMonth = it },
                            label = { Text(s.dayShortLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = canEdit,
                            modifier = Modifier.width(120.dp),
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                            ReminderChannel.entries.forEachIndexed { idx, ch ->
                                SegmentedButton(
                                    selected = channel == ch,
                                    onClick = { if (canEdit) channel = ch },
                                    enabled = canEdit,
                                    shape = SegmentedButtonDefaults.itemShape(idx, ReminderChannel.entries.size),
                                ) {
                                    Text(
                                        when (ch) {
                                            ReminderChannel.BOTH -> s.bothLabel
                                            ReminderChannel.WHATSAPP -> "WA"
                                            ReminderChannel.IMO -> "Imo"
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (canEdit) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showTemplates = true },
                                modifier = Modifier.weight(1f).testTag("edit_templates_button"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.templatesBtn)
                            }
                            Button(
                                onClick = {
                                    val day = (dayOfMonth.toIntOrNull() ?: 1).coerceIn(1, 28)
                                    val updated = profile.copy(
                                        reminderEnabled = enabled,
                                        reminderDayOfMonth = day.toLong(),
                                        defaultChannel = channel.name,
                                    )
                                    onSaveProfile(updated) {
                                        ReminderScheduler.saveAndSchedule(
                                            context = context,
                                            enabled = enabled,
                                            dayOfMonth = day,
                                            hour = updated.reminderHour.toInt(),
                                            minute = updated.reminderMinute.toInt(),
                                            defaultChannel = channel.name,
                                        )
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("save_reminder_schedule_button"),
                            ) {
                                Text(s.saveScheduleBtn)
                            }
                        }
                    }
                }
            }
        }

        // Dispatch Queue
        item {
            Text(
                text = s.dispatchQueueTitle(FormatUtils.monthShortLabel(monthKey)),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        if (pendingQueue.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.NotificationsActive,
                    title = s.allCaughtUpTitle,
                    message = s.allCaughtUpDesc,
                )
            }
        } else {
            items(pendingQueue, key = { "q_${it.unitId}_${it.bill?.id ?: "u"}" }) { item ->
                val unit = unitsMap[item.unitId]
                val isBangla = LocalAppLanguage.current == AppLanguage.BANGLA
                val template = if (item.isOverdue) {
                    monthProfile.overdueTemplate.ifBlank { DEFAULT_OVERDUE_TEMPLATE }
                } else {
                    monthProfile.rentReminderTemplate.ifBlank { DEFAULT_RENT_TEMPLATE }
                }
                val message = FormatUtils.renderTemplate(
                    template = template,
                    tenantName = item.tenantName,
                    unitNumber = item.unitNumber,
                    propertyName = unit?.buildingName?.ifBlank { monthProfile.propertyName } ?: monthProfile.propertyName,
                    monthKey = monthKey,
                    amountFormatted = FormatUtils.currency(item.amount, currency),
                    dueDate = item.dueDate,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.unitNumber} • ${item.tenantName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${FormatUtils.currency(item.amount, currency)} • ${s.dueLabel(item.dueDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusBadge(
                                text = if (item.isOverdue) s.statusOverdue else s.dueChip,
                                tone = if (item.isOverdue) Tone.OVERDUE else Tone.PENDING,
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        // Row 1: Direct template text message (WhatsApp & Imo deliver text reliably without PDF attachment)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    MessagingDispatcher.sendViaWhatsApp(context, item.tenantPhone, message, pdfFile = null)
                                    if (canEdit) {
                                        onLogReminder(
                                            item.unitId, item.unitNumber, item.tenantName, item.tenantPhone,
                                            monthKey, LogChannel.WHATSAPP,
                                            if (item.isOverdue) ReminderType.OVERDUE else ReminderType.MONTHLY_DUE,
                                            message,
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reminder_wa_msg_${item.unitNumber}"),
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = s.whatsAppBtn,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    MessagingDispatcher.sendViaImo(context, message, pdfFile = null)
                                    if (canEdit) {
                                        onLogReminder(
                                            item.unitId, item.unitNumber, item.tenantName, item.tenantPhone,
                                            monthKey, LogChannel.IMO,
                                            if (item.isOverdue) ReminderType.OVERDUE else ReminderType.MONTHLY_DUE,
                                            message,
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reminder_imo_msg_${item.unitNumber}"),
                            ) {
                                Icon(Icons.Rounded.Send, contentDescription = null, tint = ImoBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = s.imoBtn,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Row 2: Copy message + optional PDF share (auto-copies template message to clipboard)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { MessagingDispatcher.copyMessageToClipboard(context, message) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("reminder_copy_${item.unitNumber}"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isBangla) "মেসেজ কপি" else "Copy",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                            if (item.bill != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                val bMonth = item.bill.billingMonth.ifBlank { monthKey }
                                                val pdfUnit = units.firstOrNull { it.id == item.bill.unitId }?.let { FormatUtils.resolveUnitForMonth(it, bMonth) }
                                                val pdfProfile = FormatUtils.resolveProfileForMonth(profile, bMonth)
                                                val pdf = RentBillPdfGenerator.generatePdf(context, item.bill, pdfUnit, pdfProfile).getOrNull()
                                                MessagingDispatcher.sendViaWhatsApp(context, item.tenantPhone, message, pdf)
                                            }
                                        },
                                        colors = ButtonDefaults.textButtonColors(contentColor = WhatsAppGreen),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("reminder_wa_pdf_${item.unitNumber}"),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "PDF WA",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                val bMonth = item.bill.billingMonth.ifBlank { monthKey }
                                                val pdfUnit = units.firstOrNull { it.id == item.bill.unitId }?.let { FormatUtils.resolveUnitForMonth(it, bMonth) }
                                                val pdfProfile = FormatUtils.resolveProfileForMonth(profile, bMonth)
                                                val pdf = RentBillPdfGenerator.generatePdf(context, item.bill, pdfUnit, pdfProfile).getOrNull()
                                                MessagingDispatcher.sendViaImo(context, message, pdf)
                                            }
                                        },
                                        colors = ButtonDefaults.textButtonColors(contentColor = ImoBlue),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("reminder_imo_pdf_${item.unitNumber}"),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "PDF Imo",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sent History
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = s.recentHistoryTitle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (canEdit && reminders.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearHistoryDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("clear_all_reminders_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${s.clearAllHistoryBtn} (${reminders.size})")
                    }
                }
            }
        }

        if (reminders.isEmpty()) {
            item {
                Text(
                    text = s.noHistoryHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(reminders.take(25), key = { it.id }) { log ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusBadge(
                                    text = log.channelEnum.label,
                                    tone = if (log.channelEnum == LogChannel.WHATSAPP) Tone.PAID else Tone.PENDING,
                                )
                                Text(
                                    text = "${log.unitNumber} • ${log.tenantName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = log.messageBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (canEdit) {
                            IconButton(onClick = { onDeleteLog(log.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove log", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTemplates && canEdit) {
        TemplateEditorSheet(
            profile = profile,
            onDismiss = { showTemplates = false },
            onSave = { updated -> onSaveProfile(updated) { showTemplates = false } },
        )
    }

    if (showClearHistoryDialog && canEdit) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(s.clearAllHistoryTitle) },
            text = { Text(s.clearAllHistoryDesc) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onDeleteAllLogs()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_all_reminders_button"),
                ) {
                    Text(s.clearAllHistoryConfirmBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(s.cancel)
                }
            },
        )
    }
}

private data class QueueItem(
    val unitId: String,
    val unitNumber: String,
    val tenantName: String,
    val tenantPhone: String,
    val amount: Double,
    val dueDate: String,
    val isOverdue: Boolean,
    val bill: RentBill?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplateEditorSheet(
    profile: LandlordProfile,
    onDismiss: () -> Unit,
    onSave: (LandlordProfile) -> Unit,
) {
    val s = appStrings()
    val isBangla = LocalAppLanguage.current == AppLanguage.BANGLA
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dueTpl by remember(profile.rentReminderTemplate) {
        mutableStateOf(profile.rentReminderTemplate.ifBlank { DEFAULT_RENT_TEMPLATE })
    }
    var overdueTpl by remember(profile.overdueTemplate) {
        mutableStateOf(profile.overdueTemplate.ifBlank { DEFAULT_OVERDUE_TEMPLATE })
    }
    var receiptTpl by remember(profile.receiptTemplate) {
        mutableStateOf(profile.receiptTemplate.ifBlank { DEFAULT_RECEIPT_TEMPLATE })
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(s.templatesModalTitle, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = s.templatePlaceholdersHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = dueTpl,
                onValueChange = { dueTpl = it },
                label = { Text(s.tplDueLabel) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = overdueTpl,
                onValueChange = { overdueTpl = it },
                label = { Text(s.tplOverdueLabel) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = receiptTpl,
                onValueChange = { receiptTpl = it },
                label = { Text(s.tplReceiptLabel) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        dueTpl = DEFAULT_RENT_TEMPLATE
                        overdueTpl = DEFAULT_OVERDUE_TEMPLATE
                        receiptTpl = DEFAULT_RECEIPT_TEMPLATE
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (isBangla) "ডিফল্ট ফিরান" else "Reset")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(s.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                profile.copy(
                                    rentReminderTemplate = dueTpl.trim().ifBlank { DEFAULT_RENT_TEMPLATE },
                                    overdueTemplate = overdueTpl.trim().ifBlank { DEFAULT_OVERDUE_TEMPLATE },
                                    receiptTemplate = receiptTpl.trim().ifBlank { DEFAULT_RECEIPT_TEMPLATE },
                                )
                            )
                        },
                    ) { Text(s.saveTemplatesBtn) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertySettingsSheet(
    profile: LandlordProfile,
    initialEffectiveMonth: String = FormatUtils.defaultBillingMonthKey(),
    canEdit: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (LandlordProfile, String) -> Unit,
    sharedMemberCount: Int = 0,
    onOpenSharedAccess: (() -> Unit)? = null,
    onCheckForUpdate: (() -> Unit)? = null,
) {
    val s = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var effectiveMonth by remember { mutableStateOf(FormatUtils.normalizeMonthKeyOrDefault(initialEffectiveMonth)) }
    val resolvedInitial = remember(profile, initialEffectiveMonth) {
        FormatUtils.resolveProfileForMonth(profile, initialEffectiveMonth)
    }
    var propertyName by remember { mutableStateOf(resolvedInitial.propertyName) }
    var landlordName by remember { mutableStateOf(resolvedInitial.landlordName) }
    var landlordPhone by remember { mutableStateOf(resolvedInitial.landlordPhone) }
    var landlordEmail by remember { mutableStateOf(resolvedInitial.landlordEmail) }
    var address by remember { mutableStateOf(resolvedInitial.propertyAddress) }
    var currency by remember { mutableStateOf(resolvedInitial.currencySymbol.ifBlank { "৳" }) }
    var paymentInfo by remember { mutableStateOf(resolvedInitial.paymentInstructions) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(s.settingsTitle, style = MaterialTheme.typography.headlineMedium)

            // Language Switcher Row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(s.languageLabel, style = MaterialTheme.typography.titleSmall)
                    LanguageTogglePill(onDark = false)
                }
            }

            if (onOpenSharedAccess != null) {
                Surface(
                    onClick = onOpenSharedAccess,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_shared_access_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(s.sharedAccessTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (sharedMemberCount > 0) "$sharedMemberCount Gmail" else s.sharedAccessBtn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = s.switchWorkspaceBtn,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (onCheckForUpdate != null) {
                val isBangla = LocalAppLanguage.current == AppLanguage.BANGLA
                Surface(
                    onClick = onCheckForUpdate,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_check_update_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = if (isBangla) "অ্যাপ আপডেট" else "App Update",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = if (isBangla) {
                                        "বর্তমান ভার্সন v${BuildConfig.VERSION_NAME}"
                                    } else {
                                        "Current version v${BuildConfig.VERSION_NAME}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = if (isBangla) "চেক করুন" else "Check",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (!canEdit) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = s.viewOnlySettingsHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(s.close) }
                }
            } else {
                EffectiveMonthSelectorCard(
                    anchorMonth = initialEffectiveMonth,
                    chosenMonth = effectiveMonth,
                    onMonthChanged = { effectiveMonth = it },
                    hintText = s.profileEffectiveMonthHint(FormatUtils.monthLabel(effectiveMonth)),
                )

                OutlinedTextField(value = propertyName, onValueChange = { propertyName = it }, label = { Text(s.propertyNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = landlordName, onValueChange = { landlordName = it }, label = { Text(s.ownerManagerLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text(s.currencyLabel) }, singleLine = true, modifier = Modifier.width(120.dp))
                }

                // Quick currency picker chips defaulting to Taka (৳)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("৳", "$", "€", "£", "₹").forEach { sym ->
                        FilterChip(
                            selected = currency.trim() == sym,
                            onClick = { currency = sym },
                            label = { Text(if (sym == "৳") "৳ BDT" else sym) },
                            modifier = Modifier.testTag("currency_chip_$sym"),
                        )
                    }
                }

                OutlinedTextField(value = landlordPhone, onValueChange = { landlordPhone = it }, label = { Text(s.contactPhoneLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = landlordEmail, onValueChange = { landlordEmail = it }, label = { Text(s.contactEmailLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(s.propertyAddressLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = paymentInfo,
                    onValueChange = { paymentInfo = it },
                    label = { Text(s.paymentInstructionsLabel) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(s.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                profile.copy(
                                    propertyName = propertyName.trim().ifBlank { "Kazi Villa" },
                                    landlordName = landlordName.trim(),
                                    landlordPhone = landlordPhone.trim(),
                                    landlordEmail = landlordEmail.trim(),
                                    propertyAddress = address.trim(),
                                    currencySymbol = currency.trim().ifBlank { "৳" },
                                    paymentInstructions = paymentInfo.trim(),
                                ),
                                effectiveMonth,
                            )
                        },
                        modifier = Modifier.testTag("save_settings_button"),
                    ) { Text(s.save) }
                }
            }
        }
    }
}

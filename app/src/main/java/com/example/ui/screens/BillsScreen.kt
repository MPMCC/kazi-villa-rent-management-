package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import com.example.data.LandlordProfile
import com.example.data.LogChannel
import com.example.data.PaymentMethod
import com.example.data.ReminderType
import com.example.data.RentBill
import com.example.data.RentalUnit
import com.example.notifications.MessagingDispatcher
import com.example.pdf.RentBillPdfGenerator
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.Tone
import com.example.ui.theme.ImoBlue
import com.example.ui.theme.WhatsAppGreen
import com.example.util.FormatUtils
import com.example.util.appStrings
import kotlinx.coroutines.launch

@Composable
fun BillsScreen(
    monthKey: String,
    units: List<RentalUnit>,
    bills: List<RentBill>,
    profile: LandlordProfile,
    canEdit: Boolean = true,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGenerateMonthlyBills: () -> Unit,
    onSyncPreviousArrears: () -> Unit = {},
    onSaveBill: (RentBill, () -> Unit) -> Unit,
    onMarkBillPaid: (RentBill, Double, String, PaymentMethod, Boolean, () -> Unit) -> Unit,
    onDeleteBill: (String) -> Unit,
    onLogReminder: (RentBill, LogChannel, ReminderType, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val monthProfile = remember(profile, monthKey) { FormatUtils.resolveProfileForMonth(profile, monthKey) }
    val currency = monthProfile.currencySymbol.ifBlank { "৳" }
    var filter by remember { mutableStateOf("ALL") }
    var showCreateBill by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<RentBill?>(null) }
    var payTarget by remember { mutableStateOf<RentBill?>(null) }
    var deleteTarget by remember { mutableStateOf<RentBill?>(null) }

    val monthBills = remember(bills, monthKey, filter) {
        val base = bills.filter { it.billingMonth == monthKey }
        when (filter) {
            "PAID" -> base.filter { it.statusEnum == BillStatus.PAID }
            "PENDING" -> base.filter { it.statusEnum == BillStatus.PENDING || it.statusEnum == BillStatus.PARTIAL }
            "OVERDUE" -> base.filter {
                it.statusEnum == BillStatus.OVERDUE || (it.balanceDue > 0 && it.dueDate < FormatUtils.todayIso())
            }
            else -> base
        }
    }

    val resolvedUnits = remember(units, monthKey) { units.map { FormatUtils.resolveUnitForMonth(it, monthKey) } }
    val unitsMap = remember(resolvedUnits) { resolvedUnits.associateBy { it.id } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { showCreateBill = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_bill_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create rent bill")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.pdfBillingTitle, style = MaterialTheme.typography.headlineLarge)
                        Text(
                            text = s.pdfBillingSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (canEdit) {
                        Button(
                            onClick = onGenerateMonthlyBills,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("generate_monthly_bills_button"),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.autoBill)
                        }
                    }
                }
            }

            item {
                MonthSelectorBar(monthKey = monthKey, onPrevious = onPreviousMonth, onNext = onNextMonth)
            }

            item {
                val canAutoBill = remember(monthKey) { FormatUtils.canAutoGenerateForMonth(monthKey) }
                val unlockDate = remember(monthKey) { FormatUtils.autoBillUnlockDate(monthKey) }
                val defaultDue = remember(monthKey) { FormatUtils.nextMonthDueDate(monthKey, FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH) }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (canAutoBill) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().testTag("billing_cycle_banner"),
                ) {
                    Text(
                        text = if (canAutoBill) {
                            s.billCycleRuleBanner(defaultDue, unlockDate)
                        } else {
                            s.autoBillLockedBanner(unlockDate) + " (" + s.dueLabel(defaultDue) + ")"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canAutoBill) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            item {
                val missingArrearsSummary = remember(bills, unitsMap, monthKey) {
                    val monthAll = bills.filter { it.billingMonth == monthKey }
                    val seen = mutableSetOf<String>()
                    var count = 0
                    var sumDelta = 0.0
                    for (bill in monthAll) {
                        if (bill.unitId.isBlank() || !seen.add(bill.unitId)) continue
                        val unitObj = unitsMap[bill.unitId]
                        if (unitObj != null && !FormatUtils.isUnitOccupiedInMonth(unitObj, monthKey)) continue
                        val expected = FormatUtils.calculatePreviousArrears(bills, bill.unitId, monthKey, unitObj)
                        if (expected > bill.previousArrears + 0.009) {
                            count++
                            sumDelta += (expected - bill.previousArrears)
                        }
                    }
                    Pair(count, sumDelta)
                }
                if (missingArrearsSummary.first > 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth().testTag("missing_arrears_banner"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = s.missingArrearsBanner(
                                    missingArrearsSummary.first,
                                    FormatUtils.currency(missingArrearsSummary.second, currency),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (canEdit) {
                                Button(
                                    onClick = onSyncPreviousArrears,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary,
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("sync_previous_arrears_button"),
                                ) {
                                    Text(s.syncArrearsBtn)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "ALL" to s.all,
                        "PENDING" to s.statusPending,
                        "PAID" to s.statusPaid,
                        "OVERDUE" to s.statusOverdue,
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("bills_filter_$key"),
                        )
                    }
                }
            }

            if (monthBills.isEmpty()) {
                val hasOccupiedInMonth = resolvedUnits.any { FormatUtils.isUnitOccupiedInMonth(it, monthKey) }
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ReceiptLong,
                        title = s.noBillsMonthTitle(FormatUtils.monthShortLabel(monthKey)),
                        message = if (hasOccupiedInMonth) s.noBillsMonthDesc else s.noBillsNoUnitsDesc,
                        actionLabel = if (hasOccupiedInMonth && canEdit) s.generateMonthlyBills else null,
                        onAction = if (hasOccupiedInMonth && canEdit) onGenerateMonthlyBills else null,
                        actionTag = "bills_empty_generate_button",
                    )
                }
            } else {
                items(monthBills, key = { it.id }) { bill ->
                    val billMonth = bill.billingMonth.ifBlank { monthKey }
                    val unit = units.firstOrNull { it.id == bill.unitId }?.let { FormatUtils.resolveUnitForMonth(it, billMonth) }
                    val billProfile = FormatUtils.resolveProfileForMonth(profile, billMonth)
                    val billCurrency = billProfile.currencySymbol.ifBlank { currency }
                    val isPaid = bill.statusEnum == BillStatus.PAID
                    val isOverdue = !isPaid && (bill.statusEnum == BillStatus.OVERDUE || bill.dueDate < FormatUtils.todayIso())

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bill.unitNumber} • ${bill.tenantName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${bill.invoiceNumber} • ${s.dueLabel(bill.dueDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                val badgeLabel = when {
                                    isPaid -> s.statusPaid
                                    isOverdue -> s.statusOverdue
                                    bill.statusEnum == BillStatus.PARTIAL -> s.statusPartial
                                    else -> s.statusPending
                                }
                                StatusBadge(
                                    text = badgeLabel,
                                    tone = when {
                                        isPaid -> Tone.PAID
                                        isOverdue -> Tone.OVERDUE
                                        else -> Tone.PENDING
                                    },
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.background,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        BillMiniStat(s.rentCol, FormatUtils.currency(bill.baseRent, currency))
                                        BillMiniStat(
                                            s.chargesCol,
                                            FormatUtils.currency(
                                                bill.serviceCharge + bill.utilityCharge + bill.otherCharges + bill.previousArrears,
                                                currency,
                                            ),
                                        )
                                        BillMiniStat(s.balanceCol, FormatUtils.currency(bill.balanceDue, currency), highlight = !isPaid)
                                    }
                                    if (bill.previousArrears > 0.0) {
                                        Text(
                                            text = s.arrearsShortTag(FormatUtils.currency(bill.previousArrears, currency)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    if (bill.securityDepositApplied > 0.0) {
                                        Text(
                                            text = s.depositShortTag(FormatUtils.currency(bill.securityDepositApplied, currency)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                RentBillPdfGenerator.generatePdf(context, bill, unit, billProfile)
                                                    .onSuccess { RentBillPdfGenerator.openPdf(context, it) }
                                                    .onFailure { Toast.makeText(context, "PDF generation failed.", Toast.LENGTH_SHORT).show() }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("bill_pdf_${bill.invoiceNumber}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = s.pdfBtn,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!isPaid && canEdit) {
                                        Button(
                                            onClick = { payTarget = bill },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("bill_pay_${bill.invoiceNumber}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = s.payBtn,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    val msg = FormatUtils.renderTemplate(
                                                        if (isPaid) billProfile.receiptTemplate else if (isOverdue) billProfile.overdueTemplate else billProfile.rentReminderTemplate,
                                                        bill.tenantName,
                                                        bill.unitNumber,
                                                        unit?.buildingName?.ifBlank { billProfile.propertyName } ?: billProfile.propertyName,
                                                        bill.billingMonth,
                                                        FormatUtils.currency(if (isPaid) bill.totalAmount else bill.balanceDue, billCurrency),
                                                        bill.dueDate,
                                                    )
                                                    val pdf = RentBillPdfGenerator.generatePdf(context, bill, unit, billProfile).getOrNull()
                                                    MessagingDispatcher.sendViaWhatsApp(context, bill.tenantPhone, msg, pdf)
                                                    if (canEdit) {
                                                        onLogReminder(bill, LogChannel.WHATSAPP, if (isPaid) ReminderType.RECEIPT else if (isOverdue) ReminderType.OVERDUE else ReminderType.MONTHLY_DUE, msg)
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = WhatsAppGreen),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("bill_whatsapp_${bill.invoiceNumber}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Chat,
                                                contentDescription = "Share PDF via WhatsApp",
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "WhatsApp",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    val msg = FormatUtils.renderTemplate(
                                                        if (isPaid) billProfile.receiptTemplate else if (isOverdue) billProfile.overdueTemplate else billProfile.rentReminderTemplate,
                                                        bill.tenantName,
                                                        bill.unitNumber,
                                                        unit?.buildingName?.ifBlank { billProfile.propertyName } ?: billProfile.propertyName,
                                                        bill.billingMonth,
                                                        FormatUtils.currency(if (isPaid) bill.totalAmount else bill.balanceDue, billCurrency),
                                                        bill.dueDate,
                                                    )
                                                    val pdf = RentBillPdfGenerator.generatePdf(context, bill, unit, billProfile).getOrNull()
                                                    MessagingDispatcher.sendViaImo(context, msg, pdf)
                                                    if (canEdit) {
                                                        onLogReminder(bill, LogChannel.IMO, if (isPaid) ReminderType.RECEIPT else if (isOverdue) ReminderType.OVERDUE else ReminderType.MONTHLY_DUE, msg)
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = ImoBlue),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("bill_imo_${bill.invoiceNumber}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Send,
                                                contentDescription = "Share PDF via Imo",
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Imo",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    if (canEdit) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { editTarget = bill },
                                                modifier = Modifier.testTag("bill_edit_${bill.invoiceNumber}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = s.edit,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = { deleteTarget = bill },
                                                modifier = Modifier.testTag("bill_delete_${bill.invoiceNumber}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = "Delete bill",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateBill && canEdit) {
        if (resolvedUnits.isEmpty()) {
            showCreateBill = false
            Toast.makeText(context, "Add a rental unit before creating a bill.", Toast.LENGTH_SHORT).show()
        } else {
            BillFormSheet(
                units = resolvedUnits,
                preselectedUnit = resolvedUnits.firstOrNull { FormatUtils.isUnitOccupiedInMonth(it, monthKey) }
                    ?: resolvedUnits.firstOrNull { it.occupied }
                    ?: resolvedUnits.first(),
                monthKey = monthKey,
                existingBills = bills,
                currencySymbol = currency,
                onDismiss = { showCreateBill = false },
                onSave = { bill -> onSaveBill(bill) { showCreateBill = false } },
            )
        }
    }

    editTarget?.let { target ->
        val editMonth = target.billingMonth.ifBlank { monthKey }
        val editUnits = units.map { FormatUtils.resolveUnitForMonth(it, editMonth) }
        val editCurrency = FormatUtils.resolveProfileForMonth(profile, editMonth).currencySymbol.ifBlank { "৳" }
        BillFormSheet(
            units = editUnits,
            preselectedUnit = editUnits.firstOrNull { it.id == target.unitId },
            monthKey = editMonth,
            initialBill = target,
            existingBills = bills,
            currencySymbol = editCurrency,
            onDismiss = { editTarget = null },
            onSave = { updated -> onSaveBill(updated) { editTarget = null } },
        )
    }

    payTarget?.let { bill ->
        MarkPaidSheet(
            bill = bill,
            currencySymbol = currency,
            onDismiss = { payTarget = null },
            onConfirm = { amount, date, method, recordLedger ->
                onMarkBillPaid(bill, amount, date, method, recordLedger) { payTarget = null }
            },
        )
    }

    deleteTarget?.let { bill ->
        ConfirmDeleteDialog(
            title = s.deleteBillTitle(bill.invoiceNumber),
            message = s.deleteBillMsg(bill.unitNumber),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeleteBill(bill.id)
                deleteTarget = null
            },
        )
    }
}

@Composable
private fun BillMiniStat(label: String, value: String, highlight: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillFormSheet(
    units: List<RentalUnit>,
    preselectedUnit: RentalUnit?,
    monthKey: String,
    initialBill: RentBill? = null,
    existingBills: List<RentBill> = emptyList(),
    currencySymbol: String = "৳",
    onDismiss: () -> Unit,
    onSave: (RentBill) -> Unit,
) {
    val s = appStrings()
    val isEdit = initialBill != null && initialBill.id.isNotBlank()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialUnit = remember(initialBill, preselectedUnit, units) {
        if (initialBill != null) {
            units.firstOrNull { it.id == initialBill.unitId }
                ?: preselectedUnit
                ?: RentalUnit(
                    id = initialBill.unitId,
                    unitNumber = initialBill.unitNumber,
                    tenantName = initialBill.tenantName,
                    tenantPhone = initialBill.tenantPhone,
                    monthlyRent = initialBill.baseRent,
                    serviceCharge = initialBill.serviceCharge,
                )
        } else {
            preselectedUnit ?: units.first()
        }
    }

    var selectedUnit by remember(initialBill?.id) { mutableStateOf(initialUnit) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    val isSelectedUnitOccupiedInMonth = remember(selectedUnit, monthKey) {
        FormatUtils.isUnitOccupiedInMonth(selectedUnit, monthKey)
    }

    val initialAutoArrears = remember(initialBill?.id, selectedUnit.id, monthKey, existingBills, isSelectedUnitOccupiedInMonth) {
        if (isEdit) {
            initialBill?.previousArrears ?: 0.0
        } else if (!isSelectedUnitOccupiedInMonth) {
            0.0
        } else {
            FormatUtils.calculatePreviousArrears(existingBills, selectedUnit.id, monthKey, selectedUnit)
        }
    }

    var baseRent by remember(initialBill?.id) {
        mutableStateOf(
            if (initialBill != null) FormatUtils.formatEditableAmount(initialBill.baseRent)
            else if (!isSelectedUnitOccupiedInMonth) ""
            else FormatUtils.formatEditableAmount(selectedUnit.monthlyRent)
        )
    }
    var serviceCharge by remember(initialBill?.id) {
        mutableStateOf(
            if (initialBill != null) FormatUtils.formatEditableAmount(initialBill.serviceCharge)
            else if (!isSelectedUnitOccupiedInMonth) ""
            else FormatUtils.formatEditableAmount(selectedUnit.serviceCharge)
        )
    }
    var utilityCharge by remember(initialBill?.id) {
        mutableStateOf(initialBill?.let { FormatUtils.formatEditableAmount(it.utilityCharge) }.orEmpty())
    }
    var otherCharges by remember(initialBill?.id) {
        mutableStateOf(initialBill?.let { FormatUtils.formatEditableAmount(it.otherCharges) }.orEmpty())
    }
    var previousArrears by remember(initialBill?.id) {
        mutableStateOf(FormatUtils.formatEditableAmount(initialAutoArrears))
    }
    var autoDetectedArrears by remember(initialBill?.id) { mutableStateOf(if (isEdit || !isSelectedUnitOccupiedInMonth) 0.0 else initialAutoArrears) }
    var discount by remember(initialBill?.id) {
        mutableStateOf(initialBill?.let { FormatUtils.formatEditableAmount(it.discount) }.orEmpty())
    }
    val initialAutoDeposit = remember(initialBill?.id, selectedUnit.id, monthKey, isSelectedUnitOccupiedInMonth, initialAutoArrears) {
        if (isEdit) {
            initialBill?.securityDepositApplied ?: 0.0
        } else if (!isSelectedUnitOccupiedInMonth) {
            0.0
        } else {
            val gross = selectedUnit.monthlyRent + selectedUnit.serviceCharge + initialAutoArrears
            FormatUtils.suggestedDepositDeduction(selectedUnit, monthKey, gross)
        }
    }
    var securityDepositApplied by remember(initialBill?.id) {
        mutableStateOf(FormatUtils.formatEditableAmount(initialAutoDeposit))
    }
    val defaultNextDueDay = remember(selectedUnit.dueDay) {
        if (selectedUnit.dueDay in 1L..28L && selectedUnit.dueDay != 5L) selectedUnit.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH
    }
    var dueDate by remember(initialBill?.id) {
        mutableStateOf(
            initialBill?.dueDate?.ifBlank { FormatUtils.nextMonthDueDate(monthKey, defaultNextDueDay) }
                ?: FormatUtils.nextMonthDueDate(monthKey, defaultNextDueDay)
        )
    }
    var notes by remember(initialBill?.id) { mutableStateOf(initialBill?.notes.orEmpty()) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isEdit) s.editBillTitle else s.createBillTitle,
                style = MaterialTheme.typography.headlineMedium,
            )

            if (!isSelectedUnitOccupiedInMonth) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isEdit) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isEdit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("vacant_month_bill_warning"),
                ) {
                    Text(
                        text = if (isEdit) {
                            s.vacantMonthEditNote(FormatUtils.monthLabel(monthKey))
                        } else {
                            s.vacantMonthNoBillingBanner(FormatUtils.monthLabel(monthKey))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isEdit) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            ExposedDropdownMenuBox(
                expanded = !isEdit && unitMenuExpanded,
                onExpandedChange = { if (!isEdit) unitMenuExpanded = it },
            ) {
                OutlinedTextField(
                    value = "${selectedUnit.unitNumber} • ${if (isSelectedUnitOccupiedInMonth) selectedUnit.tenantName.ifBlank { s.statusVacant } else s.vacantShortTag}",
                    onValueChange = {},
                    readOnly = true,
                    enabled = !isEdit,
                    label = { Text(s.rentalUnitField) },
                    trailingIcon = {
                        if (!isEdit) ExposedDropdownMenuDefaults.TrailingIcon(unitMenuExpanded)
                    },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                if (!isEdit) {
                    ExposedDropdownMenu(
                        expanded = unitMenuExpanded,
                        onDismissRequest = { unitMenuExpanded = false },
                    ) {
                        units.forEach { u ->
                            val occInMonth = FormatUtils.isUnitOccupiedInMonth(u, monthKey)
                            DropdownMenuItem(
                                text = {
                                    Text("${u.unitNumber} • ${if (occInMonth) u.tenantName.ifBlank { s.statusOccupied } else s.vacantShortTag}")
                                },
                                onClick = {
                                    selectedUnit = u
                                    if (occInMonth) {
                                        baseRent = FormatUtils.formatEditableAmount(u.monthlyRent)
                                        serviceCharge = FormatUtils.formatEditableAmount(u.serviceCharge)
                                        val carried = FormatUtils.calculatePreviousArrears(existingBills, u.id, monthKey, u)
                                        autoDetectedArrears = carried
                                        previousArrears = FormatUtils.formatEditableAmount(carried)
                                        val suggestedDep = FormatUtils.suggestedDepositDeduction(
                                            u,
                                            monthKey,
                                            u.monthlyRent + u.serviceCharge + carried,
                                        )
                                        securityDepositApplied = FormatUtils.formatEditableAmount(suggestedDep)
                                    } else {
                                        baseRent = ""
                                        serviceCharge = ""
                                        utilityCharge = ""
                                        otherCharges = ""
                                        autoDetectedArrears = 0.0
                                        previousArrears = ""
                                        securityDepositApplied = ""
                                    }
                                    val nextDay = if (u.dueDay in 1L..28L && u.dueDay != 5L) u.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH
                                    dueDate = FormatUtils.nextMonthDueDate(monthKey, nextDay)
                                    unitMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = baseRent,
                    onValueChange = { baseRent = it },
                    label = { Text(s.baseRentField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("bill_base_rent_input"),
                )
                OutlinedTextField(
                    value = serviceCharge,
                    onValueChange = { serviceCharge = it },
                    label = { Text(s.serviceFeeLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("bill_service_input"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = utilityCharge,
                    onValueChange = { utilityCharge = it },
                    label = { Text(s.utilitiesField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("bill_utility_input"),
                )
                OutlinedTextField(
                    value = otherCharges,
                    onValueChange = { otherCharges = it },
                    label = { Text(s.otherChargesField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("bill_other_input"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = previousArrears,
                    onValueChange = { previousArrears = it },
                    label = { Text(s.arrearsField) },
                    supportingText = if (!isEdit && autoDetectedArrears > 0.0) {
                        { Text(s.autoArrearsHint(FormatUtils.currency(autoDetectedArrears, currencySymbol))) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("bill_arrears_input"),
                )
                OutlinedTextField(
                    value = discount,
                    onValueChange = { discount = it },
                    label = { Text(s.discountField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("bill_discount_input"),
                )
            }
            val detectedPriorForCurrent = remember(selectedUnit.id, monthKey, existingBills, isSelectedUnitOccupiedInMonth) {
                if (!isSelectedUnitOccupiedInMonth) 0.0
                else FormatUtils.calculatePreviousArrears(existingBills, selectedUnit.id, monthKey, selectedUnit)
            }
            val typedArrearsVal = (previousArrears.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            if (isSelectedUnitOccupiedInMonth && detectedPriorForCurrent > typedArrearsVal + 0.009) {
                OutlinedButton(
                    onClick = { previousArrears = FormatUtils.formatEditableAmount(detectedPriorForCurrent) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("apply_prior_arrears_button"),
                ) {
                    Text(s.applyPriorArrearsBtn(FormatUtils.currency(detectedPriorForCurrent, currencySymbol)))
                }
            }
            val rent = (baseRent.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val svc = (serviceCharge.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val util = (utilityCharge.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val oth = (otherCharges.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val arr = (previousArrears.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val disc = (discount.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val depApplied = (securityDepositApplied.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val grossCharges = rent + svc + util + oth + arr
            val total = (grossCharges - depApplied - disc).coerceAtLeast(0.0)
            val existingPaid = initialBill?.paidAmount ?: 0.0
            val newDue = (total - existingPaid).coerceAtLeast(0.0)
            val unitDeposit = selectedUnit.securityDeposit.coerceAtLeast(0.0)
            val isMoveOut = remember(selectedUnit, monthKey) {
                FormatUtils.isMoveOutMonth(selectedUnit, monthKey)
            }

            if (isSelectedUnitOccupiedInMonth && (unitDeposit > 0.0 || depApplied > 0.0 || isMoveOut)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isMoveOut) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(
                        1.dp,
                        if (isMoveOut) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("bill_deposit_adjustment_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isMoveOut) {
                            Text(
                                text = s.moveOutDepositBanner(FormatUtils.monthLabel(monthKey)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (unitDeposit > 0.0) {
                            Text(
                                text = s.depositHeldLabel(FormatUtils.currency(unitDeposit, currencySymbol)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        OutlinedTextField(
                            value = securityDepositApplied,
                            onValueChange = { securityDepositApplied = it },
                            label = { Text(s.depositDeductedField) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("bill_deposit_applied_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (unitDeposit > 0.0) {
                                val suggested = minOf(unitDeposit, (grossCharges - disc).coerceAtLeast(0.0))
                                OutlinedButton(
                                    onClick = { securityDepositApplied = FormatUtils.formatEditableAmount(suggested) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("apply_security_deposit_button"),
                                ) {
                                    Text(
                                        text = s.applyFullDepositBtn(FormatUtils.currency(suggested, currencySymbol)),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (depApplied > 0.0) {
                                TextButton(
                                    onClick = { securityDepositApplied = "" },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("clear_security_deposit_button"),
                                ) {
                                    Text(s.clearDepositBtn)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = dueDate,
                onValueChange = { dueDate = it },
                label = { Text(s.dueDateField) },
                supportingText = {
                    Text(s.dueDateNextMonthHint(FormatUtils.nextMonthDueDate(monthKey, FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH)))
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(s.invoiceNotesField) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (depApplied > 0.0 || disc > 0.0) {
                        Text(
                            text = s.grossBeforeDepositLabel(FormatUtils.currencyExact(grossCharges, currencySymbol)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (depApplied > 0.0) {
                        Text(
                            text = s.depositShortTag(FormatUtils.currencyExact(depApplied, currencySymbol)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = s.computedTotalLabel(FormatUtils.currencyExact(total, currencySymbol)),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    if (depApplied > 0.0) {
                        when {
                            newDue > 0.009 -> Text(
                                text = s.depositShortfallDueText(FormatUtils.currencyExact(newDue, currencySymbol)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            unitDeposit > depApplied + 0.009 -> Text(
                                text = s.depositRefundBalanceText(FormatUtils.currencyExact(unitDeposit - depApplied, currencySymbol)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            else -> Text(
                                text = s.depositSettledPaidText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (isEdit && existingPaid > 0.0) {
                        Text(
                            text = "${FormatUtils.currency(existingPaid, currencySymbol)} paid • ${s.balanceDueText(FormatUtils.currency(newDue, currencySymbol))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (isEdit && !isSelectedUnitOccupiedInMonth && total > 0.0) {
                OutlinedButton(
                    onClick = {
                        baseRent = ""
                        serviceCharge = ""
                        utilityCharge = ""
                        otherCharges = ""
                        previousArrears = ""
                        discount = ""
                        securityDepositApplied = ""
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("clear_vacant_bill_zero_button"),
                ) {
                    Text(s.clearBillToZeroBtn)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = isEdit || isSelectedUnitOccupiedInMonth,
                    onClick = {
                        val effectiveDueDate = dueDate.trim().ifBlank { FormatUtils.nextMonthDueDate(monthKey, defaultNextDueDay) }
                        if (isEdit && initialBill != null) {
                            val updatedStatus = when {
                                total <= 0.0 -> BillStatus.PAID.name
                                existingPaid >= total -> BillStatus.PAID.name
                                existingPaid > 0.0 -> BillStatus.PARTIAL.name
                                initialBill.statusEnum == BillStatus.OVERDUE -> BillStatus.OVERDUE.name
                                else -> BillStatus.PENDING.name
                            }
                            onSave(
                                initialBill.copy(
                                    baseRent = rent,
                                    utilityCharge = util,
                                    serviceCharge = svc,
                                    otherCharges = oth,
                                    previousArrears = arr,
                                    discount = disc,
                                    securityDepositApplied = depApplied,
                                    totalAmount = total,
                                    status = updatedStatus,
                                    dueDate = effectiveDueDate,
                                    notes = notes.trim(),
                                )
                            )
                        } else if (isSelectedUnitOccupiedInMonth) {
                            onSave(
                                RentBill(
                                    unitId = selectedUnit.id,
                                    unitNumber = selectedUnit.unitNumber,
                                    tenantName = selectedUnit.tenantName.ifBlank { "Tenant" },
                                    tenantPhone = selectedUnit.tenantPhone,
                                    billingMonth = monthKey,
                                    invoiceNumber = FormatUtils.invoiceNumber(monthKey, selectedUnit.unitNumber),
                                    baseRent = rent,
                                    utilityCharge = util,
                                    serviceCharge = svc,
                                    otherCharges = oth,
                                    previousArrears = arr,
                                    discount = disc,
                                    securityDepositApplied = depApplied,
                                    totalAmount = total,
                                    paidAmount = 0.0,
                                    dueDate = effectiveDueDate,
                                    status = if (total <= 0.0) BillStatus.PAID.name else BillStatus.PENDING.name,
                                    notes = notes.trim(),
                                )
                            )
                        }
                    },
                    modifier = Modifier.testTag("save_bill_button"),
                ) { Text(if (isEdit) s.saveBillBtn else s.createBillBtn) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkPaidSheet(
    bill: RentBill,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, PaymentMethod, Boolean) -> Unit,
) {
    val s = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amount by remember { mutableStateOf(bill.balanceDue.toString()) }
    var paidDate by remember { mutableStateOf(FormatUtils.todayIso()) }
    var method by remember { mutableStateOf(PaymentMethod.BANK) }
    var recordInLedger by remember { mutableStateOf(true) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(s.recordPaymentTitle(bill.unitNumber), style = MaterialTheme.typography.headlineMedium)
            Text(
                text = s.balanceDueText(FormatUtils.currencyExact(bill.balanceDue, currencySymbol)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text(s.amountReceivedLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = paidDate,
                onValueChange = { paidDate = it },
                label = { Text(s.paymentDateLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                PaymentMethod.entries.forEachIndexed { idx, pm ->
                    val pl = when (pm) {
                        PaymentMethod.BANK -> s.payBank
                        PaymentMethod.CASH -> s.payCash
                        PaymentMethod.MOBILE -> s.payMobile
                        PaymentMethod.CHECK -> s.payCheck
                    }
                    SegmentedButton(
                        selected = method == pm,
                        onClick = { method = pm },
                        shape = SegmentedButtonDefaults.itemShape(idx, PaymentMethod.entries.size),
                    ) { Text(pl, maxLines = 1) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = recordInLedger, onCheckedChange = { recordInLedger = it })
                Text(s.alsoAddToLedger, style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val valAmt = (amount.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                        if (valAmt > 0.0) {
                            onConfirm(valAmt, paidDate.ifBlank { FormatUtils.todayIso() }, method, recordInLedger)
                        }
                    },
                    modifier = Modifier.testTag("confirm_mark_paid_button"),
                ) { Text(s.confirmPaymentBtn) }
            }
        }
    }
}

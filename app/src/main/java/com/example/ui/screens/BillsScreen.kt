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
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGenerateMonthlyBills: () -> Unit,
    onSaveBill: (RentBill, () -> Unit) -> Unit,
    onMarkBillPaid: (RentBill, Double, String, PaymentMethod, Boolean, () -> Unit) -> Unit,
    onDeleteBill: (String) -> Unit,
    onLogReminder: (RentBill, LogChannel, ReminderType, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val currency = profile.currencySymbol.ifBlank { "৳" }
    var filter by remember { mutableStateOf("ALL") }
    var showCreateBill by remember { mutableStateOf(false) }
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

    val unitsMap = remember(units) { units.associateBy { it.id } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateBill = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_bill_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create rent bill")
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
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ReceiptLong,
                        title = s.noBillsMonthTitle(FormatUtils.monthShortLabel(monthKey)),
                        message = if (units.any { it.occupied }) s.noBillsMonthDesc else s.noBillsNoUnitsDesc,
                        actionLabel = if (units.any { it.occupied }) s.generateMonthlyBills else null,
                        onAction = if (units.any { it.occupied }) onGenerateMonthlyBills else null,
                        actionTag = "bills_empty_generate_button",
                    )
                }
            } else {
                items(monthBills, key = { it.id }) { bill ->
                    val unit = unitsMap[bill.unitId]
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    BillMiniStat(s.rentCol, FormatUtils.currency(bill.baseRent, currency))
                                    BillMiniStat(s.chargesCol, FormatUtils.currency(bill.serviceCharge + bill.utilityCharge + bill.otherCharges, currency))
                                    BillMiniStat(s.balanceCol, FormatUtils.currency(bill.balanceDue, currency), highlight = !isPaid)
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
                                                RentBillPdfGenerator.generatePdf(context, bill, unit, profile)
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
                                    if (!isPaid) {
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
                                                        if (isPaid) profile.receiptTemplate else if (isOverdue) profile.overdueTemplate else profile.rentReminderTemplate,
                                                        bill.tenantName,
                                                        bill.unitNumber,
                                                        unit?.buildingName?.ifBlank { profile.propertyName } ?: profile.propertyName,
                                                        bill.billingMonth,
                                                        FormatUtils.currency(if (isPaid) bill.totalAmount else bill.balanceDue, currency),
                                                        bill.dueDate,
                                                    )
                                                    val pdf = RentBillPdfGenerator.generatePdf(context, bill, unit, profile).getOrNull()
                                                    MessagingDispatcher.sendViaWhatsApp(context, bill.tenantPhone, msg, pdf)
                                                    onLogReminder(bill, LogChannel.WHATSAPP, if (isPaid) ReminderType.RECEIPT else if (isOverdue) ReminderType.OVERDUE else ReminderType.MONTHLY_DUE, msg)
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
                                                        if (isPaid) profile.receiptTemplate else if (isOverdue) profile.overdueTemplate else profile.rentReminderTemplate,
                                                        bill.tenantName,
                                                        bill.unitNumber,
                                                        unit?.buildingName?.ifBlank { profile.propertyName } ?: profile.propertyName,
                                                        bill.billingMonth,
                                                        FormatUtils.currency(if (isPaid) bill.totalAmount else bill.balanceDue, currency),
                                                        bill.dueDate,
                                                    )
                                                    val pdf = RentBillPdfGenerator.generatePdf(context, bill, unit, profile).getOrNull()
                                                    MessagingDispatcher.sendViaImo(context, msg, pdf)
                                                    onLogReminder(bill, LogChannel.IMO, if (isPaid) ReminderType.RECEIPT else if (isOverdue) ReminderType.OVERDUE else ReminderType.MONTHLY_DUE, msg)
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

    if (showCreateBill) {
        if (units.isEmpty()) {
            showCreateBill = false
            Toast.makeText(context, "Add a rental unit before creating a bill.", Toast.LENGTH_SHORT).show()
        } else {
            BillFormSheet(
                units = units,
                preselectedUnit = units.firstOrNull { it.occupied } ?: units.first(),
                monthKey = monthKey,
                onDismiss = { showCreateBill = false },
                onSave = { bill -> onSaveBill(bill) { showCreateBill = false } },
            )
        }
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
    onDismiss: () -> Unit,
    onSave: (RentBill) -> Unit,
) {
    val s = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedUnit by remember { mutableStateOf(preselectedUnit ?: units.first()) }
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var baseRent by remember { mutableStateOf(selectedUnit.monthlyRent.takeIf { it > 0 }?.toString().orEmpty()) }
    var serviceCharge by remember { mutableStateOf(selectedUnit.serviceCharge.takeIf { it > 0 }?.toString().orEmpty()) }
    var utilityCharge by remember { mutableStateOf("") }
    var otherCharges by remember { mutableStateOf("") }
    var previousArrears by remember { mutableStateOf("") }
    var discount by remember { mutableStateOf("") }
    val defaultNextDueDay = remember(selectedUnit.dueDay) {
        if (selectedUnit.dueDay in 1L..28L && selectedUnit.dueDay != 5L) selectedUnit.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH
    }
    var dueDate by remember { mutableStateOf(FormatUtils.nextMonthDueDate(monthKey, defaultNextDueDay)) }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(s.createBillTitle, style = MaterialTheme.typography.headlineMedium)

            ExposedDropdownMenuBox(
                expanded = unitMenuExpanded,
                onExpandedChange = { unitMenuExpanded = it },
            ) {
                OutlinedTextField(
                    value = "${selectedUnit.unitNumber} • ${selectedUnit.tenantName.ifBlank { s.statusVacant }}",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(s.rentalUnitField) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(unitMenuExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                ExposedDropdownMenu(
                    expanded = unitMenuExpanded,
                    onDismissRequest = { unitMenuExpanded = false },
                ) {
                    units.forEach { u ->
                        DropdownMenuItem(
                            text = { Text("${u.unitNumber} • ${u.tenantName.ifBlank { s.statusVacant }}") },
                            onClick = {
                                selectedUnit = u
                                baseRent = u.monthlyRent.takeIf { it > 0 }?.toString().orEmpty()
                                serviceCharge = u.serviceCharge.takeIf { it > 0 }?.toString().orEmpty()
                                val nextDay = if (u.dueDay in 1L..28L && u.dueDay != 5L) u.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH
                                dueDate = FormatUtils.nextMonthDueDate(monthKey, nextDay)
                                unitMenuExpanded = false
                            },
                        )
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
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = serviceCharge,
                    onValueChange = { serviceCharge = it },
                    label = { Text(s.serviceFeeLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = utilityCharge,
                    onValueChange = { utilityCharge = it },
                    label = { Text(s.utilitiesField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = otherCharges,
                    onValueChange = { otherCharges = it },
                    label = { Text(s.otherChargesField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = previousArrears,
                    onValueChange = { previousArrears = it },
                    label = { Text(s.arrearsField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = discount,
                    onValueChange = { discount = it },
                    label = { Text(s.discountField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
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

            val rent = (baseRent.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val svc = (serviceCharge.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val util = (utilityCharge.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val oth = (otherCharges.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val arr = (previousArrears.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val disc = (discount.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val total = (rent + svc + util + oth + arr - disc).coerceAtLeast(0.0)

            Text(
                text = s.computedTotalLabel(FormatUtils.currencyExact(total, "৳")),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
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
                                totalAmount = total,
                                paidAmount = 0.0,
                                dueDate = dueDate.ifBlank { FormatUtils.nextMonthDueDate(monthKey, defaultNextDueDay) },
                                status = BillStatus.PENDING.name,
                                notes = notes.trim(),
                            )
                        )
                    },
                    modifier = Modifier.testTag("save_bill_button"),
                ) { Text(s.createBillBtn) }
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

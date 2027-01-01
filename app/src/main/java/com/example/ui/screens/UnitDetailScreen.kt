package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BillStatus
import com.example.data.LandlordProfile
import com.example.data.LogChannel
import com.example.data.MaintenancePriority
import com.example.data.MaintenanceRecord
import com.example.data.MaintenanceStatus
import com.example.data.PaymentMethod
import com.example.data.ReminderLog
import com.example.data.ReminderType
import com.example.data.RentBill
import com.example.data.RentalUnit
import com.example.notifications.MessagingDispatcher
import com.example.pdf.RentBillPdfGenerator
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.Tone
import com.example.ui.theme.ImoBlue
import com.example.ui.theme.WhatsAppGreen
import com.example.util.FormatUtils
import com.example.util.appStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnitDetailScreen(
    unit: RentalUnit,
    profile: LandlordProfile,
    bills: List<RentBill>,
    maintenance: List<MaintenanceRecord>,
    reminders: List<ReminderLog>,
    selectedMonth: String,
    canEdit: Boolean = true,
    onBack: () -> Unit,
    onSaveUnit: (RentalUnit, String, () -> Unit) -> Unit,
    onDeleteUnit: (String, () -> Unit) -> Unit,
    onSaveBill: (RentBill, () -> Unit) -> Unit,
    onMarkBillPaid: (RentBill, Double, String, PaymentMethod, Boolean, () -> Unit) -> Unit,
    onSaveMaintenance: (MaintenanceRecord, Boolean, () -> Unit) -> Unit,
    onDeleteMaintenance: (String) -> Unit,
    onLogReminder: (LogChannel, ReminderType, String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val resolvedUnit = remember(unit, selectedMonth) { FormatUtils.resolveUnitForMonth(unit, selectedMonth) }
    val resolvedProfile = remember(profile, selectedMonth) { FormatUtils.resolveProfileForMonth(profile, selectedMonth) }
    val occupiedInMonth = remember(resolvedUnit, selectedMonth) { FormatUtils.isUnitOccupiedInMonth(resolvedUnit, selectedMonth) }
    val currency = resolvedProfile.currencySymbol.ifBlank { "৳" }
    var activeTab by remember { mutableIntStateOf(0) }
    var showEditUnit by remember { mutableStateOf(false) }
    var showDeleteUnit by remember { mutableStateOf(false) }
    var showCreateBill by remember { mutableStateOf(false) }
    var editTargetBill by remember { mutableStateOf<RentBill?>(null) }
    var payTargetBill by remember { mutableStateOf<RentBill?>(null) }
    var editTicket by remember { mutableStateOf<MaintenanceRecord?>(null) }

    val unitBills = remember(bills, unit.id) { bills.filter { it.unitId == unit.id } }
    val unitTickets = remember(maintenance, unit.id) { maintenance.filter { it.unitId == unit.id } }
    val unitReminders = remember(reminders, unit.id) { reminders.filter { it.unitId == unit.id } }

    val tabs = listOf(s.tabOverview, s.tabBills, s.tabRepairs, s.tabAlerts)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(resolvedUnit.unitNumber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = resolvedUnit.buildingName.ifBlank { resolvedProfile.propertyName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("unit_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (canEdit) {
                        IconButton(onClick = { showEditUnit = true }, modifier = Modifier.testTag("unit_detail_edit")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit unit")
                        }
                        IconButton(onClick = { showDeleteUnit = true }, modifier = Modifier.testTag("unit_detail_delete")) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete unit")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (canEdit) {
                when (activeTab) {
                    1 -> if (occupiedInMonth) {
                        FloatingActionButton(
                            onClick = { showCreateBill = true },
                            modifier = Modifier.testTag("unit_add_bill_fab"),
                        ) { Icon(Icons.Rounded.Add, contentDescription = "Create bill") }
                    }
                    2 -> FloatingActionButton(
                        onClick = {
                            editTicket = MaintenanceRecord(
                                unitId = resolvedUnit.id,
                                unitNumber = resolvedUnit.unitNumber,
                                reportedDate = FormatUtils.todayIso(),
                            )
                        },
                        modifier = Modifier.testTag("unit_add_repair_fab"),
                    ) { Icon(Icons.Rounded.Add, contentDescription = "Log maintenance") }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Compact tenant contact bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusBadge(
                            text = if (occupiedInMonth) s.statusOccupied else s.statusVacant,
                            tone = if (occupiedInMonth) Tone.PAID else Tone.NEUTRAL,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = resolvedUnit.tenantName.ifBlank { s.statusVacant },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "${FormatUtils.currency(resolvedUnit.monthlyRent, currency)} ${s.perMonthSuffix} • ${s.dueDayLabel(resolvedUnit.dueDay)} (${FormatUtils.monthShortLabel(selectedMonth)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    Row {
                        IconButton(onClick = { MessagingDispatcher.dialPhone(context, resolvedUnit.tenantPhone) }) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = {
                                val msg = FormatUtils.renderTemplate(
                                    resolvedProfile.rentReminderTemplate,
                                    resolvedUnit.tenantName,
                                    resolvedUnit.unitNumber,
                                    resolvedUnit.buildingName.ifBlank { resolvedProfile.propertyName },
                                    selectedMonth,
                                    FormatUtils.currency(resolvedUnit.monthlyRent + resolvedUnit.serviceCharge, currency),
                                    FormatUtils.nextMonthDueDate(
                                        selectedMonth,
                                        if (resolvedUnit.dueDay in 1L..28L && resolvedUnit.dueDay != 5L) resolvedUnit.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH,
                                    ),
                                )
                                MessagingDispatcher.sendViaWhatsApp(context, resolvedUnit.tenantPhone, msg)
                                if (canEdit) {
                                    onLogReminder(LogChannel.WHATSAPP, ReminderType.MONTHLY_DUE, msg)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = "WhatsApp", tint = WhatsAppGreen)
                        }
                        IconButton(
                            onClick = {
                                val msg = FormatUtils.renderTemplate(
                                    resolvedProfile.rentReminderTemplate,
                                    resolvedUnit.tenantName,
                                    resolvedUnit.unitNumber,
                                    resolvedUnit.buildingName.ifBlank { resolvedProfile.propertyName },
                                    selectedMonth,
                                    FormatUtils.currency(resolvedUnit.monthlyRent + resolvedUnit.serviceCharge, currency),
                                    FormatUtils.nextMonthDueDate(
                                        selectedMonth,
                                        if (resolvedUnit.dueDay in 1L..28L && resolvedUnit.dueDay != 5L) resolvedUnit.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH,
                                    ),
                                )
                                MessagingDispatcher.sendViaImo(context, msg)
                                if (canEdit) {
                                    onLogReminder(LogChannel.IMO, ReminderType.MONTHLY_DUE, msg)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = "Imo", tint = ImoBlue)
                        }
                    }
                }
            }

            PrimaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("unit_tab_$idx"),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeTab) {
                    0 -> {
                        item {
                            DetailInfoCard(
                                title = s.leaseTermsTitle,
                                rows = listOf(
                                    s.monthlyRentRow to FormatUtils.currency(resolvedUnit.monthlyRent, currency),
                                    s.serviceChargeRow to FormatUtils.currency(resolvedUnit.serviceCharge, currency),
                                    s.depositRow to FormatUtils.currency(resolvedUnit.securityDeposit, currency),
                                    s.dueDayRow to s.dueDayOfMonthValue(resolvedUnit.dueDay),
                                    s.floorLayoutRow to listOf(resolvedUnit.floor, resolvedUnit.unitType).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "—" },
                                    s.leasePeriodRow to listOf(resolvedUnit.leaseStart, resolvedUnit.leaseEnd).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { "—" },
                                ),
                            )
                        }
                        item {
                            DetailInfoCard(
                                title = s.tenantDetailsTitle,
                                rows = listOf(
                                    s.fullNameRow to resolvedUnit.tenantName.ifBlank { "—" },
                                    s.phoneRow to resolvedUnit.tenantPhone.ifBlank { "—" },
                                    s.emailRow to resolvedUnit.tenantEmail.ifBlank { "—" },
                                    s.emergencyRow to resolvedUnit.emergencyContact.ifBlank { "—" },
                                ),
                            )
                        }
                        if (resolvedUnit.notes.isNotBlank()) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(s.notesTitle, style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(6.dp))
                                        Text(resolvedUnit.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (unitBills.isEmpty()) {
                            val canBillSelectedMonth = occupiedInMonth
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.ReceiptLong,
                                    title = s.noBillsUnitTitle,
                                    message = if (canBillSelectedMonth) {
                                        s.noBillsUnitDesc
                                    } else {
                                        s.vacantMonthNoBillingBanner(FormatUtils.monthLabel(selectedMonth))
                                    },
                                    actionLabel = if (canBillSelectedMonth && canEdit) s.createMonthlyBill else null,
                                    onAction = if (canBillSelectedMonth && canEdit) ({ showCreateBill = true }) else null,
                                    actionTag = "unit_empty_create_bill",
                                )
                            }
                        } else {
                            items(unitBills, key = { it.id }) { bill ->
                                val billUnit = FormatUtils.resolveUnitForMonth(unit, bill.billingMonth)
                                val billProfile = FormatUtils.resolveProfileForMonth(profile, bill.billingMonth)
                                UnitBillCard(
                                    bill = bill,
                                    currency = billProfile.currencySymbol.ifBlank { currency },
                                    canEdit = canEdit,
                                    onGeneratePdf = {
                                        scope.launch {
                                            RentBillPdfGenerator.generatePdf(context, bill, billUnit, billProfile)
                                                .onSuccess { RentBillPdfGenerator.openPdf(context, it) }
                                                .onFailure { Toast.makeText(context, "Could not generate PDF.", Toast.LENGTH_SHORT).show() }
                                        }
                                    },
                                    onShareWhatsApp = {
                                        scope.launch {
                                            val msg = FormatUtils.renderTemplate(
                                                if (bill.statusEnum == BillStatus.PAID) billProfile.receiptTemplate else billProfile.rentReminderTemplate,
                                                bill.tenantName,
                                                bill.unitNumber,
                                                billUnit.buildingName.ifBlank { billProfile.propertyName },
                                                bill.billingMonth,
                                                FormatUtils.currency(bill.balanceDue.takeIf { it > 0 } ?: bill.totalAmount, currency),
                                                bill.dueDate,
                                            )
                                            val pdf = RentBillPdfGenerator.generatePdf(context, bill, billUnit, billProfile).getOrNull()
                                            MessagingDispatcher.sendViaWhatsApp(context, bill.tenantPhone, msg, pdf)
                                            if (canEdit) {
                                                onLogReminder(LogChannel.WHATSAPP, if (bill.statusEnum == BillStatus.PAID) ReminderType.RECEIPT else ReminderType.MONTHLY_DUE, msg)
                                            }
                                        }
                                    },
                                    onMarkPaid = { payTargetBill = bill },
                                    onEdit = { editTargetBill = bill },
                                )
                            }
                        }
                    }

                    2 -> {
                        if (unitTickets.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Build,
                                    title = s.noRepairsTitle,
                                    message = s.noRepairsDesc,
                                    actionLabel = if (canEdit) s.logRepairTicket else null,
                                    onAction = if (canEdit) ({
                                        editTicket = MaintenanceRecord(
                                            unitId = unit.id,
                                            unitNumber = unit.unitNumber,
                                            reportedDate = FormatUtils.todayIso(),
                                        )
                                    }) else null,
                                    actionTag = "unit_empty_log_repair",
                                )
                            }
                        } else {
                            items(unitTickets, key = { it.id }) { ticket ->
                                MaintenanceTicketCard(
                                    ticket = ticket,
                                    currency = currency,
                                    canEdit = canEdit,
                                    onEdit = { editTicket = ticket },
                                    onDelete = { onDeleteMaintenance(ticket.id) },
                                )
                            }
                        }
                    }

                    3 -> {
                        if (unitReminders.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.NotificationsActive,
                                    title = s.noRemindersUnitTitle,
                                    message = s.noRemindersUnitDesc,
                                )
                            }
                        } else {
                            items(unitReminders, key = { it.id }) { log ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            StatusBadge(
                                                text = log.channelEnum.label,
                                                tone = if (log.channelEnum == LogChannel.WHATSAPP) Tone.PAID else Tone.PENDING,
                                            )
                                            Text(
                                                text = FormatUtils.monthLabel(log.billingMonth),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = log.messageBody,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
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

    if (showEditUnit && canEdit) {
        UnitFormSheet(
            initialUnit = resolvedUnit,
            initialEffectiveMonth = selectedMonth,
            onDismiss = { showEditUnit = false },
            onSave = { updated, effMonth -> onSaveUnit(updated, effMonth) { showEditUnit = false } },
        )
    }

    if (showDeleteUnit && canEdit) {
        ConfirmDeleteDialog(
            title = s.deleteUnitConfirmTitle(resolvedUnit.unitNumber),
            message = s.deleteUnitConfirmMsg,
            onDismiss = { showDeleteUnit = false },
            onConfirm = {
                showDeleteUnit = false
                onDeleteUnit(resolvedUnit.id, onBack)
            },
        )
    }

    if (showCreateBill && canEdit) {
        BillFormSheet(
            units = listOf(resolvedUnit),
            preselectedUnit = resolvedUnit,
            monthKey = selectedMonth,
            existingBills = bills,
            currencySymbol = currency,
            onDismiss = { showCreateBill = false },
            onSave = { bill -> onSaveBill(bill) { showCreateBill = false } },
        )
    }

    if (canEdit) {
        editTargetBill?.let { target ->
            val billMonth = target.billingMonth.ifBlank { selectedMonth }
            val unitForTarget = FormatUtils.resolveUnitForMonth(unit, billMonth)
            BillFormSheet(
                units = listOf(unitForTarget),
                preselectedUnit = unitForTarget,
                monthKey = billMonth,
                initialBill = target,
                existingBills = bills,
                currencySymbol = currency,
                onDismiss = { editTargetBill = null },
                onSave = { updated -> onSaveBill(updated) { editTargetBill = null } },
            )
        }

        payTargetBill?.let { target ->
            MarkPaidSheet(
                bill = target,
                currencySymbol = currency,
                onDismiss = { payTargetBill = null },
                onConfirm = { amount, date, method, logToLedger ->
                    onMarkBillPaid(target, amount, date, method, logToLedger) {
                        payTargetBill = null
                    }
                },
            )
        }

        editTicket?.let { ticket ->
            MaintenanceFormSheet(
                initial = ticket,
                onDismiss = { editTicket = null },
                onSave = { updated, logExpense ->
                    onSaveMaintenance(updated, logExpense) { editTicket = null }
                },
            )
        }
    }
}

@Composable
private fun DetailInfoCard(
    title: String,
    rows: List<Pair<String, String>>,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun UnitBillCard(
    bill: RentBill,
    currency: String,
    canEdit: Boolean = true,
    onGeneratePdf: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onMarkPaid: () -> Unit,
    onEdit: () -> Unit,
) {
    val s = appStrings()
    val isPaid = bill.statusEnum == BillStatus.PAID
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
                    Text(FormatUtils.monthLabel(bill.billingMonth), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${bill.invoiceNumber} • ${s.dueLabel(bill.dueDate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val badgeLabel = when (bill.statusEnum) {
                    BillStatus.PAID -> s.statusPaid
                    BillStatus.OVERDUE -> s.statusOverdue
                    BillStatus.PARTIAL -> s.statusPartial
                    BillStatus.PENDING -> s.statusPending
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    StatusBadge(
                        text = badgeLabel,
                        tone = when (bill.statusEnum) {
                            BillStatus.PAID -> Tone.PAID
                            BillStatus.OVERDUE -> Tone.OVERDUE
                            BillStatus.PARTIAL -> Tone.PENDING
                            BillStatus.PENDING -> Tone.PENDING
                        },
                    )
                    if (canEdit) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("unit_bill_edit_${bill.invoiceNumber}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = s.edit,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${s.rentCol}: ${FormatUtils.currency(bill.totalAmount, currency)}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "${s.balanceCol}: ${FormatUtils.currency(bill.balanceDue, currency)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isPaid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                )
            }
            if (bill.previousArrears > 0.0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.arrearsShortTag(FormatUtils.currency(bill.previousArrears, currency)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (bill.securityDepositApplied > 0.0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.depositShortTag(FormatUtils.currency(bill.securityDepositApplied, currency)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onGeneratePdf,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.pdfBtn, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onShareWhatsApp,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = "Send via WhatsApp", tint = WhatsAppGreen, modifier = Modifier.size(18.dp))
                }
                if (!isPaid && canEdit) {
                    Button(
                        onClick = onMarkPaid,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.payBtn, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun MaintenanceTicketCard(
    ticket: MaintenanceRecord,
    currency: String,
    canEdit: Boolean = true,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val s = appStrings()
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
                    Text(ticket.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = s.reportedLabel(ticket.reportedDate) + (ticket.vendorName.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val stLabel = when (ticket.statusEnum) {
                    MaintenanceStatus.RESOLVED -> s.statusResolved
                    MaintenanceStatus.IN_PROGRESS -> s.statusInProgress
                    MaintenanceStatus.OPEN -> s.statusOpen
                }
                StatusBadge(
                    text = stLabel,
                    tone = when (ticket.statusEnum) {
                        MaintenanceStatus.RESOLVED -> Tone.PAID
                        MaintenanceStatus.IN_PROGRESS -> Tone.PENDING
                        MaintenanceStatus.OPEN -> Tone.OVERDUE
                    },
                )
            }
            if (ticket.description.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(ticket.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val prLabel = when (ticket.priorityEnum) {
                    MaintenancePriority.URGENT -> s.priorityUrgent
                    MaintenancePriority.HIGH -> s.priorityHigh
                    MaintenancePriority.LOW -> s.priorityLow
                    MaintenancePriority.MEDIUM -> s.priorityMedium
                }
                Text(
                    text = "${FormatUtils.currency(ticket.actualCost.takeIf { it > 0 } ?: ticket.estimatedCost, currency)} ($prLabel)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (canEdit) {
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ticket", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete ticket", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintenanceFormSheet(
    initial: MaintenanceRecord,
    onDismiss: () -> Unit,
    onSave: (MaintenanceRecord, Boolean) -> Unit,
) {
    val st = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var priority by remember { mutableStateOf(initial.priorityEnum) }
    var status by remember { mutableStateOf(initial.statusEnum) }
    var estimatedCost by remember { mutableStateOf(if (initial.estimatedCost > 0) initial.estimatedCost.toString() else "") }
    var actualCost by remember { mutableStateOf(if (initial.actualCost > 0) initial.actualCost.toString() else "") }
    var vendorName by remember { mutableStateOf(initial.vendorName) }
    var recordExpense by remember { mutableStateOf(false) }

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
                text = if (initial.id.isBlank()) st.logMaintenanceTitle else st.updateTicketTitle,
                style = MaterialTheme.typography.headlineMedium,
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(st.issueTitleLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("maintenance_title_input"),
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(st.descriptionLabel) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(st.priorityLabel, style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MaintenancePriority.entries.forEachIndexed { idx, p ->
                    val pl = when (p) {
                        MaintenancePriority.LOW -> st.priorityLow
                        MaintenancePriority.MEDIUM -> st.priorityMedium
                        MaintenancePriority.HIGH -> st.priorityHigh
                        MaintenancePriority.URGENT -> st.priorityUrgent
                    }
                    SegmentedButton(
                        selected = priority == p,
                        onClick = { priority = p },
                        shape = SegmentedButtonDefaults.itemShape(idx, MaintenancePriority.entries.size),
                    ) { Text(pl, maxLines = 1) }
                }
            }
            Text(st.statusLabel, style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MaintenanceStatus.entries.forEachIndexed { idx, s ->
                    val sl = when (s) {
                        MaintenanceStatus.OPEN -> st.statusOpen
                        MaintenanceStatus.IN_PROGRESS -> st.statusInProgress
                        MaintenanceStatus.RESOLVED -> st.statusResolved
                    }
                    SegmentedButton(
                        selected = status == s,
                        onClick = { status = s },
                        shape = SegmentedButtonDefaults.itemShape(idx, MaintenanceStatus.entries.size),
                    ) { Text(sl, maxLines = 1) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = estimatedCost,
                    onValueChange = { estimatedCost = it },
                    label = { Text(st.estCostLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = actualCost,
                    onValueChange = { actualCost = it },
                    label = { Text(st.actualCostLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = vendorName,
                onValueChange = { vendorName = it },
                label = { Text(st.vendorLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = recordExpense, onCheckedChange = { recordExpense = it })
                Text(st.logExpenseCheckbox, style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(st.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (title.isBlank()) return@Button
                        val today = FormatUtils.todayIso()
                        onSave(
                            initial.copy(
                                title = title.trim(),
                                description = description.trim(),
                                priority = priority.name,
                                status = status.name,
                                estimatedCost = (estimatedCost.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                actualCost = (actualCost.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                resolvedDate = if (status == MaintenanceStatus.RESOLVED) today else initial.resolvedDate,
                                vendorName = vendorName.trim(),
                            ),
                            recordExpense,
                        )
                    },
                    modifier = Modifier.testTag("save_maintenance_button"),
                ) {
                    Text(st.saveTicket)
                }
            }
        }
    }
}

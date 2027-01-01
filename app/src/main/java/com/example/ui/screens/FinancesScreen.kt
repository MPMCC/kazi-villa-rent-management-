package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EXPENSE_CATEGORIES
import com.example.data.INCOME_CATEGORIES
import com.example.data.LandlordProfile
import com.example.data.LedgerTransaction
import com.example.data.PaymentMethod
import com.example.data.RentBill
import com.example.data.RentalUnit
import com.example.data.TransactionType
import com.example.pdf.MonthlyStatementPdfGenerator
import com.example.pdf.RentBillPdfGenerator
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExpenseBreakdownCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.ImoBlue
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.WhatsAppGreen
import com.example.util.FormatUtils
import com.example.util.appStrings
import com.example.viewmodel.DashboardSummary
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun FinancesScreen(
    profile: LandlordProfile,
    summary: DashboardSummary,
    transactions: List<LedgerTransaction>,
    bills: List<RentBill>,
    units: List<RentalUnit>,
    canEdit: Boolean = true,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveTransaction: (LedgerTransaction, () -> Unit) -> Unit,
    onDeleteTransaction: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val monthProfile = remember(profile, summary.monthKey) { FormatUtils.resolveProfileForMonth(profile, summary.monthKey) }
    val currency = monthProfile.currencySymbol.ifBlank { "৳" }
    var filter by remember { mutableStateOf("ALL") }
    var editTx by remember { mutableStateOf<LedgerTransaction?>(null) }
    var deleteTx by remember { mutableStateOf<LedgerTransaction?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var readyPdfFile by remember { mutableStateOf<File?>(null) }

    val monthTransactions = remember(transactions, summary.monthKey, filter) {
        val base = transactions.filter { it.monthKey == summary.monthKey }
        when (filter) {
            "INCOME" -> base.filter { it.typeEnum == TransactionType.INCOME }
            "EXPENSE" -> base.filter { it.typeEnum == TransactionType.EXPENSE }
            else -> base
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = {
                        editTx = LedgerTransaction(
                            type = TransactionType.EXPENSE.name,
                            category = EXPENSE_CATEGORIES.first(),
                            date = FormatUtils.todayIso(),
                            monthKey = summary.monthKey,
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_transaction_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Record income or expense")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.financialLedgerTitle, style = MaterialTheme.typography.headlineLarge)
                        Text(
                            text = s.financialLedgerSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            isExportingPdf = true
                            scope.launch {
                                MonthlyStatementPdfGenerator.generatePdf(
                                    context = context,
                                    monthKey = summary.monthKey,
                                    profile = monthProfile,
                                    bills = bills,
                                    transactions = transactions,
                                ).onSuccess { file ->
                                    isExportingPdf = false
                                    readyPdfFile = file
                                }.onFailure {
                                    isExportingPdf = false
                                    Toast.makeText(context, "Could not generate statement PDF.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = !isExportingPdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("generate_monthly_statement_pdf_button"),
                    ) {
                        if (isExportingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(s.monthlyStatementPdfBtn, maxLines = 1)
                    }
                }
            }

            item {
                MonthSelectorBar(
                    monthKey = summary.monthKey,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                )
            }

            // Net Operating Income Hero Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = EmeraldDeep,
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = s.netOperatingIncome,
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = FormatUtils.currencyExact(summary.netOperatingIncome, currency),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        if (summary.previousMonthSavings > 0.0) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GoldAccent.copy(alpha = 0.2f),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = s.prevMonthSavedLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GoldAccent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "+${FormatUtils.currencyExact(summary.previousMonthSavings, currency)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowDownward,
                                        contentDescription = null,
                                        tint = Color(0xFF7AF2C7),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(s.incomeLabel, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                        Text(
                                            FormatUtils.currency(summary.monthIncome, currency),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (summary.extraIncome > 0.0) {
                                            Text(
                                                "${s.rentIncomeLabel}: ${FormatUtils.currency(summary.rentIncome, currency)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowUpward,
                                        contentDescription = null,
                                        tint = Color(0xFFF4B266),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(s.expensesLabel, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                        Text(
                                            FormatUtils.currency(summary.monthExpense, currency),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                        if (summary.previousMonthSavings > 0.0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "${s.thisMonthSurplusLabel}: ${FormatUtils.currency(summary.monthlyNetBalance, currency)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                        }
                    }
                }
            }

            item {
                CashFlowBarChart(
                    points = summary.chartPoints,
                    currencySymbol = currency,
                )
            }

            item {
                ExpenseBreakdownCard(
                    categories = summary.expenseBreakdown,
                    currencySymbol = currency,
                )
            }

            if (summary.rentIncome > 0.0) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    ) {
                        Text(
                            text = s.rentAutoIncomeNote(FormatUtils.currency(summary.rentIncome, currency)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("ALL" to s.all, "INCOME" to s.incomeLabel, "EXPENSE" to s.expensesLabel).forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("finance_filter_$key"),
                        )
                    }
                }
            }

            if (monthTransactions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = s.noLedgerTitle(FormatUtils.monthShortLabel(summary.monthKey)),
                        message = s.noLedgerDesc,
                        actionLabel = if (canEdit) s.recordTransaction else null,
                        onAction = if (canEdit) ({
                            editTx = LedgerTransaction(
                                type = TransactionType.EXPENSE.name,
                                category = EXPENSE_CATEGORIES.first(),
                                date = FormatUtils.todayIso(),
                                monthKey = summary.monthKey,
                            )
                        }) else null,
                        actionTag = "finances_empty_add_button",
                    )
                }
            } else {
                items(monthTransactions, key = { it.id }) { tx ->
                    val isIncome = tx.typeEnum == TransactionType.INCOME
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isIncome) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                    contentDescription = null,
                                    tint = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOf(tx.category, tx.unitNumber, tx.date)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (isIncome) "+" else "-") + FormatUtils.currency(tx.amount, currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isIncome) StatusPaid else StatusOverdue,
                                )
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { editTx = tx }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit transaction", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { deleteTx = tx }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete transaction", modifier = Modifier.size(16.dp))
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

    if (canEdit) {
        editTx?.let { tx ->
            TransactionFormSheet(
                initial = tx,
                units = units,
                onDismiss = { editTx = null },
                onSave = { updated -> onSaveTransaction(updated) { editTx = null } },
            )
        }
    }

    readyPdfFile?.let { file ->
        val monthLbl = FormatUtils.monthLabel(summary.monthKey)
        val shareMsg = "${monthProfile.propertyName.ifBlank { "Kazi Villa" }} — Monthly Income & Expense Statement ($monthLbl)\n" +
            "${s.incomeLabel}: ${FormatUtils.currency(summary.monthIncome, currency)} | " +
            "${s.expensesLabel}: ${FormatUtils.currency(summary.monthExpense, currency)} | " +
            "Net: ${FormatUtils.currency(summary.netOperatingIncome, currency)}"
        AlertDialog(
            onDismissRequest = { readyPdfFile = null },
            title = { Text(s.monthlyStatementReadyTitle(monthLbl)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${s.incomeLabel}: ${FormatUtils.currencyExact(summary.monthIncome, currency)}\n" +
                            "${s.expensesLabel}: ${FormatUtils.currencyExact(summary.monthExpense, currency)}\n" +
                            "Net: ${FormatUtils.currencyExact(summary.netOperatingIncome, currency)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = { RentBillPdfGenerator.openPdf(context, file) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_statement_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.openPrintPdfBtn)
                    }
                    OutlinedButton(
                        onClick = { RentBillPdfGenerator.sharePdf(context, file, "com.whatsapp", shareMsg) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, tint = WhatsAppGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.whatsAppBtn)
                    }
                    OutlinedButton(
                        onClick = { RentBillPdfGenerator.sharePdf(context, file, null, shareMsg) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, tint = ImoBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.shareOtherBtn)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { readyPdfFile = null }) { Text(s.close) }
            },
        )
    }

    deleteTx?.let { tx ->
        ConfirmDeleteDialog(
            title = s.deleteEntryTitle,
            message = s.deleteEntryMsg(tx.title, FormatUtils.currency(tx.amount, currency)),
            onDismiss = { deleteTx = null },
            onConfirm = {
                onDeleteTransaction(tx.id)
                deleteTx = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionFormSheet(
    initial: LedgerTransaction,
    units: List<RentalUnit>,
    onDismiss: () -> Unit,
    onSave: (LedgerTransaction) -> Unit,
) {
    val s = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember { mutableStateOf(initial.typeEnum) }
    val categories = if (type == TransactionType.INCOME) INCOME_CATEGORIES else EXPENSE_CATEGORIES
    var category by remember(type) {
        mutableStateOf(if (initial.category in categories) initial.category else categories.first())
    }
    var catExpanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(initial.title) }
    var amount by remember { mutableStateOf(if (initial.amount > 0) initial.amount.toString() else "") }
    var date by remember { mutableStateOf(initial.date.ifBlank { FormatUtils.todayIso() }) }
    var method by remember { mutableStateOf(initial.paymentMethodEnum) }
    var unitNumber by remember { mutableStateOf(initial.unitNumber) }
    var unitId by remember { mutableStateOf(initial.unitId) }
    var unitExpanded by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(initial.notes) }
    var error by remember { mutableStateOf<String?>(null) }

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
                text = if (initial.id.isBlank()) s.recordTransaction else s.editTransaction,
                style = MaterialTheme.typography.headlineMedium,
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, t ->
                    SegmentedButton(
                        selected = type == t,
                        onClick = { type = t },
                        shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size),
                    ) { Text(if (t == TransactionType.INCOME) s.incomeLabel else s.expensesLabel) }
                }
            }

            ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                OutlinedTextField(
                    value = category,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(s.categoryField) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                    categories.forEach { c ->
                        DropdownMenuItem(text = { Text(c) }, onClick = { category = c; catExpanded = false })
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(s.titleField) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_title_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(s.amountField) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("tx_amount_input"),
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text(s.dateField) },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            if (units.isNotEmpty()) {
                ExposedDropdownMenuBox(expanded = unitExpanded, onExpandedChange = { unitExpanded = it }) {
                    OutlinedTextField(
                        value = unitNumber.ifBlank { s.generalProperty },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(s.linkedUnitField) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(unitExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                    )
                    ExposedDropdownMenu(expanded = unitExpanded, onDismissRequest = { unitExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(s.generalProperty) },
                            onClick = { unitId = ""; unitNumber = ""; unitExpanded = false },
                        )
                        units.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(u.unitNumber) },
                                onClick = { unitId = u.id; unitNumber = u.unitNumber; unitExpanded = false },
                            )
                        }
                    }
                }
            }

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

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(s.notesTitle) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            if (error != null) {
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val amt = amount.toDoubleOrNull() ?: 0.0
                        if (title.isBlank()) {
                            error = "Please enter a title."
                            return@Button
                        }
                        if (amt <= 0.0) {
                            error = "Amount must be greater than zero."
                            return@Button
                        }
                        val safeDate = date.ifBlank { FormatUtils.todayIso() }
                        onSave(
                            initial.copy(
                                type = type.name,
                                category = category,
                                title = title.trim(),
                                amount = amt,
                                date = safeDate,
                                monthKey = if (safeDate.length >= 7) safeDate.substring(0, 7) else initial.monthKey,
                                unitId = unitId,
                                unitNumber = unitNumber,
                                paymentMethod = method.name,
                                notes = notes.trim(),
                            )
                        )
                    },
                    modifier = Modifier.testTag("save_tx_button"),
                ) { Text(s.saveEntryBtn) }
            }
        }
    }
}

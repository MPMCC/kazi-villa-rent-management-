package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BillStatus
import com.example.data.LandlordProfile
import com.example.data.LedgerTransaction
import com.example.data.LogChannel
import com.example.data.MaintenanceRecord
import com.example.data.MaintenanceStatus
import com.example.data.PaymentMethod
import com.example.data.ReminderLog
import com.example.data.ReminderType
import com.example.data.RentBill
import com.example.data.RentRepository
import com.example.data.RentalUnit
import com.example.data.TransactionType
import com.example.data.unwrapFirestoreMessage
import com.example.util.FormatUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class MonthlyChartPoint(
    val monthKey: String,
    val label: String,
    val income: Double,
    val expense: Double,
)

data class CategoryTotal(
    val category: String,
    val amount: Double,
    val fraction: Float,
)

data class DashboardSummary(
    val monthKey: String,
    val totalUnits: Int,
    val occupiedUnits: Int,
    val vacantUnits: Int,
    val expectedRent: Double,
    val collectedRent: Double,
    val pendingRent: Double,
    val overdueCount: Int,
    val openMaintenanceCount: Int,
    val monthIncome: Double,
    val monthExpense: Double,
    val netOperatingIncome: Double,
    val collectionRate: Float,
    val chartPoints: List<MonthlyChartPoint>,
    val expenseBreakdown: List<CategoryTotal>,
)

class RentViewModel(
    private val repository: RentRepository,
    val currentUserId: String,
    displayName: String? = null,
    email: String? = null,
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(FormatUtils.currentMonthKey())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(currentUserId, displayName, email)
        }
    }

    private fun <T> Flow<T>.toSafeUiState(tag: String, fallback: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "$tag stream failed", rootError)
                emit(UiState.Error(rootError.unwrapFirestoreMessage(fallback)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val profileState: StateFlow<UiState<LandlordProfile>> =
        repository.observeProfile(currentUserId)
            .map { it ?: LandlordProfile(userId = currentUserId) }
            .toSafeUiState("profile", "Failed to load property profile.")

    val unitsState: StateFlow<UiState<List<RentalUnit>>> =
        repository.observeUnits(currentUserId)
            .toSafeUiState("units", "Failed to load rental units.")

    val billsState: StateFlow<UiState<List<RentBill>>> =
        repository.observeBills(currentUserId)
            .toSafeUiState("bills", "Failed to load rent bills.")

    val transactionsState: StateFlow<UiState<List<LedgerTransaction>>> =
        repository.observeTransactions(currentUserId)
            .toSafeUiState("transactions", "Failed to load financial ledger.")

    val maintenanceState: StateFlow<UiState<List<MaintenanceRecord>>> =
        repository.observeMaintenance(currentUserId)
            .toSafeUiState("maintenance", "Failed to load maintenance records.")

    val remindersState: StateFlow<UiState<List<ReminderLog>>> =
        repository.observeReminders(currentUserId)
            .toSafeUiState("reminders", "Failed to load reminder logs.")

    val summaryState: StateFlow<DashboardSummary> = combine(
        _selectedMonth,
        unitsState,
        billsState,
        transactionsState,
        maintenanceState,
    ) { month, unitsUi, billsUi, txUi, mntUi ->
        val units = (unitsUi as? UiState.Success)?.data.orEmpty()
        val bills = (billsUi as? UiState.Success)?.data.orEmpty()
        val txs = (txUi as? UiState.Success)?.data.orEmpty()
        val maintenance = (mntUi as? UiState.Success)?.data.orEmpty()

        val occupied = units.count { it.occupied }
        val vacant = units.size - occupied

        val monthBills = bills.filter { it.billingMonth == month }
        val expectedRent = if (monthBills.isNotEmpty()) {
            monthBills.sumOf { it.totalAmount }
        } else {
            units.filter { it.occupied }.sumOf { it.monthlyRent + it.serviceCharge }
        }
        val collectedRent = monthBills.sumOf { it.paidAmount }
        val pendingRent = monthBills.sumOf { it.balanceDue }
        val overdueCount = monthBills.count {
            it.statusEnum == BillStatus.OVERDUE || (it.balanceDue > 0 && it.dueDate < FormatUtils.todayIso())
        }
        val openMnt = maintenance.count { it.statusEnum != MaintenanceStatus.RESOLVED }

        val monthTxs = txs.filter { it.monthKey == month }
        val monthIncome = monthTxs.filter { it.typeEnum == TransactionType.INCOME }.sumOf { it.amount }
        val monthExpense = monthTxs.filter { it.typeEnum == TransactionType.EXPENSE }.sumOf { it.amount }
        val noi = monthIncome - monthExpense
        val rate = if (expectedRent > 0.0) (collectedRent / expectedRent).toFloat().coerceIn(0f, 1f) else 0f

        val chartPoints = FormatUtils.recentMonthKeys(month, 6).map { mk ->
            val mTx = txs.filter { it.monthKey == mk }
            MonthlyChartPoint(
                monthKey = mk,
                label = FormatUtils.monthShortLabel(mk),
                income = mTx.filter { it.typeEnum == TransactionType.INCOME }.sumOf { it.amount },
                expense = mTx.filter { it.typeEnum == TransactionType.EXPENSE }.sumOf { it.amount },
            )
        }

        val expenseByCategory = monthTxs
            .filter { it.typeEnum == TransactionType.EXPENSE }
            .groupBy { it.category.ifBlank { "Other" } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .map { (cat, amt) ->
                CategoryTotal(
                    category = cat,
                    amount = amt,
                    fraction = if (monthExpense > 0.0) (amt / monthExpense).toFloat().coerceIn(0f, 1f) else 0f,
                )
            }

        DashboardSummary(
            monthKey = month,
            totalUnits = units.size,
            occupiedUnits = occupied,
            vacantUnits = vacant,
            expectedRent = expectedRent,
            collectedRent = collectedRent,
            pendingRent = pendingRent,
            overdueCount = overdueCount,
            openMaintenanceCount = openMnt,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            netOperatingIncome = noi,
            collectionRate = rate,
            chartPoints = chartPoints,
            expenseBreakdown = expenseByCategory,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardSummary(
            monthKey = FormatUtils.currentMonthKey(),
            totalUnits = 0,
            occupiedUnits = 0,
            vacantUnits = 0,
            expectedRent = 0.0,
            collectedRent = 0.0,
            pendingRent = 0.0,
            overdueCount = 0,
            openMaintenanceCount = 0,
            monthIncome = 0.0,
            monthExpense = 0.0,
            netOperatingIncome = 0.0,
            collectionRate = 0f,
            chartPoints = emptyList(),
            expenseBreakdown = emptyList(),
        ),
    )

    fun shiftSelectedMonth(delta: Int) {
        _selectedMonth.value = FormatUtils.shiftMonth(_selectedMonth.value, delta)
    }

    fun selectMonth(monthKey: String) {
        _selectedMonth.value = monthKey
    }

    fun saveProfile(profile: LandlordProfile, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveProfile(currentUserId, profile)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Settings saved.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not save settings."))
            }
        }
    }

    fun saveUnit(unit: RentalUnit, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveUnit(currentUserId, unit)
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit(if (unit.id.isBlank()) "Unit ${unit.unitNumber} added." else "Unit updated.")
                onSuccess(id)
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not save unit."))
            }
        }
    }

    fun deleteUnit(unitId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteUnit(currentUserId, unitId)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Unit removed.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not delete unit."))
            }
        }
    }

    fun saveBill(bill: RentBill, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveBill(currentUserId, bill)
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit(if (bill.id.isBlank()) "Bill ${bill.invoiceNumber} created." else "Bill updated.")
                onSuccess(id)
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not save bill."))
            }
        }
    }

    fun generateMonthlyBills(monthKey: String, units: List<RentalUnit>, existingBills: List<RentBill>) {
        if (!FormatUtils.canAutoGenerateForMonth(monthKey)) {
            val unlock = FormatUtils.autoBillUnlockDate(monthKey)
            _messages.tryEmit(
                "প্রতি মাসের ২৫ তারিখের পর ($unlock থেকে) অটো-বিল জেনারেট করা যাবে। / Auto-bill opens after the 25th ($unlock)."
            )
            return
        }
        val occupied = units.filter { it.occupied }
        if (occupied.isEmpty()) {
            _messages.tryEmit("No occupied units found to bill.")
            return
        }
        val alreadyBilledIds = existingBills.filter { it.billingMonth == monthKey }.map { it.unitId }.toSet()
        val toBill = occupied.filter { it.id !in alreadyBilledIds }
        if (toBill.isEmpty()) {
            _messages.tryEmit("All occupied units already have bills for ${FormatUtils.monthLabel(monthKey)}.")
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            var created = 0
            for (unit in toBill) {
                val total = unit.monthlyRent + unit.serviceCharge
                val dueDayNext = if (unit.dueDay in 1L..28L && unit.dueDay != 5L) {
                    unit.dueDay.toInt()
                } else {
                    FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH
                }
                val dueDate = FormatUtils.nextMonthDueDate(monthKey, dueDayNext)
                val bill = RentBill(
                    unitId = unit.id,
                    unitNumber = unit.unitNumber,
                    tenantName = unit.tenantName.ifBlank { "Tenant" },
                    tenantPhone = unit.tenantPhone,
                    billingMonth = monthKey,
                    invoiceNumber = FormatUtils.invoiceNumber(monthKey, unit.unitNumber),
                    baseRent = unit.monthlyRent,
                    utilityCharge = 0.0,
                    serviceCharge = unit.serviceCharge,
                    otherCharges = 0.0,
                    previousArrears = 0.0,
                    discount = 0.0,
                    totalAmount = total,
                    paidAmount = 0.0,
                    dueDate = dueDate,
                    status = BillStatus.PENDING.name,
                )
                if (repository.saveBill(currentUserId, bill).isSuccess) {
                    created++
                }
            }
            _isBusy.value = false
            val sampleDue = FormatUtils.nextMonthDueDate(monthKey, FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH)
            _messages.tryEmit(
                "Generated $created bill${if (created == 1) "" else "s"} for ${FormatUtils.monthLabel(monthKey)} (Due: $sampleDue)."
            )
        }
    }

    fun markBillPaid(
        bill: RentBill,
        amount: Double,
        paidDate: String,
        method: PaymentMethod,
        recordInLedger: Boolean,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.markBillPaid(currentUserId, bill, amount, paidDate, method, recordInLedger)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Payment recorded for ${bill.unitNumber}.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not record payment."))
            }
        }
    }

    fun deleteBill(billId: String) {
        viewModelScope.launch {
            val result = repository.deleteBill(currentUserId, billId)
            result.onSuccess {
                _messages.tryEmit("Bill deleted.")
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not delete bill."))
            }
        }
    }

    fun saveTransaction(tx: LedgerTransaction, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTransaction(currentUserId, tx)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit(if (tx.id.isBlank()) "Transaction recorded." else "Transaction updated.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not save transaction."))
            }
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            val result = repository.deleteTransaction(currentUserId, txId)
            result.onSuccess {
                _messages.tryEmit("Transaction removed.")
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not delete transaction."))
            }
        }
    }

    fun saveMaintenance(
        record: MaintenanceRecord,
        recordExpenseInLedger: Boolean = false,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveMaintenance(currentUserId, record, recordExpenseInLedger)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit(if (record.id.isBlank()) "Maintenance ticket logged." else "Ticket updated.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not save maintenance ticket."))
            }
        }
    }

    fun deleteMaintenance(ticketId: String) {
        viewModelScope.launch {
            val result = repository.deleteMaintenance(currentUserId, ticketId)
            result.onSuccess {
                _messages.tryEmit("Maintenance ticket deleted.")
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not delete ticket."))
            }
        }
    }

    fun logReminderSent(
        unitId: String,
        unitNumber: String,
        tenantName: String,
        tenantPhone: String,
        billingMonth: String,
        channel: LogChannel,
        type: ReminderType,
        messageBody: String,
    ) {
        viewModelScope.launch {
            repository.logReminder(
                currentUserId,
                ReminderLog(
                    unitId = unitId,
                    unitNumber = unitNumber,
                    tenantName = tenantName,
                    tenantPhone = tenantPhone,
                    billingMonth = billingMonth,
                    channel = channel.name,
                    reminderType = type.name,
                    messageBody = messageBody,
                    status = "SENT",
                ),
            )
        }
    }

    fun deleteReminderLog(id: String) {
        viewModelScope.launch {
            repository.deleteReminderLog(currentUserId, id)
        }
    }

    companion object {
        private const val TAG = "RentViewModel"
    }
}

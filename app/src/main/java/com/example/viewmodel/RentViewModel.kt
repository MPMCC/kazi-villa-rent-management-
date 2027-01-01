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
import com.example.data.RentAgreement
import com.example.data.RentBill
import com.example.data.RentRepository
import com.example.data.RentalUnit
import com.example.data.TransactionType
import com.example.data.WorkspaceInvite
import com.example.data.WorkspaceRole
import com.example.data.unwrapFirestoreMessage
import com.example.util.FormatUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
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
    val previousArrearsPending: Double = 0.0,
    val overdueCount: Int,
    val openMaintenanceCount: Int,
    val monthIncome: Double,
    val rentIncome: Double = 0.0,
    val extraIncome: Double = 0.0,
    val previousMonthSavings: Double = 0.0,
    val monthlyNetBalance: Double = 0.0,
    val monthExpense: Double,
    val netOperatingIncome: Double,
    val collectionRate: Float,
    val chartPoints: List<MonthlyChartPoint>,
    val expenseBreakdown: List<CategoryTotal>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RentViewModel(
    private val repository: RentRepository,
    val signedInUserId: String,
    val displayName: String? = null,
    val email: String? = null,
    savedWorkspaceId: String? = null,
    private val onWorkspacePersisted: (String) -> Unit = {},
) : ViewModel() {

    private val hasExplicitWorkspace = !savedWorkspaceId.isNullOrBlank()
    private val _activeWorkspaceId = MutableStateFlow(savedWorkspaceId?.takeIf { it.isNotBlank() } ?: signedInUserId)
    val activeWorkspaceId: StateFlow<String> = _activeWorkspaceId.asStateFlow()

    val isViewingOwnWorkspace: StateFlow<Boolean> = _activeWorkspaceId
        .map { it == signedInUserId }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _activeWorkspaceId.value == signedInUserId)

    private val _selectedMonth = MutableStateFlow(FormatUtils.defaultBillingMonthKey())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val ownedInvitesState: StateFlow<List<WorkspaceInvite>> =
        repository.observeOwnedInvites(signedInUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sharedWorkspacesState: StateFlow<List<WorkspaceInvite>> =
        repository.observeSharedWithMeInvites(email)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeWorkspaceRole: StateFlow<String> = combine(
        _activeWorkspaceId,
        sharedWorkspacesState,
    ) { wsId, invites ->
        if (wsId == signedInUserId) {
            "OWNER"
        } else {
            invites.firstOrNull { it.ownerId == wsId }?.roleEnum?.name ?: WorkspaceRole.VIEWER.name
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        if (_activeWorkspaceId.value == signedInUserId) "OWNER" else WorkspaceRole.VIEWER.name,
    )

    val canEditWorkspace: StateFlow<Boolean> = activeWorkspaceRole
        .map { it == "OWNER" || it == WorkspaceRole.MANAGER.name }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            _activeWorkspaceId.value == signedInUserId,
        )

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(signedInUserId, displayName, email)
        }
        viewModelScope.launch {
            var didAutoSelect = false
            repository.observeSharedWithMeInvites(email)
                .catch { emit(emptyList()) }
                .collect { invites ->
                    val currentWs = _activeWorkspaceId.value
                    if (currentWs != signedInUserId && invites.none { it.ownerId == currentWs }) {
                        _activeWorkspaceId.value = signedInUserId
                        onWorkspacePersisted(signedInUserId)
                    } else if (!hasExplicitWorkspace && !didAutoSelect && currentWs == signedInUserId && invites.isNotEmpty()) {
                        didAutoSelect = true
                        val ownUnits = runCatching { repository.observeUnits(signedInUserId).first() }.getOrDefault(emptyList())
                        if (ownUnits.isEmpty()) {
                            val first = invites.first()
                            _activeWorkspaceId.value = first.ownerId
                            onWorkspacePersisted(first.ownerId)
                            _messages.tryEmit("শেয়ার্ড ওয়ার্কস্পেস খোলা হয়েছে: ${first.ownerName}")
                        }
                    }
                }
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
        _activeWorkspaceId.flatMapLatest { wsId ->
            repository.observeProfile(wsId)
                .map { it ?: LandlordProfile(userId = wsId) }
        }.toSafeUiState("profile", "Failed to load property profile.")

    val unitsState: StateFlow<UiState<List<RentalUnit>>> =
        _activeWorkspaceId.flatMapLatest { wsId ->
            repository.observeUnits(wsId)
        }.toSafeUiState("units", "Failed to load rental units.")

    val billsState: StateFlow<UiState<List<RentBill>>> =
        _activeWorkspaceId.flatMapLatest { wsId ->
            repository.observeBills(wsId)
        }.toSafeUiState("bills", "Failed to load rent bills.")

    val transactionsState: StateFlow<UiState<List<LedgerTransaction>>> =
        _activeWorkspaceId.flatMapLatest { wsId ->
            repository.observeTransactions(wsId)
        }.toSafeUiState("transactions", "Failed to load financial ledger.")

    val maintenanceState: StateFlow<UiState<List<MaintenanceRecord>>> =
        _activeWorkspaceId.flatMapLatest { wsId ->
            repository.observeMaintenance(wsId)
        }.toSafeUiState("maintenance", "Failed to load maintenance records.")

    val remindersState: StateFlow<UiState<List<ReminderLog>>> =
        _activeWorkspaceId.flatMapLatest { wsId ->
            repository.observeReminders(wsId)
        }.toSafeUiState("reminders", "Failed to load reminder logs.")

    val agreementsState: StateFlow<UiState<List<RentAgreement>>> =
        _activeWorkspaceId.flatMapLatest { wsId ->
            repository.observeAgreements(wsId)
        }.toSafeUiState("agreements", "Failed to load agreements.")

    init {
        viewModelScope.launch {
            combine(_activeWorkspaceId, canEditWorkspace, profileState, unitsState) { wsId, canEdit, pState, uState ->
                if (!canEdit) return@combine null
                val profile = (pState as? UiState.Success)?.data ?: return@combine null
                val units = (uState as? UiState.Success)?.data ?: return@combine null
                val vacantSig = units
                    .filter { it.isToLetLive }
                    .joinToString("|") {
                        "${it.id}:${it.status}:${it.toLetEnabled}:${it.availableFrom}:${it.unitNumber}:${it.floor}:${it.unitType}:${it.monthlyRent}:${it.serviceCharge}:${it.securityDeposit}:${it.publicNote}:${if (!it.occupied) it.notes else ""}"
                    }
                val profSig = "${profile.propertyName}:${profile.landlordName}:${profile.landlordPhone}:${profile.propertyAddress}:${profile.currencySymbol}"
                Triple(wsId, "$wsId#$profSig#$vacantSig", Pair(profile, units))
            }
                .distinctUntilChanged { a, b -> a?.second == b?.second && a?.first == b?.first }
                .collect { entry ->
                    val (wsId, _, data) = entry ?: return@collect
                    if (canEditWorkspace.value) {
                        repository.syncWorkspacePublicToLet(wsId, data.first, data.second)
                    }
                }
        }
    }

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

        val monthUnits = units.map { FormatUtils.resolveUnitForMonth(it, month) }
        val occupiedUnitsInMonth = monthUnits.filter { FormatUtils.isUnitOccupiedInMonth(it, month) }
        val occupied = occupiedUnitsInMonth.size
        val vacant = monthUnits.size - occupied

        val monthBills = bills.filter { it.billingMonth == month }
        val expectedRent = if (monthBills.isNotEmpty()) {
            monthBills.sumOf { it.totalAmount }
        } else {
            occupiedUnitsInMonth.sumOf { it.monthlyRent + it.serviceCharge }
        }
        val collectedRent = monthBills.sumOf { it.paidAmount }
        val pendingRent = monthBills.sumOf { it.balanceDue }
        val unitsMap = monthUnits.associateBy { it.id }
        val allUnitIds = occupiedUnitsInMonth.map { it.id }.filter { it.isNotBlank() }.toSet()
        val previousArrearsPending = allUnitIds.sumOf { uid ->
            val unitObj = unitsMap[uid]
            val expectedPrior = FormatUtils.calculatePreviousArrears(bills, uid, month, unitObj)
            val alreadyCarried = monthBills.filter { it.unitId == uid }.sumOf { it.previousArrears }
            (expectedPrior - alreadyCarried).coerceAtLeast(0.0)
        }
        val overdueCount = monthBills.count {
            it.statusEnum == BillStatus.OVERDUE || (it.balanceDue > 0 && it.dueDate < FormatUtils.todayIso())
        }
        val openMnt = maintenance.count { it.statusEnum != MaintenanceStatus.RESOLVED }

        val monthTxs = txs.filter { it.monthKey == month }
        val rollup = FormatUtils.computeMonthlyFinanceRollup(bills, txs, month)
        val monthIncome = rollup.totalIncome
        val monthExpense = rollup.totalExpense
        val noi = rollup.netIncome
        val rate = if (expectedRent > 0.0) (collectedRent / expectedRent).toFloat().coerceIn(0f, 1f) else 0f

        val chartPoints = FormatUtils.recentMonthKeys(month, 6).map { mk ->
            val pointRollup = FormatUtils.computeMonthlyFinanceRollup(bills, txs, mk)
            MonthlyChartPoint(
                monthKey = mk,
                label = FormatUtils.monthShortLabel(mk),
                income = pointRollup.totalIncome,
                expense = pointRollup.totalExpense,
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
            previousArrearsPending = previousArrearsPending,
            overdueCount = overdueCount,
            openMaintenanceCount = openMnt,
            monthIncome = monthIncome,
            rentIncome = rollup.rentIncome,
            extraIncome = rollup.extraIncome,
            previousMonthSavings = rollup.previousSavedCarry,
            monthlyNetBalance = rollup.monthlyBalance,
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
            monthKey = FormatUtils.defaultBillingMonthKey(),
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

    fun selectWorkspace(workspaceId: String) {
        val target = workspaceId.ifBlank { signedInUserId }
        _activeWorkspaceId.value = target
        onWorkspacePersisted(target)
    }

    private fun requireCanEdit(silent: Boolean = false): Boolean {
        if (canEditWorkspace.value) return true
        if (!silent) {
            _messages.tryEmit("শুধু দেখার অনুমতি (View Only): এডিট বা অ্যাড করা যাবে না।")
        }
        return false
    }

    fun inviteSharedMember(
        memberEmail: String,
        ownerName: String,
        role: String = WorkspaceRole.VIEWER.name,
        onSuccess: () -> Unit = {},
    ) {
        val safeRole = if (role.equals(WorkspaceRole.MANAGER.name, ignoreCase = true)) {
            WorkspaceRole.MANAGER.name
        } else {
            WorkspaceRole.VIEWER.name
        }
        val roleLabelBn = if (safeRole == WorkspaceRole.MANAGER.name) "এডিট ও অ্যাড" else "শুধু দেখা"
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addSharedMember(signedInUserId, ownerName, email, memberEmail, safeRole)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("${memberEmail.trim().lowercase()} কে '$roleLabelBn' এক্সেস দেওয়া হয়েছে।")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not grant access."))
            }
        }
    }

    fun updateSharedMemberRole(invite: WorkspaceInvite, ownerName: String, newRole: String) {
        val safeRole = if (newRole.equals(WorkspaceRole.MANAGER.name, ignoreCase = true)) {
            WorkspaceRole.MANAGER.name
        } else {
            WorkspaceRole.VIEWER.name
        }
        val roleLabelBn = if (safeRole == WorkspaceRole.MANAGER.name) "এডিট ও অ্যাড" else "শুধু দেখা"
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateSharedMemberRole(
                ownerId = signedInUserId,
                ownerName = ownerName,
                ownerEmail = email,
                inviteId = invite.id,
                memberEmail = invite.memberEmail,
                newRole = safeRole,
            )
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("${invite.memberEmail} এর এক্সেস '$roleLabelBn' করা হয়েছে।")
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not update access role."))
            }
        }
    }

    fun revokeSharedMember(invite: WorkspaceInvite) {
        viewModelScope.launch {
            val result = repository.removeSharedMember(invite.id)
            result.onSuccess {
                if (_activeWorkspaceId.value == invite.ownerId) {
                    _activeWorkspaceId.value = signedInUserId
                    onWorkspacePersisted(signedInUserId)
                }
                _messages.tryEmit("${invite.memberEmail} এর এক্সেস বাতিল করা হয়েছে।")
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not remove access."))
            }
        }
    }

    fun saveProfile(
        profile: LandlordProfile,
        effectiveMonth: String = _selectedMonth.value,
        onSuccess: () -> Unit = {},
    ) {
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveProfile(_activeWorkspaceId.value, profile, effectiveMonth)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Settings saved.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not save settings."))
            }
        }
    }

    fun saveUnit(
        unit: RentalUnit,
        effectiveMonth: String = _selectedMonth.value,
        onSuccess: (String) -> Unit = {},
    ) {
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveUnit(_activeWorkspaceId.value, unit, effectiveMonth)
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
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteUnit(_activeWorkspaceId.value, unitId)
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
        if (!requireCanEdit()) return
        val unitsList = (unitsState.value as? UiState.Success)?.data.orEmpty()
        val targetUnit = unitsList.firstOrNull { it.id == bill.unitId }
        if (bill.id.isBlank() && targetUnit != null && !FormatUtils.isUnitOccupiedInMonth(targetUnit, bill.billingMonth) && bill.totalAmount > 0.0) {
            _messages.tryEmit(
                "খালী থাকা মাসে (${FormatUtils.monthLabel(bill.billingMonth)}) কোনো টাকা বা বিল যোগ করা যাবে না। / Cannot add rent for a vacant month."
            )
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveBill(_activeWorkspaceId.value, bill)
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
        if (!requireCanEdit()) return
        if (!FormatUtils.canAutoGenerateForMonth(monthKey)) {
            val unlock = FormatUtils.autoBillUnlockDate(monthKey)
            _messages.tryEmit(
                "প্রতি মাসের ২৫ তারিখের পর ($unlock থেকে) অটো-বিল জেনারেট করা যাবে। / Auto-bill opens after the 25th ($unlock)."
            )
            return
        }
        val resolvedUnits = units.map { FormatUtils.resolveUnitForMonth(it, monthKey) }
        val occupied = resolvedUnits.filter { FormatUtils.isUnitOccupiedInMonth(it, monthKey) }
        if (occupied.isEmpty()) {
            _messages.tryEmit("এই মাসে কোনো ভাড়া থাকা ফ্ল্যাট নেই (খালী ফ্ল্যাটে কোনো বিল যোগ হয়নি)। / No occupied units in ${FormatUtils.monthLabel(monthKey)} to bill.")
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
            var withArrears = 0
            var withDepositAdjusted = 0
            for (unit in toBill) {
                val prevArrears = FormatUtils.calculatePreviousArrears(existingBills, unit.id, monthKey, unit)
                if (prevArrears > 0.0) withArrears++
                val gross = unit.monthlyRent + unit.serviceCharge + prevArrears
                val depositApplied = FormatUtils.suggestedDepositDeduction(unit, monthKey, gross)
                if (depositApplied > 0.0) withDepositAdjusted++
                val total = (gross - depositApplied).coerceAtLeast(0.0)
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
                    previousArrears = prevArrears,
                    discount = 0.0,
                    securityDepositApplied = depositApplied,
                    totalAmount = total,
                    paidAmount = 0.0,
                    dueDate = dueDate,
                    status = if (total <= 0.0) BillStatus.PAID.name else BillStatus.PENDING.name,
                    notes = if (depositApplied > 0.0) {
                        "বাসা ছাড়ার মাস: সিকিউরিটি ডিপোজিট সমন্বয় (${FormatUtils.currency(depositApplied)})"
                    } else {
                        ""
                    },
                )
                if (repository.saveBill(_activeWorkspaceId.value, bill).isSuccess) {
                    created++
                }
            }
            _isBusy.value = false
            val sampleDue = FormatUtils.nextMonthDueDate(monthKey, FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH)
            val arrearsNote = if (withArrears > 0) " • $withArrears with previous arrears" else ""
            val depositNote = if (withDepositAdjusted > 0) " • $withDepositAdjusted move-out deposit adjusted" else ""
            _messages.tryEmit(
                "Generated $created bill${if (created == 1) "" else "s"} for ${FormatUtils.monthLabel(monthKey)} (Due: $sampleDue$arrearsNote$depositNote)."
            )
        }
    }

    fun syncPreviousArrearsForMonth(monthKey: String, bills: List<RentBill>) {
        if (!requireCanEdit()) return
        val unitsMap = (unitsState.value as? UiState.Success)?.data.orEmpty()
            .map { FormatUtils.resolveUnitForMonth(it, monthKey) }
            .associateBy { it.id }
        val monthBills = bills.filter { it.billingMonth == monthKey }
        val seenUnits = mutableSetOf<String>()
        val targets = mutableListOf<Pair<RentBill, Double>>()
        for (bill in monthBills) {
            if (bill.unitId.isBlank() || !seenUnits.add(bill.unitId)) continue
            val unitObj = unitsMap[bill.unitId]
            if (unitObj != null && !FormatUtils.isUnitOccupiedInMonth(unitObj, monthKey)) continue
            val expected = FormatUtils.calculatePreviousArrears(bills, bill.unitId, monthKey, unitObj)
            if (expected > bill.previousArrears + 0.009) {
                targets.add(bill to expected)
            }
        }
        if (targets.isEmpty()) {
            _messages.tryEmit("সব বিলে আগের বকেয়া আগে থেকেই যুক্ত আছে। / All bills already include previous arrears.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            var updated = 0
            var totalAdded = 0.0
            for ((bill, expected) in targets) {
                val delta = (expected - bill.previousArrears).coerceAtLeast(0.0)
                val newTotal = (
                    bill.baseRent + bill.serviceCharge + bill.utilityCharge + bill.otherCharges +
                        expected - bill.securityDepositApplied - bill.discount
                    ).coerceAtLeast(0.0)
                val newStatus = when {
                    newTotal <= 0.0 -> BillStatus.PAID.name
                    bill.paidAmount >= newTotal -> BillStatus.PAID.name
                    bill.paidAmount > 0.0 -> BillStatus.PARTIAL.name
                    bill.statusEnum == BillStatus.OVERDUE -> BillStatus.OVERDUE.name
                    else -> BillStatus.PENDING.name
                }
                val updatedBill = bill.copy(
                    previousArrears = expected,
                    totalAmount = newTotal,
                    status = newStatus,
                )
                if (repository.saveBill(_activeWorkspaceId.value, updatedBill).isSuccess) {
                    updated++
                    totalAdded += delta
                }
            }
            _isBusy.value = false
            val formattedAdded = FormatUtils.currency(totalAdded)
            _messages.tryEmit("$updated টি বিলে আগের বকেয়া ($formattedAdded) যোগ হয়েছে।")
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
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.markBillPaid(_activeWorkspaceId.value, bill, amount, paidDate, method, recordInLedger)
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
        if (!requireCanEdit()) return
        viewModelScope.launch {
            val result = repository.deleteBill(_activeWorkspaceId.value, billId)
            result.onSuccess {
                _messages.tryEmit("Bill deleted.")
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not delete bill."))
            }
        }
    }

    fun saveTransaction(tx: LedgerTransaction, onSuccess: () -> Unit = {}) {
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTransaction(_activeWorkspaceId.value, tx)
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
        if (!requireCanEdit()) return
        viewModelScope.launch {
            val result = repository.deleteTransaction(_activeWorkspaceId.value, txId)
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
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveMaintenance(_activeWorkspaceId.value, record, recordExpenseInLedger)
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
        if (!requireCanEdit()) return
        viewModelScope.launch {
            val result = repository.deleteMaintenance(_activeWorkspaceId.value, ticketId)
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
        if (!requireCanEdit(silent = true)) return
        viewModelScope.launch {
            repository.logReminder(
                _activeWorkspaceId.value,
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
        if (!requireCanEdit()) return
        viewModelScope.launch {
            repository.deleteReminderLog(_activeWorkspaceId.value, id)
        }
    }

    fun deleteAllReminderLogs() {
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteAllReminderLogs(_activeWorkspaceId.value)
            _isBusy.value = false
            result.onSuccess { count ->
                if (count > 0) {
                    _messages.tryEmit("Deleted $count history entries.")
                }
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Failed to clear history.")
            }
        }
    }

    fun saveAgreement(agreement: RentAgreement, onSuccess: (String) -> Unit = {}) {
        if (!requireCanEdit()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveAgreement(_activeWorkspaceId.value, agreement)
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit(if (agreement.id.isBlank()) "Agreement saved." else "Agreement updated.")
                onSuccess(id)
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not save agreement."))
            }
        }
    }

    fun deleteAgreement(agreementId: String) {
        if (!requireCanEdit()) return
        viewModelScope.launch {
            val result = repository.deleteAgreement(_activeWorkspaceId.value, agreementId)
            result.onSuccess {
                _messages.tryEmit("Agreement removed.")
            }.onFailure { err ->
                _messages.tryEmit(err.unwrapFirestoreMessage("Could not delete agreement."))
            }
        }
    }

    companion object {
        private const val TAG = "RentViewModel"
    }
}

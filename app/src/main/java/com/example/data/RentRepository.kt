package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireSignedInUserId(expectedSignedInUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing data.")
        if (expectedSignedInUid != null) {
            check(uid == expectedSignedInUid) { "Signed-in account changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun userDoc(workspaceId: String) = db.collection("users").document(workspaceId)
    private fun unitsCol(workspaceId: String) = userDoc(workspaceId).collection("units")
    private fun billsCol(workspaceId: String) = userDoc(workspaceId).collection("bills")
    private fun transactionsCol(workspaceId: String) = userDoc(workspaceId).collection("transactions")
    private fun maintenanceCol(workspaceId: String) = userDoc(workspaceId).collection("maintenance")
    private fun remindersCol(workspaceId: String) = userDoc(workspaceId).collection("reminders")
    private fun agreementsCol(workspaceId: String) = userDoc(workspaceId).collection("agreements")
    private fun invitesCol() = db.collection("workspace_invites")

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser != null) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Real-time Observation Streams ---
    fun observeProfile(workspaceId: String): Flow<LandlordProfile?> = flow {
        val path = "users/$workspaceId"
        emitAll(
            userDoc(workspaceId).snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        LandlordProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logAndRethrow(OperationType.GET, path)
        )
    }

    fun observeUnits(workspaceId: String): Flow<List<RentalUnit>> = flow {
        val path = "users/$workspaceId/units"
        emitAll(
            unitsCol(workspaceId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        RentalUnit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.unitNumber.lowercase() }
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    fun observeBills(workspaceId: String): Flow<List<RentBill>> = flow {
        val path = "users/$workspaceId/bills"
        emitAll(
            billsCol(workspaceId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        RentBill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareByDescending<RentBill> { it.billingMonth }.thenBy { it.unitNumber.lowercase() })
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    fun observeTransactions(workspaceId: String): Flow<List<LedgerTransaction>> = flow {
        val path = "users/$workspaceId/transactions"
        emitAll(
            transactionsCol(workspaceId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        LedgerTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareByDescending<LedgerTransaction> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    fun observeMaintenance(workspaceId: String): Flow<List<MaintenanceRecord>> = flow {
        val path = "users/$workspaceId/maintenance"
        emitAll(
            maintenanceCol(workspaceId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        MaintenanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareByDescending<MaintenanceRecord> { it.reportedDate }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    fun observeReminders(workspaceId: String): Flow<List<ReminderLog>> = flow {
        val path = "users/$workspaceId/reminders"
        emitAll(
            remindersCol(workspaceId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        ReminderLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    fun observeAgreements(workspaceId: String): Flow<List<RentAgreement>> = flow {
        val path = "users/$workspaceId/agreements"
        emitAll(
            agreementsCol(workspaceId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        RentAgreement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<RentAgreement> { it.agreementDate }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    fun observeOwnedInvites(ownerId: String): Flow<List<WorkspaceInvite>> = flow {
        val path = "workspace_invites"
        emitAll(
            invitesCol().whereEqualTo("ownerId", ownerId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        WorkspaceInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.memberEmail }
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    fun observeSharedWithMeInvites(memberEmail: String?): Flow<List<WorkspaceInvite>> = flow {
        val clean = memberEmail.orEmpty().trim().lowercase()
        if (clean.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspace_invites"
        emitAll(
            invitesCol().whereEqualTo("memberEmail", clean).snapshots()
                .map { snap ->
                    snap.toObjects(
                        WorkspaceInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.ownerName.lowercase() }
                }
                .logAndRethrow(OperationType.LIST, path)
        )
    }

    suspend fun addSharedMember(
        ownerId: String,
        ownerName: String,
        ownerEmail: String?,
        memberEmail: String,
    ): Result<Unit> {
        val cleanEmail = memberEmail.trim().lowercase().take(120)
        val inviteId = "${ownerId}_$cleanEmail"
        val path = "workspace_invites/$inviteId"
        return try {
            requireSignedInUserId(ownerId)
            require(cleanEmail.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
                "Please enter a valid Gmail / email address."
            }
            require(cleanEmail != ownerEmail.orEmpty().trim().lowercase()) {
                "This email already owns the current workspace."
            }
            val payload = mapOf(
                "ownerId" to ownerId,
                "ownerName" to ownerName.trim().ifBlank { "Kazi Villa" }.take(100),
                "ownerEmail" to ownerEmail.orEmpty().trim().lowercase().take(120),
                "memberEmail" to cleanEmail,
                "role" to "MANAGER",
                "createdAt" to FieldValue.serverTimestamp(),
            )
            invitesCol().document(inviteId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSharedMember(inviteId: String): Result<Unit> {
        val path = "workspace_invites/$inviteId"
        return try {
            requireSignedInUserId()
            require(inviteId.isNotBlank()) { "Invite ID is required." }
            invitesCol().document(inviteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Profile & Reminder Settings ---
    suspend fun ensureProfileInitialized(
        userId: String,
        displayName: String?,
        email: String?,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUserId(userId)
            val docRef = userDoc(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "propertyName" to "Kazi Villa",
                    "landlordName" to (displayName.orEmpty().take(100)),
                    "landlordEmail" to (email.orEmpty().take(120)),
                    "currencySymbol" to "৳",
                    "reminderEnabled" to true,
                    "reminderDayOfMonth" to 1L,
                    "reminderHour" to 9L,
                    "reminderMinute" to 0L,
                    "defaultChannel" to ReminderChannel.BOTH.name,
                    "rentReminderTemplate" to DEFAULT_RENT_TEMPLATE,
                    "overdueTemplate" to DEFAULT_OVERDUE_TEMPLATE,
                    "receiptTemplate" to DEFAULT_RECEIPT_TEMPLATE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(workspaceId: String, profile: LandlordProfile): Result<Unit> {
        val path = "users/$workspaceId"
        return try {
            requireSignedInUserId()
            val propertyName = profile.propertyName.trim().ifBlank { "Kazi Villa" }.take(100)
            val currency = profile.currencySymbol.trim().ifBlank { "৳" }.take(8)
            val day = profile.reminderDayOfMonth.coerceIn(1L, 28L)
            val hour = profile.reminderHour.coerceIn(0L, 23L)
            val minute = profile.reminderMinute.coerceIn(0L, 59L)
            val docRef = userDoc(workspaceId)
            val snapshot = docRef.get().await()
            val common = mapOf(
                "propertyName" to propertyName,
                "landlordName" to profile.landlordName.trim().take(100),
                "landlordPhone" to profile.landlordPhone.trim().take(40),
                "landlordEmail" to profile.landlordEmail.trim().take(120),
                "propertyAddress" to profile.propertyAddress.trim().take(250),
                "currencySymbol" to currency,
                "paymentInstructions" to profile.paymentInstructions.trim().take(400),
                "reminderEnabled" to profile.reminderEnabled,
                "reminderDayOfMonth" to day,
                "reminderHour" to hour,
                "reminderMinute" to minute,
                "defaultChannel" to ReminderChannel.safeParse(profile.defaultChannel).name,
                "rentReminderTemplate" to profile.rentReminderTemplate.trim().take(800),
                "overdueTemplate" to profile.overdueTemplate.trim().take(800),
                "receiptTemplate" to profile.receiptTemplate.trim().take(800),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (snapshot.exists()) {
                docRef.update(common).await()
            } else {
                docRef.set(
                    common + mapOf(
                        "userId" to workspaceId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Units CRUD ---
    suspend fun saveUnit(workspaceId: String, unit: RentalUnit): Result<String> {
        var path = "users/$workspaceId/units"
        return try {
            requireSignedInUserId()
            val unitNumber = unit.unitNumber.trim().take(40)
            require(unitNumber.isNotEmpty()) { "Unit number is required." }
            val common = mapOf(
                "unitNumber" to unitNumber,
                "buildingName" to unit.buildingName.trim().take(100),
                "floor" to unit.floor.trim().take(30),
                "unitType" to unit.unitType.trim().take(60),
                "monthlyRent" to unit.monthlyRent.coerceIn(0.0, 100_000_000.0),
                "serviceCharge" to unit.serviceCharge.coerceIn(0.0, 100_000_000.0),
                "securityDeposit" to unit.securityDeposit.coerceIn(0.0, 100_000_000.0),
                "dueDay" to unit.dueDay.coerceIn(1L, 28L),
                "status" to UnitOccupancyStatus.safeParse(unit.status).name,
                "tenantName" to unit.tenantName.trim().take(100),
                "tenantPhone" to unit.tenantPhone.trim().take(40),
                "tenantEmail" to unit.tenantEmail.trim().take(120),
                "leaseStart" to unit.leaseStart.trim().take(20),
                "leaseEnd" to unit.leaseEnd.trim().take(20),
                "emergencyContact" to unit.emergencyContact.trim().take(120),
                "notes" to unit.notes.trim().take(600),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val docRef = if (unit.id.isBlank()) {
                unitsCol(workspaceId).document()
            } else {
                unitsCol(workspaceId).document(unit.id)
            }
            path = docRef.path
            if (unit.id.isBlank()) {
                docRef.set(
                    common + mapOf(
                        "userId" to workspaceId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(common).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (unit.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUnit(workspaceId: String, unitId: String): Result<Unit> {
        val path = "users/$workspaceId/units/$unitId"
        return try {
            requireSignedInUserId()
            require(unitId.isNotBlank()) { "Unit ID is required." }
            unitsCol(workspaceId).document(unitId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Rent Bills CRUD ---
    suspend fun saveBill(workspaceId: String, bill: RentBill): Result<String> {
        var path = "users/$workspaceId/bills"
        return try {
            requireSignedInUserId()
            require(bill.unitId.isNotBlank()) { "Unit is required." }
            val unitNum = bill.unitNumber.trim().take(40)
            require(unitNum.isNotEmpty()) { "Unit number is required." }
            val tenantName = bill.tenantName.trim().ifBlank { "Tenant" }.take(100)
            val baseRent = bill.baseRent.coerceIn(0.0, 100_000_000.0)
            val utility = bill.utilityCharge.coerceIn(0.0, 100_000_000.0)
            val service = bill.serviceCharge.coerceIn(0.0, 100_000_000.0)
            val other = bill.otherCharges.coerceIn(0.0, 100_000_000.0)
            val arrears = bill.previousArrears.coerceIn(0.0, 100_000_000.0)
            val discount = bill.discount.coerceIn(0.0, 100_000_000.0)
            val total = (baseRent + utility + service + other + arrears - discount).coerceAtLeast(0.0)
            val paid = bill.paidAmount.coerceIn(0.0, total.coerceAtLeast(0.0))

            val computedStatus = when {
                total > 0 && paid >= total -> BillStatus.PAID.name
                paid > 0 -> BillStatus.PARTIAL.name
                else -> BillStatus.safeParse(bill.status).name
            }

            val mutableFields = mutableMapOf<String, Any>(
                "unitNumber" to unitNum,
                "tenantName" to tenantName,
                "tenantPhone" to bill.tenantPhone.trim().take(40),
                "billingMonth" to bill.billingMonth.trim(),
                "invoiceNumber" to bill.invoiceNumber.trim().take(40),
                "baseRent" to baseRent,
                "utilityCharge" to utility,
                "serviceCharge" to service,
                "otherCharges" to other,
                "previousArrears" to arrears,
                "discount" to discount,
                "totalAmount" to total,
                "paidAmount" to paid,
                "dueDate" to bill.dueDate.trim(),
                "status" to computedStatus,
                "notes" to bill.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (bill.paidDate.isNotBlank()) {
                mutableFields["paidDate"] = bill.paidDate.trim().take(20)
            }
            if (bill.paymentMethod.isNotBlank()) {
                mutableFields["paymentMethod"] = PaymentMethod.safeParse(bill.paymentMethod).name
            }

            val docRef = if (bill.id.isBlank()) billsCol(workspaceId).document() else billsCol(workspaceId).document(bill.id)
            path = docRef.path
            if (bill.id.isBlank()) {
                mutableFields["userId"] = workspaceId
                mutableFields["unitId"] = bill.unitId
                mutableFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(mutableFields).await()
            } else {
                docRef.update(mutableFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (bill.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markBillPaid(
        workspaceId: String,
        bill: RentBill,
        amountPaid: Double,
        paidDate: String,
        method: PaymentMethod,
        recordInLedger: Boolean,
    ): Result<Unit> {
        val path = "users/$workspaceId/bills/${bill.id}"
        return try {
            requireSignedInUserId()
            require(bill.id.isNotBlank()) { "Bill ID is required." }
            val safeAmount = amountPaid.coerceIn(0.0, 100_000_000.0)
            val newPaidTotal = (bill.paidAmount + safeAmount).coerceIn(0.0, bill.totalAmount.coerceAtLeast(safeAmount))
            val newStatus = if (newPaidTotal >= bill.totalAmount) BillStatus.PAID else BillStatus.PARTIAL

            billsCol(workspaceId).document(bill.id).update(
                mapOf(
                    "paidAmount" to newPaidTotal,
                    "paidDate" to paidDate.take(20),
                    "paymentMethod" to method.name,
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (recordInLedger && safeAmount > 0.0) {
                val monthKey = if (paidDate.length >= 7) paidDate.substring(0, 7) else bill.billingMonth
                transactionsCol(workspaceId).document().set(
                    mapOf(
                        "userId" to workspaceId,
                        "type" to TransactionType.INCOME.name,
                        "category" to "Rent",
                        "title" to "Rent - ${bill.unitNumber} (${bill.billingMonth})".take(120),
                        "amount" to safeAmount,
                        "date" to paidDate,
                        "monthKey" to monthKey,
                        "unitId" to bill.unitId,
                        "unitNumber" to bill.unitNumber,
                        "billId" to bill.id,
                        "paymentMethod" to method.name,
                        "notes" to "Paid by ${bill.tenantName}".take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBill(workspaceId: String, billId: String): Result<Unit> {
        val path = "users/$workspaceId/bills/$billId"
        return try {
            requireSignedInUserId()
            require(billId.isNotBlank()) { "Bill ID is required." }
            billsCol(workspaceId).document(billId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Ledger Transactions CRUD ---
    suspend fun saveTransaction(workspaceId: String, tx: LedgerTransaction): Result<String> {
        var path = "users/$workspaceId/transactions"
        return try {
            requireSignedInUserId()
            val title = tx.title.trim().take(120)
            require(title.isNotEmpty()) { "Title is required." }
            require(tx.amount > 0.0) { "Amount must be greater than zero." }
            val monthKey = if (tx.date.length >= 7) tx.date.substring(0, 7) else tx.monthKey
            val common = mapOf(
                "type" to TransactionType.safeParse(tx.type).name,
                "category" to tx.category.trim().ifBlank { "General" }.take(50),
                "title" to title,
                "amount" to tx.amount.coerceIn(0.01, 100_000_000.0),
                "date" to tx.date.trim(),
                "monthKey" to monthKey,
                "unitId" to tx.unitId.trim().take(128),
                "unitNumber" to tx.unitNumber.trim().take(40),
                "billId" to tx.billId.trim().take(128),
                "maintenanceId" to tx.maintenanceId.trim().take(128),
                "paymentMethod" to PaymentMethod.safeParse(tx.paymentMethod).name,
                "notes" to tx.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val docRef = if (tx.id.isBlank()) transactionsCol(workspaceId).document() else transactionsCol(workspaceId).document(tx.id)
            path = docRef.path
            if (tx.id.isBlank()) {
                docRef.set(common + mapOf("userId" to workspaceId, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(common).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (tx.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(workspaceId: String, transactionId: String): Result<Unit> {
        val path = "users/$workspaceId/transactions/$transactionId"
        return try {
            requireSignedInUserId()
            require(transactionId.isNotBlank()) { "Transaction ID is required." }
            transactionsCol(workspaceId).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Maintenance CRUD ---
    suspend fun saveMaintenance(
        workspaceId: String,
        record: MaintenanceRecord,
        recordExpenseInLedger: Boolean = false,
        expenseDate: String = record.resolvedDate.ifBlank { record.reportedDate },
    ): Result<String> {
        var path = "users/$workspaceId/maintenance"
        return try {
            requireSignedInUserId()
            val title = record.title.trim().take(120)
            require(title.isNotEmpty()) { "Maintenance title is required." }
            require(record.unitId.isNotBlank()) { "Unit is required." }
            val common = mapOf(
                "unitNumber" to record.unitNumber.trim().take(40),
                "title" to title,
                "description" to record.description.trim().take(800),
                "priority" to MaintenancePriority.safeParse(record.priority).name,
                "status" to MaintenanceStatus.safeParse(record.status).name,
                "estimatedCost" to record.estimatedCost.coerceIn(0.0, 100_000_000.0),
                "actualCost" to record.actualCost.coerceIn(0.0, 100_000_000.0),
                "reportedDate" to record.reportedDate.trim(),
                "resolvedDate" to record.resolvedDate.trim().take(20),
                "vendorName" to record.vendorName.trim().take(100),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val docRef = if (record.id.isBlank()) maintenanceCol(workspaceId).document() else maintenanceCol(workspaceId).document(record.id)
            path = docRef.path
            if (record.id.isBlank()) {
                docRef.set(
                    common + mapOf(
                        "userId" to workspaceId,
                        "unitId" to record.unitId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(common).await()
            }

            if (recordExpenseInLedger && record.actualCost > 0.0) {
                val monthKey = if (expenseDate.length >= 7) expenseDate.substring(0, 7) else record.reportedDate.take(7)
                transactionsCol(workspaceId).document().set(
                    mapOf(
                        "userId" to workspaceId,
                        "type" to TransactionType.EXPENSE.name,
                        "category" to "Repairs",
                        "title" to "Repair - ${record.unitNumber}: $title".take(120),
                        "amount" to record.actualCost.coerceIn(0.01, 100_000_000.0),
                        "date" to expenseDate,
                        "monthKey" to monthKey,
                        "unitId" to record.unitId,
                        "unitNumber" to record.unitNumber,
                        "maintenanceId" to docRef.id,
                        "paymentMethod" to PaymentMethod.CASH.name,
                        "notes" to record.vendorName.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (record.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMaintenance(workspaceId: String, ticketId: String): Result<Unit> {
        val path = "users/$workspaceId/maintenance/$ticketId"
        return try {
            requireSignedInUserId()
            require(ticketId.isNotBlank()) { "Ticket ID is required." }
            maintenanceCol(workspaceId).document(ticketId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reminder Logs ---
    suspend fun logReminder(workspaceId: String, log: ReminderLog): Result<String> {
        var path = "users/$workspaceId/reminders"
        return try {
            requireSignedInUserId()
            val docRef = remindersCol(workspaceId).document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to workspaceId,
                    "unitId" to log.unitId,
                    "unitNumber" to log.unitNumber.trim().take(40),
                    "tenantName" to log.tenantName.trim().ifBlank { "Tenant" }.take(100),
                    "tenantPhone" to log.tenantPhone.trim().take(40),
                    "billingMonth" to log.billingMonth,
                    "channel" to LogChannel.safeParse(log.channel).name,
                    "reminderType" to ReminderType.safeParse(log.reminderType).name,
                    "messageBody" to log.messageBody.trim().take(1200),
                    "status" to if (log.status == "SCHEDULED") "SCHEDULED" else "SENT",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminderLog(workspaceId: String, reminderId: String): Result<Unit> {
        val path = "users/$workspaceId/reminders/$reminderId"
        return try {
            requireSignedInUserId()
            require(reminderId.isNotBlank()) { "Reminder ID is required." }
            remindersCol(workspaceId).document(reminderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- House Rent Agreements CRUD ---
    suspend fun saveAgreement(workspaceId: String, agreement: RentAgreement): Result<String> {
        var path = "users/$workspaceId/agreements"
        return try {
            requireSignedInUserId()
            val unitNumber = agreement.unitNumber.trim().take(40)
            require(unitNumber.isNotEmpty()) { "Flat / Unit number is required." }
            val propertyName = agreement.propertyName.trim().ifBlank { "Kazi Villa" }.take(100)
            val landlordName = agreement.landlordName.trim().take(100)
            require(landlordName.isNotEmpty()) { "Landlord name is required." }
            val tenantName = agreement.tenantName.trim().take(100)
            require(tenantName.isNotEmpty()) { "Tenant name is required." }

            val datePattern = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
            val agrDate = agreement.agreementDate.trim().takeIf { datePattern.matches(it) }
                ?: com.example.util.FormatUtils.todayIso()
            val startDate = agreement.startDate.trim().takeIf { datePattern.matches(it) } ?: agrDate

            val hasSig = agreement.landlordSignatureBase64.isNotBlank() && agreement.tenantSignatureBase64.isNotBlank()
            val resolvedStatus = when {
                agreement.statusEnum == AgreementStatus.EXPIRED -> AgreementStatus.EXPIRED.name
                hasSig -> AgreementStatus.SIGNED.name
                agreement.landlordSignatureBase64.isNotBlank() || agreement.tenantSignatureBase64.isNotBlank() ->
                    AgreementStatus.safeParse(agreement.status).name
                else -> AgreementStatus.DRAFT.name
            }

            val common = mapOf(
                "unitId" to agreement.unitId.trim().take(128),
                "unitNumber" to unitNumber,
                "floor" to agreement.floor.trim().take(30),
                "propertyName" to propertyName,
                "propertyAddress" to agreement.propertyAddress.trim().take(250),
                "language" to AgreementLanguage.safeParse(agreement.language).name,
                "agreementDate" to agrDate,
                "startDate" to startDate,
                "endDate" to agreement.endDate.trim().take(20),
                "durationMonths" to agreement.durationMonths.coerceIn(1L, 120L),
                "noticeDays" to agreement.noticeDays.coerceIn(0L, 180L),
                "monthlyRent" to agreement.monthlyRent.coerceIn(0.0, 100_000_000.0),
                "serviceCharge" to agreement.serviceCharge.coerceIn(0.0, 100_000_000.0),
                "securityDeposit" to agreement.securityDeposit.coerceIn(0.0, 100_000_000.0),
                "landlordName" to landlordName,
                "landlordFather" to agreement.landlordFather.trim().take(100),
                "landlordPhone" to agreement.landlordPhone.trim().take(40),
                "landlordNid" to agreement.landlordNid.trim().take(40),
                "tenantName" to tenantName,
                "tenantFather" to agreement.tenantFather.trim().take(100),
                "tenantPhone" to agreement.tenantPhone.trim().take(40),
                "tenantNid" to agreement.tenantNid.trim().take(40),
                "tenantOccupation" to agreement.tenantOccupation.trim().take(100),
                "tenantPermanentAddress" to agreement.tenantPermanentAddress.trim().take(250),
                "emergencyContact" to agreement.emergencyContact.trim().take(120),
                "witness1" to agreement.witness1.trim().take(160),
                "witness2" to agreement.witness2.trim().take(160),
                "customTerms" to agreement.customTerms.trim().take(1200),
                "landlordSignatureBase64" to agreement.landlordSignatureBase64.take(120_000),
                "tenantSignatureBase64" to agreement.tenantSignatureBase64.take(120_000),
                "landlordSignedAt" to agreement.landlordSignedAt.trim().take(20),
                "tenantSignedAt" to agreement.tenantSignedAt.trim().take(20),
                "tenantNidFrontBase64" to agreement.tenantNidFrontBase64.take(250_000),
                "tenantNidBackBase64" to agreement.tenantNidBackBase64.take(250_000),
                "status" to resolvedStatus,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val docRef = if (agreement.id.isBlank()) agreementsCol(workspaceId).document() else agreementsCol(workspaceId).document(agreement.id)
            path = docRef.path
            if (agreement.id.isBlank()) {
                docRef.set(common + mapOf("userId" to workspaceId, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(common).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (agreement.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAgreement(workspaceId: String, agreementId: String): Result<Unit> {
        val path = "users/$workspaceId/agreements/$agreementId"
        return try {
            requireSignedInUserId()
            require(agreementId.isNotBlank()) { "Agreement ID is required." }
            agreementsCol(workspaceId).document(agreementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

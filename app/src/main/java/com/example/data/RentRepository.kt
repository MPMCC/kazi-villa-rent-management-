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
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing data.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in account changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun unitsCol(uid: String) = userDoc(uid).collection("units")
    private fun billsCol(uid: String) = userDoc(uid).collection("bills")
    private fun transactionsCol(uid: String) = userDoc(uid).collection("transactions")
    private fun maintenanceCol(uid: String) = userDoc(uid).collection("maintenance")
    private fun remindersCol(uid: String) = userDoc(uid).collection("reminders")

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Real-time Observation Streams ---
    fun observeProfile(userId: String): Flow<LandlordProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        LandlordProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeUnits(userId: String): Flow<List<RentalUnit>> = flow {
        val path = "users/$userId/units"
        emitAll(
            unitsCol(userId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        RentalUnit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.unitNumber.lowercase() }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeBills(userId: String): Flow<List<RentBill>> = flow {
        val path = "users/$userId/bills"
        emitAll(
            billsCol(userId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        RentBill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareByDescending<RentBill> { it.billingMonth }.thenBy { it.unitNumber.lowercase() })
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeTransactions(userId: String): Flow<List<LedgerTransaction>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            transactionsCol(userId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        LedgerTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareByDescending<LedgerTransaction> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeMaintenance(userId: String): Flow<List<MaintenanceRecord>> = flow {
        val path = "users/$userId/maintenance"
        emitAll(
            maintenanceCol(userId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        MaintenanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareByDescending<MaintenanceRecord> { it.reportedDate }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeReminders(userId: String): Flow<List<ReminderLog>> = flow {
        val path = "users/$userId/reminders"
        emitAll(
            remindersCol(userId).snapshots()
                .map { snap ->
                    snap.toObjects(
                        ReminderLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    // --- Profile & Reminder Settings ---
    suspend fun ensureProfileInitialized(
        userId: String,
        displayName: String?,
        email: String?,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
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

    suspend fun saveProfile(userId: String, profile: LandlordProfile): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val propertyName = profile.propertyName.trim().ifBlank { "Kazi Villa" }.take(100)
            val currency = profile.currencySymbol.trim().ifBlank { "৳" }.take(8)
            val day = profile.reminderDayOfMonth.coerceIn(1L, 28L)
            val hour = profile.reminderHour.coerceIn(0L, 23L)
            val minute = profile.reminderMinute.coerceIn(0L, 59L)
            val docRef = userDoc(uid)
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
                        "userId" to uid,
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
    suspend fun saveUnit(userId: String, unit: RentalUnit): Result<String> {
        var path = "users/$userId/units"
        return try {
            val uid = requireUserId(userId)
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
                unitsCol(uid).document()
            } else {
                unitsCol(uid).document(unit.id)
            }
            path = docRef.path
            if (unit.id.isBlank()) {
                docRef.set(
                    common + mapOf(
                        "userId" to uid,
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

    suspend fun deleteUnit(userId: String, unitId: String): Result<Unit> {
        val path = "users/$userId/units/$unitId"
        return try {
            val uid = requireUserId(userId)
            require(unitId.isNotBlank()) { "Unit ID is required." }
            unitsCol(uid).document(unitId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Rent Bills CRUD ---
    suspend fun saveBill(userId: String, bill: RentBill): Result<String> {
        var path = "users/$userId/bills"
        return try {
            val uid = requireUserId(userId)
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

            val docRef = if (bill.id.isBlank()) billsCol(uid).document() else billsCol(uid).document(bill.id)
            path = docRef.path
            if (bill.id.isBlank()) {
                mutableFields["userId"] = uid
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
        userId: String,
        bill: RentBill,
        amountPaid: Double,
        paidDate: String,
        method: PaymentMethod,
        recordInLedger: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/bills/${bill.id}"
        return try {
            val uid = requireUserId(userId)
            require(bill.id.isNotBlank()) { "Bill ID is required." }
            val safeAmount = amountPaid.coerceIn(0.0, 100_000_000.0)
            val newPaidTotal = (bill.paidAmount + safeAmount).coerceIn(0.0, bill.totalAmount.coerceAtLeast(safeAmount))
            val newStatus = if (newPaidTotal >= bill.totalAmount) BillStatus.PAID else BillStatus.PARTIAL

            billsCol(uid).document(bill.id).update(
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
                transactionsCol(uid).document().set(
                    mapOf(
                        "userId" to uid,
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

    suspend fun deleteBill(userId: String, billId: String): Result<Unit> {
        val path = "users/$userId/bills/$billId"
        return try {
            val uid = requireUserId(userId)
            require(billId.isNotBlank()) { "Bill ID is required." }
            billsCol(uid).document(billId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Ledger Transactions CRUD ---
    suspend fun saveTransaction(userId: String, tx: LedgerTransaction): Result<String> {
        var path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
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
            val docRef = if (tx.id.isBlank()) transactionsCol(uid).document() else transactionsCol(uid).document(tx.id)
            path = docRef.path
            if (tx.id.isBlank()) {
                docRef.set(common + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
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

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "Transaction ID is required." }
            transactionsCol(uid).document(transactionId).delete().await()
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
        userId: String,
        record: MaintenanceRecord,
        recordExpenseInLedger: Boolean = false,
        expenseDate: String = record.resolvedDate.ifBlank { record.reportedDate },
    ): Result<String> {
        var path = "users/$userId/maintenance"
        return try {
            val uid = requireUserId(userId)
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
            val docRef = if (record.id.isBlank()) maintenanceCol(uid).document() else maintenanceCol(uid).document(record.id)
            path = docRef.path
            if (record.id.isBlank()) {
                docRef.set(
                    common + mapOf(
                        "userId" to uid,
                        "unitId" to record.unitId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(common).await()
            }

            if (recordExpenseInLedger && record.actualCost > 0.0) {
                val monthKey = if (expenseDate.length >= 7) expenseDate.substring(0, 7) else record.reportedDate.take(7)
                transactionsCol(uid).document().set(
                    mapOf(
                        "userId" to uid,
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

    suspend fun deleteMaintenance(userId: String, ticketId: String): Result<Unit> {
        val path = "users/$userId/maintenance/$ticketId"
        return try {
            val uid = requireUserId(userId)
            require(ticketId.isNotBlank()) { "Ticket ID is required." }
            maintenanceCol(uid).document(ticketId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reminder Logs ---
    suspend fun logReminder(userId: String, log: ReminderLog): Result<String> {
        var path = "users/$userId/reminders"
        return try {
            val uid = requireUserId(userId)
            val docRef = remindersCol(uid).document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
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

    suspend fun deleteReminderLog(userId: String, reminderId: String): Result<Unit> {
        val path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireUserId(userId)
            require(reminderId.isNotBlank()) { "Reminder ID is required." }
            remindersCol(uid).document(reminderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

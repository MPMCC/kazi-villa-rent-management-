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
    private fun activityLogsCol(workspaceId: String) = userDoc(workspaceId).collection("activity_logs")
    private fun invitesCol() = db.collection("workspace_invites")
    private fun publicProfilesCol() = db.collection("public_profiles")
    private fun publicListingsCol() = db.collection("public_listings")

    private fun buildDiff(
        before: Map<String, Any?>?,
        after: Map<String, Any?>,
        fields: List<Pair<String, String>>,
    ): String {
        if (before == null) return ""
        val parts = mutableListOf<String>()
        for ((key, label) in fields) {
            val isImg = key.contains("Base64")
            if (isImg) {
                val had = !before[key]?.toString().isNullOrBlank()
                val has = !after[key]?.toString().isNullOrBlank()
                when {
                    !had && has -> parts.add("$label: Added")
                    had && !has -> parts.add("$label: Removed")
                    had && has && before[key]?.toString() != after[key]?.toString() -> parts.add("$label: Updated")
                }
                continue
            }
            val oldVal = before[key]?.toString()?.trim().orEmpty()
            val newVal = after[key]?.toString()?.trim().orEmpty()
            if (oldVal != newVal) {
                val oDisp = if (oldVal.isEmpty()) "—" else if (oldVal.length > 50) oldVal.take(47) + "..." else oldVal
                val nDisp = if (newVal.isEmpty()) "—" else if (newVal.length > 50) newVal.take(47) + "..." else newVal
                parts.add("$label: $oDisp → $nDisp")
            }
        }
        return parts.joinToString(" | ").take(1480)
    }

    private suspend fun logActivity(
        workspaceId: String,
        action: String,
        entityType: String,
        entityId: String,
        entityLabel: String,
        summary: String,
        changes: String = "",
    ) {
        val user = auth.currentUser ?: return
        try {
            val safeEntityId = entityId.trim().ifBlank { "unknown" }.take(128)
            val safeLabel = entityLabel.trim().ifBlank { safeEntityId }.take(140)
            val safeSummary = summary.trim().ifBlank { "$action $entityType" }.take(300)
            val payload = hashMapOf<String, Any>(
                "userId" to workspaceId,
                "actorUid" to user.uid,
                "actorEmail" to user.email.orEmpty().trim().lowercase().take(120),
                "actorName" to user.displayName.orEmpty().trim().take(100),
                "action" to action,
                "entityType" to entityType,
                "entityId" to safeEntityId,
                "entityLabel" to safeLabel,
                "summary" to safeSummary,
                "changes" to changes.take(1480),
                "source" to "ANDROID",
                "createdAt" to FieldValue.serverTimestamp(),
            )
            activityLogsCol(workspaceId).document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking audit log write: do not fail the primary action.
        }
    }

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
        role: String = WorkspaceRole.VIEWER.name,
    ): Result<Unit> {
        val cleanEmail = memberEmail.trim().lowercase().take(120)
        val safeRole = if (role.equals(WorkspaceRole.MANAGER.name, ignoreCase = true)) {
            WorkspaceRole.MANAGER.name
        } else {
            WorkspaceRole.VIEWER.name
        }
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
                "role" to safeRole,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            invitesCol().document(inviteId).set(payload).await()
            logActivity(
                workspaceId = ownerId,
                action = "CREATE",
                entityType = "ACCESS",
                entityId = inviteId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128),
                entityLabel = cleanEmail,
                summary = "Granted $safeRole access to $cleanEmail",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSharedMemberRole(
        ownerId: String,
        ownerName: String,
        ownerEmail: String?,
        inviteId: String,
        memberEmail: String,
        newRole: String,
    ): Result<Unit> {
        val safeRole = if (newRole.equals(WorkspaceRole.MANAGER.name, ignoreCase = true)) {
            WorkspaceRole.MANAGER.name
        } else {
            WorkspaceRole.VIEWER.name
        }
        val path = "workspace_invites/$inviteId"
        return try {
            requireSignedInUserId(ownerId)
            require(inviteId.isNotBlank()) { "Invite ID is required." }
            val payload = mapOf(
                "role" to safeRole,
                "ownerName" to ownerName.trim().ifBlank { "Kazi Villa" }.take(100),
                "ownerEmail" to ownerEmail.orEmpty().trim().lowercase().take(120),
            )
            invitesCol().document(inviteId).update(payload).await()
            logActivity(
                workspaceId = ownerId,
                action = "UPDATE",
                entityType = "ACCESS",
                entityId = inviteId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128),
                entityLabel = memberEmail,
                summary = "Changed access role for $memberEmail to $safeRole",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSharedMember(inviteId: String): Result<Unit> {
        val path = "workspace_invites/$inviteId"
        return try {
            val uid = requireSignedInUserId()
            require(inviteId.isNotBlank()) { "Invite ID is required." }
            val ownerPrefix = "${uid}_"
            invitesCol().document(inviteId).delete().await()
            if (inviteId.startsWith(ownerPrefix)) {
                val removedEmail = inviteId.removePrefix(ownerPrefix)
                logActivity(
                    workspaceId = uid,
                    action = "DELETE",
                    entityType = "ACCESS",
                    entityId = inviteId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128),
                    entityLabel = removedEmail,
                    summary = "Removed shared access ($removedEmail)",
                )
            }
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
                    "landlordPhone" to com.example.util.FormatUtils.DEFAULT_PUBLIC_CONTACT_PHONE,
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

    suspend fun saveProfile(
        workspaceId: String,
        profile: LandlordProfile,
        effectiveMonth: String = com.example.util.FormatUtils.defaultBillingMonthKey(),
    ): Result<Unit> {
        val path = "users/$workspaceId"
        return try {
            requireSignedInUserId()
            val effMonth = com.example.util.FormatUtils.normalizeMonthKeyOrDefault(effectiveMonth)
            val docRef = userDoc(workspaceId)
            val snapshot = docRef.get().await()
            val beforeProfile = if (snapshot.exists()) snapshot.toObject(LandlordProfile::class.java) else null
            val merged = com.example.util.FormatUtils.applyProfileUpdateForMonth(beforeProfile, profile, effMonth)
            val propertyName = merged.propertyName.trim().ifBlank { "Kazi Villa" }.take(100)
            val currency = merged.currencySymbol.trim().ifBlank { "৳" }.take(8)
            val day = merged.reminderDayOfMonth.coerceIn(1L, 28L)
            val hour = merged.reminderHour.coerceIn(0L, 23L)
            val minute = merged.reminderMinute.coerceIn(0L, 59L)
            val common = mapOf(
                "propertyName" to propertyName,
                "landlordName" to merged.landlordName.trim().take(100),
                "landlordPhone" to merged.landlordPhone.trim().take(40),
                "landlordEmail" to merged.landlordEmail.trim().take(120),
                "propertyAddress" to merged.propertyAddress.trim().take(250),
                "currencySymbol" to currency,
                "paymentInstructions" to merged.paymentInstructions.trim().take(400),
                "reminderEnabled" to merged.reminderEnabled,
                "reminderDayOfMonth" to day,
                "reminderHour" to hour,
                "reminderMinute" to minute,
                "defaultChannel" to ReminderChannel.safeParse(merged.defaultChannel).name,
                "rentReminderTemplate" to merged.rentReminderTemplate.trim().take(800),
                "overdueTemplate" to merged.overdueTemplate.trim().take(800),
                "receiptTemplate" to merged.receiptTemplate.trim().take(800),
                "monthlyHistory" to merged.monthlyHistory.take(24000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val before = if (snapshot.exists()) snapshot.data else null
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
            logActivity(
                workspaceId = workspaceId,
                action = "SETTINGS",
                entityType = "SETTINGS",
                entityId = workspaceId,
                entityLabel = propertyName,
                summary = "Updated property & owner settings ($effMonth)",
                changes = buildDiff(
                    before,
                    common,
                    listOf(
                        "propertyName" to "Property",
                        "landlordName" to "Landlord",
                        "landlordPhone" to "Phone",
                        "currencySymbol" to "Currency",
                        "reminderEnabled" to "AutoReminder",
                        "reminderDayOfMonth" to "RemDay",
                        "defaultChannel" to "Channel",
                    ),
                ),
            )
            runCatching { syncPublicProfile(workspaceId, merged) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Units CRUD ---
    suspend fun saveUnit(
        workspaceId: String,
        unit: RentalUnit,
        effectiveMonth: String = com.example.util.FormatUtils.defaultBillingMonthKey(),
    ): Result<String> {
        var path = "users/$workspaceId/units"
        return try {
            requireSignedInUserId()
            val effMonth = com.example.util.FormatUtils.normalizeMonthKeyOrDefault(effectiveMonth)
            val unitNumber = unit.unitNumber.trim().take(40)
            require(unitNumber.isNotEmpty()) { "Unit number is required." }
            val docRef = if (unit.id.isBlank()) {
                unitsCol(workspaceId).document()
            } else {
                unitsCol(workspaceId).document(unit.id)
            }
            path = docRef.path
            val isCreate = unit.id.isBlank()
            val beforeSnap = if (!isCreate) runCatching { docRef.get().await() }.getOrNull() else null
            val before = beforeSnap?.takeIf { it.exists() }?.data
            val beforeUnit = beforeSnap?.takeIf { it.exists() }?.toObject(RentalUnit::class.java)
            val merged = com.example.util.FormatUtils.applyUnitUpdateForMonth(beforeUnit, unit, effMonth)
            val common = mapOf(
                "unitNumber" to unitNumber,
                "buildingName" to merged.buildingName.trim().take(100),
                "floor" to merged.floor.trim().take(30),
                "unitType" to merged.unitType.trim().take(60),
                "monthlyRent" to merged.monthlyRent.coerceIn(0.0, 100_000_000.0),
                "serviceCharge" to merged.serviceCharge.coerceIn(0.0, 100_000_000.0),
                "securityDeposit" to merged.securityDeposit.coerceIn(0.0, 100_000_000.0),
                "dueDay" to merged.dueDay.coerceIn(1L, 28L),
                "status" to UnitOccupancyStatus.safeParse(merged.status).name,
                "tenantName" to merged.tenantName.trim().take(100),
                "tenantPhone" to merged.tenantPhone.trim().take(40),
                "tenantEmail" to merged.tenantEmail.trim().take(120),
                "leaseStart" to merged.leaseStart.trim().take(20),
                "leaseEnd" to merged.leaseEnd.trim().take(20),
                "emergencyContact" to merged.emergencyContact.trim().take(120),
                "notes" to merged.notes.trim().take(600),
                "toLetEnabled" to merged.toLetEnabled,
                "availableFrom" to merged.availableFrom.trim().take(20),
                "publicNote" to merged.publicNote.trim().take(600),
                "monthlyHistory" to merged.monthlyHistory.take(24000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isCreate) {
                docRef.set(
                    common + mapOf(
                        "userId" to workspaceId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(common).await()
            }

            // Sync ONLY existing bill(s) for effectiveMonth so updating rent/status in the Units tab
            // reflects in that month's billing/overview immediately without altering earlier months.
            if (!isCreate) {
                runCatching {
                    val unitForEff = com.example.util.FormatUtils.resolveUnitForMonth(merged, effMonth)
                    val occInEff = com.example.util.FormatUtils.isUnitOccupiedInMonth(unitForEff, effMonth)
                    val effBills = billsCol(workspaceId)
                        .whereEqualTo("unitId", docRef.id)
                        .whereEqualTo("billingMonth", effMonth)
                        .get()
                        .await()
                    for (billDoc in effBills.documents) {
                        val b = billDoc.toObject(RentBill::class.java) ?: continue
                        if (occInEff) {
                            val newBase = unitForEff.monthlyRent.coerceIn(0.0, 100_000_000.0)
                            val newSvc = unitForEff.serviceCharge.coerceIn(0.0, 100_000_000.0)
                            val grossAfterDiscount = (newBase + b.utilityCharge + newSvc + b.otherCharges + b.previousArrears - b.discount)
                                .coerceAtLeast(0.0)
                            val newDepositApplied = if (b.securityDepositApplied > 0.0) {
                                b.securityDepositApplied.coerceIn(0.0, grossAfterDiscount)
                            } else if (com.example.util.FormatUtils.isMoveOutMonth(unitForEff, effMonth) && b.paidAmount <= 0.0) {
                                com.example.util.FormatUtils.suggestedDepositDeduction(unitForEff, effMonth, grossAfterDiscount)
                            } else {
                                0.0
                            }
                            val newTotal = (grossAfterDiscount - newDepositApplied).coerceAtLeast(0.0)
                            val newPaid = b.paidAmount.coerceIn(0.0, newTotal)
                            val newStatus = when {
                                newTotal <= 0.0 -> BillStatus.PAID.name
                                newPaid >= newTotal -> BillStatus.PAID.name
                                newPaid > 0.0 -> BillStatus.PARTIAL.name
                                b.status == BillStatus.OVERDUE.name -> BillStatus.OVERDUE.name
                                else -> BillStatus.PENDING.name
                            }
                            val newTenant = unitForEff.tenantName.trim().ifBlank { b.tenantName }.ifBlank { "Tenant" }.take(100)
                            val newPhone = unitForEff.tenantPhone.trim().ifBlank { b.tenantPhone }.take(40)
                            billDoc.reference.update(
                                mapOf(
                                    "unitNumber" to unitNumber,
                                    "tenantName" to newTenant,
                                    "tenantPhone" to newPhone,
                                    "baseRent" to newBase,
                                    "serviceCharge" to newSvc,
                                    "securityDepositApplied" to newDepositApplied,
                                    "totalAmount" to newTotal,
                                    "paidAmount" to newPaid,
                                    "status" to newStatus,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        } else if (b.paidAmount <= 0.0) {
                            billDoc.reference.update(
                                mapOf(
                                    "unitNumber" to unitNumber,
                                    "baseRent" to 0.0,
                                    "serviceCharge" to 0.0,
                                    "utilityCharge" to 0.0,
                                    "otherCharges" to 0.0,
                                    "previousArrears" to 0.0,
                                    "securityDepositApplied" to 0.0,
                                    "totalAmount" to 0.0,
                                    "status" to BillStatus.PAID.name,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        }
                    }
                }
            }

            val label = buildString {
                append(unitNumber)
                val tName = common["tenantName"]?.toString().orEmpty()
                if (tName.isNotEmpty()) append(" • ").append(tName)
            }
            logActivity(
                workspaceId = workspaceId,
                action = if (isCreate) "CREATE" else "UPDATE",
                entityType = "UNIT",
                entityId = docRef.id,
                entityLabel = label,
                summary = if (isCreate) "Added unit $unitNumber ($effMonth)" else "Updated unit $unitNumber ($effMonth)",
                changes = buildDiff(
                    before,
                    common,
                    listOf(
                        "unitNumber" to "Unit",
                        "monthlyRent" to "Rent",
                        "serviceCharge" to "Service",
                        "securityDeposit" to "Deposit",
                        "dueDay" to "DueDay",
                        "status" to "Status",
                        "tenantName" to "Tenant",
                        "tenantPhone" to "Phone",
                        "floor" to "Floor",
                        "notes" to "Notes",
                    ),
                ),
            )
            runCatching {
                val profSnap = userDoc(workspaceId).get().await()
                val prof = if (profSnap.exists()) profSnap.toObject(LandlordProfile::class.java) else null
                syncPublicListingForUnit(workspaceId, merged, docRef.id, prof)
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
            val before = runCatching { unitsCol(workspaceId).document(unitId).get().await().data }.getOrNull()
            unitsCol(workspaceId).document(unitId).delete().await()
            val uNum = before?.get("unitNumber")?.toString().orEmpty().ifBlank { unitId }
            logActivity(
                workspaceId = workspaceId,
                action = "DELETE",
                entityType = "UNIT",
                entityId = unitId,
                entityLabel = uNum,
                summary = "Deleted unit $uNum",
                changes = before?.let { "Rent: ${it["monthlyRent"] ?: 0} | Tenant: ${it["tenantName"] ?: "—"}" }.orEmpty(),
            )
            runCatching { deletePublicListing(workspaceId, unitId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Public Rental Showcase Auto-Sync ---
    suspend fun syncPublicProfile(workspaceId: String, profile: LandlordProfile?) {
        if (workspaceId.isBlank() || auth.currentUser == null) return
        val propertyName = profile?.propertyName?.trim()?.takeIf { it.isNotEmpty() }?.take(100) ?: "Kazi Villa"
        val contactPhone = profile?.landlordPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            ?: com.example.util.FormatUtils.DEFAULT_PUBLIC_CONTACT_PHONE
        val currency = profile?.currencySymbol?.trim()?.takeIf { it.isNotEmpty() }?.take(8) ?: "৳"
        val landlordName = profile?.landlordName?.trim()?.take(100).orEmpty()
        val propertyAddress = profile?.propertyAddress?.trim()?.take(250).orEmpty()
        val docRef = publicProfilesCol().document(workspaceId)
        val snap = runCatching { docRef.get().await() }.getOrNull()
        val existingDesc = snap?.getString("description")?.trim()?.take(800).orEmpty()
        val defaultDesc = "পরিবারবান্ধব নিরাপদ আবাসন — $propertyName। ২৪ ঘণ্টা সিসিটিভি নিরাপত্তা, গ্যাস-বিদ্যুৎ-পানি সুবিধা এবং পর্যাপ্ত আলো-বাতাসযুক্ত ফ্ল্যাট।"
        val mutable = hashMapOf<String, Any>(
            "propertyName" to propertyName,
            "landlordName" to landlordName,
            "contactPhone" to contactPhone,
            "propertyAddress" to propertyAddress,
            "description" to existingDesc.ifBlank { defaultDesc }.take(800),
            "currencySymbol" to currency,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (snap != null && snap.exists()) {
            docRef.update(mutable).await()
        } else {
            docRef.set(
                mutable + mapOf(
                    "ownerId" to workspaceId,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun syncPublicListingForUnit(
        workspaceId: String,
        unit: RentalUnit,
        unitId: String,
        profile: LandlordProfile?,
    ) {
        if (workspaceId.isBlank() || unitId.isBlank() || auth.currentUser == null) return
        val listingId = "${workspaceId}_$unitId"
        val docRef = publicListingsCol().document(listingId)
        val snap = runCatching { docRef.get().await() }.getOrNull()
        val isVacant = UnitOccupancyStatus.safeParse(unit.status) == UnitOccupancyStatus.VACANT
        if (!isVacant && !unit.toLetEnabled) {
            if (snap != null && snap.exists()) {
                docRef.delete().await()
            }
            return
        }
        val unitNumber = unit.unitNumber.trim().take(40)
        if (unitNumber.isEmpty()) return
        val propertyName = unit.buildingName.trim().ifBlank { profile?.propertyName?.trim().orEmpty() }
            .ifBlank { "Kazi Villa" }.take(100)
        val contactPhone = profile?.landlordPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            ?: com.example.util.FormatUtils.DEFAULT_PUBLIC_CONTACT_PHONE
        val propertyAddress = profile?.propertyAddress?.trim()?.take(250).orEmpty()
        // Never leak internal occupied-tenant notes into upcoming public To-Let ads.
        val publicDescription = if (isVacant) {
            unit.publicNote.trim().ifBlank { unit.notes.trim() }.take(600)
        } else {
            unit.publicNote.trim().take(600)
        }
        val mutable = hashMapOf<String, Any>(
            "propertyName" to propertyName,
            "propertyAddress" to propertyAddress,
            "contactPhone" to contactPhone,
            "unitNumber" to unitNumber,
            "floor" to unit.floor.trim().take(30),
            "unitType" to unit.unitType.trim().take(60),
            "monthlyRent" to unit.monthlyRent.coerceIn(0.0, 100_000_000.0),
            "serviceCharge" to unit.serviceCharge.coerceIn(0.0, 100_000_000.0),
            "securityDeposit" to unit.securityDeposit.coerceIn(0.0, 100_000_000.0),
            "description" to publicDescription,
            "status" to if (isVacant) UnitOccupancyStatus.VACANT.name else "UPCOMING",
            "availableFrom" to unit.availableFrom.trim().take(20),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (snap != null && snap.exists()) {
            docRef.update(mutable).await()
        } else {
            docRef.set(
                mutable + mapOf(
                    "ownerId" to workspaceId,
                    "unitId" to unitId,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun deletePublicListing(workspaceId: String, unitId: String) {
        if (workspaceId.isBlank() || unitId.isBlank() || auth.currentUser == null) return
        val listingId = "${workspaceId}_$unitId"
        val docRef = publicListingsCol().document(listingId)
        val snap = runCatching { docRef.get().await() }.getOrNull()
        if (snap != null && snap.exists()) {
            docRef.delete().await()
        }
    }

    suspend fun syncWorkspacePublicToLet(
        workspaceId: String,
        profile: LandlordProfile?,
        units: List<RentalUnit>,
    ) {
        if (workspaceId.isBlank() || auth.currentUser == null) return
        runCatching { syncPublicProfile(workspaceId, profile) }
        val existingPublic = runCatching {
            publicListingsCol().whereEqualTo("ownerId", workspaceId).get().await().documents
        }.getOrDefault(emptyList())
        val toLetUnits = units.filter {
            it.id.isNotBlank() && (UnitOccupancyStatus.safeParse(it.status) == UnitOccupancyStatus.VACANT || it.toLetEnabled)
        }
        val toLetIds = toLetUnits.map { "${workspaceId}_${it.id}" }.toSet()
        for (doc in existingPublic) {
            if (doc.id !in toLetIds) {
                runCatching { doc.reference.delete().await() }
            }
        }
        for (unit in toLetUnits) {
            runCatching { syncPublicListingForUnit(workspaceId, unit, unit.id, profile) }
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
            val depositApplied = bill.securityDepositApplied.coerceIn(0.0, 100_000_000.0)
            val total = (baseRent + utility + service + other + arrears - depositApplied - discount).coerceAtLeast(0.0)
            val paid = bill.paidAmount.coerceIn(0.0, total.coerceAtLeast(0.0))

            val computedStatus = when {
                total <= 0.0 -> BillStatus.PAID.name
                paid >= total -> BillStatus.PAID.name
                paid > 0 -> BillStatus.PARTIAL.name
                bill.status == BillStatus.OVERDUE.name -> BillStatus.OVERDUE.name
                else -> BillStatus.PENDING.name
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
                "securityDepositApplied" to depositApplied,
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
            val isCreate = bill.id.isBlank()
            val before = if (!isCreate) runCatching { docRef.get().await().data }.getOrNull() else null
            if (isCreate) {
                mutableFields["userId"] = workspaceId
                mutableFields["unitId"] = bill.unitId
                mutableFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(mutableFields).await()
            } else {
                docRef.update(mutableFields).await()
            }
            val inv = mutableFields["invoiceNumber"]?.toString().orEmpty().ifBlank { docRef.id }
            logActivity(
                workspaceId = workspaceId,
                action = if (isCreate) "CREATE" else "UPDATE",
                entityType = "BILL",
                entityId = docRef.id,
                entityLabel = "$inv ($unitNum)",
                summary = if (isCreate) "Created bill $inv for $unitNum" else "Updated bill $inv",
                changes = buildDiff(
                    before,
                    mutableFields,
                    listOf(
                        "tenantName" to "Tenant",
                        "billingMonth" to "Month",
                        "baseRent" to "Rent",
                        "utilityCharge" to "Utility",
                        "serviceCharge" to "Service",
                        "otherCharges" to "Other",
                        "previousArrears" to "Arrears",
                        "discount" to "Discount",
                        "securityDepositApplied" to "DepositUsed",
                        "totalAmount" to "Total",
                        "paidAmount" to "Paid",
                        "dueDate" to "Due",
                        "status" to "Status",
                    ),
                ),
            )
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
                val monthKey = bill.billingMonth.trim().takeIf { it.length >= 7 }?.take(7)
                    ?: if (paidDate.length >= 7) paidDate.substring(0, 7) else bill.billingMonth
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
            logActivity(
                workspaceId = workspaceId,
                action = "PAYMENT",
                entityType = "BILL",
                entityId = bill.id,
                entityLabel = "${bill.invoiceNumber} (${bill.unitNumber})",
                summary = "Recorded payment of $safeAmount via ${method.name}",
                changes = "Paid: ${bill.paidAmount} → $newPaidTotal | Status: ${bill.status} → ${newStatus.name} | Date: $paidDate",
            )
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
            val before = runCatching { billsCol(workspaceId).document(billId).get().await().data }.getOrNull()
            billsCol(workspaceId).document(billId).delete().await()
            val inv = before?.get("invoiceNumber")?.toString().orEmpty().ifBlank { billId }
            val unitNum = before?.get("unitNumber")?.toString().orEmpty()
            logActivity(
                workspaceId = workspaceId,
                action = "DELETE",
                entityType = "BILL",
                entityId = billId,
                entityLabel = if (unitNum.isNotEmpty()) "$inv ($unitNum)" else inv,
                summary = "Deleted bill $inv",
                changes = before?.let { "Total: ${it["totalAmount"] ?: 0} | Month: ${it["billingMonth"] ?: ""}" }.orEmpty(),
            )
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
            val isCreate = tx.id.isBlank()
            val before = if (!isCreate) runCatching { docRef.get().await().data }.getOrNull() else null
            if (isCreate) {
                docRef.set(common + mapOf("userId" to workspaceId, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(common).await()
            }
            val typeStr = common["type"]?.toString().orEmpty()
            logActivity(
                workspaceId = workspaceId,
                action = if (isCreate) "CREATE" else "UPDATE",
                entityType = "TRANSACTION",
                entityId = docRef.id,
                entityLabel = "$title (${common["amount"]})",
                summary = if (isCreate) "Added ${typeStr.lowercase()} entry: $title" else "Updated ${typeStr.lowercase()} entry: $title",
                changes = buildDiff(
                    before,
                    common,
                    listOf(
                        "type" to "Type",
                        "title" to "Title",
                        "category" to "Category",
                        "amount" to "Amount",
                        "date" to "Date",
                        "unitNumber" to "Unit",
                        "paymentMethod" to "Method",
                    ),
                ),
            )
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
            val before = runCatching { transactionsCol(workspaceId).document(transactionId).get().await().data }.getOrNull()
            transactionsCol(workspaceId).document(transactionId).delete().await()
            val title = before?.get("title")?.toString().orEmpty().ifBlank { transactionId }
            logActivity(
                workspaceId = workspaceId,
                action = "DELETE",
                entityType = "TRANSACTION",
                entityId = transactionId,
                entityLabel = title,
                summary = "Deleted ledger entry: $title",
                changes = before?.let { "Amount: ${it["amount"] ?: 0} | Date: ${it["date"] ?: ""}" }.orEmpty(),
            )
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
            val isCreate = record.id.isBlank()
            val before = if (!isCreate) runCatching { docRef.get().await().data }.getOrNull() else null
            if (isCreate) {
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

            logActivity(
                workspaceId = workspaceId,
                action = if (isCreate) "CREATE" else "UPDATE",
                entityType = "MAINTENANCE",
                entityId = docRef.id,
                entityLabel = "${record.unitNumber} • $title",
                summary = if (isCreate) "Logged repair: $title (${record.unitNumber})" else "Updated repair: $title",
                changes = buildDiff(
                    before,
                    common,
                    listOf(
                        "title" to "Title",
                        "priority" to "Priority",
                        "status" to "Status",
                        "estimatedCost" to "EstCost",
                        "actualCost" to "ActCost",
                        "vendorName" to "Vendor",
                        "resolvedDate" to "Resolved",
                    ),
                ),
            )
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
            val before = runCatching { maintenanceCol(workspaceId).document(ticketId).get().await().data }.getOrNull()
            maintenanceCol(workspaceId).document(ticketId).delete().await()
            val title = before?.get("title")?.toString().orEmpty().ifBlank { ticketId }
            val uNum = before?.get("unitNumber")?.toString().orEmpty()
            logActivity(
                workspaceId = workspaceId,
                action = "DELETE",
                entityType = "MAINTENANCE",
                entityId = ticketId,
                entityLabel = if (uNum.isNotEmpty()) "$uNum • $title" else title,
                summary = "Deleted repair ticket: $title",
            )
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
            logActivity(
                workspaceId = workspaceId,
                action = "REMINDER",
                entityType = "REMINDER",
                entityId = docRef.id,
                entityLabel = "${log.unitNumber} • ${LogChannel.safeParse(log.channel).name}",
                summary = "Sent ${LogChannel.safeParse(log.channel).name} reminder to ${log.tenantName} (${log.unitNumber})",
            )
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

    suspend fun deleteAllReminderLogs(workspaceId: String): Result<Int> {
        val path = "users/$workspaceId/reminders"
        return try {
            requireSignedInUserId()
            val snapshot = remindersCol(workspaceId).get().await()
            val docs = snapshot.documents
            if (docs.isEmpty()) return Result.success(0)
            docs.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(docs.size)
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
            val isCreate = agreement.id.isBlank()
            val before = if (!isCreate) runCatching { docRef.get().await().data }.getOrNull() else null
            if (isCreate) {
                docRef.set(common + mapOf("userId" to workspaceId, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(common).await()
            }
            val newlySigned = (before?.get("landlordSignatureBase64")?.toString().isNullOrBlank() &&
                agreement.landlordSignatureBase64.isNotBlank()) ||
                (before?.get("tenantSignatureBase64")?.toString().isNullOrBlank() &&
                    agreement.tenantSignatureBase64.isNotBlank())
            logActivity(
                workspaceId = workspaceId,
                action = when {
                    newlySigned -> "SIGN"
                    isCreate -> "CREATE"
                    else -> "UPDATE"
                },
                entityType = "AGREEMENT",
                entityId = docRef.id,
                entityLabel = "$unitNumber • $tenantName",
                summary = when {
                    newlySigned -> "Signed rent agreement for $unitNumber"
                    isCreate -> "Created rent agreement for $unitNumber"
                    else -> "Updated rent agreement for $unitNumber"
                },
                changes = buildDiff(
                    before,
                    common,
                    listOf(
                        "unitNumber" to "Unit",
                        "tenantName" to "Tenant",
                        "landlordName" to "Landlord",
                        "monthlyRent" to "Rent",
                        "serviceCharge" to "Service",
                        "securityDeposit" to "Deposit",
                        "status" to "Status",
                        "language" to "Lang",
                        "landlordSignatureBase64" to "LandlordSign",
                        "tenantSignatureBase64" to "TenantSign",
                        "tenantNidFrontBase64" to "NIDFront",
                        "tenantNidBackBase64" to "NIDBack",
                    ),
                ),
            )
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
            val before = runCatching { agreementsCol(workspaceId).document(agreementId).get().await().data }.getOrNull()
            agreementsCol(workspaceId).document(agreementId).delete().await()
            val uNum = before?.get("unitNumber")?.toString().orEmpty().ifBlank { agreementId }
            val tName = before?.get("tenantName")?.toString().orEmpty()
            logActivity(
                workspaceId = workspaceId,
                action = "DELETE",
                entityType = "AGREEMENT",
                entityId = agreementId,
                entityLabel = if (tName.isNotEmpty()) "$uNum • $tName" else uNum,
                summary = "Deleted rent agreement $uNum",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

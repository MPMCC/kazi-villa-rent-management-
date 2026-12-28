package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UnitOccupancyStatus(val label: String) {
    OCCUPIED("Occupied"),
    VACANT("Vacant");

    companion object {
        fun safeParse(raw: String?): UnitOccupancyStatus =
            entries.firstOrNull { it.name == raw } ?: VACANT
    }
}

enum class BillStatus(val label: String) {
    PENDING("Pending"),
    PAID("Paid"),
    PARTIAL("Partial"),
    OVERDUE("Overdue");

    companion object {
        fun safeParse(raw: String?): BillStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    BANK("Bank Transfer"),
    CASH("Cash"),
    MOBILE("Mobile Pay"),
    CHECK("Check");

    companion object {
        fun safeParse(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: BANK
    }
}

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense");

    companion object {
        fun safeParse(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class MaintenancePriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun safeParse(raw: String?): MaintenancePriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class MaintenanceStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    companion object {
        fun safeParse(raw: String?): MaintenanceStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class ReminderChannel(val label: String) {
    BOTH("WhatsApp & Imo"),
    WHATSAPP("WhatsApp"),
    IMO("Imo");

    companion object {
        fun safeParse(raw: String?): ReminderChannel =
            entries.firstOrNull { it.name == raw } ?: BOTH
    }
}

enum class LogChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    IMO("Imo"),
    SYSTEM("System");

    companion object {
        fun safeParse(raw: String?): LogChannel =
            entries.firstOrNull { it.name == raw } ?: WHATSAPP
    }
}

enum class ReminderType(val label: String) {
    MONTHLY_DUE("Monthly Due"),
    OVERDUE("Overdue Notice"),
    RECEIPT("Payment Receipt"),
    CUSTOM("Custom Update");

    companion object {
        fun safeParse(raw: String?): ReminderType =
            entries.firstOrNull { it.name == raw } ?: MONTHLY_DUE
    }
}

val INCOME_CATEGORIES = listOf(
    "Rent",
    "Service Charge",
    "Utilities",
    "Late Fee",
    "Parking",
    "Deposit",
    "Other Income",
)

val EXPENSE_CATEGORIES = listOf(
    "Repairs",
    "Maintenance",
    "Utilities",
    "Property Tax",
    "Insurance",
    "Staff & Security",
    "Cleaning",
    "Management",
    "Other Expense",
)

const val DEFAULT_RENT_TEMPLATE =
    "আসসালামু আলাইকুম {tenantName}, {propertyName}-এর {unitNumber} ফ্ল্যাটের {month} মাসের ভাড়া {amount}, শেষ তারিখ {dueDate}। / Friendly reminder: rent for {unitNumber} ({month}) is {amount}, due {dueDate}. Thank you!"

const val DEFAULT_OVERDUE_TEMPLATE =
    "আসসালামু আলাইকুম {tenantName}, {unitNumber} ফ্ল্যাটের {month} মাসের ভাড়া {amount} বকেয়া রয়েছে ({dueDate})। অনুগ্রহ করে দ্রুত পরিশোধ করুন। / Reminder: {amount} for {unitNumber} ({month}) is overdue."

const val DEFAULT_RECEIPT_TEMPLATE =
    "ধন্যবাদ {tenantName}! {unitNumber} ফ্ল্যাটের {month} মাসের ভাড়া {amount} পেয়েছি। রসিদ সংযুক্ত করা হলো। / Payment of {amount} received for {unitNumber} ({month})."

@Keep
@IgnoreExtraProperties
data class LandlordProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyName: String = "Kazi Villa",
    val landlordName: String = "",
    val landlordPhone: String = "",
    val landlordEmail: String = "",
    val propertyAddress: String = "",
    val currencySymbol: String = "৳",
    val paymentInstructions: String = "",
    val reminderEnabled: Boolean = true,
    val reminderDayOfMonth: Long = 1L,
    val reminderHour: Long = 9L,
    val reminderMinute: Long = 0L,
    val defaultChannel: String = ReminderChannel.BOTH.name,
    val rentReminderTemplate: String = DEFAULT_RENT_TEMPLATE,
    val overdueTemplate: String = DEFAULT_OVERDUE_TEMPLATE,
    val receiptTemplate: String = DEFAULT_RECEIPT_TEMPLATE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val channelEnum: ReminderChannel get() = ReminderChannel.safeParse(defaultChannel)
}

@Keep
@IgnoreExtraProperties
data class RentalUnit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitNumber: String = "",
    val buildingName: String = "",
    val floor: String = "",
    val unitType: String = "",
    val monthlyRent: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val securityDeposit: Double = 0.0,
    val dueDay: Long = 10L,
    val status: String = UnitOccupancyStatus.VACANT.name,
    val tenantName: String = "",
    val tenantPhone: String = "",
    val tenantEmail: String = "",
    val leaseStart: String = "",
    val leaseEnd: String = "",
    val emergencyContact: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: UnitOccupancyStatus get() = UnitOccupancyStatus.safeParse(status)
    val occupied: Boolean get() = statusEnum == UnitOccupancyStatus.OCCUPIED
}

@Keep
@IgnoreExtraProperties
data class RentBill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitId: String = "",
    val unitNumber: String = "",
    val tenantName: String = "",
    val tenantPhone: String = "",
    val billingMonth: String = "",
    val invoiceNumber: String = "",
    val baseRent: Double = 0.0,
    val utilityCharge: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val otherCharges: Double = 0.0,
    val previousArrears: Double = 0.0,
    val discount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueDate: String = "",
    val paidDate: String = "",
    val paymentMethod: String = PaymentMethod.BANK.name,
    val status: String = BillStatus.PENDING.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: BillStatus get() = BillStatus.safeParse(status)
    val paymentMethodEnum: PaymentMethod get() = PaymentMethod.safeParse(paymentMethod)
    val balanceDue: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val category: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val date: String = "",
    val monthKey: String = "",
    val unitId: String = "",
    val unitNumber: String = "",
    val billId: String = "",
    val maintenanceId: String = "",
    val paymentMethod: String = PaymentMethod.BANK.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val typeEnum: TransactionType get() = TransactionType.safeParse(type)
    val paymentMethodEnum: PaymentMethod get() = PaymentMethod.safeParse(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class MaintenanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitId: String = "",
    val unitNumber: String = "",
    val title: String = "",
    val description: String = "",
    val priority: String = MaintenancePriority.MEDIUM.name,
    val status: String = MaintenanceStatus.OPEN.name,
    val estimatedCost: Double = 0.0,
    val actualCost: Double = 0.0,
    val reportedDate: String = "",
    val resolvedDate: String = "",
    val vendorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val priorityEnum: MaintenancePriority get() = MaintenancePriority.safeParse(priority)
    val statusEnum: MaintenanceStatus get() = MaintenanceStatus.safeParse(status)
}

@Keep
@IgnoreExtraProperties
data class ReminderLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitId: String = "",
    val unitNumber: String = "",
    val tenantName: String = "",
    val tenantPhone: String = "",
    val billingMonth: String = "",
    val channel: String = LogChannel.WHATSAPP.name,
    val reminderType: String = ReminderType.MONTHLY_DUE.name,
    val messageBody: String = "",
    val status: String = "SENT",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val channelEnum: LogChannel get() = LogChannel.safeParse(channel)
    val typeEnum: ReminderType get() = ReminderType.safeParse(reminderType)
}

@Keep
@IgnoreExtraProperties
data class WorkspaceInvite(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val memberEmail: String = "",
    val role: String = "MANAGER",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

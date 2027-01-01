package com.example.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val shortLabel: String, val displayLabel: String) {
    BANGLA("bn", "বাংলা", "বাংলা"),
    ENGLISH("en", "EN", "English"),
}

object LanguagePreferences {
    private const val PREFS_NAME = "kazi_villa_prefs"
    private const val KEY_LANG = "app_language"

    fun load(context: Context): AppLanguage {
        val code = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANG, AppLanguage.BANGLA.code)
        return AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.BANGLA
    }

    fun save(context: Context, lang: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, lang.code)
            .apply()
    }
}

object WorkspacePreferences {
    private const val PREFS_NAME = "kazi_villa_prefs"

    fun load(context: Context, signedInUid: String): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("workspace_$signedInUid", null)

    fun save(context: Context, signedInUid: String, workspaceId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("workspace_$signedInUid", workspaceId)
            .apply()
    }
}

interface AppStrings {
    // Brand & Auth
    val appTitle: String
    val brandTagline: String
    val authTitle: String
    val authSubtitle: String
    val signInGoogle: String
    val signingIn: String
    val signOut: String
    val authFooterNote: String
    val featPdfTitle: String
    val featPdfDesc: String
    val featFinanceTitle: String
    val featFinanceDesc: String
    val featAlertsTitle: String
    val featAlertsDesc: String
    val featUnitsTitle: String
    val featUnitsDesc: String

    // Navigation
    val navOverview: String
    val navUnits: String
    val navFinances: String
    val navBills: String
    val navAgreements: String
    val navAlerts: String

    // Common
    val cancel: String
    val save: String
    val delete: String
    val close: String
    val edit: String
    val all: String
    val viewAll: String
    val languageLabel: String
    val settingsTitle: String
    val loadingErrorTitle: String

    // Status labels
    val statusOccupied: String
    val statusVacant: String
    val statusPaid: String
    val statusPending: String
    val statusPartial: String
    val statusOverdue: String
    val statusOpen: String
    val statusInProgress: String
    val statusResolved: String
    val priorityLow: String
    val priorityMedium: String
    val priorityHigh: String
    val priorityUrgent: String
    val payBank: String
    val payCash: String
    val payMobile: String
    val payCheck: String

    // Overview
    val portfolioOverview: String
    val occupiedSuffix: String
    val overdueSuffix: String
    val rentCollectionProgress: String
    val billedText: (String, String) -> String
    val collectedRent: String
    val pendingDue: String
    val overdueCountText: (Int) -> String
    val netCashFlow: String
    val expenseShort: (String) -> String
    val prevSavedAndExpenseShort: (String, String) -> String
    val maintenance: String
    val openRequests: String
    val quickAddUnit: String
    val quickPdfBills: String
    val quickLedger: String
    val quickAlerts: String
    val dueAndOverdueBills: String
    val activeMaintenance: String
    val emptyFirstUnitTitle: String
    val emptyFirstUnitDesc: String
    val addFirstUnit: String
    val dueLabel: (String) -> String
    val reportedLabel: (String) -> String

    // Units
    val unitProfilesTitle: String
    val unitCountsSummary: (Int, Int, Int) -> String
    val searchUnitsHint: String
    val noUnitsTitle: String
    val noUnitsMatchTitle: String
    val noUnitsDesc: String
    val noUnitsMatchDesc: String
    val addUnit: String
    val editUnitProfile: String
    val dueDayLabel: (Long) -> String
    val floorLabel: (String) -> String
    val saveUnit: String
    val unitNumberLabel: String
    val floorFieldLabel: String
    val buildingFieldLabel: String
    val layoutFieldLabel: String
    val monthlyRentLabel: String
    val serviceFeeLabel: String
    val securityDepositLabel: String
    val dueDayFieldLabel: String
    val tenantInfoHeader: String
    val tenantNameLabel: String
    val tenantPhoneLabel: String
    val tenantEmailLabel: String
    val leaseStartLabel: String
    val leaseEndLabel: String
    val emergencyContactLabel: String
    val unitNotesLabel: String
    val perMonthSuffix: String
    val deleteUnitConfirmTitle: (String) -> String
    val deleteUnitConfirmMsg: String
    val effectiveFromMonthLabel: String
    val thisMonthChipLabel: (String) -> String
    val nextMonthChipLabel: (String) -> String
    val unitEffectiveMonthHint: (String) -> String
    val profileEffectiveMonthHint: (String) -> String

    // Unit Detail
    val tabOverview: String
    val tabBills: String
    val tabRepairs: String
    val tabAlerts: String
    val leaseTermsTitle: String
    val tenantDetailsTitle: String
    val monthlyRentRow: String
    val serviceChargeRow: String
    val depositRow: String
    val dueDayRow: String
    val floorLayoutRow: String
    val leasePeriodRow: String
    val fullNameRow: String
    val phoneRow: String
    val emailRow: String
    val emergencyRow: String
    val notesTitle: String
    val dueDayOfMonthValue: (Long) -> String
    val noBillsUnitTitle: String
    val noBillsUnitDesc: String
    val createMonthlyBill: String
    val noRepairsTitle: String
    val noRepairsDesc: String
    val logRepairTicket: String
    val noRemindersUnitTitle: String
    val noRemindersUnitDesc: String
    val logMaintenanceTitle: String
    val updateTicketTitle: String
    val issueTitleLabel: String
    val descriptionLabel: String
    val priorityLabel: String
    val statusLabel: String
    val estCostLabel: String
    val actualCostLabel: String
    val vendorLabel: String
    val logExpenseCheckbox: String
    val saveTicket: String

    // Bills
    val pdfBillingTitle: String
    val pdfBillingSubtitle: String
    val autoBill: String
    val noBillsMonthTitle: (String) -> String
    val noBillsMonthDesc: String
    val noBillsNoUnitsDesc: String
    val generateMonthlyBills: String
    val rentCol: String
    val chargesCol: String
    val balanceCol: String
    val pdfBtn: String
    val payBtn: String
    val createBillTitle: String
    val rentalUnitField: String
    val baseRentField: String
    val utilitiesField: String
    val otherChargesField: String
    val arrearsField: String
    val discountField: String
    val dueDateField: String
    val invoiceNotesField: String
    val computedTotalLabel: (String) -> String
    val createBillBtn: String
    val editBillTitle: String
    val saveBillBtn: String
    val autoArrearsHint: (String) -> String
    val arrearsShortTag: (String) -> String
    val missingArrearsBanner: (Int, String) -> String
    val syncArrearsBtn: String
    val applyPriorArrearsBtn: (String) -> String
    val priorArrearsShortSubtitle: (String, Int) -> String
    val vacantMonthNoBillingBanner: (String) -> String
    val vacantMonthEditNote: (String) -> String
    val vacantShortTag: String
    val clearBillToZeroBtn: String
    val depositDeductedField: String
    val depositHeldLabel: (String) -> String
    val moveOutDepositBanner: (String) -> String
    val applyFullDepositBtn: (String) -> String
    val clearDepositBtn: String
    val depositShortTag: (String) -> String
    val depositSettledPaidText: String
    val depositShortfallDueText: (String) -> String
    val depositRefundBalanceText: (String) -> String
    val grossBeforeDepositLabel: (String) -> String
    val leaseEndMoveOutHint: String
    val recordPaymentTitle: (String) -> String
    val balanceDueText: (String) -> String
    val amountReceivedLabel: String
    val paymentDateLabel: String
    val alsoAddToLedger: String
    val confirmPaymentBtn: String
    val deleteBillTitle: (String) -> String
    val deleteBillMsg: (String) -> String

    // Finances
    val financialLedgerTitle: String
    val financialLedgerSubtitle: String
    val netOperatingIncome: String
    val incomeLabel: String
    val rentIncomeLabel: String
    val prevMonthSavedLabel: String
    val thisMonthSurplusLabel: String
    val rentAutoIncomeNote: (String) -> String
    val expensesLabel: String
    val cashFlowTitle: String
    val peakLabel: (String) -> String
    val expenseBreakdownTitle: String
    val noExpensesMonth: String
    val noLedgerTitle: (String) -> String
    val noLedgerDesc: String
    val recordTransaction: String
    val editTransaction: String
    val categoryField: String
    val titleField: String
    val amountField: String
    val dateField: String
    val linkedUnitField: String
    val generalProperty: String
    val saveEntryBtn: String
    val deleteEntryTitle: String
    val deleteEntryMsg: (String, String) -> String
    val billCycleRuleBanner: (String, String) -> String
    val autoBillLockedBanner: (String) -> String
    val monthlyStatementPdfBtn: String
    val monthlyStatementReadyTitle: (String) -> String
    val openPrintPdfBtn: String
    val shareOtherBtn: String
    val dueDateNextMonthHint: (String) -> String

    // Reminders & Settings
    val remindersTitle: String
    val remindersSubtitle: String
    val monthlyAutoReminder: String
    val paused: String
    val scheduleDayText: (Long, String) -> String
    val dayShortLabel: String
    val bothLabel: String
    val templatesBtn: String
    val saveScheduleBtn: String
    val dispatchQueueTitle: (String) -> String
    val allCaughtUpTitle: String
    val allCaughtUpDesc: String
    val whatsAppBtn: String
    val imoBtn: String
    val dueChip: String
    val recentHistoryTitle: String
    val noHistoryHint: String
    val clearAllHistoryBtn: String
    val clearAllHistoryTitle: String
    val clearAllHistoryDesc: String
    val clearAllHistoryConfirmBtn: String
    val allHistoryClearedMsg: String
    val templatesModalTitle: String
    val templatePlaceholdersHint: String
    val tplDueLabel: String
    val tplOverdueLabel: String
    val tplReceiptLabel: String
    val saveTemplatesBtn: String
    val propertyNameLabel: String
    val ownerManagerLabel: String
    val currencyLabel: String
    val contactPhoneLabel: String
    val contactEmailLabel: String
    val propertyAddressLabel: String
    val paymentInstructionsLabel: String

    // Shared Access
    val sharedAccessTitle: String
    val sharedAccessBtn: String
    val sharedAccessHint: String
    val sharedWorkspacesHeader: String
    val ownWorkspaceTitle: String
    val switchWorkspaceBtn: String
    val activeWorkspaceBadge: String
    val sharedMembersHeader: String
    val addMemberEmailLabel: String
    val addMemberBtn: String
    val noSharedMembersHint: String
    val revokeAccessBtn: String
    val leaveWorkspaceBtn: String
    val sharedModeBanner: (String) -> String
    val switchToMineBtn: String
    val inviteRoleLabel: String
    val roleViewer: String
    val roleManager: String
    val roleViewerDesc: String
    val roleManagerDesc: String
    val viewOnlyBanner: String
    val viewOnlySettingsHint: String
    val viewOnlyBlockedMsg: String
    val sharedModeRoleBanner: (String, String) -> String

    // Agreements
    val agreementsTitle: String
    val agreementsSubtitle: String
    val newAgreementBtn: String
    val editAgreementTitle: String
    val noAgreementsTitle: String
    val noAgreementsDesc: String
    val agreementLangLabel: String
    val statusSigned: String
    val statusDraft: String
    val signedCountLabel: (Int) -> String
    val nidAttachedLabel: String
    val nidMissingLabel: String
    val viewAgreementBtn: String
    val signAndEditBtn: String
    val firstPartyHeader: String
    val secondPartyHeader: String
    val agreementTermsHeader: String
    val landlordFatherLabel: String
    val landlordNidLabel: String
    val tenantFatherLabel: String
    val tenantNidLabel: String
    val tenantOccupationLabel: String
    val tenantPermAddressLabel: String
    val agreementDateLabel: String
    val startDateLabel: String
    val endDateLabel: String
    val durationMonthsLabel: String
    val noticeDaysLabel: String
    val witness1Label: String
    val witness2Label: String
    val customTermsLabel: String
    val nidUploadHeader: String
    val nidFrontBtn: String
    val nidBackBtn: String
    val changePhotoBtn: String
    val signaturesHeader: String
    val signLandlordBtn: String
    val signTenantBtn: String
    val reSignBtn: String
    val signPadTitle: String
    val signPadHint: String
    val clearSignBtn: String
    val applySignBtn: String
    val saveAgreementBtn: String
    val exportAgreementPdfBtn: String
    val deleteAgreementTitle: (String) -> String
    val deleteAgreementMsg: String
}

object EnglishStrings : AppStrings {
    override val appTitle = "KAZI VILLA RENT MANAGEMENT"
    override val brandTagline = "PROPERTY MANAGEMENT"
    override val authTitle = "Kazi Villa Rent Management"
    override val authSubtitle = "Manage flats, generate PDF rent bills in Taka (৳), track income & expenses, and send WhatsApp/Imo reminders."
    override val signInGoogle = "Sign in with Google"
    override val signingIn = "Signing in..."
    override val signOut = "Sign out"
    override val authFooterNote = "All records sync securely to your Google account."
    override val featPdfTitle = "PDF Billing (৳)"
    override val featPdfDesc = "Generate detailed monthly rent bills in Taka."
    override val featFinanceTitle = "Income & Expenses"
    override val featFinanceDesc = "Track rent collection, costs, and net cash flow."
    override val featAlertsTitle = "WhatsApp & Imo Alerts"
    override val featAlertsDesc = "Automated monthly reminders with PDF bills."
    override val featUnitsTitle = "Unit Profiles"
    override val featUnitsDesc = "Tenant details, payment history, and repairs."

    override val navOverview = "Overview"
    override val navUnits = "Units"
    override val navFinances = "Finances"
    override val navBills = "Bills"
    override val navAgreements = "Agreement"
    override val navAlerts = "Alerts"

    override val cancel = "Cancel"
    override val save = "Save"
    override val delete = "Delete"
    override val close = "Close"
    override val edit = "Edit"
    override val all = "All"
    override val viewAll = "View All"
    override val languageLabel = "Language / ভাষা"
    override val settingsTitle = "Property & PDF Invoice Settings"
    override val loadingErrorTitle = "Connection issue"

    override val statusOccupied = "Occupied"
    override val statusVacant = "Vacant"
    override val statusPaid = "Paid"
    override val statusPending = "Pending"
    override val statusPartial = "Partial"
    override val statusOverdue = "Overdue"
    override val statusOpen = "Open"
    override val statusInProgress = "In Progress"
    override val statusResolved = "Resolved"
    override val priorityLow = "Low"
    override val priorityMedium = "Medium"
    override val priorityHigh = "High"
    override val priorityUrgent = "Urgent"
    override val payBank = "Bank"
    override val payCash = "Cash"
    override val payMobile = "Mobile"
    override val payCheck = "Check"

    override val portfolioOverview = "PORTFOLIO OVERVIEW"
    override val occupiedSuffix = "Occupied"
    override val overdueSuffix = "Overdue"
    override val rentCollectionProgress = "Rent Collection Progress"
    override val billedText: (String, String) -> String = { col, exp -> "$col of $exp billed" }
    override val collectedRent = "Collected Rent"
    override val pendingDue = "Pending Due"
    override val overdueCountText: (Int) -> String = { n -> "$n overdue" }
    override val netCashFlow = "Net Cash Flow"
    override val expenseShort: (String) -> String = { exp -> "Exp: $exp" }
    override val prevSavedAndExpenseShort: (String, String) -> String = { saved, exp -> "Prev saved: $saved • Exp: $exp" }
    override val maintenance = "Maintenance"
    override val openRequests = "Open requests"
    override val quickAddUnit = "Add Unit"
    override val quickPdfBills = "PDF Bills"
    override val quickLedger = "Ledger"
    override val quickAlerts = "Alerts"
    override val dueAndOverdueBills = "Due & Overdue Bills"
    override val activeMaintenance = "Active Maintenance"
    override val emptyFirstUnitTitle = "Add your first flat / unit"
    override val emptyFirstUnitDesc = "Create unit profiles with tenant contacts, monthly rent in Taka (৳), and lease dates to start billing and sending reminders."
    override val addFirstUnit = "Add First Unit"
    override val dueLabel: (String) -> String = { d -> "Due $d" }
    override val reportedLabel: (String) -> String = { d -> "Reported $d" }

    override val unitProfilesTitle = "Unit Profiles"
    override val unitCountsSummary: (Int, Int, Int) -> String = { total, occ, vac -> "$total total • $occ occupied • $vac vacant" }
    override val searchUnitsHint = "Search flat, tenant, or building"
    override val noUnitsTitle = "No rental units yet"
    override val noUnitsMatchTitle = "No matching units"
    override val noUnitsDesc = "Add your flats or rooms to manage tenants, payment history, and maintenance records."
    override val noUnitsMatchDesc = "Try clearing your search or switching the occupancy filter."
    override val addUnit = "Add Unit"
    override val editUnitProfile = "Edit Unit Profile"
    override val dueDayLabel: (Long) -> String = { d -> "Due day $d" }
    override val floorLabel: (String) -> String = { f -> "Floor $f" }
    override val saveUnit = "Save Unit"
    override val unitNumberLabel = "Flat / Unit # *"
    override val floorFieldLabel = "Floor"
    override val buildingFieldLabel = "Building / Property"
    override val layoutFieldLabel = "Layout (e.g., 3 Bed • 2 Bath)"
    override val monthlyRentLabel = "Monthly Rent (৳) *"
    override val serviceFeeLabel = "Service Fee (৳)"
    override val securityDepositLabel = "Advance / Deposit (৳)"
    override val dueDayFieldLabel = "Due Day (1–28)"
    override val tenantInfoHeader = "Tenant Information"
    override val tenantNameLabel = "Tenant Full Name"
    override val tenantPhoneLabel = "Phone (+880... for WhatsApp)"
    override val tenantEmailLabel = "Email"
    override val leaseStartLabel = "Lease Start"
    override val leaseEndLabel = "Lease End"
    override val emergencyContactLabel = "Emergency Contact"
    override val unitNotesLabel = "Unit Notes"
    override val perMonthSuffix = "/ mo"
    override val deleteUnitConfirmTitle: (String) -> String = { u -> "Delete $u?" }
    override val deleteUnitConfirmMsg = "This removes the unit profile. Existing bills and ledger records remain saved."
    override val effectiveFromMonthLabel = "Effective From Month"
    override val thisMonthChipLabel: (String) -> String = { m -> "This Month ($m)" }
    override val nextMonthChipLabel: (String) -> String = { m -> "Next Month ($m)" }
    override val unitEffectiveMonthHint: (String) -> String = { m ->
        "Updates rent, tenant & billing from $m onward. Earlier months remain unchanged."
    }
    override val profileEffectiveMonthHint: (String) -> String = { m ->
        "Updates owner & property details from $m onward. Earlier months' bills & statements remain unchanged."
    }

    override val tabOverview = "Overview"
    override val tabBills = "Bills"
    override val tabRepairs = "Repairs"
    override val tabAlerts = "Alerts"
    override val leaseTermsTitle = "Lease & Rent Terms"
    override val tenantDetailsTitle = "Tenant Details"
    override val monthlyRentRow = "Monthly Rent"
    override val serviceChargeRow = "Service Charge"
    override val depositRow = "Advance / Deposit"
    override val dueDayRow = "Due Day"
    override val floorLayoutRow = "Floor / Layout"
    override val leasePeriodRow = "Lease Period"
    override val fullNameRow = "Full Name"
    override val phoneRow = "Phone"
    override val emailRow = "Email"
    override val emergencyRow = "Emergency Contact"
    override val notesTitle = "Notes"
    override val dueDayOfMonthValue: (Long) -> String = { d -> "Day $d of every month" }
    override val noBillsUnitTitle = "No bills recorded yet"
    override val noBillsUnitDesc = "Create a monthly rent bill to track payments and export a PDF invoice."
    override val createMonthlyBill = "Create Monthly Bill"
    override val noRepairsTitle = "No maintenance records"
    override val noRepairsDesc = "Log plumbing, electrical, or general repairs for this unit."
    override val logRepairTicket = "Log Repair Ticket"
    override val noRemindersUnitTitle = "No reminders sent yet"
    override val noRemindersUnitDesc = "WhatsApp and Imo reminders sent to this tenant will appear here."
    override val logMaintenanceTitle = "Log Maintenance Ticket"
    override val updateTicketTitle = "Update Ticket"
    override val issueTitleLabel = "Issue Title *"
    override val descriptionLabel = "Description"
    override val priorityLabel = "Priority"
    override val statusLabel = "Status"
    override val estCostLabel = "Est. Cost (৳)"
    override val actualCostLabel = "Actual Cost (৳)"
    override val vendorLabel = "Technician / Vendor"
    override val logExpenseCheckbox = "Log actual cost as Expense in Financial Ledger"
    override val saveTicket = "Save Ticket"

    override val pdfBillingTitle = "PDF Billing"
    override val pdfBillingSubtitle = "Generate & share monthly rent invoices (৳)"
    override val autoBill = "Auto-Bill"
    override val noBillsMonthTitle: (String) -> String = { m -> "No rent bills for $m" }
    override val noBillsMonthDesc = "Tap Auto-Bill to generate itemized bills for all occupied units, or tap + to add a custom bill."
    override val noBillsNoUnitsDesc = "Add an occupied flat first, then generate detailed PDF rent bills here."
    override val generateMonthlyBills = "Generate Monthly Bills"
    override val rentCol = "Rent"
    override val chargesCol = "Charges"
    override val balanceCol = "Balance"
    override val pdfBtn = "PDF"
    override val payBtn = "Pay"
    override val createBillTitle = "Create Monthly Bill"
    override val rentalUnitField = "Rental Unit"
    override val baseRentField = "Base Rent (৳)"
    override val utilitiesField = "Utilities (৳)"
    override val otherChargesField = "Other Charges (৳)"
    override val arrearsField = "Previous Arrears (৳)"
    override val discountField = "Discount (৳)"
    override val dueDateField = "Due Date (YYYY-MM-DD)"
    override val invoiceNotesField = "Invoice Notes"
    override val computedTotalLabel: (String) -> String = { t -> "Total Bill: $t" }
    override val createBillBtn = "Create Bill"
    override val editBillTitle = "Edit Rent Bill"
    override val saveBillBtn = "Save Changes"
    override val autoArrearsHint: (String) -> String = { amt -> "Auto-carried from unpaid prior bills: $amt" }
    override val arrearsShortTag: (String) -> String = { amt -> "Incl. arrears $amt" }
    override val missingArrearsBanner: (Int, String) -> String = { n, amt ->
        "$n flat(s) have previous unpaid/overdue balance ($amt) not yet added to this month."
    }
    override val syncArrearsBtn = "Add Arrears"
    override val applyPriorArrearsBtn: (String) -> String = { amt -> "Apply prior arrears ($amt)" }
    override val priorArrearsShortSubtitle: (String, Int) -> String = { amt, n ->
        "Prior arrears: $amt • $n overdue"
    }
    override val vacantMonthNoBillingBanner: (String) -> String = { m ->
        "This flat was vacant in $m. No rent or charges can be added for a vacant month."
    }
    override val vacantMonthEditNote: (String) -> String = { m ->
        "Note: This flat is marked vacant or outside its lease dates for $m."
    }
    override val vacantShortTag = "Vacant — no billing"
    override val clearBillToZeroBtn = "Clear to ৳0 (Vacant Month)"
    override val depositDeductedField = "Deduct from Deposit (৳)"
    override val depositHeldLabel: (String) -> String = { d -> "Security Deposit Held: $d" }
    override val moveOutDepositBanner: (String) -> String = { m ->
        "Move-out month ($m): Rent is auto-deducted from Security Deposit. Adjust below if deposit is short or damaged."
    }
    override val applyFullDepositBtn: (String) -> String = { d -> "Apply Deposit ($d)" }
    override val clearDepositBtn = "Clear"
    override val depositShortTag: (String) -> String = { amt -> "Deposit adjusted: -$amt" }
    override val depositSettledPaidText = "Fully covered by security deposit (Marked Paid)"
    override val depositShortfallDueText: (String) -> String = { bal ->
        "Deposit short • Tenant pays balance: $bal"
    }
    override val depositRefundBalanceText: (String) -> String = { rem ->
        "Refundable deposit balance: $rem"
    }
    override val grossBeforeDepositLabel: (String) -> String = { g -> "Gross Charges: $g" }
    override val leaseEndMoveOutHint = "In the lease-end month, rent auto-deducts from Security Deposit."
    override val recordPaymentTitle: (String) -> String = { u -> "Record Payment • $u" }
    override val balanceDueText: (String) -> String = { b -> "Balance due: $b" }
    override val amountReceivedLabel = "Amount Received (৳)"
    override val paymentDateLabel = "Payment Date (YYYY-MM-DD)"
    override val alsoAddToLedger = "Also add to Financial Ledger as Income"
    override val confirmPaymentBtn = "Confirm Payment"
    override val deleteBillTitle: (String) -> String = { inv -> "Delete $inv?" }
    override val deleteBillMsg: (String) -> String = { u -> "Remove this bill for $u? Existing ledger records remain intact." }

    override val financialLedgerTitle = "Financial Ledger"
    override val financialLedgerSubtitle = "Monthly income, expenses & net cash flow (৳)"
    override val netOperatingIncome = "NET INCOME (WITH CARRY-FORWARD)"
    override val incomeLabel = "Rent Income"
    override val rentIncomeLabel = "House Rent"
    override val prevMonthSavedLabel = "Prev. Month Saved"
    override val thisMonthSurplusLabel = "This Month (Rent - Exp)"
    override val rentAutoIncomeNote: (String) -> String = { amt -> "Collected house rent ($amt) is automatically counted as income." }
    override val expensesLabel = "Expenses"
    override val cashFlowTitle = "6-Month Cash Flow"
    override val peakLabel: (String) -> String = { p -> "Peak: $p" }
    override val expenseBreakdownTitle = "Expense Breakdown"
    override val noExpensesMonth = "No expenses logged for this month."
    override val noLedgerTitle: (String) -> String = { m -> "No ledger entries for $m" }
    override val noLedgerDesc = "Record rent collections, utility bills, repairs, or building expenses."
    override val recordTransaction = "Record Transaction"
    override val editTransaction = "Edit Transaction"
    override val categoryField = "Category"
    override val titleField = "Description / Title *"
    override val amountField = "Amount (৳) *"
    override val dateField = "Date"
    override val linkedUnitField = "Linked Unit (optional)"
    override val generalProperty = "General / Whole Building"
    override val saveEntryBtn = "Save Entry"
    override val deleteEntryTitle = "Delete entry?"
    override val deleteEntryMsg: (String, String) -> String = { t, amt -> "Remove \"$t\" ($amt) from the financial ledger?" }
    override val billCycleRuleBanner: (String, String) -> String = { due, unlock -> "Post-paid billing • Due: $due • Auto-bill opens after 25th ($unlock)" }
    override val autoBillLockedBanner: (String) -> String = { unlock -> "Auto-generate unlocks after the 25th (from $unlock)." }
    override val monthlyStatementPdfBtn = "Statement PDF"
    override val monthlyStatementReadyTitle: (String) -> String = { m -> "Monthly Statement • $m" }
    override val openPrintPdfBtn = "Open / Print PDF"
    override val shareOtherBtn = "Share / Imo"
    override val dueDateNextMonthHint: (String) -> String = { d -> "Default due date: 10th of next month ($d)" }

    override val remindersTitle = "Reminders & Alerts"
    override val remindersSubtitle = "Automated monthly WhatsApp & Imo notifications"
    override val monthlyAutoReminder = "Monthly Auto-Reminder"
    override val paused = "Paused"
    override val scheduleDayText: (Long, String) -> String = { d, t -> "Day $d at $t" }
    override val dayShortLabel = "Day (1–28)"
    override val bothLabel = "Both"
    override val templatesBtn = "Templates"
    override val saveScheduleBtn = "Save Schedule"
    override val dispatchQueueTitle: (String) -> String = { m -> "Dispatch Queue • $m" }
    override val allCaughtUpTitle = "All caught up"
    override val allCaughtUpDesc = "No unpaid rent reminders queued for this month."
    override val whatsAppBtn = "WhatsApp"
    override val imoBtn = "Imo"
    override val dueChip = "Due"
    override val recentHistoryTitle = "Recent Sent History"
    override val noHistoryHint = "Dispatched WhatsApp and Imo reminders appear here."
    override val clearAllHistoryBtn = "Clear All"
    override val clearAllHistoryTitle = "Clear all history?"
    override val clearAllHistoryDesc = "All reminder history entries will be permanently deleted. This cannot be undone."
    override val clearAllHistoryConfirmBtn = "Delete All"
    override val allHistoryClearedMsg = "All history entries deleted."
    override val templatesModalTitle = "Message Templates"
    override val templatePlaceholdersHint = "Placeholders: {tenantName}, {unitNumber}, {propertyName}, {month}, {amount}, {dueDate}"
    override val tplDueLabel = "Monthly Rent Reminder"
    override val tplOverdueLabel = "Overdue Notice"
    override val tplReceiptLabel = "Payment Receipt"
    override val saveTemplatesBtn = "Save Templates"
    override val propertyNameLabel = "Property / Building Name"
    override val ownerManagerLabel = "Owner / Manager"
    override val currencyLabel = "Currency Symbol"
    override val contactPhoneLabel = "Contact Phone"
    override val contactEmailLabel = "Contact Email"
    override val propertyAddressLabel = "Property Address"
    override val paymentInstructionsLabel = "bKash / Nagad / Bank Payment Details (on PDF)"

    override val sharedAccessTitle = "Shared Access & Team"
    override val sharedAccessBtn = "Shared Access"
    override val sharedAccessHint = "Invite family members or managers by their Gmail so they can sign in with their own Google account and manage Kazi Villa together."
    override val sharedWorkspacesHeader = "Shared With You"
    override val ownWorkspaceTitle = "My Own Account"
    override val switchWorkspaceBtn = "Open"
    override val activeWorkspaceBadge = "Active"
    override val sharedMembersHeader = "People With Access to Your Data"
    override val addMemberEmailLabel = "Family / Manager Gmail"
    override val addMemberBtn = "Grant Access"
    override val noSharedMembersHint = "Only you can access your data right now. Add a Gmail above to share."
    override val revokeAccessBtn = "Remove"
    override val leaveWorkspaceBtn = "Leave"
    override val sharedModeBanner: (String) -> String = { name -> "Shared workspace: $name" }
    override val switchToMineBtn = "Switch"
    override val inviteRoleLabel = "Access Level"
    override val roleViewer = "View Only"
    override val roleManager = "Full Edit"
    override val roleViewerDesc = "Can view everything, cannot add or edit"
    override val roleManagerDesc = "Can add, edit, record payments & delete"
    override val viewOnlyBanner = "View-Only Access: You can see everything, editing and adding are disabled."
    override val viewOnlySettingsHint = "Property settings are locked in View-Only mode. Language and app updates remain available."
    override val viewOnlyBlockedMsg = "View-Only access: adding or editing is disabled."
    override val sharedModeRoleBanner: (String, String) -> String = { name, role -> "Shared: $name • $role" }

    override val agreementsTitle = "House Rent Agreements"
    override val agreementsSubtitle = "Bilingual (Bangla & English), digital signatures & NID copies"
    override val newAgreementBtn = "New Agreement"
    override val editAgreementTitle = "Edit Agreement"
    override val noAgreementsTitle = "No rent agreements yet"
    override val noAgreementsDesc = "Create a Bangla or English tenancy agreement with landlord/tenant signatures and NID card upload."
    override val agreementLangLabel = "Agreement Language"
    override val statusSigned = "Signed"
    override val statusDraft = "Draft"
    override val signedCountLabel: (Int) -> String = { n -> "$n/2 Signed" }
    override val nidAttachedLabel = "NID Attached"
    override val nidMissingLabel = "NID Pending"
    override val viewAgreementBtn = "View / PDF"
    override val signAndEditBtn = "Sign / Edit"
    override val firstPartyHeader = "1st Party (Landlord)"
    override val secondPartyHeader = "2nd Party (Tenant)"
    override val agreementTermsHeader = "Rent & Agreement Terms"
    override val landlordFatherLabel = "Father / Spouse Name"
    override val landlordNidLabel = "Landlord NID No."
    override val tenantFatherLabel = "Tenant Father / Spouse"
    override val tenantNidLabel = "Tenant NID No."
    override val tenantOccupationLabel = "Occupation / Workplace"
    override val tenantPermAddressLabel = "Tenant Permanent Address"
    override val agreementDateLabel = "Agreement Date"
    override val startDateLabel = "Start Date"
    override val endDateLabel = "End Date"
    override val durationMonthsLabel = "Duration (Months)"
    override val noticeDaysLabel = "Notice Period (Days)"
    override val witness1Label = "Witness 1 (Name & Phone)"
    override val witness2Label = "Witness 2 (Name & Phone)"
    override val customTermsLabel = "Extra / Custom Clauses (optional)"
    override val nidUploadHeader = "Tenant NID Card Upload (Front & Back)"
    override val nidFrontBtn = "Upload NID Front"
    override val nidBackBtn = "Upload NID Back"
    override val changePhotoBtn = "Replace"
    override val signaturesHeader = "Digital Signatures (Sign on Form)"
    override val signLandlordBtn = "Landlord Sign"
    override val signTenantBtn = "Tenant Sign"
    override val reSignBtn = "Re-sign"
    override val signPadTitle = "Draw Signature"
    override val signPadHint = "Sign inside the box with your finger"
    override val clearSignBtn = "Clear"
    override val applySignBtn = "Apply Signature"
    override val saveAgreementBtn = "Save Agreement"
    override val exportAgreementPdfBtn = "Download / Print PDF"
    override val deleteAgreementTitle: (String) -> String = { u -> "Delete agreement for $u?" }
    override val deleteAgreementMsg = "This permanently removes the agreement, signatures, and attached NID copies."
}

object BanglaStrings : AppStrings {
    override val appTitle = "কাজী ভিলা ভাড়া ব্যবস্থাপনা"
    override val brandTagline = "বাড়ি ভাড়া ব্যবস্থাপনা"
    override val authTitle = "কাজী ভিলা ভাড়া ব্যবস্থাপনা"
    override val authSubtitle = "ফ্ল্যাট ও ভাড়াটিয়ার হিসাব, টাকায় (৳) PDF ভাড়ার বিল, আয়-ব্যয় এবং WhatsApp ও Imo রিমাইন্ডার সহজে পরিচালনা করুন।"
    override val signInGoogle = "Google দিয়ে সাইন ইন করুন"
    override val signingIn = "সাইন ইন হচ্ছে..."
    override val signOut = "সাইন আউট"
    override val authFooterNote = "সব তথ্য আপনার Google অ্যাকাউন্টে নিরাপদে সংরক্ষিত থাকে।"
    override val featPdfTitle = "PDF ভাড়ার বিল (৳)"
    override val featPdfDesc = "প্রতি মাসের বিস্তারিত ভাড়ার বিল PDF আকারে তৈরি করুন।"
    override val featFinanceTitle = "আয় ও ব্যয়ের হিসাব"
    override val featFinanceDesc = "মাসিক ভাড়া আদায়, খরচ ও নিট লাভ দেখুন।"
    override val featAlertsTitle = "WhatsApp ও Imo নোটিফিকেশন"
    override val featAlertsDesc = "স্বয়ংক্রিয় মাসিক রিমাইন্ডার ও বিল পাঠান।"
    override val featUnitsTitle = "ফ্ল্যাট ও ভাড়াটিয়া প্রোফাইল"
    override val featUnitsDesc = "ভাড়াটিয়ার তথ্য, পেমেন্ট ইতিহাস ও মেরামতের রেকর্ড।"

    override val navOverview = "ড্যাশবোর্ড"
    override val navUnits = "ফ্ল্যাট"
    override val navFinances = "আয়-ব্যয়"
    override val navBills = "বিল"
    override val navAgreements = "চুক্তি"
    override val navAlerts = "রিমাইন্ডার"

    override val cancel = "বাতিল"
    override val save = "সংরক্ষণ"
    override val delete = "মুছে ফেলুন"
    override val close = "বন্ধ করুন"
    override val edit = "সম্পাদনা"
    override val all = "সব"
    override val viewAll = "সব দেখুন"
    override val languageLabel = "ভাষা / Language"
    override val settingsTitle = "বাড়ি ও PDF বিল সেটিংস"
    override val loadingErrorTitle = "সংযোগে সমস্যা হয়েছে"

    override val statusOccupied = "ভাড়া আছে"
    override val statusVacant = "খালি"
    override val statusPaid = "পরিশোধিত"
    override val statusPending = "বকেয়া"
    override val statusPartial = "আংশিক"
    override val statusOverdue = "মেয়াদোত্তীর্ণ"
    override val statusOpen = "চালু"
    override val statusInProgress = "চলমান"
    override val statusResolved = "সম্পন্ন"
    override val priorityLow = "কম"
    override val priorityMedium = "মাঝারি"
    override val priorityHigh = "বেশি"
    override val priorityUrgent = "জরুরি"
    override val payBank = "ব্যাংক"
    override val payCash = "নগদ"
    override val payMobile = "মোবাইল"
    override val payCheck = "চেক"

    override val portfolioOverview = "সারসংক্ষেপ"
    override val occupiedSuffix = "ভাড়া আছে"
    override val overdueSuffix = "মেয়াদোত্তীর্ণ"
    override val rentCollectionProgress = "ভাড়া আদায়ের অগ্রগতি"
    override val billedText: (String, String) -> String = { col, exp -> "মোট $exp এর মধ্যে $col আদায়" }
    override val collectedRent = "আদায়কৃত ভাড়া"
    override val pendingDue = "বকেয়া ভাড়া"
    override val overdueCountText: (Int) -> String = { n -> "$n টি মেয়াদোত্তীর্ণ" }
    override val netCashFlow = "নিট আয় (নগদ)"
    override val expenseShort: (String) -> String = { exp -> "খরচ: $exp" }
    override val prevSavedAndExpenseShort: (String, String) -> String = { saved, exp -> "আগের সেভ: $saved • খরচ: $exp" }
    override val maintenance = "মেরামত"
    override val openRequests = "চলমান অভিযোগ"
    override val quickAddUnit = "ফ্ল্যাট যোগ"
    override val quickPdfBills = "PDF বিল"
    override val quickLedger = "আয়-ব্যয়"
    override val quickAlerts = "রিমাইন্ডার"
    override val dueAndOverdueBills = "বকেয়া ও মেয়াদোত্তীর্ণ বিল"
    override val activeMaintenance = "চলমান মেরামত কাজ"
    override val emptyFirstUnitTitle = "প্রথম ফ্ল্যাট যোগ করুন"
    override val emptyFirstUnitDesc = "ভাড়াটিয়ার নাম, ফোন নম্বর, মাসিক ভাড়া (৳) ও চুক্তির তারিখ দিয়ে ফ্ল্যাট প্রোফাইল তৈরি করুন।"
    override val addFirstUnit = "ফ্ল্যাট যোগ করুন"
    override val dueLabel: (String) -> String = { d -> "শেষ তারিখ: $d" }
    override val reportedLabel: (String) -> String = { d -> "অভিযোগের তারিখ: $d" }

    override val unitProfilesTitle = "ফ্ল্যাট প্রোফাইল"
    override val unitCountsSummary: (Int, Int, Int) -> String = { total, occ, vac -> "মোট $total • ভাড়া $occ • খালি $vac" }
    override val searchUnitsHint = "ফ্ল্যাট, ভাড়াটিয়া বা ভবন খুঁজুন"
    override val noUnitsTitle = "এখনো কোনো ফ্ল্যাট যোগ করা হয়নি"
    override val noUnitsMatchTitle = "কোনো ফ্ল্যাট পাওয়া যায়নি"
    override val noUnitsDesc = "ভাড়াটিয়া, পেমেন্ট ইতিহাস ও মেরামতের হিসাব রাখতে আপনার ফ্ল্যাটগুলো যোগ করুন।"
    override val noUnitsMatchDesc = "অনুসন্ধান পরিবর্তন করুন অথবা ফিল্টার বদলান।"
    override val addUnit = "ফ্ল্যাট যোগ করুন"
    override val editUnitProfile = "ফ্ল্যাট তথ্য সম্পাদনা"
    override val dueDayLabel: (Long) -> String = { d -> "ভাড়ার তারিখ $d" }
    override val floorLabel: (String) -> String = { f -> "$f তলা" }
    override val saveUnit = "ফ্ল্যাট সংরক্ষণ করুন"
    override val unitNumberLabel = "ফ্ল্যাট / ইউনিট নং *"
    override val floorFieldLabel = "তলা"
    override val buildingFieldLabel = "ভবনের নাম"
    override val layoutFieldLabel = "ধরন (যেমন: ৩ বেড • ২ বাথ)"
    override val monthlyRentLabel = "মাসিক ভাড়া (৳) *"
    override val serviceFeeLabel = "সার্ভিস চার্জ (৳)"
    override val securityDepositLabel = "অগ্রিম / ডিপোজিট (৳)"
    override val dueDayFieldLabel = "ভাড়ার দিন (১–২৮)"
    override val tenantInfoHeader = "ভাড়াটিয়ার তথ্য"
    override val tenantNameLabel = "ভাড়াটিয়ার পূর্ণ নাম"
    override val tenantPhoneLabel = "মোবাইল নং (+880...)"
    override val tenantEmailLabel = "ইমেইল"
    override val leaseStartLabel = "চুক্তি শুরু"
    override val leaseEndLabel = "চুক্তি শেষ"
    override val emergencyContactLabel = "জরুরি যোগাযোগ"
    override val unitNotesLabel = "নোট / মন্তব্য"
    override val perMonthSuffix = "/ মাস"
    override val deleteUnitConfirmTitle: (String) -> String = { u -> "$u মুছে ফেলবেন?" }
    override val deleteUnitConfirmMsg = "ফ্ল্যাটের প্রোফাইল মুছে যাবে, তবে আগের বিল ও আয়-ব্যয়ের হিসাব থেকে যাবে।"
    override val effectiveFromMonthLabel = "কার্যকর মাস"
    override val thisMonthChipLabel: (String) -> String = { m -> "এই মাস ($m)" }
    override val nextMonthChipLabel: (String) -> String = { m -> "পরের মাস ($m)" }
    override val unitEffectiveMonthHint: (String) -> String = { m ->
        "শুধু $m ও তার পরের মাসগুলোতে এই ভাড়া ও তথ্য হিসাব হবে — আগের মাসের হিসাব পরিবর্তন হবে না।"
    }
    override val profileEffectiveMonthHint: (String) -> String = { m ->
        "শুধু $m থেকে নতুন মালিক ও বাড়ির তথ্য দেখাবে — আগের মাসের PDF বিল ও হিসাব পরিবর্তন হবে না।"
    }

    override val tabOverview = "তথ্য"
    override val tabBills = "বিল"
    override val tabRepairs = "মেরামত"
    override val tabAlerts = "রিমাইন্ডার"
    override val leaseTermsTitle = "ভাড়া ও চুক্তির তথ্য"
    override val tenantDetailsTitle = "ভাড়াটিয়ার বিবরণ"
    override val monthlyRentRow = "মাসিক ভাড়া"
    override val serviceChargeRow = "সার্ভিস চার্জ"
    override val depositRow = "অগ্রিম / ডিপোজিট"
    override val dueDayRow = "ভাড়া দেওয়ার দিন"
    override val floorLayoutRow = "তলা / ধরন"
    override val leasePeriodRow = "চুক্তির মেয়াদ"
    override val fullNameRow = "পূর্ণ নাম"
    override val phoneRow = "মোবাইল নম্বর"
    override val emailRow = "ইমেইল"
    override val emergencyRow = "জরুরি যোগাযোগ"
    override val notesTitle = "নোট"
    override val dueDayOfMonthValue: (Long) -> String = { d -> "প্রতি মাসের $d তারিখ" }
    override val noBillsUnitTitle = "এখনো কোনো বিল তৈরি হয়নি"
    override val noBillsUnitDesc = "পেমেন্ট হিসাব রাখতে ও PDF ইনভয়েস বানাতে মাসিক ভাড়ার বিল তৈরি করুন।"
    override val createMonthlyBill = "মাসিক বিল তৈরি করুন"
    override val noRepairsTitle = "কোনো মেরামতের রেকর্ড নেই"
    override val noRepairsDesc = "পানি, বিদ্যুৎ বা অন্যান্য মেরামতের কাজ এখানে লিখে রাখুন।"
    override val logRepairTicket = "মেরামত রেকর্ড যোগ করুন"
    override val noRemindersUnitTitle = "এখনো কোনো রিমাইন্ডার পাঠানো হয়নি"
    override val noRemindersUnitDesc = "WhatsApp বা Imo-তে পাঠানো সব রিমাইন্ডার এখানে দেখা যাবে।"
    override val logMaintenanceTitle = "নতুন মেরামত রেকর্ড"
    override val updateTicketTitle = "মেরামত তথ্য হালনাগাদ"
    override val issueTitleLabel = "সমস্যার শিরোনাম *"
    override val descriptionLabel = "বিস্তারিত বিবরণ"
    override val priorityLabel = "অগ্রাধিকার"
    override val statusLabel = "অবস্থা"
    override val estCostLabel = "আনুমানিক খরচ (৳)"
    override val actualCostLabel = "মোট খরচ (৳)"
    override val vendorLabel = "মিস্ত্রি / ভেন্ডর"
    override val logExpenseCheckbox = "খরচটি আয়-ব্যয় খাতায় ব্যয় হিসেবে যোগ করুন"
    override val saveTicket = "সংরক্ষণ করুন"

    override val pdfBillingTitle = "PDF ভাড়ার বিল"
    override val pdfBillingSubtitle = "মাসিক ভাড়ার বিল তৈরি ও শেয়ার করুন (৳)"
    override val autoBill = "অটো-বিল"
    override val noBillsMonthTitle: (String) -> String = { m -> "$m মাসের কোনো বিল নেই" }
    override val noBillsMonthDesc = "সব ভাড়া দেওয়া ফ্ল্যাটের বিল এক সাথে তৈরি করতে অটো-বিল চাপুন অথবা + দিয়ে আলাদা বিল তৈরি করুন।"
    override val noBillsNoUnitsDesc = "প্রথমে একটি ভাড়া দেওয়া ফ্ল্যাট যোগ করুন, তারপর এখানে PDF বিল তৈরি করুন।"
    override val generateMonthlyBills = "মাসিক বিল তৈরি করুন"
    override val rentCol = "ভাড়া"
    override val chargesCol = "অন্যান্য"
    override val balanceCol = "বকেয়া"
    override val pdfBtn = "PDF"
    override val payBtn = "পরিশোধ"
    override val createBillTitle = "মাসিক ভাড়ার বিল তৈরি"
    override val rentalUnitField = "ফ্ল্যাট নির্বাচন"
    override val baseRentField = "মূল ভাড়া (৳)"
    override val utilitiesField = "বিদ্যুৎ / গ্যাস / পানি (৳)"
    override val otherChargesField = "অন্যান্য চার্জ (৳)"
    override val arrearsField = "পূর্বের বকেয়া (৳)"
    override val discountField = "ছাড় / ডিসকাউন্ট (৳)"
    override val dueDateField = "শেষ তারিখ (YYYY-MM-DD)"
    override val invoiceNotesField = "বিলের নোট"
    override val computedTotalLabel: (String) -> String = { t -> "সর্বমোট বিল: $t" }
    override val createBillBtn = "বিল তৈরি করুন"
    override val editBillTitle = "বিল এডিট করুন"
    override val saveBillBtn = "পরিবর্তন সেভ করুন"
    override val autoArrearsHint: (String) -> String = { amt -> "আগের মাসের বকেয়া স্বয়ংক্রিয়ভাবে যুক্ত: $amt" }
    override val arrearsShortTag: (String) -> String = { amt -> "পূর্বের বকেয়া: $amt" }
    override val missingArrearsBanner: (Int, String) -> String = { n, amt ->
        "${n}টি ফ্ল্যাটের আগের মাসের বকেয়া/মেয়াদোত্তীর্ণ ($amt) এখনও এই মাসের বিলে যোগ হয়নি।"
    }
    override val syncArrearsBtn = "বকেয়া যোগ করুন"
    override val applyPriorArrearsBtn: (String) -> String = { amt -> "আগের বকেয়া বসিয়ে দিন ($amt)" }
    override val priorArrearsShortSubtitle: (String, Int) -> String = { amt, n ->
        "আগের বকেয়া: $amt • $n টি মেয়াদোত্তীর্ণ"
    }
    override val vacantMonthNoBillingBanner: (String) -> String = { m ->
        "এই ফ্ল্যাটটি $m মাসে খালী অবস্থায় ছিল। খালী মাসে কোনো ভাড়া বা টাকা যোগ হবে না।"
    }
    override val vacantMonthEditNote: (String) -> String = { m ->
        "নোট: এই ফ্ল্যাটটি $m মাসে খালী অবস্থায় আছে বা চুক্তির মেয়াদের বাইরে।"
    }
    override val vacantShortTag = "খালী — বিল হবে না"
    override val clearBillToZeroBtn = "৳০ করে দিন (খালী মাস)"
    override val depositDeductedField = "ডিপোজিট থেকে কর্তন (৳)"
    override val depositHeldLabel: (String) -> String = { d -> "জমা সিকিউরিটি ডিপোজিট: $d" }
    override val moveOutDepositBanner: (String) -> String = { m ->
        "বাসা ছাড়ার মাস ($m): সিকিউরিটি ডিপোজিট থেকে ভাড়া স্বয়ংক্রিয়ভাবে কাটা হয়েছে। কম-বেশি হলে নিচে অ্যাডজাস্ট করুন।"
    }
    override val applyFullDepositBtn: (String) -> String = { d -> "ডিপোজিট কাটুন ($d)" }
    override val clearDepositBtn = "বাদ দিন"
    override val depositShortTag: (String) -> String = { amt -> "ডিপোজিট সমন্বয়: -$amt" }
    override val depositSettledPaidText = "সম্পূর্ণ বিল সিকিউরিটি ডিপোজিট থেকে পরিশোধিত"
    override val depositShortfallDueText: (String) -> String = { bal ->
        "ডিপোজিট কম পড়েছে • ভাড়াটিয়া দিবে: $bal"
    }
    override val depositRefundBalanceText: (String) -> String = { rem ->
        "ফেরতযোগ্য / অবশিষ্ট ডিপোজিট: $rem"
    }
    override val grossBeforeDepositLabel: (String) -> String = { g -> "মোট বিল (ডিপোজিটের আগে): $g" }
    override val leaseEndMoveOutHint = "বাসা ছাড়ার মাসে ডিপোজিট থেকে ভাড়া স্বয়ংক্রিয়ভাবে সমন্বয় হবে।"
    override val recordPaymentTitle: (String) -> String = { u -> "পেমেন্ট গ্রহণ • $u" }
    override val balanceDueText: (String) -> String = { b -> "বকেয়া আছে: $b" }
    override val amountReceivedLabel = "প্রাপ্ত টাকা (৳)"
    override val paymentDateLabel = "তারিখ (YYYY-MM-DD)"
    override val alsoAddToLedger = "আয়-ব্যয় খাতায় আয় হিসেবে যোগ করুন"
    override val confirmPaymentBtn = "পেমেন্ট নিশ্চিত করুন"
    override val deleteBillTitle: (String) -> String = { inv -> "$inv মুছে ফেলবেন?" }
    override val deleteBillMsg: (String) -> String = { u -> "$u এর এই বিলটি মুছে ফেলবেন? আগের আয়-ব্যয় রেকর্ড থেকে যাবে।" }

    override val financialLedgerTitle = "আয় ও ব্যয়ের হিসাব"
    override val financialLedgerSubtitle = "মাসিক আয়, খরচ ও নিট নগদ হিসাব (৳)"
    override val netOperatingIncome = "নিট আয় (আগের সেভসহ)"
    override val incomeLabel = "বাসা ভাড়া আয়"
    override val rentIncomeLabel = "বাসা ভাড়া"
    override val prevMonthSavedLabel = "আগের মাসের সেভ"
    override val thisMonthSurplusLabel = "এই মাসের (ভাড়া - খরচ)"
    override val rentAutoIncomeNote: (String) -> String = { amt -> "এই মাসে আদায়কৃত বাসা ভাড়া ($amt) স্বয়ংক্রিয়ভাবে মোট আয়ে যুক্ত হয়েছে।" }
    override val expensesLabel = "মোট খরচ"
    override val cashFlowTitle = "৬ মাসের আয়-ব্যয় চিত্র"
    override val peakLabel: (String) -> String = { p -> "সর্বোচ্চ: $p" }
    override val expenseBreakdownTitle = "খরচের খাতওয়ারি হিসাব"
    override val noExpensesMonth = "এই মাসে কোনো খরচ লেখা হয়নি।"
    override val noLedgerTitle: (String) -> String = { m -> "$m মাসে কোনো হিসাব নেই" }
    override val noLedgerDesc = "ভাড়া আদায়, বিল, মেরামত বা ভবনের অন্যান্য খরচ এখানে যুক্ত করুন।"
    override val recordTransaction = "আয় / ব্যয় যোগ করুন"
    override val editTransaction = "হিসাব সম্পাদনা"
    override val categoryField = "খাত / ক্যাটাগরি"
    override val titleField = "বিবরণ / শিরোনাম *"
    override val amountField = "টাকার পরিমাণ (৳) *"
    override val dateField = "তারিখ"
    override val linkedUnitField = "ফ্ল্যাট (ঐচ্ছিক)"
    override val generalProperty = "সাধারণ / সম্পূর্ণ ভবন"
    override val saveEntryBtn = "সংরক্ষণ করুন"
    override val deleteEntryTitle = "হিসাবটি মুছে ফেলবেন?"
    override val deleteEntryMsg: (String, String) -> String = { t, amt -> "\"$t\" ($amt) আয়-ব্যয় তালিকা থেকে মুছে ফেলবেন?" }
    override val billCycleRuleBanner: (String, String) -> String = { due, unlock -> "মাস শেষে বিল • শেষ তারিখ: $due • অটো-বিল: ২৫ তারিখের পর ($unlock)" }
    override val autoBillLockedBanner: (String) -> String = { unlock -> "অটো-জেনারেট প্রতি মাসের ২৫ তারিখের পর ($unlock থেকে) চালু হবে।" }
    override val monthlyStatementPdfBtn = "আয়-ব্যয় PDF"
    override val monthlyStatementReadyTitle: (String) -> String = { m -> "মাসিক আয়-ব্যয় হিসাব • $m" }
    override val openPrintPdfBtn = "PDF দেখুন / প্রিন্ট"
    override val shareOtherBtn = "শেয়ার / Imo"
    override val dueDateNextMonthHint: (String) -> String = { d -> "ডিফল্ট শেষ তারিখ: পরের মাসের ১০ তারিখ ($d)" }

    override val remindersTitle = "রিমাইন্ডার ও নোটিফিকেশন"
    override val remindersSubtitle = "স্বয়ংক্রিয় মাসিক WhatsApp ও Imo রিমাইন্ডার"
    override val monthlyAutoReminder = "মাসিক অটো-রিমাইন্ডার"
    override val paused = "বন্ধ আছে"
    override val scheduleDayText: (Long, String) -> String = { d, t -> "প্রতি মাসের $d তারিখ, $t" }
    override val dayShortLabel = "দিন (১–২৮)"
    override val bothLabel = "উভয়"
    override val templatesBtn = "টেমপ্লেট"
    override val saveScheduleBtn = "শিডিউল সেভ করুন"
    override val dispatchQueueTitle: (String) -> String = { m -> "পাঠানোর তালিকা • $m" }
    override val allCaughtUpTitle = "সব বিল পরিশোধিত"
    override val allCaughtUpDesc = "এই মাসে রিমাইন্ডার পাঠানোর মতো কোনো বকেয়া নেই।"
    override val whatsAppBtn = "WhatsApp"
    override val imoBtn = "Imo"
    override val dueChip = "বকেয়া"
    override val recentHistoryTitle = "সাম্প্রতিক পাঠানো রিমাইন্ডার"
    override val noHistoryHint = "WhatsApp ও Imo-তে পাঠানো মেসেজগুলো এখানে সংরক্ষিত থাকে।"
    override val clearAllHistoryBtn = "সব মুছুন"
    override val clearAllHistoryTitle = "সব ইতিহাস মুছে ফেলবেন?"
    override val clearAllHistoryDesc = "পাঠানো রিমাইন্ডারের সকল ইতিহাস স্থায়ীভাবে মুছে যাবে। এটি আর ফিরিয়ে আনা যাবে না।"
    override val clearAllHistoryConfirmBtn = "সব মুছুন"
    override val allHistoryClearedMsg = "সকল ইতিহাস মুছে ফেলা হয়েছে।"
    override val templatesModalTitle = "মেসেজ টেমপ্লেট"
    override val templatePlaceholdersHint = "কোড: {tenantName}, {unitNumber}, {propertyName}, {month}, {amount}, {dueDate}"
    override val tplDueLabel = "মাসিক ভাড়ার রিমাইন্ডার"
    override val tplOverdueLabel = "বকেয়া নোটিশ"
    override val tplReceiptLabel = "পেমেন্ট রসিদ"
    override val saveTemplatesBtn = "টেমপ্লেট সেভ করুন"
    override val propertyNameLabel = "ভবন / বাড়ির নাম"
    override val ownerManagerLabel = "মালিক / ম্যানেজার"
    override val currencyLabel = "মুদ্রার চিহ্ন"
    override val contactPhoneLabel = "যোগাযোগের মোবাইল"
    override val contactEmailLabel = "ইমেইল"
    override val propertyAddressLabel = "বাড়ির ঠিকানা"
    override val paymentInstructionsLabel = "বিকাশ / নগদ / ব্যাংক তথ্য (PDF বিলে দেখাবে)"

    override val sharedAccessTitle = "শেয়ার্ড এক্সেস ও ম্যানেজার"
    override val sharedAccessBtn = "শেয়ার্ড এক্সেস"
    override val sharedAccessHint = "পরিবারের সদস্য বা ম্যানেজারের Gmail যোগ করুন, যাতে তারা নিজের Google অ্যাকাউন্ট দিয়ে লগইন করেই কাজী ভিলার হিসাব দেখতে ও পরিচালনা করতে পারেন।"
    override val sharedWorkspacesHeader = "আপনার সাথে শেয়ার করা হিসাব"
    override val ownWorkspaceTitle = "আমার নিজের অ্যাকাউন্ট"
    override val switchWorkspaceBtn = "খুলুন"
    override val activeWorkspaceBadge = "চালু"
    override val sharedMembersHeader = "যাদের এক্সেস দেওয়া আছে"
    override val addMemberEmailLabel = "পরিবার / ম্যানেজারের Gmail"
    override val addMemberBtn = "এক্সেস দিন"
    override val noSharedMembersHint = "বর্তমানে শুধু আপনিই আপনার হিসাব দেখতে পারেন। শেয়ার করতে উপরে Gmail যোগ করুন।"
    override val revokeAccessBtn = "বাতিল"
    override val leaveWorkspaceBtn = "ছেড়ে দিন"
    override val sharedModeBanner: (String) -> String = { name -> "শেয়ার্ড হিসাব: $name" }
    override val switchToMineBtn = "বদলান"
    override val inviteRoleLabel = "এক্সেসের ধরন"
    override val roleViewer = "শুধু দেখা"
    override val roleManager = "এডিট ও অ্যাড"
    override val roleViewerDesc = "সব দেখতে পারবে, অ্যাড বা এডিট করতে পারবে না"
    override val roleManagerDesc = "অ্যাড, এডিট, পেমেন্ট ও ডিলিট সব করতে পারবে"
    override val viewOnlyBanner = "শুধু দেখার অনুমতি (View Only): সব তথ্য দেখা যাবে, তবে এডিট বা অ্যাড করা যাবে না।"
    override val viewOnlySettingsHint = "শুধু দেখার অনুমতিতে বাড়ির তথ্য পরিবর্তন করা যাবে না। ভাষা ও অ্যাপ আপডেট ব্যবহার করতে পারবেন।"
    override val viewOnlyBlockedMsg = "শুধু দেখার অনুমতি (View Only): এডিট বা অ্যাড করা যাবে না।"
    override val sharedModeRoleBanner: (String, String) -> String = { name, role -> "শেয়ার্ড: $name • $role" }

    override val agreementsTitle = "বাড়ি ভাড়ার চুক্তিপত্র"
    override val agreementsSubtitle = "বাংলা ও ইংরেজি চুক্তি, ডিজিটাল স্বাক্ষর ও NID সংযুক্তি"
    override val newAgreementBtn = "নতুন চুক্তি"
    override val editAgreementTitle = "চুক্তিপত্র সম্পাদনা"
    override val noAgreementsTitle = "এখনো কোনো চুক্তিপত্র তৈরি হয়নি"
    override val noAgreementsDesc = "বাংলা বা ইংরেজিতে ফ্ল্যাট ভাড়ার চুক্তি তৈরি করুন, ফর্মে স্বাক্ষর নিন এবং NID কার্ডের উভয় দিক আপলোড করুন।"
    override val agreementLangLabel = "চুক্তিপত্রের ভাষা"
    override val statusSigned = "স্বাক্ষরিত"
    override val statusDraft = "খসড়া"
    override val signedCountLabel: (Int) -> String = { n -> "$n/২ স্বাক্ষরিত" }
    override val nidAttachedLabel = "NID যুক্ত"
    override val nidMissingLabel = "NID বাকি"
    override val viewAgreementBtn = "দেখুন / PDF"
    override val signAndEditBtn = "স্বাক্ষর / এডিট"
    override val firstPartyHeader = "১ম পক্ষ (বাড়িওয়ালা / মালিক)"
    override val secondPartyHeader = "২য় পক্ষ (ভাড়াটিয়া)"
    override val agreementTermsHeader = "ভাড়া ও চুক্তির শর্তাবলি"
    override val landlordFatherLabel = "মালিকের পিতা / স্বামী"
    override val landlordNidLabel = "মালিকের NID নং"
    override val tenantFatherLabel = "ভাড়াটিয়ার পিতা / স্বামী"
    override val tenantNidLabel = "ভাড়াটিয়ার NID নং"
    override val tenantOccupationLabel = "পেশা / কর্মস্থল"
    override val tenantPermAddressLabel = "ভাড়াটিয়ার স্থায়ী ঠিকানা"
    override val agreementDateLabel = "চুক্তির তারিখ"
    override val startDateLabel = "শুরুর তারিখ"
    override val endDateLabel = "শেষ তারিখ"
    override val durationMonthsLabel = "মেয়াদ (মাস)"
    override val noticeDaysLabel = "নোটিশ সময় (দিন)"
    override val witness1Label = "সাক্ষী ১ (নাম ও মোবাইল)"
    override val witness2Label = "সাক্ষী ২ (নাম ও মোবাইল)"
    override val customTermsLabel = "অতিরিক্ত শর্ত (ঐচ্ছিক)"
    override val nidUploadHeader = "ভাড়াটিয়ার NID কার্ড আপলোড (সামনে ও পেছনে)"
    override val nidFrontBtn = "NID সামনের অংশ"
    override val nidBackBtn = "NID পেছনের অংশ"
    override val changePhotoBtn = "বদলান"
    override val signaturesHeader = "ডিজিটাল স্বাক্ষর (ফর্মে স্বাক্ষর করুন)"
    override val signLandlordBtn = "বাড়িওয়ালার স্বাক্ষর"
    override val signTenantBtn = "ভাড়াটিয়ার স্বাক্ষর"
    override val reSignBtn = "আবার স্বাক্ষর"
    override val signPadTitle = "বক্সের ভেতরে স্বাক্ষর করুন"
    override val signPadHint = "আঙুল দিয়ে স্পষ্টভাবে স্বাক্ষর আঁকুন"
    override val clearSignBtn = "মুছুন"
    override val applySignBtn = "স্বাক্ষর সংরক্ষণ"
    override val saveAgreementBtn = "চুক্তিপত্র সংরক্ষণ করুন"
    override val exportAgreementPdfBtn = "PDF ডাউনলোড / প্রিন্ট"
    override val deleteAgreementTitle: (String) -> String = { u -> "$u এর চুক্তি মুছে ফেলবেন?" }
    override val deleteAgreementMsg = "চুক্তিপত্র, স্বাক্ষর এবং সংযুক্ত NID কার্ডের কপি স্থায়ীভাবে মুছে যাবে।"
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.BANGLA }
val LocalAppStrings = staticCompositionLocalOf<AppStrings> { BanglaStrings }
val LocalSetAppLanguage = staticCompositionLocalOf<(AppLanguage) -> Unit> { {} }

@Composable
fun appStrings(): AppStrings = LocalAppStrings.current

package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LandlordProfile
import com.example.data.RentRepository
import com.example.data.RentalUnit
import com.example.notifications.ReminderScheduler
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.screens.AgreementsScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.FinancesScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PropertySettingsSheet
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SharedAccessSheet
import com.example.ui.screens.UnitDetailScreen
import com.example.ui.screens.UnitFormSheet
import com.example.ui.screens.UnitsScreen
import com.example.ui.theme.RentLedgerTheme
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.BanglaStrings
import com.example.util.EnglishStrings
import com.example.util.LanguagePreferences
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import com.example.util.FormatUtils
import com.example.util.LocalSetAppLanguage
import com.example.util.UnavailableReason
import com.example.util.UpdateCheckResult
import com.example.util.UpdatePreferences
import com.example.util.WorkspacePreferences
import com.example.util.appStrings
import kotlinx.coroutines.launch
import com.example.viewmodel.RentViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderScheduler.ensureChannel(this)
        setContent {
            var appLanguage by remember { mutableStateOf(LanguagePreferences.load(this)) }
            val strings = if (appLanguage == AppLanguage.BANGLA) BanglaStrings else EnglishStrings
            CompositionLocalProvider(
                LocalAppLanguage provides appLanguage,
                LocalAppStrings provides strings,
                LocalSetAppLanguage provides { next ->
                    appLanguage = next
                    LanguagePreferences.save(this, next)
                },
            ) {
                RentLedgerTheme {
                    RentLedgerApp()
                }
            }
        }
    }
}

private enum class AppTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    OVERVIEW(Icons.Rounded.Home, Icons.Outlined.Home, "nav_overview"),
    UNITS(Icons.Rounded.Apartment, Icons.Outlined.Apartment, "nav_units"),
    FINANCES(Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_finances"),
    BILLS(Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_bills"),
    AGREEMENTS(Icons.Rounded.Description, Icons.Outlined.Description, "nav_agreements"),
    REMINDERS(Icons.Rounded.NotificationsActive, Icons.Outlined.Notifications, "nav_reminders"),
}

private fun AppTab.label(s: AppStrings): String = when (this) {
    AppTab.OVERVIEW -> s.navOverview
    AppTab.UNITS -> s.navUnits
    AppTab.FINANCES -> s.navFinances
    AppTab.BILLS -> s.navBills
    AppTab.AGREEMENTS -> s.navAgreements
    AppTab.REMINDERS -> s.navAlerts
}

@Composable
private fun RentLedgerApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = LocalAppLanguage.current == AppLanguage.BANGLA
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val found = AppUpdateChecker.checkForUpdate()
        if (found != null && found.tagName != UpdatePreferences.getDismissedTag(context)) {
            pendingUpdate = found
        }
    }

    val runManualUpdateCheck: () -> Unit = {
        if (!isCheckingUpdate) {
            isCheckingUpdate = true
            Toast.makeText(
                context,
                if (isBangla) "আপডেট চেক করা হচ্ছে..." else "Checking for updates...",
                Toast.LENGTH_SHORT,
            ).show()
            scope.launch {
                try {
                    when (val result = AppUpdateChecker.checkForUpdateResult()) {
                        is UpdateCheckResult.Available -> {
                            pendingUpdate = result.info
                        }

                        is UpdateCheckResult.UpToDate -> {
                            Toast.makeText(
                                context,
                                if (isBangla) {
                                    "আপনার অ্যাপটি সর্বশেষ ভার্সনে আছে (v${BuildConfig.VERSION_NAME})"
                                } else {
                                    "You are on the latest version (v${BuildConfig.VERSION_NAME})"
                                },
                                Toast.LENGTH_SHORT,
                            ).show()
                        }

                        is UpdateCheckResult.Unavailable -> {
                            val codeSuffix = result.httpCode?.let { " (HTTP $it)" }.orEmpty()
                            val msg = when (result.reason) {
                                UnavailableReason.NOT_FOUND -> if (isBangla) {
                                    "আপডেট রিপোজিটরি বা রিলিজ পাওয়া যায়নি$codeSuffix। রিপোটি Public আছে এবং GitHub Release তৈরি হয়েছে কিনা দেখুন।"
                                } else {
                                    "Update repo or release not found$codeSuffix. Ensure the repo is public and has a published release."
                                }

                                UnavailableReason.RATE_LIMITED -> if (isBangla) {
                                    "GitHub সার্ভার লিমিট শেষ$codeSuffix। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                                } else {
                                    "GitHub API rate limit reached$codeSuffix. Please try again later."
                                }

                                UnavailableReason.NO_RELEASE -> if (isBangla) {
                                    "এখনও কোনো রিলিজ APK প্রকাশ করা হয়নি।"
                                } else {
                                    "No release APK has been published yet."
                                }

                                UnavailableReason.INVALID_CONFIG -> if (isBangla) {
                                    "আপডেট রিপোজিটরি কনফিগারেশন সঠিক নয়।"
                                } else {
                                    "Update repository configuration is invalid."
                                }

                                UnavailableReason.NETWORK -> if (isBangla) {
                                    "এই মুহূর্তে আপডেট চেক করা যাচ্ছে না$codeSuffix। ইন্টারনেট সংযোগ যাচাই করুন।"
                                } else {
                                    "Could not check for updates right now$codeSuffix. Please check your connection."
                                }
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                } finally {
                    isCheckingUpdate = false
                }
            }
        }
    }

    pendingUpdate?.let { info ->
        UpdateAvailableDialog(
            updateInfo = info,
            onDownload = {
                AppUpdateChecker.openUpdateDownload(context, info.downloadUrl)
                pendingUpdate = null
            },
            onLater = { pendingUpdate = null },
            onSkipVersion = {
                UpdatePreferences.setDismissedTag(context, info.tagName)
                pendingUpdate = null
            },
        )
    }

    val isFirebaseReady = remember(context) {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    }
    if (!isFirebaseReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStatePanel(
                icon = Icons.Rounded.NotificationsActive,
                title = if (isBangla) "Firebase কনফিগারেশন পাওয়া যায়নি" else "Firebase Configuration Missing",
                message = if (isBangla) {
                    "এই APK বিল্ডে google-services.json যুক্ত ছিল না। GitHub রিপোজিটরির Settings → Secrets → Actions-এ GOOGLE_SERVICES_JSON সেট করে অথবা app/ ফোল্ডারে google-services.json দিয়ে নতুন APK বিল্ড করুন।"
                } else {
                    "This APK was built without google-services.json. Add GOOGLE_SERVICES_JSON to GitHub Secrets (or place app/google-services.json) and rebuild the APK."
                },
            )
        }
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                displayName = user.displayName,
                email = user.email,
                onSignedOut = { currentUser = null },
                onCheckForUpdate = runManualUpdateCheck,
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    displayName: String?,
    email: String?,
    onSignedOut: () -> Unit,
    onCheckForUpdate: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RentViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RentViewModel(
                    repository = RentRepository(db),
                    signedInUserId = currentUserId,
                    displayName = displayName,
                    email = email,
                    savedWorkspaceId = WorkspacePreferences.load(app, currentUserId),
                    onWorkspacePersisted = { wsId -> WorkspacePreferences.save(app, currentUserId, wsId) },
                )
            }
        },
    )

    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val unitsUi by viewModel.unitsState.collectAsStateWithLifecycle()
    val billsUi by viewModel.billsState.collectAsStateWithLifecycle()
    val txUi by viewModel.transactionsState.collectAsStateWithLifecycle()
    val mntUi by viewModel.maintenanceState.collectAsStateWithLifecycle()
    val remUi by viewModel.remindersState.collectAsStateWithLifecycle()
    val agreementsUi by viewModel.agreementsState.collectAsStateWithLifecycle()
    val summary by viewModel.summaryState.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val activeWorkspaceId by viewModel.activeWorkspaceId.collectAsStateWithLifecycle()
    val isViewingOwnWorkspace by viewModel.isViewingOwnWorkspace.collectAsStateWithLifecycle()
    val canEditWorkspace by viewModel.canEditWorkspace.collectAsStateWithLifecycle()
    val ownedInvites by viewModel.ownedInvitesState.collectAsStateWithLifecycle()
    val sharedWorkspaces by viewModel.sharedWorkspacesState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var activeTab by remember { mutableStateOf(AppTab.OVERVIEW) }
    var selectedUnitId by remember { mutableStateOf<String?>(null) }
    var showAddUnitSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSharedAccessSheet by remember { mutableStateOf(false) }

    val profile = (profileUi as? UiState.Success)?.data ?: LandlordProfile(userId = activeWorkspaceId)
    val units = (unitsUi as? UiState.Success)?.data.orEmpty()
    val bills = (billsUi as? UiState.Success)?.data.orEmpty()
    val transactions = (txUi as? UiState.Success)?.data.orEmpty()
    val maintenance = (mntUi as? UiState.Success)?.data.orEmpty()
    val reminders = (remUi as? UiState.Success)?.data.orEmpty()
    val agreements = (agreementsUi as? UiState.Success)?.data.orEmpty()

    // Full-screen Unit Profile Detail overlay
    val selectedUnit = selectedUnitId?.let { id -> units.firstOrNull { it.id == id } }
    if (selectedUnit != null) {
        val resolvedForLog = FormatUtils.resolveUnitForMonth(selectedUnit, selectedMonth)
        UnitDetailScreen(
            unit = selectedUnit,
            profile = profile,
            bills = bills,
            maintenance = maintenance,
            reminders = reminders,
            selectedMonth = selectedMonth,
            canEdit = canEditWorkspace,
            onBack = { selectedUnitId = null },
            onSaveUnit = { updated, effMonth, done -> viewModel.saveUnit(updated, effMonth) { done() } },
            onDeleteUnit = { unitId, done -> viewModel.deleteUnit(unitId, done) },
            onSaveBill = { bill, done -> viewModel.saveBill(bill) { done() } },
            onMarkBillPaid = { bill, amt, date, method, ledger, done ->
                viewModel.markBillPaid(bill, amt, date, method, ledger, done)
            },
            onSaveMaintenance = { ticket, logExp, done ->
                viewModel.saveMaintenance(ticket, logExp, done)
            },
            onDeleteMaintenance = { viewModel.deleteMaintenance(it) },
            onLogReminder = { channel, type, body ->
                viewModel.logReminderSent(
                    unitId = selectedUnit.id,
                    unitNumber = selectedUnit.unitNumber,
                    tenantName = resolvedForLog.tenantName.ifBlank { "Tenant" },
                    tenantPhone = resolvedForLog.tenantPhone,
                    billingMonth = selectedMonth,
                    channel = channel,
                    type = type,
                    messageBody = body,
                )
            },
        )
        return
    }

    val loadingInitial = profileUi is UiState.Loading && unitsUi is UiState.Loading
    val fatalError = (unitsUi as? UiState.Error)?.message ?: (billsUi as? UiState.Error)?.message

    val s = appStrings()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val label = tab.label(s)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding(),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val label = tab.label(s)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        loadingInitial -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }

                        fatalError != null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.NotificationsActive,
                                    title = s.loadingErrorTitle,
                                    message = fatalError,
                                )
                            }
                        }

                        else -> {
                            when (activeTab) {
                                AppTab.OVERVIEW -> OverviewScreen(
                                    profile = profile,
                                    summary = summary,
                                    bills = bills,
                                    maintenance = maintenance,
                                    onPreviousMonth = { viewModel.shiftSelectedMonth(-1) },
                                    onNextMonth = { viewModel.shiftSelectedMonth(1) },
                                    onNavigateToUnits = { activeTab = AppTab.UNITS },
                                    onNavigateToBills = { activeTab = AppTab.BILLS },
                                    onNavigateToFinances = { activeTab = AppTab.FINANCES },
                                    onNavigateToReminders = { activeTab = AppTab.REMINDERS },
                                    onOpenUnitDetail = { id -> selectedUnitId = id },
                                    onAddUnitClick = { showAddUnitSheet = true },
                                    onOpenSettings = { showSettingsSheet = true },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope, onSignedOut)
                                    },
                                    isViewingOwnWorkspace = isViewingOwnWorkspace,
                                    canEdit = canEditWorkspace,
                                    onOpenSharedAccess = { showSharedAccessSheet = true },
                                )

                                AppTab.UNITS -> UnitsScreen(
                                    units = units,
                                    profile = profile,
                                    selectedMonth = selectedMonth,
                                    canEdit = canEditWorkspace,
                                    onPreviousMonth = { viewModel.shiftSelectedMonth(-1) },
                                    onNextMonth = { viewModel.shiftSelectedMonth(1) },
                                    onUnitClick = { id -> selectedUnitId = id },
                                    onSaveUnit = { unit, effMonth, done -> viewModel.saveUnit(unit, effMonth) { done() } },
                                    onLogReminder = { unit, channel, type, body ->
                                        viewModel.logReminderSent(
                                            unitId = unit.id,
                                            unitNumber = unit.unitNumber,
                                            tenantName = unit.tenantName.ifBlank { "Tenant" },
                                            tenantPhone = unit.tenantPhone,
                                            billingMonth = selectedMonth,
                                            channel = channel,
                                            type = type,
                                            messageBody = body,
                                        )
                                    },
                                )

                                AppTab.FINANCES -> FinancesScreen(
                                    profile = profile,
                                    summary = summary,
                                    transactions = transactions,
                                    bills = bills,
                                    units = units,
                                    canEdit = canEditWorkspace,
                                    onPreviousMonth = { viewModel.shiftSelectedMonth(-1) },
                                    onNextMonth = { viewModel.shiftSelectedMonth(1) },
                                    onSaveTransaction = { tx, done -> viewModel.saveTransaction(tx, done) },
                                    onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                )

                                AppTab.BILLS -> BillsScreen(
                                    monthKey = selectedMonth,
                                    units = units,
                                    bills = bills,
                                    profile = profile,
                                    canEdit = canEditWorkspace,
                                    onPreviousMonth = { viewModel.shiftSelectedMonth(-1) },
                                    onNextMonth = { viewModel.shiftSelectedMonth(1) },
                                    onGenerateMonthlyBills = {
                                        viewModel.generateMonthlyBills(selectedMonth, units, bills)
                                    },
                                    onSyncPreviousArrears = {
                                        viewModel.syncPreviousArrearsForMonth(selectedMonth, bills)
                                    },
                                    onSaveBill = { bill, done -> viewModel.saveBill(bill) { done() } },
                                    onMarkBillPaid = { bill, amt, date, method, ledger, done ->
                                        viewModel.markBillPaid(bill, amt, date, method, ledger, done)
                                    },
                                    onDeleteBill = { viewModel.deleteBill(it) },
                                    onLogReminder = { bill, channel, type, body ->
                                        viewModel.logReminderSent(
                                            unitId = bill.unitId,
                                            unitNumber = bill.unitNumber,
                                            tenantName = bill.tenantName,
                                            tenantPhone = bill.tenantPhone,
                                            billingMonth = bill.billingMonth,
                                            channel = channel,
                                            type = type,
                                            messageBody = body,
                                        )
                                    },
                                )

                                AppTab.AGREEMENTS -> AgreementsScreen(
                                    agreements = agreements,
                                    units = units,
                                    profile = profile,
                                    isBusy = isBusy,
                                    canEdit = canEditWorkspace,
                                    onSaveAgreement = { agr, done -> viewModel.saveAgreement(agr) { done() } },
                                    onDeleteAgreement = { viewModel.deleteAgreement(it) },
                                )

                                AppTab.REMINDERS -> RemindersScreen(
                                    profile = profile,
                                    monthKey = selectedMonth,
                                    units = units,
                                    bills = bills,
                                    reminders = reminders,
                                    canEdit = canEditWorkspace,
                                    onSaveProfile = { updated, done -> viewModel.saveProfile(updated, selectedMonth) { done() } },
                                    onLogReminder = { uId, uNum, tName, tPhone, mKey, ch, type, body ->
                                        viewModel.logReminderSent(uId, uNum, tName, tPhone, mKey, ch, type, body)
                                    },
                                    onDeleteLog = { viewModel.deleteReminderLog(it) },
                                    onDeleteAllLogs = { viewModel.deleteAllReminderLogs() },
                                    onOpenSettings = { showSettingsSheet = true },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddUnitSheet && canEditWorkspace) {
        val resolvedProfileForAdd = FormatUtils.resolveProfileForMonth(profile, selectedMonth)
        UnitFormSheet(
            initialUnit = RentalUnit(buildingName = resolvedProfileForAdd.propertyName),
            initialEffectiveMonth = selectedMonth,
            onDismiss = { showAddUnitSheet = false },
            onSave = { unit, effMonth -> viewModel.saveUnit(unit, effMonth) { showAddUnitSheet = false } },
        )
    }

    if (showSettingsSheet) {
        PropertySettingsSheet(
            profile = profile,
            initialEffectiveMonth = selectedMonth,
            canEdit = canEditWorkspace,
            onDismiss = { showSettingsSheet = false },
            onSave = { updated, effMonth -> viewModel.saveProfile(updated, effMonth) { showSettingsSheet = false } },
            sharedMemberCount = ownedInvites.size,
            onOpenSharedAccess = {
                showSettingsSheet = false
                showSharedAccessSheet = true
            },
            onCheckForUpdate = onCheckForUpdate,
        )
    }

    if (showSharedAccessSheet) {
        SharedAccessSheet(
            signedInUserId = currentUserId,
            signedInEmail = email,
            activeWorkspaceId = activeWorkspaceId,
            propertyName = profile.propertyName.ifBlank { "Kazi Villa" },
            ownedInvites = ownedInvites,
            sharedWorkspaces = sharedWorkspaces,
            isBusy = isBusy,
            onDismiss = { showSharedAccessSheet = false },
            onSelectWorkspace = { wsId -> viewModel.selectWorkspace(wsId) },
            onGrantAccess = { memberEmail, role, onDone ->
                viewModel.inviteSharedMember(
                    memberEmail = memberEmail,
                    ownerName = profile.propertyName.ifBlank { displayName ?: "Kazi Villa" },
                    role = role,
                    onSuccess = onDone,
                )
            },
            onUpdateRole = { invite, newRole ->
                viewModel.updateSharedMemberRole(
                    invite = invite,
                    ownerName = profile.propertyName.ifBlank { displayName ?: "Kazi Villa" },
                    newRole = newRole,
                )
            },
            onRevokeInvite = { invite -> viewModel.revokeSharedMember(invite) },
        )
    }
}

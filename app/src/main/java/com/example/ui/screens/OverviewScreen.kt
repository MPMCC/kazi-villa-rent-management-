package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddHome
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BillStatus
import com.example.data.LandlordProfile
import com.example.data.MaintenanceRecord
import com.example.data.MaintenanceStatus
import com.example.data.RentBill
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KpiCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.Tone
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldAccent
import com.example.util.FormatUtils
import com.example.util.appStrings
import com.example.viewmodel.DashboardSummary

@Composable
fun OverviewScreen(
    profile: LandlordProfile,
    summary: DashboardSummary,
    bills: List<RentBill>,
    maintenance: List<MaintenanceRecord>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onNavigateToUnits: () -> Unit,
    onNavigateToBills: () -> Unit,
    onNavigateToFinances: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onOpenUnitDetail: (String) -> Unit,
    onAddUnitClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
    isViewingOwnWorkspace: Boolean = true,
    canEdit: Boolean = true,
    onOpenSharedAccess: () -> Unit = {},
) {
    val s = appStrings()
    val monthProfile = FormatUtils.resolveProfileForMonth(profile, summary.monthKey)
    val currency = monthProfile.currencySymbol.ifBlank { "৳" }
    val pendingBills = bills
        .filter { it.billingMonth == summary.monthKey && it.statusEnum != BillStatus.PAID }
        .sortedBy { it.dueDate }
        .take(4)
    val openTickets = maintenance
        .filter { it.statusEnum != MaintenanceStatus.RESOLVED }
        .take(3)

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_kazi_villa_login)
    } else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Editorial Hero Header Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(208.dp)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_kazi_villa_login,
                    contentDescription = "কাজী ভিলা — কাজী বশির আহমেদ",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(horizontalBias = 0f, verticalBias = 0.52f),
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    EmeraldDeep.copy(alpha = 0.86f),
                                    EmeraldDeep.copy(alpha = 0.42f),
                                    Color.Black.copy(alpha = 0.16f),
                                )
                            )
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.34f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.30f),
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.portfolioOverview,
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = monthProfile.propertyName.ifBlank { "Kazi Villa" },
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row {
                            IconButton(
                                onClick = onOpenSharedAccess,
                                modifier = Modifier.testTag("overview_shared_access_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = s.sharedAccessBtn,
                                    tint = Color.White,
                                )
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("overview_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Property settings",
                                    tint = Color.White,
                                )
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("overview_sign_out_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Sign out",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.18f),
                            ) {
                                Text(
                                    text = "${summary.occupiedUnits}/${summary.totalUnits} ${s.occupiedSuffix}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            if (summary.overdueCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFB42318),
                                ) {
                                    Text(
                                        text = "${summary.overdueCount} ${s.overdueSuffix}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                        LanguageTogglePill(onDark = true)
                    }
                }
            }
        }

        // Shared mode / View-Only banner when viewing a shared workspace
        if (!isViewingOwnWorkspace || !canEdit) {
            item {
                val propTitle = monthProfile.propertyName.ifBlank { "Kazi Villa" }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (!canEdit) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        1.dp,
                        if (!canEdit) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overview_access_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (!canEdit) Icons.Rounded.Visibility else Icons.Rounded.Group,
                            contentDescription = null,
                            tint = if (!canEdit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.sharedModeRoleBanner(propTitle, if (canEdit) s.roleManager else s.roleViewer),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (!canEdit) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!canEdit) {
                                Text(
                                    text = s.viewOnlyBanner,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                        TextButton(
                            onClick = onOpenSharedAccess,
                            modifier = Modifier.testTag("overview_switch_workspace_button"),
                        ) {
                            Text(s.switchToMineBtn)
                        }
                    }
                }
            }
        }

        // Month selector
        item {
            MonthSelectorBar(
                monthKey = summary.monthKey,
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
            )
        }

        // First-run empty state
        if (summary.totalUnits == 0) {
            item {
                EmptyStatePanel(
                    drawableRes = R.drawable.img_empty_units,
                    title = s.emptyFirstUnitTitle,
                    message = s.emptyFirstUnitDesc,
                    actionLabel = if (canEdit) s.addFirstUnit else null,
                    onAction = if (canEdit) onAddUnitClick else null,
                    actionTag = "overview_add_first_unit_button",
                )
            }
        }

        // Collection Progress card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.rentCollectionProgress,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = s.billedText(
                                    FormatUtils.currency(summary.collectedRent, currency),
                                    FormatUtils.currency(summary.expectedRent, currency),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${(summary.collectionRate * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { summary.collectionRate },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        label = s.collectedRent,
                        value = FormatUtils.currency(summary.collectedRent, currency),
                        subtitle = FormatUtils.monthShortLabel(summary.monthKey),
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        label = s.pendingDue,
                        value = FormatUtils.currency(summary.pendingRent + summary.previousArrearsPending, currency),
                        subtitle = if (summary.previousArrearsPending > 0.0) {
                            s.priorArrearsShortSubtitle(
                                FormatUtils.currency(summary.previousArrearsPending, currency),
                                summary.overdueCount,
                            )
                        } else {
                            s.overdueCountText(summary.overdueCount)
                        },
                        icon = Icons.Rounded.PendingActions,
                        tint = MaterialTheme.colorScheme.secondary,
                        containerTint = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        label = s.netCashFlow,
                        value = FormatUtils.currency(summary.netOperatingIncome, currency),
                        subtitle = if (summary.previousMonthSavings > 0.0) {
                            s.prevSavedAndExpenseShort(
                                FormatUtils.currency(summary.previousMonthSavings, currency),
                                FormatUtils.currency(summary.monthExpense, currency),
                            )
                        } else {
                            s.expenseShort(FormatUtils.currency(summary.monthExpense, currency))
                        },
                        icon = Icons.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        label = s.maintenance,
                        value = "${summary.openMaintenanceCount}",
                        subtitle = s.openRequests,
                        icon = Icons.Rounded.Build,
                        tint = MaterialTheme.colorScheme.secondary,
                        containerTint = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Quick actions grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (canEdit) {
                    QuickActionTile(
                        icon = Icons.Rounded.AddHome,
                        label = s.quickAddUnit,
                        onClick = onAddUnitClick,
                        tag = "quick_add_unit",
                        modifier = Modifier.weight(1f),
                    )
                }
                QuickActionTile(
                    icon = Icons.Rounded.ReceiptLong,
                    label = s.quickPdfBills,
                    onClick = onNavigateToBills,
                    tag = "quick_pdf_bills",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    label = s.quickLedger,
                    onClick = onNavigateToFinances,
                    tag = "quick_ledger",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Rounded.NotificationsActive,
                    label = s.quickAlerts,
                    onClick = onNavigateToReminders,
                    tag = "quick_alerts",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Unpaid bills preview
        if (pendingBills.isNotEmpty()) {
            item {
                SectionHeader(
                    title = s.dueAndOverdueBills,
                    actionText = s.viewAll,
                    onAction = onNavigateToBills,
                )
            }
            items(pendingBills, key = { "ov_bill_${it.id}" }) { bill ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenUnitDetail(bill.unitId) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${bill.unitNumber} • ${bill.tenantName}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = s.dueLabel(bill.dueDate),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FormatUtils.currency(bill.balanceDue, currency),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(2.dp))
                            val overdue = bill.statusEnum == BillStatus.OVERDUE || bill.dueDate < FormatUtils.todayIso()
                            val badgeLabel = when {
                                overdue -> s.statusOverdue
                                bill.statusEnum == BillStatus.PAID -> s.statusPaid
                                bill.statusEnum == BillStatus.PARTIAL -> s.statusPartial
                                else -> s.statusPending
                            }
                            StatusBadge(
                                text = badgeLabel,
                                tone = if (overdue) Tone.OVERDUE else Tone.PENDING,
                            )
                        }
                    }
                }
            }
        }

        // Open maintenance preview
        if (openTickets.isNotEmpty()) {
            item {
                SectionHeader(
                    title = s.activeMaintenance,
                    actionText = s.navUnits,
                    onAction = onNavigateToUnits,
                )
            }
            items(openTickets, key = { "ov_mnt_${it.id}" }) { ticket ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenUnitDetail(ticket.unitId) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ticket.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${ticket.unitNumber} • ${s.reportedLabel(ticket.reportedDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val prioLabel = when (ticket.priorityEnum.name) {
                            "URGENT" -> s.priorityUrgent
                            "HIGH" -> s.priorityHigh
                            "LOW" -> s.priorityLow
                            else -> s.priorityMedium
                        }
                        StatusBadge(
                            text = prioLabel,
                            tone = if (ticket.priorityEnum.name in listOf("HIGH", "URGENT")) Tone.OVERDUE else Tone.PENDING,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(onClick = onAction) {
            Text(actionText)
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

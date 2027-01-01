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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LandlordProfile
import com.example.data.LogChannel
import com.example.data.ReminderType
import com.example.data.RentalUnit
import com.example.data.UnitOccupancyStatus
import com.example.notifications.MessagingDispatcher
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.Tone
import com.example.ui.theme.ImoBlue
import com.example.ui.theme.WhatsAppGreen
import com.example.util.FormatUtils
import com.example.util.appStrings

@Composable
fun UnitsScreen(
    units: List<RentalUnit>,
    profile: LandlordProfile,
    selectedMonth: String,
    canEdit: Boolean = true,
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onUnitClick: (String) -> Unit,
    onSaveUnit: (RentalUnit, String, () -> Unit) -> Unit,
    onLogReminder: (RentalUnit, LogChannel, ReminderType, String) -> Unit,
) {
    val context = LocalContext.current
    val s = appStrings()
    val monthProfile = remember(profile, selectedMonth) { FormatUtils.resolveProfileForMonth(profile, selectedMonth) }
    val monthUnits = remember(units, selectedMonth) { units.map { FormatUtils.resolveUnitForMonth(it, selectedMonth) } }
    val currency = monthProfile.currencySymbol.ifBlank { "৳" }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredUnits = remember(monthUnits, selectedMonth, searchQuery, statusFilter) {
        monthUnits.filter { unit ->
            val occ = FormatUtils.isUnitOccupiedInMonth(unit, selectedMonth)
            val matchesFilter = when (statusFilter) {
                "OCCUPIED" -> occ
                "VACANT" -> !occ
                else -> true
            }
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                unit.unitNumber.lowercase().contains(q) ||
                unit.tenantName.lowercase().contains(q) ||
                unit.buildingName.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_unit_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add rental unit")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val occCount = monthUnits.count { FormatUtils.isUnitOccupiedInMonth(it, selectedMonth) }
                Column {
                    Text(
                        text = s.unitProfilesTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = s.unitCountsSummary(monthUnits.size, occCount, monthUnits.size - occCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                MonthSelectorBar(
                    monthKey = selectedMonth,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(s.searchUnitsHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("units_search_input"),
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to s.all, "OCCUPIED" to s.statusOccupied, "VACANT" to s.statusVacant).forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("units_filter_$key"),
                        )
                    }
                }
            }

            item {
                val vacantCount = units.count { !it.occupied }
                val contactPhone = profile.landlordPhone.ifBlank { FormatUtils.DEFAULT_PUBLIC_CONTACT_PHONE }
                val propName = profile.propertyName.ifBlank { "Kazi Villa" }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "বাসা ভাড়া ওয়েবসাইট (To-Let)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = if (vacantCount > 0) {
                                    "$vacantCount টি খালি ফ্ল্যাট অনলাইনে লাইভ • $contactPhone"
                                } else {
                                    "সব ফ্ল্যাট ভাড়া আছে • খালি হলেই অটো অ্যাড যাবে"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { MessagingDispatcher.openUrl(context, FormatUtils.PUBLIC_TOLET_URL) },
                            modifier = Modifier.testTag("units_open_tolet_web"),
                        ) {
                            Text("দেখুন")
                        }
                        IconButton(
                            onClick = {
                                val msg = "🏠 বাসা ভাড়া ও বাড়ির প্রোফাইল — $propName\nখালি ফ্ল্যাট: $vacantCount টি\n📞 বিস্তারিত জানতে যোগাযোগ করুন: $contactPhone\n🔗 ${FormatUtils.PUBLIC_TOLET_URL}"
                                MessagingDispatcher.shareSocialText(context, msg, "Share To-Let Website")
                            },
                            modifier = Modifier.testTag("units_share_tolet_web"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share To-Let portal",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (filteredUnits.isEmpty()) {
                item {
                    EmptyStatePanel(
                        drawableRes = R.drawable.img_empty_units,
                        title = if (units.isEmpty()) s.noUnitsTitle else s.noUnitsMatchTitle,
                        message = if (units.isEmpty()) s.noUnitsDesc else s.noUnitsMatchDesc,
                        actionLabel = if (units.isEmpty() && canEdit) s.addUnit else null,
                        onAction = if (units.isEmpty() && canEdit) ({ showAddDialog = true }) else null,
                        actionTag = "units_empty_add_button",
                    )
                }
            } else {
                items(filteredUnits, key = { it.id }) { unit ->
                    val occupiedInMonth = FormatUtils.isUnitOccupiedInMonth(unit, selectedMonth)
                    val buildVacantAd = {
                        val isUpcoming = occupiedInMonth && unit.toLetEnabled
                        val desc = if (isUpcoming) unit.publicNote else unit.publicNote.ifBlank { unit.notes }
                        FormatUtils.buildVacantUnitAdText(
                            propertyName = unit.buildingName.ifBlank { monthProfile.propertyName },
                            propertyAddress = monthProfile.propertyAddress,
                            contactPhone = monthProfile.landlordPhone.ifBlank { FormatUtils.DEFAULT_PUBLIC_CONTACT_PHONE },
                            unitNumber = unit.unitNumber,
                            floor = unit.floor,
                            unitType = unit.unitType,
                            monthlyRent = unit.monthlyRent,
                            serviceCharge = unit.serviceCharge,
                            securityDeposit = unit.securityDeposit,
                            currencySymbol = currency,
                            description = desc,
                            availableFrom = unit.availableFrom,
                            isUpcoming = isUpcoming,
                        )
                    }
                    UnitProfileCard(
                        unit = unit,
                        occupiedInMonth = occupiedInMonth,
                        currency = currency,
                        onClick = { onUnitClick(unit.id) },
                        onCall = { MessagingDispatcher.dialPhone(context, unit.tenantPhone) },
                        onWhatsApp = {
                            val msg = FormatUtils.renderTemplate(
                                template = monthProfile.rentReminderTemplate,
                                tenantName = unit.tenantName,
                                unitNumber = unit.unitNumber,
                                propertyName = unit.buildingName.ifBlank { monthProfile.propertyName },
                                monthKey = selectedMonth,
                                amountFormatted = FormatUtils.currency(unit.monthlyRent + unit.serviceCharge, currency),
                                dueDate = FormatUtils.nextMonthDueDate(
                                    selectedMonth,
                                    if (unit.dueDay in 1L..28L && unit.dueDay != 5L) unit.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH,
                                ),
                            )
                            MessagingDispatcher.sendViaWhatsApp(context, unit.tenantPhone, msg)
                            onLogReminder(unit, LogChannel.WHATSAPP, ReminderType.MONTHLY_DUE, msg)
                        },
                        onImo = {
                            val msg = FormatUtils.renderTemplate(
                                template = monthProfile.rentReminderTemplate,
                                tenantName = unit.tenantName,
                                unitNumber = unit.unitNumber,
                                propertyName = unit.buildingName.ifBlank { monthProfile.propertyName },
                                monthKey = selectedMonth,
                                amountFormatted = FormatUtils.currency(unit.monthlyRent + unit.serviceCharge, currency),
                                dueDate = FormatUtils.nextMonthDueDate(
                                    selectedMonth,
                                    if (unit.dueDay in 1L..28L && unit.dueDay != 5L) unit.dueDay.toInt() else FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH,
                                ),
                            )
                            MessagingDispatcher.sendViaImo(context, msg)
                            onLogReminder(unit, LogChannel.IMO, ReminderType.MONTHLY_DUE, msg)
                        },
                        onShareToLetWhatsApp = {
                            MessagingDispatcher.sendViaWhatsApp(context, "", buildVacantAd())
                        },
                        onShareToLetImo = {
                            MessagingDispatcher.sendViaImo(context, buildVacantAd())
                        },
                        onShareToLetAll = {
                            MessagingDispatcher.shareSocialText(context, buildVacantAd(), "বাসা ভাড়ার বিজ্ঞাপন শেয়ার")
                        },
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        UnitFormSheet(
            initialUnit = RentalUnit(buildingName = monthProfile.propertyName),
            initialEffectiveMonth = selectedMonth,
            onDismiss = { showAddDialog = false },
            onSave = { newUnit, effMonth ->
                onSaveUnit(newUnit, effMonth) { showAddDialog = false }
            },
        )
    }
}

@Composable
private fun UnitProfileCard(
    unit: RentalUnit,
    occupiedInMonth: Boolean,
    currency: String,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onImo: () -> Unit,
    onShareToLetWhatsApp: () -> Unit,
    onShareToLetImo: () -> Unit,
    onShareToLetAll: () -> Unit,
) {
    val s = appStrings()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("unit_card_${unit.unitNumber.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = unit.unitNumber,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(
                            text = if (occupiedInMonth) s.statusOccupied else s.statusVacant,
                            tone = if (occupiedInMonth) Tone.PAID else Tone.NEUTRAL,
                        )
                    }
                    Text(
                        text = listOf(unit.buildingName, unit.unitType, unit.floor.takeIf { it.isNotBlank() }?.let { s.floorLabel(it) })
                            .filterNotNull()
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                            .ifBlank { "Kazi Villa" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FormatUtils.currency(unit.monthlyRent, currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = s.dueDayLabel(unit.dueDay),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (occupiedInMonth && unit.tenantName.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = unit.tenantName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (unit.tenantPhone.isNotBlank()) {
                                Text(
                                    text = unit.tenantPhone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = onCall) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Call tenant",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onWhatsApp) {
                            Icon(
                                imageVector = Icons.Rounded.Chat,
                                contentDescription = "Message on WhatsApp",
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onImo) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = "Message on Imo",
                                tint = ImoBlue,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (unit.isToLetLive) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (unit.occupied) "আগাম To-Let লাইভ" else "To-Let লাইভ আছে",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = if (unit.availableFrom.isNotBlank()) "খালি হবে: ${unit.availableFrom}" else "অ্যাড শেয়ার করুন",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onShareToLetWhatsApp) {
                            Icon(
                                imageVector = Icons.Rounded.Chat,
                                contentDescription = "Share To-Let on WhatsApp",
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onShareToLetImo) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = "Share To-Let on Imo",
                                tint = ImoBlue,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onShareToLetAll) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share To-Let on Facebook or other apps",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EffectiveMonthSelectorCard(
    anchorMonth: String,
    chosenMonth: String,
    onMonthChanged: (String) -> Unit,
    hintText: String,
) {
    val s = appStrings()
    val safeAnchor = FormatUtils.normalizeMonthKeyOrDefault(anchorMonth)
    val nextAnchor = FormatUtils.shiftMonth(safeAnchor, 1)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = s.effectiveFromMonthLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onMonthChanged(FormatUtils.shiftMonth(chosenMonth, -1)) },
                        modifier = Modifier.testTag("effective_month_prev"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous effective month",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = FormatUtils.monthLabel(chosenMonth),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    IconButton(
                        onClick = { onMonthChanged(FormatUtils.shiftMonth(chosenMonth, 1)) },
                        modifier = Modifier.testTag("effective_month_next"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next effective month",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = chosenMonth == safeAnchor,
                    onClick = { onMonthChanged(safeAnchor) },
                    label = { Text(s.thisMonthChipLabel(FormatUtils.monthShortLabel(safeAnchor))) },
                    modifier = Modifier.testTag("effective_month_current_chip"),
                )
                FilterChip(
                    selected = chosenMonth == nextAnchor,
                    onClick = { onMonthChanged(nextAnchor) },
                    label = { Text(s.nextMonthChipLabel(FormatUtils.monthShortLabel(nextAnchor))) },
                    modifier = Modifier.testTag("effective_month_next_chip"),
                )
            }
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnitFormSheet(
    initialUnit: RentalUnit,
    initialEffectiveMonth: String = FormatUtils.defaultBillingMonthKey(),
    onDismiss: () -> Unit,
    onSave: (RentalUnit, String) -> Unit,
) {
    val s = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var effectiveMonth by remember(initialUnit.id, initialEffectiveMonth) {
        mutableStateOf(FormatUtils.normalizeMonthKeyOrDefault(initialEffectiveMonth))
    }
    var unitNumber by remember { mutableStateOf(initialUnit.unitNumber) }
    var buildingName by remember { mutableStateOf(initialUnit.buildingName) }
    var floor by remember { mutableStateOf(initialUnit.floor) }
    var unitType by remember { mutableStateOf(initialUnit.unitType) }
    var monthlyRent by remember { mutableStateOf(if (initialUnit.monthlyRent > 0) initialUnit.monthlyRent.toString() else "") }
    var serviceCharge by remember { mutableStateOf(if (initialUnit.serviceCharge > 0) initialUnit.serviceCharge.toString() else "") }
    var securityDeposit by remember { mutableStateOf(if (initialUnit.securityDeposit > 0) initialUnit.securityDeposit.toString() else "") }
    var dueDay by remember { mutableStateOf(initialUnit.dueDay.toString()) }
    var status by remember { mutableStateOf(initialUnit.statusEnum) }
    var tenantName by remember { mutableStateOf(initialUnit.tenantName) }
    var tenantPhone by remember { mutableStateOf(initialUnit.tenantPhone) }
    var tenantEmail by remember { mutableStateOf(initialUnit.tenantEmail) }
    var leaseStart by remember { mutableStateOf(initialUnit.leaseStart.ifBlank { FormatUtils.todayIso() }) }
    var leaseEnd by remember { mutableStateOf(initialUnit.leaseEnd) }
    var emergencyContact by remember { mutableStateOf(initialUnit.emergencyContact) }
    var notes by remember { mutableStateOf(initialUnit.notes) }
    var toLetEnabled by remember { mutableStateOf(initialUnit.toLetEnabled) }
    var availableFrom by remember { mutableStateOf(initialUnit.availableFrom) }
    var publicNote by remember { mutableStateOf(initialUnit.publicNote) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (initialUnit.id.isBlank()) s.addUnit else s.editUnitProfile,
                style = MaterialTheme.typography.headlineMedium,
            )

            EffectiveMonthSelectorCard(
                anchorMonth = initialEffectiveMonth,
                chosenMonth = effectiveMonth,
                onMonthChanged = { effectiveMonth = it },
                hintText = s.unitEffectiveMonthHint(FormatUtils.monthLabel(effectiveMonth)),
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                UnitOccupancyStatus.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = status == item,
                        onClick = { status = item },
                        shape = SegmentedButtonDefaults.itemShape(index, UnitOccupancyStatus.entries.size),
                    ) {
                        Text(if (item == UnitOccupancyStatus.OCCUPIED) s.statusOccupied else s.statusVacant)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = unitNumber,
                    onValueChange = { unitNumber = it },
                    label = { Text(s.unitNumberLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("unit_number_input"),
                )
                OutlinedTextField(
                    value = floor,
                    onValueChange = { floor = it },
                    label = { Text(s.floorFieldLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = buildingName,
                onValueChange = { buildingName = it },
                label = { Text(s.buildingFieldLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = unitType,
                onValueChange = { unitType = it },
                label = { Text(s.layoutFieldLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlyRent,
                    onValueChange = { monthlyRent = it },
                    label = { Text(s.monthlyRentLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("unit_rent_input"),
                )
                OutlinedTextField(
                    value = serviceCharge,
                    onValueChange = { serviceCharge = it },
                    label = { Text(s.serviceFeeLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = securityDeposit,
                    onValueChange = { securityDeposit = it },
                    label = { Text(s.securityDepositLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = dueDay,
                    onValueChange = { dueDay = it },
                    label = { Text(s.dueDayFieldLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            if (status == UnitOccupancyStatus.OCCUPIED) {
                Text(
                    text = s.tenantInfoHeader,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                OutlinedTextField(
                    value = tenantName,
                    onValueChange = { tenantName = it },
                    label = { Text(s.tenantNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("unit_tenant_name_input"),
                )
                OutlinedTextField(
                    value = tenantPhone,
                    onValueChange = { tenantPhone = it },
                    label = { Text(s.tenantPhoneLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("unit_tenant_phone_input"),
                )
                OutlinedTextField(
                    value = tenantEmail,
                    onValueChange = { tenantEmail = it },
                    label = { Text(s.tenantEmailLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = leaseStart,
                        onValueChange = { leaseStart = it },
                        label = { Text(s.leaseStartLabel) },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = leaseEnd,
                        onValueChange = { leaseEnd = it },
                        label = { Text(s.leaseEndLabel) },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = s.leaseEndMoveOutHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = emergencyContact,
                    onValueChange = { emergencyContact = it },
                    label = { Text(s.emergencyContactLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(s.unitNotesLabel) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "To-Let ওয়েবসাইটে আগাম বিজ্ঞাপন",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (status == UnitOccupancyStatus.OCCUPIED) {
                                    "ভাড়াটিয়া ও বিল চালু রেখেই পরের মাসের বিজ্ঞাপন দেখান"
                                } else {
                                    "খালি ফ্ল্যাট এমনিতেই To-Let ওয়েবসাইটে দেখানো হয়"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = status == UnitOccupancyStatus.VACANT || toLetEnabled,
                            onCheckedChange = { if (status == UnitOccupancyStatus.OCCUPIED) toLetEnabled = it },
                            enabled = status == UnitOccupancyStatus.OCCUPIED,
                            modifier = Modifier.testTag("unit_tolet_switch"),
                        )
                    }
                    if (status == UnitOccupancyStatus.VACANT || toLetEnabled) {
                        OutlinedTextField(
                            value = availableFrom,
                            onValueChange = { availableFrom = it },
                            label = { Text("কবে থেকে খালি হবে (ঐচ্ছিক)") },
                            placeholder = { Text("YYYY-MM-DD (যেমন: 2027-02-01)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("unit_available_from_input"),
                        )
                        OutlinedTextField(
                            value = publicNote,
                            onValueChange = { publicNote = it },
                            label = { Text("পাবলিক বিজ্ঞাপনের বিবরণ (To-Let-এ দেখাবে)") },
                            placeholder = { Text("যেমন: দক্ষিণমুখী, পর্যাপ্ত আলো-বাতাস, ফ্যামিলি ফ্ল্যাট") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("unit_public_note_input"),
                        )
                    }
                }
            }

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val rentVal = monthlyRent.toDoubleOrNull() ?: 0.0
                        if (unitNumber.isBlank()) {
                            error = "Please enter a unit number."
                            return@Button
                        }
                        if (rentVal < 0) {
                            error = "Monthly rent must be zero or positive."
                            return@Button
                        }
                        onSave(
                            initialUnit.copy(
                                unitNumber = unitNumber.trim(),
                                buildingName = buildingName.trim(),
                                floor = floor.trim(),
                                unitType = unitType.trim(),
                                monthlyRent = rentVal,
                                serviceCharge = (serviceCharge.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                securityDeposit = (securityDeposit.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                dueDay = (dueDay.toLongOrNull() ?: FormatUtils.DEFAULT_DUE_DAY_NEXT_MONTH.toLong()).coerceIn(1L, 28L),
                                status = status.name,
                                tenantName = tenantName.trim(),
                                tenantPhone = tenantPhone.trim(),
                                tenantEmail = tenantEmail.trim(),
                                leaseStart = leaseStart.trim(),
                                leaseEnd = leaseEnd.trim(),
                                emergencyContact = emergencyContact.trim(),
                                notes = notes.trim(),
                                toLetEnabled = toLetEnabled,
                                availableFrom = availableFrom.trim(),
                                publicNote = publicNote.trim(),
                            ),
                            effectiveMonth,
                        )
                    },
                    modifier = Modifier.testTag("save_unit_button"),
                ) {
                    Text(s.saveUnit)
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val s = appStrings()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(onClick = onConfirm) { Text(s.delete) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
    )
}

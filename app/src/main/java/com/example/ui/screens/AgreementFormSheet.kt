package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AgreementLanguage
import com.example.data.LandlordProfile
import com.example.data.RentAgreement
import com.example.data.RentalUnit
import com.example.util.AgreementMediaHelper
import com.example.util.FormatUtils
import com.example.util.appStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgreementFormSheet(
    initial: RentAgreement?,
    profile: LandlordProfile,
    units: List<RentalUnit>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (RentAgreement) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val defaultUnit = remember(initial, units) {
        if (initial != null) {
            units.firstOrNull { it.id == initial.unitId }
        } else {
            units.firstOrNull { it.occupied } ?: units.firstOrNull()
        }
    }

    var language by remember { mutableStateOf(initial?.languageEnum ?: AgreementLanguage.BN) }
    var unitExpanded by remember { mutableStateOf(false) }
    var selectedUnitId by remember { mutableStateOf(initial?.unitId ?: defaultUnit?.id.orEmpty()) }
    var unitNumber by remember { mutableStateOf(initial?.unitNumber ?: defaultUnit?.unitNumber.orEmpty()) }
    var floor by remember { mutableStateOf(initial?.floor ?: defaultUnit?.floor.orEmpty()) }
    var propertyName by remember {
        mutableStateOf(
            initial?.propertyName?.ifBlank { profile.propertyName }
                ?: defaultUnit?.buildingName?.ifBlank { profile.propertyName }
                ?: profile.propertyName.ifBlank { "Kazi Villa" }
        )
    }
    var propertyAddress by remember { mutableStateOf(initial?.propertyAddress ?: profile.propertyAddress) }

    var agreementDate by remember { mutableStateOf(initial?.agreementDate?.ifBlank { FormatUtils.todayIso() } ?: FormatUtils.todayIso()) }
    var startDate by remember {
        mutableStateOf(
            initial?.startDate?.ifBlank { FormatUtils.todayIso() }
                ?: defaultUnit?.leaseStart?.ifBlank { FormatUtils.todayIso() }
                ?: FormatUtils.todayIso()
        )
    }
    var durationMonthsText by remember { mutableStateOf((initial?.durationMonths ?: 11L).toString()) }
    var endDate by remember { mutableStateOf(initial?.endDate ?: defaultUnit?.leaseEnd.orEmpty()) }
    var noticeDaysText by remember { mutableStateOf((initial?.noticeDays ?: 30L).toString()) }
    var monthlyRentText by remember {
        val v = initial?.monthlyRent ?: defaultUnit?.monthlyRent ?: 0.0
        mutableStateOf(if (v > 0.0) v.toInt().toString() else "")
    }
    var serviceChargeText by remember {
        val v = initial?.serviceCharge ?: defaultUnit?.serviceCharge ?: 0.0
        mutableStateOf(if (v > 0.0) v.toInt().toString() else "0")
    }
    var depositText by remember {
        val v = initial?.securityDeposit ?: defaultUnit?.securityDeposit ?: 0.0
        mutableStateOf(if (v > 0.0) v.toInt().toString() else "0")
    }

    var landlordName by remember { mutableStateOf(initial?.landlordName ?: profile.landlordName) }
    var landlordFather by remember { mutableStateOf(initial?.landlordFather.orEmpty()) }
    var landlordPhone by remember { mutableStateOf(initial?.landlordPhone ?: profile.landlordPhone) }
    var landlordNid by remember { mutableStateOf(initial?.landlordNid.orEmpty()) }

    var tenantName by remember { mutableStateOf(initial?.tenantName ?: defaultUnit?.tenantName.orEmpty()) }
    var tenantFather by remember { mutableStateOf(initial?.tenantFather.orEmpty()) }
    var tenantPhone by remember { mutableStateOf(initial?.tenantPhone ?: defaultUnit?.tenantPhone.orEmpty()) }
    var tenantNid by remember { mutableStateOf(initial?.tenantNid.orEmpty()) }
    var tenantOccupation by remember { mutableStateOf(initial?.tenantOccupation.orEmpty()) }
    var tenantPermAddress by remember { mutableStateOf(initial?.tenantPermanentAddress.orEmpty()) }
    var emergencyContact by remember { mutableStateOf(initial?.emergencyContact ?: defaultUnit?.emergencyContact.orEmpty()) }

    var witness1 by remember { mutableStateOf(initial?.witness1.orEmpty()) }
    var witness2 by remember { mutableStateOf(initial?.witness2.orEmpty()) }
    var customTerms by remember { mutableStateOf(initial?.customTerms.orEmpty()) }

    var landlordSignature by remember { mutableStateOf(initial?.landlordSignatureBase64.orEmpty()) }
    var tenantSignature by remember { mutableStateOf(initial?.tenantSignatureBase64.orEmpty()) }
    var landlordSignedAt by remember { mutableStateOf(initial?.landlordSignedAt.orEmpty()) }
    var tenantSignedAt by remember { mutableStateOf(initial?.tenantSignedAt.orEmpty()) }

    var nidFront by remember { mutableStateOf(initial?.tenantNidFrontBase64.orEmpty()) }
    var nidBack by remember { mutableStateOf(initial?.tenantNidBackBase64.orEmpty()) }

    var signingParty by remember { mutableStateOf<String?>(null) } // "LANDLORD" or "TENANT"
    var validationError by remember { mutableStateOf<String?>(null) }

    val frontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                AgreementMediaHelper.compressUriToJpegDataUrl(context, uri)
                    .onSuccess { nidFront = it }
                    .onFailure { Toast.makeText(context, it.message ?: "Failed to load photo.", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    val backPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                AgreementMediaHelper.compressUriToJpegDataUrl(context, uri)
                    .onSuccess { nidBack = it }
                    .onFailure { Toast.makeText(context, it.message ?: "Failed to load photo.", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (initial == null) s.newAgreementBtn else s.editAgreementTitle,
                style = MaterialTheme.typography.headlineMedium,
            )

            Text(s.agreementLangLabel, style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AgreementLanguage.entries.forEachIndexed { idx, lang ->
                    SegmentedButton(
                        selected = language == lang,
                        onClick = { language = lang },
                        shape = SegmentedButtonDefaults.itemShape(idx, AgreementLanguage.entries.size),
                        modifier = Modifier.testTag("agreement_lang_${lang.name}"),
                    ) {
                        Text(lang.label)
                    }
                }
            }

            if (units.isNotEmpty()) {
                ExposedDropdownMenuBox(
                    expanded = unitExpanded,
                    onExpandedChange = { unitExpanded = !unitExpanded },
                ) {
                    OutlinedTextField(
                        value = unitNumber,
                        onValueChange = { unitNumber = it },
                        label = { Text(s.rentalUnitField) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = unitExpanded,
                        onDismissRequest = { unitExpanded = false },
                    ) {
                        units.forEach { u ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (u.tenantName.isNotBlank()) "${u.unitNumber} • ${u.tenantName}" else u.unitNumber
                                    )
                                },
                                onClick = {
                                    selectedUnitId = u.id
                                    unitNumber = u.unitNumber
                                    floor = u.floor
                                    if (u.buildingName.isNotBlank()) propertyName = u.buildingName
                                    if (u.monthlyRent > 0.0) monthlyRentText = u.monthlyRent.toInt().toString()
                                    serviceChargeText = u.serviceCharge.toInt().toString()
                                    depositText = u.securityDeposit.toInt().toString()
                                    if (u.tenantName.isNotBlank()) tenantName = u.tenantName
                                    if (u.tenantPhone.isNotBlank()) tenantPhone = u.tenantPhone
                                    if (u.leaseStart.isNotBlank()) startDate = u.leaseStart
                                    if (u.leaseEnd.isNotBlank()) endDate = u.leaseEnd
                                    if (u.emergencyContact.isNotBlank()) emergencyContact = u.emergencyContact
                                    unitExpanded = false
                                },
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = unitNumber,
                    onValueChange = { unitNumber = it },
                    label = { Text(s.unitNumberLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = propertyName,
                    onValueChange = { propertyName = it },
                    label = { Text(s.propertyNameLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = floor,
                    onValueChange = { floor = it },
                    label = { Text(s.floorFieldLabel) },
                    singleLine = true,
                    modifier = Modifier.width(105.dp),
                )
            }
            OutlinedTextField(
                value = propertyAddress,
                onValueChange = { propertyAddress = it },
                label = { Text(s.propertyAddressLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()
            Text(s.firstPartyHeader, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = landlordName,
                onValueChange = { landlordName = it },
                label = { Text("${s.ownerManagerLabel} *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("agreement_landlord_name"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = landlordFather,
                    onValueChange = { landlordFather = it },
                    label = { Text(s.landlordFatherLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = landlordNid,
                    onValueChange = { landlordNid = it },
                    label = { Text(s.landlordNidLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = landlordPhone,
                onValueChange = { landlordPhone = it },
                label = { Text(s.contactPhoneLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()
            Text(s.secondPartyHeader, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = tenantName,
                onValueChange = { tenantName = it },
                label = { Text("${s.tenantNameLabel} *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("agreement_tenant_name"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tenantFather,
                    onValueChange = { tenantFather = it },
                    label = { Text(s.tenantFatherLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = tenantNid,
                    onValueChange = { tenantNid = it },
                    label = { Text(s.tenantNidLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tenantPhone,
                    onValueChange = { tenantPhone = it },
                    label = { Text(s.tenantPhoneLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = tenantOccupation,
                    onValueChange = { tenantOccupation = it },
                    label = { Text(s.tenantOccupationLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = tenantPermAddress,
                onValueChange = { tenantPermAddress = it },
                label = { Text(s.tenantPermAddressLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = emergencyContact,
                onValueChange = { emergencyContact = it },
                label = { Text(s.emergencyContactLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()
            Text(s.agreementTermsHeader, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlyRentText,
                    onValueChange = { monthlyRentText = it },
                    label = { Text(s.monthlyRentLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = serviceChargeText,
                    onValueChange = { serviceChargeText = it },
                    label = { Text(s.serviceFeeLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = depositText,
                    onValueChange = { depositText = it },
                    label = { Text(s.securityDepositLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = noticeDaysText,
                    onValueChange = { noticeDaysText = it },
                    label = { Text(s.noticeDaysLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = agreementDate,
                    onValueChange = { agreementDate = it },
                    label = { Text(s.agreementDateLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text(s.startDateLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = durationMonthsText,
                    onValueChange = { durationMonthsText = it },
                    label = { Text(s.durationMonthsLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = endDate,
                    onValueChange = { endDate = it },
                    label = { Text(s.endDateLabel) },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = witness1,
                    onValueChange = { witness1 = it },
                    label = { Text(s.witness1Label) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = witness2,
                    onValueChange = { witness2 = it },
                    label = { Text(s.witness2Label) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = customTerms,
                onValueChange = { customTerms = it },
                label = { Text(s.customTermsLabel) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            // NID Front & Back Upload Cards
            HorizontalDivider()
            Text(s.nidUploadHeader, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NidUploadCard(
                    title = s.nidFrontBtn,
                    replaceLabel = s.changePhotoBtn,
                    imageDataUrl = nidFront,
                    onPick = {
                        frontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onClear = { nidFront = "" },
                    tag = "upload_nid_front_button",
                    modifier = Modifier.weight(1f),
                )
                NidUploadCard(
                    title = s.nidBackBtn,
                    replaceLabel = s.changePhotoBtn,
                    imageDataUrl = nidBack,
                    onPick = {
                        backPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onClear = { nidBack = "" },
                    tag = "upload_nid_back_button",
                    modifier = Modifier.weight(1f),
                )
            }

            // Digital Signatures Section
            HorizontalDivider()
            Text(s.signaturesHeader, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SignatureSlotCard(
                    label = s.signLandlordBtn,
                    reSignLabel = s.reSignBtn,
                    signatureDataUrl = landlordSignature,
                    signedDate = landlordSignedAt,
                    onSignClick = { signingParty = "LANDLORD" },
                    onClear = {
                        landlordSignature = ""
                        landlordSignedAt = ""
                    },
                    tag = "sign_landlord_button",
                    modifier = Modifier.weight(1f),
                )
                SignatureSlotCard(
                    label = s.signTenantBtn,
                    reSignLabel = s.reSignBtn,
                    signatureDataUrl = tenantSignature,
                    signedDate = tenantSignedAt,
                    onSignClick = { signingParty = "TENANT" },
                    onClear = {
                        tenantSignature = ""
                        tenantSignedAt = ""
                    },
                    tag = "sign_tenant_button",
                    modifier = Modifier.weight(1f),
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = !isBusy,
                    onClick = {
                        if (unitNumber.isBlank() || landlordName.isBlank() || tenantName.isBlank()) {
                            validationError = "Flat #, Landlord name, and Tenant name are required."
                            return@Button
                        }
                        validationError = null
                        onSave(
                            RentAgreement(
                                id = initial?.id.orEmpty(),
                                userId = initial?.userId.orEmpty(),
                                unitId = selectedUnitId,
                                unitNumber = unitNumber.trim(),
                                floor = floor.trim(),
                                propertyName = propertyName.trim().ifBlank { "Kazi Villa" },
                                propertyAddress = propertyAddress.trim(),
                                language = language.name,
                                agreementDate = agreementDate.trim().ifBlank { FormatUtils.todayIso() },
                                startDate = startDate.trim().ifBlank { FormatUtils.todayIso() },
                                endDate = endDate.trim(),
                                durationMonths = (durationMonthsText.toLongOrNull() ?: 11L).coerceIn(1L, 120L),
                                noticeDays = (noticeDaysText.toLongOrNull() ?: 30L).coerceIn(0L, 180L),
                                monthlyRent = monthlyRentText.toDoubleOrNull() ?: 0.0,
                                serviceCharge = serviceChargeText.toDoubleOrNull() ?: 0.0,
                                securityDeposit = depositText.toDoubleOrNull() ?: 0.0,
                                landlordName = landlordName.trim(),
                                landlordFather = landlordFather.trim(),
                                landlordPhone = landlordPhone.trim(),
                                landlordNid = landlordNid.trim(),
                                tenantName = tenantName.trim(),
                                tenantFather = tenantFather.trim(),
                                tenantPhone = tenantPhone.trim(),
                                tenantNid = tenantNid.trim(),
                                tenantOccupation = tenantOccupation.trim(),
                                tenantPermanentAddress = tenantPermAddress.trim(),
                                emergencyContact = emergencyContact.trim(),
                                witness1 = witness1.trim(),
                                witness2 = witness2.trim(),
                                customTerms = customTerms.trim(),
                                landlordSignatureBase64 = landlordSignature,
                                tenantSignatureBase64 = tenantSignature,
                                landlordSignedAt = landlordSignedAt,
                                tenantSignedAt = tenantSignedAt,
                                tenantNidFrontBase64 = nidFront,
                                tenantNidBackBase64 = nidBack,
                                status = initial?.status.orEmpty(),
                            )
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("save_agreement_button"),
                ) {
                    Text(s.saveAgreementBtn)
                }
            }
        }
    }

    if (signingParty != null) {
        val partyTitle = if (signingParty == "LANDLORD") s.signLandlordBtn else s.signTenantBtn
        SignaturePadDialog(
            partyLabel = partyTitle,
            onDismiss = { signingParty = null },
            onApply = { pngDataUrl ->
                val today = FormatUtils.todayIso()
                if (signingParty == "LANDLORD") {
                    landlordSignature = pngDataUrl
                    landlordSignedAt = today
                } else {
                    tenantSignature = pngDataUrl
                    tenantSignedAt = today
                }
                signingParty = null
            },
        )
    }
}

@Composable
private fun NidUploadCard(
    title: String,
    replaceLabel: String,
    imageDataUrl: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val bmp = remember(imageDataUrl) {
        AgreementMediaHelper.decodeDataUrlBitmap(imageDataUrl)?.asImageBitmap()
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (bmp != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White),
                ) {
                    Image(
                        bitmap = bmp,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove NID photo",
                            tint = Color.White,
                            modifier = Modifier
                                .size(20.dp)
                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(999.dp)),
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Badge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            OutlinedButton(
                onClick = onPick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(tag),
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (bmp != null) replaceLabel else title, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SignatureSlotCard(
    label: String,
    reSignLabel: String,
    signatureDataUrl: String,
    signedDate: String,
    onSignClick: () -> Unit,
    onClear: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val bmp = remember(signatureDataUrl) {
        AgreementMediaHelper.decodeDataUrlBitmap(signatureDataUrl)?.asImageBitmap()
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (bmp != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White),
                ) {
                    Image(
                        bitmap = bmp,
                        contentDescription = label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                    )
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear signature",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (signedDate.isNotBlank()) {
                    Text(signedDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OutlinedButton(
                onClick = onSignClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(tag),
            ) {
                Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (bmp != null) reSignLabel else label, maxLines = 1)
            }
        }
    }
}

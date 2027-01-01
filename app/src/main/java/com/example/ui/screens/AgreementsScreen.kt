package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AgreementLanguage
import com.example.data.AgreementStatus
import com.example.data.LandlordProfile
import com.example.data.RentAgreement
import com.example.data.RentalUnit
import com.example.pdf.AgreementPdfGenerator
import com.example.pdf.RentBillPdfGenerator
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.Tone
import com.example.util.AgreementMediaHelper
import com.example.util.AgreementTextBuilder
import com.example.util.FormatUtils
import com.example.util.appStrings
import kotlinx.coroutines.launch

@Composable
fun AgreementsScreen(
    agreements: List<RentAgreement>,
    units: List<RentalUnit>,
    profile: LandlordProfile,
    isBusy: Boolean,
    canEdit: Boolean = true,
    onSaveAgreement: (RentAgreement, () -> Unit) -> Unit,
    onDeleteAgreement: (String) -> Unit,
) {
    val s = appStrings()
    val currency = profile.currencySymbol.ifBlank { "৳" }
    var filter by remember { mutableStateOf("ALL") }
    var editingAgreement by remember { mutableStateOf<RentAgreement?>(null) }
    var showCreateForm by remember { mutableStateOf(false) }
    var previewAgreement by remember { mutableStateOf<RentAgreement?>(null) }
    var deleteTarget by remember { mutableStateOf<RentAgreement?>(null) }

    val filtered = remember(agreements, filter) {
        when (filter) {
            "SIGNED" -> agreements.filter { it.statusEnum == AgreementStatus.SIGNED || it.isFullySigned }
            "DRAFT" -> agreements.filter { it.statusEnum == AgreementStatus.DRAFT && !it.isFullySigned }
            "BN" -> agreements.filter { it.languageEnum == AgreementLanguage.BN }
            "EN" -> agreements.filter { it.languageEnum == AgreementLanguage.EN }
            else -> agreements
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { showCreateForm = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_agreement_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.newAgreementBtn)
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.agreementsTitle, style = MaterialTheme.typography.headlineLarge)
                        Text(
                            text = s.agreementsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (canEdit) {
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { showCreateForm = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_agreement_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.newAgreementBtn)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val chips = listOf(
                        "ALL" to s.all,
                        "SIGNED" to s.statusSigned,
                        "DRAFT" to s.statusDraft,
                        "BN" to "বাংলা",
                        "EN" to "English",
                    )
                    chips.forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("agreement_filter_$key"),
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Description,
                        title = s.noAgreementsTitle,
                        message = s.noAgreementsDesc,
                        actionLabel = if (canEdit) s.newAgreementBtn else null,
                        onAction = if (canEdit) ({ showCreateForm = true }) else null,
                        actionTag = "empty_new_agreement_button",
                    )
                }
            } else {
                items(filtered, key = { it.id }) { agr ->
                    val signedCount = listOf(agr.landlordSignatureBase64, agr.tenantSignatureBase64).count { it.isNotBlank() }
                    val nidCount = listOf(agr.tenantNidFrontBase64, agr.tenantNidBackBase64).count { it.isNotBlank() }
                    val isSigned = agr.statusEnum == AgreementStatus.SIGNED || signedCount == 2

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${agr.unitNumber} • ${agr.tenantName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${agr.propertyName} • ${agr.agreementDate} • ${agr.durationMonths}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(
                                        text = agr.languageEnum.label,
                                        tone = Tone.NEUTRAL,
                                    )
                                    StatusBadge(
                                        text = if (isSigned) s.statusSigned else s.statusDraft,
                                        tone = if (isSigned) Tone.PAID else Tone.PENDING,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(s.rentCol, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = FormatUtils.currency(agr.monthlyRent, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column {
                                    Text(s.depositRow, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = FormatUtils.currency(agr.securityDeposit, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(s.signedCountLabel(signedCount), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = if (nidCount == 2) "${s.nidAttachedLabel} (2/2)" else if (nidCount == 1) "${s.nidAttachedLabel} (1/2)" else s.nidMissingLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (nidCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { previewAgreement = agr },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("view_agreement_${agr.id}"),
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.viewAgreementBtn, maxLines = 1)
                                }
                                if (canEdit) {
                                    Button(
                                        onClick = { editingAgreement = agr },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("edit_agreement_${agr.id}"),
                                    ) {
                                        Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.signAndEditBtn, maxLines = 1)
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = agr },
                                        modifier = Modifier.testTag("delete_agreement_${agr.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = s.delete,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (canEdit && (showCreateForm || editingAgreement != null)) {
        AgreementFormSheet(
            initial = editingAgreement,
            profile = profile,
            units = units,
            isBusy = isBusy,
            onDismiss = {
                showCreateForm = false
                editingAgreement = null
            },
            onSave = { updated ->
                onSaveAgreement(updated) {
                    showCreateForm = false
                    editingAgreement = null
                }
            },
        )
    }

    val previewTarget = previewAgreement
    if (previewTarget != null) {
        AgreementPreviewSheet(
            agreement = previewTarget,
            profile = profile,
            onDismiss = { previewAgreement = null },
        )
    }

    val toDelete = deleteTarget
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(s.deleteAgreementTitle(toDelete.unitNumber)) },
            text = { Text(s.deleteAgreementMsg) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAgreement(toDelete.id)
                        deleteTarget = null
                    },
                ) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(s.cancel) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgreementPreviewSheet(
    agreement: RentAgreement,
    profile: LandlordProfile,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()
    val currency = profile.currencySymbol.ifBlank { "৳" }
    val doc = remember(agreement, currency) { AgreementTextBuilder.build(agreement, currency) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var generatingPdf by remember { mutableStateOf(false) }

    val landlordSigBmp = remember(agreement.landlordSignatureBase64) {
        AgreementMediaHelper.decodeDataUrlBitmap(agreement.landlordSignatureBase64)?.asImageBitmap()
    }
    val tenantSigBmp = remember(agreement.tenantSignatureBase64) {
        AgreementMediaHelper.decodeDataUrlBitmap(agreement.tenantSignatureBase64)?.asImageBitmap()
    }
    val nidFrontBmp = remember(agreement.tenantNidFrontBase64) {
        AgreementMediaHelper.decodeDataUrlBitmap(agreement.tenantNidFrontBase64)?.asImageBitmap()
    }
    val nidBackBmp = remember(agreement.tenantNidBackBase64) {
        AgreementMediaHelper.decodeDataUrlBitmap(agreement.tenantNidBackBase64)?.asImageBitmap()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(doc.title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(doc.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(doc.firstPartyTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(doc.firstPartyText, style = MaterialTheme.typography.bodySmall)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(doc.secondPartyTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(doc.secondPartyText, style = MaterialTheme.typography.bodySmall)
                }
            }

            Text(doc.termsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            doc.clauses.forEach { clause ->
                Text(clause, style = MaterialTheme.typography.bodySmall)
            }

            if (doc.customTermsBody.isNotBlank()) {
                Text("${doc.customTermsTitle}: ${doc.customTermsBody}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }

            Text("${doc.witnessesLabel}: ${doc.witnessesText}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)

            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (landlordSigBmp != null) {
                            Image(landlordSigBmp, contentDescription = doc.landlordSignLabel, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                        } else {
                            Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(doc.landlordSignLabel, style = MaterialTheme.typography.labelSmall)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tenantSigBmp != null) {
                            Image(tenantSigBmp, contentDescription = doc.tenantSignLabel, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                        } else {
                            Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(doc.tenantSignLabel, style = MaterialTheme.typography.labelSmall)
                }
            }

            if (nidFrontBmp != null || nidBackBmp != null) {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(doc.nidSectionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    nidFrontBmp?.let { bmp ->
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.nidFrontLabel, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(4.dp))
                            Image(
                                bitmap = bmp,
                                contentDescription = doc.nidFrontLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        }
                    }
                    nidBackBmp?.let { bmp ->
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.nidBackLabel, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(4.dp))
                            Image(
                                bitmap = bmp,
                                contentDescription = doc.nidBackLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    enabled = !generatingPdf,
                    onClick = {
                        scope.launch {
                            generatingPdf = true
                            AgreementPdfGenerator.generatePdf(context, agreement, profile)
                                .onSuccess { file -> RentBillPdfGenerator.sharePdf(context, file) }
                                .onFailure { Toast.makeText(context, it.message ?: "PDF error", Toast.LENGTH_SHORT).show() }
                            generatingPdf = false
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_agreement_pdf_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.shareOtherBtn, maxLines = 1)
                }
                Button(
                    enabled = !generatingPdf,
                    onClick = {
                        scope.launch {
                            generatingPdf = true
                            AgreementPdfGenerator.generatePdf(context, agreement, profile)
                                .onSuccess { file -> RentBillPdfGenerator.openPdf(context, file) }
                                .onFailure { Toast.makeText(context, it.message ?: "PDF error", Toast.LENGTH_SHORT).show() }
                            generatingPdf = false
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_agreement_pdf_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.exportAgreementPdfBtn, maxLines = 1)
                }
            }
        }
    }
}

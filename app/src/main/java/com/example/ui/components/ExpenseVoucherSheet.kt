package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ExpenseVoucher
import com.example.data.ReportGenerator
import com.example.data.amountToFrenchWords
import com.example.data.formatFcfa
import com.example.data.todayIso
import com.example.ui.theme.LocalTreasuryColors
import com.example.ui.theme.RedPrimary

private data class PendingVoucherExport(
    val filename: String,
    val bytes: ByteArray
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseVoucherPreviewSheet(
    voucher: ExpenseVoucher,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalTreasuryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingExport by remember { mutableStateOf<PendingVoucherExport?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val exp = pendingExport
        if (uri != null && exp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exp.bytes) }
                onNotify("Bon de sortie PDF enregistré : ${exp.filename}")
            }.onFailure { onNotify("Impossible d'enregistrer le bon de sortie PDF.") }
        }
        pendingExport = null
    }

    val saveDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/msword")
    ) { uri ->
        val exp = pendingExport
        if (uri != null && exp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exp.bytes) }
                onNotify("Bon de sortie Word enregistré : ${exp.filename}")
            }.onFailure { onNotify("Impossible d'enregistrer le fichier Word.") }
        }
        pendingExport = null
    }

    val safeNum = voucher.voucherNumber.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bon de sortie", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            // Official Voucher Slip Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(2.dp, RedPrimary),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CROIX-ROUGE CAMEROUNAISE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RedPrimary
                            )
                            Text(
                                text = "Comité de Yaoundé 5 • Caisse des Formateurs",
                                fontSize = 10.sp,
                                color = colors.mutedText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "BON DE SORTIE DE CAISSE",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.dangerSoft)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "N° : ${voucher.voucherNumber}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RedPrimary
                                )
                            }
                            if (voucher.invoiceRef.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.infoSoft)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Réf. facture : ${voucher.invoiceRef}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.info
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        CameroonRedCrossSeal(size = 54.dp)
                    }

                    HorizontalDivider(thickness = 2.dp, color = RedPrimary)

                    // Date & Origin
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(0.4f)) {
                            Text("DATE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.mutedText)
                            Text(voucher.date, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(0.6f)) {
                            Text("ORIGINE", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.mutedText)
                            Text(
                                text = "${voucher.category} — ${voucher.contextTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Label / Motif
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = "MOTIF / DÉSIGNATION",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.mutedText
                        )
                        Text(
                            text = voucher.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Amount box (numbers + words)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "MONTANT DÉCAISSÉ",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.mutedText
                            )
                            Text(
                                text = formatFcfa(voucher.amount),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = RedPrimary
                            )
                            Text(
                                text = "Arrêté à la somme de : ${amountToFrenchWords(voucher.amount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Signature boxes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .height(96.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "POUR ACQUIT (BÉNÉFICIAIRE)",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.mutedText
                                    )
                                    if (voucher.beneficiary.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = voucher.beneficiary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Column {
                                    HorizontalDivider(color = colors.border)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text("Nom & signature", fontSize = 9.sp, color = colors.mutedText)
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1.15f),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .height(92.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "LE TRÉSORIER",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Signature & cachet :",
                                        fontSize = 8.5.sp,
                                        color = colors.mutedText
                                    )
                                }
                                Column {
                                    HorizontalDivider(color = colors.border)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = voucher.treasurerName,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Édité le ${todayIso()} • Pièce justificative officielle",
                        fontSize = 9.sp,
                        color = colors.mutedText
                    )
                }
            }

            // Primary Print Action (Android PrintManager)
            Button(
                onClick = {
                    val pdfBytes = ReportGenerator.generateVoucherPdfBytes(voucher)
                    val ok = ReportGenerator.printPdfBytes(
                        context = context,
                        jobName = "Bon_de_Sortie_$safeNum",
                        pdfBytes = pdfBytes
                    )
                    if (!ok) {
                        onNotify("Service d'impression indisponible sur cet appareil.")
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RedPrimary, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("voucher_print_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Imprimer le bon de sortie", style = MaterialTheme.typography.labelLarge)
            }

            // Secondary PDF / Word / Share actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val name = "Bon_de_Sortie_$safeNum.pdf"
                        pendingExport = PendingVoucherExport(name, ReportGenerator.generateVoucherPdfBytes(voucher))
                        savePdfLauncher.launch(name)
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("voucher_download_pdf_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        val name = "Bon_de_Sortie_$safeNum.doc"
                        pendingExport = PendingVoucherExport(name, ReportGenerator.generateVoucherDocBytes(voucher))
                        saveDocLauncher.launch(name)
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Word", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        val name = "Bon_de_Sortie_$safeNum.pdf"
                        ReportGenerator.shareBytesFile(
                            context = context,
                            filename = name,
                            mimeType = "application/pdf",
                            bytes = ReportGenerator.generateVoucherPdfBytes(voucher),
                            title = "Bon de Sortie ${voucher.voucherNumber}"
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("voucher_share_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.btn_share), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

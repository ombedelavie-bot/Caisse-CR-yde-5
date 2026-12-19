package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AnnualStats
import com.example.data.COTIS_START_YEAR
import com.example.data.FormationSummary
import com.example.data.MONTHS_FR
import com.example.data.MONTHS_SHORT_FR
import com.example.data.MonthlyStats
import com.example.data.ReportGenerator
import com.example.data.SessionBreakdown
import com.example.data.TREASURER_NAME
import com.example.data.TreasuryTotals
import com.example.data.TxType
import com.example.data.computeAnnualStats
import com.example.data.computeMonthlyStats
import com.example.data.computeSessionBreakdown
import com.example.data.formatFcfa
import com.example.data.isBeforeCotisStart
import com.example.data.todayIso
import com.example.ui.TreasuryUiState
import com.example.ui.components.CameroonRedCrossSeal
import com.example.ui.components.SelectorDropdown
import com.example.ui.theme.LocalTreasuryColors
import com.example.ui.theme.RedPrimary

private data class PendingExport(
    val filename: String,
    val bytes: ByteArray
)

@Composable
fun BilansScreen(
    uiState: TreasuryUiState,
    bilanMonth: Int,
    bilanMonthYear: Int,
    bilanYear: Int,
    availableYears: List<Int>,
    onBilanMonthChange: (Int) -> Unit,
    onBilanMonthYearChange: (Int) -> Unit,
    onBilanYearChange: (Int) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColors = LocalTreasuryColors.current

    val monthlyStats = remember(
        bilanMonthYear, bilanMonth, uiState.paymentsByKey, uiState.transactions, uiState.sessions, uiState.materialExpenses
    ) {
        computeMonthlyStats(
            bilanMonthYear, bilanMonth, uiState.paymentsByKey, uiState.transactions, uiState.sessions, uiState.materialExpenses
        )
    }
    val annualStats = remember(
        bilanYear, uiState.paymentsByKey, uiState.transactions, uiState.sessions, uiState.materialExpenses
    ) {
        computeAnnualStats(
            bilanYear, uiState.paymentsByKey, uiState.transactions, uiState.sessions, uiState.materialExpenses
        )
    }
    val allBreakdowns = remember(uiState.sessions, uiState.materialExpenses) {
        uiState.sessions.sortedByDescending { it.sessionDate }
            .map { computeSessionBreakdown(it, uiState.materialExpenses) }
    }

    var selectedSessionId by remember(allBreakdowns) {
        mutableStateOf(allBreakdowns.firstOrNull()?.session?.id)
    }
    val selectedBreakdown = allBreakdowns.firstOrNull { it.session.id == selectedSessionId }
        ?: allBreakdowns.firstOrNull()

    var pendingExport by remember { mutableStateOf<PendingExport?>(null) }
    var previewMonthly by remember { mutableStateOf(false) }
    var previewAnnual by remember { mutableStateOf(false) }
    var previewSession by remember { mutableStateOf<SessionBreakdown?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val exp = pendingExport
        if (uri != null && exp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exp.bytes) }
                onNotify("PDF enregistré : ${exp.filename}")
            }.onFailure { onNotify("Impossible d'enregistrer le PDF.") }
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
                onNotify("Document Word enregistré : ${exp.filename}")
            }.onFailure { onNotify("Impossible d'enregistrer le fichier Word.") }
        }
        pendingExport = null
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val exp = pendingExport
        if (uri != null && exp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exp.bytes) }
                onNotify("Fichier Excel (CSV) enregistré : ${exp.filename}")
            }.onFailure { onNotify("Impossible d'enregistrer le fichier CSV.") }
        }
        pendingExport = null
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = statusColors.infoSoft
                ) {
                    Text(
                        text = stringResource(R.string.bilans_info),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColors.info,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 1. Bilan Mensuel Card
            item {
                val mfs = monthlyStats.formationSummary
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, statusColors.border.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.bilan_monthly_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SelectorDropdown(
                                selectedLabel = MONTHS_FR[bilanMonth],
                                options = MONTHS_FR.mapIndexed { i, n -> i to n },
                                onSelected = onBilanMonthChange,
                                modifier = Modifier.weight(1f)
                            )
                            SelectorDropdown(
                                selectedLabel = bilanMonthYear.toString(),
                                options = availableYears.map { it to it.toString() },
                                onSelected = onBilanMonthYearChange,
                                modifier = Modifier.width(108.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        BilanPreviewCard(
                            title = "Bilan Mensuel • ${MONTHS_FR[bilanMonth]} $bilanMonthYear",
                            lines = listOf(
                                if (monthlyStats.isActiveMonth) {
                                    "Cotisations reçues : ${formatFcfa(monthlyStats.cotisCollected)} sur ${formatFcfa(monthlyStats.expected)}"
                                } else {
                                    "Cotisations : mois antérieur à mai 2026 (reçu : ${formatFcfa(monthlyStats.cotisCollected)})"
                                },
                                "Quote-part matériel (${mfs.sessionCount} ses.) : ${formatFcfa(mfs.totalMaterialFee)} • Dép. mat. : ${formatFcfa(mfs.totalPurchaseExpenses)}",
                                "Reste achat mat. : ${formatFcfa(mfs.totalPurchaseRemainder)} • Acq. mat. : ${formatFcfa(mfs.totalEquipmentFund)}",
                                "Indemnités form. : ${formatFcfa(mfs.totalIndemnitiesPool)} • Caisse form. : ${formatFcfa(mfs.totalCaisseShare)}",
                                "Solde restant achat matériel : ${formatFcfa(mfs.totalRemainingMaterial)}",
                                "Autres entrées : ${formatFcfa(monthlyStats.otherIn)} • Dépenses caisse : ${formatFcfa(monthlyStats.out)}"
                            ),
                            netLabel = "Solde net du mois : ",
                            netValue = formatFcfa(monthlyStats.monthNet)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        ReportActionButtons(
                            pdfTestTag = "download_monthly_pdf",
                            previewTestTag = "preview_monthly_button",
                            onPdf = {
                                val name = "Bilan_Mensuel_CR_Yde5_${MONTHS_FR[bilanMonth]}_$bilanMonthYear.pdf"
                                pendingExport = PendingExport(name, ReportGenerator.generateMonthlyPdfBytes(monthlyStats, uiState.totals))
                                savePdfLauncher.launch(name)
                            },
                            onDoc = {
                                val name = "Bilan_Mensuel_CR_Yde5_${MONTHS_FR[bilanMonth]}_$bilanMonthYear.doc"
                                pendingExport = PendingExport(name, ReportGenerator.generateMonthlyDocBytes(monthlyStats, uiState.totals))
                                saveDocLauncher.launch(name)
                            },
                            onCsv = {
                                val name = "Bilan_Mensuel_CR_Yde5_${MONTHS_FR[bilanMonth]}_$bilanMonthYear.csv"
                                pendingExport = PendingExport(name, ReportGenerator.generateMonthlyCsvBytes(monthlyStats))
                                saveCsvLauncher.launch(name)
                            },
                            onPreview = { previewMonthly = true },
                            onShare = {
                                val name = "Bilan_Mensuel_CR_Yde5_${MONTHS_FR[bilanMonth]}_$bilanMonthYear.pdf"
                                ReportGenerator.shareBytesFile(
                                    context, name, "application/pdf",
                                    ReportGenerator.generateMonthlyPdfBytes(monthlyStats, uiState.totals),
                                    "Bilan Mensuel CR Yaoundé 5"
                                )
                            }
                        )
                    }
                }
            }

            // 2. Bilan Annuel Card
            item {
                val afs = annualStats.formationSummary
                val rate = if (annualStats.expected > 0L) {
                    ((annualStats.totalCotis.toDouble() / annualStats.expected.toDouble()) * 100.0).toInt()
                } else 0

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, statusColors.border.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.bilan_annual_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SelectorDropdown(
                            selectedLabel = bilanYear.toString(),
                            options = availableYears.map { it to it.toString() },
                            onSelected = onBilanYearChange,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        BilanPreviewCard(
                            title = "Bilan Annuel • Exercice $bilanYear",
                            lines = listOf(
                                if (bilanYear == COTIS_START_YEAR) {
                                    "Cotisations (mai–déc. 2026) : ${formatFcfa(annualStats.totalCotis)} sur ${formatFcfa(annualStats.expected)} ($rate%)"
                                } else {
                                    "Cotisations annuelles : ${formatFcfa(annualStats.totalCotis)} sur ${formatFcfa(annualStats.expected)} ($rate%)"
                                },
                                "Quote-part matériel (${afs.sessionCount} ses.) : ${formatFcfa(afs.totalMaterialFee)} • Dép. mat. : ${formatFcfa(afs.totalPurchaseExpenses)}",
                                "Reste achat mat. : ${formatFcfa(afs.totalPurchaseRemainder)} • Acq. mat. : ${formatFcfa(afs.totalEquipmentFund)}",
                                "Indemnités form. : ${formatFcfa(afs.totalIndemnitiesPool)} • Caisse form. : ${formatFcfa(afs.totalCaisseShare)}",
                                "Solde restant achat matériel : ${formatFcfa(afs.totalRemainingMaterial)}",
                                "Autres entrées : ${formatFcfa(annualStats.otherIn)} • Dépenses caisse : ${formatFcfa(annualStats.totalOut)}"
                            ),
                            netLabel = "Solde net de l'année : ",
                            netValue = formatFcfa(annualStats.yearNet)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        ReportActionButtons(
                            pdfTestTag = "download_annual_pdf",
                            previewTestTag = "preview_annual_button",
                            onPdf = {
                                val name = "Bilan_Annuel_CR_Yde5_$bilanYear.pdf"
                                pendingExport = PendingExport(name, ReportGenerator.generateAnnualPdfBytes(annualStats, uiState.totals))
                                savePdfLauncher.launch(name)
                            },
                            onDoc = {
                                val name = "Bilan_Annuel_CR_Yde5_$bilanYear.doc"
                                pendingExport = PendingExport(name, ReportGenerator.generateAnnualDocBytes(annualStats, uiState.totals))
                                saveDocLauncher.launch(name)
                            },
                            onCsv = {
                                val name = "Bilan_Annuel_CR_Yde5_$bilanYear.csv"
                                pendingExport = PendingExport(name, ReportGenerator.generateAnnualCsvBytes(annualStats))
                                saveCsvLauncher.launch(name)
                            },
                            onPreview = { previewAnnual = true },
                            onShare = {
                                val name = "Bilan_Annuel_CR_Yde5_$bilanYear.pdf"
                                ReportGenerator.shareBytesFile(
                                    context, name, "application/pdf",
                                    ReportGenerator.generateAnnualPdfBytes(annualStats, uiState.totals),
                                    "Bilan Annuel CR Yaoundé 5"
                                )
                            }
                        )
                    }
                }
            }

            // 3. Bilans par Session de Formation Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, statusColors.border.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.bilan_sessions_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (selectedBreakdown == null) {
                            Text(
                                text = "Aucune session de formation enregistrée. Ajoutez une session depuis l'onglet Formations pour télécharger son bilan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.mutedText
                            )
                        } else {
                            SelectorDropdown(
                                selectedLabel = "${selectedBreakdown.session.title} (${selectedBreakdown.session.sessionDate})",
                                options = allBreakdowns.map { it.session.id to "${it.session.title} (${it.session.sessionDate})" },
                                onSelected = { selectedSessionId = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            BilanPreviewCard(
                                title = "Session • ${selectedBreakdown.session.title}",
                                lines = listOf(
                                    "Date : ${selectedBreakdown.session.sessionDate} • ${selectedBreakdown.session.traineeCount} apprenants • ${selectedBreakdown.session.trainerCount} formateur(s)",
                                    "Quote-part matériel (3 000/a) : ${formatFcfa(selectedBreakdown.totalMaterialFee)}",
                                    "Achat matériel (1 500/a) : ${formatFcfa(selectedBreakdown.purchaseBudget)} • Dépenses : ${formatFcfa(selectedBreakdown.purchaseExpenses)}",
                                    "Reste achat matériel : ${formatFcfa(selectedBreakdown.purchaseRemainder)}",
                                    "Indemnités (500/a) : ${formatFcfa(selectedBreakdown.indemnitiesPool)} (${formatFcfa(selectedBreakdown.indemnityPerTrainer)}/f)",
                                    "Acquisition mat. (500/a) : ${formatFcfa(selectedBreakdown.equipmentFund)} • Caisse form. (500/a) : ${formatFcfa(selectedBreakdown.caisseShare)}"
                                ),
                                netLabel = "Solde restant achat matériel : ",
                                netValue = formatFcfa(selectedBreakdown.remainingMaterialTotal)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            ReportActionButtons(
                                pdfTestTag = "download_session_pdf",
                                previewTestTag = "preview_session_button",
                                onPdf = {
                                    val safe = safeFileToken(selectedBreakdown.session.title)
                                    val name = "Bilan_Session_${safe}_${selectedBreakdown.session.sessionDate}.pdf"
                                    pendingExport = PendingExport(name, ReportGenerator.generateSessionPdfBytes(selectedBreakdown))
                                    savePdfLauncher.launch(name)
                                },
                                onDoc = {
                                    val safe = safeFileToken(selectedBreakdown.session.title)
                                    val name = "Bilan_Session_${safe}_${selectedBreakdown.session.sessionDate}.doc"
                                    pendingExport = PendingExport(name, ReportGenerator.generateSessionDocBytes(selectedBreakdown))
                                    saveDocLauncher.launch(name)
                                },
                                onCsv = {
                                    val safe = safeFileToken(selectedBreakdown.session.title)
                                    val name = "Bilan_Session_${safe}_${selectedBreakdown.session.sessionDate}.csv"
                                    pendingExport = PendingExport(name, ReportGenerator.generateSessionCsvBytes(selectedBreakdown))
                                    saveCsvLauncher.launch(name)
                                },
                                onPreview = { previewSession = selectedBreakdown },
                                onShare = {
                                    val safe = safeFileToken(selectedBreakdown.session.title)
                                    val name = "Bilan_Session_${safe}_${selectedBreakdown.session.sessionDate}.pdf"
                                    ReportGenerator.shareBytesFile(
                                        context, name, "application/pdf",
                                        ReportGenerator.generateSessionPdfBytes(selectedBreakdown),
                                        "Bilan Session ${selectedBreakdown.session.title}"
                                    )
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (previewMonthly) {
        MonthlyReportPreviewSheet(
            stats = monthlyStats,
            totals = uiState.totals,
            onDismiss = { previewMonthly = false }
        )
    }

    if (previewAnnual) {
        AnnualReportPreviewSheet(
            stats = annualStats,
            totals = uiState.totals,
            onDismiss = { previewAnnual = false }
        )
    }

    previewSession?.let { sb ->
        SessionReportPreviewSheet(
            breakdown = sb,
            onDismiss = { previewSession = null }
        )
    }
}

@Composable
private fun ReportActionButtons(
    pdfTestTag: String,
    previewTestTag: String,
    onPdf: () -> Unit,
    onDoc: () -> Unit,
    onCsv: () -> Unit,
    onPreview: () -> Unit,
    onShare: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = onPdf,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RedPrimary, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(pdfTestTag)
            ) {
                Text(stringResource(R.string.btn_pdf), style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onDoc,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.btn_word), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onCsv,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.btn_excel), style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onPreview,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(previewTestTag)
            ) {
                Text(stringResource(R.string.btn_preview_screen), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onShare,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.btn_share), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun BilanPreviewCard(
    title: String,
    lines: List<String>,
    netLabel: String,
    netValue: String
) {
    val colors = LocalTreasuryColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, colors.border)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.org_name_upper).uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RedPrimary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.committee_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                CameroonRedCrossSeal(size = 46.dp)
            }
            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(thickness = 2.dp, color = RedPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            lines.forEach { line ->
                Text(text = line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Row {
                Text(text = netLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = netValue,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.success
                )
            }
        }
    }
}

@Composable
private fun FormationSummaryReportSection(title: String, fs: FormationSummary) {
    val colors = LocalTreasuryColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniReportCell("Quote-part 3000/a", formatFcfa(fs.totalMaterialFee), Modifier.weight(1f))
            MiniReportCell("Achat 1500/a", formatFcfa(fs.totalPurchaseBudget), Modifier.weight(1f))
            MiniReportCell("Dép. matériel", formatFcfa(fs.totalPurchaseExpenses), Modifier.weight(1f))
            MiniReportCell("Reste achat", formatFcfa(fs.totalPurchaseRemainder), Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniReportCell("Indemn. 500/a", formatFcfa(fs.totalIndemnitiesPool), Modifier.weight(1f))
            MiniReportCell("Acq. mat. 500/a", formatFcfa(fs.totalEquipmentFund), Modifier.weight(1f))
            MiniReportCell("Caisse 500/a", formatFcfa(fs.totalCaisseShare), Modifier.weight(1f))
            MiniReportCell("Solde achat mat.", formatFcfa(fs.totalRemainingMaterial), Modifier.weight(1f))
        }
        Text(
            text = "${fs.sessionCount} session(s) • ${fs.totalTrainees} apprenant(s)",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthlyReportPreviewSheet(
    stats: MonthlyStats,
    totals: TreasuryTotals,
    onDismiss: () -> Unit
) {
    val colors = LocalTreasuryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bilan • ${MONTHS_FR[stats.month]} ${stats.year}", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("CROIX-ROUGE CAMEROUNAISE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RedPrimary)
                    Text("Bilan Mensuel - Caisse des Formateurs", style = MaterialTheme.typography.titleSmall)
                    Text("Yaoundé 5 • ${MONTHS_FR[stats.month]} ${stats.year}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
                CameroonRedCrossSeal(size = 54.dp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(thickness = 2.dp, color = RedPrimary)
            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniReportCell("Cotisations", formatFcfa(stats.cotisCollected), Modifier.weight(1f))
                MiniReportCell("Part caisse form.", formatFcfa(stats.formationSummary.totalCaisseShare), Modifier.weight(1f))
                MiniReportCell("Autres entrées", formatFcfa(stats.otherIn), Modifier.weight(1f))
                MiniReportCell("Dépenses", formatFcfa(stats.out), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniReportCell("Solde net mois", formatFcfa(stats.monthNet), Modifier.weight(1f))
                MiniReportCell("Solde global caisse", formatFcfa(totals.balance), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("État des cotisations (1 000 FCFA • début mai 2026)", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            stats.membersStatus.forEachIndexed { idx, row ->
                val statusLabel = when {
                    row.paid -> "PAYÉ (1 000 F)"
                    !row.isActiveMonth -> "NON DÛ"
                    else -> "NON PAYÉ"
                }
                val statusColor = when {
                    row.paid -> colors.success
                    !row.isActiveMonth -> colors.mutedText
                    else -> colors.danger
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (idx % 2 == 0) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.Transparent)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${idx + 1}. ${row.member.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
                }
            }

            if (stats.sessions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                FormationSummaryReportSection("Formations en premiers secours du mois", stats.formationSummary)
            }

            if (stats.otherTxs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text("Autres entrées et dépenses du mois", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                stats.otherTxs.forEach { tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("${tx.txDate} • ${TxType.fromRaw(tx.type).labelFr}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                        }
                        Text(formatFcfa(tx.amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Édité le : ${todayIso()}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                Text("Le Trésorier : $TREASURER_NAME", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnnualReportPreviewSheet(
    stats: AnnualStats,
    totals: TreasuryTotals,
    onDismiss: () -> Unit
) {
    val colors = LocalTreasuryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bilan Annuel • ${stats.year}", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("CROIX-ROUGE CAMEROUNAISE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RedPrimary)
                    Text("Bilan Annuel - Caisse des Formateurs", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Yaoundé 5 • Exercice ${stats.year}" + if (stats.year == COTIS_START_YEAR) " (mai–déc.)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
                CameroonRedCrossSeal(size = 54.dp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(thickness = 2.dp, color = RedPrimary)
            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniReportCell("Cotisations", formatFcfa(stats.totalCotis), Modifier.weight(1f))
                MiniReportCell("Part caisse form.", formatFcfa(stats.formationSummary.totalCaisseShare), Modifier.weight(1f))
                MiniReportCell("Autres entrées", formatFcfa(stats.otherIn), Modifier.weight(1f))
                MiniReportCell("Dépenses", formatFcfa(stats.totalOut), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniReportCell("Solde net année", formatFcfa(stats.yearNet), Modifier.weight(1f))
                MiniReportCell("Solde global caisse", formatFcfa(totals.balance), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Tableau annuel par formateur", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))

            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(vertical = 6.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Formateur", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(128.dp))
                    MONTHS_SHORT_FR.forEach { ms ->
                        Text(ms.take(1), fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(20.dp))
                    }
                    Text("Payé", fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(68.dp))
                    Text("Reste", fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(68.dp))
                }
                stats.rows.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier
                            .background(if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) else Color.Transparent)
                            .padding(vertical = 6.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(row.member.name, fontSize = 11.sp, modifier = Modifier.width(128.dp))
                        row.monthsPaid.forEachIndexed { mIdx, paid ->
                            val inactive = isBeforeCotisStart(stats.year, mIdx)
                            Text(
                                text = when {
                                    paid -> "✓"
                                    inactive -> "·"
                                    else -> "-"
                                },
                                fontSize = 11.sp,
                                fontWeight = if (paid) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    paid -> colors.success
                                    inactive -> colors.mutedText.copy(alpha = 0.45f)
                                    else -> colors.mutedText
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(20.dp)
                            )
                        }
                        Text(formatFcfa(row.totalPaid), fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(68.dp))
                        Text(formatFcfa(row.due), fontSize = 10.sp, color = colors.mutedText, textAlign = TextAlign.End, modifier = Modifier.width(68.dp))
                    }
                    HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                }
            }

            if (stats.sessions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                FormationSummaryReportSection("Synthèse annuelle des formations premiers secours", stats.formationSummary)
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Édité le : ${todayIso()}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                Text("Le Trésorier : $TREASURER_NAME", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MiniReportCell(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalTreasuryColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, colors.border),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            Text(label, fontSize = 9.sp, color = colors.mutedText, maxLines = 1)
            Text(value, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

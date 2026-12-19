package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DraftMaterialExpense
import com.example.data.ExpenseVoucher
import com.example.data.FORMATION_CAISSE_PER_TRAINEE
import com.example.data.FORMATION_EQUIPMENT_PER_TRAINEE
import com.example.data.FORMATION_FEE_PER_TRAINEE
import com.example.data.FORMATION_INDEMNITY_PER_TRAINEE
import com.example.data.FORMATION_PURCHASE_PER_TRAINEE
import com.example.data.FormationSessionDoc
import com.example.data.MEMBERS
import com.example.data.MaterialExpenseDoc
import com.example.data.ReportGenerator
import com.example.data.SessionBreakdown
import com.example.data.TREASURER_NAME
import com.example.data.computeSessionBreakdown
import com.example.data.formatFcfa
import com.example.data.formatShortF
import com.example.data.paidIndemnitySet
import com.example.data.toExpenseVoucher
import com.example.data.todayIso
import com.example.ui.TreasuryUiState
import com.example.ui.components.CameroonRedCrossSeal
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ExpenseVoucherPreviewSheet
import com.example.ui.components.SelectorDropdown
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalTreasuryColors
import com.example.ui.theme.RedDeep
import com.example.ui.theme.RedPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class PendingSessionExport(
    val filename: String,
    val bytes: ByteArray
)

@Composable
fun FormationsScreen(
    uiState: TreasuryUiState,
    onSaveSession: (String?, String, String, String, String, String, List<DraftMaterialExpense>, () -> Unit) -> Unit,
    onDeleteSession: (FormationSessionDoc) -> Unit,
    onAddMaterialExpense: (String, String, String, String, String, String, () -> Unit) -> Unit,
    onUpdateMaterialExpense: (String, String, String, String, String, String, () -> Unit) -> Unit,
    onDeleteMaterialExpense: (MaterialExpenseDoc) -> Unit,
    onToggleIndemnityPaid: (FormationSessionDoc, String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalTreasuryColors.current
    val summary = uiState.totals.formationSummary

    val breakdowns = remember(uiState.sessions, uiState.materialExpenses) {
        uiState.sessions
            .sortedByDescending { it.sessionDate }
            .map { computeSessionBreakdown(it, uiState.materialExpenses) }
    }

    var showSessionForm by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<FormationSessionDoc?>(null) }
    var expenseTargetSessionId by remember { mutableStateOf<String?>(null) }
    var editingExpense by remember { mutableStateOf<MaterialExpenseDoc?>(null) }
    var showExpenseForm by remember { mutableStateOf(false) }
    var pendingDeleteSession by remember { mutableStateOf<FormationSessionDoc?>(null) }
    var pendingDeleteExpense by remember { mutableStateOf<MaterialExpenseDoc?>(null) }
    var previewBreakdown by remember { mutableStateOf<SessionBreakdown?>(null) }
    var voucherToPreview by remember { mutableStateOf<ExpenseVoucher?>(null) }
    var pendingExport by remember { mutableStateOf<PendingSessionExport?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val exp = pendingExport
        if (uri != null && exp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exp.bytes) }
                onNotify("PDF de session enregistré : ${exp.filename}")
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
                onNotify("Word de session enregistré : ${exp.filename}")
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
                onNotify("Excel (CSV) de session enregistré : ${exp.filename}")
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
            // 1. Summary card for all first-aid training sessions
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(RedPrimary, RedDeep)))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.formations_title).uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = formatFcfa(summary.totalMaterialFee),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${summary.sessionCount} session(s) • ${summary.totalTrainees} apprenant(s) × 3 000 F",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(Modifier.fillMaxWidth()) {
                                FormationSummaryCell("Achat mat. (1 500/a)", formatShortF(summary.totalPurchaseBudget), Modifier.weight(1f))
                                FormationSummaryCell("Dépenses matériel", formatShortF(summary.totalPurchaseExpenses), Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth()) {
                                FormationSummaryCell("Reste achat mat.", formatShortF(summary.totalPurchaseRemainder), Modifier.weight(1f))
                                FormationSummaryCell("Indemnités (500/a)", formatShortF(summary.totalIndemnitiesPool), Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth()) {
                                FormationSummaryCell("Acq. mat. (500/a)", formatShortF(summary.totalEquipmentFund), Modifier.weight(1f))
                                FormationSummaryCell("Caisse form. (500/a)", formatShortF(summary.totalCaisseShare), Modifier.weight(1f))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Solde restant achat matériel",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = formatFcfa(summary.totalRemainingMaterial),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // 2. Barème reminder
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.infoSoft
                ) {
                    Text(
                        text = "Barème par apprenant (3 000 FCFA) : 1 500 F achat matériel • 500 F indemnités formateurs • 500 F acquisition matériel formation • 500 F caisse des formateurs.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.info,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 3. Treasurer action buttons
            if (uiState.isTreasurerUnlocked) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    editingSession = null
                                    showSessionForm = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RedPrimary, contentColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("new_session_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_new_session), style = MaterialTheme.typography.labelLarge)
                            }
                            if (uiState.sessions.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        expenseTargetSessionId = uiState.sessions.firstOrNull()?.id
                                        showExpenseForm = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("global_add_material_expense_button")
                                ) {
                                    Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_add_material_expense), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // 4. Empty state or session cards
            if (breakdowns.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_ledger_1797633504361),
                                contentDescription = stringResource(R.string.formations_empty),
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.formations_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(breakdowns, key = { it.session.id }) { sb ->
                    SessionCard(
                        breakdown = sb,
                        isTreasurer = uiState.isTreasurerUnlocked,
                        onEdit = {
                            editingSession = sb.session
                            showSessionForm = true
                        },
                        onDeleteSession = { pendingDeleteSession = sb.session },
                        onAddExpense = {
                            editingExpense = null
                            expenseTargetSessionId = sb.session.id
                            showExpenseForm = true
                        },
                        onEditExpense = { exp ->
                            editingExpense = exp
                            expenseTargetSessionId = exp.sessionId
                            showExpenseForm = true
                        },
                        onDeleteExpense = { pendingDeleteExpense = it },
                        onOpenVoucher = { exp ->
                            voucherToPreview = exp.toExpenseVoucher(sb.session.title)
                        },
                        onToggleIndemnityPaid = { memberId ->
                            onToggleIndemnityPaid(sb.session, memberId)
                        },
                        onPrintAllVouchers = {
                            val safe = safeFileToken(sb.session.title)
                            val pdfBytes = ReportGenerator.generateSessionVouchersBatchPdfBytes(sb)
                            val pages = (sb.expenses.size + 1) / 2
                            val ok = ReportGenerator.printPdfBytes(
                                context = context,
                                jobName = "Bons_de_Sortie_${safe}_${sb.session.sessionDate}",
                                pdfBytes = pdfBytes,
                                pageCount = pages
                            )
                            if (!ok) {
                                onNotify("Service d'impression indisponible sur cet appareil.")
                            }
                        },
                        onDownloadAllVouchersPdf = {
                            val safe = safeFileToken(sb.session.title)
                            val name = "Bons_de_Sortie_${safe}_${sb.session.sessionDate}.pdf"
                            pendingExport = PendingSessionExport(
                                name,
                                ReportGenerator.generateSessionVouchersBatchPdfBytes(sb)
                            )
                            savePdfLauncher.launch(name)
                        },
                        onPreview = { previewBreakdown = sb },
                        onDownloadPdf = {
                            val safe = safeFileToken(sb.session.title)
                            val name = "Bilan_Session_${safe}_${sb.session.sessionDate}.pdf"
                            pendingExport = PendingSessionExport(name, ReportGenerator.generateSessionPdfBytes(sb))
                            savePdfLauncher.launch(name)
                        },
                        onDownloadDoc = {
                            val safe = safeFileToken(sb.session.title)
                            val name = "Bilan_Session_${safe}_${sb.session.sessionDate}.doc"
                            pendingExport = PendingSessionExport(name, ReportGenerator.generateSessionDocBytes(sb))
                            saveDocLauncher.launch(name)
                        },
                        onDownloadCsv = {
                            val safe = safeFileToken(sb.session.title)
                            val name = "Bilan_Session_${safe}_${sb.session.sessionDate}.csv"
                            pendingExport = PendingSessionExport(name, ReportGenerator.generateSessionCsvBytes(sb))
                            saveCsvLauncher.launch(name)
                        },
                        onSharePdf = {
                            val safe = safeFileToken(sb.session.title)
                            val name = "Bilan_Session_${safe}_${sb.session.sessionDate}.pdf"
                            ReportGenerator.shareBytesFile(
                                context,
                                name,
                                "application/pdf",
                                ReportGenerator.generateSessionPdfBytes(sb),
                                "Bilan Session ${sb.session.title}"
                            )
                        }
                    )
                }
            }

            // 5. Global material expenses ledger section
            if (uiState.materialExpenses.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.material_expenses_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                item {
                    val sessionTitleById = uiState.sessions.associate { it.id to it.title }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            uiState.materialExpenses.forEachIndexed { idx, exp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = exp.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val expMeta = buildList {
                                            add(exp.expenseDate)
                                            add(sessionTitleById[exp.sessionId] ?: "Session")
                                            if (!exp.beneficiary.isNullOrBlank()) add(exp.beneficiary)
                                            if (!exp.invoiceRef.isNullOrBlank()) add("Fact. ${exp.invoiceRef}")
                                        }
                                        Text(
                                            text = expMeta.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.mutedText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "-${formatFcfa(exp.amount)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.danger
                                        )
                                        IconButton(
                                            onClick = {
                                                voucherToPreview = exp.toExpenseVoucher(sessionTitleById[exp.sessionId])
                                            },
                                            modifier = Modifier.testTag("voucher_mat_${exp.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.ReceiptLong,
                                                contentDescription = "Bon de sortie",
                                                tint = colors.info,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (uiState.isTreasurerUnlocked) {
                                            IconButton(
                                                onClick = {
                                                    editingExpense = exp
                                                    expenseTargetSessionId = exp.sessionId
                                                    showExpenseForm = true
                                                },
                                                modifier = Modifier.testTag("edit_mat_${exp.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Edit,
                                                    contentDescription = "Modifier cette dépense matériel",
                                                    tint = colors.info,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(onClick = { pendingDeleteExpense = exp }) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Supprimer cette dépense matériel",
                                                    tint = colors.danger,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (idx < uiState.materialExpenses.lastIndex) {
                                    HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showSessionForm) {
        SessionFormSheet(
            existing = editingSession,
            isBusy = uiState.isBusy,
            onSave = { title, date, trainees, trainers, notes, initialExpenses ->
                onSaveSession(
                    editingSession?.id,
                    title,
                    date,
                    trainees,
                    trainers,
                    notes,
                    initialExpenses
                ) {
                    showSessionForm = false
                    editingSession = null
                }
            },
            onDismiss = {
                showSessionForm = false
                editingSession = null
            }
        )
    }

    if (showExpenseForm && uiState.sessions.isNotEmpty()) {
        val currentEditing = editingExpense
        MaterialExpenseFormSheet(
            sessions = uiState.sessions,
            initialSessionId = currentEditing?.sessionId ?: expenseTargetSessionId ?: uiState.sessions.first().id,
            existing = currentEditing,
            isBusy = uiState.isBusy,
            onSave = { sessionId, label, amount, date, beneficiary, invoiceRef ->
                if (currentEditing == null) {
                    onAddMaterialExpense(sessionId, label, amount, date, beneficiary, invoiceRef) {
                        showExpenseForm = false
                        expenseTargetSessionId = null
                    }
                } else {
                    onUpdateMaterialExpense(currentEditing.id, label, amount, date, beneficiary, invoiceRef) {
                        showExpenseForm = false
                        editingExpense = null
                        expenseTargetSessionId = null
                    }
                }
            },
            onDismiss = {
                showExpenseForm = false
                editingExpense = null
                expenseTargetSessionId = null
            }
        )
    }

    pendingDeleteSession?.let { ses ->
        ConfirmActionDialog(
            title = "Supprimer la session",
            message = "Voulez-vous supprimer « ${ses.title} » ainsi que toutes les dépenses matériel liées ?",
            confirmLabel = "Supprimer",
            onConfirm = {
                onDeleteSession(ses)
                pendingDeleteSession = null
            },
            onDismiss = { pendingDeleteSession = null }
        )
    }

    pendingDeleteExpense?.let { exp ->
        ConfirmActionDialog(
            title = "Supprimer la dépense matériel",
            message = "Voulez-vous supprimer « ${exp.label} » (${formatFcfa(exp.amount)}) ?",
            confirmLabel = "Supprimer",
            onConfirm = {
                onDeleteMaterialExpense(exp)
                pendingDeleteExpense = null
            },
            onDismiss = { pendingDeleteExpense = null }
        )
    }

    previewBreakdown?.let { sb ->
        SessionReportPreviewSheet(
            breakdown = sb,
            onOpenVoucher = { exp ->
                voucherToPreview = exp.toExpenseVoucher(sb.session.title)
            },
            onDismiss = { previewBreakdown = null }
        )
    }

    voucherToPreview?.let { voucher ->
        ExpenseVoucherPreviewSheet(
            voucher = voucher,
            onNotify = onNotify,
            onDismiss = { voucherToPreview = null }
        )
    }
}

@Composable
private fun FormationSummaryCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(end = 4.dp)) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.84f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionCard(
    breakdown: SessionBreakdown,
    isTreasurer: Boolean,
    onEdit: () -> Unit,
    onDeleteSession: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (MaterialExpenseDoc) -> Unit,
    onDeleteExpense: (MaterialExpenseDoc) -> Unit,
    onOpenVoucher: (MaterialExpenseDoc) -> Unit,
    onToggleIndemnityPaid: (String) -> Unit,
    onPrintAllVouchers: () -> Unit,
    onDownloadAllVouchersPdf: () -> Unit,
    onPreview: () -> Unit,
    onDownloadPdf: () -> Unit,
    onDownloadDoc: () -> Unit,
    onDownloadCsv: () -> Unit,
    onSharePdf: () -> Unit
) {
    val colors = LocalTreasuryColors.current
    val ses = breakdown.session
    val paidIds = remember(ses.paidIndemnityIds) { ses.paidIndemnitySet() }
    val paidAmount = paidIds.size * breakdown.indemnityPerTrainer
    val remainingIndemnities = (breakdown.indemnitiesPool - paidAmount).coerceAtLeast(0L)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ses.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${ses.sessionDate} • ${ses.traineeCount} apprenants • ${ses.trainerCount} formateur(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    if (!ses.notes.isNullOrBlank()) {
                        Text(
                            text = ses.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                }
                if (isTreasurer) {
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, contentDescription = "Modifier la session", tint = colors.info, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDeleteSession) {
                            Icon(Icons.Filled.Delete, contentDescription = "Supprimer la session", tint = colors.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Total highlight strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Frais matériel (${ses.traineeCount} × 3 000 F)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = formatFcfa(breakdown.totalMaterialFee),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = RedPrimary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Exact 3 000 FCFA breakdown rows
            BreakdownRow("Achat matériel (1 500 × ${ses.traineeCount})", formatFcfa(breakdown.purchaseBudget), MaterialTheme.colorScheme.onSurface)
            BreakdownRow("  Dépenses matériel (saisie manuelle)", "-${formatFcfa(breakdown.purchaseExpenses)}", colors.danger)
            BreakdownRow(
                label = "  Reste achat matériel",
                value = formatFcfa(breakdown.purchaseRemainder),
                valueColor = if (breakdown.purchaseRemainder >= 0L) colors.success else colors.danger,
                bold = true
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = colors.border.copy(alpha = 0.6f))
            BreakdownRow(
                label = "Indemnités formateurs (500 × ${ses.traineeCount})",
                value = formatFcfa(breakdown.indemnitiesPool),
                valueColor = MaterialTheme.colorScheme.onSurface
            )
            val indemnityNote = if (breakdown.indemnityRemainder > 0L) {
                "  Soit ${formatFcfa(breakdown.indemnityPerTrainer)} / formateur (reste ${formatFcfa(breakdown.indemnityRemainder)})"
            } else {
                "  Soit ${formatFcfa(breakdown.indemnityPerTrainer)} / formateur"
            }
            Text(text = indemnityNote, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
            Spacer(modifier = Modifier.height(4.dp))
            BreakdownRow("Acquisition matériel formation (500 × ${ses.traineeCount})", formatFcfa(breakdown.equipmentFund), colors.info)
            BreakdownRow("Caisse des formateurs (500 × ${ses.traineeCount})", formatFcfa(breakdown.caisseShare), colors.success)
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = colors.border.copy(alpha = 0.6f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Solde restant achat matériel",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
                StatusBadge(
                    text = formatFcfa(breakdown.remainingMaterialTotal),
                    backgroundColor = if (breakdown.remainingMaterialTotal >= 0L) colors.successSoft else colors.dangerSoft,
                    contentColor = if (breakdown.remainingMaterialTotal >= 0L) colors.success else colors.danger
                )
            }

            // Session material expenses sub-section
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, colors.border.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Dépenses matériel (${breakdown.expenses.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isTreasurer) {
                            TextButton(onClick = onAddExpense) {
                                Text("+ Ajouter", color = RedPrimary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (breakdown.expenses.isEmpty()) {
                        Text(
                            text = "Aucune dépense matériel enregistrée pour cette session.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    } else {
                        breakdown.expenses.forEach { exp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val subParts = buildList {
                                        add(exp.expenseDate)
                                        if (!exp.beneficiary.isNullOrBlank()) add(exp.beneficiary)
                                        if (!exp.invoiceRef.isNullOrBlank()) add("Fact. ${exp.invoiceRef}")
                                    }
                                    Text(subParts.joinToString(" • "), style = MaterialTheme.typography.labelSmall, color = colors.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("-${formatFcfa(exp.amount)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = colors.danger)
                                    IconButton(
                                        onClick = { onOpenVoucher(exp) },
                                        modifier = Modifier.testTag("session_voucher_${exp.id}")
                                    ) {
                                        Icon(Icons.Filled.ReceiptLong, contentDescription = "Bon de sortie", tint = colors.info, modifier = Modifier.size(18.dp))
                                    }
                                    if (isTreasurer) {
                                        IconButton(
                                            onClick = { onEditExpense(exp) },
                                            modifier = Modifier.testTag("session_edit_exp_${exp.id}")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Modifier la dépense", tint = colors.info, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { onDeleteExpense(exp) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = colors.danger, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPrintAllVouchers,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("session_print_all_vouchers_${ses.id}")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Imprimer bons (${breakdown.expenses.size})", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onDownloadAllVouchersPdf,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("session_pdf_all_vouchers_${ses.id}")
                            ) {
                                Text("PDF 2/p", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Trainer indemnity payment tracking sub-section
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, colors.border.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Suivi des indemnités",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StatusBadge(
                            text = "${paidIds.size} / ${ses.trainerCount} payé(s)",
                            backgroundColor = if (paidIds.size >= ses.trainerCount) colors.successSoft else colors.infoSoft,
                            contentColor = if (paidIds.size >= ses.trainerCount) colors.success else colors.info
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Reste à verser : ${formatFcfa(remainingIndemnities)} (${formatFcfa(breakdown.indemnityPerTrainer)} / formateur)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MEMBERS.forEach { member ->
                            val isPaid = paidIds.contains(member.id)
                            val shortName = member.name.substringBefore(" ")
                            FilterChip(
                                selected = isPaid,
                                onClick = { if (isTreasurer) onToggleIndemnityPaid(member.id) },
                                enabled = isTreasurer || isPaid,
                                label = {
                                    Text(
                                        text = shortName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isPaid) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isPaid) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.successSoft,
                                    selectedLabelColor = colors.success,
                                    selectedLeadingIconColor = colors.success
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("indemnity_chip_${ses.id}_${member.id}")
                            )
                        }
                    }
                }
            }

            // Direct per-session downloadable reports
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Bilan téléchargeable de la session",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onDownloadPdf,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RedPrimary, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.btn_pdf), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onDownloadDoc,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Word", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onDownloadCsv,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.btn_excel), style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Aperçu du bilan", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.btn_share), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Bold,
            color = valueColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionFormSheet(
    existing: FormationSessionDoc?,
    isBusy: Boolean,
    onSave: (String, String, String, String, String, List<DraftMaterialExpense>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalTreasuryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var date by remember { mutableStateOf(existing?.sessionDate ?: todayIso()) }
    var traineesStr by remember { mutableStateOf(existing?.traineeCount?.toString() ?: "") }
    var trainersStr by remember { mutableStateOf(existing?.trainerCount?.toString() ?: "4") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var draftNextId by remember { mutableStateOf(2L) }
    var draftExpenses by remember {
        mutableStateOf(listOf(DraftMaterialExpense(id = 1L)))
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val n = traineesStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val f = trainersStr.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
    val totalFee = n * FORMATION_FEE_PER_TRAINEE
    val purchaseBudget = n * FORMATION_PURCHASE_PER_TRAINEE
    val manualExp = if (existing == null) {
        draftExpenses.sumOf { it.amountStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L }
    } else 0L
    val nonEmptyExpenseCount = if (existing == null) {
        draftExpenses.count { (it.amountStr.toLongOrNull() ?: 0L) > 0L }
    } else 0
    val purchaseRemaining = purchaseBudget - manualExp
    val indemnities = n * FORMATION_INDEMNITY_PER_TRAINEE
    val indemnityEach = if (trainersStr.toLongOrNull() ?: 0L > 0L) indemnities / f else 0L
    val indemnityRem = if (trainersStr.toLongOrNull() ?: 0L > 0L) indemnities % f else 0L
    val equipment = n * FORMATION_EQUIPMENT_PER_TRAINEE
    val caisse = n * FORMATION_CAISSE_PER_TRAINEE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Nouvelle session de formation" else "Modifier la session",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(160) },
                label = { Text("Intitulé de la session") },
                placeholder = { Text("Ex. : Session PSC1 - Cohorte 1") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("session_title_input")
            )

            OutlinedTextField(
                value = date,
                onValueChange = {},
                readOnly = true,
                label = { Text("Date de la session") },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Filled.DateRange, contentDescription = "Choisir une date")
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = traineesStr,
                    onValueChange = { traineesStr = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text("Nb apprenants") },
                    placeholder = { Text("Ex. : 20") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("session_trainees_input")
                )
                OutlinedTextField(
                    value = trainersStr,
                    onValueChange = { trainersStr = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Nb formateurs") },
                    placeholder = { Text("Ex. : 4") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("session_trainers_input")
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Lieu ou notes (optionnel)") },
                placeholder = { Text("Ex. : Siège Yaoundé 5") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (existing == null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Dépenses matériel (saisie manuelle, plusieurs lignes possibles)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        draftExpenses.forEachIndexed { idx, draft ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Dépense #${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = RedPrimary
                                        )
                                        if (draftExpenses.size > 1) {
                                            IconButton(
                                                onClick = {
                                                    draftExpenses = draftExpenses.filterNot { it.id == draft.id }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Retirer cette ligne",
                                                    tint = colors.danger,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = draft.label,
                                        onValueChange = { txt ->
                                            val clipped = txt.take(160)
                                            draftExpenses = draftExpenses.map {
                                                if (it.id == draft.id) it.copy(label = clipped) else it
                                            }
                                        },
                                        label = { Text("Désignation (matériel acheté)") },
                                        placeholder = { Text("Ex. : Bandages, compresses, gants") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("session_draft_exp_label_$idx")
                                    )
                                    OutlinedTextField(
                                        value = draft.amountStr,
                                        onValueChange = { txt ->
                                            val digits = txt.filter { ch -> ch.isDigit() }.take(9)
                                            draftExpenses = draftExpenses.map {
                                                if (it.id == draft.id) it.copy(amountStr = digits) else it
                                            }
                                        },
                                        label = { Text("Montant dépensé (FCFA)") },
                                        placeholder = { Text("Ex. : 18000") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("session_draft_exp_amount_$idx")
                                    )
                                    OutlinedTextField(
                                        value = draft.beneficiary,
                                        onValueChange = { txt ->
                                            val clipped = txt.take(100)
                                            draftExpenses = draftExpenses.map {
                                                if (it.id == draft.id) it.copy(beneficiary = clipped) else it
                                            }
                                        },
                                        label = { Text("Bénéficiaire / fournisseur (optionnel)") },
                                        placeholder = { Text("Ex. : Pharmacie Centrale") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("session_draft_exp_beneficiary_$idx")
                                    )
                                    OutlinedTextField(
                                        value = draft.invoiceRef,
                                        onValueChange = { txt ->
                                            val clipped = txt.take(60)
                                            draftExpenses = draftExpenses.map {
                                                if (it.id == draft.id) it.copy(invoiceRef = clipped) else it
                                            }
                                        },
                                        label = { Text("N° facture / reçu (optionnel)") },
                                        placeholder = { Text("Ex. : FACT-014") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("session_draft_exp_invoice_$idx")
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                draftExpenses = draftExpenses + DraftMaterialExpense(id = draftNextId)
                                draftNextId++
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("session_add_draft_expense_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ajouter une autre dépense matériel", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Live calculation preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Aperçu du calcul (3 000 FCFA × $n apprenants)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = RedPrimary
                    )
                    BreakdownRow("Total quote-part matériel", formatFcfa(totalFee), RedPrimary, bold = true)
                    BreakdownRow("• Achat matériel (1 500 F)", formatFcfa(purchaseBudget), MaterialTheme.colorScheme.onSurface)
                    if (existing == null) {
                        BreakdownRow("• Dépenses matériel ($nonEmptyExpenseCount ligne(s))", "-${formatFcfa(manualExp)}", colors.danger)
                        BreakdownRow(
                            "• Solde restant achat matériel",
                            formatFcfa(purchaseRemaining),
                            if (purchaseRemaining >= 0L) colors.success else colors.danger,
                            bold = true
                        )
                    }
                    BreakdownRow(
                        "• Indemnités formateurs (500 F)",
                        "${formatFcfa(indemnities)} (${formatFcfa(indemnityEach)}/f)",
                        MaterialTheme.colorScheme.onSurface
                    )
                    if (indemnityRem > 0L) {
                        Text("  Reste d'arrondi indemnités : ${formatFcfa(indemnityRem)}", style = MaterialTheme.typography.labelSmall, color = colors.warningText)
                    }
                    BreakdownRow("• Acquisition matériel (500 F)", formatFcfa(equipment), colors.info)
                    BreakdownRow("• Caisse des formateurs (500 F)", formatFcfa(caisse), colors.success)
                }
            }

            Button(
                onClick = {
                    onSave(title, date, traineesStr, trainersStr, notes, draftExpenses)
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RedPrimary, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("save_session_button")
            ) {
                Text(if (existing == null) "Enregistrer la session" else "Mettre à jour la session")
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        date = fmt.format(Date(millis))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialExpenseFormSheet(
    sessions: List<FormationSessionDoc>,
    initialSessionId: String,
    existing: MaterialExpenseDoc? = null,
    isBusy: Boolean,
    onSave: (String, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedSessionId by remember(existing?.id, initialSessionId) {
        mutableStateOf(existing?.sessionId ?: initialSessionId)
    }
    var label by remember(existing?.id) { mutableStateOf(existing?.label ?: "") }
    var amount by remember(existing?.id) { mutableStateOf(existing?.amount?.toString() ?: "") }
    var beneficiary by remember(existing?.id) { mutableStateOf(existing?.beneficiary ?: "") }
    var invoiceRef by remember(existing?.id) { mutableStateOf(existing?.invoiceRef ?: "") }
    var date by remember(existing?.id) { mutableStateOf(existing?.expenseDate ?: todayIso()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedSessionLabel = sessions.firstOrNull { it.id == selectedSessionId }?.title ?: sessions.first().title

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Dépense achat matériel" else "Modifier la dépense matériel",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            if (existing == null) {
                Text("Session de formation concernée", style = MaterialTheme.typography.labelMedium)
                SelectorDropdown(
                    selectedLabel = selectedSessionLabel,
                    options = sessions.map { it.id to "${it.title} (${it.sessionDate})" },
                    onSelected = { selectedSessionId = it },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "Session : $selectedSessionLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalTreasuryColors.current.mutedText
                )
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(160) },
                label = { Text("Désignation / matériel acheté") },
                placeholder = { Text("Ex. : Bandages, gants, compresses") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("material_expense_label_input")
            )

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { ch -> ch.isDigit() }.take(9) },
                label = { Text("Montant (en FCFA)") },
                placeholder = { Text("Ex. : 12000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("material_expense_amount_input")
            )

            OutlinedTextField(
                value = beneficiary,
                onValueChange = { beneficiary = it.take(100) },
                label = { Text("Bénéficiaire / fournisseur (optionnel)") },
                placeholder = { Text("Ex. : Pharmacie Centrale") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("material_expense_beneficiary_input")
            )

            OutlinedTextField(
                value = invoiceRef,
                onValueChange = { invoiceRef = it.take(60) },
                label = { Text("N° facture / reçu (optionnel)") },
                placeholder = { Text("Ex. : FACT-2026-014") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("material_expense_invoice_input")
            )

            OutlinedTextField(
                value = date,
                onValueChange = {},
                readOnly = true,
                label = { Text("Date d'achat") },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Filled.DateRange, contentDescription = "Choisir une date")
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onSave(selectedSessionId, label, amount, date, beneficiary, invoiceRef) },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RedPrimary, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("save_material_expense_button")
            ) {
                Text(if (existing == null) "Enregistrer la dépense matériel" else "Mettre à jour la dépense matériel")
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        date = fmt.format(Date(millis))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionReportPreviewSheet(
    breakdown: SessionBreakdown,
    onOpenVoucher: ((MaterialExpenseDoc) -> Unit)? = null,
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
                Text("Bilan de Session", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("CROIX-ROUGE CAMEROUNAISE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RedPrimary)
                    Text(breakdown.session.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${breakdown.session.sessionDate} • ${breakdown.session.traineeCount} appr. • ${breakdown.session.trainerCount} form.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
                CameroonRedCrossSeal(size = 52.dp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(thickness = 2.dp, color = RedPrimary)
            Spacer(modifier = Modifier.height(10.dp))

            BreakdownRow("Quote-part matériel (3 000 × ${breakdown.session.traineeCount})", formatFcfa(breakdown.totalMaterialFee), RedPrimary, bold = true)
            BreakdownRow("Enveloppe achat matériel (1 500 F)", formatFcfa(breakdown.purchaseBudget), MaterialTheme.colorScheme.onSurface)
            BreakdownRow("Dépenses achat matériel (manuel)", "-${formatFcfa(breakdown.purchaseExpenses)}", colors.danger)
            BreakdownRow("Reste achat matériel", formatFcfa(breakdown.purchaseRemainder), if (breakdown.purchaseRemainder >= 0L) colors.success else colors.danger, bold = true)
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = colors.border)
            BreakdownRow("Indemnités formateurs (500 F)", formatFcfa(breakdown.indemnitiesPool), MaterialTheme.colorScheme.onSurface)
            Text(
                text = "Part/formateur : ${formatFcfa(breakdown.indemnityPerTrainer)} • Reste arrondi : ${formatFcfa(breakdown.indemnityRemainder)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText
            )
            Spacer(modifier = Modifier.height(4.dp))
            BreakdownRow("Acquisition matériel formation (500 F)", formatFcfa(breakdown.equipmentFund), colors.info)
            BreakdownRow("Caisse des formateurs (500 F)", formatFcfa(breakdown.caisseShare), colors.success)
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = colors.border)
            BreakdownRow("Solde restant achat matériel", formatFcfa(breakdown.remainingMaterialTotal), if (breakdown.remainingMaterialTotal >= 0L) colors.success else colors.danger, bold = true)

            if (breakdown.expenses.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text("Dépenses liées à l'achat du matériel", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                breakdown.expenses.forEach { exp ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exp.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(exp.expenseDate, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatFcfa(exp.amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            if (onOpenVoucher != null) {
                                IconButton(onClick = { onOpenVoucher(exp) }) {
                                    Icon(
                                        Icons.Filled.ReceiptLong,
                                        contentDescription = "Bon de sortie",
                                        tint = colors.info,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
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

fun safeFileToken(raw: String): String =
    raw.trim()
        .replace(Regex("[^a-zA-Z0-9]+"), "_")
        .trim('_')
        .take(28)
        .ifBlank { "session" }

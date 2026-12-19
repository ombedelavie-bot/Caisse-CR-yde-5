package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.COTISATION_MENSUELLE
import com.example.data.MEMBERS
import com.example.data.MONTHS_FR
import com.example.data.MemberInfo
import com.example.data.activeCotisMonthsForYear
import com.example.data.formatFcfa
import com.example.data.isBeforeCotisStart
import com.example.data.payKey
import com.example.ui.TreasuryUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SelectorDropdown
import com.example.ui.components.StatusBadge
import com.example.ui.components.TreasurerTagBadge
import com.example.ui.theme.LocalTreasuryColors
import com.example.ui.theme.RedPrimary

@Composable
fun CotisationsScreen(
    uiState: TreasuryUiState,
    selectedMonth: Int,
    selectedYear: Int,
    availableYears: List<Int>,
    onMonthSelected: (Int) -> Unit,
    onYearSelected: (Int) -> Unit,
    onMemberClick: (MemberInfo) -> Unit,
    onMarkPaid: (Int, Int, MemberInfo) -> Unit,
    onRemovePaid: (Int, Int, MemberInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTreasuryColors.current
    var pendingDeleteMember by remember { mutableStateOf<MemberInfo?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SelectorDropdown(
                        selectedLabel = MONTHS_FR[selectedMonth],
                        options = MONTHS_FR.mapIndexed { idx, name -> idx to name },
                        onSelected = onMonthSelected,
                        modifier = Modifier.weight(1f)
                    )
                    SelectorDropdown(
                        selectedLabel = selectedYear.toString(),
                        options = availableYears.map { it to it.toString() },
                        onSelected = onYearSelected,
                        modifier = Modifier.width(112.dp)
                    )
                }
            }

            if (isBeforeCotisStart(selectedYear, selectedMonth)) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = statusColors.warningSoft
                    ) {
                        Text(
                            text = "Les cotisations ont commencé en mai 2026. Ce mois est antérieur au démarrage des cotisations (non dû).",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColors.warningText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (!uiState.isTreasurerUnlocked) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = statusColors.infoSoft
                    ) {
                        Text(
                            text = stringResource(R.string.viewer_notice),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColors.info,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, statusColors.border.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        MEMBERS.forEachIndexed { idx, member ->
                            val paid = uiState.paymentsByKey.containsKey(
                                payKey(selectedYear, selectedMonth, member.id)
                            )
                            val activeMonths = activeCotisMonthsForYear(selectedYear)
                            val activeTotal = activeMonths.size
                            val yearPaidMonths = (0..11).count { m ->
                                uiState.paymentsByKey.containsKey(payKey(selectedYear, m, member.id))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onMemberClick(member) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatar(name = member.name, paid = paid)
                                    Spacer(modifier = Modifier.width(11.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = member.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (member.isTreasurer) TreasurerTagBadge()
                                        }
                                        val monthLabel = if (activeTotal > 0) "$yearPaidMonths/$activeTotal mois actifs" else "$yearPaidMonths mois payés"
                                        Text(
                                            text = "$monthLabel en $selectedYear • ${formatFcfa(yearPaidMonths * COTISATION_MENSUELLE)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColors.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (uiState.isTreasurerUnlocked) {
                                    if (paid) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge(
                                                text = stringResource(R.string.badge_paid_check),
                                                backgroundColor = statusColors.successSoft,
                                                contentColor = statusColors.success
                                            )
                                            IconButton(
                                                onClick = { pendingDeleteMember = member },
                                                modifier = Modifier.testTag("delete_payment_${member.id}")
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = statusColors.dangerSoft
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Delete,
                                                        contentDescription = stringResource(R.string.cd_delete_payment),
                                                        tint = statusColors.danger,
                                                        modifier = Modifier
                                                            .padding(6.dp)
                                                            .size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = { onMarkPaid(selectedYear, selectedMonth, member) },
                                            enabled = !uiState.isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = RedPrimary,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("validate_payment_${member.id}")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.btn_validate_fee),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                } else {
                                    StatusBadge(
                                        text = if (paid) "Payé (1 000 F)" else stringResource(R.string.badge_unpaid),
                                        backgroundColor = if (paid) statusColors.successSoft else statusColors.dangerSoft,
                                        contentColor = if (paid) statusColors.success else statusColors.danger
                                    )
                                }
                            }
                            if (idx < MEMBERS.lastIndex) {
                                HorizontalDivider(color = statusColors.border.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    pendingDeleteMember?.let { member ->
        ConfirmActionDialog(
            title = "Supprimer la cotisation",
            message = "Voulez-vous vraiment supprimer la cotisation de ${member.name} pour ${MONTHS_FR[selectedMonth]} $selectedYear (1 000 FCFA) ?",
            confirmLabel = "Supprimer",
            onConfirm = {
                onRemovePaid(selectedYear, selectedMonth, member)
                pendingDeleteMember = null
            },
            onDismiss = { pendingDeleteMember = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberYearBottomSheet(
    member: MemberInfo,
    initialYear: Int,
    availableYears: List<Int>,
    uiState: TreasuryUiState,
    onMarkPaid: (Int, Int, MemberInfo) -> Unit,
    onRemovePaid: (Int, Int, MemberInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val statusColors = LocalTreasuryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var modalYear by remember(member.id) { mutableIntStateOf(initialYear) }
    var pendingDeleteMonth by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = member.role,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.mutedText
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cotisation de 1 000 FCFA / mois",
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.mutedText,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                SelectorDropdown(
                    selectedLabel = modalYear.toString(),
                    options = availableYears.map { it to it.toString() },
                    onSelected = { modalYear = it },
                    modifier = Modifier.width(106.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (uiState.isTreasurerUnlocked)
                    "Touchez un mois pour valider ou supprimer le paiement de 1 000 FCFA."
                else
                    "Consultation de l'historique des paiements sur les douze mois de l'année.",
                style = MaterialTheme.typography.bodySmall,
                color = statusColors.mutedText
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 3 x 4 grid of months
            for (rowIdx in 0 until 4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (colIdx in 0 until 3) {
                        val m = rowIdx * 3 + colIdx
                        val paid = uiState.paymentsByKey.containsKey(payKey(modalYear, m, member.id))
                        val inactive = isBeforeCotisStart(modalYear, m)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (uiState.isTreasurerUnlocked) {
                                        Modifier.clickable {
                                            if (paid) pendingDeleteMonth = m
                                            else onMarkPaid(modalYear, m, member)
                                        }
                                    } else Modifier
                                ),
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                paid -> statusColors.successSoft
                                inactive -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.5.dp,
                                when {
                                    paid -> statusColors.success
                                    inactive -> statusColors.border.copy(alpha = 0.5f)
                                    else -> statusColors.border
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = MONTHS_FR[m],
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        paid -> statusColors.success
                                        inactive -> statusColors.mutedText
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = when {
                                        paid -> "1 000 F ✓"
                                        inactive -> "Non dû"
                                        else -> "Impayé"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (paid) statusColors.success else statusColors.mutedText,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteMonth?.let { m ->
        ConfirmActionDialog(
            title = "Supprimer la cotisation",
            message = "Voulez-vous vraiment supprimer la cotisation de ${member.name} pour ${MONTHS_FR[m]} $modalYear (1 000 FCFA) ?",
            confirmLabel = "Supprimer",
            onConfirm = {
                onRemovePaid(modalYear, m, member)
                pendingDeleteMonth = null
            },
            onDismiss = { pendingDeleteMonth = null }
        )
    }
}

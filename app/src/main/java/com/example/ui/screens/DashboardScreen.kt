package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.COTISATION_MENSUELLE
import com.example.data.MEMBERS
import com.example.data.MONTHS_FR
import com.example.data.MONTHS_SHORT_FR
import com.example.data.MemberInfo
import com.example.data.formatFcfa
import com.example.data.formatShortF
import com.example.data.isBeforeCotisStart
import com.example.data.payKey
import com.example.ui.TreasuryUiState
import com.example.ui.components.MemberAvatar
import com.example.ui.components.StatusBadge
import com.example.ui.components.TreasurerTagBadge
import com.example.ui.theme.LocalTreasuryColors
import com.example.ui.theme.RedDeep
import com.example.ui.theme.RedPrimary
import com.example.ui.theme.SuccessGreenBright

@Composable
fun DashboardScreen(
    uiState: TreasuryUiState,
    currentYear: Int,
    currentMonth: Int,
    onSeeAllCotisations: () -> Unit,
    onOpenFormations: () -> Unit,
    onMemberClick: (MemberInfo) -> Unit,
    onMonthBarClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTreasuryColors.current

    val yearCotis = (0..11).sumOf { m ->
        MEMBERS.count { uiState.paymentsByKey.containsKey(payKey(currentYear, m, it.id)) } * COTISATION_MENSUELLE
    }
    val monthCounts = (0..11).map { m ->
        MEMBERS.count { uiState.paymentsByKey.containsKey(payKey(currentYear, m, it.id)) }
    }
    val currentMonthPaidCount = monthCounts.getOrElse(currentMonth) { 0 }
    val progressTarget = currentMonthPaidCount.toFloat() / MEMBERS.size.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(dampingRatio = 0.8f),
        label = "monthProgress"
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Balance Card with oversized + watermark
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(RedPrimary, RedDeep)
                            )
                        )
                ) {
                    Text(
                        text = "+",
                        fontSize = 164.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 18.dp, y = (-38).dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.hero_balance_label).uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatFcfa(uiState.totals.balance),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            modifier = Modifier.testTag("dash_total_balance")
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HeroStatItem(
                                    label = "Cotisations ($currentYear)",
                                    value = formatShortF(yearCotis),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStatItem(
                                    label = stringResource(R.string.stat_material_share),
                                    value = formatShortF(uiState.totals.formationSummary.totalMaterialFee),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HeroStatItem(
                                    label = stringResource(R.string.stat_caisse_from_formations),
                                    value = formatShortF(uiState.totals.formationSummary.totalCaisseShare),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStatItem(
                                    label = stringResource(R.string.stat_material_remaining),
                                    value = formatShortF(uiState.totals.formationSummary.totalRemainingMaterial),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HeroStatItem(
                                    label = stringResource(R.string.stat_other_in),
                                    value = formatShortF(uiState.totals.otherIn),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStatItem(
                                    label = stringResource(R.string.stat_expenses),
                                    value = formatShortF(uiState.totals.totalOut),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 1b. Quick shortcut to Formations & Matériel (3 000 F / apprenant)
            item {
                val fSum = uiState.totals.formationSummary
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenFormations() }
                        .testTag("dashboard_open_formations_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, statusColors.border.copy(alpha = 0.8f)),
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(statusColors.dangerSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.School,
                                contentDescription = null,
                                tint = RedPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Formations & Matériel (3 000 F / apprenant)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (fSum.sessionCount == 0) {
                                    "Aucune session — appuyez pour enregistrer"
                                } else {
                                    "${fSum.sessionCount} session(s) • ${fSum.totalTrainees} apprenant(s)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Ouvrir Formations",
                            tint = RedPrimary
                        )
                    }
                }
            }

            // 2. Current Month Recovery Progress Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, statusColors.border.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recouvrement • ${MONTHS_FR[currentMonth]} $currentYear",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(
                                text = "$currentMonthPaidCount / 7 payés",
                                backgroundColor = statusColors.successSoft,
                                contentColor = statusColors.success
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(statusColors.trackBackground)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(statusColors.success, SuccessGreenBright)
                                        )
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Encaissé : ${formatFcfa(currentMonthPaidCount * COTISATION_MENSUELLE)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.expected_monthly),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 3. 12-Month Bar Chart Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, statusColors.border.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Évolution des cotisations ($currentYear)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (currentYear == 2026) {
                                    Text(
                                        text = stringResource(R.string.cotis_start_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColors.mutedText
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.max_monthly),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.mutedText
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(108.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            monthCounts.forEachIndexed { monthIdx, count ->
                                val isInactive = isBeforeCotisStart(currentYear, monthIdx)
                                val targetRatio = (count.toFloat() / MEMBERS.size.toFloat()).coerceIn(0f, 1f)
                                val barFraction by animateFloatAsState(
                                    targetValue = targetRatio,
                                    animationSpec = spring(dampingRatio = 0.78f),
                                    label = "bar_$monthIdx"
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onMonthBarClick(monthIdx) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(82.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isInactive) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        if (barFraction > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .fillMaxHeight(barFraction)
                                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                    .background(
                                                        if (count == MEMBERS.size) statusColors.success
                                                        else RedPrimary
                                                    )
                                            )
                                        } else if (isInactive) {
                                            Text(
                                                text = "–",
                                                fontSize = 10.sp,
                                                color = statusColors.mutedText.copy(alpha = 0.5f),
                                                modifier = Modifier.padding(bottom = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = MONTHS_SHORT_FR[monthIdx].take(1),
                                        fontSize = 10.sp,
                                        fontWeight = if (monthIdx == currentMonth) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = when {
                                            monthIdx == currentMonth -> RedPrimary
                                            isInactive -> statusColors.mutedText.copy(alpha = 0.45f)
                                            else -> statusColors.mutedText
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Section header + Quick 7 Trainers Status Card
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.situation_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onSeeAllCotisations,
                        modifier = Modifier.testTag("see_all_cotisations_button")
                    ) {
                        Text(
                            text = stringResource(R.string.see_all),
                            color = RedPrimary,
                            style = MaterialTheme.typography.labelMedium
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
                                payKey(currentYear, currentMonth, member.id)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onMemberClick(member) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    MemberAvatar(name = member.name, paid = paid)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                        Text(
                                            text = member.role,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = statusColors.mutedText
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusBadge(
                                    text = if (paid) stringResource(R.string.badge_paid) else stringResource(R.string.badge_pending),
                                    backgroundColor = if (paid) statusColors.successSoft else statusColors.dangerSoft,
                                    contentColor = if (paid) statusColors.success else statusColors.danger
                                )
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
}

@Composable
private fun HeroStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 2,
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

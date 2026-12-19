package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MemberInfo
import com.example.data.TREASURER_EMAIL
import com.example.data.TransactionDoc
import com.example.data.TreasuryRepository
import com.example.data.TxType
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.ui.AppTab
import com.example.ui.DataSyncState
import com.example.ui.TreasuryViewModel
import com.example.ui.components.CameroonRedCrossSeal
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BilansScreen
import com.example.ui.screens.CaisseScreen
import com.example.ui.screens.CotisationsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FormationsScreen
import com.example.ui.screens.MemberYearBottomSheet
import com.example.ui.screens.TransactionFormSheet
import com.example.ui.screens.TreasurerSettingsSheet
import com.example.ui.theme.CaisseTheme
import com.example.ui.theme.LocalTreasuryColors
import com.example.ui.theme.RedPrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CaisseTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedTreasuryApp(
                currentUserId = user.uid,
                displayName = user.displayName ?: user.email ?: "Formateur"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedTreasuryApp(
    currentUserId: String,
    displayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val statusColors = LocalTreasuryColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    val vm: TreasuryViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TreasuryViewModel(TreasuryRepository(db), displayName)
            }
        }
    )

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val cotisMonth by vm.cotisMonth.collectAsStateWithLifecycle()
    val cotisYear by vm.cotisYear.collectAsStateWithLifecycle()
    val bilanMonth by vm.bilanMonth.collectAsStateWithLifecycle()
    val bilanMonthYear by vm.bilanMonthYear.collectAsStateWithLifecycle()
    val bilanYear by vm.bilanYear.collectAsStateWithLifecycle()

    var activeMemberModal by remember { mutableStateOf<MemberInfo?>(null) }
    var activeTxFormType by remember { mutableStateOf<TxType?>(null) }
    var editingTx by remember { mutableStateOf<TransactionDoc?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPinSheet by remember { mutableStateOf(false) }
    var showLockConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                CameroonRedCrossSeal(size = 42.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.header_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.monthly_fee_label),
                                            fontSize = 11.sp,
                                            color = statusColors.mutedText
                                        )
                                        val (syncColor, syncLabel) = when (uiState.syncState) {
                                            is DataSyncState.Live -> statusColors.success to "● ${stringResource(R.string.sync_live_short)}"
                                            is DataSyncState.Loading -> statusColors.warning to "● ${stringResource(R.string.sync_loading)}"
                                            is DataSyncState.Error -> statusColors.danger to "● ${stringResource(R.string.sync_offline)}"
                                        }
                                        Text(
                                            text = syncLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = syncColor
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val (pillBg, pillFg, pillText) = when {
                                    uiState.isTreasurerUnlocked -> Triple(
                                        statusColors.successSoft,
                                        statusColors.success,
                                        stringResource(R.string.role_treasurer_active)
                                    )
                                    uiState.isTreasurerAccount -> Triple(
                                        statusColors.warningSoft,
                                        statusColors.warningText,
                                        stringResource(R.string.role_treasurer_locked)
                                    )
                                    else -> Triple(
                                        statusColors.infoSoft,
                                        statusColors.info,
                                        stringResource(R.string.role_viewer)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = pillBg,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            when {
                                                uiState.isTreasurerUnlocked -> showLockConfirm = true
                                                uiState.isTreasurerAccount -> {
                                                    vm.refreshPinFromCloud()
                                                    showPinSheet = true
                                                }
                                                else -> vm.notify(
                                                    "Mode Consultation : seul le compte Trésorier ($TREASURER_EMAIL) peut modifier la caisse."
                                                )
                                            }
                                        }
                                        .testTag("role_badge_button")
                                ) {
                                    Text(
                                        text = pillText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pillFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { showSignOutConfirm = true },
                                    modifier = Modifier.testTag("sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = stringResource(R.string.cd_sign_out),
                                        tint = statusColors.mutedText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = statusColors.border)
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp
                    ) {
                        Column(modifier = Modifier.navigationBarsPadding()) {
                            HorizontalDivider(color = statusColors.border)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = tab == selectedTab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = RedPrimary,
                                            selectedTextColor = RedPrimary,
                                            indicatorColor = statusColors.dangerSoft,
                                            unselectedIconColor = statusColors.mutedText,
                                            unselectedTextColor = statusColors.mutedText
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = RedPrimary,
                                    selectedTextColor = RedPrimary,
                                    indicatorColor = statusColors.dangerSoft,
                                    unselectedIconColor = statusColors.mutedText,
                                    unselectedTextColor = statusColors.mutedText
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(targetState = selectedTab, label = "tabCrossfade") { tab ->
                        when (tab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                uiState = uiState,
                                currentYear = vm.currentYear,
                                currentMonth = vm.currentMonth,
                                onSeeAllCotisations = { vm.selectTab(AppTab.COTISATIONS) },
                                onOpenFormations = { vm.selectTab(AppTab.FORMATIONS) },
                                onMemberClick = { activeMemberModal = it },
                                onMonthBarClick = { m ->
                                    vm.setCotisMonth(m)
                                    vm.setCotisYear(vm.currentYear)
                                    vm.selectTab(AppTab.COTISATIONS)
                                }
                            )

                            AppTab.COTISATIONS -> CotisationsScreen(
                                uiState = uiState,
                                selectedMonth = cotisMonth,
                                selectedYear = cotisYear,
                                availableYears = vm.availableYears,
                                onMonthSelected = vm::setCotisMonth,
                                onYearSelected = vm::setCotisYear,
                                onMemberClick = { activeMemberModal = it },
                                onMarkPaid = vm::markPaid,
                                onRemovePaid = vm::removePaid
                            )

                            AppTab.CAISSE -> CaisseScreen(
                                uiState = uiState,
                                onOpenTxForm = { activeTxFormType = it },
                                onEditTx = { editingTx = it },
                                onOpenSettings = { showSettingsSheet = true },
                                onDeleteTx = vm::deleteTransaction,
                                onNotify = vm::notify
                            )

                            AppTab.FORMATIONS -> FormationsScreen(
                                uiState = uiState,
                                onSaveSession = vm::saveSession,
                                onDeleteSession = vm::deleteSession,
                                onAddMaterialExpense = vm::addMaterialExpense,
                                onUpdateMaterialExpense = vm::updateMaterialExpense,
                                onDeleteMaterialExpense = vm::deleteMaterialExpense,
                                onToggleIndemnityPaid = vm::toggleSessionIndemnityPaid,
                                onNotify = vm::notify
                            )

                            AppTab.BILANS -> BilansScreen(
                                uiState = uiState,
                                bilanMonth = bilanMonth,
                                bilanMonthYear = bilanMonthYear,
                                bilanYear = bilanYear,
                                availableYears = vm.availableYears,
                                onBilanMonthChange = vm::setBilanMonth,
                                onBilanMonthYearChange = vm::setBilanMonthYear,
                                onBilanYearChange = vm::setBilanYear,
                                onNotify = vm::notify
                            )
                        }
                    }
                }
            }
        }
    }

    // Member 12-month modal bottom sheet
    activeMemberModal?.let { member ->
        MemberYearBottomSheet(
            member = member,
            initialYear = cotisYear,
            availableYears = vm.availableYears,
            uiState = uiState,
            onMarkPaid = vm::markPaid,
            onRemovePaid = vm::removePaid,
            onDismiss = { activeMemberModal = null }
        )
    }

    // Transaction create modal sheet
    activeTxFormType?.let { type ->
        TransactionFormSheet(
            type = type,
            existing = null,
            isBusy = uiState.isBusy,
            onSave = { label, amount, date, beneficiary, invoiceRef ->
                vm.saveTransaction(type, label, amount, date, beneficiary, invoiceRef) {
                    activeTxFormType = null
                }
            },
            onDismiss = { activeTxFormType = null }
        )
    }

    // Transaction edit modal sheet
    editingTx?.let { tx ->
        TransactionFormSheet(
            type = TxType.fromRaw(tx.type),
            existing = tx,
            isBusy = uiState.isBusy,
            onSave = { label, amount, date, beneficiary, invoiceRef ->
                vm.updateTransaction(tx.id, label, amount, date, beneficiary, invoiceRef) {
                    editingTx = null
                }
            },
            onDismiss = { editingTx = null }
        )
    }

    // Treasurer settings sheet
    if (showSettingsSheet) {
        TreasurerSettingsSheet(
            isBusy = uiState.isBusy,
            onUpdatePin = vm::updatePin,
            onBuildBackupJson = vm::buildBackupJson,
            onRestoreBackupJson = vm::restoreBackupJson,
            onLoadDemoData = vm::loadDemoData,
            onResetAllData = vm::resetAllData,
            onNotify = vm::notify,
            onDismiss = { showSettingsSheet = false }
        )
    }

    // Treasurer quick-lock PIN modal sheet
    if (showPinSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var pin by remember { mutableStateOf("") }
        var pinVisible by remember { mutableStateOf(false) }
        var pinError by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { showPinSheet = false },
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
                    Text("Connexion Trésorier", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { showPinSheet = false }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }
                Text(
                    text = "Cet accès est réservé au trésorier pour enregistrer ou supprimer des données.",
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.mutedText
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter { ch -> ch.isDigit() }.take(12)
                        pinError = false
                    },
                    label = { Text("Code PIN secret du Trésorier") },
                    placeholder = { Text("••••") },
                    singleLine = true,
                    isError = pinError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                imageVector = if (pinVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (pinVisible) "Cacher" else "Voir"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_input")
                )
                if (pinError) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Le code PIN saisi est incorrect.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColors.danger
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (vm.unlockTreasurerWithPin(pin)) {
                            showPinSheet = false
                        } else {
                            pinError = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RedPrimary, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("unlock_pin_button")
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Déverrouiller l'espace Trésorier")
                }
            }
        }
    }

    if (showLockConfirm) {
        ConfirmActionDialog(
            title = "Verrouiller l'espace Trésorier",
            message = "Voulez-vous verrouiller l'espace Trésorier et repasser en mode Consultation ?",
            confirmLabel = "Verrouiller",
            isDestructive = false,
            onConfirm = {
                showLockConfirm = false
                vm.lockTreasurerMode()
            },
            onDismiss = { showLockConfirm = false }
        )
    }

    if (showSignOutConfirm) {
        ConfirmActionDialog(
            title = "Déconnexion",
            message = "Voulez-vous vous déconnecter de votre compte Google ?",
            confirmLabel = "Se déconnecter",
            onConfirm = {
                showSignOutConfirm = false
                signOutUser(credentialManager, scope)
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    AppTab.COTISATIONS -> if (selected) Icons.Filled.Group else Icons.Outlined.Group
    AppTab.CAISSE -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    AppTab.FORMATIONS -> if (selected) Icons.Filled.School else Icons.Outlined.School
    AppTab.BILANS -> if (selected) Icons.Filled.Download else Icons.Outlined.Download
}

package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.COTIS_START_MONTH
import com.example.data.COTIS_START_YEAR
import com.example.data.DEFAULT_PIN_HASH
import com.example.data.DraftMaterialExpense
import com.example.data.FormationSessionDoc
import com.example.data.MaterialExpenseDoc
import com.example.data.MaterialExpenseDraftInput
import com.example.data.MemberInfo
import com.example.data.PaymentDoc
import com.example.data.TransactionDoc
import com.example.data.TreasuryRepository
import com.example.data.TreasuryTotals
import com.example.data.TxType
import com.example.data.computeTotals
import com.example.data.hashPin
import com.example.data.paidIndemnitySet
import com.example.data.payKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class AppTab(val label: String) {
    DASHBOARD("Tableau"),
    COTISATIONS("Cotisations"),
    CAISSE("Caisse"),
    FORMATIONS("Formations"),
    BILANS("Bilans")
}

sealed interface DataSyncState {
    data object Loading : DataSyncState
    data object Live : DataSyncState
    data class Error(val message: String) : DataSyncState
}

data class TreasuryUiState(
    val syncState: DataSyncState = DataSyncState.Loading,
    val paymentsByKey: Map<String, PaymentDoc> = emptyMap(),
    val transactions: List<TransactionDoc> = emptyList(),
    val sessions: List<FormationSessionDoc> = emptyList(),
    val materialExpenses: List<MaterialExpenseDoc> = emptyList(),
    val totals: TreasuryTotals = TreasuryTotals(),
    val isTreasurerAccount: Boolean = false,
    val isTreasurerUnlocked: Boolean = false,
    val isBusy: Boolean = false
)

class TreasuryViewModel(
    private val repository: TreasuryRepository,
    private val displayName: String
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.DASHBOARD)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val nowCal = Calendar.getInstance()
    val currentYear: Int = nowCal.get(Calendar.YEAR)
    val currentMonth: Int = nowCal.get(Calendar.MONTH)
    val availableYears: List<Int> = (currentYear - 2..currentYear + 2).toList()

    private val defaultMonth = if (currentYear == COTIS_START_YEAR && currentMonth < COTIS_START_MONTH) {
        COTIS_START_MONTH
    } else {
        currentMonth
    }

    private val _cotisMonth = MutableStateFlow(defaultMonth)
    val cotisMonth: StateFlow<Int> = _cotisMonth.asStateFlow()

    private val _cotisYear = MutableStateFlow(currentYear)
    val cotisYear: StateFlow<Int> = _cotisYear.asStateFlow()

    private val _bilanMonth = MutableStateFlow(defaultMonth)
    val bilanMonth: StateFlow<Int> = _bilanMonth.asStateFlow()

    private val _bilanMonthYear = MutableStateFlow(currentYear)
    val bilanMonthYear: StateFlow<Int> = _bilanMonthYear.asStateFlow()

    private val _bilanYear = MutableStateFlow(currentYear)
    val bilanYear: StateFlow<Int> = _bilanYear.asStateFlow()

    private val _isTreasurerAccount = MutableStateFlow(false)
    private val _isTreasurerUnlocked = MutableStateFlow(false)
    private val _isBusy = MutableStateFlow(false)
    private var cachedPinHash: String = DEFAULT_PIN_HASH

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private fun <T> unwrapFlow(source: kotlinx.coroutines.flow.Flow<T>) = source
        .map<T, Result<T>> { Result.success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(Result.failure(fsError ?: error))
        }

    private val paymentsFlow = unwrapFlow(repository.observePayments())
    private val transactionsFlow = unwrapFlow(repository.observeTransactions())
    private val sessionsFlow = unwrapFlow(repository.observeSessions())
    private val materialExpensesFlow = unwrapFlow(repository.observeMaterialExpenses())

    private val dataFlow = combine(
        paymentsFlow,
        transactionsFlow,
        sessionsFlow,
        materialExpensesFlow
    ) { payRes, txRes, sesRes, matRes ->
        QuadData(payRes, txRes, sesRes, matRes)
    }

    private data class QuadData(
        val payRes: Result<Map<String, PaymentDoc>>,
        val txRes: Result<List<TransactionDoc>>,
        val sesRes: Result<List<FormationSessionDoc>>,
        val matRes: Result<List<MaterialExpenseDoc>>
    )

    val uiState: StateFlow<TreasuryUiState> = combine(
        dataFlow,
        _isTreasurerAccount,
        _isTreasurerUnlocked,
        _isBusy
    ) { data, isTrAcct, isTrUnlocked, busy ->
        val err = data.payRes.exceptionOrNull()
            ?: data.txRes.exceptionOrNull()
            ?: data.sesRes.exceptionOrNull()
            ?: data.matRes.exceptionOrNull()
        val payments = data.payRes.getOrDefault(emptyMap())
        val txs = data.txRes.getOrDefault(emptyList())
        val sessions = data.sesRes.getOrDefault(emptyList())
        val matExpenses = data.matRes.getOrDefault(emptyList())
        val syncState = if (err != null) {
            DataSyncState.Error(err.localizedMessage ?: "Hors ligne — erreur de synchronisation")
        } else {
            DataSyncState.Live
        }
        TreasuryUiState(
            syncState = syncState,
            paymentsByKey = payments,
            transactions = txs,
            sessions = sessions,
            materialExpenses = matExpenses,
            totals = computeTotals(txs, sessions, matExpenses),
            isTreasurerAccount = isTrAcct,
            isTreasurerUnlocked = isTrAcct && isTrUnlocked,
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = TreasuryUiState(syncState = DataSyncState.Loading)
    )

    init {
        viewModelScope.launch {
            val isTr = repository.checkIsTreasurerAccount()
            _isTreasurerAccount.value = isTr
            repository.ensureUserProfile(displayName, isTr)
            if (isTr) {
                repository.ensureCaisseMetadataInitialized()
                cachedPinHash = repository.fetchPinHash()
                _isTreasurerUnlocked.value = true
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun setCotisMonth(month: Int) { _cotisMonth.value = month }
    fun setCotisYear(year: Int) { _cotisYear.value = year }
    fun setBilanMonth(month: Int) { _bilanMonth.value = month }
    fun setBilanMonthYear(year: Int) { _bilanMonthYear.value = year }
    fun setBilanYear(year: Int) { _bilanYear.value = year }

    fun unlockTreasurerWithPin(pin: String): Boolean {
        if (!_isTreasurerAccount.value) return false
        val ok = pin.isNotBlank() && hashPin(pin.trim()) == cachedPinHash
        if (ok) {
            _isTreasurerUnlocked.value = true
            _snackbarMessage.tryEmit("Espace Trésorier déverrouillé.")
        }
        return ok
    }

    fun lockTreasurerMode() {
        _isTreasurerUnlocked.value = false
        _snackbarMessage.tryEmit("Mode Consultation activé.")
    }

    fun refreshPinFromCloud() {
        if (!_isTreasurerAccount.value) return
        viewModelScope.launch {
            cachedPinHash = repository.fetchPinHash()
        }
    }

    fun updatePin(newPin: String) {
        if (!uiState.value.isTreasurerUnlocked) return
        val clean = newPin.trim()
        if (clean.length < 4) {
            _snackbarMessage.tryEmit("Le code PIN doit contenir au moins 4 chiffres.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updatePinHash(clean)
            _isBusy.value = false
            res.onSuccess {
                cachedPinHash = hashPin(clean)
                _snackbarMessage.tryEmit("Votre nouveau code PIN a été enregistré et synchronisé.")
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Erreur lors de la mise à jour du PIN.")
            }
        }
    }

    fun markPaid(year: Int, month: Int, member: MemberInfo) {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.recordPayment(year, month, member)
            _isBusy.value = false
            res.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de valider la cotisation.")
            }
        }
    }

    fun removePaid(year: Int, month: Int, member: MemberInfo) {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.removePayment(year, month, member.id, uiState.value.transactions)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Cotisation supprimée.")
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de supprimer la cotisation.")
            }
        }
    }

    fun isPaid(year: Int, month: Int, memberId: String): Boolean =
        uiState.value.paymentsByKey.containsKey(payKey(year, month, memberId))

    fun saveTransaction(
        type: TxType,
        label: String,
        amountStr: String,
        date: String,
        beneficiary: String = "",
        invoiceRef: String = "",
        onSuccess: () -> Unit
    ) {
        if (!uiState.value.isTreasurerUnlocked) return
        val cleanLabel = label.trim()
        val amount = amountStr.trim().toLongOrNull() ?: 0L
        if (cleanLabel.isEmpty() || amount <= 0L) {
            _snackbarMessage.tryEmit("Veuillez saisir un libellé et un montant valide.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addTransaction(type, cleanLabel, amount, date, beneficiary, invoiceRef)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Opération enregistrée dans la caisse.")
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible d'enregistrer l'opération.")
            }
        }
    }

    fun updateTransaction(
        txId: String,
        label: String,
        amountStr: String,
        date: String,
        beneficiary: String = "",
        invoiceRef: String = "",
        onSuccess: () -> Unit
    ) {
        if (!uiState.value.isTreasurerUnlocked) return
        val cleanLabel = label.trim()
        val amount = amountStr.trim().toLongOrNull() ?: 0L
        if (cleanLabel.isEmpty() || amount <= 0L) {
            _snackbarMessage.tryEmit("Veuillez saisir un libellé et un montant valide.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateTransaction(txId, cleanLabel, amount, date, beneficiary, invoiceRef)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Opération mise à jour.")
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de modifier l'opération.")
            }
        }
    }

    fun deleteTransaction(tx: TransactionDoc) {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTransaction(tx)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Opération supprimée.")
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de supprimer l'opération.")
            }
        }
    }

    fun saveSession(
        existingId: String?,
        title: String,
        date: String,
        traineeCountStr: String,
        trainerCountStr: String,
        notes: String,
        initialExpenses: List<DraftMaterialExpense> = emptyList(),
        onSuccess: () -> Unit
    ) {
        if (!uiState.value.isTreasurerUnlocked) return
        val trainees = traineeCountStr.trim().toLongOrNull() ?: 0L
        val trainers = trainerCountStr.trim().toLongOrNull() ?: 0L
        if (title.trim().isEmpty()) {
            _snackbarMessage.tryEmit("Veuillez saisir l'intitulé de la session.")
            return
        }
        if (trainees <= 0L) {
            _snackbarMessage.tryEmit("Veuillez saisir un nombre d'apprenants valide.")
            return
        }
        if (trainers <= 0L) {
            _snackbarMessage.tryEmit("Veuillez saisir un nombre de formateurs valide.")
            return
        }
        val parsedExpenses = mutableListOf<MaterialExpenseDraftInput>()
        if (existingId.isNullOrBlank()) {
            for (draft in initialExpenses) {
                val amtStr = draft.amountStr.trim()
                if (amtStr.isBlank()) continue
                val amt = amtStr.toLongOrNull() ?: 0L
                if (amt <= 0L) {
                    _snackbarMessage.tryEmit("Veuillez saisir un montant valide pour chaque dépense matériel.")
                    return
                }
                parsedExpenses.add(
                    MaterialExpenseDraftInput(
                        label = draft.label.trim().ifBlank { "Achat matériel de formation" },
                        amount = amt,
                        beneficiary = draft.beneficiary.trim(),
                        invoiceRef = draft.invoiceRef.trim()
                    )
                )
            }
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveSession(
                existingId = existingId,
                title = title,
                sessionDate = date,
                traineeCount = trainees,
                trainerCount = trainers,
                notes = notes
            )
            val savedId = res.getOrNull()
            if (savedId != null && existingId.isNullOrBlank() && parsedExpenses.isNotEmpty()) {
                val expRes = repository.addMaterialExpensesBatch(savedId, parsedExpenses, date)
                if (expRes.isFailure) {
                    _isBusy.value = false
                    _snackbarMessage.tryEmit("Session créée, mais erreur lors de l'enregistrement des dépenses.")
                    onSuccess()
                    return@launch
                }
            }
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit(
                    if (existingId.isNullOrBlank()) {
                        if (parsedExpenses.isEmpty()) "Session de formation enregistrée."
                        else "Session et ${parsedExpenses.size} dépense(s) enregistrées."
                    } else {
                        "Session de formation mise à jour."
                    }
                )
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible d'enregistrer la session.")
            }
        }
    }

    fun toggleSessionIndemnityPaid(session: FormationSessionDoc, memberId: String) {
        if (!uiState.value.isTreasurerUnlocked) return
        val current = session.paidIndemnitySet().toMutableSet()
        val nowPaid = if (current.contains(memberId)) {
            current.remove(memberId)
            false
        } else {
            current.add(memberId)
            true
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateSessionPaidIndemnities(session.id, current)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit(
                    if (nowPaid) "Indemnité marquée comme versée." else "Versement d'indemnité annulé."
                )
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de mettre à jour le suivi.")
            }
        }
    }

    fun deleteSession(session: FormationSessionDoc) {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteSession(session.id, uiState.value.materialExpenses)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Session et ses dépenses matériel supprimées.")
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de supprimer la session.")
            }
        }
    }

    fun addMaterialExpense(
        sessionId: String,
        label: String,
        amountStr: String,
        date: String,
        beneficiary: String = "",
        invoiceRef: String = "",
        onSuccess: () -> Unit
    ) {
        if (!uiState.value.isTreasurerUnlocked) return
        val amount = amountStr.trim().toLongOrNull() ?: 0L
        if (sessionId.isBlank()) {
            _snackbarMessage.tryEmit("Veuillez sélectionner une session de formation.")
            return
        }
        if (label.trim().isEmpty() || amount <= 0L) {
            _snackbarMessage.tryEmit("Veuillez saisir un libellé et un montant valide.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addMaterialExpense(sessionId, label, amount, date, beneficiary, invoiceRef)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Dépense matériel enregistrée.")
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible d'enregistrer la dépense.")
            }
        }
    }

    fun updateMaterialExpense(
        expenseId: String,
        label: String,
        amountStr: String,
        date: String,
        beneficiary: String = "",
        invoiceRef: String = "",
        onSuccess: () -> Unit
    ) {
        if (!uiState.value.isTreasurerUnlocked) return
        val amount = amountStr.trim().toLongOrNull() ?: 0L
        if (label.trim().isEmpty() || amount <= 0L) {
            _snackbarMessage.tryEmit("Veuillez saisir un libellé et un montant valide.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateMaterialExpense(expenseId, label, amount, date, beneficiary, invoiceRef)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Dépense matériel mise à jour.")
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de modifier la dépense.")
            }
        }
    }

    fun deleteMaterialExpense(expense: MaterialExpenseDoc) {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteMaterialExpense(expense.id)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Dépense matériel supprimée.")
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de supprimer la dépense.")
            }
        }
    }

    fun loadDemoData() {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.loadDemoData()
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Données d'exemple chargées en temps réel.")
                _selectedTab.value = AppTab.DASHBOARD
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Erreur lors du chargement.")
            }
        }
    }

    fun resetAllData() {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resetAllData()
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("La caisse a été réinitialisée à zéro.")
                _selectedTab.value = AppTab.DASHBOARD
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Erreur lors de la réinitialisation.")
            }
        }
    }

    fun buildBackupJson(): String = repository.buildBackupJson(
        uiState.value.paymentsByKey,
        uiState.value.transactions,
        uiState.value.sessions,
        uiState.value.materialExpenses
    )

    fun restoreBackupJson(jsonText: String) {
        if (!uiState.value.isTreasurerUnlocked) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.restoreFromBackupJson(jsonText)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("La sauvegarde a été restaurée et synchronisée en temps réel.")
            }.onFailure {
                _snackbarMessage.tryEmit(it.localizedMessage ?: "Impossible de lire ce fichier.")
            }
        }
    }

    fun notify(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }
}

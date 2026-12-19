package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.UUID

class TreasuryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Connexion Google requise avant d'accéder à la caisse.")

    private fun caisseDocRef() = db.collection("caisse").document(CAISSE_ID)
    private fun paymentsCol() = caisseDocRef().collection("payments")
    private fun transactionsCol() = caisseDocRef().collection("transactions")
    private fun sessionsCol() = caisseDocRef().collection("sessions")
    private fun materialExpensesCol() = caisseDocRef().collection("material_expenses")
    private fun privateConfigDocRef() = db.collection("caisse_private").document(CAISSE_ID)
    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun adminDocRef(uid: String) = db.collection("admins").document(uid)

    fun observePayments(): Flow<Map<String, PaymentDoc>> = flow {
        val uid = requireUserId()
        val path = "caisse/$CAISSE_ID/payments"
        emitAll(
            paymentsCol()
                .whereEqualTo("caisseId", CAISSE_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { payKey(it.year.toInt(), it.month.toInt(), it.memberId) }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(): Flow<List<TransactionDoc>> = flow {
        val uid = requireUserId()
        val path = "caisse/$CAISSE_ID/transactions"
        emitAll(
            transactionsCol()
                .whereEqualTo("caisseId", CAISSE_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransactionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.txDate }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(): Flow<List<FormationSessionDoc>> = flow {
        val uid = requireUserId()
        val path = "caisse/$CAISSE_ID/sessions"
        emitAll(
            sessionsCol()
                .whereEqualTo("caisseId", CAISSE_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FormationSessionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.sessionDate }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMaterialExpenses(): Flow<List<MaterialExpenseDoc>> = flow {
        val uid = requireUserId()
        val path = "caisse/$CAISSE_ID/material_expenses"
        emitAll(
            materialExpensesCol()
                .whereEqualTo("caisseId", CAISSE_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MaterialExpenseDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.expenseDate }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun checkIsTreasurerAccount(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals(TREASURER_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            val snap = adminDocRef(user.uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/${user.uid}")
            false
        }
    }

    suspend fun ensureUserProfile(displayName: String, isTreasurer: Boolean): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            val safeName = displayName.trim().ifBlank { "Formateur" }.take(100)
            val role = if (isTreasurer) "treasurer" else "member"
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "role" to role,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isTreasurer) updates["role"] = "treasurer"
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureCaisseMetadataInitialized(): Result<Unit> {
        val path = "caisse/$CAISSE_ID"
        return try {
            requireUserId()
            val ref = caisseDocRef()
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "caisseId" to CAISSE_ID,
                        "orgName" to ORG_FULL_NAME,
                        "monthlyFee" to COTISATION_MENSUELLE,
                        "currency" to "FCFA",
                        "treasurerName" to TREASURER_NAME,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchPinHash(): String {
        val path = "caisse_private/$CAISSE_ID"
        return try {
            requireUserId()
            val snap = privateConfigDocRef().get().await()
            snap.getString("pinHash")?.takeIf { it.isNotBlank() } ?: DEFAULT_PIN_HASH
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            DEFAULT_PIN_HASH
        }
    }

    suspend fun updatePinHash(newPin: String): Result<Unit> {
        val path = "caisse_private/$CAISSE_ID"
        return try {
            val uid = requireUserId()
            require(newPin.trim().length >= 4) { "Le code PIN doit contenir au moins 4 chiffres." }
            val hashed = hashPin(newPin.trim())
            val ref = privateConfigDocRef()
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "caisseId" to CAISSE_ID,
                        "pinHash" to hashed,
                        "treasurerUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "pinHash" to hashed,
                        "treasurerUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(year: Int, month: Int, member: MemberInfo): Result<Unit> {
        val key = payKey(year, month, member.id)
        val path = "caisse/$CAISSE_ID/payments/$key"
        return try {
            val uid = requireUserId()
            require(year in 2000..2100) { "Année invalide." }
            require(month in 0..11) { "Mois invalide." }
            val dateStr = todayIso()
            val txId = "tx_cotis_${year}_${month}_${member.id}"
            val batch = db.batch()
            val payRef = paymentsCol().document(key)
            val txRef = transactionsCol().document(txId)

            batch.set(
                payRef,
                mapOf(
                    "caisseId" to CAISSE_ID,
                    "year" to year.toLong(),
                    "month" to month.toLong(),
                    "memberId" to member.id,
                    "memberName" to member.name.take(100),
                    "amount" to COTISATION_MENSUELLE,
                    "paidDate" to dateStr,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "caisseId" to CAISSE_ID,
                    "type" to TxType.COTISATION.raw,
                    "label" to "Cotisation ${MONTHS_FR[month]} $year - ${member.name}".take(160),
                    "amount" to COTISATION_MENSUELLE,
                    "txDate" to dateStr,
                    "refKey" to key,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removePayment(
        year: Int,
        month: Int,
        memberId: String,
        existingTxs: List<TransactionDoc>
    ): Result<Unit> {
        val key = payKey(year, month, memberId)
        val path = "caisse/$CAISSE_ID/payments/$key"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(paymentsCol().document(key))
            existingTxs.filter { it.refKey == key && it.id.isNotBlank() }.forEach { tx ->
                batch.delete(transactionsCol().document(tx.id))
            }
            batch.delete(transactionsCol().document("tx_cotis_${year}_${month}_$memberId"))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        type: TxType,
        label: String,
        amount: Long,
        txDate: String,
        beneficiary: String = "",
        invoiceRef: String = ""
    ): Result<Unit> {
        val path = "caisse/$CAISSE_ID/transactions"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim()
            require(cleanLabel.isNotEmpty() && cleanLabel.length <= 160) {
                "Veuillez saisir un libellé valide (1 à 160 caractères)."
            }
            require(amount in 1L..100_000_000L) {
                "Veuillez saisir un montant valide en FCFA."
            }
            val safeDate = txDate.trim().ifBlank { todayIso() }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(safeDate)) {
                "Format de date invalide (AAAA-MM-JJ)."
            }
            val cleanBeneficiary = beneficiary.trim().take(100)
            val cleanInvoiceRef = invoiceRef.trim().take(60)
            val txId = "tx_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val payload = mutableMapOf<String, Any>(
                "caisseId" to CAISSE_ID,
                "type" to type.raw,
                "label" to cleanLabel,
                "amount" to amount,
                "txDate" to safeDate,
                "recordedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanBeneficiary.isNotEmpty()) payload["beneficiary"] = cleanBeneficiary
            if (cleanInvoiceRef.isNotEmpty()) payload["invoiceRef"] = cleanInvoiceRef
            transactionsCol().document(txId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        txId: String,
        label: String,
        amount: Long,
        txDate: String,
        beneficiary: String = "",
        invoiceRef: String = ""
    ): Result<Unit> {
        val path = "caisse/$CAISSE_ID/transactions/$txId"
        return try {
            requireUserId()
            require(txId.isNotBlank()) { "Identifiant d'opération invalide." }
            val cleanLabel = label.trim()
            require(cleanLabel.isNotEmpty() && cleanLabel.length <= 160) {
                "Veuillez saisir un libellé valide (1 à 160 caractères)."
            }
            require(amount in 1L..100_000_000L) {
                "Veuillez saisir un montant valide en FCFA."
            }
            val safeDate = txDate.trim().ifBlank { todayIso() }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(safeDate)) {
                "Format de date invalide (AAAA-MM-JJ)."
            }
            val updates = mapOf(
                "label" to cleanLabel,
                "amount" to amount,
                "txDate" to safeDate,
                "beneficiary" to beneficiary.trim().take(100),
                "invoiceRef" to invoiceRef.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            transactionsCol().document(txId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(tx: TransactionDoc): Result<Unit> {
        val path = "caisse/$CAISSE_ID/transactions/${tx.id}"
        return try {
            requireUserId()
            require(tx.id.isNotBlank()) { "Identifiant d'opération invalide." }
            val batch = db.batch()
            batch.delete(transactionsCol().document(tx.id))
            if (tx.type == TxType.COTISATION.raw && !tx.refKey.isNullOrBlank()) {
                batch.delete(paymentsCol().document(tx.refKey))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSession(
        existingId: String? = null,
        title: String,
        sessionDate: String,
        traineeCount: Long,
        trainerCount: Long,
        notes: String?
    ): Result<String> {
        val path = "caisse/$CAISSE_ID/sessions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) {
                "Veuillez saisir un intitulé de session valide."
            }
            require(traineeCount in 1L..10_000L) {
                "Le nombre d'apprenants doit être compris entre 1 et 10 000."
            }
            require(trainerCount in 1L..500L) {
                "Le nombre de formateurs doit être compris entre 1 et 500."
            }
            val safeDate = sessionDate.trim().ifBlank { todayIso() }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(safeDate)) {
                "Format de date invalide (AAAA-MM-JJ)."
            }
            val cleanNotes = notes?.trim()?.take(300)?.ifBlank { null }

            if (existingId.isNullOrBlank()) {
                val docId = "ses_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
                val payload = mutableMapOf<String, Any>(
                    "caisseId" to CAISSE_ID,
                    "title" to cleanTitle,
                    "sessionDate" to safeDate,
                    "traineeCount" to traineeCount,
                    "trainerCount" to trainerCount,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNotes != null) payload["notes"] = cleanNotes
                sessionsCol().document(docId).set(payload).await()
                Result.success(docId)
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "sessionDate" to safeDate,
                    "traineeCount" to traineeCount,
                    "trainerCount" to trainerCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNotes != null) {
                    updates["notes"] = cleanNotes
                } else {
                    updates["notes"] = ""
                }
                sessionsCol().document(existingId).update(updates).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String, allExpenses: List<MaterialExpenseDoc>): Result<Unit> {
        val path = "caisse/$CAISSE_ID/sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.isNotBlank()) { "Identifiant de session invalide." }
            val batch = db.batch()
            batch.delete(sessionsCol().document(sessionId))
            allExpenses.filter { it.sessionId == sessionId && it.id.isNotBlank() }.forEach { exp ->
                batch.delete(materialExpensesCol().document(exp.id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSessionPaidIndemnities(
        sessionId: String,
        paidIds: Set<String>
    ): Result<Unit> {
        val path = "caisse/$CAISSE_ID/sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.isNotBlank()) { "Identifiant de session invalide." }
            val encoded = encodePaidIndemnityIds(paidIds)
            sessionsCol().document(sessionId).update(
                mapOf(
                    "paidIndemnityIds" to encoded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMaterialExpense(
        sessionId: String,
        label: String,
        amount: Long,
        expenseDate: String,
        beneficiary: String = "",
        invoiceRef: String = ""
    ): Result<Unit> {
        val path = "caisse/$CAISSE_ID/material_expenses"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Veuillez choisir une session de formation." }
            val cleanLabel = label.trim()
            require(cleanLabel.isNotEmpty() && cleanLabel.length <= 160) {
                "Veuillez saisir un libellé valide."
            }
            require(amount in 1L..100_000_000L) {
                "Veuillez saisir un montant valide en FCFA."
            }
            val safeDate = expenseDate.trim().ifBlank { todayIso() }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(safeDate)) {
                "Format de date invalide (AAAA-MM-JJ)."
            }
            val cleanBeneficiary = beneficiary.trim().take(100)
            val cleanInvoiceRef = invoiceRef.trim().take(60)
            val expId = "mat_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val payload = mutableMapOf<String, Any>(
                "caisseId" to CAISSE_ID,
                "sessionId" to sessionId,
                "label" to cleanLabel,
                "amount" to amount,
                "expenseDate" to safeDate,
                "recordedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanBeneficiary.isNotEmpty()) payload["beneficiary"] = cleanBeneficiary
            if (cleanInvoiceRef.isNotEmpty()) payload["invoiceRef"] = cleanInvoiceRef
            materialExpensesCol().document(expId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMaterialExpense(
        expenseId: String,
        label: String,
        amount: Long,
        expenseDate: String,
        beneficiary: String = "",
        invoiceRef: String = ""
    ): Result<Unit> {
        val path = "caisse/$CAISSE_ID/material_expenses/$expenseId"
        return try {
            requireUserId()
            require(expenseId.isNotBlank()) { "Identifiant de dépense invalide." }
            val cleanLabel = label.trim()
            require(cleanLabel.isNotEmpty() && cleanLabel.length <= 160) {
                "Veuillez saisir un libellé valide."
            }
            require(amount in 1L..100_000_000L) {
                "Veuillez saisir un montant valide en FCFA."
            }
            val safeDate = expenseDate.trim().ifBlank { todayIso() }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(safeDate)) {
                "Format de date invalide (AAAA-MM-JJ)."
            }
            val updates = mapOf(
                "label" to cleanLabel,
                "amount" to amount,
                "expenseDate" to safeDate,
                "beneficiary" to beneficiary.trim().take(100),
                "invoiceRef" to invoiceRef.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            materialExpensesCol().document(expenseId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMaterialExpensesBatch(
        sessionId: String,
        items: List<MaterialExpenseDraftInput>,
        expenseDate: String
    ): Result<Unit> {
        val path = "caisse/$CAISSE_ID/material_expenses"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Veuillez choisir une session de formation." }
            val safeDate = expenseDate.trim().ifBlank { todayIso() }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(safeDate)) {
                "Format de date invalide (AAAA-MM-JJ)."
            }
            val validItems = items.filter { it.amount in 1L..100_000_000L }
            if (validItems.isEmpty()) return Result.success(Unit)
            validItems.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEachIndexed { idx, draft ->
                    val cleanLabel = draft.label.trim().ifBlank { "Achat matériel de formation" }.take(160)
                    val cleanBeneficiary = draft.beneficiary.trim().take(100)
                    val cleanInvoiceRef = draft.invoiceRef.trim().take(60)
                    val expId = "mat_${System.currentTimeMillis()}_${idx}_${UUID.randomUUID().toString().take(5)}"
                    val payload = mutableMapOf<String, Any>(
                        "caisseId" to CAISSE_ID,
                        "sessionId" to sessionId,
                        "label" to cleanLabel,
                        "amount" to draft.amount,
                        "expenseDate" to safeDate,
                        "recordedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (cleanBeneficiary.isNotEmpty()) payload["beneficiary"] = cleanBeneficiary
                    if (cleanInvoiceRef.isNotEmpty()) payload["invoiceRef"] = cleanInvoiceRef
                    batch.set(materialExpensesCol().document(expId), payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMaterialExpense(expenseId: String): Result<Unit> {
        val path = "caisse/$CAISSE_ID/material_expenses/$expenseId"
        return try {
            requireUserId()
            require(expenseId.isNotBlank()) { "Identifiant de dépense invalide." }
            materialExpensesCol().document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // Demo data reflecting May 2026 start + sample first-aid training session & material expenses
    suspend fun loadDemoData(): Result<Unit> {
        val path = "caisse/$CAISSE_ID"
        return try {
            val uid = requireUserId()
            clearAllCollectionsInternal()

            val curYear = Calendar.getInstance().get(Calendar.YEAR)
            val startMonth = if (curYear == COTIS_START_YEAR) COTIS_START_MONTH else 0
            val batch = db.batch()

            for (offset in 0 until 3) {
                val m = startMonth + offset
                if (m > 11) break
                MEMBERS.forEachIndexed { idx, mem ->
                    if (offset < 2 || idx < 5) {
                        val key = payKey(curYear, m, mem.id)
                        val d = String.format(Locale.US, "%04d-%02d-05", curYear, m + 1)
                        batch.set(
                            paymentsCol().document(key),
                            mapOf(
                                "caisseId" to CAISSE_ID,
                                "year" to curYear.toLong(),
                                "month" to m.toLong(),
                                "memberId" to mem.id,
                                "memberName" to mem.name,
                                "amount" to COTISATION_MENSUELLE,
                                "paidDate" to d,
                                "recordedByUid" to uid,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        batch.set(
                            transactionsCol().document("demo_${m}_$idx"),
                            mapOf(
                                "caisseId" to CAISSE_ID,
                                "type" to TxType.COTISATION.raw,
                                "label" to "Cotisation ${MONTHS_FR[m]} $curYear - ${mem.name}",
                                "amount" to COTISATION_MENSUELLE,
                                "txDate" to d,
                                "refKey" to key,
                                "recordedByUid" to uid,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            val demoExpDate = String.format(Locale.US, "%04d-%02d-15", curYear, startMonth + 1)
            batch.set(
                transactionsCol().document("demo_dep_1"),
                mapOf(
                    "caisseId" to CAISSE_ID,
                    "type" to TxType.DEPENSE.raw,
                    "label" to "Achat de marqueurs et fiches de secourisme",
                    "amount" to 3500L,
                    "txDate" to demoExpDate,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val demoSessionId = "demo_session_1"
            val demoSesDate = String.format(Locale.US, "%04d-%02d-20", curYear, startMonth + 2)
            batch.set(
                sessionsCol().document(demoSessionId),
                mapOf(
                    "caisseId" to CAISSE_ID,
                    "title" to "Session Premiers Secours - Cohorte 1",
                    "sessionDate" to demoSesDate,
                    "traineeCount" to 20L,
                    "trainerCount" to 4L,
                    "notes" to "Siège du Comité Yaoundé 5",
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                materialExpensesCol().document("demo_mat_1"),
                mapOf(
                    "caisseId" to CAISSE_ID,
                    "sessionId" to demoSessionId,
                    "label" to "Bandages, compresses stériles et gants",
                    "amount" to 18000L,
                    "expenseDate" to demoSesDate,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                materialExpensesCol().document("demo_mat_2"),
                mapOf(
                    "caisseId" to CAISSE_ID,
                    "sessionId" to demoSessionId,
                    "label" to "Alcool, bétadine et écharpes triangulaires",
                    "amount" to 7500L,
                    "expenseDate" to demoSesDate,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resetAllData(): Result<Unit> {
        val path = "caisse/$CAISSE_ID"
        return try {
            requireUserId()
            clearAllCollectionsInternal()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun clearAllCollectionsInternal() {
        val existingPays = paymentsCol().whereEqualTo("caisseId", CAISSE_ID).get().await()
        val existingTxs = transactionsCol().whereEqualTo("caisseId", CAISSE_ID).get().await()
        val existingSessions = sessionsCol().whereEqualTo("caisseId", CAISSE_ID).get().await()
        val existingMatExps = materialExpensesCol().whereEqualTo("caisseId", CAISSE_ID).get().await()
        val refs = (existingPays.documents + existingTxs.documents + existingSessions.documents + existingMatExps.documents)
            .map { it.reference }
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    // Export compatible with original HTML backup format ("CR-YDE5-FORMATEURS") + optional sessions/expenses
    fun buildBackupJson(
        paymentsByKey: Map<String, PaymentDoc>,
        transactions: List<TransactionDoc>,
        sessions: List<FormationSessionDoc> = emptyList(),
        materialExpenses: List<MaterialExpenseDoc> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("app", BACKUP_APP_ID)
        root.put("exportedAt", todayIso() + "T00:00:00.000Z")

        val payObj = JSONObject()
        paymentsByKey.forEach { (key, p) ->
            val entry = JSONObject()
            entry.put("paid", true)
            entry.put("amount", p.amount)
            entry.put("date", p.paidDate)
            payObj.put(key, entry)
        }
        root.put("payments", payObj)

        val txArr = JSONArray()
        transactions.forEach { tx ->
            val o = JSONObject()
            o.put("id", tx.id)
            o.put("type", tx.type)
            o.put("label", tx.label)
            o.put("amount", tx.amount)
            o.put("date", tx.txDate)
            if (!tx.refKey.isNullOrBlank()) o.put("refKey", tx.refKey)
            if (!tx.beneficiary.isNullOrBlank()) o.put("beneficiary", tx.beneficiary)
            if (!tx.invoiceRef.isNullOrBlank()) o.put("invoiceRef", tx.invoiceRef)
            txArr.put(o)
        }
        root.put("transactions", txArr)

        val sesArr = JSONArray()
        sessions.forEach { s ->
            val o = JSONObject()
            o.put("id", s.id)
            o.put("title", s.title)
            o.put("sessionDate", s.sessionDate)
            o.put("traineeCount", s.traineeCount)
            o.put("trainerCount", s.trainerCount)
            if (!s.notes.isNullOrBlank()) o.put("notes", s.notes)
            if (!s.paidIndemnityIds.isNullOrBlank()) o.put("paidIndemnityIds", s.paidIndemnityIds)
            sesArr.put(o)
        }
        root.put("sessions", sesArr)

        val matArr = JSONArray()
        materialExpenses.forEach { m ->
            val o = JSONObject()
            o.put("id", m.id)
            o.put("sessionId", m.sessionId)
            o.put("label", m.label)
            o.put("amount", m.amount)
            o.put("expenseDate", m.expenseDate)
            if (!m.beneficiary.isNullOrBlank()) o.put("beneficiary", m.beneficiary)
            if (!m.invoiceRef.isNullOrBlank()) o.put("invoiceRef", m.invoiceRef)
            matArr.put(o)
        }
        root.put("materialExpenses", matArr)

        return root.toString(2)
    }

    // Restores exact backups generated by either the original HTML app or this Android app
    suspend fun restoreFromBackupJson(jsonText: String): Result<Unit> {
        val path = "caisse/$CAISSE_ID"
        return try {
            val uid = requireUserId()
            val root = JSONObject(jsonText)
            require(root.optString("app") == BACKUP_APP_ID) {
                "Ce fichier n'est pas une sauvegarde valide de l'application."
            }

            clearAllCollectionsInternal()

            val payOps = mutableListOf<Pair<String, Map<String, Any>>>()
            val payObj = root.optJSONObject("payments") ?: JSONObject()
            val payKeys = payObj.keys()
            while (payKeys.hasNext()) {
                val key = payKeys.next()
                val entry = payObj.optJSONObject(key) ?: continue
                if (!entry.optBoolean("paid", true)) continue
                val parts = key.split("-")
                if (parts.size != 3) continue
                val year = parts[0].toIntOrNull() ?: continue
                val month = parts[1].toIntOrNull() ?: continue
                val memberId = parts[2]
                val member = MEMBERS.firstOrNull { it.id == memberId } ?: continue
                val amount = entry.optLong("amount", COTISATION_MENSUELLE).coerceIn(1L, 10_000_000L)
                val dateStr = entry.optString("date", todayIso()).take(10)
                    .takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: todayIso()
                payOps.add(
                    key to mapOf(
                        "caisseId" to CAISSE_ID,
                        "year" to year.toLong(),
                        "month" to month.toLong(),
                        "memberId" to member.id,
                        "memberName" to member.name,
                        "amount" to amount,
                        "paidDate" to dateStr,
                        "recordedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val txOps = mutableListOf<Pair<String, Map<String, Any>>>()
            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until txArr.length()) {
                val obj = txArr.optJSONObject(i) ?: continue
                val rawId = obj.optString("id").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                val txId = rawId.ifBlank { "tx_imp_${System.currentTimeMillis()}_$i" }.take(120)
                val type = TxType.fromRaw(obj.optString("type", "depense")).raw
                val label = obj.optString("label", "Opération").trim().ifBlank { "Opération" }.take(160)
                val amount = obj.optLong("amount", 0L)
                if (amount <= 0L) continue
                val txDate = obj.optString("date", todayIso()).take(10)
                    .takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: todayIso()
                val refKey = obj.optString("refKey", "").takeIf {
                    it.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(it)
                }
                val beneficiary = obj.optString("beneficiary", "").trim().take(100).ifBlank { null }
                val invoiceRef = obj.optString("invoiceRef", "").trim().take(60).ifBlank { null }
                val payload = mutableMapOf<String, Any>(
                    "caisseId" to CAISSE_ID,
                    "type" to type,
                    "label" to label,
                    "amount" to amount,
                    "txDate" to txDate,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (refKey != null) payload["refKey"] = refKey
                if (beneficiary != null) payload["beneficiary"] = beneficiary
                if (invoiceRef != null) payload["invoiceRef"] = invoiceRef
                txOps.add(txId to payload)
            }

            val sesOps = mutableListOf<Pair<String, Map<String, Any>>>()
            val sesArr = root.optJSONArray("sessions") ?: JSONArray()
            for (i in 0 until sesArr.length()) {
                val obj = sesArr.optJSONObject(i) ?: continue
                val rawId = obj.optString("id").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                val sesId = rawId.ifBlank { "ses_imp_${System.currentTimeMillis()}_$i" }.take(120)
                val title = obj.optString("title", "Session").trim().ifBlank { "Session" }.take(160)
                val traineeCount = obj.optLong("traineeCount", 0L).coerceIn(1L, 10_000L)
                val trainerCount = obj.optLong("trainerCount", 1L).coerceIn(1L, 500L)
                val sesDate = obj.optString("sessionDate", todayIso()).take(10)
                    .takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: todayIso()
                val notes = obj.optString("notes", "").trim().take(300).ifBlank { null }
                val rawPaidIds = obj.optString("paidIndemnityIds", "")
                    .split(",")
                    .map { it.trim().replace(Regex("[^a-zA-Z0-9_]"), "") }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val paidIndemnityIds = encodePaidIndemnityIds(rawPaidIds).ifBlank { null }
                val payload = mutableMapOf<String, Any>(
                    "caisseId" to CAISSE_ID,
                    "title" to title,
                    "sessionDate" to sesDate,
                    "traineeCount" to traineeCount,
                    "trainerCount" to trainerCount,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (notes != null) payload["notes"] = notes
                if (paidIndemnityIds != null) payload["paidIndemnityIds"] = paidIndemnityIds
                sesOps.add(sesId to payload)
            }

            val matOps = mutableListOf<Pair<String, Map<String, Any>>>()
            val matArr = root.optJSONArray("materialExpenses") ?: JSONArray()
            for (i in 0 until matArr.length()) {
                val obj = matArr.optJSONObject(i) ?: continue
                val rawId = obj.optString("id").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                val matId = rawId.ifBlank { "mat_imp_${System.currentTimeMillis()}_$i" }.take(120)
                val rawSesId = obj.optString("sessionId").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                if (rawSesId.isBlank()) continue
                val label = obj.optString("label", "Matériel").trim().ifBlank { "Matériel" }.take(160)
                val amount = obj.optLong("amount", 0L)
                if (amount <= 0L) continue
                val expDate = obj.optString("expenseDate", todayIso()).take(10)
                    .takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: todayIso()
                val beneficiary = obj.optString("beneficiary", "").trim().take(100).ifBlank { null }
                val invoiceRef = obj.optString("invoiceRef", "").trim().take(60).ifBlank { null }
                val payload = mutableMapOf<String, Any>(
                    "caisseId" to CAISSE_ID,
                    "sessionId" to rawSesId,
                    "label" to label,
                    "amount" to amount,
                    "expenseDate" to expDate,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (beneficiary != null) payload["beneficiary"] = beneficiary
                if (invoiceRef != null) payload["invoiceRef"] = invoiceRef
                matOps.add(matId to payload)
            }

            val allWrites = payOps.map { (id, data) -> paymentsCol().document(id) to data } +
                txOps.map { (id, data) -> transactionsCol().document(id) to data } +
                sesOps.map { (id, data) -> sessionsCol().document(id) to data } +
                matOps.map { (id, data) -> materialExpensesCol().document(id) to data }

            allWrites.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, data) -> batch.set(ref, data) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}

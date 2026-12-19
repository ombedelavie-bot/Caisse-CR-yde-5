package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val CAISSE_ID = "yaounde5"
const val COTISATION_MENSUELLE = 1000L
const val COTIS_START_YEAR = 2026
const val COTIS_START_MONTH = 4 // Mai 2026 (index 0 = Janvier, index 4 = Mai)

// Barème des frais de matériel par apprenant (formation en premiers secours)
const val FORMATION_FEE_PER_TRAINEE = 3000L
const val FORMATION_PURCHASE_PER_TRAINEE = 1500L
const val FORMATION_INDEMNITY_PER_TRAINEE = 500L
const val FORMATION_EQUIPMENT_PER_TRAINEE = 500L
const val FORMATION_CAISSE_PER_TRAINEE = 500L

const val DEFAULT_PIN_HASH = "1509442" // Exact hash of "1234" from original HTML app
const val BACKUP_APP_ID = "CR-YDE5-FORMATEURS"
const val TREASURER_EMAIL = "ombedelavie@gmail.com"
const val TREASURER_NAME = "Ombede Lavie"
const val ORG_FULL_NAME = "Croix-Rouge Camerounaise - Comité d'Arrondissement de Yaoundé 5"

val MONTHS_FR = listOf(
    "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
    "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
)

val MONTHS_SHORT_FR = listOf(
    "Jan", "Fév", "Mar", "Avr", "Mai", "Jun",
    "Jul", "Aoû", "Sep", "Oct", "Nov", "Déc"
)

data class MemberInfo(
    val id: String,
    val name: String,
    val role: String
) {
    val isTreasurer: Boolean get() = role.contains("Trésorier")
}

// Exact alphabetical list of the 7 trainers from the original HTML app
val MEMBERS = listOf(
    MemberInfo(id = "m5", name = "Abdourahman Moussa", role = "Formateur"),
    MemberInfo(id = "m4", name = "Bodiong Loic", role = "Formateur"),
    MemberInfo(id = "m2", name = "Ebang Didier", role = "Formateur"),
    MemberInfo(id = "m7", name = "Mavia Joel", role = "Formateur"),
    MemberInfo(id = "m1", name = "Ombede Lavie", role = "Formateur / Trésorier"),
    MemberInfo(id = "m6", name = "Pokassa Gabriella", role = "Formateur"),
    MemberInfo(id = "m3", name = "Yaka Maimouna", role = "Formateur")
)

fun activeCotisMonthsForYear(year: Int): List<Int> = when {
    year < COTIS_START_YEAR -> emptyList()
    year == COTIS_START_YEAR -> (COTIS_START_MONTH..11).toList() // Mai à Décembre (8 mois)
    else -> (0..11).toList()
}

fun isBeforeCotisStart(year: Int, month: Int): Boolean =
    year < COTIS_START_YEAR || (year == COTIS_START_YEAR && month < COTIS_START_MONTH)

@Keep
@IgnoreExtraProperties
data class PaymentDoc(
    @DocumentId val id: String = "",
    val caisseId: String = CAISSE_ID,
    val year: Long = 0L,
    val month: Long = 0L,
    val memberId: String = "",
    val memberName: String = "",
    val amount: Long = COTISATION_MENSUELLE,
    val paidDate: String = "",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionDoc(
    @DocumentId val id: String = "",
    val caisseId: String = CAISSE_ID,
    val type: String = "depense", // "cotisation", "entree", "depense"
    val label: String = "",
    val amount: Long = 0L,
    val txDate: String = "",
    val refKey: String? = null,
    val beneficiary: String? = null,
    val invoiceRef: String? = null,
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FormationSessionDoc(
    @DocumentId val id: String = "",
    val caisseId: String = CAISSE_ID,
    val title: String = "",
    val sessionDate: String = "",
    val traineeCount: Long = 0L,
    val trainerCount: Long = 1L,
    val notes: String? = null,
    val paidIndemnityIds: String? = null,
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun FormationSessionDoc.paidIndemnitySet(): Set<String> =
    paidIndemnityIds
        .orEmpty()
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

fun encodePaidIndemnityIds(ids: Set<String>): String =
    ids.map { it.trim().replace(Regex("[^a-zA-Z0-9_]"), "") }
        .filter { it.isNotEmpty() }
        .sorted()
        .joinToString(",")
        .take(200)

@Keep
@IgnoreExtraProperties
data class MaterialExpenseDoc(
    @DocumentId val id: String = "",
    val caisseId: String = CAISSE_ID,
    val sessionId: String = "",
    val label: String = "",
    val amount: Long = 0L,
    val expenseDate: String = "",
    val beneficiary: String? = null,
    val invoiceRef: String? = null,
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CaissePrivateDoc(
    @DocumentId val id: String = "",
    val caisseId: String = CAISSE_ID,
    val pinHash: String = DEFAULT_PIN_HASH,
    val treasurerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "member",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SessionBreakdown(
    val session: FormationSessionDoc,
    val expenses: List<MaterialExpenseDoc>,
    val totalMaterialFee: Long,      // 3 000 * apprenants
    val purchaseBudget: Long,        // 1 500 * apprenants
    val purchaseExpenses: Long,      // Dépenses liées à l'achat du matériel
    val purchaseRemainder: Long,     // 1 500 * apprenants - dépenses
    val indemnitiesPool: Long,       // 500 * apprenants
    val indemnityPerTrainer: Long,   // indemnitiesPool / nb formateurs
    val indemnityRemainder: Long,    // Reste d'arrondi des indemnités
    val equipmentFund: Long,         // 500 * apprenants (acquisition matériel de formation)
    val caisseShare: Long,           // 500 * apprenants (caisse des formateurs)
    val remainingMaterialTotal: Long // Reste strict de l'achat du matériel (purchaseRemainder)
)

data class FormationSummary(
    val sessionCount: Int = 0,
    val totalTrainees: Long = 0L,
    val totalMaterialFee: Long = 0L,
    val totalPurchaseBudget: Long = 0L,
    val totalPurchaseExpenses: Long = 0L,
    val totalPurchaseRemainder: Long = 0L,
    val totalIndemnitiesPool: Long = 0L,
    val totalIndemnityRemainder: Long = 0L,
    val totalEquipmentFund: Long = 0L,
    val totalCaisseShare: Long = 0L,
    val totalRemainingMaterial: Long = 0L
)

data class TreasuryTotals(
    val cotisTotal: Long = 0L,
    val otherIn: Long = 0L,
    val totalOut: Long = 0L,
    val formationSummary: FormationSummary = FormationSummary(),
    val balance: Long = 0L // cotisTotal + totalCaisseShare + totalRemainingMaterial + otherIn - totalOut
)

data class MemberMonthStatus(
    val member: MemberInfo,
    val paid: Boolean,
    val date: String,
    val isActiveMonth: Boolean = true
)

data class MonthlyStats(
    val year: Int,
    val month: Int,
    val isActiveMonth: Boolean,
    val cotisCollected: Long,
    val expected: Long,
    val otherIn: Long,
    val out: Long,
    val monthNet: Long,
    val membersStatus: List<MemberMonthStatus>,
    val otherTxs: List<TransactionDoc>,
    val sessions: List<SessionBreakdown> = emptyList(),
    val formationSummary: FormationSummary = FormationSummary()
)

data class AnnualMemberRow(
    val member: MemberInfo,
    val monthsPaid: List<Boolean>,
    val paidCount: Int,
    val activeMonthsCount: Int,
    val totalPaid: Long,
    val due: Long
)

data class AnnualStats(
    val year: Int,
    val activeMonths: List<Int>,
    val totalCotis: Long,
    val expected: Long,
    val otherIn: Long,
    val totalOut: Long,
    val yearNet: Long,
    val rows: List<AnnualMemberRow>,
    val sessions: List<SessionBreakdown> = emptyList(),
    val formationSummary: FormationSummary = FormationSummary()
)

enum class TxType(val raw: String, val labelFr: String) {
    COTISATION("cotisation", "Cotisation"),
    ENTREE("entree", "Entrée"),
    DEPENSE("depense", "Dépense");

    companion object {
        fun fromRaw(raw: String): TxType =
            entries.firstOrNull { it.raw == raw } ?: DEPENSE
    }
}

fun payKey(year: Int, monthIndex: Int, memberId: String): String =
    "$year-$monthIndex-$memberId"

// Exact PIN hash algorithm from the original HTML app so existing PINs stay 100% compatible
fun hashPin(pin: String): String {
    var h = 0L
    for (ch in pin) {
        h = (h * 31L + ch.code.toLong()) % 1000000007L
    }
    return h.toString()
}

fun formatFcfa(amount: Long): String {
    val neg = amount < 0L
    val absVal = kotlin.math.abs(amount).toString()
    val grouped = buildString {
        for (i in absVal.indices) {
            if (i > 0 && (absVal.length - i) % 3 == 0) append(' ')
            append(absVal[i])
        }
    }
    return (if (neg) "-" else "") + "$grouped FCFA"
}

fun formatShortF(amount: Long): String {
    val neg = amount < 0L
    val absVal = kotlin.math.abs(amount).toString()
    val grouped = buildString {
        for (i in absVal.indices) {
            if (i > 0 && (absVal.length - i) % 3 == 0) append(' ')
            append(absVal[i])
        }
    }
    return (if (neg) "-" else "") + "$grouped F"
}

fun getInitials(name: String): String {
    return name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .map { it.first().uppercaseChar() }
        .joinToString("")
        .take(2)
}

fun todayIso(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun computeSessionBreakdown(
    session: FormationSessionDoc,
    allExpenses: List<MaterialExpenseDoc>
): SessionBreakdown {
    val linked = allExpenses
        .filter { it.sessionId == session.id }
        .sortedByDescending { it.expenseDate }
    val n = session.traineeCount.coerceAtLeast(0L)
    val f = session.trainerCount.coerceAtLeast(1L)

    val totalMaterialFee = n * FORMATION_FEE_PER_TRAINEE
    val purchaseBudget = n * FORMATION_PURCHASE_PER_TRAINEE
    val purchaseExpenses = linked.sumOf { it.amount }
    val purchaseRemainder = purchaseBudget - purchaseExpenses
    val indemnitiesPool = n * FORMATION_INDEMNITY_PER_TRAINEE
    val indemnityPerTrainer = if (session.trainerCount > 0L) indemnitiesPool / f else 0L
    val indemnityRemainder = if (session.trainerCount > 0L) indemnitiesPool % f else indemnitiesPool
    val equipmentFund = n * FORMATION_EQUIPMENT_PER_TRAINEE
    val caisseShare = n * FORMATION_CAISSE_PER_TRAINEE

    return SessionBreakdown(
        session = session,
        expenses = linked,
        totalMaterialFee = totalMaterialFee,
        purchaseBudget = purchaseBudget,
        purchaseExpenses = purchaseExpenses,
        purchaseRemainder = purchaseRemainder,
        indemnitiesPool = indemnitiesPool,
        indemnityPerTrainer = indemnityPerTrainer,
        indemnityRemainder = indemnityRemainder,
        equipmentFund = equipmentFund,
        caisseShare = caisseShare,
        remainingMaterialTotal = purchaseRemainder
    )
}

fun computeFormationSummary(
    sessions: List<FormationSessionDoc>,
    allExpenses: List<MaterialExpenseDoc>
): FormationSummary {
    val breakdowns = sessions.map { computeSessionBreakdown(it, allExpenses) }
    val totalTrainees = breakdowns.sumOf { it.session.traineeCount.coerceAtLeast(0L) }
    val totalMaterialFee = breakdowns.sumOf { it.totalMaterialFee }
    val totalPurchaseBudget = breakdowns.sumOf { it.purchaseBudget }
    val totalPurchaseExpenses = breakdowns.sumOf { it.purchaseExpenses }
    val totalPurchaseRemainder = breakdowns.sumOf { it.purchaseRemainder }
    val totalIndemnitiesPool = breakdowns.sumOf { it.indemnitiesPool }
    val totalIndemnityRemainder = breakdowns.sumOf { it.indemnityRemainder }
    val totalEquipmentFund = breakdowns.sumOf { it.equipmentFund }
    val totalCaisseShare = breakdowns.sumOf { it.caisseShare }

    return FormationSummary(
        sessionCount = breakdowns.size,
        totalTrainees = totalTrainees,
        totalMaterialFee = totalMaterialFee,
        totalPurchaseBudget = totalPurchaseBudget,
        totalPurchaseExpenses = totalPurchaseExpenses,
        totalPurchaseRemainder = totalPurchaseRemainder,
        totalIndemnitiesPool = totalIndemnitiesPool,
        totalIndemnityRemainder = totalIndemnityRemainder,
        totalEquipmentFund = totalEquipmentFund,
        totalCaisseShare = totalCaisseShare,
        totalRemainingMaterial = totalPurchaseRemainder
    )
}

fun computeTotals(
    transactions: List<TransactionDoc>,
    sessions: List<FormationSessionDoc> = emptyList(),
    materialExpenses: List<MaterialExpenseDoc> = emptyList()
): TreasuryTotals {
    var cotis = 0L
    var otherIn = 0L
    var out = 0L
    for (tx in transactions) {
        when (TxType.fromRaw(tx.type)) {
            TxType.COTISATION -> cotis += tx.amount
            TxType.ENTREE -> otherIn += tx.amount
            TxType.DEPENSE -> out += tx.amount
        }
    }
    val formSummary = computeFormationSummary(sessions, materialExpenses)
    return TreasuryTotals(
        cotisTotal = cotis,
        otherIn = otherIn,
        totalOut = out,
        formationSummary = formSummary,
        balance = cotis + formSummary.totalCaisseShare + formSummary.totalRemainingMaterial + otherIn - out
    )
}

fun computeMonthlyStats(
    year: Int,
    month: Int,
    paymentsByKey: Map<String, PaymentDoc>,
    transactions: List<TransactionDoc>,
    sessions: List<FormationSessionDoc> = emptyList(),
    materialExpenses: List<MaterialExpenseDoc> = emptyList()
): MonthlyStats {
    val activeMonth = !isBeforeCotisStart(year, month)
    var cotisCollected = 0L
    val membersStatus = MEMBERS.map { member ->
        val p = paymentsByKey[payKey(year, month, member.id)]
        val paid = p != null
        if (paid) cotisCollected += COTISATION_MENSUELLE
        MemberMonthStatus(
            member = member,
            paid = paid,
            date = p?.paidDate?.ifBlank { "-" } ?: "-",
            isActiveMonth = activeMonth
        )
    }
    val prefix = String.format(Locale.US, "%04d-%02d", year, month + 1)
    var otherIn = 0L
    var out = 0L
    val otherTxs = mutableListOf<TransactionDoc>()
    for (tx in transactions) {
        if (tx.txDate.startsWith(prefix) && tx.type != TxType.COTISATION.raw) {
            otherTxs.add(tx)
            when (TxType.fromRaw(tx.type)) {
                TxType.ENTREE -> otherIn += tx.amount
                TxType.DEPENSE -> out += tx.amount
                else -> {}
            }
        }
    }
    val monthSessions = sessions
        .filter { it.sessionDate.startsWith(prefix) }
        .sortedByDescending { it.sessionDate }
    val monthBreakdowns = monthSessions.map { computeSessionBreakdown(it, materialExpenses) }
    val monthFormSummary = computeFormationSummary(monthSessions, materialExpenses)

    val sortedOther = otherTxs.sortedByDescending { it.txDate }
    return MonthlyStats(
        year = year,
        month = month,
        isActiveMonth = activeMonth,
        cotisCollected = cotisCollected,
        expected = if (activeMonth) MEMBERS.size * COTISATION_MENSUELLE else 0L,
        otherIn = otherIn,
        out = out,
        monthNet = cotisCollected + monthFormSummary.totalCaisseShare + monthFormSummary.totalRemainingMaterial + otherIn - out,
        membersStatus = membersStatus,
        otherTxs = sortedOther,
        sessions = monthBreakdowns,
        formationSummary = monthFormSummary
    )
}

fun computeAnnualStats(
    year: Int,
    paymentsByKey: Map<String, PaymentDoc>,
    transactions: List<TransactionDoc>,
    sessions: List<FormationSessionDoc> = emptyList(),
    materialExpenses: List<MaterialExpenseDoc> = emptyList()
): AnnualStats {
    val activeMonths = activeCotisMonthsForYear(year)
    var totalCotis = 0L
    val rows = MEMBERS.map { member ->
        val months = (0..11).map { m ->
            paymentsByKey.containsKey(payKey(year, m, member.id))
        }
        val paidCount = months.count { it }
        val activeUnpaidCount = activeMonths.count { m -> !months[m] }
        val totalPaid = paidCount * COTISATION_MENSUELLE
        totalCotis += totalPaid
        AnnualMemberRow(
            member = member,
            monthsPaid = months,
            paidCount = paidCount,
            activeMonthsCount = activeMonths.size,
            totalPaid = totalPaid,
            due = activeUnpaidCount * COTISATION_MENSUELLE
        )
    }
    val prefix = String.format(Locale.US, "%04d-", year)
    var otherIn = 0L
    var out = 0L
    for (tx in transactions) {
        if (tx.txDate.startsWith(prefix) && tx.type != TxType.COTISATION.raw) {
            when (TxType.fromRaw(tx.type)) {
                TxType.ENTREE -> otherIn += tx.amount
                TxType.DEPENSE -> out += tx.amount
                else -> {}
            }
        }
    }
    val yearSessions = sessions
        .filter { it.sessionDate.startsWith(prefix) }
        .sortedByDescending { it.sessionDate }
    val yearBreakdowns = yearSessions.map { computeSessionBreakdown(it, materialExpenses) }
    val yearFormSummary = computeFormationSummary(yearSessions, materialExpenses)

    return AnnualStats(
        year = year,
        activeMonths = activeMonths,
        totalCotis = totalCotis,
        expected = MEMBERS.size * activeMonths.size.toLong() * COTISATION_MENSUELLE,
        otherIn = otherIn,
        totalOut = out,
        yearNet = totalCotis + yearFormSummary.totalCaisseShare + yearFormSummary.totalRemainingMaterial + otherIn - out,
        rows = rows,
        sessions = yearBreakdowns,
        formationSummary = yearFormSummary
    )
}

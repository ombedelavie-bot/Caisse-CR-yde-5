package com.example.data

import java.util.Locale

data class DraftMaterialExpense(
    val id: Long,
    val label: String = "",
    val amountStr: String = "",
    val beneficiary: String = "",
    val invoiceRef: String = ""
)

data class MaterialExpenseDraftInput(
    val label: String,
    val amount: Long,
    val beneficiary: String = "",
    val invoiceRef: String = ""
)

data class ExpenseVoucher(
    val voucherNumber: String,
    val category: String,
    val contextTitle: String,
    val label: String,
    val amount: Long,
    val date: String,
    val beneficiary: String = "",
    val invoiceRef: String = "",
    val treasurerName: String = TREASURER_NAME
)

fun buildVoucherNumber(prefix: String, docId: String, date: String): String {
    val cleanDate = date.replace("-", "").take(8).ifBlank { "00000000" }
    val suffix = docId
        .replace(Regex("[^a-zA-Z0-9]"), "")
        .takeLast(5)
        .uppercase(Locale.US)
        .ifBlank { "00001" }
    return "BS-$prefix-$cleanDate-$suffix"
}

fun MaterialExpenseDoc.toExpenseVoucher(sessionTitle: String?): ExpenseVoucher = ExpenseVoucher(
    voucherNumber = buildVoucherNumber("MAT", id, expenseDate),
    category = "Achat matériel de formation",
    contextTitle = sessionTitle?.ifBlank { "Session de formation" } ?: "Session de formation",
    label = label,
    amount = amount,
    date = expenseDate,
    beneficiary = beneficiary.orEmpty().trim(),
    invoiceRef = invoiceRef.orEmpty().trim(),
    treasurerName = TREASURER_NAME
)

fun TransactionDoc.toExpenseVoucher(): ExpenseVoucher = ExpenseVoucher(
    voucherNumber = buildVoucherNumber("CAI", id, txDate),
    category = "Caisse des Formateurs",
    contextTitle = "Dépense générale de caisse",
    label = label,
    amount = amount,
    date = txDate,
    beneficiary = beneficiary.orEmpty().trim(),
    invoiceRef = invoiceRef.orEmpty().trim(),
    treasurerName = TREASURER_NAME
)

fun amountToFrenchWords(amount: Long): String {
    if (amount == 0L) return "zéro"
    val absVal = kotlin.math.abs(amount)
    val words = convertBelowBillion(absVal).trim()
    val capitalized = words.replaceFirstChar { it.uppercaseChar() }
    val prefix = if (amount < 0L) "Moins " else ""
    return "$prefix$capitalized franc${if (absVal > 1L) "s" else ""} CFA"
}

private fun convertBelowBillion(n: Long): String {
    if (n >= 1_000_000_000L) return n.toString()
    val millions = n / 1_000_000L
    val remAfterMillions = n % 1_000_000L
    val thousands = remAfterMillions / 1_000L
    val rest = remAfterMillions % 1_000L

    val parts = mutableListOf<String>()
    if (millions > 0L) {
        parts.add(
            if (millions == 1L) "un million"
            else "${convertBelowThousand(millions.toInt())} millions"
        )
    }
    if (thousands > 0L) {
        parts.add(
            if (thousands == 1L) "mille"
            else "${convertBelowThousand(thousands.toInt())} mille"
        )
    }
    if (rest > 0L) {
        parts.add(convertBelowThousand(rest.toInt()))
    }
    return parts.joinToString(" ")
}

private fun convertBelowThousand(n: Int): String {
    val units = arrayOf(
        "", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf",
        "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize",
        "dix-sept", "dix-huit", "dix-neuf"
    )
    val tens = arrayOf("", "", "vingt", "trente", "quarante", "cinquante", "soixante")

    val h = n / 100
    val r = n % 100
    val parts = mutableListOf<String>()

    if (h > 0) {
        if (h == 1) {
            parts.add("cent")
        } else {
            parts.add(if (r == 0) "${units[h]} cents" else "${units[h]} cent")
        }
    }

    if (r > 0) {
        when {
            r < 20 -> parts.add(units[r])
            r < 70 -> {
                val t = r / 10
                val u = r % 10
                parts.add(
                    when (u) {
                        0 -> tens[t]
                        1 -> "${tens[t]} et un"
                        else -> "${tens[t]}-${units[u]}"
                    }
                )
            }
            r < 80 -> {
                val u = r - 60
                parts.add(if (u == 11) "soixante et onze" else "soixante-${units[u]}")
            }
            else -> {
                val u = r - 80
                parts.add(
                    when (u) {
                        0 -> "quatre-vingts"
                        else -> "quatre-vingt-${units[u]}"
                    }
                )
            }
        }
    }
    return parts.joinToString(" ")
}

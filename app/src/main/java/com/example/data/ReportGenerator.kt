package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ReportGenerator {

    private const val RED_PRIMARY = 0xFFC8102E.toInt()
    private const val RED_CROSS = 0xFFE30613.toInt()
    private const val GREEN_PAID = 0xFF0E8A4B.toInt()
    private const val TEXT_DARK = 0xFF1A202C.toInt()
    private const val TEXT_MUTED = 0xFF555555.toInt()
    private const val BORDER_GRAY = 0xFFCBD5E1.toInt()
    private const val HEADER_BG = 0xFFF1F5F9.toInt()

    fun drawCameroonRedCrossBitmap(sizePx: Int = 240): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = sizePx / 200f
        canvas.scale(scale, scale)

        val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 17)
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        }
        val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 17)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val redFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RED_CROSS
            style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 17)
            textSize = 12.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
        }

        canvas.drawCircle(100f, 100f, 95f, whiteFill)
        canvas.drawCircle(100f, 100f, 95f, outerStroke)
        canvas.drawCircle(100f, 100f, 62f, whiteFill)
        canvas.drawCircle(100f, 100f, 62f, innerStroke)

        val topRect = RectF(27f, 27f, 173f, 173f)
        val topPath = Path().apply { addArc(topRect, 172f, 196f) }
        canvas.drawTextOnPath("CROIX - ROUGE CAMEROUNAISE", topPath, 0f, 4.5f, textPaint)

        val botRect = RectF(16f, 16f, 184f, 184f)
        val botPath = Path().apply { addArc(botRect, 178f, -176f) }
        canvas.drawTextOnPath("CAMEROON RED CROSS", botPath, 0f, -2.5f, textPaint)

        val crossPath = Path().apply {
            moveTo(85f, 55f); lineTo(115f, 55f); lineTo(115f, 85f)
            lineTo(145f, 85f); lineTo(145f, 115f); lineTo(115f, 115f)
            lineTo(115f, 145f); lineTo(85f, 145f); lineTo(85f, 115f)
            lineTo(55f, 115f); lineTo(55f, 85f); lineTo(85f, 85f)
            close()
        }
        canvas.drawPath(crossPath, redFill)
        return bmp
    }

    private fun logoPngBase64(): String {
        val bmp = drawCameroonRedCrossBitmap(180)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun makePaints(): PdfPaints = PdfPaints(
        title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        },
        org = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RED_PRIMARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        },
        sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 9f
        },
        bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        },
        cell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 8.2f
        },
        border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER_GRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        },
        fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HEADER_BG
            style = Paint.Style.FILL
        },
        redLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RED_PRIMARY
            strokeWidth = 2.2f
        }
    )

    private data class PdfPaints(
        val title: Paint,
        val org: Paint,
        val sub: Paint,
        val bold: Paint,
        val cell: Paint,
        val border: Paint,
        val fill: Paint,
        val redLine: Paint
    )

    private fun drawPdfHeader(canvas: Canvas, paints: PdfPaints, title: String, subtitle: String) {
        canvas.drawText("CROIX-ROUGE CAMEROUNAISE", 40f, 50f, paints.org)
        canvas.drawText(title, 40f, 70f, paints.title)
        canvas.drawText(subtitle, 40f, 86f, paints.sub)
        val logo = drawCameroonRedCrossBitmap(120)
        canvas.drawBitmap(logo, null, RectF(492f, 26f, 555f, 89f), null)
        canvas.drawLine(40f, 98f, 555f, 98f, paints.redLine)
    }

    private fun drawKpiRow(canvas: Canvas, paints: PdfPaints, topY: Float, kpis: List<Pair<String, String>>) {
        val boxW = 515f / kpis.size.toFloat()
        kpis.forEachIndexed { idx, (label, value) ->
            val left = 40f + idx * boxW
            canvas.drawRect(RectF(left, topY, left + boxW, topY + 38f), paints.border)
            paints.sub.textSize = 7.2f
            canvas.drawText(label, left + 6f, topY + 13f, paints.sub)
            paints.bold.textSize = 8.6f
            canvas.drawText(value, left + 6f, topY + 29f, paints.bold)
        }
        paints.sub.textSize = 9f
        paints.bold.textSize = 9f
    }

    private fun drawFormationSummaryBox(
        canvas: Canvas,
        paints: PdfPaints,
        startY: Float,
        heading: String,
        fs: FormationSummary
    ): Float {
        var y = startY
        paints.bold.textSize = 10.2f
        canvas.drawText(heading, 40f, y, paints.bold)
        y += 8f
        drawKpiRow(
            canvas, paints, y,
            listOf(
                "Sessions / Apprenants" to "${fs.sessionCount} ses. • ${fs.totalTrainees} appr.",
                "Quote-part mat. (3 000/a)" to formatFcfa(fs.totalMaterialFee),
                "Achat matériel (1 500/a)" to formatFcfa(fs.totalPurchaseBudget),
                "Dépenses achat matériel" to formatFcfa(fs.totalPurchaseExpenses)
            )
        )
        y += 40f
        drawKpiRow(
            canvas, paints, y,
            listOf(
                "Reste achat matériel" to formatFcfa(fs.totalPurchaseRemainder),
                "Indemnités form. (500/a)" to formatFcfa(fs.totalIndemnitiesPool),
                "Acq. matériel form. (500/a)" to formatFcfa(fs.totalEquipmentFund),
                "Part caisse form. (500/a)" to formatFcfa(fs.totalCaisseShare)
            )
        )
        y += 44f
        canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.fill)
        canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.border)
        paints.bold.textSize = 8.5f
        canvas.drawText(
            "Solde restant achat matériel (1 500 F/appr. − dépenses manuelles) : ${formatFcfa(fs.totalRemainingMaterial)}",
            48f, y + 13f, paints.bold
        )
        return y + 28f
    }

    private fun drawFooter(canvas: Canvas, paints: PdfPaints, y: Float) {
        val safeY = y.coerceAtMost(805f)
        paints.sub.textSize = 9f
        canvas.drawText("Édité le : ${todayIso()}", 40f, safeY, paints.sub)
        paints.bold.textSize = 9.5f
        canvas.drawText("Le Trésorier : $TREASURER_NAME", 375f, safeY, paints.bold)
    }

    fun generateMonthlyPdfBytes(stats: MonthlyStats, totals: TreasuryTotals): ByteArray {
        val doc = PdfDocument()
        val paints = makePaints()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val periodNote = if (!stats.isActiveMonth) " (hors période cotisations)" else ""
        drawPdfHeader(
            canvas, paints,
            "Bilan Mensuel - Caisse des Formateurs",
            "Comité d'Arrondissement de Yaoundé 5 • ${MONTHS_FR[stats.month]} ${stats.year}$periodNote"
        )

        var y = 112f
        drawKpiRow(
            canvas, paints, y,
            listOf(
                "Cotisations reçues" to formatFcfa(stats.cotisCollected),
                "Part caisse form." to formatFcfa(stats.formationSummary.totalCaisseShare),
                "Autres entrées" to formatFcfa(stats.otherIn),
                "Dépenses caisse" to formatFcfa(stats.out)
            )
        )
        y += 42f
        drawKpiRow(
            canvas, paints, y,
            listOf(
                "Quote-part matériel" to formatFcfa(stats.formationSummary.totalMaterialFee),
                "Solde rest. achat mat." to formatFcfa(stats.formationSummary.totalRemainingMaterial),
                "Solde net du mois" to formatFcfa(stats.monthNet),
                "Solde global caisse" to formatFcfa(totals.balance)
            )
        )
        y += 56f

        paints.bold.textSize = 10.2f
        canvas.drawText("État des cotisations (1 000 FCFA / formateur • début mai 2026)", 40f, y, paints.bold)
        y += 8f

        val colX = floatArrayOf(40f, 65f, 230f, 355f, 425f, 488f, 555f)
        canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.fill)
        canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.border)
        paints.bold.textSize = 8f
        canvas.drawText("#", colX[0] + 6f, y + 13f, paints.bold)
        canvas.drawText("Nom du Formateur", colX[1] + 6f, y + 13f, paints.bold)
        canvas.drawText("Fonction", colX[2] + 6f, y + 13f, paints.bold)
        canvas.drawText("Statut", colX[3] + 6f, y + 13f, paints.bold)
        canvas.drawText("Montant", colX[4] + 6f, y + 13f, paints.bold)
        canvas.drawText("Date", colX[5] + 6f, y + 13f, paints.bold)
        y += 20f

        stats.membersStatus.forEachIndexed { idx, row ->
            canvas.drawRect(RectF(40f, y, 555f, y + 19f), paints.border)
            paints.cell.color = TEXT_DARK
            canvas.drawText("${idx + 1}", colX[0] + 6f, y + 13f, paints.cell)
            canvas.drawText(row.member.name.take(28), colX[1] + 6f, y + 13f, paints.cell)
            canvas.drawText(row.member.role.take(22), colX[2] + 6f, y + 13f, paints.cell)
            val statusTxt = when {
                row.paid -> "PAYÉ"
                !row.isActiveMonth -> "NON DÛ"
                else -> "IMPAYÉ"
            }
            paints.bold.color = when {
                row.paid -> GREEN_PAID
                !row.isActiveMonth -> TEXT_MUTED
                else -> RED_PRIMARY
            }
            paints.bold.textSize = 8f
            canvas.drawText(statusTxt, colX[3] + 6f, y + 13f, paints.bold)
            paints.bold.color = TEXT_DARK
            canvas.drawText(if (row.paid) "1 000 F" else "0 F", colX[4] + 6f, y + 13f, paints.cell)
            canvas.drawText(row.date, colX[5] + 6f, y + 13f, paints.cell)
            y += 19f
        }

        if (stats.sessions.isNotEmpty()) {
            y += 22f
            if (y > 600f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            y = drawFormationSummaryBox(
                canvas, paints, y,
                "Formations en premiers secours du mois (${stats.sessions.size} session(s))",
                stats.formationSummary
            )
            stats.sessions.forEach { sb ->
                if (y > 740f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.border)
                paints.bold.textSize = 8f
                canvas.drawText(
                    "${sb.session.sessionDate} • ${sb.session.title.take(36)} (${sb.session.traineeCount} appr., ${sb.session.trainerCount} form.)",
                    46f, y + 13f, paints.bold
                )
                paints.cell.textSize = 8f
                canvas.drawText("Reste ach: ${formatShortF(sb.purchaseRemainder)} | Ind: ${formatShortF(sb.indemnityPerTrainer)}/f", 382f, y + 13f, paints.cell)
                y += 20f
            }
        }

        if (stats.otherTxs.isNotEmpty()) {
            y += 20f
            if (y > 700f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            paints.bold.textSize = 10.2f
            canvas.drawText("Autres entrées et dépenses de caisse", 40f, y, paints.bold)
            y += 8f
            canvas.drawRect(RectF(40f, y, 555f, y + 18f), paints.fill)
            canvas.drawRect(RectF(40f, y, 555f, y + 18f), paints.border)
            paints.bold.textSize = 8f
            canvas.drawText("Date", 46f, y + 12f, paints.bold)
            canvas.drawText("Type", 122f, y + 12f, paints.bold)
            canvas.drawText("Libellé", 190f, y + 12f, paints.bold)
            canvas.drawText("Montant", 468f, y + 12f, paints.bold)
            y += 18f
            stats.otherTxs.forEach { tx ->
                if (y > 760f) return@forEach
                canvas.drawRect(RectF(40f, y, 555f, y + 18f), paints.border)
                canvas.drawText(tx.txDate, 46f, y + 12f, paints.cell)
                canvas.drawText(TxType.fromRaw(tx.type).labelFr, 122f, y + 12f, paints.cell)
                canvas.drawText(tx.label.take(44), 190f, y + 12f, paints.cell)
                canvas.drawText(formatFcfa(tx.amount), 468f, y + 12f, paints.cell)
                y += 18f
            }
        }

        drawFooter(canvas, paints, y + 32f)
        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun generateAnnualPdfBytes(stats: AnnualStats, totals: TreasuryTotals): ByteArray {
        val doc = PdfDocument()
        val paints = makePaints()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val note = if (stats.year == COTIS_START_YEAR) " • Cotisations actives mai–décembre" else ""
        drawPdfHeader(
            canvas, paints,
            "Bilan Annuel - Caisse des Formateurs",
            "Comité d'Arrondissement de Yaoundé 5 • Exercice ${stats.year}$note"
        )

        var y = 112f
        drawKpiRow(
            canvas, paints, y,
            listOf(
                "Cotisations ${stats.year}" to formatFcfa(stats.totalCotis),
                "Part caisse formations" to formatFcfa(stats.formationSummary.totalCaisseShare),
                "Autres entrées ${stats.year}" to formatFcfa(stats.otherIn),
                "Dépenses caisse ${stats.year}" to formatFcfa(stats.totalOut)
            )
        )
        y += 42f
        drawKpiRow(
            canvas, paints, y,
            listOf(
                "Quote-part matériel" to formatFcfa(stats.formationSummary.totalMaterialFee),
                "Solde rest. achat mat." to formatFcfa(stats.formationSummary.totalRemainingMaterial),
                "Solde net ${stats.year}" to formatFcfa(stats.yearNet),
                "Solde global caisse" to formatFcfa(totals.balance)
            )
        )
        y += 56f

        paints.bold.textSize = 10.2f
        canvas.drawText("Tableau annuel des cotisations par formateur", 40f, y, paints.bold)
        y += 8f

        canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.fill)
        canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.border)
        paints.bold.textSize = 7.8f
        canvas.drawText("Formateur", 46f, y + 13f, paints.bold)
        val monthStart = 180f
        val mStep = 21f
        MONTHS_SHORT_FR.forEachIndexed { idx, ms ->
            canvas.drawText(ms.take(1), monthStart + idx * mStep + 6f, y + 13f, paints.bold)
        }
        canvas.drawText("Payé", 436f, y + 13f, paints.bold)
        canvas.drawText("Reste", 498f, y + 13f, paints.bold)
        y += 20f

        stats.rows.forEach { r ->
            canvas.drawRect(RectF(40f, y, 555f, y + 19f), paints.border)
            paints.cell.color = TEXT_DARK
            canvas.drawText(r.member.name.take(24), 46f, y + 13f, paints.cell)
            r.monthsPaid.forEachIndexed { idx, paid ->
                val inactive = isBeforeCotisStart(stats.year, idx)
                paints.cell.color = when {
                    paid -> GREEN_PAID
                    inactive -> 0xFFBBBBBB.toInt()
                    else -> TEXT_MUTED
                }
                canvas.drawText(if (paid) "OK" else if (inactive) "·" else "-", monthStart + idx * mStep + 4f, y + 13f, paints.cell)
            }
            paints.cell.color = TEXT_DARK
            paints.bold.textSize = 8f
            canvas.drawText(formatShortF(r.totalPaid), 436f, y + 13f, paints.bold)
            canvas.drawText(formatShortF(r.due), 498f, y + 13f, paints.cell)
            y += 19f
        }

        if (stats.sessions.isNotEmpty()) {
            y += 24f
            y = drawFormationSummaryBox(
                canvas, paints, y,
                "Synthèse des formations premiers secours (${stats.year})",
                stats.formationSummary
            )
            stats.sessions.forEach { sb ->
                if (y > 750f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawRect(RectF(40f, y, 555f, y + 19f), paints.border)
                paints.bold.textSize = 7.8f
                canvas.drawText(
                    "${sb.session.sessionDate} • ${sb.session.title.take(36)} (${sb.session.traineeCount} appr.)",
                    46f, y + 13f, paints.bold
                )
                paints.cell.textSize = 7.6f
                canvas.drawText(
                    "3000x: ${formatShortF(sb.totalMaterialFee)} | Dép: ${formatShortF(sb.purchaseExpenses)} | Reste: ${formatShortF(sb.remainingMaterialTotal)}",
                    340f, y + 13f, paints.cell
                )
                y += 19f
            }
        }

        drawFooter(canvas, paints, y + 34f)
        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun generateSessionPdfBytes(sb: SessionBreakdown): ByteArray {
        val doc = PdfDocument()
        val paints = makePaints()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas

        drawPdfHeader(
            canvas, paints,
            "Bilan de Session - Premiers Secours",
            "Comité d'Arrondissement de Yaoundé 5 • ${sb.session.title} (${sb.session.sessionDate})"
        )

        var y = 114f
        drawKpiRow(
            canvas, paints, y,
            listOf(
                "Apprenants" to "${sb.session.traineeCount}",
                "Formateurs" to "${sb.session.trainerCount}",
                "Barème / apprenant" to "3 000 FCFA",
                "Total quote-part matériel" to formatFcfa(sb.totalMaterialFee)
            )
        )
        y += 52f

        paints.bold.textSize = 10.5f
        canvas.drawText("Répartition réglementaire (3 000 FCFA × ${sb.session.traineeCount} apprenants)", 40f, y, paints.bold)
        y += 10f

        val lines = listOf(
            Triple("1. Enveloppe achat du matériel (1 500 F / appr.)", formatFcfa(sb.purchaseBudget), "Budget consommables"),
            Triple("   • Dépenses effectuées (saisie manuelle)", "-${formatFcfa(sb.purchaseExpenses)}", "${sb.expenses.size} dépense(s)"),
            Triple("   • Reste sur achat du matériel", formatFcfa(sb.purchaseRemainder), if (sb.purchaseRemainder >= 0) "Excédent / reste" else "Dépassement"),
            Triple("2. Indemnités des formateurs (500 F / appr.)", formatFcfa(sb.indemnitiesPool), "${formatFcfa(sb.indemnityPerTrainer)} / formateur"),
            Triple("   • Reste d'arrondi indemnités", formatFcfa(sb.indemnityRemainder), "Pour ${sb.session.trainerCount} formateur(s)"),
            Triple("3. Acquisition matériel de formation (500 F / appr.)", formatFcfa(sb.equipmentFund), "Fonds d'équipement"),
            Triple("4. Caisse des formateurs (500 F / appr.)", formatFcfa(sb.caisseShare), "Versé à la caisse"),
            Triple("SOLDE RESTANT ACHAT MATÉRIEL", formatFcfa(sb.remainingMaterialTotal), "Reste sur l'achat matériel")
        )
        lines.forEachIndexed { idx, (label, amount, note) ->
            val isTotal = idx == lines.lastIndex || idx == 2
            if (idx == lines.lastIndex) {
                canvas.drawRect(RectF(40f, y, 555f, y + 22f), paints.fill)
            }
            canvas.drawRect(RectF(40f, y, 555f, y + 22f), paints.border)
            val paint = if (isTotal) paints.bold else paints.cell
            paint.textSize = 8.8f
            canvas.drawText(label, 48f, y + 14f, paint)
            canvas.drawText(amount, 335f, y + 14f, paints.bold)
            paints.sub.textSize = 8f
            canvas.drawText(note, 435f, y + 14f, paints.sub)
            y += 22f
        }

        if (!sb.session.notes.isNullOrBlank()) {
            y += 16f
            paints.sub.textSize = 8.5f
            canvas.drawText("Notes / Lieu : ${sb.session.notes}", 40f, y, paints.sub)
        }

        y += 26f
        paints.bold.textSize = 10.2f
        canvas.drawText("Détail des dépenses liées à l'achat du matériel", 40f, y, paints.bold)
        y += 8f
        if (sb.expenses.isEmpty()) {
            paints.sub.textSize = 8.5f
            canvas.drawText("Aucune dépense matériel enregistrée pour cette session.", 40f, y + 12f, paints.sub)
            y += 24f
        } else {
            canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.fill)
            canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.border)
            paints.bold.textSize = 8.2f
            canvas.drawText("Date", 48f, y + 13f, paints.bold)
            canvas.drawText("Désignation / Matériel acheté", 132f, y + 13f, paints.bold)
            canvas.drawText("Montant", 465f, y + 13f, paints.bold)
            y += 20f
            sb.expenses.forEach { exp ->
                if (y > 750f) return@forEach
                canvas.drawRect(RectF(40f, y, 555f, y + 20f), paints.border)
                paints.cell.textSize = 8.2f
                canvas.drawText(exp.expenseDate, 48f, y + 13f, paints.cell)
                canvas.drawText(exp.label.take(48), 132f, y + 13f, paints.cell)
                canvas.drawText(formatFcfa(exp.amount), 465f, y + 13f, paints.bold)
                y += 20f
            }
        }

        drawFooter(canvas, paints, y + 36f)
        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun generateMonthlyCsvBytes(stats: MonthlyStats): ByteArray {
        val fs = stats.formationSummary
        val lines = mutableListOf(
            "Croix-Rouge Camerounaise - Comité d'Arrondissement Yaoundé 5",
            "Bilan Mensuel;${MONTHS_FR[stats.month]} ${stats.year}",
            "Formateur;Fonction;Statut;Montant (FCFA);Date"
        )
        stats.membersStatus.forEach { r ->
            val st = when {
                r.paid -> "Payé"
                !r.isActiveMonth -> "Non dû (avant mai 2026)"
                else -> "Non payé"
            }
            lines.add("${r.member.name};${r.member.role};$st;${if (r.paid) 1000 else 0};${r.date}")
        }
        lines.add("")
        lines.add("Total Cotisations;${stats.cotisCollected}")
        lines.add("Quote-part matériel formations (3 000/appr.);${fs.totalMaterialFee}")
        lines.add("Budget achat matériel (1 500/appr.);${fs.totalPurchaseBudget}")
        lines.add("Dépenses achat matériel;${fs.totalPurchaseExpenses}")
        lines.add("Reste achat matériel;${fs.totalPurchaseRemainder}")
        lines.add("Indemnités formateurs (500/appr.);${fs.totalIndemnitiesPool}")
        lines.add("Acquisition matériel formation (500/appr.);${fs.totalEquipmentFund}")
        lines.add("Part caisse formateurs (500/appr.);${fs.totalCaisseShare}")
        lines.add("Solde restant achat matériel;${fs.totalRemainingMaterial}")
        lines.add("Autres Entrées;${stats.otherIn}")
        lines.add("Dépenses caisse;${stats.out}")
        lines.add("Solde net du mois;${stats.monthNet}")
        return ("\uFEFF" + lines.joinToString("\n")).toByteArray(Charsets.UTF_8)
    }

    fun generateAnnualCsvBytes(stats: AnnualStats): ByteArray {
        val fs = stats.formationSummary
        val lines = mutableListOf(
            "Croix-Rouge Camerounaise - Comité d'Arrondissement Yaoundé 5",
            "Bilan Annuel;${stats.year}",
            "Formateur;${MONTHS_SHORT_FR.joinToString(";")};Total Payé (FCFA);Reste à payer (FCFA)"
        )
        stats.rows.forEach { r ->
            val monthVals = r.monthsPaid.joinToString(";") { if (it) "1000" else "0" }
            lines.add("${r.member.name};$monthVals;${r.totalPaid};${r.due}")
        }
        lines.add("")
        lines.add("Total Cotisations Annuelles;${stats.totalCotis}")
        lines.add("Quote-part matériel formations (3 000/appr.);${fs.totalMaterialFee}")
        lines.add("Budget achat matériel (1 500/appr.);${fs.totalPurchaseBudget}")
        lines.add("Dépenses achat matériel;${fs.totalPurchaseExpenses}")
        lines.add("Reste achat matériel;${fs.totalPurchaseRemainder}")
        lines.add("Indemnités formateurs (500/appr.);${fs.totalIndemnitiesPool}")
        lines.add("Acquisition matériel formation (500/appr.);${fs.totalEquipmentFund}")
        lines.add("Part caisse formateurs (500/appr.);${fs.totalCaisseShare}")
        lines.add("Solde restant achat matériel;${fs.totalRemainingMaterial}")
        lines.add("Autres Entrées Annuelles;${stats.otherIn}")
        lines.add("Dépenses Caisse Annuelles;${stats.totalOut}")
        lines.add("Solde Net Annuel;${stats.yearNet}")
        return ("\uFEFF" + lines.joinToString("\n")).toByteArray(Charsets.UTF_8)
    }

    fun generateSessionCsvBytes(sb: SessionBreakdown): ByteArray {
        val lines = mutableListOf(
            "Croix-Rouge Camerounaise - Comité d'Arrondissement Yaoundé 5",
            "Bilan Session Formation;${sb.session.title};${sb.session.sessionDate}",
            "Apprenants;${sb.session.traineeCount}",
            "Formateurs;${sb.session.trainerCount}",
            "Total quote-part matériel (3 000 x apprenants);${sb.totalMaterialFee}",
            "Enveloppe achat matériel (1 500 x apprenants);${sb.purchaseBudget}",
            "Dépenses achat matériel;${sb.purchaseExpenses}",
            "Reste achat matériel;${sb.purchaseRemainder}",
            "Indemnités formateurs (500 x apprenants);${sb.indemnitiesPool}",
            "Indemnité par formateur;${sb.indemnityPerTrainer}",
            "Reste d'arrondi indemnités;${sb.indemnityRemainder}",
            "Acquisition matériel formation (500 x apprenants);${sb.equipmentFund}",
            "Part caisse des formateurs (500 x apprenants);${sb.caisseShare}",
            "Solde restant achat matériel;${sb.remainingMaterialTotal}",
            "",
            "Dépenses liées à l'achat du matériel",
            "Date;Libellé;Montant (FCFA)"
        )
        sb.expenses.forEach { exp ->
            lines.add("${exp.expenseDate};${exp.label};${exp.amount}")
        }
        return ("\uFEFF" + lines.joinToString("\n")).toByteArray(Charsets.UTF_8)
    }

    private fun escapeHtml(str: String): String =
        str.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun formationSummaryHtml(title: String, fs: FormationSummary): String = """
        <h4 style="margin:14px 0 6px;">$title</h4>
        <table style="width:100%; border-collapse:collapse; font-size:12px;">
          <tr>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Sessions / Apprenants</small><br><strong>${fs.sessionCount} ses. • ${fs.totalTrainees} appr.</strong></td>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Quote-part mat. (3 000/a)</small><br><strong>${formatFcfa(fs.totalMaterialFee)}</strong></td>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Achat mat. (1 500/a)</small><br><strong>${formatFcfa(fs.totalPurchaseBudget)}</strong></td>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Dépenses mat.</small><br><strong>${formatFcfa(fs.totalPurchaseExpenses)}</strong></td>
          </tr>
          <tr>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Reste achat mat.</small><br><strong>${formatFcfa(fs.totalPurchaseRemainder)}</strong></td>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Indemnités (500/a)</small><br><strong>${formatFcfa(fs.totalIndemnitiesPool)}</strong></td>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Acq. matériel (500/a)</small><br><strong>${formatFcfa(fs.totalEquipmentFund)}</strong></td>
            <td style="border:1px solid #CBD5E1; padding:6px;"><small>Caisse form. (500/a)</small><br><strong>${formatFcfa(fs.totalCaisseShare)}</strong></td>
          </tr>
        </table>
        <div style="background:#F1F5F9; border:1px solid #CBD5E1; padding:6px 8px; font-size:12px; margin-top:4px;">
          Solde restant achat matériel (1 500 F/appr. − dépenses manuelles) : <strong>${formatFcfa(fs.totalRemainingMaterial)}</strong>
        </div>
    """.trimIndent()

    fun generateMonthlyDocBytes(stats: MonthlyStats, totals: TreasuryTotals): ByteArray {
        val logoB64 = logoPngBase64()
        val rowsHtml = stats.membersStatus.mapIndexed { idx, r ->
            val st = when {
                r.paid -> "PAYÉ"
                !r.isActiveMonth -> "NON DÛ"
                else -> "NON PAYÉ"
            }
            """
            <tr>
              <td style="border:1px solid #CBD5E1; padding:6px;">${idx + 1}</td>
              <td style="border:1px solid #CBD5E1; padding:6px;">${escapeHtml(r.member.name)}</td>
              <td style="border:1px solid #CBD5E1; padding:6px;">${escapeHtml(r.member.role)}</td>
              <td style="border:1px solid #CBD5E1; padding:6px;">$st</td>
              <td style="border:1px solid #CBD5E1; padding:6px;">${if (r.paid) "1 000 FCFA" else "0 FCFA"}</td>
              <td style="border:1px solid #CBD5E1; padding:6px;">${r.date}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val formHtml = if (stats.sessions.isNotEmpty()) {
            formationSummaryHtml("Formations en premiers secours (${stats.sessions.size} session(s))", stats.formationSummary)
        } else ""

        val otherHtml = if (stats.otherTxs.isNotEmpty()) {
            val tRows = stats.otherTxs.joinToString("\n") { t ->
                """
                <tr>
                  <td style="border:1px solid #CBD5E1; padding:6px;">${t.txDate}</td>
                  <td style="border:1px solid #CBD5E1; padding:6px;">${TxType.fromRaw(t.type).labelFr}</td>
                  <td style="border:1px solid #CBD5E1; padding:6px;">${escapeHtml(t.label)}</td>
                  <td style="border:1px solid #CBD5E1; padding:6px;">${formatFcfa(t.amount)}</td>
                </tr>
                """.trimIndent()
            }
            """
            <h4 style="margin:14px 0 6px;">Autres entrées et dépenses du mois</h4>
            <table style="width:100%; border-collapse:collapse; font-size:12px;">
              <thead><tr style="background:#F1F5F9;">
                <th style="border:1px solid #CBD5E1; padding:6px;">Date</th>
                <th style="border:1px solid #CBD5E1; padding:6px;">Type</th>
                <th style="border:1px solid #CBD5E1; padding:6px;">Libellé</th>
                <th style="border:1px solid #CBD5E1; padding:6px;">Montant</th>
              </tr></thead>
              <tbody>$tRows</tbody>
            </table>
            """.trimIndent()
        } else ""

        val html = """
            <html xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:w="urn:schemas-microsoft-com:office:word"
                  xmlns="http://www.w3.org/TR/REC-html40">
            <head><meta charset="utf-8" /><title>Bilan Mensuel</title>
            <style>body { font-family: Arial, sans-serif; color: #111; }</style></head>
            <body>
              <div style="display:flex; align-items:center; justify-content:space-between; border-bottom:3px solid #C8102E; padding-bottom:12px; margin-bottom:16px;">
                <div>
                  <div style="font-size:11px; font-weight:700; color:#C8102E; text-transform:uppercase;">Croix-Rouge Camerounaise</div>
                  <h2 style="margin:2px 0; font-size:16px;">Bilan Mensuel - Caisse des Formateurs</h2>
                  <div style="font-size:12px;">Comité d'Arrondissement de Yaoundé 5 • Période : <strong>${MONTHS_FR[stats.month]} ${stats.year}</strong></div>
                </div>
                <img src="data:image/png;base64,$logoB64" width="74" height="74" alt="Croix-Rouge Camerounaise" />
              </div>
              <table style="width:100%; border-collapse:collapse; margin-bottom:14px; font-size:12px;">
                <tr>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Cotisations reçues</small><br><strong>${formatFcfa(stats.cotisCollected)}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Part caisse formations</small><br><strong>${formatFcfa(stats.formationSummary.totalCaisseShare)}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Autres entrées</small><br><strong>${formatFcfa(stats.otherIn)}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Dépenses / Solde global</small><br><strong>${formatFcfa(stats.out)} / ${formatFcfa(totals.balance)}</strong></td>
                </tr>
              </table>
              <h4 style="margin:10px 0 6px;">État des cotisations (1 000 FCFA par formateur • début mai 2026)</h4>
              <table style="width:100%; border-collapse:collapse; font-size:12px;">
                <thead><tr style="background:#F1F5F9;">
                  <th style="border:1px solid #CBD5E1; padding:6px;">#</th>
                  <th style="border:1px solid #CBD5E1; padding:6px;">Nom du Formateur</th>
                  <th style="border:1px solid #CBD5E1; padding:6px;">Fonction</th>
                  <th style="border:1px solid #CBD5E1; padding:6px;">Statut</th>
                  <th style="border:1px solid #CBD5E1; padding:6px;">Montant</th>
                  <th style="border:1px solid #CBD5E1; padding:6px;">Date</th>
                </tr></thead>
                <tbody>$rowsHtml</tbody>
              </table>
              $formHtml
              $otherHtml
              <div style="margin-top:24px; font-size:12px;">
                <span>Édité le : ${todayIso()}</span> &nbsp;&nbsp;&nbsp;&nbsp;
                <span>Le Trésorier : <strong>$TREASURER_NAME</strong></span>
              </div>
            </body></html>
        """.trimIndent()
        return ("\uFEFF" + html).toByteArray(Charsets.UTF_8)
    }

    fun generateAnnualDocBytes(stats: AnnualStats, totals: TreasuryTotals): ByteArray {
        val logoB64 = logoPngBase64()
        val mHeaders = MONTHS_SHORT_FR.joinToString("") {
            "<th style=\"border:1px solid #CBD5E1; padding:4px; text-align:center;\">${it.first()}</th>"
        }
        val rowsHtml = stats.rows.joinToString("\n") { r ->
            val checks = r.monthsPaid.mapIndexed { idx, p ->
                val inactive = isBeforeCotisStart(stats.year, idx)
                val sym = if (p) "✓" else if (inactive) "·" else "-"
                "<td style=\"border:1px solid #CBD5E1; padding:4px; text-align:center;\">$sym</td>"
            }.joinToString("")
            """
            <tr>
              <td style="border:1px solid #CBD5E1; padding:5px;">${escapeHtml(r.member.name)}</td>
              $checks
              <td style="border:1px solid #CBD5E1; padding:5px;"><strong>${formatFcfa(r.totalPaid)}</strong></td>
              <td style="border:1px solid #CBD5E1; padding:5px;">${formatFcfa(r.due)}</td>
            </tr>
            """.trimIndent()
        }
        val formHtml = if (stats.sessions.isNotEmpty()) {
            formationSummaryHtml("Synthèse annuelle des formations (${stats.year})", stats.formationSummary)
        } else ""

        val html = """
            <html xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:w="urn:schemas-microsoft-com:office:word"
                  xmlns="http://www.w3.org/TR/REC-html40">
            <head><meta charset="utf-8" /><title>Bilan Annuel</title>
            <style>body { font-family: Arial, sans-serif; color: #111; }</style></head>
            <body>
              <div style="display:flex; align-items:center; justify-content:space-between; border-bottom:3px solid #C8102E; padding-bottom:12px; margin-bottom:16px;">
                <div>
                  <div style="font-size:11px; font-weight:700; color:#C8102E; text-transform:uppercase;">Croix-Rouge Camerounaise</div>
                  <h2 style="margin:2px 0; font-size:16px;">Bilan Annuel - Caisse des Formateurs</h2>
                  <div style="font-size:12px;">Comité d'Arrondissement de Yaoundé 5 • Exercice : <strong>${stats.year}</strong></div>
                </div>
                <img src="data:image/png;base64,$logoB64" width="74" height="74" alt="Croix-Rouge Camerounaise" />
              </div>
              <table style="width:100%; border-collapse:collapse; margin-bottom:14px; font-size:12px;">
                <tr>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Cotisations ${stats.year}</small><br><strong>${formatFcfa(stats.totalCotis)}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Part caisse formations</small><br><strong>${formatFcfa(stats.formationSummary.totalCaisseShare)}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Autres entrées / Dépenses</small><br><strong>${formatFcfa(stats.otherIn)} / ${formatFcfa(stats.totalOut)}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Solde global caisse</small><br><strong>${formatFcfa(totals.balance)}</strong></td>
                </tr>
              </table>
              <h4 style="margin:10px 0 6px;">Tableau annuel des cotisations par formateur</h4>
              <table style="width:100%; border-collapse:collapse; font-size:11px;">
                <thead><tr style="background:#F1F5F9;">
                  <th style="border:1px solid #CBD5E1; padding:5px;">Formateur</th>
                  $mHeaders
                  <th style="border:1px solid #CBD5E1; padding:5px;">Payé</th>
                  <th style="border:1px solid #CBD5E1; padding:5px;">Reste</th>
                </tr></thead>
                <tbody>$rowsHtml</tbody>
              </table>
              $formHtml
              <div style="margin-top:24px; font-size:12px;">
                <span>Édité le : ${todayIso()}</span> &nbsp;&nbsp;&nbsp;&nbsp;
                <span>Le Trésorier : <strong>$TREASURER_NAME</strong></span>
              </div>
            </body></html>
        """.trimIndent()
        return ("\uFEFF" + html).toByteArray(Charsets.UTF_8)
    }

    fun generateSessionDocBytes(sb: SessionBreakdown): ByteArray {
        val logoB64 = logoPngBase64()
        val expRows = if (sb.expenses.isEmpty()) {
            """<tr><td colspan="3" style="border:1px solid #CBD5E1; padding:6px; color:#64748B;">Aucune dépense matériel enregistrée.</td></tr>"""
        } else {
            sb.expenses.joinToString("\n") { e ->
                """
                <tr>
                  <td style="border:1px solid #CBD5E1; padding:6px;">${e.expenseDate}</td>
                  <td style="border:1px solid #CBD5E1; padding:6px;">${escapeHtml(e.label)}</td>
                  <td style="border:1px solid #CBD5E1; padding:6px;"><strong>${formatFcfa(e.amount)}</strong></td>
                </tr>
                """.trimIndent()
            }
        }
        val html = """
            <html xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:w="urn:schemas-microsoft-com:office:word"
                  xmlns="http://www.w3.org/TR/REC-html40">
            <head><meta charset="utf-8" /><title>Bilan Session Formation</title>
            <style>body { font-family: Arial, sans-serif; color: #111; }</style></head>
            <body>
              <div style="display:flex; align-items:center; justify-content:space-between; border-bottom:3px solid #C8102E; padding-bottom:12px; margin-bottom:16px;">
                <div>
                  <div style="font-size:11px; font-weight:700; color:#C8102E; text-transform:uppercase;">Croix-Rouge Camerounaise</div>
                  <h2 style="margin:2px 0; font-size:16px;">Bilan de Session - Formation Premiers Secours</h2>
                  <div style="font-size:12px;">${escapeHtml(sb.session.title)} • Date : <strong>${sb.session.sessionDate}</strong></div>
                </div>
                <img src="data:image/png;base64,$logoB64" width="74" height="74" alt="Croix-Rouge Camerounaise" />
              </div>
              <table style="width:100%; border-collapse:collapse; margin-bottom:14px; font-size:12px;">
                <tr>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Apprenants</small><br><strong>${sb.session.traineeCount}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Formateurs</small><br><strong>${sb.session.trainerCount}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Quote-part (3 000/appr.)</small><br><strong>${formatFcfa(sb.totalMaterialFee)}</strong></td>
                  <td style="border:1px solid #CBD5E1; padding:8px;"><small>Solde restant achat matériel</small><br><strong>${formatFcfa(sb.remainingMaterialTotal)}</strong></td>
                </tr>
              </table>
              <h4 style="margin:10px 0 6px;">Répartition des 3 000 FCFA par apprenant</h4>
              <table style="width:100%; border-collapse:collapse; font-size:12px;">
                <tr><td style="border:1px solid #CBD5E1; padding:6px;">Enveloppe achat matériel (1 500 F / appr.)</td><td style="border:1px solid #CBD5E1; padding:6px;"><strong>${formatFcfa(sb.purchaseBudget)}</strong></td></tr>
                <tr><td style="border:1px solid #CBD5E1; padding:6px;">Dépenses achat matériel</td><td style="border:1px solid #CBD5E1; padding:6px;"><strong>-${formatFcfa(sb.purchaseExpenses)}</strong></td></tr>
                <tr><td style="border:1px solid #CBD5E1; padding:6px;">Reste achat matériel</td><td style="border:1px solid #CBD5E1; padding:6px;"><strong>${formatFcfa(sb.purchaseRemainder)}</strong></td></tr>
                <tr><td style="border:1px solid #CBD5E1; padding:6px;">Indemnités formateurs (500 F / appr.)</td><td style="border:1px solid #CBD5E1; padding:6px;"><strong>${formatFcfa(sb.indemnitiesPool)} (${formatFcfa(sb.indemnityPerTrainer)} / formateur, reste ${formatFcfa(sb.indemnityRemainder)})</strong></td></tr>
                <tr><td style="border:1px solid #CBD5E1; padding:6px;">Acquisition matériel de formation (500 F / appr.)</td><td style="border:1px solid #CBD5E1; padding:6px;"><strong>${formatFcfa(sb.equipmentFund)}</strong></td></tr>
                <tr><td style="border:1px solid #CBD5E1; padding:6px;">Caisse des formateurs (500 F / appr.)</td><td style="border:1px solid #CBD5E1; padding:6px;"><strong>${formatFcfa(sb.caisseShare)}</strong></td></tr>
              </table>
              <h4 style="margin:14px 0 6px;">Dépenses liées à l'achat du matériel</h4>
              <table style="width:100%; border-collapse:collapse; font-size:12px;">
                <thead><tr style="background:#F1F5F9;">
                  <th style="border:1px solid #CBD5E1; padding:6px;">Date</th>
                  <th style="border:1px solid #CBD5E1; padding:6px;">Désignation</th>
                  <th style="border:1px solid #CBD5E1; padding:6px;">Montant</th>
                </tr></thead>
                <tbody>$expRows</tbody>
              </table>
              <div style="margin-top:24px; font-size:12px;">
                <span>Édité le : ${todayIso()}</span> &nbsp;&nbsp;&nbsp;&nbsp;
                <span>Le Trésorier : <strong>$TREASURER_NAME</strong></span>
              </div>
            </body></html>
        """.trimIndent()
        return ("\uFEFF" + html).toByteArray(Charsets.UTF_8)
    }

    private fun drawVoucherBlock(
        canvas: Canvas,
        paints: PdfPaints,
        topY: Float,
        voucher: ExpenseVoucher
    ) {
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RED_PRIMARY
            style = Paint.Style.STROKE
            strokeWidth = 1.9f
        }
        val softBox = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF8FAFC.toInt()
            style = Paint.Style.FILL
        }
        val redFillSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFDECEE.toInt()
            style = Paint.Style.FILL
        }
        val infoFillSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEFF6FF.toInt()
            style = Paint.Style.FILL
        }
        val infoColor = 0xFF1D4ED8.toInt()

        // Voucher frame (height 390pt so 2 vouchers fit neatly on A4 portrait)
        canvas.drawRoundRect(RectF(32f, topY, 563f, topY + 390f), 10f, 10f, outerBorder)

        // Header
        paints.org.textSize = 9.2f
        canvas.drawText("CROIX-ROUGE CAMEROUNAISE", 48f, topY + 25f, paints.org)
        paints.sub.textSize = 8.0f
        canvas.drawText("Comité d'Arrondissement de Yaoundé 5 • Caisse des Formateurs", 48f, topY + 38f, paints.sub)
        paints.title.textSize = 15.8f
        canvas.drawText("BON DE SORTIE DE CAISSE", 48f, topY + 60f, paints.title)

        // Voucher number badge + optional invoice ref badge
        canvas.drawRoundRect(RectF(48f, topY + 68f, 268f, topY + 87f), 5f, 5f, redFillSoft)
        paints.bold.color = RED_PRIMARY
        paints.bold.textSize = 8.6f
        canvas.drawText("N° : ${voucher.voucherNumber}", 56f, topY + 81f, paints.bold)
        if (voucher.invoiceRef.isNotBlank()) {
            canvas.drawRoundRect(RectF(276f, topY + 68f, 466f, topY + 87f), 5f, 5f, infoFillSoft)
            paints.bold.color = infoColor
            paints.bold.textSize = 8.2f
            canvas.drawText("Réf. fact. : ${voucher.invoiceRef.take(24)}", 284f, topY + 81f, paints.bold)
        }
        paints.bold.color = TEXT_DARK

        // Logo on right
        val logo = drawCameroonRedCrossBitmap(120)
        canvas.drawBitmap(logo, null, RectF(484f, topY + 12f, 548f, topY + 76f), null)
        canvas.drawLine(48f, topY + 96f, 547f, topY + 96f, paints.redLine)

        // Metadata row
        var y = topY + 106f
        canvas.drawRect(RectF(48f, y, 547f, y + 34f), softBox)
        canvas.drawRect(RectF(48f, y, 547f, y + 34f), paints.border)
        canvas.drawLine(200f, y, 200f, y + 34f, paints.border)
        paints.sub.textSize = 7.2f
        canvas.drawText("DATE DE SORTIE", 56f, y + 11f, paints.sub)
        canvas.drawText("CATÉGORIE / ORIGINE", 208f, y + 11f, paints.sub)
        paints.bold.textSize = 9.2f
        canvas.drawText(voucher.date, 56f, y + 25f, paints.bold)
        paints.bold.textSize = 8.8f
        canvas.drawText("${voucher.category} — ${voucher.contextTitle.take(38)}", 208f, y + 25f, paints.bold)

        // Motif / Désignation
        y += 42f
        canvas.drawRect(RectF(48f, y, 547f, y + 44f), paints.border)
        paints.sub.textSize = 7.2f
        canvas.drawText("MOTIF / DÉSIGNATION DE LA DÉPENSE", 56f, y + 12f, paints.sub)
        paints.bold.textSize = 10.2f
        canvas.drawText(voucher.label.take(66), 56f, y + 30f, paints.bold)

        // Amount box
        y += 52f
        canvas.drawRect(RectF(48f, y, 547f, y + 50f), paints.fill)
        canvas.drawRect(RectF(48f, y, 547f, y + 50f), paints.border)
        paints.sub.textSize = 7.2f
        canvas.drawText("MONTANT EN CHIFFRES", 56f, y + 13f, paints.sub)
        paints.bold.color = RED_PRIMARY
        paints.bold.textSize = 14.5f
        canvas.drawText(formatFcfa(voucher.amount), 56f, y + 34f, paints.bold)
        paints.bold.color = TEXT_DARK
        canvas.drawLine(235f, y, 235f, y + 50f, paints.border)
        paints.sub.textSize = 7.2f
        canvas.drawText("ARRÊTÉ LE PRÉSENT BON À LA SOMME DE :", 244f, y + 13f, paints.sub)
        paints.bold.textSize = 9.0f
        val words = amountToFrenchWords(voucher.amount)
        if (words.length <= 44) {
            canvas.drawText(words, 244f, y + 32f, paints.bold)
        } else {
            val splitAt = words.lastIndexOf(' ', 44).takeIf { it > 0 } ?: 44
            canvas.drawText(words.substring(0, splitAt), 244f, y + 28f, paints.bold)
            canvas.drawText(words.substring(splitAt).trim(), 244f, y + 41f, paints.bold)
        }

        // Signature section (BLANK spaces for manual wet-ink signature & stamp)
        y += 60f
        // Left: Beneficiary
        canvas.drawRect(RectF(48f, y, 275f, y + 96f), paints.border)
        paints.sub.textSize = 7.6f
        canvas.drawText("POUR ACQUIT (BÉNÉFICIAIRE)", 58f, y + 14f, paints.sub)
        if (voucher.beneficiary.isNotBlank()) {
            paints.bold.textSize = 8.4f
            canvas.drawText(voucher.beneficiary.take(30), 58f, y + 28f, paints.bold)
            paints.sub.textSize = 7.0f
            canvas.drawText("Signature :", 58f, y + 40f, paints.sub)
        } else {
            paints.sub.textSize = 7.4f
            canvas.drawText("Nom & signature :", 58f, y + 28f, paints.sub)
        }
        canvas.drawLine(58f, y + 80f, 260f, y + 80f, paints.border)

        // Right: Treasurer Ombede Lavie (strictly blank space for manual signature & stamp)
        canvas.drawRect(RectF(295f, y, 547f, y + 96f), paints.border)
        paints.bold.textSize = 8.0f
        canvas.drawText("LE TRÉSORIER", 306f, y + 14f, paints.bold)
        paints.sub.textSize = 7.2f
        canvas.drawText("Signature & cachet :", 306f, y + 27f, paints.sub)
        canvas.drawLine(306f, y + 70f, 535f, y + 70f, paints.border)
        paints.bold.textSize = 8.8f
        canvas.drawText(voucher.treasurerName, 306f, y + 84f, paints.bold)

        // Footer inside frame
        paints.sub.textSize = 7.1f
        canvas.drawText("Document officiel • Croix-Rouge Camerounaise — Comité Yaoundé 5 • Édité le ${todayIso()}", 48f, topY + 378f, paints.sub)
    }

    private fun drawCutLine(canvas: Canvas, paints: PdfPaints, y: Float, text: String) {
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER_GRAY
            style = Paint.Style.STROKE
            strokeWidth = 1f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 5f), 0f)
        }
        canvas.drawLine(32f, y, 563f, y, dashPaint)
        paints.sub.textSize = 7.2f
        canvas.drawText(text, 222f, y + 10f, paints.sub)
    }

    fun generateVoucherPdfBytes(voucher: ExpenseVoucher): ByteArray {
        val doc = PdfDocument()
        val paints = makePaints()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas

        drawVoucherBlock(canvas, paints, 24f, voucher)
        drawCutLine(canvas, paints, 430f, "✂  Couper ici pour archivage comptable")

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun generateSessionVouchersBatchPdfBytes(breakdown: SessionBreakdown): ByteArray {
        val doc = PdfDocument()
        val paints = makePaints()
        val vouchers = breakdown.expenses.map { it.toExpenseVoucher(breakdown.session.title) }
        val chunks = vouchers.chunked(2)

        chunks.forEachIndexed { pageIdx, pair ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageIdx + 1).create())
            val canvas = page.canvas

            drawVoucherBlock(canvas, paints, 18f, pair[0])
            if (pair.size > 1) {
                drawCutLine(canvas, paints, 421f, "✂  Couper ici")
                drawVoucherBlock(canvas, paints, 434f, pair[1])
            } else {
                drawCutLine(canvas, paints, 421f, "✂  Couper ici pour archivage comptable")
            }

            doc.finishPage(page)
        }

        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun generateVoucherDocBytes(voucher: ExpenseVoucher): ByteArray {
        val logoB64 = logoPngBase64()
        val words = amountToFrenchWords(voucher.amount)
        val invoiceBadgeHtml = if (voucher.invoiceRef.isNotBlank()) {
            """&nbsp;<span style="background:#EFF6FF; color:#1D4ED8; padding:3px 8px; font-size:11px; font-weight:bold;">Réf. fact. : ${escapeHtml(voucher.invoiceRef)}</span>"""
        } else ""
        val beneficiaryLineHtml = if (voucher.beneficiary.isNotBlank()) {
            """<div style="font-size:12px; font-weight:bold; margin:4px 0 2px;">${escapeHtml(voucher.beneficiary)}</div><small style="color:#64748B;">Signature :</small><br><br>"""
        } else {
            """<br><br><br>"""
        }
        val html = """
            <html xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:w="urn:schemas-microsoft-com:office:word"
                  xmlns="http://www.w3.org/TR/REC-html40">
            <head><meta charset="utf-8" /><title>Bon de Sortie - ${escapeHtml(voucher.voucherNumber)}</title>
            <style>body { font-family: Arial, sans-serif; color: #111; }</style></head>
            <body>
              <div style="border:2px solid #C8102E; border-radius:10px; padding:18px; max-width:680px;">
                <table style="width:100%; border-bottom:2px solid #C8102E; padding-bottom:10px; margin-bottom:14px;">
                  <tr>
                    <td>
                      <div style="font-size:11px; font-weight:700; color:#C8102E;">CROIX-ROUGE CAMEROUNAISE</div>
                      <div style="font-size:11px; color:#555;">Comité d'Arrondissement de Yaoundé 5 • Caisse des Formateurs</div>
                      <h2 style="margin:6px 0 4px; font-size:18px;">BON DE SORTIE DE CAISSE</h2>
                      <span style="background:#FDECEE; color:#C8102E; padding:3px 8px; font-size:12px; font-weight:bold;">N° : ${escapeHtml(voucher.voucherNumber)}</span>$invoiceBadgeHtml
                    </td>
                    <td style="text-align:right; width:84px;">
                      <img src="data:image/png;base64,$logoB64" width="74" height="74" alt="Croix-Rouge Camerounaise" />
                    </td>
                  </tr>
                </table>
                <table style="width:100%; border-collapse:collapse; font-size:12px; margin-bottom:12px;">
                  <tr>
                    <td style="border:1px solid #CBD5E1; padding:8px; width:35%;"><small>DATE</small><br><strong>${escapeHtml(voucher.date)}</strong></td>
                    <td style="border:1px solid #CBD5E1; padding:8px;"><small>CATÉGORIE / ORIGINE</small><br><strong>${escapeHtml(voucher.category)} — ${escapeHtml(voucher.contextTitle)}</strong></td>
                  </tr>
                  <tr>
                    <td colspan="2" style="border:1px solid #CBD5E1; padding:10px;"><small>MOTIF / DÉSIGNATION DE LA DÉPENSE</small><br><strong style="font-size:13px;">${escapeHtml(voucher.label)}</strong></td>
                  </tr>
                  <tr style="background:#F1F5F9;">
                    <td style="border:1px solid #CBD5E1; padding:10px;"><small>MONTANT</small><br><strong style="font-size:16px; color:#C8102E;">${formatFcfa(voucher.amount)}</strong></td>
                    <td style="border:1px solid #CBD5E1; padding:10px;"><small>ARRÊTÉ À LA SOMME DE :</small><br><strong>${escapeHtml(words)}</strong></td>
                  </tr>
                </table>
                <table style="width:100%; border-collapse:collapse; font-size:12px; margin-top:14px;">
                  <tr>
                    <td style="border:1px solid #CBD5E1; padding:12px; width:48%; vertical-align:top; height:96px;">
                      <small>POUR ACQUIT (BÉNÉFICIAIRE)</small>$beneficiaryLineHtml
                      <div style="border-top:1px solid #94A3B8; padding-top:4px; color:#64748B;">Nom &amp; signature</div>
                    </td>
                    <td style="width:4%;"></td>
                    <td style="border:1px solid #CBD5E1; padding:12px; width:48%; vertical-align:top; height:96px;">
                      <strong>LE TRÉSORIER</strong><br>
                      <small style="color:#64748B;">Signature &amp; cachet :</small><br><br><br>
                      <div style="border-top:1px solid #94A3B8; padding-top:4px;"><strong>${escapeHtml(voucher.treasurerName)}</strong></div>
                    </td>
                  </tr>
                </table>
                <div style="margin-top:12px; font-size:10px; color:#64748B;">Édité le ${todayIso()} • Croix-Rouge Camerounaise — Comité de Yaoundé 5</div>
              </div>
            </body></html>
        """.trimIndent()
        return ("\uFEFF" + html).toByteArray(Charsets.UTF_8)
    }

    fun printPdfBytes(
        context: Context,
        jobName: String,
        pdfBytes: ByteArray,
        pageCount: Int = 1
    ): Boolean {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pageCount.coerceAtLeast(1))
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        out.write(pdfBytes)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        return true
    }

    fun shareBytesFile(
        context: Context,
        filename: String,
        mimeType: String,
        bytes: ByteArray,
        title: String
    ) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, filename)
        FileOutputStream(file).use { it.write(bytes) }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}

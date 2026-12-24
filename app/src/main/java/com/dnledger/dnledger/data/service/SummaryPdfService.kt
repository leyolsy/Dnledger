package com.dnledger.dnledger.data.service

import android.content.Context
import android.graphics.Paint
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.StudentStatus
import com.dnledger.dnledger.domain.model.SummaryReportData
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

object SummaryPdfService {
    suspend fun generateSummaryReport(
        context: Context,
        data: SummaryReportData,
    ): ByteArray = withContext(Dispatchers.IO) {
        val fonts = loadPdfFonts(context)
        val canRenderRupee = fonts.canRenderRupee

        fun money(paise: Int, isSigned: Boolean = false): String =
            AppCurrency.formatPaiseForPdf(paise, canRenderRupee, isSigned)

        PdfLayout.build(
            fonts = fonts,
            header = { canvas ->
                drawPdfHeader(
                    canvas = canvas,
                    fonts = fonts,
                    subtitle = "Overall Financial Summary",
                    stamp = pdfDateTime(data.generatedAt),
                    statusText = "Reconciled",
                    statusBg = PdfInk.greenSoft,
                    statusColor = PdfInk.green,
                )
            },
            footer = { canvas, page, total ->
                drawPdfFooter(
                    canvas,
                    fonts,
                    "DNledger Internal Ledger · Confidential",
                    page,
                    total,
                )
            },
        ) { layout ->
            val left = PdfPage.MARGIN
            val right = PdfPage.RIGHT
            val contentWidth = PdfPage.CONTENT_WIDTH

            drawDocumentTitle(
                layout = layout,
                fonts = fonts,
                title = "Financial Summary",
                subtitle = "Consolidated student custody, personal balances, and recent activity",
            )

            // Two-column summary grid: green Custody hero + white Cash/Personal Dues card
            val gridGap = 10f
            val cardW = (contentWidth - gridGap) / 2f
            val cardH = 86f
            val cardY = layout.y
            val c = layout.canvas
            val activeCount = data.students.count { !it.student.isArchived }
            val netPersonal = data.owesMeTotal - data.iOweTotal

            // Left: Green Custody Hero Card (single green slab per DESIGN.md)
            c.roundCard(left, cardY, left + cardW, cardY + cardH, PdfInk.green, radius = 8f)
            val heroPad = 14f
            val heroInnerW = cardW - heroPad * 2f
            val heroTopCenterY = cardY + 16f
            val heroLabelPaint = pdfPaint(fonts, 6.2f, PdfInk.onGreenMuted, weight = PdfWeight.Semibold, letterSpacing = 0.06f)
            c.drawText(
                "CUSTODY HELD",
                left + heroPad,
                heroLabelPaint.centeredBaseline(heroTopCenterY),
                heroLabelPaint,
            )
            c.drawPill(
                fonts = fonts,
                anchorX = left + cardW - heroPad,
                centerY = heroTopCenterY,
                text = "$activeCount / ${data.students.size} active",
                bgColor = PdfInk.onGreenPill,
                textColor = PdfInk.white,
                alignRight = true,
                fontSize = 5.9f,
                padH = 5.5f,
                height = 12f,
                numeric = true,
                weight = PdfWeight.Medium,
            )

            val heroAmountPaint = pdfPaint(fonts, 20.5f, PdfInk.white, weight = PdfWeight.Bold, numeric = true)
            c.drawText(
                heroAmountPaint.fitted(money(data.custodyTotal.paise), heroInnerW),
                left + heroPad,
                cardY + 46f,
                heroAmountPaint,
            )
            c.drawText(
                "Fiduciary balance held across student accounts",
                left + heroPad,
                cardY + 59f,
                pdfPaint(fonts, 6.7f, PdfInk.onGreenMuted),
            )

            val positiveBalances = data.students
                .map { it.balance.paise }
                .filter { it > 0 }
                .sortedDescending()
            val allocSegments = buildAllocationSegments(positiveBalances)
            c.drawAllocationBar(
                x = left + heroPad,
                y = cardY + cardH - 15f,
                width = heroInnerW,
                height = 4.5f,
                segments = allocSegments,
                trackColor = PdfInk.onGreenTrack,
                gap = 2.5f,
            )

            // Right: White Cash on Hand & Personal Dues Split Card
            val rightCardX = left + cardW + gridGap
            c.roundCard(
                rightCardX, cardY, rightCardX + cardW, cardY + cardH,
                PdfInk.white, borderColor = PdfInk.line, radius = 8f, borderWidth = 0.7f,
            )
            val rPad = 14f
            val rInnerW = cardW - rPad * 2f
            val rTopCenterY = cardY + 16f
            val cashLabelPaint = pdfPaint(fonts, 6.2f, PdfInk.muted, weight = PdfWeight.Semibold, letterSpacing = 0.06f)
            c.drawText(
                "PHYSICAL CASH ON HAND",
                rightCardX + rPad,
                cashLabelPaint.centeredBaseline(rTopCenterY),
                cashLabelPaint,
            )
            c.drawPill(
                fonts = fonts,
                anchorX = rightCardX + cardW - rPad,
                centerY = rTopCenterY,
                text = "Verified",
                bgColor = PdfInk.neutralSoft,
                textColor = PdfInk.muted,
                alignRight = true,
                fontSize = 5.9f,
                padH = 5.5f,
                height = 12f,
                weight = PdfWeight.Medium,
            )
            val cashPaint = pdfPaint(fonts, 16.5f, PdfInk.ink, weight = PdfWeight.Bold, numeric = true)
            c.drawText(
                cashPaint.fitted(money(data.personalCashOnHand), rInnerW),
                rightCardX + rPad,
                cardY + 41f,
                cashPaint,
            )
            c.hairline(rightCardX + rPad, rightCardX + cardW - rPad, cardY + 49.5f, PdfInk.line, strokeWidth = 0.55f)

            // Dues split row
            val owesY = cardY + 59.5f
            val labelSmall = pdfPaint(fonts, 6.4f, PdfInk.muted)
            val owesPrefix = "Owed to you "
            c.drawText(owesPrefix, rightCardX + rPad, owesY, labelSmall)
            c.drawText(
                money(data.owesMeTotal, isSigned = data.owesMeTotal > 0),
                rightCardX + rPad + labelSmall.measureText(owesPrefix),
                owesY,
                pdfPaint(fonts, 6.8f, if (data.owesMeTotal > 0) PdfInk.green else PdfInk.muted, weight = PdfWeight.Bold, numeric = true),
            )
            val iOweValStr = money(-data.iOweTotal, isSigned = data.iOweTotal > 0)
            val iOweValPaint = pdfPaint(
                fonts, 6.8f,
                if (data.iOweTotal > 0) PdfInk.amber else PdfInk.muted,
                weight = PdfWeight.Bold,
                numeric = true,
                align = Paint.Align.RIGHT,
            )
            c.drawText(iOweValStr, rightCardX + cardW - rPad, owesY, iOweValPaint)
            val iOwePrefixPaint = pdfPaint(fonts, 6.4f, PdfInk.muted, align = Paint.Align.RIGHT)
            c.drawText(
                "You owe ",
                rightCardX + cardW - rPad - iOweValPaint.measureText(iOweValStr),
                owesY,
                iOwePrefixPaint,
            )

            c.drawSplitBar(
                x = rightCardX + rPad,
                y = cardY + 64f,
                width = rInnerW,
                height = 4.5f,
                leftValue = data.owesMeTotal,
                leftColor = PdfInk.green,
                rightValue = data.iOweTotal,
                rightColor = PdfInk.amber,
                trackColor = PdfInk.neutralSoft,
            )

            val netY = cardY + 77.5f
            c.drawText("Net personal dues", rightCardX + rPad, netY, pdfPaint(fonts, 6.4f, PdfInk.muted))
            val netColor = when {
                netPersonal > 0 -> PdfInk.green
                netPersonal < 0 -> PdfInk.amber
                else -> PdfInk.muted
            }
            c.drawText(
                money(netPersonal, isSigned = netPersonal != 0),
                rightCardX + cardW - rPad,
                netY,
                pdfPaint(fonts, 7.2f, netColor, weight = PdfWeight.Bold, numeric = true, align = Paint.Align.RIGHT),
            )

            layout.advance(cardH + 22f)

            // Section 1: Student Custody Register
            val registerLayout = PdfRowLayout(
                columns = listOf(
                    PdfColumn(2.75f),                  // Student
                    PdfColumn(1.55f),                  // Class / Roll
                    PdfColumn(2.05f),                  // Contact Phone
                    PdfColumn(1.15f),                  // Status
                    PdfColumn(1.55f),                  // Share
                    PdfColumn(1.75f, alignRight = true), // Balance Held
                ),
                cellPad = 7f,
            )

            layout.ensure(62f)
            drawSectionHeader(layout, fonts, "Student Custody Register", "${data.students.size} Accounts")
            if (data.students.isEmpty()) {
                drawEmptyBox(layout, fonts, "No student accounts recorded in the ledger.")
            } else {
                val positiveTotal = data.students.filter { it.balance.paise > 0 }.sumOf { it.balance.paise }
                val regFrame = PdfTableFrame(
                    layout = layout,
                    rowLayout = registerLayout,
                    headers = listOf("Student", "Class / Roll", "Contact Phone", "Status", "Share", "Balance Held"),
                    fonts = fonts,
                )
                regFrame.begin()

                data.students.forEach { item ->
                    val rowH = 24f
                    regFrame.ensureRow(rowH)
                    val rowCanvas = layout.canvas
                    val centerY = layout.y + rowH / 2f

                    // Student name + muted nickname inline
                    val namePaint = pdfPaint(fonts, 7.6f, PdfInk.ink, weight = PdfWeight.Semibold)
                    val nickText = item.student.nickname?.takeIf { it.isNotEmpty() }?.let { " ($it)" }
                    val colW = registerLayout.cellWidth(0)
                    val startX = registerLayout.cellX(0)
                    val baseY = namePaint.centeredBaseline(centerY)
                    if (nickText != null) {
                        val nickPaint = pdfPaint(fonts, 7.0f, PdfInk.muted)
                        val nickW = nickPaint.measureText(nickText)
                        val maxNameW = (colW - nickW).coerceAtLeast(colW * 0.55f)
                        val fittedName = namePaint.fitted(item.student.name, maxNameW)
                        rowCanvas.drawText(fittedName, startX, baseY, namePaint)
                        val nameUsed = namePaint.measureText(fittedName)
                        if (colW - nameUsed > 16f) {
                            rowCanvas.drawText(nickPaint.fitted(nickText, colW - nameUsed), startX + nameUsed, baseY, nickPaint)
                        }
                    } else {
                        rowCanvas.drawText(namePaint.fitted(item.student.name, colW), startX, baseY, namePaint)
                    }

                    // Class / Roll
                    val classRoll = listOfNotNull(
                        item.student.className?.takeIf { it.isNotEmpty() },
                        item.student.rollNumber?.takeIf { it.isNotEmpty() }?.let { "#$it" },
                    ).joinToString(" · ").ifEmpty { "-" }
                    val metaPaint = pdfPaint(fonts, 6.8f, PdfInk.muted, numeric = true)
                    registerLayout.drawCell(rowCanvas, metaPaint.centeredBaseline(centerY), 1, classRoll, metaPaint)

                    // Phone
                    val phone = item.student.phone?.takeIf { it.isNotEmpty() } ?: "-"
                    registerLayout.drawCell(rowCanvas, metaPaint.centeredBaseline(centerY), 2, phone, metaPaint)

                    // Status pill (Active = green-soft, Archived = neutral-soft — no red)
                    val isActive = item.student.status == StudentStatus.ACTIVE
                    rowCanvas.drawPill(
                        fonts = fonts,
                        anchorX = registerLayout.cellX(3),
                        centerY = centerY,
                        text = if (isActive) "Active" else "Archived",
                        bgColor = if (isActive) PdfInk.greenSoft else PdfInk.neutralSoft,
                        textColor = if (isActive) PdfInk.green else PdfInk.muted,
                        fontSize = 5.9f,
                        padH = 6f,
                        height = 12.5f,
                        weight = PdfWeight.Semibold,
                    )

                    // Inline Share bar + %
                    val fraction = if (positiveTotal > 0 && item.balance.paise > 0) {
                        item.balance.paise.toFloat() / positiveTotal.toFloat()
                    } else {
                        0f
                    }
                    val pctText = "${(fraction * 100f).roundToInt()}%"
                    val shareStartX = registerLayout.cellX(4)
                    val shareColW = registerLayout.cellWidth(4)
                    val barW = (shareColW - 22f).coerceAtLeast(18f).coerceAtMost(32f)
                    rowCanvas.drawShareBar(
                        x = shareStartX,
                        centerY = centerY,
                        width = barW,
                        height = 3.6f,
                        fraction = fraction,
                    )
                    val pctPaint = pdfPaint(fonts, 6.6f, PdfInk.muted, numeric = true)
                    rowCanvas.drawText(pctText, shareStartX + barW + 5f, pctPaint.centeredBaseline(centerY), pctPaint)

                    // Balance Held (amber if negative, muted if zero, ink if positive)
                    val balColor = when {
                        item.balance.paise < 0 -> PdfInk.amber
                        item.balance.paise == 0 -> PdfInk.muted
                        else -> PdfInk.ink
                    }
                    val balPaint = pdfPaint(
                        fonts, 7.6f, balColor,
                        weight = if (item.balance.paise == 0) PdfWeight.Regular else PdfWeight.Bold,
                        numeric = true,
                    )
                    registerLayout.drawCell(
                        rowCanvas,
                        balPaint.centeredBaseline(centerY),
                        5,
                        money(item.balance.paise, isSigned = item.balance.paise < 0),
                        balPaint,
                    )

                    layout.advance(rowH)
                }

                // Total footer row inside rounded card
                val totalH = 24f
                regFrame.ensureRow(totalH, drawDivider = true)
                val totalCanvas = layout.canvas
                totalCanvas.bottomRoundRect(left, layout.y, right, layout.y + totalH, 7f, PdfInk.surfaceSubtle)
                val totalCenterY = layout.y + totalH / 2f
                val totalLabelPaint = pdfPaint(fonts, 7.5f, PdfInk.ink, weight = PdfWeight.Semibold)
                totalCanvas.drawText("Total Custody Held", registerLayout.cellX(0), totalLabelPaint.centeredBaseline(totalCenterY), totalLabelPaint)
                val sumPaise = data.students.sumOf { it.balance.paise }
                val totalValPaint = pdfPaint(
                    fonts, 8.2f,
                    if (sumPaise < 0) PdfInk.amber else PdfInk.green,
                    weight = PdfWeight.Bold,
                    numeric = true,
                )
                registerLayout.drawCell(
                    totalCanvas,
                    totalValPaint.centeredBaseline(totalCenterY),
                    5,
                    money(sumPaise, isSigned = sumPaise < 0),
                    totalValPaint,
                )
                layout.advance(totalH)
                regFrame.closeSlice()
            }
            layout.advance(20f)

            // Section 2: Personal Debts & Dues Schedule
            if (data.personalItems.isNotEmpty()) {
                val personalLayout = PdfRowLayout(
                    columns = listOf(
                        PdfColumn(3.9f),                    // Counterparty
                        PdfColumn(1.7f),                    // Direction
                        PdfColumn(1.6f),                    // Due Date
                        PdfColumn(1.55f, alignRight = true), // Original
                        PdfColumn(1.65f, alignRight = true), // Remaining
                    ),
                    cellPad = 7f,
                )

                layout.ensure(62f)
                drawSectionHeader(
                    layout,
                    fonts,
                    "Personal Debts & Dues Schedule",
                    "${data.personalItems.size} Records",
                )
                val persFrame = PdfTableFrame(
                    layout = layout,
                    rowLayout = personalLayout,
                    headers = listOf("Counterparty", "Direction", "Due Date", "Original", "Remaining"),
                    fonts = fonts,
                )
                persFrame.begin()

                data.personalItems.forEach { reportItem ->
                    val rowH = 23.5f
                    persFrame.ensureRow(rowH)
                    val rowCanvas = layout.canvas
                    val centerY = layout.y + rowH / 2f

                    val personPaint = pdfPaint(fonts, 7.6f, PdfInk.ink, weight = PdfWeight.Semibold)
                    val noteText = reportItem.item.note?.takeIf { it.isNotEmpty() }?.let { " · $it" }
                    val colW = personalLayout.cellWidth(0)
                    val startX = personalLayout.cellX(0)
                    val baseY = personPaint.centeredBaseline(centerY)
                    if (noteText != null) {
                        val notePaint = pdfPaint(fonts, 7.1f, PdfInk.muted)
                        val fittedPerson = personPaint.fitted(reportItem.item.personName, colW * 0.55f)
                        rowCanvas.drawText(fittedPerson, startX, baseY, personPaint)
                        val used = personPaint.measureText(fittedPerson)
                        if (colW - used > 18f) {
                            rowCanvas.drawText(notePaint.fitted(noteText, colW - used), startX + used, baseY, notePaint)
                        }
                    } else {
                        rowCanvas.drawText(personPaint.fitted(reportItem.item.personName, colW), startX, baseY, personPaint)
                    }

                    val owesMe = reportItem.item.direction == PersonalDirection.OWES_ME
                    rowCanvas.drawPill(
                        fonts = fonts,
                        anchorX = personalLayout.cellX(1),
                        centerY = centerY,
                        text = if (owesMe) "Owes you" else "You owe",
                        bgColor = if (owesMe) PdfInk.greenSoft else PdfInk.amberSoft,
                        textColor = if (owesMe) PdfInk.green else PdfInk.amber,
                        fontSize = 5.9f,
                        padH = 6f,
                        height = 12.5f,
                        weight = PdfWeight.Semibold,
                    )

                    val dueText = reportItem.item.dueDate?.let { pdfDate(it) } ?: "-"
                    val duePaint = pdfPaint(fonts, 6.9f, PdfInk.muted, numeric = true)
                    personalLayout.drawCell(rowCanvas, duePaint.centeredBaseline(centerY), 2, dueText, duePaint)

                    val origPaint = pdfPaint(fonts, 7.2f, PdfInk.muted, numeric = true)
                    personalLayout.drawCell(
                        rowCanvas, origPaint.centeredBaseline(centerY), 3,
                        money(reportItem.item.originalAmountPaise), origPaint,
                    )

                    val remColor = when {
                        reportItem.remainingPaise == 0 -> PdfInk.muted
                        owesMe -> PdfInk.green
                        else -> PdfInk.amber
                    }
                    val remPaint = pdfPaint(fonts, 7.6f, remColor, weight = PdfWeight.Bold, numeric = true)
                    personalLayout.drawCell(
                        rowCanvas, remPaint.centeredBaseline(centerY), 4,
                        money(reportItem.remainingPaise), remPaint,
                    )
                    layout.advance(rowH)
                }
                persFrame.closeSlice()
                layout.advance(20f)
            }

            // Section 3: Recent Transaction Audit Trail
            if (data.recentTransactions.isNotEmpty()) {
                val auditLayout = PdfRowLayout(
                    columns = listOf(
                        PdfColumn(1.55f),                   // Date
                        PdfColumn(2.15f),                   // Account
                        PdfColumn(2.05f),                   // Type
                        PdfColumn(3.15f),                   // Note / Ref
                        PdfColumn(1.65f, alignRight = true), // Amount
                    ),
                    cellPad = 7f,
                )

                val badgeLabel = if (data.recentTransactions.size >= 30) {
                    "Last 30 Entries"
                } else {
                    "Last 30 Entries · Showing ${data.recentTransactions.size}"
                }
                layout.ensure(62f)
                drawSectionHeader(layout, fonts, "Recent Transaction Audit Trail", badgeLabel)

                val auditFrame = PdfTableFrame(
                    layout = layout,
                    rowLayout = auditLayout,
                    headers = listOf("Date", "Account", "Type", "Note / Ref", "Amount"),
                    fonts = fonts,
                )
                auditFrame.begin()

                data.recentTransactions.forEach { item ->
                    val rowH = 22f
                    auditFrame.ensureRow(rowH)
                    val rowCanvas = layout.canvas
                    val centerY = layout.y + rowH / 2f
                    val tx = item.transaction

                    val datePaint = pdfPaint(fonts, 6.9f, PdfInk.muted, numeric = true)
                    auditLayout.drawCell(rowCanvas, datePaint.centeredBaseline(centerY), 0, pdfDate(tx.date), datePaint)

                    val acctPaint = pdfPaint(
                        fonts, 7.4f,
                        if (tx.isVoided) PdfInk.muted else PdfInk.ink,
                        weight = if (tx.isVoided) PdfWeight.Regular else PdfWeight.Semibold,
                    )
                    auditLayout.drawCell(rowCanvas, acctPaint.centeredBaseline(centerY), 1, item.counterpartyName, acctPaint)

                    val typeText = if (tx.isVoided) "Voided" else tx.type.label
                    val txColor = when {
                        tx.isVoided -> PdfInk.muted
                        tx.isCredit -> PdfInk.green
                        tx.type == TransactionType.ADJUSTMENT && tx.signedAmountPaise == 0 -> PdfInk.muted
                        else -> PdfInk.amber
                    }
                    val typePaint = pdfPaint(
                        fonts, 6.9f, txColor,
                        weight = if (tx.isVoided) PdfWeight.Regular else PdfWeight.Medium,
                    )
                    auditLayout.drawCell(rowCanvas, typePaint.centeredBaseline(centerY), 2, typeText, typePaint)

                    val noteRef = listOfNotNull(
                        tx.note?.takeIf { it.isNotEmpty() },
                        tx.reference?.takeIf { it.isNotEmpty() }?.let { "Ref: $it" },
                    ).joinToString(" · ")
                    val notePaint = pdfPaint(fonts, 6.9f, PdfInk.muted)
                    auditLayout.drawCell(rowCanvas, notePaint.centeredBaseline(centerY), 3, noteRef, notePaint)

                    val amtPaint = pdfPaint(
                        fonts, 7.4f, txColor,
                        weight = if (tx.isVoided) PdfWeight.Regular else PdfWeight.Bold,
                        numeric = true,
                        strikeThru = tx.isVoided,
                    )
                    val amtText = if (tx.isVoided) {
                        money(tx.amountPaise, isSigned = false)
                    } else {
                        money(tx.signedAmountPaise, isSigned = tx.signedAmountPaise != 0)
                    }
                    auditLayout.drawCell(rowCanvas, amtPaint.centeredBaseline(centerY), 4, amtText, amtPaint)
                    layout.advance(rowH)
                }
                auditFrame.closeSlice()
                layout.advance(18f)
            }

            drawAttestationBox(
                layout = layout,
                fonts = fonts,
                title = "Local Record & Reconciliation",
                subtitle = "Generated directly from the local device database. Voided transactions are excluded from totals.",
                rightTitle = "DNledger · Local Audit",
                rightSubtitle = pdfShortDate(data.generatedAt),
            )
        }
    }

    private fun buildAllocationSegments(positiveSortedDesc: List<Int>): List<Pair<Float, Int>> {
        if (positiveSortedDesc.isEmpty()) return emptyList()
        val colors = listOf(PdfInk.onGreenSeg1, PdfInk.onGreenSeg2, PdfInk.onGreenSeg3)
        if (positiveSortedDesc.size <= 3) {
            return positiveSortedDesc.mapIndexed { idx, value -> value.toFloat() to colors[idx] }
        }
        val topTwo = positiveSortedDesc.take(2)
        val remainder = positiveSortedDesc.drop(2).sum()
        return listOf(
            topTwo[0].toFloat() to PdfInk.onGreenSeg1,
            topTwo[1].toFloat() to PdfInk.onGreenSeg2,
            remainder.toFloat() to PdfInk.onGreenSeg3,
        )
    }

    fun printSummaryReport(context: Context, documentName: String, bytes: ByteArray) {
        PdfPrinting.printPdf(context, documentName, bytes)
    }
}

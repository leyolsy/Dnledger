package com.dnledger.dnledger.data.service

import android.content.Context
import android.graphics.Paint
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.Locale

data class StudentStatementEntry(
    val transaction: Transaction,
    val runningBalancePaise: Int,
)

data class StudentStatementLedger(
    val totalReceivedPaise: Int,
    val totalReturnedPaise: Int,
    val totalAdjustmentsPaise: Int,
    val receivedCount: Int,
    val returnedCount: Int,
    val adjustmentCount: Int,
    val entries: List<StudentStatementEntry>,
)

object StudentStatementPdfService {
    fun computeLedger(transactions: List<Transaction>): StudentStatementLedger {
        val sorted = transactions
            .filter { !it.isVoided }
            .sortedBy { it.date }
        val entries = mutableListOf<StudentStatementEntry>()
        var runningBalance = 0
        var totalReceived = 0
        var totalReturned = 0
        var totalAdjustments = 0
        var receivedCount = 0
        var returnedCount = 0
        var adjustmentCount = 0

        for (tx in sorted) {
            runningBalance += tx.signedAmountPaise
            when (tx.type) {
                TransactionType.RECEIVED, TransactionType.RETURNED_TO_TEACHER -> {
                    totalReceived += tx.amountPaise
                    receivedCount++
                }
                TransactionType.GIVEN, TransactionType.RETURNED_TO_STUDENT -> {
                    totalReturned += tx.amountPaise
                    returnedCount++
                }
                TransactionType.ADJUSTMENT -> {
                    totalAdjustments += tx.amountPaise
                    adjustmentCount++
                }
            }
            entries.add(StudentStatementEntry(tx, runningBalance))
        }

        return StudentStatementLedger(
            totalReceivedPaise = totalReceived,
            totalReturnedPaise = totalReturned,
            totalAdjustmentsPaise = totalAdjustments,
            receivedCount = receivedCount,
            returnedCount = returnedCount,
            adjustmentCount = adjustmentCount,
            entries = entries,
        )
    }

    suspend fun generateStatement(
        context: Context,
        student: Student,
        balance: PaiseBalance,
        transactions: List<Transaction>,
    ): ByteArray = withContext(Dispatchers.IO) {
        val fonts = loadPdfFonts(context)
        val canRenderRupee = fonts.canRenderRupee
        val ledger = computeLedger(transactions)
        val entriesDesc = ledger.entries.asReversed()
        val now = Instant.now()

        fun money(paise: Int, isSigned: Boolean = false): String =
            AppCurrency.formatPaiseForPdf(paise, canRenderRupee, isSigned)

        PdfLayout.build(
            fonts = fonts,
            header = { canvas ->
                drawPdfHeader(canvas, fonts, "Student Custody Account Statement", pdfDateTime(now))
            },
            footer = { canvas, page, total ->
                drawPdfFooter(
                    canvas,
                    fonts,
                    "DNledger Official Custody Statement  |  Fiduciary Record",
                    page,
                    total,
                )
            },
        ) { layout ->
            val left = PdfPage.MARGIN
            val right = 563f

            val titleCanvas = layout.canvas
            titleCanvas.drawText(
                "STUDENT PAYMENT STATEMENT",
                left,
                layout.y + 14f,
                pdfPaint(fonts, 18f, PdfInk.textPrimary, bold = true),
            )
            titleCanvas.drawText(
                "Itemized Payment Records & Custody Ledger",
                left,
                layout.y + 28f,
                pdfPaint(fonts, 9f, PdfInk.textSecondary),
            )

            val archived = student.isArchived
            val statusText = if (!archived) "STATUS: ACTIVE" else "STATUS: ARCHIVED"
            val statusPaint = pdfPaint(
                fonts,
                8f,
                if (!archived) PdfInk.emeraldGreen else PdfInk.textSecondary,
                bold = true,
            )
            val badgeWidth = statusPaint.measureText(statusText) + 16f
            titleCanvas.roundCard(
                right - badgeWidth,
                layout.y + 1f,
                right,
                layout.y + 19f,
                if (!archived) PdfInk.emeraldTint else PdfInk.surfaceLight,
                borderColor = if (!archived) PdfInk.emeraldGreen else PdfInk.borderSubtle,
                radius = 4f,
            )
            statusPaint.textAlign = Paint.Align.CENTER
            titleCanvas.drawText(statusText, right - (badgeWidth / 2f), layout.y + 13f, statusPaint)
            layout.advance(36f)

            val cardCanvas = layout.canvas
            val cardTop = layout.y
            cardCanvas.roundCard(
                left,
                cardTop,
                right,
                cardTop + 54f,
                PdfInk.surfaceLight,
                borderColor = PdfInk.borderSubtle,
                radius = 5f,
            )
            val col1X = left + 12f
            val col2X = left + 290f
            val col3X = right - 12f
            val labelY = cardTop + 12f
            val labelPaint = pdfPaint(fonts, 7f, PdfInk.textSecondary, bold = true)
            cardCanvas.drawText("ACCOUNT HOLDER", col1X, labelY, labelPaint)

            val namePaint = pdfPaint(fonts, 13f, PdfInk.textPrimary, bold = true)
            val fittedName = namePaint.fitted(student.name, 170f)
            val nameY = cardTop + 27f
            cardCanvas.drawText(fittedName, col1X, nameY, namePaint)

            val nickname = student.nickname
            if (!nickname.isNullOrEmpty()) {
                cardCanvas.drawText(
                    "($nickname)",
                    col1X + namePaint.measureText(fittedName) + 4f,
                    nameY,
                    pdfPaint(fonts, 9.5f, PdfInk.textSecondary),
                )
            }

            val meta = listOfNotNull(
                student.className?.takeIf { it.isNotEmpty() }?.let { "Class: $it" },
                student.rollNumber?.takeIf { it.isNotEmpty() }?.let { "Roll #$it" },
            ).joinToString("  |  ")
            if (meta.isNotEmpty()) {
                cardCanvas.drawText(
                    meta,
                    col1X,
                    cardTop + 41f,
                    pdfPaint(fonts, 8.5f, PdfInk.navyBrand),
                )
            }

            cardCanvas.drawText("CONTACT INFO", col2X, labelY, labelPaint)
            val phoneText = student.phone?.takeIf { it.isNotEmpty() } ?: "Phone: -"
            cardCanvas.drawText(phoneText, col2X, nameY, pdfPaint(fonts, 8.5f, PdfInk.textPrimary))
            val parent = student.parentContact
            if (!parent.isNullOrEmpty()) {
                cardCanvas.drawText(
                    "Parent: $parent",
                    col2X,
                    cardTop + 40f,
                    pdfPaint(fonts, 8f, PdfInk.textSecondary),
                )
            }

            val rightLabelPaint = pdfPaint(fonts, 7f, PdfInk.textSecondary, bold = true).apply {
                textAlign = Paint.Align.RIGHT
            }
            cardCanvas.drawText("RECORD OPENED", col3X, labelY, rightLabelPaint)
            val rightValPaint = pdfPaint(fonts, 8.5f, PdfInk.textPrimary).apply {
                textAlign = Paint.Align.RIGHT
            }
            cardCanvas.drawText(pdfDate(student.createdAt), col3X, nameY, rightValPaint)
            rightValPaint.color = PdfInk.textSecondary
            rightValPaint.textSize = 7.5f
            cardCanvas.drawText("ID: ${student.id.take(8)}", col3X, cardTop + 40f, rightValPaint)
            layout.advance(68f)

            val bentoCanvas = layout.canvas
            val bentoWidth = ((right - left) - 24f) / 4f
            val bentoY = layout.y
            val bentoStep = bentoWidth + 8f
            drawBentoCard(
                bentoCanvas, fonts, left, bentoY, bentoWidth, 72f,
                "TOTAL DEPOSITED", "Total money placed in custody",
                money(ledger.totalReceivedPaise), PdfInk.emeraldGreen,
                "Inflow", PdfInk.emeraldTint, PdfInk.emeraldGreen,
            )
            drawBentoCard(
                bentoCanvas, fonts, left + bentoStep, bentoY, bentoWidth, 72f,
                "TOTAL RETURNED", "Returned or disbursed to student",
                money(ledger.totalReturnedPaise),
                if (ledger.totalReturnedPaise > 0) PdfInk.crimsonRed else PdfInk.textPrimary,
                "Disbursed", PdfInk.surfaceLight, PdfInk.textSecondary,
            )
            drawBentoCard(
                bentoCanvas, fonts, left + 2f * bentoStep, bentoY, bentoWidth, 72f,
                "CURRENT BALANCE HELD", "Net fiduciary liability held",
                money(balance.paise),
                if (balance.paise < 0) PdfInk.crimsonRed else PdfInk.navyBrand,
                if (balance.paise < 0) "Overdrawn" else "Held Safe",
                if (balance.paise < 0) PdfInk.crimsonTint else PdfInk.blueTint,
                if (balance.paise < 0) PdfInk.crimsonRed else PdfInk.navyBrand,
                highlightBorder = true,
            )
            drawBentoCard(
                bentoCanvas, fonts, left + 3f * bentoStep, bentoY, bentoWidth, 72f,
                "TRANSACTION COUNT", "Total ledger records to date",
                ledger.entries.size.toString(), PdfInk.textPrimary,
                "Audit Trail", PdfInk.surfaceLight, PdfInk.textSecondary,
            )
            layout.advance(86f)

            val stripCanvas = layout.canvas
            val stripY = layout.y
            stripCanvas.roundCard(
                left, stripY, right, stripY + 22f,
                PdfInk.surfaceLight, borderColor = PdfInk.borderSubtle, radius = 5f,
            )
            val stripLabelPaint = pdfPaint(fonts, 8f, PdfInk.textSecondary, bold = true)
            val stripValuePaint = pdfPaint(fonts, 8f, PdfInk.textPrimary)
            var stripX = left + 10f

            fun drawStripItem(dotColor: Int, label: String, value: String) {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
                stripCanvas.drawCircle(stripX + 3f, stripY + 11f, 3f, dotPaint)
                stripX += 11f
                val baseline = stripY + 14f
                stripCanvas.drawText(label, stripX, baseline, stripLabelPaint)
                stripX += stripLabelPaint.measureText(label)
                stripCanvas.drawText(value, stripX, baseline, stripValuePaint)
                stripX += stripValuePaint.measureText(value) + 18f
            }

            val depUnit = if (ledger.receivedCount == 1) "txn" else "txns"
            drawStripItem(
                PdfInk.emeraldGreen,
                "Deposits: ",
                "${ledger.receivedCount} $depUnit (${money(ledger.totalReceivedPaise)})",
            )
            val retUnit = if (ledger.returnedCount == 1) "txn" else "txns"
            drawStripItem(
                if (ledger.totalReturnedPaise > 0) PdfInk.crimsonRed else PdfInk.textSecondary,
                "Returned: ",
                "${ledger.returnedCount} $retUnit (${money(ledger.totalReturnedPaise)})",
            )
            if (ledger.adjustmentCount > 0) {
                drawStripItem(
                    PdfInk.navyBrand,
                    "Adjustments: ",
                    "${ledger.adjustmentCount} (${money(ledger.totalAdjustmentsPaise, isSigned = true)})",
                )
            }
            layout.advance(38f)

            drawSectionHeader(
                layout,
                fonts,
                "CHRONOLOGICAL TRANSACTION LEDGER",
                "${entriesDesc.size} Valid Entries",
            )
            val tableLayout = PdfRowLayout(
                listOf(
                    PdfColumn(2.2f),
                    PdfColumn(1.6f),
                    PdfColumn(1.6f),
                    PdfColumn(3.0f),
                    PdfColumn(2.0f, alignRight = true),
                    PdfColumn(2.2f, alignRight = true),
                ),
            )

            fun drawTableHeader() {
                tableLayout.drawHeader(
                    layout,
                    listOf("DATE & TIME", "ACTION", "PAYMENT MODE", "NOTE / REFERENCE", "AMOUNT", "RUNNING BALANCE"),
                    fonts,
                )
            }

            if (entriesDesc.isEmpty()) {
                drawEmptyBox(layout, fonts, "No active payment records found for this student account.")
                layout.advance(16f)
            } else {
                drawTableHeader()
                entriesDesc.forEachIndexed { idx, entry ->
                    val prevPage = layout.pageIndex
                    layout.ensure(18f)
                    if (layout.pageIndex != prevPage) {
                        drawTableHeader()
                    }
                    val rowCanvas = layout.canvas
                    if (idx % 2 == 1) {
                        rowCanvas.fillRect(32f, layout.y, 563f, layout.y + 18f, PdfInk.surfaceLight)
                    }
                    val baseline = layout.y + 12f
                    val tx = entry.transaction
                    val actionColor = when {
                        tx.isCredit -> PdfInk.emeraldGreen
                        tx.type == TransactionType.GIVEN -> PdfInk.crimsonRed
                        else -> PdfInk.navyBrand
                    }
                    val rowTextPaint = pdfPaint(fonts, 7.5f, PdfInk.textPrimary)
                    tableLayout.drawCell(rowCanvas, baseline, 0, pdfDateTime(tx.date), rowTextPaint)
                    tableLayout.drawCell(
                        rowCanvas,
                        baseline,
                        1,
                        tx.type.label.uppercase(Locale.ENGLISH),
                        pdfPaint(fonts, 7f, actionColor, bold = true),
                    )
                    val mode = when (tx.source?.lowercase(Locale.ENGLISH)) {
                        "online" -> "Online"
                        "cash" -> "Cash"
                        else -> tx.source?.takeIf { it.isNotEmpty() } ?: "Online"
                    }
                    tableLayout.drawCell(rowCanvas, baseline, 2, mode, rowTextPaint)
                    val details = listOfNotNull(
                        tx.tag?.takeIf { it.isNotEmpty() }?.let { "#$it" },
                        tx.note?.takeIf { it.isNotEmpty() },
                        tx.reference?.takeIf { it.isNotEmpty() }?.let { "Ref: $it" },
                    ).joinToString(" | ")
                    tableLayout.drawCell(rowCanvas, baseline, 3, details, rowTextPaint)
                    tableLayout.drawCell(
                        rowCanvas,
                        baseline,
                        4,
                        money(tx.signedAmountPaise, isSigned = true),
                        pdfPaint(fonts, 8f, actionColor, bold = true),
                    )
                    tableLayout.drawCell(
                        rowCanvas,
                        baseline,
                        5,
                        money(entry.runningBalancePaise),
                        pdfPaint(
                            fonts,
                            8f,
                            if (entry.runningBalancePaise < 0) PdfInk.crimsonRed else PdfInk.navyBrand,
                            bold = true,
                        ),
                    )
                    layout.advance(18f)
                }
                layout.canvas.hairline(32f, 563f, layout.y)
                layout.advance(16f)
            }

            layout.ensure(44f)
            val footerBoxCanvas = layout.canvas
            val boxY = layout.y
            footerBoxCanvas.roundCard(
                left, boxY, right, boxY + 44f,
                PdfInk.surfaceLight, borderColor = PdfInk.borderSubtle, radius = 4f,
            )
            val innerX = left + 10f
            val line1Y = boxY + 15f
            val line2Y = boxY + 27f
            footerBoxCanvas.drawText(
                "FIDUCIARY ATTESTATION & AUDIT VERIFICATION",
                innerX,
                line1Y,
                pdfPaint(fonts, 7.5f, PdfInk.textSecondary, bold = true),
            )
            footerBoxCanvas.drawText(
                "Generated directly from the local device database. Voided transactions are excluded from this statement.",
                innerX,
                line2Y,
                pdfPaint(fonts, 6.5f, PdfInk.textSecondary),
            )
            val rightBoxX = right - 10f
            val attestedPaint = pdfPaint(fonts, 7.5f, PdfInk.navyBrand, bold = true).apply {
                textAlign = Paint.Align.RIGHT
            }
            footerBoxCanvas.drawText("VERIFIED BY DNLEDGER", rightBoxX, line1Y, attestedPaint)
            val dateStampPaint = pdfPaint(fonts, 6.5f, PdfInk.textSecondary).apply {
                textAlign = Paint.Align.RIGHT
            }
            footerBoxCanvas.drawText(pdfDateTime(now), rightBoxX, line2Y, dateStampPaint)
            layout.advance(44f)
        }
    }

    fun printStatementPdf(context: Context, documentName: String, bytes: ByteArray) {
        PdfPrinting.printPdf(context, documentName, bytes)
    }
}

package com.dnledger.dnledger.data.service

import android.content.Context
import android.graphics.Paint
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionTagView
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
        tagsByTransaction: Map<String, List<TransactionTagView>> = emptyMap(),
    ): ByteArray = withContext(Dispatchers.IO) {
        val fonts = loadPdfFonts(context)
        val canRenderRupee = fonts.canRenderRupee
        val ledger = computeLedger(transactions)
        val entriesDesc = ledger.entries.asReversed()
        val now = Instant.now()

        fun money(paise: Int, isSigned: Boolean = false): String =
            AppCurrency.formatPaiseForPdf(paise, canRenderRupee, isSigned)

        val archived = student.isArchived
        PdfLayout.build(
            fonts = fonts,
            header = { canvas ->
                drawPdfHeader(
                    canvas = canvas,
                    fonts = fonts,
                    subtitle = "Student Custody Statement",
                    stamp = pdfDateTime(now),
                    statusText = if (!archived) "Active" else "Archived",
                    statusBg = if (!archived) PdfInk.greenSoft else PdfInk.neutralSoft,
                    statusColor = if (!archived) PdfInk.green else PdfInk.muted,
                )
            },
            footer = { canvas, page, total ->
                drawPdfFooter(
                    canvas,
                    fonts,
                    "DNledger Official Custody Statement · Fiduciary Record",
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
                title = "Custody Statement",
                subtitle = "Itemized deposits, disbursements, and running custody balance",
            )

            // Account Holder Identity Card (subtle tint, generous room, clean 3-column split)
            val idCardH = 62f
            val idTop = layout.y
            val c = layout.canvas
            c.roundCard(
                left, idTop, right, idTop + idCardH,
                PdfInk.surfaceSubtle, borderColor = PdfInk.line, radius = 8f, borderWidth = 0.7f,
            )

            val col1X = left + 14f
            val col2DivX = left + contentWidth * 0.44f
            val col2X = col2DivX + 14f
            val col3DivX = left + contentWidth * 0.78f
            val col3X = right - 14f

            c.divider(col2DivX, idTop + 12f, idTop + idCardH - 12f, PdfInk.line, strokeWidth = 0.55f)
            c.divider(col3DivX, idTop + 12f, idTop + idCardH - 12f, PdfInk.line, strokeWidth = 0.55f)

            val sectionMini = pdfPaint(fonts, 6.0f, PdfInk.muted, weight = PdfWeight.Semibold, letterSpacing = 0.06f)
            val labelY = idTop + 16f
            val line1Y = idTop + 31f
            val line2Y = idTop + 43.5f

            // Col 1: Account Holder
            c.drawText("ACCOUNT HOLDER", col1X, labelY, sectionMini)
            val col1MaxW = (col2DivX - col1X) - 10f
            val namePaint = pdfPaint(fonts, 10.5f, PdfInk.ink, weight = PdfWeight.Semibold)
            val nickname = student.nickname?.takeIf { it.isNotEmpty() }?.let { " ($it)" }
            if (nickname != null) {
                val nickPaint = pdfPaint(fonts, 8.2f, PdfInk.muted)
                val nickW = nickPaint.measureText(nickname)
                val fittedName = namePaint.fitted(student.name, (col1MaxW - nickW).coerceAtLeast(col1MaxW * 0.58f))
                c.drawText(fittedName, col1X, line1Y, namePaint)
                val nameUsed = namePaint.measureText(fittedName)
                if (col1MaxW - nameUsed > 16f) {
                    c.drawText(nickPaint.fitted(nickname, col1MaxW - nameUsed), col1X + nameUsed, line1Y, nickPaint)
                }
            } else {
                c.drawText(namePaint.fitted(student.name, col1MaxW), col1X, line1Y, namePaint)
            }
            val meta = listOfNotNull(
                student.className?.takeIf { it.isNotEmpty() }?.let { "Class $it" },
                student.rollNumber?.takeIf { it.isNotEmpty() }?.let { "Roll #$it" },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                val metaPaint = pdfPaint(fonts, 7.2f, PdfInk.green, numeric = true)
                c.drawText(metaPaint.fitted(meta, col1MaxW), col1X, line2Y, metaPaint)
            }

            // Col 2: Contact Info (parent name and phone cleanly split to avoid orphan wraps)
            c.drawText("CONTACT INFO", col2X, labelY, sectionMini)
            val col2MaxW = (col3DivX - col2X) - 10f
            val phonePaint = pdfPaint(fonts, 7.8f, PdfInk.ink, numeric = true)
            val phoneText = student.phone?.takeIf { it.isNotEmpty() } ?: "-"
            c.drawText(phonePaint.fitted(phoneText, col2MaxW), col2X, line1Y, phonePaint)

            val parentRaw = student.parentContact?.takeIf { it.isNotEmpty() }
            if (parentRaw != null) {
                val (parentLine1, parentLine2) = splitParentContact(parentRaw)
                val parentNamePaint = pdfPaint(fonts, 6.8f, PdfInk.muted)
                c.drawText(parentNamePaint.fitted(parentLine1, col2MaxW), col2X, line2Y, parentNamePaint)
                if (parentLine2 != null) {
                    val parentNumPaint = pdfPaint(fonts, 6.6f, PdfInk.muted, numeric = true)
                    c.drawText(parentNumPaint.fitted(parentLine2, col2MaxW), col2X, line2Y + 9.5f, parentNumPaint)
                }
            }

            // Col 3: Record Opened (right-aligned)
            val rightMini = pdfPaint(fonts, 6.0f, PdfInk.muted, weight = PdfWeight.Semibold, letterSpacing = 0.06f, align = Paint.Align.RIGHT)
            c.drawText("RECORD OPENED", col3X, labelY, rightMini)
            c.drawText(
                pdfDate(student.createdAt),
                col3X,
                line1Y,
                pdfPaint(fonts, 7.8f, PdfInk.ink, numeric = true, align = Paint.Align.RIGHT),
            )
            c.drawText(
                "ID: ${student.id.take(8)}",
                col3X,
                line2Y,
                pdfPaint(fonts, 6.8f, PdfInk.muted, numeric = true, align = Paint.Align.RIGHT),
            )

            layout.advance(idCardH + 14f)

            // Unified Statement Summary Card (focal balance anchor left + Activity Flow split right)
            val hasAdjustments = ledger.adjustmentCount > 0
            val sumH = if (hasAdjustments) 104f else 88f
            val sumTop = layout.y
            c.roundCard(
                left, sumTop, right, sumTop + sumH,
                PdfInk.white, borderColor = PdfInk.line, radius = 8f, borderWidth = 0.7f,
            )

            val splitX = left + contentWidth * 0.39f
            c.divider(splitX, sumTop + 14f, sumTop + sumH - 14f, PdfInk.line, strokeWidth = 0.6f)

            // Left focal anchor: Current Balance Held
            val aX = left + 16f
            val aMaxW = (splitX - aX) - 12f
            val balCenterOffset = (sumH - 68f) / 2f
            c.drawText(
                "CURRENT BALANCE HELD",
                aX,
                sumTop + 21f + balCenterOffset,
                sectionMini,
            )
            val balColor = when {
                balance.paise < 0 -> PdfInk.amber
                balance.paise > 0 -> PdfInk.green
                else -> PdfInk.ink
            }
            val heroBalPaint = pdfPaint(fonts, 21f, balColor, weight = PdfWeight.Bold, numeric = true)
            c.drawText(
                heroBalPaint.fitted(money(balance.paise, isSigned = balance.paise < 0), aMaxW),
                aX,
                sumTop + 44f + balCenterOffset,
                heroBalPaint,
            )
            val statusLabel = when {
                balance.paise < 0 -> "Overdrawn"
                balance.paise == 0 -> "Settled"
                else -> "Held safe"
            }
            val statusBg = when {
                balance.paise < 0 -> PdfInk.amberSoft
                balance.paise == 0 -> PdfInk.neutralSoft
                else -> PdfInk.greenSoft
            }
            val statusFg = when {
                balance.paise < 0 -> PdfInk.amber
                balance.paise == 0 -> PdfInk.muted
                else -> PdfInk.green
            }
            c.drawPill(
                fonts = fonts,
                anchorX = aX,
                centerY = sumTop + 57f + balCenterOffset,
                text = statusLabel,
                bgColor = statusBg,
                textColor = statusFg,
                fontSize = 6.0f,
                padH = 6.5f,
                height = 13f,
                weight = PdfWeight.Semibold,
            )
            val entryNoun = if (ledger.entries.size == 1) "entry" else "entries"
            c.drawText(
                "Net custody balance across ${ledger.entries.size} valid $entryNoun",
                aX,
                sumTop + 74f + balCenterOffset,
                pdfPaint(fonts, 6.4f, PdfInk.muted),
            )

            // Right: Activity Flow split bar + aligned breakdown rows
            val bX = splitX + 16f
            val bRight = right - 16f
            val bW = bRight - bX
            c.drawText("ACTIVITY FLOW", bX, sumTop + 21f, sectionMini)
            val countWord = if (ledger.entries.size == 1) "Valid Entry" else "Valid Entries"
            c.drawText(
                "${ledger.entries.size} $countWord",
                bRight,
                sumTop + 21f,
                pdfPaint(fonts, 6.8f, PdfInk.muted, numeric = true, align = Paint.Align.RIGHT),
            )

            c.drawSplitBar(
                x = bX,
                y = sumTop + 27.5f,
                width = bW,
                height = 5.5f,
                leftValue = ledger.totalReceivedPaise,
                leftColor = PdfInk.green,
                rightValue = ledger.totalReturnedPaise,
                rightColor = PdfInk.amber,
                trackColor = PdfInk.neutralSoft,
            )

            val txnCountX = bRight - 72f
            fun drawFlowRow(rowY: Float, dotColor: Int, label: String, count: Int, amountStr: String, amountColor: Int, showDivider: Boolean) {
                if (showDivider) {
                    c.hairline(bX, bRight, rowY - 10.5f, PdfInk.line, strokeWidth = 0.5f)
                }
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
                c.drawCircle(bX + 2.5f, rowY - 2.3f, 2.3f, dotPaint)
                c.drawText(label, bX + 9.5f, rowY, pdfPaint(fonts, 7.2f, PdfInk.ink))
                val unit = if (count == 1) "txn" else "txns"
                c.drawText(
                    "$count $unit",
                    txnCountX,
                    rowY,
                    pdfPaint(fonts, 6.8f, PdfInk.muted, numeric = true, align = Paint.Align.RIGHT),
                )
                c.drawText(
                    amountStr,
                    bRight,
                    rowY,
                    pdfPaint(fonts, 7.6f, amountColor, weight = PdfWeight.Bold, numeric = true, align = Paint.Align.RIGHT),
                )
            }

            drawFlowRow(
                rowY = sumTop + 49f,
                dotColor = PdfInk.green,
                label = "Total deposited",
                count = ledger.receivedCount,
                amountStr = money(ledger.totalReceivedPaise, isSigned = ledger.totalReceivedPaise > 0),
                amountColor = if (ledger.totalReceivedPaise > 0) PdfInk.green else PdfInk.muted,
                showDivider = false,
            )
            drawFlowRow(
                rowY = sumTop + 69f,
                dotColor = PdfInk.amber,
                label = "Total returned / disbursed",
                count = ledger.returnedCount,
                amountStr = money(-ledger.totalReturnedPaise, isSigned = ledger.totalReturnedPaise > 0),
                amountColor = if (ledger.totalReturnedPaise > 0) PdfInk.amber else PdfInk.muted,
                showDivider = true,
            )
            if (hasAdjustments) {
                drawFlowRow(
                    rowY = sumTop + 89f,
                    dotColor = PdfInk.muted,
                    label = "Adjustments",
                    count = ledger.adjustmentCount,
                    amountStr = money(ledger.totalAdjustmentsPaise, isSigned = ledger.totalAdjustmentsPaise != 0),
                    amountColor = if (ledger.totalAdjustmentsPaise < 0) PdfInk.amber else PdfInk.ink,
                    showDivider = true,
                )
            }

            layout.advance(sumH + 22f)

            // Section: Transaction Ledger (newest first)
            val ledgerBadge = if (entriesDesc.size == 1) {
                "Newest first · 1 Valid Entry"
            } else {
                "Newest first · ${entriesDesc.size} Valid Entries"
            }
            drawSectionHeader(layout, fonts, "Transaction Ledger", ledgerBadge)

            val tableLayout = PdfRowLayout(
                columns = listOf(
                    PdfColumn(1.65f),                   // Date & Time (2 stacked lines)
                    PdfColumn(2.1f),                    // Action
                    PdfColumn(0.95f),                   // Mode
                    PdfColumn(3.5f),                    // Note / Tag / Ref (inline tag pill + 1-2 lines)
                    PdfColumn(1.35f, alignRight = true), // Amount
                    PdfColumn(1.45f, alignRight = true), // Balance
                ),
                cellPad = 6.5f,
            )

            if (entriesDesc.isEmpty()) {
                drawEmptyBox(layout, fonts, "No payment records found for this student account.")
                layout.advance(18f)
            } else {
                val frame = PdfTableFrame(
                    layout = layout,
                    rowLayout = tableLayout,
                    headers = listOf("Date & Time", "Action", "Mode", "Note / Tag / Ref", "Amount", "Balance"),
                    fonts = fonts,
                )
                frame.begin()

                val notePaint = pdfPaint(fonts, 6.9f, PdfInk.muted)
                val tagTextPaint = pdfPaint(fonts, 5.8f, PdfInk.ink, weight = PdfWeight.Medium)

                entriesDesc.forEach { entry ->
                    val tx = entry.transaction
                    val txTags = tagsByTransaction[tx.id].orEmpty()
                    val tagText = txTags.takeIf { it.isNotEmpty() }?.joinToString(", ") { view ->
                        if (view.amountPaise < kotlin.math.abs(tx.amountPaise) || txTags.size > 1) {
                            "#${view.tagName} ${money(view.amountPaise)}"
                        } else {
                            "#${view.tagName}"
                        }
                    } ?: tx.tag?.takeIf { it.isNotEmpty() }?.let { "#$it" }
                    val noteBody = listOfNotNull(
                        tx.note?.takeIf { it.isNotEmpty() },
                        tx.reference?.takeIf { it.isNotEmpty() }?.let { "Ref: $it" },
                    ).joinToString(" · ")

                    val colW = tableLayout.cellWidth(3)
                    val maxTagW = colW * 0.45f
                    val fittedTag = tagText?.let { tagTextPaint.fitted(it, (maxTagW - 9f).coerceAtLeast(10f)) }
                    val tagPillW = if (fittedTag != null) tagTextPaint.measureText(fittedTag) + 9f else 0f
                    val firstLineW = if (fittedTag != null) (colW - tagPillW - 4.5f).coerceAtLeast(32f) else colW
                    val wrappedLines = wrapTextLines(noteBody, notePaint, firstLineW, colW, maxLines = 2)
                    val isTwoLineNote = wrappedLines.size >= 2
                    val rowH = if (isTwoLineNote) 33f else 26.5f

                    frame.ensureRow(rowH)
                    val rowCanvas = layout.canvas
                    val centerY = layout.y + rowH / 2f

                    // Date & Time (clean 2-line stack)
                    val datePaint = pdfPaint(fonts, 6.7f, PdfInk.ink, numeric = true)
                    val timePaint = pdfPaint(fonts, 6.1f, PdfInk.muted, numeric = true)
                    val dtX = tableLayout.cellX(0)
                    rowCanvas.drawText(pdfShortDate(tx.date), dtX, centerY - 1.5f, datePaint)
                    rowCanvas.drawText(pdfTime(tx.date), dtX, centerY + 7.2f, timePaint)

                    // Action (semantic colored dot + plain label — never red)
                    val actionColor = when {
                        tx.isCredit -> PdfInk.green
                        tx.type == TransactionType.ADJUSTMENT && tx.signedAmountPaise == 0 -> PdfInk.muted
                        tx.type == TransactionType.ADJUSTMENT -> PdfInk.ink
                        else -> PdfInk.amber
                    }
                    val dotColor = when {
                        tx.isCredit -> PdfInk.green
                        tx.type == TransactionType.ADJUSTMENT -> PdfInk.muted
                        else -> PdfInk.amber
                    }
                    val actX = tableLayout.cellX(1)
                    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
                    rowCanvas.drawCircle(actX + 2.2f, centerY, 2.1f, dotPaint)
                    val actPaint = pdfPaint(fonts, 6.9f, actionColor, weight = PdfWeight.Medium)
                    rowCanvas.drawText(
                        actPaint.fitted(tx.type.label, tableLayout.cellWidth(1) - 8f),
                        actX + 7.5f,
                        actPaint.centeredBaseline(centerY),
                        actPaint,
                    )

                    // Payment Mode
                    val mode = when (tx.source?.lowercase(Locale.ENGLISH)) {
                        "online" -> "Online"
                        "cash" -> "Cash"
                        else -> tx.source?.takeIf { it.isNotEmpty() } ?: "Online"
                    }
                    val modePaint = pdfPaint(fonts, 6.7f, PdfInk.muted)
                    tableLayout.drawCell(rowCanvas, modePaint.centeredBaseline(centerY), 2, mode, modePaint)

                    // Note / Tag / Ref
                    val noteX = tableLayout.cellX(3)
                    val line1CenterY = if (isTwoLineNote) centerY - 4.4f else centerY
                    if (fittedTag != null) {
                        val pillW = rowCanvas.drawPill(
                            fonts = fonts,
                            anchorX = noteX,
                            centerY = line1CenterY,
                            text = fittedTag,
                            bgColor = PdfInk.neutralSoft,
                            textColor = PdfInk.ink,
                            fontSize = 5.8f,
                            padH = 4.5f,
                            height = 10.5f,
                            weight = PdfWeight.Medium,
                            maxWidth = maxTagW,
                        )
                        if (wrappedLines.isNotEmpty()) {
                            rowCanvas.drawText(
                                wrappedLines[0],
                                noteX + pillW + 4.5f,
                                notePaint.centeredBaseline(line1CenterY),
                                notePaint,
                            )
                        }
                    } else if (wrappedLines.isNotEmpty()) {
                        rowCanvas.drawText(
                            wrappedLines[0],
                            noteX,
                            notePaint.centeredBaseline(line1CenterY),
                            notePaint,
                        )
                    }
                    if (isTwoLineNote) {
                        rowCanvas.drawText(
                            wrappedLines[1],
                            noteX,
                            notePaint.centeredBaseline(centerY + 5.2f),
                            notePaint,
                        )
                    }

                    // Signed Amount
                    val amtPaint = pdfPaint(fonts, 7.3f, actionColor, weight = PdfWeight.Bold, numeric = true)
                    tableLayout.drawCell(
                        rowCanvas,
                        amtPaint.centeredBaseline(centerY),
                        4,
                        money(tx.signedAmountPaise, isSigned = tx.signedAmountPaise != 0),
                        amtPaint,
                    )

                    // Running Balance
                    val runColor = if (entry.runningBalancePaise < 0) PdfInk.amber else PdfInk.ink
                    val runPaint = pdfPaint(fonts, 7.3f, runColor, weight = PdfWeight.Bold, numeric = true)
                    tableLayout.drawCell(
                        rowCanvas,
                        runPaint.centeredBaseline(centerY),
                        5,
                        money(entry.runningBalancePaise, isSigned = entry.runningBalancePaise < 0),
                        runPaint,
                    )

                    layout.advance(rowH)
                }

                // Closing Balance Footer Row inside rounded table container
                val footH = 24f
                frame.ensureRow(footH, drawDivider = true)
                val footCanvas = layout.canvas
                footCanvas.bottomRoundRect(left, layout.y, right, layout.y + footH, 7f, PdfInk.surfaceSubtle)
                val footCenterY = layout.y + footH / 2f
                val footLabelPaint = pdfPaint(fonts, 7.3f, PdfInk.ink, weight = PdfWeight.Semibold)
                footCanvas.drawText(
                    "Closing Balance Held (${pdfShortDate(now)})",
                    tableLayout.cellX(0),
                    footLabelPaint.centeredBaseline(footCenterY),
                    footLabelPaint,
                )
                val closingColor = when {
                    balance.paise < 0 -> PdfInk.amber
                    balance.paise == 0 -> PdfInk.muted
                    else -> PdfInk.green
                }
                val closingPaint = pdfPaint(fonts, 8.0f, closingColor, weight = PdfWeight.Bold, numeric = true)
                tableLayout.drawCell(
                    footCanvas,
                    closingPaint.centeredBaseline(footCenterY),
                    5,
                    money(balance.paise, isSigned = balance.paise < 0),
                    closingPaint,
                )
                layout.advance(footH)
                frame.closeSlice()
                layout.advance(18f)
            }

            drawAttestationBox(
                layout = layout,
                fonts = fonts,
                title = "Local Record & Audit Note",
                subtitle = "Generated directly from the local device database.",
                rightTitle = "DNledger · Local Record",
                rightSubtitle = pdfDateTime(now),
            )
        }
    }

    private fun splitParentContact(raw: String): Pair<String, String?> {
        val cleaned = raw.trim()
        // If already formatted like "Name · +91..." or "Name | +91..." or "Name - +91...", split cleanly
        for (delim in listOf(" · ", " | ", " - ")) {
            val idx = cleaned.indexOf(delim)
            if (idx > 0) {
                val head = cleaned.substring(0, idx).trim()
                val tail = cleaned.substring(idx + delim.length).trim()
                if (tail.isNotEmpty()) {
                    val label = if (head.startsWith("Parent", ignoreCase = true)) head else "Parent: $head"
                    return label to tail
                }
            }
        }
        // Fallback: split name and trailing phone number when both are present
        val phoneMatch = Regex("(\\+?\\d[\\d\\s-]{7,})$").find(cleaned)
        if (phoneMatch != null && phoneMatch.range.first > 0) {
            val name = cleaned.substring(0, phoneMatch.range.first).trim().trimEnd(',', '·', '-', '|')
            val number = phoneMatch.value.trim()
            if (name.isNotEmpty()) {
                val label = if (name.startsWith("Parent", ignoreCase = true)) name else "Parent: $name"
                return label to number
            }
        }
        val label = if (cleaned.startsWith("Parent", ignoreCase = true)) cleaned else "Parent: $cleaned"
        return label to null
    }

    fun printStatementPdf(context: Context, documentName: String, bytes: ByteArray) {
        PdfPrinting.printPdf(context, documentName, bytes)
    }
}

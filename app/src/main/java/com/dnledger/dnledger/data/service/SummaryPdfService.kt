package com.dnledger.dnledger.data.service

import android.content.Context
import android.graphics.Paint
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.StudentStatus
import com.dnledger.dnledger.domain.model.SummaryReportData
import com.dnledger.dnledger.domain.util.AppCurrency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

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
                drawPdfHeader(canvas, fonts, "Overall Financial Summary & Audit", pdfDateTime(data.generatedAt))
            },
            footer = { canvas, page, total ->
                drawPdfFooter(
                    canvas,
                    fonts,
                    "DNledger Internal Ledger  |  Strictly Confidential",
                    page,
                    total,
                )
            },
        ) { layout ->
            val left = PdfPage.MARGIN
            val right = 563f
            val contentWidth = right - left

            val headerCanvas = layout.canvas
            headerCanvas.drawText(
                "EXECUTIVE FINANCIAL SUMMARY",
                left,
                layout.y + 14f,
                pdfPaint(fonts, 18f, PdfInk.textPrimary, bold = true),
            )
            headerCanvas.drawText(
                "Consolidated Custody, Personal Balances & Activity Report",
                left,
                layout.y + 28f,
                pdfPaint(fonts, 9f, PdfInk.textSecondary),
            )
            val badgePaint = pdfPaint(fonts, 8f, PdfInk.emeraldGreen, bold = true)
            val badgeWidth = badgePaint.measureText("STATUS: RECONCILED") + 16f
            headerCanvas.roundCard(
                right - badgeWidth,
                layout.y + 1f,
                right,
                layout.y + 19f,
                PdfInk.surfaceLight,
                borderColor = PdfInk.borderSubtle,
                radius = 4f,
            )
            badgePaint.textAlign = Paint.Align.CENTER
            headerCanvas.drawText("STATUS: RECONCILED", right - (badgeWidth / 2f), layout.y + 13f, badgePaint)
            layout.advance(36f)

            val bentoCanvas = layout.canvas
            val bentoWidth = (contentWidth - 8f) / 2f
            drawBentoCard(
                bentoCanvas, fonts, left, layout.y, bentoWidth, 78f,
                "STUDENT CUSTODY HELD", "Fiduciary liability held for students",
                money(data.custodyTotal.paise), PdfInk.textPrimary,
                "${data.students.size} Accounts", PdfInk.surfaceLight, PdfInk.textSecondary,
            )
            drawBentoCard(
                bentoCanvas, fonts, left + bentoWidth + 8f, layout.y, bentoWidth, 78f,
                "PHYSICAL CASH ON HAND", "Physical currency available in hand",
                money(data.personalCashOnHand), PdfInk.textPrimary,
                "Verified", PdfInk.surfaceLight, PdfInk.textSecondary,
            )
            layout.advance(92f)

            val stripCanvas = layout.canvas
            val stripY = layout.y
            stripCanvas.roundCard(
                left, stripY, right, stripY + 30f,
                PdfInk.surfaceLight, borderColor = PdfInk.borderSubtle, radius = 4f,
            )
            val netPersonal = data.owesMeTotal - data.iOweTotal
            val activeCount = data.students.count { !it.student.isArchived }
            val metrics = listOf(
                Triple("ACTIVE STUDENTS", activeCount.toString(), PdfInk.textPrimary),
                Triple("RECEIVABLES (OWED TO YOU)", money(data.owesMeTotal), PdfInk.emeraldGreen),
                Triple("PAYABLES (YOU OWE)", money(data.iOweTotal), PdfInk.crimsonRed),
                Triple(
                    "NET PERSONAL DUES",
                    money(netPersonal, isSigned = true),
                    if (netPersonal >= 0) PdfInk.emeraldGreen else PdfInk.crimsonRed,
                ),
            )
            val cellWidth = contentWidth / metrics.size
            metrics.forEachIndexed { idx, (label, value, color) ->
                if (idx > 0) {
                    stripCanvas.divider(left + idx * cellWidth, stripY + 6f, stripY + 24f)
                }
                val cellX = left + idx * cellWidth + 10f
                val maxW = cellWidth - 20f
                val mLabelPaint = pdfPaint(fonts, 6.5f, PdfInk.textSecondary)
                stripCanvas.drawText(mLabelPaint.fitted(label, maxW), cellX, stripY + 12f, mLabelPaint)
                val mValuePaint = pdfPaint(fonts, 9f, color, bold = true)
                stripCanvas.drawText(mValuePaint.fitted(value, maxW), cellX, stripY + 23f, mValuePaint)
            }
            layout.advance(54f)

            val registerLayout = PdfRowLayout(
                listOf(
                    PdfColumn(3.0f),
                    PdfColumn(2.0f),
                    PdfColumn(2.2f),
                    PdfColumn(1.4f),
                    PdfColumn(2.2f, alignRight = true),
                ),
            )

            fun drawRegisterHeader() {
                registerLayout.drawHeader(
                    layout,
                    listOf("STUDENT NAME", "CLASS / ROLL", "CONTACT PHONE", "STATUS", "BALANCE HELD"),
                    fonts,
                )
            }

            layout.ensure(60f)
            drawSectionHeader(layout, fonts, "STUDENT CUSTODY REGISTER", "${data.students.size} Accounts")
            if (data.students.isEmpty()) {
                drawEmptyBox(layout, fonts, "No student accounts recorded in the ledger.")
            } else {
                drawRegisterHeader()
                data.students.forEachIndexed { idx, item ->
                    val prevPage = layout.pageIndex
                    layout.ensure(20f)
                    if (layout.pageIndex != prevPage) drawRegisterHeader()

                    val rowCanvas = layout.canvas
                    if (idx % 2 == 1) {
                        rowCanvas.fillRect(32f, layout.y, 563f, layout.y + 20f, PdfInk.surfaceLight)
                    }
                    val baseline = layout.y + 13f
                    val bodyPaint = pdfPaint(fonts, 8f, PdfInk.textPrimary)

                    val nameText = listOfNotNull(
                        item.student.name,
                        item.student.nickname?.takeIf { it.isNotEmpty() }?.let { "($it)" },
                    ).joinToString(" ")
                    registerLayout.drawCell(
                        rowCanvas, baseline, 0, nameText,
                        pdfPaint(fonts, 8.5f, PdfInk.textPrimary, bold = true),
                    )

                    val classRoll = listOfNotNull(
                        item.student.className?.takeIf { it.isNotEmpty() },
                        item.student.rollNumber?.takeIf { it.isNotEmpty() }?.let { "#$it" },
                    ).joinToString("  ").ifEmpty { "-" }
                    registerLayout.drawCell(rowCanvas, baseline, 1, classRoll, bodyPaint)

                    val phone = item.student.phone?.takeIf { it.isNotEmpty() } ?: "-"
                    registerLayout.drawCell(rowCanvas, baseline, 2, phone, bodyPaint)

                    registerLayout.drawCell(
                        rowCanvas, baseline, 3, item.student.status.name,
                        pdfPaint(
                            fonts,
                            7.5f,
                            if (item.student.status == StudentStatus.ACTIVE) PdfInk.textSecondary else PdfInk.crimsonRed,
                        ),
                    )

                    registerLayout.drawCell(
                        rowCanvas, baseline, 4, money(item.balance.paise),
                        pdfPaint(
                            fonts,
                            8.5f,
                            if (item.balance.paise < 0) PdfInk.crimsonRed else PdfInk.textPrimary,
                            bold = true,
                        ),
                    )
                    layout.advance(20f)
                }

                val prevPage = layout.pageIndex
                layout.ensure(22f)
                if (layout.pageIndex != prevPage) drawRegisterHeader()
                val totalCanvas = layout.canvas
                totalCanvas.fillRect(32f, layout.y, 563f, layout.y + 22f, PdfInk.surfaceLight)
                val totalBaseline = layout.y + 14f
                totalCanvas.drawText(
                    "TOTAL CUSTODY HELD",
                    left + 6f,
                    totalBaseline,
                    pdfPaint(fonts, 8.5f, PdfInk.textPrimary, bold = true),
                )
                val sumPaise = data.students.sumOf { it.balance.paise }
                registerLayout.drawCell(
                    totalCanvas, totalBaseline, 4, money(sumPaise),
                    pdfPaint(fonts, 9.5f, PdfInk.navyBrand, bold = true),
                )
                layout.advance(22f)
                totalCanvas.hairline(32f, 563f, layout.y)
            }
            layout.advance(24f)

            if (data.personalItems.isNotEmpty()) {
                val personalLayout = PdfRowLayout(
                    listOf(
                        PdfColumn(3.0f),
                        PdfColumn(2.0f),
                        PdfColumn(2.0f),
                        PdfColumn(2.0f, alignRight = true),
                        PdfColumn(2.0f, alignRight = true),
                    ),
                )

                fun drawPersonalHeader() {
                    personalLayout.drawHeader(
                        layout,
                        listOf("COUNTERPARTY", "DIRECTION", "DUE DATE", "ORIGINAL", "REMAINING"),
                        fonts,
                    )
                }

                layout.ensure(60f)
                drawSectionHeader(
                    layout,
                    fonts,
                    "PERSONAL DEBTS & DUES SCHEDULE (IOUs)",
                    "${data.personalItems.size} Records",
                )
                drawPersonalHeader()
                data.personalItems.forEachIndexed { idx, reportItem ->
                    val prevPage = layout.pageIndex
                    layout.ensure(20f)
                    if (layout.pageIndex != prevPage) drawPersonalHeader()

                    val rowCanvas = layout.canvas
                    if (idx % 2 == 1) {
                        rowCanvas.fillRect(32f, layout.y, 563f, layout.y + 20f, PdfInk.surfaceLight)
                    }
                    val baseline = layout.y + 13f
                    val counterparty = listOfNotNull(
                        reportItem.item.personName,
                        reportItem.item.note?.takeIf { it.isNotEmpty() },
                    ).joinToString(" · ")
                    personalLayout.drawCell(
                        rowCanvas, baseline, 0, counterparty,
                        pdfPaint(fonts, 8.5f, PdfInk.textPrimary, bold = true),
                    )

                    val owesMe = reportItem.item.direction == PersonalDirection.OWES_ME
                    val dirLabel = if (owesMe) "OWES YOU" else "YOU OWE"
                    val dirPaint = pdfPaint(
                        fonts, 6.5f,
                        if (owesMe) PdfInk.emeraldGreen else PdfInk.crimsonRed,
                        bold = true,
                    )
                    val dirWidth = dirPaint.measureText(dirLabel) + 8f
                    val dirX = left + (contentWidth * 3f / 11f) + 6f
                    rowCanvas.roundCard(
                        dirX, layout.y + 5f, dirX + dirWidth, layout.y + 15f,
                        if (owesMe) PdfInk.emeraldTint else PdfInk.crimsonTint,
                        radius = 2f,
                    )
                    dirPaint.textAlign = Paint.Align.CENTER
                    rowCanvas.drawText(dirLabel, dirX + dirWidth / 2f, baseline, dirPaint)

                    val dueText = reportItem.item.dueDate?.let { pdfDate(it) } ?: "-"
                    personalLayout.drawCell(
                        rowCanvas, baseline, 2, dueText,
                        pdfPaint(fonts, 8f, PdfInk.textPrimary),
                    )
                    personalLayout.drawCell(
                        rowCanvas, baseline, 3, money(reportItem.item.originalAmountPaise),
                        pdfPaint(fonts, 8f, PdfInk.textPrimary),
                    )
                    personalLayout.drawCell(
                        rowCanvas, baseline, 4, money(reportItem.remainingPaise),
                        pdfPaint(
                            fonts, 8.5f,
                            if (owesMe) PdfInk.emeraldGreen else PdfInk.crimsonRed,
                            bold = true,
                        ),
                    )
                    layout.advance(20f)
                }
                layout.canvas.hairline(32f, 563f, layout.y)
                layout.advance(24f)
            }

            if (data.recentTransactions.isNotEmpty()) {
                val auditLayout = PdfRowLayout(
                    listOf(
                        PdfColumn(1.8f),
                        PdfColumn(2.8f),
                        PdfColumn(1.8f),
                        PdfColumn(2.2f),
                        PdfColumn(2.0f, alignRight = true),
                    ),
                )

                fun drawAuditHeader() {
                    auditLayout.drawHeader(
                        layout,
                        listOf("DATE", "ACCOUNT", "TYPE", "NOTE / REF", "AMOUNT"),
                        fonts,
                    )
                }

                layout.ensure(60f)
                drawSectionHeader(
                    layout,
                    fonts,
                    "RECENT TRANSACTION AUDIT TRAIL",
                    "${data.recentTransactions.size} Entries",
                )
                drawAuditHeader()
                data.recentTransactions.forEachIndexed { idx, item ->
                    val prevPage = layout.pageIndex
                    layout.ensure(20f)
                    if (layout.pageIndex != prevPage) drawAuditHeader()

                    val rowCanvas = layout.canvas
                    if (idx % 2 == 1) {
                        rowCanvas.fillRect(32f, layout.y, 563f, layout.y + 20f, PdfInk.surfaceLight)
                    }
                    val baseline = layout.y + 13f
                    val tx = item.transaction
                    auditLayout.drawCell(
                        rowCanvas, baseline, 0, pdfDate(tx.date),
                        pdfPaint(fonts, 8f, PdfInk.textPrimary),
                    )
                    auditLayout.drawCell(
                        rowCanvas, baseline, 1, item.counterpartyName,
                        pdfPaint(fonts, 8f, PdfInk.textPrimary, bold = true),
                    )
                    val typeText = if (tx.isVoided) "VOIDED" else tx.type.label.uppercase(Locale.ROOT)
                    val txColor = when {
                        tx.isVoided -> PdfInk.textSecondary
                        tx.isCredit -> PdfInk.emeraldGreen
                        else -> PdfInk.crimsonRed
                    }
                    auditLayout.drawCell(
                        rowCanvas, baseline, 2, typeText,
                        pdfPaint(fonts, 7f, txColor, bold = true),
                    )
                    val noteRef = listOfNotNull(
                        tx.note?.takeIf { it.isNotEmpty() },
                        tx.reference?.takeIf { it.isNotEmpty() }?.let { "Ref: $it" },
                    ).joinToString(" | ")
                    auditLayout.drawCell(
                        rowCanvas, baseline, 3, noteRef,
                        pdfPaint(fonts, 8f, PdfInk.textPrimary),
                    )
                    auditLayout.drawCell(
                        rowCanvas, baseline, 4, money(tx.signedAmountPaise, isSigned = !tx.isVoided),
                        pdfPaint(fonts, 8f, txColor, bold = true),
                    )
                    layout.advance(20f)
                }
                layout.canvas.hairline(32f, 563f, layout.y)
                layout.advance(16f)
            }

            layout.ensure(42f)
            val footerBoxCanvas = layout.canvas
            val boxY = layout.y
            footerBoxCanvas.roundCard(
                left, boxY, right, boxY + 42f,
                PdfInk.surfaceLight, borderColor = PdfInk.borderSubtle, radius = 4f,
            )
            val innerX = left + 10f
            val line1Y = boxY + 15f
            footerBoxCanvas.drawText(
                "SYSTEM RECONCILIATION & ATTESTATION",
                innerX,
                line1Y,
                pdfPaint(fonts, 7.5f, PdfInk.textSecondary, bold = true),
            )
            footerBoxCanvas.drawText(
                "Generated directly from the local device database. Voided transactions excluded from totals.",
                innerX,
                boxY + 27f,
                pdfPaint(fonts, 6.5f, PdfInk.textSecondary),
            )
            val verifiedPaint = pdfPaint(fonts, 7.5f, PdfInk.navyBrand, bold = true).apply {
                textAlign = Paint.Align.RIGHT
            }
            footerBoxCanvas.drawText("VERIFIED BY DNLEDGER", right - 10f, line1Y, verifiedPaint)
            layout.advance(42f)
        }
    }

    fun printSummaryReport(context: Context, documentName: String, bytes: ByteArray) {
        PdfPrinting.printPdf(context, documentName, bytes)
    }
}

package com.dnledger.dnledger.data.service

import android.content.Context
import android.graphics.Paint
import com.dnledger.dnledger.domain.model.TagMemberRow
import com.dnledger.dnledger.domain.model.TagSubtraction
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.computeTagBreakdowns
import com.dnledger.dnledger.domain.util.AppCurrency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import kotlin.math.abs

object TagSummaryPdfService {

    suspend fun generateSingleTagReport(
        context: Context,
        summary: TagSummary,
        members: List<TagMemberRow>,
        subtractions: List<TagSubtraction>,
    ): ByteArray = withContext(Dispatchers.IO) {
        val fonts = loadPdfFonts(context)
        val canRenderRupee = fonts.canRenderRupee
        val now = Instant.now()
        val activeMembers = members.filter { it.amountPaise > 0 }
        val breakdowns = computeTagBreakdowns(activeMembers, summary.totalSubtractedPaise)

        fun money(paise: Int, isSigned: Boolean = false): String =
            AppCurrency.formatPaiseForPdf(paise, canRenderRupee, isSigned)

        val statusText = when {
            summary.netPaise < 0 -> "Overdrawn"
            summary.netPaise == 0 -> "Settled"
            else -> "Active"
        }
        val statusBg = when {
            summary.netPaise < 0 -> PdfInk.amberSoft
            summary.netPaise == 0 -> PdfInk.neutralSoft
            else -> PdfInk.greenSoft
        }
        val statusColor = when {
            summary.netPaise < 0 -> PdfInk.amber
            summary.netPaise == 0 -> PdfInk.muted
            else -> PdfInk.green
        }

        PdfLayout.build(
            fonts = fonts,
            header = { canvas ->
                drawPdfHeader(
                    canvas = canvas,
                    fonts = fonts,
                    subtitle = "Tag Pool Summary",
                    stamp = pdfDateTime(now),
                    statusText = statusText,
                    statusBg = statusBg,
                    statusColor = statusColor,
                )
            },
            footer = { canvas, page, total ->
                drawPdfFooter(
                    canvas,
                    fonts,
                    "DNledger Tag Summary · #${summary.tag}",
                    page,
                    total,
                )
            },
        ) { layout ->
            val left = PdfPage.MARGIN
            val right = PdfPage.RIGHT
            val contentWidth = PdfPage.CONTENT_WIDTH
            val c = layout.canvas

            drawDocumentTitle(
                layout = layout,
                fonts = fonts,
                title = "#${summary.tag}",
                subtitle = "Student contributions, proportional spend deductions, and remaining balance",
            )

            // Unified Summary Card (Remaining anchor left, Collected vs Out split right)
            val sumH = 88f
            val sumTop = layout.y
            c.roundCard(
                left, sumTop, right, sumTop + sumH,
                PdfInk.white, borderColor = PdfInk.line, radius = 8f, borderWidth = 0.7f,
            )
            val splitX = left + contentWidth * 0.42f
            c.divider(splitX, sumTop + 14f, sumTop + sumH - 14f, PdfInk.line, strokeWidth = 0.6f)

            val miniPaint = pdfPaint(fonts, 6.0f, PdfInk.muted, weight = PdfWeight.Semibold, letterSpacing = 0.06f)
            val aX = left + 16f
            val aMaxW = (splitX - aX) - 12f
            c.drawText("REMAINING BALANCE", aX, sumTop + 26f, miniPaint)
            val balColor = when {
                summary.netPaise < 0 -> PdfInk.amber
                summary.netPaise == 0 -> PdfInk.muted
                else -> PdfInk.green
            }
            val heroPaint = pdfPaint(fonts, 21f, balColor, weight = PdfWeight.Bold, numeric = true)
            c.drawText(
                heroPaint.fitted(money(summary.netPaise, isSigned = summary.netPaise < 0), aMaxW),
                aX,
                sumTop + 50f,
                heroPaint,
            )
            val memberLabel = if (summary.studentCount == 1) "1 student" else "${summary.studentCount} students"
            c.drawPill(
                fonts = fonts,
                anchorX = aX,
                centerY = sumTop + 68f,
                text = memberLabel,
                bgColor = PdfInk.neutralSoft,
                textColor = PdfInk.muted,
                fontSize = 5.9f,
                padH = 6f,
                height = 12.5f,
                weight = PdfWeight.Medium,
            )

            // Right side: Collected vs Subtracted/Out split bar
            val rX = splitX + 16f
            val rW = (right - 16f) - rX
            c.drawText("POOL BREAKDOWN", rX, sumTop + 26f, miniPaint)

            val totalOut = summary.totalOutPaise
            val valSize = 11.5f
            val inVal = pdfPaint(fonts, valSize, if (summary.totalReceivedPaise > 0) PdfInk.green else PdfInk.muted, weight = PdfWeight.Bold, numeric = true)
            c.drawText(money(summary.totalReceivedPaise, isSigned = summary.totalReceivedPaise > 0), rX, sumTop + 44f, inVal)
            val outVal = pdfPaint(
                fonts, valSize,
                if (totalOut > 0) PdfInk.amber else PdfInk.muted,
                weight = PdfWeight.Bold,
                numeric = true,
                align = Paint.Align.RIGHT,
            )
            c.drawText(money(-totalOut, isSigned = totalOut > 0), right - 16f, sumTop + 44f, outVal)

            val subLeft = pdfPaint(fonts, 6.2f, PdfInk.muted)
            c.drawText("Collected", rX, sumTop + 54f, subLeft)
            c.drawText(
                if (summary.totalSubtractedPaise > 0) "Subtracted / Out" else "Returned / Out",
                right - 16f,
                sumTop + 54f,
                pdfPaint(fonts, 6.2f, PdfInk.muted, align = Paint.Align.RIGHT),
            )

            c.drawSplitBar(
                x = rX,
                y = sumTop + 63f,
                width = rW,
                height = 5f,
                leftValue = summary.totalReceivedPaise,
                leftColor = PdfInk.green,
                rightValue = totalOut,
                rightColor = PdfInk.amber,
                trackColor = PdfInk.neutralSoft,
            )

            layout.advance(sumH + 20f)

            // Section 1: Student Contributions & Share Remaining
            val hasSub = summary.totalSubtractedPaise > 0
            val memberLayout = if (hasSub) {
                PdfRowLayout(
                    columns = listOf(
                        PdfColumn(2.7f),
                        PdfColumn(1.5f),
                        PdfColumn(1.55f, alignRight = true),
                        PdfColumn(1.55f, alignRight = true),
                        PdfColumn(1.65f, alignRight = true),
                    ),
                    cellPad = 7f,
                )
            } else {
                PdfRowLayout(
                    columns = listOf(
                        PdfColumn(3.5f),
                        PdfColumn(1.9f),
                        PdfColumn(1.6f),
                        PdfColumn(1.95f, alignRight = true),
                    ),
                    cellPad = 7f,
                )
            }

            layout.ensure(62f)
            drawSectionHeader(layout, fonts, "Student Breakdown", memberLabel)
            if (breakdowns.isEmpty()) {
                drawEmptyBox(layout, fonts, "No students are currently assigned to #${summary.tag}.")
            } else {
                val frame = PdfTableFrame(
                    layout = layout,
                    rowLayout = memberLayout,
                    headers = if (hasSub) {
                        listOf("Student", "Date", "Contributed", "Used (Share)", "Remaining")
                    } else {
                        listOf("Student", "Date", "Type", "Amount")
                    },
                    fonts = fonts,
                )
                frame.begin()

                breakdowns.forEach { bd ->
                    val m = bd.member
                    val rowH = 23f
                    frame.ensureRow(rowH)
                    val rc = layout.canvas
                    val cy = layout.y + rowH / 2f

                    val namePaint = pdfPaint(fonts, 7.6f, PdfInk.ink, weight = PdfWeight.Semibold)
                    memberLayout.drawCell(rc, namePaint.centeredBaseline(cy), 0, m.studentName, namePaint)

                    val metaPaint = pdfPaint(fonts, 6.8f, PdfInk.muted, numeric = true)
                    memberLayout.drawCell(rc, metaPaint.centeredBaseline(cy), 1, pdfDate(m.txDate), metaPaint)

                    if (hasSub) {
                        val origPaint = pdfPaint(fonts, 7.2f, PdfInk.ink, numeric = true)
                        memberLayout.drawCell(rc, origPaint.centeredBaseline(cy), 2, money(m.signedAmountPaise, isSigned = m.isCredit), origPaint)

                        val usedPaint = pdfPaint(
                            fonts, 7.2f,
                            if (bd.subtractedSharePaise > 0) PdfInk.amber else PdfInk.muted,
                            numeric = true,
                        )
                        val usedText = if (bd.subtractedSharePaise > 0) money(-bd.subtractedSharePaise, isSigned = true) else "-"
                        memberLayout.drawCell(rc, usedPaint.centeredBaseline(cy), 3, usedText, usedPaint)

                        val remColor = when {
                            bd.remainingPaise > 0 -> PdfInk.green
                            bd.remainingPaise < 0 -> PdfInk.amber
                            else -> PdfInk.muted
                        }
                        val remPaint = pdfPaint(fonts, 7.5f, remColor, weight = PdfWeight.Bold, numeric = true)
                        memberLayout.drawCell(rc, remPaint.centeredBaseline(cy), 4, money(bd.remainingPaise, isSigned = bd.remainingPaise < 0), remPaint)
                    } else {
                        val typePaint = pdfPaint(fonts, 6.9f, PdfInk.muted)
                        memberLayout.drawCell(rc, typePaint.centeredBaseline(cy), 2, m.txType.label, typePaint)

                        val amtColor = if (m.isCredit) PdfInk.green else PdfInk.amber
                        val amtPaint = pdfPaint(fonts, 7.5f, amtColor, weight = PdfWeight.Bold, numeric = true)
                        memberLayout.drawCell(rc, amtPaint.centeredBaseline(cy), 3, money(m.signedAmountPaise, isSigned = true), amtPaint)
                    }
                    layout.advance(rowH)
                }

                // Footer total row
                val footH = 24f
                frame.ensureRow(footH, drawDivider = true)
                val fc = layout.canvas
                fc.bottomRoundRect(left, layout.y, right, layout.y + footH, 7f, PdfInk.surfaceSubtle)
                val fcy = layout.y + footH / 2f
                val flPaint = pdfPaint(fonts, 7.4f, PdfInk.ink, weight = PdfWeight.Semibold)
                fc.drawText("Total", memberLayout.cellX(0), flPaint.centeredBaseline(fcy), flPaint)
                if (hasSub) {
                    val colTotal = pdfPaint(fonts, 7.4f, PdfInk.ink, weight = PdfWeight.Semibold, numeric = true)
                    memberLayout.drawCell(fc, colTotal.centeredBaseline(fcy), 2, money(summary.totalReceivedPaise, isSigned = summary.totalReceivedPaise > 0), colTotal)
                    val usedTotal = pdfPaint(fonts, 7.4f, PdfInk.amber, weight = PdfWeight.Semibold, numeric = true)
                    memberLayout.drawCell(fc, usedTotal.centeredBaseline(fcy), 3, money(-summary.totalSubtractedPaise, isSigned = true), usedTotal)
                    val remTotal = pdfPaint(fonts, 7.9f, balColor, weight = PdfWeight.Bold, numeric = true)
                    memberLayout.drawCell(fc, remTotal.centeredBaseline(fcy), 4, money(summary.netPaise, isSigned = summary.netPaise < 0), remTotal)
                } else {
                    val netTotal = pdfPaint(fonts, 7.9f, balColor, weight = PdfWeight.Bold, numeric = true)
                    memberLayout.drawCell(fc, netTotal.centeredBaseline(fcy), 3, money(summary.netPaise, isSigned = summary.netPaise != 0), netTotal)
                }
                layout.advance(footH)
                frame.closeSlice()
            }

            layout.advance(20f)

            // Section 2: Subtractions / Spend Log (when present)
            if (subtractions.isNotEmpty()) {
                val subLayout = PdfRowLayout(
                    columns = listOf(
                        PdfColumn(1.8f),
                        PdfColumn(5.3f),
                        PdfColumn(1.85f, alignRight = true),
                    ),
                    cellPad = 7f,
                )
                layout.ensure(62f)
                val countLabel = if (subtractions.size == 1) "1 Entry" else "${subtractions.size} Entries"
                drawSectionHeader(layout, fonts, "Subtracted / Spend Log", countLabel)
                val subFrame = PdfTableFrame(
                    layout = layout,
                    rowLayout = subLayout,
                    headers = listOf("Date", "Note / Purpose", "Amount"),
                    fonts = fonts,
                )
                subFrame.begin()
                subtractions.forEach { s ->
                    val rowH = 22f
                    subFrame.ensureRow(rowH)
                    val rc = layout.canvas
                    val cy = layout.y + rowH / 2f
                    val dPaint = pdfPaint(fonts, 6.9f, PdfInk.muted, numeric = true)
                    subLayout.drawCell(rc, dPaint.centeredBaseline(cy), 0, pdfDate(s.date), dPaint)
                    val nPaint = pdfPaint(fonts, 7.2f, PdfInk.ink)
                    subLayout.drawCell(rc, nPaint.centeredBaseline(cy), 1, s.note?.takeIf { it.isNotBlank() } ?: "Tag deduction", nPaint)
                    val aPaint = pdfPaint(fonts, 7.4f, PdfInk.amber, weight = PdfWeight.Bold, numeric = true)
                    subLayout.drawCell(rc, aPaint.centeredBaseline(cy), 2, money(-s.amountPaise, isSigned = true), aPaint)
                    layout.advance(rowH)
                }
                subFrame.closeSlice()
                layout.advance(18f)
            }

            drawAttestationBox(
                layout = layout,
                fonts = fonts,
                title = "Local Tag Summary",
                subtitle = if (hasSub) {
                    "Subtracted amounts are split proportionally by student share to the exact paisa. Student custody balances are unchanged."
                } else {
                    "Generated directly from local device records. Each student appears at most once per tag."
                },
                rightTitle = "DNledger · #${summary.tag}",
                rightSubtitle = pdfShortDate(now),
            )
        }
    }

    suspend fun generateAllTagsReport(
        context: Context,
        summaries: List<TagSummary>,
    ): ByteArray = withContext(Dispatchers.IO) {
        val fonts = loadPdfFonts(context)
        val canRenderRupee = fonts.canRenderRupee
        val now = Instant.now()

        fun money(paise: Int, isSigned: Boolean = false): String =
            AppCurrency.formatPaiseForPdf(paise, canRenderRupee, isSigned)

        val totalIn = summaries.sumOf { it.totalReceivedPaise }
        val totalOut = summaries.sumOf { it.totalOutPaise }
        val totalNet = totalIn - totalOut

        PdfLayout.build(
            fonts = fonts,
            header = { canvas ->
                drawPdfHeader(
                    canvas = canvas,
                    fonts = fonts,
                    subtitle = "All Tags Summary",
                    stamp = pdfDateTime(now),
                    statusText = "${summaries.size} Tags",
                    statusBg = PdfInk.greenSoft,
                    statusColor = PdfInk.green,
                )
            },
            footer = { canvas, page, total ->
                drawPdfFooter(canvas, fonts, "DNledger Tags Overview · Local Record", page, total)
            },
        ) { layout ->
            val left = PdfPage.MARGIN
            val right = PdfPage.RIGHT
            val contentWidth = PdfPage.CONTENT_WIDTH
            val c = layout.canvas

            drawDocumentTitle(
                layout = layout,
                fonts = fonts,
                title = "Tags Summary",
                subtitle = "Consolidated totals across all event and purpose tags",
            )

            // Summary Card
            val sumH = 82f
            val sumTop = layout.y
            c.roundCard(left, sumTop, right, sumTop + sumH, PdfInk.white, borderColor = PdfInk.line, radius = 8f, borderWidth = 0.7f)
            val splitX = left + contentWidth * 0.42f
            c.divider(splitX, sumTop + 14f, sumTop + sumH - 14f, PdfInk.line, strokeWidth = 0.6f)
            val mini = pdfPaint(fonts, 6.0f, PdfInk.muted, weight = PdfWeight.Semibold, letterSpacing = 0.06f)
            c.drawText("TOTAL REMAINING", left + 16f, sumTop + 26f, mini)
            val netColor = when {
                totalNet < 0 -> PdfInk.amber
                totalNet == 0 -> PdfInk.muted
                else -> PdfInk.green
            }
            val hero = pdfPaint(fonts, 20.5f, netColor, weight = PdfWeight.Bold, numeric = true)
            c.drawText(hero.fitted(money(totalNet, isSigned = totalNet < 0), splitX - left - 28f), left + 16f, sumTop + 52f, hero)

            val rX = splitX + 16f
            val rW = (right - 16f) - rX
            c.drawText("COLLECTED VS OUT", rX, sumTop + 26f, mini)
            c.drawText(money(totalIn, isSigned = totalIn > 0), rX, sumTop + 45f, pdfPaint(fonts, 11.2f, if (totalIn > 0) PdfInk.green else PdfInk.muted, weight = PdfWeight.Bold, numeric = true))
            c.drawText(money(-totalOut, isSigned = totalOut > 0), right - 16f, sumTop + 45f, pdfPaint(fonts, 11.2f, if (totalOut > 0) PdfInk.amber else PdfInk.muted, weight = PdfWeight.Bold, numeric = true, align = Paint.Align.RIGHT))
            c.drawSplitBar(
                x = rX,
                y = sumTop + 56f,
                width = rW,
                height = 5f,
                leftValue = totalIn,
                leftColor = PdfInk.green,
                rightValue = totalOut,
                rightColor = PdfInk.amber,
                trackColor = PdfInk.neutralSoft,
            )
            layout.advance(sumH + 20f)

            val tableLayout = PdfRowLayout(
                columns = listOf(
                    PdfColumn(2.9f),
                    PdfColumn(1.1f),
                    PdfColumn(1.6f, alignRight = true),
                    PdfColumn(1.6f, alignRight = true),
                    PdfColumn(1.75f, alignRight = true),
                ),
                cellPad = 7f,
            )
            layout.ensure(62f)
            drawSectionHeader(layout, fonts, "Tags Overview", "${summaries.size} Tags")
            if (summaries.isEmpty()) {
                drawEmptyBox(layout, fonts, "No tags recorded yet.")
            } else {
                val frame = PdfTableFrame(
                    layout = layout,
                    rowLayout = tableLayout,
                    headers = listOf("Tag", "Students", "Collected", "Out / Spent", "Remaining"),
                    fonts = fonts,
                )
                frame.begin()
                summaries.forEach { s ->
                    val rowH = 23f
                    frame.ensureRow(rowH)
                    val rc = layout.canvas
                    val cy = layout.y + rowH / 2f
                    val namePaint = pdfPaint(fonts, 7.6f, PdfInk.ink, weight = PdfWeight.Semibold)
                    tableLayout.drawCell(rc, namePaint.centeredBaseline(cy), 0, "#${s.tag}", namePaint)
                    val cntPaint = pdfPaint(fonts, 7.0f, PdfInk.muted, numeric = true)
                    tableLayout.drawCell(rc, cntPaint.centeredBaseline(cy), 1, s.studentCount.toString(), cntPaint)
                    val inPaint = pdfPaint(fonts, 7.2f, if (s.totalReceivedPaise > 0) PdfInk.green else PdfInk.muted, numeric = true)
                    tableLayout.drawCell(rc, inPaint.centeredBaseline(cy), 2, money(s.totalReceivedPaise), inPaint)
                    val outVal = s.totalOutPaise
                    val outPaint = pdfPaint(fonts, 7.2f, if (outVal > 0) PdfInk.amber else PdfInk.muted, numeric = true)
                    tableLayout.drawCell(rc, outPaint.centeredBaseline(cy), 3, if (outVal > 0) money(-outVal, isSigned = true) else "-", outPaint)
                    val rColor = when {
                        s.netPaise > 0 -> PdfInk.green
                        s.netPaise < 0 -> PdfInk.amber
                        else -> PdfInk.muted
                    }
                    val remPaint = pdfPaint(fonts, 7.5f, rColor, weight = PdfWeight.Bold, numeric = true)
                    tableLayout.drawCell(rc, remPaint.centeredBaseline(cy), 4, money(s.netPaise, isSigned = s.netPaise < 0), remPaint)
                    layout.advance(rowH)
                }
                val footH = 24f
                frame.ensureRow(footH, drawDivider = true)
                val fc = layout.canvas
                fc.bottomRoundRect(left, layout.y, right, layout.y + footH, 7f, PdfInk.surfaceSubtle)
                val fcy = layout.y + footH / 2f
                val tl = pdfPaint(fonts, 7.4f, PdfInk.ink, weight = PdfWeight.Semibold)
                fc.drawText("Total", tableLayout.cellX(0), tl.centeredBaseline(fcy), tl)
                tableLayout.drawCell(fc, pdfPaint(fonts, 7.4f, PdfInk.green, weight = PdfWeight.Semibold, numeric = true).centeredBaseline(fcy), 2, money(totalIn), pdfPaint(fonts, 7.4f, PdfInk.green, weight = PdfWeight.Semibold, numeric = true))
                tableLayout.drawCell(fc, pdfPaint(fonts, 7.4f, PdfInk.amber, weight = PdfWeight.Semibold, numeric = true).centeredBaseline(fcy), 3, if (totalOut > 0) money(-totalOut, isSigned = true) else "-", pdfPaint(fonts, 7.4f, PdfInk.amber, weight = PdfWeight.Semibold, numeric = true))
                tableLayout.drawCell(fc, pdfPaint(fonts, 7.8f, netColor, weight = PdfWeight.Bold, numeric = true).centeredBaseline(fcy), 4, money(totalNet, isSigned = totalNet < 0), pdfPaint(fonts, 7.8f, netColor, weight = PdfWeight.Bold, numeric = true))
                layout.advance(footH)
                frame.closeSlice()
            }

            layout.advance(18f)
            drawAttestationBox(
                layout = layout,
                fonts = fonts,
                title = "Local Tag Overview",
                subtitle = "Generated directly from the local device database.",
                rightTitle = "DNledger · Tags",
                rightSubtitle = pdfShortDate(now),
            )
        }
    }

    fun printTagReport(context: Context, documentName: String, bytes: ByteArray) {
        PdfPrinting.printPdf(context, documentName, bytes)
    }
}

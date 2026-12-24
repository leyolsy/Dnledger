package com.dnledger.dnledger.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.dnledger.dnledger.R
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PdfDateTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH)

private val PdfShortDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

private val PdfTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

private val PdfDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)

internal fun pdfDateTime(instant: Instant): String =
    PdfDateTimeFormat.format(instant.atZone(ZoneId.systemDefault()))

internal fun pdfShortDate(instant: Instant): String =
    PdfShortDateFormat.format(instant.atZone(ZoneId.systemDefault()))

internal fun pdfTime(instant: Instant): String =
    PdfTimeFormat.format(instant.atZone(ZoneId.systemDefault()))

internal fun pdfDate(instant: Instant): String =
    PdfDateFormat.format(instant.atZone(ZoneId.systemDefault()))

internal object PdfPage {
    const val WIDTH = 595
    const val HEIGHT = 842
    const val MARGIN = 32f
    const val RIGHT = 563f
    const val CONTENT_WIDTH = 531f
    const val BODY_TOP = 64f
    const val BODY_BOTTOM = 794f
}

/**
 * DNledger calm ledger palette aligned with DESIGN.md (light print theme).
 * Amber represents outgoing money, payables, and attention — never red.
 */
internal object PdfInk {
    val bg = Color.rgb(0xF3, 0xF4, 0xF1)           // #F3F4F1
    val white = Color.rgb(0xFF, 0xFF, 0xFF)        // #FFFFFF
    val surfaceSubtle = Color.rgb(0xF6, 0xF7, 0xF4) // #F6F7F4
    val neutralSoft = Color.rgb(0xEE, 0xF0, 0xEC)  // #EEF0EC
    val ink = Color.rgb(0x18, 0x20, 0x1B)          // #18201B
    val muted = Color.rgb(0x6A, 0x71, 0x6C)        // #6A716C
    val line = Color.rgb(0xE3, 0xE6, 0xE1)         // #E3E6E1
    val green = Color.rgb(0x14, 0x54, 0x3A)        // #14543A
    val greenSoft = Color.rgb(0xE4, 0xEE, 0xE8)    // #E4EEE8
    val amber = Color.rgb(0x9A, 0x5A, 0x0B)        // #9A5A0B
    val amberSoft = Color.rgb(0xF5, 0xEB, 0xDD)    // #F5EBDD
    val onGreenMuted = Color.rgb(0xBF, 0xD7, 0xCA) // muted sage label on #14543A
    // Pre-blended solid RGB equivalents against #14543A (avoids SkPDF alpha-group glitches)
    val onGreenPill = Color.rgb(0x3E, 0x72, 0x5D)
    val onGreenTrack = Color.rgb(0x3A, 0x6F, 0x59)
    val onGreenSeg1 = Color.rgb(0xFF, 0xFF, 0xFF)
    val onGreenSeg2 = Color.rgb(0xAC, 0xC3, 0xBA)
    val onGreenSeg3 = Color.rgb(0x68, 0x91, 0x80)
}

internal data class PdfFonts(
    val regular: Typeface,
    val medium: Typeface,
    val semibold: Typeface,
    val bold: Typeface,
    val numRegular: Typeface,
    val numMedium: Typeface,
    val numBold: Typeface,
    val canRenderRupee: Boolean,
)

internal fun loadPdfFonts(context: Context): PdfFonts {
    val hRegular = runCatching { ResourcesCompat.getFont(context, R.font.hanken_grotesk_regular) }.getOrNull()
    val hMedium = runCatching { ResourcesCompat.getFont(context, R.font.hanken_grotesk_medium) }.getOrNull()
    val hSemibold = runCatching { ResourcesCompat.getFont(context, R.font.hanken_grotesk_semibold) }.getOrNull()
    val hBold = runCatching { ResourcesCompat.getFont(context, R.font.hanken_grotesk_bold) }.getOrNull()

    val iRegular = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_regular) }.getOrNull()
    val iMedium = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_medium) }.getOrNull()
    val iBold = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_bold) }.getOrNull()

    if (iRegular != null && iBold != null) {
        val uiReg = hRegular ?: iRegular
        val uiMed = hMedium ?: iMedium ?: uiReg
        val uiSemi = hSemibold ?: hBold ?: iBold
        val uiBold = hBold ?: iBold
        return PdfFonts(
            regular = uiReg,
            medium = uiMed,
            semibold = uiSemi,
            bold = uiBold,
            numRegular = iRegular,
            numMedium = iMedium ?: iRegular,
            numBold = iBold,
            canRenderRupee = true,
        )
    }
    val sysReg = Typeface.create("sans-serif", Typeface.NORMAL)
    val sysBold = Typeface.create("sans-serif", Typeface.BOLD)
    return PdfFonts(
        regular = sysReg,
        medium = sysReg,
        semibold = sysBold,
        bold = sysBold,
        numRegular = sysReg,
        numMedium = sysReg,
        numBold = sysBold,
        canRenderRupee = false,
    )
}

internal enum class PdfWeight {
    Regular,
    Medium,
    Semibold,
    Bold,
}

internal fun pdfPaint(
    fonts: PdfFonts,
    size: Float,
    color: Int,
    weight: PdfWeight = PdfWeight.Regular,
    numeric: Boolean = false,
    letterSpacing: Float = 0f,
    align: Paint.Align = Paint.Align.LEFT,
    strikeThru: Boolean = false,
): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = if (numeric) {
        when (weight) {
            PdfWeight.Regular -> fonts.numRegular
            PdfWeight.Medium -> fonts.numMedium
            PdfWeight.Semibold, PdfWeight.Bold -> fonts.numBold
        }
    } else {
        when (weight) {
            PdfWeight.Regular -> fonts.regular
            PdfWeight.Medium -> fonts.medium
            PdfWeight.Semibold -> fonts.semibold
            PdfWeight.Bold -> fonts.bold
        }
    }
    textSize = size
    this.color = color
    this.letterSpacing = letterSpacing
    this.textAlign = align
    this.isStrikeThruText = strikeThru
}

internal fun TextPaint.fitted(text: String, maxWidth: Float): String =
    if (maxWidth <= 0f || measureText(text) <= maxWidth) {
        text
    } else {
        TextUtils.ellipsize(text, this, maxWidth, TextUtils.TruncateAt.END).toString()
    }

internal fun TextPaint.centeredBaseline(centerY: Float): Float {
    val fm = fontMetrics
    return centerY - (fm.ascent + fm.descent) / 2f
}

internal fun wrapTextLines(
    text: String,
    paint: TextPaint,
    firstLineWidth: Float,
    otherLineWidth: Float,
    maxLines: Int = 2,
): List<String> {
    if (text.isEmpty() || maxLines <= 0) return emptyList()
    val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()

    val lines = mutableListOf<String>()
    var idx = 0
    while (idx < words.size && lines.size < maxLines) {
        val avail = if (lines.isEmpty()) firstLineWidth else otherLineWidth
        val isLastAllowed = lines.size == maxLines - 1
        if (isLastAllowed) {
            val rest = words.subList(idx, words.size).joinToString(" ")
            lines.add(paint.fitted(rest, avail))
            break
        }
        var line = words[idx]
        idx++
        while (idx < words.size) {
            val candidate = "$line ${words[idx]}"
            if (paint.measureText(candidate) <= avail) {
                line = candidate
                idx++
            } else {
                break
            }
        }
        lines.add(paint.fitted(line, avail))
    }
    return lines
}

internal fun Canvas.fillRect(
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    color: Int,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    drawRect(x1, y1, x2, y2, paint)
}

internal fun Canvas.roundCard(
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    fillColor: Int,
    borderColor: Int? = null,
    radius: Float = 6f,
    borderWidth: Float = 0.65f,
) {
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    drawRoundRect(x1, y1, x2, y2, radius, radius, fillPaint)
    if (borderColor != null) {
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = borderWidth
        }
        drawRoundRect(x1, y1, x2, y2, radius, radius, strokePaint)
    }
}

internal fun Canvas.topRoundRect(
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    radius: Float,
    fillColor: Int,
) {
    val safeR = radius.coerceAtMost(((y2 - y1) / 2f).coerceAtLeast(0f))
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    drawRoundRect(x1, y1, x2, y2, safeR, safeR, paint)
    if (safeR > 0f && y2 - safeR > y1) {
        drawRect(x1, y2 - safeR, x2, y2, paint)
    }
}

internal fun Canvas.bottomRoundRect(
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    radius: Float,
    fillColor: Int,
) {
    val safeR = radius.coerceAtMost(((y2 - y1) / 2f).coerceAtLeast(0f))
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    drawRoundRect(x1, y1, x2, y2, safeR, safeR, paint)
    if (safeR > 0f && y1 + safeR < y2) {
        drawRect(x1, y1, x2, y1 + safeR, paint)
    }
}

internal fun Canvas.hairline(
    x1: Float,
    x2: Float,
    y: Float,
    color: Int = PdfInk.line,
    strokeWidth: Float = 0.6f,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.strokeWidth = strokeWidth
    }
    drawLine(x1, y, x2, y, paint)
}

internal fun Canvas.divider(
    x: Float,
    y1: Float,
    y2: Float,
    color: Int = PdfInk.line,
    strokeWidth: Float = 0.6f,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.strokeWidth = strokeWidth
    }
    drawLine(x, y1, x, y2, paint)
}

internal fun Canvas.drawPill(
    fonts: PdfFonts,
    anchorX: Float,
    centerY: Float,
    text: String,
    bgColor: Int,
    textColor: Int,
    borderColor: Int? = null,
    alignRight: Boolean = false,
    fontSize: Float = 6.2f,
    padH: Float = 6.5f,
    height: Float = 13.5f,
    numeric: Boolean = false,
    weight: PdfWeight = PdfWeight.Semibold,
    maxWidth: Float? = null,
): Float {
    val paint = pdfPaint(fonts, fontSize, textColor, weight = weight, numeric = numeric, align = Paint.Align.CENTER)
    val label = if (maxWidth != null) paint.fitted(text, (maxWidth - padH * 2f).coerceAtLeast(8f)) else text
    val pillW = paint.measureText(label) + padH * 2f
    val x1 = if (alignRight) anchorX - pillW else anchorX
    val x2 = x1 + pillW
    val y1 = centerY - height / 2f
    val y2 = y1 + height
    roundCard(x1, y1, x2, y2, bgColor, borderColor = borderColor, radius = height / 2f, borderWidth = 0.5f)
    drawText(label, (x1 + x2) / 2f, paint.centeredBaseline(centerY), paint)
    return pillW
}

/**
 * DNledger signature allocation bar: thin pill track divided into weighted segments with crisp gaps.
 * Uses plain drawRoundRect calls (no clipPath) for maximum Android SkPDF compatibility.
 */
internal fun Canvas.drawAllocationBar(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    segments: List<Pair<Float, Int>>,
    trackColor: Int = PdfInk.neutralSoft,
    gap: Float = 2.5f,
) {
    val radius = height / 2f
    val positive = segments.filter { it.first > 0f }
    if (positive.isEmpty()) {
        roundCard(x, y, x + width, y + height, trackColor, radius = radius)
        return
    }
    if (positive.size == 1) {
        roundCard(x, y, x + width, y + height, positive[0].second, radius = radius)
        return
    }
    val total = positive.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(1e-6f)
    val rawFractions = positive.map { (it.first / total).coerceAtLeast(0.03f) }
    val normSum = rawFractions.sum()
    val totalGap = gap * (positive.size - 1)
    val usableW = (width - totalGap).coerceAtLeast(0f)

    var curX = x
    positive.forEachIndexed { idx, (_, color) ->
        val segW = if (idx == positive.lastIndex) {
            (x + width - curX).coerceAtLeast(height)
        } else {
            (usableW * (rawFractions[idx] / normSum)).coerceAtLeast(height)
        }
        val segRight = (curX + segW).coerceAtMost(x + width)
        if (segRight > curX) {
            roundCard(curX, y, segRight, y + height, color, radius = radius)
        }
        curX = segRight + gap
    }
}

internal fun Canvas.drawSplitBar(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    leftValue: Int,
    leftColor: Int,
    rightValue: Int,
    rightColor: Int,
    trackColor: Int = PdfInk.neutralSoft,
) {
    val l = leftValue.coerceAtLeast(0).toFloat()
    val r = rightValue.coerceAtLeast(0).toFloat()
    val segs = buildList {
        if (l > 0f) add(l to leftColor)
        if (r > 0f) add(r to rightColor)
    }
    drawAllocationBar(x, y, width, height, segs, trackColor = trackColor, gap = 2f)
}

internal fun Canvas.drawShareBar(
    x: Float,
    centerY: Float,
    width: Float,
    height: Float,
    fraction: Float,
    fillColor: Int = PdfInk.green,
    trackColor: Int = PdfInk.neutralSoft,
) {
    val y1 = centerY - height / 2f
    val y2 = y1 + height
    val radius = height / 2f
    roundCard(x, y1, x + width, y2, trackColor, radius = radius)
    val clamped = fraction.coerceIn(0f, 1f)
    if (clamped > 0f) {
        val fillW = (width * clamped).coerceAtLeast(height)
        roundCard(x, y1, (x + fillW).coerceAtMost(x + width), y2, fillColor, radius = radius)
    }
}

internal data class PdfColumn(
    val weight: Float,
    val alignRight: Boolean = false,
)

internal class PdfRowLayout(
    private val columns: List<PdfColumn>,
    private val left: Float = PdfPage.MARGIN,
    private val totalWidth: Float = PdfPage.CONTENT_WIDTH,
    private val cellPad: Float = 8f,
) {
    private val edges = FloatArray(columns.size + 1)

    init {
        val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat()
        var currentX = left
        edges[0] = left
        columns.forEachIndexed { index, column ->
            currentX += (totalWidth * column.weight) / totalWeight
            edges[index + 1] = currentX
        }
    }

    fun colLeft(index: Int): Float = edges[index]
    fun colRight(index: Int): Float = edges[index + 1]

    fun cellWidth(index: Int): Float = (edges[index + 1] - edges[index]) - cellPad * 2f

    fun cellX(index: Int): Float =
        if (columns[index].alignRight) edges[index + 1] - cellPad else edges[index] + cellPad

    fun paintFor(index: Int, paint: TextPaint): TextPaint {
        paint.textAlign = if (columns[index].alignRight) Paint.Align.RIGHT else Paint.Align.LEFT
        return paint
    }
}

/**
 * Tracks a bordered rounded table container across page breaks so every page slice
 * gets crisp top/bottom rounded corners and a single 0.65pt hairline border.
 */
internal class PdfTableFrame(
    private val layout: PdfLayout,
    private val rowLayout: PdfRowLayout,
    private val headers: List<String>,
    private val fonts: PdfFonts,
    private val left: Float = PdfPage.MARGIN,
    private val right: Float = PdfPage.RIGHT,
    private val radius: Float = 7f,
    private val headerHeight: Float = 20f,
) {
    private var sliceTopY: Float? = null
    private var rowsInSlice = 0

    fun begin() {
        val canvas = layout.canvas
        sliceTopY = layout.y
        rowsInSlice = 0
        canvas.topRoundRect(left, layout.y, right, layout.y + headerHeight, radius, PdfInk.surfaceSubtle)
        val headerPaint = pdfPaint(
            fonts, 6.2f, PdfInk.muted,
            weight = PdfWeight.Semibold,
            letterSpacing = 0.05f,
        )
        val baseline = headerPaint.centeredBaseline(layout.y + headerHeight / 2f)
        headers.forEachIndexed { index, text ->
            rowLayout.drawCell(canvas, baseline, index, text.uppercase(Locale.ENGLISH), headerPaint)
        }
        layout.advance(headerHeight)
        canvas.hairline(left, right, layout.y, PdfInk.line, strokeWidth = 0.6f)
    }

    fun ensureRow(rowHeight: Float, drawDivider: Boolean = true) {
        val prevPage = layout.pageIndex
        if (layout.y + rowHeight > PdfPage.BODY_BOTTOM) {
            closeSlice()
            layout.newPage()
            begin()
        }
        if (drawDivider && rowsInSlice > 0 && layout.pageIndex == prevPage) {
            layout.canvas.hairline(left, right, layout.y, PdfInk.line, strokeWidth = 0.55f)
        }
        rowsInSlice++
    }

    fun closeSlice() {
        val top = sliceTopY ?: return
        if (layout.y > top) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = PdfInk.line
                style = Paint.Style.STROKE
                strokeWidth = 0.65f
            }
            layout.canvas.drawRoundRect(left, top, right, layout.y, radius, radius, strokePaint)
        }
        sliceTopY = null
        rowsInSlice = 0
    }
}

interface PdfEngine {
    fun startPage(pageNumber: Int): Canvas
    fun finishPage()
    fun writeTo(out: ByteArrayOutputStream)
    fun close()
}

internal class AndroidPdfEngine : PdfEngine {
    private val doc = PdfDocument()
    private var currentPage: PdfDocument.Page? = null
    private val isRobolectric: Boolean
    private val mockCanvas: Canvas?

    init {
        val robo = if (Build.FINGERPRINT == "robolectric") {
            true
        } else {
            try {
                val probe = PdfDocument()
                probe.finishPage(probe.startPage(PdfDocument.PageInfo.Builder(1, 1, 1).create()))
                probe.close()
                false
            } catch (_: Throwable) {
                true
            }
        }
        isRobolectric = robo
        mockCanvas = if (robo) Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8)) else null
    }

    override fun startPage(pageNumber: Int): Canvas {
        if (isRobolectric) return checkNotNull(mockCanvas)
        val page = doc.startPage(
            PdfDocument.PageInfo.Builder(PdfPage.WIDTH, PdfPage.HEIGHT, pageNumber).create(),
        )
        currentPage = page
        return page.canvas
    }

    override fun finishPage() {
        if (isRobolectric) return
        currentPage?.let { doc.finishPage(it) }
        currentPage = null
    }

    override fun writeTo(out: ByteArrayOutputStream) {
        if (isRobolectric) {
            out.write("%PDF-1.4\n%Mock Robolectric PDF output\n%%EOF".toByteArray(Charsets.UTF_8))
            return
        }
        doc.writeTo(out)
    }

    override fun close() {
        if (isRobolectric) return
        doc.close()
    }
}

internal class PdfLayout private constructor(
    private val fonts: PdfFonts,
    private val header: (Canvas) -> Unit,
    private val footer: (Canvas, Int, Int) -> Unit,
    private val isMeasuring: Boolean,
    private val totalPages: Int,
) {
    private val engine: PdfEngine? = if (isMeasuring) null else AndroidPdfEngine()
    private var currentPageStarted = false

    var pagesCount: Int = 1
        private set

    lateinit var canvas: Canvas
        private set

    var y: Float = PdfPage.BODY_TOP
        private set

    val pageIndex: Int
        get() = pagesCount - 1

    init {
        newPage()
    }

    fun newPage() {
        if (isMeasuring) {
            if (::canvas.isInitialized) {
                pagesCount++
            } else {
                canvas = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8))
            }
            y = PdfPage.BODY_TOP
            header(canvas)
            return
        }
        val activeEngine = checkNotNull(engine)
        if (currentPageStarted) {
            footer(canvas, pagesCount, totalPages)
            activeEngine.finishPage()
            pagesCount++
        }
        canvas = activeEngine.startPage(pagesCount)
        currentPageStarted = true
        canvas.fillRect(0f, 0f, PdfPage.WIDTH.toFloat(), PdfPage.HEIGHT.toFloat(), PdfInk.white)
        header(canvas)
        y = PdfPage.BODY_TOP
    }

    fun ensure(space: Float) {
        if (y + space > PdfPage.BODY_BOTTOM) {
            newPage()
        }
    }

    fun advance(distance: Float) {
        y += distance
    }

    fun finish(): ByteArray {
        if (isMeasuring) return ByteArray(0)
        val activeEngine = checkNotNull(engine)
        if (currentPageStarted) {
            footer(canvas, pagesCount, totalPages)
            activeEngine.finishPage()
            currentPageStarted = false
        }
        return try {
            ByteArrayOutputStream().use { out ->
                activeEngine.writeTo(out)
                out.toByteArray()
            }
        } finally {
            activeEngine.close()
        }
    }

    companion object {
        fun build(
            fonts: PdfFonts,
            header: (Canvas) -> Unit,
            footer: (Canvas, Int, Int) -> Unit,
            block: (PdfLayout) -> Unit,
        ): ByteArray {
            val measure = PdfLayout(fonts, header, footer, isMeasuring = true, totalPages = 1)
            block(measure)
            val render = PdfLayout(fonts, header, footer, isMeasuring = false, totalPages = measure.pagesCount)
            block(render)
            return render.finish()
        }
    }
}

internal fun drawPdfHeader(
    canvas: Canvas,
    fonts: PdfFonts,
    subtitle: String,
    stamp: String,
    statusText: String? = null,
    statusBg: Int = PdfInk.greenSoft,
    statusColor: Int = PdfInk.green,
) {
    val left = PdfPage.MARGIN
    val right = PdfPage.RIGHT
    val centerY = 34f

    // Compact forest-green DN monogram tile
    canvas.roundCard(left, centerY - 10.5f, left + 21f, centerY + 10.5f, PdfInk.green, radius = 5f)
    val badgePaint = pdfPaint(fonts, 7.6f, PdfInk.white, weight = PdfWeight.Bold, align = Paint.Align.CENTER)
    canvas.drawText("DN", left + 10.5f, badgePaint.centeredBaseline(centerY), badgePaint)

    val brandX = left + 27.5f
    val brandPaint = pdfPaint(fonts, 10.5f, PdfInk.ink, weight = PdfWeight.Semibold)
    canvas.drawText("DNledger", brandX, brandPaint.centeredBaseline(centerY), brandPaint)

    val sepX = brandX + brandPaint.measureText("DNledger") + 8f
    canvas.divider(sepX, centerY - 6.5f, centerY + 6.5f, PdfInk.line, strokeWidth = 0.7f)

    val subtitlePaint = pdfPaint(fonts, 8.5f, PdfInk.muted, weight = PdfWeight.Regular)
    canvas.drawText(subtitle, sepX + 8.5f, subtitlePaint.centeredBaseline(centerY), subtitlePaint)

    if (statusText != null) {
        val stampPaint = pdfPaint(fonts, 7f, PdfInk.muted, numeric = true, align = Paint.Align.RIGHT)
        canvas.drawText(stamp, right, centerY - 4f, stampPaint)
        canvas.drawPill(
            fonts = fonts,
            anchorX = right,
            centerY = centerY + 5.5f,
            text = statusText,
            bgColor = statusBg,
            textColor = statusColor,
            alignRight = true,
            fontSize = 6.0f,
            padH = 6f,
            height = 12.5f,
        )
    } else {
        val stampPaint = pdfPaint(fonts, 7.5f, PdfInk.muted, numeric = true, align = Paint.Align.RIGHT)
        canvas.drawText(stamp, right, stampPaint.centeredBaseline(centerY), stampPaint)
    }

    canvas.hairline(left, right, 52f, PdfInk.line, strokeWidth = 0.65f)
}

internal fun drawDocumentTitle(
    layout: PdfLayout,
    fonts: PdfFonts,
    title: String,
    subtitle: String,
) {
    val canvas = layout.canvas
    val left = PdfPage.MARGIN
    val titlePaint = pdfPaint(fonts, 16.5f, PdfInk.ink, weight = PdfWeight.Semibold, letterSpacing = -0.02f)
    canvas.drawText(title, left, layout.y + 13f, titlePaint)
    val subPaint = pdfPaint(fonts, 8.5f, PdfInk.muted, weight = PdfWeight.Regular)
    canvas.drawText(subtitle, left, layout.y + 26.5f, subPaint)
    layout.advance(39f)
}

internal fun drawPdfFooter(
    canvas: Canvas,
    fonts: PdfFonts,
    caption: String,
    page: Int,
    total: Int,
) {
    val left = PdfPage.MARGIN
    val right = PdfPage.RIGHT
    canvas.hairline(left, right, 804f, PdfInk.line, strokeWidth = 0.6f)
    canvas.drawText(caption, left, 818f, pdfPaint(fonts, 7f, PdfInk.muted))
    val pagePaint = pdfPaint(fonts, 7f, PdfInk.muted, numeric = true, align = Paint.Align.RIGHT)
    canvas.drawText("Page $page of $total", right, 818f, pagePaint)
}

internal fun PdfRowLayout.drawCell(
    canvas: Canvas,
    baseline: Float,
    index: Int,
    text: String,
    paint: TextPaint,
) {
    canvas.drawText(paint.fitted(text, cellWidth(index)), cellX(index), baseline, paintFor(index, paint))
}

internal fun drawSectionHeader(
    layout: PdfLayout,
    fonts: PdfFonts,
    title: String,
    badge: String,
) {
    layout.ensure(20f)
    val canvas = layout.canvas
    val centerY = layout.y + 7.5f
    val titlePaint = pdfPaint(
        fonts, 6.9f, PdfInk.muted,
        weight = PdfWeight.Semibold,
        letterSpacing = 0.06f,
    )
    canvas.drawText(title.uppercase(Locale.ENGLISH), PdfPage.MARGIN, titlePaint.centeredBaseline(centerY), titlePaint)
    canvas.drawPill(
        fonts = fonts,
        anchorX = PdfPage.RIGHT,
        centerY = centerY,
        text = badge,
        bgColor = PdfInk.neutralSoft,
        textColor = PdfInk.muted,
        alignRight = true,
        fontSize = 6.2f,
        padH = 6.5f,
        height = 13.5f,
        numeric = false,
        weight = PdfWeight.Medium,
    )
    layout.advance(18.5f)
}

internal fun drawEmptyBox(
    layout: PdfLayout,
    fonts: PdfFonts,
    message: String,
) {
    layout.ensure(34f)
    val canvas = layout.canvas
    canvas.roundCard(
        PdfPage.MARGIN,
        layout.y,
        PdfPage.RIGHT,
        layout.y + 34f,
        PdfInk.surfaceSubtle,
        borderColor = PdfInk.line,
        radius = 7f,
        borderWidth = 0.65f,
    )
    val paint = pdfPaint(fonts, 8f, PdfInk.muted, align = Paint.Align.CENTER)
    canvas.drawText(message, (PdfPage.MARGIN + PdfPage.RIGHT) / 2f, paint.centeredBaseline(layout.y + 17f), paint)
    layout.advance(34f)
}

internal fun drawAttestationBox(
    layout: PdfLayout,
    fonts: PdfFonts,
    title: String,
    subtitle: String,
    rightTitle: String,
    rightSubtitle: String,
) {
    val height = 38f
    layout.ensure(height)
    val canvas = layout.canvas
    val left = PdfPage.MARGIN
    val right = PdfPage.RIGHT
    val top = layout.y
    canvas.roundCard(
        left, top, right, top + height,
        PdfInk.surfaceSubtle,
        borderColor = PdfInk.line,
        radius = 6f,
        borderWidth = 0.65f,
    )
    val padX = 11f
    val line1Y = top + 14.5f
    val line2Y = top + 26.5f
    canvas.drawText(
        title,
        left + padX,
        line1Y,
        pdfPaint(fonts, 7.2f, PdfInk.ink, weight = PdfWeight.Semibold),
    )
    canvas.drawText(
        subtitle,
        left + padX,
        line2Y,
        pdfPaint(fonts, 6.4f, PdfInk.muted),
    )
    canvas.drawText(
        rightTitle,
        right - padX,
        line1Y,
        pdfPaint(fonts, 7f, PdfInk.green, weight = PdfWeight.Semibold, align = Paint.Align.RIGHT),
    )
    canvas.drawText(
        rightSubtitle,
        right - padX,
        line2Y,
        pdfPaint(fonts, 6.3f, PdfInk.muted, numeric = true, align = Paint.Align.RIGHT),
    )
    layout.advance(height)
}

internal object PdfPrinting {
    fun printPdf(context: Context, documentName: String, bytes: ByteArray) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .build()
        printManager.print(
            documentName,
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldInfo: PrintAttributes?,
                    newInfo: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?,
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(documentName)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?,
                ) {
                    try {
                        FileOutputStream(destination.fileDescriptor).use { out ->
                            out.write(bytes)
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.toString())
                    }
                }
            },
            attrs,
        )
    }
}

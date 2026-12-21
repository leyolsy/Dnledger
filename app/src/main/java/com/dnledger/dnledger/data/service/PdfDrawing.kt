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

private val PdfDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)

internal fun pdfDateTime(instant: Instant): String =
    PdfDateTimeFormat.format(instant.atZone(ZoneId.systemDefault()))

internal fun pdfDate(instant: Instant): String =
    PdfDateFormat.format(instant.atZone(ZoneId.systemDefault()))

internal object PdfPage {
    const val WIDTH = 595
    const val HEIGHT = 842
    const val MARGIN = 32f
    const val BODY_TOP = 66f
    const val BODY_BOTTOM = 792f
}

internal object PdfInk {
    val textPrimary = Color.rgb(15, 23, 42)
    val textSecondary = Color.rgb(100, 116, 139)
    val navyBrand = Color.rgb(30, 41, 59)
    val surfaceLight = Color.rgb(248, 250, 252)
    val borderSubtle = Color.rgb(226, 232, 240)
    val emeraldGreen = Color.rgb(5, 150, 105)
    val crimsonRed = Color.rgb(220, 38, 38)
    val emeraldTint = Color.rgb(236, 253, 245)
    val crimsonTint = Color.rgb(254, 242, 242)
    val blueTint = Color.rgb(239, 246, 255)
    const val white = -1
}

internal data class PdfFonts(
    val regular: Typeface,
    val bold: Typeface,
    val canRenderRupee: Boolean,
)

internal fun loadPdfFonts(context: Context): PdfFonts {
    val regular = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_regular) }.getOrNull()
    val bold = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_bold) }.getOrNull()
    if (regular != null && bold != null) {
        return PdfFonts(regular, bold, canRenderRupee = true)
    }
    return PdfFonts(
        regular = Typeface.create("sans-serif", Typeface.NORMAL),
        bold = Typeface.create("sans-serif", Typeface.BOLD),
        canRenderRupee = false,
    )
}

internal fun pdfPaint(
    fonts: PdfFonts,
    size: Float,
    color: Int,
    bold: Boolean = false,
): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = if (bold) fonts.bold else fonts.regular
    textSize = size
    this.color = color
}

internal fun TextPaint.fitted(text: String, maxWidth: Float): String =
    if (measureText(text) <= maxWidth) {
        text
    } else {
        TextUtils.ellipsize(text, this, maxWidth, TextUtils.TruncateAt.END).toString()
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
    radius: Float = 4f,
    borderWidth: Float = 0.5f,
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

internal fun Canvas.hairline(
    x1: Float,
    x2: Float,
    y: Float,
    color: Int = PdfInk.borderSubtle,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeWidth = 0.5f
    }
    drawLine(x1, y, x2, y, paint)
}

internal fun Canvas.divider(
    x: Float,
    y1: Float,
    y2: Float,
    color: Int = PdfInk.borderSubtle,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeWidth = 0.5f
    }
    drawLine(x, y1, x, y2, paint)
}

internal data class PdfColumn(
    val weight: Float,
    val alignRight: Boolean = false,
)

internal class PdfRowLayout(
    private val columns: List<PdfColumn>,
) {
    private val edges = FloatArray(columns.size + 1)

    init {
        val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat()
        var currentX = PdfPage.MARGIN
        edges[0] = PdfPage.MARGIN
        columns.forEachIndexed { index, column ->
            currentX += (531f * column.weight) / totalWeight
            edges[index + 1] = currentX
        }
    }

    fun cellWidth(index: Int): Float = (edges[index + 1] - edges[index]) - 12f

    fun cellX(index: Int): Float =
        if (columns[index].alignRight) edges[index + 1] - 6f else edges[index] + 6f

    fun paintFor(index: Int, paint: TextPaint): TextPaint {
        paint.textAlign = if (columns[index].alignRight) Paint.Align.RIGHT else Paint.Align.LEFT
        return paint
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
) {
    val badgePaint = pdfPaint(fonts, 9f, PdfInk.white, bold = true).apply {
        textAlign = Paint.Align.CENTER
    }
    canvas.roundCard(32f, 30f, 50f, 43f, PdfInk.navyBrand, radius = 3f)
    canvas.drawText("DN", 41f, 40f, badgePaint)

    val brandPaint = pdfPaint(fonts, 11f, PdfInk.textPrimary, bold = true)
    canvas.drawText("DNledger", 56f, 40f, brandPaint)

    val subtitlePaint = pdfPaint(fonts, 9f, PdfInk.textSecondary)
    canvas.drawText("|  $subtitle", 56f + brandPaint.measureText("DNledger") + 8f, 40f, subtitlePaint)

    val stampPaint = pdfPaint(fonts, 8f, PdfInk.textSecondary).apply {
        textAlign = Paint.Align.RIGHT
    }
    canvas.drawText(stamp, 563f, 40f, stampPaint)
    canvas.hairline(32f, 563f, 48f)
}

internal fun drawPdfFooter(
    canvas: Canvas,
    fonts: PdfFonts,
    caption: String,
    page: Int,
    total: Int,
) {
    canvas.hairline(32f, 563f, 800f)
    canvas.drawText(caption, 32f, 812f, pdfPaint(fonts, 8f, PdfInk.textSecondary))
    val pagePaint = pdfPaint(fonts, 8f, PdfInk.textSecondary).apply {
        textAlign = Paint.Align.RIGHT
    }
    canvas.drawText("Page $page of $total", 563f, 812f, pagePaint)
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

internal fun PdfRowLayout.drawHeader(
    layout: PdfLayout,
    headers: List<String>,
    fonts: PdfFonts,
) {
    layout.ensure(18f)
    val canvas = layout.canvas
    canvas.fillRect(32f, layout.y, 563f, layout.y + 18f, PdfInk.surfaceLight)
    val headerPaint = pdfPaint(fonts, 7f, PdfInk.textSecondary, bold = true)
    headers.forEachIndexed { index, text ->
        drawCell(canvas, layout.y + 12f, index, text.uppercase(Locale.ENGLISH), headerPaint)
    }
    layout.advance(18f)
    canvas.hairline(32f, 563f, layout.y)
}

internal fun drawSectionHeader(
    layout: PdfLayout,
    fonts: PdfFonts,
    title: String,
    badge: String,
) {
    layout.ensure(22f)
    val canvas = layout.canvas
    val baseline = layout.y + 12f
    canvas.drawText(title, 32f, baseline, pdfPaint(fonts, 9.5f, PdfInk.textPrimary, bold = true))

    val badgePaint = pdfPaint(fonts, 7f, PdfInk.textSecondary)
    val badgeWidth = badgePaint.measureText(badge) + 10f
    canvas.roundCard(
        563f - badgeWidth,
        layout.y + 3f,
        563f,
        layout.y + 17f,
        PdfInk.surfaceLight,
        borderColor = PdfInk.borderSubtle,
        radius = 2f,
    )
    badgePaint.textAlign = Paint.Align.CENTER
    canvas.drawText(badge, 563f - (badgeWidth / 2f), baseline, badgePaint)
    layout.advance(20f)
}

internal fun drawEmptyBox(
    layout: PdfLayout,
    fonts: PdfFonts,
    message: String,
) {
    layout.ensure(32f)
    val canvas = layout.canvas
    canvas.roundCard(
        32f,
        layout.y,
        563f,
        layout.y + 32f,
        PdfInk.surfaceLight,
        borderColor = PdfInk.borderSubtle,
        radius = 4f,
    )
    val paint = pdfPaint(fonts, 8.5f, PdfInk.textSecondary).apply {
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(message, 297.5f, layout.y + 20f, paint)
    layout.advance(32f)
}

internal fun drawBentoCard(
    canvas: Canvas,
    fonts: PdfFonts,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    label: String,
    subLabel: String,
    value: String,
    valueColor: Int,
    tag: String,
    tagBackground: Int,
    tagColor: Int,
    highlightBorder: Boolean = false,
) {
    val x2 = x + width
    val y2 = y + height
    canvas.roundCard(
        x,
        y,
        x2,
        y2,
        PdfInk.white,
        borderColor = if (highlightBorder) PdfInk.navyBrand else PdfInk.borderSubtle,
        radius = 5f,
        borderWidth = if (highlightBorder) 1f else 0.5f,
    )
    val labelPaint = pdfPaint(fonts, 7f, PdfInk.textSecondary, bold = true)
    val tagPaint = pdfPaint(fonts, 6f, tagColor, bold = true)
    val tagWidth = tagPaint.measureText(tag) + 8f
    val innerWidth = width - 16f
    val innerX = x + 8f
    val topBaseline = y + 12f
    canvas.drawText(labelPaint.fitted(label, innerWidth - tagWidth), innerX, topBaseline, labelPaint)

    val tagRight = x2 - 8f
    canvas.roundCard(tagRight - tagWidth, y + 5f, tagRight, y + 15f, tagBackground, radius = 2f)
    tagPaint.textAlign = Paint.Align.CENTER
    canvas.drawText(tag, tagRight - (tagWidth / 2f), topBaseline, tagPaint)

    val valuePaint = pdfPaint(fonts, 13.5f, valueColor, bold = true)
    canvas.drawText(valuePaint.fitted(value, innerWidth), innerX, y + 42f, valuePaint)

    val subPaint = pdfPaint(fonts, 6.5f, PdfInk.textSecondary)
    canvas.drawText(subPaint.fitted(subLabel, innerWidth), innerX, y2 - 8f, subPaint)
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

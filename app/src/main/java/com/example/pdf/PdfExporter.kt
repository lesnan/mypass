package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.PasswordEntry
import com.example.model.PasswordUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)
    private const val FOOTER_Y = PAGE_HEIGHT - 26f
    private const val MAX_CONTENT_Y = PAGE_HEIGHT - 54f

    fun defaultFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        return "SandiKu_Cadangan_$stamp.pdf"
    }

    suspend fun writePdfToUri(
        context: Context,
        uri: Uri,
        entries: List<PasswordEntry>,
        accountLabel: String,
        maskPasswords: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                generatePdfDocument(entries, accountLabel, maskPasswords, stream)
            } ?: error("Tidak dapat membuka lokasi penyimpanan PDF.")
            entries.size
        }
    }

    suspend fun createShareablePdfUri(
        context: Context,
        entries: List<PasswordEntry>,
        accountLabel: String,
        maskPasswords: Boolean
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            // Remove older temp exports so cache stays clean
            exportDir.listFiles()?.forEach { it.delete() }
            val pdfFile = File(exportDir, defaultFileName())
            FileOutputStream(pdfFile).use { stream ->
                generatePdfDocument(entries, accountLabel, maskPasswords, stream)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
        }
    }

    private fun generatePdfDocument(
        entries: List<PasswordEntry>,
        accountLabel: String,
        maskPasswords: Boolean,
        outputStream: OutputStream
    ) {
        val document = PdfDocument()
        try {
            val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
            val exportDate = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale).format(Date())

            val headerBgPaint = Paint().apply { color = Color.parseColor("#0F172A") }
            val accentPaint = Paint().apply { color = Color.parseColor("#059669") }
            val warningBgPaint = Paint().apply { color = Color.parseColor("#FEF3C7") }
            val warningBorderPaint = Paint().apply {
                color = Color.parseColor("#F59E0B")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val cardBgPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
            val cardBorderPaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val badgeBgPaint = Paint().apply { color = Color.parseColor("#D1FAE5") }

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 10f
            }
            val warningTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#92400E")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val itemTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 12.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#065F46")
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val fieldLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val fieldValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 10.5f
            }
            val monoValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#064E3B")
                textSize = 10.5f
                typeface = Typeface.MONOSPACE
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 9f
            }

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas

            fun drawHeader(c: Canvas): Float {
                // Dark Navy Header Band
                c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, headerBgPaint)
                c.drawRect(0f, 88f, PAGE_WIDTH.toFloat(), 92f, accentPaint)

                c.drawText("SandiKu — Cadangan Brankas Kata Sandi", MARGIN_X, 34f, titlePaint)
                c.drawText("Akun: $accountLabel", MARGIN_X, 54f, subtitlePaint)
                c.drawText(
                    "Diekspor: $exportDate   •   Total: ${entries.size} akun",
                    MARGIN_X,
                    70f,
                    subtitlePaint
                )

                // Confidential Warning Banner
                val warnRect = RectF(MARGIN_X, 106f, PAGE_WIDTH - MARGIN_X, 132f)
                c.drawRoundRect(warnRect, 6f, 6f, warningBgPaint)
                c.drawRoundRect(warnRect, 6f, 6f, warningBorderPaint)
                c.drawText(
                    "DOKUMEN RAHASIA: Simpan file PDF ini di tempat aman dan jangan dibagikan sembarangan.",
                    MARGIN_X + 10f,
                    122f,
                    warningTextPaint
                )
                return 146f
            }

            fun drawFooter(c: Canvas, currentPage: Int) {
                c.drawText(
                    "SandiKu Password Manager • Halaman $currentPage",
                    MARGIN_X,
                    FOOTER_Y,
                    footerPaint
                )
            }

            var cursorY = drawHeader(canvas)

            entries.forEachIndexed { index, entry ->
                val displayPassword = if (maskPasswords) {
                    PasswordUtils.maskPassword(entry.password, partialVisible = true)
                } else {
                    entry.password
                }

                val textMaxWidth = (CONTENT_WIDTH - 96f).toInt().coerceAtLeast(180)
                val usernameLayout = buildStaticLayout(entry.username, fieldValuePaint, textMaxWidth)
                val passwordLayout = buildStaticLayout(displayPassword, monoValuePaint, textMaxWidth)
                val websiteClean = entry.website?.trim()?.takeIf { it.isNotEmpty() }
                val websiteLayout = websiteClean?.let { buildStaticLayout(it, fieldValuePaint, textMaxWidth) }
                val notesClean = entry.notes?.trim()?.takeIf { it.isNotEmpty() }
                val notesLayout = notesClean?.let { buildStaticLayout(it, fieldValuePaint, textMaxWidth) }

                val rowGap = 6f
                var cardHeight = 14f + 22f // top padding + title row
                cardHeight += maxOf(14f, usernameLayout.height.toFloat()) + rowGap
                cardHeight += maxOf(14f, passwordLayout.height.toFloat()) + rowGap
                if (websiteLayout != null) {
                    cardHeight += maxOf(14f, websiteLayout.height.toFloat()) + rowGap
                }
                if (notesLayout != null) {
                    cardHeight += maxOf(14f, notesLayout.height.toFloat()) + rowGap
                }
                cardHeight += 10f // bottom padding

                if (cursorY + cardHeight > MAX_CONTENT_Y) {
                    drawFooter(canvas, pageNumber)
                    document.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    page = document.startPage(pageInfo)
                    canvas = page.canvas

                    // Compact continuation header
                    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, headerBgPaint)
                    canvas.drawRect(0f, 41f, PAGE_WIDTH.toFloat(), 44f, accentPaint)
                    canvas.drawText("SandiKu — Lanjutan Daftar Kata Sandi", MARGIN_X, 27f, titlePaint.apply { textSize = 13f })
                    titlePaint.textSize = 18f
                    cursorY = 60f
                }

                val cardRect = RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + cardHeight)
                canvas.drawRoundRect(cardRect, 8f, 8f, cardBgPaint)
                canvas.drawRoundRect(cardRect, 8f, 8f, cardBorderPaint)

                val innerLeft = MARGIN_X + 12f
                val valueLeft = MARGIN_X + 86f
                var rowY = cursorY + 22f

                // Title & Category badge
                val favPrefix = if (entry.favorite) "★ " else ""
                val titleText = "${index + 1}. $favPrefix${entry.title}"
                canvas.drawText(
                    ellipsize(titleText, itemTitlePaint, CONTENT_WIDTH - 110f),
                    innerLeft,
                    rowY,
                    itemTitlePaint
                )

                val catText = entry.category
                val badgeWidth = badgeTextPaint.measureText(catText) + 16f
                val badgeRect = RectF(
                    PAGE_WIDTH - MARGIN_X - 12f - badgeWidth,
                    cursorY + 10f,
                    PAGE_WIDTH - MARGIN_X - 12f,
                    cursorY + 26f
                )
                canvas.drawRoundRect(badgeRect, 5f, 5f, badgeBgPaint)
                canvas.drawText(catText, badgeRect.left + 8f, badgeRect.bottom - 5f, badgeTextPaint)

                rowY += 14f

                // Username row
                canvas.drawText("Username", innerLeft, rowY + 10f, fieldLabelPaint)
                drawLayout(canvas, usernameLayout, valueLeft, rowY)
                rowY += maxOf(14f, usernameLayout.height.toFloat()) + rowGap

                // Password row
                canvas.drawText("Kata Sandi", innerLeft, rowY + 10f, fieldLabelPaint)
                drawLayout(canvas, passwordLayout, valueLeft, rowY)
                rowY += maxOf(14f, passwordLayout.height.toFloat()) + rowGap

                // Website row
                if (websiteLayout != null) {
                    canvas.drawText("Website", innerLeft, rowY + 10f, fieldLabelPaint)
                    drawLayout(canvas, websiteLayout, valueLeft, rowY)
                    rowY += maxOf(14f, websiteLayout.height.toFloat()) + rowGap
                }

                // Notes row
                if (notesLayout != null) {
                    canvas.drawText("Catatan", innerLeft, rowY + 10f, fieldLabelPaint)
                    drawLayout(canvas, notesLayout, valueLeft, rowY)
                }

                cursorY += cardHeight + 10f
            }

            drawFooter(canvas, pageNumber)
            document.finishPage(page)
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}

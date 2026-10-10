package com.noteforge.app.util

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*

object PdfExportUtil {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_LEFT = 45f
    private const val MARGIN_RIGHT = 550f
    private const val MARGIN_TOP = 50f
    private const val MARGIN_BOTTOM = 790f
    private const val CONTENT_WIDTH = MARGIN_RIGHT - MARGIN_LEFT

    suspend fun generatePdf(
        title: String,
        content: String,
        updatedAt: Long,
        outputStream: OutputStream
    ) = withContext(Dispatchers.IO) {
        val document = PdfDocument()

        val titlePaint = Paint().apply {
            color = Color.rgb(15, 23, 42) // Slate-900
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        val metaPaint = Paint().apply {
            color = Color.rgb(100, 116, 139) // Slate-500
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.rgb(226, 232, 240) // Slate-200
            strokeWidth = 1f
            isAntiAlias = true
        }

        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 41, 59) // Slate-800
            textSize = 10.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            isAntiAlias = true
        }

        val footerPaint = Paint().apply {
            color = Color.rgb(148, 163, 184) // Slate-400
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }

        val lineHeight = bodyPaint.fontSpacing + 3.5f

        // Split text into display lines that fit inside CONTENT_WIDTH
        val rawLines = content.split("\n")
        val wrappedLines = mutableListOf<String>()

        for (raw in rawLines) {
            if (raw.isEmpty()) {
                wrappedLines.add("")
                continue
            }
            var start = 0
            while (start < raw.length) {
                val count = bodyPaint.breakText(raw, start, raw.length, true, CONTENT_WIDTH, null)
                wrappedLines.add(raw.substring(start, start + count))
                start += count
            }
        }

        var lineIndex = 0
        var pageNumber = 1

        while (lineIndex < wrappedLines.size || pageNumber == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            var y = MARGIN_TOP

            // Header only on first page
            if (pageNumber == 1) {
                // Document Title
                canvas.drawText(title.ifBlank { "Senza Titolo" }, MARGIN_LEFT, y + 14f, titlePaint)
                y += 28f

                // Meta line
                val dateStr = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.getDefault()).format(Date(updatedAt))
                val wordsCount = content.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                val metaText = "Generato con NoteForge | Ultima modifica: $dateStr | $wordsCount parole"
                canvas.drawText(metaText, MARGIN_LEFT, y + 8f, metaPaint)
                y += 18f

                // Hairline divider
                canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
                y += 20f
            }

            // Draw body lines until bottom margin
            while (lineIndex < wrappedLines.size && (y + lineHeight) < (MARGIN_BOTTOM - 25f)) {
                y += lineHeight
                val lineText = wrappedLines[lineIndex]
                canvas.drawText(lineText, MARGIN_LEFT, y, bodyPaint)
                lineIndex++
            }

            // Draw page footer
            val footerText = "Pagina $pageNumber"
            val footerWidth = footerPaint.measureText(footerText)
            canvas.drawText(footerText, (PAGE_WIDTH - footerWidth) / 2f, MARGIN_BOTTOM, footerPaint)

            document.finishPage(page)
            pageNumber++

            if (lineIndex >= wrappedLines.size) break
        }

        document.writeTo(outputStream)
        document.close()
    }
}

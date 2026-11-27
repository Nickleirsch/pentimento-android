package com.nickleirsch.pentimento.export

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.nickleirsch.pentimento.data.CutLine
import com.nickleirsch.pentimento.data.Poem
import com.nickleirsch.pentimento.data.Version
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Nothing here is locked in. Every export is either the poem as the poet would type it,
 * or the poem plus the whole trail behind it.
 */
object Exporter {

    enum class Format(val label: String, val mimeType: String, val extension: String) {
        TXT("Plain text", "text/plain", "txt"),
        MARKDOWN("Markdown", "text/markdown", "md"),
        PDF("PDF", "application/pdf", "pdf"),
        HISTORY("Markdown + full history", "text/markdown", "md"),
    }

    fun fileName(poem: Poem, format: Format): String {
        val stem = poem.title.ifBlank { "untitled" }
            .lowercase(Locale.getDefault())
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "untitled" }
        val suffix = if (format == Format.HISTORY) "-with-history" else ""
        return "$stem$suffix.${format.extension}"
    }

    fun asPlainText(poem: Poem): String = buildString {
        if (poem.title.isNotBlank()) {
            appendLine(poem.title)
            appendLine()
        }
        append(poem.text)
        if (!poem.text.endsWith("\n")) appendLine()
    }

    /**
     * Markdown collapses single newlines, which would run a poem's lines together. Two
     * trailing spaces is the escape hatch that keeps the lineation intact.
     */
    fun asMarkdown(poem: Poem): String = buildString {
        if (poem.title.isNotBlank()) {
            appendLine("# ${poem.title}")
            appendLine()
        }
        poem.text.lines().forEach { line ->
            if (line.isBlank()) appendLine() else appendLine("$line  ")
        }
    }

    fun asHistoryMarkdown(poem: Poem, versions: List<Version>, cutLines: List<CutLine>): String = buildString {
        appendLine("# ${poem.title.ifBlank { "Untitled" }}")
        appendLine()
        appendLine("## Current draft")
        appendLine()
        poem.text.lines().forEach { if (it.isBlank()) appendLine() else appendLine("$it  ") }
        appendLine()

        if (versions.isNotEmpty()) {
            appendLine("## History")
            appendLine()
            versions.sortedByDescending { it.createdAt }.forEach { version ->
                val heading = version.name ?: "Draft"
                appendLine("### $heading: ${stamp(version.createdAt)}")
                version.note?.takeIf { it.isNotBlank() }?.let {
                    appendLine()
                    appendLine("> $it")
                }
                appendLine()
                version.text.lines().forEach { if (it.isBlank()) appendLine() else appendLine("$it  ") }
                appendLine()
            }
        }

        if (cutLines.isNotEmpty()) {
            appendLine("## Cut lines")
            appendLine()
            cutLines.sortedByDescending { it.cutAt }.forEach {
                appendLine("- ${it.text}  <!-- cut ${stamp(it.cutAt)} -->")
            }
            appendLine()
        }
    }

    /** A4 at 72dpi, serif, generous margins, which is the shape of a manuscript page. */
    fun writePdf(out: OutputStream, poem: Poem) {
        val document = PdfDocument()
        val body = Paint().apply {
            typeface = Typeface.SERIF
            textSize = 12f
            isAntiAlias = true
        }
        val heading = Paint().apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 17f
            isAntiAlias = true
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN_TOP.toFloat()

        if (poem.title.isNotBlank()) {
            canvas.drawText(poem.title, MARGIN_LEFT.toFloat(), y, heading)
            y += HEADING_HEIGHT
        }

        for (line in poem.text.lines()) {
            if (y > PAGE_H - MARGIN_BOTTOM) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                canvas = page.canvas
                y = MARGIN_TOP.toFloat()
            }
            for (segment in wrap(line, body, PAGE_W - MARGIN_LEFT - MARGIN_RIGHT)) {
                canvas.drawText(segment, MARGIN_LEFT.toFloat(), y, body)
                y += LINE_HEIGHT
            }
            if (line.isBlank()) y += LINE_HEIGHT * 0.5f
        }

        document.finishPage(page)
        document.writeTo(out)
        document.close()
    }

    /** Long lines wrap with a hanging indent, the way verse is set. */
    private fun wrap(line: String, paint: Paint, maxWidth: Int): List<String> {
        if (line.isBlank()) return listOf("")
        if (paint.measureText(line) <= maxWidth) return listOf(line)
        val out = mutableListOf<String>()
        var current = StringBuilder()
        val indent = "    "
        for (word in line.split(" ")) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            val prefix = if (out.isEmpty()) "" else indent
            if (paint.measureText(prefix + candidate) > maxWidth && current.isNotEmpty()) {
                out += (if (out.isEmpty()) "" else indent) + current
                current = StringBuilder(word)
            } else {
                current = StringBuilder(candidate)
            }
        }
        if (current.isNotEmpty()) out += (if (out.isEmpty()) "" else indent) + current
        return out
    }

    private fun stamp(millis: Long): String =
        SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(millis))

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN_LEFT = 72
    private const val MARGIN_RIGHT = 64
    private const val MARGIN_TOP = 84
    private const val MARGIN_BOTTOM = 72
    private const val LINE_HEIGHT = 18f
    private const val HEADING_HEIGHT = 34f
}

package com.noteflow.app.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.ToolType
import java.io.File
import java.io.FileOutputStream

object PdfImportExport {

    fun copyImportToInternalStorage(context: Context, sourceUri: Uri, prefix: String = "import"): File? {
        return runCatching {
            val dir = File(context.filesDir, "documents").apply { mkdirs() }
            val ext = context.contentResolver.getType(sourceUri)?.substringAfterLast('/') ?: "bin"
            val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            dest
        }.getOrNull()
    }

    fun getPdfPageCount(file: File): Int {
        if (!file.exists()) return 0
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    fun renderPdfPageBitmap(uriString: String, pageIndex: Int, widthPx: Int = 1080): Bitmap? {
        val file = File(uriString)
        if (!file.exists()) return null
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1)
                        val heightPx = (widthPx * ratio).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    /**
     * Exports the full NoteDocument (all canvas pages, strokes, text blocks, and markdown summary)
     * into a clean, watermark-free PDF file and returns a shareable FileProvider Uri.
     */
    fun exportNoteToPdf(context: Context, note: NoteDocument): Uri? {
        return runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = note.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "note" }
            val outFile = File(exportsDir, "${safeName}.pdf")

            val pdf = PdfDocument()
            val pageW = 1080
            val pageH = 1528

            note.pages.forEachIndexed { idx, notePage ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas

                drawBackgroundTemplate(canvas, notePage.template, pageW, pageH)

                if (notePage.pdfSourceUri != null && notePage.pdfPageIndex != null) {
                    renderPdfPageBitmap(notePage.pdfSourceUri, notePage.pdfPageIndex, pageW)?.let { bmp ->
                        canvas.drawBitmap(bmp, 0f, 0f, null)
                        bmp.recycle()
                    }
                }

                // Draw strokes belonging to this page
                note.strokes.filter { it.pageIndex == notePage.index }.forEach { stroke ->
                    if (stroke.points.isNotEmpty()) {
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = stroke.colorArgb.toInt()
                            alpha = (stroke.alpha * 255).toInt().coerceIn(20, 255)
                            strokeWidth = stroke.strokeWidth
                            style = Paint.Style.STROKE
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        }
                        if (stroke.points.size == 1) {
                            canvas.drawPoint(stroke.points[0].x, stroke.points[0].y, paint)
                        } else {
                            val path = Path().apply {
                                moveTo(stroke.points[0].x, stroke.points[0].y)
                                for (i in 1 until stroke.points.size) {
                                    lineTo(stroke.points[i].x, stroke.points[i].y)
                                }
                            }
                            canvas.drawPath(path, paint)
                        }
                    }
                }

                // Draw text blocks
                note.textBlocks.filter { it.pageIndex == notePage.index }.forEach { block ->
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = block.colorArgb.toInt()
                        textSize = block.fontSizeSp * 2f
                    }
                    block.text.lines().forEachIndexed { lineIdx, line ->
                        canvas.drawText(line, block.x, block.y + lineIdx * textPaint.textSize * 1.3f, textPaint)
                    }
                }

                pdf.finishPage(page)
            }

            // Append typed Markdown notes page if non-empty
            if (note.markdownBody.isNotBlank()) {
                val mdInfo = PdfDocument.PageInfo.Builder(pageW, pageH, note.pages.size + 1).create()
                val mdPage = pdf.startPage(mdInfo)
                val canvas = mdPage.canvas
                canvas.drawColor(Color.WHITE)
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 42f
                    isFakeBoldText = true
                }
                val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#334155")
                    textSize = 26f
                }
                canvas.drawText(note.title, 72f, 96f, titlePaint)
                var y = 160f
                for (line in note.markdownBody.lines()) {
                    if (y > pageH - 80f) break
                    canvas.drawText(line, 72f, y, bodyPaint)
                    y += 38f
                }
                pdf.finishPage(mdPage)
            }

            FileOutputStream(outFile).use { pdf.writeTo(it) }
            pdf.close()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    fun exportNoteToMarkdown(context: Context, note: NoteDocument): Uri? {
        return runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = note.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "note" }
            val outFile = File(exportsDir, "${safeName}.md")
            val content = buildString {
                appendLine("# ${note.title}")
                appendLine()
                if (note.markdownBody.isNotBlank()) {
                    appendLine(note.markdownBody)
                    appendLine()
                }
                if (note.aiSummary.isNotBlank()) {
                    appendLine("---")
                    appendLine(note.aiSummary)
                }
            }
            outFile.writeText(content)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    fun shareExportUri(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export $title"))
    }

    private fun drawBackgroundTemplate(canvas: Canvas, template: PaperTemplate, w: Int, h: Int) {
        canvas.drawColor(Color.WHITE)
        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 2f
        }
        when (template) {
            PaperTemplate.BLANK -> Unit
            PaperTemplate.RULED -> {
                var y = 120f
                while (y < h - 60f) {
                    canvas.drawLine(48f, y, w - 48f, y, guidePaint)
                    y += 64f
                }
            }
            PaperTemplate.GRID -> {
                var x = 48f
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), guidePaint)
                    x += 48f
                }
                var y = 48f
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, guidePaint)
                    y += 48f
                }
            }
            PaperTemplate.DOTTED -> {
                var x = 48f
                while (x < w) {
                    var y = 48f
                    while (y < h) {
                        canvas.drawCircle(x, y, 2.5f, guidePaint)
                        y += 48f
                    }
                    x += 48f
                }
            }
            PaperTemplate.CORNELL -> {
                val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    strokeWidth = 3f
                }
                canvas.drawLine(280f, 120f, 280f, h - 220f, accent)
                canvas.drawLine(48f, h - 220f, w - 48f, h - 220f, accent)
                var y = 140f
                while (y < h - 220f) {
                    canvas.drawLine(48f, y, w - 48f, y, guidePaint)
                    y += 64f
                }
            }
            PaperTemplate.MUSIC_STAFF -> {
                var groupY = 140f
                while (groupY < h - 160f) {
                    for (line in 0 until 5) {
                        val y = groupY + line * 18f
                        canvas.drawLine(64f, y, w - 64f, y, guidePaint)
                    }
                    groupY += 160f
                }
            }
        }
    }
}

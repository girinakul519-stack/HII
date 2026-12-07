package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ReportExportPayload(
    val fileBaseName: String,
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

object ReportExporter {

    fun exportPdfAndShare(context: Context, payload: ReportExportPayload): Result<Uri> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "${payload.fileBaseName}.pdf")

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2

        val headerPaint = Paint().apply {
            color = Color.parseColor("#D91E2A")
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#FFE4E6")
            textSize = 11f
        }
        val tableHeaderBg = Paint().apply {
            color = Color.parseColor("#FEE2E2")
            style = Paint.Style.FILL
        }
        val tableHeaderText = Paint().apply {
            color = Color.parseColor("#8E001A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowTextPaint = Paint().apply {
            color = Color.parseColor("#1A1C1E")
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E5D5D7")
            strokeWidth = 1f
        }

        val colCount = payload.headers.size.coerceAtLeast(1)
        val colWidth = contentWidth / colCount

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        fun drawHeader() {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerPaint)
            canvas.drawText("NAKUL • RP BOY ADMIN (${payload.title})", margin, 34f, titlePaint)
            canvas.drawText(payload.subtitle, margin, 56f, subtitlePaint)

            val thTop = 90f
            canvas.drawRect(margin, thTop, pageWidth - margin, thTop + 24f, tableHeaderBg)
            payload.headers.forEachIndexed { idx, header ->
                canvas.drawText(header.take(18), margin + idx * colWidth + 4f, thTop + 16f, tableHeaderText)
            }
        }

        drawHeader()
        var y = 132f
        payload.rows.forEach { row ->
            if (y > pageHeight - 40f) {
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                drawHeader()
                y = 132f
            }
            row.forEachIndexed { idx, cell ->
                canvas.drawText(cell.take(22), margin + idx * colWidth + 4f, y, rowTextPaint)
            }
            canvas.drawLine(margin, y + 6f, pageWidth - margin, y + 6f, linePaint)
            y += 22f
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            outFile
        )
        shareFileUri(context, uri, "application/pdf", payload.title)
        uri
    }

    /**
     * Generates a genuine OOXML .xlsx Excel workbook using pure ZipOutputStream XML.
     */
    fun exportExcelAndShare(context: Context, payload: ReportExportPayload): Result<Uri> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "${payload.fileBaseName}.xlsx")

        val allRows = buildList {
            add(listOf("NAKUL Airtel Distributor Office - ${payload.title}"))
            add(listOf(payload.subtitle))
            add(emptyList())
            add(payload.headers)
            addAll(payload.rows)
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.writeEntry("[Content_Types].xml", CONTENT_TYPES_XML)
            zip.writeEntry("_rels/.rels", ROOT_RELS_XML)
            zip.writeEntry("xl/workbook.xml", WORKBOOK_XML)
            zip.writeEntry("xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            zip.writeEntry("xl/styles.xml", STYLES_XML)
            zip.writeEntry("xl/worksheets/sheet1.xml", buildSheetXml(allRows))
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            outFile
        )
        shareFileUri(
            context,
            uri,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            payload.title
        )
        uri
    }

    private fun shareFileUri(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "NAKUL RP Boy Admin - $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun colRef(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun buildSheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            sb.append("""<row r="$rNum">""")
            row.forEachIndexed { cIdx, value ->
                val cellRef = "${colRef(cIdx)}$rNum"
                val styleAttr = if (rIdx == 0 || rIdx == 3) """ s="1"""" else ""
                sb.append("""<c r="$cellRef" t="inlineStr"$styleAttr><is><t>${escapeXml(value)}</t></is></c>""")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="RP Boy Report" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF8E001A"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="1" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
}

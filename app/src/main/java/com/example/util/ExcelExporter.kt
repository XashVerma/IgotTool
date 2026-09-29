package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.LearnerStat
import com.example.model.MatrixOfficerRow
import com.example.model.TrainingRecord
import java.io.*
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelExporter {

    private const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    private const val MIME_CSV = "text/csv"
    private const val MIME_PDF = "application/pdf"

    /**
     * Exports Standard Table records directly to a genuine OpenXML (.xlsx) file.
     */
    fun exportStandardTableToXlsx(
        context: Context,
        fileName: String = "IgotTool_Standard_Records.xlsx",
        records: List<TrainingRecord>,
        selectedColumns: Set<String> = emptySet()
    ): String {
        val finalFileName = if (fileName.endsWith(".xlsx", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.xlsx"
        val tempFile = File(context.cacheDir, finalFileName)

        try {
            FileOutputStream(tempFile).use { fos ->
                writeStandardRecordsXlsx(fos, records, selectedColumns)
            }
            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_XLSX)
        } catch (e: Exception) {
            return exportStandardTableToCsv(context, "${finalFileName.substringBeforeLast('.')}.csv", records, selectedColumns)
        }
    }

    /**
     * Exports Completion Matrix directly to a genuine OpenXML (.xlsx) file.
     */
    fun exportMatrixToXlsx(
        context: Context,
        fileName: String = "IgotTool_Completion_Matrix.xlsx",
        rows: List<MatrixOfficerRow>,
        courses: List<String>,
        selectedBaseCols: Set<String> = emptySet()
    ): String {
        val finalFileName = if (fileName.endsWith(".xlsx", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.xlsx"
        val tempFile = File(context.cacheDir, finalFileName)

        try {
            FileOutputStream(tempFile).use { fos ->
                writeMatrixXlsx(fos, rows, courses, selectedBaseCols)
            }
            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_XLSX)
        } catch (e: Exception) {
            return exportMatrixToCsv(context, "${finalFileName.substringBeforeLast('.')}.csv", rows, courses)
        }
    }

    /**
     * Exports Top Active Officers to a genuine OpenXML (.xlsx) file.
     */
    fun exportTopLearnersToXlsx(
        context: Context,
        fileName: String = "IgotTool_Top_Active_Officers.xlsx",
        learners: List<LearnerStat>,
        limit: Int = 50
    ): String {
        val finalFileName = if (fileName.endsWith(".xlsx", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.xlsx"
        val tempFile = File(context.cacheDir, finalFileName)

        val targetList = if (limit > 0) learners.take(limit) else learners

        try {
            FileOutputStream(tempFile).use { fos ->
                writeTopLearnersXlsx(fos, targetList)
            }
            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_XLSX)
        } catch (e: Exception) {
            return "Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    /**
     * Exports Top Active Officers to a visual Infographic PDF document.
     */
    fun exportTopLearnersToPdf(
        context: Context,
        fileName: String = "IgotTool_Top_Active_Officers_Infographic.pdf",
        learners: List<LearnerStat>,
        limit: Int = 50
    ): String {
        val finalFileName = if (fileName.endsWith(".pdf", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.pdf"
        val tempFile = File(context.cacheDir, finalFileName)
        val targetList = if (limit > 0) learners.take(limit) else learners

        try {
            val pdfDoc = android.graphics.pdf.PdfDocument()
            val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
            var page = pdfDoc.startPage(pageInfo)
            var canvas = page.canvas

            val headerBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(8, 47, 73) } // GovNavy900
            val accentPaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(217, 119, 6) } // Gold/Amber
            val titlePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 15f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val subPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(186, 230, 253) // GovSky200
                textSize = 9.5f
                isAntiAlias = true
            }
            val textPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(30, 41, 59)
                textSize = 9.5f
                isAntiAlias = true
            }
            val boldPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(15, 23, 42)
                textSize = 9.5f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val linePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }
            val graySub = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(100, 116, 139)
                textSize = 8.5f
                isAntiAlias = true
            }

            // Top Header Banner
            canvas.drawRect(0f, 0f, 595f, 65f, headerBg)
            canvas.drawRect(0f, 65f, 595f, 68f, accentPaint)
            canvas.drawText("iGOT Karmayogi • Top Active Learners Honor Roll", 30f, 32f, titlePaint)
            val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            val dateStr = sdf.format(Date())
            canvas.drawText("Uttar Pradesh Police Training Analytics • Top ${targetList.size} Officers • As of $dateStr", 30f, 48f, subPaint)

            var y = 84f

            // Top 3 Podium Cards (if available)
            if (targetList.size >= 3) {
                val cardWidth = 168f
                val cardHeight = 72f
                val gap = 12f
                val startX = 30f

                val top3 = targetList.take(3)
                val ranks = listOf("Rank 1 • GOLD MEDAL", "Rank 2 • SILVER MEDAL", "Rank 3 • BRONZE MEDAL")
                val bgColors = listOf(
                    android.graphics.Color.rgb(254, 243, 199), // Amber100
                    android.graphics.Color.rgb(241, 245, 249), // Slate100
                    android.graphics.Color.rgb(255, 237, 213)  // Orange100
                )
                val borderColors = listOf(
                    android.graphics.Color.rgb(217, 119, 6),   // Amber600
                    android.graphics.Color.rgb(148, 163, 184), // Slate400
                    android.graphics.Color.rgb(234, 88, 12)    // Orange600
                )
                val rankTextColors = listOf(
                    android.graphics.Color.rgb(180, 83, 9),
                    android.graphics.Color.rgb(71, 85, 105),
                    android.graphics.Color.rgb(194, 65, 12)
                )

                for (idx in 0 until 3) {
                    val l = top3[idx]
                    val x = startX + idx * (cardWidth + gap)
                    val cardBg = android.graphics.Paint().apply { color = bgColors[idx] }
                    val cardBorder = android.graphics.Paint().apply {
                        color = borderColors[idx]
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 1.5f
                    }

                    canvas.drawRoundRect(x, y, x + cardWidth, y + cardHeight, 6f, 6f, cardBg)
                    canvas.drawRoundRect(x, y, x + cardWidth, y + cardHeight, 6f, 6f, cardBorder)

                    val rankPaint = android.graphics.Paint().apply {
                        color = rankTextColors[idx]
                        textSize = 8f
                        isFakeBoldText = true
                        isAntiAlias = true
                    }
                    canvas.drawText(ranks[idx], x + 8f, y + 15f, rankPaint)

                    val namePaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.rgb(15, 23, 42)
                        textSize = 10f
                        isFakeBoldText = true
                        isAntiAlias = true
                    }
                    val truncName = if (l.name.length > 20) l.name.take(18) + "..." else l.name
                    canvas.drawText(truncName, x + 8f, y + 30f, namePaint)

                    val metaPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.rgb(100, 116, 139)
                        textSize = 8.5f
                        isAntiAlias = true
                    }
                    val desigText = if (l.designation.length > 22) l.designation.take(20) + "..." else l.designation
                    canvas.drawText(desigText, x + 8f, y + 44f, metaPaint)

                    val badgePaint = android.graphics.Paint().apply {
                        color = rankTextColors[idx]
                        textSize = 10f
                        isFakeBoldText = true
                        isAntiAlias = true
                    }
                    canvas.drawText("${l.completedCount} Courses Completed", x + 8f, y + 61f, badgePaint)
                }

                y += cardHeight + 16f
            }

            fun drawTableHeader(c: android.graphics.Canvas, curY: Float) {
                val thBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(241, 245, 249) }
                c.drawRect(30f, curY, 565f, curY + 20f, thBg)
                c.drawLine(30f, curY, 565f, curY, linePaint)
                c.drawLine(30f, curY + 20f, 565f, curY + 20f, linePaint)

                c.drawText("RANK", 36f, curY + 14f, boldPaint.apply { textSize = 8.5f })
                c.drawText("OFFICER NAME", 80f, curY + 14f, boldPaint)
                c.drawText("DESIGNATION", 270f, curY + 14f, boldPaint)
                c.drawText("COMPLETED COURSES", 450f, curY + 14f, boldPaint)
            }

            drawTableHeader(canvas, y)
            y += 22f

            var pageNum = 1
            for (i in targetList.indices) {
                if (y > 785f) {
                    canvas.drawText("Page $pageNum • iGOT Karmayogi UP Police Learning Analytics • Confidential", 30f, 820f, graySub)
                    pdfDoc.finishPage(page)

                    pageNum++
                    val nextPageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                    page = pdfDoc.startPage(nextPageInfo)
                    canvas = page.canvas

                    canvas.drawRect(0f, 0f, 595f, 38f, headerBg)
                    canvas.drawText("iGOT Karmayogi • Top Active Learners Honor Roll (Page $pageNum)", 30f, 24f, titlePaint.apply { textSize = 11.5f })
                    y = 50f
                    drawTableHeader(canvas, y)
                    y += 22f
                }

                val l = targetList[i]
                val rank = i + 1

                if (i % 2 == 1) {
                    val altBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(248, 250, 252) }
                    canvas.drawRect(30f, y, 565f, y + 19f, altBg)
                }

                val rankColor = when (rank) {
                    1 -> android.graphics.Color.rgb(217, 119, 6)
                    2 -> android.graphics.Color.rgb(100, 116, 139)
                    3 -> android.graphics.Color.rgb(194, 65, 12)
                    else -> android.graphics.Color.rgb(30, 41, 59)
                }
                canvas.drawText("#$rank", 36f, y + 13f, boldPaint.apply { color = rankColor; textSize = 9f })

                val oName = if (l.name.length > 28) l.name.take(26) + "..." else l.name
                canvas.drawText(oName, 80f, y + 13f, boldPaint.apply { color = android.graphics.Color.rgb(15, 23, 42); textSize = 9f })

                val desig = if (l.designation.length > 28) l.designation.take(26) + "..." else l.designation
                canvas.drawText(desig, 270f, y + 13f, textPaint.apply { textSize = 8.5f })

                val countText = "${l.completedCount} Completed"
                canvas.drawText(countText, 460f, y + 13f, boldPaint.apply { color = android.graphics.Color.rgb(5, 150, 105); textSize = 9f })

                y += 19f
                canvas.drawLine(30f, y, 565f, y, linePaint)
            }

            canvas.drawText("Page $pageNum • iGOT Karmayogi UP Police Learning Analytics • Generated via IgotTool", 30f, 820f, graySub)
            pdfDoc.finishPage(page)

            FileOutputStream(tempFile).use { fos ->
                pdfDoc.writeTo(fos)
            }
            pdfDoc.close()

            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_PDF)
        } catch (e: Exception) {
            return "PDF Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    /**
     * Exports Standard Table records to universally compatible UTF-8 BOM CSV.
     */
    fun exportStandardTableToCsv(
        context: Context,
        fileName: String = "IgotTool_Standard_Records.csv",
        records: List<TrainingRecord>,
        selectedColumns: Set<String> = emptySet()
    ): String {
        val finalFileName = if (fileName.endsWith(".csv", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.csv"
        val tempFile = File(context.cacheDir, finalFileName)

        try {
            tempFile.bufferedWriter(StandardCharsets.UTF_8, 32768).use { writer ->
                writer.write("\uFEFF")
                writeStandardRecordsCsv(writer, records, selectedColumns)
            }
            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_CSV)
        } catch (e: Exception) {
            return "Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    /**
     * Exports Completion Matrix to universally compatible UTF-8 BOM CSV.
     */
    fun exportMatrixToCsv(
        context: Context,
        fileName: String = "IgotTool_Completion_Matrix.csv",
        rows: List<MatrixOfficerRow>,
        courses: List<String>
    ): String {
        val finalFileName = if (fileName.endsWith(".csv", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.csv"
        val tempFile = File(context.cacheDir, finalFileName)

        try {
            tempFile.bufferedWriter(StandardCharsets.UTF_8, 32768).use { writer ->
                writer.write("\uFEFF")
                writeMatrixCsv(writer, rows, courses)
            }
            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_CSV)
        } catch (e: Exception) {
            return "Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    private fun exportFileAndPrompt(
        context: Context,
        fileName: String,
        sourceFile: File,
        mimeType: String
    ): String {
        var savedPublicly = false
        val savedPath = "Downloads/$fileName"

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        sourceFile.inputStream().use { it.copyTo(os) }
                    }
                    savedPublicly = true
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val targetFile = File(downloadsDir, fileName)
                sourceFile.copyTo(targetFile, overwrite = true)
                savedPublicly = true
            }
        } catch (_: Exception) {}

        // Launch Intent via FileProvider for direct viewing in Excel / Sheets
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                sourceFile
            )

            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooser = Intent.createChooser(openIntent, "Open with Spreadsheet ($fileName)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {}

        return if (savedPublicly) "✅ Downloaded: $fileName ($savedPath)" else "✅ Exported: $fileName"
    }

    // =========================================================================
    // OpenXML (.xlsx) Builder Implementation
    // =========================================================================

    private fun writeStandardRecordsXlsx(
        outStream: OutputStream,
        records: List<TrainingRecord>,
        selectedColumns: Set<String>
    ) {
        val cols = if (selectedColumns.isEmpty()) {
            setOf("name", "desig", "posting", "pno", "phone", "course", "progress", "status", "comp_date")
        } else selectedColumns

        val headers = mutableListOf<String>()
        headers.add("#")
        if (cols.contains("name")) headers.add("Officer Name")
        if (cols.contains("desig")) headers.add("Designation")
        if (cols.contains("posting")) headers.add("Place of Posting")
        if (cols.contains("pno")) headers.add("PNO / Employee ID")
        if (cols.contains("phone")) headers.add("Mobile Number")
        if (cols.contains("email")) headers.add("Email Address")
        if (cols.contains("course")) headers.add("Course Name")
        if (cols.contains("progress")) headers.add("Progress %")
        if (cols.contains("status")) headers.add("Status")
        if (cols.contains("comp_date")) headers.add("Completed On")
        if (cols.contains("enr_date")) headers.add("Enrolled On")
        if (cols.contains("batch")) headers.add("Batch Name")
        if (cols.contains("cert_gen")) headers.add("Certificate Issued")
        if (cols.contains("cert_id")) headers.add("Certificate ID")

        ZipOutputStream(BufferedOutputStream(outStream, 65536)).use { zip ->
            writeStaticXlsxParts(zip)

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = OutputStreamWriter(zip, StandardCharsets.UTF_8)
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            writer.write("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n")
            writer.write("  <sheetViews><sheetView tabSelected=\"1\" workbookViewId=\"0\"/></sheetViews>\n")
            writer.write("  <sheetFormatPr defaultRowHeight=\"18\"/>\n")
            writer.write("  <cols>\n")
            writer.write("    <col min=\"1\" max=\"1\" width=\"6\" customWidth=\"1\"/>\n")
            writer.write("    <col min=\"2\" max=\"${headers.size.coerceAtLeast(2)}\" width=\"22\" customWidth=\"1\"/>\n")
            writer.write("  </cols>\n")
            writer.write("  <sheetData>\n")

            // Header row with dark bold black font (style 1)
            writer.write("    <row r=\"1\" ht=\"24\" customHeight=\"1\">\n")
            for (cIdx in 0 until headers.size) {
                val colRef = getColumnLetter(cIdx) + "1"
                writer.write("      <c r=\"$colRef\" t=\"inlineStr\" s=\"1\"><is><t>")
                writer.write(escapeXml(headers[cIdx]))
                writer.write("</t></is></c>\n")
            }
            writer.write("    </row>\n")

            // Data rows
            var rowNum = 2
            for (record in records) {
                writer.write("    <row r=\"$rowNum\">\n")
                var colIdx = 0

                fun writeCell(value: String, styleId: Int = 0) {
                    val colRef = getColumnLetter(colIdx) + rowNum
                    val sAttr = if (styleId > 0) " s=\"$styleId\"" else ""
                    writer.write("      <c r=\"$colRef\" t=\"inlineStr\"$sAttr><is><t>")
                    writer.write(escapeXml(value))
                    writer.write("</t></is></c>\n")
                    colIdx++
                }

                writeCell((rowNum - 1).toString())
                if (cols.contains("name")) writeCell(record.fullName)
                if (cols.contains("desig")) writeCell(record.designation)
                if (cols.contains("posting")) writeCell(record.posting)
                if (cols.contains("pno")) writeCell(record.pno)
                if (cols.contains("phone")) writeCell(record.phone)
                if (cols.contains("email")) writeCell(record.email)
                if (cols.contains("course")) writeCell(record.courseName)
                if (cols.contains("progress")) writeCell("${record.progressPct.toInt()}%")
                if (cols.contains("status")) {
                    val st = record.status.lowercase().trim()
                    val sId = when {
                        st == "completed" -> 2
                        st == "in-progress" || st == "in progress" -> 3
                        else -> 4
                    }
                    writeCell(record.status, sId)
                }
                if (cols.contains("comp_date")) writeCell(record.completedOn)
                if (cols.contains("enr_date")) writeCell(record.enrolledOn)
                if (cols.contains("batch")) writeCell(record.batchName)
                if (cols.contains("cert_gen")) writeCell(record.certificateGenerated)
                if (cols.contains("cert_id")) writeCell(record.certificateId)

                writer.write("    </row>\n")
                rowNum++
            }

            writer.write("  </sheetData>\n")
            writer.write("</worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

    private fun writeMatrixXlsx(
        outStream: OutputStream,
        rows: List<MatrixOfficerRow>,
        courses: List<String>,
        selectedBaseCols: Set<String> = emptySet()
    ) {
        val baseCols = if (selectedBaseCols.isEmpty()) {
            setOf("name", "desig", "pno", "posting", "email", "phone", "score", "ratio")
        } else selectedBaseCols

        val headers = mutableListOf<String>()
        headers.add("#")
        if (baseCols.contains("name")) headers.add("Officer Name")
        if (baseCols.contains("desig")) headers.add("Designation")
        if (baseCols.contains("pno")) headers.add("PNO")
        if (baseCols.contains("posting")) headers.add("Place of Posting")
        if (baseCols.contains("email")) headers.add("Email ID")
        if (baseCols.contains("phone")) headers.add("Mobile No.")
        headers.addAll(courses)
        if (baseCols.contains("score")) headers.add("Score (Completed / Total)")
        if (baseCols.contains("ratio")) headers.add("Completion Ratio")

        ZipOutputStream(BufferedOutputStream(outStream, 65536)).use { zip ->
            writeStaticXlsxParts(zip)

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = OutputStreamWriter(zip, StandardCharsets.UTF_8)
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            writer.write("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n")
            writer.write("  <sheetViews><sheetView tabSelected=\"1\" workbookViewId=\"0\"/></sheetViews>\n")
            writer.write("  <sheetFormatPr defaultRowHeight=\"18\"/>\n")
            writer.write("  <cols>\n")
            writer.write("    <col min=\"1\" max=\"1\" width=\"6\" customWidth=\"1\"/>\n")
            writer.write("    <col min=\"2\" max=\"${headers.size.coerceAtLeast(2)}\" width=\"22\" customWidth=\"1\"/>\n")
            writer.write("  </cols>\n")
            writer.write("  <sheetData>\n")

            // Header row with dark bold black font (style 1)
            writer.write("    <row r=\"1\" ht=\"24\" customHeight=\"1\">\n")
            for (cIdx in 0 until headers.size) {
                val colRef = getColumnLetter(cIdx) + "1"
                writer.write("      <c r=\"$colRef\" t=\"inlineStr\" s=\"1\"><is><t>")
                writer.write(escapeXml(headers[cIdx]))
                writer.write("</t></is></c>\n")
            }
            writer.write("    </row>\n")

            // Data rows
            var rowNum = 2
            for (row in rows) {
                writer.write("    <row r=\"$rowNum\">\n")
                var colIdx = 0

                fun writeCell(value: String, styleId: Int = 0) {
                    val colRef = getColumnLetter(colIdx) + rowNum
                    val sAttr = if (styleId > 0) " s=\"$styleId\"" else ""
                    writer.write("      <c r=\"$colRef\" t=\"inlineStr\"$sAttr><is><t>")
                    writer.write(escapeXml(value))
                    writer.write("</t></is></c>\n")
                    colIdx++
                }

                writeCell((rowNum - 1).toString())
                if (baseCols.contains("name")) writeCell(row.name)
                if (baseCols.contains("desig")) writeCell(row.designation)
                if (baseCols.contains("pno")) writeCell(row.pno)
                if (baseCols.contains("posting")) writeCell(row.posting)
                if (baseCols.contains("email")) writeCell(row.email)
                if (baseCols.contains("phone")) writeCell(row.phone)

                courses.forEach { c ->
                    val st = row.courseMap[c]
                    when {
                        st == null || (!st.completed && st.progressPct == 0f) -> {
                            writeCell("Not Enrolled", 4)
                        }
                        st.completed -> {
                            writeCell("✓ Completed", 2)
                        }
                        else -> {
                            writeCell("⏳ ${st.progressPct.toInt()}%", 3)
                        }
                    }
                }

                if (baseCols.contains("score")) writeCell("${row.completedCount}/${row.totalCourses}", 5)
                if (baseCols.contains("ratio")) writeCell("${(row.scoreRatio * 100).toInt()}%", 5)

                writer.write("    </row>\n")
                rowNum++
            }

            writer.write("  </sheetData>\n")
            writer.write("</worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

    private fun writeTopLearnersXlsx(
        outStream: OutputStream,
        learners: List<LearnerStat>
    ) {
        val headers = listOf("Rank", "Officer Name", "Designation", "Total Completed Courses")

        ZipOutputStream(BufferedOutputStream(outStream, 65536)).use { zip ->
            writeStaticXlsxParts(zip)

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = OutputStreamWriter(zip, StandardCharsets.UTF_8)
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            writer.write("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n")
            writer.write("  <sheetViews><sheetView tabSelected=\"1\" workbookViewId=\"0\"/></sheetViews>\n")
            writer.write("  <sheetFormatPr defaultRowHeight=\"18\"/>\n")
            writer.write("  <cols>\n")
            writer.write("    <col min=\"1\" max=\"1\" width=\"10\" customWidth=\"1\"/>\n")
            writer.write("    <col min=\"2\" max=\"2\" width=\"32\" customWidth=\"1\"/>\n")
            writer.write("    <col min=\"3\" max=\"3\" width=\"28\" customWidth=\"1\"/>\n")
            writer.write("    <col min=\"4\" max=\"4\" width=\"26\" customWidth=\"1\"/>\n")
            writer.write("  </cols>\n")
            writer.write("  <sheetData>\n")

            // Header row with dark bold black font (style 1)
            writer.write("    <row r=\"1\" ht=\"24\" customHeight=\"1\">\n")
            for (cIdx in 0 until headers.size) {
                val colRef = getColumnLetter(cIdx) + "1"
                writer.write("      <c r=\"$colRef\" t=\"inlineStr\" s=\"1\"><is><t>")
                writer.write(escapeXml(headers[cIdx]))
                writer.write("</t></is></c>\n")
            }
            writer.write("    </row>\n")

            // Data rows
            var rowNum = 2
            for (learner in learners) {
                val rank = rowNum - 1
                writer.write("    <row r=\"$rowNum\">\n")
                writer.write("      <c r=\"A$rowNum\" t=\"inlineStr\"><is><t>#$rank</t></is></c>\n")
                writer.write("      <c r=\"B$rowNum\" t=\"inlineStr\"><is><t>${escapeXml(learner.name)}</t></is></c>\n")
                writer.write("      <c r=\"C$rowNum\" t=\"inlineStr\"><is><t>${escapeXml(learner.designation)}</t></is></c>\n")
                writer.write("      <c r=\"D$rowNum\" t=\"inlineStr\" s=\"2\"><is><t>${learner.completedCount} Courses Completed</t></is></c>\n")
                writer.write("    </row>\n")
                rowNum++
            }

            writer.write("  </sheetData>\n")
            writer.write("</worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

    private fun writeStaticXlsxParts(zip: ZipOutputStream) {
        // [Content_Types].xml
        zip.putNextEntry(ZipEntry("[Content_Types].xml"))
        zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>""".toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()

        // _rels/.rels
        zip.putNextEntry(ZipEntry("_rels/.rels"))
        zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()

        // xl/workbook.xml
        zip.putNextEntry(ZipEntry("xl/workbook.xml"))
        zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Data" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>""".toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()

        // xl/_rels/workbook.xml.rels
        zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
        zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()

        // xl/styles.xml
        // NOTE: Font 1 is bold black (#000000) so header text is guaranteed visible on all viewers!
        zip.putNextEntry(ZipEntry("xl/styles.xml"))
        zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="6">
    <font><sz val="11"/><color rgb="FF000000"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF000000"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF059669"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0284C7"/><name val="Calibri"/></font>
    <font><sz val="11"/><color rgb="FFD97706"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF4F46E5"/><name val="Calibri"/></font>
  </fonts>
  <fills count="7">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE2E8F0"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFECFDF5"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF0F9FF"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFFBEB"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEEF2FF"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="6">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="3" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="4" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="5" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
  </cellXfs>
  <cellStyles count="1">
    <cellStyle name="Normal" xfId="0" builtinId="0"/>
  </cellStyles>
  <dxfs count="0"/>
</styleSheet>""".toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    // =========================================================================
    // CSV Builder Implementation
    // =========================================================================

    private fun writeStandardRecordsCsv(
        writer: Writer,
        records: List<TrainingRecord>,
        selectedColumns: Set<String>
    ) {
        val cols = if (selectedColumns.isEmpty()) {
            setOf("name", "desig", "posting", "pno", "phone", "course", "progress", "status", "comp_date")
        } else selectedColumns

        val headers = mutableListOf<String>()
        headers.add("#")
        if (cols.contains("name")) headers.add("Officer Name")
        if (cols.contains("desig")) headers.add("Designation")
        if (cols.contains("posting")) headers.add("Place of Posting")
        if (cols.contains("pno")) headers.add("PNO / Employee ID")
        if (cols.contains("phone")) headers.add("Mobile Number")
        if (cols.contains("email")) headers.add("Email Address")
        if (cols.contains("course")) headers.add("Course Name")
        if (cols.contains("progress")) headers.add("Progress %")
        if (cols.contains("status")) headers.add("Status")
        if (cols.contains("comp_date")) headers.add("Completed On")
        if (cols.contains("enr_date")) headers.add("Enrolled On")
        if (cols.contains("batch")) headers.add("Batch Name")
        if (cols.contains("cert_gen")) headers.add("Certificate Issued")
        if (cols.contains("cert_id")) headers.add("Certificate ID")

        writer.write(headers.joinToString(",") { escapeCsv(it) })
        writer.write("\r\n")

        records.forEachIndexed { idx, r ->
            val row = mutableListOf<String>()
            row.add((idx + 1).toString())
            if (cols.contains("name")) row.add(r.fullName)
            if (cols.contains("desig")) row.add(r.designation)
            if (cols.contains("posting")) row.add(r.posting)
            if (cols.contains("pno")) row.add(r.pno)
            if (cols.contains("phone")) row.add(r.phone)
            if (cols.contains("email")) row.add(r.email)
            if (cols.contains("course")) row.add(r.courseName)
            if (cols.contains("progress")) row.add("${r.progressPct.toInt()}%")
            if (cols.contains("status")) row.add(r.status)
            if (cols.contains("comp_date")) row.add(r.completedOn)
            if (cols.contains("enr_date")) row.add(r.enrolledOn)
            if (cols.contains("batch")) row.add(r.batchName)
            if (cols.contains("cert_gen")) row.add(r.certificateGenerated)
            if (cols.contains("cert_id")) row.add(r.certificateId)

            writer.write(row.joinToString(",") { escapeCsv(it) })
            writer.write("\r\n")
        }
    }

    private fun writeMatrixCsv(
        writer: Writer,
        rows: List<MatrixOfficerRow>,
        courses: List<String>
    ) {
        val headers = mutableListOf<String>()
        headers.add("#")
        headers.add("Officer Name")
        headers.add("Designation")
        headers.add("PNO")
        headers.add("Posting")
        headers.add("Email ID")
        headers.add("Mobile No.")
        headers.addAll(courses)
        headers.add("Score (Completed / Total)")
        headers.add("Completion Ratio")

        writer.write(headers.joinToString(",") { escapeCsv(it) })
        writer.write("\r\n")

        rows.forEachIndexed { idx, row ->
            val cells = mutableListOf<String>()
            cells.add((idx + 1).toString())
            cells.add(row.name)
            cells.add(row.designation)
            cells.add(row.pno)
            cells.add(row.posting)
            cells.add(row.email)
            cells.add(row.phone)

            courses.forEach { c ->
                val st = row.courseMap[c]
                when {
                    st == null || (!st.completed && st.progressPct == 0f) -> cells.add("Not Enrolled")
                    st.completed -> cells.add("Completed (100%)")
                    else -> cells.add("In-Progress (${st.progressPct.toInt()}%)")
                }
            }

            cells.add("${row.completedCount}/${row.totalCourses}")
            cells.add("${(row.scoreRatio * 100).toInt()}%")

            writer.write(cells.joinToString(",") { escapeCsv(it) })
            writer.write("\r\n")
        }
    }

    private fun getColumnLetter(colIndex: Int): String {
        var num = colIndex
        val sb = StringBuilder()
        while (num >= 0) {
            sb.insert(0, ('A'.code + (num % 26)).toChar())
            num = (num / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(text: String): String {
        val sb = StringBuilder(text.length)
        for (i in 0 until text.length) {
            val c = text[i]
            when (c) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    if (c >= ' ' || c == '\t' || c == '\n' || c == '\r') {
                        sb.append(c)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun escapeCsv(text: String): String {
        val needsQuotes = text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")
        return if (needsQuotes) {
            "\"" + text.replace("\"", "\"\"") + "\""
        } else {
            text
        }
    }
}

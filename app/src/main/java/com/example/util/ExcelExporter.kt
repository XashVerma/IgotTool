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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelExporter {

    private const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    private const val MIME_CSV = "text/csv"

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

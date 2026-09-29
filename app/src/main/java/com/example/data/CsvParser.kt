package com.example.data

import android.util.Xml
import com.example.model.MasterOfficer
import com.example.model.TrainingRecord
import org.xmlpull.v1.XmlPullParser
import java.io.*
import java.util.zip.ZipInputStream

sealed class IngestResult {
    data class ProgressData(val records: List<TrainingRecord>, val reportDate: String = "") : IngestResult()
    data class MasterData(val officers: List<MasterOfficer>, val reportDate: String = "") : IngestResult()
    data class Error(val message: String) : IngestResult()
}

object CsvParser {

    // String pool to eliminate duplicate String allocations across large datasets
    private val stringPool = HashMap<String, String>(4096)

    fun pool(s: String): String {
        if (s.isEmpty()) return ""
        if (s.length > 80) return s
        val existing = stringPool[s]
        if (existing != null) return existing
        if (stringPool.size < 12000) {
            stringPool[s] = s
        }
        return s
    }

    fun clearStringPool() {
        stringPool.clear()
    }

    fun parseFile(file: File): IngestResult {
        return try {
            BufferedInputStream(FileInputStream(file), 65536).use { bis ->
                parseBufferedStream(bis)
            }
        } catch (e: Exception) {
            IngestResult.Error("Error reading file: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    fun parseInputStream(inputStream: InputStream): IngestResult {
        return try {
            clearStringPool()
            val bis = if (inputStream is BufferedInputStream) inputStream else BufferedInputStream(inputStream, 65536)
            parseBufferedStream(bis)
        } catch (t: Throwable) {
            IngestResult.Error("Error reading stream: ${t.localizedMessage ?: "Format or memory limit"}")
        }
    }

    fun parseCsvString(csvContent: String): IngestResult {
        if (csvContent.isBlank()) return IngestResult.Error("Empty CSV content")
        return try {
            val reader = BufferedReader(StringReader(csvContent), 65536)
            parseFromReader(reader)
        } catch (e: Exception) {
            IngestResult.Error("Error parsing CSV: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun parseBufferedStream(bis: BufferedInputStream): IngestResult {
        bis.mark(16)
        val headerBytes = ByteArray(4)
        val readBytes = bis.read(headerBytes)
        bis.reset()

        // Check for ZIP magic number (PK\x03\x04) indicating an Excel .xlsx file
        if (readBytes == 4 &&
            headerBytes[0] == 0x50.toByte() &&
            headerBytes[1] == 0x4B.toByte() &&
            headerBytes[2] == 0x03.toByte() &&
            headerBytes[3] == 0x04.toByte()
        ) {
            return parseXlsxStream(bis)
        }

        // Standard CSV/TSV reader
        val reader = BufferedReader(InputStreamReader(bis, Charsets.UTF_8), 65536)
        return parseFromReader(reader)
    }

    private fun parseFromReader(reader: BufferedReader): IngestResult {
        var headerLine: String? = null
        while (reader.readLine().also { headerLine = it } != null) {
            val t = headerLine?.trim()
            if (!t.isNullOrEmpty()) {
                // Strip UTF-8 BOM if present
                headerLine = if (t.startsWith("\uFEFF")) t.substring(1) else t
                break
            }
        }

        if (headerLine.isNullOrEmpty()) {
            return IngestResult.Error("CSV file is empty or contains no headers")
        }

        val delimiter = detectDelimiter(headerLine!!)
        val headers = parseLine(headerLine!!, delimiter).map { it.trim() }

        val hasProgressField = headers.any {
            it.equals("Content_Name", ignoreCase = true) ||
            it.equals("Course_Name", ignoreCase = true) ||
            it.equals("Content Name", ignoreCase = true) ||
            it.equals("Course Name", ignoreCase = true) ||
            it.equals("Content_Progress_Percentage", ignoreCase = true) ||
            it.equals("Content Progress Percentage", ignoreCase = true) ||
            it.equals("Progress", ignoreCase = true) ||
            it.equals("Progress_Percentage", ignoreCase = true)
        }

        val pnoIdx = findColIndex(headers, listOf("Employee Id", "Employee_Id", "empId", "PNO", "pno", "EmployeeId", "Pno", "User_PNO"))
        val phoneIdx = findColIndex(headers, listOf("Phone_Number", "Phone", "Mobile", "mobile", "Contact", "Phone_No", "User_Phone"))
        val nameIdx = findColIndex(headers, listOf("Full_Name", "Full Name", "Name", "User_Name", "Officer_Name", "Officer Name"))
        val desigIdx = findColIndex(headers, listOf("Designation", "Desig", "Pad", "Designation_Name", "Post_Title", "Role"))
        val postIdx = findColIndex(headers, listOf("Tag", "Posting", "Place of Posting", "Place_Of_Posting", "Posting Location", "Posting_Location", "Office Location", "Place"))
        val emailIdx = findColIndex(headers, listOf("Email", "email", "Mail", "Email_Address"))

        val repDateIdx = findColIndex(headers, listOf("Report_Last_Generated_On", "Report Last Generated On", "Generated_On", "Report_Date", "Last_Generated_On"))
        var extractedReportDate = ""

        return if (hasProgressField) {
            val courseIdx = findColIndex(headers, listOf("Content_Name", "Content Name", "Course_Name", "Course Name", "Course", "Content"))
            val pctIdx = findColIndex(headers, listOf("Content_Progress_Percentage", "Content Progress Percentage", "Progress", "Percentage", "Progress_Pct", "Progress_Percentage"))
            val statusIdx = findColIndex(headers, listOf("Status", "Course_Status", "Progress_Status"))
            val completedOnIdx = findColIndex(headers, listOf("Completed_On", "Completion_Date", "Completed_Date", "Completion Date"))
            val enrolledOnIdx = findColIndex(headers, listOf("Enrolled_On", "Course_Start_Date", "Start_Date", "Course Start Date"))
            val batchIdx = findColIndex(headers, listOf("Batch_Name", "Batch_Id", "Batch", "Batch Name"))
            val certGenIdx = findColIndex(headers, listOf("Certificate_Generated", "Certificate", "Certificate Generated"))
            val certIdIdx = findColIndex(headers, listOf("Certificate_ID", "Certificate_Id", "Certificate_Number", "Certificate Id"))

            val dedupMap = LinkedHashMap<String, TrainingRecord>(4096)
            var lineIndex = 0
            var line: String?

            while (reader.readLine().also { line = it } != null) {
                val rowStr = line?.trim()
                if (rowStr.isNullOrEmpty()) continue
                val row = parseLine(rowStr, delimiter)
                if (row.isEmpty()) continue
                lineIndex++

                if (extractedReportDate.isEmpty() && repDateIdx != -1) {
                    val rd = getCell(row, repDateIdx)
                    if (rd.isNotEmpty()) extractedReportDate = rd
                }

                val pno = extractCleanPnoFromCell(getCell(row, pnoIdx))
                val phone = extractCleanPhoneFromCell(getCell(row, phoneIdx), getCell(row, pnoIdx))
                val name = getCell(row, nameIdx)
                val key = generateUserKey(pno, phone, name, lineIndex)
                val desig = pool(cleanDesignation(getCell(row, desigIdx)))
                val post = pool(cleanPosting(getCell(row, postIdx)))
                val course = pool(getCell(row, courseIdx).ifEmpty { "General Training" })
                val rawPct = getCell(row, pctIdx).replace("%", "").trim()
                val pctFloat = rawPct.toFloatOrNull() ?: 0f
                val rawStatus = getCell(row, statusIdx)
                val status = pool(
                    if (rawStatus.isNotEmpty()) {
                        when (rawStatus.lowercase().trim()) {
                            "completed" -> "Completed"
                            "in-progress", "in progress" -> "In-Progress"
                            "not-started", "not started" -> "Not Started"
                            else -> rawStatus
                        }
                    } else if (pctFloat >= 100f) "Completed" else if (pctFloat > 0f) "In-Progress" else "Not Started"
                )
                val completedOn = pool(getCell(row, completedOnIdx).ifEmpty { "—" })
                val enrolledOn = pool(getCell(row, enrolledOnIdx).ifEmpty { "—" })
                val batchName = pool(getCell(row, batchIdx).ifEmpty { "Main" })
                val certGen = pool(getCell(row, certGenIdx).ifEmpty { if (status.equals("completed", true)) "Yes" else "No" })
                val certId = pool(getCell(row, certIdIdx).ifEmpty { "—" })

                val compositeKey = "$key:::${course.lowercase().trim()}"
                val existing = dedupMap[compositeKey]

                if (existing == null) {
                    dedupMap[compositeKey] = TrainingRecord(
                        id = "PR_$lineIndex",
                        userKey = key,
                        fullName = pool(name.ifEmpty { "Officer $lineIndex" }),
                        designation = desig,
                        posting = post,
                        pno = pno,
                        phone = phone,
                        email = pool(getCell(row, emailIdx)),
                        courseName = course,
                        progressPct = pctFloat,
                        status = status,
                        completedOn = completedOn,
                        enrolledOn = enrolledOn,
                        batchName = batchName,
                        certificateGenerated = certGen,
                        certificateId = certId
                    )
                } else {
                    val isComp = status.equals("completed", true) || pctFloat >= 100f ||
                            existing.status.equals("completed", true) || existing.progressPct >= 100f
                    val bestPct = maxOf(pctFloat, existing.progressPct)
                    val finalStatus = if (isComp) "Completed" else if (bestPct > 0f) "In-Progress" else "Not Started"
                    val finalCompletedOn = if (existing.completedOn != "—") existing.completedOn else completedOn

                    dedupMap[compositeKey] = existing.copy(
                        progressPct = if (isComp) 100f else bestPct,
                        status = pool(finalStatus),
                        completedOn = pool(finalCompletedOn),
                        certificateGenerated = if (isComp && (existing.certificateGenerated.equals("yes", true) || certGen.equals("yes", true))) "Yes" else existing.certificateGenerated,
                        certificateId = if (existing.certificateId != "—") existing.certificateId else certId
                    )
                }
            }

            IngestResult.ProgressData(dedupMap.values.toList(), extractedReportDate)
        } else {
            val regDateIdx = findColIndex(headers, listOf("User_Registration_Date", "Registration_Date", "Created_On", "Registration Date"))
            val karmaIdx = findColIndex(headers, listOf("Karma_Points", "Points", "Karma", "Karma Points"))

            val officersList = ArrayList<MasterOfficer>(2048)
            var lineIndex = 0
            var line: String?

            while (reader.readLine().also { line = it } != null) {
                val rowStr = line?.trim()
                if (rowStr.isNullOrEmpty()) continue
                val row = parseLine(rowStr, delimiter)
                if (row.isEmpty()) continue
                lineIndex++

                if (extractedReportDate.isEmpty() && repDateIdx != -1) {
                    val rd = getCell(row, repDateIdx)
                    if (rd.isNotEmpty()) extractedReportDate = rd
                }

                val pno = extractCleanPnoFromCell(getCell(row, pnoIdx))
                val phone = extractCleanPhoneFromCell(getCell(row, phoneIdx), getCell(row, pnoIdx))
                val name = getCell(row, nameIdx)
                val key = generateUserKey(pno, phone, name, lineIndex)
                val desig = pool(cleanDesignation(getCell(row, desigIdx)))
                val post = pool(cleanPosting(getCell(row, postIdx)))

                officersList.add(
                    MasterOfficer(
                        id = "M_$lineIndex",
                        canonicalKey = key,
                        name = pool(name.ifEmpty { "Officer $lineIndex" }),
                        designation = desig,
                        posting = post,
                        pno = pno,
                        phone = phone,
                        email = pool(getCell(row, emailIdx)),
                        registrationDate = pool(getCell(row, regDateIdx).ifEmpty { "—" }),
                        karmaPoints = pool(getCell(row, karmaIdx).ifEmpty { "0" })
                    )
                )
            }

            IngestResult.MasterData(officersList, extractedReportDate)
        }
    }

    /**
     * Parses an OpenXML (.xlsx) stream into IngestResult with direct streaming to prevent OOM.
     */
    private fun parseXlsxStream(inputStream: InputStream): IngestResult {
        val sharedStrings = ArrayList<String>(8192)

        // Two passes: 1. read shared strings, 2. stream sheet rows directly into result
        val tempZipFile = File.createTempFile("xlsx_import_", ".zip")
        try {
            FileOutputStream(tempZipFile).use { fos ->
                inputStream.copyTo(fos)
            }

            // Extract shared strings if present
            ZipInputStream(FileInputStream(tempZipFile)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name.equals("xl/sharedStrings.xml", ignoreCase = true)) {
                        readSharedStrings(zis, sharedStrings)
                        break
                    }
                    entry = zis.nextEntry
                }
            }

            var headers: List<String>? = null
            var hasProgressField = false
            var pnoIdx = -1
            var phoneIdx = -1
            var nameIdx = -1
            var desigIdx = -1
            var postIdx = -1
            var emailIdx = -1
            var repDateIdx = -1
            var extractedReportDate = ""

            // Progress specific indices
            var courseIdx = -1
            var pctIdx = -1
            var statusIdx = -1
            var completedOnIdx = -1
            var enrolledOnIdx = -1
            var batchIdx = -1
            var certGenIdx = -1
            var certIdIdx = -1

            // Master specific indices
            var regDateIdx = -1
            var karmaIdx = -1

            val progressDedupMap = LinkedHashMap<String, TrainingRecord>(4096)
            val masterList = ArrayList<MasterOfficer>(2048)
            var lineIndex = 0

            // Stream sheet1.xml row by row without buffering all rows in memory
            ZipInputStream(FileInputStream(tempZipFile)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name.startsWith("xl/worksheets/sheet", ignoreCase = true) && entry.name.endsWith(".xml")) {
                        readSheetRows(zis, sharedStrings) { row ->
                            if (headers == null) {
                                headers = row.map { it.trim() }
                                hasProgressField = headers!!.any {
                                    it.equals("Content_Name", ignoreCase = true) ||
                                    it.equals("Course_Name", ignoreCase = true) ||
                                    it.equals("Content Name", ignoreCase = true) ||
                                    it.equals("Course Name", ignoreCase = true) ||
                                    it.equals("Content_Progress_Percentage", ignoreCase = true) ||
                                    it.equals("Content Progress Percentage", ignoreCase = true) ||
                                    it.equals("Progress", ignoreCase = true) ||
                                    it.equals("Progress_Percentage", ignoreCase = true)
                                }

                                pnoIdx = findColIndex(headers!!, listOf("Employee Id", "Employee_Id", "empId", "PNO", "pno", "EmployeeId", "Pno", "User_PNO"))
                                phoneIdx = findColIndex(headers!!, listOf("Phone_Number", "Phone", "Mobile", "mobile", "Contact", "Phone_No", "User_Phone"))
                                nameIdx = findColIndex(headers!!, listOf("Full_Name", "Full Name", "Name", "User_Name", "Officer_Name", "Officer Name"))
                                desigIdx = findColIndex(headers!!, listOf("Designation", "Desig", "Pad", "Designation_Name", "Post_Title", "Role"))
                                postIdx = findColIndex(headers!!, listOf("Tag", "Posting", "Place of Posting", "Place_Of_Posting", "Posting Location", "Posting_Location", "Office Location", "Place"))
                                emailIdx = findColIndex(headers!!, listOf("Email", "email", "Mail", "Email_Address"))
                                repDateIdx = findColIndex(headers!!, listOf("Report_Last_Generated_On", "Report Last Generated On", "Generated_On", "Report_Date", "Last_Generated_On"))

                                if (hasProgressField) {
                                    courseIdx = findColIndex(headers!!, listOf("Content_Name", "Content Name", "Course_Name", "Course Name", "Course", "Content"))
                                    pctIdx = findColIndex(headers!!, listOf("Content_Progress_Percentage", "Content Progress Percentage", "Progress", "Percentage", "Progress_Pct", "Progress_Percentage"))
                                    statusIdx = findColIndex(headers!!, listOf("Status", "Course_Status", "Progress_Status"))
                                    completedOnIdx = findColIndex(headers!!, listOf("Completed_On", "Completion_Date", "Completed_Date", "Completion Date"))
                                    enrolledOnIdx = findColIndex(headers!!, listOf("Enrolled_On", "Course_Start_Date", "Start_Date", "Course Start Date"))
                                    batchIdx = findColIndex(headers!!, listOf("Batch_Name", "Batch_Id", "Batch", "Batch Name"))
                                    certGenIdx = findColIndex(headers!!, listOf("Certificate_Generated", "Certificate", "Certificate Generated"))
                                    certIdIdx = findColIndex(headers!!, listOf("Certificate_ID", "Certificate_Id", "Certificate_Number", "Certificate Id"))
                                } else {
                                    regDateIdx = findColIndex(headers!!, listOf("User_Registration_Date", "Registration_Date", "Created_On", "Registration Date"))
                                    karmaIdx = findColIndex(headers!!, listOf("Karma_Points", "Points", "Karma", "Karma Points"))
                                }
                            } else {
                                lineIndex++
                                if (extractedReportDate.isEmpty() && repDateIdx != -1) {
                                    val rd = getCell(row, repDateIdx)
                                    if (rd.isNotEmpty()) extractedReportDate = rd
                                }

                                val pno = extractCleanPnoFromCell(getCell(row, pnoIdx))
                                val phone = extractCleanPhoneFromCell(getCell(row, phoneIdx), getCell(row, pnoIdx))
                                val name = getCell(row, nameIdx)
                                val key = generateUserKey(pno, phone, name, lineIndex)
                                val desig = pool(cleanDesignation(getCell(row, desigIdx)))
                                val post = pool(cleanPosting(getCell(row, postIdx)))

                                if (hasProgressField) {
                                    val course = pool(getCell(row, courseIdx).ifEmpty { "General Training" })
                                    val rawPct = getCell(row, pctIdx).replace("%", "").trim()
                                    val pctFloat = rawPct.toFloatOrNull() ?: 0f
                                    val rawStatus = getCell(row, statusIdx)
                                    val status = pool(
                                        if (rawStatus.isNotEmpty()) {
                                            when (rawStatus.lowercase().trim()) {
                                                "completed" -> "Completed"
                                                "in-progress", "in progress" -> "In-Progress"
                                                "not-started", "not started" -> "Not Started"
                                                else -> rawStatus
                                            }
                                        } else if (pctFloat >= 100f) "Completed" else if (pctFloat > 0f) "In-Progress" else "Not Started"
                                    )
                                    val completedOn = pool(getCell(row, completedOnIdx).ifEmpty { "—" })
                                    val enrolledOn = pool(getCell(row, enrolledOnIdx).ifEmpty { "—" })
                                    val batchName = pool(getCell(row, batchIdx).ifEmpty { "Main" })
                                    val certGen = pool(getCell(row, certGenIdx).ifEmpty { if (status.equals("completed", true)) "Yes" else "No" })
                                    val certId = pool(getCell(row, certIdIdx).ifEmpty { "—" })

                                    val compositeKey = "$key:::${course.lowercase().trim()}"
                                    val existing = progressDedupMap[compositeKey]

                                    if (existing == null) {
                                        progressDedupMap[compositeKey] = TrainingRecord(
                                            id = "PR_$lineIndex",
                                            userKey = key,
                                            fullName = pool(name.ifEmpty { "Officer $lineIndex" }),
                                            designation = desig,
                                            posting = post,
                                            pno = pno,
                                            phone = phone,
                                            email = pool(getCell(row, emailIdx)),
                                            courseName = course,
                                            progressPct = pctFloat,
                                            status = status,
                                            completedOn = completedOn,
                                            enrolledOn = enrolledOn,
                                            batchName = batchName,
                                            certificateGenerated = certGen,
                                            certificateId = certId
                                        )
                                    } else {
                                        val isComp = status.equals("completed", true) || pctFloat >= 100f ||
                                                existing.status.equals("completed", true) || existing.progressPct >= 100f
                                        val bestPct = maxOf(pctFloat, existing.progressPct)
                                        val finalStatus = if (isComp) "Completed" else if (bestPct > 0f) "In-Progress" else "Not Started"
                                        val finalCompletedOn = if (existing.completedOn != "—") existing.completedOn else completedOn

                                        progressDedupMap[compositeKey] = existing.copy(
                                            progressPct = if (isComp) 100f else bestPct,
                                            status = pool(finalStatus),
                                            completedOn = pool(finalCompletedOn),
                                            certificateGenerated = if (isComp && (existing.certificateGenerated.equals("yes", true) || certGen.equals("yes", true))) "Yes" else existing.certificateGenerated,
                                            certificateId = if (existing.certificateId != "—") existing.certificateId else certId
                                        )
                                    }
                                } else {
                                    masterList.add(
                                        MasterOfficer(
                                            id = "M_$lineIndex",
                                            canonicalKey = key,
                                            name = pool(name.ifEmpty { "Officer $lineIndex" }),
                                            designation = desig,
                                            posting = post,
                                            pno = pno,
                                            phone = phone,
                                            email = pool(getCell(row, emailIdx)),
                                            registrationDate = pool(getCell(row, regDateIdx).ifEmpty { "—" }),
                                            karmaPoints = pool(getCell(row, karmaIdx).ifEmpty { "0" })
                                        )
                                    )
                                }
                            }
                        }
                        break
                    }
                    entry = zis.nextEntry
                }
            }

            if (headers == null) {
                return IngestResult.Error("Excel file has no rows or invalid format")
            }

            return if (hasProgressField) {
                IngestResult.ProgressData(progressDedupMap.values.toList(), extractedReportDate)
            } else {
                IngestResult.MasterData(masterList, extractedReportDate)
            }
        } finally {
            tempZipFile.delete()
        }
    }

    private fun readSharedStrings(stream: InputStream, list: MutableList<String>) {
        val parser = Xml.newPullParser()
        parser.setInput(stream, "UTF-8")
        var eventType = parser.eventType
        var inText = false
        val sb = StringBuilder()

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "t") {
                        inText = true
                        sb.setLength(0)
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText) {
                        sb.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "t") {
                        inText = false
                        list.add(pool(sb.toString().trim()))
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private inline fun readSheetRows(
        stream: InputStream,
        sharedStrings: List<String>,
        onRow: (List<String>) -> Unit
    ) {
        val parser = Xml.newPullParser()
        parser.setInput(stream, "UTF-8")
        var eventType = parser.eventType

        var currentRow = ArrayList<String>(16)
        var cellType = ""
        var inValue = false
        var inText = false
        val cellSb = StringBuilder()

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            currentRow = ArrayList(16)
                        }
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t") ?: ""
                            cellSb.setLength(0)
                        }
                        "v" -> inValue = true
                        "t" -> inText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inText) {
                        cellSb.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inText = false
                        "c" -> {
                            val raw = cellSb.toString().trim()
                            val value = if (cellType == "s") {
                                val idx = raw.toIntOrNull()
                                if (idx != null && idx >= 0 && idx < sharedStrings.size) {
                                    sharedStrings[idx]
                                } else raw
                            } else {
                                raw
                            }
                            currentRow.add(value)
                        }
                        "row" -> {
                            if (currentRow.isNotEmpty() && currentRow.any { it.isNotBlank() }) {
                                onRow(currentRow)
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }

    fun synthesizeMasterOfficersFromProgress(records: List<TrainingRecord>): List<MasterOfficer> {
        val officerMap = LinkedHashMap<String, MasterOfficer>()
        for (i in 0 until records.size) {
            val r = records[i]
            val key = r.userKey
            val existing = officerMap[key]
            if (existing == null) {
                officerMap[key] = MasterOfficer(
                    id = "SYN_${r.id}",
                    canonicalKey = key,
                    name = r.fullName,
                    designation = r.designation,
                    posting = r.posting,
                    pno = r.pno,
                    phone = r.phone,
                    email = r.email,
                    registrationDate = r.enrolledOn.ifEmpty { "—" },
                    karmaPoints = "0"
                )
            } else {
                if (existing.posting == "Not Assigned" && r.posting != "Not Assigned") {
                    officerMap[key] = existing.copy(posting = r.posting)
                }
            }
        }
        return officerMap.values.toList()
    }

    private fun detectDelimiter(headerLine: String): String {
        return when {
            headerLine.contains("\t") -> "\t"
            headerLine.contains(";") && !headerLine.contains(",") -> ";"
            else -> ","
        }
    }

    private fun findColIndex(headers: List<String>, candidates: List<String>): Int {
        for (c in candidates) {
            val idx = headers.indexOfFirst { it.equals(c, ignoreCase = true) }
            if (idx != -1) return idx
        }
        return -1
    }

    private fun getCell(row: List<String>, index: Int): String {
        return if (index >= 0 && index < row.size) row[index].trim() else ""
    }

    private fun parseLine(line: String, delimiter: String): List<String> {
        val result = ArrayList<String>(16)
        val sb = StringBuilder(32)
        var inQuotes = false
        val delChar = delimiter[0]

        for (i in 0 until line.length) {
            val ch = line[i]
            if (ch == '\"') {
                inQuotes = !inQuotes
            } else if (ch == delChar && !inQuotes) {
                result.add(sb.toString().trim())
                sb.setLength(0)
            } else {
                sb.append(ch)
            }
        }
        result.add(sb.toString().trim())
        return result
    }

    fun extractCleanPnoFromCell(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""

        val trimmedDigits = when {
            digits.length == 19 -> digits.take(9)
            digits.length == 18 -> digits.take(8)
            digits.length > 10 -> ""
            else -> digits
        }

        return when (trimmedDigits.length) {
            8 -> "0$trimmedDigits"
            9 -> trimmedDigits
            else -> ""
        }
    }

    fun extractCleanPhoneFromCell(rawPhone: String, rawEmpId: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length >= 10) return digits.takeLast(10)

        val empDigits = rawEmpId.filter { it.isDigit() }
        if (empDigits.length == 18 || empDigits.length == 19) {
            return empDigits.takeLast(10)
        }
        return ""
    }

    fun cleanPosting(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return "Not Assigned"
        val lower = clean.lowercase()
        if (lower.contains("uttar pradesh") && lower.contains("district")) return "Not Assigned"
        if (lower == "uttar pradesh" || lower == "up police" || lower == "police department") return "Not Assigned"
        return clean
    }

    fun cleanDesignation(raw: String): String {
        val d = raw.trim()
        return d.ifEmpty { "—" }
    }

    fun generateUserKey(pno: String, phone: String, name: String, fallbackIdx: Int): String {
        return when {
            pno.isNotEmpty() -> "PNO_$pno"
            phone.isNotEmpty() -> "PH_$phone"
            name.isNotEmpty() -> "NM_${name.filterNot { it.isWhitespace() }.lowercase()}"
            else -> "IDX_$fallbackIdx"
        }
    }
}

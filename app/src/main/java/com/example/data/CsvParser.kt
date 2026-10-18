package com.example.data

import android.util.Xml
import com.example.model.MasterOfficer
import com.example.model.TrainingRecord
import com.example.model.UserAssessmentRecord
import org.xmlpull.v1.XmlPullParser
import java.io.*
import java.util.zip.ZipInputStream

sealed class IngestResult {
    data class ProgressData(val records: List<TrainingRecord>, val reportDate: String = "") : IngestResult()
    data class MasterData(val officers: List<MasterOfficer>, val reportDate: String = "") : IngestResult()
    data class AssessmentData(val records: List<UserAssessmentRecord>, val reportDate: String = "") : IngestResult()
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

        val isAssessmentReport = headers.any {
            it.equals("Assessment Name", ignoreCase = true) ||
            it.equals("Assessment_Name", ignoreCase = true) ||
            it.equals("Assessment Type", ignoreCase = true) ||
            it.equals("Assessment_Type", ignoreCase = true) ||
            it.equals("Cut off Percentage", ignoreCase = true) ||
            it.equals("Cut_off_Percentage", ignoreCase = true) ||
            it.equals("Latest Percentage Achieved", ignoreCase = true) ||
            it.equals("Latest_Percentage_Achieved", ignoreCase = true) ||
            it.equals("Total Questions", ignoreCase = true) ||
            it.equals("Total_Questions", ignoreCase = true) ||
            it.equals("Assessment Duration", ignoreCase = true)
        }

        val hasProgressField = !isAssessmentReport && headers.any {
            it.equals("Content_Name", ignoreCase = true) ||
            it.equals("Course_Name", ignoreCase = true) ||
            it.equals("Content Name", ignoreCase = true) ||
            it.equals("Course Name", ignoreCase = true) ||
            it.equals("Content_Progress_Percentage", ignoreCase = true) ||
            it.equals("Content Progress Percentage", ignoreCase = true) ||
            it.equals("Progress", ignoreCase = true) ||
            it.equals("Progress_Percentage", ignoreCase = true)
        }

        val userIdIdx = findColIndex(headers, listOf("User ID", "User_ID", "UserId", "User_Id", "userID", "iGOT ID", "iGOT_ID", "iGOT User ID", "iGOT_User_ID", "igotId", "igot_id", "igot_user_id", "User Id", "User_id", "User Unique ID", "Unique ID", "Profile ID", "Profile_ID"))
        val pnoIdx = findColIndex(headers, listOf("Employee Id", "Employee_Id", "empId", "PNO", "pno", "EmployeeId", "Pno", "User_PNO"))
        val phoneIdx = findColIndex(headers, listOf("Phone_Number", "Phone", "Mobile", "mobile", "Contact", "Phone_No", "User_Phone"))
        val nameIdx = findColIndex(headers, listOf("Full_Name", "Full Name", "Name", "User_Name", "Officer_Name", "Officer Name"))
        val desigIdx = findColIndex(headers, listOf("Designation", "Desig", "Pad", "Designation_Name", "Post_Title", "Role"))
        val postIdx = findColIndex(headers, listOf("Tag", "Posting", "Place of Posting", "Place_Of_Posting", "Posting Location", "Posting_Location", "Office Location", "Place"))
        val emailIdx = findColIndex(headers, listOf("Email", "email", "Mail", "Email_Address", "E mail", "E-mail"))
        val profileStatusIdx = findColIndex(headers, listOf("Profile_Status", "Profile Status", "ProfileStatus", "User_Profile_Status", "User Profile Status", "Verification_Status", "Verification Status", "User_Status", "User Status", "Status_Profile", "Profile"))

        val repDateIdx = findColIndex(headers, listOf("Report_Last_Generated_On", "Report Last Generated On", "Generated_On", "Report_Date", "Last_Generated_On"))
        var extractedReportDate = ""

        if (isAssessmentReport) {
            val assessTestNameIdx = findColIndex(headers, listOf("Assessment Name", "Assessment_Name", "Assessment"))
            val assessTypeIdx = findColIndex(headers, listOf("Assessment Type", "Assessment_Type"))
            val assessProviderIdx = findColIndex(headers, listOf("Assessment/Content Provider", "Assessment Provider", "Content Provider", "Provider"))
            val assessCourseNameIdx = findColIndex(headers, listOf("Course Name", "Course_Name", "Content Name", "Content_Name", "Course"))
            val assessCourseIdIdx = findColIndex(headers, listOf("Course ID", "Course_Id", "CourseId", "Content ID"))
            val assessDurationIdx = findColIndex(headers, listOf("Assessment Duration", "Duration", "Time"))
            val assessLastAttemptIdx = findColIndex(headers, listOf("Last Attempted Date", "Last_Attempted_Date", "Attempted Date", "Attempt Date"))
            val assessLatestPctIdx = findColIndex(headers, listOf("Latest Percentage Achieved", "Latest_Percentage_Achieved", "Percentage Achieved", "Latest Percentage"))
            val assessCutoffIdx = findColIndex(headers, listOf("Cut off Percentage", "Cut_off_Percentage", "Cutoff Percentage", "Cutoff"))
            val assessPassIdx = findColIndex(headers, listOf("Pass", "Passed", "Result", "Status"))
            val assessTotalQIdx = findColIndex(headers, listOf("Total Questions", "Total_Questions", "Total Question"))
            val assessIncorrectQIdx = findColIndex(headers, listOf("No of Incorrect Responses", "Incorrect Responses", "Incorrect", "Wrong Answers"))
            val assessUnattemptedQIdx = findColIndex(headers, listOf("Unattempted Questions", "Unattempted", "Skipped"))
            val assessRetakesIdx = findColIndex(headers, listOf("No of Retakes", "Retakes", "Retake Count"))
            val assessMdoIdx = findColIndex(headers, listOf("MDO_Name", "MDO Name", "MDO", "Ministry"))
            val assessDeptIdx = findColIndex(headers, listOf("Department", "Dept", "Organisation", "Organization"))

            val assessmentList = ArrayList<UserAssessmentRecord>(2048)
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
                val course = getCell(row, assessCourseNameIdx).ifEmpty { "General Training" }

                assessmentList.add(
                    UserAssessmentRecord(
                        userId = pool(getCell(row, userIdIdx)),
                        fullName = pool(name),
                        designation = pool(cleanDesignation(getCell(row, desigIdx))),
                        email = pool(getCell(row, emailIdx)),
                        phone = phone,
                        pno = pno,
                        assessmentName = pool(getCell(row, assessTestNameIdx).ifEmpty { "Assessment" }),
                        assessmentType = pool(getCell(row, assessTypeIdx).ifEmpty { "Course Assessment" }),
                        provider = pool(getCell(row, assessProviderIdx)),
                        courseName = pool(course),
                        courseId = pool(getCell(row, assessCourseIdIdx)),
                        assessmentDuration = pool(getCell(row, assessDurationIdx).ifEmpty { "—" }),
                        lastAttemptedDate = pool(getCell(row, assessLastAttemptIdx).ifEmpty { "—" }),
                        latestPercentage = getCell(row, assessLatestPctIdx).replace("%", "").trim().toFloatOrNull() ?: 0f,
                        cutoffPercentage = getCell(row, assessCutoffIdx).replace("%", "").trim().toFloatOrNull() ?: 0f,
                        pass = pool(getCell(row, assessPassIdx).ifEmpty { "Yes" }),
                        totalQuestions = getCell(row, assessTotalQIdx).toIntOrNull() ?: 0,
                        incorrectResponses = getCell(row, assessIncorrectQIdx).toIntOrNull() ?: 0,
                        unattemptedQuestions = getCell(row, assessUnattemptedQIdx).toIntOrNull() ?: 0,
                        retakes = getCell(row, assessRetakesIdx).toIntOrNull() ?: 0,
                        mdoName = pool(getCell(row, assessMdoIdx)),
                        department = pool(getCell(row, assessDeptIdx)),
                        reportDate = pool(extractedReportDate),
                        profileStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
                    )
                )
            }

            return IngestResult.AssessmentData(assessmentList, extractedReportDate)
        }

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

                val rawUserId = pool(getCell(row, userIdIdx))
                val pno = extractCleanPnoFromCell(getCell(row, pnoIdx))
                val phone = extractCleanPhoneFromCell(getCell(row, phoneIdx), getCell(row, pnoIdx))
                val name = getCell(row, nameIdx)
                val key = generateUserKey(pno, phone, name, lineIndex, rawUserId)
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
                        certificateId = certId,
                        userId = pool(getCell(row, userIdIdx)),
                        profileStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
                    )
                } else {
                    val isComp = status.equals("completed", true) || pctFloat >= 100f ||
                            existing.status.equals("completed", true) || existing.progressPct >= 100f
                    val bestPct = maxOf(pctFloat, existing.progressPct)
                    val finalStatus = if (isComp) "Completed" else if (bestPct > 0f) "In-Progress" else "Not Started"
                    val finalCompletedOn = if (existing.completedOn != "—") existing.completedOn else completedOn
                    val parsedProfStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
                    val finalProfStatus = if (existing.profileStatus.isNotEmpty()) existing.profileStatus else parsedProfStatus

                    dedupMap[compositeKey] = existing.copy(
                        progressPct = if (isComp) 100f else bestPct,
                        status = pool(finalStatus),
                        completedOn = pool(finalCompletedOn),
                        certificateGenerated = if (isComp && (existing.certificateGenerated.equals("yes", true) || certGen.equals("yes", true))) "Yes" else existing.certificateGenerated,
                        certificateId = if (existing.certificateId != "—") existing.certificateId else certId,
                        profileStatus = finalProfStatus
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

                val rawUserId = pool(getCell(row, userIdIdx))
                val pno = extractCleanPnoFromCell(getCell(row, pnoIdx))
                val phone = extractCleanPhoneFromCell(getCell(row, phoneIdx), getCell(row, pnoIdx))
                val name = getCell(row, nameIdx)
                val key = generateUserKey(pno, phone, name, lineIndex, rawUserId)
                val desig = pool(cleanDesignation(getCell(row, desigIdx)))
                val post = pool(cleanPosting(getCell(row, postIdx)))

                officersList.add(
                    MasterOfficer(
                        id = pool(rawUserId.ifEmpty { "M_$lineIndex" }),
                        canonicalKey = key,
                        name = pool(name.ifEmpty { "Officer $lineIndex" }),
                        designation = desig,
                        posting = post,
                        pno = pno,
                        phone = phone,
                        email = pool(getCell(row, emailIdx)),
                        registrationDate = pool(getCell(row, regDateIdx).ifEmpty { "—" }),
                        karmaPoints = pool(getCell(row, karmaIdx).ifEmpty { "0" }),
                        profileStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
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
            var isAssessmentReport = false
            var hasProgressField = false
            var userIdIdx = -1
            var pnoIdx = -1
            var phoneIdx = -1
            var nameIdx = -1
            var desigIdx = -1
            var postIdx = -1
            var emailIdx = -1
            var profileStatusIdx = -1
            var repDateIdx = -1
            var extractedReportDate = ""

            // Assessment specific indices
            var assessTestNameIdx = -1
            var assessTypeIdx = -1
            var assessProviderIdx = -1
            var assessCourseNameIdx = -1
            var assessCourseIdIdx = -1
            var assessDurationIdx = -1
            var assessLastAttemptIdx = -1
            var assessLatestPctIdx = -1
            var assessCutoffIdx = -1
            var assessPassIdx = -1
            var assessTotalQIdx = -1
            var assessIncorrectQIdx = -1
            var assessUnattemptedQIdx = -1
            var assessRetakesIdx = -1
            var assessMdoIdx = -1
            var assessDeptIdx = -1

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

            val assessmentList = ArrayList<UserAssessmentRecord>(2048)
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
                                isAssessmentReport = headers!!.any {
                                    it.equals("Assessment Name", ignoreCase = true) ||
                                    it.equals("Assessment_Name", ignoreCase = true) ||
                                    it.equals("Assessment Type", ignoreCase = true) ||
                                    it.equals("Assessment_Type", ignoreCase = true) ||
                                    it.equals("Cut off Percentage", ignoreCase = true) ||
                                    it.equals("Cut_off_Percentage", ignoreCase = true) ||
                                    it.equals("Latest Percentage Achieved", ignoreCase = true) ||
                                    it.equals("Latest_Percentage_Achieved", ignoreCase = true) ||
                                    it.equals("Total Questions", ignoreCase = true) ||
                                    it.equals("Total_Questions", ignoreCase = true) ||
                                    it.equals("Assessment Duration", ignoreCase = true)
                                }

                                hasProgressField = !isAssessmentReport && headers!!.any {
                                    it.equals("Content_Name", ignoreCase = true) ||
                                    it.equals("Course_Name", ignoreCase = true) ||
                                    it.equals("Content Name", ignoreCase = true) ||
                                    it.equals("Course Name", ignoreCase = true) ||
                                    it.equals("Content_Progress_Percentage", ignoreCase = true) ||
                                    it.equals("Content Progress Percentage", ignoreCase = true) ||
                                    it.equals("Progress", ignoreCase = true) ||
                                    it.equals("Progress_Percentage", ignoreCase = true)
                                }

                                userIdIdx = findColIndex(headers!!, listOf("User ID", "User_ID", "UserId", "User_Id", "userID"))
                                pnoIdx = findColIndex(headers!!, listOf("Employee Id", "Employee_Id", "empId", "PNO", "pno", "EmployeeId", "Pno", "User_PNO"))
                                phoneIdx = findColIndex(headers!!, listOf("Phone_Number", "Phone", "Mobile", "mobile", "Contact", "Phone_No", "User_Phone"))
                                nameIdx = findColIndex(headers!!, listOf("Full_Name", "Full Name", "Name", "User_Name", "Officer_Name", "Officer Name"))
                                desigIdx = findColIndex(headers!!, listOf("Designation", "Desig", "Pad", "Designation_Name", "Post_Title", "Role"))
                                postIdx = findColIndex(headers!!, listOf("Tag", "Posting", "Place of Posting", "Place_Of_Posting", "Posting Location", "Posting_Location", "Office Location", "Place"))
                                emailIdx = findColIndex(headers!!, listOf("Email", "email", "Mail", "Email_Address", "E mail", "E-mail"))
                                profileStatusIdx = findColIndex(headers!!, listOf("Profile_Status", "Profile Status", "ProfileStatus", "User_Profile_Status", "User Profile Status", "Verification_Status", "Verification Status", "User_Status", "User Status", "Status_Profile", "Profile"))
                                repDateIdx = findColIndex(headers!!, listOf("Report_Last_Generated_On", "Report Last Generated On", "Generated_On", "Report_Date", "Last_Generated_On"))

                                if (isAssessmentReport) {
                                    assessTestNameIdx = findColIndex(headers!!, listOf("Assessment Name", "Assessment_Name", "Assessment"))
                                    assessTypeIdx = findColIndex(headers!!, listOf("Assessment Type", "Assessment_Type"))
                                    assessProviderIdx = findColIndex(headers!!, listOf("Assessment/Content Provider", "Assessment Provider", "Content Provider", "Provider"))
                                    assessCourseNameIdx = findColIndex(headers!!, listOf("Course Name", "Course_Name", "Content Name", "Content_Name", "Course"))
                                    assessCourseIdIdx = findColIndex(headers!!, listOf("Course ID", "Course_Id", "CourseId", "Content ID"))
                                    assessDurationIdx = findColIndex(headers!!, listOf("Assessment Duration", "Duration", "Time"))
                                    assessLastAttemptIdx = findColIndex(headers!!, listOf("Last Attempted Date", "Last_Attempted_Date", "Attempted Date", "Attempt Date"))
                                    assessLatestPctIdx = findColIndex(headers!!, listOf("Latest Percentage Achieved", "Latest_Percentage_Achieved", "Percentage Achieved", "Latest Percentage"))
                                    assessCutoffIdx = findColIndex(headers!!, listOf("Cut off Percentage", "Cut_off_Percentage", "Cutoff Percentage", "Cutoff"))
                                    assessPassIdx = findColIndex(headers!!, listOf("Pass", "Passed", "Result", "Status"))
                                    assessTotalQIdx = findColIndex(headers!!, listOf("Total Questions", "Total_Questions", "Total Question"))
                                    assessIncorrectQIdx = findColIndex(headers!!, listOf("No of Incorrect Responses", "Incorrect Responses", "Incorrect", "Wrong Answers"))
                                    assessUnattemptedQIdx = findColIndex(headers!!, listOf("Unattempted Questions", "Unattempted", "Skipped"))
                                    assessRetakesIdx = findColIndex(headers!!, listOf("No of Retakes", "Retakes", "Retake Count"))
                                    assessMdoIdx = findColIndex(headers!!, listOf("MDO_Name", "MDO Name", "MDO", "Ministry"))
                                    assessDeptIdx = findColIndex(headers!!, listOf("Department", "Dept", "Organisation", "Organization"))
                                } else if (hasProgressField) {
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

                                val rawUserId = pool(getCell(row, userIdIdx))
                                val pno = extractCleanPnoFromCell(getCell(row, pnoIdx))
                                val phone = extractCleanPhoneFromCell(getCell(row, phoneIdx), getCell(row, pnoIdx))
                                val name = getCell(row, nameIdx)
                                val key = generateUserKey(pno, phone, name, lineIndex, rawUserId)
                                val desig = pool(cleanDesignation(getCell(row, desigIdx)))
                                val post = pool(cleanPosting(getCell(row, postIdx)))

                                if (isAssessmentReport) {
                                    val course = getCell(row, assessCourseNameIdx).ifEmpty { "General Training" }
                                    assessmentList.add(
                                        UserAssessmentRecord(
                                            userId = pool(getCell(row, userIdIdx)),
                                            fullName = pool(name),
                                            designation = pool(cleanDesignation(getCell(row, desigIdx))),
                                            email = pool(getCell(row, emailIdx)),
                                            phone = phone,
                                            pno = pno,
                                            assessmentName = pool(getCell(row, assessTestNameIdx).ifEmpty { "Assessment" }),
                                            assessmentType = pool(getCell(row, assessTypeIdx).ifEmpty { "Course Assessment" }),
                                            provider = pool(getCell(row, assessProviderIdx)),
                                            courseName = pool(course),
                                            courseId = pool(getCell(row, assessCourseIdIdx)),
                                            assessmentDuration = pool(getCell(row, assessDurationIdx).ifEmpty { "—" }),
                                            lastAttemptedDate = pool(getCell(row, assessLastAttemptIdx).ifEmpty { "—" }),
                                            latestPercentage = getCell(row, assessLatestPctIdx).replace("%", "").trim().toFloatOrNull() ?: 0f,
                                            cutoffPercentage = getCell(row, assessCutoffIdx).replace("%", "").trim().toFloatOrNull() ?: 0f,
                                            pass = pool(getCell(row, assessPassIdx).ifEmpty { "Yes" }),
                                            totalQuestions = getCell(row, assessTotalQIdx).toIntOrNull() ?: 0,
                                            incorrectResponses = getCell(row, assessIncorrectQIdx).toIntOrNull() ?: 0,
                                            unattemptedQuestions = getCell(row, assessUnattemptedQIdx).toIntOrNull() ?: 0,
                                            retakes = getCell(row, assessRetakesIdx).toIntOrNull() ?: 0,
                                            mdoName = pool(getCell(row, assessMdoIdx)),
                                            department = pool(getCell(row, assessDeptIdx)),
                                            reportDate = pool(extractedReportDate),
                                            profileStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
                                        )
                                    )
                                } else if (hasProgressField) {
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
                                            certificateId = certId,
                                            userId = pool(getCell(row, userIdIdx)),
                                            profileStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
                                        )
                                    } else {
                                        val isComp = status.equals("completed", true) || pctFloat >= 100f ||
                                                existing.status.equals("completed", true) || existing.progressPct >= 100f
                                        val bestPct = maxOf(pctFloat, existing.progressPct)
                                        val finalStatus = if (isComp) "Completed" else if (bestPct > 0f) "In-Progress" else "Not Started"
                                        val finalCompletedOn = if (existing.completedOn != "—") existing.completedOn else completedOn
                                        val parsedProfStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
                                        val finalProfStatus = if (existing.profileStatus.isNotEmpty()) existing.profileStatus else parsedProfStatus

                                        progressDedupMap[compositeKey] = existing.copy(
                                            progressPct = if (isComp) 100f else bestPct,
                                            status = pool(finalStatus),
                                            completedOn = pool(finalCompletedOn),
                                            certificateGenerated = if (isComp && (existing.certificateGenerated.equals("yes", true) || certGen.equals("yes", true))) "Yes" else existing.certificateGenerated,
                                            certificateId = if (existing.certificateId != "—") existing.certificateId else certId,
                                            profileStatus = finalProfStatus
                                        )
                                    }
                                } else {
                                    masterList.add(
                                        MasterOfficer(
                                            id = pool(getCell(row, userIdIdx).ifEmpty { "M_$lineIndex" }),
                                            canonicalKey = key,
                                            name = pool(name.ifEmpty { "Officer $lineIndex" }),
                                            designation = desig,
                                            posting = post,
                                            pno = pno,
                                            phone = phone,
                                            email = pool(getCell(row, emailIdx)),
                                            registrationDate = pool(getCell(row, regDateIdx).ifEmpty { "—" }),
                                            karmaPoints = pool(getCell(row, karmaIdx).ifEmpty { "0" }),
                                            profileStatus = pool(normalizeProfileStatus(getCell(row, profileStatusIdx)))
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
                return IngestResult.Error("Excel spreadsheet (.xlsx) contained no readable rows or headers")
            }

            if (isAssessmentReport) {
                return IngestResult.AssessmentData(assessmentList, extractedReportDate)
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

    private fun parseXlsxColumnLetterToIndex(cellRef: String?): Int {
        if (cellRef.isNullOrEmpty()) return -1
        var col = 0
        var found = false
        for (i in 0 until cellRef.length) {
            val c = cellRef[i]
            if (c in 'A'..'Z') {
                col = col * 26 + (c - 'A' + 1)
                found = true
            } else if (c in 'a'..'z') {
                col = col * 26 + (c - 'a' + 1)
                found = true
            } else {
                break
            }
        }
        return if (found) col - 1 else -1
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
        var cellCol = -1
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
                            val rAttr = parser.getAttributeValue(null, "r")
                            cellCol = parseXlsxColumnLetterToIndex(rAttr)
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
                            if (cellCol >= 0) {
                                while (currentRow.size < cellCol) {
                                    currentRow.add("")
                                }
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
                    karmaPoints = "0",
                    profileStatus = r.profileStatus
                )
            } else {
                val newPosting = if (existing.posting == "Not Assigned" && r.posting != "Not Assigned") r.posting else existing.posting
                val newProf = if (existing.profileStatus.isEmpty() && r.profileStatus.isNotEmpty()) r.profileStatus else existing.profileStatus
                if (newPosting != existing.posting || newProf != existing.profileStatus) {
                    officerMap[key] = existing.copy(posting = newPosting, profileStatus = newProf)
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
        // 1. Direct case-insensitive match (stripping BOM and quotes)
        for (c in candidates) {
            val idx = headers.indexOfFirst { it.trim().removePrefix("\uFEFF").replace("\"", "").equals(c, ignoreCase = true) }
            if (idx != -1) return idx
        }
        // 2. Normalized match (stripping whitespace, underscores, dashes, quotes)
        for (c in candidates) {
            val cNorm = c.replace("_", "").replace("-", "").replace(" ", "").lowercase()
            val idx = headers.indexOfFirst { h ->
                val hNorm = h.trim().removePrefix("\uFEFF").replace("\"", "").replace("_", "").replace("-", "").replace(" ", "").lowercase()
                hNorm == cNorm
            }
            if (idx != -1) return idx
        }
        // 3. Flexible heuristic matching for Profile_Status if candidate includes Profile
        if (candidates.any { it.contains("Profile", ignoreCase = true) }) {
            val idx = headers.indexOfFirst { h ->
                val hLower = h.lowercase().trim().removePrefix("\uFEFF").replace("\"", "")
                (hLower.contains("profile") && hLower.contains("status")) ||
                (hLower.contains("verification") && hLower.contains("status")) ||
                (hLower.contains("user") && hLower.contains("status")) ||
                (hLower.contains("profile") && hLower.contains("verified"))
            }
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

        return when {
            trimmedDigits.isEmpty() -> ""
            trimmedDigits.length <= 9 -> trimmedDigits.padStart(9, '0')
            else -> trimmedDigits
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

    fun normalizeProfileStatus(raw: String): String {
        val clean = raw.trim().uppercase()
        return when {
            clean.contains("NOT-VERIFIED") || clean.contains("NOT_VERIFIED") || clean.contains("NOT VERIFIED") || clean.contains("UNVERIFIED") || clean.contains("UN-VERIFIED") || clean.contains("NON-VERIFIED") || clean.contains("NON_VERIFIED") -> "NOT-VERIFIED"
            clean.contains("VERIFIED") -> "VERIFIED"
            clean == "YES" || clean == "TRUE" || clean == "1" || clean == "Y" -> "VERIFIED"
            clean == "NO" || clean == "FALSE" || clean == "0" || clean == "N" -> "NOT-VERIFIED"
            else -> raw.trim()
        }
    }

    fun generateUserKey(pno: String, phone: String, name: String, fallbackIdx: Int, userId: String = ""): String {
        return when {
            pno.isNotEmpty() -> "PNO_$pno"
            userId.isNotEmpty() -> "IGOT_$userId"
            phone.isNotEmpty() -> "PH_$phone"
            name.isNotEmpty() -> "NM_${name.filterNot { it.isWhitespace() }.lowercase()}"
            else -> "IDX_$fallbackIdx"
        }
    }
}

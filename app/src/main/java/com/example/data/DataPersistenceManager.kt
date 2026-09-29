package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.JsonReader
import com.example.model.MasterOfficer
import com.example.model.TrainingRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DataPersistenceManager {

    private const val PREFS_NAME = "igot_tool_prefs"
    private const val KEY_PROGRESS_URL = "key_progress_url"
    private const val KEY_MASTER_URL = "key_master_url"
    private const val KEY_FOLDER_URL = "key_folder_url"
    private const val KEY_LAST_TIMESTAMP = "key_last_timestamp"
    private const val KEY_ORIGINAL_REPORT_DATE = "key_original_report_date"
    private const val CACHE_FILE_NAME = "igot_cached_dataset.json"

    // Default to user's provided Google Drive links so they are instantly accessible
    const val DEFAULT_PROGRESS_URL = "https://drive.google.com/file/d/1v-IEOejWfUB7NLj6FmtCyCF4GwDW6WnP/view?usp=drivesdk"
    const val DEFAULT_MASTER_URL = "https://drive.google.com/file/d/1ng8AGw5MK6tJPa-JrDhr6HmkPNnzJ2WE/view?usp=sharing"
    const val DEFAULT_FOLDER_URL = ""

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveFolderUrl(context: Context, folderUrl: String) {
        getPrefs(context).edit().putString(KEY_FOLDER_URL, folderUrl).apply()
    }

    fun getFolderUrl(context: Context): String {
        return getPrefs(context).getString(KEY_FOLDER_URL, "") ?: ""
    }

    fun saveUrls(context: Context, progressUrl: String, masterUrl: String) {
        getPrefs(context).edit()
            .putString(KEY_PROGRESS_URL, progressUrl)
            .putString(KEY_MASTER_URL, masterUrl)
            .apply()
    }

    fun getUrls(context: Context): Pair<String, String> {
        val prefs = getPrefs(context)
        val p = prefs.getString(KEY_PROGRESS_URL, "") ?: ""
        val m = prefs.getString(KEY_MASTER_URL, "") ?: ""
        return if (p.isEmpty() && m.isEmpty()) {
            Pair(DEFAULT_PROGRESS_URL, DEFAULT_MASTER_URL)
        } else {
            Pair(p, m)
        }
    }

    fun getLastTimestamp(context: Context): String {
        return getPrefs(context).getString(KEY_LAST_TIMESTAMP, "") ?: ""
    }

    fun setLastTimestamp(context: Context, timestamp: String) {
        getPrefs(context).edit().putString(KEY_LAST_TIMESTAMP, timestamp).apply()
    }

    fun saveOriginalReportDate(context: Context, date: String) {
        if (date.isNotEmpty()) {
            getPrefs(context).edit().putString(KEY_ORIGINAL_REPORT_DATE, date).apply()
        }
    }

    fun getOriginalReportDate(context: Context): String {
        return getPrefs(context).getString(KEY_ORIGINAL_REPORT_DATE, "") ?: ""
    }

    fun generateCurrentTimestamp(): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return sdf.format(Date())
    }

    suspend fun saveDataset(
        context: Context,
        progress: List<TrainingRecord>,
        masters: List<MasterOfficer>,
        timestamp: String
    ) = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, CACHE_FILE_NAME)
            val tempFile = File(context.filesDir, "$CACHE_FILE_NAME.tmp")

            // Stream directly to file without allocating huge memory JSON trees!
            tempFile.bufferedWriter(Charsets.UTF_8, 65536).use { w ->
                w.write("{\"timestamp\":\"")
                w.write(escapeJson(timestamp))
                w.write("\",\"progress\":[\n")

                for (i in 0 until progress.size) {
                    if (i > 0) w.write(",\n")
                    val r = progress[i]
                    w.write("{\"id\":\"")
                    w.write(escapeJson(r.id))
                    w.write("\",\"u\":\"")
                    w.write(escapeJson(r.userKey))
                    w.write("\",\"n\":\"")
                    w.write(escapeJson(r.fullName))
                    w.write("\",\"d\":\"")
                    w.write(escapeJson(r.designation))
                    w.write("\",\"p\":\"")
                    w.write(escapeJson(r.posting))
                    w.write("\",\"pno\":\"")
                    w.write(escapeJson(r.pno))
                    w.write("\",\"ph\":\"")
                    w.write(escapeJson(r.phone))
                    w.write("\",\"e\":\"")
                    w.write(escapeJson(r.email))
                    w.write("\",\"c\":\"")
                    w.write(escapeJson(r.courseName))
                    w.write("\",\"pct\":")
                    w.write(r.progressPct.toString())
                    w.write(",\"s\":\"")
                    w.write(escapeJson(r.status))
                    w.write("\",\"co\":\"")
                    w.write(escapeJson(r.completedOn))
                    w.write("\",\"eo\":\"")
                    w.write(escapeJson(r.enrolledOn))
                    w.write("\",\"b\":\"")
                    w.write(escapeJson(r.batchName))
                    w.write("\",\"cg\":\"")
                    w.write(escapeJson(r.certificateGenerated))
                    w.write("\",\"ci\":\"")
                    w.write(escapeJson(r.certificateId))
                    w.write("\",\"dr\":\"")
                    w.write(escapeJson(r.duplicateReason))
                    w.write("\"}")
                }

                w.write("\n],\"masters\":[\n")

                for (i in 0 until masters.size) {
                    if (i > 0) w.write(",\n")
                    val m = masters[i]
                    w.write("{\"id\":\"")
                    w.write(escapeJson(m.id))
                    w.write("\",\"k\":\"")
                    w.write(escapeJson(m.canonicalKey))
                    w.write("\",\"n\":\"")
                    w.write(escapeJson(m.name))
                    w.write("\",\"d\":\"")
                    w.write(escapeJson(m.designation))
                    w.write("\",\"p\":\"")
                    w.write(escapeJson(m.posting))
                    w.write("\",\"pno\":\"")
                    w.write(escapeJson(m.pno))
                    w.write("\",\"ph\":\"")
                    w.write(escapeJson(m.phone))
                    w.write("\",\"e\":\"")
                    w.write(escapeJson(m.email))
                    w.write("\",\"rd\":\"")
                    w.write(escapeJson(m.registrationDate))
                    w.write("\",\"kp\":\"")
                    w.write(escapeJson(m.karmaPoints))
                    w.write("\"}")
                }

                w.write("\n]}")
            }

            if (tempFile.exists() && tempFile.length() > 0) {
                if (file.exists()) file.delete()
                tempFile.renameTo(file)
                setLastTimestamp(context, timestamp)
            }
        } catch (_: Exception) {}
    }

    suspend fun loadDataset(
        context: Context
    ): Triple<List<TrainingRecord>, List<MasterOfficer>, String>? = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, CACHE_FILE_NAME)
        if (!file.exists() || file.length() == 0L) return@withContext null

        try {
            var timestamp = ""
            val progressList = ArrayList<TrainingRecord>(4096)
            val mastersList = ArrayList<MasterOfficer>(2048)

            file.bufferedReader(Charsets.UTF_8, 65536).use { reader ->
                val jsonReader = JsonReader(reader)
                jsonReader.beginObject()
                while (jsonReader.hasNext()) {
                    when (jsonReader.nextName()) {
                        "timestamp" -> timestamp = jsonReader.nextString()
                        "progress" -> {
                            jsonReader.beginArray()
                            while (jsonReader.hasNext()) {
                                progressList.add(readTrainingRecord(jsonReader))
                            }
                            jsonReader.endArray()
                        }
                        "masters" -> {
                            jsonReader.beginArray()
                            while (jsonReader.hasNext()) {
                                mastersList.add(readMasterOfficer(jsonReader))
                            }
                            jsonReader.endArray()
                        }
                        else -> jsonReader.skipValue()
                    }
                }
                jsonReader.endObject()
            }

            if (progressList.isNotEmpty() || mastersList.isNotEmpty()) {
                Triple(progressList, mastersList, timestamp)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readTrainingRecord(reader: JsonReader): TrainingRecord {
        var id = ""
        var userKey = ""
        var fullName = ""
        var designation = "—"
        var posting = "Not Assigned"
        var pno = ""
        var phone = ""
        var email = ""
        var courseName = "Course"
        var progressPct = 0f
        var status = "Not Started"
        var completedOn = "—"
        var enrolledOn = "—"
        var batchName = "Main"
        var certificateGenerated = "No"
        var certificateId = "—"
        var duplicateReason = ""

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "id" -> id = reader.nextString()
                "u", "userKey" -> userKey = reader.nextString()
                "n", "fullName" -> fullName = CsvParser.pool(reader.nextString())
                "d", "designation" -> designation = CsvParser.pool(reader.nextString())
                "p", "posting" -> posting = CsvParser.pool(reader.nextString())
                "pno" -> pno = reader.nextString()
                "ph", "phone" -> phone = reader.nextString()
                "e", "email" -> email = CsvParser.pool(reader.nextString())
                "c", "courseName" -> courseName = CsvParser.pool(reader.nextString())
                "pct", "progressPct" -> progressPct = reader.nextDouble().toFloat()
                "s", "status" -> status = CsvParser.pool(reader.nextString())
                "co", "completedOn" -> completedOn = CsvParser.pool(reader.nextString())
                "eo", "enrolledOn" -> enrolledOn = CsvParser.pool(reader.nextString())
                "b", "batchName" -> batchName = CsvParser.pool(reader.nextString())
                "cg", "certificateGenerated" -> certificateGenerated = CsvParser.pool(reader.nextString())
                "ci", "certificateId" -> certificateId = CsvParser.pool(reader.nextString())
                "dr", "duplicateReason" -> duplicateReason = reader.nextString()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return TrainingRecord(
            id = id,
            userKey = userKey,
            fullName = fullName,
            designation = designation,
            posting = posting,
            pno = pno,
            phone = phone,
            email = email,
            courseName = courseName,
            progressPct = progressPct,
            status = status,
            completedOn = completedOn,
            enrolledOn = enrolledOn,
            batchName = batchName,
            certificateGenerated = certificateGenerated,
            certificateId = certificateId,
            duplicateReason = duplicateReason
        )
    }

    private fun readMasterOfficer(reader: JsonReader): MasterOfficer {
        var id = ""
        var canonicalKey = ""
        var name = ""
        var designation = "—"
        var posting = "Not Assigned"
        var pno = ""
        var phone = ""
        var email = ""
        var registrationDate = "—"
        var karmaPoints = "0"

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "id" -> id = reader.nextString()
                "k", "canonicalKey" -> canonicalKey = reader.nextString()
                "n", "name" -> name = CsvParser.pool(reader.nextString())
                "d", "designation" -> designation = CsvParser.pool(reader.nextString())
                "p", "posting" -> posting = CsvParser.pool(reader.nextString())
                "pno" -> pno = reader.nextString()
                "ph", "phone" -> phone = reader.nextString()
                "e", "email" -> email = CsvParser.pool(reader.nextString())
                "rd", "registrationDate" -> registrationDate = CsvParser.pool(reader.nextString())
                "kp", "karmaPoints" -> karmaPoints = CsvParser.pool(reader.nextString())
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return MasterOfficer(
            id = id,
            canonicalKey = canonicalKey,
            name = name,
            designation = designation,
            posting = posting,
            pno = pno,
            phone = phone,
            email = email,
            registrationDate = registrationDate,
            karmaPoints = karmaPoints
        )
    }

    suspend fun clearDataset(context: Context) = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, CACHE_FILE_NAME)
            if (file.exists()) file.delete()
            getPrefs(context).edit().remove(KEY_LAST_TIMESTAMP).apply()
        } catch (_: Exception) {}
    }

    private fun escapeJson(s: String): String {
        val sb = StringBuilder(s.length)
        for (i in 0 until s.length) {
            val c = s[i]
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (c < ' ') {
                        val t = "000" + Integer.toHexString(c.code)
                        sb.append("\\u" + t.substring(t.length - 4))
                    } else {
                        sb.append(c)
                    }
                }
            }
        }
        return sb.toString()
    }
}

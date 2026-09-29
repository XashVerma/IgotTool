package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

data class CloudDownloadResult(
    val file: File,
    val lastModifiedHeader: String? = null,
    val originalDateFormatted: String = ""
)

data class DriveFolderItem(
    val id: String,
    val name: String,
    val directUrl: String,
    val isProgressCandidate: Boolean,
    val isMasterCandidate: Boolean,
    val isAssessmentCandidate: Boolean = false
)

private data class StreamResult(
    val success: Boolean,
    val lastModifiedHeader: String? = null
)

object CloudSyncService {

    fun formatRemoteDate(rawDateStr: String?): String {
        if (rawDateStr.isNullOrBlank()) return ""
        return try {
            val parser = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", java.util.Locale.US)
            val date = parser.parse(rawDateStr)
            if (date != null) {
                val formatter = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm 'GMT'", java.util.Locale.US)
                formatter.timeZone = java.util.TimeZone.getTimeZone("GMT")
                formatter.format(date)
            } else {
                rawDateStr
            }
        } catch (_: Exception) {
            rawDateStr
        }
    }

    suspend fun downloadWithMeta(context: Context, rawUrl: String): Result<CloudDownloadResult> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL is empty"))
        }

        // Generate candidate URLs in order of probability
        val candidateUrls = buildCandidateUrls(trimmed)
        var lastException: Exception? = null

        for (candidateUrl in candidateUrls) {
            var tempFile: File? = null
            try {
                tempFile = File.createTempFile("cloud_sync_", ".tmp", context.cacheDir)
                val streamRes = downloadStreamToFileWithRedirects(candidateUrl, tempFile)
                if (streamRes.success && tempFile.length() > 0) {
                    // Check if response is Google Drive virus-scan / confirmation page
                    if (isHtmlFile(tempFile)) {
                        val htmlContent = readHeadOfFile(tempFile, 8192)
                        if (htmlContent.contains("uc-download-link") || (htmlContent.contains("confirm=") && htmlContent.contains("drive.google.com"))) {
                            val confirmUrl = extractGoogleDriveConfirmUrl(htmlContent, candidateUrl)
                            if (confirmUrl != null) {
                                tempFile.delete()
                                tempFile = File.createTempFile("cloud_sync_confirmed_", ".tmp", context.cacheDir)
                                val confRes = downloadStreamToFileWithRedirects(confirmUrl, tempFile)
                                if (confRes.success && !isHtmlFile(tempFile)) {
                                    val formatted = formatRemoteDate(confRes.lastModifiedHeader)
                                    return@withContext Result.success(CloudDownloadResult(tempFile, confRes.lastModifiedHeader, formatted))
                                }
                            }
                        }

                        if (isHtmlSignInPage(htmlContent)) {
                            lastException = Exception("Access Denied: Google Drive file is private. Set link sharing to 'Anyone with the link can view'.")
                        } else {
                            lastException = Exception("URL returned a web page instead of dataset file. Ensure link sharing is public.")
                        }
                        tempFile.delete()
                        continue
                    }

                    val formatted = formatRemoteDate(streamRes.lastModifiedHeader)
                    return@withContext Result.success(CloudDownloadResult(tempFile, streamRes.lastModifiedHeader, formatted))
                } else {
                    tempFile.delete()
                }
            } catch (e: Exception) {
                tempFile?.delete()
                lastException = e
            }
        }

        Result.failure(
            lastException ?: Exception("Could not fetch data from cloud URL. Please check sharing permissions and link format.")
        )
    }

    suspend fun downloadToFile(context: Context, rawUrl: String): Result<File> = withContext(Dispatchers.IO) {
        downloadWithMeta(context, rawUrl).map { it.file }
    }

    /**
     * Backward-compatible helper for smaller text responses or callers expecting String.
     */
    suspend fun fetchCsvFromUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL is empty"))
        }

        val candidateUrls = buildCandidateUrls(trimmed)
        var lastException: Exception? = null

        for (candidateUrl in candidateUrls) {
            try {
                val tempFile = File.createTempFile("csv_fetch_", ".tmp")
                try {
                    val res = downloadStreamToFileWithRedirects(candidateUrl, tempFile)
                    if (res.success && tempFile.length() > 0) {
                        if (!isHtmlFile(tempFile)) {
                            val content = tempFile.bufferedReader(Charsets.UTF_8).use { it.readText() }
                            return@withContext Result.success(content)
                        }
                    }
                } finally {
                    tempFile.delete()
                }
            } catch (e: Exception) {
                lastException = e
            }
        }

        Result.failure(lastException ?: Exception("Failed to fetch CSV from URL"))
    }

    private fun buildCandidateUrls(rawUrl: String): List<String> {
        val list = mutableListOf<String>()

        // 1. Published Google Sheet: https://docs.google.com/spreadsheets/d/e/{publishedId}/pubhtml or /pub?output=csv
        val pubPattern = Pattern.compile("/spreadsheets/d/e/([a-zA-Z0-9-_]+)")
        val pubMatcher = pubPattern.matcher(rawUrl)
        if (pubMatcher.find()) {
            val pubId = pubMatcher.group(1)
            val gid = extractGid(rawUrl)
            val gidParam = if (gid.isNotEmpty()) "&gid=$gid" else ""
            list.add("https://docs.google.com/spreadsheets/d/e/$pubId/pub?output=csv$gidParam")
            return list
        }

        // Extract ID from Google Sheet or Google Drive URL
        val id = extractDriveOrSheetId(rawUrl)
        val gid = extractGid(rawUrl)
        val gidParam = if (gid.isNotEmpty()) "&gid=$gid" else "&gid=0"

        if (id != null) {
            val isDriveFile = rawUrl.contains("/file/d/") ||
                    rawUrl.contains("drive.google.com/file") ||
                    rawUrl.contains("open?id=") ||
                    rawUrl.contains("uc?id=")

            if (isDriveFile) {
                // If it's an uploaded file in Google Drive, prioritize direct download links!
                list.add("https://drive.usercontent.google.com/download?id=$id&export=download&authuser=0")
                list.add("https://drive.google.com/uc?export=download&id=$id&confirm=t")
                list.add("https://docs.google.com/spreadsheets/d/$id/export?format=csv$gidParam")
            } else {
                // If it's a native Google Sheet:
                list.add("https://docs.google.com/spreadsheets/d/$id/export?format=csv$gidParam")
                list.add("https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv$gidParam")
                list.add("https://drive.usercontent.google.com/download?id=$id&export=download&authuser=0")
                list.add("https://drive.google.com/uc?export=download&id=$id&confirm=t")
            }
        }

        // Fallback: the raw URL itself
        if (!list.contains(rawUrl)) {
            list.add(rawUrl)
        }

        return list
    }

    private fun extractDriveOrSheetId(url: String): String? {
        // Pattern 1: /spreadsheets/d/{id}
        val sheetPattern = Pattern.compile("/spreadsheets/d/([a-zA-Z0-9-_]+)")
        val sm = sheetPattern.matcher(url)
        if (sm.find()) {
            val id = sm.group(1)
            if (id != "e") return id
        }

        // Pattern 2: /file/d/{id}
        val filePattern = Pattern.compile("/file/d/([a-zA-Z0-9-_]+)")
        val fm = filePattern.matcher(url)
        if (fm.find()) return fm.group(1)

        // Pattern 3: id={id} or open?id={id}
        val idParamPattern = Pattern.compile("[?&]id=([a-zA-Z0-9-_]+)")
        val pm = idParamPattern.matcher(url)
        if (pm.find()) return pm.group(1)

        // Pattern 4: direct ID if user just pasted an alphanumeric string
        if (url.length in 25..55 && url.matches(Regex("^[a-zA-Z0-9-_]+$"))) {
            return url
        }

        return null
    }

    private fun extractGid(url: String): String {
        val gidPattern = Pattern.compile("[#&?]gid=([0-9]+)")
        val m = gidPattern.matcher(url)
        return if (m.find()) m.group(1) else ""
    }

    private fun downloadStreamToFileWithRedirects(startUrl: String, targetFile: File, maxRedirects: Int = 10): StreamResult {
        var currentUrl = startUrl
        var redirects = 0
        var cookies: String? = null

        while (redirects < maxRedirects) {
            val url = URL(currentUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false // Manually track redirects to preserve cookies
            connection.connectTimeout = 30000
            connection.readTimeout = 30000
            connection.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
            )
            connection.setRequestProperty("Accept", "text/csv,text/plain,application/csv,application/octet-stream,*/*")

            if (cookies != null) {
                connection.setRequestProperty("Cookie", cookies)
            }

            val responseCode = connection.responseCode

            // Collect cookies across redirect hops
            val cookieHeader = connection.headerFields["Set-Cookie"]
            if (!cookieHeader.isNullOrEmpty()) {
                val newCookies = cookieHeader.joinToString("; ") { it.split(";")[0] }
                cookies = if (cookies == null) newCookies else "$cookies; $newCookies"
            }

            if (responseCode in 300..399) {
                val location = connection.getHeaderField("Location") ?: return StreamResult(false)
                currentUrl = if (location.startsWith("http://") || location.startsWith("https://")) {
                    location
                } else {
                    URL(url, location).toString()
                }
                connection.disconnect()
                redirects++
                continue
            }

            if (responseCode in 200..299) {
                val lm = connection.getHeaderField("Last-Modified") ?: connection.getHeaderField("Date")
                // Stream directly to file with 32KB buffer without loading into memory!
                FileOutputStream(targetFile).use { fos ->
                    BufferedOutputStream(fos, 32768).use { bos ->
                        val buffer = ByteArray(32768)
                        val bis = BufferedInputStream(connection.inputStream, 32768)
                        var bytesRead: Int
                        while (bis.read(buffer).also { bytesRead = it } != -1) {
                            bos.write(buffer, 0, bytesRead)
                        }
                        bos.flush()
                    }
                }
                connection.disconnect()
                val ok = targetFile.exists() && targetFile.length() > 0
                return StreamResult(ok, lm)
            }

            connection.disconnect()
            return StreamResult(false)
        }

        return StreamResult(false)
    }

    private fun isHtmlFile(file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        val header = readHeadOfFile(file, 512).lowercase().trim()
        return header.startsWith("<!doctype html") || header.startsWith("<html")
    }

    private fun readHeadOfFile(file: File, maxBytes: Int): String {
        return try {
            file.inputStream().use { stream ->
                val buf = ByteArray(maxBytes)
                val n = stream.read(buf)
                if (n > 0) String(buf, 0, n, Charsets.UTF_8) else ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractGoogleDriveConfirmUrl(html: String, originalUrl: String): String? {
        val linkPattern = Pattern.compile("id=[\"']uc-download-link[\"'][^>]*href=[\"']([^\"']+)[\"']")
        val linkMatcher = linkPattern.matcher(html)
        if (linkMatcher.find()) {
            val href = linkMatcher.group(1).replace("&amp;", "&")
            return if (href.startsWith("http")) href else "https://drive.google.com$href"
        }

        val confirmPattern = Pattern.compile("confirm=([a-zA-Z0-9-_]+)")
        val confirmMatcher = confirmPattern.matcher(html)
        if (confirmMatcher.find()) {
            val token = confirmMatcher.group(1)
            return if (originalUrl.contains("?")) "$originalUrl&confirm=$token" else "$originalUrl?confirm=$token"
        }

        return null
    }

    private fun isHtmlSignInPage(content: String): Boolean {
        val s = content.take(1000).lowercase()
        return (s.contains("<html") || s.contains("<!doctype")) &&
                (s.contains("sign in") || s.contains("accounts.google.com") || s.contains("servicelogin") || s.contains("denied"))
    }

    fun extractDriveFolderId(url: String): String? {
        val trimmed = url.trim()
        val p1 = Pattern.compile("/folders/([a-zA-Z0-9-_]+)")
        val m1 = p1.matcher(trimmed)
        if (m1.find()) return m1.group(1)

        val p2 = Pattern.compile("embeddedfolderview\\?id=([a-zA-Z0-9-_]+)")
        val m2 = p2.matcher(trimmed)
        if (m2.find()) return m2.group(1)

        val p3 = Pattern.compile("[?&]id=([a-zA-Z0-9-_]+)")
        val m3 = p3.matcher(trimmed)
        if (m3.find() && trimmed.contains("folder", ignoreCase = true)) return m3.group(1)

        if (trimmed.length in 25..55 && trimmed.matches(Regex("^[a-zA-Z0-9-_]+$"))) {
            return trimmed
        }
        return null
    }

    fun isLikelyProgressName(name: String): Boolean {
        val lower = name.lowercase()
        return (lower.contains("progress") || lower.contains("consumption") || lower.contains("content") || lower.contains("course") || lower.contains("training") || lower.contains("enrollment") || lower.contains("track")) && !lower.contains("assessment")
    }

    fun isLikelyMasterName(name: String): Boolean {
        val lower = name.lowercase()
        return (lower.contains("master") || lower.contains("userreport") || lower.contains("officer") || lower.contains("directory") || lower.contains("user") || lower.contains("emp") || lower.contains("pno")) && !lower.contains("assessment")
    }

    fun isLikelyAssessmentName(name: String): Boolean {
        val lower = name.lowercase()
        return lower.contains("assessment") || lower.contains("quiz") || lower.contains("test") || lower.contains("score") || lower.contains("result")
    }

    suspend fun fetchFilesInDriveFolder(folderUrlOrId: String): Result<List<DriveFolderItem>> = withContext(Dispatchers.IO) {
        val folderId = extractDriveFolderId(folderUrlOrId) ?: folderUrlOrId.trim()
        if (folderId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid Google Drive folder link or ID"))
        }

        val candidates = listOf(
            "https://drive.google.com/embeddedfolderview?id=$folderId#list",
            "https://drive.google.com/embeddedfolderview?id=$folderId#grid",
            "https://drive.google.com/drive/folders/$folderId"
        )

        val itemsMap = LinkedHashMap<String, DriveFolderItem>()

        for (candidateUrl in candidates) {
            try {
                val conn = URL(candidateUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                conn.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
                )
                conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*")

                val code = conn.responseCode
                if (code in 200..299) {
                    val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }

                    // 1. Google Drive embedded folder flip-entry-title matching (handles nested visual/icon tags)
                    val flipPattern = Pattern.compile("""/file/d/([a-zA-Z0-9_-]+)/[^\"]*.*?class=[\"']flip-entry-title[\"']>([^<]+)<""", Pattern.DOTALL)
                    val flipMatcher = flipPattern.matcher(html)
                    while (flipMatcher.find()) {
                        val fileId = flipMatcher.group(1)
                        val fileName = flipMatcher.group(2)?.trim() ?: ""
                        if (!fileId.isNullOrEmpty() && fileName.isNotEmpty() && !itemsMap.containsKey(fileId)) {
                            val directUrl = "https://drive.usercontent.google.com/download?id=$fileId&export=download&authuser=0"
                            itemsMap[fileId] = DriveFolderItem(fileId, fileName, directUrl, isLikelyProgressName(fileName), isLikelyMasterName(fileName), isLikelyAssessmentName(fileName))
                        }
                    }

                    // 2. id="entry-{id}" followed by flip-entry-title
                    val entryPattern = Pattern.compile("""id=[\"']entry-([a-zA-Z0-9_-]+)[\"'][^\"]*.*?class=[\"']flip-entry-title[\"']>([^<]+)<""", Pattern.DOTALL)
                    val entryMatcher = entryPattern.matcher(html)
                    while (entryMatcher.find()) {
                        val fileId = entryMatcher.group(1)
                        val fileName = entryMatcher.group(2)?.trim() ?: ""
                        if (!fileId.isNullOrEmpty() && fileName.isNotEmpty() && !itemsMap.containsKey(fileId)) {
                            val directUrl = "https://drive.usercontent.google.com/download?id=$fileId&export=download&authuser=0"
                            itemsMap[fileId] = DriveFolderItem(fileId, fileName, directUrl, isLikelyProgressName(fileName), isLikelyMasterName(fileName), isLikelyAssessmentName(fileName))
                        }
                    }

                    // 3. Fallback direct regex: /file/d/{id}/view
                    val filePattern = Pattern.compile("""/file/d/([a-zA-Z0-9-_]+)/[^"]*"[^>]*>([^<]+)<""")
                    val matcher = filePattern.matcher(html)
                    while (matcher.find()) {
                        val fileId = matcher.group(1)
                        val fileName = matcher.group(2)?.trim() ?: ""
                        if (!fileId.isNullOrEmpty() && fileName.isNotEmpty() && !itemsMap.containsKey(fileId)) {
                            val directUrl = "https://drive.usercontent.google.com/download?id=$fileId&export=download&authuser=0"
                            itemsMap[fileId] = DriveFolderItem(fileId, fileName, directUrl, isLikelyProgressName(fileName), isLikelyMasterName(fileName), isLikelyAssessmentName(fileName))
                        }
                    }

                    // 4. Script JSON array parsing: ["ID", null, "Name.csv"] or ["ID", "Name.xlsx"]
                    val jsonPattern = Pattern.compile("""\["([a-zA-Z0-9-_]{25,})",\s*(?:null|\[.*?\]),\s*"([^"\\]+\.(?:csv|xlsx|xls|tsv))"""", Pattern.CASE_INSENSITIVE)
                    val jsonMatcher = jsonPattern.matcher(html)
                    while (jsonMatcher.find()) {
                        val fileId = jsonMatcher.group(1)
                        val fileName = jsonMatcher.group(2)?.trim() ?: ""
                        if (!fileId.isNullOrEmpty() && fileName.isNotEmpty() && !itemsMap.containsKey(fileId)) {
                            val directUrl = "https://drive.usercontent.google.com/download?id=$fileId&export=download&authuser=0"
                            itemsMap[fileId] = DriveFolderItem(fileId, fileName, directUrl, isLikelyProgressName(fileName), isLikelyMasterName(fileName), isLikelyAssessmentName(fileName))
                        }
                    }

                    if (itemsMap.isNotEmpty()) {
                        break
                    }
                }
            } catch (_: Exception) {}
        }

        if (itemsMap.isNotEmpty()) {
            Result.success(itemsMap.values.toList())
        } else {
            Result.failure(Exception("Could not find public spreadsheet files in this folder. Make sure link sharing is 'Anyone with the link can view'."))
        }
    }
}

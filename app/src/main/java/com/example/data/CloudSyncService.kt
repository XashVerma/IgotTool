package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

object CloudSyncService {

    suspend fun downloadToFile(context: Context, rawUrl: String): Result<File> = withContext(Dispatchers.IO) {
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
                val success = downloadStreamToFileWithRedirects(candidateUrl, tempFile)
                if (success && tempFile.length() > 0) {
                    // Check if response is Google Drive virus-scan / confirmation page
                    if (isHtmlFile(tempFile)) {
                        val htmlContent = readHeadOfFile(tempFile, 8192)
                        if (htmlContent.contains("uc-download-link") || (htmlContent.contains("confirm=") && htmlContent.contains("drive.google.com"))) {
                            val confirmUrl = extractGoogleDriveConfirmUrl(htmlContent, candidateUrl)
                            if (confirmUrl != null) {
                                tempFile.delete()
                                tempFile = File.createTempFile("cloud_sync_confirmed_", ".tmp", context.cacheDir)
                                if (downloadStreamToFileWithRedirects(confirmUrl, tempFile) && !isHtmlFile(tempFile)) {
                                    return@withContext Result.success(tempFile)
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

                    return@withContext Result.success(tempFile)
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
                    val ok = downloadStreamToFileWithRedirects(candidateUrl, tempFile)
                    if (ok && tempFile.length() > 0) {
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

    private fun downloadStreamToFileWithRedirects(startUrl: String, targetFile: File, maxRedirects: Int = 10): Boolean {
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
                val location = connection.getHeaderField("Location") ?: return false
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
                return targetFile.exists() && targetFile.length() > 0
            }

            connection.disconnect()
            return false
        }

        return false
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
}

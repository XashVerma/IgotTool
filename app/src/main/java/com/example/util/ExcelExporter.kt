package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.CourseStat
import com.example.model.LearnerStat
import com.example.model.MatrixOfficerRow
import com.example.model.TrainingRecord
import com.example.ui.dialogs.CourseExportColumn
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

    fun areLearnersEqualScore(l1: LearnerStat, l2: LearnerStat, criteriaLabel: String): Boolean {
        val isBalanced = criteriaLabel.contains("Balanced", true) || criteriaLabel.contains("संतुलित", true) || criteriaLabel.contains("Quality", true)
        val isPasses = criteriaLabel.contains("Passes", true) || criteriaLabel.contains("उत्तीर्ण", true)
        val isPassRate = criteriaLabel.contains("Percentage", true) || criteriaLabel.contains("प्रतिशत", true) || criteriaLabel.contains("Rate", true)

        return if (isBalanced) {
            Math.abs(l1.performanceScore - l2.performanceScore) < 0.15f ||
                (l1.completedCount == l2.completedCount && l1.passedCount == l2.passedCount && l1.failedCount == l2.failedCount && Math.abs(l1.avgScore - l2.avgScore) < 0.1f)
        } else if (isPasses) {
            l1.passedCount == l2.passedCount && l1.completedCount == l2.completedCount && Math.abs(l1.avgScore - l2.avgScore) < 0.1f
        } else if (isPassRate) {
            l1.passRate == l2.passRate && l1.passedCount == l2.passedCount && l1.completedCount == l2.completedCount
        } else {
            // COMPLETED_COURSES
            l1.completedCount == l2.completedCount && l1.passedCount == l2.passedCount && l1.failedCount == l2.failedCount && Math.abs(l1.avgScore - l2.avgScore) < 0.1f
        }
    }

    /**
     * Exports Top Active Officers to a genuine OpenXML (.xlsx) file with customizable ranking criteria and parameters.
     */
    fun exportTopLearnersToXlsx(
        context: Context,
        fileName: String = "IgotTool_Top_Active_Officers.xlsx",
        learners: List<LearnerStat>,
        limit: Int = 50,
        criteriaLabel: String = "Most Completed Courses",
        includePosting: Boolean = true,
        includeExams: Boolean = true,
        includePassRate: Boolean = true,
        includeAvgScore: Boolean = true,
        includePno: Boolean = true,
        selectedCourses: List<String> = emptyList(),
        selectedPostings: List<String> = emptyList(),
        activeStatusTiles: List<String> = emptyList()
    ): String {
        val finalFileName = if (fileName.endsWith(".xlsx", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.xlsx"
        val tempFile = File(context.cacheDir, finalFileName)

        val deduplicatedLearners = learners.distinctBy { l ->
            val p = l.pno.trim()
            if (p.isNotEmpty()) "PNO_$p"
            else {
                val u = l.userId.trim()
                if (u.isNotEmpty()) "IGOT_$u"
                else {
                    val ph = l.phone.trim()
                    if (ph.isNotEmpty()) "PH_${if (ph.length >= 10) ph.takeLast(10) else ph}"
                    else {
                        val nm = l.name.trim().lowercase().filterNot { it.isWhitespace() }
                        if (nm.isNotEmpty()) "NM_$nm" else l.key
                    }
                }
            }
        }
        val targetList = if (limit > 0) deduplicatedLearners.take(limit) else deduplicatedLearners

        try {
            FileOutputStream(tempFile).use { fos ->
                writeTopLearnersXlsx(
                    fos,
                    targetList,
                    criteriaLabel = criteriaLabel,
                    includePosting = includePosting,
                    includeExams = includeExams,
                    includePassRate = includePassRate,
                    includeAvgScore = includeAvgScore,
                    includePno = includePno,
                    selectedCourses = selectedCourses,
                    selectedPostings = selectedPostings,
                    activeStatusTiles = activeStatusTiles
                )
            }
            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_XLSX)
        } catch (e: Exception) {
            return "Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    private fun wrapTextLines(text: String, paint: android.graphics.Paint, maxWidth: Float): List<String> {
        if (text.isBlank() || paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current.append(if (current.isEmpty()) w else " $w")
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    current = StringBuilder(w)
                } else {
                    lines.add(w)
                }
            }
        }
        if (current.isNotEmpty()) {
            lines.add(current.toString())
        }
        return lines
    }

    /**
     * Exports Top Active Officers to a visual Infographic PDF document with customizable parameters and ranking basis.
     */
    fun exportTopLearnersToPdf(
        context: Context,
        fileName: String = "IgotTool_Top_Active_Officers_Infographic.pdf",
        learners: List<LearnerStat>,
        limit: Int = 50,
        criteriaLabel: String = "Most Completed Courses",
        includePosting: Boolean = true,
        includeExams: Boolean = true,
        includePassRate: Boolean = true,
        includeAvgScore: Boolean = true,
        includePno: Boolean = true,
        selectedCourses: List<String> = emptyList(),
        selectedPostings: List<String> = emptyList(),
        activeStatusTiles: List<String> = emptyList()
    ): String {
        val finalFileName = if (fileName.endsWith(".pdf", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.pdf"
        val tempFile = File(context.cacheDir, finalFileName)

        val deduplicatedLearners = learners.distinctBy { l ->
            val p = l.pno.trim()
            if (p.isNotEmpty()) "PNO_$p"
            else {
                val u = l.userId.trim()
                if (u.isNotEmpty()) "IGOT_$u"
                else {
                    val ph = l.phone.trim()
                    if (ph.isNotEmpty()) "PH_${if (ph.length >= 10) ph.takeLast(10) else ph}"
                    else {
                        val nm = l.name.trim().lowercase().filterNot { it.isWhitespace() }
                        if (nm.isNotEmpty()) "NM_$nm" else l.key
                    }
                }
            }
        }
        val targetList = if (limit > 0) deduplicatedLearners.take(limit) else deduplicatedLearners

        val denseRanks = IntArray(targetList.size)
        var curDenseRank = 1
        for (i in targetList.indices) {
            if (i == 0) {
                denseRanks[i] = 1
            } else {
                if (areLearnersEqualScore(targetList[i], targetList[i - 1], criteriaLabel)) {
                    denseRanks[i] = denseRanks[i - 1]
                } else {
                    curDenseRank++
                    denseRanks[i] = curDenseRank
                }
            }
        }
        val goldOfficers = targetList.filterIndexed { index, _ -> denseRanks[index] == 1 }
        val silverOfficers = targetList.filterIndexed { index, _ -> denseRanks[index] == 2 }
        val bronzeOfficers = targetList.filterIndexed { index, _ -> denseRanks[index] == 3 }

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
                textSize = 9f
                isAntiAlias = true
            }
            val linePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }
            val graySub = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(100, 116, 139)
                textSize = 8f
                isAntiAlias = true
            }

            // Dedicated immutable paints for table rendering (Prevents any color pollution)
            val tableTextPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(30, 41, 59) // Dark Slate #1E293B
                textSize = 7.5f
                isAntiAlias = true
            }
            val tableBoldPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(15, 23, 42) // Dark Navy #0F172A
                textSize = 7.8f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val headerColPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(15, 23, 42) // Dark Navy #0F172A
                textSize = 7.5f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val greenExamPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(5, 150, 105) // Emerald #059669
                textSize = 7.5f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val redExamPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(225, 29, 72) // Rose #E11D48
                textSize = 7.5f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val grayMutedPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(100, 116, 139) // Slate-500 #64748B
                textSize = 7.2f
                isAntiAlias = true
            }
            val rankNumPaint = android.graphics.Paint().apply {
                textSize = 8f
                isFakeBoldText = true
                isAntiAlias = true
            }

            // Top Header Banner with Selected Filters indicator
            val headerTitleText = if (selectedCourses.isNotEmpty()) {
                if (selectedCourses.size <= 2) {
                    "iGOT Karmayogi • Top Officers • Course: ${selectedCourses.joinToString(", ")}"
                } else {
                    "iGOT Karmayogi • Top Active Officers • Selected ${selectedCourses.size} Courses"
                }
            } else if (selectedPostings.isNotEmpty()) {
                "iGOT Karmayogi • Top Active Officers • ${selectedPostings.joinToString(", ")}"
            } else if (activeStatusTiles.isNotEmpty()) {
                "iGOT Karmayogi • Top Active Officers • ${activeStatusTiles.joinToString(", ")}"
            } else {
                "iGOT Karmayogi • Top Active Learners Honor Roll • District Basti"
            }

            val titleLines = wrapTextLines(headerTitleText, titlePaint, 535f)
            val headerHeight = if (titleLines.size > 1) 74f else 64f
            canvas.drawRect(0f, 0f, 595f, headerHeight, headerBg)
            canvas.drawRect(0f, headerHeight, 595f, headerHeight + 3f, accentPaint)

            var tY = if (titleLines.size > 1) 22f else 30f
            for (tLine in titleLines) {
                canvas.drawText(tLine, 30f, tY, titlePaint)
                tY += 17f
            }

            val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            val dateStr = sdf.format(Date())
            val subY = if (titleLines.size > 1) 58f else 48f
            canvas.drawText("Uttar Pradesh Police, District Basti • Ranked by $criteriaLabel • Top ${targetList.size} Officers • $dateStr", 30f, subY, subPaint)

            var y = headerHeight + 12f

            // Dedicated Active Filter Pill Banner when filters are selected
            val hasActiveFilters = selectedCourses.isNotEmpty() || selectedPostings.isNotEmpty() || activeStatusTiles.isNotEmpty()
            if (hasActiveFilters) {
                val filterBannerBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(238, 242, 255) } // Indigo 50
                val filterBannerBorder = android.graphics.Paint().apply { color = android.graphics.Color.rgb(199, 210, 254); style = android.graphics.Paint.Style.STROKE; strokeWidth = 1f; isAntiAlias = true }
                val filterBannerText = android.graphics.Paint().apply { color = android.graphics.Color.rgb(49, 46, 129); textSize = 7.8f; isFakeBoldText = true; isAntiAlias = true }

                val bannerParts = mutableListOf<String>()
                if (selectedCourses.isNotEmpty()) {
                    bannerParts.add("Course: ${selectedCourses.joinToString(", ")}")
                }
                if (selectedPostings.isNotEmpty()) {
                    bannerParts.add("Posting: ${selectedPostings.joinToString(", ")}")
                }
                if (activeStatusTiles.isNotEmpty()) {
                    bannerParts.add("Status: ${activeStatusTiles.joinToString(", ")}")
                }
                val rawBannerText = "🎯 ACTIVE FILTERS: ${bannerParts.joinToString("  |  ")}  •  Ranked on Filtered Scope"
                val bannerLines = wrapTextLines(rawBannerText, filterBannerText, 515f)
                val bannerHeight = (bannerLines.size * 12f + 8f).coerceAtLeast(20f)

                canvas.drawRoundRect(30f, y, 565f, y + bannerHeight, 4f, 4f, filterBannerBg)
                canvas.drawRoundRect(30f, y, 565f, y + bannerHeight, 4f, 4f, filterBannerBorder)

                var lineY = y + 11.5f
                for (bLine in bannerLines) {
                    canvas.drawText(bLine, 38f, lineY, filterBannerText)
                    lineY += 12f
                }
                y += bannerHeight + 6f
            } else {
                y += 6f
            }

            // Top 3 Podium Cards - Grouped by Score Tiers with Employee Counts
            if (targetList.isNotEmpty()) {
                val cardWidth = 168f
                val cardHeight = 88f
                val gap = 12f
                val startX = 30f

                val tierOfficersList = listOf(goldOfficers, silverOfficers, bronzeOfficers)
                val tierTitles = listOf(
                    "1st • GOLD (${goldOfficers.size})",
                    "2nd • SILVER (${silverOfficers.size})",
                    "3rd • BRONZE (${bronzeOfficers.size})"
                )

                // Rich metallic gradients and color themes:
                val gradTopColors = listOf(
                    android.graphics.Color.rgb(255, 251, 235), // Gold top: #FFFBEB
                    android.graphics.Color.rgb(248, 250, 252), // Silver top: #F8FAFC
                    android.graphics.Color.rgb(255, 247, 237)  // Bronze top: #FFF7ED
                )
                val gradBottomColors = listOf(
                    android.graphics.Color.rgb(254, 240, 138), // Gold bot: #FEF08A
                    android.graphics.Color.rgb(226, 232, 240), // Silver bot: #E2E8F0
                    android.graphics.Color.rgb(254, 215, 170)  // Bronze bot: #FED7AA
                )
                val borderColors = listOf(
                    android.graphics.Color.rgb(217, 119, 6),   // Gold border: #D97706
                    android.graphics.Color.rgb(148, 163, 184), // Silver border: #94A3B8
                    android.graphics.Color.rgb(194, 65, 12)    // Bronze border: #C2410C
                )
                val bannerBgColors = listOf(
                    android.graphics.Color.rgb(180, 83, 9),    // Gold banner: #B45309
                    android.graphics.Color.rgb(71, 85, 105),   // Silver banner: #475569
                    android.graphics.Color.rgb(154, 52, 18)    // Bronze banner: #9A3412
                )
                val badgePillBgs = listOf(
                    android.graphics.Color.rgb(245, 158, 11),  // Gold badge fill: #F59E0B
                    android.graphics.Color.rgb(100, 116, 139), // Silver badge fill: #64748B
                    android.graphics.Color.rgb(217, 119, 6)    // Bronze badge fill: #D97706
                )
                val medalSymbols = listOf("🥇", "🥈", "🥉")

                for (idx in 0 until 3) {
                    val tierOfficers = tierOfficersList[idx]
                    val x = startX + idx * (cardWidth + gap)

                    // 1. Subtle drop shadow for depth
                    val shadowPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.argb(25, 0, 0, 0)
                    }
                    canvas.drawRoundRect(x + 1.5f, y + 2f, x + cardWidth + 1.5f, y + cardHeight + 2f, 8f, 8f, shadowPaint)

                    // 2. Linear metallic gradient card background
                    val gradient = android.graphics.LinearGradient(
                        x, y, x, y + cardHeight,
                        gradTopColors[idx], gradBottomColors[idx],
                        android.graphics.Shader.TileMode.CLAMP
                    )
                    val cardBgPaint = android.graphics.Paint().apply {
                        shader = gradient
                        isAntiAlias = true
                    }
                    canvas.drawRoundRect(x, y, x + cardWidth, y + cardHeight, 8f, 8f, cardBgPaint)

                    // 3. Card outline border
                    val cardBorder = android.graphics.Paint().apply {
                        color = borderColors[idx]
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = if (idx == 0) 1.8f else 1.2f
                        isAntiAlias = true
                    }
                    canvas.drawRoundRect(x, y, x + cardWidth, y + cardHeight, 8f, 8f, cardBorder)

                    // 4. Top header badge bar (Crown / Medal header)
                    val bannerHeight = 18f
                    val bannerPaint = android.graphics.Paint().apply {
                        color = bannerBgColors[idx]
                        isAntiAlias = true
                    }
                    val bannerPath = android.graphics.Path().apply {
                        val r = 8f
                        moveTo(x, y + r)
                        quadTo(x, y, x + r, y)
                        lineTo(x + cardWidth - r, y)
                        quadTo(x + cardWidth, y, x + cardWidth, y + r)
                        lineTo(x + cardWidth, y + bannerHeight)
                        lineTo(x, y + bannerHeight)
                        close()
                    }
                    canvas.drawPath(bannerPath, bannerPaint)

                    // Medal symbol & Title on the ribbon showing employee count
                    val bannerTextPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 8.5f
                        isFakeBoldText = true
                        isAntiAlias = true
                    }
                    canvas.drawText("${medalSymbols[idx]} ${tierTitles[idx]}", x + 8f, y + 12.5f, bannerTextPaint)

                    val namePaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.rgb(15, 23, 42) // Dark Navy
                        textSize = 9f
                        isFakeBoldText = true
                        isAntiAlias = true
                    }
                    val desigPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.rgb(71, 85, 105) // Slate 600
                        textSize = 7.5f
                        isAntiAlias = true
                    }
                    val postPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.rgb(100, 116, 139) // Slate 500
                        textSize = 7.5f
                        isAntiAlias = true
                    }

                    if (tierOfficers.isNotEmpty()) {
                        val tierName = when (idx) {
                            0 -> "Top Achievers • Rank #1"
                            1 -> "2nd Tier Achievers • Rank #2"
                            else -> "3rd Tier Achievers • Rank #3"
                        }
                        val countText = if (tierOfficers.size == 1) "1 Officer Qualified" else "${tierOfficers.size} Officers Qualified"
                        canvas.drawText(countText, x + 8f, y + 31f, namePaint)

                        canvas.drawText(tierName, x + 8f, y + 43f, desigPaint)

                        val postText = "📍 UP Police, District Basti"
                        canvas.drawText(postText, x + 8f, y + 58f, postPaint)

                        val pillY = y + 64f
                        val pillHeight = 16f
                        val pillWidth = cardWidth - 16f

                        val pillBgPaint = android.graphics.Paint().apply {
                            color = badgePillBgs[idx]
                            isAntiAlias = true
                        }
                        canvas.drawRoundRect(x + 8f, pillY, x + 8f + pillWidth, pillY + pillHeight, 4f, 4f, pillBgPaint)

                        val pillTextPaint = android.graphics.Paint().apply {
                            color = android.graphics.Color.WHITE
                            textSize = 8f
                            isFakeBoldText = true
                            isAntiAlias = true
                        }
                        val sampleL = tierOfficers.first()
                        val statBadge = if (selectedCourses.isNotEmpty()) {
                            if (sampleL.completedCount == 0 && sampleL.passedCount == 0) {
                                "★ Enrolled in Selected Course"
                            } else if (sampleL.passedCount > 0) {
                                "★ ${sampleL.completedCount}/${selectedCourses.size} Done • ${sampleL.passedCount}P (${sampleL.passRate}%)"
                            } else {
                                "★ ${sampleL.completedCount}/${selectedCourses.size} Done in Selected"
                            }
                        } else {
                            if (sampleL.completedCount == 0 && sampleL.passedCount == 0) {
                                "★ No Enrollment / No Exam"
                            } else if (sampleL.passedCount > 0) {
                                "★ ${sampleL.completedCount} Courses • ${sampleL.passedCount}P (${sampleL.passRate}%)"
                            } else {
                                "★ ${sampleL.completedCount} Courses Completed"
                            }
                        }
                        canvas.drawText(statBadge, x + 12f, pillY + 11.5f, pillTextPaint)
                    } else {
                        canvas.drawText("No Officers", x + 8f, y + 31f, namePaint)
                        canvas.drawText("All placed in higher tier", x + 8f, y + 43f, desigPaint)
                        canvas.drawText("📍 District Basti", x + 8f, y + 58f, postPaint)

                        val pillY = y + 64f
                        val pillHeight = 16f
                        val pillWidth = cardWidth - 16f
                        val emptyPillBg = android.graphics.Paint().apply {
                            color = android.graphics.Color.rgb(148, 163, 184)
                            isAntiAlias = true
                        }
                        canvas.drawRoundRect(x + 8f, pillY, x + 8f + pillWidth, pillY + pillHeight, 4f, 4f, emptyPillBg)
                        val pillTextPaint = android.graphics.Paint().apply {
                            color = android.graphics.Color.WHITE
                            textSize = 8f
                            isFakeBoldText = true
                            isAntiAlias = true
                        }
                        canvas.drawText("★ 0 Officers in Tier", x + 12f, pillY + 11.5f, pillTextPaint)
                    }
                }

                y += cardHeight + 16f
            }

            // Dynamic zero-gap table column metrics across printable table width 28f to 567f (539f total)
            val tableLeft = 28f
            val tableRight = 567f
            val tableWidth = tableRight - tableLeft // 539f

            val colRank = 34f
            val colPno = if (includePno) 46f else 0f
            val colPosting = if (includePosting) 72f else 0f
            val colCourses = 42f
            val colPass = if (includeExams) 34f else 0f
            val colFail = if (includeExams) 34f else 0f
            val colRate = if (includePassRate) 44f else 0f
            val colAvg = if (includeAvgScore) 48f else 0f

            val fixedWidth = colRank + colPno + colPosting + colCourses + colPass + colFail + colRate + colAvg
            val remWidth = (tableWidth - fixedWidth).coerceAtLeast(140f)
            val colName = remWidth * 0.58f
            val colDesig = remWidth - colName

            fun drawTableHeader(c: android.graphics.Canvas, curY: Float) {
                val thBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(241, 245, 249) }
                c.drawRect(tableLeft, curY, tableRight, curY + 24f, thBg)
                c.drawLine(tableLeft, curY, tableRight, curY, linePaint)
                c.drawLine(tableLeft, curY + 24f, tableRight, curY + 24f, linePaint)
                c.drawLine(tableLeft, curY, tableLeft, curY + 24f, linePaint)
                c.drawLine(tableRight, curY, tableRight, curY + 24f, linePaint)

                var cx = tableLeft
                // 1. Rank
                c.drawText("RANK", cx + 3f, curY + 16f, headerColPaint)
                cx += colRank

                // 2. PNO
                if (includePno) {
                    c.drawText("PNO / ID", cx + 3f, curY + 16f, headerColPaint)
                    cx += colPno
                }

                // 3. Officer Name
                c.drawText("OFFICER NAME", cx + 3f, curY + 16f, headerColPaint)
                cx += colName

                // 4. Designation
                c.drawText("DESIGNATION", cx + 3f, curY + 16f, headerColPaint)
                cx += colDesig

                // 5. Posting
                if (includePosting) {
                    c.drawText("POSTING", cx + 3f, curY + 10f, headerColPaint)
                    c.drawText("(BASTI)", cx + 3f, curY + 20f, headerColPaint)
                    cx += colPosting
                }

                // 6. Courses Completed
                val coursesColHeader = if (selectedCourses.isNotEmpty()) "SELECTED" else "COURSES"
                c.drawText(coursesColHeader, cx + 3f, curY + 10f, headerColPaint)
                c.drawText("DONE", cx + 3f, curY + 20f, headerColPaint)
                cx += colCourses

                // 7. Exams Passed
                if (includeExams) {
                    c.drawText("EXAMS", cx + 3f, curY + 10f, headerColPaint)
                    c.drawText("PASSED", cx + 3f, curY + 20f, headerColPaint)
                    cx += colPass

                    // 8. Exams Failed
                    c.drawText("EXAMS", cx + 3f, curY + 10f, headerColPaint)
                    c.drawText("FAILED", cx + 3f, curY + 20f, headerColPaint)
                    cx += colFail
                }

                // 9. Pass Rate %
                if (includePassRate) {
                    c.drawText("PASS", cx + 3f, curY + 10f, headerColPaint)
                    c.drawText("RATE %", cx + 3f, curY + 20f, headerColPaint)
                    cx += colRate
                }

                // 10. Avg Score %
                if (includeAvgScore) {
                    c.drawText("AVERAGE", cx + 3f, curY + 10f, headerColPaint)
                    c.drawText("SCORE %", cx + 3f, curY + 20f, headerColPaint)
                }
            }

            drawTableHeader(canvas, y)
            y += 26f

            var pageNum = 1
            for (i in targetList.indices) {
                if (y > 780f) {
                    canvas.drawText("Page $pageNum • UP Police District Basti • iGOT Karmayogi Learning Analytics • Confidential", 28f, 820f, graySub)
                    pdfDoc.finishPage(page)

                    pageNum++
                    val nextPageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                    page = pdfDoc.startPage(nextPageInfo)
                    canvas = page.canvas

                    canvas.drawRect(0f, 0f, 595f, 38f, headerBg)
                    val pHeaderTitle = if (selectedCourses.isNotEmpty()) {
                        "iGOT Karmayogi • Top Active Officers • Selected ${selectedCourses.size} Courses (Page $pageNum)"
                    } else {
                        "iGOT Karmayogi • Top Active Learners Honor Roll • District Basti (Page $pageNum)"
                    }
                    canvas.drawText(pHeaderTitle, 28f, 24f, titlePaint.apply { textSize = 11.5f })
                    y = 50f
                    drawTableHeader(canvas, y)
                    y += 26f
                }

                val l = targetList[i]
                val rank = denseRanks[i]

                val isRowFailed = l.failedCount > 0 && l.passedCount == 0
                val isRowPassed = l.passedCount > 0
                val isRowCompleted = l.completedCount > 0

                // Background styling for every employee in the list
                val rowBgPaint = android.graphics.Paint().apply { isAntiAlias = true }
                if (isRowFailed) {
                    rowBgPaint.color = android.graphics.Color.rgb(254, 242, 242) // Soft Rose Tint #FEF2F2
                } else if (rank == 1) {
                    rowBgPaint.color = android.graphics.Color.rgb(254, 249, 195) // Soft Gold Tint #FEF9C3
                } else if (rank == 2) {
                    rowBgPaint.color = android.graphics.Color.rgb(241, 245, 249) // Soft Silver Tint #F1F5F9
                } else if (rank == 3) {
                    rowBgPaint.color = android.graphics.Color.rgb(255, 237, 213) // Soft Bronze Tint #FFEDD5
                } else if (i % 2 == 1) {
                    rowBgPaint.color = android.graphics.Color.rgb(248, 250, 252) // Soft Slate Zebra #F8FAFC
                } else {
                    rowBgPaint.color = android.graphics.Color.WHITE // Crisp White #FFFFFF
                }

                canvas.drawRect(tableLeft, y, tableRight, y + 20f, rowBgPaint)
                canvas.drawLine(tableLeft, y + 20f, tableRight, y + 20f, linePaint)
                canvas.drawLine(tableLeft, y, tableLeft, y + 20f, linePaint)
                canvas.drawLine(tableRight, y, tableRight, y + 20f, linePaint)

                val rankColor = when (rank) {
                    1 -> android.graphics.Color.rgb(217, 119, 6)
                    2 -> android.graphics.Color.rgb(100, 116, 139)
                    3 -> android.graphics.Color.rgb(194, 65, 12)
                    else -> android.graphics.Color.rgb(30, 41, 59)
                }
                val rankLabel = when (rank) {
                    1 -> "#1 🥇"
                    2 -> "#2 🥈"
                    3 -> "#3 🥉"
                    else -> "#$rank"
                }
                rankNumPaint.color = rankColor

                var rx = tableLeft
                // 1. Rank
                canvas.drawText(rankLabel, rx + 3f, y + 13.5f, rankNumPaint)
                rx += colRank

                // 2. PNO
                if (includePno) {
                    val pnoText = if (l.pno.isNotBlank()) l.pno else "—"
                    canvas.drawText(pnoText, rx + 3f, y + 13.5f, tableTextPaint)
                    rx += colPno
                }

                // 3. Name
                val maxNameChars = (colName / 5.2f).toInt().coerceIn(12, 35)
                val oName = if (l.name.length > maxNameChars) l.name.take(maxNameChars - 2) + ".." else l.name
                canvas.drawText(oName, rx + 3f, y + 13.5f, tableBoldPaint)
                rx += colName

                // 4. Designation
                val maxDesigChars = (colDesig / 5.0f).toInt().coerceIn(10, 26)
                val desig = if (l.designation.length > maxDesigChars) l.designation.take(maxDesigChars - 2) + ".." else l.designation
                canvas.drawText(desig, rx + 3f, y + 13.5f, tableTextPaint)
                rx += colDesig

                // 5. Posting
                if (includePosting) {
                    val postText = if (l.posting.isNotBlank()) {
                        if (l.posting.length > 15) l.posting.take(13) + ".." else l.posting
                    } else "Basti"
                    canvas.drawText(postText, rx + 3f, y + 13.5f, tableTextPaint)
                    rx += colPosting
                }

                // 6. Courses Done
                if (l.completedCount == 0) {
                    val zeroText = if (selectedCourses.isNotEmpty()) "0/${selectedCourses.size}" else "0"
                    canvas.drawText(zeroText, rx + 3f, y + 13.5f, grayMutedPaint)
                } else {
                    val countText = if (selectedCourses.isNotEmpty()) "${l.completedCount}/${selectedCourses.size}" else "${l.completedCount}"
                    canvas.drawText(countText, rx + 3f, y + 13.5f, tableBoldPaint)
                }
                rx += colCourses

                // 7. Exams Passed
                if (includeExams) {
                    val passText = if (l.passedCount > 0) "${l.passedCount}" else if (l.failedCount > 0) "0" else "—"
                    val pPaint = if (l.passedCount > 0) greenExamPaint else grayMutedPaint
                    canvas.drawText(passText, rx + 3f, y + 13.5f, pPaint)
                    rx += colPass

                    // 8. Exams Failed
                    val failText = if (l.failedCount > 0) "${l.failedCount}" else if (l.passedCount > 0) "0" else "—"
                    val fPaint = if (l.failedCount > 0) redExamPaint else grayMutedPaint
                    canvas.drawText(failText, rx + 3f, y + 13.5f, fPaint)
                    rx += colFail
                }

                // 9. Pass Rate %
                if (includePassRate) {
                    val hasExams = l.passedCount > 0 || l.failedCount > 0
                    val rateText = if (hasExams) "${l.passRate}%" else "—"
                    val rPaint = if (hasExams) {
                        if (l.passRate >= 60) greenExamPaint else if (l.passRate > 0) tableBoldPaint else redExamPaint
                    } else grayMutedPaint
                    canvas.drawText(rateText, rx + 3f, y + 13.5f, rPaint)
                    rx += colRate
                }

                // 10. Avg Score %
                if (includeAvgScore) {
                    val hasExams = l.passedCount > 0 || l.failedCount > 0
                    val avgText = if (l.avgScore > 0f) String.format(Locale.US, "%.1f%%", l.avgScore)
                    else if (hasExams) "0.0%"
                    else "—"
                    val aPaint = if (hasExams && l.avgScore > 0f) tableBoldPaint else grayMutedPaint
                    canvas.drawText(avgText, rx + 3f, y + 13.5f, aPaint)
                }

                y += 20f
            }

            canvas.drawText("Page $pageNum • Uttar Pradesh Police, District Basti • iGOT Karmayogi Analytics • Generated via IgotTool", 30f, 820f, graySub)
            pdfDoc.finishPage(page)

            FileOutputStream(tempFile).use { fos ->
                pdfDoc.writeTo(fos)
            }
            pdfDoc.close()

            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_PDF)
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
        learners: List<LearnerStat>,
        criteriaLabel: String = "Most Completed Courses",
        includePosting: Boolean = true,
        includeExams: Boolean = true,
        includePassRate: Boolean = true,
        includeAvgScore: Boolean = true,
        includePno: Boolean = true,
        selectedCourses: List<String> = emptyList(),
        selectedPostings: List<String> = emptyList(),
        activeStatusTiles: List<String> = emptyList()
    ) {
        val denseRanks = IntArray(learners.size)
        var curDenseRank = 1
        for (i in learners.indices) {
            if (i == 0) {
                denseRanks[i] = 1
            } else {
                if (areLearnersEqualScore(learners[i], learners[i - 1], criteriaLabel)) {
                    denseRanks[i] = denseRanks[i - 1]
                } else {
                    curDenseRank++
                    denseRanks[i] = curDenseRank
                }
            }
        }

        val headers = mutableListOf<String>()
        headers.add("Rank")
        headers.add("Honor Badge")
        if (includePno) headers.add("PNO (Emp ID)")
        headers.add("Officer Name")
        headers.add("Designation")
        val postingHeader = if (selectedPostings.isNotEmpty()) "Posting / Unit (Filtered: ${selectedPostings.joinToString(", ")})" else "Posting / Unit"
        if (includePosting) headers.add(postingHeader)
        headers.add("District")
        val compHeader = if (selectedCourses.isNotEmpty()) {
            "Completed Courses (Selected ${selectedCourses.size})"
        } else if (activeStatusTiles.isNotEmpty()) {
            "Completed Courses (Status: ${activeStatusTiles.joinToString(", ")})"
        } else {
            "Completed Courses"
        }
        headers.add(compHeader)
        if (includeExams) headers.add("Passed Exams")
        if (includeExams) headers.add("Failed Exams")
        if (includePassRate) headers.add("Pass Rate %")
        if (includeAvgScore) headers.add("Average Score %")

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
            writer.write("    <col min=\"2\" max=\"2\" width=\"16\" customWidth=\"1\"/>\n")
            var cCol = 3
            if (includePno) {
                writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"18\" customWidth=\"1\"/>\n")
                cCol++
            }
            writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"30\" customWidth=\"1\"/>\n")
            cCol++
            writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"26\" customWidth=\"1\"/>\n")
            cCol++
            if (includePosting) {
                writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"28\" customWidth=\"1\"/>\n")
                cCol++
            }
            // District column
            writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"18\" customWidth=\"1\"/>\n")
            cCol++
            writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"24\" customWidth=\"1\"/>\n")
            cCol++
            if (includeExams) {
                writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"18\" customWidth=\"1\"/>\n")
                cCol++
                writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"18\" customWidth=\"1\"/>\n")
                cCol++
            }
            if (includePassRate) {
                writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"18\" customWidth=\"1\"/>\n")
                cCol++
            }
            if (includeAvgScore) {
                writer.write("    <col min=\"$cCol\" max=\"$cCol\" width=\"20\" customWidth=\"1\"/>\n")
                cCol++
            }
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
            for (i in learners.indices) {
                val learner = learners[i]
                val rank = denseRanks[i]
                val badgeText = when (rank) {
                    1 -> "Gold 🥇"
                    2 -> "Silver 🥈"
                    3 -> "Bronze 🥉"
                    else -> "—"
                }
                writer.write("    <row r=\"$rowNum\">\n")
                var colIdx = 0
                // Rank
                var ref = getColumnLetter(colIdx++) + "$rowNum"
                writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>#$rank</t></is></c>\n")
                // Honor Badge
                ref = getColumnLetter(colIdx++) + "$rowNum"
                writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>$badgeText</t></is></c>\n")
                // PNO (Emp ID) - Never fallback to userId
                if (includePno) {
                    ref = getColumnLetter(colIdx++) + "$rowNum"
                    val pnoText = if (learner.pno.isNotBlank()) learner.pno else "—"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>${escapeXml(pnoText)}</t></is></c>\n")
                }
                // Officer Name
                ref = getColumnLetter(colIdx++) + "$rowNum"
                writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>${escapeXml(learner.name)}</t></is></c>\n")
                // Designation
                ref = getColumnLetter(colIdx++) + "$rowNum"
                writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>${escapeXml(learner.designation)}</t></is></c>\n")
                // Posting
                if (includePosting) {
                    ref = getColumnLetter(colIdx++) + "$rowNum"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>${escapeXml(learner.posting.ifEmpty { "—" })}</t></is></c>\n")
                }
                // District Basti
                ref = getColumnLetter(colIdx++) + "$rowNum"
                writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>Basti (जनपद बस्ती)</t></is></c>\n")
                // Completed courses
                ref = getColumnLetter(colIdx++) + "$rowNum"
                if (learner.completedCount == 0) {
                    val zStr = if (selectedCourses.isNotEmpty()) "0/${selectedCourses.size}" else "No Enrollment"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>$zStr</t></is></c>\n")
                } else {
                    val cStr = if (selectedCourses.isNotEmpty()) "${learner.completedCount}/${selectedCourses.size}" else "${learner.completedCount}"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\" s=\"2\"><is><t>$cStr</t></is></c>\n")
                }
                // Passed exams
                if (includeExams) {
                    ref = getColumnLetter(colIdx++) + "$rowNum"
                    val pText = if (learner.passedCount == 0 && learner.failedCount == 0) "—" else "${learner.passedCount}"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>$pText</t></is></c>\n")
                    ref = getColumnLetter(colIdx++) + "$rowNum"
                    val fText = if (learner.passedCount == 0 && learner.failedCount == 0) "—" else "${learner.failedCount}"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>$fText</t></is></c>\n")
                }
                // Pass rate %
                if (includePassRate) {
                    ref = getColumnLetter(colIdx++) + "$rowNum"
                    val prText = if (learner.passedCount == 0 && learner.failedCount == 0) "—" else "${learner.passRate}%"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>$prText</t></is></c>\n")
                }
                // Avg score %
                if (includeAvgScore) {
                    ref = getColumnLetter(colIdx++) + "$rowNum"
                    val avgStr = if (learner.passedCount == 0 && learner.failedCount == 0) "—"
                    else if (learner.avgScore > 0f) String.format(Locale.US, "%.1f%%", learner.avgScore)
                    else "—"
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>$avgStr</t></is></c>\n")
                }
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

    fun exportCoursesToXlsx(
        context: Context,
        fileName: String = "IgotTool_Courses_by_Enrollment.xlsx",
        courses: List<com.example.model.CourseStat>,
        limit: Int = 50,
        criteriaLabel: String = "Most Enrolled Courses",
        includeBreakdown: Boolean = true,
        includeExams: Boolean = true,
        separateExamSections: Boolean = true,
        columns: List<CourseExportColumn> = CourseExportColumn.DEFAULT_COLUMNS,
        totalEmployees: Int = 0
    ): String {
        val finalFileName = if (fileName.endsWith(".xlsx", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.xlsx"
        val tempFile = File(context.cacheDir, finalFileName)
        val targetList = if (limit > 0) courses.take(limit) else courses

        try {
            FileOutputStream(tempFile).use { fos ->
                writeCoursesXlsx(
                    fos,
                    targetList,
                    columns = if (columns.isNotEmpty()) columns else CourseExportColumn.DEFAULT_COLUMNS,
                    totalEmployees = totalEmployees
                )
            }
            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_XLSX)
        } catch (e: Exception) {
            return "Course Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    private fun writeCoursesXlsx(
        outStream: OutputStream,
        courses: List<com.example.model.CourseStat>,
        columns: List<CourseExportColumn>,
        totalEmployees: Int
    ) {
        val activeCols = if (columns.isNotEmpty()) columns else CourseExportColumn.DEFAULT_COLUMNS

        val headers = mutableListOf<String>()
        headers.add("Rank / S.No")
        for (col in activeCols) {
            val h = when (col) {
                CourseExportColumn.COURSE_NAME -> "Course Name"
                CourseExportColumn.TOTAL_EMPLOYEES -> "Total Employees"
                CourseExportColumn.ENROLLED -> "Total Enrolled"
                CourseExportColumn.TOTAL_EMP_PCT -> "Total Emp %"
                CourseExportColumn.COMPLETED -> "Completed"
                CourseExportColumn.COMP_PCT -> "Completion Rate %"
                CourseExportColumn.COMP_TOTAL_EMP_PCT -> "Total Emp Comp %"
                CourseExportColumn.NOT_COMPLETED -> "Not Completed"
                CourseExportColumn.NOT_COMPLETED_PCT -> "Not Completed %"
                CourseExportColumn.TYPE -> "Course Type"
                CourseExportColumn.EXAM_RESULT -> "Exam Result"
            }
            headers.add(h)
        }
        headers.add("District")

        ZipOutputStream(BufferedOutputStream(outStream, 65536)).use { zip ->
            writeStaticXlsxParts(zip)

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = OutputStreamWriter(zip, StandardCharsets.UTF_8)
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            writer.write("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n")
            writer.write("  <sheetViews><sheetView tabSelected=\"1\" workbookViewId=\"0\"/></sheetViews>\n")
            writer.write("  <sheetFormatPr defaultRowHeight=\"18\"/>\n")
            writer.write("  <cols>\n")
            for (cIdx in 0 until headers.size) {
                val colNum = cIdx + 1
                val colWidth = if (cIdx == 1) 40 else 18
                writer.write("    <col min=\"$colNum\" max=\"$colNum\" width=\"$colWidth\" customWidth=\"1\"/>\n")
            }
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
            for (cStat in courses) {
                val rank = rowNum - 1
                writer.write("    <row r=\"$rowNum\">\n")
                var colIdx = 0

                // Rank
                var ref = getColumnLetter(colIdx++) + "$rowNum"
                writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>#$rank</t></is></c>\n")

                for (col in activeCols) {
                    ref = getColumnLetter(colIdx++) + "$rowNum"
                    val (valStr, style) = when (col) {
                        CourseExportColumn.COURSE_NAME -> Pair(escapeXml(cStat.courseName), 0)
                        CourseExportColumn.TOTAL_EMPLOYEES -> Pair(if (totalEmployees > 0) totalEmployees.toString() else "—", 0)
                        CourseExportColumn.ENROLLED -> Pair(cStat.totalEnrolled.toString(), 0)
                        CourseExportColumn.TOTAL_EMP_PCT -> Pair(if (totalEmployees > 0) "${((cStat.totalEnrolled.toFloat() / totalEmployees) * 100).toInt()}%" else "—", 0)
                        CourseExportColumn.COMPLETED -> Pair(cStat.completed.toString(), 2)
                        CourseExportColumn.COMP_PCT -> Pair("${cStat.completionPct}%", 0)
                        CourseExportColumn.COMP_TOTAL_EMP_PCT -> Pair(
                            if (totalEmployees > 0) "${((cStat.completed.toFloat() / totalEmployees) * 100).toInt()}%" else "—",
                            0
                        )
                        CourseExportColumn.NOT_COMPLETED -> Pair("${(cStat.totalEnrolled - cStat.completed).coerceAtLeast(0)}", 0)
                        CourseExportColumn.NOT_COMPLETED_PCT -> Pair(if (cStat.totalEnrolled > 0) "${(((cStat.totalEnrolled - cStat.completed).toFloat() / cStat.totalEnrolled) * 100).toInt()}%" else "0%", 0)
                        CourseExportColumn.TYPE -> Pair(if (cStat.hasAssessment) "Exam (Pass/Fail)" else "Attendance", 0)
                        CourseExportColumn.EXAM_RESULT -> Pair(
                            if (cStat.hasAssessment) "${cStat.passedCount}P / ${cStat.failedCount}F (${cStat.passRate}%)" else "— (Completion)",
                            0
                        )
                    }
                    val styleAttr = if (style > 0) " s=\"$style\"" else ""
                    writer.write("      <c r=\"$ref\" t=\"inlineStr\"$styleAttr><is><t>$valStr</t></is></c>\n")
                }

                // District
                ref = getColumnLetter(colIdx++) + "$rowNum"
                writer.write("      <c r=\"$ref\" t=\"inlineStr\"><is><t>Basti (जनपद बस्ती)</t></is></c>\n")

                writer.write("    </row>\n")
                rowNum++
            }

            writer.write("  </sheetData>\n")
            writer.write("</worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

    fun exportCoursesToPdf(
        context: Context,
        fileName: String = "IgotTool_Courses_by_Enrollment_Infographic.pdf",
        courses: List<com.example.model.CourseStat>,
        limit: Int = 50,
        criteriaLabel: String = "Most Enrolled Courses",
        includeBreakdown: Boolean = true,
        includeExams: Boolean = true,
        separateExamSections: Boolean = true,
        columns: List<CourseExportColumn> = CourseExportColumn.DEFAULT_COLUMNS,
        totalEmployees: Int = 0
    ): String {
        val finalFileName = if (fileName.endsWith(".pdf", ignoreCase = true)) fileName else "${fileName.substringBeforeLast('.')}.pdf"
        val tempFile = File(context.cacheDir, finalFileName)
        val targetList = if (limit > 0) courses.take(limit) else courses
        val activeCols = if (columns.isNotEmpty()) columns else CourseExportColumn.DEFAULT_COLUMNS

        try {
            val pdfDoc = android.graphics.pdf.PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            var page = pdfDoc.startPage(pageInfo)
            var canvas = page.canvas

            val headerBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(8, 47, 73) } // GovNavy900
            val accentPaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(2, 132, 199) } // Sky600
            val titlePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 13.5f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val subPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(186, 230, 253)
                textSize = 7.8f
                isAntiAlias = true
            }
            val courseTextPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(30, 41, 59)
                textSize = 8.5f
                isAntiAlias = true
            }
            val courseBoldPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(15, 23, 42)
                textSize = 9.0f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val greenCompPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(5, 150, 105)
                textSize = 9.0f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val orangeNotCompPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(217, 119, 6)
                textSize = 8.8f
                isAntiAlias = true
            }
            val purpleExamTypePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(124, 58, 237)
                textSize = 8.2f
                isAntiAlias = true
            }
            val grayMutedPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(100, 116, 139)
                textSize = 8.2f
                isAntiAlias = true
            }
            val linePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }
            val graySub = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(100, 116, 139)
                textSize = 7.5f
                isAntiAlias = true
            }

            // Top Header Banner (Portrait 595px wide)
            canvas.drawRect(0f, 0f, 595f, 56f, headerBg)
            canvas.drawRect(0f, 56f, 595f, 59f, accentPaint)
            canvas.drawText("iGOT Karmayogi • Courses by Enrollment • District Basti (जनपद बस्ती)", 22f, 28f, titlePaint)
            val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            val dateStr = sdf.format(Date())
            val empSubText = if (totalEmployees > 0) " • District Employees: $totalEmployees" else ""
            canvas.drawText("Uttar Pradesh Police, District Basti • Ranked by $criteriaLabel • Total ${targetList.size} Courses$empSubText • $dateStr", 22f, 47f, subPaint)

            val startX = 20f
            val endX = 575f
            val rankColWidth = 24f
            val availableTableWidth = endX - startX - rankColWidth // 531f

            // Column weight mapping for Portrait distribution
            val colWeights = mapOf(
                CourseExportColumn.COURSE_NAME to 3.8f,
                CourseExportColumn.TOTAL_EMPLOYEES to 1.0f,
                CourseExportColumn.ENROLLED to 0.9f,
                CourseExportColumn.TOTAL_EMP_PCT to 1.0f,
                CourseExportColumn.COMPLETED to 0.95f,
                CourseExportColumn.COMP_PCT to 0.95f,
                CourseExportColumn.COMP_TOTAL_EMP_PCT to 1.15f,
                CourseExportColumn.NOT_COMPLETED to 0.95f,
                CourseExportColumn.NOT_COMPLETED_PCT to 0.95f,
                CourseExportColumn.TYPE to 1.1f,
                CourseExportColumn.EXAM_RESULT to 1.35f
            )

            val colShortHeaderMap = mapOf(
                CourseExportColumn.COURSE_NAME to "COURSE NAME",
                CourseExportColumn.TOTAL_EMPLOYEES to "TOTAL EMP",
                CourseExportColumn.ENROLLED to "ENROLLED",
                CourseExportColumn.TOTAL_EMP_PCT to "EMP %",
                CourseExportColumn.COMPLETED to "COMPLETED",
                CourseExportColumn.COMP_PCT to "COMP %",
                CourseExportColumn.COMP_TOTAL_EMP_PCT to "TOTAL EMP %",
                CourseExportColumn.NOT_COMPLETED to "NOT COMP",
                CourseExportColumn.NOT_COMPLETED_PCT to "NOT COMP %",
                CourseExportColumn.TYPE to "TYPE",
                CourseExportColumn.EXAM_RESULT to "EXAM RESULT"
            )

            val totalWeight = activeCols.sumOf { (colWeights[it] ?: 1.0f).toDouble() }.toFloat()
            val colWidthMap = activeCols.associateWith { col ->
                availableTableWidth * ((colWeights[col] ?: 1.0f) / totalWeight)
            }

            val colXMap = mutableMapOf<CourseExportColumn, Float>()
            var curX = startX + rankColWidth
            for (col in activeCols) {
                colXMap[col] = curX
                curX += (colWidthMap[col] ?: 50f)
            }

            var y = 72f

            fun drawCourseTableHeader(c: android.graphics.Canvas, curY: Float) {
                val thBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(241, 245, 249) }
                c.drawRect(startX, curY, endX, curY + 24f, thBg)
                c.drawLine(startX, curY, endX, curY, linePaint)
                c.drawLine(startX, curY + 24f, endX, curY + 24f, linePaint)

                c.drawText("#", startX + 4f, curY + 16f, courseBoldPaint)
                for (col in activeCols) {
                    val x = colXMap[col] ?: startX
                    val colW = (colWidthMap[col] ?: 50f) - 4f
                    val headerTitle = colShortHeaderMap[col] ?: col.title

                    val headerPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.rgb(15, 23, 42)
                        isFakeBoldText = true
                        isAntiAlias = true
                        textSize = 8.0f
                    }
                    while (headerPaint.measureText(headerTitle) > colW && headerPaint.textSize > 5.8f) {
                        headerPaint.textSize -= 0.3f
                    }
                    c.drawText(headerTitle, x + 3f, curY + 16f, headerPaint)
                }
            }

            drawCourseTableHeader(canvas, y)
            y += 26f

            fun wrapCourseNameLines(name: String, maxCharsPerLine: Int): List<String> {
                val clean = name.trim()
                if (clean.length <= maxCharsPerLine) return listOf(clean)
                val words = clean.split(" ")
                val lines = mutableListOf<String>()
                val curLine = StringBuilder()

                for (word in words) {
                    if (curLine.isEmpty() || curLine.length + 1 + word.length <= maxCharsPerLine) {
                        if (curLine.isNotEmpty()) curLine.append(" ")
                        curLine.append(word)
                    } else {
                        lines.add(curLine.toString())
                        curLine.setLength(0)
                        curLine.append(word)
                    }
                }
                if (curLine.isNotEmpty()) lines.add(curLine.toString())
                return if (lines.size > 2) {
                    listOf(lines[0], lines.drop(1).joinToString(" "))
                } else lines
            }

            var pageNum = 1
            for (i in targetList.indices) {
                val cs = targetList[i]
                val rank = i + 1

                val courseColW = colWidthMap[CourseExportColumn.COURSE_NAME] ?: 180f
                val maxChars = (courseColW / 5.2f).toInt().coerceIn(24, 60)
                val lines = wrapCourseNameLines(cs.courseName, maxChars)
                val rowHeight = if (lines.size >= 2) 32f else 24f

                if (y + rowHeight > 795f) {
                    canvas.drawText("Page $pageNum • UP Police District Basti • Courses Analytics • Generated via IgotTool", startX, 822f, graySub)
                    pdfDoc.finishPage(page)

                    pageNum++
                    val nextPageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    page = pdfDoc.startPage(nextPageInfo)
                    canvas = page.canvas

                    canvas.drawRect(0f, 0f, 595f, 40f, headerBg)
                    canvas.drawText("iGOT Karmayogi • Courses by Enrollment • District Basti (Page $pageNum)", startX, 25f, titlePaint.apply { textSize = 11.5f })
                    y = 52f
                    drawCourseTableHeader(canvas, y)
                    y += 26f
                }

                if (i % 2 == 1) {
                    val altBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(248, 250, 252) }
                    canvas.drawRect(startX, y, endX, y + rowHeight, altBg)
                }

                val verticalCenterText = y + if (lines.size >= 2) 14f else 16f
                canvas.drawText("#$rank", startX + 4f, verticalCenterText, courseBoldPaint)

                for (col in activeCols) {
                    val x = colXMap[col] ?: startX
                    when (col) {
                        CourseExportColumn.COURSE_NAME -> {
                            if (lines.size >= 2) {
                                canvas.drawText(lines[0], x + 3f, y + 12f, courseBoldPaint)
                                val line2 = if (lines[1].length > maxChars) lines[1].take(maxChars - 3) + "..." else lines[1]
                                canvas.drawText(line2, x + 3f, y + 24f, courseBoldPaint)
                            } else {
                                canvas.drawText(lines[0], x + 3f, y + 16f, courseBoldPaint)
                            }
                        }
                        CourseExportColumn.TOTAL_EMPLOYEES -> {
                            val valStr = if (totalEmployees > 0) totalEmployees.toString() else "—"
                            canvas.drawText(valStr, x + 3f, verticalCenterText, courseTextPaint)
                        }
                        CourseExportColumn.ENROLLED -> {
                            canvas.drawText("${cs.totalEnrolled}", x + 3f, verticalCenterText, courseTextPaint)
                        }
                        CourseExportColumn.TOTAL_EMP_PCT -> {
                            val valStr = if (totalEmployees > 0) "${((cs.totalEnrolled.toFloat() / totalEmployees) * 100).toInt()}%" else "—"
                            canvas.drawText(valStr, x + 3f, verticalCenterText, courseTextPaint)
                        }
                        CourseExportColumn.COMPLETED -> {
                            canvas.drawText("${cs.completed}", x + 3f, verticalCenterText, greenCompPaint)
                        }
                        CourseExportColumn.COMP_PCT -> {
                            canvas.drawText("${cs.completionPct}%", x + 3f, verticalCenterText, courseTextPaint)
                        }
                        CourseExportColumn.COMP_TOTAL_EMP_PCT -> {
                            val valStr = if (totalEmployees > 0) "${((cs.completed.toFloat() / totalEmployees) * 100).toInt()}%" else "—"
                            canvas.drawText(valStr, x + 3f, verticalCenterText, greenCompPaint)
                        }
                        CourseExportColumn.NOT_COMPLETED -> {
                            val notComp = (cs.totalEnrolled - cs.completed).coerceAtLeast(0)
                            canvas.drawText("$notComp", x + 3f, verticalCenterText, orangeNotCompPaint)
                        }
                        CourseExportColumn.NOT_COMPLETED_PCT -> {
                            val notCompPct = if (cs.totalEnrolled > 0) (((cs.totalEnrolled - cs.completed).toFloat() / cs.totalEnrolled) * 100).toInt() else 0
                            canvas.drawText("$notCompPct%", x + 3f, verticalCenterText, courseTextPaint)
                        }
                        CourseExportColumn.TYPE -> {
                            val typeLabel = if (cs.hasAssessment) "Exam (Pass/Fail)" else "Attendance"
                            val typePaint = if (cs.hasAssessment) purpleExamTypePaint else grayMutedPaint
                            canvas.drawText(typeLabel, x + 3f, verticalCenterText, typePaint)
                        }
                        CourseExportColumn.EXAM_RESULT -> {
                            val examResult = if (cs.hasAssessment) {
                                "${cs.passedCount}P / ${cs.failedCount}F (${cs.passRate}%)"
                            } else {
                                "— (Completion)"
                            }
                            canvas.drawText(examResult, x + 3f, verticalCenterText, courseTextPaint)
                        }
                    }
                }

                y += rowHeight
                canvas.drawLine(startX, y, endX, y, linePaint)
            }

            canvas.drawText("Page $pageNum • Uttar Pradesh Police, District Basti • iGOT Karmayogi Courses Analytics • Generated via IgotTool", startX, 822f, graySub)
            pdfDoc.finishPage(page)

            FileOutputStream(tempFile).use { fos ->
                pdfDoc.writeTo(fos)
            }
            pdfDoc.close()

            return exportFileAndPrompt(context, finalFileName, tempFile, MIME_PDF)
        } catch (e: Exception) {
            return "Course PDF Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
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

    fun exportCoursesInfographicImage(
        context: Context,
        courses: List<CourseStat>,
        totalEmployees: Int = 0,
        fileName: String = "Course_Infographic_Cards"
    ): String {
        if (courses.isEmpty()) return "Kripya export ke liye kam se kam 1 course select karein."
        val targetList = courses.take(30) // Strict 30 course safety cap to guarantee zero OOM crash
        val finalFileName = if (fileName.endsWith(".jpg", ignoreCase = true) || fileName.endsWith(".png", ignoreCase = true)) {
            fileName
        } else {
            "$fileName.jpg"
        }
        val tempFile = File(context.cacheDir, finalFileName)

        try {
            // Standard crisp mobile portrait width (1080px)
            val imgWidth = 1080
            val cardHeight = 175 // Slimmer profile preventing overlap & excessive height
            val headerHeight = 150
            val footerHeight = 80
            val spacing = 18
            val padding = 36

            val totalHeight = headerHeight + (targetList.size * (cardHeight + spacing)) + footerHeight
            val bitmap = android.graphics.Bitmap.createBitmap(imgWidth, totalHeight, android.graphics.Bitmap.Config.RGB_565)
            val canvas = android.graphics.Canvas(bitmap)

            // Background
            canvas.drawColor(android.graphics.Color.rgb(241, 245, 249)) // Slate 100

            // Header Banner
            val headerBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(8, 47, 73) }
            val accentPaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(2, 132, 199) }
            canvas.drawRect(0f, 0f, imgWidth.toFloat(), headerHeight.toFloat(), headerBg)
            canvas.drawRect(0f, (headerHeight - 6).toFloat(), imgWidth.toFloat(), headerHeight.toFloat(), accentPaint)

            val titlePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 32f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val subPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(186, 230, 253)
                textSize = 19f
                isAntiAlias = true
            }

            canvas.drawText("iGOT Karmayogi • Course Infographics (District Basti)", padding.toFloat(), 55f, titlePaint)
            val sdf = SimpleDateFormat("dd MMMM yyyy, hh:mm a", Locale.getDefault())
            val dateStr = sdf.format(Date())
            val empSubText = if (totalEmployees > 0) " • Total District Employees: $totalEmployees" else ""
            canvas.drawText("Uttar Pradesh Police • Selected ${targetList.size} Courses$empSubText", padding.toFloat(), 95f, subPaint)
            canvas.drawText("Generated on $dateStr • Mobile Portrait Export", padding.toFloat(), 125f, subPaint.apply { textSize = 16f })

            // Card drawing paints
            val cardBgPaint = android.graphics.Paint().apply { color = android.graphics.Color.WHITE }
            val cardBorderPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(226, 232, 240)
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 2f
            }
            val cardTitlePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(15, 23, 42)
                textSize = 25f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val cardLabelPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(100, 116, 139)
                textSize = 17f
                isAntiAlias = true
            }
            val cardValBoldPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(15, 23, 42)
                textSize = 23f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val cardCompGreenPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(5, 150, 105)
                textSize = 23f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val trackPaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(226, 232, 240) }
            val compProgressPaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(16, 185, 129) }
            val rankBadgePaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(224, 242, 254) }
            val rankTextPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(3, 105, 161)
                textSize = 17f
                isFakeBoldText = true
                isAntiAlias = true
            }

            var curY = (headerHeight + spacing).toFloat()
            val cardWidth = (imgWidth - (padding * 2)).toFloat()

            for (i in targetList.indices) {
                val c = targetList[i]
                val rect = android.graphics.RectF(padding.toFloat(), curY, (padding + cardWidth), curY + cardHeight)
                canvas.drawRoundRect(rect, 14f, 14f, cardBgPaint)
                canvas.drawRoundRect(rect, 14f, 14f, cardBorderPaint)

                // Left Accent Stripe
                val stripePaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(2, 132, 199) }
                val stripeRect = android.graphics.RectF(padding.toFloat(), curY, padding + 10f, curY + cardHeight)
                canvas.drawRoundRect(stripeRect, 6f, 6f, stripePaint)

                // Rank Badge (#1, #2)
                val badgeW = 54f
                val badgeH = 28f
                val badgeRect = android.graphics.RectF(padding + 22f, curY + 16f, padding + 22f + badgeW, curY + 16f + badgeH)
                canvas.drawRoundRect(badgeRect, 6f, 6f, rankBadgePaint)
                canvas.drawText("#${i + 1}", padding + 30f, curY + 36f, rankTextPaint)

                // Course Name (single line with ellipses if too long)
                val nameX = padding + 88f
                val maxChars = 52
                val cName = c.courseName.trim()
                val displayTitle = if (cName.length > maxChars) cName.take(maxChars - 3) + "..." else cName
                canvas.drawText(displayTitle, nameX, curY + 38f, cardTitlePaint)

                // Metric Columns
                // 1. Total District Employees
                val col1X = padding + 25f
                val metricsY = curY + 84f
                canvas.drawText("Total Employees", col1X, metricsY, cardLabelPaint)
                val empStr = if (totalEmployees > 0) totalEmployees.toString() else "—"
                canvas.drawText(empStr, col1X, metricsY + 28f, cardValBoldPaint)

                // 2. Total Completed
                val col2X = padding + 265f
                canvas.drawText("Total Completed", col2X, metricsY, cardLabelPaint)
                canvas.drawText("${c.completed}", col2X, metricsY + 28f, cardCompGreenPaint)

                // 3. Complete % (on Total District Employees basis)
                val col3X = padding + 510f
                canvas.drawText("Complete % (Total Emp)", col3X, metricsY, cardLabelPaint)
                val totEmpPct = if (totalEmployees > 0) "${((c.completed.toFloat() / totalEmployees) * 100).toInt()}%" else "—"
                canvas.drawText(totEmpPct, col3X, metricsY + 28f, cardCompGreenPaint)

                // 4. Enrolled & Course Comp %
                val col4X = padding + 760f
                canvas.drawText("Enrolled: ${c.totalEnrolled}", col4X, metricsY, cardLabelPaint)
                canvas.drawText("Course Done: ${c.completionPct}%", col4X, metricsY + 28f, cardValBoldPaint)

                // Bottom Progress Bar
                val barY = curY + cardHeight - 16f
                val barX = padding + 25f
                val barW = cardWidth - 50f
                val barH = 7f
                val barRect = android.graphics.RectF(barX, barY, barX + barW, barY + barH)
                canvas.drawRoundRect(barRect, 4f, 4f, trackPaint)

                val ratio = if (totalEmployees > 0) (c.completed.toFloat() / totalEmployees).coerceIn(0f, 1f)
                            else (c.completionPct.toFloat() / 100f).coerceIn(0f, 1f)
                val fillW = barW * ratio
                if (fillW > 0) {
                    val fillRect = android.graphics.RectF(barX, barY, barX + fillW, barY + barH)
                    canvas.drawRoundRect(fillRect, 4f, 4f, compProgressPaint)
                }

                curY += cardHeight + spacing
            }

            // Footer
            val footerPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(100, 116, 139)
                textSize = 18f
                isAntiAlias = true
            }
            canvas.drawText("Uttar Pradesh Police, District Basti • iGOT Karmayogi Infographics • Generated via IgotTool", padding.toFloat(), curY + 38f, footerPaint)

            FileOutputStream(tempFile).use { fos ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bitmap.recycle()

            return exportFileAndPrompt(context, finalFileName, tempFile, "image/jpeg")
        } catch (e: Exception) {
            return "Infographic Image Export failed: ${e.localizedMessage ?: "Unknown error"}"
        }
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

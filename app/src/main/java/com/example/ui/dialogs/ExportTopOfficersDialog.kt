package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.LearnerStat
import com.example.ui.theme.*

enum class TopOfficersExportFormat {
    EXCEL,
    INFOGRAPHIC_PDF
}

enum class TopOfficersRankingCriteria(val label: String, val desc: String) {
    COMPLETED_COURSES("Most Completed Courses", "रैंकिंग पूर्ण किए गए कोर्सों की संख्या के आधार पर"),
    BALANCED_PERFORMANCE("Quality & Exam Score", "कोर्स पूर्णता, परीक्षा पास और औसत स्कोर का संतुलित स्कोर"),
    EXAM_PASSES("Maximum Passed Exams", "रैंकिंग उत्तीर्ण की गई परीक्षाओं की संख्या के आधार पर"),
    PASS_PERCENTAGE("Highest Pass Rate %", "रैंकिंग न्यूनतम 1 परीक्षा के साथ अधिकतम पास % के आधार पर")
}

@Composable
fun ExportTopOfficersDialog(
    topLearners: List<LearnerStat>,
    allLearners: List<LearnerStat> = emptyList(),
    isFilterActive: Boolean = false,
    onExport: (
        count: Int,
        format: TopOfficersExportFormat,
        criteria: TopOfficersRankingCriteria,
        includePosting: Boolean,
        includeExams: Boolean,
        includePassRate: Boolean,
        includeAvgScore: Boolean,
        includePno: Boolean,
        customLearners: List<LearnerStat>?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val distinctLearners = remember(topLearners) {
        if (topLearners.isEmpty()) emptyList()
        else topLearners.distinctBy { it.key }
    }
    val totalAvailable = distinctLearners.size
    val presetCounts = remember(totalAvailable) {
        val list = mutableListOf<Int>()
        if (totalAvailable >= 10) list.add(10)
        if (totalAvailable >= 25) list.add(25)
        if (totalAvailable >= 50) list.add(50)
        if (totalAvailable >= 100) list.add(100)
        if (!list.contains(totalAvailable) && totalAvailable > 0) list.add(totalAvailable)
        list.distinct()
    }

    var selectedCount by remember { mutableStateOf(if (presetCounts.contains(25)) 25 else if (presetCounts.contains(10)) 10 else totalAvailable) }
    var selectedFormat by remember { mutableStateOf(TopOfficersExportFormat.EXCEL) }
    var selectedCriteria by remember { mutableStateOf(TopOfficersRankingCriteria.COMPLETED_COURSES) }

    // Column & Metric parameter checkboxes
    var includePno by remember { mutableStateOf(true) }
    var includePosting by remember { mutableStateOf(true) }
    var includeExams by remember { mutableStateOf(true) }
    var includePassRate by remember { mutableStateOf(true) }
    var includeAvgScore by remember { mutableStateOf(true) }

    // Re-sort the available learners according to selected criteria to show accurate preview with tie-breakers
    val sortedLearners = remember(distinctLearners, selectedCriteria) {
        when (selectedCriteria) {
            TopOfficersRankingCriteria.COMPLETED_COURSES -> distinctLearners.sortedWith(
                compareByDescending<LearnerStat> { it.completedCount }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.avgScore }
                    .thenByDescending { it.passRate }
                    .thenByDescending { it.performanceScore }
                    .thenBy { it.name }
            )
            TopOfficersRankingCriteria.BALANCED_PERFORMANCE -> distinctLearners.sortedWith(
                compareByDescending<LearnerStat> { it.performanceScore }
                    .thenByDescending { it.completedCount }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.avgScore }
                    .thenBy { it.name }
            )
            TopOfficersRankingCriteria.EXAM_PASSES -> distinctLearners.sortedWith(
                compareByDescending<LearnerStat> { it.passedCount }
                    .thenByDescending { it.completedCount }
                    .thenByDescending { it.avgScore }
                    .thenByDescending { it.passRate }
                    .thenBy { it.name }
            )
            TopOfficersRankingCriteria.PASS_PERCENTAGE -> distinctLearners.sortedWith(
                compareByDescending<LearnerStat> { it.passRate }
                    .thenByDescending { it.avgScore }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.completedCount }
                    .thenBy { it.name }
            )
        }
    }

    val effectiveCount = remember(selectedCount, totalAvailable) {
        selectedCount.coerceAtMost(totalAvailable)
    }

    val previewLearners = remember(sortedLearners, effectiveCount) {
        if (effectiveCount > 0) sortedLearners.take(effectiveCount) else sortedLearners
    }

    val denseRankData = remember(previewLearners, selectedCriteria) {
        val ranks = IntArray(previewLearners.size)
        var cur = 1
        var gCount = 0
        var sCount = 0
        var bCount = 0
        for (i in previewLearners.indices) {
            if (i == 0) {
                ranks[i] = 1
                gCount++
            } else {
                val prev = previewLearners[i - 1]
                val curr = previewLearners[i]
                val isEqual = when (selectedCriteria) {
                    TopOfficersRankingCriteria.COMPLETED_COURSES ->
                        curr.completedCount == prev.completedCount &&
                        curr.passedCount == prev.passedCount &&
                        curr.failedCount == prev.failedCount &&
                        Math.abs(curr.avgScore - prev.avgScore) < 0.1f

                    TopOfficersRankingCriteria.BALANCED_PERFORMANCE ->
                        Math.abs(curr.performanceScore - prev.performanceScore) < 0.15f ||
                        (curr.completedCount == prev.completedCount && curr.passedCount == prev.passedCount && curr.failedCount == prev.failedCount && Math.abs(curr.avgScore - prev.avgScore) < 0.1f)

                    TopOfficersRankingCriteria.EXAM_PASSES ->
                        curr.passedCount == prev.passedCount &&
                        curr.completedCount == prev.completedCount &&
                        Math.abs(curr.avgScore - prev.avgScore) < 0.1f

                    TopOfficersRankingCriteria.PASS_PERCENTAGE ->
                        curr.passRate == prev.passRate &&
                        curr.passedCount == prev.passedCount &&
                        curr.completedCount == prev.completedCount
                }
                if (isEqual) {
                    ranks[i] = ranks[i - 1]
                } else {
                    cur++
                    ranks[i] = cur
                }
                when (ranks[i]) {
                    1 -> gCount++
                    2 -> sCount++
                    3 -> bCount++
                }
            }
        }
        Triple(ranks, gCount, Pair(sCount, bCount))
    }
    val denseRanks = denseRankData.first
    val goldCount = denseRankData.second
    val silverCount = denseRankData.third.first
    val bronzeCount = denseRankData.third.second

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 680.dp)
                .testTag("dialog_export_top_officers"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFB45309))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFD97706)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "Export Top Active Officers",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Excel तालिका या आकर्षक इन्फ़ोग्राफ़िक PDF में एक्सपोर्ट करें",
                                fontSize = 11.sp,
                                color = Color(0xFFFEF3C7)
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Section 1: Ranking Metric / मानदंड
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Rank Officers By / रैंकिंग का आधार:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TopOfficersRankingCriteria.values().forEach { crit ->
                            val isCritSelected = selectedCriteria == crit
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedCriteria = crit },
                                color = if (isCritSelected) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.2.dp,
                                    if (isCritSelected) Color(0xFFD97706) else Color.Transparent
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RadioButton(
                                        selected = isCritSelected,
                                        onClick = { selectedCriteria = crit },
                                        colors = RadioButtonDefaults.colors(selectedColor = Color(0xFFD97706)),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = crit.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (isCritSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCritSelected) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = crit.desc,
                                            fontSize = 9.sp,
                                            color = Slate500
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 2: Count Selection
                    Text(
                        text = "Select Number of Top Officers / संख्या चुनें:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetCounts.forEach { count ->
                            val isSelected = selectedCount == count
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectedCount = count
                                    },
                                color = if (isSelected) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.5.dp,
                                    if (isSelected) Color(0xFFD97706) else Color.Transparent
                                )
                            ) {
                                Text(
                                    text = if (count == totalAvailable) "All ($count)" else "Top $count",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    // Section 3: Select Which Parameters / Columns to Include
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Parameters to Show in Export / फ़ील्ड्स चुनें:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { includePno = !includePno },
                                color = if (includePno) Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (includePno) GovSky600 else Color.Transparent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = includePno,
                                        onCheckedChange = { includePno = it },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("PNO (Emp ID) / पीएनओ", fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { includePosting = !includePosting },
                                color = if (includePosting) Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (includePosting) GovSky600 else Color.Transparent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = includePosting,
                                        onCheckedChange = { includePosting = it },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Posting / इकाई", fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { includeExams = !includeExams },
                                color = if (includeExams) Color(0xFFECFDF5) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (includeExams) Color(0xFF059669) else Color.Transparent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = includeExams,
                                        onCheckedChange = { includeExams = it },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Pass / Fail Exams", fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { includePassRate = !includePassRate },
                                color = if (includePassRate) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (includePassRate) Color(0xFFD97706) else Color.Transparent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = includePassRate,
                                        onCheckedChange = { includePassRate = it },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Pass Rate %", fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth(0.5f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { includeAvgScore = !includeAvgScore },
                                color = if (includeAvgScore) Color(0xFFFDF2F8) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (includeAvgScore) Color(0xFFDB2777) else Color.Transparent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = includeAvgScore,
                                        onCheckedChange = { includeAvgScore = it },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Avg Exam Score %", fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }

                    // Format selection: Excel vs Infographic PDF
                    Text(
                        text = "Choose Output Format / फ़ॉर्मेट चुनें:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Option 1: Excel Workbook
                        val isExcel = selectedFormat == TopOfficersExportFormat.EXCEL
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedFormat = TopOfficersExportFormat.EXCEL },
                            color = if (isExcel) Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (isExcel) GovSky600 else Color.Transparent
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GridOn,
                                        contentDescription = null,
                                        tint = if (isExcel) GovSky600 else Slate500,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Excel (.xlsx)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isExcel) GovSky600 else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Spreadsheet table with all ranks & stats",
                                    fontSize = 9.5.sp,
                                    color = Slate600
                                )
                            }
                        }

                        // Option 2: Infographic PDF
                        val isPdf = selectedFormat == TopOfficersExportFormat.INFOGRAPHIC_PDF
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedFormat = TopOfficersExportFormat.INFOGRAPHIC_PDF },
                            color = if (isPdf) Color(0xFFFFF1F2) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (isPdf) Color(0xFFE11D48) else Color.Transparent
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (isPdf) Color(0xFFE11D48) else Slate500,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Infographic PDF",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPdf) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Visual honor roll with Gold, Silver & Bronze medals",
                                    fontSize = 9.5.sp,
                                    color = Slate600
                                )
                            }
                        }
                    }

                    // Honor Batches (Score-based Grouping with Employee Counts)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "🏆 Honor Batches / पदक श्रेणियाँ (Score-Based Groups):",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Gold Card
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFEF3C7),
                                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFD97706))
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("🥇", fontSize = 13.sp)
                                        Text(
                                            text = "Gold (#1)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF92400E)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$goldCount Officers",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFB45309)
                                    )
                                    Text(
                                        text = "Top Score",
                                        fontSize = 9.sp,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }

                            // Silver Card
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF1F5F9),
                                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF94A3B8))
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("🥈", fontSize = 13.sp)
                                        Text(
                                            text = "Silver (#2)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF334155)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$silverCount Officers",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF475569)
                                    )
                                    Text(
                                        text = "2nd Tier",
                                        fontSize = 9.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }

                            // Bronze Card
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFFEDD5),
                                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFEA580C))
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("🥉", fontSize = 13.sp)
                                        Text(
                                            text = "Bronze (#3)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF9A3412)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$bronzeCount Officers",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFC2410C)
                                    )
                                    Text(
                                        text = "3rd Tier",
                                        fontSize = 9.sp,
                                        color = Color(0xFF7C2D12)
                                    )
                                }
                            }
                        }
                    }

                    // Summary card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Export Details Preview / पूर्वावलोकन",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val paramList = buildList {
                                add("Rank")
                                if (includePno) add("PNO (Emp ID)")
                                add("Officer Name")
                                add("Designation")
                                if (includePosting) add("Posting / Unit")
                                add("Completed Courses")
                                if (includeExams) add("Passed/Failed Exams")
                                if (includePassRate) add("Pass Rate %")
                                if (includeAvgScore) add("Avg Score %")
                                if (selectedCriteria == TopOfficersRankingCriteria.BALANCED_PERFORMANCE) add("Quality Score")
                            }.joinToString(", ")

                            val countLabel = if (effectiveCount == totalAvailable) "All ($totalAvailable)" else "Top $effectiveCount"
                            val modeDesc = "• $countLabel officers ranked by: ${selectedCriteria.label} (जनपद बस्ती)."

                            val summaryText = if (selectedFormat == TopOfficersExportFormat.EXCEL) {
                                "$modeDesc\n• 🥇 Gold: $goldCount Officers (#1) | 🥈 Silver: $silverCount Officers (#2) | 🥉 Bronze: $bronzeCount Officers (#3)\n• Equal performance par Same Rank aur PNO na hone par Blank ('—') rahega.\n• Columns: $paramList.\n• Output: Genuine Microsoft Excel Workbook (.xlsx)."
                            } else {
                                "$modeDesc\n• 🥇 Gold: $goldCount Officers (#1) | 🥈 Silver: $silverCount Officers (#2) | 🥉 Bronze: $bronzeCount Officers (#3)\n• Equal performance par Same Rank aur PNO na hone par Blank ('—') rahega.\n• Columns included: $paramList.\n• Output: High-resolution Printable PDF document (.pdf)."
                            }
                            Text(
                                text = summaryText,
                                fontSize = 10.sp,
                                color = Slate600,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Cancel", color = Slate600, fontSize = 12.sp)
                        }

                        val effectiveCount = selectedCount.coerceAtMost(totalAvailable)
                        val isEnabled = effectiveCount > 0

                        Button(
                            onClick = {
                                onExport(
                                    effectiveCount,
                                    selectedFormat,
                                    selectedCriteria,
                                    includePosting,
                                    includeExams,
                                    includePassRate,
                                    includeAvgScore,
                                    includePno,
                                    sortedLearners.take(effectiveCount)
                                )
                            },
                            enabled = isEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedFormat == TopOfficersExportFormat.EXCEL) Color(0xFFD97706) else Color(0xFFE11D48)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            modifier = Modifier
                                .testTag("btn_confirm_export_top_officers")
                                .defaultMinSize(minHeight = 38.dp)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            val countLabel = if (effectiveCount == totalAvailable) "All ($totalAvailable)" else "Top $effectiveCount"
                            val extLabel = if (selectedFormat == TopOfficersExportFormat.EXCEL) ".xlsx" else "PDF"
                            Text(
                                text = "Export $countLabel $extLabel",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

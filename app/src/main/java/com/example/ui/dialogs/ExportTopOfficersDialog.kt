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
    onExport: (
        count: Int,
        format: TopOfficersExportFormat,
        criteria: TopOfficersRankingCriteria,
        includePosting: Boolean,
        includeExams: Boolean,
        includePassRate: Boolean,
        includeAvgScore: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val totalAvailable = topLearners.size
    val presetCounts = remember(totalAvailable) {
        listOf(10, 25, 50, 100, 250, totalAvailable).distinct().filter { it > 0 }
    }

    var selectedCount by remember { mutableStateOf(if (totalAvailable >= 50) 50 else totalAvailable) }
    var selectedFormat by remember { mutableStateOf(TopOfficersExportFormat.EXCEL) }
    var selectedCriteria by remember { mutableStateOf(TopOfficersRankingCriteria.BALANCED_PERFORMANCE) }

    // Column & Metric parameter checkboxes
    var includePosting by remember { mutableStateOf(true) }
    var includeExams by remember { mutableStateOf(true) }
    var includePassRate by remember { mutableStateOf(true) }
    var includeAvgScore by remember { mutableStateOf(true) }

    // Re-sort the available learners according to selected criteria to show accurate preview
    val sortedLearners = remember(topLearners, selectedCriteria) {
        when (selectedCriteria) {
            TopOfficersRankingCriteria.COMPLETED_COURSES -> topLearners.sortedWith(
                compareByDescending<LearnerStat> { it.completedCount }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.passRate }
            )
            TopOfficersRankingCriteria.BALANCED_PERFORMANCE -> topLearners.sortedWith(
                compareByDescending<LearnerStat> { it.performanceScore }
                    .thenByDescending { it.completedCount }
                    .thenByDescending { it.avgScore }
            )
            TopOfficersRankingCriteria.EXAM_PASSES -> topLearners.sortedWith(
                compareByDescending<LearnerStat> { it.passedCount }
                    .thenByDescending { it.completedCount }
                    .thenByDescending { it.avgScore }
            )
            TopOfficersRankingCriteria.PASS_PERCENTAGE -> topLearners.sortedWith(
                compareByDescending<LearnerStat> { it.passRate }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.completedCount }
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presetCounts.forEach { count ->
                            val isSelected = selectedCount == count
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedCount = count },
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
                                    modifier = Modifier.padding(vertical = 10.dp),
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
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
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
                                add("Officer Name")
                                add("Designation")
                                if (includePosting) add("Posting / Unit")
                                add("Completed Courses")
                                if (includeExams) add("Passed/Failed Exams")
                                if (includePassRate) add("Pass Rate %")
                                if (includeAvgScore) add("Avg Score %")
                                if (selectedCriteria == TopOfficersRankingCriteria.BALANCED_PERFORMANCE) add("Quality Score")
                            }.joinToString(", ")

                            val summaryText = if (selectedFormat == TopOfficersExportFormat.EXCEL) {
                                "• Top $selectedCount officers ranked by: ${selectedCriteria.label}.\n• Columns: $paramList.\n• Output: Genuine Microsoft Excel Workbook (.xlsx)."
                            } else {
                                "• Top $selectedCount officers ranked by: ${selectedCriteria.label}.\n• Features Gold, Silver & Bronze podium medals with selected parameters table.\n• Columns included: $paramList.\n• Output: High-resolution Printable PDF document (.pdf)."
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = Slate600)
                        }

                        Button(
                            onClick = {
                                onExport(
                                    selectedCount,
                                    selectedFormat,
                                    selectedCriteria,
                                    includePosting,
                                    includeExams,
                                    includePassRate,
                                    includeAvgScore
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedFormat == TopOfficersExportFormat.EXCEL) Color(0xFFD97706) else Color(0xFFE11D48)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_confirm_export_top_officers")
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            val btnLabel = if (selectedFormat == TopOfficersExportFormat.EXCEL) {
                                "Download Top $selectedCount (.xlsx)"
                            } else {
                                "Generate Top $selectedCount Infographic (.pdf)"
                            }
                            Text(btnLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

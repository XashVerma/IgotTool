package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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

@Composable
fun ExportTopOfficersDialog(
    topLearners: List<LearnerStat>,
    onExport: (count: Int, format: TopOfficersExportFormat) -> Unit,
    onDismiss: () -> Unit
) {
    val totalAvailable = topLearners.size
    val presetCounts = remember(totalAvailable) {
        listOf(10, 25, 50, 100, 250, totalAvailable).distinct().filter { it > 0 }
    }

    var selectedCount by remember { mutableStateOf(if (totalAvailable >= 50) 50 else totalAvailable) }
    var selectedFormat by remember { mutableStateOf(TopOfficersExportFormat.EXCEL) }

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
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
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
                                text = "Export Details Preview",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val summaryText = if (selectedFormat == TopOfficersExportFormat.EXCEL) {
                                "• File contains top $selectedCount officers ranked by completed courses.\n• Columns: Rank, Officer Name, Designation, Posting, Completed Courses.\n• Output: Genuine Microsoft Excel Workbook (.xlsx)."
                            } else {
                                "• File contains top $selectedCount officers ranked in an executive PDF layout.\n• Features Gold, Silver & Bronze medal podium cards and complete roster table.\n• Output: High-resolution Printable PDF document (.pdf)."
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
                            onClick = { onExport(selectedCount, selectedFormat) },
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

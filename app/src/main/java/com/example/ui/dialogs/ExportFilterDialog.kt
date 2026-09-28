package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.model.TrainingRecord
import com.example.ui.theme.*

data class ExportColumnOption(
    val key: String,
    val title: String,
    val subText: String,
    val isDefault: Boolean = true
)

@Composable
fun ExportFilterDialog(
    filteredRecords: List<TrainingRecord>,
    onExport: (selectedKeys: Set<String>, records: List<TrainingRecord>) -> Unit,
    onDismiss: () -> Unit
) {
    val availableColumns = remember {
        listOf(
            ExportColumnOption("name", "Officer Full Name", "Full name of the officer", true),
            ExportColumnOption("desig", "Designation", "Current rank or title", true),
            ExportColumnOption("posting", "Place of Posting", "District or office assignment", true),
            ExportColumnOption("pno", "PNO / Employee ID", "Unique police personnel number", true),
            ExportColumnOption("phone", "Mobile Number", "Registered phone contact", true),
            ExportColumnOption("email", "Email Address", "Email identity", false),
            ExportColumnOption("course", "Course Name", "Enrolled training module", true),
            ExportColumnOption("progress", "Progress Percentage (%)", "Linear progress 0–100%", true),
            ExportColumnOption("status", "Training Status", "Completed, In-Progress, Not Started", true),
            ExportColumnOption("comp_date", "Completion Date", "Date of course completion", true),
            ExportColumnOption("enr_date", "Enrollment Date", "Registration or start date", false),
            ExportColumnOption("batch", "Batch Name", "Assigned training batch", false),
            ExportColumnOption("cert_gen", "Certificate Issued", "Yes/No certificate generated", false),
            ExportColumnOption("cert_id", "Certificate ID", "Official credential ID", false)
        )
    }

    val selectedKeys = remember {
        mutableStateMapOf<String, Boolean>().apply {
            availableColumns.forEach { put(it.key, it.isDefault) }
        }
    }

    val selectedCount = selectedKeys.values.count { it }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .testTag("dialog_export_filter"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GovNavy900)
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
                                .background(GovSky600),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "Export Filtered List to Excel",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${filteredRecords.size} records matched • Select columns to include",
                                fontSize = 11.sp,
                                color = GovSky100
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // Quick Select / Deselect Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$selectedCount of ${availableColumns.size} columns selected",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { availableColumns.forEach { selectedKeys[it.key] = true } },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Select All", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GovSky600)
                        }
                        TextButton(
                            onClick = { availableColumns.forEach { selectedKeys[it.key] = false } },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate500)
                        }
                    }
                }

                // Scrollable Column Selection List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableColumns.forEach { col ->
                        val isChecked = selectedKeys[col.key] ?: false
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedKeys[col.key] = !isChecked },
                            color = if (isChecked) GovSky50 else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isChecked) GovSky500 else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { selectedKeys[col.key] = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = GovSky600,
                                        checkmarkColor = Color.White
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = col.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isChecked) GovNavy900 else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = col.subText,
                                        fontSize = 10.sp,
                                        color = Slate500
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Export Action Bar
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = Slate600)
                        }

                        Button(
                            onClick = {
                                val keys = selectedKeys.filter { it.value }.keys.toSet()
                                onExport(keys, filteredRecords)
                            },
                            enabled = selectedCount > 0 && filteredRecords.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = GovNavy900),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("btn_confirm_export_excel")
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Export ${filteredRecords.size} Records (Excel CSV)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

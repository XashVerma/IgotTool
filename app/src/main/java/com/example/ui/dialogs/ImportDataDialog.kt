package com.example.ui.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*

@Composable
fun ImportDataDialog(
    onImportUris: (List<Uri>) -> Unit,
    onImportPaste: (String) -> Unit,
    onLoadDemoData: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = File Picker, 1 = Paste CSV Text
    val context = LocalContext.current

    // Individual file slots
    var progressUri by remember { mutableStateOf<Uri?>(null) }
    var progressName by remember { mutableStateOf<String?>(null) }
    var masterUri by remember { mutableStateOf<Uri?>(null) }
    var masterName by remember { mutableStateOf<String?>(null) }

    var pasteText by remember { mutableStateOf("") }

    // Multi-file picker contract
    val multiDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onImportUris(uris)
        }
    }

    // Single slot pickers
    val progressFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            progressUri = it
            progressName = it.lastPathSegment?.substringAfterLast('/') ?: "Progress_File.csv"
        }
    }

    val masterFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            masterUri = it
            masterName = it.lastPathSegment?.substringAfterLast('/') ?: "Master_Directory.csv"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.88f)
                    .testTag("dialog_import_data"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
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
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "Import Training Datasets",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Load Progress & Master Directory files at once",
                                fontSize = 11.sp,
                                color = GovSky100
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // Tabs
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Slate100
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Select CSV Files", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Paste CSV Text", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                }

                if (selectedTab == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // OPTION 1: INSTANT MULTI-FILE PICKER
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    multiDocLauncher.launch(arrayOf("*/*"))
                                }
                                .testTag("btn_pick_both_files"),
                            color = GovSky50,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, GovSky500)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(GovSky600),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.FileOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pick Both Files at Once (Multi-Select)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GovNavy900
                                    )
                                    Text(
                                        text = "Select both Progress & Master CSVs together in file manager. Auto-detects schemas.",
                                        fontSize = 11.sp,
                                        color = Slate600
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = GovSky600)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = Slate200)
                            Text(
                                text = "  OR SELECT INDIVIDUALLY  ",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate400
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = Slate200)
                        }

                        // SLOT 1: Course Progress CSV
                        FileSlotCard(
                            title = "1. Course Progress File",
                            subtitle = "Contains: Content_Name, Progress_Percentage, Completed_On",
                            fileName = progressName,
                            icon = Icons.Default.TrendingUp,
                            accentColor = GovSky600,
                            onPick = {
                                progressFileLauncher.launch(arrayOf("*/*"))
                            },
                            onClear = {
                                progressUri = null
                                progressName = null
                            },
                            testTag = "slot_progress_csv"
                        )

                        // SLOT 2: Master Directory CSV
                        FileSlotCard(
                            title = "2. Master Officers Directory File",
                            subtitle = "Contains: Full_Name, Designation, Place of Posting, PNO, Phone",
                            fileName = masterName,
                            icon = Icons.Default.Badge,
                            accentColor = Color(0xFF4F46E5),
                            onPick = {
                                masterFileLauncher.launch(arrayOf("*/*"))
                            },
                            onClear = {
                                masterUri = null
                                masterName = null
                            },
                            testTag = "slot_master_csv"
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        // Bottom Actions
                        val hasSelectedFiles = progressUri != null || masterUri != null
                        Button(
                            onClick = {
                                val list = listOfNotNull(progressUri, masterUri)
                                if (list.isNotEmpty()) {
                                    onImportUris(list)
                                }
                            },
                            enabled = hasSelectedFiles,
                            colors = ButtonDefaults.buttonColors(containerColor = GovNavy900),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("btn_import_selected_slots")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (progressUri != null && masterUri != null) "Import Both Selected Files" else "Import Selected File(s)",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TextButton(
                            onClick = onLoadDemoData,
                            modifier = Modifier.fillMaxWidth().testTag("btn_load_demo_fallback")
                        ) {
                            Text("Or reset & reload demo Karmayogi data", fontSize = 11.sp, color = GovSky600)
                        }
                    }
                } else {
                    // TAB 1: PASTE CSV TEXT
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Paste Raw CSV Content:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate800
                        )

                        OutlinedTextField(
                            value = pasteText,
                            onValueChange = { pasteText = it },
                            textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, lineHeight = 16.sp),
                            placeholder = { Text("Paste CSV rows here with headers (e.g. Employee Id, Content_Name...)", fontSize = 12.sp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("input_paste_csv_text"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GovSky600,
                                unfocusedBorderColor = Slate200,
                                focusedContainerColor = Slate50,
                                unfocusedContainerColor = Slate50
                            )
                        )

                        Button(
                            onClick = {
                                if (pasteText.isNotBlank()) {
                                    onImportPaste(pasteText)
                                }
                            },
                            enabled = pasteText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = GovNavy900),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("btn_parse_pasted_csv")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Parse & Load Pasted CSV", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
fun FileSlotCard(
    title: String,
    subtitle: String,
    fileName: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    onPick: () -> Unit,
    onClear: () -> Unit,
    testTag: String
) {
    val isSelected = fileName != null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        color = if (isSelected) Color(0xFFF0FDF4) else Slate50,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isSelected) Color(0xFF86EFAC) else Slate200
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) Color(0xFFD1FAE5) else Slate200),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (isSelected) StatusCompleted else Slate600,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
                Text(
                    text = if (isSelected) "Selected: $fileName" else subtitle,
                    fontSize = 10.sp,
                    color = if (isSelected) StatusCompleted else Slate500,
                    maxLines = 1
                )
            }

            if (isSelected) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color(0xFFE11D48), modifier = Modifier.size(18.dp))
                }
            } else {
                Button(
                    onClick = onPick,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Select", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

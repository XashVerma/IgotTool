package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*

@Composable
fun CloudSyncDialog(
    initialProgressUrl: String = "",
    initialMasterUrl: String = "",
    onSync: (progressUrl: String, masterUrl: String) -> Unit,
    onDismiss: () -> Unit
) {
    var progressUrl by remember {
        mutableStateOf(initialProgressUrl.ifEmpty { com.example.data.DataPersistenceManager.DEFAULT_PROGRESS_URL })
    }
    var masterUrl by remember {
        mutableStateOf(initialMasterUrl.ifEmpty { com.example.data.DataPersistenceManager.DEFAULT_MASTER_URL })
    }
    val clipboardManager = LocalClipboardManager.current

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .testTag("dialog_cloud_sync"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(StatusCompletedBg, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Cloud Sync",
                            tint = StatusCompleted,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Google Drive & Sheets Sync",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = "Fetch live training CSV data directly from cloud links",
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Input 1: Progress Data URL
                Text(
                    text = "1. Course Progress Sheet / Drive Link:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate800
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = progressUrl,
                    onValueChange = { progressUrl = it },
                    placeholder = { Text("https://docs.google.com/spreadsheets/d/... or drive link", fontSize = 11.sp) },
                    trailingIcon = {
                        if (progressUrl.isNotEmpty()) {
                            IconButton(onClick = { progressUrl = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        } else {
                            IconButton(onClick = {
                                clipboardManager.getText()?.text?.let { progressUrl = it }
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste", tint = StatusCompleted, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cloud_progress_url"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StatusCompleted,
                        unfocusedBorderColor = Slate200,
                        focusedContainerColor = Slate50,
                        unfocusedContainerColor = Slate50
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Input 2: Master Directory URL
                Text(
                    text = "2. Master Officers Directory Link (Optional):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate800
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = masterUrl,
                    onValueChange = { masterUrl = it },
                    placeholder = { Text("https://docs.google.com/spreadsheets/d/... or drive link", fontSize = 11.sp) },
                    trailingIcon = {
                        if (masterUrl.isNotEmpty()) {
                            IconButton(onClick = { masterUrl = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        } else {
                            IconButton(onClick = {
                                clipboardManager.getText()?.text?.let { masterUrl = it }
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste", tint = StatusCompleted, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cloud_master_url"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StatusCompleted,
                        unfocusedBorderColor = Slate200,
                        focusedContainerColor = Slate50,
                        unfocusedContainerColor = Slate50
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = Color(0xFFF0FDF4),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = StatusCompleted, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Supported Cloud Link Formats",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StatusCompleted
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• Google Sheet URL (edit, share, or published to web)\n• Google Drive File Share URL (/file/d/... or open?id=...)\n• Ensure file permission is set to: 'Anyone with the link can view'\n• If only Course Progress sheet is synced, master officer directory will be auto-indexed from progress rows!",
                            fontSize = 10.sp,
                            color = Slate700,
                            lineHeight = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = Slate600)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSync(progressUrl, masterUrl) },
                        enabled = progressUrl.isNotBlank() || masterUrl.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusCompleted),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("execute_cloud_sync_btn")
                    ) {
                        Text("Sync Now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

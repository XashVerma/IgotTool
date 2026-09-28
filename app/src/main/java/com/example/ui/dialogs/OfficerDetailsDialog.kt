package com.example.ui.dialogs

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.MasterOfficer
import com.example.model.TimelineMonth
import com.example.model.TrainingRecord
import com.example.ui.theme.*

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficerDetailsDialog(
    record: TrainingRecord?,
    allRecords: List<TrainingRecord>,
    masterOfficer: MasterOfficer?,
    timeline: List<TimelineMonth>,
    onDismiss: () -> Unit
) {
    if (record == null && masterOfficer == null) return

    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) } // 0 = Profile & Timeline, 1 = UP Police Portal

    val officerName = masterOfficer?.name ?: record?.fullName ?: "Officer Profile"
    val officerDesig = masterOfficer?.designation ?: record?.designation ?: "—"
    val officerPosting = masterOfficer?.posting ?: record?.posting ?: "—"
    val officerPno = masterOfficer?.pno ?: record?.pno ?: ""
    val officerPhone = masterOfficer?.phone ?: record?.phone ?: ""
    val officerEmail = masterOfficer?.email ?: record?.email ?: ""

    val initials = remember(officerName) {
        val parts = officerName.trim().split(" ")
        if (parts.size >= 2) "${parts[0].firstOrNull() ?: 'O'}${parts[1].firstOrNull() ?: 'P'}".uppercase()
        else officerName.take(2).uppercase()
    }

    val portalUrl = if (officerPno.isNotEmpty()) {
        "http://45.64.159.163/uppolice/login/hc/detail.php?id=$officerPno"
    } else {
        "http://45.64.159.163/uppolice/login/hc/"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .testTag("dialog_officer_details"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Dialog Header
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(GovSky100),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = GovNavy900
                            )
                        }

                        Column {
                            Text(
                                text = officerName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "$officerDesig • $officerPosting",
                                fontSize = 11.sp,
                                color = GovSky100
                            )
                            if (officerPno.isNotEmpty()) {
                                Text(
                                    text = "PNO: $officerPno",
                                    fontSize = 11.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF67E8F9)
                                )
                            }
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // Tab Row (Profile vs UP Police Portal)
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = GovSky600
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Training & Profile", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("UP Police Portal", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                }

                // Tab Content
                if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // SECTION 1: Horizontal Training Pattern Timeline
                        item {
                            Text(
                                text = "Training Timeline & Monthly Pattern",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            if (timeline.isEmpty()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "No training timeline records available.",
                                        fontSize = 11.sp,
                                        color = Slate400,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    timeline.forEach { month ->
                                        val isHigh = month.completedCount > 0
                                        Surface(
                                            modifier = Modifier.width(140.dp),
                                            color = if (isHigh) Color(0xFFF0FDF4) else Slate50,
                                            shape = RoundedCornerShape(10.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isHigh) Color(0xFF86EFAC) else Slate200
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = month.period,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Slate800
                                                    )
                                                    Text(
                                                        text = "${month.completedCount}/${month.totalCount}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isHigh) StatusCompleted else Slate600
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = month.courseNames.firstOrNull() ?: "Course",
                                                    fontSize = 9.sp,
                                                    color = Slate600,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // SECTION 2: Active Selected Course Track Card
                        if (record != null) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = GovSky50,
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, GovSky100)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "ACTIVE COURSE TRACK",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = GovSky600
                                            )
                                            Surface(
                                                color = if (record.progressPct >= 100f) StatusCompletedBg else GovSky100,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = record.status,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (record.progressPct >= 100f) StatusCompleted else GovSky600,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))

                                        Text(
                                            text = record.courseName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate900
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Progress:", fontSize = 11.sp, color = Slate600)
                                            Text("${record.progressPct.toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate800)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { (record.progressPct / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(CircleShape),
                                            color = if (record.progressPct >= 100f) StatusCompleted else GovSky600,
                                            trackColor = Slate200
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Batch: ${record.batchName}", fontSize = 10.sp, color = Slate600)
                                            Text("Enrolled: ${record.enrolledOn}", fontSize = 10.sp, color = Slate600)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Completed: ${record.completedOn}", fontSize = 10.sp, color = Slate600)
                                            Text("Certificate: ${record.certificateId}", fontSize = 10.sp, color = Slate600)
                                        }
                                    }
                                }
                            }
                        }

                        // SECTION 3: All Enrolled Courses by This Officer
                        item {
                            Text(
                                text = "All Enrolled Courses (${allRecords.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate800
                            )
                        }

                        if (allRecords.isEmpty()) {
                            item {
                                Text("No courses enrolled yet.", fontSize = 11.sp, color = Slate500)
                            }
                        } else {
                            items(allRecords) { r ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Slate50,
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Slate200)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(r.courseName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                            Text("Completed on: ${r.completedOn}", fontSize = 9.sp, color = Slate500)
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text("${r.progressPct.toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate700)
                                            val badgeBg = if (r.progressPct >= 100f) StatusCompletedBg else GovSky100
                                            val badgeColor = if (r.progressPct >= 100f) StatusCompleted else GovSky600
                                            Surface(color = badgeBg, shape = RoundedCornerShape(4.dp)) {
                                                Text(r.status, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = badgeColor, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // SECTION 4: Official Identity Grid
                        item {
                            Text(
                                text = "Official Master Directory Identity",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            val fields = listOf(
                                "Employee ID (PNO)" to officerPno.ifEmpty { "—" },
                                "Phone Number" to officerPhone.ifEmpty { "—" },
                                "Email Address" to officerEmail.ifEmpty { "—" },
                                "Place of Posting" to officerPosting,
                                "Designation" to officerDesig,
                                "Karma Points" to (masterOfficer?.karmaPoints ?: "—")
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (chunk in fields.chunked(2)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        chunk.forEach { (label, value) ->
                                            Surface(
                                                modifier = Modifier.weight(1f),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(8.dp),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text(label, fontSize = 9.sp, color = Slate400)
                                                    Text(value, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // TAB 2: UP Police Service Record Portal
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(14.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = GovNavy900,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "UP Police Service Record Lookup",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Officer PNO: $officerPno • $officerPosting (Live Online Verification)",
                                    fontSize = 11.sp,
                                    color = Color(0xFF67E8F9)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // In-App WebView
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Slate200)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        webViewClient = WebViewClient()
                                        loadUrl(portalUrl)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

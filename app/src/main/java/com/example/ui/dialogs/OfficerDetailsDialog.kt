package com.example.ui.dialogs

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.ContactsContract
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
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
import androidx.core.content.FileProvider
import com.example.model.MasterOfficer
import com.example.model.TimelineMonth
import com.example.model.TrainingRecord
import com.example.ui.theme.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    // Preload verification portal in background immediately when officer details opens with full zoom & iframe support
    val preloadedWebView = remember(portalUrl) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.textZoom = 100
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val js = """
                        javascript:(function() {
                            var meta = document.querySelector('meta[name=viewport]');
                            if (!meta) {
                                meta = document.createElement('meta');
                                meta.name = 'viewport';
                                document.getElementsByTagName('head')[0].appendChild(meta);
                            }
                            meta.setAttribute('content', 'width=device-width, initial-scale=1.0, minimum-scale=0.25, maximum-scale=8.0, user-scalable=yes');
                            document.documentElement.style.overflow = 'auto';
                            document.body.style.overflow = 'auto';
                            var iframes = document.getElementsByTagName('iframe');
                            for (var i = 0; i < iframes.length; i++) {
                                try {
                                    iframes[i].style.width = '100%';
                                    iframes[i].style.minWidth = '100%';
                                    iframes[i].setAttribute('scrolling', 'yes');
                                } catch (e) {}
                            }
                        })();
                    """.trimIndent()
                    view?.evaluateJavascript(js, null)
                }
            }
            loadUrl(portalUrl)
        }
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
                    // TAB 2: Direct Preloaded Online Verification (Zero Lag, Lookup banner removed)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        // Quick Action Top Strip
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Verified, contentDescription = null, tint = StatusCompleted, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Online Record: PNO $officerPno",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { preloadedWebView.zoomIn() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { preloadedWebView.zoomOut() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { preloadedWebView.reload() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Reload", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl))
                                            context.startActivity(browserIntent)
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in Browser", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // In-App Preloaded WebView filling full available space directly
                        AndroidView(
                            factory = { preloadedWebView },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // BOTTOM ACTION DOCK: Call, WhatsApp, Direct Save Contact, PDF Export
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 4.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Direct Call Button
                        FilledTonalButton(
                            onClick = {
                                val clean = officerPhone.filter { it.isDigit() }
                                if (clean.isNotEmpty()) {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
                                    context.startActivity(intent)
                                } else {
                                    Toast.makeText(context, "No phone number available", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFDCFCE7),
                                contentColor = Color(0xFF15803D)
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = "Call", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Call", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // 2. Direct WhatsApp Button
                        FilledTonalButton(
                            onClick = {
                                val clean = officerPhone.filter { it.isDigit() }
                                if (clean.isNotEmpty()) {
                                    val phoneWithCode = if (clean.length == 10) "91$clean" else clean
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phoneWithCode?text=Hello%20${Uri.encode(officerName)}"))
                                    context.startActivity(intent)
                                } else {
                                    Toast.makeText(context, "No phone number available", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1.15f)
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFD1FAE5),
                                contentColor = Color(0xFF047857)
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = "WhatsApp", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // 3. Direct Save Contact Button
                        FilledTonalButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_INSERT).apply {
                                    type = ContactsContract.RawContacts.CONTENT_TYPE
                                    putExtra(ContactsContract.Intents.Insert.NAME, officerName)
                                    if (officerPhone.isNotEmpty()) {
                                        putExtra(ContactsContract.Intents.Insert.PHONE, officerPhone)
                                        putExtra(ContactsContract.Intents.Insert.PHONE_TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_WORK)
                                    }
                                    if (officerEmail.isNotEmpty()) {
                                        putExtra(ContactsContract.Intents.Insert.EMAIL, officerEmail)
                                        putExtra(ContactsContract.Intents.Insert.EMAIL_TYPE, ContactsContract.CommonDataKinds.Email.TYPE_WORK)
                                    }
                                    if (officerDesig.isNotEmpty() || officerPosting.isNotEmpty()) {
                                        putExtra(ContactsContract.Intents.Insert.COMPANY, "UP Police - $officerPosting")
                                        putExtra(ContactsContract.Intents.Insert.JOB_TITLE, officerDesig)
                                    }
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not open contacts: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1.05f)
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFE0E7FF),
                                contentColor = Color(0xFF4338CA)
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Save Contact", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // 4. Download Full Profile as PDF Button
                        Button(
                            onClick = {
                                exportOfficerProfilePdf(
                                    context = context,
                                    officerName = officerName,
                                    designation = officerDesig,
                                    posting = officerPosting,
                                    pno = officerPno,
                                    phone = officerPhone,
                                    email = officerEmail,
                                    records = allRecords,
                                    karmaPoints = masterOfficer?.karmaPoints ?: "—"
                                )
                            },
                            modifier = Modifier
                                .weight(1.15f)
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GovNavy900,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Generates an official, beautifully styled PDF document of the officer's full training & identity record
 * and directly saves and launches open/share intent.
 */
fun exportOfficerProfilePdf(
    context: Context,
    officerName: String,
    designation: String,
    posting: String,
    pno: String,
    phone: String,
    email: String,
    records: List<TrainingRecord>,
    karmaPoints: String
) {
    try {
        val pdfDoc = android.graphics.pdf.PdfDocument()
        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            textSize = 17f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(100, 116, 139)
            textSize = 10f
            isAntiAlias = true
        }
        val headerBg = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42) // GovNavy900
        }
        val textPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(30, 41, 59)
            textSize = 10.5f
            isAntiAlias = true
        }
        val boldPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            textSize = 10.5f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val linePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(226, 232, 240)
            strokeWidth = 1f
        }

        // Draw top header banner
        canvas.drawRect(0f, 0f, 595f, 65f, headerBg)
        val headerTitle = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 15f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val headerSub = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(186, 230, 253) // GovSky200
            textSize = 9.5f
            isAntiAlias = true
        }
        canvas.drawText("iGOT Karmayogi • Civil Services Officer Record", 30f, 32f, headerTitle)
        canvas.drawText("Uttar Pradesh Police Training & Capacity Building Analytics", 30f, 48f, headerSub)

        var y = 92f
        canvas.drawText(officerName, 30f, y, titlePaint)
        y += 16f
        canvas.drawText("$designation • $posting", 30f, y, subPaint)
        y += 18f

        // Draw Info Card
        val boxPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(248, 250, 252)
        }
        canvas.drawRect(30f, y, 565f, y + 68f, boxPaint)
        canvas.drawLine(30f, y, 565f, y, linePaint)
        canvas.drawLine(30f, y + 68f, 565f, y + 68f, linePaint)

        canvas.drawText("PNO / Employee ID:", 42f, y + 20f, subPaint)
        canvas.drawText(pno.ifEmpty { "—" }, 145f, y + 20f, boldPaint)

        canvas.drawText("Phone Number:", 320f, y + 20f, subPaint)
        canvas.drawText(phone.ifEmpty { "—" }, 400f, y + 20f, boldPaint)

        canvas.drawText("Place of Posting:", 42f, y + 40f, subPaint)
        canvas.drawText(posting, 145f, y + 40f, boldPaint)

        canvas.drawText("Email Address:", 320f, y + 40f, subPaint)
        canvas.drawText(email.ifEmpty { "—" }, 400f, y + 40f, boldPaint)

        canvas.drawText("Karma Points:", 42f, y + 60f, subPaint)
        canvas.drawText(karmaPoints, 145f, y + 60f, boldPaint)

        y += 90f

        // Training Summary
        val completedCount = records.count { it.status.equals("completed", true) || it.progressPct >= 100f }
        val compPct = if (records.isNotEmpty()) ((completedCount.toFloat() / records.size) * 100).toInt() else 0
        canvas.drawText("Enrolled Courses (${records.size}) • Completed: $completedCount ($compPct% Compliance)", 30f, y, titlePaint.apply { textSize = 12.5f })
        y += 16f

        // Table Header
        val thBg = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(241, 245, 249)
        }
        canvas.drawRect(30f, y, 565f, y + 22f, thBg)
        canvas.drawText("#", 36f, y + 15f, boldPaint.apply { textSize = 9f })
        canvas.drawText("Course Name", 60f, y + 15f, boldPaint)
        canvas.drawText("Progress", 365f, y + 15f, boldPaint)
        canvas.drawText("Status", 425f, y + 15f, boldPaint)
        canvas.drawText("Completed On", 490f, y + 15f, boldPaint)
        y += 24f

        for (i in 0 until records.size) {
            if (y > 795f) break // Protect page bottom
            val r = records[i]
            canvas.drawText("${i + 1}", 36f, y + 13f, textPaint.apply { textSize = 9f })
            val cName = if (r.courseName.length > 48) r.courseName.take(45) + "..." else r.courseName
            canvas.drawText(cName, 60f, y + 13f, textPaint)
            canvas.drawText("${r.progressPct.toInt()}%", 365f, y + 13f, boldPaint)
            canvas.drawText(r.status, 425f, y + 13f, textPaint)
            canvas.drawText(r.completedOn, 490f, y + 13f, textPaint)
            y += 19f
            canvas.drawLine(30f, y - 2f, 565f, y - 2f, linePaint)
        }

        // Footer
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        canvas.drawText("Generated on ${sdf.format(Date())} via IgotTool • UP Police Service Records", 30f, 825f, subPaint.apply { textSize = 8f })

        pdfDoc.finishPage(page)

        val cleanName = officerName.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val fileName = "Officer_${cleanName}_Record.pdf"
        val outDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val pdfFile = File(outDir, fileName)

        FileOutputStream(pdfFile).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()

        // Launch native viewer/share
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(viewIntent, "Open Officer PDF Report"))
        Toast.makeText(context, "PDF saved: $fileName", Toast.LENGTH_LONG).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Error creating PDF: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

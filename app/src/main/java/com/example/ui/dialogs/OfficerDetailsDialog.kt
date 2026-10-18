package com.example.ui.dialogs

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.ContactsContract
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import com.example.model.MasterOfficer
import com.example.model.TimelineMonth
import com.example.model.TrainingRecord
import com.example.model.UserAssessmentRecord
import com.example.ui.theme.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun isAssessmentPassed(a: UserAssessmentRecord): Boolean {
    val p = a.pass.trim().lowercase()
    if (p in listOf("yes", "pass", "passed", "true", "1", "y")) return true
    if (p in listOf("no", "fail", "failed", "false", "0", "n")) return false
    if (a.cutoffPercentage > 0) return a.latestPercentage >= a.cutoffPercentage
    return a.latestPercentage >= 50.0 || a.latestPercentage >= 100.0
}

private fun wrapOfficerCourseName(name: String, maxChars: Int = 46): Pair<String, String?> {
    val clean = name.trim()
    if (clean.length <= maxChars) return Pair(clean, null)
    val words = clean.split(" ")
    val line1 = StringBuilder()
    var splitIndex = 0
    for (i in words.indices) {
        val word = words[i]
        if (line1.isEmpty() || line1.length + 1 + word.length <= maxChars) {
            if (line1.isNotEmpty()) line1.append(" ")
            line1.append(word)
            splitIndex = i + 1
        } else {
            break
        }
    }
    val line2Words = words.subList(splitIndex, words.size)
    if (line2Words.isEmpty()) {
        return Pair(clean.take(maxChars), clean.substring(maxChars).take(maxChars))
    }
    val line2Raw = line2Words.joinToString(" ")
    val line2 = if (line2Raw.length > maxChars) line2Raw.take(maxChars - 3) + "..." else line2Raw
    return Pair(line1.toString(), line2)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficerDetailsDialog(
    record: TrainingRecord?,
    allRecords: List<TrainingRecord>,
    masterOfficer: MasterOfficer?,
    timeline: List<TimelineMonth>,
    assessmentRecords: List<UserAssessmentRecord> = emptyList(),
    selectedCoursesFilter: Set<String> = emptySet(),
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
    val officerProfileStatus = masterOfficer?.profileStatus?.ifEmpty { record?.profileStatus ?: "" } ?: record?.profileStatus ?: ""

    // Initially collapsed so opening dialog is instantaneous with zero data lag
    var expandedCourseName by remember { mutableStateOf<String?>(null) }
    var selectedTimelinePeriod by remember { mutableStateOf<String?>(null) }
    var isAllCoursesExpanded by remember { mutableStateOf(true) }
    var selectedTileFilter by remember { mutableStateOf<String?>(null) }

    // Pre-filter this officer's assessment records ONCE on open, avoiding linear scans during list rendering
    val officerAssessments = remember(officerPno, officerPhone, officerEmail, masterOfficer?.id, record?.userId, assessmentRecords, officerName) {
        if (assessmentRecords.isEmpty()) emptyList()
        else {
            val pnoTrim = officerPno.trim()
            val pnoClean = pnoTrim.filter { it.isDigit() }
            val pno9 = if (pnoClean.isNotEmpty() && pnoClean.length <= 9) pnoClean.padStart(9, '0') else pnoClean

            val phoneTrim = officerPhone.trim()
            val phone10 = if (phoneTrim.length >= 10) phoneTrim.takeLast(10) else phoneTrim

            val idMaster = masterOfficer?.id?.trim()?.lowercase() ?: ""
            val idRecord = record?.userId?.trim()?.lowercase() ?: ""
            val emailTrim = officerEmail.trim().lowercase()

            val hasAnyUniqueId = pno9.isNotEmpty() || phone10.isNotEmpty() || emailTrim.isNotEmpty() || idMaster.isNotEmpty() || idRecord.isNotEmpty()

            assessmentRecords.filter { a ->
                val aPnoDigits = a.pno.trim().filter { it.isDigit() }
                val aPno9 = if (aPnoDigits.isNotEmpty() && aPnoDigits.length <= 9) aPnoDigits.padStart(9, '0') else aPnoDigits

                val aPhone = a.phone.trim()
                val aPhone10 = if (aPhone.length >= 10) aPhone.takeLast(10) else aPhone
                val aUserId = a.userId.trim().lowercase()
                val aEmail = a.email.trim().lowercase()

                // 1. Phone match (highest precision for individuals)
                val phoneMatch = phone10.isNotEmpty() && aPhone10.isNotEmpty() && (phone10 == aPhone10)

                // 2. Email match
                val emailMatch = emailTrim.isNotEmpty() && aEmail.isNotEmpty() && (emailTrim == aEmail)

                // 3. PNO / Employee ID exact 9-digit match (NO loose endsWith!)
                val pnoMatch = pno9.isNotEmpty() && aPno9.isNotEmpty() && (pno9 == aPno9)

                // 4. iGOT User ID match
                val idMatch = (idMaster.isNotEmpty() && idMaster == aUserId) || (idRecord.isNotEmpty() && idRecord == aUserId)

                if (phoneMatch || emailMatch || pnoMatch || idMatch) {
                    true
                } else if (!hasAnyUniqueId) {
                    // Only fallback to name if officer has NO unique identifiers at all, and require exact name match
                    val nameNorm = officerName.trim().lowercase().filterNot { it.isWhitespace() }
                    val aNameNorm = a.fullName.trim().lowercase().filterNot { it.isWhitespace() }
                    val aHasNoUniqueId = aPno9.isEmpty() && aPhone10.isEmpty() && aEmail.isEmpty() && aUserId.isEmpty()
                    aHasNoUniqueId && nameNorm.isNotEmpty() && nameNorm == aNameNorm
                } else {
                    false
                }
            }
        }
    }

    // Direct hash map index for course-to-assessment lookup (O(1) instant access)
    val assessmentCourseMap = remember(officerAssessments) {
        val map = HashMap<String, UserAssessmentRecord>()
        for (a in officerAssessments) {
            val cn = a.courseName.trim().lowercase()
            if (cn.isNotEmpty()) map[cn] = a
            val an = a.assessmentName.trim().lowercase()
            if (an.isNotEmpty() && !map.containsKey(an)) map[an] = a
        }
        map
    }

    // Fast memoization cache to prevent repetitive string manipulation
    val assessmentLookupCache = remember(officerAssessments) {
        HashMap<String, UserAssessmentRecord?>()
    }

    fun findAssessmentForCourse(targetCourse: String): UserAssessmentRecord? {
        if (targetCourse.isBlank() || officerAssessments.isEmpty()) return null
        val targetCourseClean = targetCourse.trim().lowercase()
        if (assessmentLookupCache.containsKey(targetCourseClean)) {
            return assessmentLookupCache[targetCourseClean]
        }
        assessmentCourseMap[targetCourseClean]?.let {
            assessmentLookupCache[targetCourseClean] = it
            return it
        }
        val match = officerAssessments.firstOrNull { a ->
            val aCn = a.courseName.trim().lowercase()
            val aAn = a.assessmentName.trim().lowercase()
            (aCn.isNotEmpty() && (targetCourseClean.contains(aCn) || aCn.contains(targetCourseClean))) ||
                    (aAn.isNotEmpty() && (targetCourseClean.contains(aAn) || aAn.contains(targetCourseClean)))
        }
        assessmentLookupCache[targetCourseClean] = match
        return match
    }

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

    var activeWebView by remember { mutableStateOf<WebView?>(null) }
    var isRenderError by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeWebView?.stopLoading()
                activeWebView?.destroy()
                activeWebView = null
            } catch (_: Throwable) {}
        }
    }

    val effectiveBaseRecords = remember(allRecords, selectedCoursesFilter) {
        if (selectedCoursesFilter.isEmpty()) {
            allRecords
        } else {
            val filterLower = selectedCoursesFilter.map { it.trim().lowercase() }.toSet()
            allRecords.filter { r ->
                val cTrim = r.courseName.trim().lowercase()
                filterLower.contains(cTrim) || filterLower.any { sel -> cTrim.contains(sel) || sel.contains(cTrim) }
            }
        }
    }

    val effectiveAssessments = remember(officerAssessments, selectedCoursesFilter) {
        if (selectedCoursesFilter.isEmpty()) {
            officerAssessments
        } else {
            val filterLower = selectedCoursesFilter.map { it.trim().lowercase() }.toSet()
            officerAssessments.filter { a ->
                val cTrim = a.courseName.trim().lowercase()
                val aTrim = a.assessmentName.trim().lowercase()
                filterLower.contains(cTrim) || filterLower.contains(aTrim) ||
                        filterLower.any { sel -> (cTrim.isNotEmpty() && (cTrim.contains(sel) || sel.contains(cTrim))) ||
                                (aTrim.isNotEmpty() && (aTrim.contains(sel) || sel.contains(aTrim))) }
            }
        }
    }

    val sortedAllRecords = remember(effectiveBaseRecords) {
        effectiveBaseRecords.sortedWith(
            compareByDescending<TrainingRecord> {
                val d = if (it.completedOn.isNotBlank() && it.completedOn != "—") it.completedOn else it.enrolledOn
                d
            }.thenByDescending { it.progressPct }
        )
    }

    val filteredCourses = remember(sortedAllRecords, selectedTileFilter, effectiveAssessments) {
        when (selectedTileFilter?.lowercase()) {
            "completed" -> sortedAllRecords.filter { it.status.equals("completed", true) || it.progressPct >= 100f }
            "in progress" -> sortedAllRecords.filter { it.progressPct > 0f && it.progressPct < 100f && !it.status.equals("completed", true) }
            "not started" -> sortedAllRecords.filter { it.progressPct == 0f || it.status.equals("not started", true) }
            "passed" -> {
                val matchedAssessments = HashSet<UserAssessmentRecord>()
                val fromRecords = sortedAllRecords.filter { r ->
                    val a = findAssessmentForCourse(r.courseName)
                    if (a != null) {
                        matchedAssessments.add(a)
                        isAssessmentPassed(a)
                    } else false
                }
                val extraPassed = effectiveAssessments
                    .filter { isAssessmentPassed(it) && !matchedAssessments.contains(it) }
                    .map { a ->
                        TrainingRecord(
                            id = a.userId.ifEmpty { a.pno },
                            userKey = a.pno,
                            fullName = a.fullName,
                            designation = officerDesig,
                            posting = officerPosting,
                            pno = a.pno,
                            phone = a.phone,
                            courseName = if (a.courseName.isNotBlank()) a.courseName else a.assessmentName,
                            status = "Completed",
                            progressPct = 100f,
                            enrolledOn = a.lastAttemptedDate,
                            completedOn = a.lastAttemptedDate
                        )
                    }
                fromRecords + extraPassed
            }
            "failed" -> {
                val matchedAssessments = HashSet<UserAssessmentRecord>()
                val fromRecords = sortedAllRecords.filter { r ->
                    val a = findAssessmentForCourse(r.courseName)
                    if (a != null) {
                        matchedAssessments.add(a)
                        !isAssessmentPassed(a)
                    } else false
                }
                val extraFailed = effectiveAssessments
                    .filter { !isAssessmentPassed(it) && !matchedAssessments.contains(it) }
                    .map { a ->
                        TrainingRecord(
                            id = a.userId.ifEmpty { a.pno },
                            userKey = a.pno,
                            fullName = a.fullName,
                            designation = officerDesig,
                            posting = officerPosting,
                            pno = a.pno,
                            phone = a.phone,
                            courseName = if (a.courseName.isNotBlank()) a.courseName else a.assessmentName,
                            status = "Failed Exam",
                            progressPct = a.latestPercentage,
                            enrolledOn = a.lastAttemptedDate,
                            completedOn = a.lastAttemptedDate
                        )
                    }
                fromRecords + extraFailed
            }
            "enrolled" -> sortedAllRecords
            else -> sortedAllRecords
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (officerPno.isNotEmpty()) {
                                    Text(
                                        text = "PNO: $officerPno",
                                        fontSize = 11.sp,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF67E8F9)
                                    )
                                }
                                if (officerProfileStatus.isNotEmpty()) {
                                    val isVer = officerProfileStatus.equals("VERIFIED", true)
                                    Surface(
                                        color = if (isVer) Color(0xFF059669) else Color(0xFFBE123C),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = if (isVer) "VERIFIED" else "NOT-VERIFIED",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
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

                // Tab Content - Wrapped in Box so WebView preloads in background immediately on dialog open!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // TAB 1: Direct Online Verification (Pre-loaded in background, brought to front when selectedTab == 1)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (selectedTab == 1) 1f else -1f)
                            .alpha(if (selectedTab == 1) 1f else 0f)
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
                                        onClick = { activeWebView?.zoomIn() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { activeWebView?.zoomOut() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            isRenderError = false
                                            activeWebView?.reload()
                                        },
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

                        if (isRenderError) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = null, tint = GovSky600, modifier = Modifier.size(36.dp))
                                    Text(
                                        text = "UP Police Official Portal",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "The portal record can be viewed directly in your browser for best performance.",
                                        fontSize = 11.sp,
                                        color = Slate600,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl))
                                            context.startActivity(browserIntent)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GovNavy900),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open Official Record in Browser", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.databaseEnabled = true
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.setSupportZoom(true)
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false
                                        settings.textZoom = 100
                                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                        webViewClient = object : WebViewClient() {
                                            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                                isRenderError = true
                                                try { view?.destroy() } catch (_: Throwable) {}
                                                return true
                                            }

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
                                                    })();
                                                """.trimIndent()
                                                view?.evaluateJavascript(js, null)
                                            }
                                        }
                                        activeWebView = this
                                        loadUrl(portalUrl)
                                    }
                                },
                                update = { wv ->
                                    activeWebView = wv
                                },
                                onRelease = { wv ->
                                    try {
                                        wv.stopLoading()
                                        wv.destroy()
                                    } catch (_: Throwable) {}
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // TAB 0: Training & Profile (Rendered on top when selectedTab == 0)
                    if (selectedTab == 0) {
                        val totalEnrolled = effectiveBaseRecords.size
                        val totalCompleted = effectiveBaseRecords.count { it.status.equals("completed", true) || it.progressPct >= 100f }
                        val totalInProgress = effectiveBaseRecords.count { it.progressPct > 0f && it.progressPct < 100f && !it.status.equals("completed", true) }
                        val totalNotStarted = effectiveBaseRecords.count { it.progressPct == 0f || it.status.equals("not started", true) }
                        val totalPassed = effectiveAssessments.count { isAssessmentPassed(it) }
                        val totalFailed = effectiveAssessments.count { !isAssessmentPassed(it) }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .zIndex(2f)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // SECTION 0: Officer Learning Overview Tiles (Rich Colorful Gradients matching Home Screen)
                            item {
                                val overviewMetrics = listOf(
                                    Triple("Enrolled", totalEnrolled.toString(), listOf(Color(0xFF4F46E5), Color(0xFF2563EB)) to Icons.Default.Book),
                                    Triple("Completed", totalCompleted.toString(), listOf(Color(0xFF059669), Color(0xFF10B981)) to Icons.Default.CheckCircle),
                                    Triple("Passed", totalPassed.toString(), listOf(Color(0xFF0D9488), Color(0xFF14B8A6)) to Icons.Default.Verified),
                                    Triple("Failed", totalFailed.toString(), listOf(Color(0xFFE11D48), Color(0xFFF43F5E)) to Icons.Default.Cancel),
                                    Triple("In Progress", totalInProgress.toString(), listOf(Color(0xFF0284C7), Color(0xFF0EA5E9)) to Icons.Default.Schedule),
                                    Triple("Not Started", totalNotStarted.toString(), listOf(Color(0xFFD97706), Color(0xFFF59E0B)) to Icons.Default.HourglassEmpty)
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (row in overviewMetrics.chunked(3)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            row.forEach { (label, value, meta) ->
                                                val (gradientColors, icon) = meta
                                                val isSelected = selectedTileFilter.equals(label, ignoreCase = true)
                                                Surface(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(68.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            selectedTileFilter = if (isSelected) null else label
                                                            isAllCoursesExpanded = true
                                                            selectedTimelinePeriod = null
                                                        },
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = androidx.compose.foundation.BorderStroke(
                                                        if (isSelected) 2.5.dp else 0.5.dp,
                                                        if (isSelected) Color.White else Color.White.copy(alpha = 0.35f)
                                                    ),
                                                    shadowElevation = if (isSelected) 4.dp else 1.dp
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(Brush.horizontalGradient(gradientColors))
                                                            .padding(horizontal = 7.dp, vertical = 6.dp)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.fillMaxSize(),
                                                            verticalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = value,
                                                                    fontSize = 16.sp,
                                                                    fontWeight = FontWeight.Black,
                                                                    color = Color.White
                                                                )
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(20.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White.copy(alpha = 0.22f)),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Icon(
                                                                        imageVector = icon,
                                                                        contentDescription = null,
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(12.dp)
                                                                    )
                                                                }
                                                            }
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                            ) {
                                                                Text(
                                                                    text = label,
                                                                    fontSize = 9.5.sp,
                                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                                                    color = Color.White,
                                                                    maxLines = 1
                                                                )
                                                                if (isSelected) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(5.dp)
                                                                            .background(Color.White, CircleShape)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                        // SECTION 1: Horizontal Training Pattern Timeline
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Training Timeline & Monthly Pattern",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (selectedTimelinePeriod != null) {
                                    Text(
                                        text = "Clear selection",
                                        fontSize = 10.sp,
                                        color = GovSky600,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { selectedTimelinePeriod = null }
                                    )
                                }
                            }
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
                                        val isSelected = selectedTimelinePeriod == month.period
                                        val isHigh = month.completedCount > 0
                                        Surface(
                                            modifier = Modifier
                                                .width(140.dp)
                                                .clickable {
                                                    selectedTimelinePeriod = if (isSelected) null else month.period
                                                },
                                            color = when {
                                                isSelected -> GovSky100
                                                isHigh -> Color(0xFFF0FDF4)
                                                else -> Slate50
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                if (isSelected) 2.dp else 1.dp,
                                                when {
                                                    isSelected -> GovSky600
                                                    isHigh -> Color(0xFF86EFAC)
                                                    else -> Slate200
                                                }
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
                                                        color = if (isSelected) GovNavy900 else Slate800
                                                    )
                                                    Text(
                                                        text = "${month.completedCount}/${month.totalCount}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isSelected) GovSky700 else if (isHigh) StatusCompleted else Slate600
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = month.courseNames.firstOrNull() ?: "Course",
                                                    fontSize = 9.sp,
                                                    color = Slate600,
                                                    maxLines = 1
                                                )
                                                if (isSelected) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = "● Viewing Courses",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = GovSky600
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Interactive month course list when a month is clicked
                                if (selectedTimelinePeriod != null) {
                                    val currentPeriod = selectedTimelinePeriod!!
                                    val monthData = timeline.find { it.period == currentPeriod }
                                    val monthCourseNames = monthData?.courseNames ?: emptyList()
                                    val monthRecords = sortedAllRecords.filter { r ->
                                        monthCourseNames.contains(r.courseName) ||
                                        r.completedOn.startsWith(currentPeriod) ||
                                        r.enrolledOn.startsWith(currentPeriod)
                                    }.distinctBy { it.courseName }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = GovSky50,
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, GovSky200)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Courses for $currentPeriod (${monthRecords.size})",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = GovNavy900
                                                )
                                                IconButton(
                                                    onClick = { selectedTimelinePeriod = null },
                                                    modifier = Modifier.size(20.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = "Close Month Details", tint = Slate500, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))

                                            if (monthRecords.isEmpty()) {
                                                Text("No course records found for this period.", fontSize = 10.sp, color = Slate500)
                                            } else {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    monthRecords.forEach { r ->
                                                        val isExpanded = expandedCourseName == r.courseName
                                                        Surface(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable {
                                                                    expandedCourseName = if (isExpanded) null else r.courseName
                                                                },
                                                            color = Color.White,
                                                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isExpanded) GovSky400 else Slate200)
                                                        ) {
                                                            Column(modifier = Modifier.padding(8.dp)) {
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Column(modifier = Modifier.weight(1f)) {
                                                                        Text(r.courseName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                                                        val dateText = if (r.completedOn != "—") "Completed: ${r.completedOn}" else "Enrolled: ${r.enrolledOn}"
                                                                        Text(dateText, fontSize = 9.sp, color = Slate500)
                                                                    }
                                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                        val badgeBg = if (r.progressPct >= 100f) StatusCompletedBg else GovSky100
                                                                        val badgeColor = if (r.progressPct >= 100f) StatusCompleted else GovSky600
                                                                        Surface(color = badgeBg, shape = RoundedCornerShape(4.dp)) {
                                                                            Text(r.status, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = badgeColor, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                                                        }
                                                                        Icon(
                                                                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                                            contentDescription = "Toggle Assessment",
                                                                            tint = GovSky600,
                                                                            modifier = Modifier.size(16.dp)
                                                                        )
                                                                    }
                                                                }

                                                                if (isExpanded) {
                                                                    val courseAssessment = findAssessmentForCourse(r.courseName)
                                                                    Spacer(modifier = Modifier.height(6.dp))
                                                                    HorizontalDivider(color = GovSky200)
                                                                    Spacer(modifier = Modifier.height(6.dp))

                                                                    if (courseAssessment != null) {
                                                                        AssessmentReportDetailsView(courseAssessment)
                                                                    } else {
                                                                        Surface(
                                                                            modifier = Modifier.fillMaxWidth(),
                                                                            color = Slate50,
                                                                            shape = RoundedCornerShape(6.dp)
                                                                        ) {
                                                                            Row(
                                                                                modifier = Modifier.padding(6.dp),
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                            ) {
                                                                                Icon(Icons.Default.Info, contentDescription = null, tint = Slate400, modifier = Modifier.size(14.dp))
                                                                                Text("No assessment record found for this course.", fontSize = 9.sp, color = Slate600)
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // SECTION 3: Courses List (Collapsible, Filtered or All, Latest First)
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { isAllCoursesExpanded = !isAllCoursesExpanded },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = androidx.compose.foundation.BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.School, contentDescription = null, tint = GovSky600, modifier = Modifier.size(16.dp))
                                        val title = if (selectedTileFilter != null) {
                                            if (selectedCoursesFilter.isNotEmpty()) "Courses: $selectedTileFilter • Selected (${filteredCourses.size})"
                                            else "Courses: $selectedTileFilter (${filteredCourses.size})"
                                        } else {
                                            if (selectedCoursesFilter.isNotEmpty()) "Selected Courses (${sortedAllRecords.size})"
                                            else "All Enrolled Courses (${sortedAllRecords.size})"
                                        }
                                        Text(
                                            text = title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate800
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (selectedTileFilter != null) {
                                            Surface(
                                                color = GovSky100,
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.clickable { selectedTileFilter = null }
                                            ) {
                                                Text(
                                                    text = "Clear Filter ✕",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = GovSky700,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isAllCoursesExpanded) "Collapse" else "Expand",
                                            fontSize = 10.sp,
                                            color = GovSky600,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Icon(
                                            imageVector = if (isAllCoursesExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Toggle Courses List",
                                            tint = GovSky600,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (isAllCoursesExpanded) {
                            if (filteredCourses.isEmpty()) {
                                item {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = Slate50,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = if (selectedTileFilter != null) "No courses found under '$selectedTileFilter' filter." else "No courses enrolled yet.",
                                                fontSize = 11.sp,
                                                color = Slate500
                                            )
                                            if (selectedTileFilter != null) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Show All Courses",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = GovSky600,
                                                    modifier = Modifier.clickable { selectedTileFilter = null }
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(filteredCourses) { r ->
                                    val isExpanded = expandedCourseName == r.courseName

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedCourseName = if (isExpanded) null else r.courseName
                                            },
                                        color = if (isExpanded) GovSky50 else Slate50,
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isExpanded) GovSky300 else Slate200)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = r.courseName,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Slate900,
                                                        softWrap = true
                                                    )
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    val isComp = r.completedOn.isNotBlank() && r.completedOn != "—"
                                                    val dateLabel = if (isComp) "Completed: ${r.completedOn}" else "Enrolled: ${r.enrolledOn}"
                                                    Text(
                                                        text = dateLabel,
                                                        fontSize = 9.sp,
                                                        color = if (isComp) Color(0xFF047857) else Slate500,
                                                        fontWeight = if (isComp) FontWeight.Medium else FontWeight.Normal,
                                                        softWrap = true
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        text = "${r.progressPct.toInt()}%",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Slate700
                                                    )
                                                    val badgeBg = if (r.progressPct >= 100f) StatusCompletedBg else GovSky100
                                                    val badgeColor = if (r.progressPct >= 100f) StatusCompleted else GovSky600
                                                    Surface(
                                                        color = badgeBg,
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = r.status,
                                                            fontSize = 8.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = badgeColor,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                            maxLines = 1
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Toggle Assessment Report",
                                                        tint = GovSky600,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            if (isExpanded) {
                                                val courseAssessment = findAssessmentForCourse(r.courseName)
                                                Spacer(modifier = Modifier.height(8.dp))
                                                HorizontalDivider(color = GovSky200)
                                                Spacer(modifier = Modifier.height(8.dp))

                                                if (courseAssessment != null) {
                                                    AssessmentReportDetailsView(courseAssessment)
                                                } else {
                                                    Surface(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        color = Color.White,
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFE2E8F0))
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(Icons.Default.Info, contentDescription = null, tint = Slate400, modifier = Modifier.size(15.dp))
                                                            Text(
                                                                text = "No assessment record found for this course in the uploaded assessment dataset.",
                                                                fontSize = 10.sp,
                                                                color = Slate600
                                                            )
                                                        }
                                                    }
                                                }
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

                        // 4. Download Profile as PDF Button (honors active tile filter if selected, and slicer filter)
                        val exportRecords = if (selectedTileFilter != null) filteredCourses else effectiveBaseRecords
                        val pdfBtnLabel = if (selectedTileFilter != null) "PDF (${filteredCourses.size})" else if (selectedCoursesFilter.isNotEmpty()) "PDF (${effectiveBaseRecords.size})" else "PDF"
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
                                    records = exportRecords,
                                    karmaPoints = masterOfficer?.karmaPoints ?: "—",
                                    assessments = effectiveAssessments,
                                    selectedTileFilter = selectedTileFilter,
                                    selectedCoursesCount = if (selectedCoursesFilter.isNotEmpty()) selectedCoursesFilter.size else null
                                )
                            },
                            modifier = Modifier
                                .weight(1.25f)
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedTileFilter != null) Color(0xFFE11D48) else GovNavy900,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(pdfBtnLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Generates an official, beautifully styled PDF document of the officer's full training & identity record
 * including all examination & assessment results, and directly saves and launches open/share intent.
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
    karmaPoints: String,
    assessments: List<UserAssessmentRecord> = emptyList(),
    selectedTileFilter: String? = null,
    selectedCoursesCount: Int? = null
) {
    try {
        val pdfDoc = android.graphics.pdf.PdfDocument()
        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
        var page = pdfDoc.startPage(pageInfo)
        var canvas = page.canvas

        val titlePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            textSize = 16f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(100, 116, 139)
            textSize = 9.5f
            isAntiAlias = true
        }
        val headerBg = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(8, 47, 73) // GovNavy900
        }
        val textPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(30, 41, 59)
            textSize = 9.0f
            isAntiAlias = true
        }
        val boldPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            textSize = 9.0f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val linePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(226, 232, 240)
            strokeWidth = 1f
        }

        // Dedicated immutable table paints to prevent color bleeding
        val tableHeaderPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            textSize = 8.0f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val cellTextDark = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(30, 41, 59)
            textSize = 7.8f
            isAntiAlias = true
        }
        val cellBoldDark = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            textSize = 8.0f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val cellDateMuted = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(100, 116, 139)
            textSize = 7.0f
            isAntiAlias = true
        }
        val passResultPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(5, 150, 105)
            textSize = 8.0f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val failResultPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(225, 29, 72)
            textSize = 8.0f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val passDetailPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(4, 120, 87)
            textSize = 7.5f
            isAntiAlias = true
        }
        val failDetailPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(185, 28, 28)
            textSize = 7.5f
            isAntiAlias = true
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

        var y = 90f
        canvas.drawText(officerName, 30f, y, titlePaint)
        y += 15f
        canvas.drawText("$designation • $posting", 30f, y, subPaint)
        y += 16f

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

        y += 78f

        // 1. Draw Overview Metric Tiles in PDF
        val pdfEnrolled = records.size
        val pdfCompleted = records.count { it.status.equals("completed", true) || it.progressPct >= 100f }
        val pdfInProgress = records.count { it.progressPct > 0f && it.progressPct < 100f && !it.status.equals("completed", true) }
        val pdfNotStarted = records.count { it.progressPct == 0f || it.status.equals("not started", true) }
        val pdfPassed = assessments.count { isAssessmentPassed(it) }
        val pdfFailed = assessments.count { !isAssessmentPassed(it) }

        val tiles = listOf(
            Triple("Enrolled", pdfEnrolled.toString(), Triple(android.graphics.Color.rgb(240, 249, 255), android.graphics.Color.rgb(186, 230, 253), android.graphics.Color.rgb(3, 105, 161))),
            Triple("Completed", pdfCompleted.toString(), Triple(android.graphics.Color.rgb(240, 253, 244), android.graphics.Color.rgb(187, 247, 208), android.graphics.Color.rgb(21, 128, 61))),
            Triple("Passed", pdfPassed.toString(), Triple(android.graphics.Color.rgb(236, 253, 245), android.graphics.Color.rgb(167, 243, 208), android.graphics.Color.rgb(4, 120, 87))),
            Triple("Failed", pdfFailed.toString(), Triple(android.graphics.Color.rgb(254, 242, 242), android.graphics.Color.rgb(254, 202, 202), android.graphics.Color.rgb(185, 28, 28))),
            Triple("In Progress", pdfInProgress.toString(), Triple(android.graphics.Color.rgb(255, 251, 235), android.graphics.Color.rgb(253, 230, 138), android.graphics.Color.rgb(180, 83, 9))),
            Triple("Not Started", pdfNotStarted.toString(), Triple(android.graphics.Color.rgb(248, 250, 252), android.graphics.Color.rgb(226, 232, 240), android.graphics.Color.rgb(71, 85, 105)))
        )

        val tileWidth = (535f - 5 * 5f) / 6f
        val tileHeight = 32f
        for (tIdx in tiles.indices) {
            val (label, value, colors) = tiles[tIdx]
            val (bgColor, borderColor, textColor) = colors
            val tLeft = 30f + tIdx * (tileWidth + 5f)
            val tRight = tLeft + tileWidth

            val isTileActive = selectedTileFilter.equals(label, ignoreCase = true)
            val tBgPaint = android.graphics.Paint().apply {
                color = if (isTileActive) android.graphics.Color.rgb(254, 240, 138) else bgColor
            }
            val tBorderPaint = android.graphics.Paint().apply {
                color = if (isTileActive) android.graphics.Color.rgb(202, 138, 4) else borderColor
                strokeWidth = if (isTileActive) 2f else 1f
                style = android.graphics.Paint.Style.STROKE
            }
            val tValPaint = android.graphics.Paint().apply { color = textColor; textSize = 11f; isFakeBoldText = true; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER }
            val tLblPaint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(71, 85, 105); textSize = 7f; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER }

            canvas.drawRect(tLeft, y, tRight, y + tileHeight, tBgPaint)
            canvas.drawRect(tLeft, y, tRight, y + tileHeight, tBorderPaint)
            val centerX = tLeft + tileWidth / 2f
            canvas.drawText(value, centerX, y + 14f, tValPaint)
            canvas.drawText(label, centerX, y + 25f, tLblPaint)
        }

        y += tileHeight + 14f

        // 2. Section Title and Sorted Records (Filtered by selected tile if clicked, Latest First)
        val sortedRecords = records.sortedWith(
            compareByDescending<TrainingRecord> {
                val d = if (it.completedOn.isNotBlank() && it.completedOn != "—") it.completedOn else it.enrolledOn
                d
            }.thenByDescending { it.progressPct }
        )

        val sectionTitle = if (selectedTileFilter != null) {
            val filterNote = if (selectedCoursesCount != null) " • Filter: $selectedTileFilter (Selected $selectedCoursesCount Courses)" else " • Filter: $selectedTileFilter"
            "Course Performance Record$filterNote (${sortedRecords.size})"
        } else if (selectedCoursesCount != null) {
            "Course Performance Record • Filter: Selected $selectedCoursesCount Courses (${sortedRecords.size})"
        } else {
            "Course Enrolments & Examination Performance Record (${sortedRecords.size})"
        }
        canvas.drawText(sectionTitle, 30f, y, titlePaint.apply { textSize = 11.5f })
        y += 12f

        fun drawTableHeader(c: android.graphics.Canvas, currentY: Float) {
            val thBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(241, 245, 249) }
            c.drawRect(30f, currentY, 565f, currentY + 18f, thBg)
            c.drawText("#", 34f, currentY + 13f, tableHeaderPaint)
            c.drawText("Course Name", 48f, currentY + 13f, tableHeaderPaint)
            c.drawText("Status & Date", 232f, currentY + 13f, tableHeaderPaint)
            c.drawText("Prog.", 362f, currentY + 13f, tableHeaderPaint)
            c.drawText("Exam Result", 402f, currentY + 13f, tableHeaderPaint)
            c.drawText("Exam Details / Date", 474f, currentY + 13f, tableHeaderPaint)
        }

        drawTableHeader(canvas, y)
        y += 20f

        var pageNumber = 1
        val sdfFoot = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

        for (i in sortedRecords.indices) {
            val r = sortedRecords[i]
            val courseAssessment = assessments.firstOrNull { a ->
                val t = r.courseName.trim().lowercase()
                a.courseName.trim().equals(t, ignoreCase = true) ||
                a.courseName.lowercase().contains(t) ||
                t.contains(a.courseName.lowercase()) ||
                (a.assessmentName.isNotBlank() && (a.assessmentName.lowercase().contains(t) || t.contains(a.assessmentName.lowercase())))
            }

            val isPass = courseAssessment?.let { isAssessmentPassed(it) }
            val isFail = isPass == false

            val dateStr = if (r.completedOn != "—" && r.completedOn.isNotBlank()) r.completedOn else r.enrolledOn
            val hasDate = dateStr.isNotBlank() && dateStr != "—"

            val (cLine1, cLine2) = wrapOfficerCourseName(r.courseName, maxChars = 32)
            val rowHeight = if (cLine2 != null || hasDate) 23f else 17f

            if (y + rowHeight > 800f) {
                canvas.drawText("Page $pageNumber • Generated on ${sdfFoot.format(Date())} via IgotTool • UP Police Service Records", 30f, 825f, subPaint.apply { textSize = 8f })
                pdfDoc.finishPage(page)

                pageNumber++
                val nextInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                page = pdfDoc.startPage(nextInfo)
                canvas = page.canvas

                canvas.drawRect(0f, 0f, 595f, 42f, headerBg)
                canvas.drawText("iGOT Karmayogi • Civil Services Officer Record", 30f, 22f, headerTitle.apply { textSize = 11.5f })
                canvas.drawText("Officer: $officerName • PNO: ${pno.ifEmpty { "—" }}", 30f, 34f, headerSub.apply { textSize = 8.5f })

                y = 56f
                drawTableHeader(canvas, y)
                y += 20f
            }

            // User's specific rule: If fail -> color entire row soft red (#FEF2F2);
            // else if pass / completed -> color entire row soft green (#F0FDF4);
            // else alternate row zebra striping
            if (isFail) {
                val failBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(254, 242, 242) } // Soft Red
                canvas.drawRect(30f, y - 2f, 565f, y + rowHeight - 2f, failBg)
            } else if (isPass == true || r.status.equals("completed", true) || r.progressPct >= 100f) {
                val passBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(240, 253, 244) } // Soft Green
                canvas.drawRect(30f, y - 2f, 565f, y + rowHeight - 2f, passBg)
            } else if (i % 2 == 1) {
                val altBg = android.graphics.Paint().apply { color = android.graphics.Color.rgb(248, 250, 252) }
                canvas.drawRect(30f, y - 2f, 565f, y + rowHeight - 2f, altBg)
            }

            canvas.drawText("${i + 1}", 34f, y + 11f, cellTextDark)

            if (cLine2 != null) {
                canvas.drawText(cLine1, 48f, y + 9.5f, cellBoldDark)
                canvas.drawText(cLine2, 48f, y + 19f, cellBoldDark)
            } else {
                canvas.drawText(cLine1, 48f, y + 11.5f, cellBoldDark)
            }

            // Status & Date on 2 lines: eliminates unusable horizontal gap and avoids any date truncation
            if (hasDate) {
                canvas.drawText(r.status, 232f, y + 9.5f, cellBoldDark)
                canvas.drawText(dateStr, 232f, y + 19f, cellDateMuted)
            } else {
                canvas.drawText(r.status, 232f, y + 11.5f, cellBoldDark)
            }

            canvas.drawText("${r.progressPct.toInt()}%", 362f, y + 11.5f, cellBoldDark)

            if (courseAssessment != null) {
                val resPaint = if (isPass == true) passResultPaint else failResultPaint
                val passText = if (isPass == true) "PASS (${courseAssessment.latestPercentage.toInt()}%)" else "FAIL (${courseAssessment.latestPercentage.toInt()}%)"
                canvas.drawText(passText, 402f, y + 11.5f, resPaint)

                val correct = (courseAssessment.totalQuestions - courseAssessment.incorrectResponses - courseAssessment.unattemptedQuestions).coerceAtLeast(0)
                val attemptDate = if (courseAssessment.lastAttemptedDate.length > 10) courseAssessment.lastAttemptedDate.take(10) else courseAssessment.lastAttemptedDate
                val symbol = if (isPass == true) "✓" else "✗"
                val line1Details = "$symbol $correct/${courseAssessment.totalQuestions} Qs"
                val detPaint = if (isPass == true) passDetailPaint else failDetailPaint
                if (attemptDate.isNotEmpty()) {
                    canvas.drawText(line1Details, 474f, y + 9.5f, detPaint)
                    canvas.drawText(attemptDate, 474f, y + 19f, cellDateMuted)
                } else {
                    canvas.drawText(line1Details, 474f, y + 11.5f, detPaint)
                }
            } else {
                canvas.drawText("No Exam", 402f, y + 11.5f, cellDateMuted)
                canvas.drawText("—", 474f, y + 11.5f, cellDateMuted)
            }

            y += rowHeight
            canvas.drawLine(30f, y - 2f, 565f, y - 2f, linePaint)
        }

        // Footer
        canvas.drawText("Page $pageNumber • Generated on ${sdfFoot.format(Date())} via IgotTool • UP Police Service Records", 30f, 825f, subPaint.apply { textSize = 8f })

        pdfDoc.finishPage(page)

        val cleanName = officerName.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val filterSuffix = if (selectedTileFilter != null) "_${selectedTileFilter.replace(" ", "_")}" else ""
        val fileName = "Officer_${cleanName}${filterSuffix}_Record.pdf"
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

@Composable
private fun AssessmentReportDetailsView(a: UserAssessmentRecord) {
    val isPass = a.pass.equals("Yes", ignoreCase = true)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFFFAFAFA),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isPass) Color(0xFFA7F3D0) else Color(0xFFFECACA))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Gradient Header Strip
            val headerColor = if (isPass) Color(0xFF047857) else Color(0xFFBE123C)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "iGOT OFFICIAL EXAMINATION REPORT",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )
                }

                Surface(
                    color = if (isPass) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isPass) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = null,
                            tint = if (isPass) Color(0xFF15803D) else Color(0xFFB91C1C),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isPass) "PASSED" else "FAILED",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPass) Color(0xFF15803D) else Color(0xFFB91C1C)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                // Assessment Name & Provider
                Text(
                    text = a.assessmentName.ifEmpty { a.courseName },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
                if (a.provider.isNotEmpty() || a.assessmentType.isNotEmpty()) {
                    Text(
                        text = "${a.assessmentType.ifEmpty { "Assessment" }} • ${a.provider}",
                        fontSize = 9.5.sp,
                        color = Slate600
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Score & Metrics Row (3 styled tiles)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Tile 1: Score & Cutoff
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = if (isPass) Color(0xFFF0FDF4) else Color(0xFFFFF1F2),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isPass) Color(0xFFBBF7D0) else Color(0xFFFECDD3))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("SCORE ACHIEVED", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${a.latestPercentage.toInt()}%",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isPass) Color(0xFF15803D) else Color(0xFFB91C1C)
                            )
                            Text("Cutoff: ≥ ${a.cutoffPercentage.toInt()}%", fontSize = 8.5.sp, color = Slate500)
                        }
                    }

                    // Tile 2: Questions Breakdown
                    Surface(
                        modifier = Modifier.weight(1.1f),
                        color = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("QUESTION STATS", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            Spacer(modifier = Modifier.height(2.dp))
                            val correct = (a.totalQuestions - a.incorrectResponses - a.unattemptedQuestions).coerceAtLeast(0)
                            Text(
                                text = "$correct / ${a.totalQuestions}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate800
                            )
                            Text(
                                text = "✗ ${a.incorrectResponses} wrong • ${a.unattemptedQuestions} skip",
                                fontSize = 8.5.sp,
                                color = if (a.incorrectResponses > 0) Color(0xFFDC2626) else Slate500
                            )
                        }
                    }

                    // Tile 3: Telemetry (Retakes, Duration)
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("EXAM TELEMETRY", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${a.retakes} Attempt",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate800
                            )
                            val dur = a.assessmentDuration.ifEmpty { "—" }
                            Text("⏱ $dur", fontSize = 8.5.sp, color = Slate500)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Metadata Details Box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (a.lastAttemptedDate.isNotEmpty() && a.lastAttemptedDate != "—") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Last Attempted Date:", fontSize = 9.sp, color = Slate500)
                                Text(a.lastAttemptedDate, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Slate800)
                            }
                        }
                        if (a.department.isNotEmpty() || a.mdoName.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Department / MDO:", fontSize = 9.sp, color = Slate500)
                                val dept = a.department.ifEmpty { a.mdoName }
                                Text(dept, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Slate800)
                            }
                        }
                        if (a.courseId.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Course ID:", fontSize = 8.5.sp, color = Slate400)
                                Text(a.courseId, fontSize = 8.5.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, color = Slate600)
                            }
                        }
                    }
                }
            }
        }
    }
}

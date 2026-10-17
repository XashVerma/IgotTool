package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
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
import com.example.model.ViewMode
import com.example.ui.components.*
import com.example.ui.dialogs.*
import com.example.ui.theme.*
import com.example.util.ExcelExporter
import com.example.viewmodel.GovLearningViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: GovLearningViewModel,
    onImportUris: (List<Uri>) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val showBackToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showBackToTop,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                FloatingActionButton(
                    onClick = {
                        coroutineScope.launch {
                            listState.animateScrollToItem(0)
                        }
                    },
                    containerColor = GovNavy900,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(46.dp)
                        .testTag("fab_scroll_to_top")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Scroll to Top",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        topBar = {
            if (!state.isFullScreenMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = GovNavy900,
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                    ) {
                        // Sleek, ultra-compact header matching the 32dp icon height
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Left Brand: App Icon & Title/Subtitle aligned in exact 32dp height
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(GovSky600),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = "IgotTool",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.height(32.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "IgotTool",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        lineHeight = 16.sp
                                    )
                                    Text(
                                        text = "Civil Services Intelligence",
                                        fontSize = 9.sp,
                                        color = GovSky100,
                                        lineHeight = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Right Action Icons (Compact & Functional)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // Dedicated Dark Mode / Normal Mode Switch
                                IconButton(
                                    onClick = { viewModel.toggleDarkMode() },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("action_toggle_dark_mode")
                                ) {
                                    Icon(
                                        imageVector = if (state.isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = if (state.isDarkMode) "Switch to Light Mode" else "Switch to Dark Mode",
                                        tint = if (state.isDarkMode) Color(0xFFFDE047) else Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Full Screen Mode Toggle
                                IconButton(
                                    onClick = { viewModel.toggleFullScreenMode() },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("action_toggle_fullscreen")
                                ) {
                                    Icon(
                                        imageVector = if (state.isFullScreenMode) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                        contentDescription = if (state.isFullScreenMode) "Exit Full Screen" else "Full Screen",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Import Datasets
                                IconButton(
                                    onClick = { viewModel.openImportDialog(true) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("action_import_csv")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = "Import Files",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Cloud Sync Button
                                IconButton(
                                    onClick = { viewModel.openCloudSyncDialog(true) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("action_cloud_sync")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudSync,
                                        contentDescription = "Cloud Sync",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // More Menu
                                Box {
                                    IconButton(
                                        onClick = { showMenu = !showMenu },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "More",
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showMenu,
                                        onDismissRequest = { showMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(if (state.isDarkMode) "Light / Normal Mode" else "Dark Mode Theme") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.toggleDarkMode()
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (state.isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                                    contentDescription = null,
                                                    tint = if (state.isDarkMode) Color(0xFFEAB308) else GovSky600
                                                )
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export Standard to Excel (.xlsx)") },
                                            onClick = {
                                                showMenu = false
                                                val msg = viewModel.exportStandardTableToXlsx(context)
                                                viewModel.setStatusMessage(msg)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.FileDownload, contentDescription = null, tint = StatusCompleted)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export Completion Matrix (.xlsx)") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.openMatrixExportDialog(true)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.GridOn, contentDescription = null, tint = Color(0xFF4F46E5))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export Top Active Officers (.xlsx)") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.openTopOfficersExportDialog(true)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Color(0xFFD97706))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Custom Columns Export (Standard Table)") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.openExportDialog(true)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.Tune, contentDescription = null, tint = GovSky600)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("Font Size / फ़ॉन्ट साइज़")
                                                    val pct = (state.fontScale * 100).toInt()
                                                    Text(
                                                        text = "$pct%",
                                                        fontSize = 11.sp,
                                                        color = GovSky600,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            },
                                            onClick = {
                                                showMenu = false
                                                viewModel.openFontSizeDialog(true)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.FormatSize, contentDescription = null, tint = GovSky600)
                                            }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(if (state.isFullScreenMode) "Exit Full Screen" else "Full Screen Focus") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.toggleFullScreenMode()
                                            },
                                            leadingIcon = {
                                                Icon(if (state.isFullScreenMode) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, contentDescription = null, tint = GovSky600)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("About & Credits (Ashish)") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.openCreditsDialog(true)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.Info, contentDescription = null, tint = GovSky600)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Reload Demo Dataset") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.loadSampleData()
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = GovSky600)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Clear All Data & Cache") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.clearAllData()
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFFE11D48))
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Loading progress indicator
                        AnimatedVisibility(visible = state.isLoading) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp),
                                color = GovSky500,
                                trackColor = GovNavy900
                            )
                        }
                    }
                }
            } else {
                // In Full Screen Mode: minimal floating exit strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = GovNavy900.copy(alpha = 0.92f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "IgotTool • Full Screen View",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = { viewModel.toggleDarkMode() },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Toggle Dark Mode",
                                    tint = if (state.isDarkMode) Color(0xFFFDE047) else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            FilledTonalButton(
                                onClick = { viewModel.toggleFullScreenMode() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Icon(Icons.Default.FullscreenExit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Exit Full Screen", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(2.dp))

                // Optional loading banner
                if (state.isLoading) {
                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GovSky500),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = GovSky600, strokeWidth = 2.dp)
                            Text(
                                text = state.loadingMessage.ifEmpty { "Processing records..." },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GovNavy900
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // 1. DATA DATE ALERT & STATUS STRIP
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("strip_data_status")
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = StatusCompletedBg,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Box(modifier = Modifier.size(6.dp).background(StatusCompleted, CircleShape))
                                        Text(
                                            text = "${state.progressRecords.size} Records",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusCompleted
                                        )
                                    }
                                }

                                Surface(
                                    color = GovSky50,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Box(modifier = Modifier.size(6.dp).background(GovSky600, CircleShape))
                                        Text(
                                            text = "${state.masterOfficers.distinctBy { it.canonicalKey }.size} Officers",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GovSky600
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Filter Button (Opens Slicers)
                                val totalActiveFilters = state.selectedCourses.size + state.selectedPostings.size
                                Button(
                                    onClick = { viewModel.openSlicersSheet(true) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (totalActiveFilters > 0) GovNavy900 else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (totalActiveFilters > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(30.dp)
                                        .testTag("open_slicers_btn")
                                ) {
                                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (totalActiveFilters > 0) "Filters ($totalActiveFilters)" else "Filters",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (totalActiveFilters > 0 || state.activeStatusTiles.isNotEmpty() || state.searchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = { viewModel.resetAllFilters() },
                                        modifier = Modifier.size(30.dp).testTag("clear_all_filters_btn")
                                    ) {
                                        Icon(Icons.Default.FilterAltOff, contentDescription = "Clear Filters", tint = Color(0xFFE11D48), modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }

                        // Date Freshness Alert Row
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.EventAvailable, contentDescription = null, tint = StatusCompleted, modifier = Modifier.size(13.dp))
                                Text(
                                    text = if (state.originalReportDate.isNotEmpty()) {
                                        "Original Drive Data Date: ${state.originalReportDate}"
                                    } else {
                                        "Data Date: ${state.dataTimestamp.ifEmpty { "Active Local Cache" }}"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusCompleted
                                )
                            }

                            Text(
                                text = "Auto-Synced",
                                fontSize = 9.sp,
                                color = Slate400
                            )
                        }
                    }
                }
            }

            // Quick Dual-Import Prompt if no data loaded
            if (state.progressRecords.isEmpty() && state.masterOfficers.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF93C5FD))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Get Started: Import Training Datasets",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = GovNavy900
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Load both Course Progress CSV & Master Users Directory CSV together to analyze compliance.",
                                fontSize = 11.sp,
                                color = Slate600
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.openImportDialog(true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = GovNavy900),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import Datasets", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.openCloudSyncDialog(true) },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Google Sheet Sync", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 2. KPI TILES GRID
            if (!state.isFullScreenMode) {
                item {
                    KpiTilesGrid(
                        metrics = state.kpiMetrics,
                        activeTiles = state.activeStatusTiles,
                        onTileClick = { tileId ->
                            viewModel.toggleStatusTile(tileId)
                        }
                    )
                }

                // 3. COURSES BY ENROLLMENT & TOP ACTIVE OFFICERS (JUST AFTER TILES AS REQUESTED!)
                item {
                    SummaryWidgetsRow(
                        courseStats = state.courseStats,
                        topLearners = state.topLearners,
                        selectedCourses = state.selectedCourses,
                        onCourseClick = { cName ->
                            viewModel.toggleCourseFilter(cName)
                        },
                        onLearnerClick = { userKey ->
                            viewModel.openOfficerModal(userKey)
                        },
                        onExportCourses = {
                            viewModel.openCoursesExportDialog(true)
                        },
                        onExportTopLearners = {
                            viewModel.openTopOfficersExportDialog(true)
                        },
                        onHeadingClick = {
                            viewModel.openCoursesVerticalModal(true)
                        }
                    )
                }

                // Active KPI Status Notice Filter
                if (state.activeStatusTiles.isNotEmpty()) {
                    item {
                        Surface(
                            color = GovSky50,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GovSky500),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.FilterList, contentDescription = null, tint = GovSky600, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Status Filter Active: ${state.activeStatusTiles.joinToString(", ")}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GovNavy900
                                    )
                                }

                                TextButton(
                                    onClick = { viewModel.resetAllFilters() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE11D48))
                                }
                            }
                        }
                    }
                }
            }

            // 4. VIEW SELECTOR: STANDARD TABLE VIEW & COMPLIANCE MATRIX (JUST ABOVE FILTERED LIST AS REQUESTED!)
            item {
                TabRow(
                    selectedTabIndex = if (state.currentView == ViewMode.STANDARD) 0 else 1,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = GovSky600,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                ) {
                    Tab(
                        selected = state.currentView == ViewMode.STANDARD,
                        onClick = { viewModel.setViewMode(ViewMode.STANDARD) },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Standard Table View", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    Tab(
                        selected = state.currentView == ViewMode.MATRIX,
                        onClick = { viewModel.setViewMode(ViewMode.MATRIX) },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Completion Matrix", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }
            }

            // 5. MAIN FILTERED LIST & MATRIX (WITH DIRECT .XLS EXPORT & INFINITY SCROLLING!)
            item {
                if (state.currentView == ViewMode.STANDARD) {
                    StandardTableView(
                        records = state.filteredStandardRecords,
                        totalCount = state.progressRecords.size,
                        searchQuery = state.searchQuery,
                        onSearchChange = { viewModel.setSearchQuery(it) },
                        sortColumn = state.sortColumn,
                        sortOrder = state.sortOrder,
                        onSortChange = { viewModel.setSorting(it) },
                        onOfficerClick = { key, course -> viewModel.openOfficerModal(key, course) },
                        isInfiniteScroll = state.isInfiniteScrollEnabled,
                        visibleLimit = state.visibleItemLimit,
                        onLoadMore = { viewModel.loadMoreItems() },
                        currentPage = state.standardPage,
                        pageSize = state.standardPageSize,
                        onPageChange = { viewModel.setStandardPage(it) },
                        onToggleScrollMode = { viewModel.toggleInfiniteScroll() },
                        onOpenExport = { viewModel.openExportDialog(true) },
                        onDownloadXls = {
                            val msg = viewModel.exportStandardTableToXlsx(context)
                            viewModel.setStatusMessage(msg)
                        },
                        onScrollToTop = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(0)
                            }
                        }
                    )
                } else {
                    MatrixTableView(
                        matrixRows = state.matrixRows,
                        selectedCourses = state.selectedCourses,
                        searchQuery = state.matrixSearchQuery,
                        onSearchChange = { viewModel.setMatrixSearchQuery(it) },
                        sortColumn = state.matrixSortColumn,
                        sortOrder = state.matrixSortOrder,
                        onSortChange = { viewModel.setMatrixSorting(it) },
                        onOfficerClick = { key -> viewModel.openOfficerModal(key) },
                        onOpenSlicers = { viewModel.openSlicersSheet(true) },
                        isInfiniteScroll = state.isInfiniteScrollEnabled,
                        visibleLimit = state.visibleItemLimit,
                        onLoadMore = { viewModel.loadMoreItems() },
                        currentPage = state.matrixPage,
                        pageSize = state.matrixPageSize,
                        onPageChange = { viewModel.setMatrixPage(it) },
                        onToggleScrollMode = { viewModel.toggleInfiniteScroll() },
                        onOpenExportMatrix = { viewModel.openMatrixExportDialog(true) },
                        onDownloadXls = {
                            val msg = viewModel.exportMatrixToXlsx(context)
                            viewModel.setStatusMessage(msg)
                        },
                        onScrollToTop = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(0)
                            }
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "• IgotTool Analytics Engine • Karmayogi Civil Services • By Ashish •",
                        fontSize = 10.sp,
                        color = Slate400,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // EXPORT FILTERED LIST TO EXCEL DIALOG (WITH SELECTABLE COLUMNS & .XLSX OUTPUT)
        if (state.isExportDialogOpen) {
            ExportFilterDialog(
                filteredRecords = state.filteredStandardRecords,
                onExport = { selectedColumns, records ->
                    viewModel.openExportDialog(false)
                    val msg = ExcelExporter.exportStandardTableToXlsx(
                        context = context,
                        fileName = "IgotTool_Filtered_Export.xlsx",
                        records = records,
                        selectedColumns = selectedColumns
                    )
                    viewModel.setStatusMessage(msg)
                },
                onDismiss = { viewModel.openExportDialog(false) }
            )
        }

        // EXPORT COMPLETION MATRIX DIALOG (WITH MASTER DATA COLUMNS & PRE-SELECTED COURSES)
        if (state.isMatrixExportDialogOpen) {
            val coursesInMatrix = if (state.selectedCourses.isNotEmpty()) state.selectedCourses.toList() else state.allCourseNames.map { it.first }
            ExportMatrixFilterDialog(
                matrixRows = state.matrixRows,
                availableCourses = coursesInMatrix,
                onExport = { selectedBaseCols, selectedCourses ->
                    viewModel.openMatrixExportDialog(false)
                    val msg = viewModel.exportMatrixToXlsx(
                        context = context,
                        selectedCourses = selectedCourses,
                        selectedBaseCols = selectedBaseCols
                    )
                    viewModel.setStatusMessage(msg)
                },
                onDismiss = { viewModel.openMatrixExportDialog(false) }
            )
        }

        // EXPORT TOP ACTIVE OFFICERS DIALOG (CUSTOM COUNT SELECTION)
        if (state.isTopOfficersExportDialogOpen) {
            val hasFilters = state.selectedCourses.isNotEmpty() || state.selectedPostings.isNotEmpty() || state.activeStatusTiles.isNotEmpty()
            ExportTopOfficersDialog(
                topLearners = state.topLearners,
                allLearners = state.allTopLearners,
                isFilterActive = hasFilters,
                onExport = { count, format, criteria, includePosting, includeExams, includePassRate, includeAvgScore, includePno, customLearners ->
                    viewModel.openTopOfficersExportDialog(false)
                    if (format == TopOfficersExportFormat.INFOGRAPHIC_PDF) {
                        viewModel.exportTopLearnersToPdfAsync(
                            context = context,
                            limit = count,
                            criteria = criteria,
                            includePosting = includePosting,
                            includeExams = includeExams,
                            includePassRate = includePassRate,
                            includeAvgScore = includeAvgScore,
                            includePno = includePno,
                            customLearners = customLearners
                        )
                    } else {
                        viewModel.exportTopLearnersToXlsxAsync(
                            context = context,
                            limit = count,
                            criteria = criteria,
                            includePosting = includePosting,
                            includeExams = includeExams,
                            includePassRate = includePassRate,
                            includeAvgScore = includeAvgScore,
                            includePno = includePno,
                            customLearners = customLearners
                        )
                    }
                },
                onDismiss = { viewModel.openTopOfficersExportDialog(false) }
            )
        }

        // EXPORT COURSES BY ENROLLMENT DIALOG
        if (state.isCoursesExportDialogOpen) {
            val totalOfficersCount = if (state.masterOfficers.isNotEmpty()) state.masterOfficers.size
            else if (state.kpiMetrics.totalMasterOfficers > 0) state.kpiMetrics.totalMasterOfficers
            else state.topLearners.size

            ExportCoursesDialog(
                courses = state.courseStats,
                totalEmployees = totalOfficersCount,
                preSelectedCourseNames = state.selectedCourses,
                onExport = { count, format, criteria, includeBreakdown, includeExams, separateExamSections, selectedColumns, specificCourses ->
                    viewModel.openCoursesExportDialog(false)
                    val msg = if (format == CoursesExportFormat.INFOGRAPHIC_PDF) {
                        viewModel.exportCoursesToPdf(
                            context = context,
                            limit = count,
                            criteria = criteria,
                            includeBreakdown = includeBreakdown,
                            includeExams = includeExams,
                            separateExamSections = separateExamSections,
                            columns = selectedColumns,
                            totalEmployees = totalOfficersCount,
                            customCourses = specificCourses
                        )
                    } else {
                        viewModel.exportCoursesToXlsx(
                            context = context,
                            limit = count,
                            criteria = criteria,
                            includeBreakdown = includeBreakdown,
                            includeExams = includeExams,
                            columns = selectedColumns,
                            totalEmployees = totalOfficersCount,
                            customCourses = specificCourses
                        )
                    }
                    viewModel.setStatusMessage(msg)
                },
                onDismiss = { viewModel.openCoursesExportDialog(false) }
            )
        }

        // COURSES VERTICAL INFOGRAPHIC DIALOG (Tapped from Heading)
        if (state.isCoursesVerticalModalOpen) {
            val totalOfficersCount = if (state.masterOfficers.isNotEmpty()) state.masterOfficers.distinctBy { it.canonicalKey }.size
            else state.topLearners.size

            com.example.ui.dialogs.CoursesVerticalInfographicDialog(
                courses = state.courseStats,
                totalEmployees = totalOfficersCount,
                preSelectedCourseNames = state.selectedCourses,
                onExportImage = { selectedList ->
                    val msg = viewModel.exportCoursesInfographicImage(
                        context = context,
                        courses = selectedList,
                        totalEmployees = totalOfficersCount
                    )
                    viewModel.setStatusMessage(msg)
                },
                onDismiss = { viewModel.openCoursesVerticalModal(false) }
            )
        }

        // CREDITS DIALOG
        if (state.isCreditsDialogOpen) {
            CreditsDialog(
                onDismiss = { viewModel.openCreditsDialog(false) }
            )
        }

        // IMPORT DATA DIALOG (Dual File & Multi-Select)
        if (state.isImportDialogOpen) {
            ImportDataDialog(
                onImportUris = { uris ->
                    viewModel.openImportDialog(false)
                    onImportUris(uris)
                },
                onImportPaste = { text ->
                    viewModel.openImportDialog(false)
                    viewModel.ingestCsv(text)
                },
                onLoadDemoData = {
                    viewModel.openImportDialog(false)
                    viewModel.loadSampleData()
                },
                onDismiss = { viewModel.openImportDialog(false) }
            )
        }

        // SLICERS BOTTOM SHEET
        if (state.isSlicersSheetOpen) {
            SlicersBottomSheet(
                courses = state.allCourseNames,
                selectedCourses = state.selectedCourses,
                onToggleCourse = { viewModel.toggleCourseFilter(it) },
                onSelectAllCourses = { viewModel.selectAllCourses() },
                onClearCourses = { viewModel.clearCourseFilters() },
                postings = state.allPostingNames,
                selectedPostings = state.selectedPostings,
                onTogglePosting = { viewModel.togglePostingFilter(it) },
                onSelectAllPostings = { viewModel.selectAllPostings() },
                onClearPostings = { viewModel.clearPostingFilters() },
                onResetAll = { viewModel.resetAllFilters() },
                onDismiss = { viewModel.openSlicersSheet(false) },
                selectedCoursesOfficersCount = state.selectedCoursesCompletedOfficersCount,
                selectedPostingsOfficersCount = state.selectedPostingsOfficersCount
            )
        }

        // CLOUD SYNC DIALOG
        if (state.isCloudSyncOpen) {
            val (savedP, savedM) = viewModel.getStoredCloudUrls()
            val savedFolder = viewModel.getStoredFolderUrl()
            CloudSyncDialog(
                initialProgressUrl = savedP,
                initialMasterUrl = savedM,
                initialFolderUrl = savedFolder,
                originalReportDate = state.originalReportDate,
                dataTimestamp = state.dataTimestamp,
                onSync = { pUrl, mUrl -> viewModel.syncFromCloud(pUrl, mUrl) },
                onSyncFolder = { fUrl -> viewModel.syncFromDriveFolder(fUrl) },
                onDismiss = { viewModel.openCloudSyncDialog(false) }
            )
        }

        // OFFICER DETAILS DIALOG
        if (state.isOfficerModalOpen) {
            OfficerDetailsDialog(
                record = state.selectedOfficerRecord,
                allRecords = state.selectedOfficerAllRecords,
                masterOfficer = state.selectedOfficerMaster,
                timeline = state.selectedOfficerTimeline,
                assessmentRecords = state.assessmentRecords,
                selectedCoursesFilter = state.selectedCourses,
                onDismiss = { viewModel.closeOfficerModal() }
            )
        }

        // FONT SIZE ADJUSTMENT DIALOG
        if (state.isFontSizeDialogOpen) {
            FontSizeDialog(
                currentScale = state.fontScale,
                onScaleChange = { viewModel.setFontScale(it) },
                onDismiss = { viewModel.openFontSizeDialog(false) }
            )
        }
    }
}

package com.example.igotanalytics.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.igotanalytics.ui.components.DoubleLineSwipeableTiles
import com.example.igotanalytics.ui.components.ExportDialog
import com.example.igotanalytics.ui.components.OfficerCard
import com.example.igotanalytics.ui.components.OfficerDetailDialog
import com.example.igotanalytics.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val officers by viewModel.filteredOfficers.collectAsState()
    val allOfficers by viewModel.allOfficers.collectAsState()
    val metrics by viewModel.metrics.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedStatus by viewModel.selectedStatus.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val availableGroups by viewModel.availableGroups.collectAsState()
    val selectedOfficer by viewModel.selectedOfficer.collectAsState()
    val isExportDialogOpen by viewModel.isExportDialogOpen.collectAsState()

    var showTagDropdown by remember { mutableStateOf(false) }
    var showGroupDropdown by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "IgotTool",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Uttar Pradesh Police, District Basti",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    TextButton(
                        onClick = { viewModel.setExportDialogOpen(true) },
                        modifier = Modifier.testTag("btn_export_topbar")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = "Export",
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("Export", fontWeight = FontWeight.Bold)
                    }

                    IconButton(
                        onClick = { viewModel.loadData() },
                        modifier = Modifier.testTag("btn_refresh")
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading District Basti records...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // 1. Double-Line Swipeable Metric Tiles
                DoubleLineSwipeableTiles(
                    metrics = metrics,
                    selectedStatus = selectedStatus,
                    onStatusSelected = { viewModel.onStatusSelected(it) }
                )

                // 2. Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("search_input"),
                    placeholder = { Text("Search by Name, PNO (011070027), Mobile...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "Search")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                // 3. Quick Filter Chips Bar (All, Verified, Not-Verified, Duplicate Users, Thana, Group)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedStatus == "ALL",
                        onClick = { viewModel.onStatusSelected("ALL") },
                        label = { Text("All (${allOfficers.size})") },
                        modifier = Modifier.testTag("chip_all")
                    )

                    FilterChip(
                        selected = selectedStatus == "VERIFIED",
                        onClick = { viewModel.onStatusSelected("VERIFIED") },
                        label = { Text("VERIFIED (${metrics.verifiedCount})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFE8F5E9),
                            selectedLabelColor = Color(0xFF1B5E20)
                        ),
                        modifier = Modifier.testTag("chip_verified")
                    )

                    FilterChip(
                        selected = selectedStatus == "NOT-VERIFIED",
                        onClick = { viewModel.onStatusSelected("NOT-VERIFIED") },
                        label = { Text("NOT-VERIFIED (${metrics.notVerifiedCount})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFFF3E0),
                            selectedLabelColor = Color(0xFFE65100)
                        ),
                        modifier = Modifier.testTag("chip_not_verified")
                    )

                    FilterChip(
                        selected = selectedStatus == "DUPLICATE",
                        onClick = { viewModel.onStatusSelected("DUPLICATE") },
                        label = { Text("Duplicate PNOs (${metrics.duplicateUsersCount})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFFEBEE),
                            selectedLabelColor = Color(0xFFC62828)
                        ),
                        modifier = Modifier.testTag("chip_duplicate")
                    )

                    // Thana / Tag Filter Dropdown
                    Box {
                        FilterChip(
                            selected = selectedTag != null,
                            onClick = { showTagDropdown = true },
                            label = { Text(selectedTag ?: "Thana: All") },
                            leadingIcon = {
                                Icon(Icons.Default.FilterList, contentDescription = null)
                            },
                            modifier = Modifier.testTag("chip_thana_filter")
                        )
                        DropdownMenu(
                            expanded = showTagDropdown,
                            onDismissRequest = { showTagDropdown = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Thanas / Units") },
                                onClick = {
                                    viewModel.onTagSelected(null)
                                    showTagDropdown = false
                                }
                            )
                            availableTags.forEach { tag ->
                                DropdownMenuItem(
                                    text = { Text(tag) },
                                    onClick = {
                                        viewModel.onTagSelected(tag)
                                        showTagDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    // Group Filter Dropdown
                    Box {
                        FilterChip(
                            selected = selectedGroup != null,
                            onClick = { showGroupDropdown = true },
                            label = { Text(selectedGroup ?: "Group: All") },
                            modifier = Modifier.testTag("chip_group_filter")
                        )
                        DropdownMenu(
                            expanded = showGroupDropdown,
                            onDismissRequest = { showGroupDropdown = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Groups") },
                                onClick = {
                                    viewModel.onGroupSelected(null)
                                    showGroupDropdown = false
                                }
                            )
                            availableGroups.forEach { grp ->
                                DropdownMenuItem(
                                    text = { Text(grp) },
                                    onClick = {
                                        viewModel.onGroupSelected(grp)
                                        showGroupDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 4. Results Header & Count
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Showing ${officers.size} Officers",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.outline,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (selectedTag != null || selectedGroup != null || selectedStatus != "ALL" || searchQuery.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                viewModel.onSearchQueryChanged("")
                                viewModel.onTagSelected(null)
                                viewModel.onGroupSelected(null)
                                viewModel.onStatusSelected("ALL")
                            }
                        ) {
                            Text("Clear Filters", fontSize = 12.sp)
                        }
                    }
                }

                // 5. Officer Cards List
                if (officers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No officers match the current filters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                        items(
                            items = officers,
                            key = { it.phoneNumber + "_" + it.employeeId }
                        ) { officer ->
                            OfficerCard(
                                officer = officer,
                                onClick = { viewModel.onSelectOfficer(officer) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Detail Dialog
    selectedOfficer?.let { officer ->
        OfficerDetailDialog(
            officer = officer,
            onDismiss = { viewModel.onSelectOfficer(null) }
        )
    }

    // Export Dialog
    if (isExportDialogOpen) {
        ExportDialog(
            filteredOfficers = officers,
            csvContent = viewModel.getExportCsv(),
            onDismiss = { viewModel.setExportDialogOpen(false) }
        )
    }
}

package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SortColumn
import com.example.model.SortOrder
import com.example.model.TrainingRecord
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.ceil

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StandardTableView(
    records: List<TrainingRecord>,
    totalCount: Int,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    sortColumn: SortColumn,
    sortOrder: SortOrder,
    onSortChange: (SortColumn) -> Unit,
    onOfficerClick: (String, String) -> Unit,
    isInfiniteScroll: Boolean = true,
    visibleLimit: Int = 40,
    onLoadMore: () -> Unit = {},
    currentPage: Int = 1,
    pageSize: Int = 25,
    onPageChange: (Int) -> Unit = {},
    onToggleScrollMode: () -> Unit = {},
    onOpenExport: () -> Unit = {},
    onDownloadXls: () -> Unit = {},
    onScrollToTop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val totalPages = maxOf(1, ceil(records.size.toFloat() / pageSize).toInt())
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIndex = (safePage - 1) * pageSize

    val displayRecords = if (isInfiniteScroll) {
        records.take(visibleLimit)
    } else {
        records.drop(startIndex).take(pageSize)
    }

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Search & Download Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        onSearchChange(it)
                        coroutineScope.launch {
                            bringIntoViewRequester.bringIntoView()
                        }
                    },
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    placeholder = {
                        Text(
                            "Search name, PNO, rank...",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = Slate400, modifier = Modifier.size(16.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .onFocusEvent { focusState ->
                            if (focusState.isFocused) {
                                coroutineScope.launch {
                                    kotlinx.coroutines.delay(200)
                                    bringIntoViewRequester.bringIntoView()
                                }
                            }
                        }
                        .testTag("standard_table_search_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GovSky600,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    singleLine = true,
                    maxLines = 1
                )

                // Column Selection & Export Config Button
                IconButton(
                    onClick = onOpenExport,
                    modifier = Modifier.size(38.dp).testTag("btn_quick_export_filtered")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Configure Columns",
                        tint = GovSky600
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${records.size}/$totalCount",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sort Selector Chips & Scroll Mode Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sort:", fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.SemiBold)

                    SortChip(
                        label = "Name",
                        isSelected = sortColumn == SortColumn.NAME,
                        order = sortOrder,
                        onClick = { onSortChange(SortColumn.NAME) }
                    )
                    SortChip(
                        label = "Rank",
                        isSelected = sortColumn == SortColumn.DESIGNATION,
                        order = sortOrder,
                        onClick = { onSortChange(SortColumn.DESIGNATION) }
                    )
                    SortChip(
                        label = "Posting",
                        isSelected = sortColumn == SortColumn.POSTING,
                        order = sortOrder,
                        onClick = { onSortChange(SortColumn.POSTING) }
                    )
                    SortChip(
                        label = "Progress",
                        isSelected = sortColumn == SortColumn.PROGRESS,
                        order = sortOrder,
                        onClick = { onSortChange(SortColumn.PROGRESS) }
                    )
                }

                // Scroll mode toggle
                Surface(
                    color = if (isInfiniteScroll) GovSky100 else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable(onClick = onToggleScrollMode)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (isInfiniteScroll) Icons.Default.AllInclusive else Icons.Default.Numbers,
                            contentDescription = null,
                            tint = if (isInfiniteScroll) GovSky600 else Slate600,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isInfiniteScroll) "Continuous" else "Pages",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isInfiniteScroll) GovSky600 else Slate700
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (records.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Inbox,
                            contentDescription = "Empty",
                            tint = Slate300,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching records found",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Try clearing filters or changing search query",
                            fontSize = 11.sp,
                            color = Slate400
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    displayRecords.forEach { record ->
                        OfficerRecordCard(
                            record = record,
                            onClick = { onOfficerClick(record.userKey, record.courseName) }
                        )
                    }

                    if (isInfiniteScroll) {
                        // Continuous Infinite Scroll indicator & Load More
                        if (displayRecords.size < records.size) {
                            val remaining = records.size - displayRecords.size
                            val nextChunk = minOf(40, remaining)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onLoadMore,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_load_more_infinite"),
                                    colors = ButtonDefaults.buttonColors(containerColor = GovSky600),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Load More (${displayRecords.size}/${records.size} • +$nextChunk)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                FilledTonalIconButton(
                                    onClick = onScrollToTop,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(40.dp).testTag("btn_scroll_top_inline")
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top", tint = GovSky600)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "✓ Showing all ${records.size} filtered records",
                                        fontSize = 11.sp,
                                        color = Slate500,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                FilledTonalIconButton(
                                    onClick = onScrollToTop,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top", tint = GovSky600)
                                }
                            }
                        }
                    } else {
                        // Paged View Control Bar
                        val startItem = (safePage - 1) * pageSize + 1
                        val endItem = ((safePage - 1) * pageSize + displayRecords.size).coerceAtMost(records.size)
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Showing $startItem–$endItem of ${records.size}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilledTonalIconButton(
                                        onClick = { onPageChange(safePage - 1) },
                                        enabled = safePage > 1,
                                        modifier = Modifier.size(32.dp).testTag("btn_prev_page")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Previous Page",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Text(
                                        text = "$safePage / $totalPages",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )

                                    FilledTonalIconButton(
                                        onClick = { onPageChange(safePage + 1) },
                                        enabled = safePage < totalPages,
                                        modifier = Modifier.size(32.dp).testTag("btn_next_page")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Next Page",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    FilledTonalIconButton(
                                        onClick = onScrollToTop,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top", tint = GovSky600)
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

@Composable
fun SortChip(
    label: String,
    isSelected: Boolean,
    order: SortOrder,
    onClick: () -> Unit
) {
    Surface(
        color = if (isSelected) GovSky100 else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp),
        border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) GovSky600 else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isSelected) {
                Icon(
                    imageVector = if (order == SortOrder.ASC) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = GovSky600,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun OfficerRecordCard(
    record: TrainingRecord,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("officer_row_${record.id}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Row 1: Name, PNO & Status Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.fullName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (record.pno.isNotEmpty()) {
                            Text(
                                text = "PNO: ${record.pno}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = Slate500
                            )
                        }
                        Text(
                            text = "• ${record.designation}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (record.profileStatus.isNotEmpty()) {
                            val isVer = record.profileStatus.equals("VERIFIED", true)
                            Surface(
                                color = if (isVer) Color(0xFFDCFCE7) else Color(0xFFFFE4E6),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = if (isVer) "VERIFIED" else "NOT-VERIFIED",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isVer) Color(0xFF15803D) else Color(0xFFBE123C),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                StatusBadge(status = record.status)
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Row 2: Posting & Course Name
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = record.posting,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = record.courseName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp)
                )
            }

            if (record.duplicateReason.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "⚠️ ${record.duplicateReason}",
                    fontSize = 10.sp,
                    color = StatusDuplicate,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Row 3: Progress Bar & View Profile Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    LinearProgressIndicator(
                        progress = { (record.progressPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = when {
                            record.status.equals("completed", true) || record.progressPct >= 100f -> StatusCompleted
                            record.status.equals("in-progress", true) || record.progressPct > 0f -> StatusInProgress
                            else -> StatusNotStarted
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = "${record.progressPct.toInt()}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                OutlinedButton(
                    onClick = onClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = GovSky600
                    ),
                    modifier = Modifier.height(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "View Profile",
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Profile", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val s = status.lowercase().trim()
    val (color, bg) = when {
        s == "completed" -> Pair(StatusCompleted, StatusCompletedBg)
        s == "in-progress" || s == "in progress" -> Pair(StatusInProgress, StatusInProgressBg)
        s.contains("not enrolled") -> Pair(StatusNotEnrolled, StatusNotEnrolledBg)
        s.contains("duplicate") -> Pair(StatusDuplicate, StatusDuplicateBg)
        else -> Pair(StatusNotStarted, StatusNotStartedBg)
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Text(
            text = status,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

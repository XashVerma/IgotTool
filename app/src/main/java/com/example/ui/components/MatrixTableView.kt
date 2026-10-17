package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MatrixOfficerRow
import com.example.model.SortColumn
import com.example.model.SortOrder
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.ceil

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MatrixTableView(
    matrixRows: List<MatrixOfficerRow>,
    selectedCourses: Set<String>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    sortColumn: SortColumn,
    sortOrder: SortOrder,
    onSortChange: (SortColumn) -> Unit,
    onOfficerClick: (String) -> Unit,
    onOpenSlicers: () -> Unit,
    isInfiniteScroll: Boolean = true,
    visibleLimit: Int = 40,
    onLoadMore: () -> Unit = {},
    currentPage: Int = 1,
    pageSize: Int = 25,
    onPageChange: (Int) -> Unit = {},
    onToggleScrollMode: () -> Unit = {},
    onDownloadXls: () -> Unit = {},
    onOpenExportMatrix: () -> Unit = {},
    onScrollToTop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val totalPages = maxOf(1, ceil(matrixRows.size.toFloat() / pageSize).toInt())
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIndex = (safePage - 1) * pageSize

    val pageRows = if (isInfiniteScroll) {
        matrixRows.take(visibleLimit)
    } else {
        matrixRows.drop(startIndex).take(pageSize)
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
            // Header & Search
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Completion Matrix (x/y)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Officer-wise training completion tracking matrix",
                        fontSize = 10.sp,
                        color = Slate500
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Direct Download Matrix as .xlsx
                    FilledTonalButton(
                        onClick = onDownloadXls,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = StatusCompletedBg,
                            contentColor = StatusCompleted
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp).testTag("btn_matrix_download_xls")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(".xlsx", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Column & Course Selection Export Button
                    IconButton(
                        onClick = onOpenExportMatrix,
                        modifier = Modifier.size(34.dp).testTag("btn_quick_export_matrix_cols")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Select Columns & Export",
                            tint = Color(0xFF4F46E5),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Surface(
                        color = Color(0xFFEEF2FF),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${selectedCourses.size} Courses",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4F46E5),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar & Scroll mode toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            "Filter by officer, PNO, posting...",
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
                        .testTag("matrix_search_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF4F46E5),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    singleLine = true,
                    maxLines = 1
                )

                Surface(
                    color = if (isInfiniteScroll) GovSky100 else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onToggleScrollMode)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isInfiniteScroll) Icons.Default.AllInclusive else Icons.Default.Numbers,
                            contentDescription = null,
                            tint = if (isInfiniteScroll) GovSky600 else Slate600,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isInfiniteScroll) "All" else "Pages",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isInfiniteScroll) GovSky600 else Slate700
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedCourses.isEmpty()) {
                Surface(
                    color = Amber50,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Amber200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = null, tint = Amber700, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No Courses Selected for Matrix Tracking",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Amber800
                        )
                        Text(
                            text = "Open Course Power Slicers to select which courses to compare.",
                            fontSize = 10.sp,
                            color = Amber700,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onOpenSlicers,
                            colors = ButtonDefaults.buttonColors(containerColor = Amber700),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Select Courses to Track", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (matrixRows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Inbox, contentDescription = null, tint = Slate300, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No officers match current criteria", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Slate500)
                    }
                }
            } else {
                val coursesList = selectedCourses.toList()
                val scrollState = rememberScrollState()

                Box(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        // Horizontal scrollable table
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(scrollState)
                        ) {
                            Column {
                                // Table Header
                                Row(
                                    modifier = Modifier
                                        .background(GovNavy900, RoundedCornerShape(8.dp))
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.width(28.dp),
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Officer Name",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.width(130.dp).clickable { onSortChange(SortColumn.NAME) }
                                    )
                                    Text(
                                        text = "PNO",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.width(100.dp)
                                    )
                                    Text(
                                        text = "Posting",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.width(110.dp).clickable { onSortChange(SortColumn.POSTING) }
                                    )

                                    coursesList.forEach { cName ->
                                        Text(
                                            text = cName,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.width(115.dp).padding(horizontal = 4.dp),
                                            textAlign = TextAlign.Center,
                                            maxLines = 2
                                        )
                                    }

                                    Text(
                                        text = "Score (x/y)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GovSky600,
                                        modifier = Modifier.width(85.dp).clickable { onSortChange(SortColumn.SCORE) },
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Table Body Rows
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    pageRows.forEachIndexed { idx, row ->
                                        val rowNum = if (isInfiniteScroll) idx + 1 else startIndex + idx + 1
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (idx % 2 == 0) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
                                                .clickable { onOfficerClick(row.key) }
                                                .padding(vertical = 6.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "$rowNum",
                                                fontSize = 10.sp,
                                                color = Slate400,
                                                modifier = Modifier.width(28.dp),
                                                textAlign = TextAlign.Center
                                            )
                                            Column(modifier = Modifier.width(130.dp)) {
                                                Text(
                                                    text = row.name,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        text = row.designation,
                                                        fontSize = 9.sp,
                                                        color = Slate500,
                                                        maxLines = 1,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (row.profileStatus.isNotEmpty()) {
                                                        val isVer = row.profileStatus.equals("VERIFIED", true)
                                                        Surface(
                                                            color = if (isVer) Color(0xFFDCFCE7) else Color(0xFFFFE4E6),
                                                            shape = RoundedCornerShape(3.dp)
                                                        ) {
                                                            Text(
                                                                text = if (isVer) "VERIFIED" else "NOT-VERIFIED",
                                                                fontSize = 7.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isVer) Color(0xFF15803D) else Color(0xFFBE123C),
                                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (row.pno.isNotEmpty()) row.pno else "—",
                                                fontSize = 10.sp,
                                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(100.dp)
                                            )
                                            Text(
                                                text = row.posting,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                modifier = Modifier.width(110.dp)
                                            )

                                            coursesList.forEach { cName ->
                                                val st = row.courseMap[cName]
                                                Box(
                                                    modifier = Modifier.width(115.dp).padding(horizontal = 4.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    when {
                                                        st == null || (!st.completed && st.progressPct == 0f) -> {
                                                            Surface(
                                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                                shape = RoundedCornerShape(4.dp)
                                                            ) {
                                                                Text(
                                                                    text = "Not Enrolled",
                                                                    fontSize = 9.sp,
                                                                    color = Slate500,
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                        st.completed -> {
                                                            Surface(
                                                                color = StatusCompletedBg,
                                                                shape = RoundedCornerShape(4.dp)
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Icon(Icons.Default.Check, contentDescription = null, tint = StatusCompleted, modifier = Modifier.size(10.dp))
                                                                    Spacer(modifier = Modifier.width(2.dp))
                                                                    Text("100%", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = StatusCompleted)
                                                                }
                                                            }
                                                        }
                                                        else -> {
                                                            Surface(
                                                                color = StatusInProgressBg,
                                                                shape = RoundedCornerShape(4.dp)
                                                            ) {
                                                                Text(
                                                                    text = "${st.progressPct.toInt()}%",
                                                                    fontSize = 9.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = StatusInProgress,
                                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Score summary cell
                                            Column(
                                                modifier = Modifier.width(85.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Surface(
                                                    color = if (row.completedCount == row.totalCourses) StatusCompleted else GovNavy800,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "${row.completedCount}/${row.totalCourses}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "${(row.scoreRatio * 100).toInt()}%",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Slate500
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Navigation Bar
                        Spacer(modifier = Modifier.height(8.dp))
                        if (isInfiniteScroll) {
                            if (pageRows.size < matrixRows.size) {
                                val remaining = matrixRows.size - pageRows.size
                                val nextChunk = minOf(40, remaining)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = onLoadMore,
                                        modifier = Modifier.weight(1f).testTag("btn_matrix_load_more"),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Load More (${pageRows.size}/${matrixRows.size} • +$nextChunk)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    FilledTonalIconButton(
                                        onClick = onScrollToTop,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top", tint = Color(0xFF4F46E5))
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
                                            text = "✓ Showing all ${matrixRows.size} matrix rows",
                                            fontSize = 11.sp,
                                            color = Slate500,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    FilledTonalIconButton(
                                        onClick = onScrollToTop,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top", tint = Color(0xFF4F46E5))
                                    }
                                }
                            }
                        } else {
                            val startItem = (safePage - 1) * pageSize + 1
                            val endItem = ((safePage - 1) * pageSize + pageRows.size).coerceAtMost(matrixRows.size)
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
                                        text = "Showing $startItem–$endItem of ${matrixRows.size}",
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
                                            modifier = Modifier.size(32.dp).testTag("btn_matrix_prev_page")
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
                                            modifier = Modifier.size(32.dp).testTag("btn_matrix_next_page")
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
                                            Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top", tint = Color(0xFF4F46E5))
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

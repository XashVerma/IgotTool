package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlicersBottomSheet(
    courses: List<Pair<String, Int>>,
    selectedCourses: Set<String>,
    onToggleCourse: (String) -> Unit,
    onSelectAllCourses: () -> Unit,
    onClearCourses: () -> Unit,
    postings: List<Pair<String, Int>>,
    selectedPostings: Set<String>,
    onTogglePosting: (String) -> Unit,
    onSelectAllPostings: () -> Unit,
    onClearPostings: () -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
    selectedCoursesOfficersCount: Int = 0,
    selectedPostingsOfficersCount: Int = 0
) {
    var courseSearch by remember { mutableStateOf("") }
    var postingSearch by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(0) } // 0 = Courses, 1 = Postings

    val filteredCourses = remember(courses, courseSearch) {
        if (courseSearch.isBlank()) courses
        else courses.filter { it.first.contains(courseSearch, ignoreCase = true) }
    }

    val filteredPostings = remember(postings, postingSearch) {
        if (postingSearch.isBlank()) postings
        else postings.filter { it.first.contains(postingSearch, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filters",
                        tint = GovSky600,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Power Slicers",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                }

                TextButton(
                    onClick = onResetAll,
                    modifier = Modifier.testTag("reset_all_slicers_btn")
                ) {
                    Text("Reset All", color = GovSky600, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Tab Row (Courses vs Postings)
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = Slate100,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Courses", fontWeight = FontWeight.SemiBold)
                            if (selectedCourses.isNotEmpty()) {
                                Badge(containerColor = GovSky600) {
                                    val countText = "${selectedCourses.size} ($selectedCoursesOfficersCount)"
                                    Text(countText, color = Color.White)
                                }
                            }
                        }
                    }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Posting Places", fontWeight = FontWeight.SemiBold)
                            if (selectedPostings.isNotEmpty()) {
                                Badge(containerColor = Color(0xFF4F46E5)) {
                                    val countText = "${selectedPostings.size} ($selectedPostingsOfficersCount)"
                                    Text(countText, color = Color.White)
                                }
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (activeTab == 0) {
                // COURSES SLICER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Available Courses (${courses.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate700
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Select All",
                            fontSize = 12.sp,
                            color = GovSky600,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { onSelectAllCourses() }
                                .testTag("select_all_courses_btn")
                        )
                        Text(
                            text = "Clear",
                            fontSize = 12.sp,
                            color = Slate500,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { onClearCourses() }
                                .testTag("clear_courses_btn")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = courseSearch,
                    onValueChange = { courseSearch = it },
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    placeholder = {
                        Text(
                            "Search courses...",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = Slate400, modifier = Modifier.size(18.dp))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("search_courses_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GovSky600,
                        unfocusedBorderColor = Slate200,
                        focusedContainerColor = Slate50,
                        unfocusedContainerColor = Slate50
                    ),
                    singleLine = true,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredCourses) { (name, count) ->
                        val isChecked = selectedCourses.contains(name)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isChecked) GovSky50 else Color.Transparent)
                                .clickable { onToggleCourse(name) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { onToggleCourse(name) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = GovSky600,
                                        uncheckedColor = Slate400
                                    )
                                )
                                Text(
                                    text = name,
                                    fontSize = 13.sp,
                                    color = if (isChecked) GovNavy900 else Slate800,
                                    fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                            Surface(
                                color = if (isChecked) GovSky100 else Slate100,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = count.toString(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isChecked) GovSky600 else Slate600,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // POSTING PLACES SLICER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Posting Places (${postings.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate700
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Select All",
                            fontSize = 12.sp,
                            color = Color(0xFF4F46E5),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { onSelectAllPostings() }
                                .testTag("select_all_postings_btn")
                        )
                        Text(
                            text = "Clear",
                            fontSize = 12.sp,
                            color = Slate500,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { onClearPostings() }
                                .testTag("clear_postings_btn")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = postingSearch,
                    onValueChange = { postingSearch = it },
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    placeholder = {
                        Text(
                            "Search posting place...",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = Slate400, modifier = Modifier.size(18.dp))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("search_postings_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF4F46E5),
                        unfocusedBorderColor = Slate200,
                        focusedContainerColor = Slate50,
                        unfocusedContainerColor = Slate50
                    ),
                    singleLine = true,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredPostings) { (name, count) ->
                        val isChecked = selectedPostings.contains(name)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isChecked) Color(0xFFEEF2FF) else Color.Transparent)
                                .clickable { onTogglePosting(name) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { onTogglePosting(name) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Color(0xFF4F46E5),
                                        uncheckedColor = Slate400
                                    )
                                )
                                Text(
                                    text = name,
                                    fontSize = 13.sp,
                                    color = if (isChecked) Color(0xFF312E81) else Slate800,
                                    fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                            Surface(
                                color = if (isChecked) Color(0xFFE0E7FF) else Slate100,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "$count officers",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isChecked) Color(0xFF4F46E5) else Slate600,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("apply_slicers_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = GovNavy900),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Apply & View Results", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

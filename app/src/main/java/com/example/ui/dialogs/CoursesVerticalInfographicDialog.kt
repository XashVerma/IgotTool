package com.example.ui.dialogs

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CourseStat
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesVerticalInfographicDialog(
    courses: List<CourseStat>,
    totalEmployees: Int = 0,
    preSelectedCourseNames: Set<String> = emptySet(),
    onExportImage: (List<CourseStat>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }

    // Multi-selected courses for Infographic Image export: Defaults to 0 selected as requested
    val selectedCourses = remember(courses, preSelectedCourseNames) {
        val initial = if (preSelectedCourseNames.isNotEmpty()) {
            courses.filter { preSelectedCourseNames.contains(it.courseName) }.take(30).toMutableStateList()
        } else {
            mutableStateListOf<CourseStat>()
        }
        initial
    }

    val filteredCourses = remember(courses, searchQuery) {
        if (searchQuery.isBlank()) courses
        else {
            val q = searchQuery.trim().lowercase()
            courses.filter { it.courseName.lowercase().contains(q) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header
                Surface(
                    color = GovNavy900,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = null,
                                    tint = GovSky300,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Courses by Enrollment",
                                        color = Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Vertical Infographic Card View • District Basti",
                                        color = GovSky200,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Search and Toggle All
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search courses...", fontSize = 12.sp, color = Slate400) },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = Slate400, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = Slate400, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GovSky400,
                                    unfocusedBorderColor = GovSky800,
                                    focusedContainerColor = GovNavy800,
                                    unfocusedContainerColor = GovNavy800,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                singleLine = true
                            )

                            // Select / Deselect All (Max 30)
                            TextButton(
                                onClick = {
                                    if (selectedCourses.isNotEmpty()) {
                                        selectedCourses.clear()
                                    } else {
                                        selectedCourses.clear()
                                        selectedCourses.addAll(courses.take(30))
                                        if (courses.size > 30) {
                                            Toast.makeText(context, "Top 30 courses selected (Maximum limit)", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = GovSky200)
                            ) {
                                Text(
                                    text = if (selectedCourses.isNotEmpty()) "Deselect All" else "Select Top 30",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Selected Counter Banner with 30 max reminder
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedCourses.size} selected (Max 30 for clear mobile image)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (selectedCourses.size >= 30) Amber700 else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (totalEmployees > 0) {
                            Text(
                                text = "District Emp: $totalEmployees",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = GovSky700
                            )
                        }
                    }
                }

                // Vertical List of Infographic Cards
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(filteredCourses, key = { _, c -> c.courseName }) { index, course ->
                        val isChecked = selectedCourses.any { it.courseName == course.courseName }

                        InfographicCourseCard(
                            rank = index + 1,
                            course = course,
                            totalEmployees = totalEmployees,
                            isSelected = isChecked,
                            onToggle = {
                                if (isChecked) {
                                    selectedCourses.removeAll { it.courseName == course.courseName }
                                } else {
                                    if (selectedCourses.size >= 30) {
                                        Toast.makeText(context, "Adhiktam 30 courses select ho sakte hain", Toast.LENGTH_SHORT).show()
                                    } else {
                                        selectedCourses.add(course)
                                    }
                                }
                            }
                        )
                    }
                }

                // Bottom Action Bar: Export Selected as High-Res Image
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${selectedCourses.size} Cards Selected",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Mobile Screen Portrait JPG (Max 30)",
                                fontSize = 10.sp,
                                color = Slate500
                            )
                        }

                        Button(
                            onClick = {
                                if (selectedCourses.isEmpty()) {
                                    Toast.makeText(context, "Kripya export ke liye kam se kam 1 course select karein", Toast.LENGTH_SHORT).show()
                                } else {
                                    onExportImage(selectedCourses.take(30))
                                    onDismiss()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GovSky600),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_export_infographic_image")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Export High-Res Image",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfographicCourseCard(
    rank: Int,
    course: CourseStat,
    totalEmployees: Int,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    val borderColor = if (isSelected) GovSky600 else MaterialTheme.colorScheme.outline
    val borderWidth = if (isSelected) 1.5.dp else 1.dp
    val containerBg = if (isSelected) Color(0xFFF0F9FF) else MaterialTheme.colorScheme.surface

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .testTag("infographic_card_${course.courseName}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerBg),
        border = androidx.compose.foundation.BorderStroke(borderWidth, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 0.5.dp)
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            // Header: Rank + Title + Checkbox
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(
                            text = "#$rank",
                            color = GovSky700,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    Text(
                        text = course.courseName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 16.sp
                    )
                }

                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggle() },
                    colors = CheckboxDefaults.colors(checkedColor = GovSky600),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            // Three Core Metrics as requested: Total Employee, Total Complete, Complete % (on basis of total employee)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Total Employee
                Column {
                    Text(
                        text = "Total Employees",
                        fontSize = 8.5.sp,
                        color = Slate500,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (totalEmployees > 0) totalEmployees.toString() else "—",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // 2. Total Complete
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Total Completed",
                        fontSize = 8.5.sp,
                        color = Slate500,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${course.completed}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StatusCompleted
                    )
                }

                // 3. Complete % (on basis of Total Employees)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Complete % (Total Emp)",
                        fontSize = 8.5.sp,
                        color = Slate500,
                        fontWeight = FontWeight.Medium
                    )
                    val empPct = if (totalEmployees > 0) {
                        "${((course.completed.toFloat() / totalEmployees) * 100).toInt()}%"
                    } else "—"
                    Text(
                        text = empPct,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StatusCompleted
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Progress Bar (Total Employees scale or Course Enrolled scale)
            val ratio = if (totalEmployees > 0) {
                (course.completed.toFloat() / totalEmployees).coerceIn(0f, 1f)
            } else {
                (course.completionPct.toFloat() / 100f).coerceIn(0f, 1f)
            }

            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = StatusCompleted,
                trackColor = Color(0xFFE2E8F0)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Secondary footer info: Enrolled count & Assessment/Exam Type
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Enrolled: ${course.totalEnrolled} • Course Done: ${course.completionPct}%",
                    fontSize = 9.5.sp,
                    color = Slate500
                )

                if (course.hasAssessment) {
                    Surface(
                        color = Color(0xFFFAF5FF),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "Exam: ${course.passedCount}P / ${course.failedCount}F (${course.passRate}%)",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7E22CE),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Attendance / Completion",
                        fontSize = 8.5.sp,
                        color = Slate400
                    )
                }
            }
        }
    }
}

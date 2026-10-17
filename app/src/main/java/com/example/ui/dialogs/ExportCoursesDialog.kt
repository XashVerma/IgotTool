package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewColumn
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
import com.example.data.DataPersistenceManager
import com.example.model.CourseStat
import com.example.ui.theme.*

enum class CoursesExportFormat {
    EXCEL,
    INFOGRAPHIC_PDF
}

enum class CoursesRankingCriteria(val label: String, val desc: String) {
    MOST_ENROLLED("Most Enrolled Courses", "अधिकतम कुल नामांकन संख्या के आधार पर"),
    MOST_COMPLETED("Most Completed Courses", "सर्वाधिक पूर्ण किए गए कोर्स संख्या के आधार पर"),
    HIGHEST_COMPLETION_RATE("Highest Completion Rate %", "अधिकतम पूर्णता प्रतिशत के आधार पर"),
    ASSESSED_FIRST("Exam / Assessed Courses First", "परीक्षा एवं पास-फेल वाले कोर्स प्राथमिकता पर")
}

enum class CourseExportColumn(
    val id: String,
    val title: String,
    val hindiTitle: String,
    val defaultSelected: Boolean = true
) {
    COURSE_NAME("course_name", "COURSE NAME", "कोर्स का नाम", true),
    TOTAL_EMPLOYEES("total_employees", "TOTAL EMPLOYEES", "कुल कर्मचारी", true),
    ENROLLED("enrolled", "ENROLLED", "कुल नामांकित", true),
    TOTAL_EMP_PCT("total_emp_pct", "TOTAL EMP %", "कुल कर्मचारी में %", true),
    COMPLETED("completed", "COMPLETED", "पूर्ण", true),
    COMP_PCT("comp_pct", "COMP %", "पूर्णता %", true),
    COMP_TOTAL_EMP_PCT("comp_total_emp_pct", "TOTAL EMP COMP %", "कुल कर्मचारी पूर्णता %", true),
    NOT_COMPLETED("not_completed", "NOT COMPLETED", "अपूर्ण संख्या", false),
    NOT_COMPLETED_PCT("not_completed_pct", "NOT COMPLETED %", "अपूर्ण %", false),
    TYPE("type", "TYPE", "प्रकार (Exam / Attendance)", true),
    EXAM_RESULT("exam_result", "EXAM RESULT", "परीक्षा परिणाम (Pass/Fail)", true);

    companion object {
        val DEFAULT_COLUMNS = listOf(
            COURSE_NAME,
            TOTAL_EMPLOYEES,
            ENROLLED,
            TOTAL_EMP_PCT,
            COMPLETED,
            COMP_PCT,
            COMP_TOTAL_EMP_PCT,
            TYPE,
            EXAM_RESULT
        )

        fun fromId(id: String): CourseExportColumn? = values().find { it.id == id }
    }
}

enum class CourseSelectionMode {
    TOP_COUNT,
    FILTERED_SELECTED
}

@Composable
fun ExportCoursesDialog(
    courses: List<CourseStat>,
    totalEmployees: Int = 0,
    preSelectedCourseNames: Set<String> = emptySet(),
    onExport: (
        count: Int,
        format: CoursesExportFormat,
        criteria: CoursesRankingCriteria,
        includeBreakdown: Boolean,
        includeExams: Boolean,
        separateExamSections: Boolean,
        selectedColumns: List<CourseExportColumn>,
        specificCourses: List<CourseStat>?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val totalAvailable = courses.size

    val presetCounts = remember(totalAvailable) {
        listOf(5, 10, 20, 50, totalAvailable).distinct().filter { it > 0 }
    }

    var selectedCount by remember { mutableStateOf(if (totalAvailable >= 20) 20 else totalAvailable) }
    var selectedFormat by remember { mutableStateOf(CoursesExportFormat.EXCEL) }
    var selectedCriteria by remember { mutableStateOf(CoursesRankingCriteria.MOST_ENROLLED) }

    // Course Selection Mode: By count (Top N) or specific selection / filtered courses
    var selectionMode by remember {
        mutableStateOf(
            if (preSelectedCourseNames.isNotEmpty()) CourseSelectionMode.FILTERED_SELECTED
            else CourseSelectionMode.TOP_COUNT
        )
    }

    // Set of individually chosen courses (initialized with preSelectedCourseNames or all if empty)
    var selectedCoursesSet by remember {
        mutableStateOf(
            if (preSelectedCourseNames.isNotEmpty()) preSelectedCourseNames.toMutableSet()
            else courses.map { it.courseName }.toMutableSet()
        )
    }
    var courseSearchQuery by remember { mutableStateOf("") }
    var showColumnConfig by remember { mutableStateOf(false) }

    // Column selection & ordering with persistent remembrance
    val savedColIds = remember { DataPersistenceManager.getCourseExportColumns(context) }
    val initialOrderedCols = remember(savedColIds) {
        if (savedColIds != null) {
            val loaded = savedColIds.mapNotNull { CourseExportColumn.fromId(it) }
            val missing = CourseExportColumn.values().filter { !loaded.contains(it) }
            loaded + missing
        } else {
            CourseExportColumn.values().toList()
        }
    }
    val initialSelectedColIds = remember(savedColIds) {
        if (savedColIds != null) {
            savedColIds.toSet()
        } else {
            CourseExportColumn.DEFAULT_COLUMNS.map { it.id }.toSet()
        }
    }

    var orderedColumns by remember { mutableStateOf(initialOrderedCols) }
    var selectedColumnIds by remember { mutableStateOf(initialSelectedColIds) }

    fun updateAndPersistColumns(newOrdered: List<CourseExportColumn>, newSelected: Set<String>) {
        orderedColumns = newOrdered
        selectedColumnIds = newSelected
        val activeIdsInOrder = newOrdered.filter { newSelected.contains(it.id) }.map { it.id }
        DataPersistenceManager.saveCourseExportColumns(context, activeIdsInOrder)
    }

    // Feature toggles for backward compatibility and Excel sheets
    var includeBreakdown by remember { mutableStateOf(true) }
    var includeExams by remember { mutableStateOf(true) }
    var separateExamSections by remember { mutableStateOf(true) }

    // Sorted courses based on criteria
    val sortedCourses = remember(courses, selectedCriteria) {
        when (selectedCriteria) {
            CoursesRankingCriteria.MOST_ENROLLED -> courses.sortedByDescending { it.totalEnrolled }
            CoursesRankingCriteria.MOST_COMPLETED -> courses.sortedByDescending { it.completed }
            CoursesRankingCriteria.HIGHEST_COMPLETION_RATE -> courses.sortedByDescending { it.completionPct }
            CoursesRankingCriteria.ASSESSED_FIRST -> courses.sortedWith(
                compareByDescending<CourseStat> { it.hasAssessment }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.totalEnrolled }
            )
        }
    }

    // Filtered courses for the multi-select picker
    val displayedPickableCourses = remember(sortedCourses, courseSearchQuery) {
        if (courseSearchQuery.isBlank()) sortedCourses
        else sortedCourses.filter { it.courseName.contains(courseSearchQuery, ignoreCase = true) }
    }

    val activeColumnsInOrder = remember(orderedColumns, selectedColumnIds) {
        orderedColumns.filter { selectedColumnIds.contains(it.id) }.ifEmpty {
            CourseExportColumn.DEFAULT_COLUMNS
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 680.dp)
                .testTag("dialog_export_courses"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GovSky700)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GovSky500),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Book, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "Export Courses by Enrollment",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "जनपद बस्ती • कोर्स नामांकन, पूर्णता एवं परीक्षा रिपोर्ट",
                                fontSize = 11.sp,
                                color = Color(0xFFE0F2FE)
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Section 1: Ranking Metric / आधार
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Order Courses By / क्रम का आधार:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        CoursesRankingCriteria.values().forEach { crit ->
                            val isCritSelected = selectedCriteria == crit
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedCriteria = crit },
                                color = if (isCritSelected) Color(0xFFE0F2FE) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.2.dp,
                                    if (isCritSelected) GovSky600 else Color.Transparent
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RadioButton(
                                        selected = isCritSelected,
                                        onClick = { selectedCriteria = crit },
                                        colors = RadioButtonDefaults.colors(selectedColor = GovSky600),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = crit.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (isCritSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCritSelected) GovSky700 else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = crit.desc,
                                            fontSize = 9.sp,
                                            color = Slate500
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 2: Course Selection Mode: Number of Courses vs Select/Filtered Courses
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Select Number of Courses / कोर्सों की संख्या:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            // Sleek & compact segmented toggle
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFF1F5F9))
                                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(6.dp))
                                    .padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isTopMode = selectionMode == CourseSelectionMode.TOP_COUNT
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isTopMode) GovSky600 else Color.Transparent)
                                        .clickable { selectionMode = CourseSelectionMode.TOP_COUNT }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "संख्या (Top N)",
                                        fontSize = 10.sp,
                                        fontWeight = if (isTopMode) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isTopMode) Color.White else Slate700
                                    )
                                }

                                val isFilterMode = selectionMode == CourseSelectionMode.FILTERED_SELECTED
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isFilterMode) GovSky600 else Color.Transparent)
                                        .clickable { selectionMode = CourseSelectionMode.FILTERED_SELECTED }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Select Course (${selectedCoursesSet.size})",
                                        fontSize = 10.sp,
                                        fontWeight = if (isFilterMode) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isFilterMode) Color.White else Slate700
                                    )
                                }
                            }
                        }

                        if (selectionMode == CourseSelectionMode.TOP_COUNT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                presetCounts.forEach { count ->
                                    val isSelected = selectedCount == count
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedCount = count },
                                        color = if (isSelected) Color(0xFFE0F2FE) else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.5.dp,
                                            if (isSelected) GovSky600 else Color.Transparent
                                        )
                                    ) {
                                        Text(
                                            text = if (count == totalAvailable) "All ($count)" else "Top $count",
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) GovSky700 else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            // Select Course / Filtered Courses Picker
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "चुने गए कोर्स (${selectedCoursesSet.size} of $totalAvailable)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GovSky700
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (preSelectedCourseNames.isNotEmpty()) {
                                                TextButton(
                                                    onClick = {
                                                        selectedCoursesSet = preSelectedCourseNames.toMutableSet()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Apply Filtered (${preSelectedCourseNames.size})", fontSize = 9.5.sp)
                                                }
                                            }
                                            TextButton(
                                                onClick = {
                                                    selectedCoursesSet = courses.map { it.courseName }.toMutableSet()
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("All", fontSize = 9.5.sp)
                                            }
                                            TextButton(
                                                onClick = { selectedCoursesSet.clear() },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("Clear", fontSize = 9.5.sp, color = Slate500)
                                            }
                                        }
                                    }

                                    // Search bar for courses
                                    OutlinedTextField(
                                        value = courseSearchQuery,
                                        onValueChange = { courseSearchQuery = it },
                                        placeholder = { Text("Search course name...", fontSize = 11.sp) },
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        singleLine = true,
                                        leadingIcon = {
                                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        trailingIcon = {
                                            if (courseSearchQuery.isNotEmpty()) {
                                                IconButton(onClick = { courseSearchQuery = "" }) {
                                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    )

                                    // Course checklist list (fast LazyColumn)
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 160.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (displayedPickableCourses.isEmpty()) {
                                            item {
                                                Text(
                                                    text = "No courses match '$courseSearchQuery'",
                                                    fontSize = 11.sp,
                                                    color = Slate400,
                                                    modifier = Modifier.padding(8.dp)
                                                )
                                            }
                                        }
                                        items(displayedPickableCourses, key = { it.courseName }) { cStat ->
                                            val isChecked = selectedCoursesSet.contains(cStat.courseName)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        val updated = selectedCoursesSet.toMutableSet()
                                                        if (isChecked) updated.remove(cStat.courseName)
                                                        else updated.add(cStat.courseName)
                                                        selectedCoursesSet = updated
                                                    }
                                                    .background(if (isChecked) Color(0xFFEFF6FF) else Color.Transparent)
                                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        val updated = selectedCoursesSet.toMutableSet()
                                                        if (checked) updated.add(cStat.courseName)
                                                        else updated.remove(cStat.courseName)
                                                        selectedCoursesSet = updated
                                                    },
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = cStat.courseName,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (isChecked) GovSky700 else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "Enrolled: ${cStat.totalEnrolled} • Completed: ${cStat.completed} (${cStat.completionPct}%)",
                                                        fontSize = 8.5.sp,
                                                        color = Slate500
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section 3: Column Selection & Order Customization (User Request 4)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showColumnConfig = !showColumnConfig },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ViewColumn,
                                        contentDescription = null,
                                        tint = GovSky700,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Select & Order Columns / कॉलम चयन एवं क्रम",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${activeColumnsInOrder.size} of ${CourseExportColumn.values().size} columns selected • क्रम को याद रखा जाएगा",
                                            fontSize = 9.sp,
                                            color = Slate600
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = { showColumnConfig = !showColumnConfig },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(if (showColumnConfig) "Hide ▲" else "Customize ▼", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (showColumnConfig) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "एक्सपोर्ट टेबल में दिखने वाले कॉलम चुनें और ▲ / ▼ बटन से क्रम सेट करें:",
                                    fontSize = 9.5.sp,
                                    color = Slate600
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    orderedColumns.forEachIndexed { index, col ->
                                        val isColSelected = selectedColumnIds.contains(col.id)
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            color = if (isColSelected) Color.White else Color(0xFFF1F5F9),
                                            shape = RoundedCornerShape(6.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isColSelected) GovSky500.copy(alpha = 0.5f) else Color.Transparent
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = isColSelected,
                                                        onCheckedChange = { checked ->
                                                            val updated = selectedColumnIds.toMutableSet()
                                                            if (checked) updated.add(col.id)
                                                            else updated.remove(col.id)
                                                            updateAndPersistColumns(orderedColumns, updated)
                                                        },
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Column {
                                                        Text(
                                                            text = col.title,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = if (isColSelected) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (isColSelected) MaterialTheme.colorScheme.onSurface else Slate500
                                                        )
                                                        Text(
                                                            text = col.hindiTitle,
                                                            fontSize = 8.5.sp,
                                                            color = Slate500
                                                        )
                                                    }
                                                }

                                                // Reorder buttons (Move Up / Down)
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    IconButton(
                                                        onClick = {
                                                            if (index > 0) {
                                                                val mutable = orderedColumns.toMutableList()
                                                                val item = mutable.removeAt(index)
                                                                mutable.add(index - 1, item)
                                                                updateAndPersistColumns(mutable, selectedColumnIds)
                                                            }
                                                        },
                                                        enabled = index > 0,
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(14.dp))
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            if (index < orderedColumns.size - 1) {
                                                                val mutable = orderedColumns.toMutableList()
                                                                val item = mutable.removeAt(index)
                                                                mutable.add(index + 1, item)
                                                                updateAndPersistColumns(mutable, selectedColumnIds)
                                                            }
                                                        },
                                                        enabled = index < orderedColumns.size - 1,
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            updateAndPersistColumns(
                                                CourseExportColumn.values().toList(),
                                                CourseExportColumn.DEFAULT_COLUMNS.map { it.id }.toSet()
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reset to Default Order", fontSize = 9.5.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Format selection: Excel vs PDF
                    Text(
                        text = "Choose Output Format / फ़ॉर्मेट चुनें:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isExcel = selectedFormat == CoursesExportFormat.EXCEL
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedFormat = CoursesExportFormat.EXCEL },
                            color = if (isExcel) Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (isExcel) GovSky600 else Color.Transparent
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GridOn,
                                        contentDescription = null,
                                        tint = if (isExcel) GovSky600 else Slate500,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Excel (.xlsx)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isExcel) GovSky600 else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Genuine Microsoft Excel Workbook with selected columns & sheets",
                                    fontSize = 9.5.sp,
                                    color = Slate600
                                )
                            }
                        }

                        val isPdf = selectedFormat == CoursesExportFormat.INFOGRAPHIC_PDF
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedFormat = CoursesExportFormat.INFOGRAPHIC_PDF },
                            color = if (isPdf) Color(0xFFFFF1F2) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (isPdf) Color(0xFFE11D48) else Color.Transparent
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (isPdf) Color(0xFFE11D48) else Slate500,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Infographic PDF",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPdf) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "High-res Printable Document with full course names & landscape layout",
                                    fontSize = 9.5.sp,
                                    color = Slate600
                                )
                            }
                        }
                    }

                    // Summary card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Export Details Preview / पूर्वावलोकन",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))

                            val coursesToExportCount = if (selectionMode == CourseSelectionMode.FILTERED_SELECTED) {
                                selectedCoursesSet.size
                            } else {
                                if (selectedCount == totalAvailable) totalAvailable else selectedCount
                            }

                            val summaryModeText = if (selectionMode == CourseSelectionMode.FILTERED_SELECTED) {
                                "• Mode: Filtered / Specific Selected Courses ($coursesToExportCount courses)."
                            } else {
                                "• Mode: Top $selectedCount courses ordered by: ${selectedCriteria.label}."
                            }

                            val columnsText = "• Columns in Order: " + activeColumnsInOrder.joinToString(", ") { it.title }
                            val totalEmpText = if (totalEmployees > 0) "• District Total Employees: $totalEmployees" else ""

                            val summaryText = "$summaryModeText\n$columnsText\n$totalEmpText\n• District Basti Header & Uttar Pradesh Police branding included."

                            Text(
                                text = summaryText,
                                fontSize = 10.sp,
                                color = Slate600,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    // Action buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("Cancel", color = Slate600, fontSize = 12.sp)
                        }

                        val coursesToExportCount = if (selectionMode == CourseSelectionMode.FILTERED_SELECTED) {
                            selectedCoursesSet.size
                        } else {
                            if (selectedCount == totalAvailable) totalAvailable else selectedCount
                        }

                        val isEnabled = if (selectionMode == CourseSelectionMode.FILTERED_SELECTED) selectedCoursesSet.isNotEmpty() else selectedCount > 0

                        Button(
                            onClick = {
                                val specificCoursesList: List<CourseStat>? = if (selectionMode == CourseSelectionMode.FILTERED_SELECTED) {
                                    sortedCourses.filter { selectedCoursesSet.contains(it.courseName) }
                                } else {
                                    null
                                }

                                onExport(
                                    selectedCount,
                                    selectedFormat,
                                    selectedCriteria,
                                    includeBreakdown,
                                    includeExams,
                                    separateExamSections,
                                    activeColumnsInOrder,
                                    specificCoursesList
                                )
                            },
                            enabled = isEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedFormat == CoursesExportFormat.EXCEL) GovSky600 else Color(0xFFE11D48)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .testTag("btn_confirm_export_courses")
                                .defaultMinSize(minHeight = 36.dp)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            val btnLabel = if (selectionMode == CourseSelectionMode.FILTERED_SELECTED) {
                                if (selectedFormat == CoursesExportFormat.EXCEL) "Export ($coursesToExportCount) .xlsx"
                                else "Export ($coursesToExportCount) PDF"
                            } else {
                                if (selectedFormat == CoursesExportFormat.EXCEL) "Export ($selectedCount) .xlsx"
                                else "Export ($selectedCount) PDF"
                            }
                            Text(
                                text = btnLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

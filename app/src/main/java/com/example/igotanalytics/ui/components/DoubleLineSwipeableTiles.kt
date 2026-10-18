package com.example.igotanalytics.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.igotanalytics.data.model.DashboardMetrics

@Composable
fun DoubleLineSwipeableTiles(
    metrics: DashboardMetrics,
    selectedStatus: String,
    onStatusSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Line 1: Officers & Verification & Duplicate Users
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "Total Officers",
                value = metrics.totalOfficers.toString(),
                subtitle = "District Basti",
                icon = Icons.Default.People,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                isSelected = selectedStatus == "ALL",
                testTag = "tile_total_officers",
                onClick = { onStatusSelected("ALL") }
            )

            MetricTile(
                title = "Verified",
                value = metrics.verifiedCount.toString(),
                subtitle = "iGOT Profile Verified",
                icon = Icons.Default.Verified,
                containerColor = Color(0xFFE8F5E9),
                contentColor = Color(0xFF1B5E20),
                isSelected = selectedStatus == "VERIFIED",
                testTag = "tile_verified_officers",
                onClick = { onStatusSelected("VERIFIED") }
            )

            MetricTile(
                title = "Not Verified",
                value = metrics.notVerifiedCount.toString(),
                subtitle = "Pending Verification",
                icon = Icons.Default.Error,
                containerColor = Color(0xFFFFF3E0),
                contentColor = Color(0xFFE65100),
                isSelected = selectedStatus == "NOT-VERIFIED",
                testTag = "tile_not_verified_officers",
                onClick = { onStatusSelected("NOT-VERIFIED") }
            )

            MetricTile(
                title = "Duplicate Users",
                value = metrics.duplicateUsersCount.toString(),
                subtitle = "Same PNO Accounts",
                icon = Icons.Default.ContentCopy,
                containerColor = Color(0xFFFFEBEE),
                contentColor = Color(0xFFC62828),
                isSelected = selectedStatus == "DUPLICATE",
                testTag = "tile_duplicate_users",
                onClick = { onStatusSelected("DUPLICATE") }
            )
        }

        // Line 2: Courses & Learning Hours & Passed Assessments
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "Total Enrolments",
                value = metrics.totalEnrolments.toString(),
                subtitle = "Courses Subscribed",
                icon = Icons.Default.School,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                testTag = "tile_total_enrolments",
                onClick = {}
            )

            MetricTile(
                title = "Courses Completed",
                value = metrics.totalCompletions.toString(),
                subtitle = "100% Progress",
                icon = Icons.Default.CheckCircle,
                containerColor = Color(0xFFE1F5FE),
                contentColor = Color(0xFF0277BD),
                testTag = "tile_total_completions",
                onClick = {}
            )

            MetricTile(
                title = "Learning Hours",
                value = String.format("%.1f", metrics.totalLearningHours),
                subtitle = "Hours Completed",
                icon = Icons.Default.Schedule,
                containerColor = Color(0xFFEDE7F6),
                contentColor = Color(0xFF4527A0),
                testTag = "tile_learning_hours",
                onClick = {}
            )

            MetricTile(
                title = "Assessments Passed",
                value = metrics.totalAssessmentsPassed.toString(),
                subtitle = "Tests Cleared",
                icon = Icons.Default.Assignment,
                containerColor = Color(0xFFF1F8E9),
                contentColor = Color(0xFF33691E),
                testTag = "tile_assessments_passed",
                onClick = {}
            )
        }
    }
}

@Composable
fun MetricTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .width(160.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(contentColor.copy(alpha = 0.12f))
                        .padding(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = contentColor,
                        modifier = Modifier.padding(1.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.7f),
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

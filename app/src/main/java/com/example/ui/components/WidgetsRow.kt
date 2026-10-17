package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CourseStat
import com.example.model.LearnerStat
import com.example.ui.theme.*

@Composable
fun SummaryWidgetsRow(
    courseStats: List<CourseStat>,
    topLearners: List<LearnerStat>,
    selectedCourses: Set<String> = emptySet(),
    onCourseClick: (String) -> Unit,
    onLearnerClick: (String) -> Unit,
    onExportCourses: () -> Unit = {},
    onExportTopLearners: () -> Unit = {},
    onHeadingClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Widget 1: Courses by Enrollment (Infinite Horizontal Scroll)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_top_courses"),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onHeadingClick)
                            .padding(vertical = 2.dp, horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Book,
                            contentDescription = "Courses",
                            tint = GovSky600,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Courses by Enrollment (${courseStats.size}) ▾",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable(onClick = onExportCourses).testTag("btn_export_courses")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = "Export Top Courses",
                                tint = GovSky700,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Export Top",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = GovSky700
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(courseStats) { stat ->
                        val isSelected = selectedCourses.contains(stat.courseName)
                        CourseStatCard(
                            stat = stat,
                            isSelected = isSelected,
                            onClick = { onCourseClick(stat.courseName) }
                        )
                    }
                }
            }
        }

        // Widget 2: Top Active Officers (Infinite Horizontal Scroll)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_top_learners"),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Trophy",
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Top Active Officers (${topLearners.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        color = Color(0xFFFEF3C7),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable(onClick = onExportTopLearners).testTag("btn_export_top_learners")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = "Export Top Officers",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Export Top",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(topLearners) { index, learner ->
                        LearnerAvatarChip(
                            rank = index + 1,
                            learner = learner,
                            onClick = { onLearnerClick(learner.key) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CourseStatCard(
    stat: CourseStat,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) GovSky600 else MaterialTheme.colorScheme.outline
    val borderWidth = if (isSelected) 2.dp else 1.dp
    val containerColor = if (isSelected) Color(0xFFF0F9FF) else MaterialTheme.colorScheme.surfaceVariant

    Surface(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("course_stat_card_${stat.courseName}"),
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(borderWidth, borderColor)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = stat.courseName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) GovSky700 else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    lineHeight = 15.sp,
                    modifier = Modifier.weight(1f)
                )

                if (isSelected) {
                    Surface(
                        color = GovSky600,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        Text(
                            text = "✓",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Multi-segment progress bar
            val total = stat.totalEnrolled.coerceAtLeast(1)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            ) {
                val compW = (stat.completed.toFloat() / total) * size.width
                val inProgW = (stat.inProgress.toFloat() / total) * size.width

                drawRect(color = Color(0xFFE2E8F0), size = size)
                if (compW > 0) {
                    drawRect(color = StatusCompleted, size = Size(compW, size.height))
                }
                if (inProgW > 0) {
                    drawRect(
                        color = StatusInProgress,
                        topLeft = Offset(compW, 0f),
                        size = Size(inProgW, size.height)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stat.totalEnrolled} Enrolled",
                    fontSize = 10.sp,
                    color = Slate500,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${stat.completionPct}% Done",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = StatusCompleted
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stat.hasAssessment) {
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "Exam: ${stat.passedCount}P (${stat.passRate}%)",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = GovSky700,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Completion Only",
                        fontSize = 8.5.sp,
                        color = Slate500
                    )
                }
            }
        }
    }
}

@Composable
fun LearnerAvatarChip(
    rank: Int = 1,
    learner: LearnerStat,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(135.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("top_learner_chip_${learner.key}"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(
            if (rank <= 3) 1.5.dp else 1.dp,
            when (rank) {
                1 -> Color(0xFFD97706)
                2 -> Color(0xFF94A3B8)
                3 -> Color(0xFFC2410C)
                else -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            when (rank) {
                                1 -> Color(0xFFFEF3C7)
                                2 -> Color(0xFFF1F5F9)
                                3 -> Color(0xFFFFEDD5)
                                else -> GovSky100
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = learner.name.take(2).uppercase(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (rank) {
                            1 -> Color(0xFFB45309)
                            2 -> Color(0xFF475569)
                            3 -> Color(0xFF9A3412)
                            else -> GovNavy900
                        }
                    )
                }

                // Rank badge badge overlay
                Surface(
                    color = when (rank) {
                        1 -> Color(0xFFD97706)
                        2 -> Color(0xFF64748B)
                        3 -> Color(0xFFC2410C)
                        else -> GovNavy700
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.BottomEnd)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (rank <= 3) when(rank) { 1 -> "1"; 2 -> "2"; else -> "3" } else "#$rank",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = learner.name,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )

            Text(
                text = if (learner.pno.isNotBlank()) "PNO: ${learner.pno}" else learner.designation,
                fontSize = 8.sp,
                color = Slate500,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(4.dp))

            Surface(
                color = StatusCompletedBg,
                shape = RoundedCornerShape(10.dp)
            ) {
                val badgeText = if (learner.passedCount > 0) {
                    "🏆 ${learner.completedCount} C • ${learner.passRate}% P"
                } else {
                    "🏆 ${learner.completedCount} Courses"
                }
                Text(
                    text = badgeText,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = StatusCompleted,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

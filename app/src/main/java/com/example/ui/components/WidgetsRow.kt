package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
    onCourseClick: (String) -> Unit,
    onLearnerClick: (String) -> Unit,
    onExportTopLearners: () -> Unit = {},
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Book,
                            contentDescription = "Courses",
                            tint = GovSky600,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Courses by Enrollment",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${courseStats.size} Courses (Scroll →)",
                        fontSize = 10.sp,
                        color = Slate400
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(courseStats) { stat ->
                        CourseStatCard(
                            stat = stat,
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
                            text = "Top Active Officers",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.clickable(onClick = onExportTopLearners).testTag("btn_export_top_learners")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileDownload,
                                    contentDescription = "Export Top Officers",
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Export Top",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309)
                                )
                            }
                        }

                        Text(
                            text = "${topLearners.size} Active (Scroll →)",
                            fontSize = 10.sp,
                            color = Slate400
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(topLearners) { learner ->
                        LearnerAvatarChip(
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
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("course_stat_card_${stat.courseName}"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = stat.courseName,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                lineHeight = 15.sp
            )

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
        }
    }
}

@Composable
fun LearnerAvatarChip(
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
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(GovSky100),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = learner.name.take(2).uppercase(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = GovNavy900
                )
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
                text = learner.designation,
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

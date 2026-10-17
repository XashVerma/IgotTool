package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.KpiMetrics

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState

data class TileInfo(
    val id: String,
    val title: String,
    val subLabel: String,
    val count: Int,
    val pct: Int,
    val icon: ImageVector,
    val gradientColors: List<Color>,
    val testTag: String
)

@Composable
fun KpiTilesGrid(
    metrics: KpiMetrics,
    activeTiles: Set<String>,
    onTileClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tiles = listOf(
        TileInfo(
            id = "Total Enrolled",
            title = "Total Enrolled",
            subLabel = "कुल नामांकन (Unique)",
            count = metrics.totalEnrolled,
            pct = 100,
            icon = Icons.Default.People,
            gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF2563EB)),
            testTag = "kpi_total_enrolled"
        ),
        TileInfo(
            id = "Completed",
            title = "Completed",
            subLabel = "पूर्ण किया",
            count = metrics.completed,
            pct = metrics.completedPct,
            icon = Icons.Default.CheckCircle,
            gradientColors = listOf(Color(0xFF059669), Color(0xFF10B981)),
            testTag = "kpi_completed"
        ),
        TileInfo(
            id = "In-Progress",
            title = "In-Progress",
            subLabel = "प्रगति में",
            count = metrics.inProgress,
            pct = metrics.inProgressPct,
            icon = Icons.Default.Schedule,
            gradientColors = listOf(Color(0xFF0284C7), Color(0xFF0EA5E9)),
            testTag = "kpi_in_progress"
        ),
        TileInfo(
            id = "Not Started",
            title = "Not Started",
            subLabel = "शुरू नहीं हुआ",
            count = metrics.notStarted,
            pct = metrics.notStartedPct,
            icon = Icons.Default.HourglassEmpty,
            gradientColors = listOf(Color(0xFFD97706), Color(0xFFF59E0B)),
            testTag = "kpi_not_started"
        ),
        TileInfo(
            id = "Not Enrolled",
            title = "Not Enrolled",
            subLabel = "कोर्स नहीं लिया",
            count = metrics.notEnrolled,
            pct = metrics.notEnrolledPct,
            icon = Icons.Default.PersonOff,
            gradientColors = listOf(Color(0xFFE11D48), Color(0xFFF43F5E)),
            testTag = "kpi_not_enrolled"
        ),
        TileInfo(
            id = "Duplicate",
            title = "Duplicate Users",
            subLabel = "डुप्लीकेट PNO/फ़ोन",
            count = metrics.duplicates,
            pct = metrics.duplicatesPct,
            icon = Icons.Default.ContentCopy,
            gradientColors = listOf(Color(0xFF7E22CE), Color(0xFF9333EA)),
            testTag = "kpi_duplicates"
        ),
        TileInfo(
            id = "Verified",
            title = "Verified",
            subLabel = "सत्यापित (VERIFIED)",
            count = metrics.verified,
            pct = metrics.verifiedPct,
            icon = Icons.Default.VerifiedUser,
            gradientColors = listOf(Color(0xFF0F766E), Color(0xFF14B8A6)),
            testTag = "kpi_verified"
        ),
        TileInfo(
            id = "Not-Verified",
            title = "Not-Verified",
            subLabel = "गैर-सत्यापित",
            count = metrics.notVerified,
            pct = metrics.notVerifiedPct,
            icon = Icons.Default.GppBad,
            gradientColors = listOf(Color(0xFF9F1239), Color(0xFFE11D48)),
            testTag = "kpi_not_verified"
        )
    )

    // 2 rows of 3 per page with horizontal page swipe
    val pages = tiles.chunked(6)
    val pagerState = rememberPagerState(pageCount = { pages.size })

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth(),
        pageSpacing = 8.dp
    ) { pageIndex ->
        val pageTiles = pages[pageIndex]
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val rows = pageTiles.chunked(3)
            for (r in 0 until 2) {
                val rowTiles = if (r < rows.size) rows[r] else emptyList()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (c in 0 until 3) {
                        if (c < rowTiles.size) {
                            val tile = rowTiles[c]
                            KpiTileCard(
                                tile = tile,
                                isActive = activeTiles.contains(tile.id),
                                onClick = { onTileClick(tile.id) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            // Empty slot placeholder reserved for future tiles
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KpiTileCard(
    tile: TileInfo,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderModifier = if (isActive) {
        Modifier.border(2.5.dp, Color.White, RoundedCornerShape(16.dp))
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .testTag(tile.testTag)
            .shadow(if (isActive) 8.dp else 3.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(tile.gradientColors))
            .then(borderModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        // Checkmark badge when active
        if (isActive) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .align(Alignment.TopEnd)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = Color(0xFF0F172A),
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tile.title,
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )

                if (!isActive) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = tile.title,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = tile.count.toString(),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tile.subLabel,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "${tile.pct}%",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

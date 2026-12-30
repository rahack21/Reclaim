package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.DayReportPoint
import com.example.ui.components.CategoryBadge
import com.example.ui.components.categoryAccentColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.StillnessUiState
import com.example.util.DateUtils

@Composable
fun ReportsScreen(
    uiState: StillnessUiState,
    onShareReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report = uiState.weeklyReport
    var selectedDayIndex by remember(report.days.size) {
        mutableIntStateOf((report.days.size - 1).coerceAtLeast(0))
    }
    val selectedDay = report.days.getOrNull(selectedDayIndex)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Weekly Report",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Last 7 days • Saved securely on device",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onShareReport,
                        modifier = Modifier.testTag("reports_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.cd_share_report),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Summary KPI Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportKpiCard(
                        title = "Total Screen",
                        value = DateUtils.formatDuration(report.totalScreenMinutes),
                        subtitle = "Avg ${DateUtils.formatDuration(report.averageDailyMinutes)}/day",
                        icon = Icons.Outlined.Timelapse,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "Focus Earned",
                        value = DateUtils.formatDuration(report.totalFocusMinutes),
                        subtitle = "${report.completedSessions} sessions",
                        icon = Icons.Outlined.SelfImprovement,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportKpiCard(
                        title = "Goal Days",
                        value = "${report.daysUnderGoal}/7",
                        subtitle = "Under ${DateUtils.formatDuration(report.goalMinutes)}",
                        icon = Icons.Outlined.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "Streak",
                        value = "${uiState.preferences.currentStreakDays}d",
                        subtitle = "Active habit",
                        icon = Icons.Outlined.BarChart,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-day stacked bar chart
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.26f))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "7-Day Usage vs Goal",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            selectedDay?.let { day ->
                                Text(
                                    text = "${day.dateLabel}: ${DateUtils.formatDuration(day.totalMinutes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))

                        WeeklyStackedChart(
                            days = report.days,
                            goalMinutes = report.goalMinutes,
                            selectedIndex = selectedDayIndex
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Tap targets for selecting day
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            report.days.forEachIndexed { index, point ->
                                val selected = index == selectedDayIndex
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedDayIndex = index }
                                        .padding(horizontal = 2.dp)
                                        .testTag("reports_day_chip_$index")
                                ) {
                                    Text(
                                        text = point.dayShort,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Legend
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ChartLegendItem("Social", categoryAccentColor(AppCategory.SOCIAL))
                            ChartLegendItem("Games", categoryAccentColor(AppCategory.GAMES))
                            ChartLegendItem("Other", categoryAccentColor(AppCategory.OTHER))
                        }
                    }
                }
            }

            // Category Breakdown
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Weekly Breakdown",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val total = report.totalScreenMinutes.coerceAtLeast(1)
                        CategoryBreakdownBar(AppCategory.SOCIAL, report.socialMinutes, total)
                        CategoryBreakdownBar(AppCategory.GAMES, report.gamesMinutes, total)
                        CategoryBreakdownBar(AppCategory.OTHER, report.otherMinutes, total)
                    }
                }
            }

            // Top Apps of the Week
            item {
                Text(
                    text = "Most Used This Week",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (report.topApps.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = "Enable Usage Access on the Home tab to populate real weekly app breakdowns.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(report.topApps, key = { it.packageName }) { app ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                CategoryBadge(category = app.category)
                            }
                            Text(
                                text = DateUtils.formatDuration(app.usedMinutes),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ReportKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyStackedChart(
    days: List<DayReportPoint>,
    goalMinutes: Int,
    selectedIndex: Int
) {
    val socialColor = categoryAccentColor(AppCategory.SOCIAL)
    val gamesColor = categoryAccentColor(AppCategory.GAMES)
    val otherColor = categoryAccentColor(AppCategory.OTHER)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val goalLineColor = MaterialTheme.colorScheme.outline

    val maxMinutes = maxOf(
        goalMinutes.coerceAtLeast(60),
        days.maxOfOrNull { it.totalMinutes } ?: 0
    ).toFloat()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
    ) {
        if (days.isEmpty()) return@Canvas
        val count = days.size
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.48f).coerceAtMost(28.dp.toPx())
        val topPad = 10.dp.toPx()
        val chartHeight = size.height - topPad

        // Dashed daily goal reference line
        val goalY = topPad + chartHeight * (1f - (goalMinutes / maxMinutes).coerceIn(0f, 1f))
        drawLine(
            color = goalLineColor.copy(alpha = 0.65f),
            start = Offset(0f, goalY),
            end = Offset(size.width, goalY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
        )

        days.forEachIndexed { index, point ->
            val centerX = slotWidth * index + slotWidth / 2f
            val left = centerX - barWidth / 2f
            val alpha = if (index == selectedIndex) 1f else 0.55f

            // Subtle track bar
            drawRoundRect(
                color = trackColor.copy(alpha = 0.45f),
                topLeft = Offset(left, topPad),
                size = Size(barWidth, chartHeight),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )

            var bottomY = topPad + chartHeight
            val segments = listOf(
                point.otherMinutes to otherColor,
                point.gamesMinutes to gamesColor,
                point.socialMinutes to socialColor
            )
            for ((mins, color) in segments) {
                if (mins <= 0) continue
                val segH = (mins / maxMinutes) * chartHeight
                drawRoundRect(
                    color = color.copy(alpha = alpha),
                    topLeft = Offset(left, (bottomY - segH).coerceAtLeast(topPad)),
                    size = Size(barWidth, segH.coerceAtLeast(3.dp.toPx())),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                bottomY -= segH
            }
        }
    }
}

@Composable
private fun ChartLegendItem(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(10.dp)) {
            drawCircle(color = color)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CategoryBreakdownBar(
    category: AppCategory,
    minutes: Int,
    totalMinutes: Int
) {
    val ratio = (minutes.toFloat() / totalMinutes.toFloat()).coerceIn(0f, 1f)
    val accent = categoryAccentColor(category)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = category.label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${DateUtils.formatDuration(minutes)} (${(ratio * 100).toInt()}%)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

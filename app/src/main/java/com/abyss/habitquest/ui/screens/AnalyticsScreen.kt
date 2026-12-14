package com.abyss.habitquest.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.data.analytics.PeriodBucket
import com.abyss.habitquest.data.analytics.StatsCalculator
import com.abyss.habitquest.ui.components.CoachSourceChip
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.components.MarkdownText
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.AIReportState
import com.abyss.habitquest.ui.viewmodel.HabitViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class AnalyticsPeriod(val label: String) { WEEKLY("Weekly"), MONTHLY("Monthly") }

private fun categoryEmoji(name: String) = when (name.lowercase()) {
    "coding" -> "💻"
    "learning" -> "📚"
    "fitness" -> "🏋️"
    "career" -> "💼"
    "reading" -> "📖"
    "personal" -> "✨"
    "study" -> "📝"
    "focus" -> "🎯"
    else -> "🌟"
}

@Composable
fun AnalyticsScreen(
    viewModel: HabitViewModel,
    modifier: Modifier = Modifier
) {
    val tasks by viewModel.tasks.collectAsState()
    val history by viewModel.completionHistory.collectAsState()
    val stats by viewModel.userStats.collectAsState()
    val aiReportState by viewModel.aiReport.collectAsState()

    var showReportDialog by remember { mutableStateOf(false) }
    var selectedPeriod by rememberSaveable { mutableStateOf(AnalyticsPeriod.WEEKLY) }

    val summary = remember(history, tasks, selectedPeriod) {
        when (selectedPeriod) {
            AnalyticsPeriod.WEEKLY -> StatsCalculator.weekly(history, tasks)
            AnalyticsPeriod.MONTHLY -> StatsCalculator.monthly(history, tasks)
        }
    }

    val periodTitle = remember(selectedPeriod) {
        val now = Date()
        when (selectedPeriod) {
            AnalyticsPeriod.WEEKLY -> {
                val start = Date(StatsCalculator.weekStart(now.time))
                val end = Calendar.getInstance().apply { time = start; add(Calendar.DAY_OF_YEAR, 6) }.time
                val f = SimpleDateFormat("MMM d", Locale.getDefault())
                "${f.format(start)} – ${f.format(end)}"
            }
            AnalyticsPeriod.MONTHLY -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(now)
        }
    }

    val mostPostponed = remember(tasks) {
        tasks.filter { it.postponedCount > 0 }
            .sortedByDescending { it.postponedCount }
            .take(3)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Analytics",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(PrimaryColor)
                        .clickable {
                            viewModel.fetchWeeklyReport()
                            showReportDialog = true
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "AI Coach Report",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                AnalyticsPeriod.entries.forEach { period ->
                    val isSelected = selectedPeriod == period
                    Column(
                        modifier = Modifier.clickable { selectedPeriod = period },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = period.label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else Color.Gray,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Box(
                            modifier = Modifier
                                .width(50.dp)
                                .height(3.dp)
                                .background(
                                    if (isSelected) PrimaryColor else Color.Transparent,
                                    shape = RoundedCornerShape(1.5.dp)
                                )
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(periodTitle, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 9.dp))
            }
        }

        // Chart
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = DarkSurface.copy(alpha = 0.5f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (selectedPeriod == AnalyticsPeriod.WEEKLY) "Daily completion rate" else "Completion rate by week",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.SemiBold
                    )
                    PercentageBarChart(buckets = summary.buckets)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        summary.buckets.forEach { bucket ->
                            Text(
                                text = bucket.label,
                                fontSize = 11.sp,
                                color = if (bucket.isFuture) Color.Gray.copy(alpha = 0.5f) else Color.Gray,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Stats grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.LocalFireDepartment,
                        label = "Best Streak",
                        value = StatsCalculator.dayCount(maxOf(stats?.bestStreak ?: 0, stats?.currentStreak ?: 0))
                    )
                    StatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Check,
                        label = "${selectedPeriod.label} Rate",
                        value = "${summary.ratePercent}%"
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.TaskAlt,
                        label = "Completed",
                        value = "${summary.completions}"
                    )
                    StatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Bolt,
                        label = "XP Earned",
                        value = "${summary.xpEarned}"
                    )
                }
            }
        }

        // Categories
        item {
            SectionHeader("Most Completed Categories", Icons.Default.AutoAwesome, SecondaryColor)
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = DarkSurface.copy(alpha = 0.5f)
            ) {
                val counts = summary.categoryCounts
                if (counts.isEmpty()) {
                    Text(
                        text = "No completed tasks in this period yet. Mark tasks as done to see stats here.",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    val total = counts.sumOf { it.second }.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        counts.forEach { (catName, count) ->
                            val share = count.toFloat() / total
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(text = categoryEmoji(catName), fontSize = 14.sp)
                                        Text(
                                            text = catName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Text(
                                        text = "$count · ${(share * 100).toInt()}%",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Gray
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .background(Color.White.copy(alpha = 0.05f), shape = RoundedCornerShape(4.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(share)
                                            .background(PrimaryColor, shape = RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Postponed
        item {
            SectionHeader("Most Postponed Tasks", Icons.Default.Warning, Color(0xFFFFB300))
        }

        if (mostPostponed.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DarkSurface.copy(alpha = 0.5f),
                    cornerRadius = 14.dp
                ) {
                    Text(
                        text = "No postponed tasks recorded. Nice discipline!",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        } else {
            items(mostPostponed.size) { index ->
                val task = mostPostponed[index]
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DarkSurface.copy(alpha = 0.5f),
                    cornerRadius = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = task.title,
                                fontSize = 14.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = null,
                                    tint = TertiaryColor,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "Postponed ${task.postponedCount}x",
                                    fontSize = 11.sp,
                                    color = TertiaryColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            task.postponementReason?.let {
                                Text("Last reason: $it", fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (task.postponedCount >= 3) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF2E1C24))
                                    .border(width = 0.5.dp, color = TertiaryColor, shape = RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Needs Attention",
                                    color = TertiaryColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = DarkSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Analytics, contentDescription = null, tint = SecondaryColor)
                    Text("AI Weekly Report", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    when (val state = aiReportState) {
                        is AIReportState.Loading, is AIReportState.Idle -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = SecondaryColor)
                                Text("AI Coach is compiling your analytics...", color = Color.LightGray, fontSize = 12.sp)
                            }
                        }
                        is AIReportState.Success -> {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CoachSourceChip(source = state.source, notice = state.notice, providerName = state.providerName)
                                MarkdownText(markdown = state.report)
                            }
                        }
                        is AIReportState.Error -> {
                            Text(text = state.message, color = TertiaryColor, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showReportDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor)
                ) {
                    Text("Great!")
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String, icon: ImageVector, tint: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun StatCard(modifier: Modifier, icon: ImageVector, label: String, value: String) {
    GlassCard(
        modifier = modifier,
        containerColor = DarkSurface.copy(alpha = 0.5f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(PrimaryColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = PrimaryColor, modifier = Modifier.size(16.dp))
            }
            Column {
                Text(text = label, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

/** Bar chart with one bar per bucket and its percentage drawn above it. */
@Composable
fun PercentageBarChart(buckets: List<PeriodBucket>, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
    ) {
        if (buckets.isEmpty()) return@Canvas
        val slotWidth = size.width / buckets.size
        val barWidth = slotWidth * 0.55f
        val labelSpace = 18.dp.toPx()
        val chartHeight = size.height - labelSpace
        val minBar = 3.dp.toPx()

        buckets.forEachIndexed { i, bucket ->
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val barHeight = if (bucket.isFuture) 0f else maxOf(chartHeight * bucket.percent / 100f, minBar)
            val y = size.height - barHeight

            // Track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.04f),
                topLeft = Offset(x, labelSpace),
                size = Size(barWidth, chartHeight),
                cornerRadius = CornerRadius(6.dp.toPx())
            )

            if (!bucket.isFuture) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(SecondaryColor, PrimaryColor),
                        startY = y,
                        endY = size.height
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )

                val label = textMeasurer.measure("${bucket.percent}%", labelStyle)
                drawText(
                    textLayoutResult = label,
                    topLeft = Offset(
                        x + (barWidth - label.size.width) / 2f,
                        (y - label.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                    )
                )
            }
        }
    }
}

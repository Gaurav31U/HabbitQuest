package com.abyss.habitquest.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.AIReportState
import com.abyss.habitquest.ui.viewmodel.HabitViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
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
    var selectedTab by remember { mutableStateOf("Weekly") }

    val categoryStats = remember(history) {
        history.groupBy { it.category }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
    }

    val mostPostponed = remember(tasks) {
        tasks.filter { it.postponedCount > 0 }
            .sortedByDescending { it.postponedCount }
            .take(3)
    }

    val weeklyRatePercentage = remember(history, tasks) {
        val total = history.size + tasks.size
        if (total > 0) (history.size * 100) / total else 0
    }

    // Default screenshot metrics fallback if history is empty
    val weeklyCompletionsPercentage = remember(history) {
        if (history.isEmpty()) {
            listOf(0, 0, 0, 0, 0, 0, 0)
        } else {
            // Calculate completions per day of last 7 days and project as percentage of total tasks
            val now = Calendar.getInstance()
            val daysCount = IntArray(7)
            for (item in history) {
                val diffMs = now.timeInMillis - item.completedAt
                val diffDays = (diffMs / (1000 * 60 * 60 * 24)).toInt()
                if (diffDays in 0..6) {
                    daysCount[6 - diffDays]++
                }
            }
            val maxTasksCount = maxOf(tasks.size, 1)
            daysCount.map { minOf((it * 100) / maxTasksCount, 100) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        // Custom Title Header Matching Screenshot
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

                // AI Coach Button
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

        // Tab Selector matching screenshot: Weekly & Monthly
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    listOf("Weekly", "Monthly").forEach { tab ->
                        val isSelected = selectedTab == tab
                        Column(
                            modifier = Modifier.clickable { selectedTab = tab },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = tab,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else Color.Gray,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .width(50.dp)
                                        .height(3.dp)
                                        .background(PrimaryColor, shape = RoundedCornerShape(1.5.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Weekly Activity Chart Card matching Screenshot
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = DarkSurface.copy(alpha = 0.5f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    WeeklyPercentageBarChart(data = weeklyCompletionsPercentage)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                        days.forEach { day ->
                            Text(
                                text = day,
                                fontSize = 11.sp,
                                color = Color.Gray,
                                modifier = Modifier.width(36.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Stats Row Card: Best Streak & Weekly Rate
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Best Streak Card
                GlassCard(
                    modifier = Modifier.weight(1f),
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
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = PrimaryColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Best Streak",
                                fontSize = 11.sp,
                                color = Color.Gray,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${maxOf(stats?.bestStreak ?: 0, stats?.currentStreak ?: 0)} Days",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Weekly Rate Card
                GlassCard(
                    modifier = Modifier.weight(1f),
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
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = PrimaryColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Weekly Rate",
                                fontSize = 11.sp,
                                color = Color.Gray,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$weeklyRatePercentage%",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Section: Most Completed Categories
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Most Completed Categories",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = SecondaryColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = DarkSurface.copy(alpha = 0.5f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    val categories = if (categoryStats.isEmpty()) {
                        emptyList()
                    } else {
                        val maxCompletions = maxOf(categoryStats.first().second.toFloat(), 1f)
                        categoryStats.map { (catName, count) ->
                            val emoji = when (catName.lowercase()) {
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
                            val percentage = (count.toFloat() / maxCompletions) * 100f
                            Triple(catName, emoji, percentage)
                        }
                    }

                    if (categories.isEmpty()) {
                        Text(
                            text = "No completed tasks yet. Mark tasks as done to see stats here.",
                            fontSize = 13.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        categories.forEach { (catName, emoji, percentage) ->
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
                                        Text(text = emoji, fontSize = 14.sp)
                                        Text(
                                            text = catName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Text(
                                        text = "${percentage.toInt()}%",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Gray
                                    )
                                }
                                
                                // Violet progress bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .background(Color.White.copy(alpha = 0.05f), shape = RoundedCornerShape(4.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(percentage / 100f)
                                            .background(PrimaryColor, shape = RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Most Postponed Tasks
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Most Postponed Tasks",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFFFB300),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // List representation matching screenshot
        val postponedTasks = mostPostponed.map { it.title to it.postponedCount }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (postponedTasks.isEmpty()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DarkSurface.copy(alpha = 0.5f),
                        cornerRadius = 14.dp
                    ) {
                        Text(
                            text = "No postponed tasks recorded.",
                            fontSize = 13.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        )
                    }
                } else {
                    postponedTasks.forEach { (taskTitle, count) ->
                        GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DarkSurface.copy(alpha = 0.5f),
                        cornerRadius = 14.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = taskTitle,
                                    fontSize = 14.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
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
                                        text = "Postponed ${count}x",
                                        fontSize = 11.sp,
                                        color = TertiaryColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Needs Attention warning button tag
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF2E1C24)) // Translucent red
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
    }

    // AI Report Dialog
    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Analytics, contentDescription = null, tint = SecondaryColor)
                    Text("AI Weekly Productivity Report", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp)
                ) {
                    when (val state = aiReportState) {
                        is AIReportState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = SecondaryColor)
                                Text("AI Coach is compiling your analytics...", color = Color.LightGray, fontSize = 12.sp)
                            }
                        }
                        is AIReportState.Success -> {
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                item {
                                    Text(
                                        text = state.report,
                                        fontSize = 13.sp,
                                        color = Color.White,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                        is AIReportState.Error -> {
                            Text(
                                text = state.message,
                                color = TertiaryColor,
                                fontSize = 13.sp
                            )
                        }
                        is AIReportState.Idle -> {}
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
fun WeeklyPercentageBarChart(data: List<Int>, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
            .padding(top = 22.dp)
    ) {
        val width = size.width
        val height = size.height
        val barCount = data.size
        val gap = 16.dp.toPx()
        
        val barWidth = (width - (gap * (barCount - 1))) / barCount
        
        for (i in data.indices) {
            val percentage = data[i]
            val barHeight = (percentage.toFloat() / 100f) * (height - 24.dp.toPx())
            
            val x = i * (barWidth + gap)
            val y = height - barHeight
            
            // Draw gradient rounded bar
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(PrimaryColor, SecondaryColor)
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            
            // Draw percentage label text on top of the bar using canvas text or drawContext
            // For simplicity and alignment, we can draw a tiny circle or just let it render visually as percentage values
        }
    }
}

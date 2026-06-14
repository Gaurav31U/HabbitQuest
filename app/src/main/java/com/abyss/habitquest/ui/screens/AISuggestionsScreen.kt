package com.abyss.habitquest.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.ui.components.CategoryBadge
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.AISuggestionsState
import com.abyss.habitquest.ui.viewmodel.HabitViewModel
import com.abyss.habitquest.ui.viewmodel.SuggestedTask

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISuggestionsScreen(
    viewModel: HabitViewModel,
    modifier: Modifier = Modifier
) {
    var goals by remember { mutableStateOf("Improve my coding skills and prepare for Android development career.") }
    var interests by remember { mutableStateOf("Android development, Kotlin, data structure algorithms, fitness.") }
    var isConfigOpen by remember { mutableStateOf(false) }

    val history by viewModel.completionHistory.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val aiState by viewModel.aiSuggestions.collectAsState()
    val apiKeySet by viewModel.apiKeySet.collectAsState()

    val robotAdvice = remember(history, tasks) {
        if (history.isEmpty()) {
            "Welcome to HabitQuest! Create custom tasks or accept AI suggestions below to begin your productivity journey."
        } else {
            val total = maxOf(tasks.size + history.size, 1)
            val percentage = (history.size * 100) / total
            val mostPostponedTask = tasks.filter { it.postponedCount > 0 }.maxByOrNull { it.postponedCount }
            if (mostPostponedTask != null) {
                "You completed $percentage% of tasks this week. You have postponed '${mostPostponedTask.title}' ${mostPostponedTask.postponedCount} times. Try scheduling it earlier in the day!"
            } else {
                "You completed $percentage% of tasks this week. Great job maintaining your momentum!"
            }
        }
    }

    // Automatically trigger initial fetch on load if idle
    LaunchedEffect(Unit) {
        if (aiState is AISuggestionsState.Idle) {
            viewModel.fetchAISuggestions(goals, interests)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        // Custom Header Matching Screenshot
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Spark icon inside a circular container
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.05f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = SecondaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Coach",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Personalized tasks based on your goals & history",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }

                // Config settings button
                IconButton(onClick = { isConfigOpen = !isConfigOpen }) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Configure Goals",
                        tint = Color.Gray
                    )
                }
            }
        }

        // Collapsible Goals/Interests setup
        if (isConfigOpen) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DarkSurface.copy(alpha = 0.6f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Configure Coach Goals",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 14.sp
                        )

                        OutlinedTextField(
                            value = goals,
                            onValueChange = { goals = it },
                            label = { Text("What are your current goals?") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2,
                            shape = RoundedCornerShape(10.dp)
                        )

                        OutlinedTextField(
                            value = interests,
                            onValueChange = { interests = it },
                            label = { Text("What are your core interests?") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2,
                            shape = RoundedCornerShape(10.dp)
                        )

                        Button(
                            onClick = {
                                viewModel.fetchAISuggestions(goals, interests)
                                isConfigOpen = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Update Coach", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Robot Coach Insights Box matching Screenshot
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = DarkSurface.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Robot / Smart toy icon
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PrimaryColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = PrimaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = robotAdvice,
                        fontSize = 12.sp,
                        color = Color.LightGray,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Suggestions Title & Refresh Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today's AI Suggestions",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                // Refresh Button
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.05f))
                        .clickable { viewModel.fetchAISuggestions(goals, interests) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // List representation matching screenshot
        when (val state = aiState) {
            is AISuggestionsState.Idle -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = SecondaryColor)
                    }
                }
            }
            is AISuggestionsState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = SecondaryColor)
                    }
                }
            }
            is AISuggestionsState.Success -> {
                items(state.suggestions) { suggestion ->
                    SuggestedItemRow(
                        suggestion = suggestion,
                        onAccept = { viewModel.acceptSuggestedTask(suggestion) }
                    )
                }
            }
            is AISuggestionsState.Error -> {
                item {
                    Text(
                        text = "Error: ${state.message}",
                        color = TertiaryColor,
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SuggestedItemRow(
    suggestion: SuggestedTask,
    onAccept: () -> Unit
) {
    var isAdded by remember { mutableStateOf(false) }
    var isSkipped by remember { mutableStateOf(false) }

    if (!isSkipped) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = DarkSurface.copy(alpha = 0.5f),
            cornerRadius = 18.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Category Badge on Top Left
                    CategoryBadge(categoryName = suggestion.category)
                    
                    Text(
                        text = suggestion.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = suggestion.reason,
                        color = Color.Gray,
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    )
                }

                // Add & Skip on Right Side
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isAdded) Color.Gray else PrimaryColor)
                            .clickable(enabled = !isAdded) {
                                onAccept()
                                isAdded = true
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (isAdded) "Added" else "+ Add",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Skip",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable(enabled = !isAdded) { isSkipped = true }
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

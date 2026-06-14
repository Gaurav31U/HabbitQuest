package com.abyss.habitquest.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.components.XPProgress
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.HabitViewModel

data class Badge(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val iconColor: Color,
    val isUnlocked: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamificationScreen(
    viewModel: HabitViewModel,
    modifier: Modifier = Modifier
) {
    val stats by viewModel.userStats.collectAsState()
    val history by viewModel.completionHistory.collectAsState()
    val apiKeySet by viewModel.apiKeySet.collectAsState()

    var editingApiKey by remember { mutableStateOf(false) }
    var apiKeyText by remember { mutableStateOf("") }

    val totalCompleted = history.size
    val streak = stats?.currentStreak ?: 0
    val level = stats?.level ?: 1
    val codingCompleted = history.count { it.category.equals("coding", true) }
    val fitnessCompleted = history.count { it.category.equals("fitness", true) }

    // Badges definitions
    val badges = remember(totalCompleted, streak, level, codingCompleted, fitnessCompleted) {
        listOf(
            Badge(
                "first_quest",
                "First Step",
                "Complete your first Quest.",
                Icons.Default.Star,
                SecondaryColor,
                totalCompleted >= 1
            ),
            Badge(
                "streak_3",
                "Quest Fire",
                "Maintain a 3-day streak.",
                Icons.Default.LocalFireDepartment,
                TertiaryColor,
                streak >= 3
            ),
            Badge(
                "weekly_7",
                "Quest Warrior",
                "Complete 7 quests in total.",
                Icons.Default.MilitaryTech,
                PrimaryColor,
                totalCompleted >= 7
            ),
            Badge(
                "coding_5",
                "Coding Guru",
                "Complete 5 coding tasks.",
                Icons.Default.Terminal,
                Color(0xFF00FFCC),
                codingCompleted >= 5
            ),
            Badge(
                "fitness_5",
                "Fit Champ",
                "Complete 5 fitness tasks.",
                Icons.Default.EmojiEvents,
                Color(0xFFFFB300),
                fitnessCompleted >= 5
            ),
            Badge(
                "elite_5",
                "Elite Legend",
                "Reach Level 5.",
                Icons.Default.WorkspacePremium,
                Color(0xFFE040FB),
                level >= 5
            )
        )
    }

    LazyColumnWithGrid(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        level = level,
        xp = stats?.xp ?: 0,
        badges = badges,
        apiKeySet = apiKeySet,
        editingApiKey = editingApiKey,
        apiKeyText = apiKeyText,
        onEditApiKeyChange = { editingApiKey = it },
        onApiKeyTextChange = { apiKeyText = it },
        onSaveApiKey = {
            viewModel.saveApiKey(apiKeyText)
            editingApiKey = false
            apiKeyText = ""
        },
        onClearApiKey = {
            viewModel.clearApiKey()
        },
        viewModel = viewModel
    )
}

@Composable
fun LazyColumnWithGrid(
    modifier: Modifier = Modifier,
    level: Int,
    xp: Int,
    badges: List<Badge>,
    apiKeySet: Boolean,
    editingApiKey: Boolean,
    apiKeyText: String,
    onEditApiKeyChange: (Boolean) -> Unit,
    onApiKeyTextChange: (String) -> Unit,
    onSaveApiKey: () -> Unit,
    onClearApiKey: () -> Unit,
    viewModel: HabitViewModel
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Achievements & Settings",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        // Level Summary Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = SecondaryColor
                    )
                    Text(
                        text = "Hero Progression",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
                
                XPProgress(level = level, currentXp = xp)
            }
        }

        // Achievements Grid Section
        Text(
            text = "Earned Badges",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        // Custom Grid inside Column using chunks
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val chunks = badges.chunked(2)
            chunks.forEach { chunk ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chunk.forEach { badge ->
                        Box(modifier = Modifier.weight(1f)) {
                            BadgeItem(badge = badge)
                        }
                    }
                    if (chunk.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Settings / OpenAI API Card
        Text(
            text = "Settings",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = PrimaryColor
                    )
                    Text(
                        text = "OpenAI API Configuration",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }

                if (editingApiKey) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = apiKeyText,
                            onValueChange = onApiKeyTextChange,
                            label = { Text("OpenAI API Key") },
                            placeholder = { Text("sk-proj-...") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onSaveApiKey,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor)
                            ) {
                                Text("Save Key")
                            }
                            TextButton(
                                onClick = { onEditApiKeyChange(false) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel", color = Color.Gray)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (apiKeySet) "Status: Active Key Linked" else "Status: Simulation Mode",
                                fontSize = 13.sp,
                                color = if (apiKeySet) Color.Green else Color.LightGray,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (apiKeySet) "Your API key is stored safely locally." else "Using offline templates for recommendations.",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onApiKeyTextChange(viewModel.getApiKey())
                                    onEditApiKeyChange(true)
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor)
                            ) {
                                Text(if (apiKeySet) "Edit" else "Set Key", fontSize = 12.sp)
                            }

                            if (apiKeySet) {
                                TextButton(onClick = onClearApiKey) {
                                    Text("Clear", color = TertiaryColor, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BadgeItem(badge: Badge) {
    val opacity = if (badge.isUnlocked) 1f else 0.35f
    
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badge.iconColor.copy(alpha = if (badge.isUnlocked) 0.2f else 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badge.icon,
                    contentDescription = null,
                    tint = badge.iconColor.copy(alpha = opacity),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = badge.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = opacity),
                textAlign = TextAlign.Center
            )
            Text(
                text = badge.description,
                fontSize = 9.sp,
                color = Color.Gray.copy(alpha = opacity),
                textAlign = TextAlign.Center,
                lineHeight = 12.sp,
                maxLines = 2
            )
        }
    }
}

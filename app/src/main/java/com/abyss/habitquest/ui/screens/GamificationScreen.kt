package com.abyss.habitquest.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.components.XPProgress
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.HabitViewModel
import com.abyss.habitquest.R
import com.abyss.habitquest.data.analytics.StatsCalculator
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource

data class Badge(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val iconColor: Color,
    val progress: Int,
    val target: Int
) {
    val isUnlocked: Boolean get() = progress >= target
}

@Composable
fun GamificationScreen(
    viewModel: HabitViewModel,
    modifier: Modifier = Modifier
) {
    val stats by viewModel.userStats.collectAsState()
    val history by viewModel.completionHistory.collectAsState()
    var editingName by remember { mutableStateOf(false) }
    var nameText by remember { mutableStateOf("") }

    val totalCompleted = history.size
    val bestStreak = maxOf(stats?.bestStreak ?: 0, stats?.currentStreak ?: 0)
    val level = stats?.level ?: 1
    val xp = stats?.xp ?: 0
    fun countFor(category: String) = history.count { it.category.equals(category, true) }

    val badges = remember(history, bestStreak, level) {
        listOf(
            Badge("first_quest", "First Step", "Complete your first quest.", Icons.Default.Star, SecondaryColor, totalCompleted, 1),
            Badge("streak_3", "Quest Fire", "Reach a 3-day streak.", Icons.Default.LocalFireDepartment, TertiaryColor, bestStreak, 3),
            Badge("streak_7", "Unstoppable", "Reach a 7-day streak.", Icons.Default.Whatshot, Color(0xFFFF6D00), bestStreak, 7),
            Badge("total_10", "Quest Warrior", "Complete 10 quests in total.", Icons.Default.MilitaryTech, PrimaryColor, totalCompleted, 10),
            Badge("coding_5", "Coding Guru", "Complete 5 coding quests.", Icons.Default.Terminal, Color(0xFF00FFCC), countFor("Coding"), 5),
            Badge("fitness_5", "Fit Champ", "Complete 5 fitness quests.", Icons.Default.FitnessCenter, Color(0xFFFFB300), countFor("Fitness"), 5),
            Badge("reading_5", "Bookworm", "Complete 5 reading quests.", Icons.Default.MenuBook, Color(0xFF32CD32), countFor("Reading"), 5),
            Badge("total_50", "Habit Master", "Complete 50 quests in total.", Icons.Default.EmojiEvents, Color(0xFFFFD700), totalCompleted, 50),
            Badge("level_5", "Elite Legend", "Reach level 5.", Icons.Default.WorkspacePremium, Color(0xFFE040FB), level, 5),
            Badge("level_10", "Mythic Hero", "Reach level 10.", Icons.Default.AutoAwesome, SecondaryColor, level, 10)
        )
    }
    val unlockedCount = badges.count { it.isUnlocked }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Profile",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        // Hero card: name + level
        GlassCard(modifier = Modifier.fillMaxWidth(), containerColor = DarkSurface.copy(alpha = 0.6f)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(PrimaryColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stats?.userName?.firstOrNull()?.uppercase() ?: "?",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    if (editingName) {
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it.take(30) },
                            singleLine = true,
                            label = { Text("Your name") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        IconButton(
                            onClick = {
                                viewModel.updateUserName(nameText)
                                editingName = false
                            },
                            enabled = nameText.isNotBlank()
                        ) { Icon(Icons.Default.Check, contentDescription = "Save name", tint = SecondaryColor) }
                    } else {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stats?.userName?.takeIf { it.isNotBlank() } ?: "Explorer",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "$totalCompleted quests completed · $unlockedCount/${badges.size} badges",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                        IconButton(onClick = {
                            nameText = stats?.userName.orEmpty()
                            editingName = true
                        }) { Icon(Icons.Default.Edit, contentDescription = "Edit name", tint = Color.Gray) }
                    }
                }
                XPProgress(level = level, currentXp = xp)
            }
        }

        // Quick stats
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniStat(Modifier.weight(1f), "Current", "${stats?.currentStreak ?: 0}🔥")
            MiniStat(Modifier.weight(1f), "Best", StatsCalculator.dayCount(bestStreak))
            MiniStat(Modifier.weight(1f), "Total XP", "$xp")
        }

        Text(
            text = "Badges",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            badges.chunked(2).forEach { chunk ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chunk.forEach { badge ->
                        Box(modifier = Modifier.weight(1f)) { BadgeItem(badge = badge) }
                    }
                    if (chunk.size == 1) Box(modifier = Modifier.weight(1f))
                }
            }
        }

        AiProviderSettings(viewModel = viewModel)

        PrivacyPolicyRow()

        Spacer(Modifier.height(8.dp))
    }
}

/** Link to the public privacy policy (required by Google Play). */
@Composable
private fun PrivacyPolicyRow() {
    val uriHandler = LocalUriHandler.current
    val url = stringResource(R.string.privacy_policy_url)
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { uriHandler.openUri(url) },
        containerColor = DarkSurface.copy(alpha = 0.5f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = SecondaryColor)
            Column(modifier = Modifier.weight(1f)) {
                Text("Privacy policy", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    "Your data stays on this device. See how Habit Quest handles it.",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
            Icon(Icons.Default.OpenInNew, contentDescription = "Open privacy policy", tint = Color.Gray, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun MiniStat(modifier: Modifier, label: String, value: String) {
    GlassCard(modifier = modifier, containerColor = DarkSurface.copy(alpha = 0.5f), contentPadding = PaddingValues(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
            Text(label, fontSize = 11.sp, color = Color.Gray)
        }
    }
}

@Composable
fun BadgeItem(badge: Badge) {
    val opacity = if (badge.isUnlocked) 1f else 0.4f

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(128.dp)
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
                    imageVector = if (badge.isUnlocked) badge.icon else Icons.Default.Lock,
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
            if (!badge.isUnlocked) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (badge.progress.toFloat() / badge.target).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = badge.iconColor,
                    trackColor = Color.White.copy(alpha = 0.08f)
                )
                Text(
                    text = "${minOf(badge.progress, badge.target)}/${badge.target}",
                    fontSize = 9.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

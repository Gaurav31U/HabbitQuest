package com.abyss.habitquest.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.data.model.Category
import com.abyss.habitquest.data.model.Priority
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.HabitViewModel
import java.util.Calendar
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.saveable.rememberSaveable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCreationScreen(
    viewModel: HabitViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    taskId: Long? = null
) {
    val context = LocalContext.current
    val isEditing = taskId != null
    var title by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(Category.CODING) }
    var selectedPriority by rememberSaveable { mutableStateOf(Priority.MEDIUM) }
    var hour by rememberSaveable { mutableIntStateOf(8) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var notes by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(!isEditing) }

    // In edit mode, prefill the form once from the stored task.
    LaunchedEffect(taskId) {
        if (taskId != null && !loaded) {
            val task = viewModel.getTaskFlow(taskId).filterNotNull().first()
            title = task.title
            selectedCategory = Category.entries.firstOrNull { it.displayName.equals(task.category, true) } ?: Category.PERSONAL
            selectedPriority = Priority.entries.firstOrNull { it.displayName.equals(task.priority, true) } ?: Priority.MEDIUM
            hour = task.reminderHour
            minute = task.reminderMinute
            notes = task.notes.orEmpty()
            loaded = true
        }
    }

    val showTimePicker = {
        TimePickerDialog(
            context,
            { _, sHour, sMinute ->
                hour = sHour
                minute = sMinute
            },
            hour,
            minute,
            android.text.format.DateFormat.is24HourFormat(context)
        ).show()
    }

    val formattedTime = remember(hour, minute) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US).format(cal.time)
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Custom Header Matching Screenshot
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            // Circular Back Button on Left
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.05f))
                    .clickable { onBackClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isEditing) "Edit Task" else "Create New Task",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                // Purple Gradient Underline
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(3.dp)
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(PrimaryColor, TertiaryColor)
                            ),
                            shape = RoundedCornerShape(1.5.dp)
                        )
                )
            }
        }

        // Main Inputs Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = DarkSurface.copy(alpha = 0.6f)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                // Task Title
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Task Title",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("e.g., Solve a LeetCode problem", color = Color.Gray) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.03f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                            focusedBorderColor = PrimaryColor.copy(alpha = 0.5f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                // Category Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Category",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Category.values().forEach { category ->
                            val isSelected = selectedCategory == category
                            val emoji = when (category) {
                                Category.CODING -> "💻"
                                Category.LEARNING -> "📚"
                                Category.FITNESS -> "🏋️"
                                Category.CAREER -> "💼"
                                Category.READING -> "📖"
                                Category.PERSONAL -> "✨"
                                Category.STUDY -> "📝"
                                Category.FOCUS -> "🎯"
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (isSelected) PrimaryColor else Color.White.copy(alpha = 0.05f)
                                    )
                                    .clickable { selectedCategory = category }
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) PrimaryColor.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(text = emoji, fontSize = 14.sp)
                                    Text(
                                        text = category.displayName,
                                        color = if (isSelected) Color.White else Color.LightGray,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Priority Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Priority",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Priority.values().forEach { priority ->
                            val isSelected = selectedPriority == priority
                            
                            val (bg, border, textCol) = when (priority) {
                                Priority.LOW -> Triple(
                                    Color(0xFF0F252C), // Dark teal
                                    Color(0xFF00F0FF),
                                    Color(0xFF00F0FF)
                                )
                                Priority.MEDIUM -> Triple(
                                    Color(0xFF24221C), // Dark yellow
                                    Color(0xFFFFB300),
                                    Color(0xFFFFB300)
                                )
                                Priority.HIGH -> Triple(
                                    Color(0xFF2E1C24), // Dark red
                                    Color(0xFFFF007F),
                                    Color(0xFFFF007F)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) bg else Color.White.copy(alpha = 0.03f))
                                    .border(
                                        width = 1.2.dp,
                                        color = if (isSelected) border else Color.White.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedPriority = priority }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = priority.displayName,
                                    color = if (isSelected) textCol else Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                // Reminder Time Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Reminder Time",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.03f))
                            .border(width = 1.dp, color = Color.White.copy(alpha = 0.08f), shape = RoundedCornerShape(14.dp))
                            .clickable { showTimePicker() }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Clock Icon
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.05f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Time Display Button
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = formattedTime,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Notes (Optional)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Notes (Optional)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = { Text("Add any extra details...", color = Color.Gray) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.03f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                            focusedBorderColor = PrimaryColor.copy(alpha = 0.5f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 4
                    )
                }
            }
        }

        // Action Create Button
        Button(
            onClick = {
                if (title.isNotBlank()) {
                    if (taskId != null) {
                        viewModel.updateTask(
                            taskId = taskId,
                            title = title,
                            category = selectedCategory,
                            priority = selectedPriority,
                            hour = hour,
                            minute = minute,
                            notes = notes
                        )
                    } else {
                        viewModel.createTask(
                            title = title,
                            category = selectedCategory,
                            priority = selectedPriority,
                            hour = hour,
                            minute = minute,
                            notes = notes
                        )
                    }
                    onBackClick()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryColor,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            enabled = title.isNotBlank() && loaded
        ) {
            Text(
                text = if (isEditing) "Save Changes" else "Accept Quest",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }
    }
}

package com.abyss.habitquest.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.data.QuotesProvider
import com.abyss.habitquest.data.local.TaskEntity
import com.abyss.habitquest.ui.components.AppLogoWithName
import com.abyss.habitquest.ui.components.CoachSourceChip
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.components.MarkdownText
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.HabitViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: HabitViewModel,
    onCreateTaskClick: () -> Unit,
    onEditTaskClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val tasks by viewModel.tasks.collectAsState()
    val stats by viewModel.userStats.collectAsState()
    val postponeAdvice by viewModel.postponeAdvice.collectAsState()

    var selectedTaskForPostpone by remember { mutableStateOf<TaskEntity?>(null) }
    var showPostponeDialog by remember { mutableStateOf(false) }
    var taskPendingDelete by remember { mutableStateOf<TaskEntity?>(null) }

    val now = Calendar.getInstance()
    val dayOfYear = now.get(Calendar.DAY_OF_YEAR)
    val quote = remember(dayOfYear) { QuotesProvider.quotes[dayOfYear % QuotesProvider.quotes.size] }
    val greeting = when (now.get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        in 17..21 -> "Good Evening"
        else -> "Hello"
    }

    val completedCount = tasks.count { it.isCompleted }
    val totalCount = tasks.size
    val remainingCount = totalCount - completedCount
    val completionPercentage = if (totalCount > 0) (completedCount * 100) / totalCount else 0
    val streak = stats?.currentStreak ?: 0
    val streakMessage = when {
        totalCount == 0 -> "Add your first quest to start a streak."
        remainingCount == 0 -> "All quests done today. Streak secured! 🔥"
        streak == 0 -> "Complete one quest today to start your streak."
        completedCount == 0 -> "Complete a quest today to keep your streak alive!"
        else -> "Keep the momentum alive with one more win today!"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Persistent header: Add lives here instead of floating over the list's Options controls.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppLogoWithName(height = 26.dp, fontSize = 17.sp)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(PrimaryColor, TertiaryColor)))
                    .clickable(role = Role.Button) { onCreateTaskClick() }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text("Add quest", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {

            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "$greeting, ${stats?.userName?.takeIf { it.isNotBlank() } ?: "Explorer"} 👋",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = when {
                            totalCount == 0 -> "Let's set up today's goals."
                            remainingCount == 0 -> "Every quest is done. Great work today!"
                            else -> "$remainingCount quest${if (remainingCount == 1) "" else "s"} left. Let's crush today's goals."
                        },
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
            }

            // Cards Row: Progress Circle and Streak
            item {
                // Large text: stack the cards full-width instead of breaking words in half.
                val largeText = LocalDensity.current.fontScale > 1.3f
                // Progress Card: the count leads, the ring carries the only percentage.
                val progressSummary = if (totalCount == 0) "Today's progress: no quests yet"
                else "Today's progress: $completedCount of $totalCount quest${if (totalCount == 1) "" else "s"} done, $completionPercentage percent"
                val progressCard: @Composable (Modifier) -> Unit = { cardModifier ->
                    GlassCard(
                        modifier = cardModifier
                            .heightIn(min = 130.dp)
                            .clearAndSetSemantics { contentDescription = progressSummary },
                        containerColor = DarkSurface.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "TODAY'S\nPROGRESS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Gray,
                                    lineHeight = 14.sp
                                )
                                if (totalCount == 0) {
                                    Text("No quests yet", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White, lineHeight = 22.sp)
                                    Text("Add your first one", fontSize = 12.sp, color = Color.LightGray, lineHeight = 16.sp)
                                } else {
                                    Text(
                                        text = "$completedCount of $totalCount",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        lineHeight = 26.sp
                                    )
                                    Text("done", fontSize = 12.sp, color = Color.LightGray, lineHeight = 16.sp)
                                }
                            }

                            // Circular Ring Progress Bar
                            Box(
                                modifier = Modifier.size(60.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.05f),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = 7.dp.toPx())
                                    )
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            colors = listOf(PrimaryColor, SecondaryColor, PrimaryColor)
                                        ),
                                        startAngle = -90f,
                                        sweepAngle = (completionPercentage.toFloat() / 100f) * 360f,
                                        useCenter = false,
                                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                                Text(
                                    text = "$completionPercentage%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                val streakCard: @Composable (Modifier) -> Unit = { cardModifier ->
                    GlassCard(
                        modifier = cardModifier.heightIn(min = 130.dp),
                        containerColor = DarkSurface.copy(alpha = 0.5f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color(0xFFFFB300), // Flame gold color
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "$streak-Day\nStreak",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    lineHeight = 16.sp
                                )
                            }
                            
                            Text(
                                text = streakMessage,
                                fontSize = 10.sp,
                                color = Color.Gray,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }

                if (largeText) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        progressCard(Modifier.fillMaxWidth())
                        streakCard(Modifier.fillMaxWidth())
                    }
                } else {
                    // Cards grow together to the taller one's height.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        progressCard(Modifier.weight(1.4f).fillMaxHeight())
                        streakCard(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }

            // Quotes Card with underline gradient
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DarkSurface.copy(alpha = 0.5f),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column {
                        Box(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "\"${quote.first}\"\n— ${quote.second}",
                                fontSize = 13.sp,
                                color = Color.LightGray,
                                fontWeight = FontWeight.Normal,
                                lineHeight = 18.sp
                            )
                        }
                        // Bottom Underline Gradient
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(PrimaryColor, TertiaryColor)
                                    )
                                )
                        )
                    }
                }
            }

            // AI Coach Pop-Up Advice
            postponeAdvice?.let { advice ->
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        borderWidth = 1.5.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                        imageVector = Icons.Default.Psychology,
                                        contentDescription = null,
                                        tint = SecondaryColor
                                    )
                                    Column {
                                        Text(
                                            text = "AI Coach Tips",
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "For \"${advice.taskTitle}\"",
                                            color = Color.Gray,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Advice",
                                    tint = Color.Gray,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { viewModel.clearPostponeAdvice() }
                                )
                            }
                            MarkdownText(markdown = advice.advice, fontSize = 12.sp)
                            CoachSourceChip(source = advice.source, providerName = advice.providerName)
                        }
                    }
                }
            }

            // Tasks List
            if (tasks.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inbox,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No quests scheduled for today.",
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = onCreateTaskClick,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor)
                        ) {
                            Text("Create Task")
                        }
                    }
                }
            } else {
                items(tasks, key = { it.id }) { task ->
                    TaskRowDesign(
                        task = task,
                        onCompleteClick = { viewModel.toggleTaskCompletion(task) },
                        onPostponeClick = {
                            selectedTaskForPostpone = task
                            showPostponeDialog = true
                        },
                        onEditClick = { onEditTaskClick(task.id) },
                        onDeleteClick = { taskPendingDelete = task }
                    )
                }
            }
        }
    }

    // Do Later Reschedule Popup Modal
    if (showPostponeDialog && selectedTaskForPostpone != null) {
        RescheduleTaskDialog(
            task = selectedTaskForPostpone!!,
            onDismiss = {
                showPostponeDialog = false
                selectedTaskForPostpone = null
            },
            onPostpone = { minutes, reason ->
                viewModel.postponeTask(selectedTaskForPostpone!!.id, minutes, reason)
                showPostponeDialog = false
                selectedTaskForPostpone = null
            }
        )
    }

    taskPendingDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { taskPendingDelete = null },
            title = { Text("Delete quest?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "\"${task.title}\" and its reminder will be removed. Your earned XP and history are kept.",
                    color = Color.LightGray,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteTask(task)
                    taskPendingDelete = null
                }) { Text("Delete", color = TertiaryColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { taskPendingDelete = null }) { Text("Cancel", color = Color.Gray) }
            },
            containerColor = DarkSurface
        )
    }
}

@Composable
fun TaskRowDesign(
    task: TaskEntity,
    onCompleteClick: () -> Unit,
    onPostponeClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    // Saveable + LazyColumn item key = task id, so the expanded title survives scrolling away.
    var titleExpanded by rememberSaveable { mutableStateOf(false) }
    var titleOverflows by remember { mutableStateOf(false) }
    // Phones: Postpone moves into Options so the title keeps its width.
    val compact = LocalConfiguration.current.screenWidthDp < 600

    // Resolve emoji representation matching categories
    val categoryIcon = when (task.category.lowercase()) {
        "coding" -> Icons.Default.Laptop
        "learning" -> Icons.Default.School
        "fitness" -> Icons.Default.FitnessCenter
        "career" -> Icons.Default.Work
        "reading" -> Icons.Default.MenuBook
        "study" -> Icons.Default.Book
        "focus" -> Icons.Default.CenterFocusStrong
        else -> Icons.Default.Star
    }

    val formattedTime = remember(task.reminderHour, task.reminderMinute) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, task.reminderHour)
            set(Calendar.MINUTE, task.reminderMinute)
        }
        java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US).format(cal.time)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        containerColor = DarkSurface.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Category Icon Frame on Left
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (task.isCompleted) 0.4f else 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Title, Priority and Time
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = task.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (task.isCompleted) Color.Gray else Color.White,
                    maxLines = if (titleExpanded) Int.MAX_VALUE else 2,
                    lineHeight = 19.sp,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    onTextLayout = { if (!titleExpanded) titleOverflows = it.hasVisualOverflow },
                    // Tapping a long title only expands it; it never toggles completion.
                    modifier = if (titleOverflows || titleExpanded) {
                        Modifier.clickable(onClickLabel = if (titleExpanded) "Collapse name" else "Show full name") {
                            titleExpanded = !titleExpanded
                        }
                    } else Modifier
                )

                // Not FlowRow: its experimental API differs between the compile (1.7) and runtime (1.9)
                // Compose versions and crashes. Large text stacks the badges so neither is clipped.
                val badges: @Composable () -> Unit = {
                    // Priority Pill
                    val (bg, border, textCol) = when (task.priority.lowercase()) {
                        "low" -> Triple(Color(0xFF0F252C), Color(0xFF00F0FF), Color(0xFF00F0FF))
                        "medium" -> Triple(Color(0xFF24221C), Color(0xFFFFB300), Color(0xFFFFB300))
                        "high" -> Triple(Color(0xFF2E1C24), Color(0xFFFF007F), Color(0xFFFF007F))
                        else -> Triple(Color.Transparent, Color.Gray, Color.Gray)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .border(width = 0.5.dp, color = border, shape = RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = task.priority,
                            fontSize = 10.sp,
                            color = textCol,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Time Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        // Never split "09:30" from "AM".
                        Text(
                            text = formattedTime,
                            fontSize = 10.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (LocalDensity.current.fontScale > 1.3f) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { badges() }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) { badges() }
                }

                // Streak and notes share one line under the badges.
                val notes = task.notes?.takeIf { it.isNotBlank() }
                if (task.streakCount > 0 || notes != null) {
                    Text(
                        text = buildAnnotatedString {
                            if (task.streakCount > 0) {
                                withStyle(SpanStyle(color = Color(0xFFFFB300), fontWeight = FontWeight.Bold)) {
                                    append("🔥 ${task.streakCount}-day streak")
                                }
                                if (notes != null) append("  ·  ")
                            }
                            if (notes != null) append(notes)
                        },
                        fontSize = 11.sp,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Actions - Postpone (wide screens only), completion checkbox and options menu
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!task.isCompleted && !compact) {
                    IconButton(onClick = onPostponeClick) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = "Postpone ${task.title}",
                            tint = Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // One semantic owner for completion: 48 dp target, 24 dp visual, checkbox role + quest name.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .toggleable(
                            value = task.isCompleted,
                            role = Role.Checkbox,
                            onValueChange = { onCompleteClick() }
                        )
                        .semantics { contentDescription = task.title },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (task.isCompleted) PrimaryColor else Color.Transparent)
                            .border(
                                width = 2.dp,
                                color = if (task.isCompleted) PrimaryColor else Color.Gray,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (task.isCompleted) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { isMenuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Options for ${task.title}",
                            tint = Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = isMenuExpanded,
                        onDismissRequest = { isMenuExpanded = false }
                    ) {
                        if (!task.isCompleted && compact) {
                            DropdownMenuItem(
                                text = { Text("Postpone") },
                                onClick = {
                                    onPostponeClick()
                                    isMenuExpanded = false
                                },
                                leadingIcon = { Icon(Icons.Default.Alarm, contentDescription = null) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Edit Quest") },
                            onClick = {
                                onEditClick()
                                isMenuExpanded = false
                            },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Quest", color = TertiaryColor) },
                            onClick = {
                                onDeleteClick()
                                isMenuExpanded = false
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = TertiaryColor) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RescheduleTaskDialog(
    task: TaskEntity,
    onDismiss: () -> Unit,
    onPostpone: (minutes: Int, reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val quickReasons = listOf("Too tired", "Too busy", "Not motivated", "Too hard")
    val effectiveReason = reason.trim().ifEmpty { "No reason given" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Drag handle simulator
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Reschedule Task",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "When should we remind you again?",
                    fontSize = 13.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Why? Feeds the AI coach so its advice fits the situation.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("What's getting in the way?", color = Color.LightGray, fontSize = 12.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickReasons.forEach { option ->
                            val selected = reason == option
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) PrimaryColor else Color.White.copy(alpha = 0.05f))
                                    .clickable { reason = if (selected) "" else option }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(option, color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        placeholder = { Text("Optional reason", color = Color.Gray, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, color = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryColor,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                        )
                    )
                }

                // Duration selection 2x2 grid
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RescheduleOptionButton(
                            modifier = Modifier.weight(1f),
                            emoji = "⏱️",
                            label = "15 Minutes",
                            onClick = { onPostpone(15, effectiveReason) }
                        )
                        RescheduleOptionButton(
                            modifier = Modifier.weight(1f),
                            emoji = "⏱️",
                            label = "30 Minutes",
                            onClick = { onPostpone(30, effectiveReason) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RescheduleOptionButton(
                            modifier = Modifier.weight(1f),
                            emoji = "⏰",
                            label = "1 Hour",
                            onClick = { onPostpone(60, effectiveReason) }
                        )
                        RescheduleOptionButton(
                            modifier = Modifier.weight(1f),
                            emoji = "📅",
                            label = "Tomorrow",
                            onClick = { onPostpone(HabitViewModel.TOMORROW_MINUTES, effectiveReason) }
                        )
                    }
                }

                // Highlight footer "Postponed X times"
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2C2216)) // Brown translucent warning bg
                        .border(width = 0.5.dp, color = Color(0xFFFFB300).copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp))
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Postponed ${task.postponedCount} times",
                        color = Color(0xFFFFB300),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel", color = Color.Gray, textAlign = TextAlign.Center)
            }
        },
        containerColor = DarkSurface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun RescheduleOptionButton(
    modifier: Modifier = Modifier,
    emoji: String,
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(width = 1.dp, color = Color.White.copy(alpha = 0.08f), shape = RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = emoji, fontSize = 14.sp)
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

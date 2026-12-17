package com.abyss.habitquest

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.abyss.habitquest.ui.components.AppLogo
import com.abyss.habitquest.ui.screens.AISuggestionsScreen
import com.abyss.habitquest.ui.screens.AnalyticsScreen
import com.abyss.habitquest.ui.screens.DashboardScreen
import com.abyss.habitquest.ui.screens.GamificationScreen
import com.abyss.habitquest.ui.screens.TaskCreationScreen
import com.abyss.habitquest.ui.theme.DarkBackground
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.HabitQuestTheme
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.viewmodel.HabitViewModel
import dagger.hilt.android.AndroidEntryPoint

private object Routes {
    const val DASHBOARD = "dashboard"
    const val AI_COACH = "ai_suggestions"
    const val ANALYTICS = "analytics"
    const val PROFILE = "gamification"
    const val ADD_TASK = "add_task"
    const val EDIT_TASK = "edit_task/{taskId}"
    fun editTask(id: Long) = "edit_task/$id"
}

// label is the short visible text (fits 4 tabs at 360 dp with 200% text); name is what TalkBack reads.
private data class TabItem(val route: String, val label: String, val name: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem(Routes.DASHBOARD, "Home", "Dashboard", Icons.Default.Home),
    TabItem(Routes.AI_COACH, "Coach", "AI Coach", Icons.Default.AutoAwesome),
    TabItem(Routes.ANALYTICS, "Stats", "Analytics", Icons.Default.BarChart),
    // "Profile" needs ~90 dp per tab at 200% text; 360 dp phones give 76 dp.
    TabItem(Routes.PROFILE, "Me", "Profile", Icons.Default.Person)
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Reminders simply won't show if denied; the app still works. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so always use light status/navigation bar icons,
        // even when the phone itself is in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        checkNotificationPermission()

        setContent {
            HabitQuestTheme {
                val navController = rememberNavController()
                val viewModel: HabitViewModel = hiltViewModel()
                val userStats by viewModel.userStats.collectAsState()
                val statsLoaded by viewModel.statsLoaded.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                // A new day may have started while the app was in the background.
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshDay()
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(Unit) {
                    viewModel.events.collect { snackbarHostState.showSnackbar(it) }
                }

                if (statsLoaded && userStats?.userName.isNullOrBlank()) {
                    WelcomeDialog(onSubmit = viewModel::updateUserName)
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = DarkBackground,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = { BottomBar(navController) }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(DarkBackground, Color(0xFF0F0A1A))
                                )
                            )
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.DASHBOARD
                        ) {
                            composable(Routes.DASHBOARD) {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    onCreateTaskClick = { navController.navigate(Routes.ADD_TASK) },
                                    onEditTaskClick = { id -> navController.navigate(Routes.editTask(id)) }
                                )
                            }
                            composable(Routes.ADD_TASK) {
                                TaskCreationScreen(
                                    viewModel = viewModel,
                                    onBackClick = { navController.popBackStack() }
                                )
                            }
                            composable(
                                Routes.EDIT_TASK,
                                arguments = listOf(navArgument("taskId") { type = NavType.LongType })
                            ) { entry ->
                                TaskCreationScreen(
                                    viewModel = viewModel,
                                    taskId = entry.arguments?.getLong("taskId"),
                                    onBackClick = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.AI_COACH) { AISuggestionsScreen(viewModel = viewModel) }
                            composable(Routes.ANALYTICS) { AnalyticsScreen(viewModel = viewModel) }
                            composable(Routes.PROFILE) { GamificationScreen(viewModel = viewModel) }
                        }
                    }
                }
            }
        }
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun BottomBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    if (tabs.none { it.route == currentRoute }) return

    NavigationBar(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp)),
        containerColor = DarkSurface.copy(alpha = 0.85f),
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0)
    ) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = {
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                // Short text on screen, full name for TalkBack, announced once.
                label = {
                    Text(
                        tab.label,
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = tab.name }
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = SecondaryColor,
                    selectedTextColor = SecondaryColor,
                    indicatorColor = PrimaryColor.copy(alpha = 0.15f),
                    unselectedIconColor = Color.Gray,
                    unselectedTextColor = Color.Gray
                )
            )
        }
    }
}

@Composable
private fun WelcomeDialog(onSubmit: (String) -> Unit) {
    var nameInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { /* A name is required to personalise the app. */ },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(PrimaryColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    AppLogo(height = 48.dp)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Welcome to HabitQuest!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Enter your name to customize your productivity journey.",
                    fontSize = 13.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(30) },
                    label = { Text("Your Name") },
                    placeholder = { Text("Alex") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryColor,
                        unfocusedBorderColor = Color.Gray,
                        focusedLabelColor = PrimaryColor,
                        unfocusedLabelColor = Color.Gray,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (nameInput.isNotBlank()) onSubmit(nameInput.trim()) },
                enabled = nameInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryColor,
                    disabledContainerColor = Color.Gray.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Text("Get Started", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = DarkSurface.copy(alpha = 0.95f),
        tonalElevation = 0.dp
    )
}

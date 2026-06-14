package com.abyss.habitquest

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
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

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Handle notification permission result if needed
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkNotificationPermission()

        setContent {
            HabitQuestTheme {
                val navController = rememberNavController()
                val viewModel: HabitViewModel = hiltViewModel()
                val userStats by viewModel.userStats.collectAsState()

                var showNameDialog by remember { mutableStateOf(false) }

                LaunchedEffect(userStats) {
                    if (userStats != null) {
                        showNameDialog = userStats?.userName.isNullOrEmpty()
                    } else {
                        kotlinx.coroutines.delay(300)
                        if (viewModel.userStats.value == null) {
                            showNameDialog = true
                        }
                    }
                }

                if (showNameDialog) {
                    var nameInput by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { /* Force name entry, do not dismiss on click outside */ },
                        title = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryColor.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = PrimaryColor,
                                        modifier = Modifier.size(32.dp)
                                    )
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
                                    onValueChange = { nameInput = it },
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
                                onClick = {
                                    if (nameInput.isNotBlank()) {
                                        viewModel.updateUserName(nameInput.trim())
                                        showNameDialog = false
                                    }
                                },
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

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStackEntry?.destination?.route
                        
                        // Only show bottom navigation on main tabs
                        if (currentRoute != "add_task") {
                            NavigationBar(
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Color.Transparent),
                                containerColor = DarkSurface.copy(alpha = 0.85f),
                                tonalElevation = 0.dp
                            ) {
                                NavigationBarItem(
                                    selected = currentRoute == "dashboard",
                                    onClick = {
                                        navController.navigate("dashboard") {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(Icons.Default.Home, contentDescription = "Dashboard") },
                                    label = { Text("Dashboard") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SecondaryColor,
                                        selectedTextColor = SecondaryColor,
                                        indicatorColor = PrimaryColor.copy(alpha = 0.15f),
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray
                                    )
                                )

                                NavigationBarItem(
                                    selected = currentRoute == "ai_suggestions",
                                    onClick = {
                                        navController.navigate("ai_suggestions") {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(Icons.Default.FormatListBulleted, contentDescription = "Tasks") },
                                    label = { Text("Tasks") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SecondaryColor,
                                        selectedTextColor = SecondaryColor,
                                        indicatorColor = PrimaryColor.copy(alpha = 0.15f),
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray
                                    )
                                )

                                NavigationBarItem(
                                    selected = currentRoute == "analytics",
                                    onClick = {
                                        navController.navigate("analytics") {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(Icons.Default.BarChart, contentDescription = "Analytics") },
                                    label = { Text("Analytics") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SecondaryColor,
                                        selectedTextColor = SecondaryColor,
                                        indicatorColor = PrimaryColor.copy(alpha = 0.15f),
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray
                                    )
                                )

                                NavigationBarItem(
                                    selected = currentRoute == "gamification",
                                    onClick = {
                                        navController.navigate("gamification") {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                                    label = { Text("Profile") },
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
                            startDestination = "dashboard"
                        ) {
                            composable("dashboard") {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    onCreateTaskClick = { navController.navigate("add_task") }
                                )
                            }
                            composable("add_task") {
                                TaskCreationScreen(
                                    viewModel = viewModel,
                                    onBackClick = { navController.popBackStack() }
                                )
                            }
                            composable("ai_suggestions") {
                                AISuggestionsScreen(
                                    viewModel = viewModel
                                )
                            }
                            composable("analytics") {
                                AnalyticsScreen(
                                    viewModel = viewModel
                                )
                            }
                            composable("gamification") {
                                GamificationScreen(
                                    viewModel = viewModel
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionStatus = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permissionStatus != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
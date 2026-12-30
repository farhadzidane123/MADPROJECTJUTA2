package com.dailyplannerum.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dailyplannerum.core.DailyPlanFacts
import com.dailyplannerum.notifications.LocalAlertScheduler
import com.dailyplannerum.notifications.LocalUserSnapshotStore
import com.dailyplannerum.ui.admin.AdminScreen
import com.dailyplannerum.ui.alerts.DailyPlanScreen
import com.dailyplannerum.ui.alerts.NotificationSettingsScreen
import com.dailyplannerum.ui.auth.AuthScreen
import com.dailyplannerum.ui.auth.AuthViewModel
import com.dailyplannerum.ui.commute.CommutePlannerScreen
import com.dailyplannerum.ui.heat.HeatGuideScreen
import com.dailyplannerum.ui.profile.PreferencesScreen
import com.dailyplannerum.ui.profile.PreferencesViewModel
import com.dailyplannerum.ui.routing.RouteMapScreen
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.TextSecondary
import com.dailyplannerum.ui.timetable.TimetableScreen
import com.dailyplannerum.ui.timetable.TimetableViewModel

enum class AppDestination(
    val route: String,
    val label: String,
    val showInBottomBar: Boolean
) {
    TODAY(route = "today", label = "Today", showInBottomBar = true),
    TIMETABLE(route = "timetable", label = "Timetable", showInBottomBar = true),
    ROUTES(route = "routes", label = "Routes", showInBottomBar = true),
    PROFILE(route = "profile", label = "Profile", showInBottomBar = true),
    NOTIFICATION_SETTINGS(route = "notification_settings", label = "Alerts", showInBottomBar = false),
    ADMIN(route = "admin", label = "Admin", showInBottomBar = false),
    COMMUTE(route = "commute", label = "Commute", showInBottomBar = false)
}

/**
 * Root navigation container sharing M1 state ([TimetableViewModel], [PreferencesViewModel])
 * across Today (AI Plan + Heat Guide), Timetable, Routes, and Profile (Account + Preferences).
 */
@Composable
fun DailyPlannerApp(
    modifier: Modifier = Modifier,
    notificationTarget: String? = null,
    onNotificationTargetConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val snapshotStore = remember(context) { LocalUserSnapshotStore(context) }
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val timetableViewModel: TimetableViewModel = viewModel()
    val preferencesViewModel: PreferencesViewModel = viewModel()

    val timetableState by timetableViewModel.uiState.collectAsState()
    val preferencesState by preferencesViewModel.uiState.collectAsState()
    var latestPlanFacts by remember { mutableStateOf<DailyPlanFacts?>(null) }
    var todaySubTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(timetableState.entries) {
        snapshotStore.saveClasses(timetableState.entries)
    }

    LaunchedEffect(preferencesState.preferences) {
        snapshotStore.savePreferences(preferencesState.preferences)
    }

    LaunchedEffect(notificationTarget) {
        when (notificationTarget) {
            LocalAlertScheduler.TARGET_TODAY_PLAN -> {
                todaySubTab = 0
                navController.navigate(AppDestination.TODAY.route) { launchSingleTop = true }
                onNotificationTargetConsumed()
            }
            LocalAlertScheduler.TARGET_TODAY_HEAT -> {
                todaySubTab = 1
                navController.navigate(AppDestination.TODAY.route) { launchSingleTop = true }
                onNotificationTargetConsumed()
            }
            LocalAlertScheduler.TARGET_ROUTES -> {
                navController.navigate(AppDestination.ROUTES.route) { launchSingleTop = true }
                onNotificationTargetConsumed()
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomDestinations = AppDestination.entries.filter { it.showInBottomBar }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = NavyBg,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavyBg)
            ) {
                HorizontalDivider(color = CardBorder.copy(alpha = 0.6f), thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bottomDestinations.forEach { destination ->
                        val selected = when (destination) {
                            AppDestination.TODAY ->
                                currentRoute == AppDestination.TODAY.route ||
                                    currentRoute == AppDestination.NOTIFICATION_SETTINGS.route
                            AppDestination.ROUTES ->
                                currentRoute == AppDestination.ROUTES.route ||
                                    currentRoute == AppDestination.COMMUTE.route
                            AppDestination.PROFILE ->
                                currentRoute == AppDestination.PROFILE.route ||
                                    currentRoute == AppDestination.ADMIN.route
                            else -> currentRoute == destination.route
                        }
                        val itemColor = if (selected) CyanFocus else TextSecondary

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Top cyan indicator bar
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(if (selected) CyanFocus else Color.Transparent)
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CompositionLocalProvider(LocalContentColor provides itemColor) {
                                    NavTabIcon(destination = destination)
                                }
                                Text(
                                    text = destination.label,
                                    color = itemColor,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.PROFILE.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppDestination.TODAY.route) {
                Column(modifier = Modifier.fillMaxSize()) {
                    SegmentedTabBar(
                        tabs = listOf("AI Plan", "Heat Guide"),
                        selectedIndex = todaySubTab,
                        onSelect = { todaySubTab = it }
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (todaySubTab == 0) {
                            DailyPlanScreen(
                                classes = timetableState.entries,
                                heatSensitivity = preferencesState.preferences.heatSensitivity,
                                onOpenAlertSettings = { facts ->
                                    latestPlanFacts = facts
                                    navController.navigate(AppDestination.NOTIFICATION_SETTINGS.route) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        } else {
                            HeatGuideScreen(
                                classes = timetableState.entries,
                                heatSensitivity = preferencesState.preferences.heatSensitivity
                            )
                        }
                    }
                }
            }

            composable(AppDestination.TIMETABLE.route) {
                TimetableScreen(
                    viewModel = timetableViewModel
                )
            }

            composable(AppDestination.ROUTES.route) {
                RouteMapScreen(
                    preferences = preferencesState.preferences,
                    onOpenCommutePlanner = {
                        navController.navigate(AppDestination.COMMUTE.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(AppDestination.COMMUTE.route) {
                CommutePlannerScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppDestination.NOTIFICATION_SETTINGS.route) {
                NotificationSettingsScreen(
                    currentFacts = latestPlanFacts,
                    userPreferences = preferencesState.preferences,
                    onBackToPlan = { navController.popBackStack() }
                )
            }

            composable(AppDestination.PROFILE.route) {
                var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
                Column(modifier = Modifier.fillMaxSize()) {
                    SegmentedTabBar(
                        tabs = listOf("Account", "Preferences"),
                        selectedIndex = selectedSubTab,
                        onSelect = { selectedSubTab = it }
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (selectedSubTab == 0) {
                            AuthScreen(
                                viewModel = authViewModel,
                                onAuthenticated = { uid ->
                                    timetableViewModel.setUserId(uid)
                                    navController.navigate(AppDestination.TIMETABLE.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        } else {
                            PreferencesScreen(
                                viewModel = preferencesViewModel,
                                onOpenAdmin = {
                                    navController.navigate(AppDestination.ADMIN.route) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }
                }
            }

            composable(AppDestination.ADMIN.route) {
                AdminScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun SegmentedTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = NavyBg,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) CyanFocus.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) CyanFocus else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(destination: AppDestination) {
    val color = LocalContentColor.current
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx())
        when (destination) {
            AppDestination.TODAY,
            AppDestination.NOTIFICATION_SETTINGS -> {
                drawCircle(
                    color = color,
                    radius = size.minDimension * 0.26f,
                    style = stroke
                )
                val rayStart = size.minDimension * 0.36f
                val rayEnd = size.minDimension * 0.48f
                val cx = size.width / 2f
                val cy = size.height / 2f
                listOf(
                    Offset(0f, -1f),
                    Offset(0f, 1f),
                    Offset(-1f, 0f),
                    Offset(1f, 0f)
                ).forEach { dir ->
                    drawLine(
                        color = color,
                        start = Offset(cx + dir.x * rayStart, cy + dir.y * rayStart),
                        end = Offset(cx + dir.x * rayEnd, cy + dir.y * rayEnd),
                        strokeWidth = stroke.width
                    )
                }
            }
            AppDestination.TIMETABLE -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(size.width * 0.1f, size.height * 0.15f),
                    size = Size(size.width * 0.8f, size.height * 0.75f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = stroke
                )
                drawLine(
                    color = color,
                    start = Offset(size.width * 0.1f, size.height * 0.4f),
                    end = Offset(size.width * 0.9f, size.height * 0.4f),
                    strokeWidth = stroke.width
                )
            }
            AppDestination.ROUTES,
            AppDestination.COMMUTE -> {
                val start = Offset(size.width * 0.2f, size.height * 0.8f)
                val end = Offset(size.width * 0.8f, size.height * 0.2f)
                drawLine(color, start, end, strokeWidth = stroke.width)
                drawCircle(color, radius = 2.dp.toPx(), center = start)
                drawCircle(color, radius = 2.dp.toPx(), center = end)
            }
            AppDestination.PROFILE,
            AppDestination.ADMIN -> {
                drawCircle(
                    color = color,
                    radius = size.minDimension * 0.22f,
                    center = Offset(size.width * 0.5f, size.height * 0.32f),
                    style = stroke
                )
                drawArc(
                    color = color,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.15f, size.height * 0.52f),
                    size = Size(size.width * 0.7f, size.height * 0.55f),
                    style = stroke
                )
            }
        }
    }
}

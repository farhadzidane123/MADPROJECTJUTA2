
package com.dailyplannerum.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

import com.dailyplannerum.ui.auth.AuthScreen
import com.dailyplannerum.ui.auth.AuthViewModel
import com.dailyplannerum.ui.heat.HeatGuideScreen
import com.dailyplannerum.ui.profile.PreferencesScreen
import com.dailyplannerum.ui.profile.PreferencesViewModel
import com.dailyplannerum.ui.timetable.TimetableScreen
import com.dailyplannerum.ui.timetable.TimetableViewModel

enum class AppDestination(
    val route: String,
    val label: String,
    val showInBottomBar: Boolean
) {
    AUTH(route = "auth", label = "Account", showInBottomBar = true),
    TIMETABLE(route = "timetable", label = "Timetable", showInBottomBar = true),
    HEAT_GUIDE(route = "heat_guide", label = "Heat Guide", showInBottomBar = true),
    PREFERENCES(route = "preferences", label = "Preferences", showInBottomBar = true)
}

/**
 * Root navigation container sharing M1 state
 * directly into Module 3's HeatGuideScreen.
 */
@Composable
fun DailyPlannerApp(
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    val authViewModel: AuthViewModel = viewModel()
    val timetableViewModel: TimetableViewModel = viewModel()
    val preferencesViewModel: PreferencesViewModel = viewModel()

    val timetableState by timetableViewModel.uiState.collectAsState()
    val preferencesState by preferencesViewModel.uiState.collectAsState()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomDestinations = AppDestination.entries.filter {
        it.showInBottomBar
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                bottomDestinations.forEach { destination ->
                    val selected = currentRoute == destination.route

                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(
                                    navController.graph.findStartDestination().id
                                ) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            NavTabIcon(destination = destination)
                        },
                        label = {
                            Text(destination.label)
                        }
                    )
                }
            }
        }
    ) { innerPadding ->

        NavHost(
            navController = navController,
            startDestination = AppDestination.AUTH.route,
            modifier = Modifier.padding(innerPadding)
        ) {

            composable(AppDestination.AUTH.route) {
                AuthScreen(
                    viewModel = authViewModel,
                    onAuthenticated = { uid ->

                        // Pass authenticated user ID to timetable ViewModel
                        timetableViewModel.setUserId(uid)

                        navController.navigate(
                            AppDestination.TIMETABLE.route
                        ) {
                            popUpTo(
                                navController.graph.findStartDestination().id
                            ) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(AppDestination.TIMETABLE.route) {
                TimetableScreen(
                    viewModel = timetableViewModel
                )
            }

            composable(AppDestination.HEAT_GUIDE.route) {
                HeatGuideScreen(
                    classes = timetableState.entries,
                    heatSensitivity = preferencesState.preferences.heatSensitivity
                )
            }

            composable(AppDestination.PREFERENCES.route) {
                PreferencesScreen(
                    viewModel = preferencesViewModel
                )
            }
        }
    }
}

@Composable
private fun NavTabIcon(destination: AppDestination) {
    val color = LocalContentColor.current

    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = Stroke(width = 2.dp.toPx())

        when (destination) {

            AppDestination.AUTH -> {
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

            AppDestination.HEAT_GUIDE -> {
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
                        start = Offset(
                            cx + dir.x * rayStart,
                            cy + dir.y * rayStart
                        ),
                        end = Offset(
                            cx + dir.x * rayEnd,
                            cy + dir.y * rayEnd
                        ),
                        strokeWidth = stroke.width
                    )
                }
            }

            AppDestination.PREFERENCES -> {
                val ys = listOf(0.25f, 0.5f, 0.75f)
                val knobXs = listOf(0.35f, 0.68f, 0.45f)

                ys.forEachIndexed { index, yRatio ->
                    val y = size.height * yRatio

                    drawLine(
                        color = color,
                        start = Offset(size.width * 0.12f, y),
                        end = Offset(size.width * 0.88f, y),
                        strokeWidth = stroke.width
                    )

                    drawCircle(
                        color = color,
                        radius = 2.5.dp.toPx(),
                        center = Offset(size.width * knobXs[index], y)
                    )
                }
            }
        }
    }
}
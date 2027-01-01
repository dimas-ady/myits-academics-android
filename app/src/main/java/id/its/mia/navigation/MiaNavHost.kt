package id.its.mia.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.its.mia.feature.attendance.AttendanceListScreen
import id.its.mia.feature.attendance.ClassDetailScreen
import id.its.mia.feature.auth.SsoLoginScreen
import id.its.mia.feature.home.HomeScreen
import id.its.mia.feature.profile.BiodataScreen
import id.its.mia.feature.profile.CutiHistoryScreen
import id.its.mia.feature.profile.ProfileScreen
import id.its.mia.feature.profile.SettingsScreen
import id.its.mia.feature.transcript.TranscriptScreen

@Composable
fun MiaNavHost(
    startDestination: StartDestination,
    onLoginSuccess: () -> Unit,
    isDarkTheme: Boolean = false,
    onToggleDarkTheme: () -> Unit = {},
    pendingRoute: String? = null,
    onPendingRouteConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = MiaTopLevelDestinations.any { it.route == currentRoute }

    val startRoute = when (startDestination) {
        StartDestination.MAIN -> MiaRoutes.HOME
        StartDestination.LOGIN -> MiaRoutes.LOGIN
    }

    LaunchedEffect(pendingRoute, startDestination) {
        if (
            startDestination == StartDestination.MAIN &&
            !pendingRoute.isNullOrBlank() &&
            MiaTopLevelDestinations.any { it.route == pendingRoute }
        ) {
            navController.navigate(pendingRoute) {
                popUpTo(MiaRoutes.HOME) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onPendingRouteConsumed()
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                ) {
                    MiaTopLevelDestinations.forEach { dest ->
                        val isSelected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(MiaRoutes.HOME) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) dest.selectedIcon else dest.icon,
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(MiaRoutes.LOGIN) {
                SsoLoginScreen(
                    onLoginSuccess = {
                        onLoginSuccess()
                        navController.navigate(MiaRoutes.HOME) {
                            popUpTo(MiaRoutes.LOGIN) { inclusive = true }
                        }
                    },
                )
            }
            composable(MiaRoutes.HOME) {
                HomeScreen(
                    onClassClick = { idKelas ->
                        navController.navigate(MiaRoutes.classDetail(idKelas))
                    },
                    onReloginClick = {
                        navController.navigate(MiaRoutes.LOGIN)
                    },
                    isDarkTheme = isDarkTheme,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
            composable(MiaRoutes.TRANSCRIPT) {
                TranscriptScreen(
                    onReloginClick = {
                        navController.navigate(MiaRoutes.LOGIN)
                    },
                )
            }
            composable(MiaRoutes.ATTENDANCE) {
                AttendanceListScreen(
                    onClassClick = { idKelas ->
                        navController.navigate(MiaRoutes.classDetail(idKelas))
                    },
                    onReloginClick = {
                        navController.navigate(MiaRoutes.LOGIN)
                    },
                )
            }
            composable(
                route = MiaRoutes.CLASS_DETAIL,
                arguments = listOf(navArgument("idKelas") { type = NavType.StringType }),
            ) { entry ->
                val idKelas = entry.arguments?.getString("idKelas").orEmpty()
                ClassDetailScreen(
                    idKelas = idKelas,
                    onBackClick = { navController.popBackStack() },
                )
            }
            composable(MiaRoutes.PROFILE) {
                ProfileScreen(
                    onBiodataClick = { navController.navigate(MiaRoutes.BIODATA) },
                    onCutiClick = { navController.navigate(MiaRoutes.CUTI) },
                    onSettingsClick = { navController.navigate(MiaRoutes.SETTINGS) },
                    isDarkTheme = isDarkTheme,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
            composable(MiaRoutes.BIODATA) {
                BiodataScreen(onBackClick = { navController.popBackStack() })
            }
            composable(MiaRoutes.CUTI) {
                CutiHistoryScreen(onBackClick = { navController.popBackStack() })
            }
            composable(MiaRoutes.SETTINGS) {
                SettingsScreen(
                    onBackClick = { navController.popBackStack() },
                    onLoggedOut = {
                        navController.navigate(MiaRoutes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                )
            }
        }
    }
}

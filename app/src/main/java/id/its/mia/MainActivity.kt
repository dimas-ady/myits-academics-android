package id.its.mia

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import id.its.mia.core.designsystem.AppDisclaimerDialog
import id.its.mia.core.designsystem.MiaTheme
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.SessionState
import id.its.mia.core.preferences.ThemeMode
import id.its.mia.core.preferences.UserPreferences
import id.its.mia.core.preferences.UserPreferencesRepository
import id.its.mia.feature.auth.AuthRepository
import id.its.mia.feature.auth.ForegroundSilentRefreshHost
import id.its.mia.feature.transcript.GradeNotificationHelper
import id.its.mia.feature.transcript.GradeSyncScheduler
import id.its.mia.navigation.MiaNavHost
import id.its.mia.navigation.StartDestination
import id.its.mia.navigation.resolveStartDestination
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var sessionCoordinator: SessionCoordinator

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var gradeSyncScheduler: GradeSyncScheduler

    private var pendingRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRouteState.value = extractOpenRoute(intent)
        setContent {
            val prefsNullable by preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = null,
            )
            val prefs = prefsNullable ?: UserPreferences()
            val sessionState by sessionCoordinator.sessionState.collectAsStateWithLifecycle()
            val pendingRoute by pendingRouteState

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { /* Permission result is checked dynamically before posting notifications. */ }

            androidx.compose.runtime.SideEffect {
                if (prefs.screenProtection) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            androidx.compose.runtime.SideEffect {
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            MiaTheme(
                darkTheme = darkTheme,
                dynamicColor = prefs.dynamicColor,
            ) {
                var startDestination by remember { mutableStateOf<StartDestination?>(null) }
                var silentRefreshAttempted by remember { mutableStateOf(false) }
                var triggerSilentRefresh by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    val hasCookie = authRepository.hasSessionCookie()
                    val hasCache = authRepository.hasCachedProfile()
                    startDestination = resolveStartDestination(hasCookie, hasCache)
                }

                // Trigger foreground-only 1x silent refresh when session transitions to EXPIRED.
                LaunchedEffect(sessionState, startDestination) {
                    if (
                        startDestination == StartDestination.MAIN &&
                        sessionState == SessionState.EXPIRED &&
                        !silentRefreshAttempted
                    ) {
                        silentRefreshAttempted = true
                        triggerSilentRefresh = true
                    } else if (sessionState == SessionState.ACTIVE) {
                        silentRefreshAttempted = false
                    }
                }

                ForegroundSilentRefreshHost(
                    triggerRefresh = triggerSilentRefresh,
                    authRepository = authRepository,
                    onRefreshFinished = {
                        triggerSilentRefresh = false
                    },
                )

                val resolved = startDestination
                if (resolved == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    MiaNavHost(
                        startDestination = resolved,
                        pendingRoute = pendingRoute,
                        isDarkTheme = darkTheme,
                        onToggleDarkTheme = {
                            val nextMode = if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                            lifecycleScope.launch {
                                preferencesRepository.setThemeMode(nextMode)
                            }
                        },
                        onPendingRouteConsumed = {
                            pendingRouteState.value = null
                        },
                        onLoginSuccess = {
                            lifecycleScope.launch {
                                preferencesRepository.setDisclaimerAccepted(true)
                            }
                            if (prefs.gradeCheckEnabled) {
                                gradeSyncScheduler.schedule(prefs.gradeCheckIntervalMinutes)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    }
                                }
                            }
                        },
                    )

                    if (
                        resolved == StartDestination.MAIN &&
                        prefsNullable != null &&
                        prefsNullable?.disclaimerAccepted == false
                    ) {
                        AppDisclaimerDialog(
                            onConfirm = {
                                lifecycleScope.launch {
                                    preferencesRepository.setDisclaimerAccepted(true)
                                }
                            },
                            confirmText = "Saya Mengerti",
                            isDismissible = false,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = extractOpenRoute(intent)
        if (route != null) {
            pendingRouteState.value = route
        }
    }

    private fun extractOpenRoute(intent: Intent?): String? =
        intent?.getStringExtra(GradeNotificationHelper.EXTRA_OPEN_ROUTE)
}

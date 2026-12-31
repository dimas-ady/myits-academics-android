package id.its.mia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import id.its.mia.core.designsystem.MiaTheme
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.SessionState
import id.its.mia.core.preferences.ThemeMode
import id.its.mia.core.preferences.UserPreferences
import id.its.mia.core.preferences.UserPreferencesRepository
import id.its.mia.feature.auth.AuthRepository
import id.its.mia.feature.auth.ForegroundSilentRefreshHost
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences(),
            )
            val sessionState by sessionCoordinator.sessionState.collectAsStateWithLifecycle()

            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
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
                        onLoginSuccess = {
                            if (prefs.gradeCheckEnabled) {
                                gradeSyncScheduler.schedule(prefs.gradeCheckIntervalHours)
                            }
                        },
                    )
                }
            }
        }
    }
}

package id.its.mia.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mia_prefs")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val gradeCheckEnabled: Boolean = true,
    val screenProtection: Boolean = true,
    val disclaimerAccepted: Boolean = false,
    val hideIpk: Boolean = false,
    val gradeCheckIntervalMinutes: Long = DEFAULT_SYNC_INTERVAL_MINUTES,
) {
    companion object {
        const val MIN_SYNC_INTERVAL_MINUTES = 15L
        const val DEFAULT_SYNC_INTERVAL_MINUTES = 30L
    }
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val mode = prefs[KEY_THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        val storedMinutes = prefs[KEY_GRADE_CHECK_INTERVAL_MINUTES]
            ?: prefs[KEY_GRADE_CHECK_INTERVAL_HOURS]?.times(60L)
            ?: UserPreferences.DEFAULT_SYNC_INTERVAL_MINUTES
        UserPreferences(
            themeMode = mode,
            dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
            gradeCheckEnabled = prefs[KEY_GRADE_CHECK_ENABLED] ?: true,
            screenProtection = prefs[KEY_SCREEN_PROTECTION] ?: true,
            disclaimerAccepted = prefs[KEY_DISCLAIMER_ACCEPTED] ?: false,
            hideIpk = prefs[KEY_HIDE_IPK] ?: false,
            gradeCheckIntervalMinutes = storedMinutes.coerceAtLeast(UserPreferences.MIN_SYNC_INTERVAL_MINUTES),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setScreenProtection(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SCREEN_PROTECTION] = enabled }
    }

    suspend fun setDisclaimerAccepted(accepted: Boolean) {
        context.dataStore.edit { it[KEY_DISCLAIMER_ACCEPTED] = accepted }
    }

    suspend fun setHideIpk(hidden: Boolean) {
        context.dataStore.edit { it[KEY_HIDE_IPK] = hidden }
    }

    suspend fun setGradeCheckEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_GRADE_CHECK_ENABLED] = enabled }
    }

    suspend fun setGradeCheckIntervalMinutes(minutes: Long) {
        context.dataStore.edit {
            it[KEY_GRADE_CHECK_INTERVAL_MINUTES] = minutes.coerceAtLeast(UserPreferences.MIN_SYNC_INTERVAL_MINUTES)
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_SCREEN_PROTECTION = booleanPreferencesKey("screen_protection")
        private val KEY_DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")
        private val KEY_HIDE_IPK = booleanPreferencesKey("hide_ipk")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val KEY_GRADE_CHECK_ENABLED = booleanPreferencesKey("grade_check_enabled")
        private val KEY_GRADE_CHECK_INTERVAL_HOURS = longPreferencesKey("grade_check_interval_hours")
        private val KEY_GRADE_CHECK_INTERVAL_MINUTES = longPreferencesKey("grade_check_interval_minutes")
    }
}

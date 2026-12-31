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
    val dynamicColor: Boolean = true,
    val gradeCheckEnabled: Boolean = true,
    val gradeCheckIntervalHours: Long = 6L,
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val mode = prefs[KEY_THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        UserPreferences(
            themeMode = mode,
            dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: true,
            gradeCheckEnabled = prefs[KEY_GRADE_CHECK_ENABLED] ?: true,
            gradeCheckIntervalHours = prefs[KEY_GRADE_CHECK_INTERVAL_HOURS] ?: 6L,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setGradeCheckEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_GRADE_CHECK_ENABLED] = enabled }
    }

    suspend fun setGradeCheckIntervalHours(hours: Long) {
        context.dataStore.edit { it[KEY_GRADE_CHECK_INTERVAL_HOURS] = hours.coerceAtLeast(1L) }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val KEY_GRADE_CHECK_ENABLED = booleanPreferencesKey("grade_check_enabled")
        private val KEY_GRADE_CHECK_INTERVAL_HOURS = longPreferencesKey("grade_check_interval_hours")
    }
}

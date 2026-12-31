package id.its.mia.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.its.mia.core.database.entity.BiodataEntity
import id.its.mia.core.database.entity.CutiHistoryEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.preferences.ThemeMode
import id.its.mia.core.preferences.UserPreferences
import id.its.mia.core.preferences.UserPreferencesRepository
import id.its.mia.feature.auth.AuthRepository
import id.its.mia.feature.transcript.GradeSyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: StudentProfileEntity? = null,
    val biodata: BiodataEntity? = null,
    val cutiHistory: List<CutiHistoryEntity> = emptyList(),
    val nextCutiUrl: String? = null,
    val isRefreshing: Boolean = false,
    val isLoadingMoreCuti: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val gradeSyncScheduler: GradeSyncScheduler,
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val isLoadingMoreCuti = MutableStateFlow(false)
    private val nextCutiUrl = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        profileRepository.observeProfile(),
        profileRepository.observeBiodata(),
        profileRepository.observeCutiHistory(),
        preferencesRepository.preferencesFlow,
        combine(isRefreshing, isLoadingMoreCuti, nextCutiUrl) { r, l, n -> Triple(r, l, n) },
    ) { profile, biodata, cuti, prefs, (refreshing, loadingMore, nextUrl) ->
        ProfileUiState(
            profile = profile,
            biodata = biodata,
            cutiHistory = cuti,
            nextCutiUrl = nextUrl,
            isRefreshing = refreshing,
            isLoadingMoreCuti = loadingMore,
            preferences = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(),
    )

    init {
        refreshProfile()
    }

    fun refreshProfile() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch {
            profileRepository.syncProfileAndBiodata()
            isRefreshing.value = false
        }
    }

    fun refreshCuti() {
        if (isLoadingMoreCuti.value) return
        isLoadingMoreCuti.value = true
        viewModelScope.launch {
            profileRepository.syncCutiHistory(null).onSuccess { next ->
                nextCutiUrl.value = next
            }
            isLoadingMoreCuti.value = false
        }
    }

    fun loadMoreCuti() {
        val url = nextCutiUrl.value ?: return
        if (isLoadingMoreCuti.value) return
        isLoadingMoreCuti.value = true
        viewModelScope.launch {
            profileRepository.syncCutiHistory(url).onSuccess { next ->
                nextCutiUrl.value = next
            }
            isLoadingMoreCuti.value = false
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
    }

    fun setScreenProtection(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setScreenProtection(enabled) }
    }

    fun setGradeCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setGradeCheckEnabled(enabled)
            if (enabled) {
                gradeSyncScheduler.schedule(uiState.value.preferences.gradeCheckIntervalMinutes)
            } else {
                gradeSyncScheduler.cancelAllBackgroundSync()
            }
        }
    }

    fun setGradeCheckIntervalMinutes(minutes: Long) {
        viewModelScope.launch {
            preferencesRepository.setGradeCheckIntervalMinutes(minutes)
            if (uiState.value.preferences.gradeCheckEnabled) {
                gradeSyncScheduler.schedule(minutes)
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onLoggedOut()
        }
    }
}

package id.its.mia.feature.transcript

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.its.mia.core.database.entity.TahapKuliahEntity
import id.its.mia.core.database.entity.TranscriptCourseEntity
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.SessionState
import id.its.mia.core.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TranscriptUiState(
    val ipk: Double? = null,
    val sksLulus: Int? = null,
    val sksTempuh: Int? = null,
    val tahapKuliah: List<TahapKuliahEntity> = emptyList(),
    val semesterIpsEstimates: List<SemesterIpsEstimate> = emptyList(),
    val filteredCourses: List<TranscriptCourseEntity> = emptyList(),
    val availableSemesters: List<Pair<String, String>> = emptyList(),
    val searchQuery: String = "",
    val selectedSemesterId: String? = null,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val isSessionExpired: Boolean = false,
    val lastSyncedAt: Long? = null,
    val hideIpk: Boolean = false,
)

@HiltViewModel
class TranscriptViewModel @Inject constructor(
    private val repository: TranscriptRepository,
    private val preferencesRepository: UserPreferencesRepository,
    sessionCoordinator: SessionCoordinator,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedSemesterId = MutableStateFlow<String?>(null)
    private val isRefreshing = MutableStateFlow(false)
    private val isOffline = MutableStateFlow(false)

    private val filterFlow = combine(
        searchQuery,
        selectedSemesterId,
        preferencesRepository.preferencesFlow.map { it.hideIpk },
    ) { q, s, hideIpk -> Triple(q, s, hideIpk) }

    val uiState: StateFlow<TranscriptUiState> = combine(
        repository.observeTranscript(),
        filterFlow,
        sessionCoordinator.sessionState,
        isRefreshing,
        isOffline,
    ) { cached, (query, smtFilter, hideIpk), sessionState, refreshing, offline ->
        val ipsList = TranscriptCalculator.calculateSemesterIps(cached.courses, cached.semesters)
        val semMap = cached.semesters.associateBy({ it.id }, { it.nama })
        val availableSems = cached.courses
            .map { it.idSmt }
            .distinct()
            .sortedDescending()
            .map { id -> id to (semMap[id] ?: id) }

        val filtered = cached.courses.filter { c ->
            val matchesQuery = query.isBlank() ||
                c.nama.contains(query, ignoreCase = true) ||
                c.kodeMk.contains(query, ignoreCase = true)
            val matchesSmt = smtFilter == null || c.idSmt == smtFilter
            matchesQuery && matchesSmt
        }

        TranscriptUiState(
            ipk = cached.ipk,
            sksLulus = cached.sksLulus,
            sksTempuh = cached.sksTempuh,
            tahapKuliah = cached.tahapKuliah,
            semesterIpsEstimates = ipsList,
            filteredCourses = filtered,
            availableSemesters = availableSems,
            searchQuery = query,
            selectedSemesterId = smtFilter,
            isRefreshing = refreshing,
            isOffline = offline,
            isSessionExpired = sessionState == SessionState.EXPIRED,
            lastSyncedAt = cached.lastSyncedAt,
            hideIpk = hideIpk,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TranscriptUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch {
            val result = repository.syncAndDiff()
            isOffline.value = result.isFailure
            isRefreshing.value = false
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSelectSemester(idSmt: String?) {
        selectedSemesterId.value = if (selectedSemesterId.value == idSmt) null else idSmt
    }

    fun clearNewBadges() {
        viewModelScope.launch { repository.clearNewBadges() }
    }

    fun toggleHideIpk() {
        viewModelScope.launch {
            preferencesRepository.setHideIpk(!uiState.value.hideIpk)
        }
    }
}

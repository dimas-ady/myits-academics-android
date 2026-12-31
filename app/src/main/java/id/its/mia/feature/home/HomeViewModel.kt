package id.its.mia.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val profile: StudentProfileEntity? = null,
    val todaySlots: List<ScheduleSlot> = emptyList(),
    val weeklySchedule: Map<DayOfWeek, List<ScheduleSlot>> = emptyMap(),
    val isInLecturePeriod: Boolean = true,
    val lecturePeriodNote: String? = null,
    val lastSyncedAt: Long? = null,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val isSessionExpired: Boolean = false,
    val showWeekly: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    sessionCoordinator: SessionCoordinator,
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val isOffline = MutableStateFlow(false)
    private val showWeekly = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        homeRepository.observeHomeData(),
        sessionCoordinator.sessionState,
        isRefreshing,
        isOffline,
        showWeekly,
    ) { cached, sessionState, refreshing, offline, weekly ->
        val today = LocalDate.now()
        val weeklyMap = ScheduleMapper.mapAndSortByDay(cached.classes)
        val periodStatus = ScheduleMapper.evaluateLecturePeriod(
            semesters = cached.semesters,
            mingguKe = cached.profile?.mingguKe,
            today = today,
        )
        HomeUiState(
            profile = cached.profile,
            todaySlots = if (periodStatus.isInSession) weeklyMap[today.dayOfWeek].orEmpty() else emptyList(),
            weeklySchedule = weeklyMap,
            isInLecturePeriod = periodStatus.isInSession,
            lecturePeriodNote = periodStatus.reason,
            lastSyncedAt = cached.lastSyncedAt,
            isRefreshing = refreshing,
            isOffline = offline,
            isSessionExpired = sessionState == SessionState.EXPIRED,
            showWeekly = weekly,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch {
            val result = homeRepository.syncHome()
            isOffline.value = result.isFailure
            isRefreshing.value = false
        }
    }

    fun toggleWeeklySchedule() {
        showWeekly.value = !showWeekly.value
    }
}

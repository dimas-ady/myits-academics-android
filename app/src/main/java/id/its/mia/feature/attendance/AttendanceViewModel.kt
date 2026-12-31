package id.its.mia.feature.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.ClassMeetingEntity
import id.its.mia.core.network.MiaJson
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.SessionState
import id.its.mia.core.network.dto.LecturerDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AttendanceListUiState(
    val classes: List<ActiveClassEntity> = emptyList(),
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val isSessionExpired: Boolean = false,
    val lastSyncedAt: Long? = null,
)

@HiltViewModel
class AttendanceViewModel @Inject constructor(
    private val repository: AttendanceRepository,
    sessionCoordinator: SessionCoordinator,
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val isOffline = MutableStateFlow(false)

    val uiState: StateFlow<AttendanceListUiState> = combine(
        repository.observeClasses(),
        repository.observeLastSynced(),
        sessionCoordinator.sessionState,
        isRefreshing,
        isOffline,
    ) { classes, lastSynced, sessionState, refreshing, offline ->
        AttendanceListUiState(
            classes = classes,
            isRefreshing = refreshing,
            isOffline = offline,
            isSessionExpired = sessionState == SessionState.EXPIRED,
            lastSyncedAt = lastSynced,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendanceListUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch {
            val result = repository.syncClasses()
            isOffline.value = result.isFailure
            isRefreshing.value = false
        }
    }
}

data class ClassDetailUiState(
    val activeClass: ActiveClassEntity? = null,
    val lecturers: List<String> = emptyList(),
    val meetings: List<ClassMeetingEntity> = emptyList(),
    val summary: AttendanceSummary = AttendanceSummary(0, 0, 0, 0, null),
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
)

@HiltViewModel
class AttendanceDetailViewModel @Inject constructor(
    private val repository: AttendanceRepository,
) : ViewModel() {

    private val currentClassId = MutableStateFlow<String?>(null)
    private val _uiState = MutableStateFlow(ClassDetailUiState())
    val uiState: StateFlow<ClassDetailUiState> = _uiState

    fun load(idKelas: String) {
        if (currentClassId.value == idKelas) return
        currentClassId.value = idKelas

        viewModelScope.launch {
            repository.observeClassDetail(idKelas).collect { detail ->
                if (detail != null) {
                    val rawLecturers = runCatching {
                        MiaJson.decodeFromString<List<String>>(detail.activeClass.dosenPengajarJson)
                    }.getOrElse {
                        runCatching {
                            MiaJson.decodeFromString<List<LecturerDto>>(detail.activeClass.dosenPengajarJson)
                                .mapNotNull { it.nama?.takeIf(String::isNotBlank) }
                        }.getOrDefault(emptyList())
                    }
                    _uiState.value = _uiState.value.copy(
                        activeClass = detail.activeClass,
                        lecturers = splitLecturerNames(rawLecturers),
                        meetings = detail.meetings,
                        summary = AttendanceCalculator.summarize(detail.meetings),
                    )
                }
            }
        }
        refresh(idKelas)
    }

    fun refresh(idKelas: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true)
            val result = repository.syncClassDetail(idKelas)
            _uiState.value = _uiState.value.copy(
                isRefreshing = false,
                isOffline = result.isFailure,
            )
        }
    }
}

private val LECTURER_SEPARATOR_REGEX = Regex("""\s*(?:\r?\n|;|\||<br\s*/?>)\s*""", RegexOption.IGNORE_CASE)

internal fun splitLecturerNames(raw: List<String>): List<String> =
    raw.flatMap { entry -> entry.split(LECTURER_SEPARATOR_REGEX) }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

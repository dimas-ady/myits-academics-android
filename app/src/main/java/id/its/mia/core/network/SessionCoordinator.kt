package id.its.mia.core.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class SessionState {
    UNKNOWN,
    ACTIVE,
    EXPIRED,
}

@Singleton
class SessionCoordinator @Inject constructor() {
    private val _sessionState = MutableStateFlow(SessionState.UNKNOWN)
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    fun markActive() {
        _sessionState.value = SessionState.ACTIVE
    }

    fun markExpired() {
        _sessionState.value = SessionState.EXPIRED
    }

    fun reset() {
        _sessionState.value = SessionState.UNKNOWN
    }
}

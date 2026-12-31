package id.its.mia.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isVerifying: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var verificationStarted = false
    private var lastUnauthenticatedSession: String? = null

    fun onSessionCookieDetected(
        rawCookiesByDomain: Map<String, String>,
        forceRecheck: Boolean = false,
    ) {
        if (verificationStarted) return
        val sessionValue = extractSessionCookieValue(rawCookiesByDomain["mia.its.ac.id"].orEmpty())
        if (!forceRecheck && sessionValue != null && sessionValue == lastUnauthenticatedSession) {
            return
        }
        verificationStarted = true
        _uiState.update { it.copy(isVerifying = true, errorMessage = null) }

        viewModelScope.launch {
            when (val result = authRepository.completeWebViewLogin(rawCookiesByDomain)) {
                AuthResult.Success -> {
                    lastUnauthenticatedSession = null
                    _uiState.update { it.copy(isVerifying = false, isSuccess = true) }
                }
                AuthResult.NotAuthenticated -> {
                    lastUnauthenticatedSession = sessionValue
                    verificationStarted = false
                    _uiState.update { it.copy(isVerifying = false) }
                }
                is AuthResult.NonStudentRole -> {
                    lastUnauthenticatedSession = null
                    verificationStarted = false
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            errorMessage = "Aplikasi ini hanya mendukung peran Mahasiswa (mhs). Akun Anda aktif sebagai: ${result.role}.",
                        )
                    }
                }
                is AuthResult.Failed -> {
                    lastUnauthenticatedSession = null
                    verificationStarted = false
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            errorMessage = result.reason,
                        )
                    }
                }
            }
        }
    }

    fun dismissError() {
        lastUnauthenticatedSession = null
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun extractSessionCookieValue(header: String): String? =
        header.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("${id.its.mia.core.network.EncryptedCookieStore.SESSION_COOKIE_NAME}=") }
            ?.substringAfter('=')
            ?.takeIf(String::isNotBlank)
}

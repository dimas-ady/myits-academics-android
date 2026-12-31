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

    fun onSessionCookieDetected(rawCookiesByDomain: Map<String, String>) {
        if (verificationStarted) return
        verificationStarted = true
        _uiState.update { it.copy(isVerifying = true, errorMessage = null) }

        viewModelScope.launch {
            when (val result = authRepository.completeWebViewLogin(rawCookiesByDomain)) {
                AuthResult.Success -> {
                    _uiState.update { it.copy(isVerifying = false, isSuccess = true) }
                }
                is AuthResult.NonStudentRole -> {
                    verificationStarted = false
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            errorMessage = "Aplikasi ini hanya mendukung peran Mahasiswa (mhs). Akun Anda aktif sebagai: ${result.role}.",
                        )
                    }
                }
                is AuthResult.Failed -> {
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
        _uiState.update { it.copy(errorMessage = null) }
    }
}

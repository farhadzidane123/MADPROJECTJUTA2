
package com.dailyplannerum.ui.auth

import androidx.lifecycle.viewModelScope
import com.dailyplannerum.data.auth.AuthRepository
import com.dailyplannerum.data.auth.AuthResult
import com.dailyplannerum.data.firestore.FirestoreRepository
import com.dailyplannerum.core.TimetableValidator
import com.dailyplannerum.core.UserPreferences
import com.dailyplannerum.ui.components.InfoCard
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel

enum class AuthMode(val label: String) {
    LOGIN("Sign In"),
    SIGN_UP("Sign Up"),
    RESET_PASSWORD("Reset")
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

/**
 * ViewModel for authentication and Firestore profile creation.
 */
class AuthViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val firestoreRepository: FirestoreRepository = FirestoreRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun setMode(mode: AuthMode) {
        _uiState.update {
            it.copy(
                mode = mode,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(email = value, errorMessage = null, infoMessage = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(password = value, errorMessage = null, infoMessage = null)
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    fun submit(onAuthenticated: (String) -> Unit = {}) {
        val state = _uiState.value
        val trimmedEmail = state.email.trim()

        if (!TimetableValidator.isValidUmEmail(trimmedEmail)) {
            _uiState.update {
                it.copy(
                    errorMessage = "Please use a valid UM email (@siswa.um.edu.my or @um.edu.my)."
                )
            }
            return
        }

        if (state.mode != AuthMode.RESET_PASSWORD &&
            state.password.length < 6
        ) {
            _uiState.update {
                it.copy(errorMessage = "Password must be at least 6 characters.")
            }
            return
        }

        if (state.mode == AuthMode.SIGN_UP &&
            state.password != state.confirmPassword
        ) {
            _uiState.update {
                it.copy(errorMessage = "Passwords do not match.")
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )
        }

        viewModelScope.launch {
            val result = when (state.mode) {
                AuthMode.SIGN_UP ->
                    authRepository.signUp(trimmedEmail, state.password)

                AuthMode.LOGIN ->
                    authRepository.signIn(trimmedEmail, state.password)

                AuthMode.RESET_PASSWORD ->
                    authRepository.resetPassword(trimmedEmail)
            }

            when (result) {
                is AuthResult.Success -> {
                    var profileSaved = true

                    if (state.mode == AuthMode.SIGN_UP) {
                        try {
                            firestoreRepository.saveUserPreferences(
                                userId = result.uid,
                                email = trimmedEmail,
                                preferences = UserPreferences()
                            )
                        } catch (e: Exception) {
                            profileSaved = false
                        }
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            infoMessage = when {
                                state.mode == AuthMode.RESET_PASSWORD ->
                                    "Password reset email sent."

                                state.mode == AuthMode.SIGN_UP && !profileSaved ->
                                    "Account created, but preferences could not be saved. Please try again."

                                else ->
                                    "Authentication successful."
                            }
                        )
                    }

                    if (state.mode != AuthMode.RESET_PASSWORD) {
                        onAuthenticated(result.uid)
                    }
                }

                is AuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }
}

/**
 * M1-FR1: Account sign-in, sign-up, and password reset screen.
 */
@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = remember { AuthViewModel() },
    onAuthenticated: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "UM Daily Planner",
            style = MaterialTheme.typography.headlineSmall
        )

        Text(
            text = "Sign in with your Universiti Malaya email to sync your timetable and preferences.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AuthMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { viewModel.setMode(mode) },
                    label = { Text(mode.label) }
                )
            }
        }

        InfoCard(title = state.mode.label) {

            OutlinedTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = { Text("UM Email") },
                placeholder = { Text("student@siswa.um.edu.my") },
                singleLine = true,
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            )

            if (state.mode != AuthMode.RESET_PASSWORD) {
                OutlinedTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = { Text("Password") },
                    singleLine = true,
                    enabled = !state.isLoading,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = { Text("Confirm Password") },
                    singleLine = true,
                    enabled = !state.isLoading,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            state.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            state.infoMessage?.let { info ->
                Text(
                    text = info,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = { viewModel.submit(onAuthenticated) },
                enabled = !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = when (state.mode) {
                            AuthMode.LOGIN -> "Sign In"
                            AuthMode.SIGN_UP -> "Create Account"
                            AuthMode.RESET_PASSWORD -> "Send Reset Email"
                        }
                    )
                }
            }
        }
    }
}
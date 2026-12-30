package com.dailyplannerum.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyplannerum.core.TimetableValidator
import com.dailyplannerum.core.UserPreferences
import com.dailyplannerum.data.auth.AuthRepository
import com.dailyplannerum.data.auth.AuthResult
import com.dailyplannerum.data.firestore.FirestoreRepository
import com.dailyplannerum.ui.theme.BannerBorder
import com.dailyplannerum.ui.theme.BannerFill
import com.dailyplannerum.ui.theme.BlueGradientStart
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CardSurface
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.CyanGradientEnd
import com.dailyplannerum.ui.theme.HeatRed
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.SegmentedActive
import com.dailyplannerum.ui.theme.SegmentedBg
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode(val label: String) {
    LOGIN("Sign In"),
    SIGN_UP("Sign Up"),
    RESET_PASSWORD("Reset Password")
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
 * ViewModel for M1-FR1 authentication and Firestore profile creation.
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

        if (state.mode != AuthMode.RESET_PASSWORD && state.password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Password must be at least 6 characters.")
            }
            return
        }

        if (state.mode == AuthMode.SIGN_UP && state.password != state.confirmPassword) {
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
                AuthMode.SIGN_UP -> authRepository.signUp(trimmedEmail, state.password)
                AuthMode.LOGIN -> authRepository.signIn(trimmedEmail, state.password)
                AuthMode.RESET_PASSWORD -> authRepository.resetPassword(trimmedEmail)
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
                        } catch (_: Exception) {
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
 * M1-FR1: Account sign-in, sign-up, and password reset screen in the navy-slate cyan theme.
 */
@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = remember { AuthViewModel() },
    onAuthenticated: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "UM Daily Planner",
                color = TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Sign in with your Universiti Malaya email to sync your timetable and outdoor heat preferences.",
                color = TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }

        // Grouped Segmented Control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SegmentedBg)
                .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            AuthMode.entries.forEach { mode ->
                val selected = state.mode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) SegmentedActive else Color.Transparent)
                        .clickable(enabled = !state.isLoading) { viewModel.setMode(mode) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = if (selected) TextPrimary else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }

        // Main Auth Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardSurface)
                .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = null,
                    tint = CyanFocus,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = state.mode.label,
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // UM Email Input
            OutlinedTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = { Text("UM Email") },
                placeholder = { Text("student@siswa.um.edu.my", color = TextSecondary.copy(alpha = 0.6f)) },
                leadingIcon = {
                    Icon(Icons.Outlined.Email, contentDescription = null, tint = CyanFocus)
                },
                singleLine = true,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = authFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Password Input
            if (state.mode != AuthMode.RESET_PASSWORD) {
                OutlinedTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = { Text("Password") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextSecondary)
                    },
                    trailingIcon = {
                        val icon = if (passwordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(icon, contentDescription = "Toggle password", tint = TextSecondary)
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !state.isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = authFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Confirm Password Input (Sign Up mode)
            if (state.mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = { Text("Confirm Password") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextSecondary)
                    },
                    trailingIcon = {
                        val icon = if (confirmPasswordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff
                        IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                            Icon(icon, contentDescription = "Toggle confirm password", tint = TextSecondary)
                        }
                    },
                    visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !state.isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = authFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Error Banner
            state.errorMessage?.let { error ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(HeatRed.copy(alpha = 0.12f))
                        .border(1.dp, HeatRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = HeatRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = error,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            // Info / Success Banner
            state.infoMessage?.let { info ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BannerFill)
                        .border(1.dp, BannerBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = CyanFocus,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = info,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            // Blue-to-Cyan Gradient Primary Button
            val actionLabel = when (state.mode) {
                AuthMode.LOGIN -> "Sign In"
                AuthMode.SIGN_UP -> "Create Account"
                AuthMode.RESET_PASSWORD -> "Send Reset Email"
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd)))
                    .clickable(enabled = !state.isLoading) { viewModel.submit(onAuthenticated) },
                contentAlignment = Alignment.Center
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = actionLabel,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Footer Links
            if (state.mode != AuthMode.RESET_PASSWORD) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Forgot Password?  ·  Help & Support",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable(enabled = !state.isLoading) {
                            viewModel.setMode(AuthMode.RESET_PASSWORD)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyanFocus,
    unfocusedBorderColor = CardBorder,
    disabledBorderColor = CardBorder.copy(alpha = 0.5f),
    focusedLabelColor = CyanFocus,
    unfocusedLabelColor = TextSecondary,
    disabledLabelColor = TextSecondary.copy(alpha = 0.5f),
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    disabledTextColor = TextPrimary.copy(alpha = 0.7f)
)

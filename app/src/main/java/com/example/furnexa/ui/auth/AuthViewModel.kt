package com.example.furnexa.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.furnexa.SupabaseConfig
import com.example.furnexa.data.AuthRepository
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    object Idle : AuthUiState
    object Loading : AuthUiState
    data class Success(val message: String) : AuthUiState
    data class Error(val message: String) : AuthUiState
}

fun getDetailedErrorMessage(throwable: Throwable, defaultMsg: String): String {
    val msg = throwable.message ?: throwable.localizedMessage
    return if (!msg.isNullOrBlank()) {
        when {
            msg.contains(
                "Unable to resolve host",
                ignoreCase = true
            ) || msg.contains("UnresolvedAddressException", ignoreCase = true) ->
                "Network error: Unable to connect to Supabase. Please check your internet connection or emulator network."

            msg.contains("timeout", ignoreCase = true) ->
                "Request timed out. Please check your network connection."

            msg.contains("Invalid login credentials", ignoreCase = true) ->
                "Invalid email or password. Please check your credentials."

            else -> "$defaultMsg: $msg (${throwable::class.simpleName})"
        }
    } else {
        "$defaultMsg (${throwable::class.simpleName})"
    }
}

class AuthViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        checkSession()
    }

    fun checkSession() {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            Log.d("FURNEXA_AUTH", "Session check started")
            try {
                val hasSession = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                    authRepository.hasActiveSession()
                } ?: false

                if (hasSession) {
                    val email = authRepository.getCurrentUserEmail() ?: "User"
                    Log.d("FURNEXA_AUTH", "Current session exists for email: $email")
                    Log.d("FURNEXA_AUTH", "Role lookup started")
                    val isAdmin = try {
                        kotlinx.coroutines.withTimeoutOrNull(5000L) {
                            authRepository.isAdminUser()
                        } ?: false
                    } catch (e: Exception) {
                        Log.e("FURNEXA_AUTH", "Role lookup failed during session check, defaulting to isAdmin = false", e)
                        false
                    }
                    Log.d("FURNEXA_AUTH", "Role lookup result: isAdmin = $isAdmin")
                    _authState.value = AuthState.Authenticated(email, isAdmin)
                    Log.d("FURNEXA_AUTH", "Auth-state transition emitted: Authenticated(email=$email, isAdmin=$isAdmin)")
                } else {
                    Log.d("FURNEXA_AUTH", "Current session is missing or timed out")
                    _authState.value = AuthState.Unauthenticated
                    Log.d("FURNEXA_AUTH", "Auth-state transition emitted: Unauthenticated")
                }
            } catch (e: Exception) {
                Log.e("FURNEXA_AUTH", "Session check failed", e)
                _authState.value = AuthState.Unauthenticated
                Log.d("FURNEXA_AUTH", "Auth-state transition emitted: Unauthenticated (due to exception)")
            }
        }
    }

    fun signIn(email: String, password: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || password.isBlank()) {
            _uiState.value = AuthUiState.Error("Email and password cannot be empty.")
            Log.d("FURNEXA_AUTH", "signIn: Empty credentials validation error.")
            return
        }
        Log.d("FURNEXA_AUTH", "Login button pressed for user: $trimmedEmail")
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                Log.d("FURNEXA_AUTH", "Supabase sign-in started")
                val result = authRepository.signIn(trimmedEmail, password)
                result.fold(
                    onSuccess = {
                        Log.d("FURNEXA_AUTH", "Sign-in succeeded")
                        val hasSession = authRepository.hasActiveSession()
                        val userId = SupabaseConfig.client.auth.currentSessionOrNull()?.user?.id
                        Log.d("FURNEXA_AUTH", "Session presence check: hasActiveSession = $hasSession, userId = $userId")

                        if (!hasSession || userId.isNullOrBlank()) {
                            Log.w("FURNEXA_AUTH", "Sign-in succeeded but active session or user ID is missing!")
                            _uiState.value = AuthUiState.Error("Sign-in succeeded but session could not be established.")
                            return@fold
                        }

                        Log.d("FURNEXA_AUTH", "Role lookup started")
                        val isAdmin = try {
                            authRepository.isAdminUser()
                        } catch (e: Exception) {
                            Log.e("FURNEXA_AUTH", "Role lookup failed, safely defaulting to regular user (isAdmin = false)", e)
                            false
                        }
                        Log.d("FURNEXA_AUTH", "Role lookup result: isAdmin = $isAdmin")

                        val userEmail = authRepository.getCurrentUserEmail() ?: trimmedEmail
                        _authState.value = AuthState.Authenticated(userEmail, isAdmin)
                        Log.d("FURNEXA_AUTH", "Auth-state transition emitted: Authenticated(email=$userEmail, isAdmin=$isAdmin)")
                        _uiState.value = AuthUiState.Idle
                    },
                    onFailure = { throwable ->
                        val errorMessage = getDetailedErrorMessage(throwable, "Sign in failed")
                        Log.e("FURNEXA_AUTH", "Sign-in failed: $errorMessage", throwable)
                        _uiState.value = AuthUiState.Error(errorMessage)
                    }
                )
            } catch (e: Exception) {
                val errorMessage =
                    getDetailedErrorMessage(e, "An unexpected error occurred during sign in")
                Log.e("FURNEXA_AUTH", "Sign-in exception: $errorMessage", e)
                _uiState.value = AuthUiState.Error(errorMessage)
            }
        }
    }

    fun signUp(email: String, password: String, confirmPassword: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || password.isBlank()) {
            _uiState.value = AuthUiState.Error("Email and password cannot be empty.")
            return
        }
        if (password != confirmPassword) {
            _uiState.value = AuthUiState.Error("Passwords do not match.")
            return
        }
        if (password.length < 6) {
            _uiState.value = AuthUiState.Error("Password must be at least 6 characters.")
            return
        }

        Log.d("FURNEXA_AUTH", "Register button pressed for user: $trimmedEmail")
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                Log.d("FURNEXA_AUTH", "Supabase sign-up started")
                val result = authRepository.signUp(trimmedEmail, password)
                result.fold(
                    onSuccess = {
                        Log.d("FURNEXA_AUTH", "Sign-up succeeded")
                        if (authRepository.hasActiveSession()) {
                            Log.d("FURNEXA_AUTH", "Active session exists after sign-up")
                            Log.d("FURNEXA_AUTH", "Role lookup started")
                            val isAdmin = try {
                                authRepository.isAdminUser()
                            } catch (e: Exception) {
                                Log.e("FURNEXA_AUTH", "Role lookup failed on sign-up, defaulting to isAdmin = false", e)
                                false
                            }
                            Log.d("FURNEXA_AUTH", "Role lookup result: isAdmin = $isAdmin")

                            val userEmail = authRepository.getCurrentUserEmail() ?: trimmedEmail
                            _authState.value = AuthState.Authenticated(userEmail, isAdmin)
                            Log.d("FURNEXA_AUTH", "Auth-state transition emitted: Authenticated(email=$userEmail, isAdmin=$isAdmin)")
                            _uiState.value = AuthUiState.Success("Registration successful!")
                        } else {
                            Log.d("FURNEXA_AUTH", "Email confirmation required after sign-up (no active session)")
                            _uiState.value = AuthUiState.Success("Account created. Please confirm your email before logging in.")
                        }
                    },
                    onFailure = { throwable ->
                        val errorMessage = getDetailedErrorMessage(throwable, "Registration failed")
                        Log.e("FURNEXA_AUTH", "Sign-up failed: $errorMessage", throwable)
                        _uiState.value = AuthUiState.Error(errorMessage)
                    }
                )
            } catch (e: Exception) {
                val errorMessage =
                    getDetailedErrorMessage(e, "An unexpected error occurred during registration")
                Log.e("FURNEXA_AUTH", "Sign-up exception: $errorMessage", e)
                _uiState.value = AuthUiState.Error(errorMessage)
            }
        }
    }

    fun signOut() {
        Log.d("FURNEXA_AUTH", "Sign-out requested")
        if (_authState.value is AuthState.Guest) {
            _authState.value = AuthState.Unauthenticated
            _uiState.value = AuthUiState.Idle
            return
        }
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            _uiState.value = AuthUiState.Loading
            try {
                val result = authRepository.signOut()
                result.fold(
                    onSuccess = {
                        Log.d("FURNEXA_AUTH", "Sign-out succeeded")
                        _authState.value = AuthState.Unauthenticated
                        _uiState.value = AuthUiState.Idle
                        Log.d("FURNEXA_AUTH", "Auth-state transition emitted: Unauthenticated")
                    },
                    onFailure = { throwable ->
                        val errorMessage = getDetailedErrorMessage(throwable, "Sign out failed")
                        Log.e("FURNEXA_AUTH", "Sign-out failed: $errorMessage", throwable)
                        _authState.value = AuthState.Unauthenticated
                        _uiState.value = AuthUiState.Error(errorMessage)
                    }
                )
            } catch (e: Exception) {
                val errorMessage = getDetailedErrorMessage(e, "Sign out failed")
                Log.e("FURNEXA_AUTH", "Sign-out exception: $errorMessage", e)
                _authState.value = AuthState.Unauthenticated
                _uiState.value = AuthUiState.Error(errorMessage)
            }
        }
    }

    fun clearUiState() {
        _uiState.value = AuthUiState.Idle
    }

    fun signInAsGuest() {
        Log.d("FURNEXA_AUTH", "User continuing as guest")
        _authState.value = AuthState.Guest
    }
}

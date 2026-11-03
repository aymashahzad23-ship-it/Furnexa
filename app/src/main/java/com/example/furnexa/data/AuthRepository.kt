package com.example.furnexa.data

import android.util.Log
import com.example.furnexa.SupabaseConfig
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserRoleDto(
    @SerialName("user_id") val userId: String,
    @SerialName("role") val role: String
)

class AuthRepository {
    private val auth = SupabaseConfig.client.auth

    suspend fun signIn(email: String, password: String): Result<Unit> {
        return runCatching {
            withTimeoutOrNull(8000L) {
                auth.signInWith(Email) {
                    this.email = email
                    this.password = password
                }
            } ?: throw Exception("Sign-in request timed out. Please check your network connection.")
        }
    }

    suspend fun signUp(email: String, password: String): Result<Unit> {
        return runCatching {
            withTimeoutOrNull(8000L) {
                auth.signUpWith(Email) {
                    this.email = email
                    this.password = password
                }
            } ?: throw Exception("Sign-up request timed out. Please check your network connection.")
        }
    }

    suspend fun signOut(): Result<Unit> {
        return runCatching {
            withTimeoutOrNull(5000L) {
                auth.signOut()
            } ?: Unit
        }
    }

    fun getCurrentUserEmail(): String? {
        return auth.currentUserOrNull()?.email
    }

    suspend fun hasActiveSession(): Boolean {
        return runCatching {
            withTimeoutOrNull(4000L) {
                auth.currentSessionOrNull() != null
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun getUserRole(): String {
        return runCatching {
            val session = withTimeoutOrNull(4000L) {
                auth.currentSessionOrNull()
            }
            val userId = session?.user?.id
            if (userId.isNullOrBlank()) {
                Log.w("FURNEXA_AUTH", "getUserRole: No authenticated user session found. Defaulting to 'user'.")
                return@runCatching "user"
            }

            Log.d("FURNEXA_AUTH", "getUserRole: Querying role for user UUID: $userId")

            val roleRecords = withTimeoutOrNull(5000L) {
                SupabaseConfig.client.from("user_roles")
                    .select {
                        filter {
                            eq("user_id", userId)
                        }
                    }.decodeList<UserRoleDto>()
            } ?: emptyList()

            val userRoleEntry = roleRecords.find { it.userId == userId }
            val roleValue = userRoleEntry?.role?.trim()?.lowercase()

            val resolvedRole = if (roleValue == "admin") "admin" else "user"
            Log.d("FURNEXA_AUTH", "getUserRole: Resolved role for user $userId is '$resolvedRole' (raw db role: '$roleValue')")

            resolvedRole
        }.getOrElse { e ->
            Log.e("FURNEXA_AUTH", "getUserRole: Exception or timeout caught during role fetch, strictly defaulting to 'user'.", e)
            "user"
        }
    }

    suspend fun isAdminUser(): Boolean {
        return getUserRole() == "admin"
    }
}

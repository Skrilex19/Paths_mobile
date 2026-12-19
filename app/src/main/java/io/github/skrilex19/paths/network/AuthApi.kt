package io.github.skrilex19.paths.network

import org.json.JSONObject
import retrofit2.http.Body
import retrofit2.http.POST


data class LoginRequest(
    val email: String,
    val password: String
)
data class RegisterRequest(
    val email: String,
    val password: String,
    val nickname: String
)

data class LoginResponse(
    val token: String? = null,
    val requires2fa: Boolean = false,
    val requiresVerification: Boolean = false,
    val message: String? = null
)

data class TokenResponse(
    val token: String
)
data class RegisterResponse(
    val message: String
)

interface AuthApi {
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): RegisterResponse

    @POST("api/auth/verify-email")
    suspend fun verifyEmail(@Body body: Map<String, String>): Map<String, String>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @POST("api/auth/verify-2fa")
    suspend fun verify2fa(@Body body: Map<String, String>): TokenResponse

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body body: Map<String, String>): Map<String, String>

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body body: Map<String, String>): Map<String, String>


}

fun extractApiError(e: Exception): String{
    if (e is java.io.IOException){
        return "Brak połączenia z serwerem. Sprawdź dostęp do internetu"
    }
    if (e is retrofit2.HttpException) {
        try {
            val raw = e.response()?.errorBody()?.string()
            if (!raw.isNullOrBlank()){
                val json = JSONObject(raw)
                if (json.has("message")) return json.getString("message")
                val firstKey = json.keys().asSequence().firstOrNull()
                if (firstKey != null) return json.getString(firstKey)
            }
        } catch (_: Exception) {}
    }
    return e.message ?: "Wystąpił nieznany bład"
}


package io.github.skrilex19.paths.network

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
    val token: String
)
data class RegisterResponse(
    val message: String
)

interface AuthApi {
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): RegisterResponse

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

}
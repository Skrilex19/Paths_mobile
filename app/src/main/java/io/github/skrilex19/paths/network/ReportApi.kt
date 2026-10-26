package io.github.skrilex19.paths.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

data class CategoryResponse(
    val id: Long,
    val name: String,
    val description: String?
)

data class ReportRequest(
    val description: String,
    val imageUrl: String?,
    val lon: Double,
    val lat: Double,
    val categoryId: Long
)

data class ReportResponse(
    val id: Long,
    val description: String,
    val imageUrl: String?,
    val lon: Double,
    val lat: Double,
    val categoryName: String,
    val authorNickname: String,
    val radius: Int
)

data class UserProfileResponse(
    val email: String,
    val nickname: String,
    val role: String
)
interface ReportApi {
    @GET("api/reports/categories")
    suspend fun getCategories(): List <CategoryResponse>

    @POST("api/reports")
    suspend fun addReport(@Body request: ReportRequest): Map<String, String>

    @GET("api/reports/nearby")
    suspend fun getNearbyReports(@Query("lon") lon: Double, @Query("lat") lat: Double, @Query("radius") radius: Double = 50000.0): List <ReportResponse>

    @POST("api/reports/{id}/vote")
    suspend fun voteReport(
        @retrofit2.http.Path("id") reportId: Long,
        @retrofit2.http.Query("isConfirmed") isConfirmed: Boolean,
        ): Map<String, String>

    @GET("api/reports/bbox")
    suspend fun getReportsInBoundingBox(@Query("minLon") minLon: Double, @Query("minLat") minLat: Double, @Query("maxLon") maxLon: Double, @Query("maxLat") maxLat: Double): List<ReportResponse>

    @POST("api/auth/refresh")
    suspend fun refreshToken(): LoginResponse

    @GET("api/reports/my")
    suspend fun getMyReports(): List<ReportResponse>

    @POST("api/auth/me")
    suspend fun getCurrentUser(): UserProfileResponse
}

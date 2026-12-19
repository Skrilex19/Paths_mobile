package io.github.skrilex19.paths.network

import com.mapbox.base.common.logger.model.Message
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.DELETE
import retrofit2.http.PUT
import retrofit2.http.Path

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
    val categoryId: Long,
    val locationName: String? = null
)

data class ReportResponse(
    val id: Long,
    val description: String,
    val imageUrl: String?,
    val lon: Double,
    val lat: Double,
    val categoryName: String,
    val authorNickname: String,
    val radius: Int,
    val confirmations: Int = 0,
    val denials: Int = 0,
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val locationName: String? = null
)

data class UserProfileResponse(
    val email: String,
    val nickname: String,
    val role: String,
    val twoFactorEnabled: Boolean = false
)

data class Toggle2faRequest(
    val enabled: Boolean,
    val code: String
)

data class Toggle2faResponse(
    val twoFactorEnabled: Boolean,
    val message: String
)
data class ForumThreadResponse(
    val id: Long,
    val title: String,
    val content: String,
    val authorNickname: String,
    val createdAt: String? = null,
    val repliesCount: Int = 0,
    val reportId: Long? = null,
    val reportCategoryName: String? = null,
    val reportLon: Double? = null,
    val reportLat: Double? = null,
    val reportLocationName: String? = null
)
data class ForumMessageResponse(
    val id: Long,
    val content: String,
    val authorNickname: String,
    val createdAt: String? = null
)
data class CreateThreadRequest(
    val title: String,
    val content: String,
    val reportId: Long? = null
)
data class NearbyUsersResponse(
    val activeUsers: Int,
    val radiusKm: Int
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
        @Path("id") reportId: Long,
        @Query("isConfirmed") isConfirmed: Boolean,
        @Query("lon") lon: Double,
        @Query("lat") lat: Double
        ): Map<String, String>

    @GET("api/reports/bbox")
    suspend fun getReportsInBoundingBox(@Query("minLon") minLon: Double, @Query("minLat") minLat: Double, @Query("maxLon") maxLon: Double, @Query("maxLat") maxLat: Double): List<ReportResponse>

    @POST("api/auth/refresh")
    suspend fun refreshToken(): TokenResponse

    @GET("api/reports/my")
    suspend fun getMyReports(): List<ReportResponse>

    @GET("api/reports/all")
    suspend fun getAllReportsForAdmin(): List<ReportResponse>

    @POST("api/auth/me")
    suspend fun getCurrentUser(): UserProfileResponse

    @DELETE("api/reports/{id}")
    suspend fun deleteReport (@Path("id") reportId: Long): Map<String, String>

    @PUT("api/reports/{id}")
    suspend fun updateReport(
        @Path("id") reportId: Long,
        @Body body: Map<String, String>
    ): Map<String, String>

    @POST("api/auth/change-password-code")
    suspend fun requestChangePasswordCode(@Body body: Map<String, String>): Map<String, String>

    @POST("api/auth/change-password")
    suspend fun changePassword(@Body body: Map<String, String>): Map<String,String>

    @POST("api/auth/toggle-2fa")
    suspend fun toggle2fa(@Body request: Toggle2faRequest): Toggle2faResponse

    @POST("api/auth/toggle-2fa-code")
    suspend fun requesToggle2faCode(): Map<String, String>

    @POST("api/auth/delete-account")
    suspend fun deleteAccount(@Body body: Map<String, String>): Map<String, String>

    @GET("api/forum/threads")
    suspend fun getForumThreads(@Query("reportId") reportId: Long? = null): List<ForumThreadResponse>

    @POST("api/forum/threads")
    suspend fun createForumThread(@Body request: CreateThreadRequest): ForumThreadResponse

    @DELETE("api/forum/threads/{id}")
    suspend fun deleteForumThread(@Path("id") threadId: Long): Map<String, String>

    @GET("api/forum/threads/{id}/messages")
    suspend fun getThreadMessages(@Path("id") threadId: Long): List<ForumMessageResponse>

    @POST("api/forum/threads/{id}/messages")
    suspend fun addThreadMessage(
        @Path("id") threadId: Long,
        @Body body: Map<String, String>
    ): ForumMessageResponse

    @DELETE("api/forum/messages/{id}")
    suspend fun deleteThreadMessage(@Path("id") messageId: Long): Map<String, String>

    @GET("api/reports/resolve-location")
    suspend fun resolveLocation(@Query("lon") lon: Double, @Query("lat") lat: Double): Map<String, String>

    @GET("api/reports/nearby-users")
    suspend fun getNearbyActiveUsers(
        @Query("lon") lon: Double,
        @Query("lat") lat: Double,
        @Query("radius") radius: Double = 10000.0
    ): NearbyUsersResponse
}

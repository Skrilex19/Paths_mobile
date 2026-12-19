package io.github.skrilex19.paths.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "local_reports")
data class LocalReport(
    @PrimaryKey val id: Long,
    val description: String,
    val imageUrl: String?,
    val lon: Double,
    val lat: Double,
    val categoryName: String,
    val authorNickname: String,
    val radius: Int,
    val categoryId: Long? = null,
    @ColumnInfo(name = "pending_sync") val pendingSync: Boolean = false,
    val expiresAt: String? = null,
    val locationName: String? = null
)

@Entity(tableName = "local_categories")
data class LocalCategory(
    @PrimaryKey val id: Long,
    val name: String,
    val description: String?
)

@Dao
interface ReportDao{

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReports(reports: List<LocalReport>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSingleReport(report: LocalReport)
    @Query("SELECT * FROM local_reports WHERE lon BETWEEN :minLon AND :maxLon AND lat BETWEEN :minLat AND :maxLat")
    suspend fun getReportsInBoundingBox(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double): List<LocalReport>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(category: List<LocalCategory>)

    @Query("SELECT * FROM local_categories")
    suspend fun getAllCategories(): List<LocalCategory>

    @Query("SELECT * FROM local_reports WHERE pending_sync = 1")
    suspend fun getPendingReports(): List<LocalReport>

    @Query("DELETE FROM local_reports WHERE id = :reportId")
    suspend fun deleteReportById(reportId: Long)

    @Query("SELECT * FROM local_reports")
    suspend fun getAllReports(): List<LocalReport>

    @Query("DELETE FROM local_reports WHERE pending_sync = 0 AND lon BETWEEN :minLon AND :maxLon AND lat BETWEEN :minLat AND :maxLat")
    suspend fun deleteSyncedReportsInBoundingBox(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double)
}

@Database(entities = [LocalReport::class, LocalCategory::class], version = 4, exportSchema = false)
abstract class AppDataBase : RoomDatabase(){
    abstract fun reportDao(): ReportDao

    companion object{
        @Volatile
        private var INSTANCE: AppDataBase? = null

        fun getDatabase(context: Context): AppDataBase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDataBase::class.java,
                    "paths_local_db"
                )   .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
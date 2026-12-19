package io.github.skrilex19.paths.local

import android.content.Context
import android.content.SyncContext
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.skrilex19.paths.network.ReportRequest
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val reportDao = AppDataBase.getDatabase(applicationContext).reportDao()
        val tokenManager = TokenManager(applicationContext)
        val reportApi = RetrofitClient.createReportApi(tokenManager)

        val pendingReports = reportDao.getPendingReports()
        if (pendingReports.isEmpty()){
            return Result.success()
        }
        Log.d("MAP_ALERTS", "WorkManager: Znalaeziono ${pendingReports.size} zgłoszeń do synchronizacji!")

        return try {
            for (localReport in pendingReports){
                val request = ReportRequest(
                    description = localReport.description,
                    imageUrl = localReport.imageUrl,
                    lon = localReport.lon,
                    lat = localReport.lat,
                    categoryId = localReport.categoryId ?: 1L,
                    locationName = localReport.locationName
                )
                reportApi.addReport(request)

                reportDao.deleteReportById(localReport.id)
                Log.d("MAP_ALERTS", "WorkManager: Zsynchronizowano i usunięto lokalnie ID = ${localReport.id}")
            }
            Result.success()
        } catch (e: Exception){
            Log.e("MAP_ALERTS", "WorkManager: Błąd synchronizacji (${e.message}) - poniowię próbę później!")
            Result.retry()
        }
    }

}

fun scheduleSyncWork(context: Context){
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context).enqueueUniqueWork(
        "SyncOfflineReports",
        ExistingWorkPolicy.REPLACE,
        syncRequest
    )
}
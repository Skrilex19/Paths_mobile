package io.github.skrilex19.paths.local

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log.e
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import io.github.skrilex19.paths.MainActivity
import io.github.skrilex19.paths.R
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class HazardMonitorService : Service(){

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private val notifiedReportIds = mutableSetOf<Long>()
    private var lastServerSyncMillis = 0L

    private val promptedRepotIds = mutableSetOf<Long>()

    companion object{
        private const val MONITOR_CHANNEL_ID = "paths_monitor_channel"
        private const val ALERT_CHANNEL_ID = "paths_hazard_alert_channel"
        private const val MONITOR_NOTIFICATION_ID = 1001

        val nearbyReportIdForPrompt = MutableStateFlow<Long?>(null)
        val lastKnownUserGps = MutableStateFlow<Pair<Double, Double>?>(null)

        val activeCategoryFilter = MutableStateFlow<Set<String>?>(null)
        val currentUserNickname = MutableStateFlow<String?>(null)
        fun dismissPrompt(){
            nearbyReportIdForPrompt.value = null
        }
        fun isReportExpired(expiresAt: String?): Boolean {
            if (expiresAt.isNullOrBlank()) return false
            return try {
                val clean = expiresAt.substringBefore(".")
                LocalDateTime.parse(clean).isBefore(LocalDateTime.now())
            } catch (_: Exception){
                false
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        locationCallback = object : LocationCallback(){
            override fun onLocationResult(result: LocationResult){
                val location = result.lastLocation ?: return
                checkNearbyHazards(location.latitude, location.longitude)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(MONITOR_NOTIFICATION_ID, buildMonitorNotification())
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L)
            .setMinUpdateIntervalMillis(5_000L)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
        }
        catch (e: SecurityException){
            e("MAP_ALERTS", "Brak uprawnień GPS w HazardMonitorService: ${e.message}")
        }

        return START_STICKY
    }

    private fun checkNearbyHazards(userLat: Double, userLon: Double){
        serviceScope.launch {
            try {
                val reportDao = AppDataBase.getDatabase(applicationContext).reportDao()
                val distanceResult = FloatArray(1)
                lastKnownUserGps.value = Pair(userLat, userLon)

                val nowMillis = System.currentTimeMillis()
                if (nowMillis - lastServerSyncMillis >= 60_000L){
                    try {
                        val tokenManager = TokenManager(applicationContext)
                        if (tokenManager.isTokenValid()){
                            val reportApi = RetrofitClient.createReportApi(tokenManager)
                            val freshNearby = reportApi.getNearbyReports(
                                lon = userLon,
                                lat = userLat,
                                radius = 2000.0
                            )
                            val freshIds = freshNearby.map { it.id }.toSet()

                            val extistingLocal = reportDao.getAllReports()
                            for (local in  extistingLocal){
                                if (!local.pendingSync){
                                    Location.distanceBetween(userLat, userLon, local.lat, local.lon, distanceResult)
                                    if (distanceResult[0] <= 2000f && local.id !in freshIds){
                                        reportDao.deleteReportById(local.id)
                                    }
                                }
                            }
                            val freshEntities = freshNearby.map { r ->
                                LocalReport(
                                    id = r.id,
                                    description = r.description,
                                    imageUrl = r.imageUrl,
                                    lon = r.lon,
                                    lat = r.lat,
                                    categoryName = r.categoryName,
                                    authorNickname = r.authorNickname,
                                    radius = r.radius,
                                    expiresAt = r.expiresAt,
                                    locationName = r.locationName
                                )
                            }
                            reportDao.insertReports(freshEntities)
                            lastServerSyncMillis = nowMillis
                        }
                    } catch (_: Exception){

                    }
                }
                val localReports = reportDao.getAllReports()
                val allowedCategories = activeCategoryFilter.value
                for (report in localReports) {
                    if (isReportExpired(report.expiresAt)) {
                        reportDao.deleteReportById(report.id)
                        continue
                    }
                    if (allowedCategories != null && report.categoryName !in allowedCategories){
                        continue
                    }
                        Location.distanceBetween(
                            userLat,
                            userLon,
                            report.lat,
                            report.lon,
                            distanceResult
                        )
                        val distanceMeters = distanceResult[0].toInt()
                        val alertThreshold = maxOf(500, report.radius)
                        val promptThreshold = maxOf(150, report.radius)

                        if (report.id !in notifiedReportIds && distanceMeters <= alertThreshold) {
                            notifiedReportIds.add(report.id)
                            sendHazardAlertNotification(report, distanceMeters)
                        }
                        val isOwnReport = currentUserNickname.value != null && report.authorNickname == currentUserNickname.value
                        if (!isOwnReport && report.id !in promptedRepotIds && distanceMeters <= promptThreshold) {
                            promptedRepotIds.add(report.id)
                            serviceScope.launch {
                                delay(10_000L)
                                nearbyReportIdForPrompt.value = report.id
                            }
                        }

                }
            }
            catch (e: Exception){
                e("MAP_ALERTS", "Błąd sprawdzania zagrożeń w tle: ${e.message}")
            }
        }
    }

    private fun sendHazardAlertNotification(report: LocalReport, distanceMeters: Int){

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("PROMPT_REPORT_ID", report.id)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            report.id.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val detailsText = if (report.description.isNotBlank()) {
            "Uwaga, za ${distanceMeters}m ${report.categoryName}: ${report.description}"
        }
        else{
            "Uwaga, za ${distanceMeters}m ${report.categoryName}!"
        }

    val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setColor(0xFF1B4332.toInt())
        .setContentTitle("Zagrożenie na szlaku: ${report.categoryName}!")
        .setContentText(detailsText)
        .setStyle(NotificationCompat.BigTextStyle().bigText(detailsText))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

        manager.notify(2000 + report.id.toInt(), notification)
    }

    private fun buildMonitorNotification(): Notification {
        return NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(0xFF1B4332.toInt())
            .setContentTitle("Paths - czuwanie na szlaku")
            .setContentText("Monitorowanie pobliskich utrudnień w tle jest aktywne")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannels(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val monitorChannel = NotificationChannel(
                MONITOR_CHANNEL_ID,
                "Czuwanie na szlaku",
                NotificationManager.IMPORTANCE_LOW
            )
            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Ostrzeżenia o zagrożeniach",
                NotificationManager.IMPORTANCE_HIGH
            )

            manager.createNotificationChannel(monitorChannel)
            manager.createNotificationChannel(alertChannel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        serviceScope.cancel()
    }
    override fun onBind(intent: Intent?): IBinder? = null

}
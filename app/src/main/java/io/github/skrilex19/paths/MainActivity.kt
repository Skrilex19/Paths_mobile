package io.github.skrilex19.paths

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color.parseColor
import android.location.Geocoder
import android.content.Intent
import android.os.Build
import com.mapbox.geojson.Point
import android.os.Bundle
import android.util.Log.d
import android.util.Log.e
import android.view.RoundedCorner
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.sp
import com.mapbox.geojson.Point.fromLngLat
import com.mapbox.maps.CameraOptions

import com.mapbox.maps.CoordinateBounds
import com.mapbox.maps.ViewAnnotationAnchor
import com.mapbox.maps.toCameraOptions
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.MapEffect
import com.mapbox.maps.extension.compose.annotation.ViewAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.PolygonAnnotation
import com.mapbox.maps.plugin.animation.MapAnimationOptions.Companion.mapAnimationOptions
import com.mapbox.maps.plugin.animation.easeTo
import com.mapbox.maps.plugin.locationcomponent.location
import com.mapbox.maps.plugin.viewport.viewport
import com.mapbox.maps.viewannotation.annotationAnchor
import com.mapbox.maps.viewannotation.geometry
import com.mapbox.maps.viewannotation.viewAnnotationOptions
import io.github.skrilex19.paths.ui.ForumScreen
import io.github.skrilex19.paths.local.AppDataBase
import io.github.skrilex19.paths.local.LocalCategory
import io.github.skrilex19.paths.local.LocalReport
import io.github.skrilex19.paths.local.HazardMonitorService
import io.github.skrilex19.paths.local.scheduleSyncWork
import io.github.skrilex19.paths.network.CategoryResponse
import io.github.skrilex19.paths.network.ReportResponse
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.ui.AddReportForm
import io.github.skrilex19.paths.ui.LoginScreen
import io.github.skrilex19.paths.ui.RegisterScreen
import io.github.skrilex19.paths.ui.ReportDetailsSheet
import io.github.skrilex19.paths.ui.ProfileScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.Math.toRadians
import java.util.Locale
import kotlin.math.*
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.mapbox.maps.MapView
import io.github.skrilex19.paths.network.extractApiError
import kotlinx.coroutines.Job


enum class AppScreen{
    LOGIN, REGISTER, MAP, PROFILE, FORUM
}
data class ReportCluster(
    val categoryName: String,
    val lon: Double,
    val lat: Double,
    val reports: List<ReportResponse>
)
fun clusterReports(reports: List<ReportResponse>, bounds: CoordinateBounds?, zoom: Double): List<ReportCluster> {
    if (bounds == null || reports.isEmpty()) return emptyList()

    if (zoom >= 13.8) {
        return reports.map { report ->
            ReportCluster(
                categoryName = report.categoryName,
                lon = report.lon,
                lat = report.lat,
                reports = listOf(report)
            )
        }
    }

    val lonThreshold = abs(bounds.northeast.longitude() - bounds.southwest.longitude()) * 0.13
    val latThreshold = abs(bounds.northeast.latitude() - bounds.southwest.latitude()) * 0.07

    val clusters = mutableListOf<ReportCluster>()
    val usedReportIds = mutableSetOf<Long>()

    for (report in reports) {
        if (report.id in usedReportIds) continue

        val clusterGroup = mutableListOf(report)
        usedReportIds.add(report.id)

        var added: Boolean
        do {
            val centerLon = clusterGroup.map { it.lon }.average()
            val centerLat = clusterGroup.map { it.lat }.average()

            val newlyFound = reports.filter { other ->
                other.id !in usedReportIds && abs(other.lon - centerLon) <= lonThreshold && abs(
                    other.lat - centerLat
                ) <= latThreshold
            }
            newlyFound.forEach { usedReportIds.add(it.id) }
            clusterGroup.addAll(newlyFound)
            added = newlyFound.isNotEmpty()
        } while (added)
            val lon = clusterGroup.map { it.lon }.average()
            val lat = clusterGroup.map { it.lat }.average()
            clusters.add(
                ReportCluster(
                    categoryName = if (clusterGroup.all { it.categoryName == report.categoryName }) report.categoryName else "MIXED",
                    lon = lon,
                    lat = lat,
                    reports = clusterGroup

                )
            )
    }
    return clusters
}
fun createCirclePolygon(centerLon: Double, centerLat: Double, radiusMeters: Int, pointsCount: Int = 64): List<List<Point>>{
    val latRadius = radiusMeters / 111320.0
    val lonRadius = radiusMeters / (111320.0 * cos(toRadians(centerLat)))

    val points = mutableListOf<Point>()

    for(i in 0..pointsCount) {
        val angle = 2.0 * PI * i / pointsCount
        val lon = centerLon + lonRadius * cos(angle)
        val lat = centerLat + latRadius * sin(angle)
        points.add(fromLngLat(lon,lat))
    }
    return listOf(points)
}

fun getCategoryVectorIcon(categoryName: String): ImageVector{
    return when (categoryName){
        "Przeszkoda" -> Icons.Default.Park
        "Uszkodzona infrastruktura" -> Icons.Default.Build
        "Prace naprawcze / budowlane" -> Icons.Default.Construction
        "Dzikie zwierzęta" -> Icons.Default.Pets
        "Zalanie / Błoto" -> Icons.Default.Water
        "Zagrożenie lawinowe / Osuwisko" -> Icons.Default.Terrain
        "Oblodzenie" -> Icons.Default.AcUnit
        "Śnieg" -> Icons.Default.Grain
        "Mgła" -> Icons.Default.Dehaze
        "Deszcz" -> Icons.Default.WaterDrop
        "Burza" -> Icons.Default.Bolt
        "MIXED" -> Icons.Default.Layers
        else -> Icons.Default.Warning
    }
}
@Composable
fun CategoryIconBadge (categoryName: String, size: Dp = 36.dp){
    val (_, borderHex) = getCategoryColors(categoryName)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .background(Color(parseColor(borderHex)), CircleShape)
            .border(1.5.dp, Color.White, CircleShape)
    ){
        Icon(
            imageVector = getCategoryVectorIcon(categoryName),
            contentDescription = categoryName,
            tint = Color.White,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}
fun getCategoryIcon(categoryName: String): String {
    return when (categoryName) {
        "Przeszkoda" -> "🌲"
        "Uszkodzona infrastruktura" -> "🛠️"
        "Prace naprawcze / budowlane" -> "🚧"
        "Dzikie zwierzęta" -> "🐻"
        "Zalanie / Błoto" -> "🌊"
        "Zagrożenie lawinowe / Osuwisko" -> "🪨"
        "Oblodzenie" -> "❄️"
        "Śnieg" -> "🌨️"
        "Mgła" -> "🌫️"
        "Deszcz" -> "🌧️"
        "Burza" -> "⛈️"
        "MIXED" -> "🚨"
        else -> "⚠️"
    }
}

fun getCategoryColors(categoryName: String): Pair<String, String> {
    return when (categoryName) {
        "Przeszkoda" -> Pair("#C8E6C9", "#2E7D32")
        "Uszkodzona infrastruktura" -> Pair("#FFE0B2", "#EF6C00")
        "Prace naprawcze / budowlane" -> Pair("#FFF9C4", "#FBC02D")
        "Dzikie zwierzęta" -> Pair("#FFCDD2", "#C62828")
        "Zalanie / Błoto" -> Pair("#D7CCC8","#5D4037")
        "Zagrożenie lawinowe / Osuwisko" -> Pair("#FFCCBC", "#D84315")
        "Oblodzenie" -> Pair("#B3E5FC", "#0277BD")
        "Śnieg" -> Pair("#E1F5FE", "#0288D1")
        "Mgła" -> Pair("#CFD8DC", "#455A64")
        "Deszcz" -> Pair("#BBDEFB", "#1565C0")
        "Burza" -> Pair("#E1BEE7", "#6A1B9A")
        "MIXED" -> Pair("#FCE4EC","#AD1457")
        else -> Pair("#FFECB3", "#FF8F00")
    }
}

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val promptId = intent.getLongExtra("PROMPT_REPORT_ID", -1L)
        if (promptId > 0) {
            HazardMonitorService.nearbyReportIdForPrompt.value = promptId
        }
    }
    override fun onCreate(savedInsanceState: Bundle?){
        super.onCreate(savedInsanceState)

        val initialPromptId = intent?.getLongExtra("PROMPT_REPORT_ID", -1L) ?: -1L
        if (initialPromptId > 0){
            HazardMonitorService.nearbyReportIdForPrompt.value = initialPromptId
        }
        val tokenManager = TokenManager(this)

        setContent {
            var currentScreen by remember {
                mutableStateOf(if (tokenManager.isTokenValid()) AppScreen.MAP else AppScreen.LOGIN)
            }
            var forumTargetReport by remember { mutableStateOf<ReportResponse?>(null) }
            var pendingMapFocusPoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }

            when (currentScreen) {
                AppScreen.LOGIN -> {
                    LoginScreen(
                        tokenManager = tokenManager,
                        onLoginSuccess = { currentScreen = AppScreen.MAP},

                        onNavigateToRegister = { currentScreen = AppScreen.REGISTER}
                    )
                }
                AppScreen.REGISTER -> {
                    RegisterScreen(
                        onRegisterSuccess = {currentScreen = AppScreen.LOGIN},
                        onNavigateToLogin = {currentScreen = AppScreen.LOGIN}
                    )
                }

                AppScreen.MAP -> {
                    MapScreen(
                        initialFocusLocation = pendingMapFocusPoint,
                        onFocusConsumed = { pendingMapFocusPoint = null},
                        onSessionExpired = {
                            HazardMonitorService.dismissPrompt()
                            HazardMonitorService.currentUserNickname.value = null
                            tokenManager.clearToken()
                            currentScreen = AppScreen.LOGIN
                        },
                        onNavigateToProfile = {
                            currentScreen = AppScreen.PROFILE
                        },
                        onNavigateToForum = { report ->
                            forumTargetReport = report
                            currentScreen = AppScreen.FORUM
                        }
                    )
                }

                AppScreen.PROFILE -> {
                    ProfileScreen(
                        tokenManager = tokenManager,
                        onBackToMap = {currentScreen = AppScreen.MAP},
                        onLogout = {
                            HazardMonitorService.dismissPrompt()
                            HazardMonitorService.currentUserNickname.value = null
                            tokenManager.clearToken()
                            currentScreen = AppScreen.LOGIN
                        }
                    )
                }

                AppScreen.FORUM -> {
                    ForumScreen(
                        tokenManager = tokenManager,
                        initialReportFilter = forumTargetReport,
                        onBackToMap = {
                            forumTargetReport = null
                            currentScreen = AppScreen.MAP
                        },
                        onNavigateToReportOnMap = {lon, lat ->
                            forumTargetReport = null
                            pendingMapFocusPoint = Pair(lon, lat)
                            currentScreen = AppScreen.MAP
                        }
                    )
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    initialFocusLocation: Pair<Double, Double>? = null,
    onFocusConsumed: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToForum: (ReportResponse?) -> Unit = {}
    ) {
    val context = LocalContext.current
    val tokenManager = remember { TokenManager(context) }
    var currentCenter by remember { mutableStateOf<Point?>(null) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    val reportApi = remember { RetrofitClient.createReportApi(tokenManager) }
    var expiredReportIds by remember {mutableStateOf<Set<Long>>(emptySet())}
    var reports by remember { mutableStateOf<List<ReportResponse>>(emptyList()) }
    var refreshTrigger by remember { mutableStateOf(0) }
    var recenterTrigger by remember { mutableStateOf(0) }
    var currentBounds by remember { mutableStateOf<CoordinateBounds?>(null) }

    var currentZoom by remember { mutableStateOf(0.0)}
    var targetZoom by remember { mutableStateOf(0.0) }

    var searchQuery by remember { mutableStateOf("") }
    var searchedLocation by remember { mutableStateOf<Point?>(null) }
    var searchSuggestions by remember { mutableStateOf<List<android.location.Address>>(emptyList()) }
    var showSuggestions by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    var draftCategory by remember { mutableStateOf<CategoryResponse?>(null) }
    var draftDescription by remember {mutableStateOf("")}
    var showBottomSheet by remember { mutableStateOf(false) }
    var isPickingLocation by remember { mutableStateOf(false) }
    var customReportLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedReportForDetails by remember { mutableStateOf<ReportResponse?>(null) }
    var showFullReportDetials by remember { mutableStateOf(false) }
    var currentUserNickname by remember {mutableStateOf<String?>(null)}
    var currentUserRole  by remember { mutableStateOf("USER") }
    var draftImageBase64 by remember {mutableStateOf<String?>(null)}
    var mapCategories by remember {mutableStateOf<List<CategoryResponse>>(emptyList())}

    var selectedCategories by remember { mutableStateOf<Set<String>?>(null) }
    var showFilterDialog by remember {mutableStateOf(false)}
    var isOfflineMode by remember {mutableStateOf(false)}
    var pendingSyncCount by remember { mutableStateOf(0) }
    val promptReportId by HazardMonitorService.nearbyReportIdForPrompt.collectAsState()
    val lastUserGps by HazardMonitorService.lastKnownUserGps.collectAsState()
    val reportToPrompt = if (currentUserNickname != null){
        reports.find{
                it.id == promptReportId &&
                        it.authorNickname != currentUserNickname &&
                        it.id !in expiredReportIds &&
                        (selectedCategories == null || selectedCategories?.contains(it.categoryName) != false)
            }
    } else null

    val reportDao = remember { AppDataBase.getDatabase(context).reportDao() }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val locGranted =  permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (locGranted){
            hasLocationPermission = true
            ContextCompat.startForegroundService(
                context,
                Intent(context, HazardMonitorService::class.java)
            )
        }
    }
    LaunchedEffect(Unit) {
        if (!tokenManager.isTokenValid()){
            onSessionExpired()
            return@LaunchedEffect
        }
        val permsToRequest = mutableListOf<String>()
        if (!hasLocationPermission) {
            permsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED){
            permsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (permsToRequest.isNotEmpty()){
            permissionLauncher.launch(permsToRequest.toTypedArray())
        }
        if (hasLocationPermission){
            ContextCompat.startForegroundService(
                context,
                Intent(context, HazardMonitorService::class.java)
            )
        }
        try {
            val refreshed = reportApi.refreshToken()
            tokenManager.saveToken(refreshed.token)
            val me = reportApi.getCurrentUser()
            currentUserNickname = me.nickname
            HazardMonitorService.currentUserNickname.value = me.nickname
            currentUserRole = me.role
            d("MAP_ALERTS", "Odświeżono token JWT na kolejne 7 dni")
        } catch (e: retrofit2.HttpException){
            if (e.code() == 401 || e.code() == 403){
                onSessionExpired()
                return@LaunchedEffect
            }
        } catch (e: Exception){
            e("MAP_ALERTS", "Brak sieci do odświeżania tokenu: ${e.message}")
        }
        try {
            scheduleSyncWork(context)
            val remoteCategories = reportApi.getCategories()
            mapCategories = remoteCategories
            reportDao.insertCategories(
                remoteCategories.map { LocalCategory(it.id, it.name, it.description) }
            )
        } catch (e: Exception) {
            e("MAP_ALERTS", "Nie udało ssię wstępnie pobrać kategorii: ${e.message}")
            mapCategories = reportDao.getAllCategories().map { CategoryResponse(it.id, it.name, it.description) }
        }
    }
    LaunchedEffect(refreshTrigger, currentBounds) {
        val bounds = currentBounds
        if (bounds != null) {
            try {
                isOfflineMode = false
                val pendingReports = reportDao.getPendingReports()
                pendingSyncCount = pendingReports.size
                val activePendingIds = pendingReports.map { it.id }.toSet()

                val remoteReports = reportApi.getReportsInBoundingBox(
                    minLon = bounds.southwest.longitude(),
                    minLat = bounds.southwest.latitude(),
                    maxLon = bounds.northeast.longitude(),
                    maxLat = bounds.northeast.latitude(),
                )
                val mergedReports = (reports + remoteReports).associateBy { it.id }.values.toList()
                val remoteIds = remoteReports.map { it.id }.toSet()
                val disappearedInBounds = mergedReports.filter { r ->
                    r.id > 0 &&
                    r.lon >= bounds.southwest.longitude() && r.lon <= bounds.northeast.longitude() &&
                    r.lat >= bounds.southwest.latitude() && r.lat <= bounds.northeast.latitude() &&
                    r.id !in remoteIds
                }.map { it.id }
                disappearedInBounds.forEach { expiredId ->
                    reportDao.deleteReportById(expiredId)
                }
                val syncedPendingIds = mergedReports
                    .filter { it.id < 0 && it.id !in activePendingIds }
                    .map { it.id }
                val newExpiredIds = (expiredReportIds + disappearedInBounds + syncedPendingIds) - remoteIds

                reportDao.deleteSyncedReportsInBoundingBox(
                    minLon = bounds.southwest.longitude(),
                    minLat = bounds.southwest.latitude(),
                    maxLon = bounds.northeast.longitude(),
                    maxLat = bounds.northeast.latitude()
                )
                val localEntitles = remoteReports.map { report ->
                    LocalReport(
                        id = report.id,
                        description = report.description,
                        imageUrl = report.imageUrl,
                        lon = report.lon,
                        lat = report.lat,
                        categoryName = report.categoryName,
                        authorNickname = report.authorNickname,
                        radius = report.radius,
                        expiresAt = report.expiresAt,
                        locationName = report.locationName
                    )
                }
                reportDao.insertReports(localEntitles)

                if (mergedReports != reports || newExpiredIds != expiredReportIds){
                    reports = mergedReports
                    expiredReportIds = newExpiredIds
                    d("MAP_ALERTS", "Zaktualizowano raporty z BBOX (ONLINE): ${reports.size}")


                }

            }
            catch (e: kotlinx.coroutines.CancellationException){
                throw e
            }
            catch (e: Exception) {
                isOfflineMode = true
                pendingSyncCount = reportDao.getPendingReports().size
                e("MAP_ALERTS", "Błąd pobieranie raportów: ${e.message} -> Wczytuje z SQLite")

                val catchedReports = reportDao.getReportsInBoundingBox(
                    minLon = bounds.southwest.longitude(),
                    minLat = bounds.southwest.latitude(),
                    maxLon = bounds.northeast.longitude(),
                    maxLat = bounds.northeast.latitude()
                ).filter { !HazardMonitorService.isReportExpired(it.expiresAt) }
                val localMapped = catchedReports.map { local ->
                    ReportResponse(
                        id = local.id,
                        description = local.description,
                        imageUrl = local.imageUrl,
                        lon = local.lon,
                        lat = local.lat,
                        categoryName = local.categoryName,
                        authorNickname = local.authorNickname,
                        radius = local.radius,
                        expiresAt = local.expiresAt,
                        locationName = local.locationName
                    )

                }
                reports = (reports + localMapped).associateBy { it.id }.values.toList()
                d("MAP_ALERTS", "Wczytano z SQLite (OFFLINE) raportów: ${reports.size}")
            }
        }

    }
    LaunchedEffect(searchQuery) {
        if (searchQuery.length >= 3 && showSuggestions) {
            delay(400)
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val results = withContext(Dispatchers.IO) {
                    geocoder.getFromLocationName(searchQuery, 4)
                }
                searchSuggestions = results ?: emptyList()
            } catch (e: Exception) {
                searchSuggestions = emptyList()
            }
        } else {
            searchSuggestions = emptyList()
        }
    }
    LaunchedEffect(selectedCategories, expiredReportIds) {
        selectedReportForDetails?.let { selected ->
            val isFilteredOut = selectedCategories != null && selected.categoryName !in selectedCategories!!
            val isExpired = selected.id in expiredReportIds
            if ( isFilteredOut || isExpired){
                selectedReportForDetails = null
                showFullReportDetials = false
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        MapboxMap(
            modifier = Modifier.fillMaxSize()
        ) {

            selectedReportForDetails?.let { selected ->
                if (selected.radius > 0){
                    val (fillHex, borderHex) = getCategoryColors(selected.categoryName)
                    val circlePoints = remember(selected.id, selected.lon, selected.lat, selected.radius){
                        createCirclePolygon(selected.lon, selected.lat, selected.radius)
                    }
                    PolygonAnnotation(
                        points = circlePoints,
                        fillColorInt = parseColor(borderHex),
                        fillOpacity = 0.25,
                        fillOutlineColorInt = parseColor(borderHex)
                    )
                }
            }
            val clusters = remember(reports, expiredReportIds,selectedCategories, currentBounds, currentZoom){

                val filtered = reports.filter {
                    it.id !in expiredReportIds &&
                            (selectedCategories == null || selectedCategories?.contains(it.categoryName) != false)
                }

                clusterReports(filtered, currentBounds, currentZoom)
            }
            reports.forEach { report ->
                val cluster = clusters.find {it.reports.first().id == report.id}
                key(report.id) {
                    val currentCluster by rememberUpdatedState(cluster)
                    ViewAnnotation(
                        options = viewAnnotationOptions {
                            geometry(
                                if (cluster != null) fromLngLat(cluster.lon, cluster.lat)
                                else fromLngLat(0.0, -85.0)
                            )
                            visible(cluster != null)
                            allowOverlap(true)
                            allowOverlapWithPuck(true)
                            annotationAnchor {
                                anchor(ViewAnnotationAnchor.CENTER)
                            }
                        }
                    ) {
                        val activeCluster = currentCluster
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(width = 64.dp, height = 52.dp)
                        )
                        {
                            if (activeCluster != null) {
                                val count = activeCluster.reports.size
                                val (_, borderHex) = getCategoryColors(activeCluster.categoryName)
                                val isSelected = selectedReportForDetails != null && activeCluster.reports.any { it.id == selectedReportForDetails?.id }
                                val circeSize = if (isSelected) 44.dp else 38.dp

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 54.dp, height = 48.dp)
                                        .clickable {
                                            if (count > 1) {
                                                targetZoom = minOf(currentZoom + 2.5, 14.5)
                                                searchedLocation = fromLngLat(
                                                    activeCluster.lon,
                                                    activeCluster.lat
                                                )
                                            } else {
                                                val clickedReport = activeCluster.reports.first()
                                                if (selectedReportForDetails?.id == clickedReport.id) {
                                                    showFullReportDetials = true
                                                } else {
                                                    selectedReportForDetails = clickedReport
                                                    showFullReportDetials = false
                                                }
                                            }
                                        }
                                )   {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(circeSize)
                                            .background(Color(parseColor(borderHex)), CircleShape)
                                            .border(
                                                width = if (isSelected) 3.dp else 2.dp,
                                                color = if (isSelected) Color(0xFFFFB703) else Color.White,
                                                shape = CircleShape
                                            )
                                    ){
                                        Icon(
                                            imageVector = getCategoryVectorIcon(activeCluster.categoryName),
                                            contentDescription = activeCluster.categoryName,
                                            tint = Color.White,
                                            modifier = Modifier.size(if (isSelected) 24.dp else 20.dp)
                                        )
                                    }
                                    if (count > 1){
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .background(Color(0xFF1B4332), CircleShape)
                                                .border(1.5.dp, Color.White, CircleShape)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ){
                                            Text(
                                                text = "$count",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                            } else {
                                Spacer(modifier = Modifier.size(1.dp))
                            }
                        }
                    }
                }
            }
            MapEffect(Unit) { mapView ->
                mapViewRef = mapView
                var cameraDebounceJob: Job? = null

                fun syncCameraState(){
                    val cameraState = mapView.mapboxMap.cameraState
                    val newCenter = cameraState.center
                    val newZoom = cameraState.zoom

                    val centerMoved = currentCenter == null ||
                            abs(newCenter.latitude() - currentCenter!!.latitude()) > 0.0003 ||
                            abs(newCenter.longitude() - currentCenter!!.longitude()) > 0.0003
                    val zoomChanged = abs(newZoom - currentZoom) > 0.05

                    if (centerMoved || zoomChanged || currentBounds == null){
                        currentCenter = newCenter
                        currentZoom = newZoom
                        currentBounds = mapView.mapboxMap.coordinateBoundsForCamera(cameraState.toCameraOptions())
                    }
                }
                mapView.mapboxMap.loadStyle("mapbox://styles/skrilex/cmumom74t003901r1ebi487pf"){
                    syncCameraState()
                }
                mapView.mapboxMap.subscribeCameraChanged {
                    cameraDebounceJob?.cancel()
                    cameraDebounceJob = coroutineScope.launch {
                        delay(200)
                        syncCameraState()
                    }
                }
            }
            MapEffect(hasLocationPermission){ mapView ->
                if(hasLocationPermission){
                    mapView.location.updateSettings {
                        enabled = true
                    }
                    if (initialFocusLocation == null) {
                        mapView.viewport.transitionTo(
                            mapView.viewport.makeFollowPuckViewportState(),
                            mapView.viewport.makeImmediateViewportTransition(),
                        )
                    }
                }

            }
            MapEffect(recenterTrigger) { mapView ->
                if (recenterTrigger > 0 && hasLocationPermission) {
                    mapView.viewport.transitionTo(
                        mapView.viewport.makeFollowPuckViewportState(),
                        mapView.viewport.makeDefaultViewportTransition()
                    )
                }
            }
            MapEffect(searchedLocation, targetZoom) { mapView ->
                searchedLocation?.let { targetPoint ->
                    mapView.viewport.idle()

                    mapView.mapboxMap.easeTo(
                        CameraOptions.Builder()
                            .center(targetPoint)
                            .zoom(targetZoom)
                            .build(),
                        mapAnimationOptions {
                            duration (850)
                        }
                    )
                    searchedLocation = null
                }
            }
            MapEffect(initialFocusLocation) { mapView ->
                initialFocusLocation?.let { (lon, lat) ->
                    mapView.viewport.idle()
                    mapView.mapboxMap.easeTo(
                        CameraOptions.Builder()
                            .center(fromLngLat(lon,lat))
                            .zoom(14.5)
                            .build(),
                        mapAnimationOptions{
                            duration(850)
                        }
                    )
                    onFocusConsumed()
                }
            }

        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp, start = 24.dp, end = 24.dp)
                .fillMaxWidth()
        )
        {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        showSuggestions = true
                    },
                    placeholder = { Text("Szukaj szczytu lub miejscowości...", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Szukaj") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                searchSuggestions = emptyList()
                                showSuggestions = false
                                focusManager.clearFocus()
                            }) {
                                Text("✖", fontSize = 13.sp)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                )
                val isFilterActive = selectedCategories != null

                FloatingActionButton(
                    onClick = { showFilterDialog = true},
                    shape = RoundedCornerShape(50),
                    containerColor = if (isFilterActive) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(44.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Filtr",
                            tint = if (isFilterActive) Color.White else Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        if (isFilterActive){
                            Text(
                                text = "${selectedCategories?.size ?: 0}",
                                fontSize = 11.sp,
                                color = Color.White,
                                modifier = Modifier.padding(start = 2.dp)
                            )
                        }
                    }
                }

                FloatingActionButton(
                    onClick = { onNavigateToForum(null)},
                    shape = RoundedCornerShape(50),
                    containerColor = Color.White,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = "Forum",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                FloatingActionButton(
                    onClick = onNavigateToProfile,
                    shape = RoundedCornerShape(50),
                    containerColor = Color.White,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Person, contentDescription = "Profil", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (showSuggestions && searchSuggestions.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.background(Color.White)) {
                        searchSuggestions.forEach { address ->
                            val placeName =
                                address.getAddressLine(0) ?: address.featureName ?: searchQuery
                            Text(
                                text = "$placeName",
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable() {
                                        searchQuery = placeName
                                        showSuggestions = false
                                        searchSuggestions = emptyList()
                                        focusManager.clearFocus()
                                        targetZoom = 13.5
                                        searchedLocation =
                                            fromLngLat(address.longitude, address.latitude)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
            if (isOfflineMode || pendingSyncCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFEF6C00), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFEF6C00), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val statusText = when {
                        isOfflineMode && pendingSyncCount > 0 ->
                            "Tryb Offline - $pendingSyncCount zgłoszenie czeka na wysłanie"

                        isOfflineMode ->
                            "Tryb Offline - wyświetlam zapisane zgłoszenia w pamięci"

                        else ->
                            "Synchronizacja w tle ($pendingSyncCount w kolejce)"
                    }
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }
        }
        if (isPickingLocation) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(0.dp)
            ){
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(MaterialTheme.colorScheme.error, RoundedCornerShape(50))
                )
            }
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .background(Color.White)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Ustaw mapę tak, aby pinezka wskazywała zagrożenie", fontSize = 14.sp)
                    Spacer(modifier = Modifier.padding(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    )
                    {
                        OutlinedButton(
                            onClick = {
                                isPickingLocation = false
                                showBottomSheet = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Anuluj")
                        }

                        Button(
                            onClick = {
                                val map = mapViewRef?.mapboxMap
                                val exactCenter = map?.cameraState?.center ?: currentCenter
                                exactCenter?.let { center ->
                                    customReportLocation = Pair(center.latitude(), center.longitude())
                                    currentCenter = center
                                }
                                if (map != null){
                                    currentZoom = map.cameraState.zoom
                                    currentBounds = map.coordinateBoundsForCamera(map.cameraState.toCameraOptions())
                                }
                                isPickingLocation = false
                                showBottomSheet = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Zatwierdź punkt")
                        }
                    }
                }
            }
        }
        else if (reportToPrompt != null){
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .background(Color.White)
                        .padding(16.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            CategoryIconBadge(categoryName = reportToPrompt.categoryName, size = 38.dp)

                            Column {
                                Text(
                                    text = "W pobliżu: ${reportToPrompt.categoryName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Czy to utrudnienie nadal występuje?",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        IconButton(
                            onClick = { HazardMonitorService.dismissPrompt() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Text("✖", fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val gps = lastUserGps
                                if (gps == null) {
                                    Toast.makeText(context, "Brak sygnału GPS", Toast.LENGTH_SHORT)
                                        .show()
                                    return@Button
                                }
                                coroutineScope.launch {
                                    try {
                                        val res = reportApi.voteReport(
                                            reportId = reportToPrompt.id,
                                            isConfirmed = true,
                                            lon = gps.second,
                                            lat = gps.first
                                        )
                                        Toast.makeText(
                                            context, res["message"] ?: "Potwierdzono!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        HazardMonitorService.dismissPrompt()
                                        refreshTrigger++
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            extractApiError(e),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                        ) {
                            Text("Potwierdzam")
                        }

                        Button(
                            onClick = {
                                val gps = lastUserGps
                                if (gps == null) {
                                    Toast.makeText(context, "Brak sygnału GPS", Toast.LENGTH_SHORT)
                                        .show()
                                    return@Button
                                }
                                coroutineScope.launch {
                                    try {
                                        val res = reportApi.voteReport(
                                            reportId = reportToPrompt.id,
                                            isConfirmed = false,
                                            lon = gps.second,
                                            lat = gps.first
                                        )
                                        Toast.makeText(
                                            context, res["message"] ?: "Zanegowano!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        HazardMonitorService.dismissPrompt()
                                        refreshTrigger++
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            extractApiError(e),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Zaneguj")
                        }
                    }
                }
            }
        }
        else if (selectedReportForDetails != null){
            val selected = selectedReportForDetails!!
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
                    .fillMaxWidth()
                    .clickable{ showFullReportDetials = true},
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ){
                    CategoryIconBadge(categoryName = selected.categoryName, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selected.categoryName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Text(
                            text = if (selected.description.isNotBlank()) selected.description
                            else "Kliknij, aby zobaczyć szczegóły",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = { showFullReportDetials = true }
                    ) {
                        Text("Szczegóły", fontSize = 12.sp)
                    }
                    IconButton(
                        onClick = {
                            selectedReportForDetails = null
                            showFullReportDetials = false
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Text("✖", fontSize = 14.sp)
                    }
                }
            }
        }
        else {
            FloatingActionButton(
                onClick = { recenterTrigger++ },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(32.dp),
                containerColor = Color.White
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Moja lokalizacja", tint = MaterialTheme.colorScheme.primary)
            }
            FloatingActionButton(
                onClick = {
                    customReportLocation = null
                    draftCategory = null
                    draftImageBase64 = null
                    draftDescription = ""
                    showBottomSheet = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(32.dp)
            ) {
                Text("+ Zgłoś")
            }

        }
        if (showFilterDialog){
            AlertDialog(
                onDismissRequest = { showFilterDialog = false},
                title = { Text("Filtruj zagrożenia")},
                text = {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = {
                                selectedCategories = null
                                HazardMonitorService.activeCategoryFilter.value = null
                            }) {
                                Text("Zaznacz wszystkie", fontSize = 12.sp)
                            }
                            TextButton(onClick = {
                                selectedCategories = emptySet()
                                HazardMonitorService.activeCategoryFilter.value = emptySet()
                            }) {
                                Text("Odznacz wszystkie", fontSize = 12.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        mapCategories.forEach { cat ->
                            val isChecked = selectedCategories == null || selectedCategories?.contains(cat.name) != false
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val currentSet = selectedCategories
                                            ?: mapCategories.map {it.name}.toSet()
                                        val newSet = if (cat.name in currentSet) {
                                            currentSet - cat.name
                                        } else {
                                            currentSet + cat.name
                                        }

                                        selectedCategories = if (newSet.size == mapCategories.size) null else
                                            newSet
                                        HazardMonitorService.activeCategoryFilter.value = selectedCategories
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                CategoryIconBadge(categoryName = cat.name, size = 28.dp)
                                Text(
                                    text = cat.name,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(start = 10.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showFilterDialog = false} ) {
                        Text("Gotowe")
                    }
                }
            )
        }
    }
    if (showBottomSheet){
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            sheetState = sheetState
        ) {
            AddReportForm(
                tokenManager = tokenManager,
                customLocation = customReportLocation,
                initialCategory = draftCategory,
                initialDesciption = draftDescription,
                initialImageBase64 = draftImageBase64,
                onPickLocationOnMap = { savedCat, savedDesc, savedImg ->
                    draftCategory = savedCat
                    draftDescription = savedDesc
                    draftImageBase64 = savedImg
                    showBottomSheet = false
                    mapViewRef?.viewport?.idle()
                    isPickingLocation = true
                },
                onFormSubmitted = {
                    showBottomSheet = false
                    customReportLocation = null
                    draftCategory = null
                    draftDescription = ""
                    draftImageBase64 = null
                    refreshTrigger++
                }
            )
        }
    }
    if (selectedReportForDetails != null && showFullReportDetials){
        ModalBottomSheet(
            onDismissRequest = { showFullReportDetials = false}
        ) {
            ReportDetailsSheet(
                report = selectedReportForDetails!!,
                tokenManager = tokenManager,
                currentUserNickname = currentUserNickname,
                isAdmin = (currentUserRole == "ADMIN"),
                onOpenForumForReport = { report ->
                    showFullReportDetials = false
                    onNavigateToForum(report)
                },
                onVoteFinished = {
                    showFullReportDetials = false
                    selectedReportForDetails = null
                    refreshTrigger++
                }
            )
        }
    }
}


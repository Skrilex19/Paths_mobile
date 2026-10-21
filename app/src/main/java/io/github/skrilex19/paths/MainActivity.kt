package io.github.skrilex19.paths

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color.parseColor
import android.location.Geocoder
import com.mapbox.geojson.Point
import android.os.Bundle
import android.util.Log.d
import android.util.Log.e
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.Transparent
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
import com.mapbox.maps.plugin.locationcomponent.location
import com.mapbox.maps.plugin.viewport.viewport
import com.mapbox.maps.viewannotation.annotationAnchor
import com.mapbox.maps.viewannotation.geometry
import com.mapbox.maps.viewannotation.viewAnnotationOptions
import io.github.skrilex19.paths.local.AppDataBase
import io.github.skrilex19.paths.local.LocalCategory
import io.github.skrilex19.paths.local.LocalReport
import io.github.skrilex19.paths.local.scheduleSyncWork
import io.github.skrilex19.paths.network.ReportResponse
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.ui.AddReportForm
import io.github.skrilex19.paths.ui.LoginScreen
import io.github.skrilex19.paths.ui.RegisterScreen
import io.github.skrilex19.paths.ui.ReportDetailsSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.lang.Math.toRadians
import java.util.Locale
import kotlin.math.*


enum class AppScreen{
    LOGIN, REGISTER, MAP
}
data class ReportCluster(
    val categoryName: String,
    val lon: Double,
    val lat: Double,
    val reports: List<ReportResponse>
)
fun clusterReports(reports: List<ReportResponse>, bounds: CoordinateBounds?): List<ReportCluster>{
    if (bounds == null || reports.isEmpty()) return emptyList()

    val lonThreshold = abs(bounds.northeast.longitude() - bounds.southwest.longitude()) * 0.08
    val latThreshold = abs(bounds.northeast.latitude() - bounds.southwest.latitude()) * 0.08

    val clusters = mutableListOf<ReportCluster>()
    val usedReportIds = mutableSetOf<Long>()

    for (report in reports) {
        if (report.id in usedReportIds) continue
        val nearbySameCategory = reports.filter { other ->
            other.id !in usedReportIds && other.categoryName == report.categoryName && abs(other.lon - report.lon) <= lonThreshold && abs(other.lat - report.lat) <= latThreshold }

        nearbySameCategory.forEach { usedReportIds.add(it.id) }

        clusters.add(
            ReportCluster(
                categoryName = report.categoryName,
                lon = report.lon,
                lat = report.lat,
                reports = nearbySameCategory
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
        "śnieg" -> Pair("#E1F5FE", "#0288D1")
        "Mgła" -> Pair("#CFD8DC", "#455A64")
        "Deszcz" -> Pair("#BBDEFB", "#1565C0")
        "Burza" -> Pair("#E1BEE7", "#6A1B9A")
        else -> Pair("#FFECB3", "#FF8F00")
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val tokenManager = TokenManager(this)

        setContent {
            var currentScreen by remember {
                mutableStateOf(if (tokenManager.getToken() != null) AppScreen.MAP else AppScreen.LOGIN)
            }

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
                    MapScreen()
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(){
    val context = LocalContext.current
    val tokenManager = remember { TokenManager(context) }

    val reportApi = remember { RetrofitClient.createReportApi(tokenManager) }
    var reports by remember { mutableStateOf<List<ReportResponse>>(emptyList()) }
    var refreshTrigger by remember { mutableStateOf(0) }
    var recenterTrigger by remember { mutableStateOf(0) }
    var currentBounds by remember { mutableStateOf<CoordinateBounds?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var searchedLocation by remember { mutableStateOf<Point?>(null)}
    var searchSuggestions by remember { mutableStateOf<List<android.location.Address>>(emptyList()) }
    var showSuggestions by remember { mutableStateOf(false)}
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedReportForDetails by remember { mutableStateOf<ReportResponse?>(null) }

    val reportDao = remember { AppDataBase.getDatabase(context).reportDao() }

    var hasLocationPermission by remember { mutableStateOf(
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    ) }
    var permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        hasLocationPermission = isGranted
    }
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        try {
            scheduleSyncWork(context)
            val remoteCategories = reportApi.getCategories()
            reportDao.insertCategories(
                remoteCategories.map { LocalCategory(it.id,it.name,it.description) }
            )
        } catch (e: Exception){
            e("MAP_ALERTS", "Nie udało ssię wstępnie pobrać kategorii: ${e.message}")
        }
    }
    LaunchedEffect(refreshTrigger, currentBounds) {
        val bounds = currentBounds
        if (bounds != null) {
            try {
                val remoteReports = reportApi.getReportsInBoundingBox(
                    minLon = bounds.southwest.longitude(),
                    minLat = bounds.southwest.latitude(),
                    maxLon = bounds.northeast.longitude(),
                    maxLat = bounds.northeast.latitude(),
                )
                reports = remoteReports
                d("MAP_ALERTS", "Pobrano z BBOX (ONLINE) raportów: ${reports.size}")

                val localEntitles = remoteReports.map {report ->
                    LocalReport(
                        id = report.id,
                        description = report.description,
                        imageUrl = report.imageUrl,
                        lon = report.lon,
                        lat = report.lat,
                        categoryName = report.categoryName,
                        authorNickname = report.authorNickname,
                        radius = report.radius
                    )
                }
                reportDao.insertReports(localEntitles)
            } catch (e: Exception) {
                e("MAP_ALERTS", "Błąd pobieranie raportów: ${e.message} -> Wczytuje z SQLite")

                val catchedReports = reportDao.getReportsInBoundingBox(
                    minLon = bounds.southwest.longitude(),
                    minLat = bounds.southwest.latitude(),
                    maxLon = bounds.northeast.longitude(),
                    maxLat = bounds.northeast.latitude()
                )
                reports = catchedReports.map { local ->
                    ReportResponse(
                        id = local.id,
                        description = local.description,
                        imageUrl = local.imageUrl,
                        lon = local.lon,
                        lat = local.lat,
                        categoryName = local.categoryName,
                        authorNickname = local.authorNickname,
                        radius = local.radius
                    )

                }
                d("MAP_ALERTS", "Wczytano z SQLite (OFFLINE) raportów: ${reports.size}")
            }
        }

    }
    LaunchedEffect(searchQuery) {
        if (searchQuery.length >= 3 && showSuggestions){
            delay(400)
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val results = withContext(Dispatchers.IO){
                    geocoder.getFromLocationName(searchQuery, 4)
                }
                searchSuggestions = results ?: emptyList()
            } catch (e : Exception){
                searchSuggestions = emptyList()
            }
        }
        else{
            searchSuggestions = emptyList()
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        MapboxMap(
            modifier = Modifier.fillMaxSize()
        ) {

            selectedReportForDetails?.let { selected ->
                if (selected.radius > 0) {
                    val (fillHex,borderHex) = getCategoryColors(selected.categoryName)
                    PolygonAnnotation(
                        points = createCirclePolygon(selected.lon, selected.lat, selected.radius),
                        fillColorInt = parseColor(borderHex),
                        fillOpacity = 0.25,
                        fillOutlineColorInt = parseColor(borderHex)
                    )
                }
            }

            val cluster = clusterReports(reports, currentBounds)
            cluster.forEach { cluster ->
                key(cluster.categoryName, cluster.lon, cluster.lat) {
                    ViewAnnotation(
                        options = viewAnnotationOptions {
                            geometry(fromLngLat(cluster.lon, cluster.lat))
                            allowOverlap(true)
                            allowOverlapWithPuck(true)
                            annotationAnchor {
                                anchor(ViewAnnotationAnchor.BOTTOM)
                            }
                        }
                    ) {
                        val icon = getCategoryIcon(cluster.categoryName)
                        val count = cluster.reports.size
                        val (fillHex, borderHex) = getCategoryColors(cluster.categoryName)
                        val isSelected = selectedReportForDetails != null && cluster.reports.any {it.id == selectedReportForDetails?.id}

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .background(
                                    color = if (isSelected) Color(parseColor(fillHex)) else Color.White,
                                    shape = RoundedCornerShape(50)
                                )
                                .border(
                                    width = if(isSelected) 2.5.dp else 1.5.dp,
                                    color = if(isSelected) Color(parseColor(borderHex)) else MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(50)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .clickable{
                                    selectedReportForDetails = cluster.reports.first()
                                }
                        )
                        {
                            Text(
                                text = if (count > 1) "$icon $count" else icon,
                                fontSize = 22.sp
                            )
                        }
                    }
                }
            }
            MapEffect(Unit) { mapView ->
                mapView.mapboxMap.loadStyle("mapbox://styles/skrilex/cmumom74t003901r1ebi487pf")

                if (hasLocationPermission) {
                    mapView.location.updateSettings {
                        enabled = true
                    }
                    mapView.viewport.transitionTo(
                        mapView.viewport.makeFollowPuckViewportState(),
                        mapView.viewport.makeImmediateViewportTransition(),
                    )

                }
                mapView.mapboxMap.subscribeMapIdle {
                    val cameraOptions = mapView.mapboxMap.cameraState.toCameraOptions()
                    currentBounds = mapView.mapboxMap.coordinateBoundsForCamera(cameraOptions)
                }
            }
            MapEffect(recenterTrigger) { mapView ->
                if (recenterTrigger > 0 && hasLocationPermission){
                    mapView.viewport.transitionTo(
                        mapView.viewport.makeFollowPuckViewportState(),
                        mapView.viewport.makeDefaultViewportTransition()
                    )
                }
            }
            MapEffect(searchedLocation) { mapView ->
                searchedLocation?.let { targetPoint ->
                    mapView.viewport.idle()

                    mapView.mapboxMap.setCamera(
                        CameraOptions.Builder()
                            .center(targetPoint)
                            .zoom(13.5)
                            .build()

                    )
                }
            }

        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp, start = 16.dp, end = 16.dp)
                .fillMaxWidth()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    showSuggestions = true
                },
                placeholder = { Text("Szukaj szczytu lub miejscowości...", fontSize = 14.sp)},
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                ),
                leadingIcon = {Text("\uD83D\uDD0D", fontSize = 16.sp)},
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            searchSuggestions = emptyList()
                            showSuggestions = false
                            focusManager.clearFocus()
                        }) {
                            Text("✖", fontSize = 14.sp)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (showSuggestions && searchSuggestions.isNotEmpty()){
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ){
                    Column(modifier = Modifier.background(Color.White)){
                        searchSuggestions.forEach { address ->
                            val placeName = address.getAddressLine(0) ?: address.featureName ?: searchQuery
                            Text(
                                text = "$placeName",
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(){
                                        searchQuery = placeName
                                        showSuggestions = false
                                        searchSuggestions = emptyList()
                                        focusManager.clearFocus()
                                        searchedLocation = fromLngLat(address.longitude, address.latitude)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {recenterTrigger++},
            modifier = Modifier
                .align (Alignment.BottomStart)
                .padding(32.dp),
            containerColor = Color.White
        ) {
            Text("\uD83C\uDFAF", fontSize = 22.sp)
    }
        FloatingActionButton(
            onClick = {showBottomSheet = true},
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(32.dp)
        ) {
            Text("+ Zgłoś")
        }
    }
    if (showBottomSheet){
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            sheetState = sheetState
        ) {
            AddReportForm(
                tokenManager = tokenManager,
                onFormSubmitted = {
                    showBottomSheet = false
                    refreshTrigger++
                }
            )
        }
    }
    if (selectedReportForDetails != null){
        ModalBottomSheet(
            onDismissRequest = { selectedReportForDetails = null},
            scrimColor = Transparent
        ) {
            ReportDetailsSheet(
                report = selectedReportForDetails!!,
                tokenManager = tokenManager,
                onVoteFinished = {
                    selectedReportForDetails = null
                    refreshTrigger++
                }
            )
        }
    }
}


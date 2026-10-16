package io.github.skrilex19.paths

import android.Manifest
import android.R
import android.R.attr.enabled
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.sp

import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.MapEffect
import com.mapbox.maps.extension.compose.annotation.ViewAnnotation
import com.mapbox.maps.plugin.locationcomponent.location
import com.mapbox.maps.plugin.viewport.viewport
import com.mapbox.maps.viewannotation.annotationAnchor
import com.mapbox.maps.viewannotation.geometry
import com.mapbox.maps.viewannotation.viewAnnotationOptions
import io.github.skrilex19.paths.network.ReportResponse
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.ui.AddReportForm
import io.github.skrilex19.paths.ui.LoginScreen
import io.github.skrilex19.paths.ui.RegisterScreen
import io.github.skrilex19.paths.ui.ReportDetailsSheet


enum class AppScreen{
    LOGIN, REGISTER, MAP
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

    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedReportForDetails by remember { mutableStateOf<ReportResponse?>(null) }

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
    }
    LaunchedEffect(hasLocationPermission, refreshTrigger) {
        if (hasLocationPermission) {
            try {
                reports = reportApi.getNearbyReports(lon = 18.9951, lat = 49.7399, radius = 50000.0)
                android.util.Log.d("MAP_ALERTS", "Pobrano raportów: ${reports.size}")
            } catch (e: Exception) {
                android.util.Log.e("MAP_ALERTS", "Błąd pobieranie raportów: ${e.message}")
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        MapboxMap(
            modifier = Modifier.fillMaxSize()
        ) {
            MapEffect(Unit) { mapView ->
                mapView.mapboxMap.loadStyle("mapbox://styles/skrilex/cmumom74t003901r1ebi487pf")

                if (hasLocationPermission) {
                    mapView.location.updateSettings {
                        enabled = true
                    }
                    mapView.viewport.transitionTo(
                        mapView.viewport.makeFollowPuckViewportState(),
                        mapView.viewport.makeImmediateViewportTransition()

                    )
                }
            }
            reports.forEach { report ->
                ViewAnnotation(
                    options = viewAnnotationOptions {
                        geometry(com.mapbox.geojson.Point.fromLngLat(report.lon, report.lat))
                        allowOverlap(true)
                        allowOverlapWithPuck(true)
                        annotationAnchor {
                            anchor(com.mapbox.maps.ViewAnnotationAnchor.BOTTOM)
                        }
                    }
                ) {
                    Text(
                        text = "⚠\uFE0F",
                        fontSize = 28.sp,
                        modifier = Modifier.clickable {
                            selectedReportForDetails = report
                        }
                    )

                }
            }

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
            onDismissRequest = { selectedReportForDetails = null}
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


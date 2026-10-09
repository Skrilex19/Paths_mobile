package io.github.skrilex19.paths

import android.Manifest
import android.R.attr.enabled
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat


import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.MapEffect
import com.mapbox.maps.plugin.locationcomponent.location
import com.mapbox.maps.plugin.viewport.viewport
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.ui.LoginScreen
import io.github.skrilex19.paths.ui.RegisterScreen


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

@Composable
fun MapScreen(){
    val context = LocalContext.current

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
    MapboxMap (
        modifier = Modifier.fillMaxSize()
    ){
        MapEffect(Unit) { mapView -> mapView.mapboxMap.loadStyle("mapbox://styles/skrilex/cmumom74t003901r1ebi487pf")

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
    }
}


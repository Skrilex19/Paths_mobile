package io.github.skrilex19.paths.ui


import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mapbox.maps.extension.style.style
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.network.CategoryResponse
import io.github.skrilex19.paths.network.ReportRequest
import kotlinx.coroutines.launch
import java.nio.file.WatchEvent
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusModifier
import androidx.compose.ui.layout.ContentScale
import io.github.skrilex19.paths.getCategoryIcon
import io.github.skrilex19.paths.local.LocalCategory
import io.github.skrilex19.paths.local.LocalReport
import io.github.skrilex19.paths.local.scheduleSyncWork
import io.github.skrilex19.paths.CategoryIconBadge
import java.io.ByteArrayOutputStream
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material3.ExposedDropdownMenuAnchorType


@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddReportForm (tokenManager: TokenManager, customLocation: Pair<Double, Double>? = null, initialCategory: CategoryResponse? = null, initialDesciption: String = "", initialImageBase64: String? = null, onPickLocationOnMap: (CategoryResponse?, String, String?) -> Unit, onFormSubmitted: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val reportApi = remember { RetrofitClient.createReportApi(tokenManager) }
    val reportDao = remember { io.github.skrilex19.paths.local.AppDataBase.getDatabase(context).reportDao()}
    var categories by remember { mutableStateOf<List<CategoryResponse>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf<CategoryResponse?>(initialCategory) }
    var expandedDropdown by remember { mutableStateOf(false) }

    var description by remember { mutableStateOf(initialDesciption) }
    var isLoading by remember { mutableStateOf(true) }

    val fusedLocationClient = remember { com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)}

    var userLocation by remember (customLocation) { mutableStateOf<Pair<Double, Double>?>(customLocation) }
    var isLocationLoading by remember (customLocation) { mutableStateOf(customLocation == null) }

    var imageBase64 by remember {mutableStateOf<String?>(initialImageBase64)}
    var locationName by remember { mutableStateOf("") }
    var isResolvingLocation by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            imageBase64 = bitmapToBase64(bitmap)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if ( uri != null){
            try {
                context.contentResolver.openInputStream(uri)?.use {inputStream ->
                    val bitmap = BitmapFactory.decodeStream(inputStream)
                    if (bitmap != null){
                        imageBase64 = bitmapToBase64(bitmap)
                    }
                }
            } catch (e: Exception){
                Toast.makeText(context, "Nie udało się wczytać zdjęcia", Toast.LENGTH_SHORT).show()
            }
        }
    }
    LaunchedEffect(Unit) {
        try {
            val remoteCategories = reportApi.getCategories()
            categories = remoteCategories
            reportDao.insertCategories(
                remoteCategories.map { LocalCategory(it.id, it.name, it.description)}
            )
            isLoading = false
        } catch (e: Exception) {
            val localCategories = reportDao.getAllCategories()
            categories = localCategories.map { CategoryResponse(it.id, it.name, it.description) }
            isLoading = false
        }
        if (customLocation == null){
            try {
                fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    null
                ).addOnSuccessListener {location ->
                    if (location != null){
                        userLocation = Pair(location.latitude, location.longitude)
                    }
                    isLocationLoading = false
                }.addOnFailureListener {
                    isLocationLoading = false
                }
            } catch (e: SecurityException) {
                isLocationLoading = false

            }}
    }
    LaunchedEffect(userLocation) {
        val loc = userLocation ?: return@LaunchedEffect
        isResolvingLocation = true
        try {
            val res = reportApi.resolveLocation(lon = loc.second, lat = loc.first)
            val detected = res["locationName"] ?: ""
            if (detected.isNotBlank()){
                locationName = detected
            }
        } catch (_: Exception){}
        finally {
            isResolvingLocation = false
        }
    }

    Column(modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(16.dp)
        .padding(bottom = 24.dp)
    ) {
        Text("Dodaj nowe zgłoszenie", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            CircularProgressIndicator()
        } else {
            ExposedDropdownMenuBox(
                expanded = expandedDropdown,
                onExpandedChange = { expandedDropdown = !expandedDropdown }
            ) {
                OutlinedTextField(
                    value = selectedCategory?.name ?: "Wybierz kategorie",
                    onValueChange = {},
                    readOnly = true,
                    leadingIcon = selectedCategory?.let { cat->
                        { CategoryIconBadge(categoryName = cat.name, size = 28.dp)}
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = expandedDropdown,
                    onDismissRequest = { expandedDropdown = false }
                ) {
                    categories.forEach { category ->
                        DropdownMenuItem(
                            leadingIcon = {CategoryIconBadge(categoryName = category.name, size = 28.dp)},
                            text = { Text(category.name) },
                            onClick = {
                                selectedCategory = category
                                expandedDropdown = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Opis zagrożenia (opcjonalnie)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {cameraLauncher.launch(null)},
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Zrób zdjęcie")
                }
                OutlinedButton(
                    onClick = {galleryLauncher.launch("image/*")},
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Z galerii")
                }
            }

            imageBase64?.let { encoded ->
                val previewBitmap = remember(encoded) { base64ToBitmap(encoded)}
                if (previewBitmap != null){
                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Podgląd zdjęcia",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                        )
                    OutlinedButton(
                        onClick = { imageBase64 = null},
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Usuń zdjęcie")
                    }

                }
            }


            if(isLocationLoading) {
                Text("Ustalanie pozycji GPS", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            } else if (userLocation != null){
                Text("Pozycja zgloszenia: ${String.format("%.4f", userLocation!!.first)}, ${String.format("%.4f",userLocation!!.second)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            else{
                Text("Nie udało się ustalić pozycji GPS", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = locationName,
                onValueChange = { locationName = it},
                label = {
                    Text(
                        if (isResolvingLocation) "Wykrywanie miejsca / szczytu..."
                        else "Miejsce / szczyt (opcjonalnie)"
                    )
                },
                placeholder = { Text("np. Klimczok, szlak czerwony")},
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onPickLocationOnMap(selectedCategory,description, imageBase64)},
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (customLocation != null) "Zmień wybrany punkt na mapie" else "Wybierz inne miejsce na mapie")
            }


            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (selectedCategory == null) {
                        Toast.makeText(context, "Musisz wybrać kategorię!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (userLocation == null) {
                        Toast.makeText(context, "Czekam na sygnał GPS", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    coroutineScope.launch {
                        try {
                            val request = ReportRequest(
                                description = description,
                                imageUrl = imageBase64,
                                lon = userLocation!!.second,
                                lat = userLocation!!.first,
                                categoryId = selectedCategory!!.id,
                                locationName = locationName.trim().ifBlank { null }
                            )
                            val response = reportApi.addReport(request)
                            Toast.makeText(
                                context,
                                "Dodano: ${response["message"]}",
                                Toast.LENGTH_LONG
                            ).show()
                            onFormSubmitted()
                        } catch (e: Exception) {
                            val offlineReportRequest = LocalReport(
                                id = -System.currentTimeMillis(),
                                description = description,
                                imageUrl = imageBase64,
                                lon = userLocation!!.second,
                                lat = userLocation!!.first,
                                categoryName = selectedCategory!!.name,
                                authorNickname = "Lokalnie (pending_sync)",
                                radius = 100,
                                categoryId = selectedCategory!!.id,
                                pendingSync = true,
                                locationName = locationName.trim().ifBlank { null }
                            )
                            reportDao.insertSingleReport(offlineReportRequest)
                            scheduleSyncWork(context)

                            Toast.makeText(
                                context,
                                "Brak sieci! Zapisano lokalnie (pending_sync)",
                                Toast.LENGTH_LONG
                            ).show()
                            onFormSubmitted()

                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Wyślij zgłoszenie")
            }
        }
    }
}
fun bitmapToBase64(bitmap: Bitmap): String {
    val maxDimension = 1200
    val ratio = minOf(
        maxDimension.toFloat() / bitmap.width,
        maxDimension.toFloat() /bitmap.height,
        1.0f
    )
    val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)

    val outputStream = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
    val bytes = outputStream.toByteArray()
    return Base64.encodeToString(bytes, Base64.NO_WRAP)
}

fun base64ToBitmap(base64Str: String): Bitmap?{
    return try {
        val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
    } catch (e: Exception){
        null
    }
}
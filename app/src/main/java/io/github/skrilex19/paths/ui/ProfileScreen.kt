package io.github.skrilex19.paths.ui

import android.R
import android.annotation.SuppressLint
import android.util.Log.e
import android.widget.Switch
import android.widget.Toast
import androidx.compose.material3.TabRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.skrilex19.paths.getCategoryIcon
import io.github.skrilex19.paths.network.Toggle2faRequest
import io.github.skrilex19.paths.network.ReportResponse
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.network.UserProfileResponse
import io.github.skrilex19.paths.CategoryIconBadge
import kotlin.collections.emptyList
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Switch
import androidx.compose.ui.focus.focusModifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.TextUnit
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import io.github.skrilex19.paths.local.AppDataBase
import io.github.skrilex19.paths.local.HazardMonitorService
import io.github.skrilex19.paths.network.extractApiError
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@SuppressLint("MissingPermission")
@Composable
fun ProfileScreen(
    tokenManager: TokenManager,
    onBackToMap: () -> Unit,
    onLogout: () -> Unit
) {
    val reportApi = remember { RetrofitClient.createReportApi(tokenManager) }
    var selectedTab by remember { mutableStateOf(0) }
    var userProfile by remember { mutableStateOf<UserProfileResponse?>(null) }
    var myReports by remember { mutableStateOf<List<ReportResponse>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val reportDao = remember { AppDataBase.getDatabase(context).reportDao() }
    var reportToEdit by remember { mutableStateOf<ReportResponse?>(null) }
    var editedDescription by remember { mutableStateOf("") }
    var allAdminReports by remember { mutableStateOf<List<ReportResponse>>(emptyList())}
    var showAboutDialog by remember { mutableStateOf(false) }
    var changePasswordStep by remember { mutableStateOf(1) }
    var changePasswordCode by remember { mutableStateOf("") }

    var is2faEnabled by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteAccountPassword by remember { mutableStateOf("") }
    var show2faConfirmDialog by remember { mutableStateOf(false) }
    var pending2faValue by remember { mutableStateOf(false) }
    var toggle2faCode by remember { mutableStateOf("") }
    var nearbyActiveUsers by remember { mutableStateOf<Int?>(null) }
    var isOffline by remember { mutableStateOf(false) }
    BackHandler { onBackToMap()}

    LaunchedEffect(Unit) {
        try {
            val profile = reportApi.getCurrentUser()
            userProfile = profile
            is2faEnabled = profile.twoFactorEnabled
            myReports = reportApi.getMyReports()
            if (profile.role == "ADMIN"){
                allAdminReports = reportApi.getAllReportsForAdmin()
            }
            val knownGps = HazardMonitorService.lastKnownUserGps.value
            if (knownGps != null){
                try {
                    val nearbyRes = reportApi.getNearbyActiveUsers(lon = knownGps.second, lat = knownGps.first)
                    nearbyActiveUsers = nearbyRes.activeUsers
                } catch (_: Exception){

                }
            } else{
                try {
                    LocationServices.getFusedLocationProviderClient(context)
                        .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                        .addOnSuccessListener { loc ->
                            if (loc != null){
                                coroutineScope.launch {
                                    try {
                                        val nearbyRes = reportApi.getNearbyActiveUsers(lon = loc.longitude, lat = loc.latitude)
                                        nearbyActiveUsers = nearbyRes.activeUsers
                                    } catch (_: Exception){

                                    }
                                }
                            }
                        }
                } catch (_: SecurityException){
                }
            }
        } catch (e: Exception) {
            if (e is java.io.IOException) isOffline = true
            e("PROFILE", "Błąd pobierania profilu: ${e.message}")
        } finally {
            isLoading = false
        }

    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 48.dp, start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PathsAppLogo(size = 36.dp)
                Text(
                    text = "Twój Profil",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            OutlinedButton(onClick = onBackToMap) {
                Text("Wróć do mapy")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Dane konta") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Moje zgłoszenia (${myReports.size})") }
            )
            if (userProfile?.role == "ADMIN"){
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Admin (${allAdminReports.size})")}
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(72.dp)
                                .background(
                                    MaterialTheme.colorScheme.primary,
                                    RoundedCornerShape(50)
                                )
                        ) {
                            Text(
                                text = userProfile?.nickname?.firstOrNull()?.uppercase() ?: "U",
                                color = Color.White,
                                fontSize = 28.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = userProfile?.nickname ?: "Nieznany użytkownik",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = userProfile?.email ?: "Brak adresu e-mail",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = when{
                                nearbyActiveUsers != null -> "Aktywni turyści w okolicy (10km): $nearbyActiveUsers"
                                isOffline -> "Aktywni turyści w okolicy: tryb offline"
                                else -> "Aktywni turyści w okolicy (10km): ustalanie GPS..."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Liczba wysłanych zgłoszeń: ${myReports.size}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Logowanie dwuetapowe (2FA)",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Kod jednorazowy na e-mail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                            Switch(
                                checked = is2faEnabled,
                                onCheckedChange = { newValue ->
                                    coroutineScope.launch {
                                        try {
                                            val res = reportApi.requesToggle2faCode()
                                            pending2faValue = newValue
                                            toggle2faCode = ""
                                            show2faConfirmDialog = true
                                            Toast.makeText(
                                                context,
                                                res["message"]?.toString() ?: "Wysłano kod na e-mail",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } catch (e: Exception){
                                            Toast.makeText(context, extractApiError(e), Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            currentPassword = ""
                            newPassword = ""
                            confirmNewPassword = ""
                            showChangePasswordDialog = true
                            changePasswordStep = 1
                            changePasswordCode = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                       Text("Zmień hasło")
                    }
                    OutlinedButton(
                        onClick = { showAboutDialog = true},
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("O aplikacji (Wersja 1.0)")
                    }
                    Button(
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Wyloguj się")
                    }
                    TextButton(
                        onClick = {
                            deleteAccountPassword = ""
                            showDeleteAccountDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Usuń konto", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        } else {
            val displayedReports = if (selectedTab == 2) allAdminReports else myReports
            if (displayedReports.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Brak zgłoszeń do wyświetlenia")
                }
            }
            else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayedReports) { report ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryIconBadge(
                                        categoryName = report.categoryName,
                                        size = 42.dp
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column {
                                        Text(
                                            text = report.categoryName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = report.description,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Autor: ${report.authorNickname} | Potwierdzenia: ${report.confirmations} | Negacje: ${report.denials}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            reportToEdit = report
                                            editedDescription = report.description
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Edytuj opis")
                                    }

                                    Button(
                                        onClick = {
                                            coroutineScope.launch {
                                                try {
                                                    reportApi.deleteReport(report.id)
                                                    reportDao.deleteReportById(report.id)
                                                    myReports =
                                                        myReports.filter { it.id != report.id }
                                                    allAdminReports = allAdminReports.filter { it.id != report.id}
                                                    Toast.makeText(
                                                        context,
                                                        "Usunięto zgłoszenie",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } catch (e: Exception) {
                                                    Toast.makeText(
                                                        context, extractApiError(e),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text("Usuń")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        reportToEdit?.let { target ->
            AlertDialog(
                onDismissRequest = { reportToEdit = null },
                title = { Text("Edytuj opis zgłoszenia") },
                text = {
                    OutlinedTextField(
                        value = editedDescription,
                        onValueChange = { editedDescription = it },
                        label = { Text("Nowy opis") },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {
                                    reportApi.updateReport(
                                        reportId = target.id,
                                        body = mapOf("description" to editedDescription)
                                    )
                                    myReports = myReports.map {
                                        if (it.id == target.id) it.copy(description = editedDescription) else it
                                    }
                                    allAdminReports = allAdminReports.map {
                                        if (it.id == target.id) it.copy(description = editedDescription) else it
                                    }
                                    reportToEdit = null
                                    Toast.makeText(
                                        context,
                                        "Zaktualizowano opis!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        extractApiError(e),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }

                    ) {
                        Text("Zapisz")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { reportToEdit = null }) {
                        Text("Anuluj")
                    }
                }
            )
        }
        if (showAboutDialog){
            AlertDialog(
                onDismissRequest = {showAboutDialog = false},
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PathsAppLogo(size = 40.dp)
                        Text("Paths - Wersja 1.0.0")}
                    },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Mobilny system zgłaszania i społecznościowej weryfikacji utrudnień na szlakach górskich",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Projekt pracy inżynierskiej", style = MaterialTheme.typography.labelLarge)
                        Text("Technologie: Kotlin, JetpackCompose, Mapbox SDK 11.2, Room SQLite, Spring Boot 3, PostgreSQL / PostGIS", style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    Button(onClick = {showAboutDialog = false}){
                        Text("Zamknij")
                    }
                }
            )
        }
        if (showChangePasswordDialog){
            AlertDialog(
                onDismissRequest = { showChangePasswordDialog = false},
                title = {Text("Zmień hasło")},
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (changePasswordStep == 1) {
                            OutlinedTextField(
                                value = currentPassword,
                                onValueChange = { currentPassword = it },
                                label = { Text("Obecne hasło") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                label = { Text("Nowe hasło (min. 8 znaków i 1 specjalny)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = confirmNewPassword,
                                onValueChange = { confirmNewPassword = it },
                                label = { Text("Powtórz nowe hasło") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text("Masz włączone 2FA. Wpisz 6 cyfrowy kod wysłany na Twój e-mail, aby zatwierdzić zmianę hasła.")
                            OutlinedTextField(
                                value = changePasswordCode,
                                onValueChange = { if (it.length <= 6) changePasswordCode = it},
                                label = { Text("Kod 6-cyfry") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (newPassword != confirmNewPassword && changePasswordStep == 1) {
                            Toast.makeText(context, "Nowe hasła nie są identyczne", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        coroutineScope.launch {
                            try{
                                if (is2faEnabled && changePasswordStep == 1) {
                                    val res = reportApi.requestChangePasswordCode(
                                        mapOf(
                                            "currentPassword" to currentPassword,
                                            "newPassword" to newPassword
                                        )
                                    )
                                    Toast.makeText(
                                        context,
                                        res["message"] ?: "Hasło zostało zmienione!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    changePasswordStep = 2
                                } else {
                                    val res = reportApi.changePassword(
                                        mapOf(
                                            "currentPassword" to currentPassword,
                                            "newPassword" to newPassword,
                                            "code" to changePasswordCode.trim()
                                        )
                                    )
                                    Toast.makeText(
                                        context,
                                        res["message"] ?: "Hasło zostało zmienione!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    showChangePasswordDialog = false
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, extractApiError(e), Toast.LENGTH_LONG).show()
                            }
                        }
                    }) {
                        Text(if (is2faEnabled && changePasswordStep == 1) "Wyślij kod" else "Zapisz hasło")
                    }

                },
                dismissButton = {
                    TextButton(onClick = { showChangePasswordDialog = false} ){
                        Text("Anuluj")
                    }
                }
            )
        }
        if (showDeleteAccountDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteAccountDialog = false },
                title = { Text("Usuń konto")},
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ta operacja jest nieodwracalna. Zostaną usunięte Twoje konto, zgłoszenia i głosy.")
                        OutlinedTextField(
                            value = deleteAccountPassword,
                            onValueChange = { deleteAccountPassword = it},
                            label = { Text("Potwierdź obecnym hasłem")},
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {
                                    val res = reportApi.deleteAccount(
                                        mapOf("password" to deleteAccountPassword)
                                    )
                                    showDeleteAccountDialog = false
                                    Toast.makeText(context,res["message"] ?: "Konto zostało usuniete",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    onLogout()
                                } catch (e: Exception){
                                    Toast.makeText(context, extractApiError(e), Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Usuń konto")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteAccountDialog = false }) {
                        Text("Anuluj")
                    }
                }
            )
        }
        if (show2faConfirmDialog){
            AlertDialog(
                onDismissRequest = { show2faConfirmDialog = false},
                title = { Text(if (pending2faValue) "Włącz 2FA" else "Wyłącz 2FA")},
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (pending2faValue)
                            "Wpisz 6 cyfrowy kod wysłany na twój e-mail, aby włączyć logowanie dwuetapowe"
                        else
                            "Wpisz 6 cyfrowy kod wysłany na twój e-mail, aby wyłączyć logowanie dwuetapowe"
                    )
                        OutlinedTextField(
                            value = toggle2faCode,
                            onValueChange = { if (it.length <= 6) toggle2faCode = it},
                            label = { Text("Kod 6-cyfrowy")},
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        coroutineScope.launch {
                            try {
                                val res = reportApi.toggle2fa(
                                    Toggle2faRequest(
                                        enabled = pending2faValue,
                                        code = toggle2faCode.trim()
                                    )
                                )
                                is2faEnabled = res.twoFactorEnabled
                                show2faConfirmDialog = false
                                Toast.makeText(
                                    context,
                                    res.message,
                                            Toast.LENGTH_SHORT
                                ).show()
                            } catch (e: Exception){
                                Toast.makeText(context, extractApiError(e), Toast.LENGTH_LONG).show()
                            }
                        }
                    }) {
                        Text("Potwierdź")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { show2faConfirmDialog = false}) {
                            Text("Anuluj")
                    }
                }
            )
        }
    }
}
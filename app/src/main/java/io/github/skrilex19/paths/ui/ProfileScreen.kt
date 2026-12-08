package io.github.skrilex19.paths.ui

import android.R
import android.util.Log.e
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
import io.github.skrilex19.paths.network.ReportResponse
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.network.UserProfileResponse
import io.github.skrilex19.paths.CategoryIconBadge
import kotlin.collections.emptyList
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.focusModifier
import androidx.compose.ui.platform.LocalContext
import io.github.skrilex19.paths.local.AppDataBase
import kotlinx.coroutines.launch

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

    LaunchedEffect(Unit) {
        try {
            val profile = reportApi.getCurrentUser()
            userProfile = reportApi.getCurrentUser()
            myReports = reportApi.getMyReports()
            if (profile.role == "ADMIN"){
                allAdminReports = reportApi.getAllReportsForAdmin()
            }
        } catch (e: Exception) {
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
                modifier = Modifier.fillMaxSize(),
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
                            text = "Rola w systemie: ${userProfile?.role ?: "USER"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Liczba wysłanych zgłoszeń: ${myReports.size}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                Spacer(modifier = Modifier.width(12.dp))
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
                                                        context, "Błąd usuwania: ${e.message}",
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
                                        "Błąd edycji: ${e.message}",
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
    }
}
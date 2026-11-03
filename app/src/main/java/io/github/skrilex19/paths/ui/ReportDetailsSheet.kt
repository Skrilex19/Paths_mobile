package io.github.skrilex19.paths.ui

import android.R
import androidx.compose.ui.graphics.Color
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults.containerColor
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.skrilex19.paths.network.ReportResponse
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch

@Composable
fun ReportDetailsSheet(
    report: ReportResponse,
    tokenManager: TokenManager,
    currentUserNickname: String? = null,
    onVoteFinished: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val reportApi = remember { RetrofitClient.createReportApi(tokenManager) }
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    var userLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var isOwner by remember (report.id, currentUserNickname){
        mutableStateOf<Boolean?>(
            if (currentUserNickname != null) (currentUserNickname == report.authorNickname) else null
        )
    }

    LaunchedEffect(report.id) {
        if (isOwner == null) {
            try {
                val currentUser = reportApi.getCurrentUser()
                isOwner = (currentUser.nickname == report.authorNickname)
            } catch (_: Exception) {
            }
        }
            try {
                fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    null
                ).addOnSuccessListener { location ->
                    if (location != null) {
                        userLocation = Pair(location.latitude, location.longitude)
                    }
                }
            } catch (_: SecurityException) {

            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = report.categoryName,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Zgłoszone przez: ${report.authorNickname}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(text = "Opis zagrożenia:", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = report.description, style = MaterialTheme.typography.bodyLarge)

            if (!report.imageUrl.isNullOrBlank()) {
                val bitmap = remember (report.imageUrl) { base64ToBitmap(report.imageUrl) }
                if (bitmap != null){
                    Spacer(modifier = Modifier.height(12.dp))
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Zdjęcie zagrożenia",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Divider()
            Spacer(modifier = Modifier.height(16.dp))

            if (isOwner == true) {
                Text(
                    text = "Wyniki weryfikacji twojego zgłoszenia.",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFFE8F5E9), RoundedCornerShape(12.dp))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${report.confirmations}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFF2E7D32)
                        )
                        Text(
                            text = "Potwierdzenia",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF2E7D32)
                        )

                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFFFFEBEE), RoundedCornerShape(12.dp))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${report.denials}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Negacje",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else if (isOwner == false){
                Text(
                    text = "Czy to zagrożenie nadal występuje?",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Aktualne głosy: ${report.confirmations} potwierdzeń, ${report.denials} negacji",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            val loc = userLocation
                            if (loc == null) {
                                Toast.makeText(
                                    context, "Czekam na ustalenie pozycji GPS",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@Button
                            }
                            coroutineScope.launch {
                                try {
                                    val res =
                                        reportApi.voteReport(
                                            reportId = report.id,
                                            isConfirmed = true,
                                            lon = loc.second,
                                            lat = loc.first
                                        )
                                    Toast.makeText(
                                        context,
                                        res["message"] ?: "Potwierdzono!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onVoteFinished()
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Błąd: ${e.message}",
                                        Toast.LENGTH_SHORT
                                    )
                                        .show()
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
                            val loc = userLocation
                            if (loc == null) {
                                Toast.makeText(
                                    context, "Czekam na ustalenie pozycji GPS",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@Button
                            }
                            coroutineScope.launch {
                                try {
                                    val res =
                                        reportApi.voteReport(
                                            reportId = report.id,
                                            isConfirmed = false,
                                            lon = loc.second,
                                            lat = loc.first
                                        )
                                    Toast.makeText(
                                        context,
                                        res["message"] ?: "Zangegowano!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onVoteFinished()
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Błąd: ${e.message}",
                                        Toast.LENGTH_SHORT
                                    )
                                        .show()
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
package io.github.skrilex19.paths.ui

import androidx.compose.ui.graphics.Color
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import io.github.skrilex19.paths.CategoryIconBadge
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.font.FontWeight
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.compose.material.icons.filled.Forum
import com.mapbox.maps.extension.style.style
import io.github.skrilex19.paths.network.extractApiError


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties


@Composable
fun ReportDetailsSheet(
    report: ReportResponse,
    tokenManager: TokenManager,
    currentUserNickname: String? = null,
    isAdmin: Boolean = false,
    onOpenForumForReport: (ReportResponse) -> Unit = {},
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
    var showFullScreenImage by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .padding(bottom = 32.dp)
        ) {
            Row (
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryIconBadge(categoryName = report.categoryName, size = 40.dp)
                Text(
                    text =  report.categoryName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Zgłoszone przez: ${report.authorNickname}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
            if (!report.createdAt.isNullOrBlank()){
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Dodano: ${formatReportTime(report.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            if (!report.locationName.isNullOrBlank()){
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Miejsce: ${report.locationName}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = "Opis zagrożenia:", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (report.description.isNotBlank()) report.description else "Brak dodatkowego opisu",
                style = MaterialTheme.typography.bodyLarge)

            if (!report.imageUrl.isNullOrBlank()) {
                val bitmap = remember(report.imageUrl) { base64ToBitmap(report.imageUrl) }
                if (bitmap != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Zdjęcie zagrożenia",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showFullScreenImage = true },
                        contentScale = ContentScale.Crop
                    )
                    if (showFullScreenImage) {
                        Dialog(
                            onDismissRequest = { showFullScreenImage = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.92f))
                                    .clickable { showFullScreenImage = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Pełne zdjęcie zagrożenia",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentScale = ContentScale.Fit
                                )
                                IconButton(
                                    onClick = { showFullScreenImage = false },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Zamknij",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            if (isOwner == true) {
                Text(
                    text = "Twoje zgłoszenie",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Głosy innych użytkowników",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Potwierdzenia",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${report.confirmations}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Negacje",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${report.denials}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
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
                                        extractApiError(e),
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
                                        res["message"] ?: "Zanegowano!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onVoteFinished()
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        extractApiError(e),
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
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = { onOpenForumForReport(report)},
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Forum,
                    contentDescription = "Forum",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Dyskusja o tym zgłoszeniu")
            }
            if (isAdmin){
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        coroutineScope.launch {
                            try {
                                reportApi.deleteReport(report.id)
                                Toast.makeText(context, "Usunięto zgłoszenie (ADMIN)", Toast.LENGTH_SHORT).show()
                                onVoteFinished()
                            } catch (e: Exception){
                                Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Usuń zgłoszenie (Moderator ADMIN)")
                }
            }
        }

}

fun formatReportTime(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return try {
        val clean = raw.substringBefore(".")
        val created = LocalDateTime.parse(clean)
        val minutes = Duration.between(created, LocalDateTime.now()).toMinutes().coerceAtLeast(0)
        when {
            minutes < 1 -> "Przed chwilą"
            minutes < 60 -> "$minutes min temu"
            minutes < 1440 -> "${minutes / 60} godz. temu"
            else -> created.format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm"))
        }
    } catch (e: Exception){
        raw.replace("T", "").take(16)
    }
}
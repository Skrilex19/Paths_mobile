package io.github.skrilex19.paths.ui

import androidx.compose.material3.Icon
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.skrilex19.paths.CategoryIconBadge
import io.github.skrilex19.paths.network.ForumMessageResponse
import io.github.skrilex19.paths.network.ForumThreadResponse
import io.github.skrilex19.paths.network.ReportResponse
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.network.extractApiError
import androidx.compose.material3.OutlinedTextField
import io.github.skrilex19.paths.network.CreateThreadRequest
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.key
import androidx.compose.ui.unit.sp

@Composable
fun ForumScreen(
    tokenManager: TokenManager,
    initialReportFilter: ReportResponse? = null,
    onBackToMap: () -> Unit,
    onNavigateToReportOnMap: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val reportApi = remember { RetrofitClient.createReportApi(tokenManager) }

    var activeReportFilter by remember (initialReportFilter) { mutableStateOf(initialReportFilter) }
    var threads by remember { mutableStateOf<List<ForumThreadResponse>>(emptyList()) }
    var isLoadingThreads by remember { mutableStateOf(true) }
    var refreshThreadsTrgger by remember { mutableStateOf(0) }
    var isOfflineError by remember { mutableStateOf(false) }

    var currentUserNickname by remember { mutableStateOf<String?>(null) }
    var isAdmin by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") }

    var selectedThread by remember { mutableStateOf<ForumThreadResponse?>(null) }
    var messages by remember { mutableStateOf<List<ForumMessageResponse>>(emptyList()) }
    var isLoadingMessages by remember { mutableStateOf(false) }
    var newMessageText by remember { mutableStateOf("") }
    var isSendingMessage by remember { mutableStateOf(false) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var newThreadTitle by remember { mutableStateOf("") }
    var newThreadContent by remember { mutableStateOf("") }
    var isCreatingThread by remember { mutableStateOf(false) }

    var threadToDelete by remember { mutableStateOf<ForumThreadResponse?>(null) }

    BackHandler {
        if (selectedThread != null){
            selectedThread = null
            refreshThreadsTrgger++
        } else{
            onBackToMap()
        }
    }

    LaunchedEffect(Unit) {
        try {
            val me = reportApi.getCurrentUser()
            currentUserNickname = me.nickname
            isAdmin = (me.role == "ADMIN")
        } catch (_: Exception){

        }
    }
    LaunchedEffect(activeReportFilter, refreshThreadsTrgger) {
        isLoadingThreads = true
        isOfflineError = false
        try {
            threads = reportApi.getForumThreads(activeReportFilter?.id)
        } catch (e: Exception){
            if (e is java.io.IOException) isOfflineError = true
            Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT).show()
        } finally {
            isLoadingThreads = false
        }
    }

    LaunchedEffect(selectedThread?.id) {
        val thread = selectedThread ?: return@LaunchedEffect
        isLoadingMessages = true
        try {
            messages = reportApi.getThreadMessages(thread.id)
        } catch (e: Exception){
            Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT).show()
        } finally {
            isLoadingMessages = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        val currentThread = selectedThread
        if (currentThread == null) {
            val filteredThreads = remember (threads, searchQuery, filterMode, activeReportFilter ){
                threads.filter { thread ->
                    val matchesType = if (activeReportFilter != null){
                        true
                    } else{
                        when (filterMode){
                            "REPORTS" -> thread.reportId != null
                            "GENERAL" -> thread.reportId == null
                            else -> true
                        }
                    }
                    val query = searchQuery.trim()
                    val matchesQuery = query.isEmpty() ||
                            thread.title.contains(query, ignoreCase = true) ||
                            thread.content.contains(query, ignoreCase = true) ||
                            (thread.reportCategoryName?.contains(query, ignoreCase = true) == true) ||
                            (thread.reportLocationName?.contains(query,ignoreCase = true) == true)

                    matchesType && matchesQuery
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Forum Szlakowe",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { refreshThreadsTrgger++ }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Odśwież")
                        }
                        TextButton(onClick = onBackToMap) {
                            Text("Wróć do mapy")
                        }
                    }
                }
                if (activeReportFilter != null){
                    val filterRep = activeReportFilter!!
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CategoryIconBadge(categoryName = filterRep.categoryName, size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                val locSuffix = if (!filterRep.locationName.isNullOrBlank()) " - ${filterRep.locationName}" else ""
                                Text(
                                    text = "Wątki dla zgłoszenia: ${filterRep.categoryName}$locSuffix",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (filterRep.description.isNotBlank()){
                                    Text(
                                        text = filterRep.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(onClick = { activeReportFilter = null}) {
                                Text("Wszystkie")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {searchQuery = it},
                    placeholder = { Text("Szukaj wątku lub kategorii...")},
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Szukaj")},
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()){
                            IconButton(onClick = {searchQuery = ""}) {
                                Icon(Icons.Default.Close, contentDescription = "Wyczyść")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (activeReportFilter == null){
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ){
                        FilterChip(
                            selected = filterMode == "ALL",
                            onClick = { filterMode = "ALL"},
                            label = { Text("Wszystkie")}
                        )
                        FilterChip(
                            selected = filterMode == "REPORTS",
                            onClick = { filterMode = "REPORTS"},
                            label = { Text("Ze zgłoszeniami")}
                        )
                        FilterChip(
                            selected = filterMode == "GENERAL",
                            onClick = { filterMode = "GENERAL"},
                            label = { Text("Ogólne")}
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isLoadingThreads){
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ){
                        CircularProgressIndicator()
                    }
                } else if (filteredThreads.isEmpty()){
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ){
                        Text(
                            text = when{
                                isOfflineError -> "Brak połączenia z internetem. Forum wymaga dostępu do sieci."
                                activeReportFilter != null ->  "Brak dyskusji dla tego zgłoszenia. Rozpocznij pierwszy wątek!"
                                else -> "Brak wątków spełniających kryteria"
                            },
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredThreads, key = { it.id }) { thread ->
                            val canDelete =
                                isAdmin || (currentUserNickname != null && currentUserNickname == thread.authorNickname)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedThread = thread },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    if (thread.reportId != null && !thread.reportCategoryName.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CategoryIconBadge(
                                                categoryName = thread.reportCategoryName,
                                                size = 24.dp
                                            )
                                            val locSuffix = if (!thread.reportLocationName.isNullOrBlank()) " - ${thread.reportLocationName}" else ""
                                            Text(
                                                text = "Dotyczy zgłoszenia: ${thread.reportCategoryName}$locSuffix",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = thread.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (canDelete) {
                                            IconButton(
                                                onClick = { threadToDelete = thread },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Usuń wątek",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = thread.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${thread.authorNickname} - ${
                                                formatReportTime(
                                                    thread.createdAt
                                                )
                                            }",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ChatBubbleOutline,
                                                contentDescription = "Odpowiedzi",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${thread.repliesCount}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }
                    FloatingActionButton(
                        onClick = {
                            newThreadTitle = ""
                            newThreadContent = ""
                            showCreateDialog = true
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Nowy wątek")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nowy wątek")
                        }
                    }
                } else{
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                selectedThread = null
                                refreshThreadsTrgger++
                            }){
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć do listy")
                            }
                            Text(
                                text = currentThread.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                coroutineScope.launch {
                                    try {
                                        messages = reportApi.getThreadMessages(currentThread.id)
                                    } catch (e: Exception){
                                        Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Odśwież odpowiedzi")
                            }
                        }
                        HorizontalDivider()

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Spacer(modifier = Modifier.height(10.dp))
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = currentThread.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Autor: ${currentThread.authorNickname} - ${formatReportTime(currentThread.createdAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = currentThread.content,
                                            style = MaterialTheme.typography.bodyLarge
                                        )

                                        if (currentThread.reportId != null && currentThread.reportLon != null && currentThread.reportLat != null){
                                            Spacer(modifier = Modifier.height(12.dp))
                                            OutlinedButton(
                                                onClick = {
                                                    onNavigateToReportOnMap(
                                                        currentThread.reportLon,
                                                        currentThread.reportLat
                                                    )
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(10.dp)
                                            ){
                                                if (!currentThread.reportCategoryName.isNullOrBlank()){
                                                    CategoryIconBadge(
                                                        categoryName = currentThread.reportCategoryName,
                                                        size = 22.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                } else {
                                                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                }
                                                val btnLabel = if (!currentThread.reportLocationName.isNullOrBlank()) "Pokaż na mapie (${currentThread.reportLocationName})"
                                                    else "Pokaż zgłoszenie na mapie"
                                                Text(btnLabel)
                                            }
                                        }
                                    }
                                }
                            }
                            if (isLoadingMessages){
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ){
                                        CircularProgressIndicator()
                                    }
                                }
                            }
                            else if (messages.isEmpty()){
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ){
                                        Text(
                                            text = "Brak odpowiedzi. Napisz pierwszą wiadomość poniżej!",
                                            color = MaterialTheme.colorScheme.outline,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            } else {
                                items(messages, key = { it.id }){ msg ->
                                    val isMine = currentUserNickname != null && currentUserNickname == msg.authorNickname
                                    val canDeleteMsg = isMine || isAdmin

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                                    ) {
                                        Card(
                                            modifier = Modifier.widthIn(max = 300.dp),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = if (isMine)
                                                    MaterialTheme.colorScheme.primaryContainer
                                                else
                                                    MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = msg.authorNickname,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    if (canDeleteMsg){
                                                        IconButton(
                                                            onClick = {
                                                                coroutineScope.launch {
                                                                    try {
                                                                        reportApi.deleteThreadMessage(msg.id)
                                                                        messages = reportApi.getThreadMessages(currentThread.id)
                                                                    } catch (e: Exception){
                                                                        Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT).show()
                                                                    }
                                                                }
                                                            },
                                                            modifier = Modifier.size(22.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Delete,
                                                                contentDescription = "Usuń odpowiedź",
                                                                tint = MaterialTheme.colorScheme.error,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = msg.content,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = formatReportTime(msg.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item {  Spacer(modifier = Modifier.height(8.dp)) }
                        }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ){
                                OutlinedTextField(
                                    value = newMessageText,
                                    onValueChange = { newMessageText = it},
                                    placeholder = { Text("Napisz odpowiedź...")},
                                    maxLines = 4,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            IconButton(
                                enabled = !isSendingMessage && newMessageText.isNotBlank(),
                                onClick = {
                                    val textToSend = newMessageText.trim()
                                    if (textToSend.isEmpty()) return@IconButton
                                    coroutineScope.launch {
                                        isSendingMessage = true
                                        try {
                                            reportApi.addThreadMessage(
                                                currentThread.id,
                                                mapOf("content" to textToSend)
                                            )
                                            newMessageText = ""
                                            messages = reportApi.getThreadMessages(currentThread.id)
                                        } catch (e: Exception){
                                            Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT).show()
                                        } finally {
                                            isSendingMessage = false
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Wyślij",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        }
                    }
                }
    if (showCreateDialog){
        AlertDialog(
            onDismissRequest = { if (!isCreatingThread) showCreateDialog = false},
            title = { Text("Nowy wątek na forum")},
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (activeReportFilter != null){
                        Text(
                            text = "Wątek zostanie powiązany ze zgłoszeniem: ${activeReportFilter!!.categoryName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = newThreadTitle,
                        onValueChange = { newThreadTitle = it},
                        label = { Text("Tytuł wątku")},
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newThreadContent,
                        onValueChange = { newThreadContent = it},
                        label = { Text("Treść pytania lub informacji")},
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
        confirmButton = {
            Button(
                enabled = !isCreatingThread,
                onClick = {
                    if (newThreadTitle.isBlank() || newThreadContent.isBlank()) {
                        Toast.makeText(
                            context,
                            "Wypełnij tytuł i treść wątku",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@Button
                    }
                    coroutineScope.launch {
                        isCreatingThread = true
                        try {
                            val created = reportApi.createForumThread(
                                CreateThreadRequest(
                                    title = newThreadTitle.trim(),
                                    content = newThreadContent.trim(),
                                    reportId = activeReportFilter?.id
                                )
                            )
                            showCreateDialog = false
                            refreshThreadsTrgger++
                            selectedThread = created
                        } catch (e: Exception) {
                            Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT)
                                .show()
                        } finally {
                            isCreatingThread = false
                        }
                    }
                }
            ) {
                Text(if (isCreatingThread) "Dodawanie..." else "Utwórz")
            }
        },
            dismissButton = {
                TextButton(
                    enabled = !isCreatingThread,
                    onClick = { showCreateDialog = false }
                ) {
                    Text("Anuluj")
                }
            }
        )
    }
    if (threadToDelete != null){
        val target = threadToDelete!!
        AlertDialog(
            onDismissRequest = { threadToDelete = null},
            title = { Text("Usunąć wątek?")},
            text = {Text ("Czy na pewno chcesz usunąć wątek \"${target.title}\" wraz ze wszyskimi odpowiedziami?")},
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        coroutineScope.launch {
                            try {
                                reportApi.deleteForumThread(target.id)
                                threadToDelete = null
                                refreshThreadsTrgger++
                                Toast.makeText(context,"Wątek usunięty", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception){
                                Toast.makeText(context, extractApiError(e), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Usuń")
                }
            },
            dismissButton = {
                TextButton(onClick = { threadToDelete = null}) {
                    Text("Anuluj")
                }
            }
        )
    }
}




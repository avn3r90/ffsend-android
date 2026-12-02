package com.antigravity.ffsend.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.ffsend.data.local.UploadHistoryEntity
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.ui.components.QrDialog
import com.antigravity.ffsend.util.FormatUtils
import kotlinx.coroutines.delay

enum class HistoryFilter(val label: String) {
    ALL("Wszystkie"),
    ACTIVE("Aktywne"),
    WITH_PASSWORD("Z hasłem"),
    EXPIRED("Wygasłe")
}

@Composable
fun HistoryScreen(viewModel: MainViewModel) {
    val history by viewModel.history.collectAsState()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    HistoryScreenContent(
        history = history,
        nowMillis = nowMillis,
        onClearExpired = { viewModel.clearExpiredHistory() },
        onCopyBatch = { items, withPwd -> viewModel.copyBatch(items, includePasswords = withPwd) },
        onRefreshStatus = { viewModel.refreshRemoteStatus(it) },
        onCopyPassword = { viewModel.copyPasswordOnly(it) },
        onCopyLinkAndPassword = { viewModel.copyLinkAndPassword(it) },
        onCopyLinkOnly = { viewModel.copyLinkOnly(it) },
        onCopyFfsendCommand = { viewModel.copyFfsendCommand(it) },
        onUpdatePassword = { item, pass -> viewModel.updateRemotePassword(item, pass) },
        onUpdateLimit = { item, limit -> viewModel.updateRemoteDownloadLimit(item, limit) },
        onReupload = { viewModel.prepareReupload(it) },
        onDeleteRemote = { viewModel.deleteRemoteFile(it) },
        onDeleteLocal = { viewModel.deleteLocalHistoryItem(it) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreenContent(
    history: List<UploadHistoryEntity>,
    nowMillis: Long = System.currentTimeMillis(),
    initialRevealedIds: Set<Long> = emptySet(),
    onClearExpired: () -> Unit = {},
    onCopyBatch: (List<UploadHistoryEntity>, Boolean) -> Unit = { _, _ -> },
    onRefreshStatus: (UploadHistoryEntity) -> Unit = {},
    onCopyPassword: (UploadHistoryEntity) -> Unit = {},
    onCopyLinkAndPassword: (UploadHistoryEntity) -> Unit = {},
    onCopyLinkOnly: (UploadHistoryEntity) -> Unit = {},
    onCopyFfsendCommand: (UploadHistoryEntity) -> Unit = {},
    onUpdatePassword: (UploadHistoryEntity, String) -> Unit = { _, _ -> },
    onUpdateLimit: (UploadHistoryEntity, Int) -> Unit = { _, _ -> },
    onReupload: (UploadHistoryEntity) -> Unit = {},
    onDeleteRemote: (UploadHistoryEntity) -> Unit = {},
    onDeleteLocal: (UploadHistoryEntity) -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var revealedPasswordIds by remember { mutableStateOf(initialRevealedIds) }

    var manageTarget by remember { mutableStateOf<UploadHistoryEntity?>(null) }
    var qrTarget by remember { mutableStateOf<UploadHistoryEntity?>(null) }
    var editPasswordTarget by remember { mutableStateOf<UploadHistoryEntity?>(null) }
    var editLimitTarget by remember { mutableStateOf<UploadHistoryEntity?>(null) }

    val filtered = remember(history, searchQuery, filter, nowMillis) {
        history.filter { item ->
            val expired = item.isExpired || item.isDeleted || item.expiresAtMillis <= nowMillis || item.downloadCount >= item.downloadLimit
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.ACTIVE -> !expired
                HistoryFilter.WITH_PASSWORD -> !item.password.isNullOrEmpty()
                HistoryFilter.EXPIRED -> expired
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                item.fileName.lowercase().contains(q) ||
                item.hostUrl.lowercase().contains(q) ||
                item.shareUrl.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search & Filter header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Szukaj po nazwie pliku, hoście lub linku...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Wyczyść")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    HistoryFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) }
                        )
                    }
                }
                Row {
                    IconButton(onClick = {
                        selectionMode = !selectionMode
                        if (!selectionMode) selectedIds = emptySet()
                    }) {
                        Icon(
                            if (selectionMode) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = "Zaznacz wiele"
                        )
                    }
                    IconButton(onClick = onClearExpired) {
                        Icon(Icons.Default.CleaningServices, contentDescription = "Wyczyść wygasłe")
                    }
                }
            }

            if (selectionMode) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Zaznaczono: ${selectedIds.size}", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = {
                                selectedIds = if (selectedIds.size == filtered.size) emptySet()
                                else filtered.map { it.localId }.toSet()
                            }) {
                                Text(if (selectedIds.size == filtered.size) "Odznacz" else "Wszystkie")
                            }
                            Button(
                                enabled = selectedIds.isNotEmpty(),
                                onClick = {
                                    val chosen = filtered.filter { it.localId in selectedIds }
                                    onCopyBatch(chosen, true)
                                    selectionMode = false
                                    selectedIds = emptySet()
                                }
                            ) {
                                Text("Kopiuj z hasłami")
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Brak zapisanych plików w historii",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.localId }) { item ->
                    val isExpired = item.isExpired || item.isDeleted || item.expiresAtMillis <= nowMillis || item.downloadCount >= item.downloadLimit
                    val isSelected = item.localId in selectedIds
                    val passwordRevealed = item.localId in revealedPasswordIds

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isExpired) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (isExpired) 0.dp else 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selectionMode) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) selectedIds + item.localId else selectedIds - item.localId
                                        }
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.fileName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${FormatUtils.formatBytes(item.fileSize)} • ${item.hostUrl.removePrefix("https://")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onRefreshStatus(item) }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Odśwież status na serwerze")
                                }
                                IconButton(onClick = { manageTarget = item }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Zarządzaj")
                                }
                            }

                            // Status badges
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val remainingText = when {
                                    item.isDeleted -> "Usunięto z serwera"
                                    isExpired -> "Wygasło"
                                    else -> "Pozostało: ${FormatUtils.formatRemainingMillis(item.expiresAtMillis, nowMillis)}"
                                }
                                Surface(
                                    color = if (isExpired) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        remainingText,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "Pobrania: ${item.downloadCount}/${item.downloadLimit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (!item.password.isNullOrEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(12.dp))
                                            Text("Chronione hasłem", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            // Password reveal row if password is set
                            if (!item.password.isNullOrEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (passwordRevealed) "Hasło: ${item.password}" else "Hasło: ••••••••••",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row {
                                        IconButton(
                                            onClick = {
                                                revealedPasswordIds = if (passwordRevealed) {
                                                    revealedPasswordIds - item.localId
                                                } else {
                                                    revealedPasswordIds + item.localId
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                if (passwordRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = "Pokaż hasło",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onCopyPassword(item) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Key, contentDescription = "Kopiuj hasło", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            // Quick copy action buttons
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!item.password.isNullOrEmpty()) {
                                    Button(
                                        onClick = { onCopyLinkAndPassword(item) },
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Link + hasło", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onCopyLinkOnly(item) },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kopiuj link", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { qrTarget = item },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "QR", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, FormatUtils.formatShareText(item.shareUrl, item.password, item.fileName))
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Udostępnij link Send"))
                                    },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Udostępnij", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Detail / Management Dialog
    manageTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { manageTarget = null },
            title = { Text(item.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.shareUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!item.password.isNullOrEmpty()) {
                        Text("Hasło: ${item.password}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = {
                        onRefreshStatus(item)
                        manageTarget = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sprawdź status / licznik pobrań")
                    }
                    OutlinedButton(onClick = {
                        editPasswordTarget = item
                        manageTarget = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Zmień / ustaw hasło na serwerze")
                    }
                    OutlinedButton(onClick = {
                        editLimitTarget = item
                        manageTarget = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.EditLimitPlaceholder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Zmień limit pobrań na serwerze")
                    }
                    OutlinedButton(onClick = {
                        onCopyFfsendCommand(item)
                        manageTarget = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Kopiuj komendę ffsend")
                    }
                    if (!item.sourceUri.isNullOrBlank()) {
                        OutlinedButton(onClick = {
                            onReupload(item)
                            manageTarget = null
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Wyślij ponownie (Re-upload)")
                        }
                    }
                    Button(
                        onClick = {
                            onDeleteRemote(item)
                            manageTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Usuń plik z serwera")
                    }
                    TextButton(
                        onClick = {
                            onDeleteLocal(item)
                            manageTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Usuń tylko z lokalnej historii")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { manageTarget = null }) { Text("Zamknij") }
            }
        )
    }

    // Edit Remote Password Dialog
    editPasswordTarget?.let { item ->
        var newPass by remember { mutableStateOf(item.password.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editPasswordTarget = null },
            title = { Text("Zmień hasło na serwerze") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nowe hasło zostanie zaktualizowane na serwerze oraz zapisane w historii aplikacji.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("Hasło (puste = usuń hasło)") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { newPass = FormatUtils.generatePassword(16) }) {
                                Icon(Icons.Default.Casino, contentDescription = "Generuj")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePassword(item, newPass)
                    editPasswordTarget = null
                }) { Text("Zapisz") }
            },
            dismissButton = {
                TextButton(onClick = { editPasswordTarget = null }) { Text("Anuluj") }
            }
        )
    }

    // Edit Remote Download Limit Dialog
    editLimitTarget?.let { item ->
        var newLimitStr by remember { mutableStateOf(item.downloadLimit.toString()) }
        AlertDialog(
            onDismissRequest = { editLimitTarget = null },
            title = { Text("Zmień limit pobrań") },
            text = {
                OutlinedTextField(
                    value = newLimitStr,
                    onValueChange = { newLimitStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Maksymalna liczba pobrań") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val limit = newLimitStr.toIntOrNull()?.coerceAtLeast(1)
                    if (limit != null) onUpdateLimit(item, limit)
                    editLimitTarget = null
                }) { Text("Zapisz") }
            },
            dismissButton = {
                TextButton(onClick = { editLimitTarget = null }) { Text("Anuluj") }
            }
        )
    }

    qrTarget?.let { item ->
        QrDialog(
            title = item.fileName,
            shareUrl = item.shareUrl,
            password = item.password,
            onCopyLink = { onCopyLinkOnly(item) },
            onCopyLinkAndPassword = { onCopyLinkAndPassword(item) },
            onDismiss = { qrTarget = null }
        )
    }
}

private val Icons.Filled.EditLimitPlaceholder
    get() = Icons.Default.Refresh

package com.antigravity.ffsend.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.ffsend.data.local.AutoCopyMode
import com.antigravity.ffsend.data.local.PublicInstancesSeed
import com.antigravity.ffsend.data.local.SendInstanceEntity
import com.antigravity.ffsend.data.local.UploadHistoryEntity
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.ui.UploadUiState
import com.antigravity.ffsend.ui.components.QrDialog
import com.antigravity.ffsend.util.FormatUtils
import com.antigravity.ffsend.util.ResolvedUriInfo

@Composable
fun UploadScreen(
    viewModel: MainViewModel,
    onPickFiles: () -> Unit
) {
    val instances by viewModel.instances.collectAsState()
    val selectedHostUrl by viewModel.selectedHostUrl.collectAsState()
    val selectedFiles by viewModel.selectedFiles.collectAsState()
    val uploadState by viewModel.uploadState.collectAsState()
    val autoCopyMode by viewModel.autoCopyMode.collectAsState()
    val incognitoMode by viewModel.incognitoMode.collectAsState()

    UploadScreenContent(
        instances = instances,
        selectedHostUrl = selectedHostUrl,
        selectedFiles = selectedFiles,
        uploadState = uploadState,
        autoCopyMode = autoCopyMode,
        incognitoMode = incognitoMode,
        onPickFiles = onPickFiles,
        onRemoveFile = { viewModel.removeSelectedFile(it) },
        onSelectHost = { viewModel.selectUploadHost(it) },
        onAutoCopyModeChange = { viewModel.setAutoCopyMode(it) },
        onIncognitoChange = { viewModel.setIncognitoMode(it) },
        onStartUpload = { instance, expirySec, dlLimit, pwd, customName, forceZip ->
            viewModel.startUpload(instance, expirySec, dlLimit, pwd, customName, forceZip)
        },
        onResetUploadState = { viewModel.resetUploadState() },
        onCopyText = { label, text -> viewModel.copyTextToClipboard(label, text) },
        onCopyLinkOnly = { viewModel.copyLinkOnly(it) },
        onCopyLinkAndPassword = { viewModel.copyLinkAndPassword(it) },
        onCopyPasswordOnly = { viewModel.copyPasswordOnly(it) },
        onCopyFfsendCommand = { viewModel.copyFfsendCommand(it) },
        onCopyBatch = { entries, withPwd -> viewModel.copyBatch(entries, withPwd) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadScreenContent(
    instances: List<SendInstanceEntity>,
    selectedHostUrl: String,
    selectedFiles: List<ResolvedUriInfo>,
    uploadState: UploadUiState,
    autoCopyMode: AutoCopyMode,
    incognitoMode: Boolean,
    initialPassword: String = "",
    initialShowPassword: Boolean = false,
    onPickFiles: () -> Unit = {},
    onRemoveFile: (Uri) -> Unit = {},
    onSelectHost: (String) -> Unit = {},
    onAutoCopyModeChange: (AutoCopyMode) -> Unit = {},
    onIncognitoChange: (Boolean) -> Unit = {},
    onStartUpload: (SendInstanceEntity, Long, Int, String?, String?, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onResetUploadState: () -> Unit = {},
    onCopyText: (String, String) -> Unit = { _, _ -> },
    onCopyLinkOnly: (UploadHistoryEntity) -> Unit = {},
    onCopyLinkAndPassword: (UploadHistoryEntity) -> Unit = {},
    onCopyPasswordOnly: (UploadHistoryEntity) -> Unit = {},
    onCopyFfsendCommand: (UploadHistoryEntity) -> Unit = {},
    onCopyBatch: (List<UploadHistoryEntity>, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current

    val activeInstance: SendInstanceEntity = remember(instances, selectedHostUrl) {
        instances.firstOrNull { it.url == selectedHostUrl }
            ?: instances.firstOrNull()
            ?: PublicInstancesSeed.instances.first()
    }

    var selectedExpirySeconds by remember(activeInstance.url) {
        mutableLongStateOf(activeInstance.defaultExpireSeconds.coerceAtMost(activeInstance.maxExpireSeconds))
    }
    var selectedDownloads by remember(activeInstance.url) {
        mutableIntStateOf(activeInstance.defaultDownloads.coerceIn(1, activeInstance.maxDownloads))
    }
    var password by remember { mutableStateOf(initialPassword) }
    var showPassword by remember { mutableStateOf(initialShowPassword) }
    var customName by remember { mutableStateOf("") }
    var showCustomNameField by remember { mutableStateOf(false) }
    var forceZipArchive by remember { mutableStateOf(false) }
    var instanceMenuExpanded by remember { mutableStateOf(false) }
    var showCustomLimitsDialog by remember { mutableStateOf(false) }
    var qrEntry by remember { mutableStateOf<Pair<String, String?>?>(null) }

    val totalSelectedBytes = selectedFiles.sumOf { it.size }
    val exceedsLimit = if (forceZipArchive) {
        totalSelectedBytes > activeInstance.maxFileSizeBytes
    } else {
        selectedFiles.any { it.size > activeInstance.maxFileSizeBytes }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Success Card
        if (uploadState is UploadUiState.Success) {
            val entries = uploadState.entries
            val hasAnyPassword = entries.any { !it.password.isNullOrEmpty() }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                if (entries.size == 1) "Wysłano i zaszyfrowano!" else "Wysłano plików: ${entries.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = onResetUploadState, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("Nowy", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    entries.forEach { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${entry.fileName} (${FormatUtils.formatBytes(entry.fileSize)})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(entry.shareUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            if (!entry.password.isNullOrEmpty()) {
                                Text("Hasło: ${entry.password}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            if (entries.size > 1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompactPill(label = "Link", selected = false, onClick = { onCopyLinkOnly(entry) })
                                    if (!entry.password.isNullOrEmpty()) {
                                        CompactPill(label = "Link+Hasło", selected = true, onClick = { onCopyLinkAndPassword(entry) })
                                    }
                                    CompactPill(label = "QR", selected = false, onClick = { qrEntry = entry.shareUrl to entry.password })
                                }
                            }
                        }
                    }

                    if (entries.size == 1) {
                        val entry = entries.first()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!entry.password.isNullOrEmpty()) {
                                Button(
                                    onClick = { onCopyLinkAndPassword(entry) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Link + hasło", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            OutlinedButton(
                                onClick = { onCopyLinkOnly(entry) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Sam link", style = MaterialTheme.typography.labelSmall)
                            }
                            if (!entry.password.isNullOrEmpty()) {
                                OutlinedButton(
                                    onClick = { onCopyPasswordOnly(entry) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Hasło", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            OutlinedButton(
                                onClick = { qrEntry = entry.shareUrl to entry.password },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, FormatUtils.formatShareText(entry.shareUrl, entry.password, entry.fileName))
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Udostępnij link Send"))
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = { onCopyFfsendCommand(entry) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onCopyBatch(entries, true) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (hasAnyPassword) "Kopiuj wszystkie (z hasłami)" else "Kopiuj wszystkie", style = MaterialTheme.typography.labelSmall)
                            }
                            if (hasAnyPassword) {
                                OutlinedButton(
                                    onClick = { onCopyBatch(entries, false) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Same linki", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val allText = entries.joinToString("\n\n") {
                                        FormatUtils.formatShareText(it.shareUrl, it.password, it.fileName)
                                    }
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, allText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Udostępnij linki Send"))
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Udostępnij", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // 2. Compact File Picker + Selected Files Box
        if (selectedFiles.isEmpty()) {
            OutlinedCard(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = uploadState !is UploadUiState.Uploading) { onPickFiles() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Wybierz plik lub wiele plików", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Szyfrowanie E2E AES-128-GCM ECE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(
                        onClick = onPickFiles,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pliki", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Pliki (${selectedFiles.size}) • ${FormatUtils.formatBytes(totalSelectedBytes)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = onPickFiles,
                            enabled = uploadState !is UploadUiState.Uploading,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Zmień / dodaj", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    selectedFiles.forEach { file ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                file.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                FormatUtils.formatBytes(file.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { onRemoveFile(file.uri) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Usuń", modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactPill(
                            label = if (forceZipArchive) "Archiwum ZIP: TAK" else "Spakuj w ZIP",
                            selected = forceZipArchive,
                            leadingIcon = Icons.Default.Archive,
                            onClick = { forceZipArchive = !forceZipArchive }
                        )
                        if (selectedFiles.size == 1 || forceZipArchive) {
                            CompactPill(
                                label = if (showCustomNameField || customName.isNotEmpty()) "Nazwa ✓" else "Własna nazwa",
                                selected = showCustomNameField || customName.isNotEmpty(),
                                leadingIcon = Icons.Default.Edit,
                                onClick = { showCustomNameField = !showCustomNameField }
                            )
                        }
                        if (selectedFiles.size > 1) {
                            Text(
                                text = if (forceZipArchive) "1 link ZIP" else "${selectedFiles.size} osobne linki",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if ((selectedFiles.size == 1 || forceZipArchive) && showCustomNameField) {
                        OutlinedTextField(
                            value = customName,
                            onValueChange = { customName = it },
                            label = { Text(if (forceZipArchive) "Nazwa archiwum ZIP" else "Własna nazwa pliku") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 3. Compact Instance Selector
        Column {
            OutlinedCard(
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { instanceMenuExpanded = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${FormatUtils.countryFlag(activeInstance.country)} ${activeInstance.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Max ${FormatUtils.formatBytes(activeInstance.maxFileSizeBytes)} • ${FormatUtils.formatDurationSeconds(activeInstance.maxExpireSeconds)} • ${activeInstance.maxDownloads} pobrań",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Zmień instancję")
                }
            }

            DropdownMenu(
                expanded = instanceMenuExpanded,
                onDismissRequest = { instanceMenuExpanded = false }
            ) {
                instances.forEach { inst ->
                    val statusDot = when (inst.isOnline) {
                        true -> "🟢"
                        false -> "🔴"
                        null -> "⚪"
                    }
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text("$statusDot ${FormatUtils.countryFlag(inst.country)} ${inst.name}", fontWeight = FontWeight.Medium)
                                Text(
                                    "Max ${FormatUtils.formatBytes(inst.maxFileSizeBytes)} • ${FormatUtils.formatDurationSeconds(inst.maxExpireSeconds)} • ${inst.maxDownloads} pobrań",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            onSelectHost(inst.url)
                            instanceMenuExpanded = false
                        }
                    )
                }
            }
        }

        if (exceedsLimit) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Text(
                        "Przekroczono limit instancji (${FormatUtils.formatBytes(activeInstance.maxFileSizeBytes)}). Wybierz inną (np. send.mni.li 8 GiB).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // 4. Compact Expiry Time Row (single horizontal row)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ważność pliku", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Własny",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { showCustomLimitsDialog = true }
                )
            }
            val expireOptions = remember(activeInstance, selectedExpirySeconds) {
                (activeInstance.expireTimesList() + selectedExpirySeconds).distinct().sorted()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                expireOptions.forEach { sec ->
                    CompactPill(
                        label = FormatUtils.formatDurationSeconds(sec),
                        selected = selectedExpirySeconds == sec,
                        onClick = { selectedExpirySeconds = sec }
                    )
                }
            }
        }

        // 5. Compact Download Limit Row (single horizontal row)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Limit pobrań", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            val dlOptions = remember(activeInstance, selectedDownloads) {
                (activeInstance.downloadCountsList() + selectedDownloads).distinct().sorted()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                dlOptions.forEach { count ->
                    CompactPill(
                        label = "$count",
                        selected = selectedDownloads == count,
                        onClick = { selectedDownloads = count }
                    )
                }
            }
        }

        // 6. Password Protection + Generator
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Hasło (opcjonalne)") },
            placeholder = { Text("Puste lub wygeneruj losowe") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Row {
                    IconButton(onClick = {
                        password = FormatUtils.generatePassword(16)
                        showPassword = true
                    }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Casino, contentDescription = "Wygeneruj hasło", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { showPassword = !showPassword }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Pokaż/ukryj hasło",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // 7. Compact Auto-Copy + Incognito single row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Kopiuj:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AutoCopyMode.entries.forEach { mode ->
                CompactPill(
                    label = mode.label,
                    selected = autoCopyMode == mode,
                    onClick = { onAutoCopyModeChange(mode) }
                )
            }
            CompactPill(
                label = if (incognitoMode) "Incognito: ON" else "Incognito",
                selected = incognitoMode,
                onClick = { onIncognitoChange(!incognitoMode) }
            )
        }

        // 8. Progress / Error / Primary Action Button
        when (val st = uploadState) {
            is UploadUiState.Preparing -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Szyfrowanie i przygotowywanie...", style = MaterialTheme.typography.labelSmall)
            }
            is UploadUiState.Uploading -> {
                val progress = if (st.totalBytes > 0) (st.sentBytes.toFloat() / st.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                val counterPrefix = if (st.totalFiles > 1) "[${st.currentIndex}/${st.totalFiles}] " else ""
                Text(
                    "${counterPrefix}Wysyłanie ${st.fileName}: ${(progress * 100).toInt()}% (${FormatUtils.formatBytes(st.sentBytes)} / ${FormatUtils.formatBytes(st.totalBytes)})",
                    style = MaterialTheme.typography.labelSmall
                )
            }
            is UploadUiState.Error -> {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(st.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }
            else -> {}
        }

        Button(
            onClick = {
                onStartUpload(
                    activeInstance,
                    selectedExpirySeconds,
                    selectedDownloads,
                    password,
                    customName,
                    forceZipArchive
                )
            },
            enabled = selectedFiles.isNotEmpty() && !exceedsLimit && uploadState !is UploadUiState.Uploading && uploadState !is UploadUiState.Preparing,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Zaszyfruj i wyślij", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showCustomLimitsDialog) {
        var customMinutes by remember { mutableStateOf((selectedExpirySeconds / 60L).toString()) }
        var customDl by remember { mutableStateOf(selectedDownloads.toString()) }
        AlertDialog(
            onDismissRequest = { showCustomLimitsDialog = false },
            title = { Text("Własne limity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customMinutes,
                        onValueChange = { customMinutes = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Ważność w minutach (max ${activeInstance.maxExpireSeconds / 60L})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = customDl,
                        onValueChange = { customDl = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Limit pobrań (max ${activeInstance.maxDownloads})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mins = customMinutes.toLongOrNull()?.coerceIn(1L, activeInstance.maxExpireSeconds / 60L)
                    if (mins != null) selectedExpirySeconds = mins * 60L
                    val dls = customDl.toIntOrNull()?.coerceIn(1, activeInstance.maxDownloads)
                    if (dls != null) selectedDownloads = dls
                    showCustomLimitsDialog = false
                }) {
                    Text("Zastosuj")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomLimitsDialog = false }) { Text("Anuluj") }
            }
        )
    }

    qrEntry?.let { (url, pwd) ->
        QrDialog(
            title = "Kod QR linku Send",
            shareUrl = url,
            password = pwd,
            onCopyLink = { onCopyText("Link Send", url) },
            onCopyLinkAndPassword = { onCopyText("Link i Hasło", FormatUtils.formatShareText(url, pwd)) },
            onDismiss = { qrEntry = null }
        )
    }
}

@Composable
fun CompactPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.height(30.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

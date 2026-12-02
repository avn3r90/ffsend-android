package com.antigravity.ffsend.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.InsertDriveFile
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.ui.UploadUiState
import com.antigravity.ffsend.ui.components.QrDialog
import com.antigravity.ffsend.util.FormatUtils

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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UploadScreenContent(
    instances: List<SendInstanceEntity>,
    selectedHostUrl: String,
    selectedFiles: List<com.antigravity.ffsend.util.ResolvedUriInfo>,
    uploadState: UploadUiState,
    autoCopyMode: AutoCopyMode,
    incognitoMode: Boolean,
    initialPassword: String = "",
    initialShowPassword: Boolean = false,
    onPickFiles: () -> Unit = {},
    onRemoveFile: (android.net.Uri) -> Unit = {},
    onSelectHost: (String) -> Unit = {},
    onAutoCopyModeChange: (AutoCopyMode) -> Unit = {},
    onIncognitoChange: (Boolean) -> Unit = {},
    onStartUpload: (SendInstanceEntity, Long, Int, String?, String?, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onResetUploadState: () -> Unit = {},
    onCopyText: (String, String) -> Unit = { _, _ -> },
    onCopyLinkOnly: (com.antigravity.ffsend.data.local.UploadHistoryEntity) -> Unit = {},
    onCopyLinkAndPassword: (com.antigravity.ffsend.data.local.UploadHistoryEntity) -> Unit = {},
    onCopyPasswordOnly: (com.antigravity.ffsend.data.local.UploadHistoryEntity) -> Unit = {},
    onCopyFfsendCommand: (com.antigravity.ffsend.data.local.UploadHistoryEntity) -> Unit = {},
    onCopyBatch: (List<com.antigravity.ffsend.data.local.UploadHistoryEntity>, Boolean) -> Unit = { _, _ -> }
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Success Card if just uploaded
        if (uploadState is UploadUiState.Success) {
            val entries = (uploadState as UploadUiState.Success).entries
            val hasAnyPassword = entries.any { !it.password.isNullOrEmpty() }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            if (entries.size == 1) "Plik wysłany i zaszyfrowany!"
                            else "Wysłano i zaszyfrowano ${entries.size} plików!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    entries.forEach { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${entry.fileName} (${FormatUtils.formatBytes(entry.fileSize)})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(entry.shareUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            if (!entry.password.isNullOrEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Hasło: ${entry.password}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (entries.size > 1) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(onClick = { onCopyLinkOnly(entry) }) {
                                        Text("Kopiuj link", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (!entry.password.isNullOrEmpty()) {
                                        OutlinedButton(onClick = { onCopyLinkAndPassword(entry) }) {
                                            Text("Link + hasło", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    OutlinedButton(onClick = { qrEntry = entry.shareUrl to entry.password }) {
                                        Text("QR", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    if (entries.size == 1) {
                        val entry = entries.first()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!entry.password.isNullOrEmpty()) {
                                Button(onClick = { onCopyLinkAndPassword(entry) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kopiuj link + hasło")
                                }
                            }
                            OutlinedButton(onClick = { onCopyLinkOnly(entry) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sam link")
                            }
                            if (!entry.password.isNullOrEmpty()) {
                                OutlinedButton(onClick = { onCopyPasswordOnly(entry) }) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hasło")
                                }
                            }
                            OutlinedButton(onClick = { qrEntry = entry.shareUrl to entry.password }) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("QR")
                            }
                            OutlinedButton(onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, FormatUtils.formatShareText(entry.shareUrl, entry.password, entry.fileName))
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Udostępnij link Send"))
                            }) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Udostępnij")
                            }
                            OutlinedButton(onClick = { onCopyFfsendCommand(entry) }) {
                                Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CLI")
                            }
                        }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onCopyBatch(entries, true) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (hasAnyPassword) "Kopiuj wszystkie (z hasłami)" else "Kopiuj wszystkie linki")
                            }
                            if (hasAnyPassword) {
                                OutlinedButton(onClick = { onCopyBatch(entries, false) }) {
                                    Text("Same linki")
                                }
                            }
                            OutlinedButton(onClick = {
                                val allText = entries.joinToString("\n\n") {
                                    FormatUtils.formatShareText(it.shareUrl, it.password, it.fileName)
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, allText)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Udostępnij linki Send"))
                            }) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Udostępnij")
                            }
                        }
                    }
                    TextButton(onClick = onResetUploadState, modifier = Modifier.align(Alignment.End)) {
                        Text("Wyślij kolejny")
                    }
                }
            }
        }

        // 2. File Picker Card
        OutlinedCard(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = uploadState !is UploadUiState.Uploading) { onPickFiles() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = if (selectedFiles.isEmpty()) "Wybierz plik lub wiele plików" else "Wybrano plików: ${selectedFiles.size} (${FormatUtils.formatBytes(totalSelectedBytes)})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pliki są szyfrowane lokalnie (AES-128-GCM ECE) przed wysłaniem",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onPickFiles,
                    enabled = uploadState !is UploadUiState.Uploading
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selectedFiles.isEmpty()) "Przeglądaj pliki" else "Zmień / dodaj pliki")
                }
            }
        }

        // Selected files list
        if (selectedFiles.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectedFiles.forEach { file ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                Text("${FormatUtils.formatBytes(file.size)} • ${file.mimeType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onRemoveFile(file.uri) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Usuń", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Spakuj do archiwum ZIP", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                if (selectedFiles.size > 1) {
                                    Text(
                                        if (forceZipArchive) "Wszystkie pliki (${selectedFiles.size}) trafią do 1 archiwum ZIP"
                                        else "Każdy z ${selectedFiles.size} plików zostanie wysłany osobno",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Switch(
                            checked = forceZipArchive,
                            onCheckedChange = { forceZipArchive = it }
                        )
                    }

                    if (selectedFiles.size == 1 || forceZipArchive) {
                        OutlinedTextField(
                            value = customName,
                            onValueChange = { customName = it },
                            label = { Text(if (forceZipArchive) "Nazwa archiwum ZIP (opcjonalna)" else "Własna nazwa pliku (opcjonalna)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 3. Instance Selector
        ExposedDropdownMenuBox(
            expanded = instanceMenuExpanded,
            onExpandedChange = { instanceMenuExpanded = !instanceMenuExpanded }
        ) {
            OutlinedTextField(
                value = "${FormatUtils.countryFlag(activeInstance.country)} ${activeInstance.name}",
                onValueChange = {},
                readOnly = true,
                label = { Text("Instancja Send") },
                supportingText = {
                    Text(
                        "Limit: ${FormatUtils.formatBytes(activeInstance.maxFileSizeBytes)} • " +
                            "Max czas: ${FormatUtils.formatDurationSeconds(activeInstance.maxExpireSeconds)} • " +
                            "Max pobrań: ${activeInstance.maxDownloads}"
                    )
                },
                leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = instanceMenuExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor()
            )

            ExposedDropdownMenu(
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
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        "Wybrane pliki przekraczają limit tej instancji (${FormatUtils.formatBytes(activeInstance.maxFileSizeBytes)}). Wybierz inną instancję (np. send.mni.li 8 GiB, send.cyberjake.xyz 10 GiB).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // 4. Expiry Time Chips
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ważność pliku (czas wygaśnięcia)", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { showCustomLimitsDialog = true }) {
                    Text("Własny")
                }
            }
            val expireOptions = remember(activeInstance, selectedExpirySeconds) {
                (activeInstance.expireTimesList() + selectedExpirySeconds).distinct().sorted()
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                expireOptions.forEach { sec ->
                    FilterChip(
                        selected = selectedExpirySeconds == sec,
                        onClick = { selectedExpirySeconds = sec },
                        label = { Text(FormatUtils.formatDurationSeconds(sec)) }
                    )
                }
            }
        }

        // 5. Download Limit Chips
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Limit pobrań", style = MaterialTheme.typography.labelLarge)
            val dlOptions = remember(activeInstance, selectedDownloads) {
                (activeInstance.downloadCountsList() + selectedDownloads).distinct().sorted()
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                dlOptions.forEach { count ->
                    FilterChip(
                        selected = selectedDownloads == count,
                        onClick = { selectedDownloads = count },
                        label = { Text("$count") }
                    )
                }
            }
        }

        // 6. Password Protection + Generator
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Hasło do pliku (opcjonalne)") },
            placeholder = { Text("Zostaw puste lub wygeneruj losowe") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Row {
                    IconButton(onClick = {
                        password = FormatUtils.generatePassword(16)
                        showPassword = true
                    }) {
                        Icon(Icons.Default.Casino, contentDescription = "Wygeneruj hasło")
                    }
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Pokaż/ukryj hasło"
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // 7. Auto-Copy & Incognito Options
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Po wysłaniu kopiuj automatycznie:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoCopyMode.entries.forEach { mode ->
                        FilterChip(
                            selected = autoCopyMode == mode,
                            onClick = { onAutoCopyModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tryb incognito", style = MaterialTheme.typography.bodyMedium)
                        Text("Nie zapisuj linku ani hasła w lokalnej historii", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = incognitoMode, onCheckedChange = onIncognitoChange)
                }
            }
        }

        // 8. Progress / Error / Upload Button
        when (val st = uploadState) {
            is UploadUiState.Preparing -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Szyfrowanie i przygotowywanie archiwum...", style = MaterialTheme.typography.bodySmall)
            }
            is UploadUiState.Uploading -> {
                val progress = if (st.totalBytes > 0) (st.sentBytes.toFloat() / st.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                val counterPrefix = if (st.totalFiles > 1) "[${st.currentIndex}/${st.totalFiles}] " else ""
                Text(
                    "${counterPrefix}Wysyłanie ${st.fileName}: ${(progress * 100).toInt()}% (${FormatUtils.formatBytes(st.sentBytes)} / ${FormatUtils.formatBytes(st.totalBytes)})",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            is UploadUiState.Error -> {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(st.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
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
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Zaszyfruj i wyślij", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(16.dp))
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

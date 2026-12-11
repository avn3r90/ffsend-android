package com.antigravity.ffsend.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.antigravity.ffsend.AppLinks
import com.antigravity.ffsend.api.SendUrlParser
import com.antigravity.ffsend.ui.DownloadUiState
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.util.FormatUtils

@Composable
fun DownloadScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val urlInput by viewModel.downloadUrlInput.collectAsState()
    val passwordInput by viewModel.downloadPasswordInput.collectAsState()
    val downloadState by viewModel.downloadState.collectAsState()
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "Wklej link Send (z dowolnej instancji). Plik zostanie odszyfrowany do Download/FFSend.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = urlInput,
            onValueChange = { viewModel.setDownloadUrlInput(it) },
            label = { Text("Link Send (https://.../download/...#...)") },
            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
            trailingIcon = {
                Row {
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clipText = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        if (clipText.isNotBlank()) {
                            val extracted = SendUrlParser.extractLinkAndPassword(clipText)
                            if (extracted != null) {
                                viewModel.setDownloadUrlInput(extracted.url)
                                if (!extracted.password.isNullOrEmpty()) {
                                    viewModel.setDownloadPasswordInput(extracted.password)
                                }
                            } else {
                                val urlLine = Regex("""https?://\S+""").find(clipText)?.value ?: clipText.trim()
                                viewModel.setDownloadUrlInput(urlLine)
                            }
                        }
                    }) {
                        Icon(Icons.Default.ContentPaste, contentDescription = "Wklej ze schowka")
                    }
                    if (urlInput.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setDownloadUrlInput("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Wyczyść")
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = passwordInput,
            onValueChange = { viewModel.setDownloadPasswordInput(it) },
            label = { Text("Hasło (jeśli plik jest zabezpieczony)") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Pokaż/ukryj hasło"
                    )
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { viewModel.inspectDownloadLink() },
                enabled = downloadState !is DownloadUiState.Inspecting && downloadState !is DownloadUiState.Downloading,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sprawdź info")
            }
            Button(
                onClick = { viewModel.startDownload() },
                enabled = downloadState !is DownloadUiState.Inspecting && downloadState !is DownloadUiState.Downloading,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pobierz")
            }
        }

        when (val st = downloadState) {
            is DownloadUiState.Inspecting -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Sprawdzanie pliku i odszyfrowywanie metadanych...", style = MaterialTheme.typography.bodySmall)
            }
            is DownloadUiState.Inspected -> {
                val meta = st.info.metadata
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Informacje o pliku", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (meta != null) {
                            Text("Nazwa: ${meta.name}")
                            Text("Rozmiar: ${FormatUtils.formatBytes(st.info.totalSize)}")
                            Text("Typ MIME: ${meta.mimeType}")
                            if (st.info.ttlMillis != null) {
                                Text("Pozostały czas: ${FormatUtils.formatDurationSeconds(st.info.ttlMillis / 1000L)}")
                            }
                            Text("Protokół: Send ${st.info.apiVersion.name}")
                            val files = meta.manifest?.files.orEmpty()
                            if (files.size > 1) {
                                Text("Pliki w archiwum (${files.size}):", fontWeight = FontWeight.SemiBold)
                                files.take(10).forEach { f ->
                                    Text(" • ${f.name} (${FormatUtils.formatBytes(f.size)})", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            is DownloadUiState.Downloading -> {
                val progress = if (st.totalBytes > 0) (st.receivedBytes.toFloat() / st.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    "Pobieranie i deszyfrowanie ${st.fileName}: ${(progress * 100).toInt()}% (${FormatUtils.formatBytes(st.receivedBytes)} / ${FormatUtils.formatBytes(st.totalBytes)})",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            is DownloadUiState.Completed -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Pobrano i odszyfrowano!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text("Plik: ${st.fileName}")
                        Text("Zapisano w: ${st.savedPath}", style = MaterialTheme.typography.bodySmall)
                        if (st.savedUri != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(st.savedUri, st.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(openIntent) }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Otwórz")
                                }
                                OutlinedButton(onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = st.mimeType
                                        putExtra(Intent.EXTRA_STREAM, st.savedUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Udostępnij pobrany plik"))
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Udostępnij")
                                }
                            }
                        }
                    }
                }
            }
            is DownloadUiState.Error -> {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(st.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }
            DownloadUiState.Idle -> {}
        }

        OutlinedButton(
            onClick = { AppLinks.openDefaultLinksSettings(context) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Ustaw FFSend jako domyślną dla linków Send", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(12.dp))
    }
}

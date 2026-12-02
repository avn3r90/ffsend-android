package com.antigravity.ffsend.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antigravity.ffsend.ui.MainTab
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.util.FormatUtils

@Composable
fun InstancesScreen(viewModel: MainViewModel) {
    val instances by viewModel.instances.collectAsState()
    val defaultHostUrl by viewModel.defaultHostUrl.collectAsState()
    val isProbingAll by viewModel.isProbingAll.collectAsState()
    val probingHostUrl by viewModel.probingHostUrl.collectAsState()

    InstancesScreenContent(
        instances = instances,
        defaultHostUrl = defaultHostUrl,
        isProbingAll = isProbingAll,
        probingHostUrl = probingHostUrl,
        onProbeAll = { viewModel.probeAllInstances() },
        onSyncUpstream = { viewModel.syncUpstreamInstances() },
        onProbeSingle = { viewModel.probeSingleInstance(it) },
        onSetDefault = { viewModel.setDefaultHost(it) },
        onSelectForUpload = { url ->
            viewModel.selectUploadHost(url)
            viewModel.selectTab(MainTab.UPLOAD)
        },
        onAddCustom = { url, name, auth -> viewModel.addCustomInstance(url, name, auth) },
        onDeleteCustom = { viewModel.deleteCustomInstance(it) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstancesScreenContent(
    instances: List<com.antigravity.ffsend.data.local.SendInstanceEntity>,
    defaultHostUrl: String,
    isProbingAll: Boolean,
    probingHostUrl: String?,
    onProbeAll: () -> Unit,
    onSyncUpstream: () -> Unit,
    onProbeSingle: (com.antigravity.ffsend.data.local.SendInstanceEntity) -> Unit,
    onSetDefault: (String) -> Unit,
    onSelectForUpload: (String) -> Unit,
    onAddCustom: (String, String, String?) -> Unit,
    onDeleteCustom: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Instancje Send (${instances.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onProbeAll,
                    enabled = !isProbingAll
                ) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sprawdź wszystkie")
                }
                OutlinedButton(
                    onClick = onSyncUpstream,
                    enabled = !isProbingAll
                ) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Aktualizuj listę")
                }
                OutlinedButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dodaj własną")
                }
            }
            if (isProbingAll) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(instances, key = { it.url }) { inst ->
                val isDefault = inst.url == defaultHostUrl
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDefault) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${FormatUtils.countryFlag(inst.country)} ${inst.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    inst.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onSetDefault(inst.url) }) {
                                Icon(
                                    if (isDefault) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Ustaw jako domyślną",
                                    tint = if (isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onProbeSingle(inst) },
                                enabled = probingHostUrl != inst.url
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Sprawdź status i limity")
                            }
                            if (inst.isCustom) {
                                IconButton(onClick = { onDeleteCustom(inst.url) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Usuń własną instancję")
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val statusLabel = when (inst.isOnline) {
                                true -> "Online (${inst.latencyMs ?: 0} ms)"
                                false -> "Offline"
                                null -> "Nie sprawdzono"
                            }
                            Surface(
                                color = when (inst.isOnline) {
                                    true -> MaterialTheme.colorScheme.tertiaryContainer
                                    false -> MaterialTheme.colorScheme.errorContainer
                                    null -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(statusLabel, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "Max ${FormatUtils.formatBytes(inst.maxFileSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "Czas: ${FormatUtils.formatDurationSeconds(inst.maxExpireSeconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "Pobrań: ${inst.maxDownloads}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (!inst.serverVersion.isNullOrBlank()) {
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        inst.serverVersion,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onSelectForUpload(inst.url) }) {
                                Text("Użyj do wysłania")
                            }
                            if (!isDefault) {
                                TextButton(onClick = { onSetDefault(inst.url) }) {
                                    Text("Ustaw domyślną")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var customUrl by remember { mutableStateOf("https://") }
        var customName by remember { mutableStateOf("") }
        var basicAuth by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Dodaj własną instancję Send") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it },
                        label = { Text("Adres URL (np. https://send.moja-domena.pl)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Nazwa wyświetlana (opcjonalna)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = basicAuth,
                        onValueChange = { basicAuth = it },
                        label = { Text("HTTP Basic Auth user:hasło (opcjonalne)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (customUrl.isNotBlank()) {
                        onAddCustom(customUrl, customName, basicAuth)
                        showAddDialog = false
                    }
                }) {
                    Text("Dodaj i sprawdź")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Anuluj") }
            }
        )
    }
}

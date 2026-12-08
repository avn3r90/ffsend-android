package com.antigravity.ffsend.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.ffsend.data.local.SendInstanceEntity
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

@Composable
fun InstancesScreenContent(
    instances: List<SendInstanceEntity>,
    defaultHostUrl: String,
    isProbingAll: Boolean,
    probingHostUrl: String?,
    onProbeAll: () -> Unit,
    onSyncUpstream: () -> Unit,
    onProbeSingle: (SendInstanceEntity) -> Unit,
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
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onProbeAll,
                    enabled = !isProbingAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sprawdź (${instances.size})", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSyncUpstream,
                    enabled = !isProbingAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Aktualizuj", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Własna", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (isProbingAll) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(instances, key = { it.url }) { inst ->
                val isDefault = inst.url == defaultHostUrl
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDefault) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectForUpload(inst.url) }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${FormatUtils.countryFlag(inst.country)} ${inst.url.removePrefix("https://")}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val statusText = when (inst.isOnline) {
                                true -> "${inst.latencyMs ?: 0}ms"
                                false -> "Offline"
                                null -> null
                            }
                            if (statusText != null) {
                                Surface(
                                    color = if (inst.isOnline == true) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (inst.isOnline == true) MaterialTheme.colorScheme.onTertiaryContainer
                                        else MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                            }
                            IconButton(onClick = { onSetDefault(inst.url) }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    if (isDefault) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Ustaw jako domyślną",
                                    tint = if (isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = { onProbeSingle(inst) },
                                enabled = probingHostUrl != inst.url,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Sprawdź", modifier = Modifier.size(16.dp))
                            }
                            if (inst.isCustom) {
                                IconButton(onClick = { onDeleteCustom(inst.url) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Usuń", modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        val versionPart = inst.serverVersion?.let { " • $it" } ?: ""
                        val defaultPart = if (isDefault) " • Domyślna" else ""
                        Text(
                            text = "Max ${FormatUtils.formatBytes(inst.maxFileSizeBytes)} • ${FormatUtils.formatDurationSeconds(inst.maxExpireSeconds)} • ${inst.maxDownloads} pobrań$versionPart$defaultPart",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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

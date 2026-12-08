package com.antigravity.ffsend

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antigravity.ffsend.ui.MainTab
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.ui.screens.DownloadScreen
import com.antigravity.ffsend.ui.screens.HistoryScreen
import com.antigravity.ffsend.ui.screens.InstancesScreen
import com.antigravity.ffsend.ui.screens.UploadScreen
import com.antigravity.ffsend.ui.theme.FFSendTheme

object AppLinks {
    const val REPO_URL = "http://git.ez/fi9o/ffsend-android"
    const val RELEASES_URL = "http://git.ez/fi9o/ffsend-android/releases"
    const val OBTAINIUM_DEEP_LINK =
        "obtainium://app/%7B%22id%22%3A%22com.antigravity.ffsend%22%2C%22url%22%3A%22http%3A%2F%2Fgit.ez%2Ffi9o%2Fffsend-android%22%2C%22author%22%3A%22fi9o%22%2C%22name%22%3A%22FFSend%22%7D"
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        viewModel.handleIncomingIntent(intent)

        setContent {
            FFSendTheme {
                val context = LocalContext.current
                val currentTab by viewModel.currentTab.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                var showObtainiumDialog by remember { mutableStateOf(false) }

                val filePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenMultipleDocuments()
                ) { uris ->
                    if (uris.isNotEmpty()) {
                        viewModel.setSelectedUris(uris)
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.toastEvents.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                FFSendScaffold(
                    currentTab = currentTab,
                    onSelectTab = { viewModel.selectTab(it) },
                    onOpenObtainium = { showObtainiumDialog = true },
                    snackbarHostState = snackbarHostState
                ) {
                    when (currentTab) {
                        MainTab.UPLOAD -> UploadScreen(
                            viewModel = viewModel,
                            onPickFiles = { filePickerLauncher.launch(arrayOf("*/*")) }
                        )
                        MainTab.HISTORY -> HistoryScreen(viewModel = viewModel)
                        MainTab.DOWNLOAD -> DownloadScreen(viewModel = viewModel)
                        MainTab.INSTANCES -> InstancesScreen(viewModel = viewModel)
                    }
                }

                if (showObtainiumDialog) {
                    ObtainiumDialog(
                        onAddToObtainium = {
                            val opened = runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.OBTAINIUM_DEEP_LINK)))
                            }.isSuccess
                            if (!opened) {
                                viewModel.copyTextToClipboard("Adres repozytorium Obtainium", AppLinks.REPO_URL)
                            }
                            showObtainiumDialog = false
                        },
                        onCopyRepoUrl = {
                            viewModel.copyTextToClipboard("Adres repozytorium", AppLinks.REPO_URL)
                        },
                        onOpenReleases = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.RELEASES_URL)))
                            }
                        },
                        onDismiss = { showObtainiumDialog = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }
}

@Composable
fun FFSendScaffold(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onOpenObtainium: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable () -> Unit
) {
    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "FFSend",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (currentTab) {
                                    MainTab.UPLOAD -> "• Wyślij"
                                    MainTab.HISTORY -> "• Skarbiec"
                                    MainTab.DOWNLOAD -> "• Pobierz"
                                    MainTab.INSTANCES -> "• Instancje"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onOpenObtainium,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.SystemUpdate,
                                contentDescription = "Obtainium i aktualizacje",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(modifier = Modifier.height(64.dp)) {
                NavigationBarItem(
                    selected = currentTab == MainTab.UPLOAD,
                    onClick = { onSelectTab(MainTab.UPLOAD) },
                    icon = { Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    label = { Text("Wyślij", style = MaterialTheme.typography.labelSmall) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.HISTORY,
                    onClick = { onSelectTab(MainTab.HISTORY) },
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    label = { Text("Historia", style = MaterialTheme.typography.labelSmall) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.DOWNLOAD,
                    onClick = { onSelectTab(MainTab.DOWNLOAD) },
                    icon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    label = { Text("Pobierz", style = MaterialTheme.typography.labelSmall) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.INSTANCES,
                    onClick = { onSelectTab(MainTab.INSTANCES) },
                    icon = { Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    label = { Text("Instancje", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            content()
        }
    }
}

@Composable
private fun ObtainiumDialog(
    onAddToObtainium: () -> Unit,
    onCopyRepoUrl: () -> Unit,
    onOpenReleases: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aktualizacje przez Obtainium") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Dodaj repozytorium FFSend do aplikacji Obtainium, aby automatycznie pobierać nowe wydania APK z git.ez.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Repozytorium: ${AppLinks.REPO_URL}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onAddToObtainium, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Dodaj do Obtainium")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onCopyRepoUrl, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kopiuj URL")
                    }
                    OutlinedButton(onClick = onOpenReleases, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wydania")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Zamknij") }
        }
    )
}

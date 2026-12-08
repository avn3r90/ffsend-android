package com.antigravity.ffsend

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antigravity.ffsend.ui.AppUpdateUiState
import com.antigravity.ffsend.ui.MainTab
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.ui.screens.DownloadScreen
import com.antigravity.ffsend.ui.screens.HistoryScreen
import com.antigravity.ffsend.ui.screens.InstancesScreen
import com.antigravity.ffsend.ui.screens.UploadScreen
import com.antigravity.ffsend.ui.theme.FFSendTheme
import com.antigravity.ffsend.update.AppUpdater
import com.antigravity.ffsend.util.FormatUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
                val updateState by viewModel.updateState.collectAsState()
                val showUpdateDialog by viewModel.showUpdateDialog.collectAsState()
                val lastCheckMillis by viewModel.lastUpdateCheckMillis.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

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

                val hasUpdateBadge = updateState is AppUpdateUiState.Available ||
                    updateState is AppUpdateUiState.ReadyToInstall

                FFSendScaffold(
                    currentTab = currentTab,
                    hasUpdateBadge = hasUpdateBadge,
                    onSelectTab = { viewModel.selectTab(it) },
                    onOpenObtainium = { viewModel.openUpdateDialog() },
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

                if (showUpdateDialog) {
                    AppUpdateAndObtainiumDialog(
                        updateState = updateState,
                        lastCheckMillis = lastCheckMillis,
                        onCheckNow = { viewModel.checkForUpdates(manual = true) },
                        onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(it) },
                        onInstallDownloaded = { info, file -> viewModel.installDownloadedUpdate(info, file) },
                        onSkipVersion = { viewModel.skipUpdateVersion(it) },
                        onAddToObtainium = {
                            val opened = runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.OBTAINIUM_DEEP_LINK)))
                            }.isSuccess
                            if (!opened) {
                                viewModel.copyTextToClipboard("Adres repozytorium Obtainium", AppLinks.REPO_URL)
                            }
                            viewModel.dismissUpdateDialog()
                        },
                        onCopyRepoUrl = {
                            viewModel.copyTextToClipboard("Adres repozytorium", AppLinks.REPO_URL)
                        },
                        onOpenGitHubRelease = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        onDismiss = { viewModel.dismissUpdateDialog() }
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
    hasUpdateBadge: Boolean = false,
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
                        Box {
                            IconButton(
                                onClick = onOpenObtainium,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.SystemUpdate,
                                    contentDescription = "Aktualizacje i Obtainium",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (hasUpdateBadge) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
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
private fun AppUpdateAndObtainiumDialog(
    updateState: AppUpdateUiState,
    lastCheckMillis: Long,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: (com.antigravity.ffsend.update.AppUpdateInfo) -> Unit,
    onInstallDownloaded: (com.antigravity.ffsend.update.AppUpdateInfo, java.io.File) -> Unit,
    onSkipVersion: (String) -> Unit,
    onAddToObtainium: () -> Unit,
    onCopyRepoUrl: () -> Unit,
    onOpenGitHubRelease: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val lastCheckText = remember(lastCheckMillis) {
        if (lastCheckMillis <= 0L) "Nigdy"
        else SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(lastCheckMillis))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aktualizacje aplikacji") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Obecna wersja: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Źródło: ${AppUpdater.GITHUB_REPO} • Auto-sprawdzanie co 6h i przy starcie (ostatnio: $lastCheckText)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (updateState) {
                    is AppUpdateUiState.Checking -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Sprawdzanie nowej wersji na GitHubie...", style = MaterialTheme.typography.bodySmall)
                    }
                    is AppUpdateUiState.UpToDate -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Używasz najnowszej dostępnej wersji.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is AppUpdateUiState.Available -> {
                        val info = updateState.info
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Dostępna nowa wersja: ${info.tagName} (${FormatUtils.formatBytes(info.apkSizeBytes)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (info.releaseNotes.isNotBlank()) {
                                    Text(
                                        info.releaseNotes.take(400),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { onDownloadAndInstall(info) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pobierz i zainstaluj (${info.tagName})")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { onSkipVersion(info.versionName) }, modifier = Modifier.weight(1f)) {
                                Text("Pomiń wersję", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(onClick = { onOpenGitHubRelease(info.releaseHtmlUrl) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("GitHub", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    is AppUpdateUiState.Downloading -> {
                        val progress = if (updateState.totalBytes > 0) {
                            (updateState.downloadedBytes.toFloat() / updateState.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            "Pobieranie ${updateState.info.apkName}: ${(progress * 100).toInt()}% (${FormatUtils.formatBytes(updateState.downloadedBytes)} / ${FormatUtils.formatBytes(updateState.totalBytes)})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    is AppUpdateUiState.ReadyToInstall -> {
                        Text(
                            if (updateState.needsPermission) {
                                "Nadaj aplikacji uprawnienie do instalacji pakietów w ustawieniach, a następnie kliknij przycisk poniżej."
                            } else {
                                "Pobrano ${updateState.info.apkName}. Gotowe do instalacji."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { onInstallDownloaded(updateState.info, updateState.apkFile) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Zainstaluj teraz")
                        }
                    }
                    is AppUpdateUiState.Error -> {
                        Text(
                            updateState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    AppUpdateUiState.Idle -> {}
                }

                if (updateState !is AppUpdateUiState.Checking && updateState !is AppUpdateUiState.Downloading) {
                    OutlinedButton(onClick = onCheckNow, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sprawdź aktualizację teraz")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Obtainium (git.ez)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onAddToObtainium, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Obtainium", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onCopyRepoUrl, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kopiuj git.ez", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Zamknij") }
        }
    )
}

package com.antigravity.ffsend

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.antigravity.ffsend.ui.MainTab
import com.antigravity.ffsend.ui.MainViewModel
import com.antigravity.ffsend.ui.screens.DownloadScreen
import com.antigravity.ffsend.ui.screens.HistoryScreen
import com.antigravity.ffsend.ui.screens.InstancesScreen
import com.antigravity.ffsend.ui.screens.UploadScreen
import com.antigravity.ffsend.ui.theme.FFSendTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        viewModel.handleIncomingIntent(intent)

        setContent {
            FFSendTheme {
                val currentTab by viewModel.currentTab.collectAsState()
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

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Text("FFSend", fontWeight = FontWeight.Bold)
                            }
                        )
                    },
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentTab == MainTab.UPLOAD,
                                onClick = { viewModel.selectTab(MainTab.UPLOAD) },
                                icon = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                                label = { Text("Wyślij") }
                            )
                            NavigationBarItem(
                                selected = currentTab == MainTab.HISTORY,
                                onClick = { viewModel.selectTab(MainTab.HISTORY) },
                                icon = { Icon(Icons.Default.History, contentDescription = null) },
                                label = { Text("Historia") }
                            )
                            NavigationBarItem(
                                selected = currentTab == MainTab.DOWNLOAD,
                                onClick = { viewModel.selectTab(MainTab.DOWNLOAD) },
                                icon = { Icon(Icons.Default.Download, contentDescription = null) },
                                label = { Text("Pobierz") }
                            )
                            NavigationBarItem(
                                selected = currentTab == MainTab.INSTANCES,
                                onClick = { viewModel.selectTab(MainTab.INSTANCES) },
                                icon = { Icon(Icons.Default.Dns, contentDescription = null) },
                                label = { Text("Instancje") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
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

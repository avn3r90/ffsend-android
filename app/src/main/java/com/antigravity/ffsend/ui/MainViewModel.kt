package com.antigravity.ffsend.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.ffsend.BuildConfig
import com.antigravity.ffsend.FFSendApp
import com.antigravity.ffsend.api.InstanceProbeResult
import com.antigravity.ffsend.api.RemoteInspectResult
import com.antigravity.ffsend.api.SendApiClient
import com.antigravity.ffsend.api.SendApiVersion
import com.antigravity.ffsend.api.SendUrlParser
import com.antigravity.ffsend.data.local.AutoCopyMode
import com.antigravity.ffsend.data.local.PrefsManager
import com.antigravity.ffsend.data.local.PublicInstancesSeed
import com.antigravity.ffsend.data.local.SendInstanceEntity
import com.antigravity.ffsend.data.local.UploadHistoryEntity
import com.antigravity.ffsend.update.AppUpdateInfo
import com.antigravity.ffsend.update.AppUpdater
import com.antigravity.ffsend.update.InstallLaunchResult
import com.antigravity.ffsend.update.UpdateCheckResult
import com.antigravity.ffsend.update.UpdateCheckWorker
import com.antigravity.ffsend.util.FileUtils
import com.antigravity.ffsend.util.FormatUtils
import com.antigravity.ffsend.util.ResolvedUriInfo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab {
    UPLOAD, HISTORY, DOWNLOAD, INSTANCES
}

sealed class UploadUiState {
    object Idle : UploadUiState()
    object Preparing : UploadUiState()
    data class Uploading(
        val fileName: String,
        val currentIndex: Int,
        val totalFiles: Int,
        val sentBytes: Long,
        val totalBytes: Long
    ) : UploadUiState()
    data class Success(val entries: List<UploadHistoryEntity>) : UploadUiState()
    data class Error(val message: String) : UploadUiState()
}

sealed class DownloadUiState {
    object Idle : DownloadUiState()
    object Inspecting : DownloadUiState()
    data class Inspected(val info: RemoteInspectResult) : DownloadUiState()
    data class Downloading(val fileName: String, val receivedBytes: Long, val totalBytes: Long) : DownloadUiState()
    data class Completed(val fileName: String, val savedPath: String, val savedUri: Uri?, val mimeType: String) : DownloadUiState()
    data class Error(val message: String, val needsPassword: Boolean = false) : DownloadUiState()
}

sealed class AppUpdateUiState {
    object Idle : AppUpdateUiState()
    object Checking : AppUpdateUiState()
    data class UpToDate(val currentVersion: String) : AppUpdateUiState()
    data class Available(val info: AppUpdateInfo) : AppUpdateUiState()
    data class Downloading(val info: AppUpdateInfo, val downloadedBytes: Long, val totalBytes: Long) : AppUpdateUiState()
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFile: File, val needsPermission: Boolean) : AppUpdateUiState()
    data class Error(val message: String) : AppUpdateUiState()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FFSendApp
    private val instanceDao = app.database.instanceDao()
    private val historyDao = app.database.historyDao()
    private val prefs = PrefsManager(application)
    private val apiClient = SendApiClient()

    val instances: StateFlow<List<SendInstanceEntity>> = instanceDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PublicInstancesSeed.instances)

    val history: StateFlow<List<UploadHistoryEntity>> = historyDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(MainTab.UPLOAD)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _selectedHostUrl = MutableStateFlow(prefs.defaultHostUrl)
    val selectedHostUrl: StateFlow<String> = _selectedHostUrl.asStateFlow()

    private val _defaultHostUrl = MutableStateFlow(prefs.defaultHostUrl)
    val defaultHostUrl: StateFlow<String> = _defaultHostUrl.asStateFlow()

    private val _autoCopyMode = MutableStateFlow(prefs.autoCopyMode)
    val autoCopyMode: StateFlow<AutoCopyMode> = _autoCopyMode.asStateFlow()

    private val _incognitoMode = MutableStateFlow(prefs.incognitoMode)
    val incognitoMode: StateFlow<Boolean> = _incognitoMode.asStateFlow()

    private val _selectedFiles = MutableStateFlow<List<ResolvedUriInfo>>(emptyList())
    val selectedFiles: StateFlow<List<ResolvedUriInfo>> = _selectedFiles.asStateFlow()

    private val _uploadState = MutableStateFlow<UploadUiState>(UploadUiState.Idle)
    val uploadState: StateFlow<UploadUiState> = _uploadState.asStateFlow()

    private val _downloadUrlInput = MutableStateFlow("")
    val downloadUrlInput: StateFlow<String> = _downloadUrlInput.asStateFlow()

    private val _downloadPasswordInput = MutableStateFlow("")
    val downloadPasswordInput: StateFlow<String> = _downloadPasswordInput.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadUiState>(DownloadUiState.Idle)
    val downloadState: StateFlow<DownloadUiState> = _downloadState.asStateFlow()

    private val _isProbingAll = MutableStateFlow(false)
    val isProbingAll: StateFlow<Boolean> = _isProbingAll.asStateFlow()

    private val _probingHostUrl = MutableStateFlow<String?>(null)
    val probingHostUrl: StateFlow<String?> = _probingHostUrl.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _lastUpdateCheckMillis = MutableStateFlow(prefs.lastUpdateCheckMillis)
    val lastUpdateCheckMillis: StateFlow<Long> = _lastUpdateCheckMillis.asStateFlow()

    private val _showChangelogDialog = MutableStateFlow(prefs.lastSeenChangelogVersion != BuildConfig.VERSION_NAME)
    val showChangelogDialog: StateFlow<Boolean> = _showChangelogDialog.asStateFlow()

    private val _showIncomingPasswordPrompt = MutableStateFlow(false)
    val showIncomingPasswordPrompt: StateFlow<Boolean> = _showIncomingPasswordPrompt.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            instanceDao.insertAllIgnore(PublicInstancesSeed.instances)
        }
        // Check GitHub releases on every app launch
        checkForUpdates(manual = false)
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun selectUploadHost(url: String) {
        _selectedHostUrl.value = url
    }

    fun setDefaultHost(url: String) {
        prefs.defaultHostUrl = url
        _defaultHostUrl.value = url
        _selectedHostUrl.value = url
        emitToast("Ustawiono domyślną instancję: ${url.removePrefix("https://")}")
    }

    fun setAutoCopyMode(mode: AutoCopyMode) {
        prefs.autoCopyMode = mode
        _autoCopyMode.value = mode
    }

    fun setIncognitoMode(enabled: Boolean) {
        prefs.incognitoMode = enabled
        _incognitoMode.value = enabled
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(UpdateCheckWorker.EXTRA_SHOW_UPDATE_DIALOG, false)) {
            _showUpdateDialog.value = true
            checkForUpdates(manual = true)
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = extractStreamUri(intent)
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (uri != null) {
                    setSelectedUris(listOf(uri))
                    _currentTab.value = MainTab.UPLOAD
                } else if (!sharedText.isNullOrBlank()) {
                    openExtractedShareText(sharedText)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = extractStreamUris(intent)
                if (uris.isNotEmpty()) {
                    setSelectedUris(uris)
                    _currentTab.value = MainTab.UPLOAD
                }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                if (!selectedText.isNullOrBlank()) {
                    openExtractedShareText(selectedText)
                }
            }
            Intent.ACTION_VIEW -> {
                val dataStr = intent.dataString
                if (SendUrlParser.isSendDownloadUrl(dataStr)) {
                    _downloadUrlInput.value = dataStr!!
                    _downloadPasswordInput.value = ""
                    _currentTab.value = MainTab.DOWNLOAD
                    inspectDownloadLink(promptPasswordDialog = true)
                } else if (!dataStr.isNullOrBlank() && (dataStr.startsWith("https://") || dataStr.startsWith("http://"))) {
                    openInExternalBrowser(dataStr)
                }
            }
        }
    }

    private fun openExtractedShareText(rawText: String) {
        val extracted = SendUrlParser.extractLinkAndPassword(rawText)
        if (extracted != null) {
            _downloadUrlInput.value = extracted.url
            _downloadPasswordInput.value = extracted.password.orEmpty()
            _currentTab.value = MainTab.DOWNLOAD
            inspectDownloadLink(promptPasswordDialog = true)
        } else {
            emitToast("Nie znaleziono prawidłowego linku Send (/download/...) w tekście")
        }
    }

    private fun openInExternalBrowser(url: String) {
        val targetIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        val pm = app.packageManager
        val candidates = pm.queryIntentActivities(targetIntent, 0)
            .filter { it.activityInfo.packageName != app.packageName }
        val firstExternal = candidates.firstOrNull()
        if (firstExternal != null) {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setClassName(firstExternal.activityInfo.packageName, firstExternal.activityInfo.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { app.startActivity(browserIntent) }
        } else {
            emitToast("Otwórz link w przeglądarce: $url")
        }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUris(intent: Intent): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) ?: emptyList()
        } else {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM) ?: emptyList()
        }
    }

    fun setSelectedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    FileUtils.inspectUri(app, uri)
                }
            }
            _selectedFiles.value = resolved
            _uploadState.value = UploadUiState.Idle
        }
    }

    fun removeSelectedFile(uri: Uri) {
        _selectedFiles.value = _selectedFiles.value.filterNot { it.uri == uri }
    }

    fun clearSelectedFiles() {
        _selectedFiles.value = emptyList()
        _uploadState.value = UploadUiState.Idle
    }

    fun resetUploadState() {
        _uploadState.value = UploadUiState.Idle
    }

    fun startUpload(
        instance: SendInstanceEntity,
        expirySeconds: Long,
        downloadLimit: Int,
        password: String?,
        customName: String?,
        forceZipArchive: Boolean
    ) {
        val currentFiles = _selectedFiles.value
        if (currentFiles.isEmpty()) {
            emitToast("Najpierw wybierz plik do wysłania")
            return
        }

        viewModelScope.launch {
            _uploadState.value = UploadUiState.Preparing
            val apiVer = if (instance.apiVersion == "V2") SendApiVersion.V2 else SendApiVersion.V3

            // Upload either as one ZIP archive or each file individually
            val uploadUnits: List<List<ResolvedUriInfo>> = if (forceZipArchive || currentFiles.size == 1) {
                listOf(currentFiles)
            } else {
                currentFiles.map { listOf(it) }
            }

            val uploadedEntries = mutableListOf<UploadHistoryEntity>()
            val totalUnits = uploadUnits.size

            for ((index, unitFiles) in uploadUnits.withIndex()) {
                val prepared = runCatching {
                    withContext(Dispatchers.IO) {
                        FileUtils.prepareUploadSource(
                            context = app,
                            uris = unitFiles.map { it.uri },
                            customName = if (totalUnits == 1) customName else null,
                            forceZipArchive = forceZipArchive
                        )
                    }
                }.getOrElse { err ->
                    val prefix = if (uploadedEntries.isNotEmpty()) "Wysłano ${uploadedEntries.size}/$totalUnits. " else ""
                    _uploadState.value = UploadUiState.Error("${prefix}Błąd przygotowania pliku: ${err.message}")
                    return@launch
                }

                try {
                    if (prepared.sizeBytes > instance.maxFileSizeBytes) {
                        val prefix = if (uploadedEntries.isNotEmpty()) "Wysłano ${uploadedEntries.size}/$totalUnits. " else ""
                        _uploadState.value = UploadUiState.Error(
                            "${prefix}Plik ${prepared.displayName} (${FormatUtils.formatBytes(prepared.sizeBytes)}) przekracza limit instancji (${FormatUtils.formatBytes(instance.maxFileSizeBytes)})"
                        )
                        return@launch
                    }

                    _uploadState.value = UploadUiState.Uploading(
                        fileName = prepared.displayName,
                        currentIndex = index + 1,
                        totalFiles = totalUnits,
                        sentBytes = 0L,
                        totalBytes = prepared.sizeBytes
                    )

                    val uploadResult = apiClient.upload(
                        hostUrl = instance.url,
                        apiVersion = apiVer,
                        fileName = prepared.displayName,
                        mimeType = prepared.mimeType,
                        plainSize = prepared.sizeBytes,
                        manifestFiles = prepared.manifestFiles,
                        expirySeconds = expirySeconds,
                        downloadLimit = downloadLimit,
                        password = password?.takeIf { it.isNotEmpty() },
                        basicAuth = instance.basicAuth,
                        inputStreamProvider = prepared.openInputStream,
                        onProgress = { sent, total ->
                            _uploadState.value = UploadUiState.Uploading(
                                fileName = prepared.displayName,
                                currentIndex = index + 1,
                                totalFiles = totalUnits,
                                sentBytes = sent,
                                totalBytes = total
                            )
                        }
                    )

                    val entry = UploadHistoryEntity(
                        fileId = uploadResult.fileId,
                        hostUrl = uploadResult.hostUrl,
                        shareUrl = uploadResult.shareUrl,
                        ownerToken = uploadResult.ownerToken,
                        secretEncoded = uploadResult.secretEncoded,
                        fileName = uploadResult.fileName,
                        fileSize = uploadResult.fileSize,
                        mimeType = uploadResult.mimeType,
                        password = uploadResult.password,
                        downloadLimit = uploadResult.downloadLimit,
                        downloadCount = 0,
                        expirySeconds = uploadResult.expirySeconds,
                        uploadedAtMillis = uploadResult.uploadedAtMillis,
                        expiresAtMillis = uploadResult.expiresAtMillis,
                        apiVersion = uploadResult.apiVersion.name,
                        sourceUri = if (unitFiles.size == 1) unitFiles.first().uri.toString() else null
                    )

                    val savedId = if (!prefs.incognitoMode) {
                        withContext(Dispatchers.IO) { historyDao.insert(entry) }
                    } else 0L

                    uploadedEntries.add(entry.copy(localId = savedId))
                } catch (e: Exception) {
                    val prefix = if (uploadedEntries.isNotEmpty()) "Wysłano ${uploadedEntries.size}/$totalUnits. " else ""
                    _uploadState.value = UploadUiState.Error("${prefix}Błąd wysyłania ${prepared.displayName}: ${e.message ?: "nieznany błąd"}")
                    return@launch
                } finally {
                    prepared.cleanup()
                }
            }

            _uploadState.value = UploadUiState.Success(uploadedEntries)
            _selectedFiles.value = emptyList()

            when (prefs.autoCopyMode) {
                AutoCopyMode.LINK_AND_PASSWORD -> {
                    val clip = if (uploadedEntries.size == 1) {
                        val single = uploadedEntries.first()
                        FormatUtils.formatShareText(single.shareUrl, single.password, null)
                    } else {
                        uploadedEntries.joinToString("\n\n") {
                            FormatUtils.formatShareText(it.shareUrl, it.password, it.fileName)
                        }
                    }
                    copyTextToClipboard("FFSend Link", clip, silent = true)
                    val hasPwd = uploadedEntries.any { !it.password.isNullOrEmpty() }
                    emitToast(
                        if (hasPwd) "Wysłano (${uploadedEntries.size})! Linki i hasła skopiowane do schowka"
                        else "Wysłano (${uploadedEntries.size})! Linki skopiowane do schowka"
                    )
                }
                AutoCopyMode.LINK_ONLY -> {
                    copyTextToClipboard(
                        "FFSend Link",
                        uploadedEntries.joinToString("\n") { it.shareUrl },
                        silent = true
                    )
                    emitToast("Wysłano (${uploadedEntries.size})! Linki skopiowane do schowka")
                }
                AutoCopyMode.NONE -> emitToast("Wysłano plików: ${uploadedEntries.size}")
            }
        }
    }

    fun refreshRemoteStatus(item: UploadHistoryEntity) {
        viewModelScope.launch {
            try {
                val instance = withContext(Dispatchers.IO) { instanceDao.getByUrl(item.hostUrl) }
                val info = apiClient.info(item.hostUrl, item.fileId, item.ownerToken, instance?.basicAuth)
                val now = System.currentTimeMillis()
                withContext(Dispatchers.IO) {
                    historyDao.updateRemoteStatus(
                        localId = item.localId,
                        dLimit = info.dlimit,
                        dCount = info.dtotal,
                        expiresAt = now + info.ttl,
                        expired = info.ttl <= 0 || info.dtotal >= info.dlimit,
                        syncedAt = now
                    )
                }
                emitToast("Odświeżono: pobrania ${info.dtotal}/${info.dlimit}, pozostało ${FormatUtils.formatDurationSeconds(info.ttl / 1000L)}")
            } catch (e: Exception) {
                val now = System.currentTimeMillis()
                if (e.message?.contains("wygasł", ignoreCase = true) == true) {
                    withContext(Dispatchers.IO) { historyDao.markExpired(item.localId, now) }
                    emitToast("Plik wygasł lub został już usunięty z serwera")
                } else {
                    emitToast("Nie udało się odświeżyć: ${e.message}")
                }
            }
        }
    }

    fun updateRemotePassword(item: UploadHistoryEntity, newPassword: String) {
        viewModelScope.launch {
            try {
                val instance = withContext(Dispatchers.IO) { instanceDao.getByUrl(item.hostUrl) }
                apiClient.setPassword(
                    hostUrl = item.hostUrl,
                    fileId = item.fileId,
                    ownerToken = item.ownerToken,
                    shareUrl = item.shareUrl,
                    newPassword = newPassword,
                    basicAuth = instance?.basicAuth
                )
                withContext(Dispatchers.IO) {
                    historyDao.updatePassword(item.localId, newPassword.takeIf { it.isNotEmpty() })
                }
                emitToast(
                    if (newPassword.isEmpty()) "Usunięto ochronę hasłem"
                    else "Zaktualizowano hasło na serwerze i w schowku aplikacji"
                )
            } catch (e: Exception) {
                emitToast("Błąd zmiany hasła: ${e.message}")
            }
        }
    }

    fun updateRemoteDownloadLimit(item: UploadHistoryEntity, newLimit: Int) {
        viewModelScope.launch {
            try {
                val instance = withContext(Dispatchers.IO) { instanceDao.getByUrl(item.hostUrl) }
                apiClient.updateDownloadLimit(
                    hostUrl = item.hostUrl,
                    fileId = item.fileId,
                    ownerToken = item.ownerToken,
                    downloadLimit = newLimit,
                    basicAuth = instance?.basicAuth
                )
                withContext(Dispatchers.IO) {
                    historyDao.updateDownloadLimit(item.localId, newLimit)
                }
                emitToast("Zmieniono limit pobrań na $newLimit")
            } catch (e: Exception) {
                emitToast("Błąd zmiany limitu pobrań: ${e.message}")
            }
        }
    }

    fun deleteRemoteFile(item: UploadHistoryEntity) {
        viewModelScope.launch {
            try {
                val instance = withContext(Dispatchers.IO) { instanceDao.getByUrl(item.hostUrl) }
                apiClient.deleteFile(item.hostUrl, item.fileId, item.ownerToken, instance?.basicAuth)
                withContext(Dispatchers.IO) {
                    historyDao.markDeleted(item.localId, System.currentTimeMillis())
                }
                emitToast("Usunięto plik z serwera")
            } catch (e: Exception) {
                emitToast("Błąd usuwania z serwera: ${e.message}")
            }
        }
    }

    fun deleteLocalHistoryItem(item: UploadHistoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            historyDao.deleteById(item.localId)
        }
    }

    fun clearExpiredHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            historyDao.clearExpiredAndDeleted(System.currentTimeMillis())
            emitToast("Wyczyszczono wygasłe wpisy")
        }
    }

    fun prepareReupload(item: UploadHistoryEntity) {
        val uriStr = item.sourceUri
        if (uriStr.isNullOrBlank()) {
            emitToast("Brak lokalnego pliku źródłowego dla tego wpisu")
            return
        }
        val uri = Uri.parse(uriStr)
        _selectedHostUrl.value = item.hostUrl
        setSelectedUris(listOf(uri))
        _currentTab.value = MainTab.UPLOAD
        emitToast("Wczytano plik do ponownego wysłania")
    }

    // --- Download Tab ---

    fun setDownloadUrlInput(url: String) {
        _downloadUrlInput.value = url
    }

    fun setDownloadPasswordInput(password: String) {
        _downloadPasswordInput.value = password
    }

    fun inspectDownloadLink(promptPasswordDialog: Boolean = false) {
        val url = _downloadUrlInput.value.trim()
        if (url.isBlank()) {
            emitToast("Wklej link Send")
            return
        }
        val password = _downloadPasswordInput.value.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            _downloadState.value = DownloadUiState.Inspecting
            try {
                val parsed = SendUrlParser.parse(url)
                val instance = withContext(Dispatchers.IO) { instanceDao.getByUrl(parsed.hostUrl) }
                val res = apiClient.inspectRemoteFile(url, password, instance?.basicAuth)
                if (res.requiresPassword && password == null) {
                    _downloadState.value = DownloadUiState.Error(
                        message = "Ten plik jest chroniony hasłem. Wpisz hasło i spróbuj ponownie.",
                        needsPassword = true
                    )
                    if (promptPasswordDialog) {
                        _showIncomingPasswordPrompt.value = true
                    }
                } else {
                    _downloadState.value = DownloadUiState.Inspected(res)
                    _showIncomingPasswordPrompt.value = false
                }
            } catch (e: Exception) {
                val needsPwd = e.message?.contains("hasł", ignoreCase = true) == true
                _downloadState.value = DownloadUiState.Error(e.message ?: "Błąd sprawdzania linku", needsPwd)
                if (promptPasswordDialog && needsPwd) {
                    _showIncomingPasswordPrompt.value = true
                }
            }
        }
    }

    fun dismissIncomingPasswordPrompt() {
        _showIncomingPasswordPrompt.value = false
    }

    fun startDownload() {
        val url = _downloadUrlInput.value.trim()
        if (url.isBlank()) {
            emitToast("Wklej link Send")
            return
        }
        val password = _downloadPasswordInput.value.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            _downloadState.value = DownloadUiState.Inspecting
            try {
                val parsed = SendUrlParser.parse(url)
                val instance = withContext(Dispatchers.IO) { instanceDao.getByUrl(parsed.hostUrl) }
                var savedTarget: FileUtils.DownloadTarget? = null
                val inspected = apiClient.download(
                    shareUrl = url,
                    password = password,
                    basicAuth = instance?.basicAuth,
                    outputStreamProvider = { fileName, mimeType, _ ->
                        val target = FileUtils.createDownloadTarget(app, fileName, mimeType)
                        savedTarget = target
                        target.openOutputStream()
                    },
                    onProgress = { received, total ->
                        val name = savedTarget?.displayName ?: "plik"
                        _downloadState.value = DownloadUiState.Downloading(name, received, total)
                    }
                )
                val target = savedTarget
                _showIncomingPasswordPrompt.value = false
                _downloadState.value = DownloadUiState.Completed(
                    fileName = target?.displayName ?: inspected.metadata?.name ?: "plik",
                    savedPath = target?.filePath ?: "Download/FFSend",
                    savedUri = target?.uri,
                    mimeType = inspected.metadata?.mimeType ?: "application/octet-stream"
                )
                emitToast("Pobrano i odszyfrowano do Pobranych (FFSend)")
            } catch (e: Exception) {
                val needsPwd = e.message?.contains("hasł", ignoreCase = true) == true
                _downloadState.value = DownloadUiState.Error(e.message ?: "Błąd pobierania", needsPwd)
            }
        }
    }

    // --- Instances Tab ---

    fun probeSingleInstance(instance: SendInstanceEntity) {
        viewModelScope.launch {
            _probingHostUrl.value = instance.url
            try {
                val probe = apiClient.probeInstance(instance.url, instance.basicAuth)
                withContext(Dispatchers.IO) {
                    instanceDao.upsert(applyProbe(instance, probe))
                }
                emitToast(
                    if (probe.isOnline) "${instance.name}: Online (${probe.latencyMs} ms)"
                    else "${instance.name}: Offline (${probe.errorMessage})"
                )
            } finally {
                _probingHostUrl.value = null
            }
        }
    }

    fun probeAllInstances() {
        if (_isProbingAll.value) return
        viewModelScope.launch {
            _isProbingAll.value = true
            try {
                val all = withContext(Dispatchers.IO) { instanceDao.getAll() }
                val updated = withContext(Dispatchers.IO) {
                    all.map { inst ->
                        async {
                            val probe = apiClient.probeInstance(inst.url, inst.basicAuth)
                            applyProbe(inst, probe)
                        }
                    }.awaitAll()
                }
                withContext(Dispatchers.IO) {
                    updated.forEach { instanceDao.upsert(it) }
                }
                val onlineCount = updated.count { it.isOnline == true }
                emitToast("Sprawdzono ${updated.size} instancji: $onlineCount online")
            } finally {
                _isProbingAll.value = false
            }
        }
    }

    fun syncUpstreamInstances() {
        viewModelScope.launch {
            _isProbingAll.value = true
            try {
                val upstream = apiClient.fetchUpstreamInstanceUrls()
                withContext(Dispatchers.IO) {
                    val existingMap = instanceDao.getAll().associateBy { it.url }
                    upstream.forEach { row ->
                        val prev = existingMap[row.url]
                        if (prev == null) {
                            instanceDao.upsert(
                                SendInstanceEntity(
                                    url = row.url,
                                    name = row.url.removePrefix("https://"),
                                    country = row.country.takeLast(4).trim(),
                                    maxFileSizeBytes = row.sizeLimitBytes,
                                    maxExpireSeconds = row.timeLimitSeconds,
                                    maxDownloads = row.dlLimit,
                                    downloadCountsCsv = "1,2,3,5,10,20,50,100",
                                    expireTimesCsv = "300,3600,86400,604800"
                                )
                            )
                        }
                    }
                }
                emitToast("Zsynchronizowano ${upstream.size} instancji z timvisee/send-instances")
                probeAllInstances()
            } catch (e: Exception) {
                _isProbingAll.value = false
                emitToast("Błąd synchronizacji listy: ${e.message}")
            }
        }
    }

    fun addCustomInstance(rawUrl: String, name: String, basicAuth: String?) {
        viewModelScope.launch {
            try {
                val normalized = SendUrlParser.normalizeHost(rawUrl)
                val cleanName = name.trim().ifEmpty { normalized.removePrefix("https://").removePrefix("http://") }
                val cleanAuth = basicAuth?.trim()?.takeIf { it.isNotEmpty() }
                val base = SendInstanceEntity(
                    url = normalized,
                    name = cleanName,
                    country = "CUSTOM",
                    maxFileSizeBytes = 2_684_354_560L,
                    maxExpireSeconds = 604_800L,
                    maxDownloads = 100,
                    downloadCountsCsv = "1,2,3,5,10,20,50,100",
                    expireTimesCsv = "300,3600,86400,259200,604800",
                    isCustom = true,
                    basicAuth = cleanAuth
                )
                val probe = apiClient.probeInstance(normalized, cleanAuth)
                withContext(Dispatchers.IO) {
                    instanceDao.upsert(applyProbe(base, probe))
                }
                emitToast(
                    if (probe.isOnline) "Dodano $cleanName (Online, ${probe.latencyMs} ms)"
                    else "Dodano $cleanName (Offline: ${probe.errorMessage})"
                )
            } catch (e: Exception) {
                emitToast("Błąd dodawania instancji: ${e.message}")
            }
        }
    }

    fun deleteCustomInstance(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            instanceDao.deleteCustom(url)
            if (_selectedHostUrl.value == url) {
                _selectedHostUrl.value = "https://send.vis.ee"
            }
            if (prefs.defaultHostUrl == url) {
                prefs.defaultHostUrl = "https://send.vis.ee"
                _defaultHostUrl.value = "https://send.vis.ee"
            }
        }
    }

    private fun applyProbe(inst: SendInstanceEntity, probe: InstanceProbeResult): SendInstanceEntity {
        val now = System.currentTimeMillis()
        return inst.copy(
            isOnline = probe.isOnline,
            latencyMs = probe.latencyMs,
            lastProbedAt = now,
            serverVersion = probe.serverVersion ?: inst.serverVersion,
            apiVersion = probe.apiVersion?.name ?: inst.apiVersion,
            maxFileSizeBytes = probe.maxFileSizeBytes ?: inst.maxFileSizeBytes,
            maxDownloads = probe.maxDownloads ?: inst.maxDownloads,
            maxExpireSeconds = probe.maxExpireSeconds ?: inst.maxExpireSeconds,
            downloadCountsCsv = probe.downloadCounts?.joinToString(",") ?: inst.downloadCountsCsv,
            expireTimesCsv = probe.expireTimesSeconds?.joinToString(",") ?: inst.expireTimesCsv,
            defaultDownloads = probe.defaultDownloads ?: inst.defaultDownloads,
            defaultExpireSeconds = probe.defaultExpireSeconds ?: inst.defaultExpireSeconds
        )
    }

    // --- Clipboard & Sharing ---

    fun copyLinkOnly(item: UploadHistoryEntity) {
        copyTextToClipboard("FFSend Link", item.shareUrl)
    }

    fun copyLinkAndPassword(item: UploadHistoryEntity) {
        val text = FormatUtils.formatShareText(item.shareUrl, item.password, item.fileName)
        copyTextToClipboard("FFSend Link i Hasło", text)
    }

    fun copyPasswordOnly(item: UploadHistoryEntity) {
        val pwd = item.password
        if (pwd.isNullOrEmpty()) {
            emitToast("Ten plik nie ma ustawionego hasła")
            return
        }
        copyTextToClipboard("FFSend Hasło", pwd)
    }

    fun copyFfsendCommand(item: UploadHistoryEntity) {
        val cmd = FormatUtils.formatFfsendCommand(item.shareUrl, item.password)
        copyTextToClipboard("Komenda ffsend", cmd)
    }

    fun copyBatch(items: List<UploadHistoryEntity>, includePasswords: Boolean) {
        if (items.isEmpty()) return
        val text = items.joinToString("\n\n") { item ->
            if (includePasswords) {
                FormatUtils.formatShareText(item.shareUrl, item.password, item.fileName)
            } else {
                item.shareUrl
            }
        }
        copyTextToClipboard("FFSend (${items.size})", text)
    }

    fun copyTextToClipboard(label: String, text: String, silent: Boolean = false) {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        if (!silent) {
            emitToast("Skopiowano: $label")
        }
    }

    private fun emitToast(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    // --- One-time Changelog Dialog ---

    fun openChangelogDialog() {
        _showChangelogDialog.value = true
    }

    fun dismissChangelogDialog() {
        prefs.lastSeenChangelogVersion = BuildConfig.VERSION_NAME
        _showChangelogDialog.value = false
    }

    // --- In-App GitHub Updater ---

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
        val cur = _updateState.value
        if (cur is AppUpdateUiState.Idle || cur is AppUpdateUiState.UpToDate || cur is AppUpdateUiState.Error) {
            checkForUpdates(manual = true)
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun checkForUpdates(manual: Boolean) {
        val current = _updateState.value
        if (current is AppUpdateUiState.Checking || current is AppUpdateUiState.Downloading) return

        viewModelScope.launch {
            _updateState.value = AppUpdateUiState.Checking
            try {
                when (val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val now = System.currentTimeMillis()
                        prefs.lastUpdateCheckMillis = now
                        _lastUpdateCheckMillis.value = now
                        _updateState.value = AppUpdateUiState.Available(result.info)
                        if (manual || result.info.versionName != prefs.skippedUpdateVersion) {
                            _showUpdateDialog.value = true
                        }
                    }
                    is UpdateCheckResult.UpToDate -> {
                        val now = System.currentTimeMillis()
                        prefs.lastUpdateCheckMillis = now
                        _lastUpdateCheckMillis.value = now
                        _updateState.value = AppUpdateUiState.UpToDate(BuildConfig.VERSION_NAME)
                        if (manual) {
                            emitToast("Masz najnowszą wersję (${BuildConfig.VERSION_NAME})")
                        }
                    }
                }
            } catch (e: Exception) {
                if (manual) {
                    _updateState.value = AppUpdateUiState.Error(e.message ?: "Błąd sprawdzania aktualizacji")
                } else {
                    _updateState.value = AppUpdateUiState.Idle
                }
            }
        }
    }

    fun skipUpdateVersion(versionName: String) {
        prefs.skippedUpdateVersion = versionName
        _showUpdateDialog.value = false
        emitToast("Pominięto wersję $versionName")
    }

    fun downloadAndInstallUpdate(info: AppUpdateInfo) {
        viewModelScope.launch {
            _updateState.value = AppUpdateUiState.Downloading(info, 0L, info.apkSizeBytes)
            try {
                val apkFile = AppUpdater.downloadApk(app, info) { downloaded, total ->
                    _updateState.value = AppUpdateUiState.Downloading(info, downloaded, total)
                }
                val launchRes = AppUpdater.launchApkInstaller(app, apkFile)
                _updateState.value = AppUpdateUiState.ReadyToInstall(
                    info = info,
                    apkFile = apkFile,
                    needsPermission = launchRes == InstallLaunchResult.NeedsInstallPermission
                )
                if (launchRes == InstallLaunchResult.NeedsInstallPermission) {
                    emitToast("Zezwól na instalację z tego źródła, a następnie kliknij „Zainstaluj teraz”")
                }
            } catch (e: Exception) {
                _updateState.value = AppUpdateUiState.Error("Błąd pobierania APK: ${e.message}")
            }
        }
    }

    fun installDownloadedUpdate(info: AppUpdateInfo, apkFile: File) {
        try {
            val launchRes = AppUpdater.launchApkInstaller(app, apkFile)
            _updateState.value = AppUpdateUiState.ReadyToInstall(
                info = info,
                apkFile = apkFile,
                needsPermission = launchRes == InstallLaunchResult.NeedsInstallPermission
            )
        } catch (e: Exception) {
            _updateState.value = AppUpdateUiState.Error("Nie udało się uruchomić instalatora: ${e.message}")
        }
    }
}

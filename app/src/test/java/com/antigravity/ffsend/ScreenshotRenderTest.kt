package com.antigravity.ffsend

import android.net.Uri
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.antigravity.ffsend.data.local.AutoCopyMode
import com.antigravity.ffsend.data.local.PublicInstancesSeed
import com.antigravity.ffsend.data.local.UploadHistoryEntity
import com.antigravity.ffsend.ui.MainTab
import com.antigravity.ffsend.ui.UploadUiState
import com.antigravity.ffsend.ui.screens.HistoryScreenContent
import com.antigravity.ffsend.ui.screens.InstancesScreenContent
import com.antigravity.ffsend.ui.screens.UploadScreenContent
import com.antigravity.ffsend.ui.theme.FFSendTheme
import com.antigravity.ffsend.util.ResolvedUriInfo
import org.junit.Rule
import org.junit.Test

class ScreenshotRenderTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.Light.NoActionBar"
    )

    @Test
    fun captureUploadScreen() {
        val sampleFiles = listOf(
            ResolvedUriInfo(Uri.parse("content://sample/1"), "umowa-najmu-2026.pdf", 4_250_000L, "application/pdf"),
            ResolvedUriInfo(Uri.parse("content://sample/2"), "skan-dowodu.png", 1_840_000L, "image/png")
        )
        paparazzi.snapshot(name = "01_upload") {
            FFSendTheme(darkTheme = false, dynamicColor = false) {
                FFSendScaffold(
                    currentTab = MainTab.UPLOAD,
                    onSelectTab = {},
                    onOpenObtainium = {}
                ) {
                    UploadScreenContent(
                        instances = PublicInstancesSeed.instances,
                        selectedHostUrl = "https://send.vis.ee",
                        selectedFiles = sampleFiles,
                        uploadState = UploadUiState.Idle,
                        autoCopyMode = AutoCopyMode.LINK_AND_PASSWORD,
                        incognitoMode = false,
                        initialPassword = "K9#mP2x!vQ8r",
                        initialShowPassword = true
                    )
                }
            }
        }
    }

    @Test
    fun captureHistoryScreen() {
        val now = 1_796_217_600_000L
        val sampleHistory = listOf(
            UploadHistoryEntity(
                localId = 1L,
                fileId = "b087066715",
                hostUrl = "https://send.vis.ee",
                shareUrl = "https://send.vis.ee/download/b087066715/#AbCdEfGhIjKlMnOpQrStUg",
                ownerToken = "owner123",
                secretEncoded = "AbCdEfGhIjKlMnOpQrStUg",
                fileName = "projekt-architektura.pdf",
                fileSize = 12_480_000L,
                mimeType = "application/pdf",
                password = "K9#mP2x!vQ8rL4zW",
                downloadLimit = 5,
                downloadCount = 1,
                expirySeconds = 259_200L,
                uploadedAtMillis = now - 3_600_000L,
                expiresAtMillis = now + 255_600_000L
            ),
            UploadHistoryEntity(
                localId = 2L,
                fileId = "99a8c7d102",
                hostUrl = "https://send.cyberjake.xyz",
                shareUrl = "https://send.cyberjake.xyz/download/99a8c7d102/#ZyXwVuTsRqPoNmLkJiHgFw",
                ownerToken = "owner456",
                secretEncoded = "ZyXwVuTsRqPoNmLkJiHgFw",
                fileName = "backup-bazy-2026.zip",
                fileSize = 842_000_000L,
                mimeType = "application/zip",
                password = "X7!pL9qR#2tV",
                downloadLimit = 10,
                downloadCount = 3,
                expirySeconds = 604_800L,
                uploadedAtMillis = now - 7_200_000L,
                expiresAtMillis = now + 597_600_000L
            ),
            UploadHistoryEntity(
                localId = 3L,
                fileId = "44f12a8811",
                hostUrl = "https://upload.nolog.cz",
                shareUrl = "https://upload.nolog.cz/download/44f12a8811/#QwErTyUiOpAsDfGhJkLzXw",
                ownerToken = "owner789",
                secretEncoded = "QwErTyUiOpAsDfGhJkLzXw",
                fileName = "notatki-spotkanie.txt",
                fileSize = 24_576L,
                mimeType = "text/plain",
                password = null,
                downloadLimit = 1,
                downloadCount = 0,
                expirySeconds = 86_400L,
                uploadedAtMillis = now - 1_800_000L,
                expiresAtMillis = now + 84_600_000L
            )
        )
        paparazzi.snapshot(name = "02_history") {
            FFSendTheme(darkTheme = false, dynamicColor = false) {
                FFSendScaffold(
                    currentTab = MainTab.HISTORY,
                    onSelectTab = {},
                    onOpenObtainium = {}
                ) {
                    HistoryScreenContent(
                        history = sampleHistory,
                        nowMillis = now,
                        initialRevealedIds = setOf(1L)
                    )
                }
            }
        }
    }

    @Test
    fun captureInstancesScreen() {
        val latencies = listOf(38L, 54L, 142L, 47L, 61L, 73L, 88L)
        val sampleInstances = PublicInstancesSeed.instances.mapIndexed { idx, inst ->
            if (idx < latencies.size) {
                inst.copy(
                    isOnline = true,
                    latencyMs = latencies[idx],
                    serverVersion = "v3.5.1"
                )
            } else inst
        }
        paparazzi.snapshot(name = "03_instances") {
            FFSendTheme(darkTheme = false, dynamicColor = false) {
                FFSendScaffold(
                    currentTab = MainTab.INSTANCES,
                    onSelectTab = {},
                    onOpenObtainium = {}
                ) {
                    InstancesScreenContent(
                        instances = sampleInstances,
                        defaultHostUrl = "https://send.vis.ee",
                        isProbingAll = false,
                        probingHostUrl = null,
                        onProbeAll = {},
                        onSyncUpstream = {},
                        onProbeSingle = {},
                        onSetDefault = {},
                        onSelectForUpload = {},
                        onAddCustom = { _, _, _ -> },
                        onDeleteCustom = {}
                    )
                }
            }
        }
    }
}

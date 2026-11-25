package com.antigravity.ffsend.util

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.antigravity.ffsend.api.ManifestFile
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class PreparedUploadSource(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val manifestFiles: List<ManifestFile>,
    val isTemporaryArchive: Boolean,
    val tempFile: File?,
    val openInputStream: () -> InputStream
) {
    fun cleanup() {
        if (isTemporaryArchive) {
            tempFile?.delete()
        }
    }
}

data class ResolvedUriInfo(
    val uri: Uri,
    val name: String,
    val size: Long,
    val mimeType: String
)

object FileUtils {

    fun inspectUri(context: Context, uri: Uri): ResolvedUriInfo {
        val cr: ContentResolver = context.contentResolver
        var name = "plik"
        var size = -1L

        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }

        if (size < 0L) {
            // Fallback: measure stream length if provider did not report SIZE
            cr.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length >= 0) size = afd.length
            }
        }
        if (size < 0L) {
            var measured = 0L
            val buf = ByteArray(16384)
            cr.openInputStream(uri)?.use { input ->
                while (true) {
                    val r = input.read(buf)
                    if (r == -1) break
                    measured += r
                }
            }
            size = measured
        }

        val mime = cr.getType(uri) ?: "application/octet-stream"
        return ResolvedUriInfo(uri = uri, name = name, size = size, mimeType = mime)
    }

    fun prepareUploadSource(
        context: Context,
        uris: List<Uri>,
        customName: String?,
        forceZipArchive: Boolean
    ): PreparedUploadSource {
        require(uris.isNotEmpty()) { "Nie wybrano żadnych plików" }
        val resolved = uris.map { inspectUri(context, it) }

        if (resolved.size == 1 && !forceZipArchive) {
            val single = resolved.first()
            val finalName = customName?.trim()?.takeIf { it.isNotEmpty() } ?: single.name
            val manifest = listOf(ManifestFile(name = finalName, mimeType = single.mimeType, size = single.size))
            return PreparedUploadSource(
                displayName = finalName,
                mimeType = single.mimeType,
                sizeBytes = single.size,
                manifestFiles = manifest,
                isTemporaryArchive = false,
                tempFile = null,
                openInputStream = {
                    context.contentResolver.openInputStream(single.uri)
                        ?: throw IllegalStateException("Nie można otworzyć pliku: ${single.name}")
                }
            )
        }

        // Pack multiple files (or single file with archive enabled) into a ZIP archive
        val archiveName = customName?.trim()?.takeIf { it.isNotEmpty() }?.let {
            if (it.endsWith(".zip", ignoreCase = true)) it else "$it.zip"
        } ?: "Send-Archive.zip"

        val tempZip = File(context.cacheDir, "send_archive_${System.currentTimeMillis()}.zip")
        val usedNames = HashSet<String>()
        val manifestFiles = mutableListOf<ManifestFile>()

        ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
            val buf = ByteArray(65536)
            for (item in resolved) {
                var entryName = item.name
                var idx = 1
                while (!usedNames.add(entryName)) {
                    val dot = item.name.lastIndexOf('.')
                    entryName = if (dot > 0) {
                        "${item.name.substring(0, dot)}_$idx${item.name.substring(dot)}"
                    } else {
                        "${item.name}_$idx"
                    }
                    idx++
                }
                zos.putNextEntry(ZipEntry(entryName))
                context.contentResolver.openInputStream(item.uri)?.use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        zos.write(buf, 0, read)
                    }
                }
                zos.closeEntry()
                manifestFiles.add(ManifestFile(name = entryName, mimeType = item.mimeType, size = item.size))
            }
        }

        return PreparedUploadSource(
            displayName = archiveName,
            mimeType = "application/zip",
            sizeBytes = tempZip.length(),
            manifestFiles = manifestFiles,
            isTemporaryArchive = true,
            tempFile = tempZip,
            openInputStream = { tempZip.inputStream() }
        )
    }

    data class DownloadTarget(
        val uri: Uri?,
        val filePath: String?,
        val displayName: String,
        val openOutputStream: () -> OutputStream
    )

    fun createDownloadTarget(context: Context, fileName: String, mimeType: String): DownloadTarget {
        val safeName = fileName.replace(Regex("""[\\/:*?"<>|]"""), "_").ifBlank { "ffsend_download" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/FFSend")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Nie udało się utworzyć pliku w Pobranych")
            return DownloadTarget(
                uri = uri,
                filePath = "Download/FFSend/$safeName",
                displayName = safeName,
                openOutputStream = {
                    resolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Nie można zapisać pliku w Pobranych")
                }
            )
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FFSend"
            ).apply { mkdirs() }
            var outFile = File(dir, safeName)
            var counter = 1
            while (outFile.exists()) {
                val dot = safeName.lastIndexOf('.')
                val candidate = if (dot > 0) {
                    "${safeName.substring(0, dot)} ($counter)${safeName.substring(dot)}"
                } else {
                    "$safeName ($counter)"
                }
                outFile = File(dir, candidate)
                counter++
            }
            val fileUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            return DownloadTarget(
                uri = fileUri,
                filePath = outFile.absolutePath,
                displayName = outFile.name,
                openOutputStream = { FileOutputStream(outFile) }
            )
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }
}

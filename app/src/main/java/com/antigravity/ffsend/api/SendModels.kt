package com.antigravity.ffsend.api

import com.google.gson.annotations.SerializedName

enum class SendApiVersion {
    V2,
    V3
}

data class ManifestFile(
    val name: String,
    @SerializedName("type")
    val mimeType: String,
    val size: Long
)

data class Manifest(
    val files: List<ManifestFile>
)

data class MetadataPayloadV3(
    val name: String,
    @SerializedName("type")
    val mimeType: String,
    val size: Long,
    val manifest: Manifest
)

data class DecryptedMetadata(
    val name: String,
    @SerializedName("type")
    val mimeType: String,
    val size: Long? = null,
    val iv: String? = null,
    val manifest: Manifest? = null
)

data class WsUploadRequest(
    val fileMetadata: String,
    val authorization: String,
    val timeLimit: Long,
    val dlimit: Int,
    val bearer: String? = null
)

data class WsUploadInitResponse(
    val id: String? = null,
    val url: String? = null,
    @SerializedName("ownerToken")
    val ownerToken: String? = null,
    val owner: String? = null,
    val error: Int? = null
)

data class WsUploadCompleteResponse(
    val ok: Boolean? = null,
    val error: Int? = null
)

data class ExistsResponse(
    val requiresPassword: Boolean? = null,
    val password: Boolean? = null
) {
    val needsPassword: Boolean
        get() = requiresPassword == true || password == true
}

data class RawMetadataResponse(
    val metadata: String,
    val size: Long? = null,
    val ttl: Long? = null,
    val finalDownload: Boolean? = null
)

data class InfoResponse(
    val dlimit: Int,
    val dtotal: Int,
    val ttl: Long
)

data class VersionResponse(
    val version: String? = null,
    val commit: String? = null,
    val source: String? = null
)

data class RemoteLimitsJson(
    @SerializedName("MAX_FILE_SIZE") val maxFileSize: Long? = null,
    @SerializedName("MAX_DOWNLOADS") val maxDownloads: Int? = null,
    @SerializedName("MAX_EXPIRE_SECONDS") val maxExpireSeconds: Long? = null,
    @SerializedName("MAX_FILES_PER_ARCHIVE") val maxFilesPerArchive: Int? = null
)

data class RemoteDefaultsJson(
    @SerializedName("DOWNLOADS") val downloads: Int? = null,
    @SerializedName("DOWNLOAD_COUNTS") val downloadCounts: List<Int>? = null,
    @SerializedName("EXPIRE_TIMES_SECONDS") val expireTimesSeconds: List<Long>? = null,
    @SerializedName("EXPIRE_SECONDS") val expireSeconds: Long? = null
)

data class InstanceProbeResult(
    val isOnline: Boolean,
    val apiVersion: SendApiVersion?,
    val serverVersion: String?,
    val latencyMs: Long?,
    val maxFileSizeBytes: Long?,
    val maxDownloads: Int?,
    val maxExpireSeconds: Long?,
    val downloadCounts: List<Int>?,
    val expireTimesSeconds: List<Long>?,
    val defaultDownloads: Int?,
    val defaultExpireSeconds: Long?,
    val errorMessage: String? = null
)

data class UploadResult(
    val fileId: String,
    val hostUrl: String,
    val shareUrl: String,
    val ownerToken: String,
    val secretEncoded: String,
    val fileName: String,
    val fileSize: Long,
    val mimeType: String,
    val downloadLimit: Int,
    val expirySeconds: Long,
    val password: String?,
    val apiVersion: SendApiVersion,
    val uploadedAtMillis: Long,
    val expiresAtMillis: Long
)

data class RemoteInspectResult(
    val parsedUrl: ParsedShareUrl,
    val exists: Boolean,
    val requiresPassword: Boolean,
    val metadata: DecryptedMetadata?,
    val totalSize: Long,
    val ttlMillis: Long?,
    val apiVersion: SendApiVersion,
    val nextNonce: ByteArray?,
    val usedAlternateSalt: Boolean = false
)

sealed class SendException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class FileExpiredOrMissing(message: String = "Plik wygasł lub nie istnieje na serwerze") : SendException(message)
    class PasswordRequired(message: String = "Ten plik jest chroniony hasłem") : SendException(message)
    class InvalidPassword(message: String = "Nieprawidłowe hasło lub uszkodzony link") : SendException(message)
    class LimitExceeded(message: String) : SendException(message)
    class ServerError(val code: Int, message: String) : SendException(message)
    class NetworkError(message: String, cause: Throwable? = null) : SendException(message, cause)
}

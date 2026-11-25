package com.antigravity.ffsend.api

import com.antigravity.ffsend.crypto.Base64Url
import com.antigravity.ffsend.crypto.EceStreamCrypto
import com.antigravity.ffsend.crypto.GcmStreamCrypto
import com.antigravity.ffsend.crypto.SendCrypto
import com.google.gson.Gson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.BufferedSink
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit

class SendApiClient(
    private val gson: Gson = Gson()
) {
    private val apiClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val transferClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(0, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private fun Request.Builder.withBasicAuth(basicAuth: String?): Request.Builder {
        if (!basicAuth.isNullOrBlank() && basicAuth.contains(':')) {
            val idx = basicAuth.indexOf(':')
            val user = basicAuth.substring(0, idx)
            val pass = basicAuth.substring(idx + 1)
            header("Authorization", Credentials.basic(user, pass))
        }
        return this
    }

    suspend fun probeInstance(
        hostUrl: String,
        basicAuth: String? = null
    ): InstanceProbeResult = withContext(Dispatchers.IO) {
        val normalized = SendUrlParser.normalizeHost(hostUrl)
        val startMs = System.currentTimeMillis()
        try {
            var serverVersion: String? = null
            var apiVersion: SendApiVersion? = null

            // 1. Check /__version__
            val verReq = Request.Builder()
                .url("$normalized/__version__")
                .withBasicAuth(basicAuth)
                .get()
                .build()
            apiClient.newCall(verReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val parsed = runCatching { gson.fromJson(body, VersionResponse::class.java) }.getOrNull()
                    serverVersion = parsed?.version
                    apiVersion = parseApiVersion(serverVersion)
                } else if (resp.code == 404) {
                    // __version__ removed in some newer forks; assume V3 after root check
                    apiVersion = SendApiVersion.V3
                }
            }

            // 2. Fetch root page to extract live LIMITS & DEFAULTS
            var limits: RemoteLimitsJson? = null
            var defaults: RemoteDefaultsJson? = null
            val rootOk: Boolean
            val rootReq = Request.Builder()
                .url("$normalized/")
                .withBasicAuth(basicAuth)
                .get()
                .build()
            apiClient.newCall(rootReq).execute().use { resp ->
                rootOk = resp.isSuccessful
                if (resp.isSuccessful) {
                    val html = resp.body?.string().orEmpty()
                    LIMITS_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { json ->
                        limits = runCatching { gson.fromJson(json, RemoteLimitsJson::class.java) }.getOrNull()
                    }
                    DEFAULTS_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { json ->
                        defaults = runCatching { gson.fromJson(json, RemoteDefaultsJson::class.java) }.getOrNull()
                    }
                    if (apiVersion == null) {
                        apiVersion = if (html.contains("LIMITS")) SendApiVersion.V3 else probeLegacyVersion(normalized, basicAuth)
                    }
                } else {
                    return@withContext InstanceProbeResult(
                        isOnline = false,
                        apiVersion = apiVersion,
                        serverVersion = serverVersion,
                        latencyMs = System.currentTimeMillis() - startMs,
                        maxFileSizeBytes = null,
                        maxDownloads = null,
                        maxExpireSeconds = null,
                        downloadCounts = null,
                        expireTimesSeconds = null,
                        defaultDownloads = null,
                        defaultExpireSeconds = null,
                        errorMessage = "HTTP ${resp.code}"
                    )
                }
            }

            val latency = System.currentTimeMillis() - startMs
            InstanceProbeResult(
                isOnline = rootOk,
                apiVersion = apiVersion ?: SendApiVersion.V3,
                serverVersion = serverVersion,
                latencyMs = latency,
                maxFileSizeBytes = limits?.maxFileSize,
                maxDownloads = limits?.maxDownloads,
                maxExpireSeconds = limits?.maxExpireSeconds,
                downloadCounts = defaults?.downloadCounts?.filter { it > 0 }?.distinct()?.sorted(),
                expireTimesSeconds = defaults?.expireTimesSeconds?.filter { it > 0 }?.distinct()?.sorted(),
                defaultDownloads = defaults?.downloads,
                defaultExpireSeconds = defaults?.expireSeconds
            )
        } catch (e: Exception) {
            InstanceProbeResult(
                isOnline = false,
                apiVersion = null,
                serverVersion = null,
                latencyMs = System.currentTimeMillis() - startMs,
                maxFileSizeBytes = null,
                maxDownloads = null,
                maxExpireSeconds = null,
                downloadCounts = null,
                expireTimesSeconds = null,
                defaultDownloads = null,
                defaultExpireSeconds = null,
                errorMessage = e.message ?: "Błąd połączenia"
            )
        }
    }

    private fun probeLegacyVersion(normalizedHost: String, basicAuth: String?): SendApiVersion? {
        val v3Req = Request.Builder().url("$normalizedHost/app.webmanifest").withBasicAuth(basicAuth).get().build()
        val v3Ok = runCatching { apiClient.newCall(v3Req).execute().use { it.isSuccessful } }.getOrDefault(false)
        if (v3Ok) return SendApiVersion.V3

        val v2Req = Request.Builder().url("$normalizedHost/jsconfig.js").withBasicAuth(basicAuth).get().build()
        val v2Ok = runCatching { apiClient.newCall(v2Req).execute().use { it.isSuccessful } }.getOrDefault(false)
        return if (v2Ok) SendApiVersion.V2 else null
    }

    private fun parseApiVersion(versionStr: String?): SendApiVersion? {
        if (versionStr.isNullOrBlank()) return null
        val clean = versionStr.trim().removePrefix("v")
        val major = clean.substringBefore('.').toIntOrNull() ?: return null
        return when {
            major >= 3 -> SendApiVersion.V3
            major == 2 -> SendApiVersion.V2
            else -> null
        }
    }

    suspend fun upload(
        hostUrl: String,
        apiVersion: SendApiVersion,
        fileName: String,
        mimeType: String,
        plainSize: Long,
        manifestFiles: List<ManifestFile>,
        expirySeconds: Long,
        downloadLimit: Int,
        password: String?,
        basicAuth: String? = null,
        inputStreamProvider: () -> InputStream,
        onProgress: (bytesSent: Long, totalBytes: Long) -> Unit
    ): UploadResult = withContext(Dispatchers.IO) {
        val normalizedHost = SendUrlParser.normalizeHost(hostUrl)
        val keySet = SendCrypto.KeySet.generate()

        val result = when (apiVersion) {
            SendApiVersion.V3 -> uploadV3(
                hostUrl = normalizedHost,
                keySet = keySet,
                fileName = fileName,
                mimeType = mimeType,
                plainSize = plainSize,
                manifestFiles = manifestFiles,
                expirySeconds = expirySeconds,
                downloadLimit = downloadLimit,
                basicAuth = basicAuth,
                inputStreamProvider = inputStreamProvider,
                onProgress = onProgress
            )
            SendApiVersion.V2 -> uploadV2(
                hostUrl = normalizedHost,
                keySet = keySet,
                fileName = fileName,
                mimeType = mimeType,
                plainSize = plainSize,
                expirySeconds = expirySeconds,
                downloadLimit = downloadLimit,
                basicAuth = basicAuth,
                inputStreamProvider = inputStreamProvider,
                onProgress = onProgress
            )
        }

        val cleanPassword = password?.takeIf { it.isNotEmpty() }
        if (cleanPassword != null) {
            setPassword(
                hostUrl = normalizedHost,
                fileId = result.fileId,
                ownerToken = result.ownerToken,
                shareUrl = result.shareUrl,
                newPassword = cleanPassword,
                basicAuth = basicAuth
            )
        }

        result.copy(password = cleanPassword)
    }

    private suspend fun uploadV3(
        hostUrl: String,
        keySet: SendCrypto.KeySet,
        fileName: String,
        mimeType: String,
        plainSize: Long,
        manifestFiles: List<ManifestFile>,
        expirySeconds: Long,
        downloadLimit: Int,
        basicAuth: String?,
        inputStreamProvider: () -> InputStream,
        onProgress: (Long, Long) -> Unit
    ): UploadResult {
        val metaPayload = MetadataPayloadV3(
            name = fileName,
            mimeType = mimeType,
            size = plainSize,
            manifest = Manifest(manifestFiles)
        )
        val encryptedMetadata = SendCrypto.encryptMetadata(gson.toJson(metaPayload), keySet.metaKey)
        val wsRequestObj = WsUploadRequest(
            fileMetadata = encryptedMetadata,
            authorization = "send-v1 ${keySet.authKeyEncoded}",
            timeLimit = expirySeconds,
            dlimit = downloadLimit
        )

        val wsUrl = SendUrlParser.buildWsUrl(hostUrl)
        val request = Request.Builder()
            .url(wsUrl)
            .withBasicAuth(basicAuth)
            .build()

        val openDeferred = CompletableDeferred<WebSocket>()
        val initDeferred = CompletableDeferred<WsUploadInitResponse>()
        val completeDeferred = CompletableDeferred<WsUploadCompleteResponse>()
        var stage = 0 // 0=awaiting init, 1=awaiting completion

        val ws = transferClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                openDeferred.complete(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (stage == 0) {
                    stage = 1
                    runCatching { gson.fromJson(text, WsUploadInitResponse::class.java) }
                        .onSuccess { initDeferred.complete(it) }
                        .onFailure { initDeferred.completeExceptionally(it) }
                } else {
                    runCatching { gson.fromJson(text, WsUploadCompleteResponse::class.java) }
                        .onSuccess { completeDeferred.complete(it) }
                        .onFailure { completeDeferred.completeExceptionally(it) }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                if (!initDeferred.isCompleted) {
                    initDeferred.completeExceptionally(SendException.NetworkError("Połączenie zamknięte przez serwer ($code $reason)"))
                }
                if (!completeDeferred.isCompleted) {
                    completeDeferred.completeExceptionally(SendException.NetworkError("Połączenie zamknięte przed potwierdzeniem ($code $reason)"))
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val err = SendException.NetworkError(
                    "Błąd WebSocket: ${t.message ?: response?.message ?: "nieznany błąd"}",
                    t
                )
                if (!openDeferred.isCompleted) openDeferred.completeExceptionally(err)
                if (!initDeferred.isCompleted) initDeferred.completeExceptionally(err)
                if (!completeDeferred.isCompleted) completeDeferred.completeExceptionally(err)
            }
        })

        try {
            openDeferred.await()
            ws.send(gson.toJson(wsRequestObj))

            val initResp = initDeferred.await()
            initResp.error?.let { code ->
                throw mapUploadErrorCode(code)
            }
            val fileId = initResp.id ?: throw SendException.NetworkError("Brak ID pliku w odpowiedzi serwera")
            val ownerToken = initResp.ownerToken ?: initResp.owner
                ?: throw SendException.NetworkError("Brak ownerToken w odpowiedzi serwera")
            val baseDownloadUrl = (initResp.url ?: SendUrlParser.buildDownloadPageUrl(hostUrl, fileId))
                .let { if (it.endsWith('/')) it else "$it/" }

            var plainSent = 0L
            onProgress(0L, plainSize)

            inputStreamProvider().use { input ->
                EceStreamCrypto.encryptStreaming(
                    input = input,
                    plaintextLength = plainSize,
                    ikm = keySet.secret,
                    onHeader = { header ->
                        if (!ws.send(header.toByteString())) {
                            throw SendException.NetworkError("Nie udało się wysłać nagłówka ECE")
                        }
                    },
                    onRecord = { chunk, plainRead ->
                        // Backpressure to avoid buffering large files in memory
                        while (ws.queueSize() > 512 * 1024L && !completeDeferred.isCompleted) {
                            Thread.sleep(10)
                        }
                        if (!ws.send(chunk.toByteString())) {
                            throw SendException.NetworkError("Nie udało się wysłać bloku danych")
                        }
                        plainSent += plainRead
                        onProgress(plainSent, plainSize)
                    }
                )
            }

            // Send EOF frame: single 0x00 byte in its own binary frame
            if (!ws.send(byteArrayOf(0).toByteString())) {
                throw SendException.NetworkError("Nie udało się wysłać znacznika EOF")
            }

            val completeResp = completeDeferred.await()
            completeResp.error?.let { code ->
                throw mapUploadErrorCode(code)
            }
            if (completeResp.ok != true) {
                throw SendException.ServerError(500, "Serwer nie potwierdził zakończenia wysyłania")
            }

            val now = System.currentTimeMillis()
            val shareUrl = "$baseDownloadUrl#${keySet.secretEncoded}"

            return UploadResult(
                fileId = fileId,
                hostUrl = hostUrl,
                shareUrl = shareUrl,
                ownerToken = ownerToken,
                secretEncoded = keySet.secretEncoded,
                fileName = fileName,
                fileSize = plainSize,
                mimeType = mimeType,
                downloadLimit = downloadLimit,
                expirySeconds = expirySeconds,
                password = null,
                apiVersion = SendApiVersion.V3,
                uploadedAtMillis = now,
                expiresAtMillis = now + expirySeconds * 1000L
            )
        } finally {
            runCatching { ws.close(1000, "done") }
        }
    }

    private fun uploadV2(
        hostUrl: String,
        keySet: SendCrypto.KeySet,
        fileName: String,
        mimeType: String,
        plainSize: Long,
        expirySeconds: Long,
        downloadLimit: Int,
        basicAuth: String?,
        inputStreamProvider: () -> InputStream,
        onProgress: (Long, Long) -> Unit
    ): UploadResult {
        val metaMap = mapOf(
            "iv" to Base64Url.encode(keySet.v2Iv),
            "name" to fileName,
            "type" to mimeType
        )
        val encryptedMeta = SendCrypto.encryptMetadata(gson.toJson(metaMap), keySet.metaKey)
        val encryptedLength = plainSize + 16L

        val fileBody = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength(): Long = encryptedLength
            override fun writeTo(sink: BufferedSink) {
                val buf = ByteArray(65536)
                var sent = 0L
                inputStreamProvider().use { rawIn ->
                    GcmStreamCrypto.encryptInputStream(rawIn, keySet.fileKey, keySet.v2Iv).use { encIn ->
                        while (true) {
                            val read = encIn.read(buf)
                            if (read == -1) break
                            sink.write(buf, 0, read)
                            sent += read
                            onProgress(minOf(sent, plainSize), plainSize)
                        }
                    }
                }
            }
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("data", fileName, fileBody)
            .build()

        val req = Request.Builder()
            .url(SendUrlParser.buildApiUrl(hostUrl, "upload"))
            .withBasicAuth(basicAuth)
            .header("Authorization", "send-v1 ${keySet.authKeyEncoded}")
            .header("X-File-Metadata", encryptedMeta)
            .post(multipart)
            .build()

        val initResp = transferClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw mapHttpError(resp.code, "Błąd wysyłania (Send v2)")
            }
            val bodyStr = resp.body?.string().orEmpty()
            gson.fromJson(bodyStr, WsUploadInitResponse::class.java)
        }

        val fileId = initResp.id ?: throw SendException.NetworkError("Brak ID pliku w odpowiedzi serwera")
        val ownerToken = initResp.owner ?: initResp.ownerToken
            ?: throw SendException.NetworkError("Brak ownerToken w odpowiedzi serwera")
        val baseDownloadUrl = (initResp.url ?: SendUrlParser.buildDownloadPageUrl(hostUrl, fileId))
            .let { if (it.endsWith('/')) it else "$it/" }
        val shareUrl = "$baseDownloadUrl#${keySet.secretEncoded}"

        if (downloadLimit > 0) {
            runCatching {
                updateParamsSync(hostUrl, fileId, ownerToken, downloadLimit, basicAuth)
            }
        }

        val now = System.currentTimeMillis()
        return UploadResult(
            fileId = fileId,
            hostUrl = hostUrl,
            shareUrl = shareUrl,
            ownerToken = ownerToken,
            secretEncoded = keySet.secretEncoded,
            fileName = fileName,
            fileSize = plainSize,
            mimeType = mimeType,
            downloadLimit = downloadLimit,
            expirySeconds = expirySeconds,
            password = null,
            apiVersion = SendApiVersion.V2,
            uploadedAtMillis = now,
            expiresAtMillis = now + expirySeconds * 1000L
        )
    }

    suspend fun exists(
        hostUrl: String,
        fileId: String,
        basicAuth: String? = null
    ): ExistsResponse? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(SendUrlParser.buildApiUrl(hostUrl, "exists", fileId))
            .withBasicAuth(basicAuth)
            .get()
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) throw mapHttpError(resp.code, "Błąd sprawdzania istnienia pliku")
            val body = resp.body?.string().orEmpty()
            gson.fromJson(body, ExistsResponse::class.java)
        }
    }

    suspend fun inspectRemoteFile(
        shareUrl: String,
        password: String? = null,
        basicAuth: String? = null
    ): RemoteInspectResult = withContext(Dispatchers.IO) {
        val parsed = SendUrlParser.parse(shareUrl)
        val existsResp = exists(parsed.hostUrl, parsed.fileId, basicAuth)
            ?: throw SendException.FileExpiredOrMissing()

        if (existsResp.needsPassword && password.isNullOrEmpty()) {
            return@withContext RemoteInspectResult(
                parsedUrl = parsed,
                exists = true,
                requiresPassword = true,
                metadata = null,
                totalSize = 0L,
                ttlMillis = null,
                apiVersion = SendApiVersion.V3,
                nextNonce = null
            )
        }

        val secret = parsed.secret
            ?: throw IllegalArgumentException("Brak klucza deszyfrującego (#...) w linku")
        val keySet = SendCrypto.KeySet(secret)

        // Fetch initial nonce from /download/<id>
        var nonce = fetchAuthNonce(parsed.hostUrl, parsed.fileId, basicAuth)

        // Try canonical shareUrl salt first; if password-protected & 401, retry alternate slash variant
        val saltsToTry = if (!password.isNullOrEmpty()) {
            listOf(false to parsed.canonicalShareUrl, true to parsed.alternateShareUrl)
        } else {
            listOf(false to null)
        }

        var lastAuthCode = 0
        for ((isAlternate, saltUrl) in saltsToTry) {
            if (saltUrl != null && !password.isNullOrEmpty()) {
                keySet.applyPassword(password, saltUrl)
            } else {
                keySet.resetAuthKey()
            }

            // Up to 2 attempts per salt in case nonce rotated
            repeat(2) {
                val sig = SendCrypto.signNonce(keySet.authKey, nonce)
                val metaReq = Request.Builder()
                    .url(SendUrlParser.buildApiUrl(parsed.hostUrl, "metadata", parsed.fileId))
                    .withBasicAuth(basicAuth)
                    .header("Authorization", "send-v1 $sig")
                    .get()
                    .build()

                apiClient.newCall(metaReq).execute().use { resp ->
                    val newNonce = parseNonceHeader(resp.header("WWW-Authenticate"))
                    if (newNonce != null) nonce = newNonce

                    if (resp.isSuccessful) {
                        val raw = gson.fromJson(resp.body?.string().orEmpty(), RawMetadataResponse::class.java)
                        val metaJson = SendCrypto.decryptMetadata(raw.metadata, keySet.metaKey)
                        val decrypted = gson.fromJson(metaJson, DecryptedMetadata::class.java)
                        val apiVer = if (raw.size != null && decrypted.iv != null) SendApiVersion.V2 else SendApiVersion.V3
                        val totalSize = decrypted.size ?: raw.size ?: 0L
                        return@withContext RemoteInspectResult(
                            parsedUrl = parsed,
                            exists = true,
                            requiresPassword = existsResp.needsPassword,
                            metadata = decrypted,
                            totalSize = totalSize,
                            ttlMillis = raw.ttl,
                            apiVersion = apiVer,
                            nextNonce = nonce,
                            usedAlternateSalt = isAlternate
                        )
                    } else if (resp.code == 404) {
                        throw SendException.FileExpiredOrMissing()
                    } else if (resp.code == 401) {
                        lastAuthCode = 401
                    } else {
                        throw mapHttpError(resp.code, "Błąd pobierania metadanych")
                    }
                }
            }
        }

        if (lastAuthCode == 401) {
            throw if (!password.isNullOrEmpty()) SendException.InvalidPassword() else SendException.PasswordRequired()
        }
        throw SendException.ServerError(lastAuthCode, "Nie udało się pobrać metadanych")
    }

    suspend fun download(
        shareUrl: String,
        password: String? = null,
        basicAuth: String? = null,
        outputStreamProvider: (fileName: String, mimeType: String, totalPlainSize: Long) -> OutputStream,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): RemoteInspectResult = withContext(Dispatchers.IO) {
        val inspected = inspectRemoteFile(shareUrl, password, basicAuth)
        val metadata = inspected.metadata
            ?: throw SendException.PasswordRequired()
        val secret = inspected.parsedUrl.secret
            ?: throw IllegalArgumentException("Brak klucza deszyfrującego w linku")

        val keySet = SendCrypto.KeySet(secret)
        if (!password.isNullOrEmpty()) {
            val salt = if (inspected.usedAlternateSalt) {
                inspected.parsedUrl.alternateShareUrl
            } else {
                inspected.parsedUrl.canonicalShareUrl
            }
            keySet.applyPassword(password, salt)
        }

        var nonce = inspected.nextNonce ?: fetchAuthNonce(inspected.parsedUrl.hostUrl, inspected.parsedUrl.fileId, basicAuth)

        repeat(2) { attempt ->
            val sig = SendCrypto.signNonce(keySet.authKey, nonce)
            val dlReq = Request.Builder()
                .url(SendUrlParser.buildApiUrl(inspected.parsedUrl.hostUrl, "download", inspected.parsedUrl.fileId))
                .withBasicAuth(basicAuth)
                .header("Authorization", "send-v1 $sig")
                .get()
                .build()

            transferClient.newCall(dlReq).execute().use { resp ->
                val newNonce = parseNonceHeader(resp.header("WWW-Authenticate"))
                if (newNonce != null) nonce = newNonce

                if (resp.code == 401 && attempt == 0) {
                    return@use // retry with updated nonce
                }
                if (resp.code == 404) throw SendException.FileExpiredOrMissing()
                if (resp.code == 401) throw SendException.InvalidPassword()
                if (!resp.isSuccessful) throw mapHttpError(resp.code, "Błąd pobierania pliku")

                val body = resp.body ?: throw SendException.NetworkError("Pusta odpowiedź serwera")
                val expectedCipherSize = body.contentLength().takeIf { it > 0 } ?: inspected.totalSize
                onProgress(0L, expectedCipherSize)

                val outStream = outputStreamProvider(metadata.name, metadata.mimeType, inspected.totalSize)
                outStream.use { out ->
                    body.byteStream().use { netIn ->
                        if (inspected.apiVersion == SendApiVersion.V2 && metadata.iv != null) {
                            val iv = Base64Url.decode(metadata.iv)
                            GcmStreamCrypto.decryptToStream(
                                input = netIn,
                                output = out,
                                fileKey = keySet.fileKey,
                                iv = iv,
                                onProgress = { read -> onProgress(read, expectedCipherSize) }
                            )
                        } else {
                            EceStreamCrypto.decryptStreaming(
                                input = netIn,
                                output = out,
                                ikm = secret,
                                onProgress = { read -> onProgress(read, expectedCipherSize) }
                            )
                        }
                    }
                }
                return@withContext inspected
            }
        }
        throw SendException.InvalidPassword()
    }

    suspend fun info(
        hostUrl: String,
        fileId: String,
        ownerToken: String,
        basicAuth: String? = null
    ): InfoResponse = withContext(Dispatchers.IO) {
        val bodyJson = gson.toJson(mapOf("owner_token" to ownerToken))
        val req = Request.Builder()
            .url(SendUrlParser.buildApiUrl(hostUrl, "info", fileId))
            .withBasicAuth(basicAuth)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) throw SendException.FileExpiredOrMissing()
            if (!resp.isSuccessful) throw mapHttpError(resp.code, "Błąd pobierania informacji o pliku")
            gson.fromJson(resp.body?.string().orEmpty(), InfoResponse::class.java)
        }
    }

    suspend fun updateDownloadLimit(
        hostUrl: String,
        fileId: String,
        ownerToken: String,
        downloadLimit: Int,
        basicAuth: String? = null
    ) = withContext(Dispatchers.IO) {
        updateParamsSync(hostUrl, fileId, ownerToken, downloadLimit, basicAuth)
    }

    private fun updateParamsSync(
        hostUrl: String,
        fileId: String,
        ownerToken: String,
        downloadLimit: Int,
        basicAuth: String?
    ) {
        val bodyJson = gson.toJson(mapOf("owner_token" to ownerToken, "dlimit" to downloadLimit))
        val req = Request.Builder()
            .url(SendUrlParser.buildApiUrl(hostUrl, "params", fileId))
            .withBasicAuth(basicAuth)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) throw SendException.FileExpiredOrMissing()
            if (!resp.isSuccessful) throw mapHttpError(resp.code, "Błąd aktualizacji limitu pobrań")
        }
    }

    suspend fun setPassword(
        hostUrl: String,
        fileId: String,
        ownerToken: String,
        shareUrl: String,
        newPassword: String,
        basicAuth: String? = null
    ) = withContext(Dispatchers.IO) {
        val parsed = SendUrlParser.parse(shareUrl)
        val secret = parsed.secret ?: throw IllegalArgumentException("Brak sekretu w URL")
        val keySet = SendCrypto.KeySet(secret)
        if (newPassword.isNotEmpty()) {
            keySet.applyPassword(newPassword, parsed.canonicalShareUrl)
        } else {
            keySet.resetAuthKey()
        }

        val bodyJson = gson.toJson(
            mapOf(
                "owner_token" to ownerToken,
                "auth" to keySet.authKeyEncoded
            )
        )
        val req = Request.Builder()
            .url(SendUrlParser.buildApiUrl(hostUrl, "password", fileId))
            .withBasicAuth(basicAuth)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) throw SendException.FileExpiredOrMissing()
            if (!resp.isSuccessful) throw mapHttpError(resp.code, "Błąd ustawiania hasła")
        }
    }

    suspend fun deleteFile(
        hostUrl: String,
        fileId: String,
        ownerToken: String,
        basicAuth: String? = null
    ) = withContext(Dispatchers.IO) {
        val bodyJson = gson.toJson(mapOf("owner_token" to ownerToken))
        val req = Request.Builder()
            .url(SendUrlParser.buildApiUrl(hostUrl, "delete", fileId))
            .withBasicAuth(basicAuth)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext // Already expired/deleted
            if (!resp.isSuccessful) throw mapHttpError(resp.code, "Błąd usuwania pliku z serwera")
        }
    }

    /**
     * Fetches the live public instances directory from timvisee/send-instances on GitHub.
     */
    suspend fun fetchUpstreamInstanceUrls(): List<ParsedPublicInstanceRow> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://raw.githubusercontent.com/timvisee/send-instances/master/README.md")
            .get()
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val md = resp.body?.string().orEmpty()
            parseSendInstancesMarkdown(md)
        }
    }

    private fun fetchAuthNonce(hostUrl: String, fileId: String, basicAuth: String?): ByteArray {
        val req = Request.Builder()
            .url(SendUrlParser.buildDownloadPageUrl(hostUrl, fileId))
            .withBasicAuth(basicAuth)
            .get()
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) throw SendException.FileExpiredOrMissing()
            val header = resp.header("WWW-Authenticate")
            parseNonceHeader(header)?.let { return it }
        }
        // Fallback: hit metadata without valid auth to receive 401 WWW-Authenticate nonce
        val fallbackReq = Request.Builder()
            .url(SendUrlParser.buildApiUrl(hostUrl, "metadata", fileId))
            .withBasicAuth(basicAuth)
            .get()
            .build()
        apiClient.newCall(fallbackReq).execute().use { resp ->
            if (resp.code == 404) throw SendException.FileExpiredOrMissing()
            parseNonceHeader(resp.header("WWW-Authenticate"))?.let { return it }
        }
        return ByteArray(16)
    }

    private fun parseNonceHeader(header: String?): ByteArray? {
        if (header.isNullOrBlank()) return null
        val token = header.trim().split(' ').getOrNull(1)?.trim() ?: return null
        return runCatching { Base64Url.decode(token) }.getOrNull()
    }

    private fun mapUploadErrorCode(code: Int): SendException = when (code) {
        401 -> SendException.ServerError(401, "Serwer wymaga autoryzacji (FxA)")
        413 -> SendException.LimitExceeded("Plik przekracza maksymalny rozmiar instancji")
        400 -> SendException.ServerError(400, "Nieprawidłowe parametry wysyłania (limit czasu lub pobrań)")
        else -> SendException.ServerError(code, "Błąd serwera: $code")
    }

    private fun mapHttpError(code: Int, prefix: String): SendException = when (code) {
        401 -> SendException.InvalidPassword()
        404 -> SendException.FileExpiredOrMissing()
        413 -> SendException.LimitExceeded("$prefix: plik za duży")
        else -> SendException.ServerError(code, "$prefix (HTTP $code)")
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val LIMITS_REGEX = Regex("""var\s+LIMITS\s*=\s*(\{.*?\});""")
        private val DEFAULTS_REGEX = Regex("""var\s+DEFAULTS\s*=\s*(\{.*?\});""")

        fun parseSendInstancesMarkdown(md: String): List<ParsedPublicInstanceRow> {
            val rows = mutableListOf<ParsedPublicInstanceRow>()
            val lineRegex = Regex("""(https://[^\s|]+)\s*\|\s*([^|]+)\|\s*([^|]+)\|\s*([^|]+)\|[^|]*\|\s*([^|]+)\|""")
            for (line in md.lineSequence()) {
                val m = lineRegex.find(line) ?: continue
                val url = m.groupValues[1].trim().trimEnd('/')
                val sizeStr = m.groupValues[2].trim()
                val timeStr = m.groupValues[3].trim()
                val dlStr = m.groupValues[4].trim()
                val country = m.groupValues[5].trim()
                rows.add(
                    ParsedPublicInstanceRow(
                        url = url,
                        sizeLimitBytes = parseSizeToBytes(sizeStr),
                        timeLimitSeconds = parseTimeToSeconds(timeStr),
                        dlLimit = dlStr.replace(",", "").toIntOrNull() ?: 20,
                        country = country
                    )
                )
            }
            return rows
        }

        private fun parseSizeToBytes(raw: String): Long {
            val clean = raw.trim().lowercase()
            val num = Regex("""[\d.]+""").find(clean)?.value?.toDoubleOrNull() ?: return 2_684_354_560L
            return when {
                "gib" in clean || "gb" in clean -> (num * 1024L * 1024L * 1024L).toLong()
                "mib" in clean || "mb" in clean -> (num * 1024L * 1024L).toLong()
                else -> (num * 1024L * 1024L).toLong()
            }
        }

        private fun parseTimeToSeconds(raw: String): Long {
            val clean = raw.trim().lowercase()
            val num = Regex("""[\d.]+""").find(clean)?.value?.toDoubleOrNull() ?: return 604_800L
            return when {
                "day" in clean -> (num * 86_400L).toLong()
                "hour" in clean -> (num * 3_600L).toLong()
                else -> (num * 86_400L).toLong()
            }
        }
    }
}

data class ParsedPublicInstanceRow(
    val url: String,
    val sizeLimitBytes: Long,
    val timeLimitSeconds: Long,
    val dlLimit: Int,
    val country: String
)

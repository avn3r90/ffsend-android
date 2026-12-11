package com.antigravity.ffsend.api

import com.antigravity.ffsend.crypto.Base64Url
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class ParsedShareUrl(
    val hostUrl: String,
    val fileId: String,
    val secret: ByteArray?,
    val secretEncoded: String?,
    val canonicalShareUrl: String,
    val alternateShareUrl: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedShareUrl) return false
        return hostUrl == other.hostUrl &&
            fileId == other.fileId &&
            secretEncoded == other.secretEncoded
    }

    override fun hashCode(): Int {
        var result = hostUrl.hashCode()
        result = 31 * result + fileId.hashCode()
        result = 31 * result + (secretEncoded?.hashCode() ?: 0)
        return result
    }
}

object SendUrlParser {
    private val DOWNLOAD_PATH_REGEX = Regex(""".*/download/([A-Za-z0-9_=-]{6,})/?$""")

    fun normalizeHost(rawHost: String): String {
        val trimmed = rawHost.trim()
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val httpUrl = withScheme.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Nieprawidłowy adres hosta: $rawHost")
        return httpUrl.newBuilder()
            .encodedPath("/")
            .query(null)
            .fragment(null)
            .build()
            .toString()
            .trimEnd('/')
    }

    fun parse(rawUrl: String): ParsedShareUrl {
        val trimmed = rawUrl.trim()
        val httpUrl = trimmed.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Nieprawidłowy link Send")

        val match = DOWNLOAD_PATH_REGEX.matchEntire(httpUrl.encodedPath)
            ?: throw IllegalArgumentException("Link nie zawiera prawidłowego identyfikatora pliku (/download/<id>)")
        val fileId = match.groupValues[1]

        val basePath = httpUrl.encodedPath.substringBefore("/download/").trimEnd('/')
        val hostBuilder = httpUrl.newBuilder()
            .encodedPath(if (basePath.isEmpty()) "/" else "$basePath/")
            .query(null)
            .fragment(null)
        val hostUrl = hostBuilder.build().toString().trimEnd('/')

        val fragment = httpUrl.fragment?.trim()?.takeIf { it.isNotEmpty() }
        val secretBytes = fragment?.let {
            try {
                Base64Url.decode(it)
            } catch (e: Exception) {
                throw IllegalArgumentException("Nieprawidłowy klucz tajny (fragment #...) w linku", e)
            }
        }
        val secretEncoded = secretBytes?.let { Base64Url.encode(it) }

        val canonicalBase = "$hostUrl/download/$fileId/"
        val alternateBase = "$hostUrl/download/$fileId"
        val canonicalShare = if (secretEncoded != null) "$canonicalBase#$secretEncoded" else canonicalBase
        val alternateShare = if (secretEncoded != null) "$alternateBase#$secretEncoded" else alternateBase

        return ParsedShareUrl(
            hostUrl = hostUrl,
            fileId = fileId,
            secret = secretBytes,
            secretEncoded = secretEncoded,
            canonicalShareUrl = canonicalShare,
            alternateShareUrl = alternateShare
        )
    }

    fun buildDownloadPageUrl(hostUrl: String, fileId: String): String {
        val base = normalizeHost(hostUrl)
        return "$base/download/$fileId/"
    }

    fun buildApiUrl(hostUrl: String, endpoint: String, fileId: String? = null): String {
        val base = normalizeHost(hostUrl)
        return if (fileId != null) {
            "$base/api/$endpoint/$fileId"
        } else {
            "$base/api/$endpoint"
        }
    }

    fun buildWsUrl(hostUrl: String): String {
        val httpUrl: HttpUrl = normalizeHost(hostUrl).toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Nieprawidłowy adres hosta: $hostUrl")
        val wsScheme = if (httpUrl.isHttps) "wss" else "ws"
        val portPart = if ((httpUrl.isHttps && httpUrl.port == 443) || (!httpUrl.isHttps && httpUrl.port == 80)) {
            ""
        } else {
            ":${httpUrl.port}"
        }
        return "$wsScheme://${httpUrl.host}$portPart/api/ws"
    }

    data class ExtractedShareText(
        val url: String,
        val password: String?
    )

    private val EXTRACT_SEND_URL_REGEX = Regex("""https?://[^\s<>"']+/download/[A-Za-z0-9_=-]{6,}(?:/?(?:#[A-Za-z0-9_+/=-]+)?)?""")
    private val EXTRACT_PASSWORD_REGEX = Regex("""(?:Hasło|Password)\s*:\s*([^\s\r\n]+)""", RegexOption.IGNORE_CASE)

    fun isSendDownloadUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return runCatching { parse(rawUrl) }.isSuccess
    }

    fun extractLinkAndPassword(rawText: String): ExtractedShareText? {
        val urlMatch = EXTRACT_SEND_URL_REGEX.find(rawText) ?: return null
        val url = urlMatch.value.trimEnd('.', ',', ';', ')', ']')
        if (!isSendDownloadUrl(url)) return null
        val pwd = EXTRACT_PASSWORD_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()
        return ExtractedShareText(url = url, password = pwd)
    }
}

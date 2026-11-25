package com.antigravity.ffsend.crypto

import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString

/**
 * URL-safe Base64 codec without padding (Send protocol compatible).
 */
object Base64Url {
    fun encode(data: ByteArray): String {
        return data.toByteString().base64Url().trimEnd('=')
    }

    fun decode(input: String): ByteArray {
        val cleaned = input.trim()
            .replace('-', '+')
            .replace('_', '/')
            .trimEnd('=')
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return padded.decodeBase64()?.toByteArray()
            ?: throw IllegalArgumentException("Invalid Base64 input")
    }
}

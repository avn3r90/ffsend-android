package com.antigravity.ffsend.util

import java.security.SecureRandom
import java.util.Locale

object FormatUtils {
    private const val PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%&*-_"
    private val random = SecureRandom()

    fun generatePassword(length: Int = 16): String {
        return buildString(length) {
            repeat(length) {
                append(PASSWORD_CHARS[random.nextInt(PASSWORD_CHARS.length)])
            }
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kib = bytes / 1024.0
        if (kib < 1024) return String.format(Locale.US, "%.1f KiB", kib)
        val mib = kib / 1024.0
        if (mib < 1024) return String.format(Locale.US, "%.1f MiB", mib)
        val gib = mib / 1024.0
        return String.format(Locale.US, "%.2f GiB", gib)
    }

    fun formatDurationSeconds(seconds: Long): String {
        if (seconds <= 0) return "Wygasło"
        val days = seconds / 86400
        val hours = (seconds % 86400) / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return when {
            days > 0 && hours > 0 -> "${days}d ${hours}h"
            days > 0 -> if (days == 1L) "1 dzień" else "$days dni"
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            minutes > 0 -> "${minutes}m"
            else -> "${secs}s"
        }
    }

    fun formatRemainingMillis(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffSec = (expiresAtMillis - nowMillis) / 1000L
        return if (diffSec <= 0L) "Wygasło" else formatDurationSeconds(diffSec)
    }

    fun formatShareText(shareUrl: String, password: String?, fileName: String? = null): String {
        val sb = StringBuilder()
        if (!fileName.isNullOrBlank()) {
            sb.append("Plik: ").append(fileName).append('\n')
        }
        sb.append("Link: ").append(shareUrl)
        if (!password.isNullOrEmpty()) {
            sb.append('\n').append("Hasło: ").append(password)
        }
        return sb.toString()
    }

    fun formatFfsendCommand(shareUrl: String, password: String?): String {
        return if (!password.isNullOrEmpty()) {
            "ffsend download \"$shareUrl\" --password \"$password\""
        } else {
            "ffsend download \"$shareUrl\""
        }
    }

    fun countryFlag(countryCode: String): String {
        val code = countryCode.trim().uppercase()
        if (code.length != 2) return ""
        val first = Character.codePointAt(code, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(code, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}

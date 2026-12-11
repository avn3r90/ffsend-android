package com.antigravity.ffsend.data.local

import android.content.Context
import android.content.SharedPreferences

enum class AutoCopyMode(val label: String) {
    LINK_AND_PASSWORD("Link + Hasło"),
    LINK_ONLY("Tylko link"),
    NONE("Wyłączone")
}

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ffsend_prefs", Context.MODE_PRIVATE)

    var defaultHostUrl: String
        get() = prefs.getString(KEY_DEFAULT_HOST, "https://send.vis.ee") ?: "https://send.vis.ee"
        set(value) = prefs.edit().putString(KEY_DEFAULT_HOST, value).apply()

    var autoCopyMode: AutoCopyMode
        get() {
            val raw = prefs.getString(KEY_AUTO_COPY_MODE, AutoCopyMode.LINK_AND_PASSWORD.name)
            return runCatching { AutoCopyMode.valueOf(raw ?: "") }.getOrDefault(AutoCopyMode.LINK_AND_PASSWORD)
        }
        set(value) = prefs.edit().putString(KEY_AUTO_COPY_MODE, value.name).apply()

    var incognitoMode: Boolean
        get() = prefs.getBoolean(KEY_INCOGNITO, false)
        set(value) = prefs.edit().putBoolean(KEY_INCOGNITO, value).apply()

    var lastUpdateCheckMillis: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    var skippedUpdateVersion: String?
        get() = prefs.getString(KEY_SKIPPED_UPDATE_VERSION, null)
        set(value) = prefs.edit().putString(KEY_SKIPPED_UPDATE_VERSION, value).apply()

    var lastNotifiedUpdateVersion: String?
        get() = prefs.getString(KEY_LAST_NOTIFIED_VERSION, null)
        set(value) = prefs.edit().putString(KEY_LAST_NOTIFIED_VERSION, value).apply()

    var lastSeenChangelogVersion: String?
        get() = prefs.getString(KEY_LAST_SEEN_CHANGELOG, null)
        set(value) = prefs.edit().putString(KEY_LAST_SEEN_CHANGELOG, value).apply()

    companion object {
        private const val KEY_DEFAULT_HOST = "default_host"
        private const val KEY_AUTO_COPY_MODE = "auto_copy_mode"
        private const val KEY_INCOGNITO = "incognito_mode"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check_millis"
        private const val KEY_SKIPPED_UPDATE_VERSION = "skipped_update_version"
        private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_update_version"
        private const val KEY_LAST_SEEN_CHANGELOG = "last_seen_changelog_version"
    }
}

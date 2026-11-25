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

    companion object {
        private const val KEY_DEFAULT_HOST = "default_host"
        private const val KEY_AUTO_COPY_MODE = "auto_copy_mode"
        private const val KEY_INCOGNITO = "incognito_mode"
    }
}

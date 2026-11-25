package com.antigravity.ffsend.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "send_instances")
data class SendInstanceEntity(
    @PrimaryKey
    val url: String, // Normalized without trailing slash, e.g. https://send.vis.ee
    val name: String,
    val country: String,
    val maxFileSizeBytes: Long,
    val maxExpireSeconds: Long,
    val maxDownloads: Int,
    val downloadCountsCsv: String, // e.g. "1,2,3,5,10,20"
    val expireTimesCsv: String,    // e.g. "300,3600,86400,259200"
    val defaultDownloads: Int = 1,
    val defaultExpireSeconds: Long = 86400L,
    val apiVersion: String = "V3", // V3 or V2
    val serverVersion: String? = null,
    val isOnline: Boolean? = null, // null = not probed yet
    val latencyMs: Long? = null,
    val lastProbedAt: Long? = null,
    val isCustom: Boolean = false,
    val basicAuth: String? = null,
    val notes: String? = null
) {
    fun downloadCountsList(): List<Int> =
        downloadCountsCsv.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .ifEmpty { listOf(1, 2, 3, 5, 10, 20).filter { it <= maxDownloads } }

    fun expireTimesList(): List<Long> =
        expireTimesCsv.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0 }
            .ifEmpty { listOf(300L, 3600L, 86400L, 259200L, 604800L).filter { it <= maxExpireSeconds } }
}

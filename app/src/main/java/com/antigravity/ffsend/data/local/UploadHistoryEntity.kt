package com.antigravity.ffsend.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "upload_history")
data class UploadHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val localId: Long = 0,
    val fileId: String,
    val hostUrl: String,
    val shareUrl: String,
    val ownerToken: String,
    val secretEncoded: String,
    val fileName: String,
    val fileSize: Long,
    val mimeType: String,
    val password: String?,
    val downloadLimit: Int,
    val downloadCount: Int = 0,
    val expirySeconds: Long,
    val uploadedAtMillis: Long,
    val expiresAtMillis: Long,
    val apiVersion: String = "V3",
    val sourceUri: String? = null,
    val isExpired: Boolean = false,
    val isDeleted: Boolean = false,
    val lastSyncedAtMillis: Long? = null
)

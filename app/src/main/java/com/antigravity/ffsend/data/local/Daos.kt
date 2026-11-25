package com.antigravity.ffsend.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SendInstanceDao {
    @Query("SELECT * FROM send_instances ORDER BY isCustom DESC, CASE WHEN url = 'https://send.vis.ee' THEN 0 ELSE 1 END, name ASC")
    fun observeAll(): Flow<List<SendInstanceEntity>>

    @Query("SELECT * FROM send_instances")
    suspend fun getAll(): List<SendInstanceEntity>

    @Query("SELECT * FROM send_instances WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): SendInstanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(instance: SendInstanceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(instances: List<SendInstanceEntity>)

    @Query("DELETE FROM send_instances WHERE url = :url AND isCustom = 1")
    suspend fun deleteCustom(url: String)
}

@Dao
interface UploadHistoryDao {
    @Query("SELECT * FROM upload_history ORDER BY uploadedAtMillis DESC")
    fun observeAll(): Flow<List<UploadHistoryEntity>>

    @Query("SELECT * FROM upload_history WHERE localId = :localId LIMIT 1")
    suspend fun getById(localId: Long): UploadHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: UploadHistoryEntity): Long

    @Query("UPDATE upload_history SET password = :password WHERE localId = :localId")
    suspend fun updatePassword(localId: Long, password: String?)

    @Query("UPDATE upload_history SET downloadLimit = :downloadLimit WHERE localId = :localId")
    suspend fun updateDownloadLimit(localId: Long, downloadLimit: Int)

    @Query("UPDATE upload_history SET downloadLimit = :dLimit, downloadCount = :dCount, expiresAtMillis = :expiresAt, isExpired = :expired, lastSyncedAtMillis = :syncedAt WHERE localId = :localId")
    suspend fun updateRemoteStatus(
        localId: Long,
        dLimit: Int,
        dCount: Int,
        expiresAt: Long,
        expired: Boolean,
        syncedAt: Long
    )

    @Query("UPDATE upload_history SET isExpired = 1, lastSyncedAtMillis = :syncedAt WHERE localId = :localId")
    suspend fun markExpired(localId: Long, syncedAt: Long)

    @Query("UPDATE upload_history SET isDeleted = 1, lastSyncedAtMillis = :syncedAt WHERE localId = :localId")
    suspend fun markDeleted(localId: Long, syncedAt: Long)

    @Query("DELETE FROM upload_history WHERE localId = :localId")
    suspend fun deleteById(localId: Long)

    @Query("DELETE FROM upload_history WHERE isExpired = 1 OR isDeleted = 1 OR expiresAtMillis < :nowMillis")
    suspend fun clearExpiredAndDeleted(nowMillis: Long)
}

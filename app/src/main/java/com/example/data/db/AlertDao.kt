package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<AlertEntity>>

    @Query("SELECT * FROM alerts WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<AlertEntity?>

    @Query("SELECT * FROM alerts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AlertEntity?

    @Query("SELECT * FROM alerts WHERE uniqueKey = :key LIMIT 1")
    suspend fun getByUniqueKey(key: String): AlertEntity?

    @Query("SELECT * FROM alerts WHERE status IN ('PENDING_OFFLINE', 'FAILED_SEND') ORDER BY timestampMillis ASC")
    suspend fun getPendingForSend(): List<AlertEntity>

    @Query("SELECT * FROM alerts WHERE status = 'PENDING_DELAY'")
    suspend fun getPendingDelayAlerts(): List<AlertEntity>

    @Query("SELECT * FROM alerts ORDER BY timestampMillis DESC")
    suspend fun getAllSnapshot(): List<AlertEntity>

    @Query("SELECT COUNT(*) FROM alerts")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM alerts WHERE status IN ('PENDING_OFFLINE', 'FAILED_SEND', 'PENDING_DELAY')")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alert: AlertEntity): Long

    @Update
    suspend fun update(alert: AlertEntity)

    @Query("DELETE FROM alerts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM alerts")
    suspend fun deleteAll()
}

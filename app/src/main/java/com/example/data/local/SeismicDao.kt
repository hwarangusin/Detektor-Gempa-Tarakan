package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SeismicDao {
    @Query("SELECT * FROM tremor_logs ORDER BY timestampMillis DESC LIMIT 50")
    fun observeTremorLogs(): Flow<List<TremorLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTremorLog(log: TremorLogEntity): Long

    @Query("UPDATE tremor_logs SET isFalsePositive = :isFalsePositive WHERE id = :id")
    suspend fun markTremorFalsePositive(id: Long, isFalsePositive: Boolean)

    @Query("DELETE FROM tremor_logs")
    suspend fun clearTremorLogs()

    @Query("SELECT * FROM quake_events ORDER BY occurredAtMillis DESC")
    fun observeQuakeEvents(): Flow<List<QuakeEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuakeEvents(events: List<QuakeEventEntity>)

    @Query("DELETE FROM quake_events WHERE source = :source")
    suspend fun deleteQuakeEventsBySource(source: String)
}

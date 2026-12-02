package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tremor_logs")
data class TremorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val peakPgaMps2: Float,
    val peakStaLta: Float,
    val estimatedMmiRoman: String,
    val durationMillis: Long,
    val sensitivityProfile: String,
    val isFalsePositive: Boolean = false
)

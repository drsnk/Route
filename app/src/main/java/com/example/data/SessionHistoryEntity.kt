package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "session_history")
data class SessionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameName: String,
    val nodeName: String,
    val regionCode: String,
    val avgOptimizedPingMs: Int,
    val avgBaselinePingMs: Int,
    val avgJitterMs: Int,
    val durationSeconds: Int,
    val networkLabel: String,
    val mtuUsed: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

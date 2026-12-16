package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionHistoryDao {
    @Query("SELECT * FROM session_history ORDER BY timestampMs DESC LIMIT 30")
    fun observeRecentSessions(): Flow<List<SessionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionHistoryEntity)

    @Query("DELETE FROM session_history WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query("DELETE FROM session_history")
    suspend fun clearAll()
}

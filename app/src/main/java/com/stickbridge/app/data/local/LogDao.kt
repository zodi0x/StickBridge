package com.stickbridge.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 250")
    fun observeLogs(): Flow<List<LogEntity>>

    @Insert
    suspend fun insert(log: LogEntity)

    @Query("DELETE FROM diagnostic_logs WHERE id NOT IN (SELECT id FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 500)")
    suspend fun trimOld()

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearAll()
}

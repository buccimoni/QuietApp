package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY isEnabled DESC, appLabel COLLATE NOCASE ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE isEnabled = 1 ORDER BY appLabel COLLATE NOCASE ASC")
    fun observeEnabledRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRule(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppRuleEntity)

    @Query("DELETE FROM app_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)
}

@Dao
interface DndEventLogDao {
    @Query("SELECT * FROM dnd_event_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentLogs(): Flow<List<DndEventLogEntity>>

    @Query("SELECT COUNT(*) FROM dnd_event_logs WHERE timestamp >= :startOfDayMillis AND eventType = 'ACTIVATED'")
    fun observeTodayActivations(startOfDayMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: DndEventLogEntity)

    @Query("DELETE FROM dnd_event_logs WHERE id NOT IN (SELECT id FROM dnd_event_logs ORDER BY timestamp DESC LIMIT 150)")
    suspend fun pruneOldLogs()

    @Query("DELETE FROM dnd_event_logs")
    suspend fun clearAllLogs()
}

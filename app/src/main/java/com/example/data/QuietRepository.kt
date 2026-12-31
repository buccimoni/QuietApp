package com.example.data

import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class QuietRepository(
    private val appRuleDao: AppRuleDao,
    private val eventLogDao: DndEventLogDao,
    val settingsStore: SettingsStore,
    val installedAppsRepository: InstalledAppsRepository
) {
    val allRules: Flow<List<AppRuleEntity>> = appRuleDao.observeAllRules()
    val enabledRules: Flow<List<AppRuleEntity>> = appRuleDao.observeEnabledRules()
    val recentLogs: Flow<List<DndEventLogEntity>> = eventLogDao.observeRecentLogs()
    val preferences: Flow<QuietPreferences> = settingsStore.preferencesFlow

    fun observeTodayActivations(): Flow<Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return eventLogDao.observeTodayActivations(cal.timeInMillis)
    }

    suspend fun toggleAppRule(app: InstalledAppInfo, enabled: Boolean) {
        val existing = appRuleDao.getRule(app.packageName)
        if (existing != null) {
            appRuleDao.upsertRule(
                existing.copy(
                    appLabel = app.label,
                    isEnabled = enabled,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            appRuleDao.upsertRule(
                AppRuleEntity(
                    packageName = app.packageName,
                    appLabel = app.label,
                    isEnabled = enabled,
                    dndModeOverride = null,
                    note = "",
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun saveAppRule(
        packageName: String,
        appLabel: String,
        isEnabled: Boolean,
        dndModeOverride: DndMode?,
        note: String
    ) {
        appRuleDao.upsertRule(
            AppRuleEntity(
                packageName = packageName,
                appLabel = appLabel,
                isEnabled = isEnabled,
                dndModeOverride = dndModeOverride?.storageKey,
                note = note.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearAppRuleOverride(packageName: String) {
        val existing = appRuleDao.getRule(packageName) ?: return
        appRuleDao.upsertRule(
            existing.copy(
                dndModeOverride = null,
                note = "",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun logEvent(
        packageName: String,
        appLabel: String,
        eventType: DndEventType,
        dndMode: DndMode,
        detail: String = ""
    ) {
        eventLogDao.insertLog(
            DndEventLogEntity(
                timestamp = System.currentTimeMillis(),
                packageName = packageName,
                appLabel = appLabel,
                eventType = eventType.storageKey,
                dndMode = dndMode.storageKey,
                detail = detail
            )
        )
        eventLogDao.pruneOldLogs()
    }

    suspend fun clearAllLogs() {
        eventLogDao.clearAllLogs()
    }
}

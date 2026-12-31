package com.example.data

import android.app.NotificationManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.quietDataStore: DataStore<Preferences> by preferencesDataStore(name = "quiet_settings")

data class QuietPreferences(
    val isMonitoringEnabled: Boolean = false,
    val defaultDndMode: DndMode = DndMode.PRIORITY,
    val exitDelaySeconds: Int = 3,
    val restorePreviousFilter: Boolean = true,
    val ignoreSystemUi: Boolean = true,
    val isDndActivatedByApp: Boolean = false,
    val previousInterruptionFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL,
    val activeDndPackage: String = ""
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val DEFAULT_DND_MODE = stringPreferencesKey("default_dnd_mode")
        val EXIT_DELAY_SECONDS = intPreferencesKey("exit_delay_seconds")
        val RESTORE_PREVIOUS_FILTER = booleanPreferencesKey("restore_previous_filter")
        val IGNORE_SYSTEM_UI = booleanPreferencesKey("ignore_system_ui")
        val DND_ACTIVATED_BY_APP = booleanPreferencesKey("dnd_activated_by_app")
        val PREVIOUS_INTERRUPTION_FILTER = intPreferencesKey("previous_interruption_filter")
        val ACTIVE_DND_PACKAGE = stringPreferencesKey("active_dnd_package")
    }

    val preferencesFlow: Flow<QuietPreferences> = context.quietDataStore.data.map { prefs ->
        QuietPreferences(
            isMonitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: false,
            defaultDndMode = DndMode.fromKey(prefs[Keys.DEFAULT_DND_MODE]),
            exitDelaySeconds = prefs[Keys.EXIT_DELAY_SECONDS] ?: 3,
            restorePreviousFilter = prefs[Keys.RESTORE_PREVIOUS_FILTER] ?: true,
            ignoreSystemUi = prefs[Keys.IGNORE_SYSTEM_UI] ?: true,
            isDndActivatedByApp = prefs[Keys.DND_ACTIVATED_BY_APP] ?: false,
            previousInterruptionFilter = prefs[Keys.PREVIOUS_INTERRUPTION_FILTER]
                ?: NotificationManager.INTERRUPTION_FILTER_ALL,
            activeDndPackage = prefs[Keys.ACTIVE_DND_PACKAGE] ?: ""
        )
    }

    suspend fun getSnapshot(): QuietPreferences = preferencesFlow.first()

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.quietDataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setDefaultDndMode(mode: DndMode) {
        context.quietDataStore.edit { it[Keys.DEFAULT_DND_MODE] = mode.storageKey }
    }

    suspend fun setExitDelaySeconds(seconds: Int) {
        context.quietDataStore.edit { it[Keys.EXIT_DELAY_SECONDS] = seconds }
    }

    suspend fun setRestorePreviousFilter(restore: Boolean) {
        context.quietDataStore.edit { it[Keys.RESTORE_PREVIOUS_FILTER] = restore }
    }

    suspend fun setIgnoreSystemUi(ignore: Boolean) {
        context.quietDataStore.edit { it[Keys.IGNORE_SYSTEM_UI] = ignore }
    }

    suspend fun setDndSessionState(
        activatedByApp: Boolean,
        previousFilter: Int,
        activePackage: String
    ) {
        context.quietDataStore.edit {
            it[Keys.DND_ACTIVATED_BY_APP] = activatedByApp
            it[Keys.PREVIOUS_INTERRUPTION_FILTER] = previousFilter
            it[Keys.ACTIVE_DND_PACKAGE] = activePackage
        }
    }

    suspend fun clearDndSessionState() {
        context.quietDataStore.edit {
            it[Keys.DND_ACTIVATED_BY_APP] = false
            it[Keys.ACTIVE_DND_PACKAGE] = ""
        }
    }
}

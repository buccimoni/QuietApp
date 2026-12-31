package com.example.ui

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppRuleEntity
import com.example.data.DndEventLogEntity
import com.example.data.DndMode
import com.example.data.InstalledAppInfo
import com.example.data.QuietPreferences
import com.example.data.QuietRepository
import com.example.service.DndMonitorService
import com.example.service.MonitorRuntimeState
import com.example.service.MonitorSnapshot
import com.example.service.PermissionHelper
import com.example.service.PermissionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val testTag: String) {
    HOME("nav_tab_home"),
    APPS("nav_tab_apps"),
    SETTINGS("nav_tab_settings")
}

enum class AppFilter {
    ALL,
    ENABLED,
    CUSTOM
}

data class AppListItemUi(
    val app: InstalledAppInfo,
    val rule: AppRuleEntity?
) {
    val isEnabled: Boolean get() = rule?.isEnabled == true
    val hasCustomOverride: Boolean
        get() = rule != null && (!rule.dndModeOverride.isNullOrBlank() || rule.note.isNotBlank())
    val effectiveOverride: DndMode? get() = DndMode.fromKeyOrNull(rule?.dndModeOverride)
}

data class QuietUiState(
    val currentTab: AppTab = AppTab.HOME,
    val preferences: QuietPreferences = QuietPreferences(),
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val runtime: MonitorSnapshot = MonitorSnapshot(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val rules: List<AppRuleEntity> = emptyList(),
    val recentLogs: List<DndEventLogEntity> = emptyList(),
    val todayActivations: Int = 0,
    val isLoadingApps: Boolean = true,
    val searchQuery: String = "",
    val appFilter: AppFilter = AppFilter.ALL,
    val showSystemApps: Boolean = false
) {
    val enabledRules: List<AppRuleEntity>
        get() = rules.filter { it.isEnabled }

    val filteredAppItems: List<AppListItemUi>
        get() {
            val rulesByPkg = rules.associateBy { it.packageName }
            val query = searchQuery.trim().lowercase()
            return installedApps
                .asSequence()
                .map { AppListItemUi(it, rulesByPkg[it.packageName]) }
                .filter { item ->
                    showSystemApps || !item.app.isSystemApp || item.isEnabled
                }
                .filter { item ->
                    when (appFilter) {
                        AppFilter.ALL -> true
                        AppFilter.ENABLED -> item.isEnabled
                        AppFilter.CUSTOM -> item.hasCustomOverride
                    }
                }
                .filter { item ->
                    if (query.isEmpty()) true
                    else item.app.label.lowercase().contains(query) ||
                        item.app.packageName.lowercase().contains(query)
                }
                .sortedWith(
                    compareByDescending<AppListItemUi> { it.isEnabled }
                        .thenBy { it.app.label.lowercase() }
                )
                .toList()
        }
}

class MainViewModel(
    application: Application,
    private val repository: QuietRepository
) : AndroidViewModel(application) {

    private val currentTab = MutableStateFlow(AppTab.HOME)
    private val permissionStatus = MutableStateFlow(PermissionHelper.getPermissionStatus(application))
    private val installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val isLoadingApps = MutableStateFlow(true)
    private val searchQuery = MutableStateFlow("")
    private val appFilter = MutableStateFlow(AppFilter.ALL)
    private val showSystemApps = MutableStateFlow(false)

    val uiState: StateFlow<QuietUiState> = combine(
        combine(
            currentTab,
            repository.preferences,
            permissionStatus,
            MonitorRuntimeState.state
        ) { tab, prefs, perms, runtime ->
            QuadState(tab, prefs, perms, runtime)
        },
        combine(
            installedApps,
            repository.allRules,
            repository.recentLogs,
            repository.observeTodayActivations()
        ) { apps, rules, logs, todayCount ->
            DataBundle(apps, rules, logs, todayCount)
        },
        combine(
            isLoadingApps,
            searchQuery,
            appFilter,
            showSystemApps
        ) { loading, query, filter, showSys ->
            FilterState(loading, query, filter, showSys)
        }
    ) { core, data, filters ->
        QuietUiState(
            currentTab = core.tab,
            preferences = core.prefs,
            permissionStatus = core.perms,
            runtime = core.runtime,
            installedApps = data.apps,
            rules = data.rules,
            recentLogs = data.logs,
            todayActivations = data.todayCount,
            isLoadingApps = filters.loading,
            searchQuery = filters.query,
            appFilter = filters.filter,
            showSystemApps = filters.showSys
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuietUiState(
            permissionStatus = permissionStatus.value
        )
    )

    init {
        refreshApps()
        refreshSystemState()
    }

    fun selectTab(tab: AppTab) {
        currentTab.value = tab
    }

    fun refreshSystemState() {
        val ctx = getApplication<Application>()
        val perms = PermissionHelper.getPermissionStatus(ctx)
        permissionStatus.value = perms

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val sysFilter = runCatching { nm?.currentInterruptionFilter }
            .getOrNull() ?: NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        MonitorRuntimeState.update { it.copy(systemInterruptionFilter = sysFilter) }

        viewModelScope.launch {
            val prefs = repository.settingsStore.getSnapshot()
            if (prefs.isMonitoringEnabled && perms.allRequiredGranted &&
                !MonitorRuntimeState.state.value.isServiceRunning
            ) {
                DndMonitorService.start(ctx)
            }
        }
    }

    fun refreshApps() {
        viewModelScope.launch {
            isLoadingApps.value = true
            installedApps.value = repository.installedAppsRepository.loadLaunchableApps()
            isLoadingApps.value = false
        }
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setAppFilter(filter: AppFilter) {
        appFilter.value = filter
    }

    fun setShowSystemApps(show: Boolean) {
        showSystemApps.value = show
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            repository.settingsStore.setMonitoringEnabled(enabled)
            val perms = PermissionHelper.getPermissionStatus(ctx)
            permissionStatus.value = perms
            if (enabled) {
                DndMonitorService.start(ctx)
            } else {
                DndMonitorService.pause(ctx)
            }
        }
    }

    fun toggleAppRule(app: InstalledAppInfo, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAppRule(app, enabled)
        }
    }

    fun saveAppRule(
        packageName: String,
        appLabel: String,
        isEnabled: Boolean,
        dndModeOverride: DndMode?,
        note: String
    ) {
        viewModelScope.launch {
            repository.saveAppRule(packageName, appLabel, isEnabled, dndModeOverride, note)
        }
    }

    fun clearAppRuleOverride(packageName: String) {
        viewModelScope.launch {
            repository.clearAppRuleOverride(packageName)
        }
    }

    fun setDefaultDndMode(mode: DndMode) {
        viewModelScope.launch {
            repository.settingsStore.setDefaultDndMode(mode)
        }
    }

    fun setExitDelaySeconds(seconds: Int) {
        viewModelScope.launch {
            repository.settingsStore.setExitDelaySeconds(seconds)
        }
    }

    fun setRestorePreviousFilter(restore: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setRestorePreviousFilter(restore)
        }
    }

    fun setIgnoreSystemUi(ignore: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setIgnoreSystemUi(ignore)
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearAllLogs()
        }
    }

    suspend fun loadAppIcon(packageName: String): Bitmap? {
        return repository.installedAppsRepository.getAppIconBitmap(packageName)
    }

    fun resolveAppLabel(packageName: String): String {
        return repository.installedAppsRepository.getAppLabel(packageName)
    }

    private data class QuadState(
        val tab: AppTab,
        val prefs: QuietPreferences,
        val perms: PermissionStatus,
        val runtime: MonitorSnapshot
    )

    private data class DataBundle(
        val apps: List<InstalledAppInfo>,
        val rules: List<AppRuleEntity>,
        val logs: List<DndEventLogEntity>,
        val todayCount: Int
    )

    private data class FilterState(
        val loading: Boolean,
        val query: String,
        val filter: AppFilter,
        val showSys: Boolean
    )

    class Factory(
        private val application: Application,
        private val repository: QuietRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(application, repository) as T
        }
    }
}

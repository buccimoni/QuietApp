package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.QuietAppApplication
import com.example.R
import com.example.data.AppRuleEntity
import com.example.data.DndEventType
import com.example.data.DndMode
import com.example.data.QuietPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DndMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    @Volatile
    private var preferences: QuietPreferences = QuietPreferences()
    @Volatile
    private var enabledRulesMap: Map<String, AppRuleEntity> = emptyMap()

    private lateinit var notificationManager: NotificationManager
    private lateinit var detector: ForegroundAppDetector
    private lateinit var zenRuleManager: ZenRuleManager
    private var isScreenInteractive: Boolean = true
    private var deactivateDeadlineMillis: Long = 0L
    private var lastDeactivatedAtMs: Long = 0L
    private var lastSkippedManualPkg: String = ""
    private var lastNotificationContent: String = ""
    private var lastTileStateKey: String = ""

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> isScreenInteractive = false
                Intent.ACTION_SCREEN_ON -> isScreenInteractive = true
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        detector = ForegroundAppDetector(this)
        zenRuleManager = ZenRuleManager(this)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = pm?.isInteractive ?: true

        createNotificationChannel()
        registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
        )

        val app = application as QuietAppApplication
        serviceScope.launch {
            app.container.repository.preferences.collectLatest { prefs ->
                preferences = prefs
                refreshNotificationIfChanged()
                requestTileUpdate()
            }
        }
        serviceScope.launch {
            app.container.repository.enabledRules.collectLatest { rules ->
                enabledRulesMap = rules.associateBy { it.packageName }
                refreshNotificationIfChanged()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as QuietAppApplication
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    app.container.repository.settingsStore.setMonitoringEnabled(false)
                    restoreDndIfOwned(reason = "監視停止")
                    requestTileUpdate()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_PAUSE -> {
                serviceScope.launch {
                    app.container.repository.settingsStore.setMonitoringEnabled(false)
                    restoreDndIfOwned(reason = "一時停止")
                    MonitorRuntimeState.update {
                        it.copy(
                            isServiceRunning = false,
                            activeDndPackage = "",
                            activeDndLabel = "",
                            activeDndMode = null,
                            pendingDeactivateSecondsLeft = 0
                        )
                    }
                    requestTileUpdate()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            else -> {
                val initialDetail = getString(R.string.notification_text_waiting, enabledRulesMap.size)
                startInForeground(
                    buildNotification(
                        isDndActive = false,
                        detail = initialDetail
                    )
                )
                lastNotificationContent = "false|$initialDetail"
                startMonitoringLoop()
                return START_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        monitorJob?.cancel()
        runCatching { unregisterReceiver(screenReceiver) }
        MonitorRuntimeState.setServiceStopped(currentSystemFilter())
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startMonitoringLoop() {
        if (monitorJob?.isActive == true) return
        val app = application as QuietAppApplication
        monitorJob = serviceScope.launch {
            // Hydrate real persisted state before checking isMonitoringEnabled so the
            // default QuietPreferences(isMonitoringEnabled = false) can never stop the service.
            val initialPrefs = app.container.repository.settingsStore.getSnapshot()
            preferences = initialPrefs
            enabledRulesMap = app.container.repository.enabledRules.first()
                .associateBy { it.packageName }
            refreshNotificationIfChanged()

            while (isActive) {
                val permStatus = PermissionHelper.getPermissionStatus(this@DndMonitorService)
                val sysFilter = currentSystemFilter()

                if (!preferences.isMonitoringEnabled) {
                    restoreDndIfOwned(reason = "一時停止")
                    MonitorRuntimeState.setServiceStopped(sysFilter)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }

                if (!permStatus.allRequiredGranted) {
                    MonitorRuntimeState.update {
                        it.copy(
                            isServiceRunning = true,
                            systemInterruptionFilter = sysFilter,
                            activeDndPackage = "",
                            activeDndLabel = "",
                            activeDndMode = null,
                            pendingDeactivateSecondsLeft = 0
                        )
                    }
                    refreshNotificationIfChanged()
                    delay(POLL_INTERVAL_MS * 2)
                    continue
                }

                if (!isScreenInteractive && !preferences.isDndActivatedByApp) {
                    MonitorRuntimeState.update { it.copy(systemInterruptionFilter = sysFilter) }
                    delay(SCREEN_OFF_POLL_MS)
                    continue
                }

                val fgPkg = detector.detectForegroundPackage(preferences.ignoreSystemUi)
                val fgLabel = if (fgPkg.isNotBlank()) {
                    app.container.repository.installedAppsRepository.getAppLabel(fgPkg)
                } else {
                    ""
                }

                val matchedRule = enabledRulesMap[fgPkg]
                val now = System.currentTimeMillis()

                if (matchedRule != null) {
                    deactivateDeadlineMillis = 0L
                    val targetMode = DndMode.fromKeyOrNull(matchedRule.dndModeOverride)
                        ?: preferences.defaultDndMode
                    activateDndForRule(matchedRule, targetMode, sysFilter)
                    MonitorRuntimeState.update {
                        it.copy(
                            isServiceRunning = true,
                            currentForegroundPackage = fgPkg,
                            currentForegroundLabel = fgLabel,
                            activeDndPackage = matchedRule.packageName,
                            activeDndLabel = matchedRule.appLabel,
                            activeDndMode = targetMode,
                            systemInterruptionFilter = currentSystemFilter(),
                            pendingDeactivateSecondsLeft = 0
                        )
                    }
                } else {
                    val secondsLeft = if (preferences.isDndActivatedByApp || zenRuleManager.isRuleCurrentlyActive()) {
                        val userDelayMs = preferences.exitDelaySeconds * 1000L
                        val isScreenOffOrLocked = detector.isScreenOffOrLocked()
                        val effectiveDelayMs = when {
                            isScreenOffOrLocked -> 0L
                            // When foreground briefly drops to "" during rapid ad/Activity switches,
                            // wait a short grace beat before turning DND off so returning games stay quiet.
                            fgPkg.isBlank() -> maxOf(userDelayMs, TRANSIENT_EMPTY_GRACE_MS)
                            else -> userDelayMs
                        }
                        if (effectiveDelayMs <= 0L) {
                            deactivateDeadlineMillis = 0L
                            restoreDndIfOwned(reason = fgLabel.ifBlank { "バックグラウンド" })
                            0
                        } else {
                            if (deactivateDeadlineMillis == 0L) {
                                deactivateDeadlineMillis = now + effectiveDelayMs
                            } else if (fgPkg.isNotBlank()) {
                                // A confirmed switch to another app (e.g., Launcher/Chrome) should not
                                // wait longer than the user's configured exit delay.
                                val maxAllowedDeadline = now + userDelayMs
                                if (deactivateDeadlineMillis > maxAllowedDeadline) {
                                    deactivateDeadlineMillis = maxAllowedDeadline
                                }
                            }
                            val remaining = deactivateDeadlineMillis - now
                            if (remaining <= 0L) {
                                deactivateDeadlineMillis = 0L
                                restoreDndIfOwned(reason = fgLabel.ifBlank { "バックグラウンド" })
                                0
                            } else {
                                ((remaining + 999L) / 1000L).toInt()
                            }
                        }
                    } else {
                        lastSkippedManualPkg = ""
                        deactivateDeadlineMillis = 0L
                        0
                    }

                    MonitorRuntimeState.update {
                        it.copy(
                            isServiceRunning = true,
                            currentForegroundPackage = fgPkg,
                            currentForegroundLabel = fgLabel,
                            activeDndPackage = if (preferences.isDndActivatedByApp) preferences.activeDndPackage else "",
                            activeDndLabel = if (preferences.isDndActivatedByApp) {
                                enabledRulesMap[preferences.activeDndPackage]?.appLabel.orEmpty()
                            } else "",
                            activeDndMode = if (preferences.isDndActivatedByApp) it.activeDndMode else null,
                            systemInterruptionFilter = currentSystemFilter(),
                            pendingDeactivateSecondsLeft = secondsLeft
                        )
                    }
                }

                refreshNotificationIfChanged()
                requestTileUpdateIfChanged()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun activateDndForRule(
        rule: AppRuleEntity,
        targetMode: DndMode,
        currentFilter: Int
    ) {
        val app = application as QuietAppApplication
        val repo = app.container.repository
        val alreadyOwningSame = preferences.isDndActivatedByApp &&
            preferences.activeDndPackage == rule.packageName

        if (alreadyOwningSame) {
            if (currentFilter != targetMode.interruptionFilter) {
                zenRuleManager.activate(targetMode)
            }
            return
        }

        if (preferences.isDndActivatedByApp) {
            // Switching directly from one target app to another target app
            if (currentFilter != targetMode.interruptionFilter) {
                zenRuleManager.activate(targetMode)
            }
            preferences = preferences.copy(
                isDndActivatedByApp = true,
                activeDndPackage = rule.packageName
            )
            repo.settingsStore.setDndSessionState(
                activatedByApp = true,
                previousFilter = preferences.previousInterruptionFilter,
                activePackage = rule.packageName
            )
            repo.logEvent(
                packageName = rule.packageName,
                appLabel = rule.appLabel,
                eventType = DndEventType.ACTIVATED,
                dndMode = targetMode,
                detail = "対象アプリ切替"
            )
            return
        }

        // User already manually enabled DND before launching the target app.
        // Guard against rapid ad transitions where our own AutomaticZenRule is still turning off.
        val isOwnRuleTransitioning = zenRuleManager.isOwnRuleActiveInSystem() ||
            (lastDeactivatedAtMs > 0L &&
                SystemClock.elapsedRealtime() - lastDeactivatedAtMs < OWN_RULE_TRANSITION_GRACE_MS)
        if (!isOwnRuleTransitioning &&
            currentFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            currentFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        ) {
            if (lastSkippedManualPkg != rule.packageName) {
                lastSkippedManualPkg = rule.packageName
                repo.logEvent(
                    packageName = rule.packageName,
                    appLabel = rule.appLabel,
                    eventType = DndEventType.SKIPPED_MANUAL,
                    dndMode = targetMode,
                    detail = "手動DND中のため維持"
                )
            }
            return
        }
        lastSkippedManualPkg = ""

        val applied = zenRuleManager.activate(targetMode)
        if (applied) {
            preferences = preferences.copy(
                isDndActivatedByApp = true,
                previousInterruptionFilter = currentFilter,
                activeDndPackage = rule.packageName
            )
            repo.settingsStore.setDndSessionState(
                activatedByApp = true,
                previousFilter = currentFilter,
                activePackage = rule.packageName
            )
            repo.logEvent(
                packageName = rule.packageName,
                appLabel = rule.appLabel,
                eventType = DndEventType.ACTIVATED,
                dndMode = targetMode,
                detail = "自動ON"
            )
        }
    }

    private suspend fun restoreDndIfOwned(reason: String) {
        val app = application as QuietAppApplication
        val repo = app.container.repository
        val snapshot = repo.settingsStore.getSnapshot()
        if (!snapshot.isDndActivatedByApp && !zenRuleManager.isRuleCurrentlyActive()) return

        val prevPkg = snapshot.activeDndPackage
        val prevLabel = if (prevPkg.isNotBlank()) {
            repo.installedAppsRepository.getAppLabel(prevPkg)
        } else {
            "QuietApp"
        }

        zenRuleManager.deactivate(
            restorePreviousFilter = snapshot.restorePreviousFilter,
            previousFilter = snapshot.previousInterruptionFilter
        )
        lastDeactivatedAtMs = SystemClock.elapsedRealtime()
        lastSkippedManualPkg = ""
        preferences = preferences.copy(
            isDndActivatedByApp = false,
            activeDndPackage = ""
        )
        repo.settingsStore.clearDndSessionState()
        repo.logEvent(
            packageName = prevPkg,
            appLabel = prevLabel,
            eventType = DndEventType.DEACTIVATED,
            dndMode = snapshot.defaultDndMode,
            detail = "解除: $reason"
        )
    }

    private fun currentSystemFilter(): Int {
        return runCatching { notificationManager.currentInterruptionFilter }
            .getOrDefault(NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
    }

    private fun refreshNotificationIfChanged() {
        val permOk = PermissionHelper.getPermissionStatus(this).allRequiredGranted
        val activePkg = if (preferences.isDndActivatedByApp) preferences.activeDndPackage else ""
        val activeLabel = enabledRulesMap[activePkg]?.appLabel.orEmpty()
        val isDndActive = activePkg.isNotBlank() && permOk

        val detail = when {
            !permOk -> getString(R.string.notification_text_permission_missing)
            isDndActive -> {
                val modeRes = (DndMode.fromKeyOrNull(enabledRulesMap[activePkg]?.dndModeOverride)
                    ?: preferences.defaultDndMode).labelRes
                getString(R.string.notification_text_active_app, activeLabel, getString(modeRes))
            }
            enabledRulesMap.isEmpty() -> getString(R.string.notification_text_no_rules)
            else -> getString(R.string.notification_text_waiting, enabledRulesMap.size)
        }

        val key = "$isDndActive|$detail"
        if (key != lastNotificationContent) {
            lastNotificationContent = key
            notificationManager.notify(NOTIFICATION_ID, buildNotification(isDndActive, detail))
        }
    }

    private fun buildNotification(
        isDndActive: Boolean,
        detail: String
    ): Notification {
        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DndMonitorService::class.java).apply { action = ACTION_PAUSE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (isDndActive) {
            getString(R.string.notification_title_dnd_active)
        } else {
            getString(R.string.notification_title_monitoring)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID_MONITOR)
            .setSmallIcon(R.drawable.ic_qs_quiet)
            .setContentTitle(title)
            .setContentText(detail)
            .setOngoing(true)
            .setSilent(true)
            .setLocalOnly(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(launchIntent)
            .addAction(0, getString(R.string.notification_action_pause), pauseIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Remove the legacy silent channel since Android promotes foreground service channels
            // to IMPORTANCE_LOW anyway, keeping OS notification settings clean.
            runCatching { notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_ID_HIDDEN) }
            val channel = NotificationChannel(
                CHANNEL_ID_MONITOR,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun requestTileUpdateIfChanged() {
        val key = "${preferences.isMonitoringEnabled}|${preferences.isDndActivatedByApp}|${preferences.activeDndPackage}"
        if (key != lastTileStateKey) {
            lastTileStateKey = key
            requestTileUpdate()
        }
    }

    private fun requestTileUpdate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    this,
                    ComponentName(this, DndMonitorTileService::class.java)
                )
            }
        }
    }

    companion object {
        const val CHANNEL_ID_MONITOR = "quiet_app_monitor_channel"
        private const val LEGACY_CHANNEL_ID_HIDDEN = "quiet_app_monitor_silent_channel"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 500L
        private const val SCREEN_OFF_POLL_MS = 4_000L
        private const val TRANSIENT_EMPTY_GRACE_MS = 1_500L
        private const val OWN_RULE_TRANSITION_GRACE_MS = 2_500L

        const val ACTION_START = "com.example.action.START_MONITOR"
        const val ACTION_PAUSE = "com.example.action.PAUSE_MONITOR"
        const val ACTION_STOP = "com.example.action.STOP_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context, DndMonitorService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            val intent = Intent(context, DndMonitorService::class.java).apply {
                action = ACTION_PAUSE
            }
            runCatching { context.startService(intent) }
        }
    }
}

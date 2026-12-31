package com.example.service

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager

class ForegroundAppDetector(context: Context) {
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val keyguardManager: KeyguardManager? =
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private val powerManager: PowerManager? =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private data class SimpleEvent(
        val timeStamp: Long,
        val eventType: Int,
        val packageName: String,
        val className: String
    )

    private var currentResumedPkg: String = ""
    private var currentResumedClass: String = ""
    private var currentResumedTs: Long = 0L
    private var lastClearTs: Long = 0L
    private var lastEventTimestamp: Long = 0L
    private var hasScannedOnce: Boolean = false

    // Tracks currently resumed and recently paused activity classes per package to avoid
    // false clears on intra-app transitions while still clearing on real exits or alias mismatches.
    private val activeClassesByPkg = HashMap<String, MutableSet<String>>()
    private val pausedClassesByPkg = HashMap<String, MutableSet<String>>()

    // Bounded deduplication for overlapping query windows (event key -> timestamp)
    private val processedEventIds = LinkedHashMap<String, Long>()

    private val transientSystemPackages = setOf(
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.android.volume",
        "android"
    )

    /**
     * Tracks the active foreground app using `UsageEvents` with a generous overlap window
     * anchored on the last observed event timestamp and a small future clock-skew buffer
     * so delayed or boundary-timestamp events are never missed.
     *
     * Uses real-time `PowerManager` / `KeyguardManager` checks for screen-off and lock state
     * so unlocking directly back into a monitored app immediately restores DND.
     */
    fun detectForegroundPackage(ignoreSystemUi: Boolean): String {
        val manager = usageStatsManager ?: return ""
        val now = System.currentTimeMillis()
        val queryEnd = now + CLOCK_SKEW_BUFFER_MS
        val isInitialScan = !hasScannedOnce
        hasScannedOnce = true

        val windowStart = if (lastEventTimestamp == 0L || lastEventTimestamp > queryEnd) {
            now - INITIAL_LOOKBACK_MS
        } else {
            (lastEventTimestamp - EVENT_OVERLAP_MS).coerceAtLeast(now - INITIAL_LOOKBACK_MS)
        }

        val batch = ArrayList<SimpleEvent>()
        val events = runCatching { manager.queryEvents(windowStart, queryEnd) }.getOrNull()
        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val type = event.eventType
                if (!isResumedEvent(type) && !isBackgroundEvent(type)) continue

                val pkg = event.packageName.orEmpty()
                if (pkg.isBlank()) continue
                if (ignoreSystemUi && shouldIgnore(pkg)) continue

                val ts = event.timeStamp
                val cls = event.className.orEmpty()
                if (ts in (lastEventTimestamp + 1)..queryEnd) {
                    lastEventTimestamp = ts
                }
                batch.add(SimpleEvent(ts, type, pkg, cls))
            }
        }

        // Chronological replay with deterministic same-millisecond tie-breaking:
        // - For two different packages at the same ms: background(0) before resumed(1) so incoming wins.
        // - For the same package at the same ms: resumed(0) before background(1) so closing/trampoline clears cleanly.
        if (batch.size > 1) {
            batch.sortWith { a, b ->
                val timeCmp = a.timeStamp.compareTo(b.timeStamp)
                if (timeCmp != 0) {
                    timeCmp
                } else if (a.packageName == b.packageName) {
                    val aOrder = if (isResumedEvent(a.eventType)) 0 else 1
                    val bOrder = if (isResumedEvent(b.eventType)) 0 else 1
                    aOrder.compareTo(bOrder)
                } else {
                    val aOrder = if (isResumedEvent(a.eventType)) 1 else 0
                    val bOrder = if (isResumedEvent(b.eventType)) 1 else 0
                    aOrder.compareTo(bOrder)
                }
            }
        }

        for (ev in batch) {
            val eventId = "${ev.timeStamp}|${ev.eventType}|${ev.packageName}|${ev.className}"
            if (processedEventIds.containsKey(eventId)) continue
            processedEventIds[eventId] = ev.timeStamp

            when {
                isResumedEvent(ev.eventType) -> {
                    val pkgClasses = activeClassesByPkg.getOrPut(ev.packageName) { HashSet() }
                    if (ev.className.isNotEmpty()) {
                        pkgClasses.add(ev.className)
                        pausedClassesByPkg[ev.packageName]?.remove(ev.className)
                    }
                    if (ev.timeStamp >= currentResumedTs && ev.timeStamp >= lastClearTs) {
                        currentResumedPkg = ev.packageName
                        currentResumedClass = ev.className
                        currentResumedTs = ev.timeStamp
                    }
                }

                isBackgroundEvent(ev.eventType) -> {
                    val pkgClasses = activeClassesByPkg[ev.packageName]
                    val wasTrackedClass = ev.className.isNotEmpty() && pkgClasses?.remove(ev.className) == true
                    if (pkgClasses != null && pkgClasses.isEmpty()) {
                        activeClassesByPkg.remove(ev.packageName)
                    }
                    val wasAlreadyPaused = ev.className.isNotEmpty() &&
                        pausedClassesByPkg[ev.packageName]?.contains(ev.className) == true
                    if (ev.className.isNotEmpty()) {
                        if (isStoppedEvent(ev.eventType)) {
                            pausedClassesByPkg[ev.packageName]?.remove(ev.className)
                        } else {
                            pausedClassesByPkg.getOrPut(ev.packageName) { HashSet() }.add(ev.className)
                        }
                    }

                    if (ev.packageName == currentResumedPkg && ev.timeStamp >= currentResumedTs) {
                        val matchesCurrentClass =
                            ev.className == currentResumedClass ||
                                currentResumedClass.isEmpty() ||
                                ev.className.isEmpty()
                        val hasNoOtherActiveInPkg = activeClassesByPkg[ev.packageName].isNullOrEmpty()
                        val isStoppedAliasMismatch =
                            isStoppedEvent(ev.eventType) &&
                                !wasTrackedClass &&
                                !wasAlreadyPaused &&
                                ev.timeStamp > currentResumedTs + ALIAS_STOP_GRACE_MS

                        if (matchesCurrentClass || hasNoOtherActiveInPkg || isStoppedAliasMismatch) {
                            currentResumedPkg = ""
                            currentResumedClass = ""
                            activeClassesByPkg.remove(ev.packageName)
                            pausedClassesByPkg.remove(ev.packageName)
                            lastClearTs = maxOf(lastClearTs, ev.timeStamp)
                        }
                    }
                }
            }
        }

        pruneProcessedIds(now)

        // Real-time screen/lock check (does NOT wipe currentResumedPkg so unlocking
        // straight back into a monitored app immediately restores DND).
        if (powerManager?.isInteractive == false || keyguardManager?.isKeyguardLocked == true) {
            return ""
        }

        if (currentResumedPkg.isNotBlank()) {
            return currentResumedPkg
        }

        // Only fall back to UsageStats on a cold start when no lifecycle events were found at all.
        if (isInitialScan && batch.isEmpty()) {
            val stats = runCatching {
                manager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    now - INITIAL_LOOKBACK_MS,
                    now
                )
            }.getOrNull()
            val recent = stats
                ?.filter { !ignoreSystemUi || !shouldIgnore(it.packageName) }
                ?.maxByOrNull { it.lastTimeUsed }
            if (recent != null && !recent.packageName.isNullOrBlank()) {
                currentResumedPkg = recent.packageName
                currentResumedClass = ""
                currentResumedTs = recent.lastTimeUsed
                lastEventTimestamp = maxOf(lastEventTimestamp, recent.lastTimeUsed)
                return currentResumedPkg
            }
        }

        return ""
    }

    private fun isResumedEvent(eventType: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            eventType == UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
        }
    }

    private fun isBackgroundEvent(eventType: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                eventType == UsageEvents.Event.ACTIVITY_STOPPED
        } else {
            @Suppress("DEPRECATION")
            eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
        }
    }

    private fun isStoppedEvent(eventType: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            eventType == UsageEvents.Event.ACTIVITY_STOPPED
        } else {
            @Suppress("DEPRECATION")
            eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
        }
    }

    private fun pruneProcessedIds(now: Long) {
        val cutoff = now - DEDUP_RETENTION_MS
        val iterator = processedEventIds.entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value < cutoff) {
                iterator.remove()
            }
        }
    }

    private fun shouldIgnore(packageName: String): Boolean {
        if (packageName in transientSystemPackages) return true
        return packageName.contains("inputmethod", ignoreCase = true) ||
            packageName.contains("keyboard", ignoreCase = true)
    }

    fun resetCache() {
        currentResumedPkg = ""
        currentResumedClass = ""
        currentResumedTs = 0L
        lastClearTs = 0L
        lastEventTimestamp = 0L
        hasScannedOnce = false
        activeClassesByPkg.clear()
        pausedClassesByPkg.clear()
        processedEventIds.clear()
    }

    companion object {
        private const val INITIAL_LOOKBACK_MS = 30 * 60_000L
        private const val EVENT_OVERLAP_MS = 30_000L
        private const val DEDUP_RETENTION_MS = 120_000L
        private const val CLOCK_SKEW_BUFFER_MS = 5_000L
        private const val ALIAS_STOP_GRACE_MS = 500L
    }
}

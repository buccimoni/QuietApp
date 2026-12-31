package com.example.data

import android.app.NotificationManager
import androidx.annotation.StringRes
import com.example.R

enum class DndMode(
    val storageKey: String,
    val interruptionFilter: Int,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int
) {
    PRIORITY(
        storageKey = "PRIORITY",
        interruptionFilter = NotificationManager.INTERRUPTION_FILTER_PRIORITY,
        labelRes = R.string.dnd_mode_priority,
        descriptionRes = R.string.dnd_mode_priority_desc
    ),
    ALARMS(
        storageKey = "ALARMS",
        interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALARMS,
        labelRes = R.string.dnd_mode_alarms,
        descriptionRes = R.string.dnd_mode_alarms_desc
    ),
    NONE(
        storageKey = "NONE",
        interruptionFilter = NotificationManager.INTERRUPTION_FILTER_NONE,
        labelRes = R.string.dnd_mode_none,
        descriptionRes = R.string.dnd_mode_none_desc
    );

    companion object {
        fun fromKey(key: String?): DndMode =
            entries.firstOrNull { it.storageKey == key } ?: PRIORITY

        fun fromKeyOrNull(key: String?): DndMode? =
            if (key.isNullOrBlank()) null else entries.firstOrNull { it.storageKey == key }
    }
}

enum class DndEventType(val storageKey: String) {
    ACTIVATED("ACTIVATED"),
    DEACTIVATED("DEACTIVATED"),
    SKIPPED_MANUAL("SKIPPED_MANUAL");

    companion object {
        fun fromKey(key: String): DndEventType =
            entries.firstOrNull { it.storageKey == key } ?: ACTIVATED
    }
}

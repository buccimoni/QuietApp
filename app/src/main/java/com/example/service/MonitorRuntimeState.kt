package com.example.service

import android.app.NotificationManager
import com.example.data.DndMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MonitorSnapshot(
    val isServiceRunning: Boolean = false,
    val currentForegroundPackage: String = "",
    val currentForegroundLabel: String = "",
    val activeDndPackage: String = "",
    val activeDndLabel: String = "",
    val activeDndMode: DndMode? = null,
    val systemInterruptionFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL,
    val pendingDeactivateSecondsLeft: Int = 0
)

object MonitorRuntimeState {
    private val _state = MutableStateFlow(MonitorSnapshot())
    val state: StateFlow<MonitorSnapshot> = _state.asStateFlow()

    fun update(transform: (MonitorSnapshot) -> MonitorSnapshot) {
        _state.update(transform)
    }

    fun setServiceStopped(systemFilter: Int) {
        _state.value = MonitorSnapshot(
            isServiceRunning = false,
            systemInterruptionFilter = systemFilter
        )
    }
}

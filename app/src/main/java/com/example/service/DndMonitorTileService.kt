package com.example.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.QuietAppApplication
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DndMonitorTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val app = application as QuietAppApplication
        scope.launch {
            val current = app.container.repository.settingsStore.getSnapshot()
            val newState = !current.isMonitoringEnabled
            app.container.repository.settingsStore.setMonitoringEnabled(newState)
            if (newState) {
                DndMonitorService.start(this@DndMonitorTileService)
            } else {
                DndMonitorService.pause(this@DndMonitorTileService)
            }
            updateTileUi(enabled = newState, dndActive = false)
        }
    }

    private fun syncTileState() {
        val app = application as QuietAppApplication
        scope.launch {
            val prefs = app.container.repository.settingsStore.getSnapshot()
            val runtime = MonitorRuntimeState.state.value
            updateTileUi(
                enabled = prefs.isMonitoringEnabled,
                dndActive = prefs.isDndActivatedByApp && runtime.activeDndPackage.isNotBlank()
            )
        }
    }

    private fun updateTileUi(enabled: Boolean, dndActive: Boolean) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.qs_tile_label)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                dndActive -> getString(R.string.qs_tile_dnd_on)
                enabled -> getString(R.string.qs_tile_active)
                else -> getString(R.string.qs_tile_inactive)
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

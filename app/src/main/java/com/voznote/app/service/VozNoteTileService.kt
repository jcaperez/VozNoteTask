package com.voznote.app.service

import android.content.ComponentName
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings Tile para iniciar/detener grabacion desde la barra de notificaciones.
 *
 * El tile se comunica con TriggerListenerService via intents con acciones
 * ACTION_START_RECORDING / ACTION_STOP_RECORDING.
 *
 * El estado del tile se actualiza via companion object desde TriggerListenerService.
 */
class VozNoteTileService : TileService() {

    companion object {
        private var isCurrentlyRecording = false

        fun updateTileState(context: android.content.Context, recording: Boolean) {
            isCurrentlyRecording = recording
            requestListeningState(
                context,
                ComponentName(context, VozNoteTileService::class.java)
            )
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val action = if (isCurrentlyRecording) {
            TriggerListenerService.ACTION_STOP_RECORDING
        } else {
            TriggerListenerService.ACTION_START_RECORDING
        }

        val intent = Intent(this, TriggerListenerService::class.java).apply {
            this.action = action
        }
        startForegroundService(intent)
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        if (isCurrentlyRecording) {
            tile.state = Tile.STATE_ACTIVE
            tile.label = getString(com.voznote.app.R.string.tile_recording)
            tile.subtitle = getString(com.voznote.app.R.string.tile_tap_to_stop)
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.label = getString(com.voznote.app.R.string.tile_label)
            tile.subtitle = getString(com.voznote.app.R.string.tile_tap_to_record)
        }
        tile.updateTile()
    }
}

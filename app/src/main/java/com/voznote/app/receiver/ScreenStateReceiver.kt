package com.voznote.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.voznote.app.util.TriplePressDetector

/**
 * BroadcastReceiver que escucha ACTION_SCREEN_OFF y ACTION_SCREEN_ON.
 *
 * Cada toggle de pantalla (causado por pulsacion del boton power) cuenta como
 * un "press". Cuando se detectan 3 toggles en menos de 1.5 segundos,
 * se activa el callback de triple-press.
 *
 * IMPORTANTE: Este receiver DEBE registrarse dinamicamente (registerReceiver).
 * No funciona si se declara solo en el AndroidManifest.
 */
class ScreenStateReceiver(
    private val triplePressDetector: TriplePressDetector
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SCREEN_OFF,
            Intent.ACTION_SCREEN_ON -> {
                triplePressDetector.onPress()
            }
        }
    }
}

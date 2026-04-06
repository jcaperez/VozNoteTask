package com.voznote.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.voznote.app.util.TriplePressDetector

/**
 * Servicio de accesibilidad alternativo para detectar triple-press del boton de volumen.
 *
 * Ventajas sobre SCREEN_OFF/ON:
 * - Funciona con pantalla ya apagada
 * - Mas rapido y fiable en la deteccion
 *
 * Desventajas:
 * - Requiere que el usuario habilite manualmente en Ajustes > Accesibilidad
 * - Politicas de Google Play mas restrictivas
 *
 * El usuario puede elegir entre este metodo y el de SCREEN_OFF/ON en la configuracion.
 */
class VozNoteAccessibilityService : AccessibilityService() {

    private val triplePressDetector = TriplePressDetector {
        // Enviar broadcast al TriggerListenerService para toggle recording
        val intent = android.content.Intent(TRIPLE_PRESS_ACTION)
        intent.setPackage(packageName)
        sendBroadcast(intent)
    }

    companion object {
        const val TRIPLE_PRESS_ACTION = "com.voznote.app.ACCESSIBILITY_TRIPLE_PRESS"
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        ) {
            triplePressDetector.onPress()
            // Retornar false para no consumir el evento (volumen sigue funcionando)
            return false
        }
        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No necesitamos procesar eventos de accesibilidad
    }

    override fun onInterrupt() {
        triplePressDetector.reset()
    }
}

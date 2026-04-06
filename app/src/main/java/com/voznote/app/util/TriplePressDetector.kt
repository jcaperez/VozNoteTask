package com.voznote.app.util

/**
 * Detecta un patron de triple pulsacion dentro de una ventana de tiempo.
 *
 * Uso: llamar [onPress] cada vez que se detecta un evento (ej: SCREEN_OFF/ON o KEY_DOWN).
 * Cuando se completan 3 pulsaciones dentro de [windowMs], se invoca [onTriplePress].
 */
class TriplePressDetector(
    private val requiredPresses: Int = 3,
    private val windowMs: Long = 1500L,
    private val onTriplePress: () -> Unit
) {
    private val timestamps = mutableListOf<Long>()

    @Synchronized
    fun onPress() {
        val now = System.currentTimeMillis()

        // Eliminar timestamps viejos fuera de la ventana
        timestamps.removeAll { now - it > windowMs }

        timestamps.add(now)

        if (timestamps.size >= requiredPresses) {
            timestamps.clear()
            onTriplePress()
        }
    }

    @Synchronized
    fun reset() {
        timestamps.clear()
    }
}

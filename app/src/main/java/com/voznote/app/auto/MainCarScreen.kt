package com.voznote.app.auto

import android.content.Intent
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import com.voznote.app.R
import com.voznote.app.service.TriggerListenerService

class MainCarScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val isRecording = TriggerListenerService.isRecordingFlow.value

        val gridBuilder = ItemList.Builder()

        // Record button - first item (appears leftmost in grid)
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle(if (isRecording) "Detener" else "Grabar")
                .setText(if (isRecording) "Grabando..." else "Nota de voz")
                .setImage(
                    CarIcon.Builder(
                        IconCompat.createWithResource(carContext, R.drawable.ic_mic)
                    ).setTint(
                        if (isRecording) CarColor.createCustom(0xFF81C784.toInt(), 0xFF388E3C.toInt())
                        else CarColor.GREEN
                    ).build()
                )
                .setOnClickListener {
                    val intent = Intent(carContext, TriggerListenerService::class.java).apply {
                        action = if (isRecording) {
                            TriggerListenerService.ACTION_STOP_RECORDING
                        } else {
                            TriggerListenerService.ACTION_START_RECORDING
                        }
                    }
                    carContext.startForegroundService(intent)
                    invalidate()
                }
                .build()
        )

        // Recent recordings
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle("Notas")
                .setText("Recientes")
                .setImage(
                    CarIcon.Builder(
                        IconCompat.createWithResource(carContext, R.drawable.ic_mic)
                    ).setTint(CarColor.createCustom(0xFF66BB6A.toInt(), 0xFF388E3C.toInt())).build()
                )
                .setOnClickListener {
                    screenManager.push(RecordingsCarScreen(carContext))
                }
                .build()
        )

        // Tasks
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle("Tareas")
                .setText("Pendientes")
                .setImage(
                    CarIcon.Builder(
                        IconCompat.createWithResource(carContext, R.drawable.ic_stop)
                    ).setTint(CarColor.createCustom(0xFF43A047.toInt(), 0xFF2E7D32.toInt())).build()
                )
                .setOnClickListener {
                    screenManager.push(TasksCarScreen(carContext))
                }
                .build()
        )

        return GridTemplate.Builder()
            .setTitle("VozNote")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(gridBuilder.build())
            .build()
    }
}

package com.voznote.app.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.voznote.app.data.local.VozNoteDatabase
import com.voznote.app.util.AudioFileUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecordingsCarScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        // Access database directly (Car App doesn't have Hilt injection)
        val db = androidx.room.Room.databaseBuilder(
            carContext, VozNoteDatabase::class.java, "voznote.db"
        )
            .addMigrations(VozNoteDatabase.MIGRATION_1_2, VozNoteDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val recordings = runBlocking {
            db.recordingDao().getAllRecordings().first()
        }.take(6) // Android Auto limits list items

        val listBuilder = ItemList.Builder()
        val sdf = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())

        if (recordings.isEmpty()) {
            listBuilder.setNoItemsMessage("No hay notas de voz")
        } else {
            recordings.forEach { rec ->
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(sdf.format(Date(rec.createdAt)))
                        .addText(AudioFileUtils.formatDuration(rec.durationMs))
                        .addText(rec.transcription?.take(60) ?: "Sin transcripcion")
                        .build()
                )
            }
        }

        db.close()

        return ListTemplate.Builder()
            .setTitle("Notas recientes")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}

package com.voznote.app.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.voznote.app.data.local.VozNoteDatabase
import com.voznote.app.data.local.entity.TaskPriority
import kotlinx.coroutines.runBlocking

class TasksCarScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val db = androidx.room.Room.databaseBuilder(
            carContext, VozNoteDatabase::class.java, "voznote.db"
        )
            .addMigrations(VozNoteDatabase.MIGRATION_1_2, VozNoteDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val tasks = runBlocking {
            db.taskDao().getAllPendingTasksList()
        }.take(6)

        val listBuilder = ItemList.Builder()

        if (tasks.isEmpty()) {
            listBuilder.setNoItemsMessage("No hay tareas pendientes")
        } else {
            tasks.forEach { task ->
                val priorityText = when (task.priority) {
                    TaskPriority.HIGH -> "[ALTA]"
                    TaskPriority.MEDIUM -> "[MEDIA]"
                    TaskPriority.LOW -> "[BAJA]"
                }
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(task.title)
                        .addText("$priorityText ${task.category}")
                        .addText(task.description ?: "")
                        .build()
                )
            }
        }

        db.close()

        return ListTemplate.Builder()
            .setTitle("Tareas pendientes")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}

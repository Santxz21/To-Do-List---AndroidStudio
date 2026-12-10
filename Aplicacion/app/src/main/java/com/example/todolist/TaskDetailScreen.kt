package com.example.todolist

import android.app.AlertDialog
import android.widget.LinearLayout

class TaskDetailScreen(private val host: AppHost) {
    private val ui = host.ui

    fun show() {
        val t = host.state.selected ?: host.tasks.firstOrNull() ?: run { host.show("tasks"); return }
        val b = ui.body()
        val whenTxt = Dates.long(t.date) + if (t.time.isNotBlank()) ", ${Dates.time(t.time)}" else ""

        val box = LinearLayout(host.activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.shape(ui.card, 16, ui.edge)
            setPadding(ui.d(18), ui.d(18), ui.d(18), ui.d(18))
            addView(ui.txt(t.title, 18f, ui.white, true))
            addView(ui.txt(ui.lbl(t.priority), 13f, ui.red))
            ui.gap(this, 14)
            addView(
                ui.txt(
                    ui.tr("▦  Fecha y hora", "▦  Date and time") + "\n     $whenTxt\n\n" +
                            ui.tr("▣  Categoría", "▣  Category") + "\n     ${ui.lbl(t.category)}\n\n" +
                            ui.tr("▤  Descripción", "▤  Description") + "\n     ${t.description.ifBlank { ui.tr("Sin descripción", "No description") }}",
                    15f
                )
            )
        }
        b.addView(box)
        ui.gap(b, 12)

        // Completar / marcar pendiente, CON CONFIRMACIÓN
        val label = if (t.done) ui.tr("Marcar como pendiente", "Mark as pending")
        else ui.tr("Marcar como completada", "Mark as completed")
        b.addView(ui.btn(label, {
            val msg = if (t.done)
                ui.tr("¿Deseas marcar esta tarea como pendiente?", "Do you want to mark this task as pending?")
            else
                ui.tr("¿Deseas completar esta tarea?", "Do you want to complete this task?")
            ui.confirm(ui.tr("Confirmar", "Confirm"), msg, ui.tr("Sí", "Yes")) {
                host.toggleDone(t)
                host.show("detail")
            }
        }, ui.purple))

        b.addView(ui.btn(ui.tr("✎  Editar", "✎  Edit"), { host.state.editing = true; host.show("add") }))

        b.addView(ui.btn(ui.tr("▢  Eliminar", "▢  Delete"), {
            AlertDialog.Builder(host.activity)
                .setTitle(ui.tr("Eliminar tarea", "Delete task"))
                .setMessage(ui.tr("¿Seguro que quieres eliminar \"${t.title}\"?", "Are you sure you want to delete \"${t.title}\"?"))
                .setPositiveButton(ui.tr("Eliminar", "Delete")) { _, _ ->
                    host.db.deleteTask(t.id)
                    host.reload()
                    host.state.selected = null
                    host.show("tasks")
                }
                .setNegativeButton(ui.tr("Cancelar", "Cancel"), null)
                .show()
        }, ui.card, ui.red))

        host.shell(ui.tr("Detalle de tarea", "Task details"), true, false, b)
    }
}
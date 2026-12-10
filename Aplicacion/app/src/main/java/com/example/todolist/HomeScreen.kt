package com.example.todolist

import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout

class HomeScreen(private val host: AppHost) {
    private val ui = host.ui

    fun show() {
        val b = ui.body()
        val u = host.user!!
        val tasks = host.tasks
        val today = Dates.today()
        val first = u.name.substringBefore(" ")

        b.addView(ui.txt("☑ TO DO List", 20f, ui.purple, true))
        ui.gap(b, 8)
        b.addView(ui.txt(ui.tr("Hola, $first 👋", "Hi, $first 👋"), 26f, ui.white, true))
        b.addView(ui.txt(ui.tr("Aquí tienes un resumen de tus tareas.", "Here is a summary of your tasks."), 13f, ui.muted))
        ui.gap(b, 16)

        val stats = ui.row()
        listOf(
            "${tasks.count { !it.done }}\n${ui.tr("Pendientes", "Pending")}" to ui.purple,
            "${tasks.count { !it.done && it.date == today }}\n${ui.tr("Para hoy", "For today")}" to Color.rgb(18, 67, 54),
            "${tasks.count { it.done }}\n${ui.tr("Completadas", "Completed")}" to Color.rgb(46, 37, 82)
        ).forEach { (s, c) ->
            stats.addView(
                ui.txt(s, 17f, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = ui.shape(c, 17, ui.edge)
                    setPadding(ui.d(12), ui.d(10), 0, ui.d(10))
                },
                LinearLayout.LayoutParams(0, ui.d(82), 1f).apply { rightMargin = ui.d(5) }
            )
        }
        b.addView(stats)
        ui.gap(b, 14)

        val hdr = ui.row()
        hdr.addView(ui.txt(ui.tr("Tareas de hoy", "Today's tasks"), 17f, ui.white, true), LinearLayout.LayoutParams(0, ui.d(32), 1f))
        hdr.addView(ui.txt(ui.tr("Ver todas ›", "See all ›"), 13f, ui.muted).apply { setOnClickListener { host.show("tasks") } })
        b.addView(hdr)

        val todays = tasks.filter { !it.done && it.date <= today }.take(3)
        if (todays.isEmpty()) {
            b.addView(ui.txt(ui.tr("No tienes tareas pendientes para hoy 🎉", "You have no pending tasks for today 🎉"), 13f, ui.muted)
                .apply { setPadding(0, ui.d(8), 0, ui.d(8)) })
        }
        todays.forEach { taskCard(host, b, it) }
        b.addView(addTaskButton(host, 15))
        host.shell("", false, true, b)
    }
}
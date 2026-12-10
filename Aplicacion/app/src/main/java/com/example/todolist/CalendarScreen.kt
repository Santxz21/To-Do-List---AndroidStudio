package com.example.todolist

import android.graphics.Color
import android.view.Gravity
import android.widget.GridLayout
import android.widget.LinearLayout
import java.util.Calendar

class CalendarScreen(private val host: AppHost) {
    private val ui = host.ui

    fun show() {
        val st = host.state
        val b = ui.body()
        val today = Dates.today()

        // Encabezado con navegación de mes
        val nav = ui.row()
        nav.addView(ui.txt("‹", 27f).apply {
            setPadding(ui.d(12), 0, ui.d(12), 0)
            setOnClickListener {
                st.month--
                if (st.month < 0) { st.month = 11; st.year-- }
                host.show("calendar")
            }
        })
        nav.addView(
            ui.txt("${Dates.months[st.month]} ${st.year}", 17f, ui.white, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, ui.d(42), 1f)
        )
        nav.addView(ui.txt("›", 27f).apply {
            setPadding(ui.d(12), 0, ui.d(12), 0)
            setOnClickListener {
                st.month++
                if (st.month > 11) { st.month = 0; st.year++ }
                host.show("calendar")
            }
        })
        b.addView(nav)

        val first = Calendar.getInstance().apply { clear(); set(st.year, st.month, 1) }
        val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // semana inicia en lunes
        val grid = GridLayout(host.activity).apply { columnCount = 7 }
        val heads = if (ui.lang == "en") listOf("M", "T", "W", "T", "F", "S", "S") else listOf("L", "M", "M", "J", "V", "S", "D")
        heads.forEach {
            grid.addView(
                ui.txt(it, 12f, ui.muted).apply { gravity = Gravity.CENTER },
                GridLayout.LayoutParams().apply { width = ui.d(47); height = ui.d(34) }
            )
        }
        repeat(offset) {
            grid.addView(ui.txt("", 12f), GridLayout.LayoutParams().apply { width = ui.d(47); height = ui.d(46) })
        }
        for (day in 1..first.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            val iso = Dates.iso(st.year, st.month, day)
            val dayTasks = host.tasks.filter { it.date == iso }
            val isSel = iso == st.selDay
            val dot = if (dayTasks.isEmpty()) "" else "●"
            val dotColor = when {
                isSel -> Color.WHITE
                dayTasks.any { !it.done } -> ui.red
                else -> ui.green
            }
            val cell = LinearLayout(host.activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                if (isSel) background = ui.shape(ui.purple, 40)
                else if (iso == today) background = ui.shape(Color.TRANSPARENT, 40, ui.purple)
                addView(ui.txt("$day", 14f, if (isSel) Color.WHITE else ui.white).apply { gravity = Gravity.CENTER })
                addView(ui.txt(if (dot.isEmpty()) " " else dot, 7f, dotColor).apply { gravity = Gravity.CENTER })
                setOnClickListener { st.selDay = iso; host.show("calendar") }
            }
            grid.addView(cell, GridLayout.LayoutParams().apply { width = ui.d(47); height = ui.d(46) })
        }
        b.addView(grid, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })

        b.addView(ui.txt(ui.tr("Ir a hoy", "Go to today"), 13f, ui.purple).apply {
            gravity = Gravity.CENTER
            setPadding(0, ui.d(8), 0, ui.d(8))
            setOnClickListener {
                st.selDay = today
                st.month = st.now.get(Calendar.MONTH)
                st.year = st.now.get(Calendar.YEAR)
                host.show("calendar")
            }
        }, LinearLayout.LayoutParams(-1, -2))

        ui.gap(b, 6)
        b.addView(ui.txt(ui.tr("Tareas del ${Dates.long(st.selDay)}", "Tasks for ${Dates.long(st.selDay)}"), 16f, ui.white, true))
        ui.gap(b, 8)
        val selTasks = host.tasks.filter { it.date == st.selDay }
        if (selTasks.isEmpty()) {
            b.addView(ui.txt(ui.tr("No hay tareas este día", "No tasks this day"), 13f, ui.muted)
                .apply { setPadding(0, ui.d(4), 0, ui.d(12)) })
        }
        selTasks.forEach { taskCard(host, b, it) }
        b.addView(ui.btn(ui.tr("＋  Agregar tarea para este día", "＋  Add task for this day"), {
            st.editing = false
            st.presetDate = st.selDay
            host.show("add")
        }, ui.purple))
        host.shell("", false, true, b)
    }
}
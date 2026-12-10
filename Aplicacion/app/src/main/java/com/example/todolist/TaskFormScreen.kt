package com.example.todolist

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

class TaskFormScreen(private val host: AppHost) {
    private val ui = host.ui

    fun show() {
        val st = host.state
        val old = if (st.editing) st.selected else null
        val b = ui.body()
        var date = old?.date ?: st.presetDate
        var time = old?.time ?: "19:00"
        var prio = old?.priority ?: "Alta"

        ui.gap(b, 4)
        b.addView(ui.txt(ui.tr("Título *", "Title *"), 13f, ui.muted))
        val title = ui.field(ui.tr("Título *", "Title *"), old?.title ?: "")
        b.addView(title)
        ui.gap(b, 8)
        b.addView(ui.txt(ui.tr("Descripción", "Description"), 13f, ui.muted))
        val desc = ui.field(
            ui.tr("Descripción", "Description"), old?.description ?: "",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        )
        desc.minHeight = ui.d(85)
        desc.gravity = Gravity.TOP
        b.addView(desc)
        ui.gap(b, 10)

        b.addView(ui.txt(ui.tr("Fecha y hora", "Date and time"), 13f, ui.muted))
        val dates = ui.row()
        val dateBtn = ui.btn("▦  ${Dates.pretty(date)}", {}, ui.card, null, 46)
        val timeBtn = ui.btn("◷  ${Dates.time(time)}", {}, ui.card, null, 46)
        dateBtn.setOnClickListener {
            val p = date.split("-")
            DatePickerDialog(host.activity, { _, y, m, day ->
                date = Dates.iso(y, m, day)
                dateBtn.text = "▦  ${Dates.pretty(date)}"
            }, p[0].toInt(), p[1].toInt() - 1, p[2].toInt()).show()
        }
        timeBtn.setOnClickListener {
            val p = time.split(":")
            TimePickerDialog(host.activity, { _, h, m ->
                time = String.format("%02d:%02d", h, m)
                timeBtn.text = "◷  ${Dates.time(time)}"
            }, p[0].toInt(), p[1].toInt(), false).show()
        }
        dates.addView(dateBtn, LinearLayout.LayoutParams(0, ui.d(46), 1f).apply { rightMargin = ui.d(6) })
        dates.addView(timeBtn, LinearLayout.LayoutParams(0, ui.d(46), 1f))
        b.addView(dates)
        ui.gap(b, 8)

        b.addView(ui.txt(ui.tr("Prioridad", "Priority"), 13f, ui.muted))
        val ps = ui.row()
        val prios = listOf("Alta", "Media", "Baja")
        fun paint() {
            prios.forEachIndexed { i, x ->
                val tv = ps.getChildAt(i) as TextView
                tv.background = ui.shape(if (x == prio) ui.red else ui.card, 30, ui.edge)
                tv.setTextColor(if (x == prio) Color.WHITE else ui.white)
            }
        }
        prios.forEach { p ->
            ps.addView(
                ui.txt(ui.lbl(p), 14f, ui.white, true).apply {
                    gravity = Gravity.CENTER
                    setOnClickListener { prio = p; paint() }
                },
                LinearLayout.LayoutParams(0, ui.d(44), 1f).apply { rightMargin = ui.d(5) }
            )
        }
        paint()
        b.addView(ps)
        ui.gap(b, 10)

        b.addView(ui.txt(ui.tr("Categoría", "Category"), 13f, ui.muted))
        val sp = Spinner(host.activity)
        sp.adapter = ArrayAdapter(host.activity, android.R.layout.simple_spinner_dropdown_item, CATEGORIES.map { ui.lbl(it) })
        sp.setSelection(CATEGORIES.indexOf(old?.category ?: "Personal").coerceAtLeast(0))
        b.addView(sp)
        ui.gap(b, 18)

        b.addView(ui.btn(ui.tr("Guardar tarea", "Save task"), {
            val tt = title.text.toString().trim()
            if (tt.isEmpty()) {
                ui.toast(ui.tr("El título es obligatorio", "The title is required"))
            } else {
                val cat = CATEGORIES[sp.selectedItemPosition.coerceIn(0, CATEGORIES.lastIndex)]
                if (old != null) {
                    old.title = tt
                    old.description = desc.text.toString().trim()
                    old.date = date; old.time = time; old.priority = prio; old.category = cat
                    host.db.updateTask(old)
                    host.reload()
                    st.selected = host.tasks.firstOrNull { it.id == old.id }
                    host.show("detail")
                } else {
                    host.db.insertTask(host.user!!.id, Task(0, tt, desc.text.toString().trim(), date, time, prio, cat))
                    host.reload()
                    // Si venía del calendario, regresar a ese día
                    if (st.presetDate != Dates.today()) {
                        st.selDay = date
                        val p = date.split("-")
                        st.year = p[0].toInt(); st.month = p[1].toInt() - 1
                        host.show("calendar")
                    } else host.show("tasks")
                }
            }
        }, ui.purple))

        host.shell(
            if (old == null) ui.tr("Agregar tarea", "Add task") else ui.tr("Editar tarea", "Edit task"),
            true, false, b
        )
    }
}
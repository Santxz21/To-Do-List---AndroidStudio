package com.example.todolist

import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

val CATEGORIES = listOf("Escuela", "Trabajo", "Personal", "Compras")

fun taskCard(host: AppHost, p: LinearLayout, t: Task) {
    val ui = host.ui
    val r = ui.row().apply {
        background = ui.shape(ui.card, 15, ui.edge)
        setPadding(ui.d(12), ui.d(10), ui.d(10), ui.d(10))
        setOnClickListener { host.state.selected = t; host.show("detail") }
    }
    r.addView(
        ui.txt(if (t.done) "✓" else "◯", 22f, if (t.done) ui.green else ui.muted),
        LinearLayout.LayoutParams(ui.d(32), -2)
    )
    val whenTxt = Dates.pretty(t.date) + if (t.time.isNotBlank()) " · ${Dates.time(t.time)}" else ""
    val c = LinearLayout(host.activity).apply {
        orientation = LinearLayout.VERTICAL
        addView(ui.txt(t.title, 15f))
        addView(
            ui.txt(
                if (t.done) "${ui.lbl(t.category)} · ${ui.lbl(t.priority)}" else "${ui.lbl(t.priority)}  ◷ $whenTxt",
                12f, ui.muted
            )
        )
    }
    r.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
    r.addView(ui.txt("›", 22f, ui.muted))
    p.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.d(9) })
}

fun addTaskButton(host: AppHost, top: Int = 0): TextView {
    val ui = host.ui
    val lp = LinearLayout.LayoutParams(ui.d(54), ui.d(54))
    lp.gravity = Gravity.RIGHT
    lp.topMargin = ui.d(top)
    return ui.txt("＋", 28f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER
        background = ui.shape(ui.purple, 50)
        setOnClickListener {
            host.state.editing = false
            host.state.presetDate = Dates.today()
            host.show("add")
        }
        layoutParams = lp
    }
}
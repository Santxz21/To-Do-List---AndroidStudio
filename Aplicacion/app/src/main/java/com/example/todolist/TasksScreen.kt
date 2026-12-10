package com.example.todolist

import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.LinearLayout

class TasksScreen(private val host: AppHost) {
    private val ui = host.ui

    fun show() {
        val st = host.state
        val b = ui.body()
        b.addView(ui.txt(ui.tr("Mis tareas", "My tasks"), 26f, ui.white, true))
        ui.gap(b, 9)
        val search = ui.field(ui.tr("⌕  Buscar tareas...", "⌕  Search tasks..."))
        b.addView(search)
        ui.gap(b, 8)

        val filters = ui.row()
        listOf("Todas", "Pendientes", "En proceso", "Completadas").forEach { f ->
            filters.addView(
                ui.txt(ui.lbl(f), 11f, if (st.filter == f) Color.WHITE else ui.white).apply {
                    gravity = Gravity.CENTER
                    background = ui.shape(if (st.filter == f) ui.purple else ui.card, 28, ui.edge)
                    setOnClickListener { st.filter = f; host.show("tasks") }
                },
                LinearLayout.LayoutParams(0, ui.d(38), 1f).apply { rightMargin = ui.d(3) }
            )
        }
        b.addView(filters)
        b.addView(ui.txt(ui.tr("Ver categorías  ›", "See categories  ›"), 13f, ui.purple).apply {
            setPadding(0, ui.d(10), 0, ui.d(5))
            setOnClickListener { host.show("categories") }
        })
        if (st.filter in CATEGORIES) {
            b.addView(ui.txt(ui.tr("Categoría: ", "Category: ") + ui.lbl(st.filter), 12f, ui.muted))
        }
        ui.gap(b, 6)

        val list = LinearLayout(host.activity).apply { orientation = LinearLayout.VERTICAL }
        val today = Dates.today()

        fun fill(q: String = "") {
            list.removeAllViews()
            val res = host.tasks.filter {
                it.title.contains(q, true) && when (st.filter) {
                    "Completadas" -> it.done
                    "Pendientes" -> !it.done
                    "En proceso" -> !it.done && it.date == today
                    "Todas" -> true
                    else -> it.category == st.filter
                }
            }
            if (res.isEmpty()) {
                list.addView(ui.txt(ui.tr("No hay tareas para mostrar", "No tasks to show"), 13f, ui.muted)
                    .apply { setPadding(0, ui.d(10), 0, ui.d(10)) })
            }
            res.forEach { taskCard(host, list, it) }
        }
        fill()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { fill(s.toString()) }
            override fun afterTextChanged(e: Editable?) {}
        })
        b.addView(list)
        b.addView(addTaskButton(host))
        host.shell("", false, true, b)
    }
}
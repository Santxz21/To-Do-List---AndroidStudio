package com.example.todolist

import android.graphics.Color
import android.widget.LinearLayout

class CategoriesScreen(private val host: AppHost) {
    private val ui = host.ui

    fun show() {
        val b = ui.body()
        val tasks = host.tasks
        val colors = listOf(ui.card, Color.rgb(45, 99, 215), Color.rgb(199, 110, 8), Color.rgb(123, 52, 226), Color.rgb(19, 160, 75))
        val icons = listOf("▦", "▣", "♙", "♧", "🛒")
        val items = listOf("Todas" to tasks.size) + CATEGORIES.map { c -> c to tasks.count { it.category == c } }

        items.forEachIndexed { i, p ->
            val fg = if (i == 0) ui.white else Color.WHITE
            val r = ui.row().apply {
                background = ui.shape(colors[i], 15, if (i == 0) ui.edge else 0)
                setPadding(ui.d(15), ui.d(13), ui.d(15), ui.d(13))
                addView(ui.txt(icons[i], 20f, fg))
                addView(
                    ui.txt(ui.lbl(p.first), 16f, fg, true),
                    LinearLayout.LayoutParams(0, ui.d(32), 1f).apply { leftMargin = ui.d(12) }
                )
                addView(ui.txt("${p.second}", 15f, fg))
                setOnClickListener {
                    host.state.filter = if (i == 0) "Todas" else p.first
                    host.show("tasks")
                }
            }
            b.addView(r, LinearLayout.LayoutParams(-1, ui.d(62)).apply { bottomMargin = ui.d(10) })
        }
        host.shell(ui.tr("Categorías", "Categories"), true, true, b)
    }
}
package com.example.todolist

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch

class SettingsScreen(private val host: AppHost) {
    private val ui = host.ui

    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val r = ui.row().apply {
            background = ui.shape(ui.card, 14, ui.edge)
            setPadding(ui.d(15), 0, ui.d(12), 0)
        }
        r.addView(
            ui.txt(label, 15f, ui.white, true).apply { gravity = Gravity.CENTER_VERTICAL },
            LinearLayout.LayoutParams(0, ui.d(50), 1f)
        )
        r.addView(Switch(host.activity).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, v -> onChange(v) }
        })
        r.layoutParams = LinearLayout.LayoutParams(-1, ui.d(50)).apply { bottomMargin = ui.d(9) }
        return r
    }

    fun show() {
        val st = host.state
        val b = ui.body()
        b.addView(ui.txt(ui.tr("Configuración", "Settings"), 27f, ui.white, true))
        ui.gap(b, 4)
        b.addView(ui.txt(ui.tr("Tus cambios se guardan automáticamente.", "Your changes are saved automatically."), 13f, ui.muted))
        ui.gap(b, 16)

        b.addView(switchRow("☾   " + ui.tr("Tema oscuro", "Dark theme"), st.dark) { v -> host.setDark(v) })
        b.addView(switchRow("♧   " + ui.tr("Notificaciones", "Notifications"), st.notif) { v -> host.setNotifications(v) })

        b.addView(ui.txt(ui.tr("Idioma", "Language"), 13f, ui.muted).apply { setPadding(0, ui.d(8), 0, ui.d(6)) })
        val langs = ui.row()
        listOf("es" to "Español", "en" to "English").forEach { (code, name) ->
            val active = ui.lang == code
            langs.addView(
                ui.txt(name, 14f, if (active) Color.WHITE else ui.white, true).apply {
                    gravity = Gravity.CENTER
                    background = ui.shape(if (active) ui.purple else ui.card, 14, ui.edge)
                    setOnClickListener { if (!active) host.setLanguage(code) }
                },
                LinearLayout.LayoutParams(0, ui.d(46), 1f).apply { rightMargin = ui.d(6) }
            )
        }
        b.addView(langs)

        ui.gap(b, 22)
        b.addView(ui.btn("↺   " + ui.tr("Restablecer configuración", "Reset settings"), {
            ui.confirm(
                ui.tr("Restablecer configuración", "Reset settings"),
                ui.tr(
                    "Se restaurarán el tema, las notificaciones y el idioma a sus valores predeterminados.",
                    "Theme, notifications and language will be restored to their default values."
                ),
                ui.tr("Restablecer", "Reset")
            ) { host.resetSettings() }
        }, ui.card, ui.red))

        host.shell("", true, false, b, "profile")
    }
}
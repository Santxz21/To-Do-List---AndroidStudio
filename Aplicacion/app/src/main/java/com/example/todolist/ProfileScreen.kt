package com.example.todolist

import android.app.AlertDialog
import android.graphics.Color
import android.text.InputType
import android.util.Patterns
import android.view.Gravity
import android.widget.LinearLayout

class ProfileScreen(private val host: AppHost) {
    private val ui = host.ui

    fun show() {
        val u = host.user!!
        val tasks = host.tasks
        val b = ui.body()
        b.addView(ui.txt(ui.tr("Perfil", "Profile"), 27f, ui.white, true))
        ui.gap(b, 15)
        b.addView(
            ui.txt(u.name.trim().take(1).uppercase().ifEmpty { "?" }, 34f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = ui.shape(ui.purple, 50)
            },
            LinearLayout.LayoutParams(ui.d(84), ui.d(84)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        )
        b.addView(ui.txt(u.name, 19f, ui.white, true).apply { gravity = Gravity.CENTER; setPadding(0, ui.d(10), 0, 0) })
        b.addView(ui.txt(u.email, 14f, ui.muted).apply { gravity = Gravity.CENTER })
        b.addView(
            ui.txt(
                ui.tr(
                    "${tasks.count { !it.done }} pendientes · ${tasks.count { it.done }} completadas",
                    "${tasks.count { !it.done }} pending · ${tasks.count { it.done }} completed"
                ), 12f, ui.muted
            ).apply { gravity = Gravity.CENTER; setPadding(0, ui.d(6), 0, ui.d(18)) }
        )

        // ---- Editar perfil ----
        b.addView(ui.btn("✎   " + ui.tr("Editar perfil", "Edit profile"), {
            val nameF = ui.field(ui.tr("Nombre completo", "Full name"), u.name, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
            val emailF = ui.field(ui.tr("Correo electrónico", "Email"), u.email, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            ui.dialogForm(ui.tr("Editar perfil", "Edit profile"), listOf(nameF, emailF), ui.tr("Guardar", "Save")) {
                val n = nameF.text.toString().trim()
                val m = emailF.text.toString().trim()
                when {
                    n.isEmpty() -> { ui.toast(ui.tr("Escribe tu nombre", "Enter your name")); false }
                    !Patterns.EMAIL_ADDRESS.matcher(m).matches() -> { ui.toast(ui.tr("Correo no válido", "Invalid email")); false }
                    else -> {
                        host.db.updateProfile(u.id, n, m)
                        u.name = n; u.email = m
                        host.persistSession(u)
                        ui.toast(ui.tr("Perfil actualizado", "Profile updated"))
                        host.show("profile")
                        true
                    }
                }
            }
        }))

        b.addView(ui.btn("⚙   " + ui.tr("Configuración", "Settings"), { host.show("settings") }))

        // ---- Cambiar contraseña ----
        b.addView(ui.btn("♙   " + ui.tr("Cambiar contraseña", "Change password"), {
            val cur = ui.field(ui.tr("Contraseña actual", "Current password"), type = ui.passType)
            val nw = ui.field(ui.tr("Nueva contraseña (mínimo 4 caracteres)", "New password (at least 4 characters)"), type = ui.passType)
            val cf = ui.field(ui.tr("Confirmar nueva contraseña", "Confirm new password"), type = ui.passType)
            ui.dialogForm(ui.tr("Cambiar contraseña", "Change password"), listOf(cur, nw, cf), ui.tr("Cambiar", "Change")) {
                val n = nw.text.toString()
                when {
                    cur.text.isEmpty() -> { ui.toast(ui.tr("Escribe tu contraseña actual", "Enter your current password")); false }
                    n.length < 4 -> { ui.toast(ui.tr("La nueva contraseña debe tener al menos 4 caracteres", "The new password must be at least 4 characters")); false }
                    n != cf.text.toString() -> { ui.toast(ui.tr("Las contraseñas no coinciden", "Passwords do not match")); false }
                    !host.db.changePassword(u.id, cur.text.toString(), n) -> { ui.toast(ui.tr("La contraseña actual es incorrecta", "The current password is incorrect")); false }
                    else -> { ui.toast(ui.tr("Contraseña actualizada", "Password updated")); true }
                }
            }
        }))

        // ---- Ayuda ----
        b.addView(ui.btn("ⓘ   " + ui.tr("Ayuda", "Help"), {
            AlertDialog.Builder(host.activity)
                .setTitle(ui.tr("Ayuda", "Help"))
                .setMessage(
                    ui.tr(
                        "• Toca ＋ para agregar una tarea.\n" +
                                "• Toca una tarea para ver su detalle, editarla, completarla o eliminarla.\n" +
                                "• En Calendario, toca un día para ver sus tareas; el punto rojo indica tareas pendientes y el verde, completadas.\n" +
                                "• Agita el celular para completar una tarea rápidamente.\n" +
                                "• Desde Perfil puedes editar tus datos y cambiar la contraseña; en Configuración, el tema, las notificaciones y el idioma.",
                        "• Tap ＋ to add a task.\n" +
                                "• Tap a task to see its details, edit it, complete it or delete it.\n" +
                                "• In Calendar, tap a day to see its tasks; the red dot means pending tasks and the green one, completed.\n" +
                                "• Shake your phone to quickly complete a task.\n" +
                                "• From Profile you can edit your data and change your password; in Settings, the theme, notifications and language."
                    )
                )
                .setPositiveButton(ui.tr("Entendido", "Got it"), null)
                .show()
        }))

        // ---- Cerrar sesión, CON CONFIRMACIÓN ----
        b.addView(ui.btn("⇥   " + ui.tr("Cerrar sesión", "Sign out"), {
            ui.confirm(
                ui.tr("Cerrar sesión", "Sign out"),
                ui.tr("¿Deseas cerrar sesión?", "Do you want to sign out?"),
                ui.tr("Sí", "Yes")
            ) { host.logout() }
        }, ui.card, ui.red))

        host.shell("", false, true, b)
    }
}
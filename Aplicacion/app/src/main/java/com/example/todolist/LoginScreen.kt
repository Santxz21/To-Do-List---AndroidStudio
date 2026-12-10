package com.example.todolist

import android.view.Gravity

class LoginScreen(private val host: AppHost) {    private val ui = host.ui

    fun show() {
        val b = ui.body(28)
        ui.gap(b, 70)
        b.addView(ui.txt("☑  TO DO List", 32f, ui.white, true))
        ui.gap(b, 7)
        b.addView(ui.txt(ui.tr("Organiza tu vida,\nuna tarea a la vez.", "Organize your life,\none task at a time."), 15f, ui.muted))
        ui.gap(b, 48)

        val userF = ui.field(ui.tr("Usuario o correo electrónico", "Username or email"))
        val passF = ui.field(ui.tr("Contraseña", "Password"), type = ui.passType)
        b.addView(userF)
        ui.gap(b, 8)
        b.addView(passF)
        ui.gap(b, 10)

        b.addView(ui.btn(ui.tr("Iniciar sesión", "Sign in"), {
            // Sin trim ni cambios de mayúsculas: debe coincidir exactamente
            val u = host.db.login(userF.text.toString(), passF.text.toString())
            if (u == null) {
                ui.toast(ui.tr("Usuario o contraseña incorrectos", "Wrong username or password"))
                passF.setText("")
            } else {
                host.onLoggedIn(u)
            }
        }, ui.purple))

        b.addView(ui.txt(ui.tr("¿No tienes cuenta? Regístrate", "Don't have an account? Sign up"), 13f, ui.muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, ui.d(8), 0, ui.d(8))
            setOnClickListener { host.show("register") }
        })

        host.shell("", false, false, b)
    }
}
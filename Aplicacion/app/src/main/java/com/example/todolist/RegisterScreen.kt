package com.example.todolist

import android.text.InputType
import android.util.Patterns
import api.NuevoUsuarioRequest
import api.RetrofitClient
import kotlinx.coroutines.launch

class RegisterScreen(private val host: AppHost) {    private val ui = host.ui

    fun show() {
        val b = ui.body(28)
        b.addView(ui.txt("‹", 32f).apply { setOnClickListener { host.show("login") } })
        ui.gap(b, 20)
        b.addView(ui.txt("☑ TO DO List", 23f, ui.white, true))
        ui.gap(b, 22)
        b.addView(ui.txt(ui.tr("Crear cuenta", "Create account"), 27f, ui.white, true))
        b.addView(ui.txt(ui.tr("Regístrate para organizar tu vida, una tarea a la vez.", "Sign up to organize your life, one task at a time."), 14f, ui.muted))
        ui.gap(b, 24)

        val nameF = ui.field(ui.tr("Nombre completo", "Full name"), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val emailF = ui.field(ui.tr("Correo electrónico", "Email"), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val passF = ui.field(ui.tr("Contraseña (mínimo 8 caracteres)", "Password (at least 8 characters)"), type = ui.passType)
        val confF = ui.field(ui.tr("Confirmar contraseña", "Confirm password"), type = ui.passType)
        listOf(nameF, emailF, passF, confF).forEach { b.addView(it); ui.gap(b, 8) }

        b.addView(ui.btn(ui.tr("Registrarse", "Sign up"), {
            val name = nameF.text.toString().trim()
            val email = emailF.text.toString().trim()
            val password = passF.text.toString()

            when {
                name.isEmpty() -> ui.toast(ui.tr("Escribe tu nombre", "Enter your name"))
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> ui.toast(ui.tr("Correo no válido", "Invalid email"))
                password.length < 8 -> ui.toast(ui.tr("La contraseña debe tener al menos 8 caracteres", "Password must be at least 8 characters"))
                password != confF.text.toString() -> ui.toast(ui.tr("Las contraseñas no coinciden", "Passwords do not match"))
                else -> sendToServer(name, email, password)
            }
        }, ui.purple))

        host.shell("", false, false, b)
    }

    /** Llamada HTTP con Retrofit; si el servidor acepta, también se registra en la base local. */
    private fun sendToServer(name: String, email: String, password: String) {
        host.scope.launch {
            try {
                val response = RetrofitClient.instance.registrarUsuario(
                    NuevoUsuarioRequest(name = name, email = email, password = password)
                )
                if (response.isSuccessful) {
                    val u = host.db.register(name, email, password)
                    if (u == null) {
                        ui.toast(ui.tr("Ese correo ya está registrado localmente", "That email is already registered locally"))
                    } else {
                        ui.toast(response.body()?.mensaje ?: ui.tr("Cuenta creada", "Account created"))
                        host.onLoggedIn(u)
                    }
                } else {
                    val detalle = response.errorBody()?.string()?.take(200) ?: ""
                    ui.toast(ui.tr("Error del servidor: ${response.code()} $detalle", "Server error: ${response.code()} $detalle"))
                }
            } catch (e: Exception) {
                ui.toast(ui.tr("Error de conexión: ${e.message}", "Connection error: ${e.message}"), long = true)
                e.printStackTrace()
            }
        }
    }
}
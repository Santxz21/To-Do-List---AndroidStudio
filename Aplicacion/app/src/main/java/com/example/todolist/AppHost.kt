package com.example.todolist

import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import java.util.Calendar

/** Estado compartido entre pantallas. */
class AppState {
    var selected: Task? = null
    var editing = false
    var filter = "Todas"
    var dark = true
    var notif = true
    val now: Calendar = Calendar.getInstance()
    var month = now.get(Calendar.MONTH)
    var year = now.get(Calendar.YEAR)
    var selDay = Dates.today()
    var presetDate = Dates.today()
}

/** Lo que las pantallas pueden pedirle a MainActivity. */
interface AppHost {
    val activity: AppCompatActivity
    val ui: Ui
    val db: TodoDb
    val scope: CoroutineScope
    val state: AppState
    var user: User?
    var tasks: MutableList<Task>

    fun show(screen: String)
    fun shell(
        title: String = "", back: Boolean = true, nav: Boolean = true,
        b: LinearLayout, backTo: String = "tasks"
    )

    fun reload()
    fun onLoggedIn(u: User)
    fun persistSession(u: User)
    fun logout()
    fun toggleDone(t: Task)

    // Ajustes
    fun setDark(v: Boolean)
    fun setNotifications(on: Boolean)
    fun setLanguage(code: String)
    fun resetSettings()
}
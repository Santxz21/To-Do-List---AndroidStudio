package com.example.todolist

import android.Manifest
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

// ---------- DataStore (sesión + ajustes) ----------
private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "todolist_app_data")

private object K {
    val LOGGED_IN = booleanPreferencesKey("logged_in")
    val USER_ID = longPreferencesKey("user_id")
    val USER_USERNAME = stringPreferencesKey("user_username")
    val USER_NAME = stringPreferencesKey("user_name")
    val USER_EMAIL = stringPreferencesKey("user_email")
    val DARK = booleanPreferencesKey("dark_theme")
    val NOTIF = booleanPreferencesKey("notifications")
    val LANG = stringPreferencesKey("language")
}

class MainActivity : AppCompatActivity(), AppHost {

    // ---------- AppHost ----------
    override val activity: AppCompatActivity get() = this
    override val ui by lazy { Ui(this) }
    override val db by lazy { TodoDb(this) }
    override val scope: CoroutineScope get() = lifecycleScope
    override val state = AppState()
    override var user: User? = null
    override var tasks: MutableList<Task> = mutableListOf()

    private var screen = "login"
    private val DEFAULT_DARK = true
    private val DEFAULT_NOTIF = true
    private val DEFAULT_LANG = "es"

    // ---------- Sensor de agitar ----------
    private val shake = ShakeDetector { showShakeConfirmation() }
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var shakeDialogOpen = false

    override fun onResume() {
        super.onResume()
        accelerometer?.let { sensorManager.registerListener(shake, it, SensorManager.SENSOR_DELAY_UI) }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(shake)
    }

    private fun showShakeConfirmation() {
        if (user == null || shakeDialogOpen) return
        when (screen) {
            "profile" -> askShakeLogout()
            "home", "tasks", "calendar", "detail" -> askShakeComplete()
        }
    }

    /** Agitar en Perfil: pregunta si quieres cerrar sesión. */
    private fun askShakeLogout() {
        shakeDialogOpen = true
        AlertDialog.Builder(this)
            .setTitle(ui.tr("¡Movimiento detectado!", "Motion detected!"))
            .setMessage(ui.tr("¿Deseas cerrar sesión?", "Do you want to sign out?"))
            .setPositiveButton(ui.tr("Sí", "Yes")) { _, _ -> logout() }
            .setNegativeButton(ui.tr("No", "No"), null)
            .setOnDismissListener { shakeDialogOpen = false }
            .show()
    }

    /** Agitar en Inicio, Tareas, Calendario o Detalle: pregunta si quieres completar una tarea. */
    private fun askShakeComplete() {
        shakeDialogOpen = true
        AlertDialog.Builder(this)
            .setTitle(ui.tr("¡Movimiento detectado!", "Motion detected!"))
            .setMessage(ui.tr("¿Deseas completar esta tarea?", "Do you want to complete this task?"))
            .setPositiveButton(ui.tr("Sí", "Yes")) { _, _ ->
                val t = state.selected?.takeIf { !it.done && screen == "detail" }
                    ?: tasks.firstOrNull { !it.done }
                if (t != null) {
                    toggleDone(t)
                    ui.toast(ui.tr("Tarea completada", "Task completed"))
                    show(screen)
                } else {
                    ui.toast(ui.tr("No hay tareas pendientes", "No pending tasks"))
                }
            }
            .setNegativeButton(ui.tr("No", "No"), null)
            .setOnDismissListener { shakeDialogOpen = false }
            .show()
    }

    // ---------- DataStore ----------
    private val ds get() = applicationContext.appDataStore

    private suspend fun saveSession(u: User) {
        ds.edit {
            it[K.LOGGED_IN] = true
            it[K.USER_ID] = u.id
            it[K.USER_USERNAME] = u.username
            it[K.USER_NAME] = u.name
            it[K.USER_EMAIL] = u.email
        }
    }

    private suspend fun clearSession() {
        ds.edit {
            it.remove(K.LOGGED_IN); it.remove(K.USER_ID); it.remove(K.USER_USERNAME)
            it.remove(K.USER_NAME); it.remove(K.USER_EMAIL)
        }
    }

    private suspend fun saveDark(v: Boolean) { ds.edit { it[K.DARK] = v } }
    private suspend fun saveNotif(v: Boolean) { ds.edit { it[K.NOTIF] = v } }
    private suspend fun saveLang(v: String) { ds.edit { it[K.LANG] = v } }
    private suspend fun resetSavedSettings() {
        ds.edit { it.remove(K.DARK); it.remove(K.NOTIF); it.remove(K.LANG) }
    }

    // ---------- Ciclo de vida ----------
    private fun applyPalette() {
        ui.setColors(state.dark)
        window.statusBarColor = ui.bg
        window.navigationBarColor = ui.bg
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !state.dark
            isAppearanceLightNavigationBars = !state.dark
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        applyPalette()
        val returnTo = savedInstanceState?.getString("screen")

        lifecycleScope.launch {
            val p = ds.data.first()
            state.dark = p[K.DARK] ?: DEFAULT_DARK
            state.notif = p[K.NOTIF] ?: DEFAULT_NOTIF
            ui.lang = p[K.LANG] ?: DEFAULT_LANG
            applyPalette()
            if (!AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith(ui.lang)) {
                // Aplica el idioma guardado; la activity se recrea y vuelve a entrar por aquí
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(ui.lang))
                return@launch
            }

            val id = p[K.USER_ID]
            if (p[K.LOGGED_IN] == true && id != null) {
                user = User(id, p[K.USER_USERNAME] ?: "", p[K.USER_NAME] ?: "", p[K.USER_EMAIL] ?: "")
                reload()
                val back = returnTo?.takeIf { it in listOf("home", "tasks", "calendar", "categories", "profile", "settings") }
                show(back ?: "home")
                if (back == null) notifyPending()
            } else show("login")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("screen", screen)
    }

    // ---------- Navegación ----------
    override fun show(screen: String) {
        if (user == null && screen != "login" && screen != "register") {
            this.screen = "login"; LoginScreen(this).show(); return
        }
        this.screen = screen
        when (screen) {
            "login" -> LoginScreen(this).show()
            "register" -> RegisterScreen(this).show()
            "home" -> HomeScreen(this).show()
            "tasks" -> TasksScreen(this).show()
            "add" -> TaskFormScreen(this).show()
            "detail" -> TaskDetailScreen(this).show()
            "categories" -> CategoriesScreen(this).show()
            "calendar" -> CalendarScreen(this).show()
            "profile" -> ProfileScreen(this).show()
            "settings" -> SettingsScreen(this).show()
        }
    }

    override fun shell(title: String, back: Boolean, nav: Boolean, b: LinearLayout, backTo: String) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ui.bg)
        }
        if (back) {
            val bar = ui.row().apply {
                setPadding(ui.d(18), ui.d(8), ui.d(18), ui.d(6))
                addView(ui.txt("‹", 34f).apply { setOnClickListener { show(backTo) } }, LinearLayout.LayoutParams(ui.d(45), ui.d(46)))
                addView(ui.txt(title, 18f, ui.white, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, ui.d(46), 1f))
                addView(View(this@MainActivity), LinearLayout.LayoutParams(ui.d(45), 1))
            }
            root.addView(bar)
        }
        val sc = ScrollView(this)
        sc.addView(b)
        root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f))
        if (nav) root.addView(navbar())
        setContentView(root)
    }

    private fun navbar(): View {
        val r = ui.row().apply {
            setPadding(ui.d(5), ui.d(6), ui.d(5), ui.d(5))
            setBackgroundColor(ui.navBg)
        }
        val icons = mapOf("home" to "⌂", "tasks" to "☑", "calendar" to "▦", "profile" to "♙")
        listOf(
            ui.tr("Inicio", "Home") to "home",
            ui.tr("Tareas", "Tasks") to "tasks",
            ui.tr("Calendario", "Calendar") to "calendar",
            ui.tr("Perfil", "Profile") to "profile"
        ).forEach { (n, s) ->
            val active = s == screen
            val v = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(ui.txt(icons[s]!!, 22f, if (active) ui.red else ui.muted).apply { gravity = Gravity.CENTER })
                addView(ui.txt(n, 11f, if (active) ui.red else ui.muted).apply { gravity = Gravity.CENTER })
                setOnClickListener {
                    if (s == "calendar") {
                        state.selDay = Dates.today()
                        state.month = state.now.get(Calendar.MONTH)
                        state.year = state.now.get(Calendar.YEAR)
                    }
                    show(s)
                }
            }
            r.addView(v, LinearLayout.LayoutParams(0, ui.d(55), 1f))
        }
        return r
    }

    // ---------- Sesión y datos ----------
    override fun reload() {
        tasks = user?.let { db.tasks(it.id) } ?: mutableListOf()
    }

    override fun onLoggedIn(u: User) {
        user = u
        persistSession(u)
        reload()
        state.filter = "Todas"
        show("home")
        notifyPending()
    }

    override fun persistSession(u: User) {
        lifecycleScope.launch { saveSession(u) }
    }

    override fun logout() {
        lifecycleScope.launch { clearSession() }   // borra solo la sesión; los ajustes se conservan
        user = null
        tasks = mutableListOf()
        state.selected = null
        show("login")
    }

    override fun toggleDone(t: Task) {
        t.done = !t.done
        db.updateTask(t)
        reload()
        state.selected = tasks.firstOrNull { it.id == t.id }
    }

    // ---------- Ajustes ----------
    override fun setDark(v: Boolean) {
        state.dark = v
        lifecycleScope.launch { saveDark(v) }
        applyPalette()
        show("settings")
    }

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        ui.toast(
            if (granted) ui.tr("Notificaciones activadas", "Notifications enabled")
            else ui.tr("Activa el permiso de notificaciones en los ajustes del sistema", "Allow notifications in the system settings")
        )
    }

    override fun setNotifications(on: Boolean) {
        state.notif = on
        lifecycleScope.launch { saveNotif(on) }
        if (on && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ui.toast(if (on) ui.tr("Notificaciones activadas", "Notifications enabled") else ui.tr("Notificaciones desactivadas", "Notifications disabled"))
        }
    }

    override fun setLanguage(code: String) {
        ui.lang = code
        // Primero se guarda y después se aplica: aplicar el idioma recrea la activity.
        lifecycleScope.launch {
            saveLang(code)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
    // =====================================================================
    // CALENDARIO
    // =====================================================================
    private fun calendar() {
        val b = body()
        val today = Dates.today()

        // Encabezado con navegación de mes
        val nav = row()
        nav.addView(txt("‹", 27f).apply {
            setPadding(d(12), 0, d(12), 0)
            setOnClickListener { month--; if (month < 0) { month = 11; year-- }; show("calendar") }
        })
        nav.addView(txt("${Dates.months[month]} $year", 17f, white, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, d(42), 1f))
        nav.addView(txt("›", 27f).apply {
            setPadding(d(12), 0, d(12), 0)
            setOnClickListener { month++; if (month > 11) { month = 0; year++ }; show("calendar") }
        })
        b.addView(nav)
//Proceso

        val first = Calendar.getInstance().apply { clear(); set(year, month, 1) }
        val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // semana inicia en lunes
        val grid = GridLayout(this).apply { columnCount = 7 }
        listOf("L", "M", "M", "J", "V", "S", "D").forEach {
            grid.addView(txt(it, 12f, muted).apply { gravity = Gravity.CENTER }, GridLayout.LayoutParams().apply { width = d(47); height = d(34) })
        }
        repeat(offset) {
            grid.addView(txt("", 12f), GridLayout.LayoutParams().apply { width = d(47); height = d(46) })
        }
        show("settings")
    }

    override fun resetSettings() {
        state.dark = DEFAULT_DARK
        state.notif = DEFAULT_NOTIF
        ui.lang = DEFAULT_LANG
        applyPalette()
        ui.toast(ui.tr("Configuración restablecida", "Settings reset"))
        show("settings")
        lifecycleScope.launch {
            resetSavedSettings()
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(DEFAULT_LANG))
        }
    }
//Registro de perfil

    // ---------- Notificaciones ----------
    private fun notifyPending() {
        if (!state.notif) return
        val today = Dates.today()
        val pending = tasks.count { !it.done && it.date <= today }
        if (pending <= 0) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("tasks_channel", ui.tr("Tareas", "Tasks"), NotificationManager.IMPORTANCE_DEFAULT))
        nm.notify(
            1,
            NotificationCompat.Builder(this, "tasks_channel")
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("TO DO List")
                .setContentText(ui.tr("Tienes $pending tarea(s) pendiente(s) para hoy", "You have $pending pending task(s) for today"))
                .setContentIntent(PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build()
        )
    }
}

        b.addView(btn("✎   Editar perfil", {
            val nameF = field("Nombre completo", u.name, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
            val mailF = field("Correo electrónico", u.email, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            dialogForm("Editar perfil", listOf(nameF, mailF), "Guardar") {
                val n = nameF.text.toString().trim()
                val m = mailF.text.toString().trim()
                when {
                    n.isEmpty() -> { toast("Escribe tu nombre"); false }
                    !Patterns.EMAIL_ADDRESS.matcher(m).matches() -> { toast("Correo no válido"); false }
                    else -> {
                        db.updateProfile(u.id, n, m)
                        u.name = n; u.email = m
                        toast("Perfil actualizado")
                        show("profile")
                        true
                    }
                }
            }
        }))

        b.addView(switchRow("♧   Notificaciones", prefs.getBoolean("notif", true)) { v ->
            prefs.edit().putBoolean("notif", v).apply()
            toast(if (v) "Notificaciones activadas" else "Notificaciones desactivadas")
        })
        b.addView(switchRow("☾   Tema oscuro", dark) { v ->
            dark = v
            prefs.edit().putBoolean("dark", v).apply()
            applyPalette()
            show("profile")
        })

        b.addView(btn("♙   Cambiar contraseña", {
            val cur = field("Contraseña actual", type = passType)
            val nw = field("Nueva contraseña (mínimo 4 caracteres)", type = passType)
            val cf = field("Confirmar nueva contraseña", type = passType)
            dialogForm("Cambiar contraseña", listOf(cur, nw, cf), "Cambiar") {
                val n = nw.text.toString()
                when {
                    cur.text.isEmpty() -> { toast("Escribe tu contraseña actual"); false }
                    n.length < 4 -> { toast("La nueva contraseña debe tener al menos 4 caracteres"); false }
                    n != cf.text.toString() -> { toast("Las contraseñas no coinciden"); false }
                    !db.changePassword(u.id, cur.text.toString(), n) -> { toast("La contraseña actual es incorrecta"); false }
                    else -> { toast("Contraseña actualizada"); true }
                }
            }
        }))

        b.addView(btn("ⓘ   Ayuda", {
            AlertDialog.Builder(this)
                .setTitle("Ayuda")
                .setMessage(
                    "• Toca ＋ para agregar una tarea.\n" +
                        "• Toca una tarea para ver su detalle, editarla, completarla o eliminarla.\n" +
                        "• En Calendario, toca un día para ver sus tareas; el punto rojo indica tareas pendientes y el verde, completadas.\n" +
                        "• Desde Perfil puedes editar tus datos, cambiar la contraseña y el tema."
                )
                .setPositiveButton("Entendido", null)
                .show()
        }))
//cerrado de sesion

        b.addView(btn("⇥   Cerrar sesión", {
            user = null; tasks = mutableListOf(); selected = null
            show("login")
        }, card, red))
        shell("", false, true, b)
    }
}
//Fin


// Nota: esta actividad concentra el flujo principal de la lista.

// Nota: los estados de pantalla se mantienen dentro de la actividad.

// Nota: los componentes visuales usan la paleta definida arriba.

// Nota: las fechas seleccionadas se muestran desde el calendario.

// Nota: mantener los textos visibles en español para la interfaz.

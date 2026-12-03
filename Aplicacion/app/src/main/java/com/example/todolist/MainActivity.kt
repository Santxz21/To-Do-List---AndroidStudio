package com.example.todolist

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Patterns
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import api.NuevoUsuarioRequest
import api.RetrofitClient
import kotlin.math.sqrt


// ---------- DataStore (sesión + ajustes) ----------
// Un solo DataStore con dos grupos de claves. Cerrar sesión borra solo las de sesión;
// restablecer borra solo las de ajustes.




private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "todolist_app_data")

private object K {
    // Sesión
    val LOGGED_IN = booleanPreferencesKey("logged_in")
    val USER_ID = longPreferencesKey("user_id")
    val USER_USERNAME = stringPreferencesKey("user_username")
    val USER_NAME = stringPreferencesKey("user_name")
    val USER_EMAIL = stringPreferencesKey("user_email")
    // Ajustes
    val DARK = booleanPreferencesKey("dark_theme")
    val NOTIF = booleanPreferencesKey("notifications")
    val LANG = stringPreferencesKey("language")
}



class MainActivity : androidx.appcompat.app.AppCompatActivity(), SensorEventListener {


    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var lastShakeTime = 0L
    private val ShakeThreshold = 25f


    override fun onSensorChanged(event: SensorEvent?) {
        event?.let {
            val x = it.values[0]
            val y = it.values[1]
            val z = it.values[2]

            val acceleration = sqrt(
                x * x + y * y + z * z
            )
            val currentTime = System.currentTimeMillis()

            if (
                acceleration > ShakeThreshold &&
                currentTime - lastShakeTime > 1000
            ) {
                lastShakeTime = currentTime
                showShakeConfirmation()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    }

    private fun showShakeConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Movimiento detectado!")
            .setMessage("¿Quieres completar la tarea?")
            .setPositiveButton("Sí") { _, _ ->}
            .setNegativeButton("No", null)
            .show()
}

    // ---------- Paleta (cambia con el tema claro/oscuro) ----------
    private var bg = Color.rgb(10, 16, 34)
    private var card = Color.rgb(28, 37, 67)
    private var edge = Color.rgb(48, 59, 99)
    private var white = Color.rgb(245, 246, 252)
    private var muted = Color.rgb(158, 169, 197)
    private var navBg = Color.rgb(16, 23, 47)
    private val purple = Color.rgb(99, 96, 242)
    private val red = Color.rgb(239, 63, 75)
    private val green = Color.rgb(33, 190, 112)

    private val cats = listOf("Escuela", "Trabajo", "Personal", "Compras")

    // ---------- Datos y estado ----------
    private val db by lazy { TodoDb(this) }
    private val DEFAULT_DARK = true
    private val DEFAULT_NOTIF = true
    private val DEFAULT_LANG = "es"
    private var notif = DEFAULT_NOTIF
    private var lang = DEFAULT_LANG

    // ---------- Acceso a DataStore ----------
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
    private var user: User? = null
    private var tasks: MutableList<Task> = mutableListOf()

    private var screen = "login"
    private var selected: Task? = null
    private var editing = false
    private var filter = "Todas"
    private var dark = true

    private val now = Calendar.getInstance()
    private var month = now.get(Calendar.MONTH)
    private var year = now.get(Calendar.YEAR)
    private var selDay = Dates.today()   // Este es el día elegido en el calendario
    private var presetDate = Dates.today() // Esta es la fecha al crear tarea

    private fun d(x: Int) = (x * resources.displayMetrics.density).toInt()

    // ---------- Idioma ----------
    private fun tr(es: String, en: String) = if (lang == "en") en else es

    /** Etiqueta visible de los valores que se guardan siempre en español (filtros, prioridad, categoría). */
    private fun lbl(v: String): String = if (lang != "en") v else when (v) {
        "Todas" -> "All"
        "Pendientes" -> "Pending"
        "En proceso" -> "In progress"
        "Completadas" -> "Completed"
        "Alta" -> "High"
        "Media" -> "Medium"
        "Baja" -> "Low"
        "Escuela" -> "School"
        "Trabajo" -> "Work"
        "Compras" -> "Shopping"
        else -> v
    }

    private fun shape(c: Int, r: Int = 14, stroke: Int = 0) = GradientDrawable().apply {
        setColor(c)
        cornerRadius = d(r).toFloat()
        if (stroke != 0) setStroke(d(1), stroke)
    }

    private fun txt(s: String, z: Float = 15f, c: Int = white, b: Boolean = false) = TextView(this).apply {
        text = s
        textSize = z
        setTextColor(c)
        if (b) setTypeface(null, Typeface.BOLD)
    }

    private fun body(p: Int = 20) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(d(p), d(8), d(p), d(14))
        setBackgroundColor(bg)
    }

    private fun row() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun gap(v: LinearLayout, n: Int = 10) {
        v.addView(View(this), LinearLayout.LayoutParams(1, d(n)))
    }

    private fun btn(s: String, on: () -> Unit, color: Int = card, fg: Int? = null, h: Int = 50): TextView {
        val textColor = fg ?: if (color == card) white else Color.WHITE
        return txt(s, 15f, textColor, true).apply {
            gravity = Gravity.CENTER
            background = shape(color, 14, if (color == card) edge else 0)
            setOnClickListener { on() }
            layoutParams = LinearLayout.LayoutParams(-1, d(h)).apply { bottomMargin = d(9) }
        }
    }

    private fun field(h: String, v: String = "", type: Int = InputType.TYPE_CLASS_TEXT) = EditText(this).apply {
        hint = h
        setText(v)
        setHintTextColor(muted)
        setTextColor(white)
        textSize = 15f
        inputType = type
        background = shape(card, 14, edge)
        setPadding(d(15), d(8), d(15), d(8))
        minHeight = d(50)
    }

    private val passType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun dialogForm(title: String, fields: List<EditText>, okText: String, onOk: () -> Boolean) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(20), d(10), d(20), 0)
        }
        fields.forEach { box.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(8) }) }
        val dlg = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton(okText, null)
            .setNegativeButton(tr("Cancelar", "Cancel"), null)
            .create()
        // Se sobreescribe el click para que el diálogo no se cierre si hay errores de validación
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { if (onOk()) dlg.dismiss() }
        }
        dlg.show()
    }

    // ---------- Tema ----------
    private fun applyPalette() {
        if (dark) {
            bg = Color.rgb(10, 16, 34); card = Color.rgb(28, 37, 67); edge = Color.rgb(48, 59, 99)
            white = Color.rgb(245, 246, 252); muted = Color.rgb(158, 169, 197); navBg = Color.rgb(16, 23, 47)
        } else {
            bg = Color.rgb(243, 245, 252); card = Color.WHITE; edge = Color.rgb(214, 220, 238)
            white = Color.rgb(20, 26, 48); muted = Color.rgb(100, 110, 140); navBg = Color.WHITE
        }
        window.statusBarColor = bg
        window.navigationBarColor = bg
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, true)
        applyPalette()
        // Pantalla en la que estaba antes de que la activity se recreara (p. ej. al cambiar el idioma)
        val returnTo = savedInstanceState?.getString("screen")
        // Se cargan ajustes y sesión guardados en DataStore antes de mostrar la primera pantalla
        lifecycleScope.launch {
            val p = ds.data.first()
            dark = p[K.DARK] ?: DEFAULT_DARK
            notif = p[K.NOTIF] ?: DEFAULT_NOTIF
            lang = p[K.LANG] ?: DEFAULT_LANG
            applyPalette()
            if (!AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith(lang)) {
                // Aplica el idioma guardado; la activity se recrea y vuelve a entrar por aquí
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                return@launch
            }

            val id = p[K.USER_ID]
            if (p[K.LOGGED_IN] == true && id != null) {
                // Sesión conservada: se restaura el usuario sin pedir login
                user = User(id, p[K.USER_USERNAME] ?: "", p[K.USER_NAME] ?: "", p[K.USER_EMAIL] ?: "")
                reload()
                val back = returnTo?.takeIf { it in listOf("home", "tasks", "calendar", "categories", "profile", "settings") }
                show(back ?: "home")
                if (back == null) notifyPending()
            } else show("login")
        }

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("screen", screen)
    }

    /** Avisa de las tareas pendientes. Solo si las notificaciones están activadas y el permiso concedido. */
    private fun notifyPending() {
        if (!notif) return
        val today = Dates.today()
        val pending = tasks.count { !it.done && it.date <= today }
        if (pending <= 0) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("tasks_channel", tr("Tareas", "Tasks"), NotificationManager.IMPORTANCE_DEFAULT))
        nm.notify(
            1,
            NotificationCompat.Builder(this, "tasks_channel")
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("TO DO List")
                .setContentText(tr("Tienes $pending tarea(s) pendiente(s) para hoy", "You have $pending pending task(s) for today"))
                .setContentIntent(PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build()
        )
    }

    private fun reload() {
        tasks = user?.let { db.tasks(it.id) } ?: mutableListOf()
    }

    private fun show(s: String) {
        if (user == null && s != "login" && s != "register") {
            screen = "login"; login(); return
        }
        screen = s
        when (s) {
            "login" -> login()
            "register" -> register()
            "home" -> home()
            "tasks" -> taskList()
            "add" -> form()
            "detail" -> detail()
            "categories" -> categories()
            "calendar" -> calendar()
            "profile" -> profile()
            "settings" -> settingsScreen()
        }
    }

    private fun shell(title: String, back: Boolean = true, nav: Boolean = true, b: LinearLayout, backTo: String = "tasks") {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        if (back) {
            val bar = row().apply {
                setPadding(d(18), d(8), d(18), d(6))
                addView(txt("‹", 34f).apply { setOnClickListener { show(backTo) } }, LinearLayout.LayoutParams(d(45), d(46)))
                addView(txt(title, 18f, white, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, d(46), 1f))
                addView(View(this@MainActivity), LinearLayout.LayoutParams(d(45), 1))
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
        val r = row().apply {
            setPadding(d(5), d(6), d(5), d(5))
            setBackgroundColor(navBg)
        }
        val icons = mapOf("home" to "⌂", "tasks" to "☑", "calendar" to "▦", "profile" to "♙")
        listOf(tr("Inicio", "Home") to "home", tr("Tareas", "Tasks") to "tasks", tr("Calendario", "Calendar") to "calendar", tr("Perfil", "Profile") to "profile").forEach { (n, s) ->
            val active = s == screen
            val v = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(txt(icons[s]!!, 22f, if (active) red else muted).apply { gravity = Gravity.CENTER })
                addView(txt(n, 11f, if (active) red else muted).apply { gravity = Gravity.CENTER })
                setOnClickListener {
                    if (s == "calendar") { selDay = Dates.today(); month = now.get(Calendar.MONTH); year = now.get(Calendar.YEAR) }
                    show(s)
                }
            }
            r.addView(v, LinearLayout.LayoutParams(0, d(55), 1f))
        }
        return r
    }

    // Iniciar sesion y Registro
    private fun login() {
        val b = body(28)
        gap(b, 70)
        b.addView(txt("☑  TO DO List", 32f, white, true))
        gap(b, 7)
        b.addView(txt(tr("Organiza tu vida,\nuna tarea a la vez.", "Organize your life,\none task at a time."), 15f, muted))
        gap(b, 48)
        val userF = field(tr("Usuario o correo electrónico", "Username or email"))
        val passF = field(tr("Contraseña", "Password"), type = passType)
        b.addView(userF)
        gap(b, 8)
        b.addView(passF)
        gap(b, 10)
        b.addView(btn(tr("Iniciar sesión", "Sign in"), {
            // Sin trim ni cambios de mayúsculas: debe coincidir exactamente
            val u = db.login(userF.text.toString(), passF.text.toString())
            if (u == null) {
                toast(tr("Usuario o contraseña incorrectos", "Wrong username or password"))
                passF.setText("")
            } else {
                user = u
                lifecycleScope.launch { saveSession(u) }
                reload()
                filter = "Todas"
                show("home")
                notifyPending()
            }
        }, purple))
        b.addView(txt(tr("¿No tienes cuenta? Regístrate", "Don't have an account? Sign up"), 13f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, d(8), 0, d(8))
            setOnClickListener { show("register") }
        })
        shell("", false, false, b)
    }

    private fun register() {
        val b = body(28)
        b.addView(txt("‹", 32f).apply { setOnClickListener { show("login") } })
        gap(b, 20)
        b.addView(txt("☑ TO DO List", 23f, white, true))
        gap(b, 22)
        b.addView(txt(tr("Crear cuenta", "Create account"), 27f, white, true))
        b.addView(txt(tr("Regístrate para organizar tu vida, una tarea a la vez.", "Sign up to organize your life, one task at a time."), 14f, muted))
        gap(b, 24)

        val nameF = field(tr("Nombre completo", "Full name"), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val emailF = field(tr("Correo electrónico", "Email"), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val passF = field(tr("Contraseña (mínimo 8 caracteres)", "Password (at least 8 characters)"), type = passType)
        val confF = field(tr("Confirmar contraseña", "Confirm password"), type = passType)
        listOf(nameF, emailF, passF, confF).forEach { b.addView(it); gap(b, 8) }

        b.addView(btn(tr("Registrarse", "Sign up"), {
            val name = nameF.text.toString().trim()
            val email = emailF.text.toString().trim()
            val password = passF.text.toString()

            when {
                name.isEmpty() -> toast(tr("Escribe tu nombre", "Enter your name"))
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> toast(tr("Correo no válido", "Invalid email"))
                password.length < 8 -> toast(tr("La contraseña debe tener al menos 8 caracteres", "Password must be at least 8 characters"))
                password != confF.text.toString() -> toast(tr("Las contraseñas no coinciden", "Passwords do not match"))
                else -> {
                    // Llamada HTTP al servidor usando Retrofit
                    lifecycleScope.launch {
                        try {
                            val nuevoUsuario = NuevoUsuarioRequest(name = name, email = email, password = password)
                            val response = RetrofitClient.instance.registrarUsuario(nuevoUsuario)

                            if (response.isSuccessful) {
                                // También lo registramos localmente para que tus tareas y sesión sigan funcionando
                                val u = db.register(name, email, password)
                                if (u == null) {
                                    toast(tr("Ese correo ya está registrado localmente", "That email is already registered locally"))
                                } else {
                                    user = u
                                    saveSession(u)
                                    reload()
                                    filter = "Todas"
                                    val msg = response.body()?.mensaje ?: tr("Cuenta creada", "Account created")
                                    toast(msg)
                                    show("home")
                                }
                            } else {
                                val detalle = response.errorBody()?.string()?.take(200) ?: ""
                                toast(tr("Error del servidor: ${response.code()} $detalle", "Server error: ${response.code()} $detalle"))
                            }
                        } catch (e: Exception) {
                            Toast.makeText(
                                this@MainActivity,
                                tr("Error de conexión: ${e.message}", "Connection error: ${e.message}"),
                                Toast.LENGTH_LONG
                            ).show()
                            e.printStackTrace()
                        }
                    }
                }
            }
        }, purple))

        shell("", false, false, b)
    }

    // INICIO y TAREAS
    private fun addButton(top: Int = 0): TextView {
        val lp = LinearLayout.LayoutParams(d(54), d(54))
        lp.gravity = Gravity.RIGHT
        lp.topMargin = d(top)
        return txt("＋", 28f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = shape(purple, 50)
            setOnClickListener { editing = false; presetDate = Dates.today(); show("add") }
            layoutParams = lp
        }
    }

    private fun home() {
        val b = body()
        val u = user!!
        val today = Dates.today()
        b.addView(txt("☑ TO DO List", 20f, purple, true))
        gap(b, 8)
        b.addView(txt(tr("Hola, ${u.name.substringBefore(" ")} 👋", "Hi, ${u.name.substringBefore(" ")} 👋"), 26f, white, true))
        b.addView(txt(tr("Aquí tienes un resumen de tus tareas.", "Here is a summary of your tasks."), 13f, muted))
        gap(b, 16)
        val stats = row()
        listOf(
            "${tasks.count { !it.done }}\n${tr("Pendientes", "Pending")}" to purple,
            "${tasks.count { !it.done && it.date == today }}\n${tr("Para hoy", "For today")}" to Color.rgb(18, 67, 54),
            "${tasks.count { it.done }}\n${tr("Completadas", "Completed")}" to Color.rgb(46, 37, 82)
        ).forEach { (s, c) ->
            stats.addView(
                txt(s, 17f, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = shape(c, 17, edge)
                    setPadding(d(12), d(10), 0, d(10))
                },
                LinearLayout.LayoutParams(0, d(82), 1f).apply { rightMargin = d(5) }
            )
        }
        b.addView(stats)
        gap(b, 14)
        val hdr = row()
        hdr.addView(txt(tr("Tareas de hoy", "Today's tasks"), 17f, white, true), LinearLayout.LayoutParams(0, d(32), 1f))
        hdr.addView(txt(tr("Ver todas ›", "See all ›"), 13f, muted).apply { setOnClickListener { show("tasks") } })
        b.addView(hdr)
        val todays = tasks.filter { !it.done && it.date <= today }.take(3)
        if (todays.isEmpty()) b.addView(txt(tr("No tienes tareas pendientes para hoy 🎉", "You have no pending tasks for today 🎉"), 13f, muted).apply { setPadding(0, d(8), 0, d(8)) })
        todays.forEach { taskCard(b, it) }
        b.addView(addButton(15))
        shell("", false, true, b)
    }

    private fun taskCard(p: LinearLayout, t: Task) {
        val r = row().apply {
            background = shape(card, 15, edge)
            setPadding(d(12), d(10), d(10), d(10))
            setOnClickListener { selected = t; show("detail") }
        }
        r.addView(txt(if (t.done) "✓" else "◯", 22f, if (t.done) green else muted), LinearLayout.LayoutParams(d(32), -2))
        val whenTxt = Dates.pretty(t.date) + if (t.time.isNotBlank()) " · ${Dates.time(t.time)}" else ""
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(txt(t.title, 15f))
            addView(txt(if (t.done) "${lbl(t.category)} · ${lbl(t.priority)}" else "${lbl(t.priority)}  ◷ $whenTxt", 12f, muted))
        }
        r.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(txt("›", 22f, muted))
        p.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(9) })
    }

    private fun taskList() {
        val b = body()
        b.addView(txt(tr("Mis tareas", "My tasks"), 26f, white, true))
        gap(b, 9)
        val search = field(tr("⌕  Buscar tareas...", "⌕  Search tasks..."))
        b.addView(search)
        gap(b, 8)
        val filters = row()
        listOf("Todas", "Pendientes", "En proceso", "Completadas").forEach { f ->
            filters.addView(
                txt(lbl(f), 11f, if (filter == f) Color.WHITE else white).apply {
                    gravity = Gravity.CENTER
                    background = shape(if (filter == f) purple else card, 28, edge)
                    setOnClickListener { filter = f; show("tasks") }
                },
                LinearLayout.LayoutParams(0, d(38), 1f).apply { rightMargin = d(3) }
            )
        }
        b.addView(filters)
        b.addView(txt(tr("Ver categorías  ›", "See categories  ›"), 13f, purple).apply {
            setPadding(0, d(10), 0, d(5))
            setOnClickListener { show("categories") }
        })
        if (filter in cats) b.addView(txt(tr("Categoría: ", "Category: ") + lbl(filter), 12f, muted))
        gap(b, 6)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val today = Dates.today()
        fun fill(q: String = "") {
            list.removeAllViews()
            val res = tasks.filter {
                it.title.contains(q, true) && when (filter) {
                    "Completadas" -> it.done
                    "Pendientes" -> !it.done
                    "En proceso" -> !it.done && it.date == today
                    "Todas" -> true
                    else -> it.category == filter
                }
            }
            if (res.isEmpty()) list.addView(txt(tr("No hay tareas para mostrar", "No tasks to show"), 13f, muted).apply { setPadding(0, d(10), 0, d(10)) })
            res.forEach { taskCard(list, it) }
        }
        fill()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, before: Int, count: Int) { fill(s.toString()) }
            override fun afterTextChanged(e: Editable?) {}
        })
        b.addView(list)
        b.addView(addButton())
        shell("", false, true, b)
    }

    private fun detail() {
        val t = selected ?: tasks.firstOrNull() ?: run { show("tasks"); return }
        val b = body()
        val whenTxt = Dates.long(t.date) + if (t.time.isNotBlank()) ", ${Dates.time(t.time)}" else ""
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(card, 16, edge)
            setPadding(d(18), d(18), d(18), d(18))
            addView(txt(t.title, 18f, white, true))
            addView(txt(lbl(t.priority), 13f, red))
            gap(this, 14)
            addView(txt(
                tr("▦  Fecha y hora", "▦  Date and time") + "\n     $whenTxt\n\n" +
                        tr("▣  Categoría", "▣  Category") + "\n     ${lbl(t.category)}\n\n" +
                        tr("▤  Descripción", "▤  Description") + "\n     ${t.description.ifBlank { tr("Sin descripción", "No description") }}",
                15f
            ))
        }
        b.addView(box)
        gap(b, 12)
        b.addView(btn(if (t.done) tr("Marcar como pendiente", "Mark as pending") else tr("Marcar como completada", "Mark as completed"), {
            t.done = !t.done
            db.updateTask(t)
            reload(); selected = tasks.firstOrNull { it.id == t.id }
            show("detail")
        }, purple))
        b.addView(btn(tr("✎  Editar", "✎  Edit"), { editing = true; show("add") }))
        b.addView(btn(tr("▢  Eliminar", "▢  Delete"), {
            AlertDialog.Builder(this)
                .setTitle(tr("Eliminar tarea", "Delete task"))
                .setMessage(tr("¿Seguro que quieres eliminar \"${t.title}\"?", "Are you sure you want to delete \"${t.title}\"?"))
                .setPositiveButton(tr("Eliminar", "Delete")) { _, _ ->
                    db.deleteTask(t.id); reload(); selected = null; show("tasks")
                }
                .setNegativeButton(tr("Cancelar", "Cancel"), null)
                .show()
        }, card, red))
        shell(tr("Detalle de tarea", "Task details"), true, false, b)
    }

    private fun form() {
        val old = if (editing) selected else null
        val b = body()
        var date = old?.date ?: presetDate
        var time = old?.time ?: "19:00"
        var prio = old?.priority ?: "Alta"

        gap(b, 4)
        b.addView(txt(tr("Título *", "Title *"), 13f, muted))
        val title = field(tr("Título *", "Title *"), old?.title ?: "")
        b.addView(title)
        gap(b, 8)
        b.addView(txt(tr("Descripción", "Description"), 13f, muted))
        val desc = field(tr("Descripción", "Description"), old?.description ?: "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        desc.minHeight = d(85)
        desc.gravity = Gravity.TOP
        b.addView(desc)
        gap(b, 10)
        b.addView(txt(tr("Fecha y hora", "Date and time"), 13f, muted))
        val dates = row()
        val dateBtn = btn("▦  ${Dates.pretty(date)}", {}, card, null, 46)
        val timeBtn = btn("◷  ${Dates.time(time)}", {}, card, null, 46)
        dateBtn.setOnClickListener {
            val p = date.split("-")
            DatePickerDialog(this, { _, y, m, day ->
                date = Dates.iso(y, m, day)
                dateBtn.text = "▦  ${Dates.pretty(date)}"
            }, p[0].toInt(), p[1].toInt() - 1, p[2].toInt()).show()
        }
        timeBtn.setOnClickListener {
            val p = time.split(":")
            TimePickerDialog(this, { _, h, m ->
                time = String.format("%02d:%02d", h, m)
                timeBtn.text = "◷  ${Dates.time(time)}"
            }, p[0].toInt(), p[1].toInt(), false).show()
        }
        dates.addView(dateBtn, LinearLayout.LayoutParams(0, d(46), 1f).apply { rightMargin = d(6) })
        dates.addView(timeBtn, LinearLayout.LayoutParams(0, d(46), 1f))
        b.addView(dates)
        gap(b, 8)
        b.addView(txt(tr("Prioridad", "Priority"), 13f, muted))
        val ps = row()
        val prios = listOf("Alta", "Media", "Baja")
        fun paint() {
            prios.forEachIndexed { i, x ->
                val tv = ps.getChildAt(i) as TextView
                tv.background = shape(if (x == prio) red else card, 30, edge)
                tv.setTextColor(if (x == prio) Color.WHITE else white)
            }
        }
        prios.forEach { p ->
            ps.addView(
                txt(lbl(p), 14f, white, true).apply {
                    gravity = Gravity.CENTER
                    setOnClickListener { prio = p; paint() }
                },
                LinearLayout.LayoutParams(0, d(44), 1f).apply { rightMargin = d(5) }
            )
        }
        paint()
        b.addView(ps)
        gap(b, 10)
        b.addView(txt(tr("Categoría", "Category"), 13f, muted))
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, cats.map { lbl(it) })
        sp.setSelection(cats.indexOf(old?.category ?: "Personal").coerceAtLeast(0))
        b.addView(sp)
        gap(b, 18)
        b.addView(btn(tr("Guardar tarea", "Save task"), {
            val tt = title.text.toString().trim()
            if (tt.isEmpty()) {
                toast(tr("El título es obligatorio", "The title is required"))
            } else {
                val cat = cats[sp.selectedItemPosition.coerceIn(0, cats.lastIndex)]
                if (old != null) {
                    old.title = tt; old.description = desc.text.toString().trim()
                    old.date = date; old.time = time; old.priority = prio; old.category = cat
                    db.updateTask(old)
                    reload(); selected = tasks.firstOrNull { it.id == old.id }
                    show("detail")
                } else {
                    db.insertTask(user!!.id, Task(0, tt, desc.text.toString().trim(), date, time, prio, cat))
                    reload()
                    // Si venía del calendario, regresar a ese día
                    if (screen == "add" && presetDate != Dates.today()) {
                        selDay = date
                        val p = date.split("-"); year = p[0].toInt(); month = p[1].toInt() - 1
                        show("calendar")
                    } else show("tasks")
                }
            }
        }, purple))
        shell(if (old == null) tr("Agregar tarea", "Add task") else tr("Editar tarea", "Edit task"), true, false, b)
    }

    private fun categories() {
        val b = body()
        val colors = listOf(card, Color.rgb(45, 99, 215), Color.rgb(199, 110, 8), Color.rgb(123, 52, 226), Color.rgb(19, 160, 75))
        val icons = listOf("▦", "▣", "♙", "♧", "🛒")
        val items = listOf("Todas" to tasks.size) + cats.map { c -> c to tasks.count { it.category == c } }
        items.forEachIndexed { i, p ->
            val fg = if (i == 0) white else Color.WHITE
            val r = row().apply {
                background = shape(colors[i], 15, if (i == 0) edge else 0)
                setPadding(d(15), d(13), d(15), d(13))
                addView(txt(icons[i], 20f, fg))
                addView(txt(lbl(p.first), 16f, fg, true), LinearLayout.LayoutParams(0, d(32), 1f).apply { leftMargin = d(12) })
                addView(txt("${p.second}", 15f, fg))
                setOnClickListener { filter = if (i == 0) "Todas" else p.first; show("tasks") }
            }
            b.addView(r, LinearLayout.LayoutParams(-1, d(62)).apply { bottomMargin = d(10) })
        }
        shell(tr("Categorías", "Categories"), true, true, b)
    }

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

        val first = Calendar.getInstance().apply { clear(); set(year, month, 1) }
        val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // semana inicia en lunes
        val grid = GridLayout(this).apply { columnCount = 7 }
        (if (lang == "en") listOf("M", "T", "W", "T", "F", "S", "S") else listOf("L", "M", "M", "J", "V", "S", "D")).forEach {
            grid.addView(txt(it, 12f, muted).apply { gravity = Gravity.CENTER }, GridLayout.LayoutParams().apply { width = d(47); height = d(34) })
        }
        repeat(offset) {
            grid.addView(txt("", 12f), GridLayout.LayoutParams().apply { width = d(47); height = d(46) })
        }
        for (day in 1..first.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            val iso = Dates.iso(year, month, day)
            val dayTasks = tasks.filter { it.date == iso }
            val isSel = iso == selDay
            val dot = when {
                dayTasks.isEmpty() -> ""
                else -> "●"
            }
            val dotColor = when {
                isSel -> Color.WHITE
                dayTasks.any { !it.done } -> red
                else -> green
            }
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                if (isSel) background = shape(purple, 40)
                else if (iso == today) background = shape(Color.TRANSPARENT, 40, purple)
                addView(txt("$day", 14f, if (isSel) Color.WHITE else white).apply { gravity = Gravity.CENTER })
                addView(txt(if (dot.isEmpty()) " " else dot, 7f, dotColor).apply { gravity = Gravity.CENTER })
                setOnClickListener { selDay = iso; show("calendar") }
            }
            grid.addView(cell, GridLayout.LayoutParams().apply { width = d(47); height = d(46) })
        }
        b.addView(grid, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
        b.addView(txt(tr("Ir a hoy", "Go to today"), 13f, purple).apply {
            gravity = Gravity.CENTER
            setPadding(0, d(8), 0, d(8))
            setOnClickListener { selDay = today; month = now.get(Calendar.MONTH); year = now.get(Calendar.YEAR); show("calendar") }
        }, LinearLayout.LayoutParams(-1, -2))

        gap(b, 6)
        b.addView(txt(tr("Tareas del ${Dates.long(selDay)}", "Tasks for ${Dates.long(selDay)}"), 16f, white, true))
        gap(b, 8)
        val dayTasks = tasks.filter { it.date == selDay }
        if (dayTasks.isEmpty()) b.addView(txt(tr("No hay tareas este día", "No tasks this day"), 13f, muted).apply { setPadding(0, d(4), 0, d(12)) })
        dayTasks.forEach { taskCard(b, it) }
        b.addView(btn(tr("＋  Agregar tarea para este día", "＋  Add task for this day"), {
            editing = false
            presetDate = selDay
            show("add")
        }, purple))
        shell("", false, true, b)
    }

    // =====================================================================
    // PERFIL
    // =====================================================================
    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val r = row().apply {
            background = shape(card, 14, edge)
            setPadding(d(15), 0, d(12), 0)
        }
        r.addView(txt(label, 15f, white, true).apply { gravity = Gravity.CENTER_VERTICAL }, LinearLayout.LayoutParams(0, d(50), 1f))
        r.addView(Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, v -> onChange(v) }
        })
        r.layoutParams = LinearLayout.LayoutParams(-1, d(50)).apply { bottomMargin = d(9) }
        return r
    }

    private fun profile() {
        val u = user!!
        val b = body()
        b.addView(txt(tr("Perfil", "Profile"), 27f, white, true))
        gap(b, 15)
        b.addView(
            txt(u.name.trim().take(1).uppercase().ifEmpty { "?" }, 34f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = shape(purple, 50)
            },
            LinearLayout.LayoutParams(d(84), d(84)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        )
        b.addView(txt(u.name, 19f, white, true).apply { gravity = Gravity.CENTER; setPadding(0, d(10), 0, 0) })
        b.addView(txt(u.email, 14f, muted).apply { gravity = Gravity.CENTER })
        b.addView(
            txt(tr("${tasks.count { !it.done }} pendientes · ${tasks.count { it.done }} completadas", "${tasks.count { !it.done }} pending · ${tasks.count { it.done }} completed"), 12f, muted)
                .apply { gravity = Gravity.CENTER; setPadding(0, d(6), 0, d(18)) }
        )

        b.addView(btn("✎   " + tr("Editar perfil", "Edit profile"), {
            val nameF = field(tr("Nombre completo", "Full name"), u.name, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
            val emailF = field(tr("Correo electrónico", "Email"), u.email, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            dialogForm(tr("Editar perfil", "Edit profile"), listOf(nameF, emailF), tr("Guardar", "Save")) {
                val n = nameF.text.toString().trim()
                val m = emailF.text.toString().trim()
                when {
                    n.isEmpty() -> { toast(tr("Escribe tu nombre", "Enter your name")); false }
                    !Patterns.EMAIL_ADDRESS.matcher(m).matches() -> { toast(tr("Correo no válido", "Invalid email")); false }
                    else -> {
                        db.updateProfile(u.id, n, m)
                        u.name = n; u.email = m
                        lifecycleScope.launch { saveSession(u) }
                        toast(tr("Perfil actualizado", "Profile updated"))
                        show("profile")
                        true
                    }
                }
            }
        }))

        b.addView(btn("⚙   " + tr("Configuración", "Settings"), { show("settings") }))

        b.addView(btn("♙   " + tr("Cambiar contraseña", "Change password"), {
            val cur = field(tr("Contraseña actual", "Current password"), type = passType)
            val nw = field(tr("Nueva contraseña (mínimo 4 caracteres)", "New password (at least 4 characters)"), type = passType)
            val cf = field(tr("Confirmar nueva contraseña", "Confirm new password"), type = passType)
            dialogForm(tr("Cambiar contraseña", "Change password"), listOf(cur, nw, cf), tr("Cambiar", "Change")) {
                val n = nw.text.toString()
                when {
                    cur.text.isEmpty() -> { toast(tr("Escribe tu contraseña actual", "Enter your current password")); false }
                    n.length < 4 -> { toast(tr("La nueva contraseña debe tener al menos 4 caracteres", "The new password must be at least 4 characters")); false }
                    n != cf.text.toString() -> { toast(tr("Las contraseñas no coinciden", "Passwords do not match")); false }
                    !db.changePassword(u.id, cur.text.toString(), n) -> { toast(tr("La contraseña actual es incorrecta", "The current password is incorrect")); false }
                    else -> { toast(tr("Contraseña actualizada", "Password updated")); true }
                }
            }
        }))

        b.addView(btn("ⓘ   " + tr("Ayuda", "Help"), {
            AlertDialog.Builder(this)
                .setTitle(tr("Ayuda", "Help"))
                .setMessage(
                    tr(
                        "• Toca ＋ para agregar una tarea.\n" +
                                "• Toca una tarea para ver su detalle, editarla, completarla o eliminarla.\n" +
                                "• En Calendario, toca un día para ver sus tareas; el punto rojo indica tareas pendientes y el verde, completadas.\n" +
                                "• Desde Perfil puedes editar tus datos y cambiar la contraseña; en Configuración, el tema, las notificaciones y el idioma.",
                        "• Tap ＋ to add a task.\n" +
                                "• Tap a task to see its details, edit it, complete it or delete it.\n" +
                                "• In Calendar, tap a day to see its tasks; the red dot means pending tasks and the green one, completed.\n" +
                                "• From Profile you can edit your data and change your password; in Settings, the theme, notifications and language."
                    )
                )
                .setPositiveButton(tr("Entendido", "Got it"), null)
                .show()
        }))

        b.addView(btn("⇥   " + tr("Cerrar sesión", "Sign out"), {
            lifecycleScope.launch { clearSession() }   // borra solo la sesión; los ajustes se conservan
            user = null; tasks = mutableListOf(); selected = null
            show("login")
        }, card, red))
        shell("", false, true, b)
    }

    // =====================================================================
    // CONFIGURACIÓN (tema, notificaciones, idioma y restablecer)
    // Cada cambio se guarda al instante en DataStore.
    // =====================================================================
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        toast(
            if (granted) tr("Notificaciones activadas", "Notifications enabled")
            else tr("Activa el permiso de notificaciones en los ajustes del sistema", "Allow notifications in the system settings")
        )
    }

    private fun setNotifications(on: Boolean) {
        notif = on
        lifecycleScope.launch { saveNotif(on) }
        if (on && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            toast(if (on) tr("Notificaciones activadas", "Notifications enabled") else tr("Notificaciones desactivadas", "Notifications disabled"))
        }
    }

    private fun setLanguage(code: String) {
        lang = code
        // Primero se guarda y después se aplica: aplicar el idioma recrea la activity.
        lifecycleScope.launch {
            saveLang(code)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
        }
        show("settings")
    }

    private fun resetSettings() {
        AlertDialog.Builder(this)
            .setTitle(tr("Restablecer configuración", "Reset settings"))
            .setMessage(
                tr(
                    "Se restaurarán el tema, las notificaciones y el idioma a sus valores predeterminados.",
                    "Theme, notifications and language will be restored to their default values."
                )
            )
            .setPositiveButton(tr("Restablecer", "Reset")) { _, _ ->
                dark = DEFAULT_DARK
                notif = DEFAULT_NOTIF
                lang = DEFAULT_LANG
                applyPalette()
                toast(tr("Configuración restablecida", "Settings reset"))
                show("settings")
                lifecycleScope.launch {
                    resetSavedSettings()
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(DEFAULT_LANG))
                }
            }
            .setNegativeButton(tr("Cancelar", "Cancel"), null)
            .show()
    }

    private fun settingsScreen() {
        val b = body()
        b.addView(txt(tr("Configuración", "Settings"), 27f, white, true))
        gap(b, 4)
        b.addView(txt(tr("Tus cambios se guardan automáticamente.", "Your changes are saved automatically."), 13f, muted))
        gap(b, 16)

        b.addView(switchRow("☾   " + tr("Tema oscuro", "Dark theme"), dark) { v ->
            dark = v
            lifecycleScope.launch { saveDark(v) }
            applyPalette()
            show("settings")
        })
        b.addView(switchRow("♧   " + tr("Notificaciones", "Notifications"), notif) { v -> setNotifications(v) })

        b.addView(txt(tr("Idioma", "Language"), 13f, muted).apply { setPadding(0, d(8), 0, d(6)) })
        val langs = row()
        listOf("es" to "Español", "en" to "English").forEach { (code, name) ->
            val active = lang == code
            langs.addView(
                txt(name, 14f, if (active) Color.WHITE else white, true).apply {
                    gravity = Gravity.CENTER
                    background = shape(if (active) purple else card, 14, edge)
                    setOnClickListener { if (!active) setLanguage(code) }
                },
                LinearLayout.LayoutParams(0, d(46), 1f).apply { rightMargin = d(6) }
            )
        }
        b.addView(langs)

        gap(b, 22)
        b.addView(btn("↺   " + tr("Restablecer configuración", "Reset settings"), { resetSettings() }, card, red))
        shell("", true, false, b, "profile")
    }


}
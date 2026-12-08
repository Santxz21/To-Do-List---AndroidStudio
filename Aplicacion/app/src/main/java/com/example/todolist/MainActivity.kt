package com.example.todolist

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
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class MainActivity : androidx.appcompat.app.AppCompatActivity() {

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
    private val prefs by lazy { getSharedPreferences("todolist_prefs", Context.MODE_PRIVATE) }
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
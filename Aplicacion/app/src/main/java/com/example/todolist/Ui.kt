package com.example.todolist

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class Ui(private val ctx: Context) {
    var lang = "es"

    // Paleta (cambia con el tema claro/oscuro)
    var bg = Color.rgb(10, 16, 34)
    var card = Color.rgb(28, 37, 67)
    var edge = Color.rgb(48, 59, 99)
    var white = Color.rgb(245, 246, 252)
    var muted = Color.rgb(158, 169, 197)
    var navBg = Color.rgb(16, 23, 47)
    val purple = Color.rgb(99, 96, 242)
    val red = Color.rgb(239, 63, 75)
    val green = Color.rgb(33, 190, 112)

    val passType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

    fun setColors(dark: Boolean) {
        if (dark) {
            bg = Color.rgb(10, 16, 34); card = Color.rgb(28, 37, 67); edge = Color.rgb(48, 59, 99)
            white = Color.rgb(245, 246, 252); muted = Color.rgb(158, 169, 197); navBg = Color.rgb(16, 23, 47)
        } else {
            bg = Color.rgb(243, 245, 252); card = Color.WHITE; edge = Color.rgb(214, 220, 238)
            white = Color.rgb(20, 26, 48); muted = Color.rgb(100, 110, 140); navBg = Color.WHITE
        }
    }

    fun d(x: Int) = (x * ctx.resources.displayMetrics.density).toInt()

    // Idioma
    fun tr(es: String, en: String) = if (lang == "en") en else es

    /** Etiqueta visible de valores que se guardan siempre en español. */
    fun lbl(v: String): String = if (lang != "en") v else when (v) {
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

    fun shape(c: Int, r: Int = 14, stroke: Int = 0) = GradientDrawable().apply {
        setColor(c)
        cornerRadius = d(r).toFloat()
        if (stroke != 0) setStroke(d(1), stroke)
    }

    fun txt(s: String, z: Float = 15f, c: Int = white, b: Boolean = false) = TextView(ctx).apply {
        text = s
        textSize = z
        setTextColor(c)
        if (b) setTypeface(null, Typeface.BOLD)
    }

    fun body(p: Int = 20) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(d(p), d(8), d(p), d(14))
        setBackgroundColor(bg)
    }

    fun row() = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun gap(v: LinearLayout, n: Int = 10) {
        v.addView(View(ctx), LinearLayout.LayoutParams(1, d(n)))
    }

    fun btn(s: String, on: () -> Unit, color: Int = card, fg: Int? = null, h: Int = 50): TextView {
        val textColor = fg ?: if (color == card) white else Color.WHITE
        return txt(s, 15f, textColor, true).apply {
            gravity = Gravity.CENTER
            background = shape(color, 14, if (color == card) edge else 0)
            setOnClickListener { on() }
            layoutParams = LinearLayout.LayoutParams(-1, d(h)).apply { bottomMargin = d(9) }
        }
    }

    fun field(h: String, v: String = "", type: Int = InputType.TYPE_CLASS_TEXT) = EditText(ctx).apply {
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

    fun toast(s: String, long: Boolean = false) =
        Toast.makeText(ctx, s, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

    /** Diálogo con campos. Si onOk devuelve false, el diálogo no se cierra (errores de validación). */
    fun dialogForm(title: String, fields: List<EditText>, okText: String, onOk: () -> Boolean) {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(20), d(10), d(20), 0)
        }
        fields.forEach { box.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(8) }) }
        val dlg = AlertDialog.Builder(ctx)
            .setTitle(title)
            .setView(box)
            .setPositiveButton(okText, null)
            .setNegativeButton(tr("Cancelar", "Cancel"), null)
            .create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { if (onOk()) dlg.dismiss() }
        }
        dlg.show()
    }

    /** Diálogo de confirmación (cerrar sesión, completar tarea, restablecer...). */
    fun confirm(title: String, msg: String, yes: String, onYes: () -> Unit) {
        AlertDialog.Builder(ctx)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton(yes) { _, _ -> onYes() }
            .setNegativeButton(tr("Cancelar", "Cancel"), null)
            .show()
    }
}
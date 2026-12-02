package com.ejemplo.miprimeraapp

import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private var contador = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        val titulo = TextView(this).apply {
            text = "¡Hola desde mi APK creada en el móvil!"
            textSize = 22f
            gravity = Gravity.CENTER
        }

        val textoContador = TextView(this).apply {
            text = "Clicks: 0"
            textSize = 32f
            setPadding(0, 48, 0, 48)
        }

        val boton = Button(this).apply {
            text = "Tócame"
            setOnClickListener {
                contador++
                textoContador.text = "Clicks: $contador"
            }
        }

        layout.addView(titulo)
        layout.addView(textoContador)
        layout.addView(boton)

        setContentView(layout)
    }
}

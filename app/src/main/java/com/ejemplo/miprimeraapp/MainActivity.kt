package com.ejemplo.miprimeraapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var editTwitch: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("miniobs_prefs", Context.MODE_PRIVATE)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 80, 48, 48)
        }

        val titulo = TextView(this).apply {
            text = "MiniOBS Stream (Bloque 1)"
            textSize = 24f
            gravity = Gravity.CENTER
        }

        val subtitulo = TextView(this).apply {
            text = "Chat flotante tipo notificación, movible y listo para juegos."
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 40)
        }

        val labelTwitch = TextView(this).apply {
            text = "Canal de Twitch (para leer el chat en vivo):"
            textSize = 15f
        }

        editTwitch = EditText(this).apply {
            hint = "Ejemplo: ibai (o tu canal)"
            setText(prefs.getString("twitch_channel", ""))
        }

        val btnIniciar = Button(this).apply {
            text = "Iniciar Overlay Flotante"
            setOnClickListener {
                val canal = editTwitch.text.toString().trim()
                prefs.edit().putString("twitch_channel", canal).apply()
                iniciarOverlaySiTienePermisos(canal)
            }
        }

        val btnProbar = Button(this).apply {
            text = "Enviar mensaje de prueba"
            setOnClickListener {
                val intent = Intent(this@MainActivity, OverlayService::class.java).apply {
                    action = OverlayService.ACTION_TEST_MSG
                }
                startService(intent)
            }
        }

        val btnDetener = Button(this).apply {
            text = "Detener Overlay"
            setOnClickListener {
                val intent = Intent(this@MainActivity, OverlayService::class.java).apply {
                    action = OverlayService.ACTION_STOP
                }
                startService(intent)
            }
        }

        layout.addView(titulo)
        layout.addView(subtitulo)
        layout.addView(labelTwitch)
        layout.addView(editTwitch)
        layout.addView(btnIniciar)
        layout.addView(btnProbar)
        layout.addView(btnDetener)

        setContentView(layout)
    }

    private fun iniciarOverlaySiTienePermisos(canal: String) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Activa el permiso 'Mostrar sobre otras apps' para MiniOBS Stream",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        val serviceIntent = Intent(this, OverlayService::class.java).apply {
            putExtra(OverlayService.EXTRA_TWITCH_CHANNEL, canal)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        Toast.makeText(this, "Overlay iniciado. ¡Ya puedes abrir tu juego!", Toast.LENGTH_SHORT).show()
    }
}

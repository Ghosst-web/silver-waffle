package com.ejemplo.miprimeraapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    companion object {
        const val EXTRA_TWITCH_CHANNEL = "twitch_channel"
        const val ACTION_TEST_MSG = "com.ejemplo.miprimeraapp.TEST_MSG"
        const val ACTION_STOP = "com.ejemplo.miprimeraapp.STOP"
        private const val CHANNEL_ID = "miniobs_overlay_channel"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var controlView: LinearLayout
    private lateinit var controlParams: WindowManager.LayoutParams
    private lateinit var chatListLayout: LinearLayout
    private lateinit var chatParams: WindowManager.LayoutParams

    private val mainHandler = Handler(Looper.getMainLooper())
    private var twitchClient: TwitchChatClient? = null
    private var isStarted = false
    private var testCounter = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TEST_MSG -> {
                if (isStarted) sendSampleMessage()
                return START_STICKY
            }
        }

        if (!isStarted) {
            isStarted = true
            startAsForeground()
            setupOverlays()
        }

        val channel = intent?.getStringExtra(EXTRA_TWITCH_CHANNEL).orEmpty()
        twitchClient?.stop()
        if (channel.isNotBlank()) {
            twitchClient = TwitchChatClient(
                channel = channel,
                onMessage = { msg -> mainHandler.post { addChatNotification(msg) } },
                onStatus = { status ->
                    mainHandler.post {
                        addChatNotification(ChatMessage("Sistema", "MiniOBS", status))
                    }
                }
            )
            twitchClient?.start()
        } else {
            addChatNotification(ChatMessage("Sistema", "MiniOBS", "Overlay listo. Arrastra esta caja donde quieras."))
        }

        return START_STICKY
    }

    private fun startAsForeground() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "MiniOBS Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(ch)
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MiniOBS Stream activo")
            .setContentText("Chat flotante ejecutándose")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1001, notification)
        }
    }

    private fun setupOverlays() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // 1. Barra pequeña de control flotante
        controlParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 140
        }

        controlView = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(20, 12, 20, 12)
            background = GradientDrawable().apply {
                setColor(0xCC181820.toInt())
                cornerRadius = 40f
                setStroke(2, 0xFF9146FF.toInt())
            }
        }

        val dragHandle = TextView(this).apply {
            text = "☰  "
            textSize = 16f
            setTextColor(Color.WHITE)
        }
        makeDraggable(dragHandle, controlView, controlParams)

        val btnTest = TextView(this).apply {
            text = "💬 Probar  "
            textSize = 14f
            setTextColor(0xFF00E5FF.toInt())
            setOnClickListener { sendSampleMessage() }
        }

        val btnClose = TextView(this).apply {
            text = "✕"
            textSize = 16f
            setTextColor(0xFFFF5252.toInt())
            setPadding(12, 0, 4, 0)
            setOnClickListener { stopSelf() }
        }

        controlView.addView(dragHandle)
        controlView.addView(btnTest)
        controlView.addView(btnClose)
        windowManager.addView(controlView, controlParams)

        // 2. Caja de notificaciones de chat (movible)
        chatParams = WindowManager.LayoutParams(
            680,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 260
        }

        chatListLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        makeDraggable(chatListLayout, chatListLayout, chatParams)

        windowManager.addView(chatListLayout, chatParams)
    }

    private fun sendSampleMessage() {
        testCounter++
        val samples = listOf(
            ChatMessage("Twitch", "Viewer$testCounter", "¡Buena jugada crack! 🔥"),
            ChatMessage("YouTube", "SeguidorPro", "¿Qué juegas hoy? Se ve fluido"),
            ChatMessage("TikTok", "NuevoFan", "¡Saludos! Arrastra esta caja donde quieras")
        )
        addChatNotification(samples[testCounter % samples.size])
    }

    private fun addChatNotification(msg: ChatMessage) {
        if (!isStarted) return

        chatListLayout.visibility = View.VISIBLE
        if (chatListLayout.childCount >= 4) {
            chatListLayout.removeViewAt(0)
        }

        val badgeColor = when (msg.platform) {
            "Twitch" -> 0xFFA970FF.toInt()
            "YouTube" -> 0xFFFF4E45.toInt()
            "TikTok" -> 0xFF00F2EA.toInt()
            else -> 0xFF4CAF50.toInt()
        }

        val ssb = SpannableStringBuilder()
        val tag = "[${msg.platform}] "
        ssb.append(tag)
        ssb.setSpan(ForegroundColorSpan(badgeColor), 0, tag.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.setSpan(StyleSpan(Typeface.BOLD), 0, tag.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        val userStart = ssb.length
        val userPart = "${msg.user}: "
        ssb.append(userPart)
        ssb.setSpan(ForegroundColorSpan(Color.WHITE), userStart, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.setSpan(StyleSpan(Typeface.BOLD), userStart, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        val textStart = ssb.length
        ssb.append(msg.text)
        ssb.setSpan(ForegroundColorSpan(0xFFE0E0E0.toInt()), textStart, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        val card = TextView(this).apply {
            text = ssb
            textSize = 14f
            setPadding(24, 14, 24, 14)
            background = GradientDrawable().apply {
                setColor(0xB8101018.toInt())
                cornerRadius = 22f
                setStroke(2, 0x55FFFFFF)
            }
            alpha = 0f
        }

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 10
        }
        card.layoutParams = lp

        chatListLayout.addView(card)
        card.animate().alpha(1f).setDuration(250).start()

        // Desaparece solo a los 7 segundos para no tapar el juego
        mainHandler.postDelayed({
            if (card.parent != null) {
                card.animate().alpha(0f).setDuration(400).withEndAction {
                    if (card.parent != null) {
                        chatListLayout.removeView(card)
                        if (chatListLayout.childCount == 0) {
                            chatListLayout.visibility = View.GONE
                        }
                    }
                }.start()
            }
        }, 7000L)
    }

    private fun makeDraggable(
        touchView: View,
        targetView: View,
        params: WindowManager.LayoutParams
    ) {
        touchView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        try {
                            windowManager.updateViewLayout(targetView, params)
                        } catch (_: Exception) {
                        }
                        return true
                    }
                }
                return false
            }
        })
    }

    override fun onDestroy() {
        isStarted = false
        mainHandler.removeCallbacksAndMessages(null)
        twitchClient?.stop()
        try {
            if (::controlView.isInitialized) windowManager.removeView(controlView)
        } catch (_: Exception) {
        }
        try {
            if (::chatListLayout.isInitialized) windowManager.removeView(chatListLayout)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}

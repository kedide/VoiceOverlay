package com.voiceoverlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.app.NotificationCompat

class FloatingButtonService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var speechRecognizer: SpeechRecognizer
    private var isListening = false

    // Position de la bulle
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        setupFloatingView()
        setupSpeechRecognizer()
    }

    // ─── Notification foreground (obligatoire Android 8+) ───────────────────
    private fun startForegroundNotification() {
        val channelId = "voice_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "VoiceOverlay", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Bulle micro active" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, FloatingButtonService::class.java).apply { action = "STOP" },
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("VoiceOverlay actif")
            .setContentText("Appuie sur la bulle 🎤 pour dicter")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .addAction(android.R.drawable.ic_delete, "Arrêter", stopIntent)
            .build()

        startForeground(1, notification)
    }

    // ─── Vue flottante ───────────────────────────────────────────────────────
    private fun setupFloatingView() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        floatingView = LayoutInflater.from(this).inflate(R.layout.floating_button, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 300
        }

        windowManager.addView(floatingView, params)

        val btn = floatingView.findViewById<ImageButton>(R.id.btnMic)
        val tvStatus = floatingView.findViewById<TextView>(R.id.tvStatus)

        // ── Drag pour déplacer la bulle ──────────────────────────────────────
        btn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    // On ne déplace que si le mouvement est significatif
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(floatingView, params)
                        true
                    } else false
                }
                else -> false
            }
        }

        // ── Clic : démarre / arrête l'écoute ─────────────────────────────────
        btn.setOnClickListener {
            if (isListening) {
                stopListening(tvStatus)
            } else {
                startListening(tvStatus)
            }
        }
    }

    // ─── Reconnaissance vocale ───────────────────────────────────────────────
    private fun setupSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(object : RecognitionListener {

            override fun onReadyForSpeech(params: Bundle?) {
                floatingView.findViewById<TextView>(R.id.tvStatus).text = "🎤 Parle..."
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull() ?: return

                val tvStatus = floatingView.findViewById<TextView>(R.id.tvStatus)
                tvStatus.text = "✅ \"$text\""

                // Envoie le texte au service d'accessibilité
                VoiceAccessibilityService.injectText(text)

                isListening = false
                floatingView.findViewById<ImageButton>(R.id.btnMic)
                    .setColorFilter(Color.WHITE)

                // Remet le statut après 2 secondes
                floatingView.postDelayed({
                    tvStatus.text = "Appuie pour dicter"
                }, 2000)
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Rien entendu"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Timeout"
                    SpeechRecognizer.ERROR_AUDIO -> "Erreur micro"
                    SpeechRecognizer.ERROR_NETWORK -> "Pas de réseau"
                    else -> "Erreur ($error)"
                }
                floatingView.findViewById<TextView>(R.id.tvStatus).text = "⚠️ $msg"
                isListening = false
                floatingView.findViewById<ImageButton>(R.id.btnMic).setColorFilter(Color.WHITE)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startListening(tvStatus: TextView) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR") // Français par défaut
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speechRecognizer.startListening(intent)
        isListening = true
        tvStatus.text = "🎤 Écoute..."
        floatingView.findViewById<ImageButton>(R.id.btnMic)
            .setColorFilter(Color.RED)
    }

    private fun stopListening(tvStatus: TextView) {
        speechRecognizer.stopListening()
        isListening = false
        tvStatus.text = "Appuie pour dicter"
        floatingView.findViewById<ImageButton>(R.id.btnMic).setColorFilter(Color.WHITE)
    }

    // ─── Arrêt du service ────────────────────────────────────────────────────
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::floatingView.isInitialized) windowManager.removeView(floatingView)
        if (::speechRecognizer.isInitialized) speechRecognizer.destroy()
    }
}

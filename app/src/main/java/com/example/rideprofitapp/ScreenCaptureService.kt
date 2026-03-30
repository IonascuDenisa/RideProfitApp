package com.example.rideprofitapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ScreenCaptureService : Service() {

    companion object {
        private const val CHANNEL_ID = "ride_profit_capture"
        private const val NOTIFICATION_ID = 101

        const val ACTION_START_SESSION = "start_session"
        const val ACTION_STOP_SESSION = "stop_session"
        const val ACTION_CAPTURE_AND_ANALYZE = "capture_and_analyze"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        fun startSession(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START_SESSION
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun captureNow(context: Context) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_CAPTURE_AND_ANALYZE
            }
            context.startService(intent)
        }

        fun stopSession(context: Context) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_STOP_SESSION
            }
            context.startService(intent)
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var isCaptureInProgress = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SESSION -> handleStartSession(intent)
            ACTION_CAPTURE_AND_ANALYZE -> handleCaptureAndAnalyze()
            ACTION_STOP_SESSION -> return handleStopSession()
        }

        return START_STICKY
    }

    private fun handleStartSession(intent: Intent) {
        startAsForeground()

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
        val data = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)

        if (resultCode == Int.MIN_VALUE || data == null) {
            OverlayMessenger.show(this, "Autorizare invalidă")
            stopForegroundCompat()
            stopSelf()
            return
        }

        val started = CaptureSessionManager.startSession(this, resultCode, data)

        if (started) {
            OverlayMessenger.show(this, "Sesiune activă")
        } else {
            OverlayMessenger.show(this, "Start sesiune eșuat")
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun handleCaptureAndAnalyze() {
        if (!CaptureSessionManager.isActive()) {
            OverlayMessenger.show(this, "Pornește sesiunea")
            return
        }

        if (isCaptureInProgress) {
            return
        }

        isCaptureInProgress = true

        Thread {
            try {
                Thread.sleep(150)

                val bitmap = CaptureSessionManager.captureBitmap(
                    retries = 6,
                    delayMs = 100
                )

                mainHandler.post {
                    if (bitmap == null) {
                        isCaptureInProgress = false
                        OverlayMessenger.show(this, "Captură eșuată")
                    } else {
                        runOcrAndEvaluate(bitmap)
                    }
                }
            } catch (_: Exception) {
                mainHandler.post {
                    isCaptureInProgress = false
                    OverlayMessenger.show(this, "Captură eșuată")
                }
            }
        }.start()
    }

    private fun runOcrAndEvaluate(bitmap: Bitmap) {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val rideData = parseRideData(visionText.text)
                val thresholds = ThresholdsRepository.load(this)
                val score = RideProfitCalculator.evaluate(rideData, thresholds)

                if (score == null) {
                    OverlayMessenger.show(this, "Date incomplete")
                } else {
                    OverlayMessenger.showRideScore(this, score, 8000)
                }

                isCaptureInProgress = false
                recognizer.close()
            }
            .addOnFailureListener {
                isCaptureInProgress = false
                OverlayMessenger.show(this, "OCR eroare")
                recognizer.close()
            }
    }

    private fun handleStopSession(): Int {
        isCaptureInProgress = false
        CaptureSessionManager.stopSession()
        OverlayMessenger.show(this, "Sesiune oprită")
        stopForegroundCompat()
        stopSelf()
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RideProfit")
            .setContentText("Sesiune captură activă")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "RideProfit Capture",
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        isCaptureInProgress = false
        if (CaptureSessionManager.isActive()) {
            CaptureSessionManager.stopSession()
        }
        super.onDestroy()
    }
}
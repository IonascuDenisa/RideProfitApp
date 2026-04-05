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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.rideprofitapp.api.ApiClient
import com.example.rideprofitapp.api.EstimateRequest
import com.example.rideprofitapp.api.RideApi
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScreenCaptureService : Service() {

    companion object {
        private const val CHANNEL_ID = "ride_profit_capture"
        private const val NOTIFICATION_ID = 101
        private const val TAG = "RideProfit"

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
                        runOcrAndAnalyze(bitmap)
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

    private fun cropUberCardArea(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        val top = (height * 0.30f).toInt()
        val croppedHeight = height - top

        return Bitmap.createBitmap(
            bitmap,
            0,
            top,
            width,
            croppedHeight
        )
    }

    private fun cropBoltCardArea(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        val top = (height * 0.45f).toInt()
        val croppedHeight = height - top

        return Bitmap.createBitmap(
            bitmap,
            0,
            top,
            width,
            croppedHeight
        )
    }
    private fun runOcrAndAnalyze(bitmap: Bitmap) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val fullImage = InputImage.fromBitmap(bitmap, 0)

        recognizer.process(fullImage)
            .addOnSuccessListener { fullVisionText ->
                val fullText = fullVisionText.text

                if (fullText.isBlank()) {
                    OverlayMessenger.show(this, "OCR gol")
                    isCaptureInProgress = false
                    recognizer.close()
                    return@addOnSuccessListener
                }

                val provider = detectRideProvider(fullText)

                val croppedBitmap = when (provider) {
                    RideProvider.BOLT -> cropBoltCardArea(bitmap)
                    RideProvider.UBER -> cropUberCardArea(bitmap)
                    RideProvider.UNKNOWN -> bitmap
                }

                val croppedImage = InputImage.fromBitmap(croppedBitmap, 0)

                recognizer.process(croppedImage)
                    .addOnSuccessListener { croppedVisionText ->
                        val rawText = croppedVisionText.text

                        if (rawText.isBlank()) {
                            OverlayMessenger.show(this, "OCR gol după crop")
                            isCaptureInProgress = false
                            recognizer.close()
                            return@addOnSuccessListener
                        }

                        when (provider) {
                            RideProvider.BOLT -> handleBoltOffer(rawText)
                            RideProvider.UBER -> handleUberOffer(rawText)
                            RideProvider.UNKNOWN -> {
                                OverlayMessenger.show(this, "Provider necunoscut")
                                isCaptureInProgress = false
                            }
                        }

                        recognizer.close()
                    }
                    .addOnFailureListener {
                        isCaptureInProgress = false
                        OverlayMessenger.show(this, "OCR eroare după crop")
                        recognizer.close()
                    }
            }
            .addOnFailureListener {
                isCaptureInProgress = false
                OverlayMessenger.show(this, "OCR eroare")
                recognizer.close()
            }
    }
    private fun handleBoltOffer(rawText: String) {
        val boltOffer = parseBoltRideOffer(rawText)

        if (
            boltOffer.fareLei == null ||
            boltOffer.pickupMinutes == null ||
            boltOffer.pickupKm == null ||
            boltOffer.pickupAddress.isNullOrBlank() ||
            boltOffer.destinationAddress.isNullOrBlank()
        ) {
            OverlayMessenger.show(this, "Date Bolt incomplete")
            isCaptureInProgress = false
            return
        }

        val api = ApiClient.retrofit.create(RideApi::class.java)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d(
                    TAG,
                    "Bolt request -> pickup='${boltOffer.pickupAddress}', destination='${boltOffer.destinationAddress}', pickupKm=${boltOffer.pickupKm}, pickupMin=${boltOffer.pickupMinutes}, fare=${boltOffer.fareLei}"
                )
                val response = api.estimate(
                    EstimateRequest(
                        pickup_address = boltOffer.pickupAddress,
                        destination_address = boltOffer.destinationAddress,
                        driver_to_pickup_km = boltOffer.pickupKm,
                        driver_to_pickup_min = boltOffer.pickupMinutes,
                        fare_lei = boltOffer.fareLei
                    )
                )

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful && response.body() != null) {
                        val result = response.body()!!

                        OverlayMessenger.show(
                            this@ScreenCaptureService,
                            """
            BOLT • ${result.decision.uppercase()}
            
            ${result.lei_per_hour} lei/h
            ${result.lei_per_km} lei/km
            
            ${result.total_km} km • ${result.total_min} min
            """.trimIndent(),
                            8000
                        )
                    } else {
                        val errorText = response.errorBody()?.string().orEmpty()
                        Log.e(TAG, "Bolt API error ${response.code()} - $errorText")

                        OverlayMessenger.show(
                            this@ScreenCaptureService,
                            "Bolt API error: ${response.code()}",
                            8000
                        )
                    }

                    isCaptureInProgress = false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Bolt API call failed", e)

                withContext(Dispatchers.Main) {
                    OverlayMessenger.show(
                        this@ScreenCaptureService,
                        "Bolt network error",
                        8000
                    )
                    isCaptureInProgress = false
                }
            }
        }
    }

    private fun handleUberOffer(rawText: String) {
        val rideData = parseRideData(rawText)
        val thresholds = ThresholdsRepository.load(this)
        val score = RideProfitCalculator.evaluate(rideData, thresholds)

        if (score == null) {
            OverlayMessenger.show(this, "Date Uber incomplete")
            isCaptureInProgress = false
            return
        }

        OverlayMessenger.showRideScore(this, score, 8000)
        isCaptureInProgress = false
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
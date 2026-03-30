package com.example.rideprofitapp

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper

object CaptureSessionManager {

    private var appContext: Context? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var projectionCallback: MediaProjection.Callback? = null

    private var projectionActive = false

    private var screenWidth = 0
    private var screenHeight = 0
    private var screenDensity = 0

    fun isActive(): Boolean = projectionActive

    fun startSession(context: Context, resultCode: Int, data: Intent): Boolean {
        return try {
            stopSession()

            appContext = context.applicationContext

            val metrics = context.resources.displayMetrics
            screenWidth = metrics.widthPixels
            screenHeight = metrics.heightPixels
            screenDensity = metrics.densityDpi

            val projectionManager =
                context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

            val projection = projectionManager.getMediaProjection(resultCode, data)
                ?: return false

            mediaProjection = projection

            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    projectionActive = false
                    releaseResources(stopProjection = false)

                    appContext?.let {
                        OverlayMessenger.show(it, "Sesiunea de captură s-a închis")
                    }
                }
            }

            projectionCallback = callback

            projection.registerCallback(
                callback,
                Handler(Looper.getMainLooper())
            )

            imageReader = ImageReader.newInstance(
                screenWidth,
                screenHeight,
                PixelFormat.RGBA_8888,
                2
            )

            virtualDisplay = projection.createVirtualDisplay(
                "RideProfitCapture",
                screenWidth,
                screenHeight,
                screenDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                null
            )

            projectionActive = virtualDisplay != null && imageReader != null
            projectionActive
        } catch (_: Exception) {
            projectionActive = false
            releaseResources()
            false
        }
    }

    fun captureBitmap(retries: Int = 5, delayMs: Long = 100): Bitmap? {
        if (!projectionActive) return null

        repeat(retries) {
            val image = imageReader?.acquireLatestImage()
            if (image != null) {
                return try {
                    imageToBitmap(image)
                } catch (_: Exception) {
                    null
                } finally {
                    image.close()
                }
            }

            try {
                Thread.sleep(delayMs)
            } catch (_: InterruptedException) {
                return null
            }
        }

        return null
    }

    fun stopSession() {
        projectionActive = false
        releaseResources()
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * screenWidth

        val fullBitmap = Bitmap.createBitmap(
            screenWidth + rowPadding / pixelStride,
            screenHeight,
            Bitmap.Config.ARGB_8888
        )

        fullBitmap.copyPixelsFromBuffer(buffer)

        return Bitmap.createBitmap(fullBitmap, 0, 0, screenWidth, screenHeight)
    }

    private fun releaseResources(stopProjection: Boolean = true) {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        if (stopProjection) {
            try {
                projectionCallback?.let { callback ->
                    mediaProjection?.unregisterCallback(callback)
                }
            } catch (_: Exception) {
            }

            try {
                mediaProjection?.stop()
            } catch (_: Exception) {
            }
        }

        projectionCallback = null
        mediaProjection = null
    }
}
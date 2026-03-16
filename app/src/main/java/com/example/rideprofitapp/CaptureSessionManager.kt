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

    private var mediaProjection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null

    fun isActive(): Boolean {
        return mediaProjection != null && imageReader != null && virtualDisplay != null
    }

    fun startSession(context: Context, resultCode: Int, data: Intent): Boolean {
        stopSession(releaseProjection = true)

        val projectionManager =
            context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        val projection = projectionManager.getMediaProjection(resultCode, data) ?: return false

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopSession(releaseProjection = false)
            }
        }, Handler(Looper.getMainLooper()))

        val metrics = context.resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)

        val display = projection.createVirtualDisplay(
            "RideProfitPersistentCapture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            null
        )

        mediaProjection = projection
        imageReader = reader
        virtualDisplay = display

        return true
    }

    fun captureBitmap(retries: Int = 5, delayMs: Long = 80L): Bitmap? {
        repeat(retries) { attempt ->
            val image = imageReader?.acquireLatestImage()
            if (image != null) {
                return try {
                    imageToBitmap(image)
                } finally {
                    image.close()
                }
            }

            if (attempt < retries - 1) {
                Thread.sleep(delayMs)
            }
        }

        return null
    }

    fun stopSession(releaseProjection: Boolean = true) {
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

        if (releaseProjection) {
            try {
                mediaProjection?.stop()
            } catch (_: Exception) {
            }
        }
        mediaProjection = null
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width

        val bitmap = Bitmap.createBitmap(
            image.width + rowPadding / pixelStride,
            image.height,
            Bitmap.Config.ARGB_8888
        )
        bitmap.copyPixelsFromBuffer(buffer)

        return Bitmap.createBitmap(bitmap, 0, 0, image.width, image.height)
    }
}
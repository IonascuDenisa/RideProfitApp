package com.example.rideprofitapp

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

object OverlayMessenger {
    private var messageView: View? = null
    private val handler = Handler(Looper.getMainLooper())

    private var pendingRemove: Runnable? = null

    fun show(context: Context, message: String, durationMs: Long = 1500L) {
        handler.post {
            clearPendingRemove()
            remove(context)

            val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

            val textView = TextView(context).apply {
                text = message
                textSize = 22f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#CC000000"))
                setPadding(40, 24, 40, 24)
                gravity = Gravity.CENTER
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            messageView = textView
            windowManager.addView(textView, params)

            pendingRemove = Runnable {
                remove(context)
            }
            handler.postDelayed(pendingRemove!!, durationMs)
        }
    }

    fun showRideScore(context: Context, score: RideScore, durationMs: Long = 2500L) {
        handler.post {
            clearPendingRemove()
            remove(context)

            val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

            val kmBgColor = when (score.kmLevel) {
                ScoreLevel.GOOD -> Color.parseColor("#2E7D32")
                ScoreLevel.MEDIUM -> Color.parseColor("#F9A825")
                ScoreLevel.BAD -> Color.parseColor("#C62828")
            }

            val kmTextColor = when (score.kmLevel) {
                ScoreLevel.MEDIUM -> Color.BLACK
                else -> Color.WHITE
            }

            val hourBgColor = when (score.hourLevel) {
                ScoreLevel.GOOD -> Color.parseColor("#2E7D32")
                ScoreLevel.MEDIUM -> Color.parseColor("#F9A825")
                ScoreLevel.BAD -> Color.parseColor("#C62828")
            }

            val hourTextColor = when (score.hourLevel) {
                ScoreLevel.MEDIUM -> Color.BLACK
                else -> Color.WHITE
            }

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }

            val kmView = TextView(context).apply {
                text = String.format("%.2f lei/km", score.leiPerKm)
                textSize = 14f
                setTextColor(kmTextColor)
                setBackgroundColor(kmBgColor)
                setPadding(28, 18, 28, 18)
                gravity = Gravity.CENTER
            }

            val hourView = TextView(context).apply {
                text = String.format("%.0f lei/h", score.leiPerHour)
                textSize = 14f
                setTextColor(hourTextColor)
                setBackgroundColor(hourBgColor)
                setPadding(28, 18, 28, 18)
                gravity = Gravity.CENTER
            }

            container.addView(kmView)
            container.addView(hourView)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 140
            }

            messageView = container
            windowManager.addView(container, params)

            pendingRemove = Runnable {
                remove(context)
            }
            handler.postDelayed(pendingRemove!!, durationMs)
        }
    }

    fun remove(context: Context) {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        messageView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
            messageView = null
        }
    }

    private fun clearPendingRemove() {
        pendingRemove?.let { handler.removeCallbacks(it) }
        pendingRemove = null
    }
}
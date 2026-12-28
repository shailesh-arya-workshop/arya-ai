package com.shailesh.aryaai

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional floating background ARYA Orb bubble (`SYSTEM_ALERT_WINDOW`).
 * Lets the user summon ARYA Voice HUD from anywhere on the phone while using other apps.
 * Never reads or overlays banking credentials; tap launches MainActivity into Live Voice HUD.
 */
class FloatingOrbService : Service() {
    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instanceRef = this
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val sizePx = (56 * resources.displayMetrics.density).toInt()
        val bubble = TextView(this).apply {
            text = "A"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#02060D"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(Color.parseColor("#00F0FF"), Color.parseColor("#0077FF"))
                setStroke(4, Color.WHITE)
            }
            elevation = 16f
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val params = WindowManager.LayoutParams(
            sizePx, sizePx, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 320
        }

        var initX = 0; var initY = 0
        var touchX = 0f; var touchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x; initY = params.y
                    touchX = event.rawX; touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) moved = true
                    params.x = initX + dx
                    params.y = initY + dy
                    windowManager?.updateViewLayout(bubble, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val launch = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra("open_live_voice", true)
                        }
                        startActivity(launch)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager?.addView(bubble, params)
            bubbleView = bubble
            _isActive.value = true
        }.onFailure {
            stopSelf()
        }
    }

    override fun onDestroy() {
        bubbleView?.let { runCatching { windowManager?.removeView(it) } }
        bubbleView = null
        instanceRef = null
        _isActive.value = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: FloatingOrbService? = null

        private val _isActive = MutableStateFlow(false)
        val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

        fun setVisible(visible: Boolean) {
            instanceRef?.bubbleView?.visibility = if (visible) View.VISIBLE else View.GONE
        }

        fun start(context: Context) {
            context.startService(Intent(context, FloatingOrbService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingOrbService::class.java))
        }
    }
}

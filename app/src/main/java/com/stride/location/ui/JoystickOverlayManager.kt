package com.stride.location.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.stride.location.service.SimulationController
import kotlin.math.hypot

/**
 * Floating joystick overlay (inspired by 影梭 GoGoGo) allowing 360-degree movement
 * on top of any other app while Stride is simulating location.
 */
class JoystickOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    val isShowing: Boolean
        get() = rootView != null

    fun canDrawOverlays(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (rootView != null || !canDrawOverlays()) return

        val density = context.resources.displayMetrics.density
        val padSize = (128 * density).toInt()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (10 * density).toInt())
            setBackgroundColor(Color.parseColor("#DD1E293B"))
        }

        // Top drag bar + close button
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val titleTv = TextView(context).apply {
            text = "Stride 摇杆"
            setTextColor(Color.WHITE)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val closeBtn = TextView(context).apply {
            text = " ✕ "
            setTextColor(Color.parseColor("#F87171"))
            textSize = 14f
            setOnClickListener { hide() }
        }

        header.addView(titleTv)
        header.addView(closeBtn)
        container.addView(header)

        // Custom circular joystick pad
        val padView = JoystickPadView(context).apply {
            layoutParams = LinearLayout.LayoutParams(padSize, padSize).apply {
                topMargin = (6 * density).toInt()
            }
            onVectorChanged = { x, y ->
                SimulationController.joystickX = x
                SimulationController.joystickY = y
            }
        }
        container.addView(padView)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (24 * density).toInt()
            y = (220 * density).toInt()
        }

        // Drag window by header
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        header.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        layoutParams = params
        rootView = container
        windowManager.addView(container, params)
    }

    fun hide() {
        SimulationController.joystickX = 0f
        SimulationController.joystickY = 0f
        rootView?.let {
            runCatching { windowManager.removeView(it) }
        }
        rootView = null
        layoutParams = null
    }

    private class JoystickPadView(context: Context) : View(context) {
        var onVectorChanged: ((Float, Float) -> Unit)? = null

        private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4494A3B8")
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#AA60A5FA")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EE1A73E8")
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFFFFFF")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }

        private var knobX = 0f
        private var knobY = 0f
        private var initialized = false

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            knobX = w / 2f
            knobY = h / 2f
            initialized = true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = (minOf(width, height) / 2f) - 8f
            if (!initialized) {
                knobX = cx
                knobY = cy
                initialized = true
            }
            canvas.drawCircle(cx, cy, radius, basePaint)
            canvas.drawCircle(cx, cy, radius, ringPaint)
            canvas.drawText("N", cx, cy - radius + 28f, textPaint)
            canvas.drawCircle(knobX, knobY, radius * 0.34f, knobPaint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val cx = width / 2f
            val cy = height / 2f
            val maxR = (minOf(width, height) / 2f) * 0.65f

            when (event.action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    var dx = event.x - cx
                    var dy = event.y - cy
                    val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                    if (dist > maxR && dist > 0f) {
                        dx = dx / dist * maxR
                        dy = dy / dist * maxR
                    }
                    knobX = cx + dx
                    knobY = cy + dy
                    invalidate()
                    // +y on screen is South, so negate dy for North-positive vector
                    onVectorChanged?.invoke(dx / maxR, -dy / maxR)
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    knobX = cx
                    knobY = cy
                    invalidate()
                    onVectorChanged?.invoke(0f, 0f)
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}

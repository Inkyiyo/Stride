package com.stride.location.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.stride.location.service.SimulationController
import kotlin.math.hypot

/**
 * Modern translucent glass floating joystick overlay with compass dial,
 * glowing thumb knob, drag handle, and quick pause/close controls.
 */
class JoystickOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    val isShowing: Boolean
        get() = rootView != null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (rootView != null || !canDrawOverlays()) return

        val d = context.resources.displayMetrics.density
        val padSize = (138 * d).toInt()

        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 28f * d
            setColor(Color.parseColor("#CC0F172A"))
            setStroke((1.2f * d).toInt(), Color.parseColor("#44FFFFFF"))
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = bgDrawable
            elevation = 10f * d
            setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (12 * d).toInt())
        }

        // Top header bar (drag handle + compact pause & close pills)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val dragPill = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 4f * d
                setColor(Color.parseColor("#66FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams((32 * d).toInt(), (4 * d).toInt()).apply {
                marginStart = (4 * d).toInt()
            }
        }

        val spacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        val pauseBtn = makeMiniCircleBtn(d, "⏸", "#33FFFFFF") {
            SimulationController.togglePause(context)
        }

        val closeBtn = makeMiniCircleBtn(d, "✕", "#44EF4444") {
            hide()
        }

        header.addView(dragPill)
        header.addView(spacer)
        header.addView(pauseBtn)
        header.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams((6 * d).toInt(), 1)
        })
        header.addView(closeBtn)
        container.addView(header)

        // Sleek circular joystick pad
        val padView = JoystickPadView(context).apply {
            layoutParams = LinearLayout.LayoutParams(padSize, padSize).apply {
                topMargin = (8 * d).toInt()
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
            x = (20 * d).toInt()
            y = (260 * d).toInt()
        }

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

    private fun makeMiniCircleBtn(
        density: Float,
        symbol: String,
        bgHex: String,
        onClick: () -> Unit
    ): TextView {
        val sz = (24 * density).toInt()
        return TextView(context).apply {
            text = symbol
            gravity = Gravity.CENTER
            textSize = 11f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
            }
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            setOnClickListener { onClick() }
        }
    }

    fun hide() {
        SimulationController.joystickX = 0f
        SimulationController.joystickY = 0f
        rootView?.let { runCatching { windowManager.removeView(it) } }
        rootView = null
        layoutParams = null
    }

    private class JoystickPadView(context: Context) : View(context) {
        var onVectorChanged: ((Float, Float) -> Unit)? = null

        private val d = context.resources.displayMetrics.density

        private val outerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A94A3B8")
            style = Paint.Style.FILL
        }
        private val outerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6638BDF8")
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * d
        }
        private val innerGuide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#26FFFFFF")
            style = Paint.Style.STROKE
            strokeWidth = 1f * d
        }
        private val vectorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#AA38BDF8")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * d
            strokeCap = Paint.Cap.ROUND
        }
        private val knobBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DDFFFFFF")
            style = Paint.Style.STROKE
            strokeWidth = 2f * d
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BBFFFFFF")
            textSize = 9.5f * d
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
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
            val radius = (minOf(width, height) / 2f) - 4f * d
            if (!initialized) {
                knobX = cx
                knobY = cy
                initialized = true
            }

            // Dial base + rings
            canvas.drawCircle(cx, cy, radius, outerFill)
            canvas.drawCircle(cx, cy, radius, outerRing)
            canvas.drawCircle(cx, cy, radius * 0.56f, innerGuide)

            // Compass labels
            val pad = 13f * d
            canvas.drawText("N", cx, cy - radius + pad, labelPaint)
            canvas.drawText("S", cx, cy + radius - 5f * d, labelPaint)
            canvas.drawText("W", cx - radius + 10f * d, cy + 3.5f * d, labelPaint)
            canvas.drawText("E", cx + radius - 10f * d, cy + 3.5f * d, labelPaint)

            // Direction line from center to knob
            if (hypot((knobX - cx).toDouble(), (knobY - cy).toDouble()) > 3f * d) {
                canvas.drawLine(cx, cy, knobX, knobY, vectorPaint)
            }

            // Glowing gradient thumb knob
            val knobR = radius * 0.30f
            val knobFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    knobX - knobR * 0.25f,
                    knobY - knobR * 0.25f,
                    knobR * 1.2f,
                    Color.parseColor("#60A5FA"),
                    Color.parseColor("#2563EB"),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(knobX, knobY, knobR, knobFill)
            canvas.drawCircle(knobX, knobY, knobR, knobBorder)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val cx = width / 2f
            val cy = height / 2f
            val maxR = (minOf(width, height) / 2f) * 0.62f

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

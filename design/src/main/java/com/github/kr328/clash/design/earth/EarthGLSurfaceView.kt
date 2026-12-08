package com.github.kr328.clash.design.earth

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.FrameLayout
import kotlin.math.hypot

@SuppressLint("ViewConstructor")
class EarthGLSurfaceView(
    context: Context,
    private val onPinTapped: (EarthPin) -> Unit,
    onAnchorsUpdated: (() -> Unit)? = null,
) : GLSurfaceView(context) {

    val earthRenderer = EarthGLRenderer(context, onAnchorsUpdated)

    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private val touchSlopPx = 14f * resources.displayMetrics.density
    private val hitRadiusPx = 28f * resources.displayMetrics.density

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                earthRenderer.onScale(detector.scaleFactor)
                moved = true
                return true
            }
        }
    )

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(earthRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                moved = false
                earthRenderer.onDragStart()
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    if (hypot(event.x - downX, event.y - downY) > touchSlopPx) {
                        moved = true
                    }
                    earthRenderer.onDragDelta(dx, dy)
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_UP -> {
                earthRenderer.onDragEnd()
                if (!moved) {
                    val hit = earthRenderer.hitTestPin(event.x, event.y, hitRadiusPx)
                    if (hit != null) {
                        onPinTapped(hit)
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                earthRenderer.onDragEnd()
            }
        }
        return true
    }
}

/**
 * Container combining the OpenGL ES 3D Earth with a crisp 120fps native overlay
 * rendering floating frosted city pills for the Origin and active Exit beacons.
 */
@SuppressLint("ViewConstructor")
class EarthMapContainerView(
    context: Context,
    onPinTapped: (EarthPin) -> Unit,
) : FrameLayout(context) {

    private val overlayView: EarthAnchorOverlayView
    val glView: EarthGLSurfaceView

    var showLabels: Boolean = true
        set(value) {
            field = value
            overlayView.visibility = if (value) View.VISIBLE else View.GONE
        }

    init {
        overlayView = EarthAnchorOverlayView(context)
        glView = EarthGLSurfaceView(
            context = context,
            onPinTapped = onPinTapped,
            onAnchorsUpdated = {
                overlayView.postInvalidateOnAnimation()
            }
        )
        overlayView.renderer = glView.earthRenderer
        addView(glView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(overlayView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun onResume() = glView.onResume()
    fun onPause() = glView.onPause()
}

private class EarthAnchorOverlayView(context: Context) : View(context) {
    var renderer: EarthGLRenderer? = null

    private val d = resources.displayMetrics.density
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * d
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11.5f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val pillRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = renderer ?: return
        val dark = r.isDark
        r.originAnchor?.let { if (it.visible) drawPill(canvas, it, dark) }
        r.exitAnchor?.let { if (it.visible) drawPill(canvas, it, dark) }
    }

    private fun drawPill(canvas: Canvas, anchor: EarthGLRenderer.ScreenAnchor, dark: Boolean) {
        val text = anchor.label
        val padH = 9f * d
        val pillH = 22f * d
        val tw = textPaint.measureText(text)
        val pillW = tw + padH * 2f

        val margin = 12f * d
        val cx = anchor.x.coerceIn(margin + pillW / 2f, (width - margin - pillW / 2f).coerceAtLeast(margin + pillW / 2f))
        val cy = (anchor.y - 22f * d).coerceIn(72f * d, (height - 40f * d).coerceAtLeast(72f * d))

        pillRect.set(cx - pillW / 2f, cy - pillH / 2f, cx + pillW / 2f, cy + pillH / 2f)

        bgPaint.color = if (dark) {
            if (anchor.isExit) Color.argb(218, 16, 26, 46) else Color.argb(195, 18, 24, 36)
        } else {
            Color.argb(235, 255, 255, 255)
        }
        borderPaint.color = if (anchor.isExit) {
            if (dark) Color.argb(165, 56, 189, 248) else Color.argb(165, 0, 122, 255)
        } else {
            if (dark) Color.argb(110, 52, 211, 153) else Color.argb(120, 20, 184, 166)
        }
        textPaint.color = if (dark) Color.rgb(245, 247, 250) else Color.rgb(17, 24, 39)

        val radius = pillH / 2f
        canvas.drawRoundRect(pillRect, radius, radius, bgPaint)
        canvas.drawRoundRect(pillRect, radius, radius, borderPaint)

        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, cx - tw / 2f, baseline, textPaint)
    }
}

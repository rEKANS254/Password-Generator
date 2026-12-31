package com.rekans.passwordgenerator

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight native liquid-fill reveal for the approved PG monogram.
 *
 * Fills the transparent-background monogram bottom-to-top behind a gentle
 * travelling liquid crest, then notifies the splash screen so the untouched
 * static logo can crossfade in on top. Pure Canvas/ValueAnimator, no libraries.
 */
class SplashLogoRevealView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val bitmap: Bitmap? = BitmapFactory.decodeResource(resources, R.drawable.pg_splash_mark)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val crestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xFFFF4D6A.toInt()
    }
    private val dst = RectF()
    private val fillPath = Path()
    private val crestPath = Path()

    private var animator: ValueAnimator? = null
    private var revealListener: (() -> Unit)? = null
    private var progress = 0f
    private var paused = false
    private var revealed = false

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setOnRevealListener(listener: () -> Unit) {
        revealListener = listener
    }

    fun startStartup(durationMs: Long) {
        stop()
        revealed = false
        progress = 0f
        if (reducedMotion()) {
            progress = 1f
            fireReveal()
            invalidate()
            return
        }
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = durationMs.coerceAtLeast(300L)
            interpolator = LinearInterpolator()
        }
        anim.addUpdateListener { a ->
            progress = a.animatedValue as Float
            if (progress >= 0.80f) fireReveal()
            invalidate()
        }
        animator = anim
        anim.start()
        syncAnimatorState()
    }

    fun setPaused(value: Boolean) {
        if (paused == value) return
        paused = value
        syncAnimatorState()
    }

    fun stop() {
        animator?.cancel()
        animator = null
    }

    private fun reducedMotion(): Boolean = try {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f
        ) <= 0.0f
    } catch (_: Exception) {
        false
    }

    private fun fireReveal() {
        if (revealed) return
        revealed = true
        revealListener?.invoke()
    }

    private fun syncAnimatorState() {
        val a = animator ?: return
        val shouldRun = !paused && isAttachedToWindow &&
            windowVisibility == VISIBLE && visibility == VISIBLE
        if (shouldRun && a.isPaused) {
            a.resume()
        } else if (!shouldRun && a.isRunning && !a.isPaused) {
            a.pause()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimatorState()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        syncAnimatorState()
    }

    private fun surfaceYAt(x: Float): Float {
        val surfaceBase = dst.bottom - dst.height() * progress
        val damp = (1f - progress / 0.85f).coerceIn(0f, 1f)
        val amp = dst.height() * 0.05f * damp
        val phase = progress * 7.0f + (x - dst.left) / dst.width().coerceAtLeast(1f) * 5.5f
        return surfaceBase + amp * sin(phase)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val b = bitmap ?: return
        if (width <= 0 || height <= 0) return

        // Identical FIT_CENTER geometry to the static ImageView above us.
        val scale = min(width.toFloat() / b.width, height.toFloat() / b.height)
        val dw = b.width * scale
        val dh = b.height * scale
        val left = (width - dw) / 2f
        val top = (height - dh) / 2f
        dst.set(left, top, left + dw, top + dh)
        if (progress <= 0.001f) return

        val steps = 28
        fillPath.reset()
        crestPath.reset()
        fillPath.moveTo(dst.left - 2f, dst.bottom + 4f)
        fillPath.lineTo(dst.left - 2f, surfaceYAt(dst.left))
        crestPath.moveTo(dst.left, surfaceYAt(dst.left))
        for (i in 0..steps) {
            val x = dst.left + dst.width() * i / steps
            val y = surfaceYAt(x)
            fillPath.lineTo(x, y)
            crestPath.lineTo(x, y)
        }
        fillPath.lineTo(dst.right + 2f, surfaceYAt(dst.right))
        fillPath.lineTo(dst.right + 2f, dst.bottom + 4f)
        fillPath.close()

        val save = canvas.save()
        canvas.clipPath(fillPath)
        canvas.drawBitmap(b, null, dst, bitmapPaint)
        canvas.restoreToCount(save)

        val crestAlpha = ((1f - progress) / 0.85f).coerceIn(0f, 1f)
        if (crestAlpha > 0.02f) {
            crestPaint.alpha = (crestAlpha * 220).toInt()
            crestPaint.strokeWidth = 2f * resources.displayMetrics.density
            canvas.drawPath(crestPath, crestPaint)
        }
    }
}

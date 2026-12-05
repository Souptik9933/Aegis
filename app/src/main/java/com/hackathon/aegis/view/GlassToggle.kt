package com.hackathon.aegis.view

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator

class GlassToggle @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var checked = false
        private set

    private var progress = 0f

    var onCheckedChangeListener: ((Boolean) -> Unit)? = null

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private var animator: ValueAnimator? = null

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    fun setChecked(checked: Boolean, animate: Boolean = true) {
        if (this.checked == checked) return
        this.checked = checked
        animateTo(if (checked) 1f else 0f, animate)
    }

    private fun animateTo(target: Float, animate: Boolean) {
        animator?.cancel()
        if (!animate) {
            progress = target
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(progress, target).apply {
            duration = 380
            interpolator = OvershootInterpolator(1.8f)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun toggle() {
        setChecked(!checked)
        onCheckedChangeListener?.invoke(checked)
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        animate().scaleX(1.06f).scaleY(1.06f).setDuration(90).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(140).start()
        }.start()
    }

    override fun performClick(): Boolean {
        toggle()
        return super.performClick()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            performClick()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val trackHeight = h * 0.62f
        val top = (h - trackHeight) / 2f
        val radius = trackHeight / 2f

        trackPaint.color = mix(0x22FFFFFF.toInt(), 0x3D00E5B0.toInt(), progress)
        canvas.drawRoundRect(dp(2f), top, w - dp(2f), top + trackHeight, radius, radius, trackPaint)

        strokePaint.color = mix(0x40FFFFFF.toInt(), 0x6600E5B0.toInt(), progress)
        canvas.drawRoundRect(dp(2f), top, w - dp(2f), top + trackHeight, radius, radius, strokePaint)

        val thumbRadius = trackHeight * 0.5f - dp(3f)
        val minC = thumbRadius + dp(6f)
        val maxC = w - thumbRadius - dp(6f)
        val cx = mix2(minC, maxC, progress).coerceIn(minC - dp(2f), maxC + dp(2f))
        val cy = top + trackHeight / 2f

        if (progress > 0.05f) {
            glowPaint.color = 0x4600E5B0.toInt()
            canvas.drawCircle(cx, cy, thumbRadius + dp(6f) * progress, glowPaint)
        }
        thumbPaint.color = mix(0xE6FFFFFF.toInt(), 0xFF00E5B0.toInt(), progress)
        canvas.drawCircle(cx, cy, thumbRadius, thumbPaint)
    }

    private fun mix(from: Int, to: Int, t: Float): Int {
        val clamped = t.coerceIn(0f, 1.15f)
        return ArgbEvaluator().evaluate(clamped, from, to) as Int
    }

    private fun mix2(from: Float, to: Float, t: Float): Float = from + (to - from) * t
}

package com.hackathon.aegis.view

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator

class RiskMeter @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var shown = 0f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var animator: ValueAnimator? = null

    fun setRisk(value: Float) {
        val v = value.coerceIn(0f, 1f)
        animator?.cancel()
        animator = ValueAnimator.ofFloat(shown, v).apply {
            duration = 600
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                shown = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2f

        bgPaint.color = 0x1AFFFFFF.toInt()
        canvas.drawRoundRect(0f, 0f, w, h, r, r, bgPaint)

        val fillW = w * shown
        fillPaint.color = colorFor(shown)
        if (fillW > r) {
            canvas.drawRoundRect(0f, 0f, fillW, h, r, r, fillPaint)
        } else if (fillW > 0f) {
            canvas.drawCircle(r, r, fillW, fillPaint)
        }
    }

    private fun colorFor(t: Float): Int {
        return if (t < 0.5f) {
            mix(0xFF3DDC97.toInt(), 0xFFFFB454.toInt(), t / 0.5f)
        } else {
            mix(0xFFFFB454.toInt(), 0xFFFF5C7A.toInt(), (t - 0.5f) / 0.5f)
        }
    }

    private fun mix(from: Int, to: Int, t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        return ArgbEvaluator().evaluate(clamped, from, to) as Int
    }
}

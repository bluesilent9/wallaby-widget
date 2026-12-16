package com.guberdev.codexusage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import kotlin.math.abs

internal object ReserveRing {
    private var last: Pair<Int, Bitmap>? = null

    fun bitmap(model: ReserveDisplay): Bitmap {
        val percent = model.percent.coerceIn(-100, 100)
        last?.let { if (it.first == percent) return it.second }
        val size = 312
        val centre = size / 2f
        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val bounds = RectF(22f, 22f, size - 22f, size - 22f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            color = Color.argb(125, 23, 33, 45)
        }
        canvas.drawOval(bounds, paint)
        paint.strokeWidth = 9f
        paint.color = Color.argb(108, 244, 248, 255)
        canvas.drawOval(bounds, paint)

        val sweep = percent * 3.6f
        if (sweep != 0f) {
            paint.color = Color.WHITE
            // The colour is a property of the angle, not of the current
            // fill. Starting at the seam in reverse therefore shows red.
            paint.shader = SweepGradient(
                centre, centre,
                intArrayOf(0xff39e88b.toInt(), 0xffffd166.toInt(), 0xffff505c.toInt()),
                floatArrayOf(0f, .5f, 1f),
            ).apply { setLocalMatrix(Matrix().apply { setRotate(-90f, centre, centre) }) }
            paint.strokeWidth = 15f
            paint.strokeCap = Paint.Cap.BUTT
            if (abs(percent) == 100) canvas.drawOval(bounds, paint)
            else canvas.drawArc(bounds, -90f, sweep, false, paint)
        }
        last = percent to result
        return result
    }
}

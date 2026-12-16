package com.guberdev.codexusage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader

internal object PaceTrack {
    fun bitmap(used: Int?, expected: Int?): Bitmap {
        val bmp = Bitmap.createBitmap(600, 40, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val left = 5f
        val right = 595f
        paint.color = Color.rgb(42, 57, 76)
        canvas.drawRoundRect(left, 11f, right, 29f, 9f, 9f, paint)
        used?.takeIf { it > 0 }?.let {
            val end = left + (right - left) * it.coerceIn(0, 100) / 100f
            paint.shader = LinearGradient(left, 0f, end, 0f,
                if (expected != null && it > expected) Color.rgb(255, 182, 94) else Color.rgb(57, 233, 196),
                if (expected != null && it > expected) Color.rgb(255, 129, 111) else Color.rgb(92, 152, 255),
                Shader.TileMode.CLAMP)
            canvas.drawRoundRect(left, 11f, end, 29f, 9f, 9f, paint)
            paint.shader = null
        }
        expected?.let {
            val x = left + (right - left) * it.coerceIn(0, 100) / 100f
            paint.color = Color.rgb(9, 20, 33)
            canvas.drawRoundRect(x - 5f, 1f, x + 5f, 39f, 4f, 4f, paint)
            paint.color = Color.rgb(234, 244, 255)
            canvas.drawRoundRect(x - 2f, 4f, x + 2f, 36f, 2f, 2f, paint)
        }
        return bmp
    }
}

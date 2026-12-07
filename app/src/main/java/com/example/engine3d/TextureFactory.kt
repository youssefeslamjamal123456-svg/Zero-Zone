package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.GameCatalog
import com.example.game.SkinItem
import kotlin.random.Random

object TextureFactory {

    fun createWhiteTexture(): Int {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return uploadBitmap(bmp, repeat = false)
    }

    fun createMapGroundTexture(mapIndex: Int): Int {
        val cfg = GameCatalog.MAPS[mapIndex.coerceIn(0, GameCatalog.MAPS.lastIndex)]
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(GameCatalog.parseColorInt(cfg.groundHex))

        val rng = Random(mapIndex * 1009 + 42)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 500) {
            paint.color = if (rng.nextBoolean()) Color.argb(18, 0, 0, 0) else Color.argb(18, 255, 255, 255)
            val x = rng.nextFloat() * 128f
            val y = rng.nextFloat() * 128f
            canvas.drawRect(x, y, x + 3f, y + 3f, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.3f
        val hsv = FloatArray(3)
        for (i in 0 until 260) {
            hsv[0] = cfg.hueMin + rng.nextFloat() * (cfg.hueMax - cfg.hueMin)
            hsv[1] = 0.5f
            hsv[2] = 0.25f + rng.nextFloat() * 0.28f
            paint.color = Color.HSVToColor(160, hsv)
            val x = rng.nextFloat() * 128f
            val y = rng.nextFloat() * 128f
            canvas.drawLine(x, y, x + (rng.nextFloat() * 4f - 2f), y - (3f + rng.nextFloat() * 4f), paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createWeaponPatternTexture(skin: SkinItem): Int {
        val pattern = skin.pattern ?: return 0
        val colA = GameCatalog.parseColorInt(skin.colorA, Color.WHITE)
        val colB = GameCatalog.parseColorInt(skin.colorB ?: "#222222", Color.DKGRAY)
        val colC = GameCatalog.parseColorInt(skin.colorC ?: "#ffffff", Color.WHITE)

        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(colA)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(skin.id.hashCode())

        when (pattern) {
            "gradient" -> {
                paint.shader = LinearGradient(0f, 0f, 64f, 0f, colA, colB, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, 64f, 64f, paint)
            }
            "stripes" -> {
                paint.color = colB
                var i = -64f
                while (i < 64f) {
                    canvas.save()
                    canvas.translate(i, 0f)
                    canvas.rotate(34f)
                    canvas.drawRect(0f, -20f, 7f, 120f, paint)
                    canvas.restore()
                    i += 16f
                }
                paint.color = colC
                canvas.drawRect(0f, 28f, 64f, 33f, paint)
            }
            "scales" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f
                paint.color = colB
                for (y in 0 until 72 step 12) {
                    val shift = ((y / 12) % 2) * 8
                    for (x in shift until 72 step 16) {
                        canvas.drawArc(x - 8f, y - 8f, x + 8f, y + 8f, 0f, 180f, false, paint)
                    }
                }
                paint.style = Paint.Style.FILL
                paint.color = colC
                canvas.drawRect(0f, 0f, 64f, 4f, paint)
            }
            "ornate" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f
                paint.color = colC
                for (x in 0 until 64 step 16) {
                    canvas.drawRect(x + 2f, 10f, x + 14f, 54f, paint)
                    canvas.drawLine(x + 8f, 10f, x + 8f, 54f, paint)
                }
                paint.style = Paint.Style.FILL
                paint.color = colB
                canvas.drawRect(0f, 0f, 64f, 8f, paint)
                canvas.drawRect(0f, 56f, 64f, 64f, paint)
            }
            else -> {
                if (pattern == "flame") {
                    paint.shader = LinearGradient(
                        0f, 64f, 0f, 0f,
                        intArrayOf(colA, colB, colC),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, 64f, 64f, paint)
                    paint.shader = null
                }
                for (i in 0 until 22) {
                    paint.color = if (rng.nextBoolean()) colB else colC
                    val x = rng.nextFloat() * 64f
                    val y = rng.nextFloat() * 64f
                    if (pattern == "ice") {
                        val path = Path().apply {
                            moveTo(x, y)
                            lineTo(x + rng.nextFloat() * 28f - 14f, y + rng.nextFloat() * 28f - 14f)
                            lineTo(x + rng.nextFloat() * 28f - 14f, y + rng.nextFloat() * 28f - 14f)
                            close()
                        }
                        canvas.drawPath(path, paint)
                    } else {
                        val rad = 2f + rng.nextFloat() * (if (pattern == "camo") 7f else 3f)
                        canvas.drawCircle(x, y, rad, paint)
                    }
                }
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun uploadBitmap(bmp: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        return texId
    }
}

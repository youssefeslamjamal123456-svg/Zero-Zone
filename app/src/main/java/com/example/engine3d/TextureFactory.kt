package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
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

    fun createFabricTexture(): Int {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(242, 242, 240))
        val paint = Paint()
        for (y in 0 until 128 step 6) {
            paint.color = Color.argb(16, 0, 0, 0)
            canvas.drawLine(0f, y.toFloat(), 128f, y.toFloat(), paint)
        }
        for (x in 0 until 128 step 6) {
            paint.color = Color.argb(14, 0, 0, 0)
            canvas.drawLine(x.toFloat(), 0f, x.toFloat(), 128f, paint)
        }
        val rng = Random(77)
        for (i in 0 until 320) {
            paint.color = if (rng.nextBoolean()) Color.argb(14, 0, 0, 0) else Color.argb(12, 255, 255, 255)
            val rx = rng.nextFloat() * 128f
            val ry = rng.nextFloat() * 128f
            canvas.drawRect(rx, ry, rx + 2.5f, ry + 2.5f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * High-detail 256x256 realistic human head UV texture mapped to MeshBuilder.sphere().
     * Forward (+Z) aligns with u = 0.25 (face center x = 64 on 256px width).
     */
    fun createFaceTexture(): Int {
        val w = 256
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.rgb(218, 170, 136))

        // Natural facial lighting & cheekbone contour around center x=64, y=132
        paint.shader = RadialGradient(
            64f, 134f, 68f,
            intArrayOf(Color.rgb(236, 192, 158), Color.rgb(214, 166, 132), Color.rgb(180, 134, 102)),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(14f, 66f, 114f, 256f, paint)
        paint.shader = null

        // Layered realistic dark hair (crown, sides & back fade)
        paint.color = Color.rgb(28, 22, 18)
        canvas.drawRect(0f, 0f, 256f, 78f, paint)
        canvas.drawRect(108f, 68f, 256f, 186f, paint)
        canvas.drawRect(0f, 68f, 20f, 186f, paint)
        paint.color = Color.rgb(52, 42, 36)
        canvas.drawRect(20f, 74f, 108f, 84f, paint)

        // Detailed eyebrows
        paint.color = Color.rgb(32, 22, 16)
        paint.strokeWidth = 4.6f
        paint.strokeCap = Paint.Cap.ROUND
        paint.style = Paint.Style.STROKE
        canvas.drawLine(36f, 108f, 56f, 111f, paint)
        canvas.drawLine(72f, 111f, 92f, 108f, paint)

        // Eye socket ambient occlusion
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(65, 98, 58, 36)
        canvas.drawOval(34f, 112f, 58f, 130f, paint)
        canvas.drawOval(70f, 112f, 94f, 130f, paint)

        // Sclera & upper lash shadow
        paint.color = Color.rgb(242, 240, 236)
        canvas.drawOval(38f, 116f, 55f, 126f, paint)
        canvas.drawOval(73f, 116f, 90f, 126f, paint)

        // Detailed hazel-brown irises, dark pupils & catchlights
        paint.color = Color.rgb(66, 46, 30)
        canvas.drawCircle(46.5f, 121f, 4.4f, paint)
        canvas.drawCircle(81.5f, 121f, 4.4f, paint)
        paint.color = Color.rgb(14, 10, 8)
        canvas.drawCircle(46.5f, 121f, 2.2f, paint)
        canvas.drawCircle(81.5f, 121f, 2.2f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(48f, 119.5f, 1.1f, paint)
        canvas.drawCircle(83f, 119.5f, 1.1f, paint)

        // Nose bridge highlight & nostrils shadow
        paint.color = Color.argb(38, 255, 226, 200)
        canvas.drawRect(62f, 118f, 66f, 146f, paint)
        paint.color = Color.argb(95, 110, 62, 40)
        canvas.drawOval(56f, 146f, 72f, 154f, paint)

        // Tactical 5-o'clock jaw stubble
        paint.color = Color.argb(46, 34, 26, 22)
        canvas.drawRect(28f, 162f, 100f, 230f, paint)

        // Natural lips & expression line
        paint.color = Color.rgb(154, 94, 80)
        canvas.drawOval(52f, 168f, 76f, 176f, paint)
        paint.color = Color.rgb(88, 46, 38)
        paint.strokeWidth = 2f
        canvas.drawLine(52f, 172f, 76f, 172f, paint)

        return uploadBitmap(bmp, repeat = false)
    }

    fun createBuildingTexture(): Int {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(212, 208, 198))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(303)

        // High-detail concrete grain & panel joints
        for (i in 0 until 1200) {
            paint.color = if (rng.nextBoolean()) Color.argb(16, 0, 0, 0) else Color.argb(14, 255, 255, 255)
            val x = rng.nextFloat() * 256f
            val y = rng.nextFloat() * 256f
            canvas.drawRect(x, y, x + 4f, y + 4f, paint)
        }
        paint.color = Color.argb(55, 65, 62, 58)
        canvas.drawRect(0f, 122f, 256f, 130f, paint)
        canvas.drawRect(0f, 228f, 256f, 256f, paint)
        canvas.drawRect(126f, 0f, 129f, 256f, paint)

        // Two rows of reflective glass compound windows
        val winX = floatArrayOf(24f, 102f, 180f)
        val winY = floatArrayOf(28f, 150f)
        for (wy in winY) {
            for (wx in winX) {
                paint.color = Color.rgb(54, 58, 64)
                canvas.drawRect(wx - 4f, wy - 4f, wx + 46f, wy + 58f, paint)
                paint.shader = LinearGradient(
                    wx, wy, wx + 42f, wy + 54f,
                    Color.rgb(22, 36, 48), Color.rgb(74, 104, 130),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(wx, wy, wx + 42f, wy + 54f, paint)
                paint.shader = null
                paint.color = Color.argb(40, 220, 240, 255)
                canvas.drawLine(wx + 6f, wy + 6f, wx + 22f, wy + 24f, paint)
                paint.color = Color.rgb(44, 48, 52)
                canvas.drawRect(wx + 20f, wy, wx + 23f, wy + 54f, paint)
                canvas.drawRect(wx, wy + 25f, wx + 42f, wy + 28f, paint)
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createParachuteTexture(): Int {
        val bmp = Bitmap.createBitmap(128, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()
        val colors = intArrayOf(
            Color.rgb(225, 62, 48),
            Color.rgb(245, 238, 224),
            Color.rgb(245, 168, 32),
            Color.rgb(245, 238, 224)
        )
        val stripeW = 128f / 8f
        for (i in 0 until 8) {
            paint.color = colors[i % colors.size]
            canvas.drawRect(i * stripeW, 0f, (i + 1) * stripeW, 64f, paint)
        }
        paint.color = Color.argb(45, 0, 0, 0)
        for (i in 0 until 8) {
            canvas.drawLine(i * stripeW, 0f, i * stripeW, 64f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createMapGroundTexture(mapIndex: Int): Int {
        val cfg = GameCatalog.MAPS[mapIndex.coerceIn(0, GameCatalog.MAPS.lastIndex)]
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(GameCatalog.parseColorInt(cfg.groundHex))

        val rng = Random(mapIndex * 1009 + 42)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 3200) {
            paint.color = if (rng.nextBoolean()) Color.argb(22, 0, 0, 0) else Color.argb(18, 255, 255, 255)
            val x = rng.nextFloat() * 512f
            val y = rng.nextFloat() * 512f
            val sz = 2f + rng.nextFloat() * 7f
            canvas.drawRect(x, y, x + sz, y + sz, paint)
        }

        // Rich dirt / stone / snow variation patches
        for (i in 0 until 75) {
            paint.color = if (mapIndex == 2) Color.argb(24, 210, 228, 242) else Color.argb(24, 68, 54, 38)
            canvas.drawCircle(rng.nextFloat() * 512f, rng.nextFloat() * 512f, 10f + rng.nextFloat() * 24f, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.8f
        val hsv = FloatArray(3)
        for (i in 0 until 1300) {
            hsv[0] = cfg.hueMin + rng.nextFloat() * (cfg.hueMax - cfg.hueMin)
            hsv[1] = 0.56f
            hsv[2] = 0.24f + rng.nextFloat() * 0.30f
            paint.color = Color.HSVToColor(175, hsv)
            val x = rng.nextFloat() * 512f
            val y = rng.nextFloat() * 512f
            canvas.drawLine(x, y, x + (rng.nextFloat() * 7f - 3.5f), y - (5f + rng.nextFloat() * 7f), paint)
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

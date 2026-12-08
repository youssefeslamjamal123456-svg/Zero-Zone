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
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(232, 232, 228))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Subtle Multicam / ripstop tactical fabric grain + fold creases
        val rng = Random(77)
        for (i in 0 until 26) {
            paint.color = if (i % 2 == 0) Color.argb(18, 45, 48, 38) else Color.argb(14, 255, 255, 250)
            canvas.drawCircle(rng.nextFloat() * 256f, rng.nextFloat() * 256f, 12f + rng.nextFloat() * 28f, paint)
        }
        for (y in 0 until 256 step 4) {
            paint.color = Color.argb(16, 0, 0, 0)
            canvas.drawLine(0f, y.toFloat(), 256f, y.toFloat(), paint)
        }
        for (x in 0 until 256 step 4) {
            paint.color = Color.argb(14, 0, 0, 0)
            canvas.drawLine(x.toFloat(), 0f, x.toFloat(), 256f, paint)
        }
        // Subtle cloth fold creases & stitch seams
        paint.color = Color.argb(26, 20, 20, 18)
        paint.strokeWidth = 2.2f
        canvas.drawLine(0f, 128f, 256f, 128f, paint)
        canvas.drawLine(128f, 0f, 128f, 256f, paint)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createSkinTexture(): Int {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, 128f,
            intArrayOf(Color.rgb(228, 182, 148), Color.rgb(212, 164, 130), Color.rgb(196, 148, 116)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 128f, 128f, paint)
        paint.shader = null
        val rng = Random(91)
        for (i in 0 until 240) {
            paint.color = if (rng.nextBoolean()) Color.argb(10, 110, 62, 38) else Color.argb(9, 255, 224, 198)
            canvas.drawCircle(rng.nextFloat() * 128f, rng.nextFloat() * 128f, 1.5f + rng.nextFloat() * 2f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Photorealistic 512x512 human head UV texture mapped to MeshBuilder.sphere().
     * Forward (+Z) aligns with u = 0.25 (face center x = 128 on 512px width).
     */
    fun createFaceTexture(): Int {
        val w = 512
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.rgb(212, 164, 130))

        // Forehead, nose-bridge & cheekbone warm subsurface lighting around x=128, y=268
        paint.shader = RadialGradient(
            128f, 266f, 138f,
            intArrayOf(Color.rgb(238, 194, 160), Color.rgb(214, 166, 132), Color.rgb(174, 128, 96)),
            floatArrayOf(0f, 0.60f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(24f, 132f, 232f, 512f, paint)
        paint.shader = null

        // Subtle temple & jawline contours
        paint.color = Color.argb(32, 120, 72, 46)
        canvas.drawOval(34f, 230f, 72f, 360f, paint)
        canvas.drawOval(184f, 230f, 222f, 360f, paint)

        // Realistic dark textured hair crown + tapered fade sides & back
        paint.color = Color.rgb(26, 20, 17)
        canvas.drawRect(0f, 0f, 512f, 152f, paint)
        canvas.drawRect(216f, 136f, 512f, 376f, paint)
        canvas.drawRect(0f, 136f, 40f, 376f, paint)
        val rng = Random(44)
        paint.strokeWidth = 2.4f
        for (i in 0 until 240) {
            paint.color = if (rng.nextBoolean()) Color.rgb(44, 34, 28) else Color.rgb(18, 14, 12)
            val hx = rng.nextFloat() * 512f
            val hy = rng.nextFloat() * 148f
            canvas.drawLine(hx, hy, hx + rng.nextFloat() * 12f - 6f, hy + 22f, paint)
        }
        // Natural hairline fade
        paint.color = Color.rgb(50, 40, 34)
        canvas.drawRect(40f, 146f, 216f, 164f, paint)

        // Natural sculpted eyebrows (individual hair feel)
        paint.color = Color.rgb(30, 21, 16)
        paint.strokeWidth = 7.5f
        paint.strokeCap = Paint.Cap.ROUND
        paint.style = Paint.Style.STROKE
        canvas.drawLine(72f, 216f, 114f, 222f, paint)
        canvas.drawLine(142f, 222f, 184f, 216f, paint)

        // Deep eye socket shading
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(72, 94, 54, 34)
        canvas.drawOval(68f, 224f, 116f, 260f, paint)
        canvas.drawOval(140f, 224f, 188f, 260f, paint)

        // Sclera + upper lash crease
        paint.color = Color.rgb(244, 242, 238)
        canvas.drawOval(76f, 232f, 111f, 252f, paint)
        canvas.drawOval(145f, 232f, 180f, 252f, paint)

        // Detailed hazel-amber iris + dark limbal ring + pupil + catchlights
        for (ex in floatArrayOf(93.5f, 162.5f)) {
            paint.color = Color.rgb(42, 28, 18)
            canvas.drawCircle(ex, 242f, 9.2f, paint)
            paint.color = Color.rgb(86, 60, 38)
            canvas.drawCircle(ex, 242f, 7.6f, paint)
            paint.color = Color.rgb(14, 10, 8)
            canvas.drawCircle(ex, 242f, 4.2f, paint)
            paint.color = Color.WHITE
            canvas.drawCircle(ex + 2.6f, 239.2f, 2.1f, paint)
        }
        // Upper eyelid crease lines
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.2f
        paint.color = Color.rgb(52, 32, 22)
        canvas.drawArc(74f, 228f, 113f, 256f, 185f, 170f, false, paint)
        canvas.drawArc(143f, 228f, 182f, 256f, 185f, 170f, false, paint)

        // Nose bridge highlight & natural shadow beneath tip
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(44, 255, 228, 202)
        canvas.drawRect(124f, 236f, 132f, 294f, paint)
        paint.color = Color.argb(95, 110, 62, 40)
        canvas.drawOval(112f, 292f, 144f, 308f, paint)

        // Natural 5-o'clock jaw stubble speckles
        for (i in 0 until 450) {
            paint.color = Color.argb(38, 30, 22, 18)
            val sx = 56f + rng.nextFloat() * 144f
            val sy = 324f + rng.nextFloat() * 136f
            canvas.drawCircle(sx, sy, 1.3f, paint)
        }

        // Natural lips & expression line
        paint.color = Color.rgb(154, 96, 82)
        canvas.drawOval(104f, 336f, 152f, 354f, paint)
        paint.color = Color.rgb(88, 46, 38)
        paint.strokeWidth = 3.2f
        canvas.drawLine(104f, 345f, 152f, 345f, paint)

        return uploadBitmap(bmp, repeat = false)
    }

    /**
     * Lush transparent RGBA wild grass cluster texture with curved blades, root occlusion & varied highlights.
     */
    fun createGrassTuftTexture(mapIndex: Int): Int {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(mapIndex * 313 + 7)

        for (i in 0 until 38) {
            val baseX = 16f + rng.nextFloat() * 224f
            val height = 115f + rng.nextFloat() * 128f
            val tipX = baseX + (rng.nextFloat() - 0.5f) * 68f
            val midX = (baseX + tipX) * 0.5f + (rng.nextFloat() - 0.5f) * 26f
            val halfW = 3.5f + rng.nextFloat() * 5.2f

            val baseCol: Int
            val tipCol: Int
            when (mapIndex.coerceIn(0, 2)) {
                1 -> { // Miramar dry scrub & golden desert reeds
                    baseCol = Color.rgb(78, 74, 40)
                    tipCol = Color.rgb(172, 152, 86)
                }
                2 -> { // Vikendi pine-olive alpine grass with frost tips
                    baseCol = Color.rgb(46, 68, 48)
                    tipCol = Color.rgb(168, 190, 174)
                }
                else -> { // Erangel lush meadow olive-emerald grass
                    baseCol = Color.rgb(34, 68, 28)
                    tipCol = if (i % 5 == 0) Color.rgb(156, 166, 74) else Color.rgb(94, 152, 54)
                }
            }

            paint.shader = LinearGradient(
                baseX, 256f, tipX, 256f - height,
                baseCol, tipCol, Shader.TileMode.CLAMP
            )
            val blade = Path().apply {
                moveTo(baseX - halfW, 256f)
                quadTo(midX - halfW * 0.4f, 256f - height * 0.55f, tipX, 256f - height)
                quadTo(midX + halfW * 0.4f, 256f - height * 0.55f, baseX + halfW, 256f)
                close()
            }
            canvas.drawPath(blade, paint)
        }
        paint.shader = null
        return uploadBitmap(bmp, repeat = false)
    }

    fun createRockTexture(): Int {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(185, 182, 176))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(404)
        for (i in 0 until 900) {
            paint.color = if (rng.nextBoolean()) Color.argb(28, 40, 38, 36) else Color.argb(24, 240, 238, 230)
            val rx = rng.nextFloat() * 256f
            val ry = rng.nextFloat() * 256f
            canvas.drawOval(rx, ry, rx + 8f + rng.nextFloat() * 14f, ry + 3f + rng.nextFloat() * 6f, paint)
        }
        paint.color = Color.argb(40, 30, 28, 26)
        paint.strokeWidth = 2f
        for (i in 0 until 18) {
            val y = rng.nextFloat() * 256f
            canvas.drawLine(0f, y, 256f, y + rng.nextFloat() * 30f - 15f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createBarkTexture(): Int {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(142, 114, 88))
        val paint = Paint()
        val rng = Random(515)
        for (i in 0 until 90) {
            paint.color = if (rng.nextBoolean()) Color.argb(46, 38, 24, 14) else Color.argb(28, 195, 162, 130)
            val x = rng.nextFloat() * 128f
            paint.strokeWidth = 1.5f + rng.nextFloat() * 3f
            canvas.drawLine(x, 0f, x + rng.nextFloat() * 8f - 4f, 128f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createAsphaltTexture(): Int {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(54, 56, 58))
        val paint = Paint()
        val rng = Random(616)
        for (i in 0 until 2200) {
            paint.color = if (rng.nextBoolean()) Color.argb(26, 20, 20, 20) else Color.argb(20, 140, 142, 146)
            val x = rng.nextFloat() * 256f
            val y = rng.nextFloat() * 256f
            canvas.drawRect(x, y, x + 2.5f, y + 2.5f, paint)
        }
        // Subtle road tire wear + yellow dashed center stripe
        paint.color = Color.argb(28, 30, 32, 34)
        canvas.drawRect(44f, 0f, 84f, 256f, paint)
        canvas.drawRect(172f, 0f, 212f, 256f, paint)
        paint.color = Color.rgb(218, 178, 56)
        canvas.drawRect(123f, 20f, 133f, 108f, paint)
        canvas.drawRect(123f, 148f, 133f, 236f, paint)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createContainerTexture(): Int {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(220, 222, 224))
        val paint = Paint()
        for (x in 0 until 256 step 16) {
            paint.color = Color.argb(54, 30, 32, 34)
            canvas.drawRect(x.toFloat(), 0f, x + 6f, 256f, paint)
            paint.color = Color.argb(30, 255, 255, 255)
            canvas.drawRect(x + 6f, 0f, x + 9f, 256f, paint)
        }
        paint.color = Color.argb(48, 30, 30, 30)
        canvas.drawRect(0f, 0f, 256f, 16f, paint)
        canvas.drawRect(0f, 240f, 256f, 256f, paint)
        return uploadBitmap(bmp, repeat = true)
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

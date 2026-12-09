package com.example.engine3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import com.example.game.GameCatalog
import com.example.game.SkinItem
import kotlin.random.Random

object TextureFactory {

    private fun decodeMutablePot(context: Context, resId: Int, potSize: Int = 1024): Bitmap {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val raw = BitmapFactory.decodeResource(context.resources, resId, opts)
        return if (raw.width == potSize && raw.height == potSize && raw.isMutable) {
            raw
        } else {
            val s = Bitmap.createScaledBitmap(raw, potSize, potSize, true)
            if (s != raw) raw.recycle()
            if (s.isMutable) s else s.copy(Bitmap.Config.ARGB_8888, true).also { s.recycle() }
        }
    }

    fun createWhiteTexture(): Int {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return uploadBitmap(bmp, repeat = false)
    }

    /**
     * Real Cordura / tactical ripstop military uniform weave photo texture.
     */
    fun createFabricTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_tactical_uniform_1796822910530, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real forged parkerized gunmetal firearm steel photo texture.
     */
    fun createGunmetalTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_gunmetal_1796822908590, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real oiled walnut rifle stock wood grain photo texture.
     */
    fun createWoodStockTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_wood_stock_1796822912041, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real weathered painted military SUV & tactical vehicle steel panel photo texture.
     */
    fun createSuvMetalTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_suv_metal_1796822908597, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Seamless 512x512 real human skin texture sampled directly from the photographic portrait
     * so neck, ears, forearms, and first-person hands share natural human pores & complexion.
     */
    fun createSkinTexture(context: Context): Int {
        val src = decodeMutablePot(context, R.drawable.img_tex_human_face_1796822910335, 1024)
        // Extract clean human skin patch from right cheek/neck bridge (free of hair/stubble)
        val patch = Bitmap.createBitmap(src, 360, 440, 128, 128)
        val mirrored = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val mc = Canvas(mirrored)
        mc.drawBitmap(patch, 0f, 0f, null)
        mc.save()
        mc.scale(-1f, 1f, 192f, 64f)
        mc.drawBitmap(patch, 128f, 0f, null)
        mc.restore()
        mc.save()
        mc.scale(1f, -1f, 64f, 192f)
        mc.drawBitmap(patch, 0f, 128f, null)
        mc.restore()
        mc.save()
        mc.scale(-1f, -1f, 192f, 192f)
        mc.drawBitmap(patch, 128f, 128f, null)
        mc.restore()

        val out = Bitmap.createScaledBitmap(mirrored, 512, 512, true)
        src.recycle()
        patch.recycle()
        mirrored.recycle()
        return uploadBitmap(out, repeat = true)
    }

    /**
     * Photorealistic 1024x1024 human head equirectangular UV built directly from a real human portrait photo
     * (`img_tex_human_face`), with forward face aligned cleanly to u = 0.25 (x = 256) on anatomicalHead()
     * and seamless sampled real hair & skin wrap across crown, sides, and back of head.
     */
    fun createFaceTexture(context: Context): Int {
        val sz = 1024
        val portrait = decodeMutablePot(context, R.drawable.img_tex_human_face_1796822910335, sz)

        // Sample average natural skin tone from forehead & cheek and natural hair color from scalp
        val skinSample = portrait.getPixel(410, 480)
        val neckSample = portrait.getPixel(512, 820)
        val hairSample = portrait.getPixel(512, 130)

        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Base skin wrap tinted seamlessly to the real photo's cheek/neck warmth
        paint.shader = LinearGradient(
            0f, 280f, 0f, sz.toFloat(),
            skinSample, neckSample, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), paint)
        paint.shader = null

        // 2. Real photographed hair patch tiled across top crown & back/sides of skull
        val hairPatch = Bitmap.createBitmap(portrait, 412, 95, 200, 120)
        val hairCanvasRect = Rect(0, 0, sz, 340)
        canvas.drawBitmap(hairPatch, null, hairCanvasRect, paint)
        // Side & back hair fade around u = 0..0.09 and u = 0.41..1.0
        canvas.drawBitmap(hairPatch, null, Rect(415, 260, sz, 760), paint)
        canvas.drawBitmap(hairPatch, null, Rect(0, 260, 96, 760), paint)
        // Darken back scalp subtly for natural hair depth
        paint.color = Color.argb(65, Color.red(hairSample) / 3, Color.green(hairSample) / 3, Color.blue(hairSample) / 3)
        canvas.drawRect(0f, 0f, sz.toFloat(), 250f, paint)
        hairPatch.recycle()

        // 3. Soft feathered overlay of the actual human face portrait centered onto u = 0.25 (x = 256)
        val faceLayer = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val fc = Canvas(faceLayer)
        val srcFace = Rect(245, 50, 779, 808) // trims outer backdrop, preserves hairline -> brow -> eyes -> nose -> chin
        val dstFace = Rect(82, 143, 430, 922) // aligns eyes cleanly at v ~ 0.489, nose tip at 0.64, chin at 0.86
        fc.drawBitmap(portrait, srcFace, dstFace, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        // Feathered oval alpha mask so face blends seamlessly with zero visible border seams
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = RadialGradient(
                256f, 525f, 256f,
                intArrayOf(Color.BLACK, Color.BLACK, Color.argb(190, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 0.78f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        fc.save()
        fc.scale(0.76f, 1.54f, 256f, 525f)
        fc.drawCircle(256f, 525f, 256f, maskPaint)
        fc.restore()

        canvas.drawBitmap(faceLayer, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))

        portrait.recycle()
        faceLayer.recycle()
        return uploadBitmap(bmp, repeat = false)
    }

    /**
     * Dense 512x512 transparent RGBA wild grass cluster with root AO, curved blades & clover tips.
     */
    fun createGrassTuftTexture(mapIndex: Int): Int {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(mapIndex * 313 + 7)
        val m = mapIndex.coerceIn(0, 2)

        for (i in 0 until 54) {
            val baseX = 28f + rng.nextFloat() * 456f
            val height = 210f + rng.nextFloat() * 278f
            val tipX = baseX + (rng.nextFloat() - 0.5f) * 140f
            val midX = (baseX + tipX) * 0.5f + (rng.nextFloat() - 0.5f) * 52f
            val halfW = 6.5f + rng.nextFloat() * 9.5f

            val baseCol: Int
            val tipCol: Int
            when (m) {
                1 -> {
                    baseCol = Color.rgb(66, 62, 32)
                    tipCol = Color.rgb(178, 156, 86)
                }
                2 -> {
                    baseCol = Color.rgb(38, 60, 40)
                    tipCol = Color.rgb(178, 198, 184)
                }
                else -> {
                    baseCol = Color.rgb(24, 54, 18)
                    tipCol = when {
                        i % 7 == 0 -> Color.rgb(164, 174, 72)
                        i % 3 == 0 -> Color.rgb(106, 168, 60)
                        else -> Color.rgb(78, 138, 44)
                    }
                }
            }

            paint.shader = LinearGradient(
                baseX, sz.toFloat(), tipX, sz - height,
                baseCol, tipCol, Shader.TileMode.CLAMP
            )
            val blade = Path().apply {
                moveTo(baseX - halfW, sz.toFloat())
                quadTo(midX - halfW * 0.35f, sz - height * 0.55f, tipX, sz - height)
                quadTo(midX + halfW * 0.35f, sz - height * 0.55f, baseX + halfW, sz.toFloat())
                close()
            }
            canvas.drawPath(blade, paint)

            if (i % 4 == 0) {
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f
                paint.color = Color.argb(72, 225, 240, 170)
                val rib = Path().apply {
                    moveTo(baseX, sz.toFloat())
                    quadTo(midX, sz - height * 0.55f, tipX, sz - height + 10f)
                }
                canvas.drawPath(rib, paint)
                paint.style = Paint.Style.FILL
            }
        }
        paint.shader = null
        return uploadBitmap(bmp, repeat = false)
    }

    /**
     * Opaque 512x512 dense overlapping leaf clusters for lush 3D tree canopy crowns.
     */
    fun createCanopyTexture(mapIndex: Int): Int {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val m = mapIndex.coerceIn(0, 2)
        val baseColor = when (m) {
            1 -> Color.rgb(112, 118, 66)
            2 -> Color.rgb(42, 74, 52)
            else -> Color.rgb(46, 94, 38)
        }
        canvas.drawColor(baseColor)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(mapIndex * 409 + 19)
        for (i in 0 until 780) {
            val shade = rng.nextFloat()
            paint.color = when (m) {
                1 -> if (shade < 0.4f) Color.rgb(74, 78, 40) else Color.rgb(148, 152, 92)
                2 -> if (shade < 0.45f) Color.rgb(24, 48, 34) else if (shade > 0.85f) Color.rgb(185, 206, 214) else Color.rgb(66, 108, 76)
                else -> if (shade < 0.42f) Color.rgb(26, 62, 22) else if (shade > 0.82f) Color.rgb(114, 168, 66) else Color.rgb(66, 126, 48)
            }
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val rx = 12f + rng.nextFloat() * 18f
            val ry = 7f + rng.nextFloat() * 12f
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(rng.nextFloat() * 180f)
            canvas.drawOval(-rx, -ry, rx, ry, paint)
            canvas.restore()
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createRockTexture(): Int {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(184, 180, 174))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(404)
        for (i in 0 until 2600) {
            paint.color = if (rng.nextBoolean()) Color.argb(30, 38, 36, 34) else Color.argb(24, 242, 240, 232)
            val rx = rng.nextFloat() * sz
            val ry = rng.nextFloat() * sz
            canvas.drawOval(rx, ry, rx + 10f + rng.nextFloat() * 24f, ry + 4f + rng.nextFloat() * 10f, paint)
        }
        paint.color = Color.argb(48, 28, 26, 24)
        paint.strokeWidth = 3f
        for (i in 0 until 32) {
            val y = rng.nextFloat() * sz
            canvas.drawLine(0f, y, sz.toFloat(), y + rng.nextFloat() * 54f - 27f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createBarkTexture(): Int {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(136, 108, 82))
        val paint = Paint()
        val rng = Random(515)
        for (i in 0 until 280) {
            paint.color = if (rng.nextBoolean()) Color.argb(54, 34, 22, 12) else Color.argb(34, 198, 166, 132)
            val x = rng.nextFloat() * sz
            paint.strokeWidth = 3f + rng.nextFloat() * 7f
            canvas.drawLine(x, 0f, x + rng.nextFloat() * 18f - 9f, sz.toFloat(), paint)
        }
        paint.color = Color.argb(36, 48, 66, 32)
        for (i in 0 until 24) {
            canvas.drawCircle(rng.nextFloat() * sz, rng.nextFloat() * sz, 10f + rng.nextFloat() * 20f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createAsphaltTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_asphalt_road_1796821873860, 1024)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.argb(38, 18, 20, 22)
        canvas.drawRect(190f, 0f, 340f, 1024f, paint)
        canvas.drawRect(684f, 0f, 834f, 1024f, paint)

        paint.color = Color.argb(215, 224, 182, 58)
        canvas.drawRect(496f, 48f, 528f, 420f, paint)
        canvas.drawRect(496f, 560f, 528f, 932f, paint)

        paint.color = Color.argb(175, 228, 228, 224)
        canvas.drawRect(42f, 0f, 64f, 1024f, paint)
        canvas.drawRect(960f, 0f, 982f, 1024f, paint)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createContainerTexture(): Int {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(218, 220, 222))
        val paint = Paint()
        for (x in 0 until sz step 32) {
            paint.color = Color.argb(62, 28, 30, 32)
            canvas.drawRect(x.toFloat(), 0f, x + 12f, sz.toFloat(), paint)
            paint.color = Color.argb(36, 255, 255, 255)
            canvas.drawRect(x + 12f, 0f, x + 18f, sz.toFloat(), paint)
        }
        paint.color = Color.argb(56, 30, 30, 30)
        canvas.drawRect(0f, 0f, sz.toFloat(), 28f, paint)
        canvas.drawRect(0f, sz - 28f, sz.toFloat(), sz.toFloat(), paint)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createBuildingTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_concrete_building_1796821874102, 1024)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.color = Color.argb(72, 48, 46, 42)
        canvas.drawRect(0f, 488f, 1024f, 514f, paint)
        canvas.drawRect(0f, 916f, 1024f, 1024f, paint)
        paint.color = Color.argb(46, 52, 50, 46)
        canvas.drawRect(506f, 0f, 518f, 1024f, paint)

        val winX = floatArrayOf(92f, 404f, 716f)
        val winY = floatArrayOf(112f, 598f)
        for (wy in winY) {
            for (wx in winX) {
                paint.color = Color.rgb(52, 56, 62)
                canvas.drawRect(wx - 14f, wy - 14f, wx + 186f, wy + 234f, paint)
                paint.color = Color.rgb(122, 118, 110)
                canvas.drawRect(wx - 22f, wy + 228f, wx + 194f, wy + 252f, paint)
                paint.shader = LinearGradient(
                    wx, wy, wx + 172f, wy + 220f,
                    Color.rgb(20, 34, 48), Color.rgb(82, 118, 146),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(wx, wy, wx + 172f, wy + 220f, paint)
                paint.shader = null
                paint.color = Color.argb(48, 225, 244, 255)
                paint.strokeWidth = 6f
                canvas.drawLine(wx + 24f, wy + 24f, wx + 92f, wy + 96f, paint)
                paint.color = Color.rgb(42, 46, 50)
                canvas.drawRect(wx + 80f, wy, wx + 92f, wy + 220f, paint)
                canvas.drawRect(wx, wy + 102f, wx + 172f, wy + 114f, paint)
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createParachuteTexture(): Int {
        val bmp = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()
        val colors = intArrayOf(
            Color.rgb(225, 62, 48),
            Color.rgb(245, 238, 224),
            Color.rgb(245, 168, 32),
            Color.rgb(245, 238, 224)
        )
        val stripeW = 256f / 8f
        for (i in 0 until 8) {
            paint.color = colors[i % colors.size]
            canvas.drawRect(i * stripeW, 0f, (i + 1) * stripeW, 128f, paint)
        }
        paint.color = Color.argb(45, 0, 0, 0)
        for (i in 0 until 8) {
            canvas.drawLine(i * stripeW, 0f, i * stripeW, 128f, paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createMapGroundTexture(context: Context, mapIndex: Int): Int {
        if (mapIndex == 0) {
            val bmp = decodeMutablePot(context, R.drawable.img_tex_grass_meadow_1796821873733, 1024)
            return uploadBitmap(bmp, repeat = true)
        }

        val cfg = GameCatalog.MAPS[mapIndex.coerceIn(0, GameCatalog.MAPS.lastIndex)]
        val sz = 1024
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(GameCatalog.parseColorInt(cfg.groundHex))

        val rng = Random(mapIndex * 1009 + 42)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 7500) {
            paint.color = if (rng.nextBoolean()) Color.argb(24, 0, 0, 0) else Color.argb(20, 255, 255, 255)
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            val s = 3f + rng.nextFloat() * 12f
            canvas.drawRect(x, y, x + s, y + s, paint)
        }

        for (i in 0 until 150) {
            paint.color = if (mapIndex == 2) Color.argb(28, 214, 232, 246) else Color.argb(26, 86, 66, 44)
            canvas.drawCircle(rng.nextFloat() * sz, rng.nextFloat() * sz, 18f + rng.nextFloat() * 44f, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.6f
        val hsv = FloatArray(3)
        for (i in 0 until 2600) {
            hsv[0] = cfg.hueMin + rng.nextFloat() * (cfg.hueMax - cfg.hueMin)
            hsv[1] = 0.56f
            hsv[2] = 0.24f + rng.nextFloat() * 0.30f
            paint.color = Color.HSVToColor(180, hsv)
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            canvas.drawLine(x, y, x + (rng.nextFloat() * 14f - 7f), y - (10f + rng.nextFloat() * 14f), paint)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    fun createWeaponPatternTexture(skin: SkinItem): Int {
        val pattern = skin.pattern ?: return 0
        val colA = GameCatalog.parseColorInt(skin.colorA, Color.WHITE)
        val colB = GameCatalog.parseColorInt(skin.colorB ?: "#222222", Color.DKGRAY)
        val colC = GameCatalog.parseColorInt(skin.colorC ?: "#ffffff", Color.WHITE)

        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(colA)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(skin.id.hashCode())

        when (pattern) {
            "gradient" -> {
                paint.shader = LinearGradient(0f, 0f, sz.toFloat(), 0f, colA, colB, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), paint)
            }
            "stripes" -> {
                paint.color = colB
                var i = -256f
                while (i < 256f) {
                    canvas.save()
                    canvas.translate(i, 0f)
                    canvas.rotate(34f)
                    canvas.drawRect(0f, -80f, 28f, 480f, paint)
                    canvas.restore()
                    i += 64f
                }
                paint.color = colC
                canvas.drawRect(0f, 112f, 256f, 132f, paint)
            }
            "scales" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 6f
                paint.color = colB
                for (y in 0 until 288 step 48) {
                    val shift = ((y / 48) % 2) * 32
                    for (x in shift until 288 step 64) {
                        canvas.drawArc(x - 32f, y - 32f, x + 32f, y + 32f, 0f, 180f, false, paint)
                    }
                }
                paint.style = Paint.Style.FILL
                paint.color = colC
                canvas.drawRect(0f, 0f, 256f, 16f, paint)
            }
            "ornate" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 6f
                paint.color = colC
                for (x in 0 until 256 step 64) {
                    canvas.drawRect(x + 8f, 40f, x + 56f, 216f, paint)
                    canvas.drawLine(x + 32f, 40f, x + 32f, 216f, paint)
                }
                paint.style = Paint.Style.FILL
                paint.color = colB
                canvas.drawRect(0f, 0f, 256f, 32f, paint)
                canvas.drawRect(0f, 224f, 256f, 256f, paint)
            }
            else -> {
                if (pattern == "flame") {
                    paint.shader = LinearGradient(
                        0f, 256f, 0f, 0f,
                        intArrayOf(colA, colB, colC),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, 256f, 256f, paint)
                    paint.shader = null
                }
                for (i in 0 until 44) {
                    paint.color = if (rng.nextBoolean()) colB else colC
                    val x = rng.nextFloat() * 256f
                    val y = rng.nextFloat() * 256f
                    if (pattern == "ice") {
                        val path = Path().apply {
                            moveTo(x, y)
                            lineTo(x + rng.nextFloat() * 96f - 48f, y + rng.nextFloat() * 96f - 48f)
                            lineTo(x + rng.nextFloat() * 96f - 48f, y + rng.nextFloat() * 96f - 48f)
                            close()
                        }
                        canvas.drawPath(path, paint)
                    } else {
                        val rad = 8f + rng.nextFloat() * (if (pattern == "camo") 26f else 12f)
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
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return texId
    }
}

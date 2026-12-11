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

    private var gpuCapsChecked = false
    private var maxTexSize = 2048
    private var maxAniso = 1f

    private fun resolveGpuCaps() {
        if (gpuCapsChecked) return
        gpuCapsChecked = true
        val maxBuf = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxBuf, 0)
        if (maxBuf[0] >= 512) {
            maxTexSize = maxBuf[0].coerceIn(1024, 4096)
        }
        val exts = GLES20.glGetString(GLES20.GL_EXTENSIONS) ?: ""
        if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
            val buf = FloatArray(1)
            GLES20.glGetFloatv(0x84FF, buf, 0) // GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT
            maxAniso = buf[0].coerceIn(1f, 8f)
        }
    }

    private fun highResPot(desired: Int = 2048): Int {
        resolveGpuCaps()
        return desired.coerceAtMost(maxTexSize)
    }

    private fun decodeMutablePot(context: Context, resId: Int, potSize: Int = 1024): Bitmap {
        val target = highResPot(potSize)
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val raw = BitmapFactory.decodeResource(context.resources, resId, opts)
        return if (raw.width == target && raw.height == target && raw.isMutable) {
            raw
        } else {
            val s = Bitmap.createScaledBitmap(raw, target, target, true)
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
     * Real Cordura / tactical ripstop military uniform weave photo texture (2K).
     */
    fun createFabricTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_tactical_uniform_1796822910530, 2048)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real ballistic Kevlar weave & ceramic tactical armor plate texture for vests, helmets, and pouches (2K).
     */
    fun createArmorTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_tactical_armor_1796924014554, 2048)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real weathered military airdrop supply crate steel & rivet texture.
     */
    fun createSupplyCrateTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_supply_crate_1796924014823, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real forged parkerized gunmetal firearm steel photo texture (2K).
     */
    fun createGunmetalTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_gunmetal_1796822908590, 2048)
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
     * Real weathered painted military SUV & tactical vehicle steel panel photo texture (2K).
     */
    fun createSuvMetalTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_suv_metal_1796822908597, 2048)
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Seamless brushed brass cartridge texture extracted cleanly from the .308 cartridge albedo sheet,
     * subtly modulated by the uploaded .308 Ambient Occlusion map for realistic metallic depth.
     */
    fun createBrassTexture(context: Context): Int {
        val src = decodeMutablePot(context, R.drawable.tex_brass_308_albedo, 512)
        val aoSrc = decodeMutablePot(context, R.drawable.tex_brass_308_ao, 512)
        val patch = Bitmap.createBitmap(src, 268, 252, 116, 152)
        val aoPatch = Bitmap.createBitmap(aoSrc, 268, 252, 116, 152)
        val px = IntArray(116 * 152)
        val aoPx = IntArray(116 * 152)
        patch.getPixels(px, 0, 116, 0, 0, 116, 152)
        aoPatch.getPixels(aoPx, 0, 116, 0, 0, 116, 152)
        for (i in px.indices) {
            val c = px[i]
            val ao = 0.72f + 0.28f * ((aoPx[i] and 0xFF) / 255f)
            val r = (Color.red(c) * ao).toInt().coerceIn(0, 255)
            val g = (Color.green(c) * ao).toInt().coerceIn(0, 255)
            val b = (Color.blue(c) * ao).toInt().coerceIn(0, 255)
            px[i] = Color.rgb(r, g, b)
        }
        patch.setPixels(px, 0, 116, 0, 0, 116, 152)
        aoSrc.recycle()
        aoPatch.recycle()

        val mirrored = Bitmap.createBitmap(232, 304, Bitmap.Config.ARGB_8888)
        val mc = Canvas(mirrored)
        mc.drawBitmap(patch, 0f, 0f, null)
        mc.save()
        mc.scale(-1f, 1f, 174f, 76f)
        mc.drawBitmap(patch, 116f, 0f, null)
        mc.restore()
        mc.save()
        mc.scale(1f, -1f, 58f, 228f)
        mc.drawBitmap(patch, 0f, 152f, null)
        mc.restore()
        mc.save()
        mc.scale(-1f, -1f, 174f, 228f)
        mc.drawBitmap(patch, 116f, 152f, null)
        mc.restore()

        val out = Bitmap.createScaledBitmap(mirrored, 512, 512, true)
        src.recycle()
        patch.recycle()
        mirrored.recycle()
        return uploadBitmap(out, repeat = true)
    }

    /**
     * Seamless fabric swatch extracted cleanly from any uploaded 512x512 character outfit atlas.
     */
    fun createOutfitFabricTexture(
        context: Context,
        resId: Int,
        cropX: Int,
        cropY: Int,
        cropW: Int,
        cropH: Int
    ): Int {
        val src = decodeMutablePot(context, resId, 512)
        val sx = cropX.coerceIn(0, 500)
        val sy = cropY.coerceIn(0, 500)
        val sw = cropW.coerceIn(8, 512 - sx)
        val sh = cropH.coerceIn(8, 512 - sy)
        val patch = Bitmap.createBitmap(src, sx, sy, sw, sh)
        val mirrored = Bitmap.createBitmap(sw * 2, sh * 2, Bitmap.Config.ARGB_8888)
        val mc = Canvas(mirrored)
        mc.drawBitmap(patch, 0f, 0f, null)
        mc.save()
        mc.scale(-1f, 1f, sw * 1.5f, sh * 0.5f)
        mc.drawBitmap(patch, sw.toFloat(), 0f, null)
        mc.restore()
        mc.save()
        mc.scale(1f, -1f, sw * 0.5f, sh * 1.5f)
        mc.drawBitmap(patch, 0f, sh.toFloat(), null)
        mc.restore()
        mc.save()
        mc.scale(-1f, -1f, sw * 1.5f, sh * 1.5f)
        mc.drawBitmap(patch, sw.toFloat(), sh.toFloat(), null)
        mc.restore()

        val out = Bitmap.createScaledBitmap(mirrored, 512, 512, true)
        src.recycle()
        patch.recycle()
        mirrored.recycle()
        return uploadBitmap(out, repeat = true)
    }

    /**
     * Seamless dark tactical cargo & boot nylon weave texture sampled from character outfit atlas.
     */
    fun createCargoFabricTexture(context: Context): Int =
        createOutfitFabricTexture(context, R.drawable.tex_tactical_cargo_atlas, 132, 146, 44, 58)

    /**
     * Seamless 1024x1024 real human skin texture sampled directly from the photographic portrait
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

        val outSz = highResPot(1024)
        val out = Bitmap.createScaledBitmap(mirrored, outSz, outSz, true)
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

        // 2. Real photographed hair patch tiled cleanly across top crown, temples, and back of skull
        val hairPatch = Bitmap.createBitmap(portrait, 412, 85, 200, 120)
        canvas.drawBitmap(hairPatch, null, Rect(0, 0, sz, 345), paint)
        canvas.drawBitmap(hairPatch, null, Rect(400, 240, sz, 720), paint)
        canvas.drawBitmap(hairPatch, null, Rect(0, 240, 125, 720), paint)
        // Subtle natural dark shading at back nape & crown depth
        paint.color = Color.argb(60, Color.red(hairSample) / 3, Color.green(hairSample) / 3, Color.blue(hairSample) / 3)
        canvas.drawRect(0f, 0f, sz.toFloat(), 245f, paint)
        hairPatch.recycle()

        // 3. Tightly cropped front human portrait (excluding studio backdrop) aligned at u = 0.25 (x = 256)
        val faceLayer = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val fc = Canvas(faceLayer)
        val srcFace = Rect(282, 68, 742, 810)
        val dstFace = Rect(120, 138, 392, 916)
        fc.drawBitmap(portrait, srcFace, dstFace, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        // Feathered oval alpha mask so cheeks/jawline blend into skin wrap with zero studio backdrop edges
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = RadialGradient(
                256f, 520f, 224f,
                intArrayOf(Color.BLACK, Color.BLACK, Color.argb(185, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0f, 0.50f, 0.78f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        fc.save()
        fc.scale(0.62f, 1.54f, 256f, 520f)
        fc.drawCircle(256f, 520f, 224f, maskPaint)
        fc.restore()

        canvas.drawBitmap(faceLayer, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))

        portrait.recycle()
        faceLayer.recycle()
        return uploadBitmap(bmp, repeat = false)
    }

    /**
     * Dense 1024x1024 transparent RGBA wild grass cluster with root AO, curved blades & clover tips.
     */
    fun createGrassTuftTexture(mapIndex: Int): Int {
        val sz = 1024
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(mapIndex * 313 + 7)
        val m = mapIndex.coerceIn(0, 2)

        for (i in 0 until 108) {
            val baseX = 44f + rng.nextFloat() * 936f
            val height = 380f + rng.nextFloat() * 590f
            val tipX = baseX + (rng.nextFloat() - 0.5f) * 260f
            val midX = (baseX + tipX) * 0.5f + (rng.nextFloat() - 0.5f) * 96f
            val halfW = 10f + rng.nextFloat() * 14f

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
                paint.strokeWidth = 3f
                paint.color = Color.argb(78, 225, 240, 170)
                val rib = Path().apply {
                    moveTo(baseX, sz.toFloat())
                    quadTo(midX, sz - height * 0.55f, tipX, sz - height + 16f)
                }
                canvas.drawPath(rib, paint)
                paint.style = Paint.Style.FILL
            }
        }
        paint.shader = null
        return uploadBitmap(bmp, repeat = false)
    }

    /**
     * Real photographed dense tree foliage canopy adapted per biome (Forest, Arid Olive, Frosted Pine).
     */
    fun createCanopyTexture(context: Context, mapIndex: Int): Int {
        val bmp = decodeMutablePot(context, R.drawable.tex_tree_foliage_1796825976301, 1024)
        val canvas = Canvas(bmp)
        val paint = Paint()
        when (mapIndex.coerceIn(0, 2)) {
            1 -> {
                paint.color = Color.argb(85, 138, 128, 62)
                canvas.drawRect(0f, 0f, 1024f, 1024f, paint)
            }
            2 -> {
                paint.color = Color.argb(105, 198, 222, 236)
                canvas.drawRect(0f, 0f, 1024f, 1024f, paint)
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Stylized cliff and boulder rock texture using the user-provided Rocks_Stylized_Color albedo sheet
     * adapted per biome (Forest moss-tinted rock, Desert sandstone, Alpine frosted stone).
     */
    fun createRockTexture(context: Context, mapIndex: Int = 0): Int {
        val bmp = decodeMutablePot(context, R.drawable.tex_stylized_rocks_albedo, 1024)
        val canvas = Canvas(bmp)
        val paint = Paint()
        when (mapIndex.coerceIn(0, 2)) {
            1 -> {
                paint.color = Color.argb(92, 186, 132, 74)
                canvas.drawRect(0f, 0f, 1024f, 1024f, paint)
            }
            2 -> {
                paint.color = Color.argb(115, 206, 226, 240)
                canvas.drawRect(0f, 0f, 1024f, 1024f, paint)
            }
            else -> {
                paint.color = Color.argb(38, 92, 108, 86)
                canvas.drawRect(0f, 0f, 1024f, 1024f, paint)
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real photographed rough pine & oak tree bark texture.
     */
    fun createBarkTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.tex_tree_bark_1796825977649, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createAsphaltTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_asphalt_road_1796821873860, 2048)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.scale(bmp.width / 1024f, bmp.height / 1024f)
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
        canvas.restore()
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real photographed weathered corrugated military steel shipping container panel texture.
     */
    fun createContainerTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.tex_shipping_steel_1796825978001, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createBuildingTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_concrete_building_1796821874102, 2048)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.scale(bmp.width / 1024f, bmp.height / 1024f)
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
        canvas.restore()
        return uploadBitmap(bmp, repeat = true)
    }

    /**
     * Real stitched ripstop tactical military parachute canopy fabric texture.
     */
    fun createParachuteTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_tex_parachute_canopy_1796924013766, 1024)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createMapGroundTexture(context: Context, mapIndex: Int): Int {
        if (mapIndex == 0) {
            val bmp = decodeMutablePot(context, R.drawable.img_tex_grass_meadow_1796821873733, 2048)
            return uploadBitmap(bmp, repeat = true)
        }
        if (mapIndex == 1) {
            val bmp = decodeMutablePot(context, R.drawable.tex_desert_sand_1796825977741, 2048)
            return uploadBitmap(bmp, repeat = true)
        }
        // Map 2 (Vikendi Alpine Snow): High-resolution photorealistic alpine snowfield & stone drifts
        val bmp = decodeMutablePot(context, R.drawable.img_tex_alpine_snow_1796924013072, 2048)
        return uploadBitmap(bmp, repeat = true)
    }

    fun createWeaponPatternTexture(skin: SkinItem): Int {
        val pattern = skin.pattern ?: return 0
        val colA = GameCatalog.parseColorInt(skin.colorA, Color.WHITE)
        val colB = GameCatalog.parseColorInt(skin.colorB ?: "#222222", Color.DKGRAY)
        val colC = GameCatalog.parseColorInt(skin.colorC ?: "#ffffff", Color.WHITE)

        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(2f, 2f)
        canvas.drawColor(colA)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(skin.id.hashCode())

        val logSz = 256
        when (pattern) {
            "gradient" -> {
                paint.shader = LinearGradient(0f, 0f, logSz.toFloat(), 0f, colA, colB, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, logSz.toFloat(), logSz.toFloat(), paint)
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

    fun createSkyTexture(context: Context): Int {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val raw = BitmapFactory.decodeResource(context.resources, R.drawable.img_sky_panorama_1796921737962, opts)
        val wOut = highResPot(2048)
        val hOut = (wOut / 2).coerceAtLeast(512)
        val halfW = wOut / 2
        val cropH = (raw.height * 0.56f).toInt().coerceIn(64, raw.height)
        val out = Bitmap.createBitmap(wOut, hOut, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(raw, Rect(0, 0, raw.width, cropH), Rect(0, 0, halfW, hOut), p)
        c.save()
        c.scale(-1f, 1f, halfW * 1.5f, hOut * 0.5f)
        c.drawBitmap(raw, Rect(0, 0, raw.width, cropH), Rect(halfW, 0, wOut, hOut), p)
        c.restore()
        raw.recycle()
        return uploadBitmap(out, repeat = true)
    }

    fun createWaterTexture(context: Context): Int {
        val bmp = decodeMutablePot(context, R.drawable.img_water_surface_1796921737956, 2048)
        return uploadBitmap(bmp, repeat = true)
    }

    private fun uploadBitmap(bmp: Bitmap, repeat: Boolean): Int {
        resolveGpuCaps()
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        if (maxAniso > 1.1f) {
            GLES20.glTexParameterf(GLES20.GL_TEXTURE_2D, 0x84FE, maxAniso) // GL_TEXTURE_MAX_ANISOTROPY_EXT
        }
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return texId
    }
}

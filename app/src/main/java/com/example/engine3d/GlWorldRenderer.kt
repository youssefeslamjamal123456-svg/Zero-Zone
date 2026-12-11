package com.example.engine3d

import android.content.Context
import android.graphics.Color
import android.opengl.EGL14
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.R
import com.example.game.GameCatalog
import com.example.game.SkinItem
import com.example.game.SkinType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

data class LobbyPreviewState(
    val charSkinId: String = "c0",
    val weaponSkinId: String = "w0",
    val weaponId: Int = 0,
    val previewSkinId: String? = null
)

private class ShaderHandles(
    val program: Int
) {
    val uMvp = GLES20.glGetUniformLocation(program, "uMvpMatrix")
    val uModel = GLES20.glGetUniformLocation(program, "uModelMatrix")
    val uColor = GLES20.glGetUniformLocation(program, "uColor")
    val uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
    val uSkyColor = GLES20.glGetUniformLocation(program, "uSkyColor")
    val uFogRange = GLES20.glGetUniformLocation(program, "uFogRange")
    val uUvOffset = GLES20.glGetUniformLocation(program, "uUvOffset")
    val uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
    val uSpecular = GLES20.glGetUniformLocation(program, "uSpecular")
    val uGrade = GLES20.glGetUniformLocation(program, "uGrade")
    val uWindTime = GLES20.glGetUniformLocation(program, "uWindTime")
    val uWindStrength = GLES20.glGetUniformLocation(program, "uWindStrength")
    val uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
    val uSunColor = GLES20.glGetUniformLocation(program, "uSunColor")
    val uHemiScale = GLES20.glGetUniformLocation(program, "uHemiScale")
    val uTex = GLES20.glGetUniformLocation(program, "uTexture")

    var lastEmissive: String = ""
    var lastUvOffX: Float = Float.NaN
    var lastSpecular: Float = Float.NaN

    fun resetPerFrameCache() {
        lastEmissive = ""
        lastUvOffX = Float.NaN
        lastSpecular = Float.NaN
    }
}

class GlWorldRenderer(
    private val context: Context,
    private val sim: BattleSimulation,
    private val onRequestRenderScale: (Float) -> Unit = {}
) : GLSurfaceView.Renderer {

    @Volatile var lobbyPreview = LobbyPreviewState()
    @Volatile var isMatchMode = false
    @Volatile var fpsCap = 120
    @Volatile var graphicsQuality = 3
    @Volatile var graphicsStyle = 1
    @Volatile var fpsBoostMode = 1 // 0=Auto, 1=MaxFPS, 2=NativeFullRes
    @Volatile var shadowsEnabled = true
    @Volatile var bloomEffects = true

    private lateinit var opaqueShader: ShaderHandles
    private lateinit var alphaShader: ShaderHandles
    private lateinit var skyShader: ShaderHandles
    private lateinit var activeShader: ShaderHandles

    private var whiteTex = 0
    private var skyTex = 0
    private var waterTex = 0
    private var fabricTex = 0
    private var armorTex = 0
    private var supplyCrateTex = 0
    private var faceTex = 0
    private var skinTex = 0
    private var gunmetalTex = 0
    private var woodTex = 0
    private var suvMetalTex = 0
    private var brassTex = 0
    private var cargoTex = 0
    private var denimTex = 0
    private var rangerTex = 0
    private var plaidTex = 0
    private var hoodieTex = 0
    private var barkTex = 0
    private var asphaltTex = 0
    private var containerTex = 0
    private var buildingTex = 0
    private var parachuteTex = 0
    private val mapTextures = IntArray(3)
    private val rockTextures = IntArray(3)
    private val grassTuftTextures = IntArray(3)
    private val canopyTextures = IntArray(3)
    private val skinTextures = HashMap<String, Int>()
    private val colorCache = HashMap<String, FloatArray>(128)

    private lateinit var boxMesh: GlMesh
    private lateinit var chamferMesh: GlMesh
    private lateinit var stockMesh: GlMesh
    private lateinit var bootMesh: GlMesh
    private lateinit var skyDomeMesh: GlMesh

    private val terrainChunkGrid = 6
    private val terrainChunkCount = terrainChunkGrid * terrainChunkGrid
    private val terrainChunkMeshes = Array<Array<GlMesh>?>(3) { null }
    private val terrainChunkCentersX = FloatArray(terrainChunkCount)
    private val terrainChunkCentersZ = FloatArray(terrainChunkCount)
    private val roadMeshes = arrayOfNulls<GlMesh>(3)

    private val grassChunkGrid = 6
    private val grassChunkMeshes = arrayOfNulls<GlMesh>(36)
    private val grassChunkCentersX = FloatArray(36)
    private val grassChunkCentersZ = FloatArray(36)
    private var builtGrassGeneration = -1
    private var builtGrassMapIdx = -1

    private lateinit var waterMesh: GlMesh
    private lateinit var grassMesh: GlMesh
    private lateinit var treeTrunkMesh: GlMesh
    private lateinit var treeConeMesh: GlMesh
    private lateinit var mountainMesh: GlMesh
    private lateinit var rockMesh: GlMesh
    private lateinit var cylMesh: GlMesh
    private lateinit var smoothCylMesh: GlMesh
    private lateinit var thighMesh: GlMesh
    private lateinit var shinMesh: GlMesh
    private lateinit var torsoMesh: GlMesh
    private lateinit var armUpperMesh: GlMesh
    private lateinit var armForeMesh: GlMesh
    private lateinit var headMesh: GlMesh
    private lateinit var helmetDomeMesh: GlMesh
    private lateinit var foliageSphereMesh: GlMesh
    private lateinit var shadowDiscMesh: GlMesh
    private lateinit var openCylMesh: GlMesh
    private lateinit var sphereMesh: GlMesh
    private lateinit var parachuteMesh: GlMesh
    private lateinit var torusMesh: GlMesh
    private lateinit var ringMesh: GlMesh

    private val renderSnap = RenderFrameSnapshot()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val childMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tmpLocal = FloatArray(16)
    private val tmpRoll = FloatArray(16)
    private val tmpRollRes = FloatArray(16)
    private val tmpVm = FloatArray(16)
    private val tmpPelvis = FloatArray(16)
    private val tmpPelvLocal = FloatArray(16)
    private val tmpTorso = FloatArray(16)
    private val tmpChestLocal = FloatArray(16)
    private val tmpVestLocal = FloatArray(16)
    private val tmpHead = FloatArray(16)
    private val tmpSkullLocal = FloatArray(16)
    private val tmpGunRoot = FloatArray(16)
    private val tmpHip = FloatArray(16)
    private val tmpKnee = FloatArray(16)
    private val tmpSh = FloatArray(16)
    private val tmpEl = FloatArray(16)
    private val tmpPara = FloatArray(16)

    private var viewWidth = 1
    private var viewHeight = 1
    private var lobbyAngle = 0f
    private var lastFrameNs = System.nanoTime()
    private var fpsCount = 0
    private var fpsWindowStartNs = System.nanoTime()
    private var lastScaleEvalNs = System.nanoTime()
    private var currentRenderScale = 0.55f
    private var lastDispatchedScale = -1f
    private var lastBoostMode = -1
    private var appliedSwapInterval = -1
    private var builtGrassPerfLow = false
    private var boundVbo = 0
    private var boundTexId = 0
    private var cullEnabled = false
    private val tmpVboIds = IntArray(1)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        appliedSwapInterval = -1
        cullEnabled = false
        boundVbo = 0
        boundTexId = 0
        grassChunkMeshes.fill(null)

        opaqueShader = ShaderHandles(buildProgram(VERTEX_SHADER, OPAQUE_FRAGMENT_SHADER))
        alphaShader = ShaderHandles(buildProgram(VERTEX_SHADER, ALPHA_FRAGMENT_SHADER))
        skyShader = ShaderHandles(buildProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER))
        activeShader = opaqueShader

        whiteTex = TextureFactory.createWhiteTexture()
        skyTex = TextureFactory.createSkyTexture(context)
        waterTex = TextureFactory.createWaterTexture(context)
        fabricTex = TextureFactory.createFabricTexture(context)
        armorTex = TextureFactory.createArmorTexture(context)
        supplyCrateTex = TextureFactory.createSupplyCrateTexture(context)
        faceTex = TextureFactory.createFaceTexture(context)
        skinTex = TextureFactory.createSkinTexture(context)
        gunmetalTex = TextureFactory.createGunmetalTexture(context)
        woodTex = TextureFactory.createWoodStockTexture(context)
        suvMetalTex = TextureFactory.createSuvMetalTexture(context)
        brassTex = TextureFactory.createBrassTexture(context)
        cargoTex = TextureFactory.createCargoFabricTexture(context)
        denimTex = TextureFactory.createOutfitFabricTexture(context, R.drawable.tex_char_urban_denim, 245, 205, 44, 90)
        rangerTex = TextureFactory.createOutfitFabricTexture(context, R.drawable.tex_char_ranger_jacket, 365, 92, 68, 84)
        plaidTex = TextureFactory.createOutfitFabricTexture(context, R.drawable.tex_char_plaid_flannel, 298, 198, 72, 54)
        hoodieTex = TextureFactory.createOutfitFabricTexture(context, R.drawable.tex_char_shadow_hoodie, 312, 78, 96, 56)
        barkTex = TextureFactory.createBarkTexture(context)
        asphaltTex = TextureFactory.createAsphaltTexture(context)
        containerTex = TextureFactory.createContainerTexture(context)
        buildingTex = TextureFactory.createBuildingTexture(context)
        parachuteTex = TextureFactory.createParachuteTexture(context)

        val terrainStep = GameCatalog.MAP_SIZE / terrainChunkGrid
        for (cz in 0 until terrainChunkGrid) {
            for (cx in 0 until terrainChunkGrid) {
                val idx = cz * terrainChunkGrid + cx
                terrainChunkCentersX[idx] = (cx + 0.5f) * terrainStep
                terrainChunkCentersZ[idx] = (cz + 0.5f) * terrainStep
            }
        }
        for (i in 0..2) {
            mapTextures[i] = TextureFactory.createMapGroundTexture(context, i)
            rockTextures[i] = TextureFactory.createRockTexture(context, i)
            grassTuftTextures[i] = TextureFactory.createGrassTuftTexture(i)
            canopyTextures[i] = TextureFactory.createCanopyTexture(context, i)
            terrainChunkMeshes[i] = MeshBuilder.terrainChunks(GameCatalog.MAP_SIZE, terrainChunkGrid, 24, 96f, i)
            roadMeshes[i] = MeshBuilder.batchedCrossroads(i)
        }
        builtGrassGeneration = -1
        builtGrassMapIdx = -1
        skinTextures.clear()
        for (s in GameCatalog.SKINS) {
            if (s.pattern != null) {
                skinTextures[s.id] = TextureFactory.createWeaponPatternTexture(s)
            }
        }

        boxMesh = MeshBuilder.box(1f, 1f, 1f)
        chamferMesh = MeshBuilder.chamferedBox(1f, 1f, 1f, bevel = 0.16f)
        stockMesh = MeshBuilder.rifleStock(0.34f)
        bootMesh = MeshBuilder.combatBoot()
        skyDomeMesh = MeshBuilder.skyDome(260f, 10, 24)
        waterMesh = MeshBuilder.waterDisc(36f, 7f, 48)
        grassMesh = MeshBuilder.grassCluster(1.12f, 0.92f)
        treeTrunkMesh = MeshBuilder.cylinder(0.20f, 0.38f, 3.6f, 10, smoothSides = true)
        treeConeMesh = MeshBuilder.cone(1.8f, 4.4f, 8)
        mountainMesh = MeshBuilder.cone(1f, 1f, 7)
        rockMesh = MeshBuilder.sculptedBoulder(1f, 8, 12)
        cylMesh = MeshBuilder.cylinder(0.5f, 0.5f, 1f, 10, smoothSides = true)
        smoothCylMesh = MeshBuilder.cylinder(0.5f, 0.5f, 1f, 14, smoothSides = true)
        thighMesh = MeshBuilder.sculptedLimb(0.106f, 0.100f, 0.078f, 0.44f, stacks = 5, segments = 12)
        shinMesh = MeshBuilder.sculptedLimb(0.078f, 0.074f, 0.055f, 0.43f, stacks = 5, segments = 12)
        torsoMesh = MeshBuilder.sculptedTorso(0.52f, stacks = 7, sectors = 16)
        armUpperMesh = MeshBuilder.sculptedLimb(0.070f, 0.068f, 0.056f, 0.30f, stacks = 4, segments = 10)
        armForeMesh = MeshBuilder.sculptedLimb(0.056f, 0.055f, 0.043f, 0.26f, stacks = 4, segments = 10)
        headMesh = MeshBuilder.anatomicalHead(0.142f, 16, 22)
        helmetDomeMesh = MeshBuilder.sphere(0.168f, 10, 16, (Math.PI * 0.58).toFloat(), smoothNormals = true)
        foliageSphereMesh = MeshBuilder.sphere(1.48f, 8, 11, smoothNormals = true)
        shadowDiscMesh = MeshBuilder.disc(0.55f, 14)
        openCylMesh = MeshBuilder.cylinder(1f, 1f, 65f, 32, openEnded = true)
        sphereMesh = MeshBuilder.sphere(1f, 10, 14, smoothNormals = true)
        parachuteMesh = MeshBuilder.sphere(2.35f, 7, 14, (Math.PI / 2.0).toFloat(), smoothNormals = true)
        torusMesh = MeshBuilder.torus(0.7f, 0.05f, 6, 20)
        ringMesh = MeshBuilder.ring(0.9f, 1.1f, 16)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        if (lastBoostMode != fpsBoostMode || lastDispatchedScale < 0f) {
            evaluateAdaptiveRenderScale(System.nanoTime(), 60, fpsCap.coerceIn(30, 360))
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val cap = fpsCap.coerceIn(30, 360)
        val desiredSwap = if (cap >= 90 || fpsBoostMode == 1) 0 else 1
        if (desiredSwap != appliedSwapInterval) {
            val dpy = EGL14.eglGetCurrentDisplay()
            if (dpy != EGL14.EGL_NO_DISPLAY && EGL14.eglSwapInterval(dpy, desiredSwap)) {
                appliedSwapInterval = desiredSwap
            }
        }

        val nowNs = System.nanoTime()
        if (cap < 360) {
            val minFrameNs = 1_000_000_000L / cap
            val elapsedNs = nowNs - lastFrameNs
            val remainNs = minFrameNs - elapsedNs
            if (remainNs > 2_200_000L) {
                val sleepMs = (remainNs / 1_000_000L) - 1L
                if (sleepMs >= 1L) {
                    try {
                        Thread.sleep(sleepMs.coerceAtMost(18L))
                    } catch (_: InterruptedException) {}
                }
            }
        }
        val frameNow = System.nanoTime()
        val dt = ((frameNow - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameNow

        fpsCount++
        val fpsElapsed = frameNow - fpsWindowStartNs
        if (fpsElapsed >= 350_000_000L) {
            val measuredFps = ((fpsCount * 1_000_000_000.0) / fpsElapsed).toInt().coerceIn(1, 360)
            sim.updateFps(measuredFps)
            evaluateAdaptiveRenderScale(frameNow, measuredFps, cap)
            fpsCount = 0
            fpsWindowStartNs = frameNow
        }

        if (isMatchMode && sim.active) {
            sim.step(dt)
            renderMatch(frameNow / 1_000_000_000f)
        } else {
            lobbyAngle += dt * 36f
            renderLobby(frameNow / 1_000_000_000f)
        }
    }

    private fun evaluateAdaptiveRenderScale(nowNs: Long, measuredFps: Int, cap: Int) {
        val mode = fpsBoostMode.coerceIn(0, 2)
        if (mode != lastBoostMode) {
            lastBoostMode = mode
            currentRenderScale = when (mode) {
                2 -> 1.0f
                1 -> 0.48f
                else -> if (cap >= 90) 0.56f else 0.70f
            }
            dispatchScaleIfNeeded(force = true)
            lastScaleEvalNs = nowNs
            return
        }
        if (mode == 2) return
        if (nowNs - lastScaleEvalNs < 340_000_000L) return
        lastScaleEvalNs = nowNs

        val minScale = if (mode == 1) 0.38f else 0.42f
        val maxScale = if (mode == 1) 0.70f else 0.88f
        val target = cap.toFloat()
        if (measuredFps < target * 0.90f && currentRenderScale > minScale) {
            val stepDown = if (measuredFps < target * 0.65f) 0.10f else 0.06f
            currentRenderScale = (currentRenderScale - stepDown).coerceAtLeast(minScale)
            dispatchScaleIfNeeded(force = false)
        } else if (measuredFps >= target * 0.97f && currentRenderScale < maxScale) {
            currentRenderScale = (currentRenderScale + 0.04f).coerceAtMost(maxScale)
            dispatchScaleIfNeeded(force = false)
        }
    }

    private fun dispatchScaleIfNeeded(force: Boolean) {
        if (force || abs(currentRenderScale - lastDispatchedScale) >= 0.03f) {
            lastDispatchedScale = currentRenderScale
            onRequestRenderScale(currentRenderScale)
        }
    }

    private fun setCullEnabled(enable: Boolean) {
        if (enable == cullEnabled) return
        cullEnabled = enable
        if (enable) GLES20.glEnable(GLES20.GL_CULL_FACE) else GLES20.glDisable(GLES20.GL_CULL_FACE)
    }

    private fun useShader(
        shader: ShaderHandles,
        skyR: Float, skyG: Float, skyB: Float,
        fogNear: Float, fogFar: Float,
        camX: Float, camY: Float, camZ: Float,
        timeSec: Float,
        windStrength: Float,
        sunDirX: Float = 0.4519f, sunDirY: Float = 0.8235f, sunDirZ: Float = 0.3615f,
        sunR: Float = 1.0f, sunG: Float = 0.94f, sunB: Float = 0.84f,
        hemiScale: Float = 1.0f
    ) {
        activeShader = shader
        shader.resetPerFrameCache()
        GLES20.glUseProgram(shader.program)
        if (shader.uTex >= 0) GLES20.glUniform1i(shader.uTex, 0)
        if (shader.uSkyColor >= 0) GLES20.glUniform3f(shader.uSkyColor, skyR, skyG, skyB)
        if (shader.uFogRange >= 0) GLES20.glUniform2f(shader.uFogRange, fogNear, fogFar)
        if (shader.uCameraPos >= 0) GLES20.glUniform3f(shader.uCameraPos, camX, camY, camZ)
        if (shader.uWindTime >= 0) GLES20.glUniform1f(shader.uWindTime, timeSec)
        if (shader.uWindStrength >= 0) GLES20.glUniform1f(shader.uWindStrength, windStrength)
        if (shader.uSunDir >= 0) GLES20.glUniform3f(shader.uSunDir, sunDirX, sunDirY, sunDirZ)
        if (shader.uSunColor >= 0) GLES20.glUniform3f(shader.uSunColor, sunR, sunG, sunB)
        if (shader.uHemiScale >= 0) GLES20.glUniform1f(shader.uHemiScale, hemiScale)
        if (shader.uGrade >= 0) applyColorGradeUniform(shader.uGrade)
    }

    private fun beginVertexState() {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glEnableVertexAttribArray(ATTR_POS)
        GLES20.glEnableVertexAttribArray(ATTR_NORM)
        GLES20.glEnableVertexAttribArray(ATTR_UV)
        boundVbo = 0
        boundTexId = 0
    }

    private fun renderLobby(timeSec: Float) {
        GLES20.glClearColor(0.07f, 0.11f, 0.09f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.1f, 60f)
        val camX = 0f; val camY = 1.44f; val camZ = 4.15f
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 1.05f, 1.06f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        beginVertexState()
        setCullEnabled(false)
        useShader(opaqueShader, 0.06f, 0.09f, 0.08f, 35f, 80f, camX, camY, camZ, timeSec, 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.06f, 0f)
        Matrix.scaleM(modelMatrix, 0, 2.0f, 0.12f, 2.0f)
        drawMesh(smoothCylMesh, modelMatrix, "#232824", specular = 0.35f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.005f, 0f)
        Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
        drawMesh(ringMesh, modelMatrix, "#ffb020", emissiveHex = "#774d00")

        val pvState = lobbyPreview
        val pv = pvState.previewSkinId?.let { GameCatalog.findSkin(it) }
        val charSkin = if (pv?.type == SkinType.CHARACTER) pv else GameCatalog.findSkin(pvState.charSkinId)
        val wepSkin = if (pv?.type == SkinType.WEAPON) pv else GameCatalog.findSkin(pvState.weaponSkinId)

        Matrix.setIdentityM(modelMatrix, 0)
        val heroAngle = if (pv != null) lobbyAngle else (sin(timeSec * 0.45f) * 28f - 18f)
        Matrix.rotateM(modelMatrix, 0, heroAngle, 0f, 1f, 0f)

        if (pv?.type == SkinType.PLANE) {
            Matrix.translateM(modelMatrix, 0, 0f, 1.2f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.25f, 0.25f, 0.25f)
            drawPlane(modelMatrix, pv.colorA ?: "#cccccc", pv.colorB ?: "#bbbbbb", timeSec)
        } else {
            drawCharacter(
                baseMatrix = modelMatrix,
                colorA = charSkin?.colorA ?: "#3b6ea5",
                colorB = charSkin?.colorB ?: "#2a4a70",
                decorations = charSkin?.decorations ?: "",
                weaponId = pvState.weaponId,
                weaponSkin = wepSkin,
                walkPhase = 0f,
                moveSpeed = 0f,
                leanAmount = 0f,
                reloading = false,
                airborne = false,
                crouching = false,
                prone = false,
                aiming = false,
                kick = 0f,
                muzzleFlash = false,
                parachute = false,
                altitude = 0f,
                timeSec = timeSec,
                isLobby = true,
                helmetLevel = 0,
                vestLevel = 2,
                backpackLevel = 1,
                clothTexId = clothTextureForSkin(charSkin?.id)
            )
        }
    }

    private fun clothTextureForSkin(skinId: String?): Int = when (skinId) {
        "c13" -> denimTex
        "c14" -> rangerTex
        "c15" -> plaidTex
        "c16" -> hoodieTex
        else -> fabricTex
    }

    private fun renderMatch(timeSec: Float) {
        sim.copyRenderSnapshot(renderSnap)
        if (!renderSnap.valid) return

        val mapIdx = renderSnap.mapIndex
        val mapCfg = GameCatalog.MAPS[mapIdx]
        val wKind = renderSnap.weatherKind
        val nvg = renderSnap.nightVisionOn
        val baseSkyHex = when {
            nvg -> "#103a1e"
            wKind == 1 -> "#c96e46" // Sunset gold-orange
            wKind == 2 -> "#0d1624" // Tactical night
            wKind == 3 -> "#566370" // Rainy storm
            else -> mapCfg.skyHex
        }
        val skyInt = GameCatalog.parseColorInt(baseSkyHex)
        val sr = Color.red(skyInt) / 255f
        val sg = Color.green(skyInt) / 255f
        val sb = Color.blue(skyInt) / 255f

        GLES20.glClearColor(sr, sg, sb, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, renderSnap.camFov, aspect, 0.08f, 440f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            renderSnap.camX, renderSnap.camY, renderSnap.camZ,
            renderSnap.lookAtX, renderSnap.lookAtY, renderSnap.lookAtZ,
            0f, 1f, 0f
        )
        if (abs(renderSnap.camRoll) > 0.001f) {
            Matrix.setRotateM(tmpRoll, 0, Math.toDegrees(renderSnap.camRoll.toDouble()).toFloat(), 0f, 0f, 1f)
            Matrix.multiplyMM(tmpRollRes, 0, tmpRoll, 0, viewMatrix, 0)
            System.arraycopy(tmpRollRes, 0, viewMatrix, 0, 16)
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val fogNear = when {
            nvg -> 95f
            wKind == 3 -> 36f
            wKind == 2 -> 42f
            graphicsQuality >= 3 -> 82f
            else -> 62f
        }
        val fogFar = when {
            nvg -> 310f
            wKind == 3 -> 145f
            wKind == 2 -> 175f
            graphicsQuality == 0 -> 160f
            graphicsQuality == 1 -> 210f
            graphicsQuality == 2 -> 265f
            else -> 335f
        }

        beginVertexState()

        val cdx = renderSnap.lookAtX - renderSnap.camX
        val cdz = renderSnap.lookAtZ - renderSnap.camZ
        val cdLen = hypot(cdx, cdz).coerceAtLeast(0.001f)
        val camFwdX = cdx / cdLen
        val camFwdZ = cdz / cdLen
        val camPosX = renderSnap.camX
        val camPosZ = renderSnap.camZ

        fun isInView(wx: Float, wz: Float, padRadius: Float, maxDistSq: Float): Boolean {
            val dx = wx - camPosX
            val dz = wz - camPosZ
            val dSq = dx * dx + dz * dz
            if (dSq > maxDistSq) return false
            val nearR = padRadius + 16f
            if (dSq < nearR * nearR) return true
            val fwdProj = dx * camFwdX + dz * camFwdZ
            if (fwdProj < -padRadius - 4f) return false
            val sideProj = abs(-dx * camFwdZ + dz * camFwdX)
            return sideProj <= fwdProj * 1.50f + padRadius + 12f
        }

        // 0. Photorealistic Sky Dome + Volumetric Cloud Drift
        setCullEnabled(false)
        GLES20.glDepthMask(false)
        useShader(skyShader, sr, sg, sb, fogNear, fogFar, renderSnap.camX, renderSnap.camY, renderSnap.camZ, timeSec, 0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, renderSnap.camX, renderSnap.camY - 24f, renderSnap.camZ)
        val skyTint = when {
            nvg -> "#246e38"
            wKind == 1 -> "#ffaa78"
            wKind == 2 -> "#21324d"
            wKind == 3 -> "#7b8996"
            mapIdx == 1 -> "#fff1dc"
            mapIdx == 2 -> "#e2f0fa"
            else -> "#ffffff"
        }
        drawMesh(skyDomeMesh, modelMatrix, skyTint, texId = skyTex, uvOffsetX = (timeSec * 0.0022f) % 1f)
        GLES20.glDepthMask(true)

        val sunDirX: Float; val sunDirY: Float; val sunDirZ: Float
        val sunR: Float; val sunG: Float; val sunB: Float
        val hemiScale: Float
        when {
            nvg -> {
                sunDirX = 0.42f; sunDirY = 0.86f; sunDirZ = 0.28f
                sunR = 0.36f; sunG = 1.15f; sunB = 0.48f
                hemiScale = 1.22f
            }
            wKind == 1 -> {
                sunDirX = 0.78f; sunDirY = 0.34f; sunDirZ = 0.52f
                sunR = 1.18f; sunG = 0.66f; sunB = 0.38f
                hemiScale = 0.86f
            }
            wKind == 2 -> {
                sunDirX = -0.35f; sunDirY = 0.86f; sunDirZ = -0.37f
                sunR = 0.34f; sunG = 0.46f; sunB = 0.72f
                hemiScale = 0.46f
            }
            wKind == 3 -> {
                sunDirX = 0.30f; sunDirY = 0.90f; sunDirZ = 0.31f
                sunR = 0.64f; sunG = 0.70f; sunB = 0.78f
                hemiScale = 0.78f
            }
            else -> {
                sunDirX = 0.4519f; sunDirY = 0.8235f; sunDirZ = 0.3615f
                sunR = 1.0f; sunG = 0.94f; sunB = 0.84f
                hemiScale = 1.0f
            }
        }

        // 1. OPAQUE WORLD PASS — ZERO discard => 100% hardware Early-Z acceleration!
        useShader(opaqueShader, sr, sg, sb, fogNear, fogFar, renderSnap.camX, renderSnap.camY, renderSnap.camZ, timeSec, 0f, sunDirX, sunDirY, sunDirZ, sunR, sunG, sunB, hemiScale)

        // Sun / Moon Disc
        Matrix.setIdentityM(modelMatrix, 0)
        val celY = if (wKind == 1) 128f else 218f
        Matrix.translateM(modelMatrix, 0, renderSnap.camX + 122f, renderSnap.camY + celY, renderSnap.camZ + 96f)
        Matrix.scaleM(modelMatrix, 0, 14f, 14f, 14f)
        val celCol = if (wKind == 2) "#d6e8ff" else if (wKind == 1) "#ff8c42" else "#fff8de"
        val celEmissive = if (wKind == 2) "#88aacc" else if (wKind == 1) "#ff6611" else "#ffe39a"
        drawMesh(sphereMesh, modelMatrix, celCol, emissiveHex = celEmissive)

        // Chunked 144x144 Heightmap Terrain + Roads (with GL_BACK face culling!)
        setCullEnabled(true)
        val tChunks = terrainChunkMeshes[mapIdx]
        if (tChunks != null) {
            val terrainDistSq = 385f * 385f
            Matrix.setIdentityM(modelMatrix, 0)
            for (ci in 0 until terrainChunkCount) {
                if (!isInView(terrainChunkCentersX[ci], terrainChunkCentersZ[ci], 42f, terrainDistSq)) continue
                drawMesh(tChunks[ci], modelMatrix, "#ffffff", texId = mapTextures[mapIdx], specular = 0.06f)
            }
        }
        roadMeshes[mapIdx]?.let { rMesh ->
            Matrix.setIdentityM(modelMatrix, 0)
            drawMesh(rMesh, modelMatrix, "#ffffff", texId = asphaltTex, specular = 0.16f)
        }
        setCullEnabled(false)

        // Mountains
        for (m in renderSnap.mountains) {
            if (!isInView(m.x, m.z, m.r + 14f, 460f * 460f)) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, m.x, m.h * 0.5f - 2.5f, m.z)
            Matrix.scaleM(modelMatrix, 0, m.r, m.h, m.r)
            drawMesh(mountainMesh, modelMatrix, mapCfg.rockHex, texId = rockTextures[mapIdx], specular = 0.12f)
        }

        val objDistSq = when (graphicsQuality) {
            0 -> 112f * 112f
            1 -> 136f * 136f
            else -> 170f * 170f
        }
        val px = renderSnap.px
        val pz = renderSnap.pz

        // Opaque Obstacles (trees, rocks, buildings, containers, sandbags, watchtowers)
        val obsList = renderSnap.obstacles
        for (oi in obsList.indices) {
            val o = obsList[oi]
            if (o.kind == 6) continue // Shrubs go to alphaPass
            val pad = if (o.width > o.r) o.width + 6f else o.r + 6f
            if (!isInView(o.x, o.z, pad, objDistSq)) continue
            val dSq = (o.x - px) * (o.x - px) + (o.z - pz) * (o.z - pz)
            when (o.kind) {
                0 -> {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, o.x, o.y + 1.75f, o.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                    drawMesh(treeTrunkMesh, modelMatrix, mapCfg.treeTrunkHex, texId = barkTex, specular = 0.08f)

                    if (dSq < 22f * 22f) {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 4.35f, o.z)
                        drawMesh(foliageSphereMesh, modelMatrix, "#ffffff", texId = canopyTextures[mapIdx], specular = 0.06f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x + 0.54f, o.y + 5.35f, o.z - 0.36f)
                        Matrix.scaleM(modelMatrix, 0, 0.78f, 0.80f, 0.78f)
                        drawMesh(foliageSphereMesh, modelMatrix, "#ffffff", texId = canopyTextures[mapIdx], specular = 0.06f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x - 0.52f, o.y + 4.82f, o.z + 0.44f)
                        Matrix.scaleM(modelMatrix, 0, 0.68f, 0.70f, 0.68f)
                        drawMesh(foliageSphereMesh, modelMatrix, "#ffffff", texId = canopyTextures[mapIdx], specular = 0.06f)
                    } else {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 4.65f, o.z)
                        Matrix.scaleM(modelMatrix, 0, 1.15f, 1.08f, 1.15f)
                        drawMesh(foliageSphereMesh, modelMatrix, "#ffffff", texId = canopyTextures[mapIdx], specular = 0.06f)
                    }
                }
                1 -> {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, o.x, o.y + o.r * 0.44f, o.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotX.toDouble()).toFloat(), 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, o.r, o.r * 0.85f, o.r)
                    drawMesh(rockMesh, modelMatrix, o.colorHex, texId = rockTextures[mapIdx], specular = 0.16f)
                }
                2 -> {
                    setCullEnabled(true)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, o.x, o.y + o.h * 0.5f, o.z)
                    Matrix.scaleM(modelMatrix, 0, o.width, o.h, o.width)
                    drawMesh(boxMesh, modelMatrix, o.colorHex, texId = buildingTex, specular = 0.22f)

                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, o.x, o.y + o.h + 0.22f, o.z)
                    Matrix.scaleM(modelMatrix, 0, o.width + 0.55f, 0.44f, o.width + 0.55f)
                    drawMesh(boxMesh, modelMatrix, "#4a453e", texId = rockTextures[mapIdx], specular = 0.14f)

                    if (dSq < 46f * 46f) {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 0.24f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width + 0.28f, 0.48f, o.width + 0.28f)
                        drawMesh(boxMesh, modelMatrix, "#48453f", texId = rockTextures[mapIdx], specular = 0.10f)

                        // Dark reflective window bands & floor trim for realistic PUBG compounds
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y, o.z)
                        val hw = o.width * 0.5f + 0.03f
                        val winBandW = (o.width * 0.58f).coerceAtLeast(1.8f)
                        drawBox(modelMatrix, -hw, 2.15f, 0f, 0.08f, 0.85f, winBandW, "#1c2a36", specular = 0.85f)
                        drawBox(modelMatrix, hw, 2.15f, 0f, 0.08f, 0.85f, winBandW, "#1c2a36", specular = 0.85f)
                        drawBox(modelMatrix, 0f, 2.15f, -hw, winBandW, 0.85f, 0.08f, "#1c2a36", specular = 0.85f)

                        if (o.h >= 5.5f) {
                            drawBox(modelMatrix, 0f, o.h * 0.52f, 0f, o.width + 0.22f, 0.20f, o.width + 0.22f, "#5b5750", specular = 0.12f)
                            val upperY = o.h * 0.75f
                            drawBox(modelMatrix, 0f, upperY, hw, winBandW, 0.85f, 0.08f, "#1c2a36", specular = 0.85f)
                            drawBox(modelMatrix, -hw, upperY, 0f, 0.08f, 0.85f, winBandW, "#1c2a36", specular = 0.85f)
                        }
                        if (graphicsQuality >= 1) {
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, o.x + o.width * 0.22f, o.y + o.h + 0.8f, o.z - o.width * 0.2f)
                            Matrix.scaleM(modelMatrix, 0, 1.45f, 0.88f, 1.15f)
                            drawMesh(boxMesh, modelMatrix, "#5d6469", texId = containerTex, specular = 0.35f)
                        }
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 1.15f, o.z + o.width * 0.5f + 0.03f)
                        Matrix.scaleM(modelMatrix, 0, 1.45f, 2.3f, 0.09f)
                        drawMesh(boxMesh, modelMatrix, "#1d1b18")
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 2.36f, o.z + o.width * 0.5f + 0.35f)
                        Matrix.scaleM(modelMatrix, 0, 1.85f, 0.16f, 0.72f)
                        drawMesh(boxMesh, modelMatrix, "#494640", specular = 0.14f)
                    }
                    setCullEnabled(false)
                }
                3 -> {
                    setCullEnabled(true)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, o.x, o.y + o.h * 0.5f, o.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                    drawBox(modelMatrix, 0f, 0f, 0f, o.width, o.h, 2.55f, o.colorHex, texId = containerTex, specular = 0.36f)
                    if (dSq < 42f * 42f) {
                        drawBox(modelMatrix, 0f, o.h * 0.5f + 0.06f, 0f, o.width + 0.08f, 0.12f, 2.65f, "#2b2f33", specular = 0.42f)
                        drawBox(modelMatrix, o.width * 0.5f + 0.02f, 0f, 0f, 0.06f, o.h * 0.86f, 2.25f, "#202427", specular = 0.45f)
                    }
                    setCullEnabled(false)
                }
                4 -> {
                    setCullEnabled(true)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, o.x, o.y, o.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                    drawBox(modelMatrix, 0f, 0.42f, 0f, o.width, 0.82f, 0.88f, o.colorHex, texId = fabricTex, specular = 0.08f)
                    if (dSq < 38f * 38f) {
                        drawBox(modelMatrix, -o.width * 0.24f, 0.96f, 0f, o.width * 0.42f, 0.34f, 0.72f, "#9a8662", texId = fabricTex)
                        drawBox(modelMatrix, o.width * 0.24f, 0.96f, 0f, o.width * 0.42f, 0.34f, 0.72f, "#887654", texId = fabricTex)
                    }
                    setCullEnabled(false)
                }
                5 -> {
                    setCullEnabled(true)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, o.x, o.y, o.z)
                    for (sx in floatArrayOf(-1.25f, 1.25f)) {
                        for (sz in floatArrayOf(-1.25f, 1.25f)) {
                            drawBox(modelMatrix, sx, 2.4f, sz, 0.22f, 4.8f, 0.22f, "#5a422b", texId = barkTex)
                        }
                    }
                    drawBox(modelMatrix, 0f, 2.95f, 0f, 3.1f, 0.22f, 3.1f, "#6a5036", texId = barkTex)
                    drawBox(modelMatrix, 0f, 3.55f, 1.48f, 3.0f, 0.85f, 0.12f, "#543e29", texId = barkTex)
                    drawBox(modelMatrix, 0f, 3.55f, -1.48f, 3.0f, 0.85f, 0.12f, "#543e29", texId = barkTex)
                    drawBox(modelMatrix, -1.48f, 3.55f, 0f, 0.12f, 0.85f, 3.0f, "#543e29", texId = barkTex)
                    drawBox(modelMatrix, 1.48f, 3.55f, 0f, 0.12f, 0.85f, 3.0f, "#543e29", texId = barkTex)
                    drawBoxRot(modelMatrix, 0f, 4.95f, 0f, 3.45f, 0.18f, 3.45f, "#3b4238", 8f, 0f, texId = containerTex)
                    setCullEnabled(false)
                }
            }
        }

        // Vehicles (0=SUV, 1=Motorcycle, 2=Armored Buggy, 3=Speedboat)
        for (ci in 0 until renderSnap.carCount) {
            val car = renderSnap.cars[ci]
            if (!isInView(car.x, car.z, 6f, objDistSq)) continue
            val cy = car.groundY
            val cdSq = (car.x - px) * (car.x - px) + (car.z - pz) * (car.z - pz)
            val carPitch = if (cdSq < 55f * 55f && car.vehicleType != 3) {
                val sinY = sin(car.yaw)
                val cosY = cos(car.yaw)
                val hFront = TerrainField.heightAt(car.x + sinY * 1.4f, car.z + cosY * 1.4f, mapIdx)
                val hBack = TerrainField.heightAt(car.x - sinY * 1.4f, car.z - cosY * 1.4f, mapIdx)
                Math.toDegrees(atan2((hBack - hFront).toDouble(), 2.8)).toFloat()
            } else 0f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, car.x, cy, car.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
            if (carPitch != 0f) Matrix.rotateM(modelMatrix, 0, carPitch, 1f, 0f, 0f)
            if (abs(car.tiltRoll) > 0.005f) {
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.tiltRoll.toDouble()).toFloat(), 0f, 0f, 1f)
            }
            val vCol = if (car.destroyed) "#222426" else car.colorHex
            when (car.vehicleType) {
                1 -> drawMotorcycle(modelMatrix, vCol)
                2 -> drawArmoredBuggy(modelMatrix, vCol)
                3 -> drawSpeedboat(modelMatrix, vCol)
                else -> drawCar(modelMatrix, vCol)
            }
            if (car.nitroActive && !car.destroyed) {
                val pulse = 0.85f + 0.35f * sin(timeSec * 42f)
                val offsets = if (car.vehicleType == 1) floatArrayOf(0f) else floatArrayOf(-0.46f, 0.46f)
                for (ox in offsets) {
                    drawChamfer(modelMatrix, ox, 0.44f, -2.36f - 0.14f * pulse, 0.15f, 0.15f, 0.52f * pulse, "#38e8ff", emissive = true, customEmissive = "#00c8ff")
                    drawChamfer(modelMatrix, ox, 0.44f, -2.20f, 0.22f, 0.22f, 0.22f, "#ff8822", emissive = true, customEmissive = "#ff5500")
                }
            }
        }

        // Explosive Red Fuel Barrels
        for (bi in 0 until renderSnap.barrelCount) {
            val bar = renderSnap.barrels[bi]
            if (bar.exploded || !isInView(bar.x, bar.z, 2f, objDistSq)) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, bar.x, bar.y + 0.68f, bar.z)
            Matrix.scaleM(modelMatrix, 0, 0.88f, 1.36f, 0.88f)
            drawMesh(smoothCylMesh, modelMatrix, "#cc2418", texId = containerTex, specular = 0.48f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, bar.x, bar.y + 0.72f, bar.z)
            Matrix.scaleM(modelMatrix, 0, 0.92f, 0.22f, 0.92f)
            drawMesh(smoothCylMesh, modelMatrix, "#ffb81c", emissiveHex = "#442200")
        }

        // Patrolling Military Helicopter
        if (renderSnap.hasHeli) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, renderSnap.heliX, renderSnap.heliY, renderSnap.heliZ)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(renderSnap.heliAngle.toDouble()).toFloat() + 180f, 0f, 1f, 0f)
            drawHelicopter(modelMatrix, timeSec)
        }

        // Supply Drop & Field Vending Machines
        if (renderSnap.hasSupplyDrop && !renderSnap.dropOpened) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, renderSnap.dropX, renderSnap.dropY, renderSnap.dropZ)
            drawSupplyDrop(modelMatrix, !renderSnap.dropLanded, timeSec)
        }
        val vmList = renderSnap.vendingMachines
        for (vi in vmList.indices) {
            val vm = vmList[vi]
            if (!isInView(vm.x, vm.z, 4f, 135f * 135f)) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, vm.x, vm.groundY, vm.z)
            drawVendingMachine(modelMatrix, timeSec)
        }

        // Loot Items
        val lootMaxSq = if (graphicsQuality <= 1) 44f * 44f else 56f * 56f
        for (li in 0 until renderSnap.lootCount) {
            val l = renderSnap.loot[li]
            if (!isInView(l.x, l.z, 3f, lootMaxSq)) continue
            val ldSq = (l.x - px) * (l.x - px) + (l.z - pz) * (l.z - pz)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, l.x, l.groundY, l.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(l.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
            when {
                l.kind >= 0 -> {
                    if (ldSq <= 13f * 13f) {
                        Matrix.setIdentityM(tmpLocal, 0)
                        Matrix.translateM(tmpLocal, 0, 0f, 0.14f, 0f)
                        Matrix.rotateM(tmpLocal, 0, 90f, 0f, 0f, 1f)
                        Matrix.scaleM(tmpLocal, 0, 1.18f, 1.18f, 1.18f)
                        Matrix.multiplyMM(tmpGunRoot, 0, modelMatrix, 0, tmpLocal, 0)
                        drawDetailedGunAtLocal(tmpGunRoot, l.kind, null, 0f, timeSec, false)
                    } else {
                        val wCol = GameCatalog.WEAPONS[l.kind].colorHex
                        drawChamfer(modelMatrix, 0f, 0.14f, 0f, 0.11f, 0.11f, 0.72f, wCol, texId = gunmetalTex, specular = 0.5f)
                        drawChamfer(modelMatrix, 0f, 0.14f, 0.36f, 0.06f, 0.06f, 0.24f, "#2a2e32", texId = gunmetalTex, specular = 0.6f)
                    }
                }
                l.kind == -1 -> {
                    drawChamfer(modelMatrix, 0f, 0.22f, 0f, 0.65f, 0.4f, 0.45f, "#eeeeee", specular = 0.25f)
                    drawChamfer(modelMatrix, 0f, 0.44f, 0f, 0.42f, 0.08f, 0.1f, "#dd2222")
                    drawChamfer(modelMatrix, 0f, 0.44f, 0f, 0.1f, 0.08f, 0.42f, "#dd2222")
                }
                l.kind == -3 -> drawSupplyDrop(modelMatrix, withParachute = false, timeSec = timeSec)
                l.kind == -4 -> {
                    Matrix.rotateM(modelMatrix, 0, timeSec * 90f, 0f, 1f, 0f)
                    drawChamfer(modelMatrix, -0.10f, 0.14f, 0f, 0.22f, 0.18f, 0.22f, "#ffe082", emissive = true, texId = brassTex, specular = 0.9f)
                    if (ldSq < 36f * 36f) {
                        drawChamfer(modelMatrix, 0.10f, 0.10f, 0.08f, 0.20f, 0.12f, 0.20f, "#ffe89a", emissive = true, texId = brassTex, specular = 0.9f)
                        drawChamfer(modelMatrix, 0.0f, 0.26f, -0.04f, 0.20f, 0.08f, 0.20f, "#fff0a8", emissive = true, texId = brassTex, specular = 0.9f)
                    }
                }
                l.kind == -5 -> drawDeathCrate(modelMatrix, timeSec)
                l.kind == -6 -> {
                    val col = when (l.storedWeaponId) { 3 -> "#9fa6ac"; 2 -> "#8d9c7e"; else -> "#98a0a6" }
                    Matrix.translateM(modelMatrix, 0, 0f, 0.08f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.4f, 1.4f, 1.4f)
                    drawMesh(helmetDomeMesh, modelMatrix, col, texId = armorTex, specular = 0.48f)
                }
                l.kind == -7 -> {
                    val col = when (l.storedWeaponId) { 3 -> "#a4abb0"; 2 -> "#96a68a"; else -> "#9fa6ac" }
                    drawChamfer(modelMatrix, 0f, 0.18f, 0f, 0.56f, 0.26f, 0.44f, col, texId = armorTex, specular = 0.32f)
                }
                l.kind == -8 -> {
                    val col = when (l.storedWeaponId) { 3 -> "#8b9282"; 2 -> "#9ca690"; else -> "#ada48c" }
                    drawChamfer(modelMatrix, 0f, 0.22f, 0f, 0.46f, 0.36f, 0.30f, col, texId = armorTex, specular = 0.22f)
                }
                l.kind == -9 -> {
                    drawCylX(modelMatrix, 0f, 0.18f, 0f, 0.16f, 0.42f, "#1d2024")
                    drawChamfer(modelMatrix, 0f, 0.18f, 0.22f, 0.14f, 0.14f, 0.05f, "#38c8ff", emissive = true)
                }
                l.kind == -10 -> {
                    val col = if (l.storedWeaponId == 1) "#e88820" else "#2098e8"
                    Matrix.translateM(modelMatrix, 0, 0f, 0.18f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.22f, 0.36f, 0.22f)
                    drawMesh(smoothCylMesh, modelMatrix, col, emissiveHex = "#102840", specular = 0.6f)
                }
                l.kind == -11 -> {
                    drawChamfer(modelMatrix, 0f, 0.14f, 0f, 0.22f, 0.20f, 0.40f, "#2a3036", texId = gunmetalTex, specular = 0.7f)
                    drawChamfer(modelMatrix, 0f, 0.25f, 0f, 0.16f, 0.04f, 0.24f, "#ffb020", emissive = true)
                }
                l.kind == -12 -> {
                    Matrix.translateM(modelMatrix, 0, 0f, 0.18f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.20f, 0.34f, 0.20f)
                    drawMesh(smoothCylMesh, modelMatrix, "#9aa6ae", texId = gunmetalTex, specular = 0.4f)
                }
                l.kind == -13 -> {
                    val tCol = if (l.storedWeaponId == 1) "#c2ecff" else "#ff6618"
                    val tEm = if (l.storedWeaponId == 1) "#3377aa" else "#aa2200"
                    Matrix.translateM(modelMatrix, 0, 0f, 0.18f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.18f, 0.34f, 0.18f)
                    drawMesh(smoothCylMesh, modelMatrix, tCol, emissiveHex = tEm, specular = 0.5f)
                }
                else -> {
                    drawChamfer(modelMatrix, 0f, 0.16f, 0f, 0.65f, 0.32f, 0.42f, "#544028", texId = woodTex)
                    drawChamfer(modelMatrix, 0f, 0.34f, 0f, 0.45f, 0.05f, 0.26f, "#ffe296", texId = brassTex, specular = 0.75f)
                }
            }
        }

        // Plane
        if (renderSnap.pInPlane) {
            val planeSkin = GameCatalog.findSkin(renderSnap.planeSkinId)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, 120f, pz)
            Matrix.rotateM(modelMatrix, 0, 90f, 0f, 1f, 0f)
            drawPlane(modelMatrix, planeSkin?.colorA ?: "#7a8278", planeSkin?.colorB ?: "#4c544b", timeSec)
        }

        // Player & Viewmodel
        val charSkin = GameCatalog.findSkin(renderSnap.charSkinId)
        val wepSkin = GameCatalog.findSkin(renderSnap.weaponSkinId)
        val spec = GameCatalog.gunVisualSpec(renderSnap.pWeaponId)
        val isF1View = (renderSnap.pFirstPerson || (renderSnap.pAiming && (renderSnap.pEquippedScope >= 2 || spec.scopeType == "s"))) && !renderSnap.pDriving
        val hidePlayerMesh = renderSnap.pDriving || isF1View || renderSnap.pInPlane || renderSnap.pDead
        val pGround = TerrainField.heightAt(px, pz, mapIdx)

        if (!hidePlayerMesh) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, renderSnap.py, pz)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(renderSnap.pyaw.toDouble()).toFloat(), 0f, 1f, 0f)
            if (renderSnap.pEmoteId >= 0) {
                val ep = renderSnap.pEmoteProgress
                when (renderSnap.pEmoteId) {
                    1 -> Matrix.translateM(modelMatrix, 0, 0f, abs(sin(ep * 12.56f)) * 0.45f, 0f)
                    2 -> Matrix.rotateM(modelMatrix, 0, ep * 720f, 0f, 1f, 0f)
                    else -> Matrix.rotateM(modelMatrix, 0, sin(ep * 18.8f) * 14f, 0f, 0f, 1f)
                }
            }
            if (renderSnap.pSliding) {
                Matrix.rotateM(modelMatrix, 0, -34f, 1f, 0f, 0f)
            }
            drawCharacter(
                baseMatrix = modelMatrix,
                colorA = renderSnap.pColorA,
                colorB = renderSnap.pColorB,
                decorations = charSkin?.decorations ?: "",
                weaponId = renderSnap.pWeaponId,
                weaponSkin = wepSkin,
                walkPhase = if (renderSnap.pFreefalling) 0f else renderSnap.pWalkPhase,
                moveSpeed = if (renderSnap.pFreefalling) 0f else renderSnap.pMoveSpeed,
                leanAmount = renderSnap.pLeanAmount,
                reloading = renderSnap.pReloading,
                airborne = !renderSnap.pFreefalling && (renderSnap.py - pGround) > 0.22f,
                crouching = renderSnap.pCrouching || renderSnap.pKnocked,
                prone = renderSnap.pProne,
                aiming = renderSnap.pAiming,
                kick = renderSnap.pKick,
                muzzleFlash = renderSnap.pMuzzleFlash,
                parachute = renderSnap.pFreefalling && renderSnap.pParachuteOpen,
                altitude = renderSnap.py - pGround,
                timeSec = timeSec,
                isLobby = false,
                landingDip = renderSnap.pLandingDip,
                hitFlinch = renderSnap.pHitFlinch,
                helmetLevel = renderSnap.pHelmetLevel,
                vestLevel = renderSnap.pVestLevel,
                backpackLevel = renderSnap.pBackpackLevel,
                hasSuppressor = renderSnap.pHasSuppressor,
                hasExtendedMag = renderSnap.pHasExtendedMag,
                hasForegrip = renderSnap.pHasForegrip,
                equippedScope = renderSnap.pEquippedScope,
                emoteId = renderSnap.pEmoteId,
                clothTexId = clothTextureForSkin(renderSnap.charSkinId)
            )
        } else if (isF1View && !renderSnap.pInPlane && !renderSnap.pFreefalling && !renderSnap.pDead && !(renderSnap.pAiming && (renderSnap.pEquippedScope >= 2 || spec.scopeType == "s"))) {
            drawFirstPersonViewmodel(
                snap = renderSnap,
                weaponId = renderSnap.pWeaponId,
                weaponSkin = wepSkin,
                kick = renderSnap.pKick,
                aiming = renderSnap.pAiming,
                moveSpeed = renderSnap.pMoveSpeed,
                muzzleFlash = renderSnap.pMuzzleFlash,
                reloading = renderSnap.pReloading,
                timeSec = timeSec
            )
        }

        // Bots, Squad Allies, Zombies, Mutants & Training Target Dummies
        for (bi in 0 until renderSnap.botCount) {
            val b = renderSnap.bots[bi]
            if (!isInView(b.x, b.z, 3f, objDistSq)) continue
            val bdSq = (b.x - px) * (b.x - px) + (b.z - pz) * (b.z - pz)
            val bGround = if (b.freefalling) TerrainField.heightAt(b.x, b.z, mapIdx) else b.y
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(b.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
            when (b.botKind) {
                3 -> drawTargetDummy(modelMatrix, b.hpRatio)
                1, 2 -> drawZombieCharacter(modelMatrix, b, isBoss = b.botKind == 2, timeSec = timeSec)
                else -> drawCharacter(
                    baseMatrix = modelMatrix,
                    colorA = b.colorA,
                    colorB = b.colorB,
                    decorations = "",
                    weaponId = b.weaponId,
                    weaponSkin = null,
                    walkPhase = if (b.freefalling) 0f else b.walkPhase,
                    moveSpeed = if (b.freefalling) 0f else b.moveSpeed,
                    leanAmount = 0f,
                    reloading = b.reloading,
                    airborne = !b.freefalling && (b.y - bGround) > 0.25f,
                    crouching = b.crouching || b.knocked,
                    prone = false,
                    aiming = false,
                    kick = b.kick,
                    muzzleFlash = b.muzzleFlash,
                    parachute = b.freefalling,
                    altitude = b.y - bGround,
                    timeSec = timeSec,
                    isLobby = false,
                    landingDip = b.landingDip,
                    hitFlinch = b.hitFlinch,
                    simplified = bdSq > 22f * 22f,
                    clothTexId = when (bi % 5) {
                        1 -> denimTex
                        2 -> rangerTex
                        3 -> plaidTex
                        4 -> hoodieTex
                        else -> fabricTex
                    }
                )
            }
        }

        // Remote Players
        for (ri in 0 until renderSnap.remoteCount) {
            val rp = renderSnap.remotes[ri]
            if (!isInView(rp.x, rp.z, 3f, objDistSq)) continue
            val rpdSq = (rp.x - px) * (rp.x - px) + (rp.z - pz) * (rp.z - pz)
            val rSkin = GameCatalog.findSkin(rp.charSkinId)
            val rpGround = TerrainField.heightAt(rp.x, rp.z, mapIdx)
            val rpAlt = rp.y - rpGround
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, rp.x, rp.y, rp.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(rp.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
            val distMoved = hypot(rp.targetX - rp.x, rp.targetZ - rp.z)
            drawCharacter(
                baseMatrix = modelMatrix,
                colorA = rSkin?.colorA ?: "#2f7aff",
                colorB = rSkin?.colorB ?: "#1a2a44",
                decorations = rSkin?.decorations ?: "",
                weaponId = rp.weaponId,
                weaponSkin = null,
                walkPhase = rp.walkPhase,
                moveSpeed = (distMoved * 8f).coerceIn(0f, 7.5f),
                leanAmount = 0f,
                reloading = false,
                airborne = rpAlt > 0.25f && rpAlt < 4f,
                crouching = rp.crouching,
                prone = rp.prone,
                aiming = false,
                kick = rp.kick,
                muzzleFlash = rp.firing && rp.kick > 0.08f,
                parachute = rpAlt > 4f,
                altitude = rpAlt,
                timeSec = timeSec,
                isLobby = false,
                simplified = rpdSq > 28f * 28f,
                clothTexId = clothTextureForSkin(rp.charSkinId)
            )
        }

        // Bullets, Rockets, Flares, Shell Casings, Grenades
        for (bi in 0 until renderSnap.bulletCount) {
            val b = renderSnap.bullets[bi]
            val horiz = hypot(b.vx, b.vz).coerceAtLeast(0.01f)
            val pitchDeg = Math.toDegrees(atan2(-b.vy.toDouble(), horiz.toDouble())).toFloat()
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(b.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            when {
                b.isFlare -> {
                    Matrix.scaleM(modelMatrix, 0, 0.24f, 0.24f, 0.24f)
                    drawMesh(sphereMesh, modelMatrix, "#ff2a6d", emissiveHex = "#ff1144")
                }
                b.isExplosive -> {
                    Matrix.scaleM(modelMatrix, 0, 0.16f, 0.16f, 0.95f)
                    drawMesh(boxMesh, modelMatrix, "#354434", emissiveHex = "#ff7711")
                }
                else -> {
                    Matrix.scaleM(modelMatrix, 0, 0.082f, 0.082f, 2.35f)
                    drawMesh(boxMesh, modelMatrix, "#ffda55", emissiveHex = "#ff8811")
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(b.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.040f, 0.040f, 1.45f)
                    drawMesh(boxMesh, modelMatrix, "#ffffff", emissiveHex = "#fff8c4")
                }
            }
        }
        for (pi in 0 until renderSnap.particleCount) {
            val p = renderSnap.particles[pi]
            if (p.kind != 0) continue
            if (abs(p.x - px) > 24f || abs(p.z - pz) > 24f) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.rotateM(modelMatrix, 0, p.age * 880f, 0.7f, 1f, 0.4f)
            Matrix.scaleM(modelMatrix, 0, 0.030f, 0.030f, 0.088f)
            drawMesh(smoothCylMesh, modelMatrix, "#ffebb0", texId = brassTex, specular = 0.92f)
        }
        for (gi in 0 until renderSnap.grenadeCount) {
            val g = renderSnap.grenades[gi]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, g.x, 0.35f + abs(sin(g.timer * 5f)) * 1.1f, g.z)
            Matrix.scaleM(modelMatrix, 0, 0.18f, 0.24f, 0.18f)
            val em = if (g.kind == 2) "#ff4400" else if (g.kind == 3) "#88ddff" else "#000000"
            drawMesh(sphereMesh, modelMatrix, g.colorHex, emissiveHex = em)
        }

        // 2. ALPHA-CUTOUT FOLIAGE PASS (only grass & shrubs pay alpha discard cost!)
        val perfLowGrass = fpsBoostMode == 1 || fpsCap >= 90
        if (renderSnap.grassGeneration != builtGrassGeneration || mapIdx != builtGrassMapIdx || perfLowGrass != builtGrassPerfLow) {
            rebuildGrassChunks(mapIdx, renderSnap.grassGeneration, perfLowGrass)
        }
        val grassRangeSq = if (fpsBoostMode == 1) {
            46f * 46f
        } else when (graphicsQuality) {
            0 -> 44f * 44f
            1 -> 58f * 58f
            2 -> 72f * 72f
            else -> 86f * 86f
        }
        val grassTex = grassTuftTextures[mapIdx]
        useShader(alphaShader, sr, sg, sb, fogNear, fogFar, renderSnap.camX, renderSnap.camY, renderSnap.camZ, timeSec, 0.16f, sunDirX, sunDirY, sunDirZ, sunR, sunG, sunB, hemiScale)
        Matrix.setIdentityM(modelMatrix, 0)
        for (ci in 0 until 36) {
            val cm = grassChunkMeshes[ci] ?: continue
            if (!isInView(grassChunkCentersX[ci], grassChunkCentersZ[ci], 36f, grassRangeSq)) continue
            drawMesh(cm, modelMatrix, "#f0f4e8", texId = grassTex, specular = 0.03f)
        }
        for (oi in obsList.indices) {
            val o = obsList[oi]
            if (o.kind != 6) continue
            val dSq = (o.x - px) * (o.x - px) + (o.z - pz) * (o.z - pz)
            if (dSq > 64f * 64f || !isInView(o.x, o.z, o.r + 3f, 64f * 64f)) continue
            val wind = sin(timeSec * 1.9f + o.x * 0.2f) * 4.5f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, o.x, o.y - 0.05f, o.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, wind, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, o.r * 1.45f, o.h * 1.15f, o.r * 1.45f)
            drawMesh(grassMesh, modelMatrix, o.colorHex, texId = grassTex)
        }

        // 3. TRANSLUCENT PASS (Water Lake, Contact Shadows, Smoke, Explosions, Loot Rings, Rain, Searchlight, Blue Zone)
        useShader(opaqueShader, sr, sg, sb, fogNear, fogFar, renderSnap.camX, renderSnap.camY, renderSnap.camZ, timeSec, 0f, sunDirX, sunDirY, sunDirZ, sunR, sunG, sunB, hemiScale)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        // Sandy shoreline rim & shimmering water lake with caustic ripple UV scroll
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 210f, TerrainField.WATER_LEVEL - 0.14f, 88f)
        Matrix.scaleM(modelMatrix, 0, 69f, 1f, 69f)
        drawMesh(shadowDiscMesh, modelMatrix, if (mapIdx == 2) "#7c868e" else "#9e8d68", alpha = 0.55f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 210f, TerrainField.WATER_LEVEL + sin(timeSec * 1.4f) * 0.02f, 88f)
        drawMesh(
            waterMesh,
            modelMatrix,
            if (mapIdx == 2) "#74b8d6" else "#5caac8",
            alpha = 0.82f,
            texId = waterTex,
            uvOffsetX = (timeSec * 0.022f) % 1f,
            specular = 0.96f
        )

        if (!hidePlayerMesh && (renderSnap.py - pGround) < 12f) {
            drawShadowDisc(px, pz, renderSnap.py, pGround, if (renderSnap.pProne) 1.5f else 0.95f)
        }
        for (bi in 0 until renderSnap.botCount) {
            val b = renderSnap.bots[bi]
            if (abs(b.x - px) < 42f && abs(b.z - pz) < 42f) {
                if (!b.freefalling) {
                    drawShadowDisc(b.x, b.z, b.y, b.y, 0.9f)
                } else {
                    val bGround = TerrainField.heightAt(b.x, b.z, mapIdx)
                    if (b.y - bGround < 12f) drawShadowDisc(b.x, b.z, b.y, bGround, 0.9f)
                }
                if (b.isAlly) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, b.x, b.y + 0.05f, b.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.15f, 1.15f, 1f)
                    drawMesh(ringMesh, modelMatrix, if (b.knocked) "#ffaa00" else "#1ee8ff", emissiveHex = "#0088aa", alpha = 0.78f)
                }
            }
        }
        for (ri in 0 until renderSnap.remoteCount) {
            val rp = renderSnap.remotes[ri]
            if (abs(rp.x - px) < 48f && abs(rp.z - pz) < 48f) {
                val rpGround = TerrainField.heightAt(rp.x, rp.z, mapIdx)
                if (rp.y - rpGround < 12f) {
                    drawShadowDisc(rp.x, rp.z, rp.y, rpGround, 0.95f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, rp.x, rpGround + 0.05f, rp.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.3f, 1.3f, 1f)
                    drawMesh(ringMesh, modelMatrix, "#00f0ff", emissiveHex = "#0099aa", alpha = 0.78f)
                }
            }
        }
        for (ci in 0 until renderSnap.carCount) {
            val car = renderSnap.cars[ci]
            if (abs(car.x - px) < 55f && abs(car.z - pz) < 55f) {
                if (shadowsEnabled) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, car.x, car.groundY + 0.03f, car.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, if (car.vehicleType == 1) 1.2f else 2.4f, 1f, if (car.vehicleType == 1) 2.5f else 4.2f)
                    drawMesh(shadowDiscMesh, modelMatrix, "#000000", alpha = 0.42f)
                }

                if (!car.destroyed && car.vehicleType != 3 && (wKind != 0 || nvg)) {
                    val beamAlpha = if (wKind == 2 || nvg) 0.16f else 0.08f
                    val beamOffsets = if (car.vehicleType == 1) floatArrayOf(0f) else floatArrayOf(-0.72f, 0.72f)
                    val zStart = if (car.vehicleType == 1) 5.5f else 7.2f
                    val beamLen = if (car.vehicleType == 1) 8.5f else 10.5f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, car.x, car.groundY + 0.62f, car.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                    for (bx in beamOffsets) {
                        Matrix.setIdentityM(tmpLocal, 0)
                        Matrix.translateM(tmpLocal, 0, bx, 0f, zStart)
                        Matrix.rotateM(tmpLocal, 0, 90f, 1f, 0f, 0f)
                        Matrix.scaleM(tmpLocal, 0, 1.35f, beamLen, 0.78f)
                        Matrix.multiplyMM(childMatrix, 0, modelMatrix, 0, tmpLocal, 0)
                        drawMesh(smoothCylMesh, childMatrix, "#fff4c2", alpha = beamAlpha, emissiveHex = "#ffe89a")
                    }
                }
            }
        }

        // Kinetic Shield Aura Bubble
        if (renderSnap.kineticShieldActive && !renderSnap.pDead) {
            val shScale = 1.65f + 0.08f * sin(timeSec * 6f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, renderSnap.py + 0.95f, pz)
            Matrix.scaleM(modelMatrix, 0, shScale, shScale * 1.15f, shScale)
            drawMesh(sphereMesh, modelMatrix, "#38d8ff", alpha = 0.24f, emissiveHex = "#1199dd")
        }

        if (renderSnap.hasSupplyDrop && !renderSnap.dropOpened && (renderSnap.dropLanded || renderSnap.dropY < 82f)) {
            val pulse = 0.85f + 0.22f * sin(timeSec * 4.5f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, renderSnap.dropX, renderSnap.dropY + 9f, renderSnap.dropZ)
            Matrix.scaleM(modelMatrix, 0, 0.78f * pulse, 18f, 0.78f * pulse)
            drawMesh(smoothCylMesh, modelMatrix, "#ff3322", alpha = 0.38f, emissiveHex = "#cc2211")
        }

        // Sky Flare Beacon
        if (renderSnap.hasFlareSky) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, renderSnap.flareX, renderSnap.flareY, renderSnap.flareZ)
            Matrix.scaleM(modelMatrix, 0, 1.3f, 1.3f, 1.3f)
            drawMesh(sphereMesh, modelMatrix, "#ff2255", alpha = 0.85f, emissiveHex = "#ff4488")
        }

        // Tactical Ping Marker Beam
        if (renderSnap.hasPin) {
            val pPulse = 0.9f + 0.2f * sin(timeSec * 5f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, renderSnap.pinX, renderSnap.pinY + 12f, renderSnap.pinZ)
            Matrix.scaleM(modelMatrix, 0, 0.24f * pPulse, 24f, 0.24f * pPulse)
            drawMesh(smoothCylMesh, modelMatrix, "#ffd43b", alpha = 0.55f, emissiveHex = "#ffaa00")
        }

        // Tactical Grenade Blast / Smoke / Molotov / Flash Warning Rings on Ground
        for (gi in 0 until renderSnap.grenadeCount) {
            val g = renderSnap.grenades[gi]
            if (abs(g.x - px) > 45f || abs(g.z - pz) > 45f) continue
            val gGround = TerrainField.heightAt(g.x, g.z, mapIdx)
            val pulse = 1.45f + 0.48f * abs(sin(timeSec * 10f))
            val rCol = when (g.kind) {
                1 -> "#9fd6f0"
                2 -> "#ff8822"
                3 -> "#b8f4ff"
                else -> "#ff3322"
            }
            val rEm = when (g.kind) {
                1 -> "#5599bb"
                2 -> "#dd5500"
                3 -> "#44bbff"
                else -> "#dd2211"
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, g.x, gGround + 0.07f, g.z)
            Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, pulse, pulse, 1f)
            drawMesh(ringMesh, modelMatrix, rCol, alpha = 0.68f, emissiveHex = rEm)
        }

        // Molotov Fire Pools
        for (fi in 0 until renderSnap.firePoolCount) {
            val fp = renderSnap.firePools[fi]
            val fade = (fp.timer / 2.0f).coerceIn(0.25f, 1f)
            val flicker = 3.2f + 0.45f * sin(timeSec * 14f + fp.x)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, fp.x, fp.y + 0.06f, fp.z)
            Matrix.scaleM(modelMatrix, 0, flicker, 1f, flicker)
            drawMesh(shadowDiscMesh, modelMatrix, "#ff5500", alpha = 0.55f * fade, emissiveHex = "#ff4400")
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, fp.x, fp.y + 0.14f, fp.z)
            Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, flicker * 0.85f, flicker * 0.85f, 1f)
            drawMesh(ringMesh, modelMatrix, "#ffaa22", alpha = 0.72f * fade, emissiveHex = "#ff6600")
        }

        for (ei in 0 until renderSnap.explosionCount) {
            val ex = renderSnap.explosions[ei]
            val t = (ex.age / ex.maxAge).coerceIn(0f, 1f)
            val rad = 0.85f + t * 5.6f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, ex.x, ex.y + t * 1.6f, ex.z)
            Matrix.scaleM(modelMatrix, 0, rad, rad, rad)
            drawMesh(sphereMesh, modelMatrix, "#ff6611", alpha = (1f - t) * 0.78f, emissiveHex = "#ff8822")

            if (t < 0.65f) {
                val coreRad = rad * 0.48f
                val coreAlpha = ((1f - t / 0.65f) * 0.92f).coerceIn(0f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, ex.x, ex.y + t * 1.1f, ex.z)
                Matrix.scaleM(modelMatrix, 0, coreRad, coreRad, coreRad)
                drawMesh(sphereMesh, modelMatrix, "#fff8d6", alpha = coreAlpha, emissiveHex = "#ffffff")
            }

            val ringScale = 1.2f + t * 9.5f
            val exG = TerrainField.heightAt(ex.x, ex.z, mapIdx)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, ex.x, exG + 0.08f, ex.z)
            Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, ringScale, ringScale, 1f)
            drawMesh(ringMesh, modelMatrix, "#ffb347", alpha = (1f - t) * 0.65f, emissiveHex = "#ff7711")
        }

        for (pi in 0 until renderSnap.particleCount) {
            val p = renderSnap.particles[pi]
            if (p.kind == 0) continue
            if (abs(p.x - px) > 105f || abs(p.z - pz) > 105f) continue
            val t = (p.age / p.maxAge).coerceIn(0f, 1f)
            val fade = (1f - t)
            when (p.kind) {
                1 -> {
                    val s = p.size * (0.9f + t * 1.5f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                    Matrix.scaleM(modelMatrix, 0, s, s, s)
                    drawMesh(sphereMesh, modelMatrix, p.colorHex, alpha = fade * 0.85f)
                }
                2, 4 -> {
                    val s = p.size * (1f - t * 0.45f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                    Matrix.rotateM(modelMatrix, 0, p.age * 520f, 1f, 0.6f, 0.2f)
                    Matrix.scaleM(modelMatrix, 0, s, s, s * 2.4f)
                    drawMesh(boxMesh, modelMatrix, p.colorHex, alpha = fade * 0.95f, emissiveHex = p.emissiveHex)
                }
                else -> {
                    val s = p.size * (0.85f + t * 2.1f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                    Matrix.scaleM(modelMatrix, 0, s, s * 0.8f, s)
                    drawMesh(sphereMesh, modelMatrix, p.colorHex, alpha = fade * 0.42f)
                }
            }
        }

        for (si in 0 until renderSnap.smokeCount) {
            val sc = renderSnap.smokeClouds[si]
            val fade = (sc.timer / 2.2f).coerceIn(0f, 1f)
            val grow = ((14f - sc.timer) / 1.2f).coerceIn(0.35f, 1f)
            for (k in 0..4) {
                val ang = k * 1.25f + timeSec * 0.25f
                val ox = cos(ang) * (if (k == 0) 0f else 2.6f * grow)
                val oz = sin(ang) * (if (k == 0) 0f else 2.6f * grow)
                val oy = if (k == 0) 2.2f else 1.55f + (k % 2) * 0.7f
                val rad = (if (k == 0) 3.8f else 3.1f) * grow
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sc.x + ox, sc.y + oy, sc.z + oz)
                Matrix.scaleM(modelMatrix, 0, rad, rad * 0.85f, rad)
                drawMesh(sphereMesh, modelMatrix, "#d8dee2", alpha = 0.44f * fade)
            }
        }

        for (li in 0 until renderSnap.lootCount) {
            val l = renderSnap.loot[li]
            if (!isInView(l.x, l.z, 2f, 38f * 38f)) continue
            val ly = l.groundY
            when {
                l.kind >= 0 -> {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, l.x, ly + 0.05f, l.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    drawMesh(ringMesh, modelMatrix, "#ffd24a", alpha = 0.55f, emissiveHex = "#664400")
                }
                l.kind == -4 -> {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, l.x, ly + 0.06f, l.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.8f, 0.8f, 1f)
                    drawMesh(ringMesh, modelMatrix, "#ffe066", alpha = 0.75f, emissiveHex = "#cc8800")
                }
                l.kind == -5 -> {
                    val p = 0.95f + 0.14f * sin(timeSec * 4f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, l.x, ly + 0.06f, l.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, p, p, 1f)
                    drawMesh(ringMesh, modelMatrix, "#4cff88", alpha = 0.72f, emissiveHex = "#11aa44")
                }
                l.kind in -13..-6 -> {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, l.x, ly + 0.05f, l.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.72f, 0.72f, 1f)
                    drawMesh(ringMesh, modelMatrix, "#40d4ff", alpha = 0.58f, emissiveHex = "#116688")
                }
            }
        }

        // Red Zone Danger Boundary
        if (renderSnap.redZoneActive) {
            val rzG = TerrainField.heightAt(renderSnap.redZoneX, renderSnap.redZoneZ, mapIdx)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, renderSnap.redZoneX, rzG + 0.15f, renderSnap.redZoneZ)
            Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, renderSnap.redZoneR, renderSnap.redZoneR, 1f)
            drawMesh(ringMesh, modelMatrix, "#ff2222", alpha = 0.45f, emissiveHex = "#cc1111")
        }

        // Sweeping Helicopter Searchlight Cone
        if (renderSnap.hasHeli) {
            val sweepRot = sin(timeSec * 1.4f) * 18f
            val beamAlpha = if (wKind == 2) 0.24f else 0.12f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, renderSnap.heliX, renderSnap.heliY - 11f, renderSnap.heliZ)
            Matrix.rotateM(modelMatrix, 0, sweepRot, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 5.2f, 22f, 5.2f)
            drawMesh(smoothCylMesh, modelMatrix, "#fff4c2", alpha = beamAlpha, emissiveHex = "#ffe89a")
        }

        // 3D Storm Rain Streaks
        if (wKind == 3 && !nvg && !renderSnap.pInPlane) {
            val baseY = renderSnap.py
            for (ri in 0 until 26) {
                val h1 = ((ri * 73 + 19) % 100) / 100f
                val h2 = ((ri * 137 + 43) % 100) / 100f
                val rx = px + (h1 - 0.5f) * 28f
                val rz = pz + (h2 - 0.5f) * 28f
                val ry = baseY + 12f - ((timeSec * 22f + ri * 1.7f) % 16f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, rx, ry, rz)
                Matrix.rotateM(modelMatrix, 0, 7f, 0f, 0f, 1f)
                Matrix.scaleM(modelMatrix, 0, 0.025f, 1.35f, 0.025f)
                drawMesh(boxMesh, modelMatrix, "#cce2f8", alpha = 0.42f, emissiveHex = "#789cc2")
            }
        }

        // Electric Blue Zone Wall
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, renderSnap.zoneX, 32f, renderSnap.zoneZ)
        Matrix.scaleM(modelMatrix, 0, renderSnap.zoneR, 1f, renderSnap.zoneR)
        drawMesh(openCylMesh, modelMatrix, "#0099ff", alpha = 0.24f, emissiveHex = "#1177dd")

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun rebuildGrassChunks(mapIdx: Int, grassGen: Int, perfLowGrass: Boolean) {
        builtGrassGeneration = grassGen
        builtGrassMapIdx = mapIdx
        builtGrassPerfLow = perfLowGrass
        for (i in 0 until 36) {
            val old = grassChunkMeshes[i]
            if (old != null && old.vboId > 0) {
                tmpVboIds[0] = old.vboId
                GLES20.glDeleteBuffers(1, tmpVboIds, 0)
                if (boundVbo == old.vboId) boundVbo = 0
                old.vboId = 0
            }
        }
        val grassSnapshot = synchronized(sim.lock) { sim.grass.toList() }
        val buckets = Array(36) { ArrayList<GrassProp>(110) }
        val stepSize = GameCatalog.MAP_SIZE / grassChunkGrid
        for (g in grassSnapshot) {
            val gx = (g.x / stepSize).toInt().coerceIn(0, grassChunkGrid - 1)
            val gz = (g.z / stepSize).toInt().coerceIn(0, grassChunkGrid - 1)
            buckets[gz * grassChunkGrid + gx].add(g)
        }
        val keepFraction = when {
            graphicsQuality == 0 -> 3
            perfLowGrass || graphicsQuality == 1 -> 2
            else -> 1
        }
        for (gz in 0 until grassChunkGrid) {
            for (gx in 0 until grassChunkGrid) {
                val idx = gz * grassChunkGrid + gx
                grassChunkCentersX[idx] = (gx + 0.5f) * stepSize
                grassChunkCentersZ[idx] = (gz + 0.5f) * stepSize
                val raw = buckets[idx]
                val filtered = if (keepFraction > 1 && raw.isNotEmpty()) {
                    raw.filterIndexed { i, _ -> i % keepFraction == 0 }
                } else raw
                grassChunkMeshes[idx] = MeshBuilder.batchedGrassChunk(filtered, mapIdx, 1.12f, 0.92f)
            }
        }
    }

    private fun drawShadowDisc(x: Float, z: Float, yWorld: Float, groundY: Float, scale: Float) {
        if (!shadowsEnabled) return
        val alt = (yWorld - groundY).coerceAtLeast(0f)
        val fade = (1f - alt / 12f).coerceIn(0f, 1f)
        if (fade <= 0.02f) return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, groundY + 0.03f, z)
        Matrix.scaleM(modelMatrix, 0, scale * (0.7f + 0.3f * fade), 1f, scale * (0.7f + 0.3f * fade))
        drawMesh(shadowDiscMesh, modelMatrix, "#000000", alpha = 0.38f * fade)
    }

    private fun drawCar(base: FloatArray, colorHex: String) {
        drawChamfer(base, 0f, 0.64f, -0.15f, 2.06f, 0.56f, 3.85f, colorHex, texId = suvMetalTex, specular = 0.48f)
        drawChamfer(base, 0f, 0.76f, 1.42f, 1.90f, 0.36f, 1.28f, colorHex, texId = suvMetalTex, specular = 0.52f)
        drawChamfer(base, 0f, 0.46f, 2.08f, 2.02f, 0.22f, 0.18f, "#1e2022", texId = gunmetalTex, specular = 0.5f)
        drawChamfer(base, 0f, 0.72f, 2.07f, 1.15f, 0.28f, 0.08f, "#16181a", texId = gunmetalTex)
        drawChamfer(base, -0.74f, 0.72f, 2.08f, 0.26f, 0.18f, 0.06f, "#fff3cc", emissive = true)
        drawChamfer(base, 0.74f, 0.72f, 2.08f, 0.26f, 0.18f, 0.06f, "#fff3cc", emissive = true)
        drawChamfer(base, -0.76f, 0.68f, -2.08f, 0.32f, 0.18f, 0.06f, "#ff2222", emissive = true)
        drawChamfer(base, 0.76f, 0.68f, -2.08f, 0.32f, 0.18f, 0.06f, "#ff2222", emissive = true)
        drawChamferRot(base, 0f, 1.16f, 0.72f, 1.66f, 0.56f, 0.09f, "#6498b8", -32f, 0f, specular = 0.85f)
        drawChamfer(base, 0f, 1.18f, -0.46f, 1.76f, 0.62f, 2.15f, "#54829c", specular = 0.78f)
        drawChamfer(base, 0f, 1.54f, -0.45f, 1.84f, 0.10f, 2.28f, colorHex, texId = suvMetalTex, specular = 0.45f)
        drawChamfer(base, -0.96f, 1.02f, 0.75f, 0.14f, 0.10f, 0.08f, "#222426")
        drawChamfer(base, 0.96f, 1.02f, 0.75f, 0.14f, 0.10f, 0.08f, "#222426")
        drawChamfer(base, 0f, 1.63f, -0.45f, 1.56f, 0.06f, 1.90f, "#2a2d30", texId = gunmetalTex)
        drawCylAxisX(base, 0f, 0.92f, -2.14f, 0.74f, 0.24f, "#191b1c")
        val wheels = arrayOf(-1.04f to 1.38f, 1.04f to 1.38f, -1.04f to -1.38f, 1.04f to -1.38f)
        for ((wx, wz) in wheels) {
            drawWheel(base, wx, 0.36f, wz)
        }
    }

    private fun drawMotorcycle(base: FloatArray, colorHex: String) {
        drawChamfer(base, 0f, 0.62f, 0.0f, 0.44f, 0.42f, 1.42f, colorHex, texId = suvMetalTex, specular = 0.65f)
        drawChamfer(base, 0f, 0.78f, -0.35f, 0.36f, 0.16f, 0.72f, "#1d1f22", texId = fabricTex)
        drawChamferRot(base, 0f, 0.96f, 0.68f, 0.40f, 0.38f, 0.10f, "#5496be", -38f, 0f, specular = 0.88f)
        drawChamfer(base, 0f, 0.72f, 0.94f, 0.28f, 0.18f, 0.12f, "#fff3cc", emissive = true)
        drawChamfer(base, 0f, 0.64f, -0.96f, 0.22f, 0.14f, 0.10f, "#ff2222", emissive = true)
        drawChamfer(base, 0f, 1.04f, 0.56f, 0.94f, 0.07f, 0.08f, "#222528", texId = gunmetalTex)
        drawWheel(base, 0f, 0.36f, 0.94f)
        drawWheel(base, 0f, 0.36f, -0.92f)
    }

    private fun drawArmoredBuggy(base: FloatArray, colorHex: String) {
        drawChamfer(base, 0f, 0.62f, 0f, 2.02f, 0.52f, 3.65f, colorHex, texId = containerTex, specular = 0.38f)
        drawChamfer(base, 0f, 1.18f, -0.15f, 1.64f, 0.58f, 1.95f, "#2a3028", texId = containerTex, specular = 0.42f)
        drawChamfer(base, 0f, 1.52f, -0.15f, 1.52f, 0.12f, 1.72f, "#384232", texId = suvMetalTex)
        drawCylX(base, 0f, 1.72f, 0.12f, 0.14f, 1.45f, "#1c1f22")
        drawChamfer(base, 0f, 0.64f, 1.94f, 1.88f, 0.34f, 0.22f, "#1b1d1f", texId = gunmetalTex)
        drawChamfer(base, -0.68f, 0.72f, 2.04f, 0.24f, 0.16f, 0.06f, "#ffe89a", emissive = true)
        drawChamfer(base, 0.68f, 0.72f, 2.04f, 0.24f, 0.16f, 0.06f, "#ffe89a", emissive = true)
        val wheels = arrayOf(-1.08f to 1.34f, 1.08f to 1.34f, -1.08f to -1.34f, 1.08f to -1.34f)
        for ((wx, wz) in wheels) drawWheel(base, wx, 0.40f, wz)
    }

    private fun drawSpeedboat(base: FloatArray, colorHex: String) {
        drawChamfer(base, 0f, 0.44f, -0.25f, 2.15f, 0.64f, 4.25f, colorHex, texId = suvMetalTex, specular = 0.62f)
        drawChamfer(base, 0f, 0.48f, 2.15f, 1.25f, 0.52f, 1.15f, colorHex, texId = suvMetalTex, specular = 0.62f)
        drawChamfer(base, 0f, 0.86f, 0.65f, 1.72f, 0.36f, 0.95f, "#70b4d8", specular = 0.90f)
        drawChamfer(base, -0.64f, 0.72f, -0.75f, 0.46f, 0.32f, 0.88f, "#e2e6ea", texId = fabricTex)
        drawChamfer(base, 0.64f, 0.72f, -0.75f, 0.46f, 0.32f, 0.88f, "#e2e6ea", texId = fabricTex)
        drawChamfer(base, 0f, 0.56f, -2.55f, 0.42f, 0.66f, 0.52f, "#1e2024", texId = gunmetalTex)
    }

    private fun drawHelicopter(base: FloatArray, timeSec: Float) {
        drawChamfer(base, 0f, 0f, 0f, 1.85f, 1.65f, 4.8f, "#2d382c", texId = containerTex, specular = 0.42f)
        drawChamfer(base, 0f, 0.12f, 2.55f, 1.48f, 1.15f, 1.45f, "#5482a0", specular = 0.88f)
        drawChamfer(base, 0f, 0.28f, -4.6f, 0.42f, 0.46f, 4.8f, "#2d382c", texId = containerTex)
        drawChamfer(base, 0f, 0.88f, -6.9f, 0.18f, 1.25f, 0.85f, "#3b4639", texId = suvMetalTex)
        drawChamfer(base, -1.65f, -0.15f, 0.25f, 1.55f, 0.16f, 0.65f, "#1e2320", texId = gunmetalTex)
        drawChamfer(base, 1.65f, -0.15f, 0.25f, 1.55f, 0.16f, 0.65f, "#1e2320", texId = gunmetalTex)
        drawChamfer(base, -1.1f, -1.15f, 0f, 0.14f, 0.14f, 3.8f, "#222426")
        drawChamfer(base, 1.1f, -1.15f, 0f, 0.14f, 0.14f, 3.8f, "#222426")
        val spin = (timeSec * 1450f) % 360f
        drawCylAxisX(base, 0f, 1.12f, 0.1f, 0.42f, 0.65f, "#181a1c")
        drawBoxRot(base, 0f, 1.38f, 0.1f, 9.6f, 0.08f, 0.34f, "#141618", 0f, spin)
        drawBoxRot(base, 0f, 1.38f, 0.1f, 0.34f, 0.08f, 9.6f, "#141618", 0f, spin)
        drawBox(base, 0f, 0.95f, 2.95f, 0.24f, 0.24f, 0.24f, "#ff3322", emissive = true)
    }

    private fun drawTargetDummy(base: FloatArray, hpRatio: Float) {
        drawChamfer(base, 0f, 0.52f, 0f, 0.18f, 1.05f, 0.18f, "#383c40", texId = gunmetalTex)
        drawChamfer(base, 0f, 0.06f, 0f, 0.82f, 0.12f, 0.56f, "#222528", texId = gunmetalTex)
        val col = if (hpRatio < 0.45f) "#ff5522" else "#ff8811"
        drawChamfer(base, 0f, 1.32f, 0f, 0.72f, 0.84f, 0.14f, col, emissive = true, specular = 0.35f)
        drawChamfer(base, 0f, 1.32f, 0.08f, 0.36f, 0.42f, 0.04f, "#ffffff", emissive = true)
        drawChamfer(base, 0f, 1.92f, 0f, 0.32f, 0.34f, 0.14f, "#ffd84d", emissive = true)
    }

    private fun drawZombieCharacter(base: FloatArray, b: BotRenderData, isBoss: Boolean, timeSec: Float) {
        val sc = if (isBoss) 1.48f else 1.0f
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.scaleM(tmpLocal, 0, sc, sc, sc)
        Matrix.multiplyMM(tmpPelvLocal, 0, base, 0, tmpLocal, 0)
        val zMat = tmpPelvLocal
        val bob = abs(sin(b.walkPhase)) * 0.05f
        val skinCol = if (isBoss) "#4c1c24" else b.colorA
        val clothCol = if (isBoss) "#201418" else b.colorB
        val eyeCol = if (isBoss) "#ff2233" else "#55ff44"
        drawChamfer(zMat, 0f, 1.08f + bob, 0f, 0.48f, 0.66f, 0.32f, clothCol, texId = fabricTex)
        drawChamfer(zMat, -0.13f, 0.42f, sin(b.walkPhase) * 0.18f, 0.18f, 0.76f, 0.18f, clothCol, texId = fabricTex)
        drawChamfer(zMat, 0.13f, 0.42f, -sin(b.walkPhase) * 0.18f, 0.18f, 0.76f, 0.18f, clothCol, texId = fabricTex)
        drawChamferRot(zMat, -0.32f, 1.25f + bob, 0.36f, 0.14f, 0.14f, 0.72f, skinCol, -12f, 0f)
        drawChamferRot(zMat, 0.32f, 1.25f + bob, 0.36f, 0.14f, 0.14f, 0.72f, skinCol, -12f, 0f)
        drawChamfer(zMat, 0f, 1.62f + bob, 0.04f, 0.28f, 0.30f, 0.28f, skinCol, texId = skinTex)
        drawBox(zMat, -0.065f, 1.65f + bob, 0.19f, 0.055f, 0.045f, 0.03f, eyeCol, emissive = true)
        drawBox(zMat, 0.065f, 1.65f + bob, 0.19f, 0.055f, 0.045f, 0.03f, eyeCol, emissive = true)
        if (isBoss) {
            val pulse = 0.9f + 0.2f * sin(timeSec * 6f)
            drawBox(zMat, 0f, 1.15f + bob, 0.17f, 0.18f * pulse, 0.18f * pulse, 0.04f, "#ff3311", emissive = true)
        }
    }

    private fun drawWheel(parent: FloatArray, x: Float, y: Float, z: Float) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        Matrix.rotateM(tmpLocal, 0, 90f, 0f, 0f, 1f)
        Matrix.scaleM(tmpLocal, 0, 0.74f, 0.30f, 0.74f)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, "#181a1b", texId = gunmetalTex, specular = 0.18f)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        Matrix.rotateM(tmpLocal, 0, 90f, 0f, 0f, 1f)
        Matrix.scaleM(tmpLocal, 0, 0.40f, 0.32f, 0.40f)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, "#9aa0a6", texId = gunmetalTex, specular = 0.75f)
    }

    private fun drawCylAxisX(parent: FloatArray, x: Float, y: Float, z: Float, diameter: Float, thickness: Float, colorHex: String) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        Matrix.rotateM(tmpLocal, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(tmpLocal, 0, diameter, thickness, diameter)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, colorHex, texId = gunmetalTex, specular = 0.55f)
    }

    private fun drawSupplyDrop(base: FloatArray, withParachute: Boolean, timeSec: Float) {
        drawChamfer(base, 0f, 0.55f, 0f, 1.32f, 1.12f, 1.32f, "#f2d6ce", texId = supplyCrateTex, specular = 0.28f)
        drawChamfer(base, 0f, 1.14f, 0f, 1.40f, 0.16f, 1.40f, "#2255aa", texId = suvMetalTex, specular = 0.42f)
        drawChamfer(base, 0f, 0.55f, 0.67f, 0.92f, 0.72f, 0.07f, "#2255aa", texId = suvMetalTex)
        drawChamfer(base, 0f, 1.24f, 0f, 0.45f, 0.08f, 0.45f, "#ffd24a", emissive = true)
        if (withParachute) {
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.multiplyMM(childMatrix, 0, base, 0, translationMatrix(0f, 4.4f, 0f), 0)
            Matrix.rotateM(childMatrix, 0, sin(timeSec * 2f) * 6f, 0f, 0f, 1f)
            drawMesh(parachuteMesh, childMatrix, "#ffffff", texId = parachuteTex)
        }
    }

    private fun drawDeathCrate(base: FloatArray, timeSec: Float) {
        drawChamfer(base, 0f, 0.25f, 0f, 0.92f, 0.46f, 0.64f, "#a8825a", texId = woodTex, specular = 0.22f)
        drawChamfer(base, 0f, 0.50f, 0f, 0.98f, 0.11f, 0.70f, "#435238", texId = suvMetalTex, specular = 0.35f)
        drawChamfer(base, -0.28f, 0.48f, 0.35f, 0.12f, 0.14f, 0.04f, "#ffe090", texId = brassTex, specular = 0.85f)
        drawChamfer(base, 0.28f, 0.48f, 0.35f, 0.12f, 0.14f, 0.04f, "#ffe090", texId = brassTex, specular = 0.85f)
        val glowPulse = if (sin(timeSec * 5f) > 0f) "#52ff8a" else "#2acc64"
        drawChamfer(base, 0f, 0.57f, 0f, 0.26f, 0.05f, 0.26f, glowPulse, emissive = true)
    }

    private fun drawVendingMachine(base: FloatArray, timeSec: Float) {
        drawChamfer(base, 0f, 1.15f, 0f, 1.38f, 2.30f, 0.94f, "#2a342c", texId = containerTex, specular = 0.42f)
        drawChamfer(base, 0f, 2.18f, 0.49f, 1.24f, 0.26f, 0.06f, "#ffb020", emissive = true)
        drawChamfer(base, 0f, 1.35f, 0.48f, 1.06f, 1.18f, 0.05f, "#18c8ff", emissive = true, specular = 0.9f)
        drawChamfer(base, 0f, 1.62f, 0.51f, 0.84f, 0.08f, 0.04f, "#16201a")
        drawChamfer(base, 0f, 1.22f, 0.51f, 0.84f, 0.08f, 0.04f, "#16201a")
        drawChamfer(base, -0.18f, 1.74f, 0.51f, 0.38f, 0.10f, 0.04f, "#ffd24a", emissive = true)
        drawChamfer(base, 0.24f, 1.34f, 0.51f, 0.22f, 0.16f, 0.04f, "#ff3b3b", emissive = true)
        drawChamfer(base, 0f, 0.38f, 0.49f, 0.92f, 0.36f, 0.08f, "#141816")
        val beaconCol = if (sin(timeSec * 4.5f) > 0f) "#38f2ff" else "#ffb020"
        drawChamfer(base, 0f, 2.40f, 0f, 0.30f, 0.18f, 0.30f, beaconCol, emissive = true)
    }

    private fun drawPlane(base: FloatArray, colA: String, colB: String, timeSec: Float = 0f) {
        drawCylAxisX(base, 0f, 0f, 0f, 2.65f, 11.8f, colA)
        drawChamfer(base, 0f, 0.38f, 5.45f, 1.65f, 0.72f, 1.35f, "#5a8eb0", specular = 0.85f)
        drawChamfer(base, 0f, 0.65f, 0.4f, 15.6f, 0.32f, 2.85f, colB, texId = suvMetalTex, specular = 0.45f)
        drawChamfer(base, 0f, 1.95f, -5.0f, 0.32f, 2.85f, 2.15f, colB, texId = suvMetalTex, specular = 0.45f)
        drawChamfer(base, 0f, 0.55f, -5.1f, 5.2f, 0.24f, 1.45f, colB, texId = suvMetalTex, specular = 0.45f)
        val spin = (timeSec * 960f) % 360f
        for (px in floatArrayOf(-4.8f, -2.5f, 2.5f, 4.8f)) {
            drawCylAxisX(base, px, 0.42f, 1.55f, 0.68f, 2.1f, "#2c3236")
            drawBoxRot(base, px, 0.42f, 2.65f, 1.75f, 0.12f, 0.06f, "#181a1c", 0f, spin)
            drawBoxRot(base, px, 0.42f, 2.65f, 0.12f, 1.75f, 0.06f, "#181a1c", 0f, spin)
        }
    }

    private fun drawFirstPersonViewmodel(
        snap: RenderFrameSnapshot,
        weaponId: Int,
        weaponSkin: SkinItem?,
        kick: Float,
        aiming: Boolean,
        moveSpeed: Float,
        muzzleFlash: Boolean,
        reloading: Boolean,
        timeSec: Float
    ) {
        val fx = snap.lookAtX - snap.camX
        val fy = snap.lookAtY - snap.camY
        val fz = snap.lookAtZ - snap.camZ
        val fLen = hypot(hypot(fx, fy), fz).coerceAtLeast(1e-4f)
        val fnx = fx / fLen; val fny = fy / fLen; val fnz = fz / fLen

        var rx = -fnz
        var rz = fnx
        val rLen = hypot(rx, rz).coerceAtLeast(1e-4f)
        rx /= rLen; rz /= rLen
        val ux = -fny * rz
        val uy = fnz * rx - fnx * rz
        val uz = fny * rx

        val stride = (moveSpeed / 6f).coerceIn(0f, 1f)
        val cantMix = if (!aiming && !reloading && kick < 0.04f && moveSpeed > 4.6f) {
            ((moveSpeed - 4.6f) / 2.2f).coerceIn(0f, 1f)
        } else 0f
        val bobScale = if (aiming) 0.25f else 1.0f
        val swayX = (sin(timeSec * 8.8f) * 0.017f * stride + sin(timeSec * 1.8f) * 0.003f) * bobScale
        val swayY = (abs(cos(timeSec * 8.8f)) * -0.019f * stride + cos(timeSec * 2.2f) * 0.004f) * bobScale
        val reloadDrop = if (reloading) -0.14f - 0.03f * abs(sin(timeSec * 6f)) else 0f

        val xOff = (if (aiming) 0.0f else 0.24f - 0.04f * cantMix) + swayX
        val yOff = (if (aiming) -0.14f else -0.22f - 0.035f * cantMix) + swayY + reloadDrop
        val zOff = (if (aiming) 0.42f else 0.52f) - kick * 0.55f

        tmpVm[0] = rx; tmpVm[1] = 0f; tmpVm[2] = rz; tmpVm[3] = 0f
        tmpVm[4] = ux; tmpVm[5] = uy; tmpVm[6] = uz; tmpVm[7] = 0f
        tmpVm[8] = fnx; tmpVm[9] = fny; tmpVm[10] = fnz; tmpVm[11] = 0f
        tmpVm[12] = snap.camX + rx * xOff + ux * yOff + fnx * zOff
        tmpVm[13] = snap.camY + uy * yOff + fny * zOff
        tmpVm[14] = snap.camZ + rz * xOff + uz * yOff + fnz * zOff
        tmpVm[15] = 1f
        val vm = tmpVm

        if (reloading) {
            Matrix.rotateM(vm, 0, -24f, 1f, 0f, 0f)
            Matrix.rotateM(vm, 0, 18f, 0f, 1f, 0f)
        } else if (snap.pInspectProgress > 0.001f) {
            val insp = sin(snap.pInspectProgress * 3.1416f)
            Matrix.rotateM(vm, 0, -34f * insp, 0f, 1f, 0f)
            Matrix.rotateM(vm, 0, 22f * insp, 0f, 0f, 1f)
        } else {
            if (cantMix > 0.01f) {
                Matrix.rotateM(vm, 0, -28f * cantMix, 0f, 1f, 0f)
                Matrix.rotateM(vm, 0, 16f * cantMix, 0f, 0f, 1f)
            }
            if (kick > 0.005f) {
                Matrix.rotateM(vm, 0, -kick * 26f, 1f, 0f, 0f)
                Matrix.rotateM(vm, 0, -kick * 11f, 0f, 0f, 1f)
            }
        }

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0.05f, -0.14f, -0.14f)
        Matrix.rotateM(tmpLocal, 0, 82f, 1f, 0f, 0f)
        Matrix.multiplyMM(childMatrix, 0, vm, 0, tmpLocal, 0)
        drawMesh(armForeMesh, childMatrix, "#ffffff", texId = skinTex, specular = 0.16f)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, -0.09f, -0.11f, 0.12f)
        Matrix.rotateM(tmpLocal, 0, 74f, 1f, 0f, 0f)
        Matrix.rotateM(tmpLocal, 0, -18f, 0f, 0f, 1f)
        Matrix.multiplyMM(childMatrix, 0, vm, 0, tmpLocal, 0)
        drawMesh(armForeMesh, childMatrix, "#ffffff", texId = skinTex, specular = 0.16f)
        drawDetailedGunAtLocal(
            vm, weaponId, weaponSkin, kick, timeSec, muzzleFlash,
            hasSuppressor = snap.pHasSuppressor,
            hasExtendedMag = snap.pHasExtendedMag,
            hasForegrip = snap.pHasForegrip,
            equippedScope = snap.pEquippedScope,
            laserActive = aiming && (snap.pHasForegrip || snap.pHoldBreathActive)
        )
    }

    private fun drawCharacter(
        baseMatrix: FloatArray,
        colorA: String,
        colorB: String,
        decorations: String,
        weaponId: Int,
        weaponSkin: SkinItem?,
        walkPhase: Float,
        moveSpeed: Float,
        leanAmount: Float,
        reloading: Boolean,
        airborne: Boolean,
        crouching: Boolean,
        prone: Boolean,
        aiming: Boolean,
        kick: Float,
        muzzleFlash: Boolean = false,
        parachute: Boolean,
        altitude: Float,
        timeSec: Float,
        isLobby: Boolean,
        landingDip: Float = 0f,
        hitFlinch: Float = 0f,
        helmetLevel: Int = 2,
        vestLevel: Int = 2,
        backpackLevel: Int = 2,
        simplified: Boolean = false,
        hasSuppressor: Boolean = false,
        hasExtendedMag: Boolean = false,
        hasForegrip: Boolean = false,
        equippedScope: Int = 0,
        emoteId: Int = -1,
        clothTexId: Int = 0
    ) {
        val activeClothTex = if (clothTexId != 0) clothTexId else fabricTex
        val strideFactor = (moveSpeed / 5.5f).coerceIn(0f, 1f)
        val breath = sin(timeSec * 2.3f)
        val swing = if (!prone && !airborne) {
            Math.toDegrees(sin(walkPhase.toDouble()) * 0.72 * strideFactor).toFloat()
        } else 0f
        val landFlex = landingDip * 34f
        val leftKneeBend = when {
            airborne -> 44f
            crouching -> 72f + max(0f, -sin(walkPhase + 0.55f) * 18f * strideFactor)
            else -> max(0f, -sin(walkPhase + 0.55f) * 58f * strideFactor) + landFlex
        }
        val rightKneeBend = when {
            airborne -> 30f
            crouching -> 72f + max(0f, sin(walkPhase + 0.55f) * 18f * strideFactor)
            else -> max(0f, sin(walkPhase + 0.55f) * 58f * strideFactor) + landFlex
        }

        val pelvisMat = tmpPelvis
        Matrix.setIdentityM(childMatrix, 0)
        when {
            prone -> {
                val crawlBob = abs(sin(walkPhase.toDouble())).toFloat() * 0.025f * strideFactor
                Matrix.translateM(childMatrix, 0, 0f, 0.22f + crawlBob, -0.05f)
                Matrix.rotateM(childMatrix, 0, 82f, 1f, 0f, 0f)
            }
            crouching -> {
                val crouchBob = abs(sin(walkPhase.toDouble())).toFloat() * 0.025f * strideFactor
                Matrix.translateM(childMatrix, 0, 0f, 0.61f + crouchBob - landingDip * 0.14f, -0.04f)
            }
            else -> {
                val walkBob = abs(sin(walkPhase.toDouble())).toFloat() * 0.046f * strideFactor
                val idleShift = breath * 0.008f
                Matrix.translateM(childMatrix, 0, 0f, 0.90f + walkBob + idleShift - landingDip * 0.22f, 0f)
            }
        }
        if (!prone && strideFactor > 0.05f) {
            Matrix.rotateM(childMatrix, 0, cos(walkPhase) * 6.5f * strideFactor, 0f, 1f, 0f)
            Matrix.rotateM(childMatrix, 0, sin(walkPhase) * 3.8f * strideFactor, 0f, 0f, 1f)
        }
        Matrix.multiplyMM(pelvisMat, 0, baseMatrix, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpPelvLocal, 0)
        Matrix.translateM(tmpPelvLocal, 0, 0f, 0.02f, 0f)
        Matrix.scaleM(tmpPelvLocal, 0, 0.35f, 0.17f, 0.24f)
        Matrix.multiplyMM(childMatrix, 0, pelvisMat, 0, tmpPelvLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, colorB, texId = activeClothTex)
        if (!simplified) {
            drawBox(pelvisMat, 0f, 0.09f, 0f, 0.37f, 0.055f, 0.245f, "#52555a", texId = cargoTex)
            drawBox(pelvisMat, 0f, 0.09f, 0.128f, 0.075f, 0.065f, 0.02f, "#ffe090", texId = brassTex, specular = 0.82f)
            drawBox(pelvisMat, 0.195f, -0.06f, 0.02f, 0.065f, 0.14f, 0.11f, "#54585c", texId = cargoTex)
        }

        val hipTilt = when {
            airborne -> -22f
            crouching -> -42f
            else -> -landingDip * 18f
        }
        val crawlLegL = if (prone) sin(walkPhase) * 18f * strideFactor else 0f
        val crawlLegR = if (prone) -sin(walkPhase) * 18f * strideFactor else 0f
        drawLeg(pelvisMat, sideX = -0.105f, swingDeg = swing + hipTilt + crawlLegL, kneeBendDeg = leftKneeBend, pantsHex = colorB, simplified = simplified, clothTex = activeClothTex)
        drawLeg(pelvisMat, sideX = 0.105f, swingDeg = -swing + hipTilt + crawlLegR, kneeBendDeg = rightKneeBend, pantsHex = colorB, simplified = simplified, clothTex = activeClothTex)

        val torsoMat = tmpTorso
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, 0.10f, 0f)
        when {
            prone -> Matrix.rotateM(childMatrix, 0, -28f, 1f, 0f, 0f)
            crouching -> Matrix.rotateM(childMatrix, 0, 17f - hitFlinch * 22f, 1f, 0f, 0f)
            aiming -> Matrix.rotateM(childMatrix, 0, 6f - hitFlinch * 26f, 1f, 0f, 0f)
            else -> Matrix.rotateM(childMatrix, 0, 11f * strideFactor + breath * 1.1f - hitFlinch * 28f, 1f, 0f, 0f)
        }
        if (hitFlinch > 0.01f) {
            Matrix.rotateM(childMatrix, 0, -hitFlinch * 14f, 0f, 1f, 0f)
        }
        if (!prone && strideFactor > 0.05f) {
            Matrix.rotateM(childMatrix, 0, -cos(walkPhase) * 8.5f * strideFactor, 0f, 1f, 0f)
        }
        if (abs(leanAmount) > 0.01f && !prone) {
            Matrix.rotateM(childMatrix, 0, -leanAmount * 22f, 0f, 0f, 1f)
        }
        Matrix.multiplyMM(torsoMat, 0, pelvisMat, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpChestLocal, 0)
        Matrix.translateM(tmpChestLocal, 0, 0f, 0.25f, 0f)
        Matrix.scaleM(tmpChestLocal, 0, 1.04f + breath * 0.012f, 1f, 0.96f + breath * 0.015f)
        Matrix.multiplyMM(childMatrix, 0, torsoMat, 0, tmpChestLocal, 0)
        drawMesh(torsoMesh, childMatrix, colorA, texId = activeClothTex, specular = 0.10f)

        if (!simplified) {
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, 0f, 0.505f, 0.005f)
            Matrix.scaleM(tmpLocal, 0, 0.155f, 0.055f, 0.155f)
            Matrix.multiplyMM(childMatrix, 0, torsoMat, 0, tmpLocal, 0)
            drawMesh(smoothCylMesh, childMatrix, colorB, texId = activeClothTex, specular = 0.12f)
        }

        if (vestLevel > 0) {
            val vestCol = when (vestLevel) {
                3 -> "#8f969c"
                2 -> "#96a68c"
                else -> "#a6adb2"
            }
            Matrix.setIdentityM(tmpVestLocal, 0)
            Matrix.translateM(tmpVestLocal, 0, 0f, 0.27f, 0.005f)
            val vScale = if (vestLevel >= 3) 1.07f else 1.0f
            Matrix.scaleM(tmpVestLocal, 0, 0.42f * vScale, 0.37f, 0.29f * vScale)
            Matrix.multiplyMM(childMatrix, 0, torsoMat, 0, tmpVestLocal, 0)
            drawMesh(smoothCylMesh, childMatrix, vestCol, texId = armorTex, specular = 0.32f)
            if (!simplified) {
                drawChamfer(torsoMat, -0.105f, 0.22f, 0.155f, 0.075f, 0.145f, 0.048f, "#7a8274", texId = armorTex)
                drawChamfer(torsoMat, 0.0f, 0.22f, 0.155f, 0.075f, 0.145f, 0.048f, "#7a8274", texId = armorTex)
                drawChamfer(torsoMat, 0.105f, 0.22f, 0.155f, 0.075f, 0.145f, 0.048f, "#7a8274", texId = armorTex)
                if (vestLevel >= 2) {
                    drawChamfer(torsoMat, -0.155f, 0.41f, 0.14f, 0.05f, 0.085f, 0.032f, "#1a1d1f", texId = gunmetalTex)
                    drawChamfer(torsoMat, -0.165f, 0.50f, 0.14f, 0.012f, 0.11f, 0.012f, "#111315")
                }
                if (vestLevel >= 3) {
                    drawChamfer(torsoMat, -0.15f, 0.47f, 0f, 0.11f, 0.06f, 0.27f, "#1b1e22", texId = armorTex, specular = 0.38f)
                    drawChamfer(torsoMat, 0.15f, 0.47f, 0f, 0.11f, 0.06f, 0.27f, "#1b1e22", texId = armorTex, specular = 0.38f)
                }
            }
        }

        val hasBackOverride = decorations.contains("cape") || decorations.contains("wings")
        if ((backpackLevel > 0 && !hasBackOverride) || decorations.contains("pack")) {
            val packLv = if (decorations.contains("pack")) 3 else backpackLevel.coerceIn(1, 3)
            val packW = when (packLv) { 3 -> 0.36f; 2 -> 0.31f; else -> 0.25f }
            val packH = when (packLv) { 3 -> 0.45f; 2 -> 0.38f; else -> 0.30f }
            val packCol = if (decorations.contains("pack")) colorB else when (packLv) { 3 -> "#848e7a"; 2 -> "#9aa68e"; else -> "#aea68e" }
            drawChamfer(torsoMat, 0f, 0.28f, -0.20f, packW, packH, 0.18f, packCol, texId = armorTex, specular = 0.24f)
            if (!simplified && packLv >= 2) {
                drawChamfer(torsoMat, 0f, 0.48f, -0.20f, packW * 0.85f, 0.09f, 0.14f, "#646c5c", texId = armorTex)
            }
        }

        val headAnchor = tmpHead
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, 0.53f, 0.01f)
        if (prone) Matrix.rotateM(childMatrix, 0, -48f, 1f, 0f, 0f)
        else if (crouching) Matrix.rotateM(childMatrix, 0, -14f, 1f, 0f, 0f)
        if (hitFlinch > 0.01f) Matrix.rotateM(childMatrix, 0, -hitFlinch * 22f, 1f, 0f, 0f)
        if (isLobby) {
            Matrix.rotateM(childMatrix, 0, sin(timeSec * 0.9f) * 9f, 0f, 1f, 0f)
            Matrix.rotateM(childMatrix, 0, cos(timeSec * 1.1f) * 3f, 1f, 0f, 0f)
        } else if (abs(leanAmount) > 0.01f) {
            Matrix.rotateM(childMatrix, 0, leanAmount * 8f, 0f, 0f, 1f)
        }
        Matrix.multiplyMM(headAnchor, 0, torsoMat, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, 0.04f, 0f)
        Matrix.scaleM(tmpLocal, 0, 0.105f, 0.115f, 0.105f)
        Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, tmpLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, "#ffffff", texId = skinTex, specular = 0.12f)

        Matrix.setIdentityM(tmpSkullLocal, 0)
        Matrix.translateM(tmpSkullLocal, 0, 0f, 0.19f, 0.01f)
        Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, tmpSkullLocal, 0)
        drawMesh(headMesh, childMatrix, "#ffffff", texId = faceTex, specular = 0.14f)

        if (!simplified) {
            for (earSide in floatArrayOf(-0.124f, 0.124f)) {
                Matrix.setIdentityM(tmpLocal, 0)
                Matrix.translateM(tmpLocal, 0, earSide, 0.185f, -0.005f)
                Matrix.scaleM(tmpLocal, 0, 0.016f, 0.036f, 0.024f)
                Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, tmpLocal, 0)
                drawMesh(sphereMesh, childMatrix, "#ffffff", texId = skinTex, specular = 0.12f)
            }
        }

        val hasHeadOverride = decorations.contains("hat") || decorations.contains("crown")
        if (!hasHeadOverride && helmetLevel > 0) {
            val hCol = when (helmetLevel) {
                3 -> "#8a9096"
                2 -> colorB
                else -> "#9ea8b0"
            }
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, 0f, 0.238f, -0.012f)
            Matrix.scaleM(tmpLocal, 0, 0.96f, 0.94f, 1.05f)
            Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, tmpLocal, 0)
            drawMesh(helmetDomeMesh, childMatrix, hCol, texId = armorTex, specular = 0.42f)

            if (!simplified) {
                drawChamfer(headAnchor, -0.144f, 0.195f, -0.01f, 0.032f, 0.092f, 0.115f, "#232824", texId = gunmetalTex, specular = 0.4f)
                drawChamfer(headAnchor, 0.144f, 0.195f, -0.01f, 0.032f, 0.092f, 0.115f, "#232824", texId = gunmetalTex, specular = 0.4f)
                if (helmetLevel >= 3) {
                    drawChamfer(headAnchor, 0f, 0.275f, 0.155f, 0.24f, 0.055f, 0.05f, "#23272c", texId = gunmetalTex, specular = 0.6f)
                    drawChamfer(headAnchor, -0.115f, 0.205f, 0.145f, 0.04f, 0.12f, 0.05f, "#23272c", texId = gunmetalTex, specular = 0.6f)
                    drawChamfer(headAnchor, 0.115f, 0.205f, 0.145f, 0.04f, 0.12f, 0.05f, "#23272c", texId = gunmetalTex, specular = 0.6f)
                    drawChamfer(headAnchor, 0f, 0.125f, 0.145f, 0.22f, 0.055f, 0.045f, "#23272c", texId = gunmetalTex, specular = 0.6f)
                } else if (!decorations.contains("visor")) {
                    drawChamfer(headAnchor, 0f, 0.312f, 0.135f, 0.15f, 0.042f, 0.045f, "#181c1e", texId = gunmetalTex, specular = 0.68f)
                }
            }
        }

        val swayY = if (strideFactor > 0.1f) sin(walkPhase * 2f) * 0.015f * strideFactor else breath * 0.008f
        val swayX = if (strideFactor > 0.1f) cos(walkPhase) * 0.018f * strideFactor else 0f
        val gunZ = (if (aiming) 0.33f else 0.28f) - kick
        val gunY = (if (aiming) 0.40f else 0.34f) + swayY
        val gunX = (if (aiming) 0.13f else 0.22f) + swayX

        if (parachute && altitude > 2f) {
            drawArm(torsoMat, sideX = -0.27f, upperRxDeg = -148f, upperRzDeg = -16f, elbowRxDeg = -20f, sleeveHex = colorA, simplified = simplified, clothTex = activeClothTex)
            drawArm(torsoMat, sideX = 0.27f, upperRxDeg = -148f, upperRzDeg = 16f, elbowRxDeg = -20f, sleeveHex = colorA, simplified = simplified, clothTex = activeClothTex)

            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, 0f, 3.25f, -0.1f)
            Matrix.multiplyMM(tmpPara, 0, torsoMat, 0, childMatrix, 0)
            drawMesh(parachuteMesh, tmpPara, "#ffffff", texId = parachuteTex)
            drawBoxRot(torsoMat, -0.45f, 1.95f, -0.05f, 0.02f, 2.7f, 0.02f, "#dddddd", 0f, -18f)
            drawBoxRot(torsoMat, 0.45f, 1.95f, -0.05f, 0.02f, 2.7f, 0.02f, "#dddddd", 0f, 18f)
        } else {
            val kickDeg = kick * 45f
            val crawlArmR = if (prone && strideFactor > 0.1f) sin(walkPhase) * 24f else 0f
            val crawlArmL = if (prone && strideFactor > 0.1f) -sin(walkPhase) * 24f else 0f
            val reloadArmDrop = if (reloading) 26f + 18f * sin(timeSec * 8f) else 0f
            val adsLift = if (aiming) -10f else 0f

            val waveArm = if (emoteId == 0) -110f + sin(timeSec * 12f) * 28f else 0f
            drawArm(
                torsoMat,
                sideX = 0.265f,
                upperRxDeg = if (emoteId == 0) waveArm else (-46f - kickDeg + adsLift + crawlArmR + breath * 1.5f),
                upperRzDeg = if (emoteId == 0) 32f else if (airborne) 14f else 6f,
                elbowRxDeg = if (emoteId == 0) -28f else -58f,
                sleeveHex = colorA,
                simplified = simplified,
                clothTex = activeClothTex
            )
            drawArm(
                torsoMat,
                sideX = -0.265f,
                upperRxDeg = if (emoteId == 3) -118f else (-54f - kickDeg * 0.6f + adsLift + crawlArmL + reloadArmDrop),
                upperRzDeg = if (airborne) -18f else -26f,
                elbowRxDeg = -48f + (if (reloading) 22f else 0f),
                sleeveHex = colorA,
                simplified = simplified,
                clothTex = activeClothTex
            )

            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, gunX, gunY, gunZ)
            if (reloading) Matrix.rotateM(childMatrix, 0, 22f, 0f, 1f, 0f)
            if (kick > 0.01f) Matrix.rotateM(childMatrix, 0, -kick * 28f, 1f, 0f, 0f)
            Matrix.multiplyMM(tmpGunRoot, 0, torsoMat, 0, childMatrix, 0)
            drawDetailedGunAtLocal(
                tmpGunRoot, weaponId, weaponSkin, kick, timeSec, muzzleFlash,
                simplified = simplified,
                hasSuppressor = hasSuppressor,
                hasExtendedMag = hasExtendedMag,
                hasForegrip = hasForegrip,
                equippedScope = equippedScope
            )
        }

        if (decorations.isNotEmpty()) {
            for (k in decorations.split(',')) {
                when (k) {
                    "cape" -> {
                        val flap = Math.toDegrees(0.12 * sin(timeSec * 2.0)).toFloat()
                        drawBoxRot(torsoMat, 0f, 0.1f, -0.22f, 0.56f, 0.95f, 0.04f, colorB, flap, 0f, texId = activeClothTex)
                    }
                    "wings" -> {
                        val wingAngle = 34f + 14f * sin(timeSec * 5f)
                        drawBoxRot(torsoMat, -0.58f, 0.42f, -0.22f, 0.78f, 0.85f, 0.04f, colorB, 0f, wingAngle, emissive = true)
                        drawBoxRot(torsoMat, 0.58f, 0.42f, -0.22f, 0.78f, 0.85f, 0.04f, colorB, 0f, -wingAngle, emissive = true)
                    }
                    "horns" -> {
                        val bob = 0.39f + 0.03f * sin(timeSec * 3f)
                        drawConeRot(headAnchor, -0.12f, bob, 0f, 0.055f, 0.30f, "#ffffff", 18f)
                        drawConeRot(headAnchor, 0.12f, bob, 0f, 0.055f, 0.30f, "#ffffff", -18f)
                    }
                    "crown" -> {
                        Matrix.setIdentityM(childMatrix, 0)
                        Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, translationMatrix(0f, 0.39f, 0f), 0)
                        Matrix.rotateM(childMatrix, 0, timeSec * 115f, 0f, 1f, 0f)
                        Matrix.scaleM(childMatrix, 0, 0.32f, 0.14f, 0.32f)
                        drawMesh(cylMesh, childMatrix, "#ffd700", emissiveHex = "#997700", specular = 0.8f)
                    }
                    "visor" -> drawBox(headAnchor, 0f, 0.21f, 0.155f, 0.25f, 0.065f, 0.04f, "#33eeff", emissive = true)
                    "glow" -> {
                        val sc = 1f + 0.08f * sin(timeSec * 4f)
                        Matrix.setIdentityM(childMatrix, 0)
                        Matrix.multiplyMM(childMatrix, 0, baseMatrix, 0, translationMatrix(0f, 0.05f, 0f), 0)
                        Matrix.rotateM(childMatrix, 0, 90f, 1f, 0f, 0f)
                        Matrix.rotateM(childMatrix, 0, timeSec * 115f, 0f, 0f, 1f)
                        Matrix.scaleM(childMatrix, 0, sc, sc, sc)
                        drawMesh(torusMesh, childMatrix, colorA, emissiveHex = colorA)
                    }
                    "antenna" -> {
                        drawBox(headAnchor, 0f, 0.45f, 0f, 0.03f, 0.35f, 0.03f, "#aaaaaa")
                        if (sin(timeSec * 6f) > -0.3f) {
                            Matrix.setIdentityM(childMatrix, 0)
                            Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, translationMatrix(0f, 0.65f, 0f), 0)
                            Matrix.scaleM(childMatrix, 0, 0.055f, 0.055f, 0.055f)
                            drawMesh(sphereMesh, childMatrix, "#ffff33", emissiveHex = "#ffff33")
                        }
                    }
                    "hat" -> {
                        Matrix.setIdentityM(childMatrix, 0)
                        Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, translationMatrix(0f, 0.31f, 0f), 0)
                        Matrix.scaleM(childMatrix, 0, 0.72f, 0.035f, 0.72f)
                        drawMesh(cylMesh, childMatrix, colorB)
                    }
                }
            }
        }
    }

    private fun drawLeg(
        pelvisMat: FloatArray,
        sideX: Float,
        swingDeg: Float,
        kneeBendDeg: Float,
        pantsHex: String,
        simplified: Boolean = false,
        clothTex: Int = fabricTex
    ) {
        val hipMat = tmpHip
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, sideX, -0.04f, 0f)
        Matrix.rotateM(childMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(hipMat, 0, pelvisMat, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.22f, 0f)
        Matrix.multiplyMM(childMatrix, 0, hipMat, 0, tmpLocal, 0)
        drawMesh(thighMesh, childMatrix, pantsHex, texId = clothTex)

        val kneeMat = tmpKnee
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, -0.44f, 0f)
        Matrix.rotateM(childMatrix, 0, kneeBendDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(kneeMat, 0, hipMat, 0, childMatrix, 0)

        if (!simplified) {
            drawChamfer(kneeMat, 0f, 0.0f, 0.07f, 0.13f, 0.12f, 0.05f, "#1c201b", texId = gunmetalTex, specular = 0.3f)
        }

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.21f, 0f)
        Matrix.multiplyMM(childMatrix, 0, kneeMat, 0, tmpLocal, 0)
        drawMesh(shinMesh, childMatrix, pantsHex, texId = clothTex)

        if (!simplified) {
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, 0f, -0.37f, 0f)
            Matrix.scaleM(tmpLocal, 0, 0.118f, 0.14f, 0.125f)
            Matrix.multiplyMM(childMatrix, 0, kneeMat, 0, tmpLocal, 0)
            drawMesh(smoothCylMesh, childMatrix, "#1e1c19", texId = clothTex, specular = 0.28f)
        }

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.435f, 0.035f)
        Matrix.multiplyMM(childMatrix, 0, kneeMat, 0, tmpLocal, 0)
        drawMesh(bootMesh, childMatrix, "#525458", texId = cargoTex, specular = 0.26f)
    }

    private fun drawArm(
        torsoMat: FloatArray,
        sideX: Float,
        upperRxDeg: Float,
        upperRzDeg: Float,
        elbowRxDeg: Float,
        sleeveHex: String,
        simplified: Boolean = false,
        clothTex: Int = fabricTex
    ) {
        val shMat = tmpSh
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, sideX, 0.42f, 0f)
        Matrix.rotateM(childMatrix, 0, upperRxDeg, 1f, 0f, 0f)
        Matrix.rotateM(childMatrix, 0, upperRzDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(shMat, 0, torsoMat, 0, childMatrix, 0)

        if (!simplified) {
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.scaleM(tmpLocal, 0, 0.078f, 0.078f, 0.078f)
            Matrix.multiplyMM(childMatrix, 0, shMat, 0, tmpLocal, 0)
            drawMesh(sphereMesh, childMatrix, sleeveHex, texId = clothTex)
        }

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.15f, 0f)
        Matrix.multiplyMM(childMatrix, 0, shMat, 0, tmpLocal, 0)
        drawMesh(armUpperMesh, childMatrix, sleeveHex, texId = clothTex)

        val elMat = tmpEl
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, -0.30f, 0f)
        Matrix.rotateM(childMatrix, 0, elbowRxDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(elMat, 0, shMat, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.13f, 0f)
        Matrix.multiplyMM(childMatrix, 0, elMat, 0, tmpLocal, 0)
        drawMesh(armForeMesh, childMatrix, "#ffffff", texId = skinTex, specular = 0.14f)

        if (!simplified) {
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, 0f, -0.02f, 0f)
            Matrix.scaleM(tmpLocal, 0, 0.124f, 0.042f, 0.124f)
            Matrix.multiplyMM(childMatrix, 0, elMat, 0, tmpLocal, 0)
            drawMesh(smoothCylMesh, childMatrix, sleeveHex, texId = clothTex, specular = 0.12f)

            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, 0f, -0.28f, 0.01f)
            Matrix.scaleM(tmpLocal, 0, 0.05f, 0.06f, 0.052f)
            Matrix.multiplyMM(childMatrix, 0, elMat, 0, tmpLocal, 0)
            drawMesh(sphereMesh, childMatrix, "#1e201d", texId = clothTex, specular = 0.22f)
        }
    }

    private fun drawDetailedGunAtLocal(
        gunMat: FloatArray,
        weaponId: Int,
        skin: SkinItem?,
        kick: Float,
        timeSec: Float,
        muzzleFlash: Boolean = false,
        simplified: Boolean = false,
        hasSuppressor: Boolean = false,
        hasExtendedMag: Boolean = false,
        hasForegrip: Boolean = false,
        equippedScope: Int = 0,
        laserActive: Boolean = false
    ) {
        val spec = GameCatalog.gunVisualSpec(weaponId)
        val L = spec.bodyLen
        val f = L * 0.5f

        val hasPat = skin?.pattern != null
        val glow = skin?.decorations?.contains("glow") == true
        val receiverTex = if (hasPat) (skinTextures[skin?.id] ?: gunmetalTex) else gunmetalTex
        val bodyCol = if (hasPat) "#ffffff" else (skin?.colorA ?: GameCatalog.WEAPONS[weaponId].colorHex)
        val emissiveCol = when {
            hasPat && glow -> skin?.colorC ?: "#ffffff"
            !hasPat && glow -> skin?.colorA ?: "#000000"
            else -> "#000000"
        }

        if (simplified) {
            drawChamfer(gunMat, 0f, 0f, 0f, 0.095f, 0.13f, L + spec.handguardLen * 0.7f, bodyCol, emissive = glow, customEmissive = emissiveCol, texId = receiverTex, specular = 0.65f)
            val b2 = if (hasPat) (skin?.colorB ?: "#222222") else "#26282a"
            if (spec.stockType == "f" || spec.stockType == "s") {
                drawChamfer(gunMat, 0f, -0.02f, -f - 0.14f, 0.07f, 0.11f, 0.24f, b2, texId = gunmetalTex)
            }
            if (spec.barrelLen > 0f) {
                drawCylX(gunMat, 0f, 0f, f + spec.handguardLen + spec.barrelLen * 0.5f, 0.05f, spec.barrelLen, "#464a4e")
            }
            if (muzzleFlash) {
                val muzzleZ = f + spec.handguardLen + spec.barrelLen
                drawBox(gunMat, 0f, 0f, muzzleZ + 0.18f, 0.22f, 0.22f, 0.28f, "#ffbb22", emissive = true)
            }
            return
        }

        drawChamfer(gunMat, 0f, 0f, 0f, 0.092f, 0.128f, L, bodyCol, emissive = glow, customEmissive = emissiveCol, texId = receiverTex, uvOffsetX = if (hasPat) timeSec * 0.15f else 0f, specular = 0.72f)
        drawChamfer(gunMat, 0f, 0.072f, 0f, 0.044f, 0.022f, L * 0.92f, "#222529", texId = gunmetalTex, specular = 0.75f)
        drawBox(gunMat, 0.052f, 0.022f, -kick * 0.28f, 0.016f, 0.020f, 0.055f, "#7a8086", specular = 0.85f)

        val b2 = if (hasPat) (skin?.colorB ?: "#222222") else "#26282a"
        val c2 = if (hasPat) (skin?.colorC ?: "#444444") else "#464a4e"
        val useWood = spec.wood && !hasPat
        val wd = if (useWood) "#d8b898" else b2
        val wdTex = if (useWood) woodTex else gunmetalTex

        if (spec.stockType == "f") {
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, 0f, -0.02f, -f - 0.15f)
            Matrix.multiplyMM(childMatrix, 0, gunMat, 0, tmpLocal, 0)
            drawMesh(stockMesh, childMatrix, wd, texId = wdTex, specular = if (useWood) 0.28f else 0.45f)
        } else if (spec.stockType == "s") {
            drawCylX(gunMat, 0f, 0.01f, -f - 0.15f, 0.05f, 0.3f, c2)
            drawChamfer(gunMat, 0f, -0.02f, -f - 0.3f, 0.075f, 0.12f, 0.11f, b2, texId = gunmetalTex, specular = 0.5f)
        } else if (spec.stockType == "b") {
            drawChamfer(gunMat, 0f, -0.01f, -f - 0.1f, 0.09f, 0.14f, 0.2f, b2, texId = gunmetalTex, specular = 0.4f)
        }
        drawChamferRot(gunMat, 0f, -0.135f, -f * 0.4f, 0.062f, 0.185f, 0.082f, wd, 16f, 0f, texId = wdTex)
        drawChamfer(gunMat, 0f, -0.09f, -f * 0.16f, 0.025f, 0.055f, 0.075f, "#1d2023", texId = gunmetalTex, specular = 0.6f)
        if (spec.handguardLen > 0f) {
            drawChamfer(gunMat, 0f, 0.002f, f + spec.handguardLen * 0.5f, 0.086f, 0.094f, spec.handguardLen, wd, texId = wdTex, specular = if (useWood) 0.28f else 0.55f)
        }

        val bz = f + spec.handguardLen + spec.barrelLen * 0.5f
        val muzzleZ = f + spec.handguardLen + spec.barrelLen
        if (spec.doubleBarrel) {
            drawCylX(gunMat, -0.024f, 0.018f, bz, 0.042f, spec.barrelLen, c2)
            drawCylX(gunMat, 0.024f, 0.018f, bz, 0.042f, spec.barrelLen, c2)
        } else if (spec.suppressed) {
            drawCylX(gunMat, 0f, 0f, bz, 0.085f, spec.barrelLen + 0.2f, "#202224")
            drawCylX(gunMat, 0f, 0f, muzzleZ + 0.08f, 0.092f, 0.06f, "#303438")
        } else if (spec.barrelLen > 0f) {
            val d = if (spec.thickBarrel) 0.075f else 0.044f
            drawCylX(gunMat, 0f, 0f, bz, d, spec.barrelLen, c2)
            drawCylX(gunMat, 0f, 0f, muzzleZ - 0.02f, d * 1.38f, 0.08f, "#23262a")
        }
        if (spec.revolver) drawCylX(gunMat, 0f, 0.02f, 0f, 0.13f, 0.09f, b2)

        if (muzzleFlash) {
            if (spec.suppressed) {
                drawBox(gunMat, 0f, 0f, muzzleZ + 0.14f, 0.08f, 0.08f, 0.14f, "#ffaa33", emissive = true)
            } else {
                val spin = (timeSec * 360f) % 90f
                drawBoxRot(gunMat, 0f, 0f, muzzleZ + 0.16f, 0.36f, 0.06f, 0.16f, "#ffbb22", 0f, spin, emissive = true)
                drawBoxRot(gunMat, 0f, 0f, muzzleZ + 0.16f, 0.06f, 0.36f, 0.16f, "#ffbb22", 0f, spin, emissive = true)
                drawBox(gunMat, 0f, 0f, muzzleZ + 0.22f, 0.14f, 0.14f, 0.34f, "#fff29c", emissive = true)
            }
        }

        val mz = if (spec.stockType == "b") -f * 0.2f else 0.02f
        when (spec.magType) {
            "s" -> drawChamfer(gunMat, 0f, -0.18f, mz + 0.04f, 0.062f, 0.23f, 0.074f, b2, texId = gunmetalTex, specular = 0.55f)
            "c" -> drawChamferRot(gunMat, 0f, -0.19f, mz + 0.08f, 0.062f, 0.25f, 0.074f, b2, 20f, 0f, texId = gunmetalTex)
            "x" -> drawChamfer(gunMat, 0f, -0.16f, mz, 0.15f, 0.19f, 0.15f, b2, texId = gunmetalTex, specular = 0.55f)
            "d" -> drawCylX(gunMat, 0f, -0.16f, mz, 0.23f, 0.065f, b2)
            "h" -> drawCylX(gunMat, 0f, -0.1f, f + 0.15f, 0.085f, 0.38f, b2)
            "p" -> drawCylX(gunMat, 0f, 0.11f, 0f, 0.28f, 0.06f, b2)
        }

        when (spec.scopeType) {
            "r" -> {
                drawChamfer(gunMat, 0f, 0.105f, 0f, 0.054f, 0.064f, 0.11f, "#181a1d", texId = gunmetalTex, specular = 0.7f)
                drawBox(gunMat, 0f, 0.118f, 0.058f, 0.024f, 0.024f, 0.015f, "#33ff66", emissive = true)
            }
            "s" -> {
                drawCylX(gunMat, 0f, 0.12f, 0f, 0.068f, 0.34f, "#181a1c")
                drawCylX(gunMat, 0f, 0.12f, 0.18f, 0.088f, 0.05f, "#33aaff", emissive = true)
                drawChamfer(gunMat, 0f, 0.085f, -0.07f, 0.056f, 0.04f, 0.035f, "#222528", texId = gunmetalTex)
                drawChamfer(gunMat, 0f, 0.085f, 0.07f, 0.056f, 0.04f, 0.035f, "#222528", texId = gunmetalTex)
                drawCylX(gunMat, 0f, 0.16f, 0f, 0.028f, 0.03f, "#2d3035")
            }
            "h" -> {
                drawChamfer(gunMat, 0f, 0.135f, 0f, 0.042f, 0.04f, 0.34f, b2, texId = gunmetalTex)
                drawChamfer(gunMat, 0f, 0.095f, 0.15f, 0.042f, 0.075f, 0.04f, b2, texId = gunmetalTex)
                drawChamfer(gunMat, 0f, 0.095f, -0.15f, 0.042f, 0.075f, 0.04f, b2, texId = gunmetalTex)
            }
            "i" -> {
                drawChamfer(gunMat, 0f, 0.085f, f + 0.1f, 0.022f, 0.045f, 0.022f, c2, texId = gunmetalTex)
                drawChamfer(gunMat, 0f, 0.075f, -f + 0.05f, 0.042f, 0.04f, 0.022f, c2, texId = gunmetalTex)
            }
        }
        // Visible Attachment Upgrades
        if (hasSuppressor && !spec.suppressed && weaponId !in 49..51) {
            drawCylX(gunMat, 0f, 0f, muzzleZ + 0.11f, 0.078f, 0.22f, "#181b1e")
        }
        if (hasForegrip && spec.handguardLen > 0.08f) {
            drawChamfer(gunMat, 0f, -0.09f, f + spec.handguardLen * 0.45f, 0.044f, 0.14f, 0.048f, "#202428", texId = gunmetalTex)
        }
        if (hasExtendedMag && (spec.magType == "s" || spec.magType == "c")) {
            drawChamfer(gunMat, 0f, -0.25f, mz + 0.05f, 0.068f, 0.12f, 0.078f, "#ffb020", texId = gunmetalTex)
        }
        if (equippedScope >= 2 && spec.scopeType != "s") {
            drawCylX(gunMat, 0f, 0.125f, 0f, 0.062f, 0.26f, "#191c20")
            drawCylX(gunMat, 0f, 0.125f, 0.14f, 0.076f, 0.04f, "#22ccff", emissive = true)
        }
        if (weaponId == 50) {
            // Crossbow Prod Bow Arms
            drawChamferRot(gunMat, -0.18f, 0.01f, f + spec.handguardLen, 0.36f, 0.03f, 0.06f, "#3b4248", 0f, -14f)
            drawChamferRot(gunMat, 0.18f, 0.01f, f + spec.handguardLen, 0.36f, 0.03f, 0.06f, "#3b4248", 0f, 14f)
        }
        if (laserActive && weaponId !in 49..52) {
            // Tactical green aiming laser module & projected beam
            drawChamfer(gunMat, 0.056f, -0.018f, f + spec.handguardLen * 0.5f, 0.032f, 0.028f, 0.09f, "#22262a", texId = gunmetalTex)
            drawBox(gunMat, 0.056f, -0.018f, f + spec.handguardLen * 0.5f + 0.05f, 0.014f, 0.014f, 0.014f, "#22ff55", emissive = true)
            drawBox(gunMat, 0.056f, -0.018f, muzzleZ + 2.4f, 0.008f, 0.008f, 4.8f, "#38ff66", emissive = true, customEmissive = "#18dd44")
        }
        if (spec.bipod) {
            drawChamferRot(gunMat, -0.07f, -0.12f, f + 0.25f, 0.022f, 0.24f, 0.022f, c2, 17f, 0f, texId = gunmetalTex)
            drawChamferRot(gunMat, 0.07f, -0.12f, f + 0.25f, 0.022f, 0.24f, 0.022f, c2, 17f, 0f, texId = gunmetalTex)
        }
        if (!hasPat && skin?.decorations?.contains("stripe") == true) {
            drawChamfer(gunMat, 0f, 0f, 0.15f, 0.13f, 0.15f, 0.09f, "#ffffff")
        }
    }

    private fun drawBox(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        colorHex: String,
        emissive: Boolean = false,
        customEmissive: String? = null,
        texId: Int = whiteTex,
        uvOffsetX: Float = 0f,
        specular: Float = 0.2f
    ) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        Matrix.scaleM(tmpLocal, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        val em = if (emissive) (customEmissive ?: colorHex) else "#000000"
        drawMesh(boxMesh, childMatrix, colorHex, emissiveHex = em, texId = texId, uvOffsetX = uvOffsetX, specular = specular)
    }

    private fun drawChamfer(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        colorHex: String,
        emissive: Boolean = false,
        customEmissive: String? = null,
        texId: Int = whiteTex,
        uvOffsetX: Float = 0f,
        specular: Float = 0.28f
    ) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        Matrix.scaleM(tmpLocal, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        val em = if (emissive) (customEmissive ?: colorHex) else "#000000"
        drawMesh(chamferMesh, childMatrix, colorHex, emissiveHex = em, texId = texId, uvOffsetX = uvOffsetX, specular = specular)
    }

    private fun drawChamferRot(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        colorHex: String,
        rxDeg: Float,
        rzDeg: Float,
        emissive: Boolean = false,
        texId: Int = whiteTex,
        specular: Float = 0.28f
    ) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        if (rxDeg != 0f) Matrix.rotateM(tmpLocal, 0, rxDeg, 1f, 0f, 0f)
        if (rzDeg != 0f) Matrix.rotateM(tmpLocal, 0, rzDeg, 0f, 0f, 1f)
        Matrix.scaleM(tmpLocal, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        drawMesh(chamferMesh, childMatrix, colorHex, emissiveHex = if (emissive) colorHex else "#000000", texId = texId, specular = specular)
    }

    private fun drawBoxRot(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        colorHex: String,
        rxDeg: Float,
        rzDeg: Float,
        emissive: Boolean = false,
        texId: Int = whiteTex
    ) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        if (rxDeg != 0f) Matrix.rotateM(tmpLocal, 0, rxDeg, 1f, 0f, 0f)
        if (rzDeg != 0f) Matrix.rotateM(tmpLocal, 0, rzDeg, 0f, 0f, 1f)
        Matrix.scaleM(tmpLocal, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        drawMesh(boxMesh, childMatrix, colorHex, emissiveHex = if (emissive) colorHex else "#000000", texId = texId)
    }

    private fun drawConeRot(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        r: Float, h: Float,
        colorHex: String,
        rzDeg: Float
    ) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        Matrix.rotateM(tmpLocal, 0, rzDeg, 0f, 0f, 1f)
        Matrix.scaleM(tmpLocal, 0, r, h, r)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        drawMesh(mountainMesh, childMatrix, colorHex)
    }

    private fun drawCylX(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        diameter: Float, len: Float,
        colorHex: String,
        emissive: Boolean = false
    ) {
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, x, y, z)
        Matrix.rotateM(tmpLocal, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(tmpLocal, 0, diameter, len, diameter)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, tmpLocal, 0)
        drawMesh(cylMesh, childMatrix, colorHex, emissiveHex = if (emissive) colorHex else "#000000", texId = gunmetalTex, specular = 0.68f)
    }

    private val tmpTrans = FloatArray(16)
    private fun translationMatrix(x: Float, y: Float, z: Float): FloatArray {
        Matrix.setIdentityM(tmpTrans, 0)
        Matrix.translateM(tmpTrans, 0, x, y, z)
        return tmpTrans
    }

    private fun parseRgbCached(hex: String, fallback: Int = Color.WHITE): FloatArray {
        colorCache[hex]?.let { return it }
        val col = GameCatalog.parseColorInt(hex, fallback)
        val arr = floatArrayOf(Color.red(col) / 255f, Color.green(col) / 255f, Color.blue(col) / 255f)
        if (colorCache.size < 256) colorCache[hex] = arr
        return arr
    }

    private fun ensureVbo(mesh: GlMesh): Int {
        if (mesh.vboId > 0) return mesh.vboId
        GLES20.glGenBuffers(1, tmpVboIds, 0)
        val id = tmpVboIds[0]
        if (id > 0) {
            val buf = mesh.buffer
            buf.position(0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, buf.limit() * 4, buf, GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            boundVbo = 0
            mesh.vboId = id
        }
        return id
    }

    private fun drawMesh(
        mesh: GlMesh,
        model: FloatArray,
        colorHex: String,
        alpha: Float = 1f,
        emissiveHex: String = "#000000",
        texId: Int = whiteTex,
        uvOffsetX: Float = 0f,
        specular: Float = 0.15f
    ) {
        val sh = activeShader
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(sh.uMvp, 1, false, mvpMatrix, 0)
        if (sh.uModel >= 0) GLES20.glUniformMatrix4fv(sh.uModel, 1, false, model, 0)

        val rgb = parseRgbCached(colorHex)
        GLES20.glUniform4f(sh.uColor, rgb[0], rgb[1], rgb[2], alpha)

        val emKey = if (bloomEffects) "$emissiveHex:1" else "$emissiveHex:0"
        if (sh.uEmissive >= 0 && emKey != sh.lastEmissive) {
            val emRgb = parseRgbCached(emissiveHex, Color.BLACK)
            val emMul = if (bloomEffects) 1.0f else 0.22f
            GLES20.glUniform3f(sh.uEmissive, emRgb[0] * emMul, emRgb[1] * emMul, emRgb[2] * emMul)
            sh.lastEmissive = emKey
        }
        if (sh.uUvOffset >= 0 && uvOffsetX != sh.lastUvOffX) {
            GLES20.glUniform2f(sh.uUvOffset, uvOffsetX, 0f)
            sh.lastUvOffX = uvOffsetX
        }
        if (sh.uSpecular >= 0 && specular != sh.lastSpecular) {
            GLES20.glUniform1f(sh.uSpecular, specular)
            sh.lastSpecular = specular
        }

        if (texId != boundTexId) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            boundTexId = texId
        }

        val vbo = ensureVbo(mesh)
        val stride = 8 * 4
        if (vbo > 0) {
            if (vbo != boundVbo) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
                GLES20.glVertexAttribPointer(ATTR_POS, 3, GLES20.GL_FLOAT, false, stride, 0)
                GLES20.glVertexAttribPointer(ATTR_NORM, 3, GLES20.GL_FLOAT, false, stride, 12)
                GLES20.glVertexAttribPointer(ATTR_UV, 2, GLES20.GL_FLOAT, false, stride, 24)
                boundVbo = vbo
            }
        } else {
            if (boundVbo != 0) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                boundVbo = 0
            }
            val buf = mesh.buffer
            buf.position(0)
            GLES20.glVertexAttribPointer(ATTR_POS, 3, GLES20.GL_FLOAT, false, stride, buf)
            buf.position(3)
            GLES20.glVertexAttribPointer(ATTR_NORM, 3, GLES20.GL_FLOAT, false, stride, buf)
            buf.position(6)
            GLES20.glVertexAttribPointer(ATTR_UV, 2, GLES20.GL_FLOAT, false, stride, buf)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun applyColorGradeUniform(uGradeLoc: Int) {
        when (graphicsStyle) {
            0 -> GLES20.glUniform3f(uGradeLoc, 1.0f, 1.0f, 0.06f)
            1 -> GLES20.glUniform3f(uGradeLoc, 1.24f, 1.06f, 0.14f)
            2 -> GLES20.glUniform3f(uGradeLoc, 0.92f, 1.12f, 0.18f)
            else -> GLES20.glUniform3f(uGradeLoc, 1.14f, 1.18f, 0.22f)
        }
    }

    private fun buildProgram(vsCode: String, fsCode: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glBindAttribLocation(prog, ATTR_POS, "aPosition")
        GLES20.glBindAttribLocation(prog, ATTR_NORM, "aNormal")
        GLES20.glBindAttribLocation(prog, ATTR_UV, "aTexCoord")
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val ATTR_POS = 0
        private const val ATTR_NORM = 1
        private const val ATTR_UV = 2

        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            uniform float uWindTime;
            uniform float uWindStrength;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec3 vWorldNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            varying float vDepth;
            void main() {
                vec3 pos = aPosition;
                if (uWindStrength > 0.0 && aTexCoord.y < 0.55) {
                    float sway = sin(uWindTime * 2.4 + pos.x * 0.32 + pos.z * 0.25) * uWindStrength * (1.0 - aTexCoord.y);
                    pos.x += sway;
                    pos.z += sway * 0.45;
                }
                vec4 worldPos = uModelMatrix * vec4(pos, 1.0);
                vec4 clip = uMvpMatrix * vec4(pos, 1.0);
                gl_Position = clip;
                vWorldPos = worldPos.xyz;
                vWorldNormal = mat3(uModelMatrix) * aNormal;
                vTexCoord = aTexCoord;
                vDepth = clip.w;
            }
        """

        // Zero discard => hardware Early-Z culling enabled across entire solid world + fast polynomial specular
        private const val OPAQUE_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec4 uColor;
            uniform vec3 uEmissive;
            uniform vec3 uSkyColor;
            uniform vec2 uFogRange;
            uniform vec2 uUvOffset;
            uniform vec3 uCameraPos;
            uniform float uSpecular;
            uniform vec3 uGrade;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform float uHemiScale;
            varying vec3 vWorldNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            varying float vDepth;
            void main() {
                vec4 tex = texture2D(uTexture, vTexCoord + uUvOffset);
                vec3 n = normalize(vWorldNormal);
                vec3 sunDir = normalize(uSunDir);
                vec3 viewDir = normalize(uCameraPos - vWorldPos);
                vec3 halfVec = normalize(sunDir + viewDir);
                float ndotl = dot(n, sunDir);
                float sun = max(ndotl, 0.0) * 0.74 + max(ndotl * 0.5 + 0.5, 0.0) * 0.14;
                float ndoth = max(dot(n, halfVec), 0.0);
                float s2 = ndoth * ndoth;
                float s4 = s2 * s2;
                float s8 = s4 * s4;
                float spec = s8 * (uSpecular * 0.78 + 0.03);
                float omv = 1.0 - max(dot(n, viewDir), 0.0);
                float rim = omv * omv * omv * 0.14;
                vec3 hemi = mix(vec3(0.35, 0.37, 0.42), vec3(0.90, 0.87, 0.80), n.y * 0.5 + 0.5) * uHemiScale;
                vec3 baseCol = uColor.rgb * tex.rgb;
                vec3 sunWarm = uSunColor * sun;
                vec3 lit = baseCol * (hemi + sunWarm) + vec3(spec) * mix(vec3(1.0), uSunColor, 0.45) + baseCol * rim + uEmissive;

                float luma = dot(lit, vec3(0.299, 0.587, 0.114));
                vec3 graded = mix(vec3(luma), lit, uGrade.x);
                graded = (graded - 0.5) * uGrade.y + 0.5;
                graded = graded / (graded + vec3(0.20)) * 1.18;
                graded = clamp(graded + vec3(0.02, 0.01, -0.01) * uGrade.z, 0.0, 1.0);

                float fogFactor = clamp((vDepth - uFogRange.x) / max(1.0, uFogRange.y - uFogRange.x), 0.0, 1.0);
                vec3 finalRgb = mix(graded, uSkyColor, fogFactor);
                gl_FragColor = vec4(finalRgb, uColor.a * tex.a);
            }
        """

        // Lightweight alpha-cutout shader dedicated strictly to swaying grass & foliage
        private const val ALPHA_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec4 uColor;
            uniform vec3 uSkyColor;
            uniform vec2 uFogRange;
            uniform vec2 uUvOffset;
            uniform vec3 uGrade;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform float uHemiScale;
            varying vec3 vWorldNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            varying float vDepth;
            void main() {
                vec4 tex = texture2D(uTexture, vTexCoord + uUvOffset);
                if (tex.a * uColor.a < 0.24) {
                    discard;
                }
                vec3 n = normalize(vWorldNormal);
                vec3 sunDir = normalize(uSunDir);
                float sun = max(dot(n, sunDir) * 0.5 + 0.5, 0.2) * 0.86;
                vec3 hemi = mix(vec3(0.32, 0.36, 0.38), vec3(0.86, 0.86, 0.78), n.y * 0.5 + 0.5) * uHemiScale;
                vec3 lit = uColor.rgb * tex.rgb * (hemi + uSunColor * sun);
                float luma = dot(lit, vec3(0.299, 0.587, 0.114));
                vec3 graded = mix(vec3(luma), lit, uGrade.x);
                graded = clamp(graded / (graded + vec3(0.20)) * 1.18, 0.0, 1.0);
                float fogFactor = clamp((vDepth - uFogRange.x) / max(1.0, uFogRange.y - uFogRange.x), 0.0, 1.0);
                gl_FragColor = vec4(mix(graded, uSkyColor, fogFactor), 1.0);
            }
        """

        // Atmospheric panoramic sky dome vertex + fragment shaders
        private const val SKY_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
                vTexCoord = aTexCoord;
            }
        """

        private const val SKY_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec4 uColor;
            uniform vec3 uSkyColor;
            uniform vec2 uUvOffset;
            varying vec2 vTexCoord;
            void main() {
                vec3 skyTexRgb = texture2D(uTexture, vTexCoord + uUvOffset).rgb * uColor.rgb;
                float horizonMix = smoothstep(0.66, 0.98, vTexCoord.y);
                gl_FragColor = vec4(mix(skyTexRgb, uSkyColor, horizonMix * 0.78), 1.0);
            }
        """
    }
}

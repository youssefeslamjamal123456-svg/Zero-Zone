package com.example.engine3d

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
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

class GlWorldRenderer(
    private val context: Context,
    private val sim: BattleSimulation
) : GLSurfaceView.Renderer {

    @Volatile var lobbyPreview = LobbyPreviewState()
    @Volatile var isMatchMode = false
    @Volatile var fpsCap = 60
    @Volatile var graphicsQuality = 3
    @Volatile var graphicsStyle = 1

    private var program = 0
    private var aPos = 0
    private var aNorm = 0
    private var aUv = 0
    private var uMvp = 0
    private var uModel = 0
    private var uColor = 0
    private var uEmissive = 0
    private var uSkyColor = 0
    private var uFogRange = 0
    private var uUvOffset = 0
    private var uCameraPos = 0
    private var uSpecular = 0
    private var uGrade = 0
    private var uWindTime = 0
    private var uWindStrength = 0
    private var uTex = 0

    private var whiteTex = 0
    private var fabricTex = 0
    private var faceTex = 0
    private var skinTex = 0
    private var gunmetalTex = 0
    private var woodTex = 0
    private var suvMetalTex = 0
    private var rockTex = 0
    private var barkTex = 0
    private var asphaltTex = 0
    private var containerTex = 0
    private var buildingTex = 0
    private var parachuteTex = 0
    private val mapTextures = IntArray(3)
    private val grassTuftTextures = IntArray(3)
    private val canopyTextures = IntArray(3)
    private val skinTextures = HashMap<String, Int>()
    private val colorCache = HashMap<String, FloatArray>(128)

    private lateinit var boxMesh: GlMesh
    private lateinit var chamferMesh: GlMesh
    private lateinit var stockMesh: GlMesh
    private lateinit var bootMesh: GlMesh
    private val terrainMeshes = arrayOfNulls<GlMesh>(3)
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

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPos = GLES20.glGetAttribLocation(program, "aPosition")
        aNorm = GLES20.glGetAttribLocation(program, "aNormal")
        aUv = GLES20.glGetAttribLocation(program, "aTexCoord")
        uMvp = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uModel = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
        uSkyColor = GLES20.glGetUniformLocation(program, "uSkyColor")
        uFogRange = GLES20.glGetUniformLocation(program, "uFogRange")
        uUvOffset = GLES20.glGetUniformLocation(program, "uUvOffset")
        uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
        uSpecular = GLES20.glGetUniformLocation(program, "uSpecular")
        uGrade = GLES20.glGetUniformLocation(program, "uGrade")
        uWindTime = GLES20.glGetUniformLocation(program, "uWindTime")
        uWindStrength = GLES20.glGetUniformLocation(program, "uWindStrength")
        uTex = GLES20.glGetUniformLocation(program, "uTexture")

        whiteTex = TextureFactory.createWhiteTexture()
        fabricTex = TextureFactory.createFabricTexture(context)
        faceTex = TextureFactory.createFaceTexture(context)
        skinTex = TextureFactory.createSkinTexture(context)
        gunmetalTex = TextureFactory.createGunmetalTexture(context)
        woodTex = TextureFactory.createWoodStockTexture(context)
        suvMetalTex = TextureFactory.createSuvMetalTexture(context)
        rockTex = TextureFactory.createRockTexture()
        barkTex = TextureFactory.createBarkTexture()
        asphaltTex = TextureFactory.createAsphaltTexture(context)
        containerTex = TextureFactory.createContainerTexture()
        buildingTex = TextureFactory.createBuildingTexture(context)
        parachuteTex = TextureFactory.createParachuteTexture()
        for (i in 0..2) {
            mapTextures[i] = TextureFactory.createMapGroundTexture(context, i)
            grassTuftTextures[i] = TextureFactory.createGrassTuftTexture(i)
            canopyTextures[i] = TextureFactory.createCanopyTexture(i)
            terrainMeshes[i] = MeshBuilder.terrainGrid(GameCatalog.MAP_SIZE, 112, 92f, i)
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
        waterMesh = MeshBuilder.disc(36f, 32)
        grassMesh = MeshBuilder.grassCluster(1.12f, 0.92f)
        treeTrunkMesh = MeshBuilder.cylinder(0.20f, 0.38f, 3.6f, 12, smoothSides = true)
        treeConeMesh = MeshBuilder.cone(1.8f, 4.4f, 8)
        mountainMesh = MeshBuilder.cone(1f, 1f, 7)
        rockMesh = MeshBuilder.sculptedBoulder(1f, 7, 10)
        cylMesh = MeshBuilder.cylinder(0.5f, 0.5f, 1f, 12, smoothSides = true)
        smoothCylMesh = MeshBuilder.cylinder(0.5f, 0.5f, 1f, 16, smoothSides = true)
        thighMesh = MeshBuilder.sculptedLimb(0.106f, 0.100f, 0.078f, 0.44f, stacks = 5, segments = 14)
        shinMesh = MeshBuilder.sculptedLimb(0.078f, 0.074f, 0.055f, 0.43f, stacks = 5, segments = 14)
        torsoMesh = MeshBuilder.sculptedTorso(0.52f, stacks = 8, sectors = 20)
        armUpperMesh = MeshBuilder.sculptedLimb(0.070f, 0.068f, 0.056f, 0.30f, stacks = 4, segments = 12)
        armForeMesh = MeshBuilder.sculptedLimb(0.056f, 0.055f, 0.043f, 0.26f, stacks = 4, segments = 12)
        headMesh = MeshBuilder.anatomicalHead(0.142f, 20, 28)
        helmetDomeMesh = MeshBuilder.sphere(0.168f, 12, 20, (Math.PI * 0.58).toFloat(), smoothNormals = true)
        foliageSphereMesh = MeshBuilder.sphere(1.48f, 10, 14, smoothNormals = true)
        shadowDiscMesh = MeshBuilder.disc(0.55f, 16)
        openCylMesh = MeshBuilder.cylinder(1f, 1f, 65f, 40, openEnded = true)
        sphereMesh = MeshBuilder.sphere(1f, 12, 16, smoothNormals = true)
        parachuteMesh = MeshBuilder.sphere(2.35f, 8, 18, (Math.PI / 2.0).toFloat(), smoothNormals = true)
        torusMesh = MeshBuilder.torus(0.7f, 0.05f, 6, 24)
        ringMesh = MeshBuilder.ring(0.9f, 1.1f, 18)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val cap = fpsCap.coerceIn(30, 120)
        if (cap < 90) {
            val minFrameNs = 1_000_000_000L / cap
            val elapsedNs = nowNs - lastFrameNs
            val sleepMs = (minFrameNs - elapsedNs) / 1_000_000L
            if (sleepMs >= 2L) {
                try {
                    Thread.sleep(sleepMs.coerceAtMost(16L))
                } catch (_: InterruptedException) {}
            }
        }
        val frameNow = System.nanoTime()
        val dt = ((frameNow - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameNow

        fpsCount++
        val fpsElapsed = frameNow - fpsWindowStartNs
        if (fpsElapsed >= 350_000_000L) {
            val measuredFps = ((fpsCount * 1_000_000_000.0) / fpsElapsed).toInt().coerceIn(1, 240)
            sim.updateFps(measuredFps)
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

    private fun renderLobby(timeSec: Float) {
        GLES20.glClearColor(0.07f, 0.11f, 0.09f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.1f, 60f)
        val camX = 0f; val camY = 1.42f; val camZ = 4.6f
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 1.15f, 1.05f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uSkyColor, 0.06f, 0.09f, 0.08f)
        GLES20.glUniform2f(uFogRange, 35f, 80f)
        GLES20.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES20.glUniform1f(uWindTime, timeSec)
        GLES20.glUniform1f(uWindStrength, 0f)
        applyColorGradeUniform()

        // Tactical lobby pedestal + ambient spotlight ring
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
                backpackLevel = 1
            )
        }
    }

    private fun renderMatch(timeSec: Float) {
        val cfg = sim.config
        val mapCfg = GameCatalog.MAPS[cfg.mapIndex.coerceIn(0, 2)]
        val skyInt = GameCatalog.parseColorInt(mapCfg.skyHex)
        val sr = Color.red(skyInt) / 255f
        val sg = Color.green(skyInt) / 255f
        val sb = Color.blue(skyInt) / 255f

        GLES20.glClearColor(sr, sg, sb, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        synchronized(sim.lock) {
            Matrix.perspectiveM(projMatrix, 0, sim.camFov, aspect, 0.08f, 420f)
            Matrix.setLookAtM(
                viewMatrix, 0,
                sim.camX, sim.camY, sim.camZ,
                sim.lookAtX, sim.lookAtY, sim.lookAtZ,
                0f, 1f, 0f
            )
            if (abs(sim.camRoll) > 0.001f) {
                Matrix.setRotateM(tmpRoll, 0, Math.toDegrees(sim.camRoll.toDouble()).toFloat(), 0f, 0f, 1f)
                Matrix.multiplyMM(tmpRollRes, 0, tmpRoll, 0, viewMatrix, 0)
                System.arraycopy(tmpRollRes, 0, viewMatrix, 0, 16)
            }
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            GLES20.glUseProgram(program)
            GLES20.glUniform3f(uSkyColor, sr, sg, sb)
            val fogFar = when (graphicsQuality) {
                0 -> 175f
                1 -> 240f
                2 -> 310f
                else -> 390f
            }
            GLES20.glUniform2f(uFogRange, if (graphicsQuality >= 3) 85f else 65f, fogFar)
            GLES20.glUniform3f(uCameraPos, sim.camX, sim.camY, sim.camZ)
            GLES20.glUniform1f(uWindTime, timeSec)
            GLES20.glUniform1f(uWindStrength, 0f)
            applyColorGradeUniform()

            // Glowing Atmospheric Sun in Sky
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sim.camX + 125f, sim.camY + 210f, sim.camZ + 98f)
            Matrix.scaleM(modelMatrix, 0, 14f, 14f, 14f)
            drawMesh(sphereMesh, modelMatrix, "#fff6d6", emissiveHex = "#ffe39a")

            // 1. Real 3D Undulating Heightmap Terrain + Batched Asphalt Crossroads
            val mapIdx = cfg.mapIndex.coerceIn(0, 2)
            terrainMeshes[mapIdx]?.let { tMesh ->
                Matrix.setIdentityM(modelMatrix, 0)
                drawMesh(tMesh, modelMatrix, "#ffffff", texId = mapTextures[mapIdx], specular = 0.05f)
            }
            roadMeshes[mapIdx]?.let { rMesh ->
                Matrix.setIdentityM(modelMatrix, 0)
                drawMesh(rMesh, modelMatrix, "#ffffff", texId = asphaltTex, specular = 0.14f)
            }

            // 2. Spatially-Chunked GPU-Swaying Grass Fields (rebuilt once per match, ~9 draw calls per frame!)
            if (sim.grassGeneration != builtGrassGeneration || mapIdx != builtGrassMapIdx) {
                rebuildGrassChunksLocked(mapIdx)
            }
            val grassRangeSq = when (graphicsQuality) {
                0 -> 80f * 80f
                1 -> 115f * 115f
                else -> 150f * 150f
            }
            val px = sim.player.x
            val pz = sim.player.z
            val grassTex = grassTuftTextures[mapIdx]
            GLES20.glUniform1f(uWindStrength, 0.16f)
            Matrix.setIdentityM(modelMatrix, 0)
            for (ci in 0 until 36) {
                val cm = grassChunkMeshes[ci] ?: continue
                val ddx = grassChunkCentersX[ci] - px
                val ddz = grassChunkCentersZ[ci] - pz
                if (ddx * ddx + ddz * ddz > grassRangeSq) continue
                drawMesh(cm, modelMatrix, "#f0f4e8", texId = grassTex, specular = 0.04f)
            }
            GLES20.glUniform1f(uWindStrength, 0f)

            // 3. Mountains
            for (m in sim.mountains) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, m.x, m.h * 0.5f - 2.5f, m.z)
                Matrix.scaleM(modelMatrix, 0, m.r, m.h, m.r)
                drawMesh(mountainMesh, modelMatrix, mapCfg.rockHex, texId = rockTex, specular = 0.12f)
            }

            // 4. Obstacles (trees, rocks, buildings, shipping containers, sandbag barriers, watchtowers, wild shrubs)
            for (o in sim.obstacles) {
                if (abs(o.x - px) > fogFar && abs(o.z - pz) > fogFar) continue
                when (o.kind) {
                    0 -> {
                        // Organic multi-tier tree with flared bark trunk & textured wind-swaying canopy
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 1.75f, o.z)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                        drawMesh(treeTrunkMesh, modelMatrix, mapCfg.treeTrunkHex, texId = barkTex, specular = 0.08f)

                        // Canopy crown + asymmetric side boughs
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
                    }
                    1 -> {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + o.r * 0.44f, o.z)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotX.toDouble()).toFloat(), 1f, 0f, 0f)
                        Matrix.scaleM(modelMatrix, 0, o.r, o.r * 0.85f, o.r)
                        drawMesh(rockMesh, modelMatrix, o.colorHex, texId = rockTex, specular = 0.16f)
                    }
                    2 -> {
                        // Main weathered concrete compound building with detailed windows & trim
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + o.h * 0.5f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width, o.h, o.width)
                        drawMesh(boxMesh, modelMatrix, o.colorHex, texId = buildingTex, specular = 0.20f)

                        // Concrete foundation plinth & mid-floor structural trim ledge
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 0.24f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width + 0.28f, 0.48f, o.width + 0.28f)
                        drawMesh(boxMesh, modelMatrix, "#48453f", texId = rockTex, specular = 0.10f)

                        if (o.h >= 5.5f) {
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, o.x, o.y + o.h * 0.52f, o.z)
                            Matrix.scaleM(modelMatrix, 0, o.width + 0.22f, 0.20f, o.width + 0.22f)
                            drawMesh(boxMesh, modelMatrix, "#5b5750", specular = 0.12f)
                        }

                        // Concrete roof parapet + rooftop HVAC / water tank unit
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + o.h + 0.22f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width + 0.55f, 0.44f, o.width + 0.55f)
                        drawMesh(boxMesh, modelMatrix, "#4a453e", texId = rockTex, specular = 0.12f)

                        if (graphicsQuality >= 1) {
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, o.x + o.width * 0.22f, o.y + o.h + 0.8f, o.z - o.width * 0.2f)
                            Matrix.scaleM(modelMatrix, 0, 1.45f, 0.88f, 1.15f)
                            drawMesh(boxMesh, modelMatrix, "#5d6469", texId = containerTex, specular = 0.35f)
                        }

                        // Armored entrance porch canopy & doorway
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 1.15f, o.z + o.width * 0.5f + 0.03f)
                        Matrix.scaleM(modelMatrix, 0, 1.45f, 2.3f, 0.09f)
                        drawMesh(boxMesh, modelMatrix, "#1d1b18")
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + 2.36f, o.z + o.width * 0.5f + 0.35f)
                        Matrix.scaleM(modelMatrix, 0, 1.85f, 0.16f, 0.72f)
                        drawMesh(boxMesh, modelMatrix, "#494640", specular = 0.14f)
                    }
                    3 -> {
                        // Corrugated steel military shipping container
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y + o.h * 0.5f, o.z)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                        drawBox(modelMatrix, 0f, 0f, 0f, o.width, o.h, 2.55f, o.colorHex, texId = containerTex, specular = 0.35f)
                        drawBox(modelMatrix, 0f, o.h * 0.5f + 0.06f, 0f, o.width + 0.08f, 0.12f, 2.65f, "#2b2f33", specular = 0.4f)
                        drawBox(modelMatrix, o.width * 0.5f + 0.02f, 0f, 0f, 0.06f, o.h * 0.86f, 2.25f, "#202427", specular = 0.45f)
                    }
                    4 -> {
                        // Stacked tactical sandbag / jersey barricade
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y, o.z)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                        drawBox(modelMatrix, 0f, 0.42f, 0f, o.width, 0.82f, 0.88f, o.colorHex, texId = fabricTex, specular = 0.08f)
                        drawBox(modelMatrix, -o.width * 0.24f, 0.96f, 0f, o.width * 0.42f, 0.34f, 0.72f, "#9a8662", texId = fabricTex)
                        drawBox(modelMatrix, o.width * 0.24f, 0.96f, 0f, o.width * 0.42f, 0.34f, 0.72f, "#887654", texId = fabricTex)
                    }
                    5 -> {
                        // Wooden military sniper watchtower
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
                    }
                    6 -> {
                        // Soft natural wild shrub (crossed foliage clusters)
                        val wind = sin(timeSec * 1.9f + o.x * 0.2f) * 4.5f
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.y - 0.05f, o.z)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                        Matrix.rotateM(modelMatrix, 0, wind, 0f, 0f, 1f)
                        Matrix.scaleM(modelMatrix, 0, o.r * 1.45f, o.h * 1.15f, o.r * 1.45f)
                        drawMesh(grassMesh, modelMatrix, o.colorHex, texId = grassTex)
                    }
                }
            }

            // 5. Detailed PUBG Vehicles grounded + pitched on terrain slopes
            for (car in sim.cars) {
                if (abs(car.x - px) > fogFar && abs(car.z - pz) > fogFar) continue
                val cy = TerrainField.heightAt(car.x, car.z, mapIdx)
                val sinY = sin(car.yaw)
                val cosY = cos(car.yaw)
                val hFront = TerrainField.heightAt(car.x + sinY * 1.4f, car.z + cosY * 1.4f, mapIdx)
                val hBack = TerrainField.heightAt(car.x - sinY * 1.4f, car.z - cosY * 1.4f, mapIdx)
                val carPitch = Math.toDegrees(atan2((hBack - hFront).toDouble(), 2.8)).toFloat()
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, car.x, cy, car.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, carPitch, 1f, 0f, 0f)
                drawCar(modelMatrix, car.colorHex)
            }

            // 6. Supply Air Drop Crate & Field Vending Machines
            sim.supplyDrop?.let { drop ->
                if (!drop.opened) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, drop.x, drop.y, drop.z)
                    drawSupplyDrop(modelMatrix, !drop.landed, timeSec)
                }
            }
            for (vm in sim.vendingMachines) {
                if (abs(vm.x - px) > fogFar && abs(vm.z - pz) > fogFar) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, vm.x, vm.groundY, vm.z)
                drawVendingMachine(modelMatrix, timeSec)
            }

            // 7. Loot Items seated on cached terrain height
            for (l in sim.loot) {
                if (abs(l.x - px) > 100f || abs(l.z - pz) > 100f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, l.x, l.groundY, l.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(l.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                when {
                    l.kind >= 0 -> {
                        // Full detailed 3D firearm lying naturally on the ground
                        Matrix.setIdentityM(tmpLocal, 0)
                        Matrix.translateM(tmpLocal, 0, 0f, 0.14f, 0f)
                        Matrix.rotateM(tmpLocal, 0, 90f, 0f, 0f, 1f)
                        Matrix.scaleM(tmpLocal, 0, 1.18f, 1.18f, 1.18f)
                        Matrix.multiplyMM(tmpGunRoot, 0, modelMatrix, 0, tmpLocal, 0)
                        drawDetailedGunAtLocal(tmpGunRoot, l.kind, null, 0f, timeSec, false)
                    }
                    l.kind == -1 -> {
                        drawChamfer(modelMatrix, 0f, 0.22f, 0f, 0.65f, 0.4f, 0.45f, "#eeeeee", specular = 0.25f)
                        drawChamfer(modelMatrix, 0f, 0.44f, 0f, 0.42f, 0.08f, 0.1f, "#dd2222")
                        drawChamfer(modelMatrix, 0f, 0.44f, 0f, 0.1f, 0.08f, 0.42f, "#dd2222")
                    }
                    l.kind == -3 -> {
                        drawSupplyDrop(modelMatrix, withParachute = false, timeSec = timeSec)
                    }
                    l.kind == -4 -> {
                        Matrix.rotateM(modelMatrix, 0, timeSec * 90f, 0f, 1f, 0f)
                        drawChamfer(modelMatrix, -0.10f, 0.14f, 0f, 0.22f, 0.18f, 0.22f, "#f5c238", emissive = true, specular = 0.9f)
                        drawChamfer(modelMatrix, 0.10f, 0.10f, 0.08f, 0.20f, 0.12f, 0.20f, "#ffd859", emissive = true, specular = 0.9f)
                        drawChamfer(modelMatrix, 0.0f, 0.26f, -0.04f, 0.20f, 0.08f, 0.20f, "#ffe885", emissive = true, specular = 0.9f)
                    }
                    l.kind == -5 -> {
                        drawDeathCrate(modelMatrix, timeSec)
                    }
                    l.kind == -6 -> {
                        val col = when (l.storedWeaponId) { 3 -> "#24282c"; 2 -> "#4c5a3e"; else -> "#5e6468" }
                        Matrix.translateM(modelMatrix, 0, 0f, 0.08f, 0f)
                        Matrix.scaleM(modelMatrix, 0, 1.4f, 1.4f, 1.4f)
                        drawMesh(helmetDomeMesh, modelMatrix, col, texId = fabricTex, specular = 0.45f)
                    }
                    l.kind == -7 -> {
                        val col = when (l.storedWeaponId) { 3 -> "#22262a"; 2 -> "#384430"; else -> "#4d5256" }
                        drawChamfer(modelMatrix, 0f, 0.18f, 0f, 0.56f, 0.26f, 0.44f, col, texId = fabricTex, specular = 0.25f)
                    }
                    l.kind == -8 -> {
                        val col = when (l.storedWeaponId) { 3 -> "#31362a"; 2 -> "#49543d"; else -> "#615b48" }
                        drawChamfer(modelMatrix, 0f, 0.22f, 0f, 0.46f, 0.36f, 0.30f, col, texId = fabricTex)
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
                    else -> {
                        drawChamfer(modelMatrix, 0f, 0.16f, 0f, 0.65f, 0.32f, 0.42f, "#544028", texId = woodTex)
                        drawChamfer(modelMatrix, 0f, 0.34f, 0f, 0.45f, 0.05f, 0.26f, "#e8c030", specular = 0.7f)
                    }
                }
            }

            // 8. Drop Airplane (C-130 Cargo Plane with turboprops)
            if (sim.player.inPlane) {
                val planeSkin = GameCatalog.findSkin(cfg.planeSkinId)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.player.x, 120f, sim.player.z)
                Matrix.rotateM(modelMatrix, 0, 90f, 0f, 1f, 0f)
                drawPlane(modelMatrix, planeSkin?.colorA ?: "#7a8278", planeSkin?.colorB ?: "#4c544b", timeSec)
            }

            // 9. Player & Bots
            val charSkin = GameCatalog.findSkin(cfg.charSkinId)
            val wepSkin = GameCatalog.findSkin(cfg.weaponSkinId)
            val spec = GameCatalog.gunVisualSpec(sim.player.weaponId)
            val isF1View = (sim.firstPerson || (sim.aiming && (sim.player.equippedScope >= 2 || spec.scopeType == "s"))) && sim.drivingCar == null
            val hidePlayerMesh = sim.drivingCar != null || isF1View || sim.player.inPlane || sim.player.dead
            val pGround = TerrainField.heightAt(sim.player.x, sim.player.z, mapIdx)

            if (!hidePlayerMesh) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.player.x, sim.player.y, sim.player.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(sim.player.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                drawCharacter(
                    baseMatrix = modelMatrix,
                    colorA = sim.player.colorA,
                    colorB = sim.player.colorB,
                    decorations = charSkin?.decorations ?: "",
                    weaponId = sim.player.weaponId,
                    weaponSkin = wepSkin,
                    walkPhase = if (sim.player.freefalling) 0f else sim.player.walkPhase,
                    moveSpeed = if (sim.player.freefalling) 0f else sim.player.moveSpeed,
                    leanAmount = sim.player.leanAmount,
                    reloading = sim.player.reloadingTimer > 0f,
                    airborne = !sim.player.freefalling && (sim.player.y - pGround) > 0.22f,
                    crouching = sim.player.crouching,
                    prone = sim.player.prone,
                    aiming = sim.player.aiming,
                    kick = sim.player.kick,
                    muzzleFlash = sim.player.muzzleFlashTimer > 0f,
                    parachute = sim.player.freefalling && sim.player.parachuteOpen,
                    altitude = sim.player.y - pGround,
                    timeSec = timeSec,
                    isLobby = false,
                    landingDip = sim.player.landingDip,
                    hitFlinch = sim.player.hitFlinch,
                    helmetLevel = sim.player.helmetLevel,
                    vestLevel = sim.player.vestLevel,
                    backpackLevel = sim.player.backpackLevel
                )
            } else if (isF1View && !sim.player.inPlane && !sim.player.freefalling && !sim.player.dead && !(sim.aiming && (sim.player.equippedScope >= 2 || spec.scopeType == "s"))) {
                drawFirstPersonViewmodel(
                    weaponId = sim.player.weaponId,
                    weaponSkin = wepSkin,
                    kick = sim.player.kick,
                    aiming = sim.player.aiming,
                    moveSpeed = sim.player.moveSpeed,
                    muzzleFlash = sim.player.muzzleFlashTimer > 0f,
                    reloading = sim.player.reloadingTimer > 0f,
                    timeSec = timeSec
                )
            }

            for (b in sim.bots) {
                if (b.dead) continue
                if (abs(b.x - px) > fogFar && abs(b.z - pz) > fogFar) continue
                val bGround = TerrainField.heightAt(b.x, b.z, mapIdx)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(b.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                drawCharacter(
                    baseMatrix = modelMatrix,
                    colorA = b.colorA,
                    colorB = b.colorB,
                    decorations = "",
                    weaponId = b.weaponId,
                    weaponSkin = null,
                    walkPhase = if (b.freefalling) 0f else b.walkPhase,
                    moveSpeed = if (b.freefalling) 0f else b.moveSpeed,
                    leanAmount = 0f,
                    reloading = b.reloadingTimer > 0f,
                    airborne = !b.freefalling && (b.y - bGround) > 0.25f,
                    crouching = false,
                    prone = false,
                    aiming = false,
                    kick = b.kick,
                    muzzleFlash = b.muzzleFlashTimer > 0f,
                    parachute = b.freefalling,
                    altitude = b.y - bGround,
                    timeSec = timeSec,
                    isLobby = false,
                    landingDip = b.landingDip,
                    hitFlinch = b.hitFlinch
                )
            }

            for (rp in sim.remotePlayers) {
                if (!rp.alive) continue
                if (abs(rp.x - px) > fogFar && abs(rp.z - pz) > fogFar) continue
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
                    isLobby = false
                )
            }

            // 10. Bullets (3D ballistic pitch tracers), Shell Casings & Grenades
            for (b in sim.bullets) {
                val horiz = hypot(b.vx, b.vz).coerceAtLeast(0.01f)
                val pitchDeg = Math.toDegrees(atan2(-b.vy.toDouble(), horiz.toDouble())).toFloat()
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(b.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.075f, 0.075f, 1.85f)
                drawMesh(boxMesh, modelMatrix, "#ffcb47", emissiveHex = "#ff8811")

                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(b.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.038f, 0.038f, 1.15f)
                drawMesh(boxMesh, modelMatrix, "#ffffff", emissiveHex = "#fff4a8")
            }
            for (p in sim.particles) {
                if (p.kind != 0) continue
                if (abs(p.x - px) > 75f || abs(p.z - pz) > 75f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                Matrix.rotateM(modelMatrix, 0, p.age * 880f, 0.7f, 1f, 0.4f)
                Matrix.scaleM(modelMatrix, 0, 0.026f, 0.026f, 0.082f)
                drawMesh(boxMesh, modelMatrix, p.colorHex, specular = 0.85f)
            }
            for (g in sim.grenades) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, g.x, 0.35f + abs(sin(g.timer * 5f)) * 1.1f, g.z)
                Matrix.scaleM(modelMatrix, 0, 0.18f, 0.22f, 0.18f)
                drawMesh(sphereMesh, modelMatrix, g.colorHex)
            }

            // 11. Translucent Water Lake, Contact Shadows, Explosions, Smoke, Loot rings & Electric Blue Zone
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)

            // Natural shimmering water surface in lake basin (210, 88)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 210f, TerrainField.WATER_LEVEL + sin(timeSec * 1.4f) * 0.02f, 88f)
            drawMesh(waterMesh, modelMatrix, if (mapIdx == 2) "#3c7c9a" else "#266882", alpha = 0.72f, specular = 0.92f)

            // Contact shadows under characters & vehicles seated on terrain height
            if (!hidePlayerMesh && (sim.player.y - pGround) < 12f) {
                drawShadowDisc(sim.player.x, sim.player.z, sim.player.y, mapIdx, if (sim.player.prone) 1.5f else 0.95f)
            }
            for (b in sim.bots) {
                if (!b.dead && abs(b.x - px) < 90f && abs(b.z - pz) < 90f) {
                    val bGround = TerrainField.heightAt(b.x, b.z, mapIdx)
                    if (b.y - bGround < 12f) {
                        drawShadowDisc(b.x, b.z, b.y, mapIdx, 0.9f)
                    }
                }
            }
            for (rp in sim.remotePlayers) {
                if (rp.alive && abs(rp.x - px) < 90f && abs(rp.z - pz) < 90f) {
                    val rpGround = TerrainField.heightAt(rp.x, rp.z, mapIdx)
                    if (rp.y - rpGround < 12f) {
                        drawShadowDisc(rp.x, rp.z, rp.y, mapIdx, 0.95f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, rp.x, rpGround + 0.05f, rp.z)
                        Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                        Matrix.scaleM(modelMatrix, 0, 1.3f, 1.3f, 1f)
                        drawMesh(ringMesh, modelMatrix, "#00f0ff", emissiveHex = "#0099aa", alpha = 0.78f)
                    }
                }
            }
            for (car in sim.cars) {
                if (abs(car.x - px) < 90f && abs(car.z - pz) < 90f) {
                    val cy = TerrainField.heightAt(car.x, car.z, mapIdx)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, car.x, cy + 0.03f, car.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 2.4f, 1f, 4.2f)
                    drawMesh(shadowDiscMesh, modelMatrix, "#000000", alpha = 0.42f)
                }
            }

            // Supply drop red smoke column (visible on descent and while landed)
            sim.supplyDrop?.let { drop ->
                if (!drop.opened && (drop.landed || drop.y < 82f)) {
                    val pulse = 0.85f + 0.22f * sin(timeSec * 4.5f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, drop.x, drop.y + 9f, drop.z)
                    Matrix.scaleM(modelMatrix, 0, 0.78f * pulse, 18f, 0.78f * pulse)
                    drawMesh(smoothCylMesh, modelMatrix, "#ff3322", alpha = 0.38f, emissiveHex = "#cc2211")
                }
            }

            // Explosions (dual fireball core + ground shockwave ring)
            for (ex in sim.explosions) {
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

            // Realistic combat particles (blood mist, ricochet/muzzle sparks, smoke/dust puffs)
            for (p in sim.particles) {
                if (p.kind == 0) continue
                if (abs(p.x - px) > 105f || abs(p.z - pz) > 105f) continue
                val t = (p.age / p.maxAge).coerceIn(0f, 1f)
                val fade = (1f - t)
                when (p.kind) {
                    1 -> { // Blood hit mist
                        val s = p.size * (0.9f + t * 1.5f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                        Matrix.scaleM(modelMatrix, 0, s, s, s)
                        drawMesh(sphereMesh, modelMatrix, p.colorHex, alpha = fade * 0.85f)
                    }
                    2 -> { // Glowing sparks & bullet ricochets
                        val s = p.size * (1f - t * 0.45f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                        Matrix.rotateM(modelMatrix, 0, p.age * 520f, 1f, 0.6f, 0.2f)
                        Matrix.scaleM(modelMatrix, 0, s, s, s * 2.4f)
                        drawMesh(boxMesh, modelMatrix, p.colorHex, alpha = fade * 0.95f, emissiveHex = p.emissiveHex)
                    }
                    else -> { // Muzzle smoke, impact dust, footstep dust
                        val s = p.size * (0.85f + t * 2.1f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                        Matrix.scaleM(modelMatrix, 0, s, s * 0.8f, s)
                        drawMesh(sphereMesh, modelMatrix, p.colorHex, alpha = fade * 0.42f)
                    }
                }
            }

            // 3D Smoke Grenade Tactical Smoke Clouds
            for (sc in sim.smokeClouds) {
                val fade = (sc.timer / 2.2f).coerceIn(0f, 1f)
                val grow = ((14f - sc.timer) / 1.2f).coerceIn(0.35f, 1f)
                for (si in 0..4) {
                    val ang = si * 1.25f + timeSec * 0.25f
                    val ox = cos(ang) * (if (si == 0) 0f else 2.6f * grow)
                    val oz = sin(ang) * (if (si == 0) 0f else 2.6f * grow)
                    val oy = if (si == 0) 2.2f else 1.55f + (si % 2) * 0.7f
                    val rad = (if (si == 0) 3.8f else 3.1f) * grow
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, sc.x + ox, sc.y + oy, sc.z + oz)
                    Matrix.scaleM(modelMatrix, 0, rad, rad * 0.85f, rad)
                    drawMesh(sphereMesh, modelMatrix, "#d8dee2", alpha = 0.44f * fade)
                }
            }

            for (l in sim.loot) {
                if (abs(l.x - px) < 62f && abs(l.z - pz) < 62f) {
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
                        l.kind in -12..-6 -> {
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, l.x, ly + 0.05f, l.z)
                            Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                            Matrix.scaleM(modelMatrix, 0, 0.72f, 0.72f, 1f)
                            drawMesh(ringMesh, modelMatrix, "#40d4ff", alpha = 0.58f, emissiveHex = "#116688")
                        }
                    }
                }
            }

            // Iconic PUBG Electric Blue Zone Wall
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sim.zone.x, 32f, sim.zone.z)
            Matrix.scaleM(modelMatrix, 0, sim.zone.r, 1f, sim.zone.r)
            drawMesh(openCylMesh, modelMatrix, "#0099ff", alpha = 0.25f, emissiveHex = "#1177dd")

            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    private fun rebuildGrassChunksLocked(mapIdx: Int) {
        builtGrassGeneration = sim.grassGeneration
        builtGrassMapIdx = mapIdx
        val buckets = Array(36) { ArrayList<GrassProp>(110) }
        val stepSize = GameCatalog.MAP_SIZE / grassChunkGrid
        for (g in sim.grass) {
            val gx = (g.x / stepSize).toInt().coerceIn(0, grassChunkGrid - 1)
            val gz = (g.z / stepSize).toInt().coerceIn(0, grassChunkGrid - 1)
            buckets[gz * grassChunkGrid + gx].add(g)
        }
        val keepFraction = when (graphicsQuality) {
            0 -> 3
            1 -> 2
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

    private fun drawShadowDisc(x: Float, z: Float, yWorld: Float, mapIdx: Int, scale: Float) {
        val groundY = TerrainField.heightAt(x, z, mapIdx)
        val alt = (yWorld - groundY).coerceAtLeast(0f)
        val fade = (1f - alt / 12f).coerceIn(0f, 1f)
        if (fade <= 0.02f) return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, groundY + 0.03f, z)
        Matrix.scaleM(modelMatrix, 0, scale * (0.7f + 0.3f * fade), 1f, scale * (0.7f + 0.3f * fade))
        drawMesh(shadowDiscMesh, modelMatrix, "#000000", alpha = 0.38f * fade)
    }

    private fun drawCar(base: FloatArray, colorHex: String) {
        // Armored military UAZ tactical SUV with beveled hood, sloped windshield, grille & roof rack
        drawChamfer(base, 0f, 0.64f, -0.15f, 2.06f, 0.56f, 3.85f, colorHex, texId = suvMetalTex, specular = 0.48f)
        drawChamfer(base, 0f, 0.76f, 1.42f, 1.90f, 0.36f, 1.28f, colorHex, texId = suvMetalTex, specular = 0.52f)
        // Heavy steel front bullbar & ventilated radiator grille
        drawChamfer(base, 0f, 0.46f, 2.08f, 2.02f, 0.22f, 0.18f, "#1e2022", texId = gunmetalTex, specular = 0.5f)
        drawChamfer(base, 0f, 0.72f, 2.07f, 1.15f, 0.28f, 0.08f, "#16181a", texId = gunmetalTex)
        drawChamfer(base, -0.74f, 0.72f, 2.08f, 0.26f, 0.18f, 0.06f, "#fff3cc", emissive = true)
        drawChamfer(base, 0.74f, 0.72f, 2.08f, 0.26f, 0.18f, 0.06f, "#fff3cc", emissive = true)
        drawChamfer(base, -0.76f, 0.68f, -2.08f, 0.32f, 0.18f, 0.06f, "#ff2222", emissive = true)
        drawChamfer(base, 0.76f, 0.68f, -2.08f, 0.32f, 0.18f, 0.06f, "#ff2222", emissive = true)
        // Sloped windshield + armored roof cabin + side mirrors + roof rack
        drawChamferRot(base, 0f, 1.16f, 0.72f, 1.66f, 0.56f, 0.09f, "#6498b8", -32f, 0f, specular = 0.85f)
        drawChamfer(base, 0f, 1.18f, -0.46f, 1.76f, 0.62f, 2.15f, "#54829c", specular = 0.78f)
        drawChamfer(base, 0f, 1.54f, -0.45f, 1.84f, 0.10f, 2.28f, colorHex, texId = suvMetalTex, specular = 0.45f)
        drawChamfer(base, -0.96f, 1.02f, 0.75f, 0.14f, 0.10f, 0.08f, "#222426")
        drawChamfer(base, 0.96f, 1.02f, 0.75f, 0.14f, 0.10f, 0.08f, "#222426")
        drawChamfer(base, 0f, 1.63f, -0.45f, 1.56f, 0.06f, 1.90f, "#2a2d30", texId = gunmetalTex)
        // Spare tire & rear bumper
        drawCylAxisX(base, 0f, 0.92f, -2.14f, 0.74f, 0.24f, "#191b1c")
        val wheels = arrayOf(-1.04f to 1.38f, 1.04f to 1.38f, -1.04f to -1.38f, 1.04f to -1.38f)
        for ((wx, wz) in wheels) {
            drawWheel(base, wx, 0.36f, wz)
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
        drawChamfer(base, 0f, 0.55f, 0f, 1.32f, 1.12f, 1.32f, "#c83228", texId = fabricTex, specular = 0.18f)
        drawChamfer(base, 0f, 1.14f, 0f, 1.40f, 0.16f, 1.40f, "#2255aa", texId = suvMetalTex, specular = 0.38f)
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
        drawChamfer(base, -0.28f, 0.48f, 0.35f, 0.12f, 0.14f, 0.04f, "#e2b842", specular = 0.8f)
        drawChamfer(base, 0.28f, 0.48f, 0.35f, 0.12f, 0.14f, 0.04f, "#e2b842", specular = 0.8f)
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
        // C-130 Hercules Cylindrical Cargo Fuselage, Cockpit Glass, High Wings & 4 Spinning Turboprops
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
        weaponId: Int,
        weaponSkin: SkinItem?,
        kick: Float,
        aiming: Boolean,
        moveSpeed: Float,
        muzzleFlash: Boolean,
        reloading: Boolean,
        timeSec: Float
    ) {
        val fx = sim.lookAtX - sim.camX
        val fy = sim.lookAtY - sim.camY
        val fz = sim.lookAtZ - sim.camZ
        val fLen = hypot(hypot(fx, fy), fz).coerceAtLeast(1e-4f)
        val fnx = fx / fLen; val fny = fy / fLen; val fnz = fz / fLen

        // World up (0,1,0) x forward => right axis
        var rx = -fnz
        var rz = fnx
        val rLen = hypot(rx, rz).coerceAtLeast(1e-4f)
        rx /= rLen; rz /= rLen
        val ux = -fny * rz
        val uy = fnz * rx - fnx * rz
        val uz = fny * rx

        // Realistic breathing + sprint walk sway + tactical sprint cant + reload drop + kick recoil
        val stride = (moveSpeed / 6f).coerceIn(0f, 1f)
        val cantMix = if (!aiming && !reloading && kick < 0.04f && moveSpeed > 4.6f) {
            ((moveSpeed - 4.6f) / 2.2f).coerceIn(0f, 1f)
        } else 0f
        val bobScale = if (aiming) 0.28f else 1.0f
        val swayX = (sin(timeSec * 8.8f) * 0.018f * stride + sin(timeSec * 1.8f) * 0.003f) * bobScale
        val swayY = (abs(cos(timeSec * 8.8f)) * -0.020f * stride + cos(timeSec * 2.2f) * 0.004f) * bobScale
        val reloadDrop = if (reloading) -0.14f - 0.03f * abs(sin(timeSec * 6f)) else 0f

        val xOff = (if (aiming) 0.0f else 0.24f - 0.04f * cantMix) + swayX
        val yOff = (if (aiming) -0.14f else -0.22f - 0.035f * cantMix) + swayY + reloadDrop
        val zOff = (if (aiming) 0.42f else 0.52f) - kick * 0.55f

        tmpVm[0] = rx; tmpVm[1] = 0f; tmpVm[2] = rz; tmpVm[3] = 0f
        tmpVm[4] = ux; tmpVm[5] = uy; tmpVm[6] = uz; tmpVm[7] = 0f
        tmpVm[8] = fnx; tmpVm[9] = fny; tmpVm[10] = fnz; tmpVm[11] = 0f
        tmpVm[12] = sim.camX + rx * xOff + ux * yOff + fnx * zOff
        tmpVm[13] = sim.camY + uy * yOff + fny * zOff
        tmpVm[14] = sim.camZ + rz * xOff + uz * yOff + fnz * zOff
        tmpVm[15] = 1f
        val vm = tmpVm

        if (reloading) {
            Matrix.rotateM(vm, 0, -24f, 1f, 0f, 0f)
            Matrix.rotateM(vm, 0, 18f, 0f, 1f, 0f)
        } else {
            if (cantMix > 0.01f) {
                Matrix.rotateM(vm, 0, -28f * cantMix, 0f, 1f, 0f)
                Matrix.rotateM(vm, 0, 16f * cantMix, 0f, 0f, 1f)
            }
            if (kick > 0.005f) {
                Matrix.rotateM(vm, 0, -kick * 24f, 1f, 0f, 0f)
            }
        }

        // Organic cylindrical human forearms angled smoothly toward rifle grip & handguard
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
        drawDetailedGunAtLocal(vm, weaponId, weaponSkin, kick, timeSec, muzzleFlash)
    }

    /**
     * Photorealistic tactical human operator with organic proportions, 512px face & skin UV textures,
     * anatomical contoured vest & helmet headset, knee compression on landing, hit flinch kinematics,
     * counter-rotating spine/hip stride, peek lean, airborne jump pose, army crawl, and reload motion.
     */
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
        backpackLevel: Int = 2
    ) {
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

        // Sculpted rounded pelvis, tactical belt & sidearm holster
        Matrix.setIdentityM(tmpPelvLocal, 0)
        Matrix.translateM(tmpPelvLocal, 0, 0f, 0.02f, 0f)
        Matrix.scaleM(tmpPelvLocal, 0, 0.35f, 0.17f, 0.24f)
        Matrix.multiplyMM(childMatrix, 0, pelvisMat, 0, tmpPelvLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, colorB, texId = fabricTex)
        drawBox(pelvisMat, 0f, 0.09f, 0f, 0.37f, 0.055f, 0.245f, "#1e201d")
        drawBox(pelvisMat, 0f, 0.09f, 0.128f, 0.075f, 0.065f, 0.02f, "#b89640", specular = 0.75f)
        drawBox(pelvisMat, 0.195f, -0.06f, 0.02f, 0.065f, 0.14f, 0.11f, "#232622")

        // Left & Right Articulated Legs
        val hipTilt = when {
            airborne -> -22f
            crouching -> -42f
            else -> -landingDip * 18f
        }
        val crawlLegL = if (prone) sin(walkPhase) * 18f * strideFactor else 0f
        val crawlLegR = if (prone) -sin(walkPhase) * 18f * strideFactor else 0f
        drawLeg(pelvisMat, sideX = -0.105f, swingDeg = swing + hipTilt + crawlLegL, kneeBendDeg = leftKneeBend, pantsHex = colorB)
        drawLeg(pelvisMat, sideX = 0.105f, swingDeg = -swing + hipTilt + crawlLegR, kneeBendDeg = rightKneeBend, pantsHex = colorB)

        // Upper Torso Anchor (counter-twist + sprint lean + peek lean + bullet hit flinch)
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

        // Anatomical Shirt Chest (with sculpted shoulders & subtle breathing expansion)
        Matrix.setIdentityM(tmpChestLocal, 0)
        Matrix.translateM(tmpChestLocal, 0, 0f, 0.25f, 0f)
        Matrix.scaleM(tmpChestLocal, 0, 1.04f + breath * 0.012f, 1f, 0.96f + breath * 0.015f)
        Matrix.multiplyMM(childMatrix, 0, torsoMat, 0, tmpChestLocal, 0)
        drawMesh(torsoMesh, childMatrix, colorA, texId = fabricTex, specular = 0.10f)

        // Tactical shirt collar around neck base
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, 0.505f, 0.005f)
        Matrix.scaleM(tmpLocal, 0, 0.155f, 0.055f, 0.155f)
        Matrix.multiplyMM(childMatrix, 0, torsoMat, 0, tmpLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, colorB, texId = fabricTex, specular = 0.12f)

        // Dynamic Tactical Vest (Lv.0 none, Lv.1 Police Vest, Lv.2 Kevlar Rig, Lv.3 Heavy Spetsnaz Armor)
        if (vestLevel > 0) {
            val vestCol = when (vestLevel) {
                3 -> "#222629"
                2 -> "#2c3428"
                else -> "#474c52"
            }
            Matrix.setIdentityM(tmpVestLocal, 0)
            Matrix.translateM(tmpVestLocal, 0, 0f, 0.27f, 0.005f)
            val vScale = if (vestLevel >= 3) 1.07f else 1.0f
            Matrix.scaleM(tmpVestLocal, 0, 0.42f * vScale, 0.37f, 0.29f * vScale)
            Matrix.multiplyMM(childMatrix, 0, torsoMat, 0, tmpVestLocal, 0)
            drawMesh(smoothCylMesh, childMatrix, vestCol, texId = fabricTex, specular = 0.22f)
            drawChamfer(torsoMat, -0.105f, 0.22f, 0.155f, 0.075f, 0.145f, 0.048f, "#1e221b", texId = fabricTex)
            drawChamfer(torsoMat, 0.0f, 0.22f, 0.155f, 0.075f, 0.145f, 0.048f, "#1e221b", texId = fabricTex)
            drawChamfer(torsoMat, 0.105f, 0.22f, 0.155f, 0.075f, 0.145f, 0.048f, "#1e221b", texId = fabricTex)
            if (vestLevel >= 2) {
                drawChamfer(torsoMat, -0.155f, 0.41f, 0.14f, 0.05f, 0.085f, 0.032f, "#1a1d1f", texId = gunmetalTex)
                drawChamfer(torsoMat, -0.165f, 0.50f, 0.14f, 0.012f, 0.11f, 0.012f, "#111315")
            }
            if (vestLevel >= 3) {
                drawChamfer(torsoMat, -0.15f, 0.47f, 0f, 0.11f, 0.06f, 0.27f, "#1b1e22", texId = gunmetalTex)
                drawChamfer(torsoMat, 0.15f, 0.47f, 0f, 0.11f, 0.06f, 0.27f, "#1b1e22", texId = gunmetalTex)
            }
        }

        // Dynamic Backpack Lv.1 - Lv.3 (unless cape or wings takes back slot)
        val hasBackOverride = decorations.contains("cape") || decorations.contains("wings")
        if ((backpackLevel > 0 && !hasBackOverride) || decorations.contains("pack")) {
            val packLv = if (decorations.contains("pack")) 3 else backpackLevel.coerceIn(1, 3)
            val packW = when (packLv) { 3 -> 0.36f; 2 -> 0.31f; else -> 0.25f }
            val packH = when (packLv) { 3 -> 0.45f; 2 -> 0.38f; else -> 0.30f }
            val packCol = if (decorations.contains("pack")) colorB else when (packLv) { 3 -> "#2f352a"; 2 -> "#454e3c"; else -> "#615b48" }
            drawChamfer(torsoMat, 0f, 0.28f, -0.20f, packW, packH, 0.18f, packCol, texId = fabricTex)
            if (packLv >= 2) {
                drawChamfer(torsoMat, 0f, 0.48f, -0.20f, packW * 0.85f, 0.09f, 0.14f, "#262a21", texId = fabricTex)
            }
        }

        // Neck + Photorealistic Human Head (Real Portrait Face UV + Skin Texture) + Open-Face Tactical Helmet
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

        for (earSide in floatArrayOf(-0.124f, 0.124f)) {
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, earSide, 0.185f, -0.005f)
            Matrix.scaleM(tmpLocal, 0, 0.016f, 0.036f, 0.024f)
            Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, tmpLocal, 0)
            drawMesh(sphereMesh, childMatrix, "#ffffff", texId = skinTex, specular = 0.12f)
        }

        // Dynamic Helmet Lv.1 - Lv.3 seated high enough so the real human face/eyes stay clearly visible
        val hasHeadOverride = decorations.contains("hat") || decorations.contains("crown")
        if (!hasHeadOverride && helmetLevel > 0) {
            val hCol = when (helmetLevel) {
                3 -> "#2c3034"
                2 -> colorB
                else -> "#545d63"
            }
            Matrix.setIdentityM(tmpLocal, 0)
            Matrix.translateM(tmpLocal, 0, 0f, 0.238f, -0.012f)
            Matrix.scaleM(tmpLocal, 0, 0.96f, 0.94f, 1.05f)
            Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, tmpLocal, 0)
            drawMesh(helmetDomeMesh, childMatrix, hCol, texId = fabricTex, specular = 0.36f)

            // Tactical comms headset earmuffs + boom mic
            drawChamfer(headAnchor, -0.144f, 0.195f, -0.01f, 0.032f, 0.092f, 0.115f, "#232824", texId = gunmetalTex, specular = 0.4f)
            drawChamfer(headAnchor, 0.144f, 0.195f, -0.01f, 0.032f, 0.092f, 0.115f, "#232824", texId = gunmetalTex, specular = 0.4f)
            if (helmetLevel >= 3) {
                // Iconic PUBG Lv.3 Spetsnaz Helmet Brow & Jaw Shield with clear eye window
                drawChamfer(headAnchor, 0f, 0.275f, 0.155f, 0.24f, 0.055f, 0.05f, "#23272c", texId = gunmetalTex, specular = 0.6f)
                drawChamfer(headAnchor, -0.115f, 0.205f, 0.145f, 0.04f, 0.12f, 0.05f, "#23272c", texId = gunmetalTex, specular = 0.6f)
                drawChamfer(headAnchor, 0.115f, 0.205f, 0.145f, 0.04f, 0.12f, 0.05f, "#23272c", texId = gunmetalTex, specular = 0.6f)
                drawChamfer(headAnchor, 0f, 0.125f, 0.145f, 0.22f, 0.055f, 0.045f, "#23272c", texId = gunmetalTex, specular = 0.6f)
            } else if (!decorations.contains("visor")) {
                // Helmet-mounted tactical NVG / rail bracket cleanly above eyes
                drawChamfer(headAnchor, 0f, 0.312f, 0.135f, 0.15f, 0.042f, 0.045f, "#181c1e", texId = gunmetalTex, specular = 0.68f)
            }
        }

        // Articulated Arms + Weapon
        val swayY = if (strideFactor > 0.1f) sin(walkPhase * 2f) * 0.015f * strideFactor else breath * 0.008f
        val swayX = if (strideFactor > 0.1f) cos(walkPhase) * 0.018f * strideFactor else 0f
        val gunZ = (if (aiming) 0.33f else 0.28f) - kick
        val gunY = (if (aiming) 0.40f else 0.34f) + swayY
        val gunX = (if (aiming) 0.13f else 0.22f) + swayX

        if (parachute && altitude > 2f) {
            drawArm(torsoMat, sideX = -0.27f, upperRxDeg = -148f, upperRzDeg = -16f, elbowRxDeg = -20f, sleeveHex = colorA)
            drawArm(torsoMat, sideX = 0.27f, upperRxDeg = -148f, upperRzDeg = 16f, elbowRxDeg = -20f, sleeveHex = colorA)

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

            drawArm(
                torsoMat,
                sideX = 0.265f,
                upperRxDeg = -46f - kickDeg + adsLift + crawlArmR + breath * 1.5f,
                upperRzDeg = if (airborne) 14f else 6f,
                elbowRxDeg = -58f,
                sleeveHex = colorA
            )
            drawArm(
                torsoMat,
                sideX = -0.265f,
                upperRxDeg = -54f - kickDeg * 0.6f + adsLift + crawlArmL + reloadArmDrop,
                upperRzDeg = if (airborne) -18f else -26f,
                elbowRxDeg = -48f + (if (reloading) 22f else 0f),
                sleeveHex = colorA
            )

            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, gunX, gunY, gunZ)
            if (reloading) Matrix.rotateM(childMatrix, 0, 22f, 0f, 1f, 0f)
            if (kick > 0.01f) Matrix.rotateM(childMatrix, 0, -kick * 28f, 1f, 0f, 0f)
            Matrix.multiplyMM(tmpGunRoot, 0, torsoMat, 0, childMatrix, 0)
            drawDetailedGunAtLocal(tmpGunRoot, weaponId, weaponSkin, kick, timeSec, muzzleFlash)
        }

        // Character Skin Decorations
        if (decorations.isNotEmpty()) {
            for (k in decorations.split(',')) {
                when (k) {
                    "cape" -> {
                        val flap = Math.toDegrees(0.12 * sin(timeSec * 2.0)).toFloat()
                        drawBoxRot(torsoMat, 0f, 0.1f, -0.22f, 0.56f, 0.95f, 0.04f, colorB, flap, 0f, texId = fabricTex)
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
        pantsHex: String
    ) {
        val hipMat = tmpHip
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, sideX, -0.04f, 0f)
        Matrix.rotateM(childMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(hipMat, 0, pelvisMat, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.22f, 0f)
        Matrix.multiplyMM(childMatrix, 0, hipMat, 0, tmpLocal, 0)
        drawMesh(thighMesh, childMatrix, pantsHex, texId = fabricTex)

        val kneeMat = tmpKnee
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, -0.44f, 0f)
        Matrix.rotateM(childMatrix, 0, kneeBendDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(kneeMat, 0, hipMat, 0, childMatrix, 0)

        drawChamfer(kneeMat, 0f, 0.0f, 0.07f, 0.13f, 0.12f, 0.05f, "#1c201b", texId = gunmetalTex, specular = 0.3f)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.21f, 0f)
        Matrix.multiplyMM(childMatrix, 0, kneeMat, 0, tmpLocal, 0)
        drawMesh(shinMesh, childMatrix, pantsHex, texId = fabricTex)

        // Sculpted tactical leather/Cordura combat boot (ankle cuff + contoured boot shell)
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.37f, 0f)
        Matrix.scaleM(tmpLocal, 0, 0.118f, 0.14f, 0.125f)
        Matrix.multiplyMM(childMatrix, 0, kneeMat, 0, tmpLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, "#1e1c19", texId = fabricTex, specular = 0.28f)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.435f, 0.035f)
        Matrix.multiplyMM(childMatrix, 0, kneeMat, 0, tmpLocal, 0)
        drawMesh(bootMesh, childMatrix, "#181614", texId = fabricTex, specular = 0.26f)
    }

    private fun drawArm(
        torsoMat: FloatArray,
        sideX: Float,
        upperRxDeg: Float,
        upperRzDeg: Float,
        elbowRxDeg: Float,
        sleeveHex: String
    ) {
        val shMat = tmpSh
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, sideX, 0.42f, 0f)
        Matrix.rotateM(childMatrix, 0, upperRxDeg, 1f, 0f, 0f)
        Matrix.rotateM(childMatrix, 0, upperRzDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(shMat, 0, torsoMat, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.scaleM(tmpLocal, 0, 0.078f, 0.078f, 0.078f)
        Matrix.multiplyMM(childMatrix, 0, shMat, 0, tmpLocal, 0)
        drawMesh(sphereMesh, childMatrix, sleeveHex, texId = fabricTex)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.15f, 0f)
        Matrix.multiplyMM(childMatrix, 0, shMat, 0, tmpLocal, 0)
        drawMesh(armUpperMesh, childMatrix, sleeveHex, texId = fabricTex)

        val elMat = tmpEl
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, -0.30f, 0f)
        Matrix.rotateM(childMatrix, 0, elbowRxDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(elMat, 0, shMat, 0, childMatrix, 0)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.13f, 0f)
        Matrix.multiplyMM(childMatrix, 0, elMat, 0, tmpLocal, 0)
        drawMesh(armForeMesh, childMatrix, "#ffffff", texId = skinTex, specular = 0.14f)

        // Rolled tactical sleeve cuff & tactical half-finger glove
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.02f, 0f)
        Matrix.scaleM(tmpLocal, 0, 0.124f, 0.042f, 0.124f)
        Matrix.multiplyMM(childMatrix, 0, elMat, 0, tmpLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, sleeveHex, texId = fabricTex, specular = 0.12f)

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, -0.28f, 0.01f)
        Matrix.scaleM(tmpLocal, 0, 0.05f, 0.06f, 0.052f)
        Matrix.multiplyMM(childMatrix, 0, elMat, 0, tmpLocal, 0)
        drawMesh(sphereMesh, childMatrix, "#1e201d", texId = fabricTex, specular = 0.22f)
    }

    private fun drawDetailedGunAtLocal(
        gunMat: FloatArray,
        weaponId: Int,
        skin: SkinItem?,
        kick: Float,
        timeSec: Float,
        muzzleFlash: Boolean = false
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

        // Milled beveled gunmetal upper/lower receiver + top Picatinny rail spine + charging bolt
        drawChamfer(gunMat, 0f, 0f, 0f, 0.092f, 0.128f, L, bodyCol, emissive = glow, customEmissive = emissiveCol, texId = receiverTex, uvOffsetX = if (hasPat) timeSec * 0.15f else 0f, specular = 0.72f)
        drawChamfer(gunMat, 0f, 0.068f, 0.01f, 0.044f, 0.018f, L * 0.92f, "#222529", texId = gunmetalTex, specular = 0.65f)
        drawChamfer(gunMat, 0.054f, 0.025f, 0.02f, 0.026f, 0.022f, 0.055f, "#54585c", texId = gunmetalTex, specular = 0.85f)

        val b2 = if (hasPat) (skin?.colorB ?: "#222222") else "#26282a"
        val c2 = if (hasPat) (skin?.colorC ?: "#ffffff") else "#464a4e"
        val useWood = spec.wood && !hasPat
        val wd = if (useWood) "#d8b898" else b2
        val wdTex = if (useWood) woodTex else gunmetalTex

        // Sculpted Rifle Buttstock / Wire Stock / Bullpup Buttpad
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
        // Ergonomic angled pistol grip + trigger guard
        drawChamferRot(gunMat, 0f, -0.135f, -f * 0.4f, 0.062f, 0.185f, 0.082f, wd, 16f, 0f, texId = wdTex)
        drawChamfer(gunMat, 0f, -0.09f, -f * 0.16f, 0.025f, 0.055f, 0.075f, "#1d2023", texId = gunmetalTex, specular = 0.6f)
        // Sculpted octagonal handguard + foregrip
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
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val rgb = parseRgbCached(colorHex)
        GLES20.glUniform4f(uColor, rgb[0], rgb[1], rgb[2], alpha)

        val emRgb = parseRgbCached(emissiveHex, Color.BLACK)
        GLES20.glUniform3f(uEmissive, emRgb[0], emRgb[1], emRgb[2])
        GLES20.glUniform2f(uUvOffset, uvOffsetX, 0f)
        GLES20.glUniform1f(uSpecular, specular)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTex, 0)

        val buf = mesh.buffer
        val stride = 8 * 4
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun applyColorGradeUniform() {
        when (graphicsStyle) {
            0 -> GLES20.glUniform3f(uGrade, 1.0f, 1.0f, 0.06f)    // Classic PUBG
            1 -> GLES20.glUniform3f(uGrade, 1.24f, 1.06f, 0.14f)  // Vivid Vibrant
            2 -> GLES20.glUniform3f(uGrade, 0.92f, 1.12f, 0.18f)  // Realistic Natural
            else -> GLES20.glUniform3f(uGrade, 1.14f, 1.18f, 0.22f) // Cinematic CODM
        }
    }

    private fun buildProgram(vsCode: String, fsCode: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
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
                vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
                vTexCoord = aTexCoord;
                vDepth = clip.w;
            }
        """

        private const val FRAGMENT_SHADER = """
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
            varying vec3 vWorldNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            varying float vDepth;
            void main() {
                vec4 tex = texture2D(uTexture, vTexCoord + uUvOffset);
                if (tex.a * uColor.a < 0.18) {
                    discard;
                }
                vec3 n = normalize(vWorldNormal);
                vec3 sunDir = normalize(vec3(0.45, 0.82, 0.36));
                vec3 viewDir = normalize(uCameraPos - vWorldPos);
                vec3 halfVec = normalize(sunDir + viewDir);
                float ndotl = max(dot(n, sunDir), 0.0);
                float wrapDiff = max(dot(n, sunDir) * 0.5 + 0.5, 0.0);
                float sun = ndotl * 0.72 + wrapDiff * 0.14;
                float specTight = pow(max(dot(n, halfVec), 0.0), 46.0) * (uSpecular * 0.85 + 0.04);
                float specBroad = pow(max(dot(n, halfVec), 0.0), 12.0) * (uSpecular * 0.24);
                float spec = specTight + specBroad;
                float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.2) * 0.20;
                vec3 hemi = mix(vec3(0.34, 0.36, 0.40), vec3(0.88, 0.85, 0.78), n.y * 0.5 + 0.5);
                vec3 baseCol = uColor.rgb * tex.rgb;
                vec3 sunWarm = vec3(1.0, 0.94, 0.84) * sun;
                vec3 lit = baseCol * (hemi + sunWarm) + vec3(spec) * vec3(1.0, 0.96, 0.90) + baseCol * rim + uEmissive;

                // Filmic saturation & contrast color grading (PUBG Realistic / Vivid styles)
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
    }
}

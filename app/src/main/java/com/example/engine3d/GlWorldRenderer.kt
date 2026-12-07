package com.example.engine3d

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
import kotlin.math.hypot
import kotlin.math.sin

data class LobbyPreviewState(
    val charSkinId: String = "c0",
    val weaponSkinId: String = "w0",
    val weaponId: Int = 0,
    val previewSkinId: String? = null
)

class GlWorldRenderer(
    private val sim: BattleSimulation
) : GLSurfaceView.Renderer {

    @Volatile var lobbyPreview = LobbyPreviewState()
    @Volatile var isMatchMode = false
    @Volatile var fpsCap = 60
    @Volatile var graphicsQuality = 2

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
    private var uTex = 0

    private var whiteTex = 0
    private val mapTextures = IntArray(3)
    private val skinTextures = HashMap<String, Int>()

    private lateinit var boxMesh: GlMesh
    private lateinit var groundMesh: GlMesh
    private lateinit var grassMesh: GlMesh
    private lateinit var treeTrunkMesh: GlMesh
    private lateinit var treeConeMesh: GlMesh
    private lateinit var mountainMesh: GlMesh
    private lateinit var rockMesh: GlMesh
    private lateinit var cylMesh: GlMesh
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
        uTex = GLES20.glGetUniformLocation(program, "uTexture")

        whiteTex = TextureFactory.createWhiteTexture()
        for (i in 0..2) {
            mapTextures[i] = TextureFactory.createMapGroundTexture(i)
        }
        skinTextures.clear()
        for (s in GameCatalog.SKINS) {
            if (s.pattern != null) {
                skinTextures[s.id] = TextureFactory.createWeaponPatternTexture(s)
            }
        }

        boxMesh = MeshBuilder.box(1f, 1f, 1f)
        groundMesh = MeshBuilder.plane(GameCatalog.MAP_SIZE, GameCatalog.MAP_SIZE, 70f)
        grassMesh = MeshBuilder.cone(0.12f, 0.7f, 4)
        treeTrunkMesh = MeshBuilder.cylinder(0.3f, 0.4f, 3f, 7)
        treeConeMesh = MeshBuilder.cone(1.8f, 5f, 7)
        mountainMesh = MeshBuilder.cone(1f, 1f, 6)
        rockMesh = MeshBuilder.rockPolyhedron(1f)
        cylMesh = MeshBuilder.cylinder(0.5f, 0.5f, 1f, 10)
        openCylMesh = MeshBuilder.cylinder(1f, 1f, 60f, 36, openEnded = true)
        sphereMesh = MeshBuilder.sphere(1f, 8, 10)
        parachuteMesh = MeshBuilder.sphere(2.2f, 6, 12, (Math.PI / 2.0).toFloat())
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
        val minFrameNs = 1_000_000_000L / fpsCap.coerceIn(30, 120)
        val elapsedNs = nowNs - lastFrameNs
        if (elapsedNs < minFrameNs - 1_500_000L) {
            val sleepMs = (minFrameNs - elapsedNs) / 1_000_000L
            if (sleepMs > 1L) {
                try {
                    Thread.sleep(sleepMs.coerceAtMost(16L))
                } catch (_: InterruptedException) {}
            }
        }
        val frameNow = System.nanoTime()
        val dt = ((frameNow - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameNow

        fpsCount++
        if (frameNow - fpsWindowStartNs >= 1_000_000_000L) {
            sim.updateFps(fpsCount)
            fpsCount = 0
            fpsWindowStartNs = frameNow
        }

        if (isMatchMode && sim.active) {
            sim.step(dt)
            renderMatch(frameNow / 1_000_000_000f)
        } else {
            lobbyAngle += dt * 48f
            renderLobby(frameNow / 1_000_000_000f)
        }
    }

    private fun renderLobby(timeSec: Float) {
        GLES20.glClearColor(0.08f, 0.13f, 0.08f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 40f, aspect, 0.1f, 50f)
        // Look shifted right in world space so character renders neatly on the left side of RTL lobby!
        Matrix.setLookAtM(viewMatrix, 0, 0f, 1.3f, 5.2f, 1.25f, 1.0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uSkyColor, 0.08f, 0.13f, 0.08f)
        GLES20.glUniform2f(uFogRange, 30f, 80f)

        val pvState = lobbyPreview
        val pv = pvState.previewSkinId?.let { GameCatalog.findSkin(it) }
        val charSkin = if (pv?.type == SkinType.CHARACTER) pv else GameCatalog.findSkin(pvState.charSkinId)
        val wepSkin = if (pv?.type == SkinType.WEAPON) pv else GameCatalog.findSkin(pvState.weaponSkinId)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, lobbyAngle, 0f, 1f, 0f)

        if (pv?.type == SkinType.PLANE) {
            Matrix.translateM(modelMatrix, 0, 0f, 1.2f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.25f, 0.25f, 0.25f)
            drawPlane(modelMatrix, pv.colorA ?: "#cccccc", pv.colorB ?: "#bbbbbb")
        } else {
            drawCharacter(
                baseMatrix = modelMatrix,
                colorA = charSkin?.colorA ?: "#3b6ea5",
                colorB = charSkin?.colorB ?: "#2a4a70",
                decorations = charSkin?.decorations ?: "",
                weaponId = pvState.weaponId,
                weaponSkin = wepSkin,
                walkPhase = 0f,
                crouching = false,
                kick = 0f,
                parachute = false,
                parachuteColor = "#eeeeee",
                timeSec = timeSec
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
            Matrix.perspectiveM(projMatrix, 0, sim.camFov, aspect, 0.1f, 400f)
            Matrix.setLookAtM(
                viewMatrix, 0,
                sim.camX, sim.camY, sim.camZ,
                sim.lookAtX, sim.lookAtY, sim.lookAtZ,
                0f, 1f, 0f
            )
            if (abs(sim.camRoll) > 0.001f) {
                val rollMat = FloatArray(16)
                Matrix.setRotateM(rollMat, 0, Math.toDegrees(sim.camRoll.toDouble()).toFloat(), 0f, 0f, 1f)
                val tmp = FloatArray(16)
                Matrix.multiplyMM(tmp, 0, rollMat, 0, viewMatrix, 0)
                System.arraycopy(tmp, 0, viewMatrix, 0, 16)
            }
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            GLES20.glUseProgram(program)
            GLES20.glUniform3f(uSkyColor, sr, sg, sb)
            val fogFar = when (graphicsQuality) {
                0 -> 170f
                1 -> 240f
                else -> 300f
            }
            GLES20.glUniform2f(uFogRange, 60f, fogFar)

            // 1. Ground plane
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, GameCatalog.MAP_SIZE * 0.5f, 0f, GameCatalog.MAP_SIZE * 0.5f)
            drawMesh(groundMesh, modelMatrix, "#ffffff", texId = mapTextures[cfg.mapIndex.coerceIn(0, 2)])

            // 2. Grass blades (density scaled by graphicsQuality & distance)
            val grassLimit = when (graphicsQuality) {
                0 -> 600
                1 -> 1400
                else -> 2500
            }
            val maxGrassDist = if (graphicsQuality == 0) 65f else 110f
            val px = sim.player.x
            val pz = sim.player.z
            for (i in 0 until minOf(grassLimit, sim.grass.size)) {
                val g = sim.grass[i]
                if (abs(g.x - px) > maxGrassDist || abs(g.z - pz) > maxGrassDist) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, g.x, 0.3f, g.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(g.ry.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, g.scale, g.scale, g.scale)
                drawMesh(grassMesh, modelMatrix, mapCfg.grassHex)
            }

            // 3. Mountains
            for (m in sim.mountains) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, m.x, m.h * 0.5f - 2f, m.z)
                Matrix.scaleM(modelMatrix, 0, m.r, m.h, m.r)
                drawMesh(mountainMesh, modelMatrix, mapCfg.rockHex)
            }

            // 4. Obstacles (trees, rocks, buildings)
            for (o in sim.obstacles) {
                if (abs(o.x - px) > fogFar && abs(o.z - pz) > fogFar) continue
                when (o.kind) {
                    0 -> {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, 1.5f, o.z)
                        drawMesh(treeTrunkMesh, modelMatrix, mapCfg.treeTrunkHex)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, 5f, o.z)
                        drawMesh(treeConeMesh, modelMatrix, mapCfg.treeFoliageHex)
                    }
                    1 -> {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.r * 0.6f, o.z)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotX.toDouble()).toFloat(), 1f, 0f, 0f)
                        Matrix.scaleM(modelMatrix, 0, o.r, o.r, o.r)
                        drawMesh(rockMesh, modelMatrix, o.colorHex)
                    }
                    2 -> {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.h * 0.5f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width, o.h, o.width)
                        drawMesh(boxMesh, modelMatrix, o.colorHex)

                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.h + 0.25f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width + 0.6f, 0.5f, o.width + 0.6f)
                        drawMesh(boxMesh, modelMatrix, "#5a3a2a")
                    }
                }
            }

            // 5. Cars
            for (car in sim.cars) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, car.x, 0f, car.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                drawCar(modelMatrix, car.colorHex)
            }

            // 6. Loot
            for (l in sim.loot) {
                if (hypot(l.x - px, l.z - pz) > 120f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, l.x, 0f, l.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(l.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                when {
                    l.kind >= 0 -> {
                        drawBox(modelMatrix, 0f, 0.18f, 0f, 0.22f, 0.22f, 1.0f, GameCatalog.WEAPONS[l.kind].colorHex)
                    }
                    l.kind == -1 -> {
                        drawBox(modelMatrix, 0f, 0.25f, 0f, 0.7f, 0.45f, 0.5f, "#eeeeee")
                        drawBox(modelMatrix, 0f, 0.5f, 0f, 0.5f, 0.12f, 0.12f, "#dd2222")
                        drawBox(modelMatrix, 0f, 0.5f, 0f, 0.12f, 0.12f, 0.5f, "#dd2222")
                    }
                    else -> {
                        drawBox(modelMatrix, 0f, 0.18f, 0f, 0.7f, 0.35f, 0.45f, "#3b5a2a")
                        drawBox(modelMatrix, 0f, 0.38f, 0f, 0.5f, 0.05f, 0.3f, "#e8c030")
                    }
                }
            }

            // 7. Drop Airplane
            if (sim.player.inPlane) {
                val planeSkin = GameCatalog.findSkin(cfg.planeSkinId)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.player.x, 120f, sim.player.z)
                Matrix.rotateM(modelMatrix, 0, 90f, 0f, 1f, 0f)
                drawPlane(modelMatrix, planeSkin?.colorA ?: "#cccccc", planeSkin?.colorB ?: "#bbbbbb")
            }

            // 8. Player & Bots
            val charSkin = GameCatalog.findSkin(cfg.charSkinId)
            val wepSkin = GameCatalog.findSkin(cfg.weaponSkinId)
            val hidePlayerMesh = sim.drivingCar != null || (sim.firstPerson && sim.drivingCar == null) || sim.player.inPlane || sim.player.dead
            if (!hidePlayerMesh) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.player.x, sim.player.y, sim.player.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(sim.player.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                if (sim.player.crouching) Matrix.scaleM(modelMatrix, 0, 1f, 0.72f, 1f)
                drawCharacter(
                    baseMatrix = modelMatrix,
                    colorA = sim.player.colorA,
                    colorB = sim.player.colorB,
                    decorations = charSkin?.decorations ?: "",
                    weaponId = sim.player.weaponId,
                    weaponSkin = wepSkin,
                    walkPhase = if (sim.player.freefalling) 0f else sim.player.walkPhase,
                    crouching = sim.player.crouching,
                    kick = sim.player.kick,
                    parachute = sim.player.freefalling && sim.player.parachuteOpen,
                    parachuteColor = "#ee3333",
                    timeSec = timeSec
                )
            }

            for (b in sim.bots) {
                if (b.dead) continue
                if (abs(b.x - px) > fogFar && abs(b.z - pz) > fogFar) continue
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
                    crouching = false,
                    kick = b.kick,
                    parachute = b.freefalling,
                    parachuteColor = "#dddddd",
                    timeSec = timeSec
                )
            }

            // 9. Bullets & Grenades
            for (b in sim.bullets) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(b.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.08f, 0.08f, 0.7f)
                drawMesh(boxMesh, modelMatrix, "#ffe066", emissiveHex = "#ffe066")
            }
            for (g in sim.grenades) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, g.x, 0.4f + abs(sin(g.timer * 5f)), g.z)
                Matrix.scaleM(modelMatrix, 0, 0.2f, 0.2f, 0.2f)
                drawMesh(sphereMesh, modelMatrix, g.colorHex)
            }

            // 10. Translucent Loot rings & Red Shrinking Zone
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)

            for (l in sim.loot) {
                if (l.kind >= 0 && hypot(l.x - px, l.z - pz) < 60f) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, l.x, 0.05f, l.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    drawMesh(ringMesh, modelMatrix, "#ffd24a", alpha = 0.6f, emissiveHex = "#664400")
                }
            }

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sim.zone.x, 30f, sim.zone.z)
            Matrix.scaleM(modelMatrix, 0, sim.zone.r, 1f, sim.zone.r)
            drawMesh(openCylMesh, modelMatrix, "#ff2222", alpha = 0.26f, emissiveHex = "#991111")

            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    private fun drawCar(base: FloatArray, colorHex: String) {
        drawBox(base, 0f, 0.75f, 0f, 2f, 0.7f, 4f, colorHex)
        drawBox(base, 0f, 1.35f, -0.2f, 1.7f, 0.6f, 2f, "#99ccff")
        val wheels = arrayOf(-1f to 1.4f, 1f to 1.4f, -1f to -1.4f, 1f to -1.4f)
        for ((wx, wz) in wheels) {
            drawBox(base, wx, 0.35f, wz, 0.3f, 0.7f, 0.7f, "#111111")
        }
    }

    private fun drawPlane(base: FloatArray, colA: String, colB: String) {
        drawBox(base, 0f, 0f, 0f, 3f, 2f, 12f, colA)
        drawBox(base, 0f, 0f, 0f, 14f, 0.3f, 3f, colB)
        drawBox(base, 0f, 1.6f, -5f, 0.3f, 2.4f, 2.2f, colB)
    }

    private fun drawCharacter(
        baseMatrix: FloatArray,
        colorA: String,
        colorB: String,
        decorations: String,
        weaponId: Int,
        weaponSkin: SkinItem?,
        walkPhase: Float,
        crouching: Boolean,
        kick: Float,
        parachute: Boolean,
        parachuteColor: String,
        timeSec: Float
    ) {
        val swing = if (walkPhase > 0.001f) Math.toDegrees(sin(walkPhase.toDouble()) * 0.7).toFloat() else 0f
        // Legs
        drawBoxRot(baseMatrix, -0.17f, 0.4f, 0f, 0.28f, 0.8f, 0.3f, colorB, swing, 0f)
        drawBoxRot(baseMatrix, 0.17f, 0.4f, 0f, 0.28f, 0.8f, 0.3f, colorB, -swing, 0f)
        // Torso
        drawBox(baseMatrix, 0f, 1.2f, 0f, 0.7f, 0.8f, 0.4f, colorA)
        // Left & Right Arms
        drawBox(baseMatrix, -0.46f, 1.2f, 0f, 0.22f, 0.7f, 0.22f, colorA)
        drawBoxRot(baseMatrix, 0.46f, 1.3f, 0.25f, 0.22f, 0.7f, 0.22f, colorA, -68.75f, 0f)
        // Head & Helmet
        drawBox(baseMatrix, 0f, 1.8f, 0f, 0.4f, 0.4f, 0.4f, "#e0b08a")
        drawBox(baseMatrix, 0f, 2.0f, 0f, 0.46f, 0.22f, 0.46f, colorB)

        // Decorations
        if (decorations.isNotEmpty()) {
            for (k in decorations.split(',')) {
                when (k) {
                    "cape" -> {
                        val flap = Math.toDegrees(0.12 * sin(timeSec * 2.0)).toFloat()
                        drawBoxRot(baseMatrix, 0f, 1.15f, -0.26f, 0.7f, 1.1f, 0.06f, colorB, flap, 0f)
                    }
                    "wings" -> {
                        val wingAngle = 34f + 14f * sin(timeSec * 5f)
                        drawBoxRot(baseMatrix, -0.7f, 1.5f, -0.3f, 0.9f, 1.0f, 0.05f, colorB, 0f, wingAngle, emissive = true)
                        drawBoxRot(baseMatrix, 0.7f, 1.5f, -0.3f, 0.9f, 1.0f, 0.05f, colorB, 0f, -wingAngle, emissive = true)
                    }
                    "horns" -> {
                        val bob = 2.3f + 0.05f * sin(timeSec * 3f)
                        drawConeRot(baseMatrix, -0.15f, bob, 0f, 0.07f, 0.4f, "#ffffff", 17f)
                        drawConeRot(baseMatrix, 0.15f, bob, 0f, 0.07f, 0.4f, "#ffffff", -17f)
                    }
                    "crown" -> {
                        Matrix.setIdentityM(childMatrix, 0)
                        Matrix.multiplyMM(childMatrix, 0, baseMatrix, 0, translationMatrix(0f, 2.2f, 0f), 0)
                        Matrix.rotateM(childMatrix, 0, timeSec * 115f, 0f, 1f, 0f)
                        Matrix.scaleM(childMatrix, 0, 0.46f, 0.2f, 0.46f)
                        drawMesh(cylMesh, childMatrix, "#ffd700", emissiveHex = "#997700")
                    }
                    "visor" -> drawBox(baseMatrix, 0f, 1.85f, 0.22f, 0.42f, 0.12f, 0.06f, "#33eeff", emissive = true)
                    "pack" -> drawBox(baseMatrix, 0f, 1.25f, -0.35f, 0.5f, 0.7f, 0.3f, colorB)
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
                        drawBox(baseMatrix, 0f, 2.35f, 0f, 0.04f, 0.5f, 0.04f, "#aaaaaa")
                        if (sin(timeSec * 6f) > -0.3f) {
                            Matrix.setIdentityM(childMatrix, 0)
                            Matrix.multiplyMM(childMatrix, 0, baseMatrix, 0, translationMatrix(0f, 2.62f, 0f), 0)
                            Matrix.scaleM(childMatrix, 0, 0.07f, 0.07f, 0.07f)
                            drawMesh(sphereMesh, childMatrix, "#ffff33", emissiveHex = "#ffff33")
                        }
                    }
                    "hat" -> {
                        Matrix.setIdentityM(childMatrix, 0)
                        Matrix.multiplyMM(childMatrix, 0, baseMatrix, 0, translationMatrix(0f, 2.12f, 0f), 0)
                        Matrix.scaleM(childMatrix, 0, 1.0f, 0.04f, 1.0f)
                        drawMesh(cylMesh, childMatrix, colorB)
                    }
                }
            }
        }

        // Weapon with attachments + pattern texture
        drawDetailedGun(baseMatrix, weaponId, weaponSkin, kick, timeSec)

        // Parachute dome
        if (parachute) {
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.multiplyMM(childMatrix, 0, baseMatrix, 0, translationMatrix(0f, 4f, 0f), 0)
            drawMesh(parachuteMesh, childMatrix, parachuteColor)
        }
    }

    private fun drawDetailedGun(
        baseMatrix: FloatArray,
        weaponId: Int,
        skin: SkinItem?,
        kick: Float,
        timeSec: Float
    ) {
        val spec = GameCatalog.gunVisualSpec(weaponId)
        val L = spec.bodyLen
        val f = L * 0.5f
        val gunZ = 0.15f + f - kick

        val gunMat = FloatArray(16)
        Matrix.multiplyMM(gunMat, 0, baseMatrix, 0, translationMatrix(0.4f, 1.45f, gunZ), 0)

        val hasPat = skin?.pattern != null
        val glow = skin?.decorations?.contains("glow") == true
        val texId = if (hasPat) (skinTextures[skin?.id] ?: whiteTex) else whiteTex
        val bodyCol = if (hasPat) "#ffffff" else (skin?.colorA ?: GameCatalog.WEAPONS[weaponId].colorHex)
        val emissiveCol = when {
            hasPat && glow -> skin?.colorC ?: "#ffffff"
            !hasPat && glow -> skin?.colorA ?: "#000000"
            else -> "#000000"
        }

        drawBox(gunMat, 0f, 0f, 0f, 0.1f, 0.14f, L, bodyCol, emissive = glow, customEmissive = emissiveCol, texId = texId, uvOffsetX = if (hasPat) timeSec * 0.15f else 0f)

        val b2 = if (hasPat) (skin?.colorB ?: "#222222") else "#2b2b2b"
        val c2 = if (hasPat) (skin?.colorC ?: "#ffffff") else "#444444"
        val wd = if (spec.wood && !hasPat) "#6b4a2a" else b2

        if (spec.stockType == "f") drawBoxRot(gunMat, 0f, -0.03f, -f - 0.16f, 0.1f, 0.16f, 0.32f, wd, 5.7f, 0f)
        else if (spec.stockType == "s") {
            drawCylX(gunMat, 0f, 0.01f, -f - 0.15f, 0.05f, 0.3f, c2)
            drawBox(gunMat, 0f, -0.02f, -f - 0.3f, 0.08f, 0.1f, 0.12f, b2)
        } else if (spec.stockType == "b") {
            drawBox(gunMat, 0f, -0.01f, -f - 0.1f, 0.1f, 0.15f, 0.2f, b2)
        }
        drawBoxRot(gunMat, 0f, -0.15f, -f * 0.4f, 0.07f, 0.2f, 0.09f, b2, 14.3f, 0f)
        if (spec.handguardLen > 0f) {
            drawBox(gunMat, 0f, 0f, f + spec.handguardLen * 0.5f, 0.09f, 0.1f, spec.handguardLen, wd)
        }

        val bz = f + spec.handguardLen + spec.barrelLen * 0.5f
        if (spec.doubleBarrel) {
            drawBox(gunMat, -0.03f, 0.02f, bz, 0.04f, 0.04f, spec.barrelLen, c2)
            drawBox(gunMat, 0.03f, 0.02f, bz, 0.04f, 0.04f, spec.barrelLen, c2)
        } else if (spec.suppressed) {
            drawCylX(gunMat, 0f, 0f, bz, 0.09f, spec.barrelLen + 0.2f, "#222222")
        } else if (spec.barrelLen > 0f) {
            val d = if (spec.thickBarrel) 0.08f else 0.044f
            drawCylX(gunMat, 0f, 0f, bz, d, spec.barrelLen, c2)
        }
        if (spec.revolver) drawCylX(gunMat, 0f, 0.02f, 0f, 0.14f, 0.1f, b2)

        val mz = if (spec.stockType == "b") -f * 0.2f else 0.02f
        when (spec.magType) {
            "s" -> drawBox(gunMat, 0f, -0.19f, mz + 0.04f, 0.07f, 0.24f, 0.08f, b2)
            "c" -> drawBoxRot(gunMat, 0f, -0.2f, mz + 0.08f, 0.07f, 0.26f, 0.08f, b2, 20f, 0f)
            "x" -> drawBox(gunMat, 0f, -0.17f, mz, 0.16f, 0.2f, 0.16f, b2)
            "d" -> drawCylX(gunMat, 0f, -0.17f, mz, 0.24f, 0.07f, b2)
            "h" -> drawCylX(gunMat, 0f, -0.1f, f + 0.15f, 0.09f, 0.4f, b2)
            "p" -> drawCylX(gunMat, 0f, 0.12f, 0f, 0.3f, 0.06f, b2)
        }

        when (spec.scopeType) {
            "r" -> {
                drawBox(gunMat, 0f, 0.1f, 0f, 0.05f, 0.06f, 0.1f, "#111111")
                drawBox(gunMat, 0f, 0.12f, 0.06f, 0.03f, 0.03f, 0.02f, "#33ff66", emissive = true)
            }
            "s" -> {
                drawCylX(gunMat, 0f, 0.12f, 0f, 0.07f, 0.32f, "#111111")
                drawCylX(gunMat, 0f, 0.12f, 0.17f, 0.09f, 0.05f, "#33aaff", emissive = true)
            }
            "h" -> {
                drawBox(gunMat, 0f, 0.14f, 0f, 0.04f, 0.04f, 0.35f, b2)
                drawBox(gunMat, 0f, 0.1f, 0.16f, 0.04f, 0.08f, 0.04f, b2)
                drawBox(gunMat, 0f, 0.1f, -0.16f, 0.04f, 0.08f, 0.04f, b2)
            }
            "i" -> {
                drawBox(gunMat, 0f, 0.09f, f + 0.1f, 0.02f, 0.05f, 0.02f, c2)
                drawBox(gunMat, 0f, 0.08f, -f + 0.05f, 0.04f, 0.04f, 0.02f, c2)
            }
        }
        if (spec.bipod) {
            drawBoxRot(gunMat, -0.07f, -0.12f, f + 0.25f, 0.02f, 0.25f, 0.02f, c2, 17f, 0f)
            drawBoxRot(gunMat, 0.07f, -0.12f, f + 0.25f, 0.02f, 0.25f, 0.02f, c2, 17f, 0f)
        }
        if (!hasPat && skin?.decorations?.contains("stripe") == true) {
            drawBox(gunMat, 0f, 0f, 0.15f, 0.14f, 0.16f, 0.1f, "#ffffff")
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
        uvOffsetX: Float = 0f
    ) {
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        Matrix.scaleM(local, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        val em = if (emissive) (customEmissive ?: colorHex) else "#000000"
        drawMesh(boxMesh, childMatrix, colorHex, emissiveHex = em, texId = texId, uvOffsetX = uvOffsetX)
    }

    private fun drawBoxRot(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        colorHex: String,
        rxDeg: Float,
        rzDeg: Float,
        emissive: Boolean = false
    ) {
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        if (rxDeg != 0f) Matrix.rotateM(local, 0, rxDeg, 1f, 0f, 0f)
        if (rzDeg != 0f) Matrix.rotateM(local, 0, rzDeg, 0f, 0f, 1f)
        Matrix.scaleM(local, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        drawMesh(boxMesh, childMatrix, colorHex, emissiveHex = if (emissive) colorHex else "#000000")
    }

    private fun drawConeRot(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        r: Float, h: Float,
        colorHex: String,
        rzDeg: Float
    ) {
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        Matrix.rotateM(local, 0, rzDeg, 0f, 0f, 1f)
        Matrix.scaleM(local, 0, r, h, r)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        drawMesh(mountainMesh, childMatrix, colorHex)
    }

    private fun drawCylX(
        parent: FloatArray,
        x: Float, y: Float, z: Float,
        diameter: Float, len: Float,
        colorHex: String,
        emissive: Boolean = false
    ) {
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        Matrix.rotateM(local, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(local, 0, diameter, len, diameter)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        drawMesh(cylMesh, childMatrix, colorHex, emissiveHex = if (emissive) colorHex else "#000000")
    }

    private val tmpTrans = FloatArray(16)
    private fun translationMatrix(x: Float, y: Float, z: Float): FloatArray {
        Matrix.setIdentityM(tmpTrans, 0)
        Matrix.translateM(tmpTrans, 0, x, y, z)
        return tmpTrans
    }

    private fun drawMesh(
        mesh: GlMesh,
        model: FloatArray,
        colorHex: String,
        alpha: Float = 1f,
        emissiveHex: String = "#000000",
        texId: Int = whiteTex,
        uvOffsetX: Float = 0f
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val col = GameCatalog.parseColorInt(colorHex)
        GLES20.glUniform4f(uColor, Color.red(col) / 255f, Color.green(col) / 255f, Color.blue(col) / 255f, alpha)

        val em = GameCatalog.parseColorInt(emissiveHex, Color.BLACK)
        GLES20.glUniform3f(uEmissive, Color.red(em) / 255f, Color.green(em) / 255f, Color.blue(em) / 255f)
        GLES20.glUniform2f(uUvOffset, uvOffsetX, 0f)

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
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec3 vWorldNormal;
            varying vec2 vTexCoord;
            varying float vDepth;
            void main() {
                vec4 clip = uMvpMatrix * vec4(aPosition, 1.0);
                gl_Position = clip;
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
            varying vec3 vWorldNormal;
            varying vec2 vTexCoord;
            varying float vDepth;
            void main() {
                vec4 tex = texture2D(uTexture, vTexCoord + uUvOffset);
                vec3 n = normalize(vWorldNormal);
                vec3 sunDir = normalize(vec3(0.45, 0.8, 0.35));
                float sun = max(dot(n, sunDir), 0.0) * 0.65;
                float hemi = mix(0.42, 0.78, n.y * 0.5 + 0.5);
                vec3 lit = (uColor.rgb * tex.rgb) * (hemi + sun) + uEmissive;
                float fogFactor = clamp((vDepth - uFogRange.x) / max(1.0, uFogRange.y - uFogRange.x), 0.0, 1.0);
                vec3 finalRgb = mix(lit, uSkyColor, fogFactor);
                gl_FragColor = vec4(finalRgb, uColor.a * tex.a);
            }
        """
    }
}

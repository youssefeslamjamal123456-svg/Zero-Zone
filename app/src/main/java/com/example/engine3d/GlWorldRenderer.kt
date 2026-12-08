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
    private var uTex = 0

    private var whiteTex = 0
    private var fabricTex = 0
    private var faceTex = 0
    private var buildingTex = 0
    private var parachuteTex = 0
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
    private lateinit var smoothCylMesh: GlMesh
    private lateinit var thighMesh: GlMesh
    private lateinit var shinMesh: GlMesh
    private lateinit var torsoMesh: GlMesh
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
        uTex = GLES20.glGetUniformLocation(program, "uTexture")

        whiteTex = TextureFactory.createWhiteTexture()
        fabricTex = TextureFactory.createFabricTexture()
        faceTex = TextureFactory.createFaceTexture()
        buildingTex = TextureFactory.createBuildingTexture()
        parachuteTex = TextureFactory.createParachuteTexture()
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
        treeTrunkMesh = MeshBuilder.cylinder(0.24f, 0.36f, 3.4f, 8, smoothSides = true)
        treeConeMesh = MeshBuilder.cone(1.8f, 4.4f, 8)
        mountainMesh = MeshBuilder.cone(1f, 1f, 7)
        rockMesh = MeshBuilder.rockPolyhedron(1f)
        cylMesh = MeshBuilder.cylinder(0.5f, 0.5f, 1f, 12, smoothSides = true)
        smoothCylMesh = MeshBuilder.cylinder(0.5f, 0.5f, 1f, 14, smoothSides = true)
        thighMesh = MeshBuilder.cylinder(0.105f, 0.08f, 0.44f, 12, smoothSides = true)
        shinMesh = MeshBuilder.cylinder(0.078f, 0.058f, 0.43f, 12, smoothSides = true)
        torsoMesh = MeshBuilder.cylinder(0.23f, 0.175f, 0.52f, 14, smoothSides = true)
        headMesh = MeshBuilder.sphere(0.145f, 12, 16, smoothNormals = true)
        helmetDomeMesh = MeshBuilder.sphere(0.172f, 8, 16, (Math.PI * 0.58).toFloat(), smoothNormals = true)
        foliageSphereMesh = MeshBuilder.sphere(1.45f, 7, 10, smoothNormals = true)
        shadowDiscMesh = MeshBuilder.disc(0.55f, 16)
        openCylMesh = MeshBuilder.cylinder(1f, 1f, 65f, 40, openEnded = true)
        sphereMesh = MeshBuilder.sphere(1f, 10, 14, smoothNormals = true)
        parachuteMesh = MeshBuilder.sphere(2.35f, 7, 16, (Math.PI / 2.0).toFloat(), smoothNormals = true)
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
                isLobby = true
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
                0 -> 175f
                1 -> 240f
                2 -> 310f
                else -> 390f
            }
            GLES20.glUniform2f(uFogRange, if (graphicsQuality >= 3) 85f else 65f, fogFar)
            GLES20.glUniform3f(uCameraPos, sim.camX, sim.camY, sim.camZ)
            applyColorGradeUniform()

            // Glowing Atmospheric Sun in Sky
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sim.camX + 125f, sim.camY + 210f, sim.camZ + 98f)
            Matrix.scaleM(modelMatrix, 0, 14f, 14f, 14f)
            drawMesh(sphereMesh, modelMatrix, "#fff6d6", emissiveHex = "#ffe39a")

            // 1. Ground plane
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, GameCatalog.MAP_SIZE * 0.5f, 0f, GameCatalog.MAP_SIZE * 0.5f)
            drawMesh(groundMesh, modelMatrix, "#ffffff", texId = mapTextures[cfg.mapIndex.coerceIn(0, 2)], specular = 0.04f)

            // 2. Grass blades
            val grassLimit = when (graphicsQuality) {
                0 -> 650
                1 -> 1500
                2 -> 2100
                else -> 2500
            }
            val maxGrassDist = when (graphicsQuality) {
                0 -> 65f
                1 -> 100f
                else -> 135f
            }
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

            // 4. Obstacles (multi-canopy trees, rocks, detailed tactical buildings)
            for (o in sim.obstacles) {
                if (abs(o.x - px) > fogFar && abs(o.z - pz) > fogFar) continue
                when (o.kind) {
                    0 -> {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, 1.7f, o.z)
                        drawMesh(treeTrunkMesh, modelMatrix, mapCfg.treeTrunkHex, texId = fabricTex)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, 4.4f, o.z)
                        drawMesh(foliageSphereMesh, modelMatrix, mapCfg.treeFoliageHex, texId = fabricTex)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x + 0.45f, 5.4f, o.z - 0.35f)
                        Matrix.scaleM(modelMatrix, 0, 0.72f, 0.75f, 0.72f)
                        drawMesh(foliageSphereMesh, modelMatrix, mapCfg.treeFoliageHex, texId = fabricTex)
                    }
                    1 -> {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.r * 0.55f, o.z)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(o.rotX.toDouble()).toFloat(), 1f, 0f, 0f)
                        Matrix.scaleM(modelMatrix, 0, o.r, o.r * 0.85f, o.r)
                        drawMesh(rockMesh, modelMatrix, o.colorHex, specular = 0.12f)
                    }
                    2 -> {
                        // Main concrete building with reflective compound windows
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.h * 0.5f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width, o.h, o.width)
                        drawMesh(boxMesh, modelMatrix, o.colorHex, texId = buildingTex, specular = 0.22f)

                        // Concrete roof parapet & rooftop AC / vent unit
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, o.h + 0.22f, o.z)
                        Matrix.scaleM(modelMatrix, 0, o.width + 0.55f, 0.44f, o.width + 0.55f)
                        drawMesh(boxMesh, modelMatrix, "#4a453e", specular = 0.12f)

                        if (graphicsQuality >= 2) {
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, o.x + o.width * 0.22f, o.h + 0.8f, o.z - o.width * 0.2f)
                            Matrix.scaleM(modelMatrix, 0, 1.4f, 0.85f, 1.1f)
                            drawMesh(boxMesh, modelMatrix, "#5d6469", specular = 0.35f)
                        }

                        // Dark armored doorway entrance
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, o.x, 1.15f, o.z + o.width * 0.5f + 0.03f)
                        Matrix.scaleM(modelMatrix, 0, 1.4f, 2.3f, 0.08f)
                        drawMesh(boxMesh, modelMatrix, "#1d1b18")
                    }
                }
            }

            // 5. Detailed PUBG Vehicles
            for (car in sim.cars) {
                if (abs(car.x - px) > fogFar && abs(car.z - pz) > fogFar) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, car.x, 0f, car.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                drawCar(modelMatrix, car.colorHex)
            }

            // 6. Supply Air Drop Crate
            sim.supplyDrop?.let { drop ->
                if (!drop.opened) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, drop.x, drop.y, drop.z)
                    drawSupplyDrop(modelMatrix, !drop.landed, timeSec)
                }
            }

            // 7. Loot Items
            for (l in sim.loot) {
                if (hypot(l.x - px, l.z - pz) > 120f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, l.x, 0f, l.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(l.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
                when {
                    l.kind >= 0 -> {
                        drawBox(modelMatrix, 0f, 0.14f, 0f, 0.18f, 0.18f, 0.95f, GameCatalog.WEAPONS[l.kind].colorHex, specular = 0.5f)
                    }
                    l.kind == -1 -> {
                        drawBox(modelMatrix, 0f, 0.22f, 0f, 0.65f, 0.4f, 0.45f, "#eeeeee")
                        drawBox(modelMatrix, 0f, 0.44f, 0f, 0.42f, 0.08f, 0.1f, "#dd2222")
                        drawBox(modelMatrix, 0f, 0.44f, 0f, 0.1f, 0.08f, 0.42f, "#dd2222")
                    }
                    l.kind == -3 -> {
                        drawSupplyDrop(modelMatrix, withParachute = false, timeSec = timeSec)
                    }
                    else -> {
                        drawBox(modelMatrix, 0f, 0.16f, 0f, 0.65f, 0.32f, 0.42f, "#3b5a2a")
                        drawBox(modelMatrix, 0f, 0.34f, 0f, 0.45f, 0.05f, 0.26f, "#e8c030")
                    }
                }
            }

            // 8. Drop Airplane
            if (sim.player.inPlane) {
                val planeSkin = GameCatalog.findSkin(cfg.planeSkinId)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.player.x, 120f, sim.player.z)
                Matrix.rotateM(modelMatrix, 0, 90f, 0f, 1f, 0f)
                drawPlane(modelMatrix, planeSkin?.colorA ?: "#cccccc", planeSkin?.colorB ?: "#bbbbbb")
            }

            // 9. Player & Bots
            val charSkin = GameCatalog.findSkin(cfg.charSkinId)
            val wepSkin = GameCatalog.findSkin(cfg.weaponSkinId)
            val spec = GameCatalog.gunVisualSpec(sim.player.weaponId)
            val isF1View = (sim.firstPerson || (sim.aiming && spec.scopeType == "s")) && sim.drivingCar == null
            val hidePlayerMesh = sim.drivingCar != null || isF1View || sim.player.inPlane || sim.player.dead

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
                    airborne = !sim.player.freefalling && sim.player.y > 0.18f,
                    crouching = sim.player.crouching,
                    prone = sim.player.prone,
                    aiming = sim.player.aiming,
                    kick = sim.player.kick,
                    muzzleFlash = sim.player.muzzleFlashTimer > 0f,
                    parachute = sim.player.freefalling && sim.player.parachuteOpen,
                    altitude = sim.player.y,
                    timeSec = timeSec,
                    isLobby = false
                )
            } else if (isF1View && !sim.player.inPlane && !sim.player.freefalling && !sim.player.dead && !(sim.aiming && spec.scopeType == "s")) {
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
                    airborne = false,
                    crouching = false,
                    prone = false,
                    aiming = false,
                    kick = b.kick,
                    muzzleFlash = b.muzzleFlashTimer > 0f,
                    parachute = b.freefalling,
                    altitude = b.y,
                    timeSec = timeSec,
                    isLobby = false
                )
            }

            for (rp in sim.remotePlayers) {
                if (!rp.alive) continue
                if (abs(rp.x - px) > fogFar && abs(rp.z - pz) > fogFar) continue
                val rSkin = GameCatalog.findSkin(rp.charSkinId)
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
                    airborne = rp.y > 0.25f && rp.y < 4f,
                    crouching = rp.crouching,
                    prone = rp.prone,
                    aiming = false,
                    kick = rp.kick,
                    muzzleFlash = rp.firing && rp.kick > 0.08f,
                    parachute = rp.y > 4f,
                    altitude = rp.y,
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

            // 11. Translucent Shadows, Explosions, Smoke, Loot rings & Electric Blue Zone
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)

            // Contact shadows under characters & vehicles
            if (!hidePlayerMesh && sim.player.y < 12f) {
                drawShadowDisc(sim.player.x, sim.player.z, sim.player.y, if (sim.player.prone) 1.5f else 0.95f)
            }
            for (b in sim.bots) {
                if (!b.dead && b.y < 12f && abs(b.x - px) < 90f && abs(b.z - pz) < 90f) {
                    drawShadowDisc(b.x, b.z, b.y, 0.9f)
                }
            }
            for (rp in sim.remotePlayers) {
                if (rp.alive && rp.y < 12f && abs(rp.x - px) < 90f && abs(rp.z - pz) < 90f) {
                    drawShadowDisc(rp.x, rp.z, rp.y, 0.95f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, rp.x, 0.05f, rp.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.3f, 1.3f, 1f)
                    drawMesh(ringMesh, modelMatrix, "#00f0ff", emissiveHex = "#0099aa", alpha = 0.78f)
                }
            }
            for (car in sim.cars) {
                if (abs(car.x - px) < 90f && abs(car.z - pz) < 90f) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, car.x, 0.03f, car.z)
                    Matrix.rotateM(modelMatrix, 0, Math.toDegrees(car.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 2.4f, 1f, 4.2f)
                    drawMesh(shadowDiscMesh, modelMatrix, "#000000", alpha = 0.42f)
                }
            }

            // Supply drop red smoke column
            sim.supplyDrop?.let { drop ->
                if (!drop.opened && drop.landed) {
                    val pulse = 0.85f + 0.2f * sin(timeSec * 4f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, drop.x, 8f, drop.z)
                    Matrix.scaleM(modelMatrix, 0, 0.7f * pulse, 16f, 0.7f * pulse)
                    drawMesh(smoothCylMesh, modelMatrix, "#ff3322", alpha = 0.35f, emissiveHex = "#bb2211")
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
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, ex.x, 0.08f, ex.z)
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

            for (l in sim.loot) {
                if (l.kind >= 0 && hypot(l.x - px, l.z - pz) < 55f) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, l.x, 0.05f, l.z)
                    Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                    drawMesh(ringMesh, modelMatrix, "#ffd24a", alpha = 0.55f, emissiveHex = "#664400")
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

    private fun drawShadowDisc(x: Float, z: Float, alt: Float, scale: Float) {
        val fade = (1f - alt / 12f).coerceIn(0f, 1f)
        if (fade <= 0.02f) return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0.025f, z)
        Matrix.scaleM(modelMatrix, 0, scale * (0.7f + 0.3f * fade), 1f, scale * (0.7f + 0.3f * fade))
        drawMesh(shadowDiscMesh, modelMatrix, "#000000", alpha = 0.38f * fade)
    }

    private fun drawCar(base: FloatArray, colorHex: String) {
        // Lower SUV chassis & fenders
        drawBox(base, 0f, 0.62f, 0f, 2.05f, 0.52f, 4.1f, colorHex, specular = 0.45f)
        // Hood & front bumper
        drawBox(base, 0f, 0.72f, 1.35f, 1.92f, 0.38f, 1.35f, colorHex, specular = 0.45f)
        drawBox(base, 0f, 0.48f, 2.08f, 1.98f, 0.2f, 0.16f, "#222426")
        drawBox(base, 0f, 0.68f, 2.04f, 1.1f, 0.24f, 0.08f, "#181a1c")
        // Headlights & Taillights
        drawBox(base, -0.72f, 0.7f, 2.06f, 0.3f, 0.16f, 0.06f, "#fff3cc", emissive = true)
        drawBox(base, 0.72f, 0.7f, 2.06f, 0.3f, 0.16f, 0.06f, "#fff3cc", emissive = true)
        drawBox(base, -0.75f, 0.68f, -2.06f, 0.32f, 0.18f, 0.06f, "#ff2222", emissive = true)
        drawBox(base, 0.75f, 0.68f, -2.06f, 0.32f, 0.18f, 0.06f, "#ff2222", emissive = true)
        // Cabin frame & tinted glass
        drawBox(base, 0f, 1.18f, -0.35f, 1.76f, 0.62f, 2.25f, "#7ab4d8", specular = 0.75f)
        drawBox(base, 0f, 1.52f, -0.35f, 1.82f, 0.09f, 2.32f, colorHex, specular = 0.4f)
        // Spare tire mounted on tailgate
        drawCylAxisX(base, 0f, 0.92f, -2.14f, 0.72f, 0.24f, "#191b1c")
        // 4 Cylindrical Wheels with rims
        val wheels = arrayOf(-1.02f to 1.35f, 1.02f to 1.35f, -1.02f to -1.35f, 1.02f to -1.35f)
        for ((wx, wz) in wheels) {
            drawWheel(base, wx, 0.36f, wz)
        }
    }

    private fun drawWheel(parent: FloatArray, x: Float, y: Float, z: Float) {
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        Matrix.rotateM(local, 0, 90f, 0f, 0f, 1f)
        Matrix.scaleM(local, 0, 0.72f, 0.28f, 0.72f)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        drawMesh(smoothCylMesh, childMatrix, "#181a1b", specular = 0.15f)

        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        Matrix.rotateM(local, 0, 90f, 0f, 0f, 1f)
        Matrix.scaleM(local, 0, 0.38f, 0.3f, 0.38f)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        drawMesh(smoothCylMesh, childMatrix, "#9aa0a6", specular = 0.7f)
    }

    private fun drawCylAxisX(parent: FloatArray, x: Float, y: Float, z: Float, diameter: Float, thickness: Float, colorHex: String) {
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        Matrix.rotateM(local, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(local, 0, diameter, thickness, diameter)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        drawMesh(smoothCylMesh, childMatrix, colorHex)
    }

    private fun drawSupplyDrop(base: FloatArray, withParachute: Boolean, timeSec: Float) {
        drawBox(base, 0f, 0.55f, 0f, 1.3f, 1.1f, 1.3f, "#c83228", texId = fabricTex)
        drawBox(base, 0f, 1.14f, 0f, 1.38f, 0.14f, 1.38f, "#2255aa")
        drawBox(base, 0f, 0.55f, 0.66f, 0.9f, 0.7f, 0.06f, "#2255aa")
        if (withParachute) {
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.multiplyMM(childMatrix, 0, base, 0, translationMatrix(0f, 4.4f, 0f), 0)
            Matrix.rotateM(childMatrix, 0, sin(timeSec * 2f) * 6f, 0f, 0f, 1f)
            drawMesh(parachuteMesh, childMatrix, "#ffffff", texId = parachuteTex)
        }
    }

    private fun drawPlane(base: FloatArray, colA: String, colB: String) {
        drawBox(base, 0f, 0f, 0f, 3f, 2f, 12f, colA, specular = 0.45f)
        drawBox(base, 0f, 0f, 0f, 14f, 0.3f, 3f, colB, specular = 0.45f)
        drawBox(base, 0f, 1.6f, -5f, 0.3f, 2.4f, 2.2f, colB, specular = 0.45f)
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

        // Realistic breathing + sprint walk sway + reload drop + kick recoil
        val stride = (moveSpeed / 6f).coerceIn(0f, 1f)
        val bobScale = if (aiming) 0.28f else 1.0f
        val swayX = (sin(timeSec * 8.5f) * 0.016f * stride + sin(timeSec * 1.8f) * 0.003f) * bobScale
        val swayY = (abs(cos(timeSec * 8.5f)) * -0.018f * stride + cos(timeSec * 2.2f) * 0.004f) * bobScale
        val reloadDrop = if (reloading) -0.14f - 0.03f * abs(sin(timeSec * 6f)) else 0f

        val xOff = (if (aiming) 0.0f else 0.24f) + swayX
        val yOff = (if (aiming) -0.14f else -0.22f) + swayY + reloadDrop
        val zOff = (if (aiming) 0.42f else 0.52f) - kick * 0.55f

        val vm = FloatArray(16)
        vm[0] = rx; vm[1] = 0f; vm[2] = rz; vm[3] = 0f
        vm[4] = ux; vm[5] = uy; vm[6] = uz; vm[7] = 0f
        vm[8] = fnx; vm[9] = fny; vm[10] = fnz; vm[11] = 0f
        vm[12] = sim.camX + rx * xOff + ux * yOff + fnx * zOff
        vm[13] = sim.camY + uy * yOff + fny * zOff
        vm[14] = sim.camZ + rz * xOff + uz * yOff + fnz * zOff
        vm[15] = 1f

        if (reloading) {
            Matrix.rotateM(vm, 0, -24f, 1f, 0f, 0f)
            Matrix.rotateM(vm, 0, 18f, 0f, 1f, 0f)
        } else if (kick > 0.005f) {
            Matrix.rotateM(vm, 0, -kick * 24f, 1f, 0f, 0f)
        }

        // Gloved right hand & forearm + left support hand
        drawBox(vm, 0.04f, -0.14f, -0.18f, 0.09f, 0.09f, 0.28f, "#282c26", texId = fabricTex)
        drawBox(vm, -0.11f, -0.11f, 0.14f, 0.085f, 0.085f, 0.26f, "#282c26", texId = fabricTex)
        drawDetailedGunAtLocal(vm, weaponId, weaponSkin, kick, timeSec, muzzleFlash)
    }

    /**
     * Multi-jointed realistic tactical human operator with smooth sphere head + 256px face UV texture,
     * Level-3 helmet, tactical vest & radio, counter-rotating spine/hip stride kinematics,
     * staggered knee flexion, peek lean, airborne jump pose, army crawl, and reload kinematics.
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
        isLobby: Boolean
    ) {
        val strideFactor = (moveSpeed / 5.5f).coerceIn(0f, 1f)
        val breath = sin(timeSec * 2.3f)
        val swing = if (!prone && !airborne) {
            Math.toDegrees(sin(walkPhase.toDouble()) * 0.72 * strideFactor).toFloat()
        } else 0f
        val leftKneeBend = when {
            airborne -> 44f
            crouching -> 72f + max(0f, -sin(walkPhase + 0.55f) * 18f * strideFactor)
            else -> max(0f, -sin(walkPhase + 0.55f) * 58f * strideFactor)
        }
        val rightKneeBend = when {
            airborne -> 30f
            crouching -> 72f + max(0f, sin(walkPhase + 0.55f) * 18f * strideFactor)
            else -> max(0f, sin(walkPhase + 0.55f) * 58f * strideFactor)
        }

        val pelvisMat = FloatArray(16)
        Matrix.setIdentityM(childMatrix, 0)
        when {
            prone -> {
                val crawlBob = abs(sin(walkPhase.toDouble())).toFloat() * 0.025f * strideFactor
                Matrix.translateM(childMatrix, 0, 0f, 0.22f + crawlBob, -0.05f)
                Matrix.rotateM(childMatrix, 0, 82f, 1f, 0f, 0f)
            }
            crouching -> {
                val crouchBob = abs(sin(walkPhase.toDouble())).toFloat() * 0.025f * strideFactor
                Matrix.translateM(childMatrix, 0, 0f, 0.61f + crouchBob, -0.04f)
            }
            else -> {
                val walkBob = abs(sin(walkPhase.toDouble())).toFloat() * 0.046f * strideFactor
                val idleShift = breath * 0.008f
                Matrix.translateM(childMatrix, 0, 0f, 0.90f + walkBob + idleShift, 0f)
            }
        }
        // Hip sway & yaw counter-rotation during human stride
        if (!prone && strideFactor > 0.05f) {
            Matrix.rotateM(childMatrix, 0, cos(walkPhase) * 6.5f * strideFactor, 0f, 1f, 0f)
            Matrix.rotateM(childMatrix, 0, sin(walkPhase) * 3.8f * strideFactor, 0f, 0f, 1f)
        }
        Matrix.multiplyMM(pelvisMat, 0, baseMatrix, 0, childMatrix, 0)

        // Pelvis, belt & tactical holster
        drawBox(pelvisMat, 0f, 0.02f, 0f, 0.36f, 0.16f, 0.24f, colorB, texId = fabricTex)
        drawBox(pelvisMat, 0f, 0.09f, 0f, 0.39f, 0.06f, 0.26f, "#1e201d")
        drawBox(pelvisMat, 0f, 0.09f, 0.135f, 0.08f, 0.07f, 0.02f, "#b89640", specular = 0.75f)
        drawBox(pelvisMat, 0.20f, -0.06f, 0.02f, 0.07f, 0.14f, 0.11f, "#232622")

        // Left & Right Articulated Legs
        val hipTilt = when {
            airborne -> -22f
            crouching -> -42f
            else -> 0f
        }
        val crawlLegL = if (prone) sin(walkPhase) * 18f * strideFactor else 0f
        val crawlLegR = if (prone) -sin(walkPhase) * 18f * strideFactor else 0f
        drawLeg(pelvisMat, sideX = -0.105f, swingDeg = swing + hipTilt + crawlLegL, kneeBendDeg = leftKneeBend, pantsHex = colorB)
        drawLeg(pelvisMat, sideX = 0.105f, swingDeg = -swing + hipTilt + crawlLegR, kneeBendDeg = rightKneeBend, pantsHex = colorB)

        // Upper Torso Anchor (counter-twist against hips + forward sprint lean + peek lean)
        val torsoMat = FloatArray(16)
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, 0.10f, 0f)
        when {
            prone -> Matrix.rotateM(childMatrix, 0, -28f, 1f, 0f, 0f)
            crouching -> Matrix.rotateM(childMatrix, 0, 17f, 1f, 0f, 0f)
            aiming -> Matrix.rotateM(childMatrix, 0, 6f, 1f, 0f, 0f)
            else -> Matrix.rotateM(childMatrix, 0, 11f * strideFactor + breath * 1.1f, 1f, 0f, 0f)
        }
        if (!prone && strideFactor > 0.05f) {
            Matrix.rotateM(childMatrix, 0, -cos(walkPhase) * 8.5f * strideFactor, 0f, 1f, 0f)
        }
        if (abs(leanAmount) > 0.01f && !prone) {
            Matrix.rotateM(childMatrix, 0, -leanAmount * 22f, 0f, 0f, 1f)
        }
        Matrix.multiplyMM(torsoMat, 0, pelvisMat, 0, childMatrix, 0)

        // Anatomical Shirt Chest (with subtle breathing expansion)
        val chestLocal = FloatArray(16)
        Matrix.setIdentityM(chestLocal, 0)
        Matrix.translateM(chestLocal, 0, 0f, 0.25f, 0f)
        Matrix.scaleM(chestLocal, 0, 1.18f + breath * 0.012f, 1f, 0.72f + breath * 0.015f)
        Matrix.multiplyMM(childMatrix, 0, torsoMat, 0, chestLocal, 0)
        drawMesh(torsoMesh, childMatrix, colorA, texId = fabricTex, specular = 0.10f)

        // PUBG Tactical Plate Carrier / Level-3 Vest + Chest Pouches + Shoulder Radio
        drawBox(torsoMat, 0f, 0.27f, 0.005f, 0.43f, 0.39f, 0.30f, "#292e25", texId = fabricTex, specular = 0.18f)
        drawBox(torsoMat, -0.11f, 0.22f, 0.165f, 0.08f, 0.15f, 0.05f, "#1e221b")
        drawBox(torsoMat, 0.0f, 0.22f, 0.165f, 0.08f, 0.15f, 0.05f, "#1e221b")
        drawBox(torsoMat, 0.11f, 0.22f, 0.165f, 0.08f, 0.15f, 0.05f, "#1e221b")
        // Tactical radio & antenna on left chest shoulder
        drawBox(torsoMat, -0.16f, 0.42f, 0.15f, 0.055f, 0.09f, 0.035f, "#1a1d1f")
        drawBox(torsoMat, -0.17f, 0.51f, 0.15f, 0.012f, 0.11f, 0.012f, "#111315")
        // Shoulder vest straps
        drawBox(torsoMat, -0.15f, 0.49f, 0f, 0.09f, 0.05f, 0.26f, "#22261e")
        drawBox(torsoMat, 0.15f, 0.49f, 0f, 0.09f, 0.05f, 0.26f, "#22261e")

        // Level-3 Backpack (unless cape or wings takes back slot)
        val hasBackOverride = decorations.contains("cape") || decorations.contains("wings")
        if (!hasBackOverride || decorations.contains("pack")) {
            val packW = if (decorations.contains("pack")) 0.38f else 0.34f
            val packCol = if (decorations.contains("pack")) colorB else "#3d4234"
            drawBox(torsoMat, 0f, 0.28f, -0.22f, packW, 0.44f, 0.19f, packCol, texId = fabricTex)
            drawBox(torsoMat, 0f, 0.51f, -0.22f, packW * 0.85f, 0.09f, 0.15f, "#2a2e24")
        }

        // Neck + Smooth Realistic Head (256px Face UV Texture!) + Subtle Head Look + Level-3 Helmet
        val headAnchor = FloatArray(16)
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, 0.54f, 0.01f)
        if (prone) Matrix.rotateM(childMatrix, 0, -48f, 1f, 0f, 0f)
        else if (crouching) Matrix.rotateM(childMatrix, 0, -14f, 1f, 0f, 0f)
        if (isLobby) {
            Matrix.rotateM(childMatrix, 0, sin(timeSec * 0.9f) * 9f, 0f, 1f, 0f)
            Matrix.rotateM(childMatrix, 0, cos(timeSec * 1.1f) * 3f, 1f, 0f, 0f)
        } else if (abs(leanAmount) > 0.01f) {
            Matrix.rotateM(childMatrix, 0, leanAmount * 8f, 0f, 0f, 1f)
        }
        Matrix.multiplyMM(headAnchor, 0, torsoMat, 0, childMatrix, 0)

        // Neck cylinder
        val neckLocal = FloatArray(16)
        Matrix.setIdentityM(neckLocal, 0)
        Matrix.translateM(neckLocal, 0, 0f, 0.03f, 0f)
        Matrix.scaleM(neckLocal, 0, 0.115f, 0.11f, 0.115f)
        Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, neckLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, "#cfa07c")

        // Smooth human head with 256px realistic face texture
        val skullLocal = FloatArray(16)
        Matrix.setIdentityM(skullLocal, 0)
        Matrix.translateM(skullLocal, 0, 0f, 0.19f, 0.01f)
        Matrix.scaleM(skullLocal, 0, 0.92f, 1.08f, 0.98f)
        Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, skullLocal, 0)
        drawMesh(headMesh, childMatrix, "#ffffff", texId = faceTex, specular = 0.20f)

        // Left & Right Ears
        drawBox(headAnchor, -0.138f, 0.185f, 0f, 0.032f, 0.075f, 0.055f, "#cfa07c")
        drawBox(headAnchor, 0.138f, 0.185f, 0f, 0.032f, 0.075f, 0.055f, "#cfa07c")

        // Level-3 Tactical Helmet (unless wearing crown/hat/horns override)
        val hasHeadOverride = decorations.contains("hat") || decorations.contains("crown")
        if (!hasHeadOverride) {
            val helmetLocal = FloatArray(16)
            Matrix.setIdentityM(helmetLocal, 0)
            Matrix.translateM(helmetLocal, 0, 0f, 0.21f, -0.005f)
            Matrix.scaleM(helmetLocal, 0, 0.98f, 0.96f, 1.05f)
            Matrix.multiplyMM(childMatrix, 0, headAnchor, 0, helmetLocal, 0)
            drawMesh(helmetDomeMesh, childMatrix, colorB, texId = fabricTex, specular = 0.48f)

            drawBox(headAnchor, -0.155f, 0.19f, -0.02f, 0.035f, 0.11f, 0.15f, "#232824", specular = 0.38f)
            drawBox(headAnchor, 0.155f, 0.19f, -0.02f, 0.035f, 0.11f, 0.15f, "#232824", specular = 0.38f)
            if (!decorations.contains("visor")) {
                drawBox(headAnchor, 0f, 0.255f, 0.145f, 0.23f, 0.055f, 0.05f, "#181c1e", specular = 0.70f)
            }
        }

        // Articulated Arms + Weapon (with idle breathing sway, ADS shoulder lift, reload drop & kick)
        val swayY = if (strideFactor > 0.1f) sin(walkPhase * 2f) * 0.015f * strideFactor else breath * 0.008f
        val swayX = if (strideFactor > 0.1f) cos(walkPhase) * 0.018f * strideFactor else 0f
        val gunZ = (if (aiming) 0.33f else 0.28f) - kick
        val gunY = (if (aiming) 0.40f else 0.34f) + swayY
        val gunX = (if (aiming) 0.13f else 0.22f) + swayX

        if (parachute && altitude > 2f) {
            drawArm(torsoMat, sideX = -0.27f, upperRxDeg = -148f, upperRzDeg = -16f, elbowRxDeg = -20f, sleeveHex = colorA)
            drawArm(torsoMat, sideX = 0.27f, upperRxDeg = -148f, upperRzDeg = 16f, elbowRxDeg = -20f, sleeveHex = colorA)

            val paraMat = FloatArray(16)
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, 0f, 3.25f, -0.1f)
            Matrix.multiplyMM(paraMat, 0, torsoMat, 0, childMatrix, 0)
            drawMesh(parachuteMesh, paraMat, "#ffffff", texId = parachuteTex)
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

            val gunRoot = FloatArray(16)
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, gunX, gunY, gunZ)
            if (reloading) Matrix.rotateM(childMatrix, 0, 22f, 0f, 1f, 0f)
            if (kick > 0.01f) Matrix.rotateM(childMatrix, 0, -kick * 28f, 1f, 0f, 0f)
            Matrix.multiplyMM(gunRoot, 0, torsoMat, 0, childMatrix, 0)
            drawDetailedGunAtLocal(gunRoot, weaponId, weaponSkin, kick, timeSec, muzzleFlash)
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
        val hipMat = FloatArray(16)
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, sideX, -0.04f, 0f)
        Matrix.rotateM(childMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(hipMat, 0, pelvisMat, 0, childMatrix, 0)

        // Tapered thigh
        val thighLocal = FloatArray(16)
        Matrix.setIdentityM(thighLocal, 0)
        Matrix.translateM(thighLocal, 0, 0f, -0.22f, 0f)
        Matrix.multiplyMM(childMatrix, 0, hipMat, 0, thighLocal, 0)
        drawMesh(thighMesh, childMatrix, pantsHex, texId = fabricTex)

        // Knee Joint + Tactical Knee Pad
        val kneeMat = FloatArray(16)
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, -0.44f, 0f)
        Matrix.rotateM(childMatrix, 0, kneeBendDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(kneeMat, 0, hipMat, 0, childMatrix, 0)

        drawBox(kneeMat, 0f, 0.0f, 0.07f, 0.13f, 0.12f, 0.05f, "#1c201b")

        // Tapered shin/calf
        val shinLocal = FloatArray(16)
        Matrix.setIdentityM(shinLocal, 0)
        Matrix.translateM(shinLocal, 0, 0f, -0.21f, 0f)
        Matrix.multiplyMM(childMatrix, 0, kneeMat, 0, shinLocal, 0)
        drawMesh(shinMesh, childMatrix, pantsHex, texId = fabricTex)

        // Combat Boot (upper + toe box + sole)
        drawBox(kneeMat, 0f, -0.37f, 0f, 0.125f, 0.14f, 0.135f, "#1f1d1a")
        drawBox(kneeMat, 0f, -0.43f, 0.055f, 0.132f, 0.085f, 0.24f, "#1a1816", specular = 0.25f)
        drawBox(kneeMat, 0f, -0.47f, 0.055f, 0.14f, 0.03f, 0.25f, "#0d0d0c")
    }

    private fun drawArm(
        torsoMat: FloatArray,
        sideX: Float,
        upperRxDeg: Float,
        upperRzDeg: Float,
        elbowRxDeg: Float,
        sleeveHex: String
    ) {
        val shMat = FloatArray(16)
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, sideX, 0.42f, 0f)
        Matrix.rotateM(childMatrix, 0, upperRxDeg, 1f, 0f, 0f)
        Matrix.rotateM(childMatrix, 0, upperRzDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(shMat, 0, torsoMat, 0, childMatrix, 0)

        // Shoulder deltoid joint
        val shLocal = FloatArray(16)
        Matrix.setIdentityM(shLocal, 0)
        Matrix.scaleM(shLocal, 0, 0.082f, 0.082f, 0.082f)
        Matrix.multiplyMM(childMatrix, 0, shMat, 0, shLocal, 0)
        drawMesh(sphereMesh, childMatrix, sleeveHex, texId = fabricTex)

        // Upper arm cylinder
        val upLocal = FloatArray(16)
        Matrix.setIdentityM(upLocal, 0)
        Matrix.translateM(upLocal, 0, 0f, -0.15f, 0f)
        Matrix.scaleM(upLocal, 0, 0.125f, 0.30f, 0.125f)
        Matrix.multiplyMM(childMatrix, 0, shMat, 0, upLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, sleeveHex, texId = fabricTex)

        // Elbow Joint + Forearm + Tactical Glove
        val elMat = FloatArray(16)
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, 0f, -0.30f, 0f)
        Matrix.rotateM(childMatrix, 0, elbowRxDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(elMat, 0, shMat, 0, childMatrix, 0)

        val faLocal = FloatArray(16)
        Matrix.setIdentityM(faLocal, 0)
        Matrix.translateM(faLocal, 0, 0f, -0.13f, 0f)
        Matrix.scaleM(faLocal, 0, 0.105f, 0.26f, 0.105f)
        Matrix.multiplyMM(childMatrix, 0, elMat, 0, faLocal, 0)
        drawMesh(smoothCylMesh, childMatrix, "#cfa07c")

        // Tactical Glove
        drawBox(elMat, 0f, -0.28f, 0.01f, 0.095f, 0.11f, 0.095f, "#1e201d")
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
        val texId = if (hasPat) (skinTextures[skin?.id] ?: whiteTex) else whiteTex
        val bodyCol = if (hasPat) "#ffffff" else (skin?.colorA ?: GameCatalog.WEAPONS[weaponId].colorHex)
        val emissiveCol = when {
            hasPat && glow -> skin?.colorC ?: "#ffffff"
            !hasPat && glow -> skin?.colorA ?: "#000000"
            else -> "#000000"
        }

        drawBox(gunMat, 0f, 0f, 0f, 0.09f, 0.13f, L, bodyCol, emissive = glow, customEmissive = emissiveCol, texId = texId, uvOffsetX = if (hasPat) timeSec * 0.15f else 0f, specular = 0.65f)

        val b2 = if (hasPat) (skin?.colorB ?: "#222222") else "#26282a"
        val c2 = if (hasPat) (skin?.colorC ?: "#ffffff") else "#464a4e"
        val wd = if (spec.wood && !hasPat) "#6b4a2a" else b2

        if (spec.stockType == "f") drawBoxRot(gunMat, 0f, -0.03f, -f - 0.16f, 0.09f, 0.15f, 0.32f, wd, 5.7f, 0f)
        else if (spec.stockType == "s") {
            drawCylX(gunMat, 0f, 0.01f, -f - 0.15f, 0.05f, 0.3f, c2)
            drawBox(gunMat, 0f, -0.02f, -f - 0.3f, 0.08f, 0.1f, 0.12f, b2)
        } else if (spec.stockType == "b") {
            drawBox(gunMat, 0f, -0.01f, -f - 0.1f, 0.09f, 0.14f, 0.2f, b2)
        }
        drawBoxRot(gunMat, 0f, -0.14f, -f * 0.4f, 0.065f, 0.19f, 0.085f, b2, 14.3f, 0f)
        if (spec.handguardLen > 0f) {
            drawBox(gunMat, 0f, 0f, f + spec.handguardLen * 0.5f, 0.085f, 0.095f, spec.handguardLen, wd)
        }

        val bz = f + spec.handguardLen + spec.barrelLen * 0.5f
        val muzzleZ = f + spec.handguardLen + spec.barrelLen
        if (spec.doubleBarrel) {
            drawBox(gunMat, -0.03f, 0.02f, bz, 0.04f, 0.04f, spec.barrelLen, c2, specular = 0.7f)
            drawBox(gunMat, 0.03f, 0.02f, bz, 0.04f, 0.04f, spec.barrelLen, c2, specular = 0.7f)
        } else if (spec.suppressed) {
            drawCylX(gunMat, 0f, 0f, bz, 0.085f, spec.barrelLen + 0.2f, "#202224")
        } else if (spec.barrelLen > 0f) {
            val d = if (spec.thickBarrel) 0.075f else 0.042f
            drawCylX(gunMat, 0f, 0f, bz, d, spec.barrelLen, c2)
        }
        if (spec.revolver) drawCylX(gunMat, 0f, 0.02f, 0f, 0.13f, 0.09f, b2)

        // Dynamic Multi-Plane Star Muzzle Flash Burst when firing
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
            "s" -> drawBox(gunMat, 0f, -0.18f, mz + 0.04f, 0.065f, 0.23f, 0.075f, b2)
            "c" -> drawBoxRot(gunMat, 0f, -0.19f, mz + 0.08f, 0.065f, 0.25f, 0.075f, b2, 20f, 0f)
            "x" -> drawBox(gunMat, 0f, -0.16f, mz, 0.15f, 0.19f, 0.15f, b2)
            "d" -> drawCylX(gunMat, 0f, -0.16f, mz, 0.23f, 0.065f, b2)
            "h" -> drawCylX(gunMat, 0f, -0.1f, f + 0.15f, 0.085f, 0.38f, b2)
            "p" -> drawCylX(gunMat, 0f, 0.11f, 0f, 0.28f, 0.06f, b2)
        }

        when (spec.scopeType) {
            "r" -> {
                drawBox(gunMat, 0f, 0.095f, 0f, 0.05f, 0.06f, 0.1f, "#111111")
                drawBox(gunMat, 0f, 0.115f, 0.06f, 0.026f, 0.026f, 0.02f, "#33ff66", emissive = true)
            }
            "s" -> {
                drawCylX(gunMat, 0f, 0.115f, 0f, 0.068f, 0.32f, "#181a1c")
                drawCylX(gunMat, 0f, 0.115f, 0.17f, 0.085f, 0.045f, "#33aaff", emissive = true)
            }
            "h" -> {
                drawBox(gunMat, 0f, 0.135f, 0f, 0.04f, 0.04f, 0.34f, b2)
                drawBox(gunMat, 0f, 0.095f, 0.15f, 0.04f, 0.075f, 0.04f, b2)
                drawBox(gunMat, 0f, 0.095f, -0.15f, 0.04f, 0.075f, 0.04f, b2)
            }
            "i" -> {
                drawBox(gunMat, 0f, 0.085f, f + 0.1f, 0.02f, 0.045f, 0.02f, c2)
                drawBox(gunMat, 0f, 0.075f, -f + 0.05f, 0.04f, 0.04f, 0.02f, c2)
            }
        }
        if (spec.bipod) {
            drawBoxRot(gunMat, -0.07f, -0.12f, f + 0.25f, 0.02f, 0.24f, 0.02f, c2, 17f, 0f)
            drawBoxRot(gunMat, 0.07f, -0.12f, f + 0.25f, 0.02f, 0.24f, 0.02f, c2, 17f, 0f)
        }
        if (!hasPat && skin?.decorations?.contains("stripe") == true) {
            drawBox(gunMat, 0f, 0f, 0.15f, 0.13f, 0.15f, 0.09f, "#ffffff")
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
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        Matrix.scaleM(local, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        val em = if (emissive) (customEmissive ?: colorHex) else "#000000"
        drawMesh(boxMesh, childMatrix, colorHex, emissiveHex = em, texId = texId, uvOffsetX = uvOffsetX, specular = specular)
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
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        if (rxDeg != 0f) Matrix.rotateM(local, 0, rxDeg, 1f, 0f, 0f)
        if (rzDeg != 0f) Matrix.rotateM(local, 0, rzDeg, 0f, 0f, 1f)
        Matrix.scaleM(local, 0, w, h, d)
        Matrix.multiplyMM(childMatrix, 0, parent, 0, local, 0)
        drawMesh(boxMesh, childMatrix, colorHex, emissiveHex = if (emissive) colorHex else "#000000", texId = texId)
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
        drawMesh(cylMesh, childMatrix, colorHex, emissiveHex = if (emissive) colorHex else "#000000", specular = 0.6f)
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
        uvOffsetX: Float = 0f,
        specular: Float = 0.15f
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val col = GameCatalog.parseColorInt(colorHex)
        GLES20.glUniform4f(uColor, Color.red(col) / 255f, Color.green(col) / 255f, Color.blue(col) / 255f, alpha)

        val em = GameCatalog.parseColorInt(emissiveHex, Color.BLACK)
        GLES20.glUniform3f(uEmissive, Color.red(em) / 255f, Color.green(em) / 255f, Color.blue(em) / 255f)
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
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec3 vWorldNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            varying float vDepth;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vec4 clip = uMvpMatrix * vec4(aPosition, 1.0);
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
                vec3 n = normalize(vWorldNormal);
                vec3 sunDir = normalize(vec3(0.45, 0.82, 0.36));
                vec3 viewDir = normalize(uCameraPos - vWorldPos);
                vec3 halfVec = normalize(sunDir + viewDir);
                float ndotl = max(dot(n, sunDir), 0.0);
                float sun = ndotl * 0.74;
                float spec = pow(max(dot(n, halfVec), 0.0), 28.0) * (uSpecular + 0.06);
                float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0) * 0.18;
                vec3 hemi = mix(vec3(0.36, 0.38, 0.42), vec3(0.86, 0.84, 0.78), n.y * 0.5 + 0.5);
                vec3 baseCol = uColor.rgb * tex.rgb;
                vec3 sunWarm = vec3(1.0, 0.94, 0.84) * sun;
                vec3 lit = baseCol * (hemi + sunWarm) + vec3(spec) * vec3(1.0, 0.96, 0.88) + baseCol * rim + uEmissive;

                // Filmic saturation & contrast color grading (PUBG / CODM visual styles)
                float luma = dot(lit, vec3(0.299, 0.587, 0.114));
                vec3 graded = mix(vec3(luma), lit, uGrade.x);
                graded = (graded - 0.5) * uGrade.y + 0.5;
                graded = graded / (graded + vec3(0.22)) * 1.18;
                graded = clamp(graded + vec3(0.02, 0.01, -0.01) * uGrade.z, 0.0, 1.0);

                float fogFactor = clamp((vDepth - uFogRange.x) / max(1.0, uFogRange.y - uFogRange.x), 0.0, 1.0);
                vec3 finalRgb = mix(graded, uSkyColor, fogFactor);
                gl_FragColor = vec4(finalRgb, uColor.a * tex.a);
            }
        """
    }
}

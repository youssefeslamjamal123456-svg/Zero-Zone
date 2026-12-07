package com.example.engine3d

import com.example.data.GameSettings
import com.example.game.GameCatalog
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

data class MatchConfig(
    val mapIndex: Int,
    val difficulty: Int,
    val startWeaponId: Int,
    val perkIndex: Int,
    val charSkinId: String,
    val weaponSkinId: String,
    val planeSkinId: String,
    val grenadeSkinId: String,
    val upgrades: Map<String, Int>,
    val settings: GameSettings
)

data class Obstacle(
    val x: Float,
    val z: Float,
    val r: Float,
    val h: Float,
    val kind: Int, // 0=tree, 1=rock, 2=building
    val colorHex: String,
    val rotY: Float = 0f,
    val rotX: Float = 0f,
    val width: Float = 0f
)

data class MountainProp(val x: Float, val z: Float, val r: Float, val h: Float)
data class GrassProp(val x: Float, val z: Float, val scale: Float, val rx: Float, val ry: Float, val rz: Float)

data class CarEntity(
    var x: Float,
    var z: Float,
    var yaw: Float = 0f,
    val colorHex: String
)

data class LootItem(
    val id: Int,
    val x: Float,
    val z: Float,
    val kind: Int, // -1=medkit, -2=ammo, >=0=weaponId
    val rotY: Float
)

data class BulletEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    val vx: Float,
    val vz: Float,
    val yaw: Float,
    var life: Float,
    val damage: Float,
    val ownerIsPlayer: Boolean,
    val ownerBotIndex: Int
)

data class GrenadeEntity(
    var x: Float,
    var z: Float,
    var vx: Float,
    var vz: Float,
    var timer: Float,
    val colorHex: String
)

data class Combatant(
    var x: Float,
    var y: Float,
    var z: Float,
    var vy: Float = 0f,
    var yaw: Float = 0f,
    var hp: Float = 100f,
    var weaponId: Int = 0,
    var secondaryWeaponId: Int = -1,
    var cooldown: Float = 0f,
    var dead: Boolean = false,
    var inPlane: Boolean = false,
    var freefalling: Boolean = false,
    var parachuteOpen: Boolean = false,
    var crouching: Boolean = false,
    var ammo: Int = 90,
    var grenadeCooldown: Float = 0f,
    var walkPhase: Float = 0f,
    var prevX: Float = x,
    var prevZ: Float = z,
    var kick: Float = 0f,
    var targetX: Float = x,
    var targetZ: Float = z,
    var retargetTimer: Float = 0f,
    val colorA: String,
    val colorB: String
)

data class ZoneState(
    var x: Float = 150f,
    var z: Float = 150f,
    var r: Float = 200f,
    var targetR: Float = 200f,
    var targetX: Float = 150f,
    var targetZ: Float = 150f,
    var timer: Float = 20f,
    var phase: Int = 0
)

data class MinimapCar(val x: Float, val z: Float)

data class MinimapSnapshot(
    val mapIndex: Int,
    val playerX: Float,
    val playerZ: Float,
    val playerYaw: Float,
    val zoneX: Float,
    val zoneZ: Float,
    val zoneR: Float,
    val targetZoneX: Float,
    val targetZoneZ: Float,
    val targetZoneR: Float,
    val cars: List<MinimapCar>
)

data class NearbyLootUi(val id: Int, val kind: Int, val label: String)

data class HudSnapshot(
    val aliveCount: Int = 30,
    val kills: Int = 0,
    val zoneTimerSec: Int = 20,
    val hp: Float = 100f,
    val ammo: Int = 90,
    val primaryWeaponName: String = "",
    val secondaryWeaponName: String? = null,
    val statusHint: String = "",
    val inPlane: Boolean = false,
    val freefalling: Boolean = false,
    val parachuteOpen: Boolean = false,
    val nearCar: Boolean = false,
    val inCar: Boolean = false,
    val firstPerson: Boolean = false,
    val autoRun: Boolean = false,
    val crouching: Boolean = false,
    val targetLocked: Boolean = false,
    val damageFlash: Float = 0f,
    val grenadeCooldown: Float = 0f,
    val fps: Int = 60,
    val nearbyLoot: List<NearbyLootUi> = emptyList(),
    val minimap: MinimapSnapshot? = null,
    val matchEnded: Boolean = false,
    val matchWon: Boolean = false,
    val finalRank: Int = 1,
    val finalKills: Int = 0,
    val finalWeaponUsed: String = ""
)

class BattleSimulation {
    private val mapSize = GameCatalog.MAP_SIZE
    private val rng = Random(System.currentTimeMillis())

    @Volatile var active = false
    @Volatile var paused = false
    @Volatile var config: MatchConfig = MatchConfig(
        mapIndex = 0, difficulty = 1, startWeaponId = 0, perkIndex = 0,
        charSkinId = "c0", weaponSkinId = "w0", planeSkinId = "a0", grenadeSkinId = "",
        upgrades = emptyMap(), settings = GameSettings()
    )

    // World collections guarded by lock
    val lock = Any()
    var obstacles = ArrayList<Obstacle>()
    var mountains = ArrayList<MountainProp>()
    var grass = ArrayList<GrassProp>()
    var cars = ArrayList<CarEntity>()
    var loot = ArrayList<LootItem>()
    var bots = ArrayList<Combatant>()
    var bullets = ArrayList<BulletEntity>()
    var grenades = ArrayList<GrenadeEntity>()
    var zone = ZoneState()
    var player = Combatant(150f, 120f, 150f, colorA = "#3b6ea5", colorB = "#2a4a70")
    var drivingCar: CarEntity? = null

    // Camera & input state
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f
    @Volatile var firing = false
    @Volatile var autoRun = false
    @Volatile var crouchToggled = false
    @Volatile var firstPerson = false
    @Volatile var leanInput = 0f
    var pitch = 0.15f
    private var lookDeltaX = 0f
    private var lookDeltaY = 0f
    var camFov = 70f
    var camX = 0f; var camY = 3f; var camZ = 0f
    var lookAtX = 0f; var lookAtY = 1.6f; var lookAtZ = 10f
    var camRoll = 0f

    private var lootSeqId = 0
    private var kills = 0
    private var damageFlash = 0f
    private var matchEnded = false
    private var matchWon = false
    private var finalRank = 1
    private var targetLocked = false
    private var currentFps = 60

    fun addLookDelta(dx: Float, dy: Float) {
        synchronized(lock) {
            lookDeltaX += dx
            lookDeltaY += dy
        }
    }

    fun updateFps(fps: Int) {
        currentFps = fps
    }

    fun startMatch(cfg: MatchConfig) {
        synchronized(lock) {
            config = cfg
            val map = GameCatalog.MAPS[cfg.mapIndex.coerceIn(0, 2)]
            val df = cfg.difficulty.coerceIn(0, 2)

            obstacles = ArrayList(260)
            mountains = ArrayList(30)
            grass = ArrayList(2500)
            cars = ArrayList(12)
            loot = ArrayList(290)
            bots = ArrayList(40)
            bullets = ArrayList(64)
            grenades = ArrayList(8)
            lootSeqId = 0
            kills = 0
            damageFlash = 0f
            matchEnded = false
            matchWon = false
            finalRank = 1
            drivingCar = null
            autoRun = false
            crouchToggled = false
            firstPerson = false
            leanInput = 0f
            firing = false
            moveX = 0f
            moveY = 0f
            pitch = 0.15f
            lookDeltaX = 0f
            lookDeltaY = 0f
            camFov = 70f

            for (i in 0 until 2500) {
                grass.add(
                    GrassProp(
                        x = r(0f, mapSize),
                        z = r(0f, mapSize),
                        scale = r(0.6f, 1.6f),
                        rx = r(-0.2f, 0.2f),
                        ry = r(0f, 6.28f),
                        rz = r(-0.2f, 0.2f)
                    )
                )
            }

            for (i in 0 until 30) {
                val a = i / 30f * 6.28318f
                val d = mapSize * 0.78f + r(0f, 40f)
                val h = r(40f, 95f)
                mountains.add(
                    MountainProp(
                        x = mapSize * 0.5f + cos(a) * d,
                        z = mapSize * 0.5f + sin(a) * d,
                        r = r(30f, 55f),
                        h = h
                    )
                )
            }

            val treeProb = floatArrayOf(0.7f, 0.4f, 0.5f)[cfg.mapIndex.coerceIn(0, 2)]
            for (i in 0 until 200) {
                val x = r(5f, mapSize - 5f)
                val z = r(5f, mapSize - 5f)
                if (rng.nextFloat() < treeProb) {
                    obstacles.add(Obstacle(x, z, 1.2f, 6f, 0, map.treeFoliageHex))
                } else {
                    val rad = r(1.2f, 2.6f)
                    obstacles.add(Obstacle(x, z, rad, rad * 1.6f, 1, map.rockHex, rotY = r(0f, 3f), rotX = r(0f, 3f)))
                }
            }

            val bColors = arrayOf("#a89f91", "#8d8d8d", "#b0795a", "#7d8a99")
            for (place in GameCatalog.MAP_PLACES) {
                for (i in 0 until 7) {
                    val x = place.x + r(-22f, 22f)
                    val z = place.z + r(-22f, 22f)
                    val w = r(5f, 9f)
                    val h = r(4f, 7f)
                    obstacles.add(Obstacle(x, z, w * 0.6f, h, 2, bColors[i % 4], width = w))
                }
            }

            val charSkin = GameCatalog.findSkin(cfg.charSkinId)
            player = Combatant(
                x = 5f,
                y = 120f,
                z = mapSize * 0.5f + r(-60f, 60f),
                yaw = 0f,
                hp = 100f,
                weaponId = cfg.startWeaponId,
                secondaryWeaponId = if (cfg.startWeaponId == 0) -1 else 0,
                inPlane = true,
                ammo = 90,
                colorA = charSkin?.colorA ?: "#3b6ea5",
                colorB = charSkin?.colorB ?: "#2a4a70"
            )

            val enemyColors = arrayOf("#aa3333", "#8a3a2a", "#a65a2a", "#6b2a2a", "#555555", "#7a3a5a")
            val botCount = GameCatalog.DIFFICULTY_BOT_COUNTS[df]
            val pistolProb = floatArrayOf(0.7f, 0.55f, 0.3f)[df]
            for (i in 0 until botCount) {
                val w = if (rng.nextFloat() < pistolProb) 0 else 1 + rng.nextInt(48)
                val bx = r(5f, mapSize - 5f)
                val bz = r(5f, mapSize - 5f)
                bots.add(
                    Combatant(
                        x = bx,
                        y = r(50f, 115f),
                        z = bz,
                        weaponId = w,
                        freefalling = true,
                        parachuteOpen = true,
                        targetX = bx,
                        targetZ = bz,
                        colorA = enemyColors[i % 6],
                        colorB = "#333333"
                    )
                )
            }

            for (i in 0 until 150) {
                addLootLocked(r(5f, mapSize - 5f), r(5f, mapSize - 5f), if (rng.nextFloat() < 0.3f) -1 else 1 + rng.nextInt(48))
            }
            for (place in GameCatalog.MAP_PLACES) {
                for (i in 0 until 10) {
                    addLootLocked(place.x + r(-25f, 25f), place.z + r(-25f, 25f), if (rng.nextFloat() < 0.3f) -1 else 1 + rng.nextInt(48))
                }
            }
            for (i in 0 until 50) {
                addLootLocked(r(5f, mapSize - 5f), r(5f, mapSize - 5f), -2)
            }

            val carColors = arrayOf("#cc2222", "#2288cc", "#22aa44", "#eeaa22", "#eeeeee", "#222222")
            for (i in 0 until 12) {
                cars.add(CarEntity(r(10f, mapSize - 10f), r(10f, mapSize - 10f), r(0f, 6.28f), carColors[i % 6]))
            }

            zone = ZoneState(mapSize * 0.5f, mapSize * 0.5f, 200f, 200f, mapSize * 0.5f, mapSize * 0.5f, 20f, 0)
            paused = false
            active = true
        }
    }

    private fun addLootLocked(x: Float, z: Float, kind: Int) {
        loot.add(LootItem(++lootSeqId, x.coerceIn(2f, mapSize - 2f), z.coerceIn(2f, mapSize - 2f), kind, r(0f, 6.28f)))
    }

    fun jumpOrParachute() {
        synchronized(lock) {
            if (!active || paused || player.dead) return
            if (player.inPlane) {
                dropFromPlaneLocked()
                return
            }
            if (player.freefalling) {
                player.parachuteOpen = !player.parachuteOpen
                return
            }
            if (drivingCar == null && player.y < 0.05f) {
                player.vy = 8.5f
            }
        }
    }

    fun toggleCrouch() {
        synchronized(lock) { crouchToggled = !crouchToggled }
    }

    fun toggleFirstPerson() {
        synchronized(lock) { firstPerson = !firstPerson }
    }

    fun toggleAutoRun() {
        synchronized(lock) { autoRun = !autoRun }
    }

    fun swapWeapon() {
        synchronized(lock) {
            if (!active || paused || player.dead || drivingCar != null || player.secondaryWeaponId < 0) return
            val tmp = player.weaponId
            player.weaponId = player.secondaryWeaponId
            player.secondaryWeaponId = tmp
            player.cooldown = 0.3f
        }
    }

    fun toggleCar() {
        synchronized(lock) {
            if (!active || paused || player.dead) return
            if (drivingCar != null) {
                drivingCar = null
            } else {
                val near = cars.firstOrNull { hypot(it.x - player.x, it.z - player.z) < 4f }
                if (near != null) drivingCar = near
            }
        }
    }

    fun throwGrenade() {
        synchronized(lock) {
            if (!active || paused || player.dead || player.grenadeCooldown > 0f || player.inPlane || player.freefalling) return
            player.grenadeCooldown = 8f
            val fx = sin(player.yaw)
            val fz = cos(player.yaw)
            val gSkin = GameCatalog.findSkin(config.grenadeSkinId)
            grenades.add(
                GrenadeEntity(
                    x = player.x,
                    z = player.z,
                    vx = fx * 16f,
                    vz = fz * 16f,
                    timer = 1.4f,
                    colorHex = gSkin?.colorA ?: "#333333"
                )
            )
        }
    }

    fun pickLoot(id: Int) {
        synchronized(lock) {
            if (!active || paused || player.dead) return
            val idx = loot.indexOfFirst { it.id == id }
            if (idx < 0) return
            val item = loot[idx]
            if (hypot(item.x - player.x, item.z - player.z) > 7f) return
            when {
                item.kind == -1 -> {
                    if (player.hp >= 100f) return
                    player.hp = min(100f, player.hp + 35f)
                }
                item.kind == -2 -> player.ammo += 40
                else -> {
                    if (player.secondaryWeaponId < 0 && item.kind != player.weaponId) {
                        player.secondaryWeaponId = item.kind
                    } else {
                        player.weaponId = item.kind
                    }
                }
            }
            loot.removeAt(idx)
        }
    }

    private fun dropFromPlaneLocked() {
        player.inPlane = false
        player.freefalling = true
        player.parachuteOpen = false
    }

    fun step(dtRaw: Float) {
        if (!active || paused) return
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            updateZoneLocked(dt)
            updatePlayerLocked(dt)
            updateBotsLocked(dt)
            updateGrenadesLocked(dt)
            updateEntitiesAnimationLocked(dt)
            updateBulletsLocked(dt)
            checkMatchEndLocked()
            updateCameraLocked(dt)
        }
    }

    private fun updateZoneLocked(dt: Float) {
        zone.timer -= dt
        if (zone.timer <= 0f && zone.r > 8f) {
            zone.phase++
            zone.timer = 25f
            zone.targetR = max(6f, zone.r * 0.62f)
            val a = r(0f, 6.283f)
            val d = r(0f, zone.r - zone.targetR) * 0.8f
            zone.targetX = (zone.x + cos(a) * d).coerceIn(0f, mapSize)
            zone.targetZ = (zone.z + sin(a) * d).coerceIn(0f, mapSize)
        }
        val diffR = zone.targetR - zone.r
        zone.r += sign(diffR) * min(abs(diffR), 3.5f * dt)
        val k = min(1f, dt * 0.25f)
        zone.x += (zone.targetX - zone.x) * k
        zone.z += (zone.targetZ - zone.z) * k

        val allAlive = buildList {
            if (!player.dead) add(player)
            for (b in bots) if (!b.dead) add(b)
        }
        for (e in allAlive) {
            e.cooldown -= dt
            if (hypot(e.x - zone.x, e.z - zone.z) > zone.r) {
                e.hp -= (3f + zone.phase * 1.5f) * dt
                if (e.hp <= 0f && !e.dead) {
                    killCombatantLocked(e, byPlayer = false)
                }
            }
        }
    }

    private fun updatePlayerLocked(dt: Float) {
        if (player.dead) return
        val sensMul = floatArrayOf(0.6f, 1f, 1.5f)[config.settings.sensitivity.coerceIn(0, 2)]
        player.yaw -= lookDeltaX * sensMul
        pitch = (pitch + lookDeltaY * sensMul).coerceIn(-0.3f, 0.6f)
        lookDeltaX = 0f
        lookDeltaY = 0f

        val aimAssistLevel = config.settings.aimAssist.coerceIn(0, 2)
        val tg = findTargetLocked(aimAssistLevel)
        targetLocked = tg != null
        if (tg != null) {
            val diff = wrapAngle(atan2(tg.x - player.x, tg.z - player.z) - player.yaw)
            if (aimAssistLevel > 0) {
                val speed = floatArrayOf(0f, 2.5f, 6f)[aimAssistLevel]
                player.yaw += diff * min(1f, dt * speed)
            }
            if (config.settings.autoFire && abs(diff) < 0.07f && !player.inPlane && !player.freefalling && drivingCar == null) {
                fireWeaponLocked(player, isPlayer = true, botIndex = -1)
            }
        }

        val fx = sin(player.yaw)
        val fz = cos(player.yaw)
        var ix = moveX
        var iy = (-moveY + if (autoRun) 1f else 0f).coerceIn(-1f, 1f)
        val mag = hypot(ix, iy)
        if (mag > 1f) {
            ix /= mag; iy /= mag
        }
        val baseSpeed = when {
            player.inPlane -> 0f
            player.freefalling -> if (player.parachuteOpen) 14f else 22f
            drivingCar != null -> 22f
            player.crouching -> 3.5f
            else -> 7f
        } * (if (config.perkIndex == 0) 1.12f else 1f)

        moveEntityLocked(
            player,
            fx * iy - cos(player.yaw) * ix,
            fz * iy + sin(player.yaw) * ix,
            dt,
            baseSpeed
        )
        player.crouching = crouchToggled

        when {
            player.inPlane -> {
                player.x += 14f * dt
                player.y = 120f
                if (player.x > mapSize - 10f) dropFromPlaneLocked()
            }
            player.freefalling -> {
                if (player.y < 35f && !player.parachuteOpen) {
                    player.parachuteOpen = true
                }
                player.y -= (if (player.parachuteOpen) 7f else 45f) * dt
                if (player.y <= 0f) {
                    player.y = 0f
                    player.freefalling = false
                    player.parachuteOpen = false
                }
            }
            else -> {
                player.vy -= 25f * dt
                player.y = max(0f, player.y + player.vy * dt)
                if (player.y == 0f) player.vy = 0f
            }
        }

        player.grenadeCooldown = max(0f, player.grenadeCooldown - dt)

        drivingCar?.let { car ->
            car.x = player.x
            car.z = player.z
            car.yaw = player.yaw
            for (b in bots) {
                if (!b.dead && hypot(b.x - player.x, b.z - player.z) < 2.2f) {
                    b.hp -= 150f * dt
                    if (b.hp <= 0f) killCombatantLocked(b, byPlayer = true)
                }
            }
        }

        if (firing && drivingCar == null && !player.inPlane && !player.freefalling) {
            fireWeaponLocked(player, isPlayer = true, botIndex = -1)
        }
    }

    private fun updateBotsLocked(dt: Float) {
        val df = config.difficulty.coerceIn(0, 2)
        val botMoveSpeed = floatArrayOf(4f, 5.5f, 7f)[df]
        val botAimErr = floatArrayOf(0.2f, 0.08f, 0.03f)[df]

        for (i in bots.indices) {
            val b = bots[i]
            if (b.dead) continue
            if (b.freefalling) {
                b.y -= (if (b.y > 30f) 35f else 7f) * dt
                if (b.y <= 0f) {
                    b.y = 0f
                    b.freefalling = false
                    b.parachuteOpen = false
                }
            }

            var nearestTarget: Combatant? = null
            var bestDist = 60f
            if (!player.dead && !player.inPlane && !player.freefalling) {
                val d = hypot(player.x - b.x, player.z - b.z)
                if (d < bestDist) {
                    bestDist = d
                    nearestTarget = player
                }
            }
            for (j in bots.indices) {
                if (i == j) continue
                val other = bots[j]
                if (!other.dead && !other.freefalling) {
                    val d = hypot(other.x - b.x, other.z - b.z)
                    if (d < bestDist) {
                        bestDist = d
                        nearestTarget = other
                    }
                }
            }

            val outOfZone = hypot(b.x - zone.x, b.z - zone.z) > zone.r - 10f
            val w = GameCatalog.WEAPONS[b.weaponId]
            b.retargetTimer -= dt
            if (b.retargetTimer <= 0f) {
                b.retargetTimer = r(3f, 7f)
                b.targetX = (b.x + r(-40f, 40f)).coerceIn(5f, mapSize - 5f)
                b.targetZ = (b.z + r(-40f, 40f)).coerceIn(5f, mapSize - 5f)
            }

            var tx = b.targetX
            var tz = b.targetZ
            if (outOfZone) {
                tx = zone.x
                tz = zone.z
            } else if (nearestTarget != null) {
                b.yaw = atan2(nearestTarget.x - b.x, nearestTarget.z - b.z)
                if (bestDist < w.range * 0.8f) {
                    b.yaw += r(-botAimErr, botAimErr)
                    if (!b.freefalling) fireWeaponLocked(b, isPlayer = false, botIndex = i)
                }
                if (bestDist > w.range * 0.4f) {
                    tx = nearestTarget.x
                    tz = nearestTarget.z
                } else {
                    tx = b.x + cos(b.yaw) * 5f
                    tz = b.z - sin(b.yaw) * 5f
                }
            }

            val dx = tx - b.x
            val dz = tz - b.z
            val d = hypot(dx, dz)
            if (nearestTarget == null || outOfZone) {
                b.yaw = atan2(dx, dz)
            }
            if (d > 1f) {
                moveEntityLocked(b, dx / d, dz / d, dt, botMoveSpeed)
            }
        }
    }

    private fun updateGrenadesLocked(dt: Float) {
        for (i in grenades.indices.reversed()) {
            val g = grenades[i]
            g.x += g.vx * dt
            g.z += g.vz * dt
            g.vx *= 0.97f
            g.vz *= 0.97f
            g.timer -= dt
            if (g.timer <= 0f) {
                if (!player.dead && hypot(player.x - g.x, player.z - g.z) < 7f) {
                    player.hp -= 70f
                    damageFlash = 0.3f
                    if (player.hp <= 0f) killCombatantLocked(player, byPlayer = true)
                }
                for (b in bots) {
                    if (!b.dead && hypot(b.x - g.x, b.z - g.z) < 7f) {
                        b.hp -= 70f
                        if (b.hp <= 0f) killCombatantLocked(b, byPlayer = true)
                    }
                }
                grenades.removeAt(i)
            }
        }
    }

    private fun updateEntitiesAnimationLocked(dt: Float) {
        damageFlash = max(0f, damageFlash - dt * 0.9f)
        fun updateOne(e: Combatant) {
            if (e.dead) return
            val distMoved = hypot(e.x - e.prevX, e.z - e.prevZ)
            e.prevX = e.x
            e.prevZ = e.z
            e.walkPhase += distMoved * 6f
            e.kick = max(0f, e.kick - 0.01f)
        }
        updateOne(player)
        for (b in bots) updateOne(b)
    }

    private fun updateBulletsLocked(dt: Float) {
        for (i in bullets.indices.reversed()) {
            val b = bullets[i]
            b.x += b.vx * dt
            b.z += b.vz * dt
            b.life -= dt
            var dead = b.life <= 0f
            if (!dead) {
                for (o in obstacles) {
                    if (hypot(b.x - o.x, b.z - o.z) < o.r) {
                        dead = true
                        break
                    }
                }
            }
            if (!dead) {
                if (!b.ownerIsPlayer && !player.dead && !player.inPlane && player.y < 3f && hypot(b.x - player.x, b.z - player.z) < 0.6f) {
                    val dmgMul = if (config.perkIndex == 1) 0.8f else 1f
                    player.hp -= b.damage * dmgMul
                    damageFlash = 0.25f
                    dead = true
                    if (player.hp <= 0f) killCombatantLocked(player, byPlayer = false)
                }
            }
            if (!dead) {
                for (j in bots.indices) {
                    if (!b.ownerIsPlayer && b.ownerBotIndex == j) continue
                    val targetBot = bots[j]
                    if (!targetBot.dead && targetBot.y < 3f && hypot(b.x - targetBot.x, b.z - targetBot.z) < 0.6f) {
                        targetBot.hp -= b.damage
                        dead = true
                        if (targetBot.hp <= 0f) killCombatantLocked(targetBot, byPlayer = b.ownerIsPlayer)
                        break
                    }
                }
            }
            if (dead) bullets.removeAt(i)
        }
    }

    private fun checkMatchEndLocked() {
        if (matchEnded) return
        if (player.dead) {
            matchEnded = true
            matchWon = false
            finalRank = bots.count { !it.dead } + 1
        } else if (bots.all { it.dead }) {
            matchEnded = true
            matchWon = true
            finalRank = 1
        }
    }

    private fun updateCameraLocked(dt: Float) {
        val w = GameCatalog.WEAPONS[player.weaponId]
        val sniperZoom = w.zoom && drivingCar == null
        val targetFov = if (sniperZoom) (if (firstPerson) 25f else 32f) else 70f
        camFov += (targetFov - camFov) * min(1f, dt * 6f)

        val fx = sin(player.yaw)
        val fz = cos(player.yaw)
        val rx = -cos(player.yaw)
        val rz = sin(player.yaw)
        val dist = when {
            drivingCar != null -> 9f
            sniperZoom -> 3.5f
            else -> 6f
        }
        val py = player.y
        val eyeY = py + if (player.crouching) 1.3f else 1.75f
        val lean = leanInput.coerceIn(-1f, 1f) * 1.1f
        val isF1 = firstPerson && drivingCar == null

        if (isF1) {
            camX = player.x + fx * 0.3f + rx * lean
            camY = eyeY
            camZ = player.z + fz * 0.3f + rz * lean
        } else {
            camX = player.x - fx * dist + rx * (1f + lean)
            camY = py + (if (player.crouching) 2f else 2.8f) + pitch * 3f + (if (drivingCar != null) 2f else 0f)
            camZ = player.z - fz * dist + rz * (1f + lean)
        }
        lookAtX = player.x + fx * 20f + rx * lean
        lookAtY = (if (isF1) eyeY else 1.6f + py) - pitch * 6f
        lookAtZ = player.z + fz * 20f + rz * lean
        camRoll = -lean * 0.12f
    }

    private fun findTargetLocked(asLevel: Int): Combatant? {
        val cone = floatArrayOf(0.1f, 0.16f, 0.3f)[asLevel]
        val range = GameCatalog.WEAPONS[player.weaponId].range
        var best: Combatant? = null
        var bestAngle = 9f
        for (b in bots) {
            if (b.dead) continue
            val dx = b.x - player.x
            val dz = b.z - player.z
            val d = hypot(dx, dz)
            if (d > range) continue
            val a = abs(wrapAngle(atan2(dx, dz) - player.yaw))
            if (a < cone && a < bestAngle) {
                bestAngle = a
                best = b
            }
        }
        return best
    }

    private fun fireWeaponLocked(e: Combatant, isPlayer: Boolean, botIndex: Int) {
        if (e.cooldown > 0f) return
        val w = GameCatalog.WEAPONS[e.weaponId]
        if (isPlayer) {
            if (e.ammo <= 0) return
            e.ammo--
        }
        val df = config.difficulty.coerceIn(0, 2)
        val botRateMul = floatArrayOf(1.8f, 1.2f, 0.9f)[df]
        val botDmgMul = floatArrayOf(0.7f, 1f, 1.2f)[df]
        e.cooldown = w.cooldown * (if (!isPlayer) botRateMul else 1f)
        e.kick = 0.12f

        val upFactor = if (isPlayer) {
            GameCatalog.upgradeDamageMultiplier(config.weaponSkinId, config.upgrades)
        } else 1f
        val dmg = w.damage * (if (!isPlayer) botDmgMul else 1f) * upFactor

        for (i in 0 until w.pellets) {
            val a = e.yaw + r(-w.spread, w.spread)
            bullets.add(
                BulletEntity(
                    x = e.x + sin(e.yaw) * 0.8f,
                    y = 1.45f + e.y,
                    z = e.z + cos(e.yaw) * 0.8f,
                    vx = sin(a) * 130f,
                    vz = cos(a) * 130f,
                    yaw = a,
                    life = w.range / 130f,
                    damage = dmg,
                    ownerIsPlayer = isPlayer,
                    ownerBotIndex = botIndex
                )
            )
        }
    }

    private fun killCombatantLocked(e: Combatant, byPlayer: Boolean) {
        if (e.dead) return
        e.dead = true
        if (byPlayer && e !== player) kills++
        addLootLocked(e.x, e.z, if (e.weaponId > 0) e.weaponId else -1)
    }

    private fun moveEntityLocked(e: Combatant, dx: Float, dz: Float, dt: Float, speed: Float) {
        e.x = (e.x + dx * speed * dt).coerceIn(1f, mapSize - 1f)
        e.z = (e.z + dz * speed * dt).coerceIn(1f, mapSize - 1f)
        for (o in obstacles) {
            val ex = e.x - o.x
            val ez = e.z - o.z
            val d = hypot(ex, ez)
            val minD = o.r + 0.5f
            if (d < minD && d > 0.0001f) {
                e.x = o.x + (ex / d) * minD
                e.z = o.z + (ez / d) * minD
            }
        }
    }

    fun snapshotHud(): HudSnapshot = synchronized(lock) {
        val aliveCount = (if (!player.dead) 1 else 0) + bots.count { !it.dead }
        val nearCar = cars.any { hypot(it.x - player.x, it.z - player.z) < 4f }
        val wPrimary = GameCatalog.WEAPONS[player.weaponId]
        val wSec = if (player.secondaryWeaponId >= 0) GameCatalog.WEAPONS[player.secondaryWeaponId].name else null
        val hint = when {
            player.inPlane -> "🪂 اضغط زر 🪂 عشان تنزل من الطيارة في المكان اللي تحبه"
            player.freefalling && !player.parachuteOpen -> "اضغط 🪂 عشان تفتح الباراشوت"
            else -> ""
        }
        val nearby = if (player.inPlane || player.freefalling) {
            emptyList()
        } else {
            loot.asSequence()
                .map { it to hypot(it.x - player.x, it.z - player.z) }
                .filter { it.second < 6f }
                .sortedBy { it.second }
                .take(5)
                .map { (item, _) ->
                    val label = when (item.kind) {
                        -1 -> "🩹 علاج"
                        -2 -> "📦 طلق ×40"
                        else -> "🔫 ${GameCatalog.WEAPONS[item.kind].name}"
                    }
                    NearbyLootUi(item.id, item.kind, label)
                }
                .toList()
        }

        HudSnapshot(
            aliveCount = aliveCount,
            kills = kills,
            zoneTimerSec = max(0, zone.timer.toInt()),
            hp = max(0f, player.hp),
            ammo = player.ammo,
            primaryWeaponName = wPrimary.name,
            secondaryWeaponName = wSec,
            statusHint = hint,
            inPlane = player.inPlane,
            freefalling = player.freefalling,
            parachuteOpen = player.parachuteOpen,
            nearCar = nearCar,
            inCar = drivingCar != null,
            firstPerson = firstPerson,
            autoRun = autoRun,
            crouching = player.crouching,
            targetLocked = targetLocked,
            damageFlash = max(damageFlash * 2f, if (player.hp < 35f) 0.5f else 0f),
            grenadeCooldown = player.grenadeCooldown,
            fps = currentFps,
            nearbyLoot = nearby,
            minimap = MinimapSnapshot(
                mapIndex = config.mapIndex,
                playerX = player.x,
                playerZ = player.z,
                playerYaw = player.yaw,
                zoneX = zone.x,
                zoneZ = zone.z,
                zoneR = zone.r,
                targetZoneX = zone.targetX,
                targetZoneZ = zone.targetZ,
                targetZoneR = zone.targetR,
                cars = cars.map { MinimapCar(it.x, it.z) }
            ),
            matchEnded = matchEnded,
            matchWon = matchWon,
            finalRank = finalRank,
            finalKills = kills,
            finalWeaponUsed = wPrimary.name
        )
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= (2 * PI).toFloat()
        while (r < -PI) r += (2 * PI).toFloat()
        return r
    }

    private fun r(a: Float, b: Float): Float = a + rng.nextFloat() * (b - a)
}

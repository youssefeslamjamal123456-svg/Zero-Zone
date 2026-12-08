package com.example.engine3d

import com.example.audio.SfxType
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

import com.example.data.LiveRoomSyncPayload
import com.example.data.RoomHitEvent
import com.example.data.RoomPlayerState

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
    val settings: GameSettings,
    val mode: String = "classic",
    val isOnlineRoom: Boolean = false,
    val fillBots: Boolean = true,
    val myUid: String = "",
    val myName: String = "أنت",
    val roomCode: String = ""
)

data class RemotePlayerEntity(
    val uid: String,
    var displayName: String,
    var charSkinId: String,
    var weaponId: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var targetX: Float,
    var targetY: Float,
    var targetZ: Float,
    var yaw: Float,
    var targetYaw: Float,
    var hp: Float = 100f,
    var alive: Boolean = true,
    var crouching: Boolean = false,
    var prone: Boolean = false,
    var firing: Boolean = false,
    var walkPhase: Float = 0f,
    var kick: Float = 0f
)

data class PendingPvpHit(
    val targetUid: String,
    val damage: Int,
    val headshot: Boolean,
    val weaponName: String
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
    val kind: Int, // -1=medkit, -2=ammo, -3=airdrop crate, >=0=weaponId
    val rotY: Float
)

data class SupplyDropEntity(
    val x: Float,
    var y: Float,
    val z: Float,
    var landed: Boolean = false,
    var opened: Boolean = false
)

data class ExplosionFx(
    val x: Float,
    val y: Float,
    val z: Float,
    var age: Float = 0f,
    val maxAge: Float = 0.72f
)

data class ParticleFx(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var age: Float = 0f,
    val maxAge: Float = 0.45f,
    val size: Float = 0.14f,
    val kind: Int = 0, // 0=shell, 1=blood, 2=spark/ricochet, 3=smoke/dust
    val colorHex: String = "#ffffff",
    val emissiveHex: String = "#000000",
    val gravity: Float = 9.8f
)

data class BulletEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    val vx: Float,
    var vy: Float,
    val vz: Float,
    val yaw: Float,
    val speed: Float,
    var life: Float,
    val damage: Float,
    val ownerIsPlayer: Boolean,
    val ownerBotIndex: Int,
    val headshotBias: Boolean = false
)

data class GrenadeEntity(
    var x: Float,
    var z: Float,
    var vx: Float,
    var vz: Float,
    var timer: Float,
    val colorHex: String
)

data class KillFeedEntry(
    val text: String,
    val isPlayer: Boolean,
    var ttl: Float = 5.5f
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
    var magAmmo: Int = 30,
    var secondaryMagAmmo: Int = 15,
    var reloadingTimer: Float = 0f,
    var cooldown: Float = 0f,
    var dead: Boolean = false,
    var inPlane: Boolean = false,
    var freefalling: Boolean = false,
    var parachuteOpen: Boolean = false,
    var crouching: Boolean = false,
    var prone: Boolean = false,
    var aiming: Boolean = false,
    var ammo: Int = 150,
    var medkits: Int = 2,
    var healingTimer: Float = 0f,
    var grenadeCooldown: Float = 0f,
    var walkPhase: Float = 0f,
    var moveSpeed: Float = 0f,
    var leanAmount: Float = 0f,
    var prevX: Float = x,
    var prevZ: Float = z,
    var kick: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var stepIndex: Int = 0,
    var targetX: Float = x,
    var targetZ: Float = z,
    var retargetTimer: Float = 0f,
    val colorA: String,
    val colorB: String,
    val name: String = "اللاعب"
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
    val cars: List<MinimapCar>,
    val supplyDropX: Float? = null,
    val supplyDropZ: Float? = null
)

data class NearbyLootUi(val id: Int, val kind: Int, val label: String)

data class HudSnapshot(
    val aliveCount: Int = 30,
    val kills: Int = 0,
    val zoneTimerSec: Int = 20,
    val hp: Float = 100f,
    val magAmmo: Int = 30,
    val magSize: Int = 30,
    val ammo: Int = 150,
    val reloading: Boolean = false,
    val medkits: Int = 2,
    val healingProgress: Float = 0f,
    val primaryWeaponName: String = "",
    val primaryScopeType: String = "i",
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
    val prone: Boolean = false,
    val aiming: Boolean = false,
    val targetLocked: Boolean = false,
    val hitmarkerActive: Boolean = false,
    val hitmarkerHeadshot: Boolean = false,
    val damageFlash: Float = 0f,
    val grenadeCooldown: Float = 0f,
    val playerYawDeg: Float = 0f,
    val fps: Int = 60,
    val nearbyLoot: List<NearbyLootUi> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val minimap: MinimapSnapshot? = null,
    val matchEnded: Boolean = false,
    val matchWon: Boolean = false,
    val finalRank: Int = 1,
    val finalKills: Int = 0,
    val finalWeaponUsed: String = "",
    val remotePlayerCount: Int = 0,
    val isArenaMode: Boolean = false,
    val arenaTimeLeftSec: Int = 0,
    val crosshairBloom: Float = 0f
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

    val lock = Any()
    var obstacles = ArrayList<Obstacle>()
    var mountains = ArrayList<MountainProp>()
    var grass = ArrayList<GrassProp>()
    var cars = ArrayList<CarEntity>()
    var loot = ArrayList<LootItem>()
    var bots = ArrayList<Combatant>()
    var remotePlayers = ArrayList<RemotePlayerEntity>()
    var bullets = ArrayList<BulletEntity>()
    var grenades = ArrayList<GrenadeEntity>()
    var explosions = ArrayList<ExplosionFx>()
    var particles = ArrayList<ParticleFx>()
    var killFeed = ArrayList<KillFeedEntry>()
    var supplyDrop: SupplyDropEntity? = null
    var zone = ZoneState()
    var player = Combatant(150f, 120f, 150f, colorA = "#3b6ea5", colorB = "#2a4a70")
    var drivingCar: CarEntity? = null

    private val soundQueue = ArrayDeque<Int>(20)
    private val outgoingHits = ArrayDeque<PendingPvpHit>(16)
    private val processedHitIds = HashSet<String>()
    private var arenaRespawnTimer = 0f
    private var botRespawnTimer = 0f

    @Volatile var moveX = 0f
    @Volatile var moveY = 0f
    @Volatile var firing = false
    @Volatile var autoRun = false
    @Volatile var crouchToggled = false
    @Volatile var proneToggled = false
    @Volatile var aiming = false
    @Volatile var firstPerson = false
    @Volatile var leanInput = 0f
    var pitch = 0.15f
    private var lookDeltaX = 0f
    private var lookDeltaY = 0f
    private var recoilPitch = 0f
    private var recoilYaw = 0f
    private var cameraShake = 0f
    var crosshairBloom = 0f
    private var emptyClickCooldown = 0f
    var camFov = 70f
    var camX = 0f; var camY = 3f; var camZ = 0f
    var lookAtX = 0f; var lookAtY = 1.6f; var lookAtZ = 10f
    var camRoll = 0f

    private var lootSeqId = 0
    private var kills = 0
    private var damageFlash = 0f
    private var hitmarkerTimer = 0f
    private var hitmarkerHeadshot = false
    private var matchTime = 0f
    private var supplyDropSpawned = false
    private var matchEnded = false
    private var matchWon = false
    private var finalRank = 1
    private var targetLocked = false
    private var currentFps = 60

    fun weaponMagSize(weaponId: Int): Int = when (weaponId) {
        in 0..5 -> 15
        in 6..11 -> 35
        in 12..19 -> 30
        in 20..25 -> 6
        in 26..33 -> 8
        in 34..40 -> 75
        else -> 30
    }

    fun drainSoundEvents(): List<Int> = synchronized(lock) {
        if (soundQueue.isEmpty()) return emptyList()
        val list = soundQueue.toList()
        soundQueue.clear()
        list
    }

    fun drainOutgoingHits(): List<PendingPvpHit> = synchronized(lock) {
        if (outgoingHits.isEmpty()) return emptyList()
        val list = outgoingHits.toList()
        outgoingHits.clear()
        list
    }

    fun exportLiveSyncPayload(): LiveRoomSyncPayload = synchronized(lock) {
        LiveRoomSyncPayload(
            x = player.x,
            y = player.y,
            z = player.z,
            yaw = player.yaw,
            hp = player.hp,
            weaponId = player.weaponId,
            kills = kills,
            alive = !player.dead,
            crouching = player.crouching,
            prone = player.prone,
            firing = firing
        )
    }

    fun syncRemotePlayers(playersList: List<RoomPlayerState>, myUid: String) {
        synchronized(lock) {
            if (!active) return
            val keep = HashSet<String>()
            for (rp in playersList) {
                if (rp.userId.isBlank() || rp.userId == myUid) continue
                keep.add(rp.userId)
                val existing = remotePlayers.firstOrNull { it.uid == rp.userId }
                if (existing == null) {
                    remotePlayers.add(
                        RemotePlayerEntity(
                            uid = rp.userId,
                            displayName = rp.displayName.ifBlank { "لاعب" },
                            charSkinId = rp.charSkinId.ifBlank { "c0" },
                            weaponId = rp.weaponId.toInt().coerceIn(0, 48),
                            x = rp.x.toFloat(),
                            y = rp.y.toFloat(),
                            z = rp.z.toFloat(),
                            targetX = rp.x.toFloat(),
                            targetY = rp.y.toFloat(),
                            targetZ = rp.z.toFloat(),
                            yaw = rp.yaw.toFloat(),
                            targetYaw = rp.yaw.toFloat(),
                            hp = rp.hp.toFloat(),
                            alive = rp.alive,
                            crouching = rp.crouching,
                            prone = rp.prone,
                            firing = rp.firing
                        )
                    )
                } else {
                    existing.displayName = rp.displayName.ifBlank { existing.displayName }
                    existing.charSkinId = rp.charSkinId.ifBlank { existing.charSkinId }
                    existing.weaponId = rp.weaponId.toInt().coerceIn(0, 48)
                    existing.targetX = rp.x.toFloat()
                    existing.targetY = rp.y.toFloat()
                    existing.targetZ = rp.z.toFloat()
                    existing.targetYaw = rp.yaw.toFloat()
                    existing.hp = rp.hp.toFloat()
                    existing.alive = rp.alive
                    existing.crouching = rp.crouching
                    existing.prone = rp.prone
                    existing.firing = rp.firing
                }
            }
            remotePlayers.removeAll { it.uid !in keep }
        }
    }

    fun applyIncomingHits(hits: List<RoomHitEvent>) {
        synchronized(lock) {
            if (!active || matchEnded) return
            for (h in hits) {
                val hid = h.id
                if (hid.isBlank() || !processedHitIds.add(hid)) continue
                if (player.dead || player.inPlane) continue
                val dmgMul = if (config.perkIndex == 1) 0.8f else 1f
                player.hp -= h.damage * dmgMul
                damageFlash = if (h.headshot) 0.45f else 0.30f
                enqueueSoundLocked(if (h.headshot) SfxType.HEADSHOT else SfxType.HITMARKER)
                if (player.hp <= 0f) {
                    killCombatantLocked(
                        player,
                        byPlayer = false,
                        killerName = h.attackerName.ifBlank { "لاعب أونلاين" },
                        weaponName = h.weaponName.ifBlank { "سلاح" },
                        headshot = h.headshot
                    )
                }
            }
        }
    }

    private fun enqueueSoundLocked(sfx: Int) {
        if (soundQueue.size < 12) soundQueue.addLast(sfx)
    }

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
            remotePlayers = ArrayList(16)
            bullets = ArrayList(64)
            grenades = ArrayList(8)
            explosions = ArrayList(8)
            particles = ArrayList(160)
            killFeed = ArrayList(6)
            supplyDrop = null
            soundQueue.clear()
            outgoingHits.clear()
            processedHitIds.clear()
            arenaRespawnTimer = 0f
            botRespawnTimer = 0f
            lootSeqId = 0
            kills = 0
            damageFlash = 0f
            hitmarkerTimer = 0f
            hitmarkerHeadshot = false
            matchTime = 0f
            supplyDropSpawned = false
            matchEnded = false
            matchWon = false
            finalRank = 1
            drivingCar = null
            autoRun = false
            crouchToggled = false
            proneToggled = false
            aiming = false
            firstPerson = false
            leanInput = 0f
            firing = false
            moveX = 0f
            moveY = 0f
            pitch = 0.15f
            lookDeltaX = 0f
            lookDeltaY = 0f
            recoilPitch = 0f
            recoilYaw = 0f
            cameraShake = 0f
            crosshairBloom = 0f
            emptyClickCooldown = 0f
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

            val bColors = arrayOf("#b4aa9a", "#929498", "#ba8464", "#828e9c")
            for (place in GameCatalog.MAP_PLACES) {
                for (i in 0 until 7) {
                    val x = place.x + r(-22f, 22f)
                    val z = place.z + r(-22f, 22f)
                    val w = r(5.5f, 9.5f)
                    val h = r(4.5f, 8f)
                    obstacles.add(Obstacle(x, z, w * 0.6f, h, 2, bColors[i % 4], width = w))
                }
            }

            val isArena = cfg.mode == "arena"
            val charSkin = GameCatalog.findSkin(cfg.charSkinId)
            val secId = if (cfg.startWeaponId == 0) 6 else 0
            player = Combatant(
                x = if (isArena) 122f else 5f,
                y = if (isArena) 0f else 120f,
                z = if (isArena) 150f else mapSize * 0.5f + r(-60f, 60f),
                yaw = if (isArena) 1.57f else 0f,
                hp = 100f,
                weaponId = cfg.startWeaponId,
                secondaryWeaponId = secId,
                magAmmo = weaponMagSize(cfg.startWeaponId),
                secondaryMagAmmo = weaponMagSize(secId),
                inPlane = !isArena,
                ammo = if (isArena) 320 else 150,
                medkits = if (isArena) 3 else 2,
                colorA = charSkin?.colorA ?: "#3b6ea5",
                colorB = charSkin?.colorB ?: "#2a4a70",
                name = cfg.myName.ifBlank { "أنت" }
            )

            val enemyColors = arrayOf("#566246", "#6e5a47", "#3d4652", "#4e4b45", "#5a4338", "#39483b")
            val botNames = arrayOf(
                "صقر_إيرانغل", "ذئب_الليل", "قناص_الجبل", "أسد_الصحراء", "شبح_الزون",
                "فارس_الظل", "نسر_السماء", "صياد_الميدان", "رعد_الجنوب", "برق_الشمال"
            )
            val botCount = when {
                !cfg.fillBots -> 0
                isArena -> 9
                cfg.isOnlineRoom -> 15
                else -> GameCatalog.DIFFICULTY_BOT_COUNTS[df]
            }
            val pistolProb = floatArrayOf(0.7f, 0.55f, 0.3f)[df]
            for (i in 0 until botCount) {
                val w = if (!isArena && rng.nextFloat() < pistolProb) 0 else 1 + rng.nextInt(48)
                val bx = if (isArena) (150f + r(-48f, 48f)) else r(5f, mapSize - 5f)
                val bz = if (isArena) (150f + r(-48f, 48f)) else r(5f, mapSize - 5f)
                bots.add(
                    Combatant(
                        x = bx,
                        y = if (isArena) 0f else r(50f, 115f),
                        z = bz,
                        weaponId = w,
                        magAmmo = weaponMagSize(w),
                        freefalling = !isArena,
                        parachuteOpen = !isArena,
                        targetX = bx,
                        targetZ = bz,
                        colorA = enemyColors[i % 6],
                        colorB = "#262a26",
                        name = "${botNames[i % botNames.size]}_${i + 1}"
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
            for (i in 0 until 55) {
                addLootLocked(r(5f, mapSize - 5f), r(5f, mapSize - 5f), -2)
            }

            val carColors = arrayOf("#556648", "#35587a", "#b84433", "#c8962e", "#d6d4cc", "#2a2d30")
            for (i in 0 until 12) {
                cars.add(CarEntity(r(10f, mapSize - 10f), r(10f, mapSize - 10f), r(0f, 6.28f), carColors[i % 6]))
            }

            zone = if (isArena) {
                ZoneState(mapSize * 0.5f, mapSize * 0.5f, 70f, 70f, mapSize * 0.5f, mapSize * 0.5f, 150f, 0)
            } else {
                ZoneState(mapSize * 0.5f, mapSize * 0.5f, 200f, 200f, mapSize * 0.5f, mapSize * 0.5f, 20f, 0)
            }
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
            if (proneToggled || crouchToggled) {
                proneToggled = false
                crouchToggled = false
                return
            }
            if (drivingCar == null && player.y < 0.05f) {
                player.vy = 8.5f
            }
        }
    }

    fun toggleCrouch() {
        synchronized(lock) {
            crouchToggled = !crouchToggled
            if (crouchToggled) proneToggled = false
        }
    }

    fun toggleProne() {
        synchronized(lock) {
            if (player.inPlane || player.freefalling || drivingCar != null) return
            proneToggled = !proneToggled
            if (proneToggled) {
                crouchToggled = false
                autoRun = false
            }
        }
    }

    fun toggleAiming() {
        synchronized(lock) {
            if (!active || paused || player.dead || player.inPlane || player.freefalling || drivingCar != null) {
                aiming = false
                return
            }
            aiming = !aiming
        }
    }

    fun toggleFirstPerson() {
        synchronized(lock) { firstPerson = !firstPerson }
    }

    fun toggleAutoRun() {
        synchronized(lock) {
            autoRun = !autoRun
            if (autoRun) proneToggled = false
        }
    }

    fun startReload() {
        synchronized(lock) {
            if (!active || paused || player.dead || drivingCar != null || player.inPlane || player.freefalling) return
            val maxMag = weaponMagSize(player.weaponId)
            if (player.reloadingTimer > 0f || player.magAmmo >= maxMag || player.ammo <= 0) return
            player.reloadingTimer = 1.35f
            player.healingTimer = 0f
            enqueueSoundLocked(SfxType.RELOAD)
        }
    }

    fun useMedkit() {
        synchronized(lock) {
            if (!active || paused || player.dead || player.inPlane || player.freefalling) return
            if (player.medkits <= 0 || player.hp >= 99.5f || player.healingTimer > 0f) return
            player.healingTimer = 1.6f
            player.aiming = false
            aiming = false
        }
    }

    fun swapWeapon() {
        synchronized(lock) {
            if (!active || paused || player.dead || drivingCar != null || player.secondaryWeaponId < 0) return
            val tmpW = player.weaponId
            val tmpMag = player.magAmmo
            player.weaponId = player.secondaryWeaponId
            player.magAmmo = player.secondaryMagAmmo
            player.secondaryWeaponId = tmpW
            player.secondaryMagAmmo = tmpMag
            player.reloadingTimer = 0f
            player.cooldown = 0.25f
        }
    }

    fun toggleCar() {
        synchronized(lock) {
            if (!active || paused || player.dead) return
            if (drivingCar != null) {
                drivingCar = null
            } else {
                val near = cars.firstOrNull { hypot(it.x - player.x, it.z - player.z) < 4.5f }
                if (near != null) {
                    drivingCar = near
                    aiming = false
                    proneToggled = false
                    crouchToggled = false
                }
            }
        }
    }

    fun throwGrenade() {
        synchronized(lock) {
            if (!active || paused || player.dead || player.grenadeCooldown > 0f || player.inPlane || player.freefalling) return
            player.grenadeCooldown = 7f
            val fx = sin(player.yaw)
            val fz = cos(player.yaw)
            val gSkin = GameCatalog.findSkin(config.grenadeSkinId)
            grenades.add(
                GrenadeEntity(
                    x = player.x,
                    z = player.z,
                    vx = fx * 17f,
                    vz = fz * 17f,
                    timer = 1.5f,
                    colorHex = gSkin?.colorA ?: "#384434"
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
                    player.medkits++
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                item.kind == -2 -> {
                    player.ammo += 45
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                item.kind == -3 -> {
                    // Airdrop loot: AWM or Groza + medkits + ammo
                    val crateWeapon = if (rng.nextBoolean()) 29 else 16
                    if (player.secondaryWeaponId < 0) {
                        player.secondaryWeaponId = crateWeapon
                        player.secondaryMagAmmo = weaponMagSize(crateWeapon)
                    } else {
                        player.weaponId = crateWeapon
                        player.magAmmo = weaponMagSize(crateWeapon)
                    }
                    player.medkits += 2
                    player.ammo += 90
                    supplyDrop?.opened = true
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                else -> {
                    if (player.secondaryWeaponId < 0 && item.kind != player.weaponId) {
                        player.secondaryWeaponId = item.kind
                        player.secondaryMagAmmo = weaponMagSize(item.kind)
                    } else {
                        player.weaponId = item.kind
                        player.magAmmo = weaponMagSize(item.kind)
                        player.reloadingTimer = 0f
                    }
                    enqueueSoundLocked(SfxType.PICKUP)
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
            matchTime += dt
            hitmarkerTimer = max(0f, hitmarkerTimer - dt)
            emptyClickCooldown = max(0f, emptyClickCooldown - dt)
            updateSupplyDropLocked(dt)
            updateZoneLocked(dt)
            updateArenaRespawnGeneratorsLocked(dt)
            updateRemotePlayersLocked(dt)
            updatePlayerLocked(dt)
            updateBotsLocked(dt)
            updateGrenadesLocked(dt)
            updateEntitiesAnimationLocked(dt)
            updateBulletsLocked(dt)
            updateParticlesLocked(dt)
            updateKillFeedLocked(dt)
            checkMatchEndLocked()
            updateCameraLocked(dt)
        }
    }

    private fun updateRemotePlayersLocked(dt: Float) {
        val k = min(1f, dt * 10f)
        for (rp in remotePlayers) {
            if (!rp.alive) continue
            val prevX = rp.x
            val prevZ = rp.z
            rp.x += (rp.targetX - rp.x) * k
            rp.y += (rp.targetY - rp.y) * k
            rp.z += (rp.targetZ - rp.z) * k
            rp.yaw += wrapAngle(rp.targetYaw - rp.yaw) * k
            val moved = hypot(rp.x - prevX, rp.z - prevZ)
            rp.walkPhase += moved * 6f
            rp.kick = if (rp.firing) 0.14f else max(0f, rp.kick - dt * 1.4f)
        }
    }

    private fun updateArenaRespawnGeneratorsLocked(dt: Float) {
        if (config.mode != "arena" || matchEnded) return
        val spawns = arrayOf(
            98f to 112f, 202f to 188f,
            98f to 188f, 202f to 112f
        )
        if (player.dead) {
            arenaRespawnTimer += dt
            if (arenaRespawnTimer >= 2.8f) {
                arenaRespawnTimer = 0f
                val sp = spawns[rng.nextInt(spawns.size)]
                player.x = sp.first + r(-4f, 4f)
                player.z = sp.second + r(-4f, 4f)
                player.y = 0f
                player.hp = 100f
                player.dead = false
                player.ammo = max(player.ammo, 180)
                player.magAmmo = weaponMagSize(player.weaponId)
                player.medkits = max(player.medkits, 2)
            }
        }
        if (config.fillBots) {
            botRespawnTimer += dt
            if (botRespawnTimer >= 3.2f) {
                botRespawnTimer = 0f
                val deadBot = bots.firstOrNull { it.dead }
                if (deadBot != null) {
                    val sp = spawns[rng.nextInt(spawns.size)]
                    deadBot.x = sp.first + r(-6f, 6f)
                    deadBot.z = sp.second + r(-6f, 6f)
                    deadBot.y = 0f
                    deadBot.hp = 100f
                    deadBot.dead = false
                    deadBot.freefalling = false
                    deadBot.parachuteOpen = false
                }
            }
        }
    }

    private fun updateSupplyDropLocked(dt: Float) {
        if (!supplyDropSpawned && matchTime > 22f) {
            supplyDropSpawned = true
            val dx = (zone.targetX + r(-35f, 35f)).coerceIn(20f, mapSize - 20f)
            val dz = (zone.targetZ + r(-35f, 35f)).coerceIn(20f, mapSize - 20f)
            supplyDrop = SupplyDropEntity(dx, 95f, dz, landed = false, opened = false)
        }
        val drop = supplyDrop ?: return
        if (!drop.landed) {
            drop.y -= 11f * dt
            if (drop.y <= 0f) {
                drop.y = 0f
                drop.landed = true
                addLootLocked(drop.x, drop.z, -3)
            }
        }
    }

    private fun updateKillFeedLocked(dt: Float) {
        for (i in killFeed.indices.reversed()) {
            killFeed[i].ttl -= dt
            if (killFeed[i].ttl <= 0f) killFeed.removeAt(i)
        }
        for (i in explosions.indices.reversed()) {
            explosions[i].age += dt
            if (explosions[i].age >= explosions[i].maxAge) explosions.removeAt(i)
        }
    }

    private fun updateZoneLocked(dt: Float) {
        if (config.mode == "arena") {
            zone.timer = max(0f, zone.timer - dt)
            for (b in bots) if (!b.dead) b.cooldown -= dt
            player.cooldown -= dt
            if (!player.dead && hypot(player.x - zone.x, player.z - zone.z) > zone.r) {
                player.hp -= 8f * dt
                if (player.hp <= 0f) killCombatantLocked(player, byPlayer = false, killerName = "حدود الساحة", weaponName = "⚡")
            }
            return
        }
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
                    killCombatantLocked(e, byPlayer = false, killerName = "الزون الأزرق", weaponName = "⚡")
                }
            }
        }
    }

    private fun updatePlayerLocked(dt: Float) {
        if (player.dead) return
        val sensBase = floatArrayOf(0.6f, 1f, 1.5f)[config.settings.sensitivity.coerceIn(0, 2)]
        val adsMul = floatArrayOf(0.38f, 0.58f, 0.85f)[config.settings.adsSensitivity.coerceIn(0, 2)]
        val sensMul = if (aiming) sensBase * adsMul else sensBase
        player.yaw -= lookDeltaX * sensMul
        pitch = (pitch + lookDeltaY * sensMul).coerceIn(-0.35f, 0.65f)
        lookDeltaX = 0f
        lookDeltaY = 0f

        if (player.reloadingTimer > 0f) {
            player.reloadingTimer -= dt
            if (player.reloadingTimer <= 0f) {
                player.reloadingTimer = 0f
                val maxMag = weaponMagSize(player.weaponId)
                val need = (maxMag - player.magAmmo).coerceAtLeast(0)
                val transfer = min(need, player.ammo)
                player.magAmmo += transfer
                player.ammo -= transfer
            }
        }

        if (player.healingTimer > 0f) {
            player.healingTimer -= dt
            if (player.healingTimer <= 0f) {
                player.healingTimer = 0f
                if (player.medkits > 0) {
                    player.medkits--
                    player.hp = min(100f, player.hp + 65f)
                    enqueueSoundLocked(SfxType.HEAL_DONE)
                }
            }
        }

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
            proneToggled -> 2.1f
            player.crouching -> 3.6f
            aiming -> 4.3f
            else -> 7.2f
        } * (if (config.perkIndex == 0) 1.12f else 1f)

        moveEntityLocked(
            player,
            fx * iy - cos(player.yaw) * ix,
            fz * iy + sin(player.yaw) * ix,
            dt,
            baseSpeed
        )
        player.crouching = crouchToggled
        player.prone = proneToggled
        player.aiming = aiming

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
                    if (b.hp <= 0f) killCombatantLocked(b, byPlayer = true, killerName = player.name, weaponName = "🚗")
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
                val detectRange = if (player.prone) 32f else if (player.crouching) 46f else bestDist
                if (d < detectRange) {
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
                explosions.add(ExplosionFx(g.x, 0.5f, g.z))
                enqueueSoundLocked(SfxType.EXPLOSION)
                val distToPlayer = hypot(player.x - g.x, player.z - g.z)
                if (distToPlayer < 26f) {
                    cameraShake = max(cameraShake, (1f - distToPlayer / 26f) * 0.45f)
                }
                // Spawn fiery debris embers & dark explosion smoke
                for (p in 0 until 22) {
                    val ang = r(0f, 6.283f)
                    val spd = r(3f, 12f)
                    val isSmoke = p % 2 == 0
                    spawnParticleLocked(
                        ParticleFx(
                            x = g.x + r(-0.4f, 0.4f),
                            y = 0.5f + r(0f, 0.8f),
                            z = g.z + r(-0.4f, 0.4f),
                            vx = cos(ang) * spd,
                            vy = r(4f, 11f),
                            vz = sin(ang) * spd,
                            maxAge = if (isSmoke) r(0.65f, 1.05f) else r(0.35f, 0.65f),
                            size = if (isSmoke) r(0.35f, 0.72f) else r(0.10f, 0.18f),
                            kind = if (isSmoke) 3 else 2,
                            colorHex = if (isSmoke) "#32302d" else "#ffaa33",
                            emissiveHex = if (isSmoke) "#000000" else "#ff6611",
                            gravity = if (isSmoke) -1.8f else 14f
                        )
                    )
                }
                if (!player.dead && distToPlayer < 7.5f) {
                    player.hp -= 70f * (1f - distToPlayer / 9.5f)
                    damageFlash = 0.45f
                    if (player.hp <= 0f) killCombatantLocked(player, byPlayer = false, killerName = "أنت", weaponName = "💣")
                }
                for (b in bots) {
                    val dBot = hypot(b.x - g.x, b.z - g.z)
                    if (!b.dead && dBot < 7.5f) {
                        b.hp -= 70f * (1f - dBot / 9.5f)
                        if (b.hp <= 0f) killCombatantLocked(b, byPlayer = true, killerName = player.name, weaponName = "💣")
                    }
                }
                grenades.removeAt(i)
            }
        }
    }

    private fun updateEntitiesAnimationLocked(dt: Float) {
        damageFlash = max(0f, damageFlash - dt * 0.9f)
        cameraShake = max(0f, cameraShake - dt * 1.9f)
        val recDecay = min(1f, dt * 10f)
        recoilPitch -= recoilPitch * recDecay
        recoilYaw -= recoilYaw * recDecay
        val speedBloom = (player.moveSpeed / 7.2f).coerceIn(0f, 1f) * (if (aiming) 0.15f else 0.55f)
        crosshairBloom = max(speedBloom, crosshairBloom - dt * 2.4f)

        val blend = min(1f, dt * 12f)
        fun updateOne(e: Combatant, isPlayerEntity: Boolean) {
            if (e.dead) return
            val distMoved = hypot(e.x - e.prevX, e.z - e.prevZ)
            e.prevX = e.x
            e.prevZ = e.z
            val instSpeed = distMoved / max(0.001f, dt)
            e.moveSpeed += (instSpeed - e.moveSpeed) * blend
            e.walkPhase += distMoved * 6.2f
            e.kick = max(0f, e.kick - dt * 1.55f)
            e.muzzleFlashTimer = max(0f, e.muzzleFlashTimer - dt)

            val stepCycle = (e.walkPhase / PI.toFloat()).toInt()
            if (stepCycle != e.stepIndex) {
                e.stepIndex = stepCycle
                if (e.y < 0.2f && !e.freefalling && !e.prone && e.moveSpeed > 2.4f) {
                    if (isPlayerEntity && drivingCar == null) {
                        enqueueSoundLocked(SfxType.FOOTSTEP)
                    }
                    if (hypot(e.x - player.x, e.z - player.z) < 42f) {
                        spawnParticleLocked(
                            ParticleFx(
                                x = e.x + r(-0.25f, 0.25f),
                                y = 0.08f,
                                z = e.z + r(-0.25f, 0.25f),
                                vx = r(-0.6f, 0.6f),
                                vy = r(0.4f, 1.1f),
                                vz = r(-0.6f, 0.6f),
                                maxAge = 0.35f,
                                size = 0.16f,
                                kind = 3,
                                colorHex = "#9a9382",
                                gravity = -0.3f
                            )
                        )
                    }
                }
            }
        }
        updateOne(player, isPlayerEntity = true)
        player.leanAmount += (leanInput - player.leanAmount) * min(1f, dt * 14f)
        for (b in bots) updateOne(b, isPlayerEntity = false)
    }

    private fun spawnParticleLocked(p: ParticleFx) {
        if (particles.size >= 150) particles.removeAt(0)
        particles.add(p)
    }

    private fun updateParticlesLocked(dt: Float) {
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= p.gravity * dt
            if (p.kind == 0 && p.y < 0.04f) {
                p.y = 0.04f
                p.vy = abs(p.vy) * 0.38f
                p.vx *= 0.62f
                p.vz *= 0.62f
            } else if (p.y < 0.02f && p.gravity > 0f) {
                p.y = 0.02f
            }
            p.age += dt
            if (p.age >= p.maxAge) particles.removeAt(i)
        }
    }

    private fun updateBulletsLocked(dt: Float) {
        for (i in bullets.indices.reversed()) {
            val b = bullets[i]
            b.x += b.vx * dt
            b.vy -= 3.6f * dt
            b.y += b.vy * dt
            b.z += b.vz * dt
            b.life -= dt
            var dead = b.life <= 0f
            var hitObstacle = false
            if (!dead && b.y <= 0.04f) {
                dead = true
                hitObstacle = true
                b.y = 0.05f
            }
            if (!dead) {
                for (o in obstacles) {
                    if (hypot(b.x - o.x, b.z - o.z) < o.r && b.y <= o.h) {
                        dead = true
                        hitObstacle = true
                        break
                    }
                }
            }
            if (hitObstacle && hypot(b.x - player.x, b.z - player.z) < 65f) {
                if (b.ownerIsPlayer || hypot(b.x - player.x, b.z - player.z) < 28f) {
                    enqueueSoundLocked(SfxType.BULLET_IMPACT)
                }
                for (k in 0 until 4) {
                    val isSpark = k < 2
                    spawnParticleLocked(
                        ParticleFx(
                            x = b.x,
                            y = b.y.coerceAtLeast(0.08f),
                            z = b.z,
                            vx = r(-3.5f, 3.5f),
                            vy = r(1.2f, 4.5f),
                            vz = r(-3.5f, 3.5f),
                            maxAge = if (isSpark) 0.22f else 0.36f,
                            size = if (isSpark) 0.07f else 0.17f,
                            kind = if (isSpark) 2 else 3,
                            colorHex = if (isSpark) "#ffcf55" else "#a8a090",
                            emissiveHex = if (isSpark) "#ff9922" else "#000000",
                            gravity = if (isSpark) 12f else -0.6f
                        )
                    )
                }
            }
            if (!dead) {
                if (!b.ownerIsPlayer && !player.dead && !player.inPlane && player.y < 3f && hypot(b.x - player.x, b.z - player.z) < 0.6f) {
                    val dmgMul = if (config.perkIndex == 1) 0.8f else 1f
                    player.hp -= b.damage * dmgMul
                    damageFlash = 0.34f
                    cameraShake = max(cameraShake, 0.22f)
                    enqueueSoundLocked(SfxType.FLESH_HIT)
                    for (k in 0 until 4) {
                        spawnParticleLocked(
                            ParticleFx(
                                x = b.x, y = b.y, z = b.z,
                                vx = r(-2.2f, 2.2f), vy = r(0.5f, 2.8f), vz = r(-2.2f, 2.2f),
                                maxAge = 0.30f, size = 0.11f, kind = 1, colorHex = "#991111", gravity = 8f
                            )
                        )
                    }
                    dead = true
                    if (player.hp <= 0f) {
                        val killer = bots.getOrNull(b.ownerBotIndex)
                        val kName = killer?.name ?: "عدو"
                        val wName = killer?.let { GameCatalog.WEAPONS[it.weaponId].name } ?: "سلاح"
                        killCombatantLocked(player, byPlayer = false, killerName = kName, weaponName = wName)
                    }
                }
            }
            if (!dead) {
                for (j in bots.indices) {
                    if (!b.ownerIsPlayer && b.ownerBotIndex == j) continue
                    val targetBot = bots[j]
                    if (!targetBot.dead && targetBot.y < 3f && hypot(b.x - targetBot.x, b.z - targetBot.z) < 0.65f) {
                        val isHead = b.ownerIsPlayer && (rng.nextFloat() < if (b.headshotBias) 0.42f else 0.22f)
                        val dmg = b.damage * (if (isHead) 1.65f else 1f)
                        targetBot.hp -= dmg
                        dead = true
                        if (hypot(targetBot.x - player.x, targetBot.z - player.z) < 85f) {
                            for (k in 0 until if (isHead) 7 else 4) {
                                spawnParticleLocked(
                                    ParticleFx(
                                        x = b.x,
                                        y = (if (isHead) 1.62f else 1.18f) + targetBot.y,
                                        z = b.z,
                                        vx = r(-2.6f, 2.6f),
                                        vy = r(0.8f, 3.4f),
                                        vz = r(-2.6f, 2.6f),
                                        maxAge = 0.34f,
                                        size = if (isHead) 0.13f else 0.10f,
                                        kind = 1,
                                        colorHex = if (isHead) "#cc1414" else "#8f1212",
                                        gravity = 9f
                                    )
                                )
                            }
                        }
                        if (b.ownerIsPlayer) {
                            hitmarkerTimer = 0.24f
                            hitmarkerHeadshot = isHead
                            enqueueSoundLocked(if (isHead) SfxType.HEADSHOT else SfxType.HITMARKER)
                            enqueueSoundLocked(SfxType.FLESH_HIT)
                        }
                        if (targetBot.hp <= 0f) {
                            val killer = if (b.ownerIsPlayer) player else bots.getOrNull(b.ownerBotIndex)
                            val kName = killer?.name ?: "عدو"
                            val wName = killer?.let { GameCatalog.WEAPONS[it.weaponId].name } ?: "سلاح"
                            killCombatantLocked(targetBot, byPlayer = b.ownerIsPlayer, killerName = kName, weaponName = wName, headshot = isHead)
                        }
                        break
                    }
                }
            }
            if (!dead && b.ownerIsPlayer) {
                for (rp in remotePlayers) {
                    if (rp.alive && rp.y < 3f && hypot(b.x - rp.x, b.z - rp.z) < 0.7f) {
                        val isHead = rng.nextFloat() < if (b.headshotBias) 0.42f else 0.22f
                        val dmg = (b.damage * (if (isHead) 1.65f else 1f)).toInt().coerceIn(1, 150)
                        dead = true
                        for (k in 0 until 5) {
                            spawnParticleLocked(
                                ParticleFx(
                                    x = b.x, y = b.y, z = b.z,
                                    vx = r(-2.6f, 2.6f), vy = r(0.8f, 3.2f), vz = r(-2.6f, 2.6f),
                                    maxAge = 0.34f, size = 0.12f, kind = 1, colorHex = "#cc1414", gravity = 9f
                                )
                            )
                        }
                        hitmarkerTimer = 0.24f
                        hitmarkerHeadshot = isHead
                        enqueueSoundLocked(if (isHead) SfxType.HEADSHOT else SfxType.HITMARKER)
                        enqueueSoundLocked(SfxType.FLESH_HIT)
                        val wName = GameCatalog.WEAPONS[player.weaponId].name
                        if (outgoingHits.size < 16) {
                            outgoingHits.addLast(PendingPvpHit(rp.uid, dmg, isHead, wName))
                        }
                        if (rp.hp - dmg <= 0f) {
                            kills++
                            killFeed.add(0, KillFeedEntry("${player.name} [$wName] ➔ ${rp.displayName}", isPlayer = true))
                            if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
                        }
                        break
                    }
                }
            }
            if (dead) bullets.removeAt(i)
        }
    }

    private fun checkMatchEndLocked() {
        if (matchEnded) return
        if (config.mode == "arena") {
            if (kills >= 20) {
                matchEnded = true
                matchWon = true
                finalRank = 1
            } else if (zone.timer <= 0f) {
                matchEnded = true
                matchWon = kills >= 5
                finalRank = if (matchWon) 1 else 2
            }
            return
        }
        val aliveRemote = remotePlayers.count { it.alive }
        if (player.dead) {
            matchEnded = true
            matchWon = false
            finalRank = bots.count { !it.dead } + aliveRemote + 1
        } else if (bots.all { it.dead } && (remotePlayers.isEmpty() || aliveRemote == 0)) {
            if (!config.isOnlineRoom || matchTime > 12f) {
                matchEnded = true
                matchWon = true
                finalRank = 1
            }
        }
    }

    private fun updateCameraLocked(dt: Float) {
        val spec = GameCatalog.gunVisualSpec(player.weaponId)
        val w = GameCatalog.WEAPONS[player.weaponId]
        val targetFov = when {
            drivingCar != null -> 74f
            aiming -> when (spec.scopeType) {
                "s" -> 20f
                "h" -> 38f
                "r" -> 44f
                else -> 50f
            }
            w.zoom -> if (firstPerson) 28f else 36f
            else -> 70f
        }
        camFov += (targetFov - camFov) * min(1f, dt * 8f)

        val effectivePitch = (pitch - recoilPitch).coerceIn(-0.42f, 0.72f)
        val effYaw = player.yaw + recoilYaw
        val fx = sin(effYaw)
        val fz = cos(effYaw)
        val rx = -cos(effYaw)
        val rz = sin(effYaw)
        val dist = when {
            drivingCar != null -> 9f
            aiming -> 2.3f
            w.zoom -> 3.4f
            else -> 5.5f
        }
        val py = player.y
        val eyeY = py + when {
            player.prone -> 0.42f
            player.crouching -> 1.25f
            else -> 1.72f
        }
        val lean = leanInput.coerceIn(-1f, 1f) * 1.1f
        val isF1 = (firstPerson || (aiming && spec.scopeType == "s")) && drivingCar == null
        val shakeX = if (cameraShake > 0.005f) sin(matchTime * 65f) * cameraShake * 0.14f else 0f
        val shakeY = if (cameraShake > 0.005f) cos(matchTime * 53f) * cameraShake * 0.11f else 0f

        if (isF1) {
            camX = player.x + fx * 0.28f + rx * lean + shakeX
            camY = eyeY + shakeY
            camZ = player.z + fz * 0.28f + rz * lean
        } else {
            val shoulderOffset = if (aiming) 0.52f else 0.88f
            val camHeight = py + when {
                drivingCar != null -> 3.4f
                player.prone -> 1.2f
                player.crouching -> 1.85f
                else -> 2.45f
            }
            camX = player.x - fx * dist + rx * (shoulderOffset + lean) + shakeX
            camY = camHeight + effectivePitch * 3f + shakeY
            camZ = player.z - fz * dist + rz * (shoulderOffset + lean)
        }
        lookAtX = player.x + fx * 20f + rx * lean + shakeX * 0.5f
        lookAtY = (if (isF1) eyeY else 1.5f + py) - effectivePitch * 6.5f + shakeY * 0.5f
        lookAtZ = player.z + fz * 20f + rz * lean
        camRoll = -lean * 0.12f + shakeX * 0.08f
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
        for (rp in remotePlayers) {
            if (!rp.alive) continue
            val dx = rp.x - player.x
            val dz = rp.z - player.z
            val d = hypot(dx, dz)
            if (d > range) continue
            val a = abs(wrapAngle(atan2(dx, dz) - player.yaw))
            if (a < cone && a < bestAngle) {
                bestAngle = a
                best = Combatant(rp.x, rp.y, rp.z, colorA = "#00f0ff", colorB = "#111111")
            }
        }
        return best
    }

    private fun sfxForWeapon(weaponId: Int): Int {
        val spec = GameCatalog.gunVisualSpec(weaponId)
        if (spec.suppressed) return SfxType.SHOT_SUPPRESSED
        return when (weaponId) {
            in 0..5 -> SfxType.SHOT_PISTOL
            in 6..11 -> SfxType.SHOT_SMG
            in 20..25 -> SfxType.SHOT_SHOTGUN
            in 26..33 -> SfxType.SHOT_SNIPER
            else -> SfxType.SHOT_AR
        }
    }

    private fun fireWeaponLocked(e: Combatant, isPlayer: Boolean, botIndex: Int) {
        if (e.cooldown > 0f || e.reloadingTimer > 0f) return
        val w = GameCatalog.WEAPONS[e.weaponId]
        val spec = GameCatalog.gunVisualSpec(e.weaponId)
        if (isPlayer) {
            if (e.magAmmo <= 0) {
                if (e.ammo > 0) {
                    e.reloadingTimer = 1.35f
                    enqueueSoundLocked(SfxType.RELOAD)
                } else if (emptyClickCooldown <= 0f) {
                    emptyClickCooldown = 0.35f
                    enqueueSoundLocked(SfxType.EMPTY_CLICK)
                }
                return
            }
            e.magAmmo--
            e.healingTimer = 0f
            enqueueSoundLocked(sfxForWeapon(e.weaponId))
        } else {
            val dToPlayer = hypot(e.x - player.x, e.z - player.z)
            if (dToPlayer < 45f && rng.nextFloat() < 0.35f) {
                enqueueSoundLocked(sfxForWeapon(e.weaponId))
            }
        }

        val df = config.difficulty.coerceIn(0, 2)
        val botRateMul = floatArrayOf(1.8f, 1.2f, 0.9f)[df]
        val botDmgMul = floatArrayOf(0.7f, 1f, 1.2f)[df]
        e.cooldown = w.cooldown * (if (!isPlayer) botRateMul else 1f)
        e.kick = 0.16f
        e.muzzleFlashTimer = 0.085f

        val bulletSpeed = when (e.weaponId) {
            in 26..33 -> 220f
            in 12..19, in 34..48 -> 180f
            else -> 150f
        }
        val upFactor = if (isPlayer) {
            GameCatalog.upgradeDamageMultiplier(config.weaponSkinId, config.upgrades)
        } else 1f
        val dmg = w.damage * (if (!isPlayer) botDmgMul else 1f) * upFactor

        // Realistic stance & ADS recoil/spread scaling
        val stanceScale = when {
            e.prone -> 0.52f
            e.crouching -> 0.72f
            else -> 1f
        }
        val adsScale = if (isPlayer && aiming) 0.42f else 1f
        val spreadScale = stanceScale * adsScale + (if (isPlayer) crosshairBloom * 0.45f else 0f)

        val shootYaw = if (isPlayer) e.yaw + recoilYaw else e.yaw
        val verticalPitch = if (isPlayer) -(pitch - recoilPitch) * 0.28f else 0f
        val muzzleHeight = (if (e.prone) 0.40f else if (e.crouching) 1.05f else 1.42f) + e.y

        for (i in 0 until w.pellets) {
            val a = shootYaw + r(-w.spread * spreadScale, w.spread * spreadScale)
            val vy = bulletSpeed * verticalPitch + r(-1.5f, 1.5f) * spreadScale
            bullets.add(
                BulletEntity(
                    x = e.x + sin(e.yaw) * 0.85f,
                    y = muzzleHeight,
                    z = e.z + cos(e.yaw) * 0.85f,
                    vx = sin(a) * bulletSpeed,
                    vy = vy,
                    vz = cos(a) * bulletSpeed,
                    yaw = a,
                    speed = bulletSpeed,
                    life = w.range / bulletSpeed,
                    damage = dmg,
                    ownerIsPlayer = isPlayer,
                    ownerBotIndex = botIndex,
                    headshotBias = isPlayer && aiming
                )
            )
        }

        // Eject spinning brass casing + subtle barrel smoke near player
        if (isPlayer || hypot(e.x - player.x, e.z - player.z) < 35f) {
            val rightX = -cos(e.yaw)
            val rightZ = sin(e.yaw)
            spawnParticleLocked(
                ParticleFx(
                    x = e.x + sin(e.yaw) * 0.45f + rightX * 0.22f,
                    y = muzzleHeight,
                    z = e.z + cos(e.yaw) * 0.45f + rightZ * 0.22f,
                    vx = rightX * r(1.8f, 3.2f) + r(-0.4f, 0.4f),
                    vy = r(2.0f, 3.6f),
                    vz = rightZ * r(1.8f, 3.2f) + r(-0.4f, 0.4f),
                    maxAge = 0.55f,
                    size = 0.045f,
                    kind = 0,
                    colorHex = "#e5b94c",
                    emissiveHex = "#553b00",
                    gravity = 13f
                )
            )
            if (!spec.suppressed) {
                spawnParticleLocked(
                    ParticleFx(
                        x = e.x + sin(e.yaw) * 1.05f,
                        y = muzzleHeight + 0.03f,
                        z = e.z + cos(e.yaw) * 1.05f,
                        vx = sin(e.yaw) * 1.6f + r(-0.4f, 0.4f),
                        vy = r(0.35f, 0.9f),
                        vz = cos(e.yaw) * 1.6f + r(-0.4f, 0.4f),
                        maxAge = 0.28f,
                        size = 0.14f,
                        kind = 3,
                        colorHex = "#c7c5c0",
                        gravity = -0.8f
                    )
                )
            }
        }

        if (isPlayer) {
            val kickStrength = when (e.weaponId) {
                in 26..33 -> 0.085f
                in 20..25 -> 0.095f
                in 6..11 -> 0.022f
                else -> 0.036f
            } * stanceScale * (if (aiming) 0.72f else 1f)
            recoilPitch = (recoilPitch + kickStrength).coerceAtMost(0.24f)
            recoilYaw = (recoilYaw + r(-kickStrength * 0.35f, kickStrength * 0.35f)).coerceIn(-0.08f, 0.08f)
            crosshairBloom = (crosshairBloom + kickStrength * 9f).coerceAtMost(1.35f)
            cameraShake = max(cameraShake, kickStrength * 2.2f)
        }

        if (isPlayer && e.magAmmo <= 0 && e.ammo > 0) {
            e.reloadingTimer = 1.35f
            enqueueSoundLocked(SfxType.RELOAD)
        }
    }

    private fun killCombatantLocked(
        e: Combatant,
        byPlayer: Boolean,
        killerName: String = "",
        weaponName: String = "",
        headshot: Boolean = false
    ) {
        if (e.dead) return
        e.dead = true
        if (byPlayer && e !== player) kills++
        addLootLocked(e.x, e.z, if (e.weaponId > 0) e.weaponId else -1)
        val hsTag = if (headshot) " 🎯" else ""
        val feedText = "$killerName [$weaponName$hsTag] ➔ ${e.name}"
        killFeed.add(0, KillFeedEntry(feedText, isPlayer = byPlayer || e === player))
        if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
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
        val aliveCount = (if (!player.dead) 1 else 0) + bots.count { !it.dead } + remotePlayers.count { it.alive }
        val nearCar = cars.any { hypot(it.x - player.x, it.z - player.z) < 4.5f }
        val wPrimary = GameCatalog.WEAPONS[player.weaponId]
        val wSpec = GameCatalog.gunVisualSpec(player.weaponId)
        val wSec = if (player.secondaryWeaponId >= 0) GameCatalog.WEAPONS[player.secondaryWeaponId].name else null
        val hint = when {
            player.dead && config.mode == "arena" -> "⚡ مولد الإحياء يعيدك للمعركة خلال ثوانٍ..."
            player.inPlane -> "🪂 اضغط زر النزول عشان تنط من الطيارة"
            player.freefalling && !player.parachuteOpen -> "اضغط 🪂 لفتح الباراشوت"
            player.reloadingTimer > 0f -> "🔄 جاري إعادة التعمير..."
            player.healingTimer > 0f -> "🩹 جاري العلاج..."
            else -> ""
        }
        val nearby = if (player.inPlane || player.freefalling || player.dead) {
            emptyList()
        } else {
            loot.asSequence()
                .map { it to hypot(it.x - player.x, it.z - player.z) }
                .filter { it.second < 6f }
                .sortedBy { it.second }
                .take(5)
                .map { (item, _) ->
                    val label = when (item.kind) {
                        -1 -> "🩹 حقيبة إسعاف"
                        -2 -> "📦 ذخيرة ×45"
                        -3 -> "🎁 صندوق الإمداد النادر"
                        else -> "🔫 ${GameCatalog.WEAPONS[item.kind].name}"
                    }
                    NearbyLootUi(item.id, item.kind, label)
                }
                .toList()
        }

        val yawDeg = (((Math.toDegrees(player.yaw.toDouble()).toFloat() % 360f) + 360f) % 360f)
        val drop = supplyDrop

        HudSnapshot(
            aliveCount = aliveCount,
            kills = kills,
            zoneTimerSec = max(0, zone.timer.toInt()),
            hp = max(0f, player.hp),
            magAmmo = player.magAmmo,
            magSize = weaponMagSize(player.weaponId),
            ammo = player.ammo,
            reloading = player.reloadingTimer > 0f,
            medkits = player.medkits,
            healingProgress = if (player.healingTimer > 0f) (1f - player.healingTimer / 1.6f).coerceIn(0f, 1f) else 0f,
            primaryWeaponName = wPrimary.name,
            primaryScopeType = wSpec.scopeType ?: "i",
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
            prone = player.prone,
            aiming = aiming,
            targetLocked = targetLocked,
            hitmarkerActive = hitmarkerTimer > 0f,
            hitmarkerHeadshot = hitmarkerHeadshot,
            damageFlash = max(damageFlash * 2f, if (player.hp < 35f && !player.dead) 0.5f else 0f),
            grenadeCooldown = player.grenadeCooldown,
            playerYawDeg = yawDeg,
            fps = currentFps,
            nearbyLoot = nearby,
            killFeed = killFeed.map { it.copy() },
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
                cars = cars.map { MinimapCar(it.x, it.z) },
                supplyDropX = drop?.takeIf { !it.opened }?.x,
                supplyDropZ = drop?.takeIf { !it.opened }?.z
            ),
            matchEnded = matchEnded,
            matchWon = matchWon,
            finalRank = finalRank,
            finalKills = kills,
            finalWeaponUsed = wPrimary.name,
            remotePlayerCount = remotePlayers.count { it.alive },
            isArenaMode = config.mode == "arena",
            arenaTimeLeftSec = if (config.mode == "arena") max(0, zone.timer.toInt()) else 0,
            crosshairBloom = crosshairBloom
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

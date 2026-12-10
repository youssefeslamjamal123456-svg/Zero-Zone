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
import kotlin.math.sqrt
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
    val kind: Int, // 0=tree, 1=rock, 2=building, 3=container, 4=sandbag barrier, 5=watchtower, 6=wild bush
    val colorHex: String,
    val rotY: Float = 0f,
    val rotX: Float = 0f,
    val width: Float = 0f,
    val y: Float = 0f
)

data class MountainProp(val x: Float, val z: Float, val r: Float, val h: Float)
data class GrassProp(val x: Float, val z: Float, val scale: Float, val rx: Float, val ry: Float, val rz: Float)

data class CarEntity(
    var x: Float,
    var z: Float,
    var yaw: Float = 0f,
    val colorHex: String,
    var groundY: Float = 0f
)

data class LootItem(
    val id: Int,
    val x: Float,
    val z: Float,
    val kind: Int, // -12=smoke, -11=attach, -10=booster, -9=scope, -8=bag, -7=vest, -6=helmet, -5=death crate, -4=coins, -3=airdrop, -2=ammo, -1=medkit, >=0=weaponId
    val rotY: Float,
    val storedWeaponId: Int = 0,
    val storedCoins: Int = 0,
    val groundY: Float = 0f
)

data class VendingMachineEntity(
    val id: Int,
    val x: Float,
    val z: Float,
    val label: String,
    val groundY: Float = 0f
)

data class SmokeCloudEntity(
    val x: Float,
    val y: Float,
    val z: Float,
    var timer: Float = 12f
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
    var prevX: Float = x,
    var prevY: Float = y,
    var prevZ: Float = z,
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
    val colorHex: String,
    val isSmoke: Boolean = false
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
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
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
    var armor: Float = 0f,
    var helmetLevel: Int = 0,
    var helmetDurability: Float = 0f,
    var vestLevel: Int = 0,
    var vestDurability: Float = 0f,
    var backpackLevel: Int = 0,
    var equippedScope: Int = 0,
    var ownedScopesMask: Int = 1,
    var hasCompensator: Boolean = false,
    var hasExtendedMag: Boolean = false,
    var hasForegrip: Boolean = false,
    var boost: Float = 0f,
    var boosterTimer: Float = 0f,
    var energyDrinks: Int = 1,
    var painkillers: Int = 0,
    var fragGrenades: Int = 2,
    var smokeGrenades: Int = 1,
    var selectedThrowable: Int = 0,
    var matchCoins: Int = 60,
    var healingTimer: Float = 0f,
    var grenadeCooldown: Float = 0f,
    var walkPhase: Float = 0f,
    var moveSpeed: Float = 0f,
    var leanAmount: Float = 0f,
    var stanceHeight: Float = 1.72f,
    var landingDip: Float = 0f,
    var hitFlinch: Float = 0f,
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
    val vendingMachines: List<MinimapCar> = emptyList(),
    val deathCrates: List<MinimapCar> = emptyList(),
    val supplyDropX: Float? = null,
    val supplyDropZ: Float? = null
)

data class NearbyLootUi(val id: Int, val kind: Int, val label: String)

data class HudSnapshot(
    val aliveCount: Int = 30,
    val kills: Int = 0,
    val zoneTimerSec: Int = 20,
    val hp: Float = 100f,
    val armor: Float = 0f,
    val matchCoins: Int = 60,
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
    val nearVendingMachine: Boolean = false,
    val nearVendingLabel: String = "",
    val supplyDropActive: Boolean = false,
    val supplyDropLanded: Boolean = false,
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
    val crosshairBloom: Float = 0f,
    val helmetLevel: Int = 0,
    val vestLevel: Int = 0,
    val backpackLevel: Int = 0,
    val boost: Float = 0f,
    val boostersCount: Int = 0,
    val boosterProgress: Float = 0f,
    val equippedScope: Int = 0,
    val ownedScopesMask: Int = 1,
    val hasCompensator: Boolean = false,
    val hasExtendedMag: Boolean = false,
    val hasForegrip: Boolean = false,
    val fragCount: Int = 0,
    val smokeCount: Int = 0,
    val selectedThrowable: Int = 0,
    val damageDirDeg: Float = 0f,
    val damageDirAlpha: Float = 0f,
    val killBannerTitle: String = "",
    val killBannerSub: String = "",
    val killBannerAlpha: Float = 0f,
    val killBannerHeadshot: Boolean = false,
    val killStreak: Int = 0,
    val lastHitDamage: Int = 0,
    val playerSpeed: Float = 0f
)

class BotRenderData(
    var x: Float = 0f, var y: Float = 0f, var z: Float = 0f, var yaw: Float = 0f,
    var weaponId: Int = 0, var walkPhase: Float = 0f, var moveSpeed: Float = 0f,
    var reloading: Boolean = false, var freefalling: Boolean = false,
    var kick: Float = 0f, var muzzleFlash: Boolean = false,
    var landingDip: Float = 0f, var hitFlinch: Float = 0f, var crouching: Boolean = false,
    var colorA: String = "#566246", var colorB: String = "#262a26"
)

class RemoteRenderData(
    var x: Float = 0f, var y: Float = 0f, var z: Float = 0f, var yaw: Float = 0f,
    var targetX: Float = 0f, var targetZ: Float = 0f,
    var charSkinId: String = "c0", var weaponId: Int = 0,
    var walkPhase: Float = 0f, var crouching: Boolean = false, var prone: Boolean = false,
    var firing: Boolean = false, var kick: Float = 0f
)

class CarRenderData(var x: Float = 0f, var z: Float = 0f, var groundY: Float = 0f, var yaw: Float = 0f, var colorHex: String = "#556648")
class LootRenderData(var x: Float = 0f, var z: Float = 0f, var groundY: Float = 0f, var rotY: Float = 0f, var kind: Int = 0, var storedWeaponId: Int = 0)
class BulletRenderData(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f, var vx: Float = 0f, var vy: Float = 0f, var vz: Float = 0f, var yaw: Float = 0f)
class ParticleRenderData(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f, var age: Float = 0f, var maxAge: Float = 0.4f, var size: Float = 0.1f, var kind: Int = 0, var colorHex: String = "#ffffff", var emissiveHex: String = "#000000")
class GrenadeRenderData(var x: Float = 0f, var z: Float = 0f, var timer: Float = 0f, var colorHex: String = "#384434")
class ExplosionRenderData(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f, var age: Float = 0f, var maxAge: Float = 0.72f)
class SmokeRenderData(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f, var timer: Float = 12f)

class RenderFrameSnapshot {
    var valid = false
    var mapIndex = 0
    var grassGeneration = 0
    var charSkinId = "c0"
    var weaponSkinId = "w0"
    var planeSkinId = "a0"
    var camFov = 70f
    var camX = 0f; var camY = 3f; var camZ = 0f
    var lookAtX = 0f; var lookAtY = 1.6f; var lookAtZ = 10f
    var camRoll = 0f

    var px = 0f; var py = 0f; var pz = 0f; var pyaw = 0f
    var pColorA = "#3b6ea5"; var pColorB = "#2a4a70"
    var pWeaponId = 0; var pWalkPhase = 0f; var pMoveSpeed = 0f
    var pLeanAmount = 0f; var pReloading = false; var pFreefalling = false
    var pParachuteOpen = false; var pInPlane = false; var pDead = false
    var pCrouching = false; var pProne = false; var pAiming = false
    var pFirstPerson = false; var pDriving = false
    var pKick = 0f; var pMuzzleFlash = false; var pLandingDip = 0f; var pHitFlinch = 0f
    var pHelmetLevel = 0; var pVestLevel = 0; var pBackpackLevel = 0
    var pEquippedScope = 0

    var zoneX = 150f; var zoneZ = 150f; var zoneR = 200f
    var hasSupplyDrop = false; var dropX = 0f; var dropY = 0f; var dropZ = 0f
    var dropLanded = false; var dropOpened = false

    var obstacles: List<Obstacle> = emptyList()
    var mountains: List<MountainProp> = emptyList()
    var vendingMachines: List<VendingMachineEntity> = emptyList()

    val cars = ArrayList<CarRenderData>(16)
    var carCount = 0
    val bots = ArrayList<BotRenderData>(48)
    var botCount = 0
    val remotes = ArrayList<RemoteRenderData>(20)
    var remoteCount = 0
    val loot = ArrayList<LootRenderData>(380)
    var lootCount = 0
    val bullets = ArrayList<BulletRenderData>(64)
    var bulletCount = 0
    val particles = ArrayList<ParticleRenderData>(160)
    var particleCount = 0
    val grenades = ArrayList<GrenadeRenderData>(12)
    var grenadeCount = 0
    val explosions = ArrayList<ExplosionRenderData>(12)
    var explosionCount = 0
    val smokeClouds = ArrayList<SmokeRenderData>(12)
    var smokeCount = 0
}

class BattleSimulation {
    private val mapSize = GameCatalog.MAP_SIZE
    private val rng = Random(System.currentTimeMillis())

    @Volatile var active = false
    @Volatile var paused = false
    @Volatile var grassGeneration = 0
    @Volatile var config: MatchConfig = MatchConfig(
        mapIndex = 0, difficulty = 1, startWeaponId = 0, perkIndex = 0,
        charSkinId = "c0", weaponSkinId = "w0", planeSkinId = "a0", grenadeSkinId = "",
        upgrades = emptyMap(), settings = GameSettings()
    )

    val lock = Any()
    private val inputLock = Any()
    var obstacles = ArrayList<Obstacle>()
    private val obstacleGridSize = 15
    private val obstacleCellSize = 20f
    private val obstacleGrid = Array(obstacleGridSize * obstacleGridSize) { ArrayList<Obstacle>(6) }
    var mountains = ArrayList<MountainProp>()
    var grass = ArrayList<GrassProp>()
    var cars = ArrayList<CarEntity>()
    var loot = ArrayList<LootItem>()
    var vendingMachines = ArrayList<VendingMachineEntity>()
    private var cachedMinimapCars: List<MinimapCar> = emptyList()
    private var cachedMinimapVms: List<MinimapCar> = emptyList()
    private var cachedDeathCrates: List<MinimapCar> = emptyList()
    private var minimapCarsDirty = true
    private var minimapDeathCratesDirty = true
    var bots = ArrayList<Combatant>()
    var remotePlayers = ArrayList<RemotePlayerEntity>()
    var bullets = ArrayList<BulletEntity>()
    var grenades = ArrayList<GrenadeEntity>()
    var smokeClouds = ArrayList<SmokeCloudEntity>()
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
    private var smoothShoulder = 0.85f
    private var smoothCamDist = 5.4f
    private var carSpeed = 0f
    private var damageSourceAngle = 0f
    private var damageSourceTimer = 0f

    private var lootSeqId = 0
    private var kills = 0
    private var killStreak = 0
    private var killStreakWindow = 0f
    private var killBannerTitle = ""
    private var killBannerSub = ""
    private var killBannerTimer = 0f
    private var killBannerHeadshot = false
    private var lastHitDamage = 0
    private var carDustTimer = 0f
    private var damageFlash = 0f
    private var hitmarkerTimer = 0f
    private var hitmarkerHeadshot = false
    private var matchTime = 0f
    private var nextSupplyDropTime = 12f
    private var matchEnded = false
    private var matchWon = false
    private var finalRank = 1
    private var targetLocked = false
    @Volatile private var currentFps = 60

    fun weaponMagSize(weaponId: Int, extendedMag: Boolean = false): Int {
        val base = when (weaponId) {
            in 0..5 -> 15
            in 6..11 -> 35
            in 12..19 -> 30
            in 20..25 -> 6
            in 26..33 -> 8
            in 34..40 -> 75
            else -> 30
        }
        return if (extendedMag) (base * 1.45f).toInt().coerceAtLeast(base + 3) else base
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
                applyPlayerDamageLocked(h.damage.toFloat())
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

    private fun applyPlayerDamageLocked(rawDamage: Float, isHeadshot: Boolean = false) {
        var dmg = rawDamage * (if (config.perkIndex == 1) 0.8f else 1f)
        if (isHeadshot && player.helmetDurability > 0f) {
            val absorbPct = when (player.helmetLevel) {
                3 -> 0.55f
                2 -> 0.40f
                else -> 0.30f
            }
            val absorbed = min(player.helmetDurability, dmg * absorbPct)
            player.helmetDurability -= absorbed
            if (player.helmetDurability <= 0f) player.helmetLevel = 0
            dmg -= absorbed
        } else if (!isHeadshot && player.vestDurability > 0f) {
            val absorbPct = when (player.vestLevel) {
                3 -> 0.55f
                2 -> 0.40f
                else -> 0.30f
            }
            val absorbed = min(player.vestDurability, dmg * absorbPct)
            player.vestDurability -= absorbed
            if (player.vestDurability <= 0f) player.vestLevel = 0
            dmg -= absorbed
        } else if (player.armor > 0f) {
            val absorbed = min(player.armor, dmg * 0.40f)
            player.armor -= absorbed
            dmg -= absorbed
        }
        player.armor = max(0f, player.helmetDurability + player.vestDurability)
        player.hp -= dmg
    }

    private fun enqueueSoundLocked(sfx: Int) {
        if (soundQueue.size < 12) soundQueue.addLast(sfx)
    }

    fun addLookDelta(dx: Float, dy: Float) {
        synchronized(inputLock) {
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

            obstacles = ArrayList(520)
            mountains = ArrayList(34)
            grass = ArrayList(5400)
            cars = ArrayList(12)
            loot = ArrayList(360)
            vendingMachines = ArrayList(8)
            bots = ArrayList(40)
            remotePlayers = ArrayList(16)
            bullets = ArrayList(64)
            grenades = ArrayList(8)
            smokeClouds = ArrayList(8)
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
            damageSourceTimer = 0f
            hitmarkerTimer = 0f
            hitmarkerHeadshot = false
            matchTime = 0f
            nextSupplyDropTime = if (cfg.mode == "arena") 18f else 12f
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
            synchronized(inputLock) {
                lookDeltaX = 0f
                lookDeltaY = 0f
            }
            recoilPitch = 0f
            recoilYaw = 0f
            cameraShake = 0f
            crosshairBloom = 0f
            emptyClickCooldown = 0f
            camFov = 70f
            smoothShoulder = 0.85f
            smoothCamDist = 5.4f
            carSpeed = 0f
            minimapCarsDirty = true

            val mapIdx = cfg.mapIndex.coerceIn(0, 2)
            fun isNearRoad(x: Float, z: Float): Boolean = abs(x - 150f) < 5.5f || abs(z - 150f) < 5.5f

            for (i in 0 until 5400) {
                val gx = r(4f, mapSize - 4f)
                val gz = r(4f, mapSize - 4f)
                if (isNearRoad(gx, gz) || TerrainField.isWaterAt(gx, gz, mapIdx)) continue
                grass.add(
                    GrassProp(
                        x = gx,
                        z = gz,
                        scale = r(0.72f, 1.72f),
                        rx = r(-0.14f, 0.14f),
                        ry = r(0f, 6.28f),
                        rz = r(-0.14f, 0.14f)
                    )
                )
            }
            grassGeneration++

            for (i in 0 until 34) {
                val a = i / 34f * 6.28318f
                val d = mapSize * 0.78f + r(0f, 38f)
                val h = r(44f, 102f)
                mountains.add(
                    MountainProp(
                        x = mapSize * 0.5f + cos(a) * d,
                        z = mapSize * 0.5f + sin(a) * d,
                        r = r(30f, 56f),
                        h = h
                    )
                )
            }

            val treeProb = floatArrayOf(0.68f, 0.36f, 0.50f)[mapIdx]
            for (i in 0 until 250) {
                val x = r(6f, mapSize - 6f)
                val z = r(6f, mapSize - 6f)
                if (isNearRoad(x, z) || TerrainField.isWaterAt(x, z, mapIdx)) continue
                val gy = TerrainField.heightAt(x, z, mapIdx)
                if (rng.nextFloat() < treeProb) {
                    obstacles.add(Obstacle(x, z, 1.1f, 6.2f, 0, map.treeFoliageHex, rotY = r(0f, 6.28f), y = gy))
                } else {
                    val rad = r(1.3f, 2.8f)
                    obstacles.add(Obstacle(x, z, rad, rad * 1.55f, 1, map.rockHex, rotY = r(0f, 3f), rotX = r(0f, 3f), y = gy))
                }
            }

            // Dense wild shrubs for stealth & realistic foliage cover
            for (i in 0 until 145) {
                val x = r(8f, mapSize - 8f)
                val z = r(8f, mapSize - 8f)
                if (isNearRoad(x, z) || TerrainField.isWaterAt(x, z, mapIdx)) continue
                val gy = TerrainField.heightAt(x, z, mapIdx)
                obstacles.add(Obstacle(x, z, 0.25f, 1.45f, 6, map.treeFoliageHex, rotY = r(0f, 6.28f), width = r(1.1f, 1.8f), y = gy))
            }

            val bColors = arrayOf("#b4aa9a", "#929498", "#ba8464", "#828e9c")
            val containerColors = arrayOf("#964133", "#495843", "#395670", "#7d683b")
            for (place in GameCatalog.MAP_PLACES) {
                for (i in 0 until 6) {
                    val x = place.x + r(-22f, 22f)
                    val z = place.z + r(-22f, 22f)
                    if (isNearRoad(x, z)) continue
                    val gy = TerrainField.heightAt(x, z, mapIdx)
                    val w = r(5.5f, 9.2f)
                    val h = r(4.8f, 8.4f)
                    obstacles.add(Obstacle(x, z, w * 0.58f, h, 2, bColors[i % 4], width = w, y = gy))
                }
                // Military Shipping Containers & Guard Watchtower at each compound
                val cx = (place.x + r(-18f, 18f)).coerceIn(10f, mapSize - 10f)
                val cz = (place.z + r(-18f, 18f)).coerceIn(10f, mapSize - 10f)
                if (!isNearRoad(cx, cz)) {
                    val cgy = TerrainField.heightAt(cx, cz, mapIdx)
                    obstacles.add(Obstacle(cx, cz, 2.2f, 2.8f, 3, containerColors[rng.nextInt(4)], rotY = if (rng.nextBoolean()) 0f else 1.57f, width = 6.2f, y = cgy))
                }
                val wx = (place.x + r(-16f, 16f)).coerceIn(10f, mapSize - 10f)
                val wz = (place.z + r(-16f, 16f)).coerceIn(10f, mapSize - 10f)
                if (!isNearRoad(wx, wz)) {
                    val wgy = TerrainField.heightAt(wx, wz, mapIdx)
                    obstacles.add(Obstacle(wx, wz, 1.6f, 6.2f, 5, "#6b543b", width = 3.1f, y = wgy))
                }
            }

            // Roadside tactical Sandbag Barricades & Concrete Barriers for realistic gunfights
            for (i in 0 until 26) {
                val alongX = i % 2 == 0
                val bx = if (alongX) r(24f, mapSize - 24f) else (150f + if (rng.nextBoolean()) 6.8f else -6.8f)
                val bz = if (alongX) (150f + if (rng.nextBoolean()) 6.8f else -6.8f) else r(24f, mapSize - 24f)
                val bgy = TerrainField.heightAt(bx, bz, mapIdx)
                obstacles.add(
                    Obstacle(
                        x = bx,
                        z = bz,
                        r = 1.45f,
                        h = 1.25f,
                        kind = 4,
                        colorHex = if (i % 3 == 0) "#85888a" else "#9c8a66",
                        rotY = if (alongX) 0f else 1.57f,
                        width = 3.8f,
                        y = bgy
                    )
                )
            }

            val isArena = cfg.mode == "arena"
            val charSkin = GameCatalog.findSkin(cfg.charSkinId)
            val secId = if (cfg.startWeaponId == 0) 6 else 0
            val startX = if (isArena) 122f else 5f
            val startZ = if (isArena) 150f else mapSize * 0.5f + r(-60f, 60f)
            val startY = if (isArena) TerrainField.heightAt(startX, startZ, mapIdx) else 120f
            val startSpec = GameCatalog.gunVisualSpec(cfg.startWeaponId)
            val initScopeMask = when {
                GameCatalog.WEAPONS[cfg.startWeaponId].zoom || startSpec.scopeType == "s" -> 1 or (1 shl 3) or (1 shl 4)
                isArena || startSpec.scopeType == "r" || startSpec.scopeType == "h" -> 1 or (1 shl 1) or (1 shl 2)
                else -> 1 or (1 shl 1)
            }
            val initScope = when {
                GameCatalog.WEAPONS[cfg.startWeaponId].zoom || startSpec.scopeType == "s" -> 4
                isArena -> 1
                else -> 0
            }
            val initVestLv = if (isArena) 2 else 0
            val initHelmetLv = if (isArena) 2 else 0
            val initVestHp = if (isArena) 160f else 0f
            val initHelmHp = if (isArena) 140f else 0f

            player = Combatant(
                x = startX,
                y = startY,
                z = startZ,
                yaw = if (isArena) 1.57f else 0f,
                hp = 100f,
                weaponId = cfg.startWeaponId,
                secondaryWeaponId = secId,
                magAmmo = weaponMagSize(cfg.startWeaponId),
                secondaryMagAmmo = weaponMagSize(secId),
                inPlane = !isArena,
                ammo = if (isArena) 320 else 150,
                medkits = if (isArena) 3 else 2,
                armor = initVestHp + initHelmHp,
                helmetLevel = initHelmetLv,
                helmetDurability = initHelmHp,
                vestLevel = initVestLv,
                vestDurability = initVestHp,
                backpackLevel = if (isArena) 2 else 1,
                equippedScope = initScope,
                ownedScopesMask = initScopeMask,
                energyDrinks = if (isArena) 2 else 1,
                painkillers = if (isArena) 1 else 0,
                fragGrenades = 2,
                smokeGrenades = 2,
                matchCoins = if (isArena) 100 else 60,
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
                val by = if (isArena) TerrainField.heightAt(bx, bz, mapIdx) else r(50f, 115f)
                bots.add(
                    Combatant(
                        x = bx,
                        y = by,
                        z = bz,
                        weaponId = w,
                        magAmmo = weaponMagSize(w),
                        helmetLevel = if (rng.nextFloat() < 0.55f) 1 + rng.nextInt(2) else 0,
                        vestLevel = if (rng.nextFloat() < 0.6f) 1 + rng.nextInt(2) else 0,
                        backpackLevel = if (rng.nextFloat() < 0.5f) 1 else 0,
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

            for (i in 0 until 130) {
                addLootLocked(r(5f, mapSize - 5f), r(5f, mapSize - 5f), if (rng.nextFloat() < 0.3f) -1 else 1 + rng.nextInt(48))
            }
            for (place in GameCatalog.MAP_PLACES) {
                for (i in 0 until 10) {
                    addLootLocked(place.x + r(-25f, 25f), place.z + r(-25f, 25f), if (rng.nextFloat() < 0.28f) -1 else 1 + rng.nextInt(48))
                }
                // Spawn PUBG Helmets, Vests, Backpacks, Scopes, Boosters, Attachments & Smokes at compounds
                addLootLocked(place.x + r(-14f, 14f), place.z + r(-14f, 14f), -6, storedWeaponId = 1 + rng.nextInt(3))
                addLootLocked(place.x + r(-14f, 14f), place.z + r(-14f, 14f), -7, storedWeaponId = 1 + rng.nextInt(3))
                addLootLocked(place.x + r(-14f, 14f), place.z + r(-14f, 14f), -8, storedWeaponId = 1 + rng.nextInt(3))
                addLootLocked(place.x + r(-16f, 16f), place.z + r(-16f, 16f), -9, storedWeaponId = 1 + rng.nextInt(4))
                addLootLocked(place.x + r(-14f, 14f), place.z + r(-14f, 14f), -10, storedWeaponId = rng.nextInt(2))
                addLootLocked(place.x + r(-15f, 15f), place.z + r(-15f, 15f), -11, storedWeaponId = rng.nextInt(3))
                addLootLocked(place.x + r(-15f, 15f), place.z + r(-15f, 15f), -12)
            }
            for (i in 0 until 24) {
                addLootLocked(r(12f, mapSize - 12f), r(12f, mapSize - 12f), -6, storedWeaponId = 1 + rng.nextInt(3))
                addLootLocked(r(12f, mapSize - 12f), r(12f, mapSize - 12f), -7, storedWeaponId = 1 + rng.nextInt(3))
                addLootLocked(r(12f, mapSize - 12f), r(12f, mapSize - 12f), -9, storedWeaponId = 1 + rng.nextInt(4))
                addLootLocked(r(12f, mapSize - 12f), r(12f, mapSize - 12f), -10, storedWeaponId = rng.nextInt(2))
                addLootLocked(r(12f, mapSize - 12f), r(12f, mapSize - 12f), -11, storedWeaponId = rng.nextInt(3))
                addLootLocked(r(12f, mapSize - 12f), r(12f, mapSize - 12f), -12)
            }
            for (i in 0 until 55) {
                addLootLocked(r(5f, mapSize - 5f), r(5f, mapSize - 5f), -2)
            }
            // Ground Field Coins (عملات ميدان لشراء المعدات والذخيرة من ماكينات الشراء)
            for (i in 0 until 42) {
                val cx = r(10f, mapSize - 10f)
                val cz = r(10f, mapSize - 10f)
                if (!TerrainField.isWaterAt(cx, cz, mapIdx)) {
                    addLootLocked(cx, cz, -4, storedCoins = 25 + rng.nextInt(30))
                }
            }
            // Field Vending Machines at crossroads & compounds
            vendingMachines.add(
                VendingMachineEntity(1, 159f, 141f, "ماكينة التقاطع الرئيسي", TerrainField.heightAt(159f, 141f, mapIdx))
            )
            GameCatalog.MAP_PLACES.forEachIndexed { idx, place ->
                val vx = (place.x + if (idx % 2 == 0) 9.5f else -9.5f).coerceIn(12f, mapSize - 12f)
                val vz = (place.z + if (idx % 2 == 0) -9.5f else 9.5f).coerceIn(12f, mapSize - 12f)
                if (!TerrainField.isWaterAt(vx, vz, mapIdx)) {
                    vendingMachines.add(VendingMachineEntity(idx + 2, vx, vz, "ماكينة ${place.name}", TerrainField.heightAt(vx, vz, mapIdx)))
                    addLootLocked(vx + 2.2f, vz + 1.5f, -4, storedCoins = 35)
                }
            }

            val carColors = arrayOf("#556648", "#35587a", "#b84433", "#c8962e", "#d6d4cc", "#2a2d30")
            for (i in 0 until 12) {
                val cx = r(10f, mapSize - 10f)
                val cz = r(10f, mapSize - 10f)
                cars.add(CarEntity(cx, cz, r(0f, 6.28f), carColors[i % 6], TerrainField.heightAt(cx, cz, mapIdx)))
            }

            zone = if (isArena) {
                ZoneState(mapSize * 0.5f, mapSize * 0.5f, 70f, 70f, mapSize * 0.5f, mapSize * 0.5f, 150f, 0)
            } else {
                ZoneState(mapSize * 0.5f, mapSize * 0.5f, 200f, 200f, mapSize * 0.5f, mapSize * 0.5f, 20f, 0)
            }
            for (cell in obstacleGrid) cell.clear()
            for (o in obstacles) {
                val pad = o.r + 1.5f
                val gx0 = ((o.x - pad) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                val gx1 = ((o.x + pad) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                val gz0 = ((o.z - pad) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                val gz1 = ((o.z + pad) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                for (gz in gz0..gz1) {
                    for (gx in gx0..gx1) {
                        obstacleGrid[gz * obstacleGridSize + gx].add(o)
                    }
                }
            }
            cachedMinimapVms = vendingMachines.map { MinimapCar(it.x, it.z) }
            cachedMinimapCars = cars.map { MinimapCar(it.x, it.z) }
            minimapCarsDirty = false
            paused = false
            active = true
        }
    }

    private fun addLootLocked(x: Float, z: Float, kind: Int, storedWeaponId: Int = 0, storedCoins: Int = 0) {
        val lx = x.coerceIn(2f, mapSize - 2f)
        val lz = z.coerceIn(2f, mapSize - 2f)
        loot.add(
            LootItem(
                id = ++lootSeqId,
                x = lx,
                z = lz,
                kind = kind,
                rotY = r(0f, 6.28f),
                storedWeaponId = storedWeaponId,
                storedCoins = storedCoins,
                groundY = TerrainField.heightAt(lx, lz, config.mapIndex)
            )
        )
        if (kind == -5) minimapDeathCratesDirty = true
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
            val groundY = TerrainField.heightAt(player.x, player.z, config.mapIndex)
            if (drivingCar == null && player.y <= groundY + 0.14f) {
                val nearLowBarrier = obstacles.any { o -> o.kind == 4 && hypot(o.x - player.x, o.z - player.z) < 2.6f }
                player.vy = if (nearLowBarrier) 9.6f else 8.8f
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

    fun cycleScope() {
        synchronized(lock) {
            if (!active || paused || player.dead) return
            val mask = player.ownedScopesMask or 1
            for (step in 1..5) {
                val candidate = (player.equippedScope + step) % 5
                if ((mask and (1 shl candidate)) != 0) {
                    player.equippedScope = candidate
                    enqueueSoundLocked(SfxType.PICKUP)
                    return
                }
            }
        }
    }

    fun useBooster() {
        synchronized(lock) {
            if (!active || paused || player.dead || player.inPlane || player.freefalling) return
            if ((player.energyDrinks <= 0 && player.painkillers <= 0) || player.boosterTimer > 0f || player.boost >= 98f) return
            player.boosterTimer = if (player.painkillers > 0) 1.4f else 1.1f
            player.healingTimer = 0f
            player.aiming = false
            aiming = false
        }
    }

    fun toggleThrowableType() {
        synchronized(lock) {
            player.selectedThrowable = if (player.selectedThrowable == 0) 1 else 0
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
            val maxMag = weaponMagSize(player.weaponId, player.hasExtendedMag)
            if (player.reloadingTimer > 0f || player.magAmmo >= maxMag || player.ammo <= 0) return
            player.reloadingTimer = if (player.hasExtendedMag) 0.95f else 1.35f
            player.healingTimer = 0f
            player.boosterTimer = 0f
            enqueueSoundLocked(SfxType.RELOAD)
        }
    }

    fun useMedkit() {
        synchronized(lock) {
            if (!active || paused || player.dead || player.inPlane || player.freefalling) return
            if (player.medkits <= 0 || player.hp >= 99.5f || player.healingTimer > 0f) return
            player.healingTimer = 1.6f
            player.boosterTimer = 0f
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
            val useSmoke = player.selectedThrowable == 1
            if (useSmoke) {
                if (player.smokeGrenades <= 0) {
                    if (player.fragGrenades > 0) player.selectedThrowable = 0 else return
                }
            } else {
                if (player.fragGrenades <= 0) {
                    if (player.smokeGrenades > 0) player.selectedThrowable = 1 else return
                }
            }
            val throwSmokeNow = player.selectedThrowable == 1
            if (throwSmokeNow) player.smokeGrenades-- else player.fragGrenades--
            player.grenadeCooldown = 3.5f
            val fx = sin(player.yaw)
            val fz = cos(player.yaw)
            val gSkin = GameCatalog.findSkin(config.grenadeSkinId)
            grenades.add(
                GrenadeEntity(
                    x = player.x,
                    z = player.z,
                    vx = fx * 18.5f,
                    vz = fz * 18.5f,
                    timer = if (throwSmokeNow) 1.0f else 1.45f,
                    colorHex = if (throwSmokeNow) "#c8d0d4" else (gSkin?.colorA ?: "#384434"),
                    isSmoke = throwSmokeNow
                )
            )
        }
    }

    private fun ammoCapacityLocked(): Int = when (player.backpackLevel) {
        3 -> 480
        2 -> 360
        1 -> 260
        else -> 180
    }

    private fun medkitCapacityLocked(): Int = when (player.backpackLevel) {
        3 -> 9
        2 -> 7
        1 -> 5
        else -> 3
    }

    fun pickLoot(id: Int) {
        synchronized(lock) {
            if (!active || paused || player.dead) return
            val idx = loot.indexOfFirst { it.id == id }
            if (idx < 0) return
            val item = loot[idx]
            if (hypot(item.x - player.x, item.z - player.z) > 7.5f) return
            when (item.kind) {
                -1 -> {
                    player.medkits = min(medkitCapacityLocked(), player.medkits + 1)
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -2 -> {
                    player.ammo = min(ammoCapacityLocked(), player.ammo + 45)
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -4 -> {
                    player.matchCoins += max(20, item.storedCoins)
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -6 -> {
                    val lv = item.storedWeaponId.coerceIn(1, 3)
                    val newDur = when (lv) { 3 -> 230f; 2 -> 150f; else -> 80f }
                    if (lv >= player.helmetLevel) {
                        player.helmetLevel = lv
                        player.helmetDurability = newDur
                        player.armor = player.helmetDurability + player.vestDurability
                    }
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -7 -> {
                    val lv = item.storedWeaponId.coerceIn(1, 3)
                    val newDur = when (lv) { 3 -> 250f; 2 -> 170f; else -> 100f }
                    if (lv >= player.vestLevel) {
                        player.vestLevel = lv
                        player.vestDurability = newDur
                        player.armor = player.helmetDurability + player.vestDurability
                    }
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -8 -> {
                    val lv = item.storedWeaponId.coerceIn(1, 3)
                    if (lv > player.backpackLevel) player.backpackLevel = lv
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -9 -> {
                    val sc = item.storedWeaponId.coerceIn(1, 4)
                    player.ownedScopesMask = player.ownedScopesMask or (1 shl sc)
                    if (sc > player.equippedScope) player.equippedScope = sc
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -10 -> {
                    if (item.storedWeaponId == 1) player.painkillers++ else player.energyDrinks++
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -11 -> {
                    when (item.storedWeaponId.coerceIn(0, 2)) {
                        0 -> player.hasCompensator = true
                        1 -> player.hasExtendedMag = true
                        else -> player.hasForegrip = true
                    }
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -12 -> {
                    player.smokeGrenades++
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -5 -> {
                    // Death Loot Crate (صندوق الميتين): weapon + coins + ammo + medkit + booster + gear
                    player.matchCoins += max(35, item.storedCoins)
                    player.ammo = min(ammoCapacityLocked(), player.ammo + 40)
                    player.medkits = min(medkitCapacityLocked(), player.medkits + 1)
                    player.energyDrinks++
                    if (player.vestLevel < 2) {
                        player.vestLevel = 2
                        player.vestDurability = max(player.vestDurability, 150f)
                        player.armor = player.helmetDurability + player.vestDurability
                    }
                    val wepId = item.storedWeaponId
                    if (wepId > 0) {
                        if (player.secondaryWeaponId < 0 && wepId != player.weaponId) {
                            player.secondaryWeaponId = wepId
                            player.secondaryMagAmmo = weaponMagSize(wepId, player.hasExtendedMag)
                        } else if (player.weaponId == 0) {
                            player.weaponId = wepId
                            player.magAmmo = weaponMagSize(wepId, player.hasExtendedMag)
                            player.reloadingTimer = 0f
                        }
                    }
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                -3 -> {
                    // Sky Airdrop Crate (صندوق السما): AWM / Groza / M249 + Lv.3 Helmet & Vest + 8x Scope + Attachments + Booster + Medkits
                    val crateWeapon = intArrayOf(14, 10, 16)[rng.nextInt(3)]
                    if (player.secondaryWeaponId < 0 && crateWeapon != player.weaponId) {
                        player.secondaryWeaponId = crateWeapon
                        player.secondaryMagAmmo = weaponMagSize(crateWeapon, true)
                    } else {
                        player.weaponId = crateWeapon
                        player.magAmmo = weaponMagSize(crateWeapon, true)
                        player.reloadingTimer = 0f
                    }
                    player.helmetLevel = 3; player.helmetDurability = 230f
                    player.vestLevel = 3; player.vestDurability = 250f
                    player.backpackLevel = 3
                    player.armor = 480f
                    player.hasCompensator = true; player.hasExtendedMag = true; player.hasForegrip = true
                    player.ownedScopesMask = player.ownedScopesMask or (1 shl 3) or (1 shl 4)
                    player.equippedScope = 4
                    player.medkits = min(medkitCapacityLocked(), player.medkits + 2)
                    player.painkillers++
                    player.smokeGrenades++
                    player.ammo = min(ammoCapacityLocked(), player.ammo + 120)
                    player.matchCoins += 120
                    supplyDrop?.opened = true
                    nextSupplyDropTime = matchTime + 55f
                    enqueueSoundLocked(SfxType.PICKUP)
                }
                else -> {
                    if (player.secondaryWeaponId < 0 && item.kind != player.weaponId) {
                        player.secondaryWeaponId = item.kind
                        player.secondaryMagAmmo = weaponMagSize(item.kind, player.hasExtendedMag)
                    } else {
                        player.weaponId = item.kind
                        player.magAmmo = weaponMagSize(item.kind, player.hasExtendedMag)
                        player.reloadingTimer = 0f
                    }
                    enqueueSoundLocked(SfxType.PICKUP)
                }
            }
            if (item.kind == -5) minimapDeathCratesDirty = true
            loot.removeAt(idx)
        }
    }

    fun buyFromVendingMachine(itemCode: String): String = synchronized(lock) {
        if (!active || paused || player.dead) return "⚠️ غير متاح الآن"
        val nearVm = vendingMachines.any { hypot(it.x - player.x, it.z - player.z) < 8.0f }
        if (!nearVm) return "⚠️ اقترب من ماكينة الشراء أولاً"
        val cost = when (itemCode) {
            "ammo" -> 25
            "medkit" -> 35
            "booster" -> 30
            "armor" -> 55
            "attach" -> 60
            "ar" -> 80
            "sniper" -> 120
            "grenade" -> 30
            else -> return "⚠️ منتج غير معروف"
        }
        if (player.matchCoins < cost) {
            enqueueSoundLocked(SfxType.EMPTY_CLICK)
            return "😅 عملات الميدان مش كفاية (مطلوب $cost 💰)"
        }
        player.matchCoins -= cost
        enqueueSoundLocked(SfxType.PICKUP)
        when (itemCode) {
            "ammo" -> {
                player.ammo = min(ammoCapacityLocked(), player.ammo + 90)
                return "✅ اشتريت +90 ذخيرة!"
            }
            "medkit" -> {
                player.medkits = min(medkitCapacityLocked(), player.medkits + 2)
                return "✅ اشتريت +2 حقيبة إسعاف!"
            }
            "booster" -> {
                player.energyDrinks += 2
                player.painkillers += 1
                return "✅ اشتريت +2 مشروب طاقة + مسكن ألم!"
            }
            "armor" -> {
                player.helmetLevel = 3; player.helmetDurability = 230f
                player.vestLevel = 3; player.vestDurability = 250f
                player.backpackLevel = max(player.backpackLevel, 3)
                player.armor = 480f
                return "✅ تم تجهيز خوذة ودرع وشنطة Lv.3!"
            }
            "attach" -> {
                player.hasCompensator = true; player.hasExtendedMag = true; player.hasForegrip = true
                player.ownedScopesMask = player.ownedScopesMask or (1 shl 1) or (1 shl 2) or (1 shl 3)
                if (player.equippedScope < 2) player.equippedScope = 3
                return "✅ تم تركيب كامل الملحقات + سكوب 4x!"
            }
            "ar" -> {
                player.weaponId = 18 // M416
                player.magAmmo = weaponMagSize(18, player.hasExtendedMag)
                player.ammo = min(ammoCapacityLocked(), player.ammo + 120)
                player.reloadingTimer = 0f
                return "✅ اشتريت M416 + 120 طلق!"
            }
            "sniper" -> {
                if (player.secondaryWeaponId < 0 && player.weaponId != 14) {
                    player.secondaryWeaponId = 14
                    player.secondaryMagAmmo = weaponMagSize(14, player.hasExtendedMag)
                } else {
                    player.weaponId = 14
                    player.magAmmo = weaponMagSize(14, player.hasExtendedMag)
                    player.reloadingTimer = 0f
                }
                player.ownedScopesMask = player.ownedScopesMask or (1 shl 4)
                player.equippedScope = 4
                player.ammo = min(ammoCapacityLocked(), player.ammo + 40)
                return "✅ اشتريت قناصة AWM + سكوب 8x + 40 طلق!"
            }
            "grenade" -> {
                player.fragGrenades++
                player.smokeGrenades++
                player.grenadeCooldown = 0f
                return "✅ اشتريت قنبلة يدوية + قنبلة دخان!"
            }
            else -> return "✅ تم الشراء"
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
            killStreakWindow = max(0f, killStreakWindow - dt)
            if (killStreakWindow <= 0f) killStreak = 0
            killBannerTimer = max(0f, killBannerTimer - dt)
            carDustTimer = max(0f, carDustTimer - dt)
            for (i in smokeClouds.indices.reversed()) {
                smokeClouds[i].timer -= dt
                if (smokeClouds[i].timer <= 0f) smokeClouds.removeAt(i)
            }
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
                player.y = TerrainField.heightAt(player.x, player.z, config.mapIndex)
                player.hp = 100f
                player.dead = false
                player.ammo = max(player.ammo, 180)
                player.magAmmo = weaponMagSize(player.weaponId, player.hasExtendedMag)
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
        val currentDrop = supplyDrop
        if ((currentDrop == null || currentDrop.opened) && matchTime >= nextSupplyDropTime) {
            nextSupplyDropTime = matchTime + 65f
            val dx = (zone.targetX + r(-32f, 32f)).coerceIn(22f, mapSize - 22f)
            val dz = (zone.targetZ + r(-32f, 32f)).coerceIn(22f, mapSize - 22f)
            supplyDrop = SupplyDropEntity(dx, 92f, dz, landed = false, opened = false)
        }
        val drop = supplyDrop ?: return
        if (!drop.landed) {
            drop.y -= 10f * dt
            val groundY = TerrainField.heightAt(drop.x, drop.z, config.mapIndex)
            if (drop.y <= groundY) {
                drop.y = groundY
                drop.landed = true
                addLootLocked(drop.x, drop.z, -3)
                for (k in 0 until 8) {
                    val ang = r(0f, 6.283f)
                    spawnParticleLocked(
                        ParticleFx(
                            x = drop.x + r(-0.6f, 0.6f),
                            y = groundY + 0.25f,
                            z = drop.z + r(-0.6f, 0.6f),
                            vx = cos(ang) * r(1.5f, 4f),
                            vy = r(0.6f, 2.2f),
                            vz = sin(ang) * r(1.5f, 4f),
                            maxAge = 0.7f,
                            size = 0.26f,
                            kind = 3,
                            colorHex = "#c7bfb2",
                            gravity = -0.3f
                        )
                    )
                }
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

        val zoneDmgPerSec = (3f + zone.phase * 1.5f) * dt
        if (!player.dead) {
            player.cooldown -= dt
            if (hypot(player.x - zone.x, player.z - zone.z) > zone.r) {
                player.hp -= zoneDmgPerSec
                if (player.hp <= 0f) {
                    killCombatantLocked(player, byPlayer = false, killerName = "الزون الأزرق", weaponName = "⚡")
                }
            }
        }
        for (b in bots) {
            if (b.dead) continue
            b.cooldown -= dt
            if (hypot(b.x - zone.x, b.z - zone.z) > zone.r) {
                b.hp -= zoneDmgPerSec
                if (b.hp <= 0f) {
                    killCombatantLocked(b, byPlayer = false, killerName = "الزون الأزرق", weaponName = "⚡")
                }
            }
        }
    }

    private fun updatePlayerLocked(dt: Float) {
        if (player.dead) return
        val sensBase = floatArrayOf(0.65f, 1.05f, 1.55f)[config.settings.sensitivity.coerceIn(0, 2)]
        val scopeAdsScale = when (player.equippedScope) {
            4 -> 0.45f
            3 -> 0.60f
            2 -> 0.78f
            else -> 1f
        }
        val adsMul = floatArrayOf(0.40f, 0.62f, 0.88f)[config.settings.adsSensitivity.coerceIn(0, 2)] * scopeAdsScale
        val sensMul = if (aiming) sensBase * adsMul else sensBase
        val dxLook: Float
        val dyLook: Float
        synchronized(inputLock) {
            dxLook = lookDeltaX
            dyLook = lookDeltaY
            lookDeltaX = 0f
            lookDeltaY = 0f
        }
        player.yaw -= dxLook * sensMul
        pitch = (pitch + dyLook * sensMul).coerceIn(-0.42f, 0.68f)

        if (player.reloadingTimer > 0f) {
            player.reloadingTimer -= dt
            if (player.reloadingTimer <= 0f) {
                player.reloadingTimer = 0f
                val maxMag = weaponMagSize(player.weaponId, player.hasExtendedMag)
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
                    player.hp = min(100f, player.hp + 70f)
                    enqueueSoundLocked(SfxType.HEAL_DONE)
                }
            }
        }

        if (player.boosterTimer > 0f) {
            player.boosterTimer -= dt
            if (player.boosterTimer <= 0f) {
                player.boosterTimer = 0f
                if (player.painkillers > 0) {
                    player.painkillers--
                    player.boost = min(100f, player.boost + 60f)
                    enqueueSoundLocked(SfxType.HEAL_DONE)
                } else if (player.energyDrinks > 0) {
                    player.energyDrinks--
                    player.boost = min(100f, player.boost + 40f)
                    enqueueSoundLocked(SfxType.HEAL_DONE)
                }
            }
        }

        if (player.boost > 0f) {
            player.boost = max(0f, player.boost - 1.15f * dt)
            val regenRate = if (player.boost >= 60f) 4.0f else 1.8f
            if (player.hp < 100f) {
                player.hp = min(100f, player.hp + regenRate * dt)
            }
        }

        val aimAssistLevel = config.settings.aimAssist.coerceIn(0, 2)
        val tg = findTargetLocked(aimAssistLevel)
        targetLocked = tg != null
        if (tg != null) {
            val dHoriz = hypot(tg.x - player.x, tg.z - player.z).coerceAtLeast(1f)
            val diff = wrapAngle(atan2(tg.x - player.x, tg.z - player.z) - player.yaw)
            if (aimAssistLevel > 0) {
                val speed = floatArrayOf(0f, 3.2f, 6.8f)[aimAssistLevel]
                player.yaw += diff * min(1f, dt * speed)
                val targetY = tg.y + tg.stanceHeight * 0.72f
                val eyeY = player.y + player.stanceHeight
                val desiredPitch = (-(targetY - eyeY) / (dHoriz * 0.34f)).coerceIn(-0.36f, 0.56f)
                pitch += (desiredPitch - pitch) * min(1f, dt * (speed * 0.45f))
            }
            if (config.settings.autoFire && abs(diff) < 0.085f && !player.inPlane && !player.freefalling && drivingCar == null) {
                fireWeaponLocked(player, isPlayer = true, botIndex = -1)
            }
        }

        // Smart PUBG auto-pickup for field coins, ammo, medkits & strictly upgraded helmet/vest/backpack
        if (!player.inPlane && !player.freefalling && drivingCar == null) {
            autoPickupNearbyLootLocked()
        }

        val fx = sin(player.yaw)
        val fz = cos(player.yaw)
        var ix = moveX
        var iy = (-moveY + if (autoRun) 1f else 0f).coerceIn(-1f, 1f)
        val mag = hypot(ix, iy)
        if (mag > 1f) {
            ix /= mag; iy /= mag
        }
        val boostSpeedMul = when {
            player.boost >= 60f -> 1.11f
            player.boost >= 20f -> 1.05f
            else -> 1.0f
        }
        val baseSpeed = when {
            player.inPlane -> 0f
            player.freefalling -> if (player.parachuteOpen) 15f else 24f
            drivingCar != null -> 23f
            proneToggled -> 2.3f
            player.crouching -> 4.0f
            aiming -> 4.8f
            else -> 7.8f
        } * (if (config.perkIndex == 0) 1.12f else 1f) * boostSpeedMul

        if (drivingCar != null) {
            val throttle = (-moveY + if (autoRun) 1f else 0f).coerceIn(-1f, 1f)
            val targetCarSpd = throttle * (if (throttle >= 0f) 24.5f else 11f)
            carSpeed += (targetCarSpd - carSpeed) * min(1f, dt * (if (abs(throttle) > 0.1f) 3.4f else 4.8f))
            if (abs(moveX) > 0.08f && abs(carSpeed) > 0.8f) {
                val steerSign = if (carSpeed >= 0f) 1f else -1f
                player.yaw -= moveX * steerSign * min(1f, abs(carSpeed) / 10f) * 1.85f * dt
            }
            moveEntityLocked(player, sin(player.yaw), cos(player.yaw), dt, carSpeed)
            minimapCarsDirty = true
        } else {
            carSpeed = 0f
            moveEntityLocked(
                player,
                fx * iy - cos(player.yaw) * ix,
                fz * iy + sin(player.yaw) * ix,
                dt,
                baseSpeed
            )
        }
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
                val groundY = TerrainField.heightAt(player.x, player.z, config.mapIndex)
                if (player.y - groundY < 35f && !player.parachuteOpen) {
                    player.parachuteOpen = true
                }
                player.y -= (if (player.parachuteOpen) 7f else 45f) * dt
                if (player.y <= groundY) {
                    player.y = groundY
                    player.vy = 0f
                    player.freefalling = false
                    player.parachuteOpen = false
                    player.landingDip = 0.24f
                }
            }
            else -> {
                val groundY = TerrainField.heightAt(player.x, player.z, config.mapIndex)
                val wasAirborne = player.y > groundY + 0.25f
                player.vy -= 25f * dt
                player.y += player.vy * dt
                if (player.y <= groundY) {
                    if (wasAirborne && player.vy < -3.5f) {
                        player.landingDip = ((-player.vy) / 28f).coerceIn(0.08f, 0.30f)
                        enqueueSoundLocked(SfxType.FOOTSTEP)
                    }
                    player.y = groundY
                    player.vy = 0f
                }
            }
        }

        player.grenadeCooldown = max(0f, player.grenadeCooldown - dt)

        drivingCar?.let { car ->
            car.x = player.x
            car.z = player.z
            car.yaw = player.yaw
            car.groundY = player.y
            if (abs(carSpeed) > 7f && carDustTimer <= 0f) {
                carDustTimer = 0.08f
                val bx = player.x - sin(player.yaw) * 1.9f + r(-0.65f, 0.65f)
                val bz = player.z - cos(player.yaw) * 1.9f + r(-0.65f, 0.65f)
                spawnParticleLocked(
                    ParticleFx(
                        x = bx,
                        y = player.y + 0.16f,
                        z = bz,
                        vx = -sin(player.yaw) * 1.5f + r(-0.7f, 0.7f),
                        vy = r(0.45f, 1.35f),
                        vz = -cos(player.yaw) * 1.5f + r(-0.7f, 0.7f),
                        maxAge = 0.42f,
                        size = if (abs(carSpeed) > 17f) 0.34f else 0.22f,
                        kind = 3,
                        colorHex = if (config.mapIndex == 2) "#e6edf2" else "#b8aa92",
                        gravity = -0.35f
                    )
                )
            }
            for (b in bots) {
                if (!b.dead && hypot(b.x - player.x, b.z - player.z) < 2.3f) {
                    b.hp -= 150f * dt
                    if (b.hp <= 0f) killCombatantLocked(b, byPlayer = true, killerName = player.name, weaponName = "🚗")
                }
            }
        }

        if (firing && drivingCar == null && !player.inPlane && !player.freefalling) {
            fireWeaponLocked(player, isPlayer = true, botIndex = -1)
        }
    }

    private fun isLineObscuredBySmokeLocked(ax: Float, az: Float, bx: Float, bz: Float): Boolean {
        if (smokeClouds.isEmpty()) return false
        val dx = bx - ax
        val dz = bz - az
        val lenSq = dx * dx + dz * dz
        for (sc in smokeClouds) {
            if (hypot(ax - sc.x, az - sc.z) < 7.4f || hypot(bx - sc.x, bz - sc.z) < 7.4f) return true
            if (lenSq > 0.01f) {
                val t = (((sc.x - ax) * dx + (sc.z - az) * dz) / lenSq).coerceIn(0f, 1f)
                val cx = ax + dx * t
                val cz = az + dz * t
                if (hypot(cx - sc.x, cz - sc.z) < 6.8f) return true
            }
        }
        return false
    }

    private fun updateBotsLocked(dt: Float) {
        val df = config.difficulty.coerceIn(0, 2)
        val botMoveSpeed = floatArrayOf(4.2f, 5.7f, 7.2f)[df]
        val botAimErr = floatArrayOf(0.2f, 0.08f, 0.03f)[df]

        for (i in bots.indices) {
            val b = bots[i]
            if (b.dead) continue
            val botGroundY = TerrainField.heightAt(b.x, b.z, config.mapIndex)
            if (b.freefalling) {
                b.y -= (if (b.y - botGroundY > 30f) 35f else 7f) * dt
                if (b.y <= botGroundY) {
                    b.y = botGroundY
                    b.freefalling = false
                    b.parachuteOpen = false
                }
            } else {
                b.y = botGroundY
            }

            var nearestTarget: Combatant? = null
            var bestDist = 60f
            if (!player.dead && !player.inPlane && !player.freefalling && !isLineObscuredBySmokeLocked(b.x, b.z, player.x, player.z)) {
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
                if (!other.dead && !other.freefalling && !isLineObscuredBySmokeLocked(b.x, b.z, other.x, other.z)) {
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
                b.crouching = false
            } else if (nearestTarget != null) {
                b.yaw = atan2(nearestTarget.x - b.x, nearestTarget.z - b.z)
                b.crouching = b.hitFlinch > 0.04f && bestDist < 42f
                if (bestDist < w.range * 0.8f) {
                    b.yaw += r(-botAimErr, botAimErr)
                    if (!b.freefalling) fireWeaponLocked(b, isPlayer = false, botIndex = i)
                }
                if (bestDist > w.range * 0.4f) {
                    tx = nearestTarget.x
                    tz = nearestTarget.z
                } else {
                    val strafeDir = if ((i + (matchTime * 0.5f).toInt()) % 2 == 0) 1f else -1f
                    tx = b.x + cos(b.yaw) * 6f * strafeDir
                    tz = b.z - sin(b.yaw) * 6f * strafeDir
                }
            } else {
                b.crouching = false
            }

            val dx = tx - b.x
            val dz = tz - b.z
            val d = hypot(dx, dz)
            if (nearestTarget == null || outOfZone) {
                b.yaw = atan2(dx, dz)
            }
            if (d > 1f) {
                moveEntityLocked(b, dx / d, dz / d, dt, if (b.crouching) botMoveSpeed * 0.65f else botMoveSpeed)
            }
        }
    }

    private fun autoPickupNearbyLootLocked() {
        var i = loot.size - 1
        while (i >= 0) {
            val item = loot[i]
            val dx = item.x - player.x
            val dz = item.z - player.z
            if (dx * dx + dz * dz <= 2.35f * 2.35f) {
                val shouldGrab = when (item.kind) {
                    -4 -> true // Field Coins
                    -2 -> player.ammo < ammoCapacityLocked()
                    -1 -> player.medkits < min(3, medkitCapacityLocked())
                    -6 -> item.storedWeaponId.coerceIn(1, 3) > player.helmetLevel
                    -7 -> item.storedWeaponId.coerceIn(1, 3) > player.vestLevel
                    -8 -> item.storedWeaponId.coerceIn(1, 3) > player.backpackLevel
                    else -> false
                }
                if (shouldGrab) {
                    pickLoot(item.id)
                }
            }
            i--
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
                val exGround = TerrainField.heightAt(g.x, g.z, config.mapIndex)
                if (g.isSmoke) {
                    smokeClouds.add(SmokeCloudEntity(g.x, exGround, g.z, timer = 14f))
                    enqueueSoundLocked(SfxType.RELOAD)
                    for (p in 0 until 20) {
                        val ang = r(0f, 6.283f)
                        val spd = r(1.2f, 5.5f)
                        spawnParticleLocked(
                            ParticleFx(
                                x = g.x + r(-1.4f, 1.4f),
                                y = exGround + 0.5f + r(0f, 1.5f),
                                z = g.z + r(-1.4f, 1.4f),
                                vx = cos(ang) * spd,
                                vy = r(0.8f, 2.8f),
                                vz = sin(ang) * spd,
                                maxAge = r(1.2f, 2.3f),
                                size = r(0.55f, 1.25f),
                                kind = 3,
                                colorHex = "#dfe5e8",
                                gravity = -0.6f
                            )
                        )
                    }
                    grenades.removeAt(i)
                    continue
                }

                explosions.add(ExplosionFx(g.x, exGround + 0.5f, g.z))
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
                            y = exGround + 0.5f + r(0f, 0.8f),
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
                    applyPlayerDamageLocked(70f * (1f - distToPlayer / 9.5f), isHeadshot = false)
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
        damageSourceTimer = max(0f, damageSourceTimer - dt)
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
            e.landingDip = max(0f, e.landingDip - dt * 1.6f)
            e.hitFlinch = max(0f, e.hitFlinch - dt * 2.8f)
            val targetStance = when {
                e.prone -> 0.42f
                e.crouching -> 1.20f
                else -> 1.72f
            }
            e.stanceHeight += (targetStance - e.stanceHeight) * min(1f, dt * 12f)

            val stepCycle = (e.walkPhase / PI.toFloat()).toInt()
            if (stepCycle != e.stepIndex) {
                e.stepIndex = stepCycle
                val eGroundY = TerrainField.heightAt(e.x, e.z, config.mapIndex)
                if (e.y < eGroundY + 0.2f && !e.freefalling && !e.prone && e.moveSpeed > 2.4f) {
                    if (isPlayerEntity && drivingCar == null) {
                        enqueueSoundLocked(SfxType.FOOTSTEP)
                    }
                    if (hypot(e.x - player.x, e.z - player.z) < 42f) {
                        spawnParticleLocked(
                            ParticleFx(
                                x = e.x + r(-0.25f, 0.25f),
                                y = eGroundY + 0.08f,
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
            val gy = TerrainField.heightAt(p.x, p.z, config.mapIndex)
            if (p.kind == 0 && p.y < gy + 0.04f) {
                p.y = gy + 0.04f
                p.vy = abs(p.vy) * 0.38f
                p.vx *= 0.62f
                p.vz *= 0.62f
            } else if (p.y < gy + 0.02f && p.gravity > 0f) {
                p.y = gy + 0.02f
            }
            p.age += dt
            if (p.age >= p.maxAge) particles.removeAt(i)
        }
    }

    private fun segmentHitsCylinder(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cyBottom: Float, cyTop: Float, cz: Float,
        radius: Float
    ): Float? {
        val dx = bx - ax
        val dz = bz - az
        val xzLenSq = dx * dx + dz * dz
        val t = if (xzLenSq > 1e-6f) {
            (((cx - ax) * dx + (cz - az) * dz) / xzLenSq).coerceIn(0f, 1f)
        } else 0f
        val hx = ax + dx * t
        val hz = az + dz * t
        val hy = ay + (by - ay) * t
        if (hypot(hx - cx, hz - cz) <= radius && hy >= cyBottom && hy <= cyTop) {
            return hy
        }
        return null
    }

    private fun updateBulletsLocked(dt: Float) {
        for (i in bullets.indices.reversed()) {
            val b = bullets[i]
            val p0x = b.x; val p0y = b.y; val p0z = b.z
            b.prevX = p0x; b.prevY = p0y; b.prevZ = p0z
            b.x += b.vx * dt
            b.vy -= 3.2f * dt
            b.y += b.vy * dt
            b.z += b.vz * dt
            b.life -= dt
            var dead = b.life <= 0f
            var hitObstacle = false
            val groundY = TerrainField.heightAt(b.x, b.z, config.mapIndex)
            if (!dead && b.y <= groundY + 0.04f) {
                dead = true
                hitObstacle = true
                b.y = groundY + 0.05f
            }
            if (!dead) {
                val gx0 = (min(p0x, b.x) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                val gx1 = (max(p0x, b.x) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                val gz0 = (min(p0z, b.z) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                val gz1 = (max(p0z, b.z) / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
                loop@ for (gz in gz0..gz1) {
                    val row = gz * obstacleGridSize
                    for (gx in gx0..gx1) {
                        for (o in obstacleGrid[row + gx]) {
                            if (o.kind == 6) continue // bullets pass through leafy shrubs!
                            if (segmentHitsCylinder(p0x, p0y, p0z, b.x, b.y, b.z, o.x, o.y, o.y + o.h, o.z, o.r) != null) {
                                dead = true
                                hitObstacle = true
                                break@loop
                            }
                        }
                    }
                }
            }
            if (!dead) {
                val pGround = TerrainField.heightAt(player.x, player.z, config.mapIndex)
                if (!b.ownerIsPlayer && !player.dead && !player.inPlane && player.y < pGround + 3.5f) {
                    val hitY = segmentHitsCylinder(
                        p0x, p0y, p0z, b.x, b.y, b.z,
                        player.x, player.y - 0.12f, player.y + player.stanceHeight + 0.18f, player.z,
                        0.58f
                    )
                    if (hitY != null) {
                        val isHead = hitY >= player.y + player.stanceHeight - 0.34f
                        applyPlayerDamageLocked(b.damage, isHeadshot = isHead)
                        player.hitFlinch = 0.22f
                        damageFlash = 0.34f
                        damageSourceAngle = atan2(p0x - player.x, p0z - player.z)
                        damageSourceTimer = 1.15f
                        cameraShake = max(cameraShake, 0.22f)
                        enqueueSoundLocked(SfxType.FLESH_HIT)
                        for (k in 0 until 4) {
                            spawnParticleLocked(
                                ParticleFx(
                                    x = b.x, y = hitY, z = b.z,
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
                            killCombatantLocked(player, byPlayer = false, killerName = kName, weaponName = wName, headshot = isHead)
                        }
                    }
                }
            }
            if (!dead) {
                for (j in bots.indices) {
                    if (!b.ownerIsPlayer && b.ownerBotIndex == j) continue
                    val targetBot = bots[j]
                    val bGround = TerrainField.heightAt(targetBot.x, targetBot.z, config.mapIndex)
                    if (!targetBot.dead && targetBot.y < bGround + 3.5f) {
                        val hitRadius = if (b.ownerIsPlayer) 0.72f else 0.62f
                        val hitY = segmentHitsCylinder(
                            p0x, p0y, p0z, b.x, b.y, b.z,
                            targetBot.x, targetBot.y - 0.18f, targetBot.y + targetBot.stanceHeight + 0.22f, targetBot.z,
                            hitRadius
                        )
                        if (hitY != null) {
                            val geomHead = hitY >= targetBot.y + targetBot.stanceHeight - 0.38f
                            val isHead = b.ownerIsPlayer && (geomHead || (b.headshotBias && rng.nextFloat() < 0.28f))
                            val dmg = b.damage * (if (isHead) 1.75f else 1f)
                            targetBot.hp -= dmg
                            targetBot.hitFlinch = if (isHead) 0.40f else 0.24f
                            dead = true
                            hitObstacle = false
                            if (hypot(targetBot.x - player.x, targetBot.z - player.z) < 85f) {
                                val particleCount = if (isHead) 8 else 4
                                for (k in 0 until particleCount) {
                                    val isGoldSpark = isHead && k < 3
                                    spawnParticleLocked(
                                        ParticleFx(
                                            x = b.x,
                                            y = hitY,
                                            z = b.z,
                                            vx = r(-2.8f, 2.8f),
                                            vy = r(0.9f, 3.6f),
                                            vz = r(-2.8f, 2.8f),
                                            maxAge = if (isGoldSpark) 0.24f else 0.34f,
                                            size = if (isGoldSpark) 0.08f else if (isHead) 0.13f else 0.10f,
                                            kind = if (isGoldSpark) 2 else 1,
                                            colorHex = if (isGoldSpark) "#ffd84d" else if (isHead) "#cc1414" else "#8f1212",
                                            emissiveHex = if (isGoldSpark) "#ff9911" else "#000000",
                                            gravity = 9f
                                        )
                                    )
                                }
                            }
                            if (b.ownerIsPlayer) {
                                hitmarkerTimer = 0.28f
                                hitmarkerHeadshot = isHead
                                lastHitDamage = dmg.toInt().coerceAtLeast(1)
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
            }
            if (!dead && b.ownerIsPlayer) {
                for (rp in remotePlayers) {
                    val rpGround = TerrainField.heightAt(rp.x, rp.z, config.mapIndex)
                    if (rp.alive && rp.y < rpGround + 3.5f) {
                        val rpH = if (rp.prone) 0.48f else if (rp.crouching) 1.25f else 1.78f
                        val hitY = segmentHitsCylinder(
                            p0x, p0y, p0z, b.x, b.y, b.z,
                            rp.x, rp.y - 0.18f, rp.y + rpH + 0.20f, rp.z,
                            0.74f
                        )
                        if (hitY != null) {
                            val geomHead = hitY >= rp.y + rpH - 0.36f
                            val isHead = geomHead || (b.headshotBias && rng.nextFloat() < 0.28f)
                            val dmg = (b.damage * (if (isHead) 1.75f else 1f)).toInt().coerceIn(1, 160)
                            dead = true
                            hitObstacle = false
                            for (k in 0 until 5) {
                                spawnParticleLocked(
                                    ParticleFx(
                                        x = b.x, y = hitY, z = b.z,
                                        vx = r(-2.6f, 2.6f), vy = r(0.8f, 3.2f), vz = r(-2.6f, 2.6f),
                                        maxAge = 0.34f, size = 0.12f, kind = 1, colorHex = "#cc1414", gravity = 9f
                                    )
                                )
                            }
                            hitmarkerTimer = 0.28f
                            hitmarkerHeadshot = isHead
                            lastHitDamage = dmg
                            enqueueSoundLocked(if (isHead) SfxType.HEADSHOT else SfxType.HITMARKER)
                            enqueueSoundLocked(SfxType.FLESH_HIT)
                            val wName = GameCatalog.WEAPONS[player.weaponId].name
                            if (outgoingHits.size < 16) {
                                outgoingHits.addLast(PendingPvpHit(rp.uid, dmg, isHead, wName))
                            }
                            if (rp.hp - dmg <= 0f) {
                                kills++
                                recordPlayerKillBannerLocked(rp.displayName, wName, isHead)
                                addLootLocked(rp.x, rp.z, -5, storedWeaponId = rp.weaponId, storedCoins = 55)
                                killFeed.add(0, KillFeedEntry("${player.name} [$wName] ➔ ${rp.displayName}", isPlayer = true))
                                if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
                            }
                            break
                        }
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
                            y = b.y.coerceAtLeast(groundY + 0.08f),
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
            drivingCar != null -> 73f + (abs(carSpeed) / 24.5f).coerceIn(0f, 1f) * 6f
            aiming -> when (player.equippedScope) {
                4 -> 11f
                3 -> 20f
                2 -> 32f
                1 -> 44f
                else -> if (spec.scopeType == "s") 22f else 50f
            }
            w.zoom -> if (firstPerson) 24f else 36f
            !player.freefalling && !player.inPlane && player.moveSpeed > 5.5f -> 70f + ((player.moveSpeed - 5.5f) / 3.5f).coerceIn(0f, 1f) * 5.2f
            else -> 70f
        }
        camFov += (targetFov - camFov) * min(1f, dt * 10f)

        val effectivePitch = (pitch - recoilPitch).coerceIn(-0.42f, 0.72f)
        val effYaw = player.yaw + recoilYaw
        val fx = sin(effYaw)
        val fz = cos(effYaw)
        val rx = -cos(effYaw)
        val rz = sin(effYaw)
        val targetDist = when {
            drivingCar != null -> 8.8f + min(1.8f, abs(carSpeed) * 0.06f)
            aiming -> 2.10f
            w.zoom -> 3.4f
            else -> 5.3f
        }
        smoothCamDist += (targetDist - smoothCamDist) * min(1f, dt * 11f)
        val dist = smoothCamDist
        val py = player.y
        val eyeY = py + player.stanceHeight - player.landingDip * 0.85f
        val lean = leanInput.coerceIn(-1f, 1f) * 1.1f
        val isF1 = (firstPerson || (aiming && (player.equippedScope >= 2 || spec.scopeType == "s"))) && drivingCar == null
        val shakeX = if (cameraShake > 0.005f) sin(matchTime * 65f) * cameraShake * 0.12f else 0f
        val shakeY = if (cameraShake > 0.005f) cos(matchTime * 53f) * cameraShake * 0.10f else 0f
        val strideBob = if (!player.freefalling && !player.inPlane && drivingCar == null && player.moveSpeed > 2f) {
            sin(player.walkPhase * 2f) * (if (aiming) 0.007f else 0.024f)
        } else 0f

        val targetShoulder = if (isF1) 0f else if (aiming) 0.46f else 0.84f
        smoothShoulder += (targetShoulder - smoothShoulder) * min(1f, dt * 13f)
        val shoulderOffset = smoothShoulder
        if (isF1) {
            camX = player.x + fx * 0.28f + rx * lean + shakeX
            camY = eyeY + shakeY + strideBob
            camZ = player.z + fz * 0.28f + rz * lean
        } else {
            val camHeight = py + when {
                drivingCar != null -> 3.25f
                else -> player.stanceHeight + 0.66f
            } - player.landingDip * 0.65f
            camX = player.x - fx * dist + rx * (shoulderOffset + lean) + shakeX
            camY = camHeight + effectivePitch * 3.0f + shakeY + strideBob * 0.5f
            camZ = player.z - fz * dist + rz * (shoulderOffset + lean)
        }
        // Keep camera safely above hills behind the player!
        val camGround = TerrainField.heightAt(camX, camZ, config.mapIndex)
        if (!player.freefalling && !player.inPlane && camY < camGround + 0.45f) {
            camY = camGround + 0.45f
        }
        val lookOffsetRight = if (isF1) lean else shoulderOffset * 0.28f + lean
        lookAtX = player.x + fx * 26f + rx * lookOffsetRight + shakeX * 0.5f
        lookAtY = (if (isF1) eyeY else py + player.stanceHeight * 0.88f) - effectivePitch * 8.5f + shakeY * 0.5f
        lookAtZ = player.z + fz * 26f + rz * lookOffsetRight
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

    private fun computePlayerAimTargetLocked(maxRange: Float): Triple<Float, Float, Float> {
        val dx = lookAtX - camX
        val dy = lookAtY - camY
        val dz = lookAtZ - camZ
        val len = hypot(hypot(dx, dy), dz).coerceAtLeast(1e-4f)
        val rnx = dx / len
        val rny = dy / len
        val rnz = dz / len

        var bestT = maxRange
        var hitX = camX + rnx * maxRange
        var hitY = camY + rny * maxRange
        var hitZ = camZ + rnz * maxRange

        // 1. Check enemies directly under the screen crosshair ray (true parallax-free aiming)
        for (b in bots) {
            if (b.dead) continue
            val tx = b.x - camX
            val tz = b.z - camZ
            val proj = tx * rnx + (b.y + b.stanceHeight * 0.65f - camY) * rny + tz * rnz
            if (proj <= 1.2f || proj >= bestT) continue
            val px = camX + rnx * proj
            val py = camY + rny * proj
            val pz = camZ + rnz * proj
            if (hypot(px - b.x, pz - b.z) <= 0.72f && py >= b.y - 0.15f && py <= b.y + b.stanceHeight + 0.25f) {
                bestT = proj
                hitX = b.x
                hitY = py.coerceIn(b.y + 0.15f, b.y + b.stanceHeight - 0.08f)
                hitZ = b.z
            }
        }
        for (rp in remotePlayers) {
            if (!rp.alive) continue
            val rpH = if (rp.prone) 0.45f else if (rp.crouching) 1.25f else 1.75f
            val tx = rp.x - camX
            val tz = rp.z - camZ
            val proj = tx * rnx + (rp.y + rpH * 0.65f - camY) * rny + tz * rnz
            if (proj <= 1.2f || proj >= bestT) continue
            val px = camX + rnx * proj
            val py = camY + rny * proj
            val pz = camZ + rnz * proj
            if (hypot(px - rp.x, pz - rp.z) <= 0.75f && py >= rp.y - 0.15f && py <= rp.y + rpH + 0.25f) {
                bestT = proj
                hitX = rp.x
                hitY = py.coerceIn(rp.y + 0.15f, rp.y + rpH - 0.08f)
                hitZ = rp.z
            }
        }
        return Triple(hitX, hitY, hitZ)
    }

    private fun fireWeaponLocked(e: Combatant, isPlayer: Boolean, botIndex: Int) {
        if (e.cooldown > 0f || e.reloadingTimer > 0f) return
        val w = GameCatalog.WEAPONS[e.weaponId]
        val spec = GameCatalog.gunVisualSpec(e.weaponId)
        if (isPlayer) {
            if (e.magAmmo <= 0) {
                if (e.ammo > 0) {
                    e.reloadingTimer = if (e.hasExtendedMag) 0.95f else 1.35f
                    enqueueSoundLocked(SfxType.RELOAD)
                } else if (emptyClickCooldown <= 0f) {
                    emptyClickCooldown = 0.35f
                    enqueueSoundLocked(SfxType.EMPTY_CLICK)
                }
                return
            }
            e.magAmmo--
            e.healingTimer = 0f
            e.boosterTimer = 0f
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
            in 26..33, 14 -> 265f
            in 12..19, in 34..48 -> 218f
            else -> 182f
        }
        val upFactor = if (isPlayer) {
            GameCatalog.upgradeDamageMultiplier(config.weaponSkinId, config.upgrades)
        } else 1f
        val dmg = w.damage * (if (!isPlayer) botDmgMul else 1f) * upFactor

        // Realistic stance, ADS, Scope & Attachment recoil/spread scaling
        val stanceScale = when {
            e.prone -> 0.50f
            e.crouching -> 0.70f
            else -> 1f
        }
        val adsScale = if (isPlayer && aiming) {
            when (e.equippedScope) {
                4 -> 0.22f
                3 -> 0.28f
                2 -> 0.34f
                1 -> 0.38f
                else -> 0.44f
            }
        } else 1f
        val gripScale = if (isPlayer && e.hasForegrip) 0.68f else 1f
        val compScale = if (isPlayer && e.hasCompensator) 0.62f else 1f
        val spreadScale = (stanceScale * adsScale * gripScale) + (if (isPlayer) crosshairBloom * 0.32f * gripScale else 0f)

        val muzzleX = e.x + sin(e.yaw) * 0.75f
        val muzzleY = (if (e.prone) 0.40f else if (e.crouching) 1.05f else 1.42f) + e.y
        val muzzleZ = e.z + cos(e.yaw) * 0.75f

        val (baseDirX, baseDirY, baseDirZ, baseYaw) = if (isPlayer) {
            val (aimX, aimY, aimZ) = computePlayerAimTargetLocked(w.range)
            val vx = aimX - muzzleX
            val vy = aimY - muzzleY
            val vz = aimZ - muzzleZ
            val vLen = hypot(hypot(vx, vy), vz).coerceAtLeast(1e-4f)
            floatArrayOf(vx / vLen, vy / vLen, vz / vLen, atan2(vx, vz))
        } else {
            val fx = sin(e.yaw)
            val fz = cos(e.yaw)
            floatArrayOf(fx, 0f, fz, e.yaw)
        }

        for (i in 0 until w.pellets) {
            val yawJitter = r(-w.spread * spreadScale, w.spread * spreadScale)
            val pitchJitter = r(-w.spread * spreadScale * 0.7f, w.spread * spreadScale * 0.7f)
            val finalYaw = baseYaw + yawJitter
            val horizMag = hypot(baseDirX, baseDirZ).coerceAtLeast(1e-4f)
            val vx = sin(finalYaw) * horizMag * bulletSpeed
            val vz = cos(finalYaw) * horizMag * bulletSpeed
            val vy = (baseDirY + pitchJitter) * bulletSpeed
            bullets.add(
                BulletEntity(
                    x = muzzleX,
                    y = muzzleY,
                    z = muzzleZ,
                    prevX = muzzleX,
                    prevY = muzzleY,
                    prevZ = muzzleZ,
                    vx = vx,
                    vy = vy,
                    vz = vz,
                    yaw = finalYaw,
                    speed = bulletSpeed,
                    life = w.range / bulletSpeed,
                    damage = dmg,
                    ownerIsPlayer = isPlayer,
                    ownerBotIndex = botIndex,
                    headshotBias = isPlayer && (aiming || e.equippedScope >= 2)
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
                    y = muzzleY,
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
                        y = muzzleY + 0.03f,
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
                in 26..33, 14 -> 0.085f
                in 20..25 -> 0.095f
                in 6..11 -> 0.022f
                else -> 0.036f
            } * stanceScale * compScale * (if (aiming) 0.68f else 1f)
            recoilPitch = (recoilPitch + kickStrength).coerceAtMost(0.22f)
            recoilYaw = (recoilYaw + r(-kickStrength * 0.30f, kickStrength * 0.30f)).coerceIn(-0.07f, 0.07f)
            crosshairBloom = (crosshairBloom + kickStrength * 8.5f * gripScale).coerceAtMost(1.30f)
            cameraShake = max(cameraShake, kickStrength * 1.9f)
        }

        if (isPlayer && e.magAmmo <= 0 && e.ammo > 0) {
            e.reloadingTimer = if (e.hasExtendedMag) 0.95f else 1.35f
            enqueueSoundLocked(SfxType.RELOAD)
        }
    }

    private fun recordPlayerKillBannerLocked(victimName: String, weaponName: String, headshot: Boolean) {
        killStreak = if (killStreakWindow > 0f) killStreak + 1 else 1
        killStreakWindow = 8.5f
        killBannerTimer = 2.65f
        killBannerHeadshot = headshot
        killBannerTitle = when {
            killStreak >= 5 -> "👑 سيطرة كاملة! ($killStreak قتلى)"
            killStreak == 4 -> "💥 MEGA KILL! ($killStreak)"
            killStreak == 3 -> "⚡ TRIPLE KILL!"
            killStreak == 2 -> "🔥 DOUBLE KILL!"
            headshot -> "🎯 قتلت $victimName"
            else -> "💀 قتلت $victimName"
        }
        killBannerSub = if (killStreak >= 2) {
            "$victimName • [$weaponName${if (headshot) " 🎯" else ""}]"
        } else {
            "$weaponName${if (headshot) " • إصابة رأس!" else " • إقصاء مؤكد"}"
        }
        enqueueSoundLocked(SfxType.KILL_CONFIRM)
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
        if (byPlayer && e !== player) {
            kills++
            recordPlayerKillBannerLocked(e.name, weaponName, headshot)
        }
        if (e !== player) {
            addLootLocked(e.x, e.z, -5, storedWeaponId = e.weaponId, storedCoins = 40 + rng.nextInt(30))
        }
        val hsTag = if (headshot) " 🎯" else ""
        val feedText = "$killerName [$weaponName$hsTag] ➔ ${e.name}"
        killFeed.add(0, KillFeedEntry(feedText, isPlayer = byPlayer || e === player))
        if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
    }

    private fun moveEntityLocked(e: Combatant, dx: Float, dz: Float, dt: Float, speed: Float) {
        val targetVx = dx * speed
        val targetVz = dz * speed
        val hasInput = abs(dx) + abs(dz) > 0.05f
        val accel = if (hasInput) min(1f, dt * 16f) else min(1f, dt * 20f)
        e.vx += (targetVx - e.vx) * accel
        e.vz += (targetVz - e.vz) * accel
        e.x = (e.x + e.vx * dt).coerceIn(1f, mapSize - 1f)
        e.z = (e.z + e.vz * dt).coerceIn(1f, mapSize - 1f)
        val cgx = (e.x / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
        val cgz = (e.z / obstacleCellSize).toInt().coerceIn(0, obstacleGridSize - 1)
        for (o in obstacleGrid[cgz * obstacleGridSize + cgx]) {
            if (o.kind == 6) continue // players can crouch & walk inside shrubs!
            val ex = e.x - o.x
            val ez = e.z - o.z
            val dSq = ex * ex + ez * ez
            val minD = o.r + 0.5f
            if (dSq < minD * minD && dSq > 0.00001f) {
                val d = sqrt(dSq)
                val nx = ex / d
                val nz = ez / d
                e.x = o.x + nx * minD
                e.z = o.z + nz * minD
                // Smooth wall sliding along tangent instead of getting stuck
                val vn = e.vx * nx + e.vz * nz
                if (vn < 0f) {
                    e.vx -= nx * vn
                    e.vz -= nz * vn
                }
            }
        }
        for (vm in vendingMachines) {
            val ex = e.x - vm.x
            val ez = e.z - vm.z
            val d = hypot(ex, ez)
            val minD = 1.25f
            if (d < minD && d > 0.0001f) {
                val nx = ex / d
                val nz = ez / d
                e.x = vm.x + nx * minD
                e.z = vm.z + nz * minD
                val vn = e.vx * nx + e.vz * nz
                if (vn < 0f) {
                    e.vx -= nx * vn
                    e.vz -= nz * vn
                }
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
            player.boosterTimer > 0f -> "⚡ جاري شرب مشروب الطاقة..."
            else -> ""
        }
        val nearVm = if (player.inPlane || player.freefalling || player.dead) null else {
            vendingMachines.firstOrNull { hypot(it.x - player.x, it.z - player.z) < 7.8f }
        }
        val nearby = if (player.inPlane || player.freefalling || player.dead) {
            emptyList()
        } else {
            val hits = ArrayList<Pair<LootItem, Float>>(8)
            val maxD = 6.8f
            val maxDSq = maxD * maxD
            for (li in 0 until loot.size) {
                val item = loot[li]
                val dx = item.x - player.x
                val dz = item.z - player.z
                val dSq = dx * dx + dz * dz
                if (dSq < maxDSq) {
                    hits.add(item to dSq)
                }
            }
            if (hits.isEmpty()) {
                emptyList()
            } else {
                hits.sortBy { it.second }
                val takeCount = min(5, hits.size)
                val outList = ArrayList<NearbyLootUi>(takeCount)
                for (k in 0 until takeCount) {
                    val item = hits[k].first
                    val label = when (item.kind) {
                        -1 -> "🩹 حقيبة إسعاف"
                        -2 -> "📦 ذخيرة ×45"
                        -3 -> "🎁 دروب السماء (سلاح نادر + درع Lv.3)"
                        -4 -> "💰 عملات الميدان +${max(20, item.storedCoins)}"
                        -5 -> {
                            val wLabel = if (item.storedWeaponId > 0) GameCatalog.WEAPONS[item.storedWeaponId].name else "ذخيرة"
                            "⚰️ صندوق ميتين ($wLabel +${max(35, item.storedCoins)}💰)"
                        }
                        -6 -> "🪖 خوذة Lv.${item.storedWeaponId.coerceIn(1, 3)}"
                        -7 -> "🦺 درع Lv.${item.storedWeaponId.coerceIn(1, 3)}"
                        -8 -> "🎒 شنطة ظهر Lv.${item.storedWeaponId.coerceIn(1, 3)}"
                        -9 -> when (item.storedWeaponId) {
                            4 -> "🔭 سكوب 8x"
                            3 -> "🔭 سكوب 4x"
                            2 -> "🔭 سكوب 2x"
                            else -> "🔴 ريد دوت (1x)"
                        }
                        -10 -> if (item.storedWeaponId == 1) "💊 مسكن ألم" else "🥤 مشروب طاقة"
                        -11 -> when (item.storedWeaponId) {
                            0 -> "🔇 كاتم/معوض ارتداد"
                            1 -> "📥 مخزن موسع"
                            else -> "🦾 مقبض عمودي"
                        }
                        -12 -> "🌫️ قنبلة دخان"
                        else -> "🔫 ${GameCatalog.WEAPONS[item.kind].name}"
                    }
                    outList.add(NearbyLootUi(item.id, item.kind, label))
                }
                outList
            }
        }

        val yawDeg = (((Math.toDegrees(player.yaw.toDouble()).toFloat() % 360f) + 360f) % 360f)
        val drop = supplyDrop
        val activeScopeName = when (player.equippedScope) {
            4 -> "8x"
            3 -> "4x"
            2 -> "2x"
            1 -> "r"
            else -> wSpec.scopeType ?: "i"
        }

        if (minimapCarsDirty) {
            cachedMinimapCars = cars.map { MinimapCar(it.x, it.z) }
            minimapCarsDirty = false
        }
        if (minimapDeathCratesDirty) {
            val crates = ArrayList<MinimapCar>(12)
            for (li in 0 until loot.size) {
                val item = loot[li]
                if (item.kind == -5) crates.add(MinimapCar(item.x, item.z))
            }
            cachedDeathCrates = crates
            minimapDeathCratesDirty = false
        }
        val relDamageDeg = Math.toDegrees(wrapAngle(damageSourceAngle - player.yaw).toDouble()).toFloat()

        HudSnapshot(
            aliveCount = aliveCount,
            kills = kills,
            zoneTimerSec = max(0, zone.timer.toInt()),
            hp = max(0f, player.hp),
            armor = max(0f, player.armor),
            matchCoins = player.matchCoins,
            magAmmo = player.magAmmo,
            magSize = weaponMagSize(player.weaponId, player.hasExtendedMag),
            ammo = player.ammo,
            reloading = player.reloadingTimer > 0f,
            medkits = player.medkits,
            healingProgress = if (player.healingTimer > 0f) (1f - player.healingTimer / 1.6f).coerceIn(0f, 1f) else 0f,
            primaryWeaponName = wPrimary.name,
            primaryScopeType = activeScopeName,
            secondaryWeaponName = wSec,
            statusHint = hint,
            inPlane = player.inPlane,
            freefalling = player.freefalling,
            parachuteOpen = player.parachuteOpen,
            nearCar = nearCar,
            inCar = drivingCar != null,
            nearVendingMachine = nearVm != null,
            nearVendingLabel = nearVm?.label ?: "",
            supplyDropActive = drop != null && !drop.opened,
            supplyDropLanded = drop?.landed == true && !drop.opened,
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
                cars = cachedMinimapCars,
                vendingMachines = cachedMinimapVms,
                deathCrates = cachedDeathCrates,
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
            crosshairBloom = crosshairBloom,
            helmetLevel = player.helmetLevel,
            vestLevel = player.vestLevel,
            backpackLevel = player.backpackLevel,
            boost = player.boost,
            boostersCount = player.energyDrinks + player.painkillers,
            boosterProgress = if (player.boosterTimer > 0f) (1f - player.boosterTimer / 1.3f).coerceIn(0f, 1f) else 0f,
            equippedScope = player.equippedScope,
            ownedScopesMask = player.ownedScopesMask,
            hasCompensator = player.hasCompensator,
            hasExtendedMag = player.hasExtendedMag,
            hasForegrip = player.hasForegrip,
            fragCount = player.fragGrenades,
            smokeCount = player.smokeGrenades,
            selectedThrowable = player.selectedThrowable,
            damageDirDeg = relDamageDeg,
            damageDirAlpha = (damageSourceTimer / 1.15f).coerceIn(0f, 1f),
            killBannerTitle = killBannerTitle,
            killBannerSub = killBannerSub,
            killBannerAlpha = (killBannerTimer / 0.55f).coerceIn(0f, 1f),
            killBannerHeadshot = killBannerHeadshot,
            killStreak = killStreak,
            lastHitDamage = lastHitDamage,
            playerSpeed = if (drivingCar != null) abs(carSpeed) else player.moveSpeed
        )
    }

    fun copyRenderSnapshot(out: RenderFrameSnapshot) = synchronized(lock) {
        if (!active) {
            out.valid = false
            return@synchronized
        }
        out.valid = true
        out.mapIndex = config.mapIndex.coerceIn(0, 2)
        out.grassGeneration = grassGeneration
        out.charSkinId = config.charSkinId
        out.weaponSkinId = config.weaponSkinId
        out.planeSkinId = config.planeSkinId
        out.camFov = camFov
        out.camX = camX; out.camY = camY; out.camZ = camZ
        out.lookAtX = lookAtX; out.lookAtY = lookAtY; out.lookAtZ = lookAtZ
        out.camRoll = camRoll

        out.px = player.x; out.py = player.y; out.pz = player.z; out.pyaw = player.yaw
        out.pColorA = player.colorA; out.pColorB = player.colorB
        out.pWeaponId = player.weaponId; out.pWalkPhase = player.walkPhase; out.pMoveSpeed = player.moveSpeed
        out.pLeanAmount = player.leanAmount
        out.pReloading = player.reloadingTimer > 0f
        out.pFreefalling = player.freefalling
        out.pParachuteOpen = player.parachuteOpen
        out.pInPlane = player.inPlane
        out.pDead = player.dead
        out.pCrouching = player.crouching
        out.pProne = player.prone
        out.pAiming = player.aiming
        out.pFirstPerson = firstPerson
        out.pDriving = drivingCar != null
        out.pKick = player.kick
        out.pMuzzleFlash = player.muzzleFlashTimer > 0f
        out.pLandingDip = player.landingDip
        out.pHitFlinch = player.hitFlinch
        out.pHelmetLevel = player.helmetLevel
        out.pVestLevel = player.vestLevel
        out.pBackpackLevel = player.backpackLevel
        out.pEquippedScope = player.equippedScope

        out.zoneX = zone.x; out.zoneZ = zone.z; out.zoneR = zone.r
        val drop = supplyDrop
        out.hasSupplyDrop = drop != null
        if (drop != null) {
            out.dropX = drop.x; out.dropY = drop.y; out.dropZ = drop.z
            out.dropLanded = drop.landed; out.dropOpened = drop.opened
        }

        out.obstacles = obstacles
        out.mountains = mountains
        out.vendingMachines = vendingMachines

        out.carCount = cars.size
        while (out.cars.size < cars.size) out.cars.add(CarRenderData())
        for (i in cars.indices) {
            val s = cars[i]; val d = out.cars[i]
            d.x = s.x; d.z = s.z; d.groundY = s.groundY; d.yaw = s.yaw; d.colorHex = s.colorHex
        }

        out.botCount = bots.size
        while (out.bots.size < bots.size) out.bots.add(BotRenderData())
        for (i in bots.indices) {
            val s = bots[i]; val d = out.bots[i]
            d.x = s.x; d.y = s.y; d.z = s.z; d.yaw = s.yaw
            d.weaponId = s.weaponId; d.walkPhase = s.walkPhase; d.moveSpeed = s.moveSpeed
            d.reloading = s.reloadingTimer > 0f; d.freefalling = s.freefalling
            d.kick = s.kick; d.muzzleFlash = s.muzzleFlashTimer > 0f
            d.landingDip = s.landingDip; d.hitFlinch = s.hitFlinch; d.crouching = s.crouching
            d.colorA = s.colorA; d.colorB = s.colorB
        }

        out.remoteCount = remotePlayers.size
        while (out.remotes.size < remotePlayers.size) out.remotes.add(RemoteRenderData())
        for (i in remotePlayers.indices) {
            val s = remotePlayers[i]; val d = out.remotes[i]
            d.x = s.x; d.y = s.y; d.z = s.z; d.yaw = s.yaw
            d.targetX = s.targetX; d.targetZ = s.targetZ
            d.charSkinId = s.charSkinId; d.weaponId = s.weaponId
            d.walkPhase = s.walkPhase; d.crouching = s.crouching; d.prone = s.prone
            d.firing = s.firing; d.kick = s.kick
        }

        out.lootCount = loot.size
        while (out.loot.size < loot.size) out.loot.add(LootRenderData())
        for (i in loot.indices) {
            val s = loot[i]; val d = out.loot[i]
            d.x = s.x; d.z = s.z; d.groundY = s.groundY; d.rotY = s.rotY
            d.kind = s.kind; d.storedWeaponId = s.storedWeaponId
        }

        out.bulletCount = bullets.size
        while (out.bullets.size < bullets.size) out.bullets.add(BulletRenderData())
        for (i in bullets.indices) {
            val s = bullets[i]; val d = out.bullets[i]
            d.x = s.x; d.y = s.y; d.z = s.z; d.vx = s.vx; d.vy = s.vy; d.vz = s.vz; d.yaw = s.yaw
        }

        out.particleCount = particles.size
        while (out.particles.size < particles.size) out.particles.add(ParticleRenderData())
        for (i in particles.indices) {
            val s = particles[i]; val d = out.particles[i]
            d.x = s.x; d.y = s.y; d.z = s.z; d.age = s.age; d.maxAge = s.maxAge
            d.size = s.size; d.kind = s.kind; d.colorHex = s.colorHex; d.emissiveHex = s.emissiveHex
        }

        out.grenadeCount = grenades.size
        while (out.grenades.size < grenades.size) out.grenades.add(GrenadeRenderData())
        for (i in grenades.indices) {
            val s = grenades[i]; val d = out.grenades[i]
            d.x = s.x; d.z = s.z; d.timer = s.timer; d.colorHex = s.colorHex
        }

        out.explosionCount = explosions.size
        while (out.explosions.size < explosions.size) out.explosions.add(ExplosionRenderData())
        for (i in explosions.indices) {
            val s = explosions[i]; val d = out.explosions[i]
            d.x = s.x; d.y = s.y; d.z = s.z; d.age = s.age; d.maxAge = s.maxAge
        }

        out.smokeCount = smokeClouds.size
        while (out.smokeClouds.size < smokeClouds.size) out.smokeClouds.add(SmokeRenderData())
        for (i in smokeClouds.indices) {
            val s = smokeClouds[i]; val d = out.smokeClouds[i]
            d.x = s.x; d.y = s.y; d.z = s.z; d.timer = s.timer
        }
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= (2 * PI).toFloat()
        while (r < -PI) r += (2 * PI).toFloat()
        return r
    }

    private fun r(a: Float, b: Float): Float = a + rng.nextFloat() * (b - a)
}

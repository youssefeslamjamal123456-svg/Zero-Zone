package com.example.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SfxType
import com.example.audio.SoundEngine
import com.example.data.HudOffset
import com.example.data.PlayerProfile
import com.example.engine3d.BattleSimulation
import com.example.engine3d.HudSnapshot
import com.example.engine3d.RadarBlip
import com.example.game.GameCatalog
import com.example.ui.theme.AmberGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalSurfaceVariant
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameHudOverlay(
    sim: BattleSimulation,
    profile: PlayerProfile,
    isEditingHud: Boolean,
    isPaused: Boolean,
    coinsAwarded: Int,
    xpAwarded: Int = 0,
    zzcAwarded: Int = 0,
    levelUpTo: Int? = null,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onExitToLobby: () -> Unit,
    onFinishEdit: () -> Unit,
    onSaveHudOffset: (String, Float, Float, Float) -> Unit,
    onScaleAllHudButtons: (Float, Map<String, Pair<Float, Float>>) -> Unit,
    onMatchFinished: (HudSnapshot) -> Unit
) {
    var hud by remember { mutableStateOf(HudSnapshot()) }
    var joyCenter by remember { mutableStateOf<Offset?>(null) }
    var joyThumb by remember { mutableStateOf<Offset?>(null) }
    var showVendingShop by remember { mutableStateOf(false) }
    var vendingFeedback by remember { mutableStateOf<String?>(null) }
    var showTacticalMap by remember { mutableStateOf(false) }
    var mapFeedback by remember { mutableStateOf<String?>(null) }
    var showEmotePicker by remember { mutableStateOf(false) }
    var showTrainingWeapons by remember { mutableStateOf(false) }

    val settings = profile.settingsObj()
    val savedOffsets = profile.hudOffsets()
    var selectedHudBtnId by remember { mutableStateOf("fb") }
    var sliderScale by remember(selectedHudBtnId, savedOffsets) {
        mutableFloatStateOf((savedOffsets[selectedHudBtnId]?.scale ?: 1f).coerceIn(0.65f, 1.65f))
    }

    val soundEngine = remember { SoundEngine() }
    LaunchedEffect(settings.soundEnabled) {
        soundEngine.enabled = settings.soundEnabled
    }
    DisposableEffect(soundEngine) {
        onDispose { soundEngine.release() }
    }

    // Real Android Hardware Gyroscope Aiming
    val context = LocalContext.current
    val latestGyroActive by rememberUpdatedState(
        !isEditingHud && !isPaused && !hud.matchEnded && !hud.inPlane &&
            (settings.gyroMode == 2 || (settings.gyroMode == 1 && hud.aiming))
    )
    val latestGyroScale by rememberUpdatedState(
        valBaseScale(hud.aiming, settings.adsSensitivity, settings.sensitivity)
    )
    DisposableEffect(context, settings.gyroMode, sim) {
        if (settings.gyroMode <= 0) {
            onDispose {}
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val gyroSensor = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            if (sm == null || gyroSensor == null) {
                onDispose {}
            } else {
                val listener = object : SensorEventListener {
                    private var lastTimestampNs = 0L
                    override fun onSensorChanged(event: SensorEvent) {
                        val ts = event.timestamp
                        if (lastTimestampNs == 0L) {
                            lastTimestampNs = ts
                            return
                        }
                        val dt = ((ts - lastTimestampNs) * 1e-9f).coerceIn(0.001f, 0.05f)
                        lastTimestampNs = ts
                        if (!latestGyroActive) return
                        @Suppress("DEPRECATION")
                        val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            context.display?.rotation ?: Surface.ROTATION_90
                        } else {
                            (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                                ?.defaultDisplay?.rotation ?: Surface.ROTATION_90
                        }
                        val signFlip = if (rotation == Surface.ROTATION_270) -1f else 1f
                        val rawYawRate = event.values[0] * signFlip
                        val rawPitchRate = event.values[1] * signFlip
                        val sens = latestGyroScale
                        sim.addLookDelta(-rawYawRate * dt * sens, -rawPitchRate * dt * sens * 0.75f)
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sm.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
                onDispose { sm.unregisterListener(listener) }
            }
        }
    }

    val latestSettings by rememberUpdatedState(settings)
    LaunchedEffect(sim, isEditingHud) {
        while (true) {
            if (!isEditingHud) {
                val snap = sim.snapshotHud()
                hud = snap
                val curSettings = latestSettings
                val profileBoost = when (curSettings.sfxProfile) {
                    1 -> 1.08f
                    2 -> 1.15f
                    else -> 1.0f
                }
                val vol = (0.72f * curSettings.volumeScalar() * profileBoost).coerceIn(0.05f, 1.0f)
                val sfxList = sim.drainSoundEvents()
                for (sfx in sfxList) {
                    if (sfx == SfxType.KILL_CONFIRM && !curSettings.killSoundEnabled) continue
                    soundEngine.play(sfx, vol)
                }
                if (snap.matchEnded) {
                    onMatchFinished(snap)
                }
            }
            delay(33L)
        }
    }

    LaunchedEffect(vendingFeedback) {
        if (vendingFeedback != null) {
            delay(2200L)
            vendingFeedback = null
        }
    }

    LaunchedEffect(hud.nearVendingMachine) {
        if (!hud.nearVendingMachine && showVendingShop) {
            showVendingShop = false
        }
    }

    BackHandler {
        if (showTrainingWeapons) showTrainingWeapons = false
        else if (showEmotePicker) showEmotePicker = false
        else if (showVendingShop) showVendingShop = false
        else if (isEditingHud) onFinishEdit()
        else if (isPaused) onResume()
        else onPause()
    }

    // Use LTR layout inside the HUD overlay so left-half joystick & right-half fire/jump match spatial muscle memory
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isEditingHud) {
                        Modifier.pointerInput(sim) {
                            val activePointers = mutableMapOf<Long, PointerTrack>()
                            awaitEachGesture {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val halfW = size.width * 0.5f
                                    for (change in event.changes) {
                                        val id = change.id.value
                                        if (change.pressed) {
                                            val existing = activePointers[id]
                                            if (existing == null) {
                                                activePointers[id] = PointerTrack(
                                                    isMove = change.position.x < halfW,
                                                    startX = change.position.x,
                                                    startY = change.position.y,
                                                    lastX = change.position.x,
                                                    lastY = change.position.y
                                                )
                                            } else {
                                                if (!existing.isMove) {
                                                    val dx = change.position.x - existing.lastX
                                                    val dy = change.position.y - existing.lastY
                                                    val ySign = if (latestSettings.invertLookY) -0.0025f else 0.0025f
                                                    sim.addLookDelta(dx * 0.0045f, dy * ySign)
                                                }
                                                existing.lastX = change.position.x
                                                existing.lastY = change.position.y
                                            }
                                        } else {
                                            activePointers.remove(id)
                                        }
                                    }
                                    var mx = 0f
                                    var my = 0f
                                    var activeMove: PointerTrack? = null
                                    for (track in activePointers.values) {
                                        if (track.isMove) {
                                            activeMove = track
                                            val dx = track.lastX - track.startX
                                            val dy = track.lastY - track.startY
                                            val d = hypot(dx, dy)
                                            if (d > 1f) {
                                                val k = min(1f, d / 110f)
                                                mx = (dx / d) * k
                                                my = (dy / d) * k
                                            }
                                        }
                                    }
                                    if (activeMove != null) {
                                        val origin = Offset(activeMove.startX, activeMove.startY)
                                        joyCenter = origin
                                        joyThumb = Offset(
                                            origin.x + mx * 75f,
                                            origin.y + my * 75f
                                        )
                                    } else {
                                        joyCenter = null
                                        joyThumb = null
                                    }
                                    sim.moveX = mx
                                    sim.moveY = my
                                    if (event.changes.none { it.pressed }) {
                                        activePointers.clear()
                                        sim.moveX = 0f
                                        sim.moveY = 0f
                                        joyCenter = null
                                        joyThumb = null
                                        break
                                    }
                                }
                            }
                        }
                    } else Modifier
                )
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }

            val defaultFractions = remember(widthPx, heightPx, density) {
                fun defPos(
                    size: Dp,
                    defaultRight: Dp,
                    defaultBottom: Dp? = null,
                    defaultTop: Dp? = null,
                    defaultLeft: Dp? = null
                ): Pair<Float, Float> {
                    val sPx = with(density) { size.toPx() }
                    val dx = if (defaultLeft != null) with(density) { defaultLeft.toPx() } else widthPx - with(density) { defaultRight.toPx() } - sPx
                    val dy = if (defaultTop != null) with(density) { defaultTop.toPx() } else heightPx - with(density) { (defaultBottom ?: 30.dp).toPx() } - sPx
                    return (dx / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f) to (dy / heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                }
                mapOf(
                    "fl" to defPos(64.dp, 0.dp, defaultLeft = 26.dp, defaultTop = 186.dp),
                    "fb" to defPos(82.dp, 24.dp, defaultBottom = 34.dp),
                    "sc" to defPos(54.dp, 28.dp, defaultBottom = 130.dp),
                    "jb" to defPos(54.dp, 122.dp, defaultBottom = 36.dp),
                    "cb" to defPos(50.dp, 122.dp, defaultBottom = 98.dp),
                    "pn" to defPos(50.dp, 180.dp, defaultBottom = 36.dp),
                    "rl" to defPos(50.dp, 28.dp, defaultBottom = 194.dp),
                    "pl" to defPos(48.dp, 180.dp, defaultBottom = 96.dp),
                    "pr" to defPos(48.dp, 180.dp, defaultBottom = 152.dp),
                    "sw" to defPos(48.dp, 88.dp, defaultBottom = 158.dp),
                    "gr" to defPos(48.dp, 238.dp, defaultBottom = 96.dp),
                    "vb" to defPos(48.dp, 12.dp, defaultTop = 12.dp),
                    "cab" to defPos(48.dp, 12.dp, defaultTop = 68.dp),
                    "ab" to defPos(48.dp, 12.dp, defaultTop = 124.dp),
                    "gb" to defPos(48.dp, 12.dp, defaultTop = 180.dp),
                    "sl" to defPos(48.dp, 122.dp, defaultBottom = 156.dp),
                    "op" to defPos(50.dp, 0.dp, defaultLeft = 26.dp, defaultTop = 262.dp)
                )
            }

            // Night Vision tactical emerald vignette
            if (hud.nightVisionOn && !isEditingHud) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0x1418FF55), Color(0x38053010))
                            )
                        )
                )
            }

            // Flashbang blind screen overlay
            if (hud.flashBlindAlpha > 0.01f && !isEditingHud) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = hud.flashBlindAlpha.coerceIn(0f, 0.96f)))
                )
            }

            // Red damage vignette + directional hit indicator arc
            if (hud.damageFlash > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color.Transparent, Color.Red.copy(alpha = (hud.damageFlash * 0.55f).coerceIn(0f, 0.72f)))
                            )
                        )
                )
            }
            if (hud.damageDirAlpha > 0.02f) {
                DirectionalDamageArc(
                    relDeg = hud.damageDirDeg,
                    alpha = hud.damageDirAlpha
                )
            }

            // Virtual Joystick Ring & Thumb Knob (PUBG Mobile style)
            val jc = joyCenter
            val jt = joyThumb
            if (jc != null && jt != null && !isEditingHud) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.25f),
                        radius = 78f,
                        center = jc
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f),
                        radius = 78f,
                        center = jc,
                        style = Stroke(width = 3f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.75f),
                        radius = 28f,
                        center = jt
                    )
                }
            }

            // Sprint / High-speed radial tunnel vignette
            val speedRatio = when {
                hud.nitroActive -> 0.34f
                hud.inCar && hud.playerSpeed > 14f -> ((hud.playerSpeed - 14f) / 11f).coerceIn(0f, 1f) * 0.24f
                !hud.aiming && !hud.inPlane && !hud.freefalling && hud.playerSpeed > 6.8f -> ((hud.playerSpeed - 6.8f) / 2.2f).coerceIn(0f, 1f) * 0.14f
                else -> 0f
            }
            if (speedRatio > 0.01f) {
                val vignetteColor = if (hud.nitroActive) Color(0xFF002438) else Color(0xFF061018)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color.Transparent, Color.Transparent, vignetteColor.copy(alpha = speedRatio))
                            )
                        )
                )
            }

            // PUBG Scope Overlay / Dynamic Crosshair + Hitmarker
            if (hud.aiming && !hud.inPlane && !hud.freefalling && !hud.inCar) {
                PubgScopeOverlay(
                    scopeMode = hud.primaryScopeType,
                    targetLocked = hud.targetLocked
                )
            } else if (!hud.inPlane) {
                PubgCrosshairOverlay(
                    targetLocked = hud.targetLocked,
                    bloom = hud.crosshairBloom,
                    colorIdx = settings.crosshairColor
                )
            }

            if (hud.hitmarkerActive) {
                HitmarkerOverlay(
                    isHeadshot = hud.hitmarkerHeadshot,
                    damage = hud.lastHitDamage
                )
            }

            // Top-Center PUBG Compass Bar + Radar Blips + Red Zone Warning + Elimination Banner
            if (!isEditingHud) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompassBar(yawDeg = hud.playerYawDeg, radarBlips = hud.radarBlips)
                    if (hud.redZoneWarning) {
                        Surface(
                            color = Color(0xDD4D0C0C),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(1.3.dp, Color(0xFFFF4D4D), RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = "⚠️ منطقة قصف جوي RED ZONE — احتمِ فوراً!",
                                color = Color(0xFFFFD84D),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (hud.killBannerAlpha > 0.02f && hud.killBannerTitle.isNotEmpty()) {
                        KillEliminationBanner(
                            title = hud.killBannerTitle,
                            subtitle = hud.killBannerSub,
                            streak = hud.killStreak,
                            isHeadshot = hud.killBannerHeadshot,
                            alpha = hud.killBannerAlpha
                        )
                    }
                }
            }

            // Top-Left Info (ALIVE / KILLS badges), Mode Badges, FPS, Minimap & Kill Feed
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    HudCounterBadge(label = "ALIVE", value = "${hud.aliveCount}", accent = Color.White)
                    HudCounterBadge(label = "KILLS", value = "${hud.kills}", accent = AmberGold)
                    Surface(
                        color = Color(0xCC241C08),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.border(1.dp, AmberGold.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = "💰 ${hud.matchCoins}",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (hud.armor > 0.5f) {
                        Surface(
                            color = Color(0xCC0D2330),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, Color(0xFF47C5FB), RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = "🛡️ ${hud.armor.roundToInt()}",
                                color = Color(0xFF5CE1FF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    val modeChipText = when (hud.mode) {
                        "arena" -> "🔵 ${hud.teamBlueKills} ⚔️ ${hud.teamRedKills} 🔴 • ${hud.arenaTimeLeftSec}s"
                        "zombie" -> "🧟 موجة ${hud.zombieWave} • 🔵 ${hud.zoneTimerSec}s"
                        "training" -> "🎪 ساحة التدريب ∞"
                        "payload" -> "🚀 أسلحة ثقيلة • 🔵 ${hud.zoneTimerSec}s"
                        "sniper" -> "🎯 قناصات • 🔵 ${hud.zoneTimerSec}s"
                        else -> "🔵 ${hud.zoneTimerSec}s"
                    }
                    Surface(
                        color = Color(0xAA0D1410),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.border(
                            1.dp,
                            if (hud.isArenaMode || hud.mode == "zombie") AmberGold else Color(0x8833A3FF),
                            RoundedCornerShape(6.dp)
                        )
                    ) {
                        Text(
                            text = modeChipText,
                            color = if (hud.isArenaMode || hud.mode == "zombie") AmberGold else Color(0xFF7FD1FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (hud.allyCount > 0) {
                        Surface(
                            color = Color(0xCC08242C),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = "👥 ${hud.allyAliveCount + 1}/${hud.allyCount + 1}",
                                color = Color(0xFF00E5FF),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (hud.adrenalineActive) {
                        Surface(
                            color = Color(0xCC2C1D04),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, AmberGold, RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = "⚡ أدرينالين +14%",
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (hud.supplyDropActive) {
                        Surface(
                            color = Color(0xCC3B1010),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, Color(0xFFFF5252), RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = if (hud.supplyDropLanded) "🎁 دروب على الأرض!" else "✈️ دروب ينزل 🎁",
                                color = Color(0xFFFFD84D),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (hud.remotePlayerCount > 0) {
                        Surface(
                            color = Color(0xAA0E2822),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, Color(0xFF39D9B8), RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = "🌐 أونلاين: ${hud.remotePlayerCount + 1}",
                                color = Color(0xFF39D9B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (settings.showFps) {
                        Text(
                            text = "${hud.fps} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8CFF99),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                    hud.minimap?.let {
                        MinimapCanvas(
                            snapshot = it,
                            onClick = {
                                if (!isEditingHud) {
                                    mapFeedback = null
                                    showTacticalMap = true
                                }
                            }
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (hud.activeWeatherLabel.isNotBlank()) {
                            Surface(
                                color = Color(0xAA0E1412),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                            ) {
                                Text(
                                    text = hud.activeWeatherLabel,
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (hud.isNightAtmosphere || hud.nightVisionOn) {
                            Surface(
                                color = if (hud.nightVisionOn) Color(0xCC0D3816) else Color(0xAA101618),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (hud.nightVisionOn) Color(0xFF42FF75) else Color(0xFF5CE1FF),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable(enabled = !isEditingHud) { sim.toggleNightVision() }
                                    .testTag("hud_nvg_toggle")
                            ) {
                                Text(
                                    text = if (hud.nightVisionOn) "🟢 رؤية ليلية ON" else "🌙 رؤية ليلية",
                                    color = if (hud.nightVisionOn) Color(0xFF6DFF8D) else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (hud.mode == "training" && !isEditingHud) {
                            Surface(
                                color = Color(0xCC241C08),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .border(1.dp, AmberGold, RoundedCornerShape(6.dp))
                                    .clickable { showTrainingWeapons = true }
                                    .testTag("hud_training_weapons_button")
                            ) {
                                Text(
                                    text = "🎯 أسلحة التدريب",
                                    color = AmberGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                if (hud.killFeed.isNotEmpty() && !isEditingHud) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        hud.killFeed.take(3).forEach { entry ->
                            Surface(
                                color = if (entry.isPlayer) Color(0xCC4B3308) else Color(0x99121614),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = entry.text,
                                    color = if (entry.isPlayer) AmberGold else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Nearby Loot Pickup List (Top-End)
            if (hud.nearbyLoot.isNotEmpty() && !isEditingHud) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .safeDrawingPadding()
                        .padding(top = 8.dp, end = 78.dp)
                        .width(214.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hud.nearbyLoot.forEach { item ->
                        val cardBorder = when (item.kind) {
                            -5 -> Color(0xFF44EE77)
                            -3 -> Color(0xFFFF5252)
                            -4 -> AmberGold
                            -6, -7, -8 -> Color(0xFF5CE1FF)
                            -9, -11 -> Color(0xFFFF9800)
                            -10 -> Color(0xFFFF6D00)
                            -12 -> Color(0xFF90A4AE)
                            else -> AmberGold.copy(alpha = 0.55f)
                        }
                        val cardBg = when (item.kind) {
                            -5 -> Color(0xDC0E2414)
                            -3 -> Color(0xDC2A1014)
                            -6, -7, -8 -> Color(0xDC0E1F28)
                            else -> Color(0xCC111612)
                        }
                        Surface(
                            color = cardBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.2.dp, cardBorder, RoundedCornerShape(8.dp))
                                .clickable { sim.pickLoot(item.id) }
                        ) {
                            Text(
                                text = item.label,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Bottom-Center PUBG Health, Healing Progress, Vending Shop Prompt & Dual Weapon Cards
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (hud.nearVendingMachine && !isEditingHud && !showVendingShop) {
                    Button(
                        onClick = { showVendingShop = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00E5FF),
                            contentColor = Color(0xFF081418)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.5.dp, AmberGold, RoundedCornerShape(10.dp))
                            .testTag("open_vending_shop_button")
                    ) {
                        Text(
                            text = "🛒 افتح ${hud.nearVendingLabel.ifBlank { "ماكينة المعدات" }} (${hud.matchCoins} 💰)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                if ((hud.playerKnocked || hud.canReviveAlly) && !isEditingHud) {
                    Button(
                        onClick = { sim.reviveOrSelfRevive() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF42E67C),
                            contentColor = Color(0xFF06160A)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.5.dp, AmberGold, RoundedCornerShape(10.dp))
                            .testTag("hud_revive_button")
                    ) {
                        Text(
                            text = if (hud.playerKnocked) "🩹 إنعاش ذاتي (اضغط بسرعة)" else "🩹 إنعاش الحليف",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                if (hud.inCar && !isEditingHud) {
                    val kmh = (hud.playerSpeed * 4.6f).roundToInt()
                    val vLabel = when (hud.inVehicleType) {
                        1 -> "🏍️ دراجة"
                        2 -> "🛡️ مدرعة"
                        3 -> "🚤 قارب"
                        else -> "🚙 جيب"
                    }
                    DisposableEffect(Unit) {
                        onDispose { sim.setNitroActive(false) }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xCC0A141A),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(
                                1.2.dp,
                                if (hud.nitroActive) Color(0xFF00E5FF) else Color(0xFF47C5FB),
                                RoundedCornerShape(10.dp)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (hud.nitroActive) "🔥 $vLabel • $kmh KM/H" else "$vLabel • $kmh KM/H",
                                    color = if (hud.nitroActive || kmh >= 85) AmberGold else Color(0xFF5CE1FF),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Box(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xAA000000))
                                ) {
                                    val vHp = hud.carHpPct.coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(vHp)
                                            .background(if (vHp > 0.35f) HealthGreen else TacticalCrimson)
                                    )
                                }
                            }
                        }

                        // Vehicle Nitro Boost Hold Control
                        Surface(
                            color = if (hud.nitroActive) Color(0xDD0B3548) else Color(0xCC111920),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 104.dp, minHeight = 48.dp)
                                .border(
                                    1.4.dp,
                                    if (hud.nitroActive) Color(0xFF00E5FF) else Color(0xFFFF8F00),
                                    RoundedCornerShape(10.dp)
                                )
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown()
                                        sim.setNitroActive(true)
                                        try {
                                            do {
                                                val ev = awaitPointerEvent()
                                            } while (ev.changes.any { it.pressed })
                                        } finally {
                                            sim.setNitroActive(false)
                                        }
                                    }
                                }
                                .testTag("hud_car_nitro_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (hud.nitroActive) "🔥 نيترو ON" else "⚡ NITRO",
                                    color = if (hud.nitroActive) Color(0xFF5CE1FF) else Color(0xFFFFB74D),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Box(
                                    modifier = Modifier
                                        .width(80.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xAA000000))
                                ) {
                                    val nPct = hud.carNitroPct.coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(nPct)
                                            .background(
                                                if (hud.nitroActive) Color(0xFF00E5FF) else Color(0xFFFF8F00)
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
                if (hud.aiming && !hud.inCar && !hud.inPlane && !hud.freefalling && !isEditingHud) {
                    DisposableEffect(Unit) {
                        onDispose { sim.setHoldBreath(false) }
                    }
                    Surface(
                        color = if (hud.holdBreathActive) Color(0xDD0A2E38) else Color(0xCC11181C),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 132.dp, minHeight = 48.dp)
                            .border(
                                1.3.dp,
                                if (hud.holdBreathActive) Color(0xFF00E5FF) else Color(0xFF64B5F6),
                                RoundedCornerShape(10.dp)
                            )
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown()
                                    sim.setHoldBreath(true)
                                    try {
                                        do {
                                            val ev = awaitPointerEvent()
                                        } while (ev.changes.any { it.pressed })
                                    } finally {
                                        sim.setHoldBreath(false)
                                    }
                                }
                            }
                            .testTag("hud_hold_breath_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (hud.holdBreathActive) "🎯 مثبت الآن" else "🫁 ثبات النيشان",
                                color = if (hud.holdBreathActive) Color(0xFF5CE1FF) else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xAA000000))
                            ) {
                                val bPct = hud.holdBreathPct.coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(bPct)
                                        .background(
                                            when {
                                                hud.holdBreathActive -> Color(0xFF00E5FF)
                                                bPct > 0.35f -> HealthGreen
                                                else -> AmberGold
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
                if (hud.swimming && !isEditingHud) {
                    Surface(
                        color = Color(0xCC0A283A),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, Color(0xFF47C5FB), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "🏊 سباحة",
                            color = Color(0xFF8BE5FF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                if (showEmotePicker && !isEditingHud) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GameCatalog.EMOTE_NAMES.forEachIndexed { idx, label ->
                            Surface(
                                color = Color(0xDD1A2024),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .border(1.dp, AmberGold.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        sim.triggerEmote(idx)
                                        showEmotePicker = false
                                    }
                                    .testTag("hud_emote_$idx")
                            ) {
                                Text(
                                    text = label,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                if (hud.statusHint.isNotEmpty()) {
                    Surface(
                        color = Color(0xBA0E1410),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, AmberGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = hud.statusHint,
                            color = AmberGold,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                if (hud.healingProgress > 0f || hud.boosterProgress > 0f) {
                    val prog = if (hud.boosterProgress > 0f) hud.boosterProgress else hud.healingProgress
                    val barCol = if (hud.boosterProgress > 0f) Color(0xFFFF9800) else Color(0xFF42E67C)
                    Box(
                        modifier = Modifier
                            .width(160.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xAA000000))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(prog.coerceIn(0f, 1f))
                                .background(barCol)
                        )
                    }
                }

                // PUBG Armor / Helmet / Backpack & Tactical Quick Chips Row
                if (!isEditingHud) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PubgGearChip("🪖", hud.helmetLevel)
                        PubgGearChip("🦺", hud.vestLevel)
                        PubgGearChip("🎒", hud.backpackLevel)
                        if (hud.hasCompensator) PubgAttachPill("COMP")
                        if (hud.hasExtendedMag) PubgAttachPill("MAG+")
                        if (hud.hasForegrip) PubgAttachPill("GRIP")
                        // Scope Cycle Chip
                        val scopeText = when (hud.equippedScope) {
                            4 -> "8x"
                            3 -> "4x"
                            2 -> "2x"
                            1 -> "RedDot"
                            else -> "Iron"
                        }
                        Surface(
                            color = Color(0xCC1B2834),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(1.dp, Color(0xFF5CE1FF).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .clickable { sim.cycleScope() }
                                .testTag("hud_scope_cycle_button")
                        ) {
                            Text(
                                text = "🔭 $scopeText",
                                color = Color(0xFF5CE1FF),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        // Fire Mode Toggle
                        Surface(
                            color = if (hud.singleFireMode) Color(0xCC3B2408) else Color(0xCC132218),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (hud.singleFireMode) AmberGold else Color(0xFF6DFF6D).copy(alpha = 0.6f),
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable { sim.toggleFireMode() }
                                .testTag("hud_fire_mode_button")
                        ) {
                            Text(
                                text = if (hud.singleFireMode) "1x فردي" else "AUTO",
                                color = if (hud.singleFireMode) AmberGold else Color(0xFF9BFF9B),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        // Tactical Ping Marker
                        Surface(
                            color = Color(0xCC1B2226),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(1.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .clickable { sim.placePingMarker() }
                                .testTag("hud_ping_button")
                        ) {
                            Text("📍", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                        }
                        // Weapon Inspect
                        Surface(
                            color = Color(0xCC1B2226),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .clickable { sim.triggerWeaponInspect() }
                                .testTag("hud_inspect_button")
                        ) {
                            Text("🔍", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                        }
                        // Emote Wheel Toggle
                        Surface(
                            color = Color(0xCC261B2E),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(1.dp, Color(0xFFE07BFF).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .clickable { showEmotePicker = !showEmotePicker }
                                .testTag("hud_emote_toggle_button")
                        ) {
                            Text("🕺", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                        }
                    }
                }

                // Medkit + Booster + Primary/Secondary Weapon Cards + 4-Throwable Mode
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (hud.medkits > 0 && hud.hp < 95f) Color(0xCC1E4F2C) else Color(0xAA141814),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (hud.medkits > 0 && hud.hp < 95f) HealthGreen else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = !isEditingHud) { sim.useMedkit() }
                            .testTag("hud_medkit_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🩹", fontSize = 13.sp)
                            Text("x${hud.medkits}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Energy Drink / Painkiller Booster Button
                    Surface(
                        color = if (hud.boostersCount > 0) Color(0xCC3B240A) else Color(0xAA141814),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (hud.boostersCount > 0) Color(0xFFFF9800) else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = !isEditingHud) { sim.useBooster() }
                            .testTag("hud_booster_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🥤", fontSize = 13.sp)
                            Text("x${hud.boostersCount}", color = Color(0xFFFFC107), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Active Weapon Card
                    Surface(
                        color = Color(0xCC131814),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(1.5.dp, AmberGold, RoundedCornerShape(8.dp))
                            .clickable(enabled = !isEditingHud) { sim.startReload() }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = hud.primaryWeaponName.ifBlank { "سلاح" },
                                color = AmberGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hud.reloading) "RELOAD..." else "${hud.magAmmo} / ${hud.ammo}",
                                color = if (hud.magAmmo <= 3) TacticalCrimson else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    // Secondary Weapon Card
                    if (hud.secondaryWeaponName != null) {
                        Surface(
                            color = Color(0x99131814),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .clickable(enabled = !isEditingHud) { sim.swapWeapon() }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = hud.secondaryWeaponName ?: "",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("⇄ تبديل", color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp)
                            }
                        }
                    }

                    // Throwable Type Toggle (Frag / Smoke / Molotov / Flashbang)
                    val throwEmoji = when (hud.selectedThrowable) {
                        1 -> "🌫️"
                        2 -> "🔥"
                        3 -> "⚡"
                        else -> "💣"
                    }
                    val throwCount = when (hud.selectedThrowable) {
                        1 -> hud.smokeCount
                        2 -> hud.molotovCount
                        3 -> hud.flashCount
                        else -> hud.fragCount
                    }
                    val throwBorder = when (hud.selectedThrowable) {
                        1 -> Color(0xFF90CAF9)
                        2 -> Color(0xFFFF6D00)
                        3 -> Color(0xFFFFF176)
                        else -> Color(0xFFFF8A65)
                    }
                    Surface(
                        color = Color(0xCC141B1E),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(1.dp, throwBorder, RoundedCornerShape(8.dp))
                            .clickable(enabled = !isEditingHud) { sim.toggleThrowableType() }
                            .testTag("hud_throwable_toggle_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(throwEmoji, fontSize = 13.sp)
                            Text(
                                text = "$throwCount ⇄",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // PUBG Boost Energy Segmented Bar (above HP Bar)
                if (!isEditingHud) {
                    Box(
                        modifier = Modifier
                            .width(226.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xAA0C0F0D))
                            .border(0.6.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
                    ) {
                        val boostFrac = (hud.boost / 100f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(boostFrac)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFFF9800), Color(0xFFFFD54F))
                                    )
                                )
                        )
                    }
                }

                // PUBG White/Red HP Bar
                Box(
                    modifier = Modifier
                        .width(226.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xAA0C0F0D))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                ) {
                    val hpFrac = (hud.hp / 100f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(hpFrac)
                            .background(if (hud.hp > 35f) Color(0xFFEBEFF2) else Color(0xFFEE3B3B))
                    )
                    Text(
                        text = "HP ${hud.hp.roundToInt()}",
                        color = if (hud.hp > 55f) Color(0xFF141814) else Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // Edit Mode Control Panel (Drag + Individual/Global Button Resize)
            if (isEditingHud) {
                Surface(
                    color = Color(0xE0101612),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(top = 8.dp)
                        .width(340.dp)
                        .border(1.5.dp, AmberGold, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🎛️ ${hudButtonDisplayName(selectedHudBtnId)} (${(sliderScale * 100).roundToInt()}%)",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Button(
                                onClick = onFinishEdit,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                modifier = Modifier.testTag("hud_edit_done_button")
                            ) {
                                Text("✔ حفظ", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                        Slider(
                            value = sliderScale,
                            onValueChange = { sliderScale = it },
                            valueRange = 0.65f..1.65f,
                            onValueChangeFinished = {
                                val existing = savedOffsets[selectedHudBtnId]
                                val fallback = defaultFractions[selectedHudBtnId] ?: (0.5f to 0.5f)
                                onSaveHudOffset(
                                    selectedHudBtnId,
                                    existing?.x ?: fallback.first,
                                    existing?.y ?: fallback.second,
                                    sliderScale
                                )
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = AmberGold,
                                activeTrackColor = AmberGold,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.testTag("hud_scale_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "اسحب أي زر لتغيير مكانه أو اضغط عليه لتغيير حجمه",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 9.sp,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { onScaleAllHudButtons(sliderScale, defaultFractions) },
                                modifier = Modifier.testTag("hud_scale_all_button")
                            ) {
                                Text("تطبيق الحجم للكل", color = Color(0xFF5CE1FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Left Claw Fire Button (PUBG signature dual-fire setup)
            if (settings.leftHandFireButton || isEditingHud) {
                HudActionButton(
                    id = "fl",
                    label = "FIRE",
                    size = 64.dp,
                    defaultRight = 0.dp,
                    defaultLeft = 26.dp,
                    defaultTop = 186.dp,
                    bgColor = Color(0x88EE3333),
                    borderWidth = 2.5.dp,
                    hudStyle = settings.hudStyle,
                    savedOffset = savedOffsets["fl"],
                    scaleOverride = if (isEditingHud && selectedHudBtnId == "fl") sliderScale else null,
                    isSelectedForEdit = isEditingHud && selectedHudBtnId == "fl",
                    onSelectForEdit = { selectedHudBtnId = "fl" },
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isEditing = isEditingHud,
                    onSaveOffset = onSaveHudOffset,
                    onPressDown = { sim.firing = true },
                    onPressUp = { sim.firing = false },
                    onClick = {}
                )
            }

            // Right Fire Button
            HudActionButton(
                id = "fb",
                label = "FIRE",
                size = 82.dp,
                defaultRight = 24.dp,
                defaultBottom = 34.dp,
                bgColor = Color(0x99EE3333),
                borderWidth = 3.dp,
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["fb"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "fb") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "fb",
                onSelectForEdit = { selectedHudBtnId = "fb" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onPressDown = { sim.firing = true },
                onPressUp = { sim.firing = false },
                onClick = {}
            )

            // ADS / Scope Button
            HudActionButton(
                id = "sc",
                label = "ADS",
                size = 54.dp,
                defaultRight = 28.dp,
                defaultBottom = 130.dp,
                bgColor = if (hud.aiming) Color(0xCCFFB020) else Color(0x880B100E),
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["sc"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "sc") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "sc",
                onSelectForEdit = { selectedHudBtnId = "sc" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onPressDown = { if (settings.holdToAim) sim.aiming = true },
                onPressUp = { if (settings.holdToAim) sim.aiming = false },
                onClick = { if (!settings.holdToAim) sim.toggleAiming() }
            )

            // Jump / Parachute Button
            HudActionButton(
                id = "jb",
                label = if (hud.inPlane || hud.freefalling) "CHUTE" else "JUMP",
                size = 54.dp,
                defaultRight = 122.dp,
                defaultBottom = 36.dp,
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["jb"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "jb") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "jb",
                onSelectForEdit = { selectedHudBtnId = "jb" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.jumpOrParachute() }
            )

            // Crouch Button
            HudActionButton(
                id = "cb",
                label = "CROUCH",
                size = 50.dp,
                defaultRight = 122.dp,
                defaultBottom = 98.dp,
                bgColor = if (hud.crouching) Color(0xCC2A5C2A) else Color(0x880B100E),
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["cb"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "cb") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "cb",
                onSelectForEdit = { selectedHudBtnId = "cb" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleCrouch() }
            )

            // Prone Button
            HudActionButton(
                id = "pn",
                label = "PRONE",
                size = 50.dp,
                defaultRight = 180.dp,
                defaultBottom = 36.dp,
                bgColor = if (hud.prone) Color(0xCC2A5C2A) else Color(0x880B100E),
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["pn"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "pn") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "pn",
                onSelectForEdit = { selectedHudBtnId = "pn" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleProne() }
            )

            // Reload Button
            HudActionButton(
                id = "rl",
                label = "RELOAD",
                size = 50.dp,
                defaultRight = 28.dp,
                defaultBottom = 194.dp,
                bgColor = if (hud.reloading) Color(0xCCFFB020) else Color(0x880B100E),
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["rl"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "rl") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "rl",
                onSelectForEdit = { selectedHudBtnId = "rl" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.startReload() }
            )

            // Peek Left & Peek Right
            if (settings.peekEnabled || isEditingHud) {
                HudActionButton(
                    id = "pl",
                    label = "L",
                    size = 48.dp,
                    defaultRight = 180.dp,
                    defaultBottom = 96.dp,
                    bgColor = if (hud.leanDir < 0) Color(0xCC2A5C2A) else Color(0x880B100E),
                    hudStyle = settings.hudStyle,
                    savedOffset = savedOffsets["pl"],
                    scaleOverride = if (isEditingHud && selectedHudBtnId == "pl") sliderScale else null,
                    isSelectedForEdit = isEditingHud && selectedHudBtnId == "pl",
                    onSelectForEdit = { selectedHudBtnId = "pl" },
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isEditing = isEditingHud,
                    onSaveOffset = onSaveHudOffset,
                    onPressDown = { sim.leanInput = -1f },
                    onPressUp = { sim.leanInput = 0f },
                    onClick = {}
                )

                HudActionButton(
                    id = "pr",
                    label = "R",
                    size = 48.dp,
                    defaultRight = 180.dp,
                    defaultBottom = 152.dp,
                    bgColor = if (hud.leanDir > 0) Color(0xCC2A5C2A) else Color(0x880B100E),
                    hudStyle = settings.hudStyle,
                    savedOffset = savedOffsets["pr"],
                    scaleOverride = if (isEditingHud && selectedHudBtnId == "pr") sliderScale else null,
                    isSelectedForEdit = isEditingHud && selectedHudBtnId == "pr",
                    onSelectForEdit = { selectedHudBtnId = "pr" },
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isEditing = isEditingHud,
                    onSaveOffset = onSaveHudOffset,
                    onPressDown = { sim.leanInput = 1f },
                    onPressUp = { sim.leanInput = 0f },
                    onClick = {}
                )
            }

            // Parkour Tactical Slide Button
            if (settings.slideButtonEnabled || isEditingHud) {
                HudActionButton(
                    id = "sl",
                    label = "SLIDE",
                    size = 48.dp,
                    defaultRight = 122.dp,
                    defaultBottom = 156.dp,
                    bgColor = if (hud.sliding) Color(0xCC00B8D4) else Color(0x880B100E),
                    hudStyle = settings.hudStyle,
                    savedOffset = savedOffsets["sl"],
                    scaleOverride = if (isEditingHud && selectedHudBtnId == "sl") sliderScale else null,
                    isSelectedForEdit = isEditingHud && selectedHudBtnId == "sl",
                    onSelectForEdit = { selectedHudBtnId = "sl" },
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isEditing = isEditingHud,
                    onSaveOffset = onSaveHudOffset,
                    onClick = { sim.triggerSlide() }
                )
            }

            // Operator Skill Button (UAV Recon / Kinetic Shield)
            val opLabel = when {
                hud.operatorSkillActiveSec > 0 -> "ACT:${hud.operatorSkillActiveSec}"
                hud.operatorSkillCooldownSec > 0 -> "${hud.operatorSkillCooldownSec}"
                settings.operatorSkill == 1 -> "SHIELD"
                else -> "UAV"
            }
            HudActionButton(
                id = "op",
                label = opLabel,
                size = 50.dp,
                defaultRight = 0.dp,
                defaultLeft = 26.dp,
                defaultTop = 262.dp,
                bgColor = when {
                    hud.operatorSkillActiveSec > 0 -> Color(0xCC00C853)
                    hud.operatorSkillReady -> Color(0xCC0D47A1)
                    else -> Color(0x88101418)
                },
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["op"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "op") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "op",
                onSelectForEdit = { selectedHudBtnId = "op" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.triggerOperatorSkill() }
            )

            // Swap Weapon
            HudActionButton(
                id = "sw",
                label = "SWAP",
                size = 48.dp,
                defaultRight = 88.dp,
                defaultBottom = 158.dp,
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["sw"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "sw") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "sw",
                onSelectForEdit = { selectedHudBtnId = "sw" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.swapWeapon() }
            )

            // Throwable Action Button (Frag / Smoke / Molotov / Flashbang)
            HudActionButton(
                id = "gr",
                label = when {
                    hud.grenadeCooldown > 0.1f -> "${hud.grenadeCooldown.roundToInt()}"
                    hud.selectedThrowable == 1 -> "SMOKE"
                    hud.selectedThrowable == 2 -> "MOLO"
                    hud.selectedThrowable == 3 -> "FLASH"
                    else -> "FRAG"
                },
                size = 48.dp,
                defaultRight = 238.dp,
                defaultBottom = 96.dp,
                bgColor = when (hud.selectedThrowable) {
                    1 -> Color(0x88243842)
                    2 -> Color(0x885C2408)
                    3 -> Color(0x884B4610)
                    else -> Color(0x880B100E)
                },
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["gr"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "gr") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "gr",
                onSelectForEdit = { selectedHudBtnId = "gr" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.throwGrenade() }
            )

            // FPP / TPP Toggle
            HudActionButton(
                id = "vb",
                label = if (hud.firstPerson) "FPP" else "TPP",
                size = 48.dp,
                defaultRight = 12.dp,
                defaultTop = 12.dp,
                bgColor = if (hud.firstPerson) Color(0xCC2A5C2A) else Color(0x880B100E),
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["vb"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "vb") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "vb",
                onSelectForEdit = { selectedHudBtnId = "vb" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleFirstPerson() }
            )

            // Vehicle Enter / Exit
            if (hud.inCar || hud.nearCar || isEditingHud) {
                HudActionButton(
                    id = "cab",
                    label = "CAR",
                    size = 48.dp,
                    defaultRight = 12.dp,
                    defaultTop = 68.dp,
                    bgColor = if (hud.inCar) Color(0xCCFFB020) else Color(0x880B100E),
                    hudStyle = settings.hudStyle,
                    savedOffset = savedOffsets["cab"],
                    scaleOverride = if (isEditingHud && selectedHudBtnId == "cab") sliderScale else null,
                    isSelectedForEdit = isEditingHud && selectedHudBtnId == "cab",
                    onSelectForEdit = { selectedHudBtnId = "cab" },
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isEditing = isEditingHud,
                    onSaveOffset = onSaveHudOffset,
                    onClick = { sim.toggleCar() }
                )
            }

            // Auto-Run
            HudActionButton(
                id = "ab",
                label = "RUN",
                size = 48.dp,
                defaultRight = 12.dp,
                defaultTop = 124.dp,
                bgColor = if (hud.autoRun) Color(0xCC2A5C2A) else Color(0x880B100E),
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["ab"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "ab") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "ab",
                onSelectForEdit = { selectedHudBtnId = "ab" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleAutoRun() }
            )

            // Pause / Settings
            HudActionButton(
                id = "gb",
                label = "SET",
                size = 48.dp,
                defaultRight = 12.dp,
                defaultTop = 180.dp,
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["gb"],
                scaleOverride = if (isEditingHud && selectedHudBtnId == "gb") sliderScale else null,
                isSelectedForEdit = isEditingHud && selectedHudBtnId == "gb",
                onSelectForEdit = { selectedHudBtnId = "gb" },
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = onPause
            )
        }
    }

    // In-Match Field Vending Machine Shop Dialog
    if (showVendingShop && !isPaused && !hud.matchEnded) {
        AlertDialog(
            onDismissRequest = { showVendingShop = false },
            containerColor = TacticalSurfaceVariant,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🛒 ${hud.nearVendingLabel.ifBlank { "ماكينة المعدات" }}",
                        color = Color(0xFF5CE1FF),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Text("💰 ${hud.matchCoins}", color = AmberGold, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (!vendingFeedback.isNullOrBlank()) {
                        Surface(
                            color = Color(0x4400E5FF),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = vendingFeedback ?: "",
                                color = AmberGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    VendingShopRow("📦 ذخيرة كاملة (+90 طلق)", "25 💰", hud.matchCoins >= 25) {
                        vendingFeedback = sim.buyFromVendingMachine("ammo")
                    }
                    VendingShopRow("🩹 حقائب إسعاف (+2)", "35 💰", hud.matchCoins >= 35) {
                        vendingFeedback = sim.buyFromVendingMachine("medkit")
                    }
                    VendingShopRow("🥤 مشروبات طاقة +2 + مسكن", "30 💰", hud.matchCoins >= 30) {
                        vendingFeedback = sim.buyFromVendingMachine("booster")
                    }
                    VendingShopRow("🛡️ طقم خوذة ودرع وشنطة Lv.3", "55 💰", hud.matchCoins >= 55) {
                        vendingFeedback = sim.buyFromVendingMachine("armor")
                    }
                    VendingShopRow("🔧 كامل الملحقات + سكوب 4x", "60 💰", hud.matchCoins >= 60) {
                        vendingFeedback = sim.buyFromVendingMachine("attach")
                    }
                    VendingShopRow("🔫 بندقية M416 + 120 طلق", "80 💰", hud.matchCoins >= 80) {
                        vendingFeedback = sim.buyFromVendingMachine("ar")
                    }
                    VendingShopRow("🎯 قناصة AWM + 8x + 40 طلق", "120 💰", hud.matchCoins >= 120) {
                        vendingFeedback = sim.buyFromVendingMachine("sniper")
                    }
                    VendingShopRow("💣 قنبلة يدوية + قنبلة دخان", "30 💰", hud.matchCoins >= 30) {
                        vendingFeedback = sim.buyFromVendingMachine("grenade")
                    }
                    VendingShopRow("🚀 ضربة جوية مستهدفة (موقعك/العلامة)", "120 💰", hud.matchCoins >= 120) {
                        vendingFeedback = sim.buyFromVendingMachine("airstrike")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showVendingShop = false },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier.testTag("close_vending_shop_button")
                ) {
                    Text("إغلاق والعودة للقتال", fontWeight = FontWeight.ExtraBold)
                }
            }
        )
    }

    // Interactive Tactical Island Map (Tap to Pin + Airstrike)
    if (showTacticalMap && !isPaused && !hud.matchEnded) {
        val snap = hud.minimap
        if (snap != null) {
            val groundColor = remember(snap.mapIndex) {
                val mapCfg = GameCatalog.MAPS[snap.mapIndex.coerceIn(0, 2)]
                Color(GameCatalog.parseColorInt(mapCfg.groundHex))
            }
            val labelPaint = remember {
                android.graphics.Paint().apply {
                    color = android.graphics.Color.argb(235, 255, 255, 255)
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = 24f
                    isFakeBoldText = true
                    isAntiAlias = true
                }
            }
            val pinPath = remember { Path() }
            val conePath = remember { Path() }
            AlertDialog(
                onDismissRequest = { showTacticalMap = false },
                containerColor = TacticalSurfaceVariant,
                title = {
                    Text(
                        text = "🗺️ الخريطة التكتيكية — اضغط لوضع علامة",
                        color = AmberGold,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(240.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(2.dp, AmberGold, RoundedCornerShape(10.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures { pos ->
                                        val mx = (pos.x / size.width.toFloat()) * GameCatalog.MAP_SIZE
                                        val mz = (pos.y / size.height.toFloat()) * GameCatalog.MAP_SIZE
                                        sim.setMapPin(mx, mz)
                                        mapFeedback = "📍 تم تحديد العلامة على الخريطة"
                                    }
                                }
                                .testTag("tactical_map_canvas")
                        ) {
                            val w = size.width
                            val k = w / GameCatalog.MAP_SIZE
                            drawRect(color = groundColor)
                            drawRect(color = Color(0x33000000))
                            for (g in 1..3) {
                                val linePos = w * (g / 4f)
                                drawLine(Color.White.copy(alpha = 0.16f), Offset(linePos, 0f), Offset(linePos, w), 1.2f)
                                drawLine(Color.White.copy(alpha = 0.16f), Offset(0f, linePos), Offset(w, linePos), 1.2f)
                            }
                            for (p in GameCatalog.MAP_PLACES) {
                                val px = p.x * k
                                val pz = p.z * k
                                drawRect(Color.White.copy(alpha = 0.9f), Offset(px - 3f, pz - 3f), Size(6f, 6f))
                                drawContext.canvas.nativeCanvas.drawText(p.name, px, pz - 7f, labelPaint)
                            }
                            for (c in snap.cars) {
                                val vCol = when (c.vehicleType) {
                                    1 -> Color(0xFFFF8A2B)
                                    2 -> Color(0xFFA6FF4D)
                                    3 -> Color(0xFF47C5FB)
                                    else -> Color(0xFFFFD84D)
                                }
                                drawRect(vCol, Offset(c.x * k - 3.2f, c.z * k - 3.2f), Size(6.4f, 6.4f))
                            }
                            for (vm in snap.vendingMachines) {
                                val vx = vm.x * k; val vz = vm.z * k
                                drawRect(Color(0xFF00E5FF), Offset(vx - 4.5f, vz - 4.5f), Size(9f, 9f))
                            }
                            for (dc in snap.deathCrates) {
                                drawRect(Color(0xFF44EE77), Offset(dc.x * k - 3f, dc.z * k - 3f), Size(6f, 6f))
                            }
                            if (snap.supplyDropX != null && snap.supplyDropZ != null) {
                                val dx = snap.supplyDropX * k; val dz = snap.supplyDropZ * k
                                drawRect(Color(0xFFFF2222), Offset(dx - 6f, dz - 6f), Size(12f, 12f))
                                drawRect(Color(0xFF1F7AFF), Offset(dx - 6f, dz - 6f), Size(12f, 4.5f))
                            }
                            if (snap.redZoneX != null && snap.redZoneZ != null && snap.redZoneR > 1f) {
                                val rx = snap.redZoneX * k; val rz = snap.redZoneZ * k; val rr = snap.redZoneR * k
                                drawCircle(Color(0x40FF2626), rr, Offset(rx, rz))
                                drawCircle(Color(0xEEFF4040), rr, Offset(rx, rz), style = Stroke(2.4f))
                            }
                            drawCircle(Color(0xFF1898FF), snap.zoneR * k, Offset(snap.zoneX * k, snap.zoneZ * k), style = Stroke(2.8f))
                            drawCircle(Color.White.copy(alpha = 0.9f), snap.targetZoneR * k, Offset(snap.targetZoneX * k, snap.targetZoneZ * k), style = Stroke(1.8f))
                            for (ally in snap.allies) {
                                drawCircle(Color(0xFF00E5FF), 4.5f, Offset(ally.x * k, ally.z * k))
                            }
                            if (snap.pinX != null && snap.pinZ != null) {
                                val mx = snap.pinX * k; val mz = snap.pinZ * k
                                val r = 9f
                                pinPath.rewind()
                                pinPath.moveTo(mx, mz - r)
                                pinPath.lineTo(mx + r, mz)
                                pinPath.lineTo(mx, mz + r)
                                pinPath.lineTo(mx - r, mz)
                                pinPath.close()
                                drawPath(pinPath, Color(0xFFFFD15C))
                                drawCircle(Color.White, r + 3f, Offset(mx, mz), style = Stroke(1.6f))
                            }
                            val px = snap.playerX * k; val pz = snap.playerZ * k
                            val fx = sin(snap.playerYaw); val fz = cos(snap.playerYaw)
                            val rx = cos(snap.playerYaw); val rz = -sin(snap.playerYaw)
                            conePath.rewind()
                            conePath.moveTo(px, pz)
                            conePath.lineTo(px + fx * 22f + rx * 8f, pz + fz * 22f + rz * 8f)
                            conePath.lineTo(px + fx * 22f - rx * 8f, pz + fz * 22f - rz * 8f)
                            conePath.close()
                            drawPath(conePath, Color(0x66FFFFFF))
                            drawCircle(Color.Black, 6.5f, Offset(px, pz))
                            drawCircle(Color(0xFFFFC107), 4.8f, Offset(px, pz))
                        }

                        mapFeedback?.let { msg ->
                            Text(
                                text = msg,
                                color = if (msg.startsWith("🚀") || msg.startsWith("📍")) Color(0xFF8CFF99) else Color(0xFFFFB048),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    sim.clearMapPin()
                                    mapFeedback = "تم مسح العلامة"
                                },
                                enabled = snap.pinX != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("clear_map_pin_button")
                            ) {
                                Text("📍 مسح", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val tx = snap.pinX ?: snap.playerX
                                    val tz = snap.pinZ ?: snap.playerZ
                                    mapFeedback = sim.callAirstrikeAt(tx, tz)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hud.matchCoins >= 120) Color(0xFFFF4D2E) else Color(0xFF454B4A),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1.45f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("map_airstrike_button")
                            ) {
                                Text("🚀 قصف جوي 120💰", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { showTacticalMap = false },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("close_tactical_map_button")
                    ) {
                        Text("إغلاق", fontWeight = FontWeight.ExtraBold)
                    }
                }
            )
        }
    }

    // Training Mode Weapon Switcher Dialog
    if (showTrainingWeapons && hud.mode == "training" && !isPaused && !hud.matchEnded) {
        AlertDialog(
            onDismissRequest = { showTrainingWeapons = false },
            containerColor = TacticalSurfaceVariant,
            title = {
                Text("🎪 اختيار سلاح التدريب (ذخيرة لا نهائية)", color = AmberGold, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            },
            text = {
                @OptIn(ExperimentalLayoutApi::class)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🚀 أسلحة خاصة وثقيلة", color = Color(0xFF5CE1FF), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(49, 50, 51, 52).forEach { id ->
                            val w = GameCatalog.WEAPONS[id]
                            OutlinedButton(
                                onClick = {
                                    sim.setTrainingWeapon(w.id)
                                    showTrainingWeapons = false
                                },
                                modifier = Modifier.testTag("training_weapon_$id")
                            ) {
                                Text(w.name, color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    GameCatalog.WEAPON_CATEGORIES.forEach { cat ->
                        Text(cat.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            cat.weaponIds.forEach { id ->
                                val w = GameCatalog.WEAPONS[id]
                                OutlinedButton(
                                    onClick = {
                                        sim.setTrainingWeapon(w.id)
                                        showTrainingWeapons = false
                                    },
                                    modifier = Modifier.testTag("training_weapon_$id")
                                ) {
                                    Text(w.name, color = Color.White, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showTrainingWeapons = false },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier.testTag("close_training_weapons_button")
                ) {
                    Text("إغلاق", fontWeight = FontWeight.ExtraBold)
                }
            }
        )
    }

    // Pause Dialog
    if (isPaused && !hud.matchEnded) {
        AlertDialog(
            onDismissRequest = onResume,
            containerColor = TacticalSurfaceVariant,
            title = { Text("⏸️ إيقاف مؤقت", color = AmberGold, fontWeight = FontWeight.ExtraBold) },
            text = { Text("هل تريد استكمال المعركة أم العودة للوبي؟", color = Color.White) },
            confirmButton = {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier.testTag("resume_match_button")
                ) {
                    Text("▶ كمّل اللعب", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onExitToLobby,
                    modifier = Modifier.testTag("exit_to_lobby_button")
                ) {
                    Text("الرجوع للوبي", color = Color.White)
                }
            }
        )
    }

    // Rich Post-Match Report Dialog
    if (hud.matchEnded) {
        val mins = hud.matchDurationSec / 60
        val secs = hud.matchDurationSec % 60
        val durStr = "%d:%02d".format(mins, secs)
        AlertDialog(
            onDismissRequest = {},
            containerColor = TacticalSurfaceVariant,
            title = {
                Text(
                    text = if (hud.matchWon) "🏆 Winner Winner Chicken Dinner!" else "💀 انتهت المعركة!",
                    color = if (hud.matchWon) AmberGold else TacticalCrimson,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("المركز #${hud.finalRank} • القتلى: ${hud.finalKills} • السلاح: ${hud.finalWeaponUsed}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Surface(
                        color = Color(0x28FFFFFF),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("🎯 إصابات الرأس: ${hud.matchHeadshots} • 💥 الضرر: ${hud.matchDamage}", color = Color.White, fontSize = 11.sp)
                            Text("🏹 دقة التصويب: ${hud.matchAccuracyPct}% • 📏 أبعد قتلة: ${hud.matchLongestKillM}م", color = Color(0xFF9BFF9B), fontSize = 11.sp)
                            Text("🔥 أطول سلسلة: ${hud.matchMaxStreak} • 🎁 دروبات: ${hud.matchDropsLooted} • ⏱️ $durStr", color = Color(0xFF5CE1FF), fontSize = 11.sp)
                            if (hud.matchZombieKills > 0 || hud.matchSniperKills > 0) {
                                Text("🧟 زومبي: ${hud.matchZombieKills} • 🎯 قناصات: ${hud.matchSniperKills}", color = AmberGold, fontSize = 11.sp)
                            }
                            if (hud.bestMomentText.isNotBlank()) {
                                Text("✨ أبرز لحظة: ${hud.bestMomentText}", color = AmberGold, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        }
                    }
                    Text("🪙 المكافأة: +$coinsAwarded عملة • ⭐ +$xpAwarded XP", color = AmberGold, fontWeight = FontWeight.Bold)
                    if (levelUpTo != null) {
                        Text(
                            text = "🎉 ارتفع مستواك إلى Lv.$levelUpTo! (+$zzcAwarded ⚡ ZC هدية)",
                            color = Color(0xFF5CE1FF),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onExitToLobby,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier.testTag("match_result_lobby_button")
                ) {
                    Text("الرجوع للوبي", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun VendingShopRow(
    title: String,
    priceLabel: String,
    affordable: Boolean,
    onBuy: () -> Unit
) {
    Surface(
        color = Color(0x33FFFFFF),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (affordable) Color(0xFF47C5FB).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.2f),
                RoundedCornerShape(10.dp)
            )
            .clickable { onBuy() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Surface(
                color = if (affordable) AmberGold else Color(0x44FFFFFF),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = priceLabel,
                    color = if (affordable) Color.Black else Color.White.copy(alpha = 0.65f),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun HudCounterBadge(label: String, value: String, accent: Color) {
    Surface(
        color = Color(0xBB0D1310),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(value, color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CompassBar(
    yawDeg: Float,
    radarBlips: List<RadarBlip> = emptyList(),
    modifier: Modifier = Modifier
) {
    val normDeg = ((yawDeg % 360f) + 360f) % 360f
    val cardinal = when {
        normDeg < 22.5f || normDeg >= 337.5f -> "N"
        normDeg < 67.5f -> "NE"
        normDeg < 112.5f -> "E"
        normDeg < 157.5f -> "SE"
        normDeg < 202.5f -> "S"
        normDeg < 247.5f -> "SW"
        normDeg < 292.5f -> "W"
        else -> "NW"
    }
    val leftDeg = (((normDeg - 45f) % 360f) + 360f) % 360f
    val rightDeg = (normDeg + 45f) % 360f

    Surface(
        color = Color(0x960B100C),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .width(236.dp)
            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${leftDeg.roundToInt()}°", color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp)
                Text(
                    text = "▼ $cardinal ${normDeg.roundToInt()}°",
                    color = AmberGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("${rightDeg.roundToInt()}°", color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp)
            }
            if (radarBlips.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    for (blip in radarBlips) {
                        val normX = (blip.relDeg / 85f).coerceIn(-1f, 1f)
                        val bx = cx + normX * (size.width * 0.48f)
                        val color = when (blip.kind) {
                            1 -> Color(0xFFFFA726) // vehicle
                            2 -> Color(0xFF5CE1FF) // airdrop
                            3 -> AmberGold // tactical pin
                            4 -> Color(0xFFFF1744) // redzone
                            else -> Color(0xFFFF4D4D) // gunshot/footstep
                        }
                        val rad = (2.8f + blip.strength.coerceIn(0.2f, 1f) * 2.5f)
                        drawCircle(color = color.copy(alpha = 0.9f), radius = rad, center = Offset(bx, cy))
                    }
                }
            }
        }
    }
}

@Composable
private fun PubgCrosshairOverlay(targetLocked: Boolean, bloom: Float, colorIdx: Int = 0) {
    val baseColor = when (colorIdx) {
        1 -> Color(0xFF39FF88)
        2 -> Color(0xFF00E5FF)
        3 -> Color(0xFFFFD84D)
        else -> Color.White.copy(alpha = 0.92f)
    }
    val color = if (targetLocked) Color(0xFFFF3838) else baseColor
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val gap = 9f + bloom.coerceIn(0f, 1.5f) * 26f
        val len = 14f
        drawCircle(color = color, radius = 2.6f, center = Offset(cx, cy))
        drawLine(color, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(color, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(color, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 2.6f, cap = StrokeCap.Round)
    }
}

@Composable
private fun PubgGearChip(emoji: String, level: Int) {
    val borderCol = when (level) {
        3 -> AmberGold
        2 -> Color(0xFF5CE1FF)
        1 -> Color.White.copy(alpha = 0.6f)
        else -> Color.White.copy(alpha = 0.2f)
    }
    Surface(
        color = if (level > 0) Color(0xCC162018) else Color(0x88101210),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.border(1.dp, borderCol, RoundedCornerShape(6.dp))
    ) {
        Text(
            text = if (level > 0) "$emoji Lv.$level" else "$emoji 0",
            color = if (level > 0) Color.White else Color.White.copy(alpha = 0.45f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PubgAttachPill(label: String) {
    Surface(
        color = Color(0xCC1E3520),
        shape = RoundedCornerShape(5.dp),
        modifier = Modifier.border(0.8.dp, Color(0xFF6DFF6D), RoundedCornerShape(5.dp))
    ) {
        Text(
            text = label,
            color = Color(0xFF9BFF9B),
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

private fun hudButtonDisplayName(id: String): String = when (id) {
    "fb" -> "إطلاق النار (يمين)"
    "fl" -> "إطلاق النار (يسار)"
    "sc" -> "المنظار (ADS)"
    "jb" -> "القفز / المظلة"
    "cb" -> "الانحناء"
    "pn" -> "الانبطاح"
    "rl" -> "إعادة التعمير"
    "pl" -> "ميل يسار"
    "pr" -> "ميل يمين"
    "sw" -> "تبديل السلاح"
    "gr" -> "القنابل والأدوات"
    "vb" -> "منظور FPP/TPP"
    "cab" -> "المركبة"
    "ab" -> "الجري التلقائي"
    "gb" -> "الإعدادات"
    "sl" -> "التزحلق التكتيكي"
    "op" -> "المهارة الخاصة"
    else -> id
}

@Composable
private fun KillEliminationBanner(
    title: String,
    subtitle: String,
    streak: Int,
    isHeadshot: Boolean,
    alpha: Float
) {
    val accent = when {
        streak >= 3 -> Color(0xFFFF6E40)
        streak == 2 || isHeadshot -> AmberGold
        else -> Color(0xFFFF4D4D)
    }
    Box(
        modifier = Modifier
            .alpha(alpha.coerceIn(0f, 1f))
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xDD121614),
                        if (streak >= 2 || isHeadshot) Color(0xDD382208) else Color(0xDD2E0E12),
                        Color(0xDD121614)
                    )
                )
            )
            .border(1.4.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 7.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                if (streak >= 2) {
                    Surface(
                        color = accent,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "x$streak",
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PubgScopeOverlay(scopeMode: String, targetLocked: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val dotColor = if (targetLocked) Color(0xFFFF2222) else Color(0xFFFF4D4D)
        when (scopeMode) {
            "8x", "s" -> {
                val radius = size.minDimension * 0.42f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1238A8FF), Color(0x06102838), Color(0x38000000)),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.92f),
                    radius = size.maxDimension,
                    center = Offset(cx, cy),
                    style = Stroke(width = (size.maxDimension - radius) * 2f)
                )
                drawCircle(color = Color(0xFF202428), radius = radius + 4f, center = Offset(cx, cy), style = Stroke(width = 10f))
                drawCircle(color = Color.Black, radius = radius, center = Offset(cx, cy), style = Stroke(width = 5f))
                drawLine(Color.Black, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 2.0f)
                drawLine(Color.Black, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2.0f)
                drawLine(Color.Black, Offset(cx - radius, cy), Offset(cx - radius * 0.42f, cy), strokeWidth = 5.5f)
                drawLine(Color.Black, Offset(cx + radius * 0.42f, cy), Offset(cx + radius, cy), strokeWidth = 5.5f)
                drawLine(Color.Black, Offset(cx, cy + radius * 0.42f), Offset(cx, cy + radius), strokeWidth = 5.5f)
                for (t in 1..4) {
                    val d = t * 28f
                    drawLine(Color.Black, Offset(cx - 6f, cy + d), Offset(cx + 6f, cy + d), strokeWidth = 2f)
                    drawLine(Color.Black, Offset(cx + d, cy - 4f), Offset(cx + d, cy + 4f), strokeWidth = 1.6f)
                    drawLine(Color.Black, Offset(cx - d, cy - 4f), Offset(cx - d, cy + 4f), strokeWidth = 1.6f)
                }
                drawCircle(color = dotColor.copy(alpha = 0.35f), radius = 10f, center = Offset(cx, cy))
                drawCircle(color = dotColor, radius = 4f, center = Offset(cx, cy))
            }
            "4x" -> {
                val radius = size.minDimension * 0.36f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x105CE1FF), Color(0x28000000)),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.82f),
                    radius = size.maxDimension,
                    center = Offset(cx, cy),
                    style = Stroke(width = (size.maxDimension - radius) * 2f)
                )
                drawCircle(color = Color(0xFF1A201E), radius = radius, center = Offset(cx, cy), style = Stroke(width = 8f))
                val chev = Path().apply {
                    moveTo(cx - 14f, cy + 12f)
                    lineTo(cx, cy)
                    lineTo(cx + 14f, cy + 12f)
                }
                drawPath(chev, color = dotColor, style = Stroke(width = 3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(Color.Black.copy(alpha = 0.88f), Offset(cx, cy + 14f), Offset(cx, cy + radius), strokeWidth = 2.6f)
                for (t in 1..3) {
                    val yTick = cy + 28f * t
                    val wTick = 12f - t * 2f
                    drawLine(Color.Black.copy(alpha = 0.88f), Offset(cx - wTick, yTick), Offset(cx + wTick, yTick), strokeWidth = 2f)
                }
                drawLine(Color.Black.copy(alpha = 0.88f), Offset(cx - radius, cy), Offset(cx - 26f, cy), strokeWidth = 2.2f)
                drawLine(Color.Black.copy(alpha = 0.88f), Offset(cx + 26f, cy), Offset(cx + radius, cy), strokeWidth = 2.2f)
            }
            "2x" -> {
                val radius = size.minDimension * 0.29f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1244FF88), Color(0x22000000)),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.64f),
                    radius = size.maxDimension,
                    center = Offset(cx, cy),
                    style = Stroke(width = (size.maxDimension - radius) * 2f)
                )
                drawCircle(color = Color(0xFF1E2620), radius = radius, center = Offset(cx, cy), style = Stroke(width = 7f))
                val ringCol = if (targetLocked) Color(0xFFFF4444) else Color(0xFF55FF77)
                drawCircle(color = ringCol.copy(alpha = 0.85f), radius = 24f, center = Offset(cx, cy), style = Stroke(width = 2.4f))
                drawCircle(color = ringCol.copy(alpha = 0.25f), radius = 9f, center = Offset(cx, cy))
                drawCircle(color = ringCol, radius = 4f, center = Offset(cx, cy))
            }
            else -> {
                // Red Dot / Holographic / Iron sight
                drawCircle(color = Color(0x99121614), radius = 60f, center = Offset(cx, cy), style = Stroke(width = 6f))
                drawCircle(color = dotColor.copy(alpha = 0.58f), radius = 16f, center = Offset(cx, cy), style = Stroke(width = 2f))
                drawCircle(color = dotColor.copy(alpha = 0.28f), radius = 8f, center = Offset(cx, cy))
                drawCircle(color = dotColor, radius = 4.2f, center = Offset(cx, cy))
            }
        }
    }
}

@Composable
private fun DirectionalDamageArc(relDeg: Float, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val radius = 120.dp.toPx()
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val sweep = 42f
        val centerAngle = -90f - relDeg
        val topLeft = Offset(cx - radius, cy - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        drawArc(
            color = Color(0xFFFF2424).copy(alpha = (a * 0.85f).coerceIn(0f, 0.9f)),
            startAngle = centerAngle - sweep * 0.5f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFFFFB4B4).copy(alpha = (a * 0.55f).coerceIn(0f, 0.65f)),
            startAngle = centerAngle - sweep * 0.28f,
            sweepAngle = sweep * 0.56f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun HitmarkerOverlay(isHeadshot: Boolean, damage: Int) {
    val color = if (isHeadshot) AmberGold else Color.White
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val i = if (isHeadshot) 12f else 10f
            val o = if (isHeadshot) 30f else 24f
            val w = if (isHeadshot) 4.5f else 3.5f
            drawLine(color, Offset(cx - o, cy - o), Offset(cx - i, cy - i), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(color, Offset(cx + i, cy - i), Offset(cx + o, cy - o), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(color, Offset(cx - o, cy + o), Offset(cx - i, cy + i), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(color, Offset(cx + i, cy + i), Offset(cx + o, cy + o), strokeWidth = w, cap = StrokeCap.Round)
        }
        if (damage > 0 || isHeadshot) {
            Text(
                text = if (isHeadshot && damage > 0) "🎯 -$damage HEADSHOT"
                else if (isHeadshot) "🎯 HEADSHOT"
                else "-$damage",
                color = if (isHeadshot) AmberGold else Color.White.copy(alpha = 0.92f),
                fontSize = if (isHeadshot) 12.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 62.dp)
            )
        }
    }
}

private class PointerTrack(
    val isMove: Boolean,
    val startX: Float,
    val startY: Float,
    var lastX: Float,
    var lastY: Float
)

@Composable
private fun HudActionButton(
    id: String,
    label: String,
    size: Dp,
    defaultRight: Dp,
    defaultBottom: Dp? = null,
    defaultTop: Dp? = null,
    defaultLeft: Dp? = null,
    bgColor: Color = Color(0x880B100E),
    borderWidth: Dp = 2.dp,
    hudStyle: Int = 0,
    savedOffset: HudOffset?,
    scaleOverride: Float? = null,
    isSelectedForEdit: Boolean = false,
    onSelectForEdit: (() -> Unit)? = null,
    widthPx: Float,
    heightPx: Float,
    isEditing: Boolean,
    onSaveOffset: (String, Float, Float, Float) -> Unit,
    onPressDown: (() -> Unit)? = null,
    onPressUp: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val scaleFactor = (scaleOverride ?: savedOffset?.scale ?: 1f).coerceIn(0.65f, 1.65f)
    val effectiveSize = size * scaleFactor
    val sizePx = with(density) { effectiveSize.toPx() }
    val defX = if (defaultLeft != null) {
        with(density) { defaultLeft.toPx() }
    } else {
        widthPx - with(density) { defaultRight.toPx() } - sizePx
    }
    val defY = if (defaultTop != null) {
        with(density) { defaultTop.toPx() }
    } else {
        heightPx - with(density) { (defaultBottom ?: 30.dp).toPx() } - sizePx
    }

    var posX by remember(savedOffset, widthPx, sizePx) {
        mutableStateOf((savedOffset?.let { it.x * widthPx } ?: defX).coerceIn(0f, (widthPx - sizePx).coerceAtLeast(1f)))
    }
    var posY by remember(savedOffset, heightPx, sizePx) {
        mutableStateOf((savedOffset?.let { it.y * heightPx } ?: defY).coerceIn(0f, (heightPx - sizePx).coerceAtLeast(1f)))
    }

    val isFire = id == "fl" || id == "fb"
    val buttonShape = remember(hudStyle) {
        when (hudStyle) {
            1 -> CutCornerShape(12.dp) // Tactical octagonal CODM bevel
            2 -> RoundedCornerShape(10.dp) // Clean PUBG pro glass
            else -> CircleShape // Neon Circle Pro
        }
    }
    val borderColor = if (isSelectedForEdit) {
        Color(0xFF00E5FF)
    } else when (hudStyle) {
        1 -> if (isFire) Color(0xFFFF6E40) else AmberGold.copy(alpha = 0.8f)
        2 -> Color.White.copy(alpha = if (isFire) 0.72f else 0.42f)
        else -> if (isFire) Color(0xFFFF5252) else Color(0xFF5CE1FF).copy(alpha = 0.78f)
    }
    val fillBrush = remember(hudStyle, bgColor, isFire) {
        when (hudStyle) {
            1 -> Brush.verticalGradient(
                listOf(
                    bgColor.copy(alpha = (bgColor.alpha + 0.14f).coerceAtMost(0.92f)),
                    Color(0xCC0D1214)
                )
            )
            2 -> Brush.radialGradient(
                listOf(bgColor.copy(alpha = 0.42f), Color(0x44000000))
            )
            else -> Brush.radialGradient(
                listOf(
                    if (isFire) Color(0xCCFF3B3B) else bgColor,
                    Color(0xAA070B0E)
                )
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
            .size(effectiveSize)
            .clip(buttonShape)
            .background(fillBrush)
            .border(if (isSelectedForEdit) 3.dp else borderWidth, borderColor, buttonShape)
            .then(
                if (isEditing) {
                    Modifier
                        .pointerInput(id) {
                            detectTapGestures { onSelectForEdit?.invoke() }
                        }
                        .pointerInput(id, widthPx, heightPx, scaleFactor) {
                            detectDragGestures(
                                onDragStart = { onSelectForEdit?.invoke() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    posX = (posX + dragAmount.x).coerceIn(0f, (widthPx - sizePx).coerceAtLeast(1f))
                                    posY = (posY + dragAmount.y).coerceIn(0f, (heightPx - sizePx).coerceAtLeast(1f))
                                },
                                onDragEnd = {
                                    onSaveOffset(
                                        id,
                                        posX / widthPx.coerceAtLeast(1f),
                                        posY / heightPx.coerceAtLeast(1f),
                                        scaleFactor
                                    )
                                }
                            )
                        }
                } else if (onPressDown != null && onPressUp != null) {
                    Modifier.pointerInput(id) {
                        awaitEachGesture {
                            awaitFirstDown()
                            onPressDown()
                            do {
                                val ev = awaitPointerEvent()
                            } while (ev.changes.any { it.pressed })
                            onPressUp()
                        }
                    }
                } else {
                    Modifier.clickable { onClick() }
                }
            )
            .testTag("hud_btn_$id")
    ) {
        HudButtonGlyph(id = id, label = label, size = effectiveSize, isFire = isFire)
    }
}

@Composable
private fun HudButtonGlyph(id: String, label: String, size: Dp, isFire: Boolean) {
    val iconSize = if (size > 60.dp) size * 0.50f else size * 0.52f
    val tint = if (isFire) Color.White else Color(0xFFF3F7FA)

    when (id) {
        "rl" -> Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = tint, modifier = Modifier.size(iconSize))
        "sw" -> Icon(Icons.Rounded.Sync, contentDescription = "Swap Weapon", tint = tint, modifier = Modifier.size(iconSize))
        "vb" -> Icon(Icons.Rounded.Visibility, contentDescription = "Toggle FPP/TPP", tint = tint, modifier = Modifier.size(iconSize))
        "cab" -> Icon(Icons.Rounded.DirectionsCar, contentDescription = "Vehicle", tint = tint, modifier = Modifier.size(iconSize))
        "gb" -> Icon(Icons.Rounded.Settings, contentDescription = "Pause", tint = tint, modifier = Modifier.size(iconSize))
        "gr" -> {
            val cooldownNum = label.toIntOrNull()
            when {
                cooldownNum != null -> {
                    Text(text = "$cooldownNum", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = AmberGold)
                }
                label == "MOLO" -> Text("🔥", fontSize = 20.sp)
                label == "FLASH" -> Text("⚡", fontSize = 20.sp)
                label == "SMOKE" -> {
                    Canvas(modifier = Modifier.size(iconSize)) {
                        val w = this.size.width
                        val h = this.size.height
                        drawRoundRect(
                            color = Color(0xFF90CAF9),
                            topLeft = Offset(w * 0.28f, h * 0.28f),
                            size = Size(w * 0.44f, h * 0.58f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                            style = Stroke(2.6f)
                        )
                        drawRect(color = Color(0xFF90CAF9), topLeft = Offset(w * 0.36f, h * 0.16f), size = Size(w * 0.28f, h * 0.12f))
                        drawCircle(color = Color(0xAAFFFFFF), radius = w * 0.14f, center = Offset(w * 0.68f, h * 0.20f))
                    }
                }
                else -> {
                    Canvas(modifier = Modifier.size(iconSize)) {
                        val w = this.size.width
                        val h = this.size.height
                        drawOval(color = tint, topLeft = Offset(w * 0.25f, h * 0.30f), size = Size(w * 0.50f, h * 0.56f), style = Stroke(2.6f))
                        drawRect(color = tint, topLeft = Offset(w * 0.40f, h * 0.16f), size = Size(w * 0.20f, h * 0.14f))
                        drawLine(AmberGold, Offset(w * 0.60f, h * 0.18f), Offset(w * 0.78f, h * 0.32f), strokeWidth = 2.6f, cap = StrokeCap.Round)
                        drawLine(tint, Offset(w * 0.26f, h * 0.58f), Offset(w * 0.74f, h * 0.58f), strokeWidth = 2f)
                    }
                }
            }
        }
        "op" -> {
            when {
                label.startsWith("ACT:") -> {
                    Text(label.removePrefix("ACT:") + "s", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF8CFF99))
                }
                label.toIntOrNull() != null -> {
                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White.copy(alpha = 0.7f))
                }
                label == "SHIELD" -> Text("🛡️", fontSize = 20.sp)
                else -> Text("📡", fontSize = 20.sp)
            }
        }
        else -> {
            Canvas(modifier = Modifier.size(iconSize)) {
                val w = this.size.width
                val h = this.size.height
                val cx = w * 0.5f
                val cy = h * 0.5f
                when (id) {
                    "fl", "fb" -> {
                        drawCircle(color = tint, radius = w * 0.16f, center = Offset(cx, cy), style = Stroke(3.0f))
                        drawCircle(color = AmberGold, radius = w * 0.06f, center = Offset(cx, cy))
                        val lines = listOf(
                            Offset(cx, h * 0.08f) to Offset(cx, h * 0.28f),
                            Offset(cx, h * 0.72f) to Offset(cx, h * 0.92f),
                            Offset(w * 0.08f, cy) to Offset(w * 0.28f, cy),
                            Offset(w * 0.72f, cy) to Offset(w * 0.92f, cy)
                        )
                        lines.forEach { (a, b) -> drawLine(tint, a, b, strokeWidth = 3.2f, cap = StrokeCap.Round) }
                    }
                    "sc" -> {
                        drawCircle(color = tint, radius = w * 0.34f, center = Offset(cx, cy), style = Stroke(2.6f))
                        drawLine(tint, Offset(cx, h * 0.05f), Offset(cx, h * 0.95f), strokeWidth = 2f, cap = StrokeCap.Round)
                        drawLine(tint, Offset(w * 0.05f, cy), Offset(w * 0.95f, cy), strokeWidth = 2f, cap = StrokeCap.Round)
                        drawCircle(color = Color(0xFFFF4D4D), radius = w * 0.08f, center = Offset(cx, cy))
                    }
                    "jb" -> {
                        if (label == "CHUTE") {
                            drawArc(tint, 180f, 180f, false, topLeft = Offset(w * 0.14f, h * 0.14f), size = Size(w * 0.72f, h * 0.45f), style = Stroke(2.8f))
                            drawLine(tint, Offset(w * 0.16f, h * 0.36f), Offset(cx, h * 0.78f), strokeWidth = 2f)
                            drawLine(tint, Offset(w * 0.84f, h * 0.36f), Offset(cx, h * 0.78f), strokeWidth = 2f)
                            drawCircle(tint, radius = w * 0.08f, center = Offset(cx, h * 0.82f))
                        } else {
                            val p = Path().apply {
                                moveTo(w * 0.20f, h * 0.56f)
                                lineTo(cx, h * 0.22f)
                                lineTo(w * 0.80f, h * 0.56f)
                            }
                            drawPath(p, color = tint, style = Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawLine(tint, Offset(cx, h * 0.26f), Offset(cx, h * 0.84f), strokeWidth = 3.2f, cap = StrokeCap.Round)
                        }
                    }
                    "cb" -> {
                        drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.52f, h * 0.24f))
                        val p = Path().apply {
                            moveTo(w * 0.48f, h * 0.36f)
                            lineTo(w * 0.40f, h * 0.62f)
                            lineTo(w * 0.70f, h * 0.64f)
                            lineTo(w * 0.72f, h * 0.86f)
                            moveTo(w * 0.40f, h * 0.62f)
                            lineTo(w * 0.24f, h * 0.86f)
                        }
                        drawPath(p, color = tint, style = Stroke(3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    "sl" -> {
                        // Tactical parkour slide arrow + dash silhouette
                        val p = Path().apply {
                            moveTo(w * 0.16f, h * 0.28f)
                            lineTo(w * 0.62f, h * 0.68f)
                            lineTo(w * 0.86f, h * 0.68f)
                            moveTo(w * 0.72f, h * 0.54f)
                            lineTo(w * 0.86f, h * 0.68f)
                            lineTo(w * 0.72f, h * 0.82f)
                        }
                        drawPath(p, color = Color(0xFF5CE1FF), style = Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    "pn" -> {
                        drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.76f, h * 0.46f))
                        val p = Path().apply {
                            moveTo(w * 0.16f, h * 0.68f)
                            lineTo(w * 0.64f, h * 0.60f)
                            lineTo(w * 0.82f, h * 0.72f)
                        }
                        drawPath(p, color = tint, style = Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    "pl" -> {
                        val p = Path().apply {
                            moveTo(w * 0.72f, h * 0.78f)
                            lineTo(w * 0.62f, h * 0.44f)
                            lineTo(w * 0.26f, h * 0.32f)
                            moveTo(w * 0.42f, h * 0.20f)
                            lineTo(w * 0.24f, h * 0.32f)
                            lineTo(w * 0.38f, h * 0.48f)
                        }
                        drawPath(p, color = tint, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    "pr" -> {
                        val p = Path().apply {
                            moveTo(w * 0.28f, h * 0.78f)
                            lineTo(w * 0.38f, h * 0.44f)
                            lineTo(w * 0.74f, h * 0.32f)
                            moveTo(w * 0.58f, h * 0.20f)
                            lineTo(w * 0.76f, h * 0.32f)
                            lineTo(w * 0.62f, h * 0.48f)
                        }
                        drawPath(p, color = tint, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    "ab" -> {
                        val p = Path().apply {
                            moveTo(w * 0.22f, h * 0.74f)
                            lineTo(cx, h * 0.46f)
                            lineTo(w * 0.78f, h * 0.74f)
                            moveTo(w * 0.22f, h * 0.48f)
                            lineTo(cx, h * 0.20f)
                            lineTo(w * 0.78f, h * 0.48f)
                        }
                        drawPath(p, color = tint, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    else -> {
                        drawCircle(tint, radius = w * 0.25f, center = Offset(cx, cy), style = Stroke(2.5f))
                    }
                }
            }
        }
    }
}

private fun valBaseScale(aiming: Boolean, adsSens: Int, camSens: Int): Float {
    val tier = if (aiming) adsSens else camSens
    val mult = when (tier) {
        0 -> 0.42f
        2 -> 1.05f
        else -> 0.70f
    }
    return if (aiming) mult * 0.65f else mult
}

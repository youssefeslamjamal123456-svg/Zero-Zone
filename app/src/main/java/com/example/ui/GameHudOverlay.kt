package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.audio.SoundEngine
import com.example.data.HudOffset
import com.example.data.PlayerProfile
import com.example.engine3d.BattleSimulation
import com.example.engine3d.HudSnapshot
import com.example.ui.theme.AmberGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalSurfaceVariant
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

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
    onSaveHudOffset: (String, Float, Float) -> Unit,
    onMatchFinished: (kills: Int, rank: Int, won: Boolean, weaponUsed: String) -> Unit
) {
    var hud by remember { mutableStateOf(HudSnapshot()) }
    var joyCenter by remember { mutableStateOf<Offset?>(null) }
    var joyThumb by remember { mutableStateOf<Offset?>(null) }

    val settings = profile.settingsObj()
    val savedOffsets = profile.hudOffsets()

    val soundEngine = remember { SoundEngine() }
    LaunchedEffect(settings.soundEnabled) {
        soundEngine.enabled = settings.soundEnabled
    }
    DisposableEffect(soundEngine) {
        onDispose { soundEngine.release() }
    }

    LaunchedEffect(sim, isEditingHud) {
        while (true) {
            if (!isEditingHud) {
                val snap = sim.snapshotHud()
                hud = snap
                val sfxList = sim.drainSoundEvents()
                for (sfx in sfxList) {
                    soundEngine.play(sfx)
                }
                if (snap.matchEnded) {
                    onMatchFinished(snap.finalKills, snap.finalRank, snap.matchWon, snap.finalWeaponUsed)
                }
            }
            delay(33L)
        }
    }

    BackHandler {
        if (isEditingHud) onFinishEdit()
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
                                                    sim.addLookDelta(dx * 0.0045f, dy * 0.0025f)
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
            val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val heightPx = with(LocalDensity.current) { maxHeight.toPx() }

            // Red damage vignette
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

            // PUBG Scope Overlay / Dynamic Crosshair + Hitmarker
            if (hud.aiming && !hud.inPlane && !hud.freefalling && !hud.inCar) {
                PubgScopeOverlay(
                    isSniperScope = hud.primaryScopeType == "s",
                    targetLocked = hud.targetLocked
                )
            } else if (!hud.inPlane) {
                PubgCrosshairOverlay(targetLocked = hud.targetLocked, bloom = hud.crosshairBloom)
            }

            if (hud.hitmarkerActive) {
                HitmarkerOverlay(isHeadshot = hud.hitmarkerHeadshot)
            }

            // Top-Center PUBG Compass Bar
            if (!isEditingHud) {
                CompassBar(
                    yawDeg = hud.playerYawDeg,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(top = 8.dp)
                )
            }

            // Top-Left Info (ALIVE / KILLS badges), FPS, Minimap & Kill Feed
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HudCounterBadge(label = "ALIVE", value = "${hud.aliveCount}", accent = Color.White)
                    HudCounterBadge(label = "KILLS", value = "${hud.kills}", accent = AmberGold)
                    Surface(
                        color = Color(0xAA0D1410),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.border(
                            1.dp,
                            if (hud.isArenaMode) AmberGold else Color(0x8833A3FF),
                            RoundedCornerShape(6.dp)
                        )
                    ) {
                        Text(
                            text = if (hud.isArenaMode) "⚡ ARENA ${hud.arenaTimeLeftSec}s (هدف 20)" else "🔵 ${hud.zoneTimerSec}s",
                            color = if (hud.isArenaMode) AmberGold else Color(0xFF7FD1FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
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
                hud.minimap?.let { MinimapCanvas(snapshot = it) }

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
                        .width(178.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hud.nearbyLoot.forEach { item ->
                        Surface(
                            color = Color(0xCC111612),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AmberGold.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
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

            // Bottom-Center PUBG Health, Healing Progress, Medkit & Dual Weapon Cards
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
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

                if (hud.healingProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xAA000000))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(hud.healingProgress.coerceIn(0f, 1f))
                                .background(Color(0xFF42E67C))
                        )
                    }
                }

                // Medkit + Primary/Secondary Weapon Cards
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🩹", fontSize = 14.sp)
                            Text("x${hud.medkits}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                }

                // PUBG White/Red HP Bar
                Box(
                    modifier = Modifier
                        .width(214.dp)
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

            // Edit Mode Done Button
            if (isEditingHud) {
                Button(
                    onClick = onFinishEdit,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(top = 10.dp)
                        .testTag("hud_edit_done_button")
                ) {
                    Text("✔ حفظ أماكن الأزرار", fontWeight = FontWeight.ExtraBold)
                }
            }

            // Left Claw Fire Button (PUBG signature dual-fire setup)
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
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onPressDown = { sim.firing = true },
                onPressUp = { sim.firing = false },
                onClick = {}
            )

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
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleAiming() }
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
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.startReload() }
            )

            // Peek Left
            HudActionButton(
                id = "pl",
                label = "L",
                size = 48.dp,
                defaultRight = 180.dp,
                defaultBottom = 96.dp,
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["pl"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onPressDown = { sim.leanInput = -1f },
                onPressUp = { sim.leanInput = 0f },
                onClick = {}
            )

            // Peek Right
            HudActionButton(
                id = "pr",
                label = "R",
                size = 48.dp,
                defaultRight = 180.dp,
                defaultBottom = 152.dp,
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["pr"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onPressDown = { sim.leanInput = 1f },
                onPressUp = { sim.leanInput = 0f },
                onClick = {}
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
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.swapWeapon() }
            )

            // Grenade
            HudActionButton(
                id = "gr",
                label = if (hud.grenadeCooldown > 0.1f) "${hud.grenadeCooldown.roundToInt()}" else "FRAG",
                size = 48.dp,
                defaultRight = 238.dp,
                defaultBottom = 96.dp,
                hudStyle = settings.hudStyle,
                savedOffset = savedOffsets["gr"],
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
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = onPause
            )
        }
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

    // Match Result Dialog
    if (hud.matchEnded) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = TacticalSurfaceVariant,
            title = {
                Text(
                    text = if (hud.matchWon) "🏆 Winner Winner Chicken Dinner!" else "💀 تم إقصاؤك!",
                    color = if (hud.matchWon) AmberGold else TacticalCrimson,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("المركز #${hud.finalRank} • القتلى: ${hud.finalKills}", color = Color.White)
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
private fun CompassBar(yawDeg: Float, modifier: Modifier = Modifier) {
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
        color = Color(0x880B100C),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .width(210.dp)
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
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
    }
}

@Composable
private fun PubgCrosshairOverlay(targetLocked: Boolean, bloom: Float) {
    val color = if (targetLocked) Color(0xFFFF3838) else Color.White.copy(alpha = 0.92f)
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
private fun PubgScopeOverlay(isSniperScope: Boolean, targetLocked: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        if (isSniperScope) {
            val radius = size.minDimension * 0.42f
            drawCircle(
                color = Color.Black.copy(alpha = 0.88f),
                radius = size.maxDimension,
                center = Offset(cx, cy),
                style = Stroke(width = (size.maxDimension - radius) * 2f)
            )
            drawCircle(color = Color.Black, radius = radius, center = Offset(cx, cy), style = Stroke(width = 8f))
            drawLine(Color.Black, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 2.2f)
            drawLine(Color.Black, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2.2f)
            for (t in 1..4) {
                val d = t * 28f
                drawLine(Color.Black, Offset(cx - 5f, cy + d), Offset(cx + 5f, cy + d), strokeWidth = 2f)
                drawLine(Color.Black, Offset(cx + d, cy - 4f), Offset(cx + d, cy + 4f), strokeWidth = 1.6f)
                drawLine(Color.Black, Offset(cx - d, cy - 4f), Offset(cx - d, cy + 4f), strokeWidth = 1.6f)
            }
            drawCircle(color = Color(0xFFFF2A2A), radius = 4f, center = Offset(cx, cy))
        } else {
            val dotColor = if (targetLocked) Color(0xFFFF2A2A) else Color(0xFFFF4D4D)
            drawCircle(color = Color(0x88101410), radius = 56f, center = Offset(cx, cy), style = Stroke(width = 5f))
            drawCircle(color = dotColor.copy(alpha = 0.55f), radius = 16f, center = Offset(cx, cy), style = Stroke(width = 2f))
            drawCircle(color = dotColor, radius = 4f, center = Offset(cx, cy))
        }
    }
}

@Composable
private fun HitmarkerOverlay(isHeadshot: Boolean) {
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
        if (isHeadshot) {
            Text(
                text = "🎯 HEADSHOT",
                color = AmberGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 64.dp)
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
    widthPx: Float,
    heightPx: Float,
    isEditing: Boolean,
    onSaveOffset: (String, Float, Float) -> Unit,
    onPressDown: (() -> Unit)? = null,
    onPressUp: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val sizePx = with(density) { size.toPx() }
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

    var posX by remember(savedOffset, widthPx) {
        mutableStateOf(savedOffset?.let { it.x * widthPx } ?: defX)
    }
    var posY by remember(savedOffset, heightPx) {
        mutableStateOf(savedOffset?.let { it.y * heightPx } ?: defY)
    }

    val isFire = id == "fl" || id == "fb"
    val buttonShape = when (hudStyle) {
        1 -> CutCornerShape(12.dp) // Tactical octagonal CODM bevel
        2 -> RoundedCornerShape(10.dp) // Clean PUBG pro glass
        else -> CircleShape // Neon Circle Pro
    }
    val borderColor = when (hudStyle) {
        1 -> if (isFire) Color(0xFFFF6E40) else AmberGold.copy(alpha = 0.8f)
        2 -> Color.White.copy(alpha = if (isFire) 0.72f else 0.42f)
        else -> if (isFire) Color(0xFFFF5252) else Color(0xFF5CE1FF).copy(alpha = 0.78f)
    }
    val fillBrush = when (hudStyle) {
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

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
            .size(size)
            .clip(buttonShape)
            .background(fillBrush)
            .border(borderWidth, borderColor, buttonShape)
            .then(
                if (isEditing) {
                    Modifier.pointerInput(id, widthPx, heightPx) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                posX = (posX + dragAmount.x).coerceIn(0f, (widthPx - sizePx).coerceAtLeast(1f))
                                posY = (posY + dragAmount.y).coerceIn(0f, (heightPx - sizePx).coerceAtLeast(1f))
                            },
                            onDragEnd = {
                                onSaveOffset(id, posX / widthPx.coerceAtLeast(1f), posY / heightPx.coerceAtLeast(1f))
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
        HudButtonGlyph(id = id, label = label, size = size, isFire = isFire)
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
            if (cooldownNum != null) {
                Text(text = "$cooldownNum", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = AmberGold)
            } else {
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
        else -> {
            Canvas(modifier = Modifier.size(iconSize)) {
                val w = this.size.width
                val h = this.size.height
                val cx = w * 0.5f
                val cy = h * 0.5f
                when (id) {
                    "fl", "fb" -> {
                        // Sleek bullet-burst reticle icon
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
                        // Tactical kneeling crouch silhouette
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
                    "pn" -> {
                        // Tactical prone silhouette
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
                        // Double sprint chevrons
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

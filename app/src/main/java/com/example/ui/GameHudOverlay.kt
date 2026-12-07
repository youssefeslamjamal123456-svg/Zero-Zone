package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onPause: () -> Unit,
    onResume: () -> Unit,
    onExitToLobby: () -> Unit,
    onFinishEdit: () -> Unit,
    onSaveHudOffset: (String, Float, Float) -> Unit,
    onMatchFinished: (kills: Int, rank: Int, won: Boolean, weaponUsed: String) -> Unit
) {
    var hud by remember { mutableStateOf(HudSnapshot()) }

    LaunchedEffect(sim, isEditingHud) {
        while (true) {
            if (!isEditingHud) {
                val snap = sim.snapshotHud()
                hud = snap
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

    val settings = profile.settingsObj()
    val savedOffsets = profile.hudOffsets()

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
                                    for (track in activePointers.values) {
                                        if (track.isMove) {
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
                                    sim.moveX = mx
                                    sim.moveY = my
                                    if (event.changes.none { it.pressed }) {
                                        activePointers.clear()
                                        sim.moveX = 0f
                                        sim.moveY = 0f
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
                                listOf(Color.Transparent, Color.Red.copy(alpha = (hud.damageFlash * 0.55f).coerceIn(0f, 0.7f)))
                            )
                        )
                )
            }

            // Crosshair
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(18.dp)
                    .border(2.dp, if (hud.targetLocked) Color(0xFFFF4444) else Color.White.copy(alpha = 0.85f), CircleShape)
            )

            // Top-Left Info, FPS & Minimap
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "👥 ${hud.aliveCount}   ☠ ${hud.kills}   ⏳ ${hud.zoneTimerSec}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
                if (settings.showFps) {
                    Text(
                        text = "${hud.fps} FPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                hud.minimap?.let { MinimapCanvas(snapshot = it) }
            }

            // Nearby Loot Pickup List
            if (hud.nearbyLoot.isNotEmpty() && !isEditingHud) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .safeDrawingPadding()
                        .padding(top = 8.dp, end = 78.dp)
                        .width(168.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hud.nearbyLoot.forEach { item ->
                        Surface(
                            color = Color(0xBB000000),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .clickable { sim.pickLoot(item.id) }
                        ) {
                            Text(
                                text = item.label,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Bottom-Center Status Hint, Weapon & Health Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val weaponLine = if (hud.statusHint.isNotEmpty()) {
                    hud.statusHint
                } else {
                    val sec = hud.secondaryWeaponName?.let { "  ⇄  $it" } ?: ""
                    "${hud.primaryWeaponName}$sec  •  🔫 ${hud.ammo}"
                }
                Text(
                    text = weaponLine,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x88000000))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((hud.hp / 100f).coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (hud.hp > 35f) HealthGreen else Color(0xFFEE4444))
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
                    Text("✔ تم", fontWeight = FontWeight.ExtraBold)
                }
            }

            // Draggable / Action HUD Buttons
            HudActionButton(
                id = "fb",
                label = "🔥",
                size = 82.dp,
                defaultRight = 28.dp,
                defaultBottom = 34.dp,
                bgColor = Color(0x66EE3333),
                borderWidth = 3.dp,
                savedOffset = savedOffsets["fb"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onPressDown = { sim.firing = true },
                onPressUp = { sim.firing = false },
                onClick = {}
            )

            HudActionButton(
                id = "jb",
                label = if (hud.inPlane || hud.freefalling) "🪂" else "⬆️",
                size = 54.dp,
                defaultRight = 128.dp,
                defaultBottom = 36.dp,
                savedOffset = savedOffsets["jb"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.jumpOrParachute() }
            )

            HudActionButton(
                id = "cb",
                label = "🧎",
                size = 52.dp,
                defaultRight = 128.dp,
                defaultBottom = 98.dp,
                bgColor = if (hud.crouching) Color(0xAA2A5C2A) else Color(0x66000000),
                savedOffset = savedOffsets["cb"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleCrouch() }
            )

            HudActionButton(
                id = "pl",
                label = "↰",
                size = 52.dp,
                defaultRight = 188.dp,
                defaultBottom = 66.dp,
                savedOffset = savedOffsets["pl"],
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
                label = "↱",
                size = 52.dp,
                defaultRight = 188.dp,
                defaultBottom = 126.dp,
                savedOffset = savedOffsets["pr"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onPressDown = { sim.leanInput = 1f },
                onPressUp = { sim.leanInput = 0f },
                onClick = {}
            )

            HudActionButton(
                id = "sw",
                label = "🔄",
                size = 52.dp,
                defaultRight = 28.dp,
                defaultBottom = 136.dp,
                savedOffset = savedOffsets["sw"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.swapWeapon() }
            )

            HudActionButton(
                id = "gr",
                label = if (hud.grenadeCooldown > 0.1f) "${hud.grenadeCooldown.roundToInt()}" else "💣",
                size = 52.dp,
                defaultRight = 248.dp,
                defaultBottom = 96.dp,
                savedOffset = savedOffsets["gr"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.throwGrenade() }
            )

            HudActionButton(
                id = "vb",
                label = "👁",
                size = 50.dp,
                defaultRight = 12.dp,
                defaultTop = 12.dp,
                bgColor = if (hud.firstPerson) Color(0xAA2A5C2A) else Color(0x66000000),
                savedOffset = savedOffsets["vb"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleFirstPerson() }
            )

            if (hud.inCar || hud.nearCar || isEditingHud) {
                HudActionButton(
                    id = "cab",
                    label = "🚗",
                    size = 50.dp,
                    defaultRight = 12.dp,
                    defaultTop = 70.dp,
                    bgColor = if (hud.inCar) Color(0xAAFFB020) else Color(0x66000000),
                    savedOffset = savedOffsets["cab"],
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isEditing = isEditingHud,
                    onSaveOffset = onSaveHudOffset,
                    onClick = { sim.toggleCar() }
                )
            }

            HudActionButton(
                id = "ab",
                label = "🏃",
                size = 50.dp,
                defaultRight = 12.dp,
                defaultTop = 128.dp,
                bgColor = if (hud.autoRun) Color(0xAA2A5C2A) else Color(0x66000000),
                savedOffset = savedOffsets["ab"],
                widthPx = widthPx,
                heightPx = heightPx,
                isEditing = isEditingHud,
                onSaveOffset = onSaveHudOffset,
                onClick = { sim.toggleAutoRun() }
            )

            HudActionButton(
                id = "gb",
                label = "⚙️",
                size = 50.dp,
                defaultRight = 12.dp,
                defaultTop = 186.dp,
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
                    text = if (hud.matchWon) "🏆 فزت! Winner Winner" else "💀 اتقتلت!",
                    color = if (hud.matchWon) AmberGold else TacticalCrimson,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ترتيبك #${hud.finalRank} • القتلى: ${hud.finalKills}", color = Color.White)
                    Text("🪙 كسبت +$coinsAwarded عملة", color = AmberGold, fontWeight = FontWeight.Bold)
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
    bgColor: Color = Color(0x66000000),
    borderWidth: Dp = 2.dp,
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
    val defX = widthPx - with(density) { defaultRight.toPx() } - sizePx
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

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(borderWidth, Color.White.copy(alpha = 0.55f), CircleShape)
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
        Text(text = label, fontSize = if (size > 60.dp) 30.sp else 20.sp, color = Color.White)
    }
}

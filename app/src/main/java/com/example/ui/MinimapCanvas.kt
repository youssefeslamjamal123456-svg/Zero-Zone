package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine3d.MinimapSnapshot
import com.example.game.GameCatalog
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MinimapCanvas(
    snapshot: MinimapSnapshot,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val sizeDp = if (expanded) 216.dp else 108.dp
    val groundColor = remember(snapshot.mapIndex) {
        val mapCfg = GameCatalog.MAPS[snapshot.mapIndex.coerceIn(0, 2)]
        Color(GameCatalog.parseColorInt(mapCfg.groundHex))
    }
    val textPaint = remember(expanded) {
        android.graphics.Paint().apply {
            color = android.graphics.Color.argb(230, 255, 255, 255)
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = if (expanded) 22f else 12.5f
            isFakeBoldText = true
            isAntiAlias = true
        }
    }
    val conePath = remember { Path() }
    val vmStroke = remember { Stroke(width = 1.1f) }
    val dropStroke = remember { Stroke(width = 1.3f) }
    val blueZoneStroke = remember { Stroke(width = 2.6f) }
    val whiteZoneStroke = remember { Stroke(width = 1.4f) }
    val redZoneStroke = remember { Stroke(width = 2.2f) }
    val pinPath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.5.dp, Color(0xCCFFD15C), RoundedCornerShape(8.dp))
            .clickable {
                if (onClick != null) onClick() else expanded = !expanded
            }
            .testTag("hud_minimap")
    ) {
        val w = size.width
        val k = w / GameCatalog.MAP_SIZE

        drawRect(color = groundColor)
        drawRect(color = Color(0x33000000))

        // Tactical map grid (4x4 sectors)
        for (g in 1..3) {
            val pos = w * (g / 4f)
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(pos, 0f),
                end = Offset(pos, w),
                strokeWidth = 1f
            )
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, pos),
                end = Offset(w, pos),
                strokeWidth = 1f
            )
        }

        for (p in GameCatalog.MAP_PLACES) {
            val px = p.x * k
            val pz = p.z * k
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(px - 2.5f, pz - 2.5f),
                size = Size(5f, 5f)
            )
            drawContext.canvas.nativeCanvas.drawText(p.name, px, pz - 5f, textPaint)
        }

        // Vehicles colored by type (0=SUV, 1=Moto, 2=Buggy, 3=Boat)
        for (c in snapshot.cars) {
            val vColor = when (c.vehicleType) {
                1 -> Color(0xFFFF8A2B)
                2 -> Color(0xFFA6FF4D)
                3 -> Color(0xFF47C5FB)
                else -> Color(0xFFFFD84D)
            }
            val half = if (c.vehicleType == 1) 2.0f else 2.5f
            drawRect(
                color = vColor,
                topLeft = Offset(c.x * k - half, c.z * k - half),
                size = Size(half * 2f, half * 2f)
            )
        }

        // Field Vending Machines (cyan shopping kiosks)
        for (vm in snapshot.vendingMachines) {
            val vx = vm.x * k
            val vz = vm.z * k
            drawRect(
                color = Color(0xFF00E5FF),
                topLeft = Offset(vx - 3.6f, vz - 3.6f),
                size = Size(7.2f, 7.2f)
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(vx - 3.6f, vz - 3.6f),
                size = Size(7.2f, 7.2f),
                style = vmStroke
            )
        }

        // Death Loot Crates (emerald squares)
        for (dc in snapshot.deathCrates) {
            val cx = dc.x * k
            val cz = dc.z * k
            drawRect(
                color = Color(0xFF44EE77),
                topLeft = Offset(cx - 2.4f, cz - 2.4f),
                size = Size(4.8f, 4.8f)
            )
        }

        // Air Drop crate icon
        if (snapshot.supplyDropX != null && snapshot.supplyDropZ != null) {
            val dx = snapshot.supplyDropX * k
            val dz = snapshot.supplyDropZ * k
            drawRect(
                color = Color(0xFFFF2222),
                topLeft = Offset(dx - 5f, dz - 5f),
                size = Size(10f, 10f)
            )
            drawRect(
                color = Color(0xFF1F7AFF),
                topLeft = Offset(dx - 5f, dz - 5f),
                size = Size(10f, 4f)
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(dx - 5f, dz - 5f),
                size = Size(10f, 10f),
                style = dropStroke
            )
        }

        // Bombardment Red Zone
        if (snapshot.redZoneX != null && snapshot.redZoneZ != null && snapshot.redZoneR > 1f) {
            val rx = snapshot.redZoneX * k
            val rz = snapshot.redZoneZ * k
            val rr = snapshot.redZoneR * k
            drawCircle(
                color = Color(0x40FF2626),
                radius = rr,
                center = Offset(rx, rz)
            )
            drawCircle(
                color = Color(0xEEFF4040),
                radius = rr,
                center = Offset(rx, rz),
                style = redZoneStroke
            )
        }

        // Electric Blue Zone
        drawCircle(
            color = Color(0xFF1898FF),
            radius = snapshot.zoneR * k,
            center = Offset(snapshot.zoneX * k, snapshot.zoneZ * k),
            style = blueZoneStroke
        )

        // Next Safe White Circle
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = snapshot.targetZoneR * k,
            center = Offset(snapshot.targetZoneX * k, snapshot.targetZoneZ * k),
            style = whiteZoneStroke
        )

        // UAV Recon Enemies (red dots)
        for (uav in snapshot.uavEnemies) {
            val ux = uav.x * k
            val uz = uav.z * k
            drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = 4.2f, center = Offset(ux, uz))
            drawCircle(color = Color(0xFFFF3333), radius = 3.0f, center = Offset(ux, uz))
        }

        // Squad Allies (cyan circles)
        for (ally in snapshot.allies) {
            val ax = ally.x * k
            val az = ally.z * k
            drawCircle(color = Color.White, radius = 4.6f, center = Offset(ax, az))
            drawCircle(color = Color(0xFF00E5FF), radius = 3.3f, center = Offset(ax, az))
        }

        // Tactical Ping Marker (golden diamond)
        if (snapshot.pinX != null && snapshot.pinZ != null) {
            val mx = snapshot.pinX * k
            val mz = snapshot.pinZ * k
            val r = if (expanded) 8f else 5.5f
            pinPath.rewind()
            pinPath.moveTo(mx, mz - r)
            pinPath.lineTo(mx + r, mz)
            pinPath.lineTo(mx, mz + r)
            pinPath.lineTo(mx - r, mz)
            pinPath.close()
            drawPath(pinPath, color = Color(0xFFFFD15C))
            drawCircle(color = Color.White, radius = r + 2.5f, center = Offset(mx, mz), style = vmStroke)
        }

        // Player directional cone + marker
        val px = snapshot.playerX * k
        val pz = snapshot.playerZ * k
        val fx = sin(snapshot.playerYaw)
        val fz = cos(snapshot.playerYaw)
        val rx = cos(snapshot.playerYaw)
        val rz = -sin(snapshot.playerYaw)
        conePath.rewind()
        conePath.moveTo(px, pz)
        conePath.lineTo(px + fx * 18f + rx * 7f, pz + fz * 18f + rz * 7f)
        conePath.lineTo(px + fx * 18f - rx * 7f, pz + fz * 18f - rz * 7f)
        conePath.close()
        drawPath(conePath, color = Color(0x66FFFFFF))
        drawCircle(color = Color.Black, radius = 5.5f, center = Offset(px, pz))
        drawCircle(color = Color(0xFFFFC107), radius = 4.0f, center = Offset(px, pz))
    }
}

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
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val sizeDp = if (expanded) 210.dp else 104.dp
    val mapCfg = GameCatalog.MAPS[snapshot.mapIndex.coerceIn(0, 2)]
    val groundColor = Color(GameCatalog.parseColorInt(mapCfg.groundHex))

    Canvas(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(10.dp))
            .border(2.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable { expanded = !expanded }
            .testTag("hud_minimap")
    ) {
        val w = size.width
        val k = w / GameCatalog.MAP_SIZE

        drawRect(color = groundColor)

        val textPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(210, 255, 255, 255)
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = if (expanded) 22f else 13f
            isAntiAlias = true
        }

        for (p in GameCatalog.MAP_PLACES) {
            val px = p.x * k
            val pz = p.z * k
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(px - 2.5f, pz - 2.5f),
                size = Size(5f, 5f)
            )
            drawContext.canvas.nativeCanvas.drawText(p.name, px, pz - 6f, textPaint)
        }

        for (c in snapshot.cars) {
            drawRect(
                color = Color(0xFFFFDD33),
                topLeft = Offset(c.x * k - 2f, c.z * k - 2f),
                size = Size(4f, 4f)
            )
        }

        drawCircle(
            color = Color(0xFF44AAFF),
            radius = snapshot.zoneR * k,
            center = Offset(snapshot.zoneX * k, snapshot.zoneZ * k),
            style = Stroke(width = 2.5f)
        )

        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = snapshot.targetZoneR * k,
            center = Offset(snapshot.targetZoneX * k, snapshot.targetZoneZ * k),
            style = Stroke(width = 1.2f)
        )

        val px = snapshot.playerX * k
        val pz = snapshot.playerZ * k
        drawLine(
            color = Color(0xFFFF3333),
            start = Offset(px, pz),
            end = Offset(px + sin(snapshot.playerYaw) * 14f, pz + cos(snapshot.playerYaw) * 14f),
            strokeWidth = 3f
        )
        drawCircle(
            color = Color.White,
            radius = 4.5f,
            center = Offset(px, pz)
        )
    }
}

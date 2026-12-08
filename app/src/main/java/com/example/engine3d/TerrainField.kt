package com.example.engine3d

import com.example.game.GameCatalog
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Deterministic 3D tactical terrain field shared between MeshBuilder (visual geometry),
 * GlWorldRenderer (props/vehicles/water), and BattleSimulation (ground physics, ballistics & movement).
 */
object TerrainField {
    const val WATER_LEVEL = -0.35f

    fun heightAt(x: Float, z: Float, mapIndex: Int): Float {
        // Keep central Arena flat & competitive when arena bounds are active, or gentle perimeter
        val ridgeScale = when (mapIndex.coerceIn(0, 2)) {
            1 -> 1.25f // Miramar desert dunes & mesas
            2 -> 1.15f // Vikendi alpine slopes
            else -> 1.0f // Erangel rolling plains
        }
        val baseHills =
            (sin(x * 0.024f + mapIndex * 1.1f) * cos(z * 0.022f - mapIndex * 0.6f) * 3.4f +
                sin((x + z) * 0.043f) * 1.45f +
                cos((x - z) * 0.068f) * 0.65f) * ridgeScale

        // Natural lake basin around (210, 88)
        val lakeDist = hypot(x - 210f, z - 88f)
        val lakeDip = if (lakeDist < 34f) {
            val t = 1f - lakeDist / 34f
            -2.1f * t * t
        } else 0f

        // Smoothly flatten towns / compounds so multi-story buildings & roads sit cleanly on ground
        var townFlatten = 1f
        for (place in GameCatalog.MAP_PLACES) {
            val d = hypot(x - place.x, z - place.z)
            if (d < 34f) {
                val f = ((d - 22f) / 12f).coerceIn(0f, 1f)
                townFlatten = min(townFlatten, f)
            }
        }
        // Flatten center arena combat zone (around 150, 150) slightly for crisp CQC
        val centerDist = hypot(x - 150f, z - 150f)
        if (centerDist < 42f) {
            val f = ((centerDist - 26f) / 16f).coerceIn(0f, 1f)
            townFlatten = min(townFlatten, f)
        }

        // Flatten main crossroads slightly
        val roadDist = min(abs(x - 150f), abs(z - 150f))
        if (roadDist < 9f) {
            val rf = ((roadDist - 4.5f) / 4.5f).coerceIn(0f, 1f)
            townFlatten = min(townFlatten, rf)
        }

        return max(-1.6f, (baseHills * townFlatten) + lakeDip)
    }

    fun slopeNormal(x: Float, z: Float, mapIndex: Int): Triple<Float, Float, Float> {
        val eps = 0.6f
        val hL = heightAt(x - eps, z, mapIndex)
        val hR = heightAt(x + eps, z, mapIndex)
        val hD = heightAt(x, z - eps, mapIndex)
        val hU = heightAt(x, z + eps, mapIndex)
        val nx = hL - hR
        val ny = 2f * eps
        val nz = hD - hU
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
        return Triple(nx / len, ny / len, nz / len)
    }

    fun isWaterAt(x: Float, z: Float, mapIndex: Int): Boolean =
        heightAt(x, z, mapIndex) < WATER_LEVEL
}

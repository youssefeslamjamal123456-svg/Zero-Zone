package com.example.engine3d

import com.example.game.GameCatalog
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic 3D tactical terrain field shared between MeshBuilder (visual geometry),
 * GlWorldRenderer (props/vehicles/water), and BattleSimulation (ground physics, ballistics & movement).
 */
object TerrainField {
    const val WATER_LEVEL = -0.35f

    fun heightAt(x: Float, z: Float, mapIndex: Int): Float {
        val m = mapIndex.coerceIn(0, 2)
        val ridgeScale = when (m) {
            1 -> 1.32f // Miramar desert dunes & rocky mesas
            2 -> 1.22f // Vikendi alpine ridges & basins
            else -> 1.05f // Erangel rolling hills & valleys
        }

        // Multi-octave organic ridges + broad hills + subtle ground micro-relief
        val broadHills =
            sin(x * 0.022f + m * 1.1f) * cos(z * 0.021f - m * 0.6f) * 3.6f +
                sin((x + z) * 0.041f + 0.5f) * 1.55f +
                cos((x - z) * 0.064f) * 0.78f

        // Natural ridged crests (1 - |sin|) for authentic tactical hill cover
        val ridgeA = (1f - abs(sin(x * 0.017f + z * 0.013f + m * 0.9f))) * 1.65f - 0.8f
        val microRelief = sin(x * 0.145f) * cos(z * 0.135f) * 0.24f +
            cos((x + z) * 0.22f) * 0.11f

        val baseHills = (broadHills + ridgeA + microRelief) * ridgeScale

        // Natural lake basin around (210, 88) + winding shallow creek channel toward (245, 52)
        val lakeDist = hypot(x - 210f, z - 88f)
        val lakeDip = if (lakeDist < 36f) {
            val t = 1f - lakeDist / 36f
            -2.25f * t * t
        } else 0f

        val creekDist = hypot(x - 232f, z - 66f)
        val creekDip = if (creekDist < 22f) {
            val t = 1f - creekDist / 22f
            -0.85f * t * t
        } else 0f

        // Smoothly flatten towns / compounds so multi-story buildings & roads sit cleanly on ground
        var townFlatten = 1f
        for (place in GameCatalog.MAP_PLACES) {
            val d = hypot(x - place.x, z - place.z)
            if (d < 36f) {
                val f = ((d - 23f) / 13f).coerceIn(0f, 1f)
                townFlatten = min(townFlatten, f)
            }
        }
        // Flatten center arena combat zone (around 150, 150) smoothly for crisp CQC
        val centerDist = hypot(x - 150f, z - 150f)
        if (centerDist < 42f) {
            val f = ((centerDist - 26f) / 16f).coerceIn(0f, 1f)
            townFlatten = min(townFlatten, f)
        }

        // Flatten main crossroads & road shoulders smoothly
        val roadDist = min(abs(x - 150f), abs(z - 150f))
        if (roadDist < 10.5f) {
            val rf = ((roadDist - 5.2f) / 5.3f).coerceIn(0f, 1f)
            townFlatten = min(townFlatten, rf)
        }

        return max(-1.7f, (baseHills * townFlatten) + lakeDip + creekDip)
    }

    fun slopeNormal(x: Float, z: Float, mapIndex: Int): Triple<Float, Float, Float> {
        val eps = 0.55f
        val hL = heightAt(x - eps, z, mapIndex)
        val hR = heightAt(x + eps, z, mapIndex)
        val hD = heightAt(x, z - eps, mapIndex)
        val hU = heightAt(x, z + eps, mapIndex)
        val nx = hL - hR
        val ny = 2f * eps
        val nz = hD - hU
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
        return Triple(nx / len, ny / len, nz / len)
    }

    fun isWaterAt(x: Float, z: Float, mapIndex: Int): Boolean =
        heightAt(x, z, mapIndex) < WATER_LEVEL
}

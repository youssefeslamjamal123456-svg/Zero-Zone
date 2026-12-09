package com.example.engine3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class GlMesh(
    val buffer: FloatBuffer,
    val vertexCount: Int,
    var vboId: Int = 0
)

object MeshBuilder {
    private const val FLOATS_PER_VERTEX = 8 // x, y, z, nx, ny, nz, u, v

    private fun toBuffer(data: FloatArray): GlMesh {
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data)
        fb.position(0)
        return GlMesh(fb, data.size / FLOATS_PER_VERTEX)
    }

    private fun MutableList<Float>.pushTri(
        ax: Float, ay: Float, az: Float, au: Float, av: Float,
        bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
        cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
        nx: Float? = null, ny: Float? = null, nz: Float? = null
    ) {
        val fnx: Float
        val fny: Float
        val fnz: Float
        if (nx != null && ny != null && nz != null) {
            fnx = nx; fny = ny; fnz = nz
        } else {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            val rx = uy * vz - uz * vy
            val ry = uz * vx - ux * vz
            val rz = ux * vy - uy * vx
            val len = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-5f)
            fnx = rx / len; fny = ry / len; fnz = rz / len
        }
        add(ax); add(ay); add(az); add(fnx); add(fny); add(fnz); add(au); add(av)
        add(bx); add(by); add(bz); add(fnx); add(fny); add(fnz); add(bu); add(bv)
        add(cx); add(cy); add(cz); add(fnx); add(fny); add(fnz); add(cu); add(cv)
    }

    private fun MutableList<Float>.pushSmoothVert(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float
    ) {
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        add(x); add(y); add(z)
        add(nx / len); add(ny / len); add(nz / len)
        add(u); add(v)
    }

    fun box(w: Float, h: Float, d: Float): GlMesh {
        val x = w * 0.5f
        val y = h * 0.5f
        val z = d * 0.5f
        val v = ArrayList<Float>(36 * FLOATS_PER_VERTEX)
        v.pushTri(-x, -y, z, 0f, 1f, x, -y, z, 1f, 1f, x, y, z, 1f, 0f, 0f, 0f, 1f)
        v.pushTri(-x, -y, z, 0f, 1f, x, y, z, 1f, 0f, -x, y, z, 0f, 0f, 0f, 0f, 1f)
        v.pushTri(x, -y, -z, 0f, 1f, -x, -y, -z, 1f, 1f, -x, y, -z, 1f, 0f, 0f, 0f, -1f)
        v.pushTri(x, -y, -z, 0f, 1f, -x, y, -z, 1f, 0f, x, y, -z, 0f, 0f, 0f, 0f, -1f)
        v.pushTri(x, -y, z, 0f, 1f, x, -y, -z, 1f, 1f, x, y, -z, 1f, 0f, 1f, 0f, 0f)
        v.pushTri(x, -y, z, 0f, 1f, x, y, -z, 1f, 0f, x, y, z, 0f, 0f, 1f, 0f, 0f)
        v.pushTri(-x, -y, -z, 0f, 1f, -x, -y, z, 1f, 1f, -x, y, z, 1f, 0f, -1f, 0f, 0f)
        v.pushTri(-x, -y, -z, 0f, 1f, -x, y, z, 1f, 0f, -x, y, -z, 0f, 0f, -1f, 0f, 0f)
        v.pushTri(-x, y, z, 0f, 1f, x, y, z, 1f, 1f, x, y, -z, 1f, 0f, 0f, 1f, 0f)
        v.pushTri(-x, y, z, 0f, 1f, x, y, -z, 1f, 0f, -x, y, -z, 0f, 0f, 0f, 1f, 0f)
        v.pushTri(-x, -y, -z, 0f, 1f, x, -y, -z, 1f, 1f, x, -y, z, 1f, 0f, 0f, -1f, 0f)
        v.pushTri(-x, -y, -z, 0f, 1f, x, -y, z, 1f, 0f, -x, -y, z, 0f, 0f, 0f, -1f, 0f)
        return toBuffer(v.toFloatArray())
    }

    /**
     * Chamfered beveled 3D box (8-sided beveled profile extruded along Z with beveled front/back caps)
     * so firearm receivers, armor plates, tactical pouches, crates, and vehicles catch realistic rim highlights.
     */
    fun chamferedBox(w: Float = 1f, h: Float = 1f, d: Float = 1f, bevel: Float = 0.14f): GlMesh {
        val hx = w * 0.5f
        val hy = h * 0.5f
        val hz = d * 0.5f
        val bx = hx * (1f - bevel)
        val by = hy * (1f - bevel)
        val bz = hz * (1f - bevel * 0.65f)
        val v = ArrayList<Float>(132 * FLOATS_PER_VERTEX)

        // Octagonal XY ring extruded from -bz to +bz
        val ringX = floatArrayOf(-bx, bx, hx, hx, bx, -bx, -hx, -hx)
        val ringY = floatArrayOf(-hy, -hy, -by, by, hy, hy, by, -by)
        for (i in 0 until 8) {
            val j = (i + 1) % 8
            val x0 = ringX[i]; val y0 = ringY[i]
            val x1 = ringX[j]; val y1 = ringY[j]
            val u0 = i / 8f; val u1 = (i + 1) / 8f
            v.pushTri(x0, y0, bz, u0, 1f, x1, y1, bz, u1, 1f, x1, y1, -bz, u1, 0f)
            v.pushTri(x0, y0, bz, u0, 1f, x1, y1, -bz, u1, 0f, x0, y0, -bz, u0, 0f)
            // Beveled front collar to +hz inner face
            v.pushTri(x0, y0, bz, u0, 0.2f, x0 * 0.86f, y0 * 0.86f, hz, u0, 0f, x1 * 0.86f, y1 * 0.86f, hz, u1, 0f)
            v.pushTri(x0, y0, bz, u0, 0.2f, x1 * 0.86f, y1 * 0.86f, hz, u1, 0f, x1, y1, bz, u1, 0.2f)
            // Beveled back collar to -hz inner face
            v.pushTri(x1, y1, -bz, u1, 0.2f, x1 * 0.86f, y1 * 0.86f, -hz, u1, 0f, x0 * 0.86f, y0 * 0.86f, -hz, u0, 0f)
            v.pushTri(x1, y1, -bz, u1, 0.2f, x0 * 0.86f, y0 * 0.86f, -hz, u0, 0f, x0, y0, -bz, u0, 0.2f)
            // Front & back cap triangles
            v.pushTri(0f, 0f, hz, 0.5f, 0.5f, x0 * 0.86f, y0 * 0.86f, hz, u0, 0.5f, x1 * 0.86f, y1 * 0.86f, hz, u1, 0.5f, 0f, 0f, 1f)
            v.pushTri(0f, 0f, -hz, 0.5f, 0.5f, x1 * 0.86f, y1 * 0.86f, -hz, u1, 0.5f, x0 * 0.86f, y0 * 0.86f, -hz, u0, 0.5f, 0f, 0f, -1f)
        }
        return toBuffer(v.toFloatArray())
    }

    /**
     * Sculpted ergonomic tactical rifle buttstock tapering from +0.5 (receiver) back to -0.5 (buttpad).
     */
    fun rifleStock(len: Float = 0.34f): GlMesh {
        val v = ArrayList<Float>(96 * FLOATS_PER_VERTEX)
        val slices = 5
        fun stockSection(t: Float): FloatArray {
            // t=0 front attachment .. t=1 rear buttpad
            val z = len * (0.5f - t)
            val topY = 0.055f - t * 0.015f + sin(t * PI.toFloat()) * 0.012f
            val botY = -0.025f - t * 0.085f
            val halfW = 0.028f + t * 0.014f
            return floatArrayOf(z, topY, botY, halfW)
        }
        for (s in 0 until slices) {
            val t0 = s.toFloat() / slices
            val t1 = (s + 1).toFloat() / slices
            val a = stockSection(t0)
            val b = stockSection(t1)
            val z0 = a[0]; val top0 = a[1]; val bot0 = a[2]; val w0 = a[3]
            val z1 = b[0]; val top1 = b[1]; val bot1 = b[2]; val w1 = b[3]
            // Right wall
            v.pushTri(w0, bot0, z0, t0, 1f, w1, bot1, z1, t1, 1f, w1, top1, z1, t1, 0f)
            v.pushTri(w0, bot0, z0, t0, 1f, w1, top1, z1, t1, 0f, w0, top0, z0, t0, 0f)
            // Left wall
            v.pushTri(-w1, bot1, z1, t1, 1f, -w0, bot0, z0, t0, 1f, -w0, top0, z0, t0, 0f)
            v.pushTri(-w1, bot1, z1, t1, 1f, -w0, top0, z0, t0, 0f, -w1, top1, z1, t1, 0f)
            // Top cheek rest
            v.pushTri(-w0, top0, z0, t0, 0f, w0, top0, z0, t0, 1f, w1, top1, z1, t1, 1f)
            v.pushTri(-w0, top0, z0, t0, 0f, w1, top1, z1, t1, 1f, -w1, top1, z1, t1, 0f)
            // Bottom edge
            v.pushTri(-w1, bot1, z1, t1, 0f, w1, bot1, z1, t1, 1f, w0, bot0, z0, t0, 1f)
            v.pushTri(-w1, bot1, z1, t1, 0f, w0, bot0, z0, t0, 1f, -w0, bot0, z0, t0, 0f)
        }
        val end = stockSection(1f)
        v.pushTri(-end[3], end[2], end[0], 0f, 1f, end[3], end[2], end[0], 1f, 1f, end[3], end[1], end[0], 1f, 0f, 0f, 0f, -1f)
        v.pushTri(-end[3], end[2], end[0], 0f, 1f, end[3], end[1], end[0], 1f, 0f, -end[3], end[1], end[0], 0f, 0f, 0f, 0f, -1f)
        return toBuffer(v.toFloatArray())
    }

    /**
     * Sculpted human combat boot with rounded toe cap, arched instep, and rubber tread sole.
     */
    fun combatBoot(): GlMesh {
        val v = ArrayList<Float>(120 * FLOATS_PER_VERTEX)
        val segs = 12
        val stacks = 4
        val step = (2.0 * PI / segs).toFloat()
        fun bootPt(st: Int, seg: Int): Triple<Float, Float, Float> {
            val t = st.toFloat() / stacks // 0 sole bottom .. 1 collar top
            val a = seg * step
            val c = cos(a); val s = sin(a)
            val rx = if (t < 0.25f) 0.068f else 0.056f
            val rzFwd = 0.145f - t * 0.055f
            val rzBack = 0.065f
            val z = if (s >= 0f) s * rzFwd else s * rzBack
            val y = -0.048f + t * 0.095f
            return Triple(c * rx, y, z)
        }
        for (st in 0 until stacks) {
            val v0 = 1f - st.toFloat() / stacks
            val v1 = 1f - (st + 1).toFloat() / stacks
            for (seg in 0 until segs) {
                val u0 = seg.toFloat() / segs; val u1 = (seg + 1).toFloat() / segs
                val p00 = bootPt(st, seg); val p10 = bootPt(st, seg + 1)
                val p11 = bootPt(st + 1, seg + 1); val p01 = bootPt(st + 1, seg)
                v.pushTri(p00.first, p00.second, p00.third, u0, v0, p10.first, p10.second, p10.third, u1, v0, p11.first, p11.second, p11.third, u1, v1)
                v.pushTri(p00.first, p00.second, p00.third, u0, v0, p11.first, p11.second, p11.third, u1, v1, p01.first, p01.second, p01.third, u0, v1)
            }
        }
        // Sole bottom cap
        for (seg in 0 until segs) {
            val p0 = bootPt(0, seg); val p1 = bootPt(0, seg + 1)
            v.pushTri(0f, -0.048f, 0.03f, 0.5f, 0.5f, p1.first, p1.second, p1.third, 1f, 0f, p0.first, p0.second, p0.third, 0f, 0f, 0f, -1f, 0f)
        }
        return toBuffer(v.toFloatArray())
    }

    fun plane(w: Float, d: Float, uvRepeat: Float = 1f): GlMesh {
        val x = w * 0.5f
        val z = d * 0.5f
        val v = ArrayList<Float>(6 * FLOATS_PER_VERTEX)
        v.pushTri(-x, 0f, z, 0f, uvRepeat, x, 0f, z, uvRepeat, uvRepeat, x, 0f, -z, uvRepeat, 0f, 0f, 1f, 0f)
        v.pushTri(-x, 0f, z, 0f, uvRepeat, x, 0f, -z, uvRepeat, 0f, -x, 0f, -z, 0f, 0f, 0f, 1f, 0f)
        return toBuffer(v.toFloatArray())
    }

    /**
     * High-resolution subdivided 3D rolling terrain split into chunksPerSide x chunksPerSide frustum-cullable VBOs.
     */
    fun terrainChunks(
        size: Float,
        chunksPerSide: Int = 6,
        subdivisionsPerChunk: Int = 24,
        uvRepeat: Float = 96f,
        mapIndex: Int = 0
    ): Array<GlMesh> {
        val totalSubs = chunksPerSide * subdivisionsPerChunk
        val cell = size / totalSubs
        val uvStep = uvRepeat / totalSubs
        return Array(chunksPerSide * chunksPerSide) { idx ->
            val cz = idx / chunksPerSide
            val cx = idx % chunksPerSide
            val v = ArrayList<Float>(subdivisionsPerChunk * subdivisionsPerChunk * 6 * FLOATS_PER_VERTEX)
            val gxStart = cx * subdivisionsPerChunk
            val gzStart = cz * subdivisionsPerChunk
            for (lz in 0 until subdivisionsPerChunk) {
                val gz = gzStart + lz
                val z0 = gz * cell
                val z1 = (gz + 1) * cell
                val v0 = gz * uvStep
                val v1 = (gz + 1) * uvStep
                for (lx in 0 until subdivisionsPerChunk) {
                    val gx = gxStart + lx
                    val x0 = gx * cell
                    val x1 = (gx + 1) * cell
                    val u0 = gx * uvStep
                    val u1 = (gx + 1) * uvStep

                    val y00 = TerrainField.heightAt(x0, z0, mapIndex)
                    val y10 = TerrainField.heightAt(x1, z0, mapIndex)
                    val y01 = TerrainField.heightAt(x0, z1, mapIndex)
                    val y11 = TerrainField.heightAt(x1, z1, mapIndex)

                    val n00 = TerrainField.slopeNormal(x0, z0, mapIndex)
                    val n10 = TerrainField.slopeNormal(x1, z0, mapIndex)
                    val n01 = TerrainField.slopeNormal(x0, z1, mapIndex)
                    val n11 = TerrainField.slopeNormal(x1, z1, mapIndex)

                    v.pushSmoothVert(x0, y00, z0, n00.first, n00.second, n00.third, u0, v0)
                    v.pushSmoothVert(x0, y01, z1, n01.first, n01.second, n01.third, u0, v1)
                    v.pushSmoothVert(x1, y11, z1, n11.first, n11.second, n11.third, u1, v1)

                    v.pushSmoothVert(x0, y00, z0, n00.first, n00.second, n00.third, u0, v0)
                    v.pushSmoothVert(x1, y11, z1, n11.first, n11.second, n11.third, u1, v1)
                    v.pushSmoothVert(x1, y10, z0, n10.first, n10.second, n10.third, u1, v0)
                }
            }
            toBuffer(v.toFloatArray())
        }
    }

    /**
     * Water disc with seamless tiled UVs across lake radius for animated shimmering reflections.
     */
    fun waterDisc(radius: Float = 36f, uvRepeat: Float = 7f, segments: Int = 36): GlMesh {
        val v = ArrayList<Float>(segments * 3 * FLOATS_PER_VERTEX)
        val step = (2.0 * PI / segments).toFloat()
        val halfUv = uvRepeat * 0.5f
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            v.pushTri(
                0f, 0f, 0f, halfUv, halfUv,
                c0 * radius, 0f, s0 * radius, halfUv + halfUv * c0, halfUv + halfUv * s0,
                c1 * radius, 0f, s1 * radius, halfUv + halfUv * c1, halfUv + halfUv * s1,
                0f, 1f, 0f
            )
        }
        return toBuffer(v.toFloatArray())
    }

    /**
     * Seamless panoramic sky dome inverted inward around camera covering zenith through warm lower horizon.
     */
    fun skyDome(radius: Float = 260f, rings: Int = 10, sectors: Int = 24): GlMesh {
        val v = ArrayList<Float>(rings * sectors * 6 * FLOATS_PER_VERTEX)
        val maxTheta = (PI * 0.62).toFloat()
        for (r in 0 until rings) {
            val t0 = (r.toFloat() / rings) * maxTheta
            val t1 = ((r + 1).toFloat() / rings) * maxTheta
            val y0 = cos(t0) * radius; val sin0 = sin(t0)
            val y1 = cos(t1) * radius; val sin1 = sin(t1)
            val v0 = r.toFloat() / rings
            val v1 = (r + 1).toFloat() / rings
            for (s in 0 until sectors) {
                val p0 = (s.toFloat() / sectors) * (2f * PI.toFloat())
                val p1 = ((s + 1).toFloat() / sectors) * (2f * PI.toFloat())
                val c0 = cos(p0); val s0 = sin(p0)
                val c1 = cos(p1); val s1 = sin(p1)
                val ax = sin0 * c0 * radius; val az = sin0 * s0 * radius
                val bx = sin1 * c0 * radius; val bz = sin1 * s0 * radius
                val cx = sin1 * c1 * radius; val cz = sin1 * s1 * radius
                val dx = sin0 * c1 * radius; val dz = sin0 * s1 * radius
                val u0 = s.toFloat() / sectors; val u1 = (s + 1).toFloat() / sectors

                if (r > 0) {
                    v.pushSmoothVert(ax, y0, az, 0f, 1f, 0f, u0, v0)
                    v.pushSmoothVert(dx, y0, dz, 0f, 1f, 0f, u1, v0)
                    v.pushSmoothVert(bx, y1, bz, 0f, 1f, 0f, u0, v1)
                }
                v.pushSmoothVert(bx, y1, bz, 0f, 1f, 0f, u0, v1)
                v.pushSmoothVert(dx, y0, dz, 0f, 1f, 0f, u1, v0)
                v.pushSmoothVert(cx, y1, cz, 0f, 1f, 0f, u1, v1)
            }
        }
        return toBuffer(v.toFloatArray())
    }

    /**
     * Crossed 3-plane star grass tuft (base at y=0, tip at y=height) for alpha-cutout foliage textures.
     */
    fun grassCluster(width: Float = 0.95f, height: Float = 0.78f): GlMesh {
        val v = ArrayList<Float>(36 * FLOATS_PER_VERTEX)
        val hw = width * 0.5f
        val angles = floatArrayOf(0f, (PI / 3.0).toFloat(), (2.0 * PI / 3.0).toFloat())
        for (a in angles) {
            val c = cos(a)
            val s = sin(a)
            val x0 = -hw * c; val z0 = -hw * s
            val x1 = hw * c; val z1 = hw * s
            v.pushSmoothVert(x0, 0f, z0, 0f, 1f, 0f, 0f, 1f)
            v.pushSmoothVert(x1, 0f, z1, 0f, 1f, 0f, 1f, 1f)
            v.pushSmoothVert(x1, height, z1, 0f, 1f, 0f, 1f, 0f)

            v.pushSmoothVert(x0, 0f, z0, 0f, 1f, 0f, 0f, 1f)
            v.pushSmoothVert(x1, height, z1, 0f, 1f, 0f, 1f, 0f)
            v.pushSmoothVert(x0, height, z0, 0f, 1f, 0f, 0f, 0f)
        }
        return toBuffer(v.toFloatArray())
    }

    /**
     * Pre-batched N-S and E-W asphalt highways following 3D heightmap terrain cleanly with crisp tiled UVs.
     */
    fun batchedCrossroads(mapIndex: Int): GlMesh {
        val v = ArrayList<Float>(120 * 6 * FLOATS_PER_VERTEX)
        val halfW = 4.6f
        for (seg in 1..56) {
            val z0 = seg * 5f - 2.6f
            val z1 = seg * 5f + 2.6f
            val y0 = TerrainField.heightAt(150f, z0, mapIndex) + 0.055f
            val y1 = TerrainField.heightAt(150f, z1, mapIndex) + 0.055f
            v.pushSmoothVert(150f - halfW, y0, z0, 0f, 1f, 0f, 0f, 0f)
            v.pushSmoothVert(150f - halfW, y1, z1, 0f, 1f, 0f, 0f, 1f)
            v.pushSmoothVert(150f + halfW, y1, z1, 0f, 1f, 0f, 1f, 1f)
            v.pushSmoothVert(150f - halfW, y0, z0, 0f, 1f, 0f, 0f, 0f)
            v.pushSmoothVert(150f + halfW, y1, z1, 0f, 1f, 0f, 1f, 1f)
            v.pushSmoothVert(150f + halfW, y0, z0, 0f, 1f, 0f, 1f, 0f)

            if (seg != 29 && seg != 30) {
                val x0 = seg * 5f - 2.6f
                val x1 = seg * 5f + 2.6f
                val hy0 = TerrainField.heightAt(x0, 150f, mapIndex) + 0.05f
                val hy1 = TerrainField.heightAt(x1, 150f, mapIndex) + 0.05f
                v.pushSmoothVert(x0, hy0, 150f + halfW, 0f, 1f, 0f, 0f, 0f)
                v.pushSmoothVert(x1, hy1, 150f + halfW, 0f, 1f, 0f, 0f, 1f)
                v.pushSmoothVert(x1, hy1, 150f - halfW, 0f, 1f, 0f, 1f, 1f)
                v.pushSmoothVert(x0, hy0, 150f + halfW, 0f, 1f, 0f, 0f, 0f)
                v.pushSmoothVert(x1, hy1, 150f - halfW, 0f, 1f, 0f, 1f, 1f)
                v.pushSmoothVert(x0, hy0, 150f - halfW, 0f, 1f, 0f, 1f, 0f)
            }
        }
        return toBuffer(v.toFloatArray())
    }

    /**
     * Pre-batched spatial chunk of hundreds of 3-plane grass tufts in world space for 1-draw-call rendering.
     */
    fun batchedGrassChunk(props: List<GrassProp>, mapIndex: Int, width: Float = 1.12f, height: Float = 0.92f): GlMesh? {
        if (props.isEmpty()) return null
        val v = ArrayList<Float>(props.size * 18 * FLOATS_PER_VERTEX)
        val angles = floatArrayOf(0f, (PI / 3.0).toFloat(), (2.0 * PI / 3.0).toFloat())
        for (g in props) {
            val gy = TerrainField.heightAt(g.x, g.z, mapIndex) - 0.04f
            val hw = width * 0.5f * g.scale
            val h = height * g.scale
            for (a in angles) {
                val totA = a + g.ry
                val c = cos(totA)
                val s = sin(totA)
                val x0 = g.x - hw * c; val z0 = g.z - hw * s
                val x1 = g.x + hw * c; val z1 = g.z + hw * s
                v.pushSmoothVert(x0, gy, z0, 0f, 1f, 0f, 0f, 1f)
                v.pushSmoothVert(x1, gy, z1, 0f, 1f, 0f, 1f, 1f)
                v.pushSmoothVert(x1, gy + h, z1, 0f, 1f, 0f, 1f, 0f)

                v.pushSmoothVert(x0, gy, z0, 0f, 1f, 0f, 0f, 1f)
                v.pushSmoothVert(x1, gy + h, z1, 0f, 1f, 0f, 1f, 0f)
                v.pushSmoothVert(x0, gy + h, z0, 0f, 1f, 0f, 0f, 0f)
            }
        }
        return toBuffer(v.toFloatArray())
    }

    /**
     * Organically sculpted human head mesh preserving sphere UV alignment (+Z face center at u = 0.25).
     * Shapes brow ridge, recessed eye sockets, nose bridge, cheekbones, and tapered human jawline.
     */
    fun anatomicalHead(radius: Float = 0.142f, rings: Int = 20, sectors: Int = 28): GlMesh {
        fun displace(theta: Float, phi: Float): Triple<Float, Float, Float> {
            val u = phi / (2f * PI.toFloat())
            val v = theta / PI.toFloat()
            val sinT = sin(theta)
            val cosT = cos(theta)
            val cosP = cos(phi)
            val sinP = sin(phi)

            // Base human skull proportions (slightly taller & deeper cranium)
            var rx = radius * 0.90f
            var ry = radius * 1.12f
            var rz = radius * 1.02f

            // Taper lower jaw & chin smoothly instead of ball silhouette
            if (v > 0.56f) {
                val jawT = ((v - 0.56f) / 0.44f).coerceIn(0f, 1f)
                rx *= (1f - jawT * 0.26f)
                // Back of neck/occiput tucks slightly inward
                if (sinP < 0f) {
                    rz *= (1f - jawT * 0.22f)
                }
            }

            var x = sinT * cosP * rx
            var y = cosT * ry
            var z = sinT * sinP * rz

            // Forward face sculpting (+Z hemisphere around u = 0.25)
            val du = abs(u - 0.25f)
            if (du < 0.16f && v in 0.28f..0.92f) {
                // Brow ridge
                val browW = exp(-((v - 0.41f) * 14f) * ((v - 0.41f) * 14f) - (du * 12f) * (du * 12f))
                z += radius * 0.055f * browW

                // Subtle eye socket recesses
                val eyeL = exp(-((v - 0.48f) * 20f) * ((v - 0.48f) * 20f) - ((u - 0.19f) * 24f) * ((u - 0.19f) * 24f))
                val eyeR = exp(-((v - 0.48f) * 20f) * ((v - 0.48f) * 20f) - ((u - 0.31f) * 24f) * ((u - 0.31f) * 24f))
                z -= radius * 0.052f * (eyeL + eyeR)

                // Sculpted human nose bridge & tip
                val noseV = ((v - 0.45f) / 0.17f)
                if (noseV in 0f..1f) {
                    val noseProfile = sin(noseV * PI.toFloat()) * (0.55f + 0.45f * noseV)
                    val noseWidth = exp(-(du * 34f) * (du * 34f))
                    z += radius * 0.145f * noseProfile * noseWidth
                }

                // Cheekbone prominence
                val cheekL = exp(-((v - 0.57f) * 16f) * ((v - 0.57f) * 16f) - ((u - 0.16f) * 18f) * ((u - 0.16f) * 18f))
                val cheekR = exp(-((v - 0.57f) * 16f) * ((v - 0.57f) * 16f) - ((u - 0.34f) * 18f) * ((u - 0.34f) * 18f))
                z += radius * 0.045f * (cheekL + cheekR)

                // Forward chin tip
                val chinW = exp(-((v - 0.80f) * 14f) * ((v - 0.80f) * 14f) - (du * 16f) * (du * 16f))
                z += radius * 0.06f * chinW
                y -= radius * 0.04f * chinW
            }
            return Triple(x, y, z)
        }

        val vList = ArrayList<Float>(rings * sectors * 6 * FLOATS_PER_VERTEX)
        for (r in 0 until rings) {
            val t0 = (r.toFloat() / rings) * PI.toFloat()
            val t1 = ((r + 1).toFloat() / rings) * PI.toFloat()
            for (s in 0 until sectors) {
                val p0 = (s.toFloat() / sectors) * (2f * PI.toFloat())
                val p1 = ((s + 1).toFloat() / sectors) * (2f * PI.toFloat())
                val u0 = s.toFloat() / sectors; val u1 = (s + 1).toFloat() / sectors
                val v0 = r.toFloat() / rings; val v1 = (r + 1).toFloat() / rings

                val a = displace(t0, p0)
                val b = displace(t1, p0)
                val c = displace(t1, p1)
                val d = displace(t0, p1)

                if (r > 0) {
                    vList.pushSmoothVert(a.first, a.second, a.third, a.first, a.second, a.third, u0, v0)
                    vList.pushSmoothVert(b.first, b.second, b.third, b.first, b.second, b.third, u0, v1)
                    vList.pushSmoothVert(d.first, d.second, d.third, d.first, d.second, d.third, u1, v0)
                }
                if (r < rings - 1) {
                    vList.pushSmoothVert(b.first, b.second, b.third, b.first, b.second, b.third, u0, v1)
                    vList.pushSmoothVert(c.first, c.second, c.third, c.first, c.second, c.third, u1, v1)
                    vList.pushSmoothVert(d.first, d.second, d.third, d.first, d.second, d.third, u1, v0)
                }
            }
        }
        return toBuffer(vList.toFloatArray())
    }

    /**
     * Athletic contoured upper torso mesh with V-taper waist, chest definition, and shoulder breadth.
     */
    fun sculptedTorso(height: Float = 0.52f, stacks: Int = 8, sectors: Int = 20): GlMesh {
        val halfH = height * 0.5f
        val vList = ArrayList<Float>(stacks * sectors * 6 * FLOATS_PER_VERTEX)
        fun torsoPoint(st: Int, sec: Int): Triple<Float, Float, Float> {
            val hT = st.toFloat() / stacks // 0 bottom waist .. 1 top shoulders
            val y = -halfH + hT * height
            val phi = (sec.toFloat() / sectors) * (2f * PI.toFloat())
            val c = cos(phi)
            val s = sin(phi)
            // Width flares smoothly from waist to broad deltoid/ribcage shoulders
            val rx = 0.162f + 0.072f * sin(hT * PI.toFloat() * 0.68f) + (if (hT > 0.72f) 0.014f else 0f)
            // Chest fullness in front (+Z) and slight taper at neck base
            val chestBulge = if (s > 0f) 0.032f * sin(hT * PI.toFloat() * 0.85f) * s else 0f
            val rz = 0.115f + 0.030f * sin(hT * PI.toFloat() * 0.75f) + chestBulge
            return Triple(c * rx, y, s * rz)
        }

        for (st in 0 until stacks) {
            val v0 = 1f - st.toFloat() / stacks
            val v1 = 1f - (st + 1).toFloat() / stacks
            for (sec in 0 until sectors) {
                val u0 = sec.toFloat() / sectors
                val u1 = (sec + 1).toFloat() / sectors
                val p00 = torsoPoint(st, sec)
                val p10 = torsoPoint(st, sec + 1)
                val p11 = torsoPoint(st + 1, sec + 1)
                val p01 = torsoPoint(st + 1, sec)

                vList.pushSmoothVert(p00.first, p00.second, p00.third, p00.first, 0.15f, p00.third, u0, v0)
                vList.pushSmoothVert(p10.first, p10.second, p10.third, p10.first, 0.15f, p10.third, u1, v0)
                vList.pushSmoothVert(p11.first, p11.second, p11.third, p11.first, 0.15f, p11.third, u1, v1)

                vList.pushSmoothVert(p00.first, p00.second, p00.third, p00.first, 0.15f, p00.third, u0, v0)
                vList.pushSmoothVert(p11.first, p11.second, p11.third, p11.first, 0.15f, p11.third, u1, v1)
                vList.pushSmoothVert(p01.first, p01.second, p01.third, p01.first, 0.15f, p01.third, u0, v1)
            }
        }
        return toBuffer(vList.toFloatArray())
    }

    /**
     * Muscular contoured limb segment (thigh/calf/upper-arm/forearm) with organic mid-belly swell.
     */
    fun sculptedLimb(
        radiusTop: Float,
        radiusMid: Float,
        radiusBottom: Float,
        height: Float,
        stacks: Int = 5,
        segments: Int = 14
    ): GlMesh {
        val halfH = height * 0.5f
        val vList = ArrayList<Float>(stacks * segments * 6 * FLOATS_PER_VERTEX)
        fun radAt(t: Float): Float {
            // t=0 bottom .. t=1 top; organic muscle peak around t=0.62
            val base = radiusBottom + (radiusTop - radiusBottom) * t
            val belly = exp(-((t - 0.62f) * 3.1f) * ((t - 0.62f) * 3.1f)) * max(0f, radiusMid - (radiusTop + radiusBottom) * 0.5f)
            return base + belly
        }
        val step = (2.0 * PI / segments).toFloat()
        for (st in 0 until stacks) {
            val t0 = st.toFloat() / stacks
            val t1 = (st + 1).toFloat() / stacks
            val y0 = -halfH + t0 * height
            val y1 = -halfH + t1 * height
            val r0 = radAt(t0)
            val r1 = radAt(t1)
            val v0 = 1f - t0
            val v1 = 1f - t1
            for (i in 0 until segments) {
                val a0 = i * step
                val a1 = (i + 1) * step
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val u0 = i.toFloat() / segments
                val u1 = (i + 1).toFloat() / segments

                vList.pushSmoothVert(c0 * r0, y0, s0 * r0, c0, 0f, s0, u0, v0)
                vList.pushSmoothVert(c1 * r0, y0, s1 * r0, c1, 0f, s1, u1, v0)
                vList.pushSmoothVert(c1 * r1, y1, s1 * r1, c1, 0f, s1, u1, v1)

                vList.pushSmoothVert(c0 * r0, y0, s0 * r0, c0, 0f, s0, u0, v0)
                vList.pushSmoothVert(c1 * r1, y1, s1 * r1, c1, 0f, s1, u1, v1)
                vList.pushSmoothVert(c0 * r1, y1, s0 * r1, c0, 0f, s0, u0, v1)
            }
        }
        return toBuffer(vList.toFloatArray())
    }

    /**
     * Multi-faceted natural craggy rock boulder with deterministic surface displacement.
     */
    fun sculptedBoulder(radius: Float = 1f, rings: Int = 7, sectors: Int = 10): GlMesh {
        fun rockPt(r: Int, s: Int): Triple<Float, Float, Float> {
            val t = (r.toFloat() / rings) * PI.toFloat()
            val p = (s.toFloat() / sectors) * (2f * PI.toFloat())
            val jitter = 0.80f + 0.24f * sin(t * 3.1f + p * 2.3f) + 0.14f * cos(p * 4.2f - t * 2.1f)
            val rad = radius * jitter
            return Triple(sin(t) * cos(p) * rad, cos(t) * rad * 0.85f, sin(t) * sin(p) * rad)
        }
        val v = ArrayList<Float>(rings * sectors * 6 * FLOATS_PER_VERTEX)
        for (r in 0 until rings) {
            val v0 = r.toFloat() / rings; val v1 = (r + 1).toFloat() / rings
            for (s in 0 until sectors) {
                val u0 = s.toFloat() / sectors; val u1 = (s + 1).toFloat() / sectors
                val a = rockPt(r, s)
                val b = rockPt(r + 1, s)
                val c = rockPt(r + 1, s + 1)
                val d = rockPt(r, s + 1)
                if (r > 0) {
                    v.pushTri(a.first, a.second, a.third, u0, v0, b.first, b.second, b.third, u0, v1, d.first, d.second, d.third, u1, v0)
                }
                if (r < rings - 1) {
                    v.pushTri(b.first, b.second, b.third, u0, v1, c.first, c.second, c.third, u1, v1, d.first, d.second, d.third, u1, v0)
                }
            }
        }
        return toBuffer(v.toFloatArray())
    }

    fun disc(radius: Float, segments: Int = 18): GlMesh {
        val v = ArrayList<Float>(segments * 3 * FLOATS_PER_VERTEX)
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            v.pushTri(
                0f, 0f, 0f, 0.5f, 0.5f,
                cos(a0) * radius, 0f, sin(a0) * radius, 0.5f + 0.5f * cos(a0), 0.5f + 0.5f * sin(a0),
                cos(a1) * radius, 0f, sin(a1) * radius, 0.5f + 0.5f * cos(a1), 0.5f + 0.5f * sin(a1),
                0f, 1f, 0f
            )
        }
        return toBuffer(v.toFloatArray())
    }

    fun cone(radius: Float, height: Float, segments: Int = 8): GlMesh =
        cylinder(0f, radius, height, segments, openEnded = false)

    fun cylinder(
        radiusTop: Float,
        radiusBottom: Float,
        height: Float,
        segments: Int = 10,
        openEnded: Boolean = false,
        smoothSides: Boolean = false
    ): GlMesh {
        val halfH = height * 0.5f
        val v = ArrayList<Float>(segments * 12 * FLOATS_PER_VERTEX)
        val step = (2.0 * PI / segments).toFloat()
        val slopeY = if (height > 0.001f) (radiusBottom - radiusTop) / height else 0f
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            val x0t = c0 * radiusTop; val z0t = s0 * radiusTop
            val x1t = c1 * radiusTop; val z1t = s1 * radiusTop
            val x0b = c0 * radiusBottom; val z0b = s0 * radiusBottom
            val x1b = c1 * radiusBottom; val z1b = s1 * radiusBottom

            if (smoothSides) {
                if (radiusBottom > 0f) {
                    v.pushSmoothVert(x0b, -halfH, z0b, c0, slopeY, s0, u0, 1f)
                    v.pushSmoothVert(x1b, -halfH, z1b, c1, slopeY, s1, u1, 1f)
                    v.pushSmoothVert(x1t, halfH, z1t, c1, slopeY, s1, u1, 0f)
                }
                if (radiusTop > 0f) {
                    v.pushSmoothVert(x0b, -halfH, z0b, c0, slopeY, s0, u0, 1f)
                    v.pushSmoothVert(x1t, halfH, z1t, c1, slopeY, s1, u1, 0f)
                    v.pushSmoothVert(x0t, halfH, z0t, c0, slopeY, s0, u0, 0f)
                }
            } else {
                if (radiusBottom > 0f) {
                    v.pushTri(x0b, -halfH, z0b, u0, 1f, x1b, -halfH, z1b, u1, 1f, x1t, halfH, z1t, u1, 0f)
                }
                if (radiusTop > 0f) {
                    v.pushTri(x0b, -halfH, z0b, u0, 1f, x1t, halfH, z1t, u1, 0f, x0t, halfH, z0t, u0, 0f)
                }
            }
            if (!openEnded) {
                if (radiusTop > 0f) {
                    v.pushTri(0f, halfH, 0f, 0.5f, 0.5f, x0t, halfH, z0t, u0, 0f, x1t, halfH, z1t, u1, 0f, 0f, 1f, 0f)
                }
                if (radiusBottom > 0f) {
                    v.pushTri(0f, -halfH, 0f, 0.5f, 0.5f, x1b, -halfH, z1b, u1, 1f, x0b, -halfH, z0b, u0, 1f, 0f, -1f, 0f)
                }
            }
        }
        return toBuffer(v.toFloatArray())
    }

    fun sphere(
        radius: Float,
        rings: Int = 10,
        sectors: Int = 14,
        thetaLength: Float = PI.toFloat(),
        smoothNormals: Boolean = true
    ): GlMesh {
        val v = ArrayList<Float>(rings * sectors * 6 * FLOATS_PER_VERTEX)
        for (r in 0 until rings) {
            val t0 = (r.toFloat() / rings) * thetaLength
            val t1 = ((r + 1).toFloat() / rings) * thetaLength
            val y0 = cos(t0) * radius; val sin0 = sin(t0)
            val y1 = cos(t1) * radius; val sin1 = sin(t1)
            val ny0 = cos(t0); val ny1 = cos(t1)
            for (s in 0 until sectors) {
                val p0 = (s.toFloat() / sectors) * (2f * PI.toFloat())
                val p1 = ((s + 1).toFloat() / sectors) * (2f * PI.toFloat())
                val c0 = cos(p0); val s0 = sin(p0)
                val c1 = cos(p1); val s1 = sin(p1)
                val ax = sin0 * c0 * radius; val az = sin0 * s0 * radius
                val bx = sin1 * c0 * radius; val bz = sin1 * s0 * radius
                val cx = sin1 * c1 * radius; val cz = sin1 * s1 * radius
                val dx = sin0 * c1 * radius; val dz = sin0 * s1 * radius
                val u0 = s.toFloat() / sectors; val u1 = (s + 1).toFloat() / sectors
                val v0 = r.toFloat() / rings; val v1 = (r + 1).toFloat() / rings

                if (smoothNormals) {
                    if (r > 0) {
                        v.pushSmoothVert(ax, y0, az, sin0 * c0, ny0, sin0 * s0, u0, v0)
                        v.pushSmoothVert(bx, y1, bz, sin1 * c0, ny1, sin1 * s0, u0, v1)
                        v.pushSmoothVert(dx, y0, dz, sin0 * c1, ny0, sin0 * s1, u1, v0)
                    }
                    if (r < rings - 1 || thetaLength < PI.toFloat() - 0.05f) {
                        v.pushSmoothVert(bx, y1, bz, sin1 * c0, ny1, sin1 * s0, u0, v1)
                        v.pushSmoothVert(cx, y1, cz, sin1 * c1, ny1, sin1 * s1, u1, v1)
                        v.pushSmoothVert(dx, y0, dz, sin0 * c1, ny0, sin0 * s1, u1, v0)
                    }
                } else {
                    if (r > 0) {
                        v.pushTri(ax, y0, az, u0, v0, bx, y1, bz, u0, v1, dx, y0, dz, u1, v0)
                    }
                    if (r < rings - 1 || thetaLength < PI.toFloat() - 0.05f) {
                        v.pushTri(bx, y1, bz, u0, v1, cx, y1, cz, u1, v1, dx, y0, dz, u1, v0)
                    }
                }
            }
        }
        return toBuffer(v.toFloatArray())
    }

    fun torus(
        radius: Float,
        tube: Float,
        radialSeg: Int = 8,
        tubularSeg: Int = 24
    ): GlMesh {
        val v = ArrayList<Float>(radialSeg * tubularSeg * 6 * FLOATS_PER_VERTEX)
        for (i in 0 until tubularSeg) {
            val u0 = (i.toFloat() / tubularSeg) * (2f * PI.toFloat())
            val u1 = ((i + 1).toFloat() / tubularSeg) * (2f * PI.toFloat())
            for (j in 0 until radialSeg) {
                val v0 = (j.toFloat() / radialSeg) * (2f * PI.toFloat())
                val v1 = ((j + 1).toFloat() / radialSeg) * (2f * PI.toFloat())
                fun pt(u: Float, vv: Float): Triple<Float, Float, Float> {
                    val rr = radius + tube * cos(vv)
                    return Triple(rr * cos(u), rr * sin(u), tube * sin(vv))
                }
                val p00 = pt(u0, v0); val p10 = pt(u1, v0)
                val p11 = pt(u1, v1); val p01 = pt(u0, v1)
                v.pushTri(p00.first, p00.second, p00.third, 0f, 0f, p10.first, p10.second, p10.third, 1f, 0f, p11.first, p11.second, p11.third, 1f, 1f)
                v.pushTri(p00.first, p00.second, p00.third, 0f, 0f, p11.first, p11.second, p11.third, 1f, 1f, p01.first, p01.second, p01.third, 0f, 1f)
            }
        }
        return toBuffer(v.toFloatArray())
    }

    fun ring(innerR: Float, outerR: Float, segments: Int = 18): GlMesh {
        val v = ArrayList<Float>(segments * 6 * FLOATS_PER_VERTEX)
        val step = (2f * PI.toFloat()) / segments
        for (i in 0 until segments) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            v.pushTri(c0 * innerR, s0 * innerR, 0f, 0f, 0f, c0 * outerR, s0 * outerR, 0f, 1f, 0f, c1 * outerR, s1 * outerR, 0f, 1f, 1f, 0f, 0f, 1f)
            v.pushTri(c0 * innerR, s0 * innerR, 0f, 0f, 0f, c1 * outerR, s1 * outerR, 0f, 1f, 1f, c1 * innerR, s1 * innerR, 0f, 0f, 1f, 0f, 0f, 1f)
        }
        return toBuffer(v.toFloatArray())
    }

    fun rockPolyhedron(radius: Float): GlMesh = sculptedBoulder(radius)
}

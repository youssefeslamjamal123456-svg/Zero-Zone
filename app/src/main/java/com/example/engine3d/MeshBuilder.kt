package com.example.engine3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GlMesh(
    val buffer: FloatBuffer,
    val vertexCount: Int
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
            var rx = uy * vz - uz * vy
            var ry = uz * vx - ux * vz
            var rz = ux * vy - uy * vx
            val len = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-5f)
            fnx = rx / len; fny = ry / len; fnz = rz / len
        }
        add(ax); add(ay); add(az); add(fnx); add(fny); add(fnz); add(au); add(av)
        add(bx); add(by); add(bz); add(fnx); add(fny); add(fnz); add(bu); add(bv)
        add(cx); add(cy); add(cz); add(fnx); add(fny); add(fnz); add(cu); add(cv)
    }

    fun box(w: Float, h: Float, d: Float): GlMesh {
        val x = w * 0.5f
        val y = h * 0.5f
        val z = d * 0.5f
        val v = ArrayList<Float>(36 * FLOATS_PER_VERTEX)
        // Front (+Z)
        v.pushTri(-x, -y, z, 0f, 1f, x, -y, z, 1f, 1f, x, y, z, 1f, 0f, 0f, 0f, 1f)
        v.pushTri(-x, -y, z, 0f, 1f, x, y, z, 1f, 0f, -x, y, z, 0f, 0f, 0f, 0f, 1f)
        // Back (-Z)
        v.pushTri(x, -y, -z, 0f, 1f, -x, -y, -z, 1f, 1f, -x, y, -z, 1f, 0f, 0f, 0f, -1f)
        v.pushTri(x, -y, -z, 0f, 1f, -x, y, -z, 1f, 0f, x, y, -z, 0f, 0f, 0f, 0f, -1f)
        // Right (+X)
        v.pushTri(x, -y, z, 0f, 1f, x, -y, -z, 1f, 1f, x, y, -z, 1f, 0f, 1f, 0f, 0f)
        v.pushTri(x, -y, z, 0f, 1f, x, y, -z, 1f, 0f, x, y, z, 0f, 0f, 1f, 0f, 0f)
        // Left (-X)
        v.pushTri(-x, -y, -z, 0f, 1f, -x, -y, z, 1f, 1f, -x, y, z, 1f, 0f, -1f, 0f, 0f)
        v.pushTri(-x, -y, -z, 0f, 1f, -x, y, z, 1f, 0f, -x, y, -z, 0f, 0f, -1f, 0f, 0f)
        // Top (+Y)
        v.pushTri(-x, y, z, 0f, 1f, x, y, z, 1f, 1f, x, y, -z, 1f, 0f, 0f, 1f, 0f)
        v.pushTri(-x, y, z, 0f, 1f, x, y, -z, 1f, 0f, -x, y, -z, 0f, 0f, 0f, 1f, 0f)
        // Bottom (-Y)
        v.pushTri(-x, -y, -z, 0f, 1f, x, -y, -z, 1f, 1f, x, -y, z, 1f, 0f, 0f, -1f, 0f)
        v.pushTri(-x, -y, -z, 0f, 1f, x, -y, z, 1f, 0f, -x, -y, z, 0f, 0f, 0f, -1f, 0f)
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

    fun cone(radius: Float, height: Float, segments: Int = 8): GlMesh =
        cylinder(0f, radius, height, segments, openEnded = false)

    fun cylinder(
        radiusTop: Float,
        radiusBottom: Float,
        height: Float,
        segments: Int = 10,
        openEnded: Boolean = false
    ): GlMesh {
        val halfH = height * 0.5f
        val v = ArrayList<Float>(segments * 12 * FLOATS_PER_VERTEX)
        val step = (2.0 * PI / segments).toFloat()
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

            if (radiusBottom > 0f) {
                v.pushTri(x0b, -halfH, z0b, u0, 1f, x1b, -halfH, z1b, u1, 1f, x1t, halfH, z1t, u1, 0f)
            }
            if (radiusTop > 0f) {
                v.pushTri(x0b, -halfH, z0b, u0, 1f, x1t, halfH, z1t, u1, 0f, x0t, halfH, z0t, u0, 0f)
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
        rings: Int = 8,
        sectors: Int = 12,
        thetaLength: Float = PI.toFloat()
    ): GlMesh {
        val v = ArrayList<Float>(rings * sectors * 6 * FLOATS_PER_VERTEX)
        for (r in 0 until rings) {
            val t0 = (r.toFloat() / rings) * thetaLength
            val t1 = ((r + 1).toFloat() / rings) * thetaLength
            val y0 = cos(t0) * radius; val sin0 = sin(t0)
            val y1 = cos(t1) * radius; val sin1 = sin(t1)
            for (s in 0 until sectors) {
                val p0 = (s.toFloat() / sectors) * (2f * PI.toFloat())
                val p1 = ((s + 1).toFloat() / sectors) * (2f * PI.toFloat())
                val ax = sin0 * cos(p0) * radius; val az = sin0 * sin(p0) * radius
                val bx = sin1 * cos(p0) * radius; val bz = sin1 * sin(p0) * radius
                val cx = sin1 * cos(p1) * radius; val cz = sin1 * sin(p1) * radius
                val dx = sin0 * cos(p1) * radius; val dz = sin0 * sin(p1) * radius
                val u0 = s.toFloat() / sectors; val u1 = (s + 1).toFloat() / sectors
                val v0 = r.toFloat() / rings; val v1 = (r + 1).toFloat() / rings
                if (r > 0) {
                    v.pushTri(ax, y0, az, u0, v0, bx, y1, bz, u0, v1, dx, y0, dz, u1, v0)
                }
                if (r < rings - 1 || thetaLength < PI.toFloat() - 0.05f) {
                    v.pushTri(bx, y1, bz, u0, v1, cx, y1, cz, u1, v1, dx, y0, dz, u1, v0)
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

    fun rockPolyhedron(radius: Float): GlMesh {
        val t = (1f + sqrt(5f)) * 0.5f
        val norm = sqrt(1f + t * t)
        val a = radius / norm
        val b = radius * t / norm
        val pts = arrayOf(
            floatArrayOf(-a, b, 0f), floatArrayOf(a, b, 0f), floatArrayOf(-a, -b, 0f), floatArrayOf(a, -b, 0f),
            floatArrayOf(0f, -a, b), floatArrayOf(0f, a, b), floatArrayOf(0f, -a, -b), floatArrayOf(0f, a, -b),
            floatArrayOf(b, 0f, -a), floatArrayOf(b, 0f, a), floatArrayOf(-b, 0f, -a), floatArrayOf(-b, 0f, a)
        )
        val faces = arrayOf(
            intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7), intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
            intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2), intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
            intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6), intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
            intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10), intArrayOf(8, 6, 7), intArrayOf(9, 8, 1)
        )
        val v = ArrayList<Float>(faces.size * 3 * FLOATS_PER_VERTEX)
        for (f in faces) {
            val p0 = pts[f[0]]; val p1 = pts[f[1]]; val p2 = pts[f[2]]
            v.pushTri(p0[0], p0[1], p0[2], 0f, 0f, p1[0], p1[1], p1[2], 1f, 0f, p2[0], p2[1], p2[2], 0.5f, 1f)
        }
        return toBuffer(v.toFloatArray())
    }
}

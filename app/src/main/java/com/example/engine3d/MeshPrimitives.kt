package com.example.engine3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class VertexData(
    private val floats: FloatArray,
    val vertexCount: Int
) {
    val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(floats.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(floats)
            position(0)
        }

    companion object {
        // pos(3) + normal(3) + uv(2) + color(4) = 12 floats per vertex
        const val STRIDE_FLOATS = 12
        const val STRIDE_BYTES = STRIDE_FLOATS * 4
    }
}

class MeshBuilder(initialVertices: Int = 512) {
    private var data = FloatArray(initialVertices * VertexData.STRIDE_FLOATS)
    private var count = 0

    private fun ensureCapacity(extraVerts: Int) {
        val required = (count + extraVerts) * VertexData.STRIDE_FLOATS
        if (required > data.size) {
            var newSize = data.size * 2
            while (newSize < required) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        argb: Int
    ) {
        ensureCapacity(1)
        val a = ((argb ushr 24) and 0xFF) / 255f
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val i = count * VertexData.STRIDE_FLOATS
        data[i] = x; data[i + 1] = y; data[i + 2] = z
        data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz
        data[i + 6] = u; data[i + 7] = v
        data[i + 8] = r; data[i + 9] = g; data[i + 10] = b; data[i + 11] = a
        count++
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        u0: Float = 0f, v0: Float = 0f,
        u1: Float = 1f, v1: Float = 1f,
        color: Int = 0xFFFFFFFF.toInt()
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len

        // Triangle 1: 0, 1, 2
        vertex(x0, y0, z0, nx, ny, nz, u0, v0, color)
        vertex(x1, y1, z1, nx, ny, nz, u1, v0, color)
        vertex(x2, y2, z2, nx, ny, nz, u1, v1, color)
        // Triangle 2: 0, 2, 3
        vertex(x0, y0, z0, nx, ny, nz, u0, v0, color)
        vertex(x2, y2, z2, nx, ny, nz, u1, v1, color)
        vertex(x3, y3, z3, nx, ny, nz, u0, v1, color)
    }

    fun addQuadUVs(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        color: Int = 0xFFFFFFFF.toInt()
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len

        vertex(x0, y0, z0, nx, ny, nz, u0, v0, color)
        vertex(x1, y1, z1, nx, ny, nz, u1, v1, color)
        vertex(x2, y2, z2, nx, ny, nz, u2, v2, color)
        vertex(x0, y0, z0, nx, ny, nz, u0, v0, color)
        vertex(x2, y2, z2, nx, ny, nz, u2, v2, color)
        vertex(x3, y3, z3, nx, ny, nz, u3, v3, color)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        color: Int,
        topColor: Int = color,
        sideShade: Float = 0.88f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        val sc = shadeColor(color, sideShade)
        val sc2 = shadeColor(color, sideShade * 0.92f)

        // Top (+Y)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, color = topColor)
        // Bottom (-Y)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color = sc2)
        // Front (+Z)
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color = sc)
        // Back (-Z)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, color = sc2)
        // Right (+X)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, color = sc)
        // Left (-X)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color = sc2)
    }

    /**
     * Box with upright UV coordinates (v=0 at top y1, v=1 at bottom y0) for jersey torsos & dorsals.
     */
    fun addTexturedBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        color: Int = 0xFFFFFFFF.toInt()
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // Front (+Z) — player chest
        addQuadUVs(
            x0, y0, z1, 0f, 1f,
            x1, y0, z1, 1f, 1f,
            x1, y1, z1, 1f, 0f,
            x0, y1, z1, 0f, 0f,
            color = color
        )
        // Back (-Z) — player dorsal number
        addQuadUVs(
            x1, y0, z0, 0f, 1f,
            x0, y0, z0, 1f, 1f,
            x0, y1, z0, 1f, 0f,
            x1, y1, z0, 0f, 0f,
            color = color
        )
        // Right (+X)
        addQuadUVs(
            x1, y0, z1, 0f, 1f,
            x1, y0, z0, 1f, 1f,
            x1, y1, z0, 1f, 0f,
            x1, y1, z1, 0f, 0f,
            color = color
        )
        // Left (-X)
        addQuadUVs(
            x0, y0, z0, 0f, 1f,
            x0, y0, z1, 1f, 1f,
            x0, y1, z1, 1f, 0f,
            x0, y1, z0, 0f, 0f,
            color = color
        )
        // Top (+Y) — shoulder line
        addQuadUVs(
            x0, y1, z1, 0f, 0.1f,
            x1, y1, z1, 1f, 0.1f,
            x1, y1, z0, 1f, 0f,
            x0, y1, z0, 0f, 0f,
            color = color
        )
        // Bottom (-Y)
        addQuadUVs(
            x0, y0, z0, 0f, 0.9f,
            x1, y0, z0, 1f, 0.9f,
            x1, y0, z1, 1f, 1f,
            x0, y0, z1, 0f, 1f,
            color = color
        )
    }

    fun addGroundRect(
        x0: Float, z0: Float, x1: Float, z1: Float, y: Float,
        u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
        color: Int = 0xFFFFFFFF.toInt()
    ) {
        addQuadUVs(
            x0, y, z1, u0, v1,
            x1, y, z1, u1, v1,
            x1, y, z0, u1, v0,
            x0, y, z0, u0, v0,
            color = color
        )
    }

    fun addCylinder(
        cx: Float, yBottom: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int,
        color: Int
    ) {
        val yTop = yBottom + height
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val bx0 = cx + c0 * radiusBottom; val bz0 = cz + s0 * radiusBottom
            val bx1 = cx + c1 * radiusBottom; val bz1 = cz + s1 * radiusBottom
            val tx0 = cx + c0 * radiusTop; val tz0 = cz + s0 * radiusTop
            val tx1 = cx + c1 * radiusTop; val tz1 = cz + s1 * radiusTop
            addQuad(bx0, yBottom, bz0, bx1, yBottom, bz1, tx1, yTop, tz1, tx0, yTop, tz0, color = color)
        }
        // Top cap
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val tx0 = cx + cos(a0).toFloat() * radiusTop
            val tz0 = cz + sin(a0).toFloat() * radiusTop
            val tx1 = cx + cos(a1).toFloat() * radiusTop
            val tz1 = cz + sin(a1).toFloat() * radiusTop
            vertex(cx, yTop, cz, 0f, 1f, 0f, 0.5f, 0.5f, color)
            vertex(tx1, yTop, tz1, 0f, 1f, 0f, 0.5f, 0.5f, color)
            vertex(tx0, yTop, tz0, 0f, 1f, 0f, 0.5f, 0.5f, color)
        }
    }

    fun addSphere(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        latSteps: Int = 6, lonSteps: Int = 8,
        color: Int
    ) {
        for (i in 0 until latSteps) {
            val t0 = (i.toDouble() / latSteps - 0.5) * PI
            val t1 = ((i + 1).toDouble() / latSteps - 0.5) * PI
            val yt0 = sin(t0).toFloat(); val rt0 = cos(t0).toFloat()
            val yt1 = sin(t1).toFloat(); val rt1 = cos(t1).toFloat()
            for (j in 0 until lonSteps) {
                val p0 = (j.toDouble() / lonSteps) * 2.0 * PI
                val p1 = ((j + 1).toDouble() / lonSteps) * 2.0 * PI
                val x00 = cx + rx * rt0 * cos(p0).toFloat()
                val y00 = cy + ry * yt0
                val z00 = cz + rz * rt0 * sin(p0).toFloat()

                val x10 = cx + rx * rt0 * cos(p1).toFloat()
                val y10 = cy + ry * yt0
                val z10 = cz + rz * rt0 * sin(p1).toFloat()

                val x11 = cx + rx * rt1 * cos(p1).toFloat()
                val y11 = cy + ry * yt1
                val z11 = cz + rz * rt1 * sin(p1).toFloat()

                val x01 = cx + rx * rt1 * cos(p0).toFloat()
                val y01 = cy + ry * yt1
                val z01 = cz + rz * rt1 * sin(p0).toFloat()

                val u0 = j.toFloat() / lonSteps
                val u1 = (j + 1).toFloat() / lonSteps
                val v0 = 1f - i.toFloat() / latSteps
                val v1 = 1f - (i + 1).toFloat() / latSteps
                val shade = 0.85f + 0.15f * ((yt0 + yt1) * 0.5f + 1f) * 0.5f
                addQuadUVs(
                    x00, y00, z00, u0, v0,
                    x10, y10, z10, u1, v0,
                    x11, y11, z11, u1, v1,
                    x01, y01, z01, u0, v1,
                    color = shadeColor(color, shade)
                )
            }
        }
    }

    fun addSlopedRoofPanel(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        thickness: Float,
        topColor: Int,
        sideColor: Int
    ) {
        addQuad(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, color = topColor)
        addQuad(x3, y3 - thickness, z3, x2, y2 - thickness, z2, x1, y1 - thickness, z1, x0, y0 - thickness, z0, color = sideColor)
        // Fascia edges
        addQuad(x0, y0 - thickness, z0, x1, y1 - thickness, z1, x1, y1, z1, x0, y0, z0, color = sideColor)
        addQuad(x1, y1 - thickness, z1, x2, y2 - thickness, z2, x2, y2, z2, x1, y1, z1, color = sideColor)
        addQuad(x2, y2 - thickness, z2, x3, y3 - thickness, z3, x3, y3, z3, x2, y2, z2, color = sideColor)
        addQuad(x3, y3 - thickness, z3, x0, y0 - thickness, z0, x0, y0, z0, x3, y3, z3, color = sideColor)
    }

    fun addTree(cx: Float, cz: Float, scale: Float, tintVariant: Int) {
        val greens = intArrayOf(
            0xFF2D6A35.toInt(),
            0xFF397C3A.toInt(),
            0xFF478A3E.toInt(),
            0xFF265C30.toInt()
        )
        val c1 = greens[tintVariant % greens.size]
        val c2 = greens[(tintVariant + 1) % greens.size]
        val c3 = shadeColor(c1, 1.15f)
        // Soft ground shadow disc
        addGroundRect(
            cx - 4.2f * scale, cz - 4.2f * scale,
            cx + 5.2f * scale, cz + 4.8f * scale,
            y = 0.04f,
            color = 0x55000000
        )
        addCylinder(cx, 0f, cz, 0.55f * scale, 0.35f * scale, 4.2f * scale, 6, 0xFF5D4037.toInt())
        addSphere(cx, 5.5f * scale, cz, 3.6f * scale, 2.8f * scale, 3.6f * scale, 5, 7, c1)
        addSphere(cx + 1.4f * scale, 6.2f * scale, cz - 0.8f * scale, 2.6f * scale, 2.2f * scale, 2.5f * scale, 4, 6, c2)
        addSphere(cx - 1.2f * scale, 6.6f * scale, cz + 0.9f * scale, 2.2f * scale, 1.9f * scale, 2.2f * scale, 4, 6, c3)
    }

    fun addStandWithBacking(
        innerX0: Float, innerZ0: Float,
        innerX1: Float, innerZ1: Float,
        outDirX: Float, outDirZ: Float,
        baseHeight: Float, topHeight: Float, depth: Float,
        faceColor: Int = 0xFFFFFFFF.toInt(),
        backColor: Int = 0xFF2A3B55.toInt()
    ) {
        val len = hypot(outDirX, outDirZ).coerceAtLeast(1e-4f)
        val dx = outDirX / len
        val dz = outDirZ / len
        val outerX0 = innerX0 + dx * depth
        val outerZ0 = innerZ0 + dz * depth
        val outerX1 = innerX1 + dx * depth
        val outerZ1 = innerZ1 + dz * depth

        // Textured stepped bleacher slope facing pitch
        addQuadUVs(
            innerX0, baseHeight, innerZ0, 0f, 1f,
            innerX1, baseHeight, innerZ1, 1f, 1f,
            outerX1, topHeight, outerZ1, 1f, 0f,
            outerX0, topHeight, outerZ0, 0f, 0f,
            color = faceColor
        )
        // Back wall
        addQuad(
            outerX1, 0f, outerZ1,
            outerX0, 0f, outerZ0,
            outerX0, topHeight, outerZ0,
            outerX1, topHeight, outerZ1,
            color = shadeColor(backColor, 0.85f)
        )
        // Front low parapet
        addQuad(
            innerX0, 0f, innerZ0,
            innerX1, 0f, innerZ1,
            innerX1, baseHeight, innerZ1,
            innerX0, baseHeight, innerZ0,
            color = 0xFFCBD5E1.toInt()
        )
        // Side caps
        addQuad(
            innerX0, 0f, innerZ0,
            outerX0, 0f, outerZ0,
            outerX0, topHeight, outerZ0,
            innerX0, baseHeight, innerZ0,
            color = backColor
        )
        addQuad(
            outerX1, 0f, outerZ1,
            innerX1, 0f, innerZ1,
            innerX1, baseHeight, innerZ1,
            outerX1, topHeight, outerZ1,
            color = backColor
        )
    }

    fun build(): VertexData {
        return VertexData(data.copyOf(count * VertexData.STRIDE_FLOATS), count)
    }

    companion object {
        fun shadeColor(argb: Int, factor: Float): Int {
            val a = (argb ushr 24) and 0xFF
            val r = (((argb ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val g = (((argb ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
            return (a shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
}

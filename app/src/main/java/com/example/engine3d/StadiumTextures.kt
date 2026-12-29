package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils

object StadiumTextures {

    fun uploadTexture(bitmap: Bitmap, repeat: Boolean = false): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return texId
    }

    fun deleteTexture(id: Int) {
        if (id != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(id), 0)
        }
    }

    /**
     * Generates the iconic Estadio Bautista Gargantini pitch grass texture
     * that visually upgrades across levels 1..4.
     */
    fun createPitchBitmap(level: Int): Bitmap {
        val w = 1024
        val h = 640
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Outer grass apron around lines
        val apronColor = when (level) {
            1 -> Color.rgb(74, 114, 48)
            2 -> Color.rgb(52, 118, 46)
            3 -> Color.rgb(34, 118, 52)
            else -> Color.rgb(24, 126, 56)
        }
        c.drawColor(apronColor)

        val marginX = 48f
        val marginY = 42f
        val pitchRect = RectF(marginX, marginY, w - marginX, h - marginY)

        // Alternating mowed turf stripes with subtle directional sheen gradient
        val stripeCount = when (level) {
            1 -> 14
            2 -> 18
            3 -> 20
            else -> 22
        }
        val (lightGreen, darkGreen) = when (level) {
            1 -> Color.rgb(104, 152, 54) to Color.rgb(78, 122, 42)
            2 -> Color.rgb(78, 156, 52) to Color.rgb(54, 126, 38)
            3 -> Color.rgb(46, 162, 62) to Color.rgb(30, 130, 48)
            else -> Color.rgb(34, 176, 72) to Color.rgb(20, 138, 54)
        }
        val sw = pitchRect.width() / stripeCount
        for (i in 0 until stripeCount) {
            val left = pitchRect.left + i * sw
            val right = left + sw + 1f
            val baseCol = if (i % 2 == 0) lightGreen else darkGreen
            val highlightCol = Color.rgb(
                (Color.red(baseCol) + 12).coerceAtMost(255),
                (Color.green(baseCol) + 14).coerceAtMost(255),
                (Color.blue(baseCol) + 8).coerceAtMost(255)
            )
            paint.shader = LinearGradient(
                left, pitchRect.top, left, pitchRect.bottom,
                intArrayOf(baseCol, highlightCol, baseCol),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(left, pitchRect.top, right, pitchRect.bottom, paint)
        }
        paint.shader = null

        // Cross-checkered faint pattern on level 2+ for broadcast realism
        if (level >= 2) {
            val rows = 10
            val rh = pitchRect.height() / rows
            paint.color = Color.argb(if (level >= 3) 22 else 14, 255, 255, 255)
            for (r in 0 until rows step 2) {
                c.drawRect(pitchRect.left, pitchRect.top + r * rh, pitchRect.right, pitchRect.top + (r + 1) * rh, paint)
            }
        }

        // Subtle grass micro-texture streaks so the pitch feels rich and natural close up
        val grainRng = kotlin.random.Random(191301 + level)
        paint.strokeWidth = 2f
        for (g in 0 until 1400) {
            val gx = pitchRect.left + grainRng.nextFloat() * pitchRect.width()
            val gy = pitchRect.top + grainRng.nextFloat() * pitchRect.height()
            paint.color = if (g % 2 == 0) Color.argb(14, 225, 255, 195) else Color.argb(16, 12, 48, 18)
            c.drawLine(gx, gy, gx + 4f + grainRng.nextFloat() * 6f, gy + (grainRng.nextFloat() - 0.5f) * 2f, paint)
        }

        // Soft sunlit sheen across center pitch
        paint.shader = android.graphics.RadialGradient(
            w * 0.48f, h * 0.46f, w * 0.48f,
            intArrayOf(Color.argb(26, 255, 250, 210), Color.argb(0, 255, 250, 210)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(pitchRect, paint)
        paint.shader = null

        // Subtle wear in goal mouths only at level 1
        if (level == 1) {
            paint.color = Color.argb(42, 138, 124, 68)
            c.drawOval(RectF(marginX, h * 0.37f, marginX + 86f, h * 0.63f), paint)
            c.drawOval(RectF(w - marginX - 86f, h * 0.37f, w - marginX, h * 0.63f), paint)
        }

        // Crisp white pitch markings
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (level == 1) 215 else 248, 250, 252, 255)
            style = Paint.Style.STROKE
            strokeWidth = if (level >= 3) 6.5f else 5.5f
        }
        c.drawRect(pitchRect, linePaint)
        // Halfway line
        c.drawLine(w / 2f, pitchRect.top, w / 2f, pitchRect.bottom, linePaint)
        // Center circle & spot
        c.drawCircle(w / 2f, h / 2f, 78f, linePaint)
        linePaint.style = Paint.Style.FILL
        c.drawCircle(w / 2f, h / 2f, 6f, linePaint)
        linePaint.style = Paint.Style.STROKE

        // Left & right penalty boxes
        val penW = 148f
        val penH = 316f
        val sixW = 54f
        val sixH = 152f
        val midY = h / 2f
        // Left
        c.drawRect(pitchRect.left, midY - penH / 2, pitchRect.left + penW, midY + penH / 2, linePaint)
        c.drawRect(pitchRect.left, midY - sixH / 2, pitchRect.left + sixW, midY + sixH / 2, linePaint)
        c.drawArc(
            RectF(pitchRect.left + 44f, midY - 72f, pitchRect.left + 190f, midY + 72f),
            -52f, 104f, false, linePaint
        )
        // Right
        c.drawRect(pitchRect.right - penW, midY - penH / 2, pitchRect.right, midY + penH / 2, linePaint)
        c.drawRect(pitchRect.right - sixW, midY - sixH / 2, pitchRect.right, midY + sixH / 2, linePaint)
        c.drawArc(
            RectF(pitchRect.right - 190f, midY - 72f, pitchRect.right - 44f, midY + 72f),
            128f, 104f, false, linePaint
        )
        // Penalty spots
        linePaint.style = Paint.Style.FILL
        c.drawCircle(pitchRect.left + 104f, midY, 5f, linePaint)
        c.drawCircle(pitchRect.right - 104f, midY, 5f, linePaint)
        linePaint.style = Paint.Style.STROKE
        // Corner arcs
        c.drawArc(RectF(pitchRect.left - 14f, pitchRect.top - 14f, pitchRect.left + 14f, pitchRect.top + 14f), 0f, 90f, false, linePaint)
        c.drawArc(RectF(pitchRect.right - 14f, pitchRect.top - 14f, pitchRect.right + 14f, pitchRect.top + 14f), 90f, 90f, false, linePaint)
        c.drawArc(RectF(pitchRect.left - 14f, pitchRect.bottom - 14f, pitchRect.left + 14f, pitchRect.bottom + 14f), 270f, 90f, false, linePaint)
        c.drawArc(RectF(pitchRect.right - 14f, pitchRect.bottom - 14f, pitchRect.right + 14f, pitchRect.bottom + 14f), 180f, 90f, false, linePaint)

        // Subtle technical area & perimeter border
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.argb(170, 220, 232, 245)
        c.drawRect(marginX - 24f, marginY - 22f, w - marginX + 24f, h - marginY + 22f, paint)

        return bmp
    }

    /**
     * Iconic North Grandstand: "ESTADIO BAUTISTA GARGANTINI" + giant white "CSIR 1913"
     * across deep navy/slate concrete bleachers matching the user's photo!
     */
    fun createNorthStandBitmap(): Bitmap {
        val w = 1024
        val h = 384
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Deep slate-navy concrete base gradient
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(24, 38, 66),
            Color.rgb(44, 62, 94),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Horizontal bleacher step lines
        val steps = 28
        val stepH = h.toFloat() / steps
        for (i in 0 until steps) {
            p.color = if (i % 2 == 0) Color.argb(55, 10, 18, 34) else Color.argb(38, 175, 198, 230)
            c.drawRect(0f, i * stepH, w.toFloat(), i * stepH + stepH * 0.42f, p)
        }

        // Top fascia white accent bar
        p.color = Color.rgb(230, 236, 246)
        c.drawRect(0f, 0f, w.toFloat(), 26f, p)
        // Bottom white parapet edge
        p.color = Color.rgb(218, 226, 238)
        c.drawRect(0f, h - 22f, w.toFloat(), h.toFloat(), p)

        // Small header text "ESTADIO BAUTISTA GARGANTINI"
        p.color = Color.argb(235, 242, 246, 255)
        p.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 36f
        p.letterSpacing = 0.08f
        c.drawText("ESTADIO BAUTISTA GARGANTINI", w / 2f, 96f, p)

        // Iconic huge painted "CSIR 1913" across the tiered steps
        p.textSize = 158f
        p.letterSpacing = 0.04f
        p.color = Color.argb(235, 246, 249, 255)
        c.drawText("CSIR  1913", w / 2f, 272f, p)

        // Re-overlay faint concrete step crevices across the letters so they look authentically painted!
        for (i in 0 until steps) {
            p.color = Color.argb(52, 16, 28, 52)
            c.drawRect(0f, i * stepH, w.toFloat(), i * stepH + 3.5f, p)
        }

        // Vertical aisle stairways
        p.color = Color.argb(120, 210, 222, 238)
        val aisles = floatArrayOf(128f, 320f, 512f, 704f, 896f)
        for (ax in aisles) {
            c.drawRect(ax - 7f, 28f, ax + 7f, h - 22f, p)
        }
        return bmp
    }

    /**
     * Exact recreation of the iconic East End grandstand ("Popular del Escudo"):
     * deep marine-blue concrete bleachers, dark lower entrance gates, clean navy top coping,
     * and the full-height white concentric double-ring with interlocked S-I-R monogram.
     */
    fun createEastCrestBitmap(): Bitmap {
        val w = 1024
        val h = 440
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Authentic deep navy-blue painted concrete base matching the photo
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(20, 44, 82),
            Color.rgb(28, 52, 88),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Subtle weathered concrete tonal variation across bays
        p.color = Color.argb(18, 220, 232, 250)
        for (bay in 0 until 12) {
            if (bay % 2 == 0) {
                val bx = bay * (w / 12f)
                c.drawRect(bx, 0f, bx + (w / 12f) * 0.65f, h.toFloat(), p)
            }
        }

        // Clean horizontal concrete bleacher step bands
        val steps = 28
        val stepH = (h - 56f) / steps
        for (i in 0 until steps) {
            val y = 24f + i * stepH
            p.color = Color.argb(52, 8, 16, 34)
            c.drawRect(0f, y, w.toFloat(), y + stepH * 0.28f, p)
            p.color = Color.argb(26, 130, 160, 206)
            c.drawRect(0f, y + stepH * 0.3f, w.toFloat(), y + stepH * 0.52f, p)
        }

        // Dark vertical section expansion seams / aisle shadows
        p.color = Color.argb(62, 10, 20, 40)
        val seamCount = 10
        for (i in 1 until seamCount) {
            val sx = i * (w.toFloat() / seamCount)
            c.drawRect(sx - 2f, 22f, sx + 2f, h - 32f, p)
        }

        // Solid navy top coping band (NO white stripe at top — matches photo!)
        p.color = Color.rgb(18, 38, 72)
        c.drawRect(0f, 0f, w.toFloat(), 26f, p)
        p.color = Color.argb(40, 160, 185, 220)
        c.drawRect(0f, 24f, w.toFloat(), 27f, p)

        // Bottom dark recessed rectangular access tunnels / vomitories along lower rows
        val gateY = h - 78f
        val gateH = 42f
        val gatePositions = floatArrayOf(130f, 255f, 380f, 644f, 769f, 894f)
        for (gx in gatePositions) {
            p.color = Color.rgb(12, 22, 42)
            c.drawRect(gx - 38f, gateY, gx + 38f, gateY + gateH, p)
            p.color = Color.argb(55, 80, 110, 155)
            c.drawRect(gx - 38f, gateY - 3f, gx + 38f, gateY, p)
        }

        // Low front navy parapet wall
        p.color = Color.rgb(22, 44, 80)
        c.drawRect(0f, h - 34f, w.toFloat(), h.toFloat(), p)

        // === EXACT CSIR INTERLOCKED DOUBLE-RING CREST ===
        val cx = w / 2f
        val cy = h * 0.50f
        val white = Color.rgb(246, 248, 252)
        val navy = Color.rgb(22, 46, 84)

        // Outer full thick white ring ("C" / outer emblem border)
        val outerR = 192f
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.BUTT
        p.color = white
        p.strokeWidth = 28f
        // Leave a subtle authentic upper-right/right-side opening for the stylized "C" feel
        c.drawArc(
            RectF(cx - outerR, cy - outerR, cx + outerR, cy + outerR),
            -28f, 336f, false, p
        )
        // Small crisp outer continuation arc bridging top neatly like the photo's double circle
        p.strokeWidth = 20f
        c.drawArc(
            RectF(cx - outerR, cy - outerR, cx + outerR, cy + outerR),
            -52f, 28f, false, p
        )

        // Inner concentric white ring
        val innerR = 142f
        p.strokeWidth = 22f
        c.drawArc(
            RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR),
            -18f, 344f, false, p
        )

        // Subtle navy halo inside inner ring to keep interlocked letters razor sharp
        p.style = Paint.Style.FILL
        p.color = navy
        c.drawCircle(cx, cy, innerR - 14f, p)

        // 1) Central bold white 'I' pillar (dead center, vertical with top/bottom serifs)
        p.color = white
        p.style = Paint.Style.FILL
        val iHalfW = 19f
        val iTop = cy - 98f
        val iBot = cy + 98f
        c.drawRect(cx - iHalfW, iTop, cx + iHalfW, iBot, p)
        // Top & bottom serifs on 'I'
        c.drawRect(cx - 42f, iTop, cx + 42f, iTop + 20f, p)
        c.drawRect(cx - 42f, iBot - 20f, cx + 42f, iBot, p)

        // 2) Interlocked bold 'S' sweeping around the left & center of the 'I'
        p.style = Paint.Style.STROKE
        p.strokeWidth = 26f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        // Thin navy outline cutout first for clean authentic overlap
        p.color = navy
        val sPath = Path().apply {
            moveTo(cx + 22f, cy - 72f)
            cubicTo(cx - 72f, cy - 96f, cx - 98f, cy - 12f, cx - 10f, cy + 4f)
            cubicTo(cx + 76f, cy + 18f, cx + 52f, cy + 98f, cx - 64f, cy + 72f)
        }
        p.strokeWidth = 36f
        c.drawPath(sPath, p)
        p.color = white
        p.strokeWidth = 25f
        c.drawPath(sPath, p)

        // 3) Interlocked bold 'R' attached to right of 'I' with crisp loop & diagonal leg
        val rPath = Path().apply {
            moveTo(cx + 20f, cy - 68f)
            lineTo(cx + 66f, cy - 68f)
            cubicTo(cx + 114f, cy - 68f, cx + 116f, cy - 4f, cx + 62f, cy - 2f)
            lineTo(cx + 22f, cy - 2f)
            moveTo(cx + 58f, cy - 2f)
            lineTo(cx + 106f, cy + 74f)
        }
        p.color = navy
        p.strokeWidth = 35f
        c.drawPath(rPath, p)
        p.color = white
        p.strokeWidth = 24f
        c.drawPath(rPath, p)

        // Vertical stem of 'R' cleanly integrated right next to central 'I'
        p.style = Paint.Style.FILL
        c.drawRect(cx + 14f, cy - 76f, cx + 38f, cy + 76f, p)

        // Subtle dark step-shadow lines across the white paint so it sits authentically on the concrete steps!
        for (i in 0 until steps) {
            val y = 24f + i * stepH
            p.color = Color.argb(46, 12, 24, 48)
            c.drawRect(0f, y, w.toFloat(), y + 2.8f, p)
        }

        // Subtle bottom ground weathering
        p.color = Color.argb(58, 8, 16, 30)
        c.drawRect(0f, h - 18f, w.toFloat(), h.toFloat(), p)

        return bmp
    }

    /**
     * Expandable West End stand texture ("LA LEPRA" / "LA CATEDRAL").
     */
    fun createWestStandBitmap(): Bitmap {
        val w = 768
        val h = 320
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(26, 44, 78),
            Color.rgb(48, 70, 108),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        val steps = 20
        val stepH = h.toFloat() / steps
        for (i in 0 until steps) {
            p.color = if (i % 2 == 0) Color.argb(50, 8, 16, 30) else Color.argb(38, 180, 200, 230)
            c.drawRect(0f, i * stepH, w.toFloat(), i * stepH + stepH * 0.42f, p)
        }
        p.color = Color.argb(230, 242, 247, 255)
        p.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 92f
        p.letterSpacing = 0.05f
        c.drawText("LA CATEDRAL", w / 2f, h * 0.62f, p)
        for (i in 0 until steps) {
            p.color = Color.argb(46, 14, 24, 44)
            c.drawRect(0f, i * stepH, w.toFloat(), i * stepH + 3f, p)
        }
        p.color = Color.rgb(225, 233, 245)
        c.drawRect(0f, 0f, w.toFloat(), 16f, p)
        c.drawRect(0f, h - 14f, w.toFloat(), h.toFloat(), p)
        return bmp
    }

    /**
     * Corrugated white/blue stadium roof & South Platea base.
     */
    fun createPlateaSeatsBitmap(): Bitmap {
        val w = 1024
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(20, 38, 70))
        val rows = 14
        val rh = h.toFloat() / rows
        for (r in 0 until rows) {
            p.color = if (r % 3 == 0) Color.rgb(220, 230, 245) else Color.rgb(34, 78, 152)
            c.drawRect(0f, r * rh + 2f, w.toFloat(), (r + 1) * rh - 3f, p)
        }
        p.color = Color.argb(140, 12, 22, 42)
        for (ax in intArrayOf(180, 390, 634, 844)) {
            c.drawRect(ax - 8f, 0f, ax + 8f, h.toFloat(), p)
        }
        return bmp
    }

    /**
     * Surrounding Parque General San Martín lawn, access avenue, parking lot & plaza.
     */
    fun createGroundBitmap(commercialLevel: Int): Bitmap {
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Warm Mendoza park grass base
        c.drawColor(Color.rgb(72, 108, 48))

        // Subtle organic park lawn tonal patches
        p.color = Color.rgb(86, 122, 54)
        c.drawOval(RectF(60f, 520f, 440f, 920f), p)
        c.drawOval(RectF(580f, 80f, 960f, 420f), p)
        p.color = Color.rgb(62, 94, 42)
        c.drawOval(RectF(120f, 100f, 460f, 380f), p)

        // Stadium concrete apron / concourse ring around center
        p.color = Color.rgb(154, 166, 182)
        c.drawRect(220f, 290f, 804f, 710f, p)
        p.color = Color.rgb(122, 134, 152)
        c.drawRect(245f, 315f, 779f, 685f, p)

        // Iconic South parking & access avenue (bottom-right like in the photo!)
        p.color = Color.rgb(126, 142, 168)
        c.drawRect(240f, 670f, 880f, 890f, p)
        p.color = Color.rgb(92, 108, 134)
        c.drawRect(240f, 720f, 880f, 790f, p)

        // Parking stall markings
        p.color = Color.argb(180, 232, 238, 248)
        p.strokeWidth = 3f
        val stalls = 14 + commercialLevel * 2
        for (i in 0 until stalls) {
            val sx = 280f + i * 36f
            c.drawLine(sx, 798f, sx, 845f, p)
        }

        // West diagonal access road
        p.color = Color.rgb(142, 152, 168)
        c.drawRect(0f, 660f, 280f, 720f, p)
        // North neighborhood street
        p.color = Color.rgb(138, 144, 154)
        c.drawRect(0f, 190f, 520f, 235f, p)

        // Commercial plaza paving bonus
        if (commercialLevel >= 2) {
            p.color = Color.rgb(186, 196, 210)
            c.drawRoundRect(RectF(280f, 700f, 680f, 750f), 12f, 12f, p)
            p.color = Color.rgb(24, 62, 128)
            c.drawRect(310f, 712f, 650f, 722f, p)
        }

        return bmp
    }

    /**
     * Auxiliary training pitch texture (right side behind East stand).
     */
    fun createMiniPitchBitmap(): Bitmap {
        val w = 256
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(54, 142, 58))
        for (i in 0 until 8) {
            p.color = if (i % 2 == 0) Color.rgb(68, 156, 66) else Color.rgb(48, 134, 52)
            c.drawRect(i * (w / 8f), 0f, (i + 1) * (w / 8f) + 1f, h.toFloat(), p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.argb(230, 250, 252, 255)
        c.drawRect(14f, 12f, w - 14f, h - 12f, p)
        c.drawLine(w / 2f, 12f, w / 2f, h - 12f, p)
        c.drawCircle(w / 2f, h / 2f, 22f, p)
        return bmp
    }

    private fun drawMiniCsirCrest(c: Canvas, cx: Float, cy: Float, radius: Float, bg: Int, fg: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL
        p.color = bg
        c.drawCircle(cx, cy, radius, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = radius * 0.16f
        p.color = fg
        c.drawCircle(cx, cy, radius * 0.84f, p)
        p.strokeWidth = radius * 0.1f
        c.drawCircle(cx, cy, radius * 0.56f, p)
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
        p.textSize = radius * 0.72f
        c.drawText("IR", cx, cy + radius * 0.26f, p)
    }

    /**
     * Top parapet banner row matching the photo: LA SUB 17 · BARRIO CACIQUE · 88 DE ABRIL.
     */
    fun createTopBannersBitmap(): Bitmap {
        val w = 1024
        val h = 112
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER

        // 1) Far left: "LA SUB 17" navy banner with CSIR crest
        val subRect = RectF(108f, 18f, 304f, 104f)
        p.color = Color.rgb(16, 32, 62)
        c.drawRect(subRect, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Color.rgb(220, 232, 248)
        c.drawRect(subRect, p)
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        p.textSize = 31f
        c.drawText("LA SUB 17", 184f, 72f, p)
        drawMiniCsirCrest(c, 276f, 61f, 22f, Color.rgb(16, 36, 72), Color.WHITE)

        // 2) Center-right: "BARRIO CACIQUE" bright royal blue banner
        val cacRect = RectF(560f, 14f, 816f, 104f)
        p.color = Color.rgb(20, 86, 178)
        c.drawRect(cacRect, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = Color.rgb(235, 244, 255)
        c.drawRect(cacRect, p)
        p.style = Paint.Style.FILL
        drawMiniCsirCrest(c, 596f, 59f, 22f, Color.rgb(12, 42, 94), Color.WHITE)
        p.color = Color.WHITE
        p.textSize = 27f
        c.drawText("BARRIO CACIQUE", 714f, 58f, p)
        p.color = Color.rgb(190, 226, 255)
        p.textSize = 13f
        c.drawText("LA LEALTAD NO SE NEGOCIA", 714f, 82f, p)

        // 3) Far right: "88 DE ABRIL" white/teal banner
        val abrRect = RectF(852f, 20f, 1018f, 104f)
        p.color = Color.rgb(238, 246, 244)
        c.drawRect(abrRect, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = Color.rgb(38, 128, 108)
        c.drawRect(abrRect, p)
        p.style = Paint.Style.FILL; p.color = Color.rgb(22, 92, 82)
        p.textSize = 31f
        c.drawText("88 DE ABR", 935f, 72f, p)

        return bmp
    }

    /**
     * Upper hanging cloth banner: "LOS CAUDILLOS DEL PARQUE" (white with navy Gothic lettering & crests).
     */
    fun createUpperBannerBitmap(): Bitmap {
        val w = 1024
        val h = 112
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(246, 249, 255),
            Color.rgb(222, 232, 246),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Subtle cloth fold shadows
        for (x in 64 until w step 128) {
            p.color = Color.argb(26, 24, 52, 96)
            c.drawRect(x.toFloat(), 0f, (x + 22).toFloat(), h.toFloat(), p)
        }

        // Blue border stripes top & bottom
        p.color = Color.rgb(26, 78, 168)
        c.drawRect(0f, 0f, w.toFloat(), 11f, p)
        c.drawRect(0f, h - 11f, w.toFloat(), h.toFloat(), p)

        // Left & right club emblems
        drawMiniCsirCrest(c, 58f, h / 2f, 34f, Color.rgb(16, 44, 96), Color.WHITE)
        drawMiniCsirCrest(c, w - 58f, h / 2f, 32f, Color.rgb(240, 198, 56), Color.rgb(18, 44, 92))

        // Bold lettering
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        p.textSize = 55f
        p.letterSpacing = 0.04f
        p.color = Color.rgb(16, 42, 92)
        c.drawText("LOS CAUDILLOS DEL PARQUE", w / 2f, 75f, p)

        return bmp
    }

    /**
     * Middle hanging banner: "MENDOZA [escudo] ARGENTINA".
     */
    fun createMiddleBannerBitmap(): Bitmap {
        val w = 896
        val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = Color.rgb(244, 248, 255)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        // Sky-blue top & bottom bands
        p.color = Color.rgb(44, 132, 208)
        c.drawRect(0f, 0f, w.toFloat(), 10f, p)
        c.drawRect(0f, h - 10f, w.toFloat(), h.toFloat(), p)

        // Subtle folds
        for (x in 72 until w step 112) {
            p.color = Color.argb(22, 20, 48, 92)
            c.drawRect(x.toFloat(), 0f, (x + 18).toFloat(), h.toFloat(), p)
        }

        drawMiniCsirCrest(c, w / 2f, h / 2f, 30f, Color.rgb(22, 68, 132), Color.WHITE)

        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        p.textSize = 52f
        p.color = Color.rgb(14, 42, 92)
        c.drawText("MENDOZA", w * 0.24f, 66f, p)
        c.drawText("ARGENTINA", w * 0.76f, 66f, p)

        return bmp
    }

    /**
     * Massive lower fence banner stretched right behind the goal: "LOS CAUDILLOS DEL PARQUE".
     */
    fun createLowerFenceBannerBitmap(): Bitmap {
        val w = 1024
        val h = 116
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(10, 26, 56),
            Color.rgb(18, 56, 108),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Bright cyan top & bottom trim border
        p.color = Color.rgb(34, 178, 224)
        c.drawRect(0f, 0f, w.toFloat(), 8f, p)
        c.drawRect(0f, h - 8f, w.toFloat(), h.toFloat(), p)

        // Left & right emblems
        drawMiniCsirCrest(c, 52f, h / 2f, 34f, Color.rgb(12, 34, 72), Color.WHITE)
        drawMiniCsirCrest(c, w - 48f, h / 2f, 28f, Color.rgb(22, 68, 56), Color.rgb(240, 212, 72))

        // Block cyan-outlined white lettering across full fence width
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
        p.textSize = 62f
        p.letterSpacing = 0.02f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 9f
        p.color = Color.rgb(28, 168, 216)
        c.drawText("LOS CAUDILLOS DEL PARQUE", w / 2f + 4f, 80f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(244, 250, 255)
        c.drawText("LOS CAUDILLOS DEL PARQUE", w / 2f + 4f, 80f, p)

        return bmp
    }

    /**
     * Three small square hanging trapos mounted on the upper fence behind the goal.
     */
    fun createMiniFenceTraposBitmap(): Bitmap {
        val w = 384
        val h = 112
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textAlign = Paint.Align.CENTER

        // Left square flag (blue emblem)
        p.color = Color.rgb(24, 96, 178)
        c.drawRect(14f, 12f, 108f, 100f, p)
        drawMiniCsirCrest(c, 61f, 56f, 26f, Color.rgb(14, 42, 86), Color.WHITE)

        // Center square flag (white L.E.P.R. 1913)
        p.color = Color.rgb(244, 247, 252)
        c.drawRect(142f, 12f, 242f, 100f, p)
        p.color = Color.rgb(16, 40, 82)
        p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        p.textSize = 22f
        c.drawText("L.E.P.R.", 192f, 54f, p)
        p.textSize = 18f
        c.drawText("1913", 192f, 80f, p)

        // Right square flag (white/blue tribute flag)
        p.color = Color.rgb(236, 244, 255)
        c.drawRect(276f, 12f, 370f, 100f, p)
        p.color = Color.rgb(20, 74, 152)
        c.drawRect(276f, 12f, 370f, 28f, p)
        drawMiniCsirCrest(c, 323f, 62f, 24f, Color.rgb(18, 48, 96), Color.WHITE)

        return bmp
    }

    /**
     * Soft multi-lobed radial smoke puff mask (white RGB so vertex tint colors it vivid club blue).
     */
    fun createSmokePuffBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val lobes = listOf(
            Triple(64f, 64f, 52f),
            Triple(46f, 60f, 38f),
            Triple(82f, 58f, 38f),
            Triple(58f, 44f, 36f),
            Triple(72f, 80f, 34f)
        )
        for ((lx, ly, r) in lobes) {
            p.shader = android.graphics.RadialGradient(
                lx, ly, r,
                intArrayOf(
                    Color.argb(242, 232, 242, 255),
                    Color.argb(196, 178, 212, 255),
                    Color.argb(88, 120, 176, 255),
                    Color.argb(0, 60, 125, 255)
                ),
                floatArrayOf(0f, 0.42f, 0.78f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            c.drawCircle(lx, ly, r, p)
        }
        p.shader = null
        return bmp
    }

    /**
     * Bright core glow for burning blue flare canisters in the stands.
     */
    fun createFlareGlowBitmap(): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.RadialGradient(
            32f, 32f, 30f,
            intArrayOf(
                Color.argb(255, 230, 245, 255),
                Color.argb(240, 48, 148, 255),
                Color.argb(150, 0, 72, 255),
                Color.argb(0, 0, 32, 180)
            ),
            floatArrayOf(0f, 0.28f, 0.66f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawCircle(32f, 32f, 30f, p)
        p.shader = null
        return bmp
    }

    /**
     * Soft feathered radial ground shadow disc for realistic dynamic player & ball shadows.
     */
    fun createShadowDiscBitmap(): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.RadialGradient(
            32f, 32f, 30f,
            intArrayOf(
                Color.argb(175, 4, 12, 6),
                Color.argb(110, 4, 12, 6),
                Color.argb(30, 4, 12, 6),
                Color.argb(0, 4, 12, 6)
            ),
            floatArrayOf(0f, 0.45f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(32f, 32f, 30f, p)
        p.shader = null
        return bmp
    }

    /**
     * Classic white-and-black pentagon football texture so real rolling spin is clearly visible.
     */
    fun createFootballBitmap(): Bitmap {
        val w = 256
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(246, 248, 252))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Subtle panel seam grid
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        p.color = Color.argb(95, 110, 120, 138)
        for (x in 0..w step 32) {
            c.drawLine(x.toFloat(), 0f, x.toFloat(), h.toFloat(), p)
        }
        c.drawLine(0f, h / 2f, w.toFloat(), h / 2f, p)

        // Black pentagon patches around equator & poles
        p.style = Paint.Style.FILL
        p.color = Color.rgb(24, 28, 36)
        fun drawPentagon(cx: Float, cy: Float, r: Float) {
            val path = Path()
            for (k in 0 until 5) {
                val a = -Math.PI / 2.0 + k * (2.0 * Math.PI / 5.0)
                val px = cx + (kotlin.math.cos(a) * r).toFloat()
                val py = cy + (kotlin.math.sin(a) * r).toFloat()
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            c.drawPath(path, p)
        }
        for (i in 0 until 4) {
            drawPentagon(32f + i * 64f, h * 0.5f, 16f)
            drawPentagon(64f + i * 64f, h * 0.22f, 13f)
            drawPentagon(i * 64f + 16f, h * 0.78f, 13f)
        }
        return bmp
    }

    /**
     * Generates a crisp shirt front/back jersey texture with dorsal number.
     * - striped = false -> CSIR deep navy blue with crisp white collar/trim & white dorsal
     * - striped = true  -> Rival red-and-white vertical stripes (bastones) with outlined dorsal
     */
    fun createJerseyBitmap(
        primaryColor: Int,
        secondaryColor: Int,
        striped: Boolean,
        number: Int,
        isKeeper: Boolean
    ): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        c.drawColor(primaryColor)

        if (striped && !isKeeper) {
            // Classic red-and-white vertical bastones (ATM)
            val stripeW = size / 7f
            p.color = secondaryColor
            for (i in 0 until 7 step 2) {
                c.drawRect(i * stripeW, 0f, (i + 1) * stripeW, size.toFloat(), p)
            }
            // Subtle side seam trim
            p.color = primaryColor
            c.drawRect(0f, 0f, 6f, size.toFloat(), p)
            c.drawRect(size - 6f, 0f, size.toFloat(), size.toFloat(), p)
        } else {
            // Solid jersey with crisp trim (CSIR dark navy with white collar/side stripes)
            p.color = secondaryColor
            c.drawRect(0f, 0f, size.toFloat(), 14f, p) // White collar band
            c.drawRect(0f, 0f, 9f, size.toFloat(), p) // Left vertical white accent
            c.drawRect(size - 9f, 0f, size.toFloat(), size.toFloat(), p) // Right vertical white accent
            p.color = Color.argb(65, 255, 255, 255)
            c.drawRect(0f, size - 10f, size.toFloat(), size.toFloat(), p)
        }

        // Subtle torso shading fold
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            Color.argb(26, 255, 255, 255),
            Color.argb(38, 0, 0, 0),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null

        // Bold dorsal number in center of torso (with contrasting badge backing on striped kits)
        val numText = number.toString()
        p.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSize = if (numText.length >= 2) 58f else 66f

        if (striped && !isKeeper) {
            p.color = Color.argb(220, 18, 22, 30)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 9f
            c.drawText(numText, size * 0.5f, size * 0.72f, p)
            p.style = Paint.Style.FILL
            p.color = Color.WHITE
            c.drawText(numText, size * 0.5f, size * 0.72f, p)
        } else if (isKeeper) {
            p.style = Paint.Style.FILL
            p.color = Color.rgb(18, 28, 42)
            c.drawText(numText, size * 0.5f, size * 0.72f, p)
        } else {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 5f
            p.color = Color.rgb(8, 22, 52)
            c.drawText(numText, size * 0.5f, size * 0.72f, p)
            p.style = Paint.Style.FILL
            p.color = secondaryColor
            c.drawText(numText, size * 0.5f, size * 0.72f, p)
        }

        // Top club crest emblem dot hint on upper chest
        p.style = Paint.Style.FILL
        p.color = if (isKeeper) Color.rgb(16, 28, 48) else if (primaryColor == Color.WHITE) secondaryColor else Color.WHITE
        c.drawCircle(size * 0.5f, 24f, 6f, p)
        p.color = if (striped) primaryColor else if (primaryColor == Color.WHITE) Color.WHITE else Color.rgb(30, 64, 175)
        c.drawCircle(size * 0.5f, 24f, 3.5f, p)

        return bmp
    }

    /**
     * Giant match-day cloth telón spanning the North Stand ("CSIR 1913"):
     * deep royal-navy fabric with natural vertical drape folds and bold white
     * condensed uppercase "INDEPENDIENTE RIVADAVIA" matching the user's photo.
     */
    fun createNorthTelonBitmap(): Bitmap {
        val w = 2048
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Deep royal-navy cloth base matching the real Gargantini banner
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(12, 34, 88),
            Color.rgb(18, 48, 118),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Subtle horizontal weave lines
        p.color = Color.argb(18, 255, 255, 255)
        var wy = 0f
        while (wy < h) {
            c.drawRect(0f, wy, w.toFloat(), wy + 2f, p)
            wy += 10f
        }

        // Authentic soft vertical fabric drape folds across the telón
        val folds = intArrayOf(
            90, 210, 340, 465, 595, 735, 865, 990, 1120, 1260, 1410, 1555, 1715, 1845, 1955
        )
        for ((idx, fx) in folds.withIndex()) {
            val foldW = 38f + (idx % 3) * 14f
            p.shader = LinearGradient(
                fx - foldW, 0f, fx + foldW, 0f,
                intArrayOf(
                    Color.argb(0, 0, 0, 0),
                    Color.argb(72, 4, 10, 28),
                    Color.argb(38, 120, 162, 235),
                    Color.argb(0, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.38f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(fx - foldW, 0f, fx + foldW, h.toFloat(), p)
        }
        p.shader = null

        // Subtle dark navy border trim top & bottom
        p.color = Color.rgb(7, 20, 56)
        c.drawRect(0f, 0f, w.toFloat(), 14f, p)
        c.drawRect(0f, h - 14f, w.toFloat(), h.toFloat(), p)

        // Giant bold white condensed lettering: "INDEPENDIENTE RIVADAVIA"
        val text = "INDEPENDIENTE RIVADAVIA"
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSkewX = -0.14f // Slight authentic forward slant like the photo
        p.textSize = 186f
        p.letterSpacing = 0.01f
        // Fit horizontally cleanly across nearly full banner width
        val measured = p.measureText(text)
        val scaleX = ((w - 76f) / measured).coerceIn(0.65f, 1.35f)
        p.textScaleX = scaleX

        // Soft shadow depth underneath letters
        p.style = Paint.Style.FILL
        p.color = Color.argb(120, 3, 10, 28)
        c.drawText(text, w / 2f + 4f, h * 0.77f + 5f, p)

        // Crisp bold white lettering
        p.color = Color.rgb(245, 248, 255)
        c.drawText(text, w / 2f, h * 0.77f, p)

        // Re-overlay subtle translucent vertical fold shading over the letters so they bend with the cloth
        for ((idx, fx) in folds.withIndex()) {
            val foldW = 32f + (idx % 3) * 12f
            p.shader = LinearGradient(
                fx - foldW, 0f, fx + foldW, 0f,
                intArrayOf(
                    Color.argb(0, 0, 0, 0),
                    Color.argb(46, 5, 14, 38),
                    Color.argb(18, 255, 255, 255),
                    Color.argb(0, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.40f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(fx - foldW, 0f, fx + foldW, h.toFloat(), p)
        }
        p.shader = null
        return bmp
    }

    /**
     * Iconic upper parapet banner strip running along the top of the North Stand ("CSIR 1913"):
     * [CSIR crest w/ laurel] DESDE 1913 LA CIUDAD ES NUESTRA [duende] INDEPENDIENTE [CSIR crest] RIVADAVIA
     * Faithfully styled after the user's uploaded stadium photo.
     */
    fun createNorthTopBannersBitmap(): Bitmap {
        val w = 2048
        val h = 192
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Deep midnight-navy cloth base
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(12, 26, 62),
            Color.rgb(18, 38, 86),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Subtle dark border trim top/bottom
        p.color = Color.rgb(6, 16, 40)
        c.drawRect(0f, 0f, w.toFloat(), 10f, p)
        c.drawRect(0f, h - 10f, w.toFloat(), h.toFloat(), p)

        // Helper: circular CSIR double-ring crest
        fun drawCsirCrest(cx: Float, cy: Float, r: Float, withLaurel: Boolean) {
            if (withLaurel) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 6f
                p.color = Color.rgb(198, 160, 108)
                c.drawArc(RectF(cx - r * 1.18f, cy - r * 1.12f, cx + r * 1.18f, cy + r * 1.12f), 115f, 125f, false, p)
                c.drawArc(RectF(cx - r * 1.18f, cy - r * 1.12f, cx + r * 1.18f, cy + r * 1.12f), -60f, 125f, false, p)
            }
            p.style = Paint.Style.FILL
            p.color = Color.rgb(10, 22, 52)
            c.drawCircle(cx, cy, r, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = r * 0.14f
            p.color = Color.rgb(244, 248, 255)
            c.drawCircle(cx, cy, r * 0.90f, p)
            p.strokeWidth = r * 0.08f
            c.drawCircle(cx, cy, r * 0.66f, p)
            p.style = Paint.Style.FILL
            p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            p.textAlign = Paint.Align.CENTER
            p.textScaleX = 0.85f
            p.textSize = r * 0.88f
            p.color = Color.rgb(244, 248, 255)
            c.drawText("SIR", cx, cy + r * 0.30f, p)
            p.textScaleX = 1f
        }

        // Helper: iconic blue club goblin/duende badge separator
        fun drawDuendeBadge(cx: Float, cy: Float, scale: Float) {
            p.style = Paint.Style.FILL
            // Pointed royal blue hat
            val hat = Path().apply {
                moveTo(cx - 22f * scale, cy - 10f * scale)
                lineTo(cx + 4f * scale, cy - 64f * scale)
                lineTo(cx + 24f * scale, cy - 10f * scale)
                close()
            }
            p.color = Color.rgb(28, 112, 225)
            c.drawPath(hat, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f * scale
            p.color = Color.rgb(240, 246, 255)
            c.drawPath(hat, p)
            // Face
            p.style = Paint.Style.FILL
            p.color = Color.rgb(236, 198, 168)
            c.drawCircle(cx, cy - 2f * scale, 18f * scale, p)
            // White beard
            p.color = Color.rgb(240, 244, 250)
            c.drawOval(RectF(cx - 20f * scale, cy + 4f * scale, cx + 20f * scale, cy + 32f * scale), p)
            // Blue coat
            p.color = Color.rgb(24, 96, 206)
            c.drawRoundRect(RectF(cx - 24f * scale, cy + 22f * scale, cx + 24f * scale, cy + 62f * scale), 10f * scale, 10f * scale, p)
            // Eyes
            p.color = Color.rgb(16, 24, 48)
            c.drawCircle(cx - 6f * scale, cy - 4f * scale, 2.5f * scale, p)
            c.drawCircle(cx + 6f * scale, cy - 4f * scale, 2.5f * scale, p)
        }

        // Left crest with laurel
        drawCsirCrest(86f, h * 0.50f, 64f, withLaurel = true)

        // Banner text style matching condensed bold white uppercase in photo
        fun drawBannerText(txt: String, xStart: Float, xEnd: Float, textSize: Float) {
            val boxW = xEnd - xStart
            p.style = Paint.Style.FILL
            p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            p.textAlign = Paint.Align.CENTER
            p.textSize = textSize
            p.letterSpacing = 0.01f
            p.textScaleX = 1f
            val measured = p.measureText(txt).coerceAtLeast(1f)
            p.textScaleX = ((boxW - 12f) / measured).coerceIn(0.48f, 1.15f)
            val cx = (xStart + xEnd) * 0.5f
            val cy = h * 0.68f
            // Crisp dark outline for high contrast
            p.style = Paint.Style.STROKE
            p.strokeWidth = 9f
            p.color = Color.rgb(4, 10, 28)
            c.drawText(txt, cx, cy, p)
            p.style = Paint.Style.FILL
            p.color = Color.rgb(245, 248, 255)
            c.drawText(txt, cx, cy, p)
            p.textScaleX = 1f
        }

        drawBannerText("DESDE 1913 LA CIUDAD ES NUESTRA", 168f, 1018f, 104f)
        drawDuendeBadge(1058f, h * 0.48f, 0.96f)
        drawBannerText("INDEPENDIENTE", 1096f, 1554f, 102f)
        drawCsirCrest(1612f, h * 0.50f, 58f, withLaurel = false)
        drawBannerText("RIVADAVIA", 1676f, 2036f, 102f)

        // Authentic vertical drape fold shading across the entire upper banner
        for (fx in 64 until w step 110) {
            p.shader = LinearGradient(
                fx - 40f, 0f, fx + 40f, 0f,
                intArrayOf(
                    Color.argb(0, 0, 0, 0),
                    Color.argb(56, 2, 8, 24),
                    Color.argb(24, 160, 195, 245),
                    Color.argb(0, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.40f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(fx - 40f, 0f, fx + 40f, h.toFloat(), p)
        }
        p.shader = null
        return bmp
    }

    /**
     * Four distinct high-resolution "banderas de palo" (stick flags) held and waved left-to-right
     * by 4 fans in the North Stand ("CSIR 1913"), each featuring the real uploaded CSIR crest.
     */
    fun createStickFlagBitmap(variant: Int, crestBitmap: Bitmap? = null): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        fun drawCrest(cx: Float, cy: Float, targetH: Float, addWhiteHalo: Boolean = false) {
            if (crestBitmap != null && !crestBitmap.isRecycled) {
                val aspect = crestBitmap.width.toFloat() / crestBitmap.height.coerceAtLeast(1).toFloat()
                val drawH = targetH
                val drawW = drawH * aspect
                if (addWhiteHalo) {
                    // Subtle white ring backing so the navy crest reads sharply on the blue flag
                    p.style = Paint.Style.FILL
                    p.color = Color.argb(242, 246, 249, 255)
                    val circleR = drawW * 0.525f
                    val circleCy = cy + drawH * 0.145f
                    c.drawCircle(cx, circleCy, circleR, p)
                }
                val dst = RectF(cx - drawW * 0.5f, cy - drawH * 0.5f, cx + drawW * 0.5f, cy + drawH * 0.5f)
                c.drawBitmap(crestBitmap, null, dst, p)
                return
            }
            // Fallback geometric crest if bitmap unavailable
            val r = targetH * 0.36f
            p.style = Paint.Style.FILL
            p.color = Color.rgb(14, 34, 86)
            c.drawCircle(cx, cy, r, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = r * 0.12f
            p.color = Color.rgb(245, 248, 255)
            c.drawCircle(cx, cy, r * 0.88f, p)
            p.style = Paint.Style.FILL
            p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            p.textAlign = Paint.Align.CENTER
            p.textSize = r * 0.82f
            p.color = Color.rgb(245, 248, 255)
            c.drawText("SIR", cx, cy + r * 0.28f, p)
        }

        when (variant % 4) {
            0 -> {
                // White stick flag with bold navy borders & large centered real CSIR crest
                c.drawColor(Color.rgb(244, 247, 252))
                p.style = Paint.Style.FILL
                p.color = Color.rgb(16, 42, 108)
                c.drawRect(0f, 0f, size.toFloat(), 26f, p)
                c.drawRect(0f, size - 34f, size.toFloat(), size.toFloat(), p)
                val sash = Path().apply {
                    moveTo(0f, size * 0.72f)
                    lineTo(size.toFloat(), size * 0.42f)
                    lineTo(size.toFloat(), size * 0.56f)
                    lineTo(0f, size * 0.86f)
                    close()
                }
                p.color = Color.argb(46, 20, 62, 165)
                c.drawPath(sash, p)
                drawCrest(size * 0.50f, size * 0.47f, 355f)
                p.style = Paint.Style.FILL
                p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                p.textAlign = Paint.Align.CENTER
                p.color = Color.rgb(248, 250, 255)
                p.textSize = 28f
                c.drawText("CSIR · 1913", size * 0.5f, size - 8f, p)
            }
            1 -> {
                // White flag with royal-blue frame, heritage script title & real CSIR crest
                c.drawColor(Color.rgb(242, 246, 252))
                p.style = Paint.Style.STROKE
                p.strokeWidth = 22f
                p.color = Color.rgb(24, 92, 206)
                c.drawRect(11f, 11f, size - 11f, size - 11f, p)
                drawCrest(size * 0.52f, size * 0.52f, 345f)
                p.style = Paint.Style.FILL
                p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                p.textAlign = Paint.Align.CENTER
                p.textSize = 44f
                p.color = Color.rgb(14, 42, 112)
                c.drawText("Los Caudillos", size * 0.50f, 68f, p)
            }
            2 -> {
                // White & navy diagonal striped flag with centered real CSIR crest
                c.drawColor(Color.rgb(244, 247, 252))
                val stripeW = 58f
                p.style = Paint.Style.FILL
                p.color = Color.rgb(12, 26, 56)
                for (i in -3..9) {
                    val sx = i * stripeW * 1.45f
                    val stripe = Path().apply {
                        moveTo(sx, 0f)
                        lineTo(sx + stripeW * 0.65f, 0f)
                        lineTo(sx + stripeW * 0.65f - 180f, size.toFloat())
                        lineTo(sx - 180f, size.toFloat())
                        close()
                    }
                    c.drawPath(stripe, p)
                }
                val centerBand = Path().apply {
                    moveTo(0f, size * 0.14f)
                    lineTo(size.toFloat(), size * 0.04f)
                    lineTo(size.toFloat(), size * 0.88f)
                    lineTo(0f, size * 0.96f)
                    close()
                }
                p.color = Color.argb(242, 246, 249, 255)
                c.drawPath(centerBand, p)
                drawCrest(size * 0.50f, size * 0.46f, 345f)
                p.style = Paint.Style.FILL
                p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                p.textAlign = Paint.Align.CENTER
                p.textSize = 44f
                p.color = Color.rgb(10, 28, 72)
                c.drawText("1913", size * 0.50f, size * 0.86f, p)
            }
            else -> {
                // Deep CSIR blue flag with bright sky stripes & real CSIR crest with crisp white halo
                c.drawColor(Color.rgb(14, 46, 128))
                p.style = Paint.Style.FILL
                p.color = Color.rgb(56, 152, 255)
                c.drawRect(0f, 0f, size.toFloat(), 40f, p)
                c.drawRect(0f, size - 40f, size.toFloat(), size.toFloat(), p)
                drawCrest(size * 0.50f, size * 0.49f, 340f, addWhiteHalo = true)
                p.style = Paint.Style.FILL
                p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                p.textAlign = Paint.Align.CENTER
                p.textSize = 30f
                p.color = Color.rgb(245, 183, 0)
                c.drawText("★  CSIR  ★", size * 0.50f, size - 10f, p)
                p.color = Color.rgb(246, 250, 255)
                p.textSize = 26f
                c.drawText("MENDOZA · ARG", size * 0.50f, 30f, p)
            }
        }

        // Soft vertical cloth wrinkle shading
        for (fx in 48 until size step 92) {
            p.shader = LinearGradient(
                fx - 26f, 0f, fx + 26f, 0f,
                intArrayOf(
                    Color.argb(0, 0, 0, 0),
                    Color.argb(38, 6, 14, 34),
                    Color.argb(20, 255, 255, 255),
                    Color.argb(0, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.42f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(fx - 26f, 0f, fx + 26f, size.toFloat(), p)
        }
        p.shader = null
        return bmp
    }
}


package com.example.engine3d

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.R
import com.example.data.CameraPreset
import com.example.data.LightingMode
import com.example.game.MatchSimulationState
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class StadiumRenderSpec(
    val standsLevel: Int = 1,
    val pitchLevel: Int = 1,
    val lightsLevel: Int = 1,
    val trainingLevel: Int = 1,
    val commercialLevel: Int = 1,
    val lightingMode: LightingMode = LightingMode.DAY,
    val crowdFillRatio: Float = 0.72f,
    val isMatchDay: Boolean = false
)

class StadiumRenderer(
    private val matchState: MatchSimulationState,
    private val appContext: Context? = null
) : GLSurfaceView.Renderer {

    @Volatile var renderSpec: StadiumRenderSpec = StadiumRenderSpec()

    // Camera orbital targets (touched on UI thread, damped on GL thread)
    @Volatile var targetYawDeg: Float = 38f
    @Volatile var targetPitchDeg: Float = 36f
    @Volatile var targetDistance: Float = 152f
    @Volatile var targetLookX: Float = 0f
    @Volatile var targetLookZ: Float = 0f

    private var currentYawDeg = 38f
    private var currentPitchDeg = 36f
    private var currentDistance = 152f
    private var currentLookX = 0f
    private var currentLookZ = 0f

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    // Shader handles
    private var program = 0
    private var aPos = 0
    private var aNormal = 0
    private var aUv = 0
    private var aColor = 0
    private var uMvp = 0
    private var uModel = 0
    private var uCamPos = 0
    private var uSpecStrength = 0
    private var uUseTex = 0
    private var uTex = 0
    private var uLightDir = 0
    private var uLightColor = 0
    private var uAmbientColor = 0
    private var uFogColor = 0
    private var uFogRange = 0
    private var uUnlit = 0

    // Textures
    private var texPitch = 0
    private var texNorthStand = 0
    private var texEastCrest = 0
    private var texWestStand = 0
    private var texPlatea = 0
    private var texGround = 0
    private var texMiniPitch = 0
    private var texBannerTop = 0
    private var texBannerUpper = 0
    private var texBannerMiddle = 0
    private var texBannerLower = 0
    private var texBannerMiniTrapos = 0
    private var texNorthTelon = 0
    private var texNorthTopBanners = 0
    private val texStickFlags = IntArray(4)
    private var texSmokePuff = 0
    private var texFlareGlow = 0
    private var texShadowDisc = 0
    private var texFootball = 0
    private val homeJerseyTex = HashMap<Int, Int>()
    private val awayJerseyTex = HashMap<Int, Int>()
    private var bakedAwayKey: Triple<Int, Int, Boolean>? = null
    private var gkHomeJerseyTex = 0
    private var gkAwayJerseyTex = 0

    // Pre-allocated scratch matrices for articulated player bone hierarchy (zero GC!)
    private val rootMatrix = FloatArray(16)
    private val partMatrix = FloatArray(16)
    private val limbMatrix = FloatArray(16)
    private val shadowMatrix = FloatArray(16)

    // Cached meshes
    private var builtSpec: StadiumRenderSpec? = null
    private var groundMesh: VertexData? = null
    private var pitchMesh: VertexData? = null
    private var northStandMesh: VertexData? = null
    private var eastStandMesh: VertexData? = null
    private var westStandMesh: VertexData? = null
    private var plateaMesh: VertexData? = null
    private var miniPitchMesh: VertexData? = null
    private var eastBannerTopMesh: VertexData? = null
    private var eastBannerLowerMesh: VertexData? = null
    private var eastMiniTraposMesh: VertexData? = null
    // Dynamic East End cloth banners & long vertical tirantes (zero-GC pre-allocated buffers)
    private var eastSlopeDepth = 18f
    private var eastSlopeHeight = 13f
    private var eastUpperBannerSegs = 12
    private var eastMiddleBannerSegs = 10
    private var eastTiranteSegs = 8
    private var eastUpperBannerVerts = 0
    private var eastMiddleBannerVerts = 0
    private var eastTirantesVerts = 0
    private val eastUpperFloats = FloatArray(12 * 6 * 12)
    private val eastMiddleFloats = FloatArray(10 * 6 * 12)
    private val eastTirantesFloats = FloatArray(8 * 8 * 6 * 12)
    private val eastUpperBuf: java.nio.FloatBuffer = java.nio.ByteBuffer
        .allocateDirect(eastUpperFloats.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
    private val eastMiddleBuf: java.nio.FloatBuffer = java.nio.ByteBuffer
        .allocateDirect(eastMiddleFloats.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
    private val eastTirantesBuf: java.nio.FloatBuffer = java.nio.ByteBuffer
        .allocateDirect(eastTirantesFloats.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
    // Dynamic North Stand ("CSIR 1913") match-day telón: "INDEPENDIENTE RIVADAVIA"
    private var northSlopeDepth = 20f
    private var northSlopeHeight = 14f
    private val northTelonSegs = 18
    private val northTelonFloats = FloatArray(18 * 6 * 12)
    private val northTelonBuf: java.nio.FloatBuffer = java.nio.ByteBuffer
        .allocateDirect(northTelonFloats.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
    private var northTopBannerMesh: VertexData? = null
    // Zero-GC buffer for a 4-segment waving stick flag cloth
    private val stickFlagFloats = FloatArray(4 * 6 * 12)
    private val stickFlagBuf: java.nio.FloatBuffer = java.nio.ByteBuffer
        .allocateDirect(stickFlagFloats.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
    private var structureMesh: VertexData? = null
    private var lightsConeMesh: VertexData? = null
    private var crowdMesh: VertexData? = null
    private var crowdBodiesBMesh: VertexData? = null
    private var crowdHandsNSAMesh: VertexData? = null
    private var crowdHandsNSBMesh: VertexData? = null
    private var crowdHandsEWAMesh: VertexData? = null
    private var crowdHandsEWBMesh: VertexData? = null
    private var shadowMesh: VertexData? = null
    private var sphereMesh: VertexData? = null
    private var footballMesh: VertexData? = null
    private var boxMesh: VertexData? = null
    private var centeredBoxMesh: VertexData? = null
    private var texturedTorsoMesh: VertexData? = null
    private var netRippleMesh: VertexData? = null
    private var billboardMesh: VertexData? = null

    // Pre-allocated 3D blue smoke flare particle pool (zero GC per frame)
    private val smokeCount = 560
    private val smokeX = FloatArray(smokeCount)
    private val smokeY = FloatArray(smokeCount)
    private val smokeZ = FloatArray(smokeCount)
    private val smokeVx = FloatArray(smokeCount)
    private val smokeVy = FloatArray(smokeCount)
    private val smokeVz = FloatArray(smokeCount)
    private val smokeAge = FloatArray(smokeCount)
    private val smokeLife = FloatArray(smokeCount)
    private val smokeSize0 = FloatArray(smokeCount)
    private val smokeSize1 = FloatArray(smokeCount)
    private val smokeColor = IntArray(smokeCount)
    private val smokeRng = Random(191305)
    private var smokeSpawnAccum = 0f
    private var smokeNextIdx = 0
    private var flareEmitters = FloatArray(0) // packed x, y, z triples (10 per stand = 40)

    private var lastFrameNs = 0L
    private var animTime = 0f

    fun applyCameraPreset(preset: CameraPreset) {
        when (preset) {
            CameraPreset.HERO -> {
                targetYawDeg = 38f
                targetPitchDeg = 36f
                targetDistance = 152f
                targetLookX = 0f
                targetLookZ = 0f
            }
            CameraPreset.FROM_STANDS -> {
                // Immersive match view straight from the West tribuna looking across the pitch
                // flanked by packed blue stands toward the iconic East End banners & smoke flares
                targetYawDeg = -80f
                targetPitchDeg = 13.5f
                targetDistance = 82f
                targetLookX = 24f
                targetLookZ = -1f
            }
            CameraPreset.EAST_CREST -> {
                // Front-on pitch-level view straight at the East End CSIR crest tribuna & goal
                targetYawDeg = -90f
                targetPitchDeg = 8.5f
                targetDistance = 78f
                targetLookX = 56f
                targetLookZ = 0f
            }
            CameraPreset.NORTH_STAND -> {
                targetYawDeg = 12f
                targetPitchDeg = 20f
                targetDistance = 112f
                targetLookX = 0f
                targetLookZ = -20f
            }
            CameraPreset.PITCH -> {
                targetYawDeg = 92f
                targetPitchDeg = 18f
                targetDistance = 88f
                targetLookX = 0f
                targetLookZ = 0f
            }
            CameraPreset.TRAINING -> {
                targetYawDeg = 148f
                targetPitchDeg = 34f
                targetDistance = 118f
                targetLookX = 64f
                targetLookZ = 22f
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        program = buildProgram(VERT_SHADER, FRAG_SHADER)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aUv = GLES20.glGetAttribLocation(program, "aUv")
        aColor = GLES20.glGetAttribLocation(program, "aColor")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
        uSpecStrength = GLES20.glGetUniformLocation(program, "uSpecStrength")
        uUseTex = GLES20.glGetUniformLocation(program, "uUseTex")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        uLightDir = GLES20.glGetUniformLocation(program, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(program, "uLightColor")
        uAmbientColor = GLES20.glGetUniformLocation(program, "uAmbientColor")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogRange = GLES20.glGetUniformLocation(program, "uFogRange")
        uUnlit = GLES20.glGetUniformLocation(program, "uUnlit")

        // Static reusable dynamic unit meshes
        sphereMesh = MeshBuilder(160).apply {
            addSphere(0f, 0f, 0f, 1f, 1f, 1f, 6, 8, 0xFFFFFFFF.toInt())
        }.build()
        footballMesh = MeshBuilder(280).apply {
            addSphere(0f, 0f, 0f, 1f, 1f, 1f, 8, 12, 0xFFFFFFFF.toInt())
        }.build()
        boxMesh = MeshBuilder(36).apply {
            addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 0xFFFFFFFF.toInt())
        }.build()
        centeredBoxMesh = MeshBuilder(36).apply {
            addBox(0f, 0f, 0f, 1f, 1f, 1f, 0xFFFFFFFF.toInt())
        }.build()
        texturedTorsoMesh = MeshBuilder(36).apply {
            addTexturedBox(0f, 0f, 0f, 1f, 1f, 1f, 0xFFFFFFFF.toInt())
        }.build()
        shadowMesh = MeshBuilder(6).apply {
            addGroundRect(-1f, -1f, 1f, 1f, 0.08f, 0f, 0f, 1f, 1f, color = 0xFFFFFFFF.toInt())
        }.build()
        netRippleMesh = MeshBuilder(6).apply {
            addQuad(0f, 0f, -7.25f, 0f, 0f, 7.25f, 0f, 4.6f, 7.25f, 0f, 4.6f, -7.25f, color = 0x55FFFFFF)
        }.build()
        billboardMesh = MeshBuilder(6).apply {
            addQuadUVs(
                -0.5f, -0.5f, 0f, 0f, 1f,
                 0.5f, -0.5f, 0f, 1f, 1f,
                 0.5f,  0.5f, 0f, 1f, 0f,
                -0.5f,  0.5f, 0f, 0f, 0f,
                color = 0xFFFFFFFF.toInt()
            )
        }.build()

        // Upload static stand textures
        texNorthStand = StadiumTextures.uploadTexture(StadiumTextures.createNorthStandBitmap())
        texEastCrest = StadiumTextures.uploadTexture(StadiumTextures.createEastCrestBitmap())
        texWestStand = StadiumTextures.uploadTexture(StadiumTextures.createWestStandBitmap())
        texPlatea = StadiumTextures.uploadTexture(StadiumTextures.createPlateaSeatsBitmap())
        texMiniPitch = StadiumTextures.uploadTexture(StadiumTextures.createMiniPitchBitmap())
        texBannerTop = StadiumTextures.uploadTexture(StadiumTextures.createTopBannersBitmap())
        texBannerUpper = StadiumTextures.uploadTexture(StadiumTextures.createUpperBannerBitmap())
        texBannerMiddle = StadiumTextures.uploadTexture(StadiumTextures.createMiddleBannerBitmap())
        texBannerLower = StadiumTextures.uploadTexture(StadiumTextures.createLowerFenceBannerBitmap())
        texBannerMiniTrapos = StadiumTextures.uploadTexture(StadiumTextures.createMiniFenceTraposBitmap())
        texNorthTelon = StadiumTextures.uploadTexture(StadiumTextures.createNorthTelonBitmap())
        texNorthTopBanners = StadiumTextures.uploadTexture(StadiumTextures.createNorthTopBannersBitmap())
        val crestBmp = appContext?.let {
            runCatching { BitmapFactory.decodeResource(it.resources, R.drawable.csir_crest) }.getOrNull()
        }
        for (i in 0 until 4) {
            texStickFlags[i] = StadiumTextures.uploadTexture(StadiumTextures.createStickFlagBitmap(i, crestBmp))
        }
        crestBmp?.recycle()
        texSmokePuff = StadiumTextures.uploadTexture(StadiumTextures.createSmokePuffBitmap())
        texFlareGlow = StadiumTextures.uploadTexture(StadiumTextures.createFlareGlowBitmap())
        texShadowDisc = StadiumTextures.uploadTexture(StadiumTextures.createShadowDiscBitmap())
        texFootball = StadiumTextures.uploadTexture(StadiumTextures.createFootballBitmap())

        // Pre-bake jersey textures with crisp dorsal numbers for both squads + goalkeepers
        homeJerseyTex.clear()
        for (num in intArrayOf(2, 4, 5, 7, 9, 10)) {
            homeJerseyTex[num] = StadiumTextures.uploadTexture(
                StadiumTextures.createJerseyBitmap(
                    primaryColor = 0xFF0E2A66.toInt(), // Deep CSIR navy blue
                    secondaryColor = 0xFFFFFFFF.toInt(),
                    striped = false,
                    number = num,
                    isKeeper = false
                )
            )
        }
        awayJerseyTex.clear()
        bakedAwayKey = null
        rebuildAwayJerseysIfNeeded()
        gkHomeJerseyTex = StadiumTextures.uploadTexture(
            StadiumTextures.createJerseyBitmap(
                primaryColor = 0xFFF5B700.toInt(), // Bright yellow GK kit
                secondaryColor = 0xFF0E2A66.toInt(),
                striped = false,
                number = 1,
                isKeeper = true
            )
        )
        gkAwayJerseyTex = StadiumTextures.uploadTexture(
            StadiumTextures.createJerseyBitmap(
                primaryColor = 0xFF10B981.toInt(), // Emerald green GK kit
                secondaryColor = 0xFFFFFFFF.toInt(),
                striped = false,
                number = 1,
                isKeeper = true
            )
        )

        // Reset smoke particles cleanly
        for (i in 0 until smokeCount) {
            smokeAge[i] = 999f
            smokeLife[i] = 1f
        }

        builtSpec = null
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 44f, aspect, 4f, 620f)
    }

    private fun rebuildAwayJerseysIfNeeded() {
        val key = Triple(
            matchState.opponentPrimaryColor,
            matchState.opponentSecondaryColor,
            matchState.opponentStriped
        )
        if (bakedAwayKey == key && awayJerseyTex.isNotEmpty()) return
        awayJerseyTex.values.forEach { StadiumTextures.deleteTexture(it) }
        awayJerseyTex.clear()
        for (num in intArrayOf(2, 3, 6, 8, 9, 11)) {
            awayJerseyTex[num] = StadiumTextures.uploadTexture(
                StadiumTextures.createJerseyBitmap(
                    primaryColor = key.first,
                    secondaryColor = key.second,
                    striped = key.third,
                    number = num,
                    isKeeper = false
                )
            )
        }
        bakedAwayKey = key
    }

    private fun rebuildIfNeeded(spec: StadiumRenderSpec) {
        val prev = builtSpec
        if (prev == spec) return

        // Refresh procedural textures only when their governing level changes
        if (prev == null || prev.pitchLevel != spec.pitchLevel) {
            StadiumTextures.deleteTexture(texPitch)
            texPitch = StadiumTextures.uploadTexture(StadiumTextures.createPitchBitmap(spec.pitchLevel))
        }
        if (prev == null || prev.commercialLevel != spec.commercialLevel) {
            StadiumTextures.deleteTexture(texGround)
            texGround = StadiumTextures.uploadTexture(StadiumTextures.createGroundBitmap(spec.commercialLevel))
        }

        // Ground & pitch quads
        groundMesh = MeshBuilder(6).apply {
            addGroundRect(-175f, -175f, 175f, 175f, 0f, 0f, 0f, 1f, 1f, 0xFFFFFFFF.toInt())
        }.build()

        pitchMesh = MeshBuilder(6).apply {
            addGroundRect(-55f, -36f, 55f, 36f, 0.06f, 0f, 0f, 1f, 1f, 0xFFFFFFFF.toInt())
        }.build()

        // North Stand: iconic "ESTADIO BAUTISTA GARGANTINI / CSIR 1913"
        val northHeight = 14f + (spec.standsLevel - 1) * 3.8f
        val northDepth = 20f + (spec.standsLevel - 1) * 2.5f
        northStandMesh = MeshBuilder(48).apply {
            addStandWithBacking(
                innerX0 = -54f, innerZ0 = -36f,
                innerX1 = 54f, innerZ1 = -36f,
                outDirX = 0f, outDirZ = -1f,
                baseHeight = 1.6f, topHeight = northHeight, depth = northDepth
            )
        }.build()

        // East End Stand: iconic CSIR circular crest
        val eastHeight = 13f + (spec.standsLevel - 1) * 3.2f
        val eastDepth = 18f + (spec.standsLevel - 1) * 2.2f
        eastStandMesh = MeshBuilder(36).apply {
            addStandWithBacking(
                innerX0 = 55f, innerZ0 = -35f,
                innerX1 = 55f, innerZ1 = 35f,
                outDirX = 1f, outDirZ = 0f,
                baseHeight = 1.5f, topHeight = eastHeight, depth = eastDepth
            )
        }.build()

        // West End Stand: starts low open terrace, grows dramatically with upgrades!
        val westHeight = if (spec.standsLevel == 1) 4.8f else 11.5f + (spec.standsLevel - 2) * 3.5f
        val westDepth = if (spec.standsLevel == 1) 8f else 16f + (spec.standsLevel - 2) * 2.2f
        westStandMesh = MeshBuilder(36).apply {
            addStandWithBacking(
                innerX0 = -55f, innerZ0 = 35f,
                innerX1 = -55f, innerZ1 = -35f,
                outDirX = -1f, outDirZ = 0f,
                baseHeight = 1.2f, topHeight = westHeight, depth = westDepth
            )
        }.build()

        // South Platea: covered white roof over navy seats
        val plateaTop = 10f + (spec.standsLevel - 1) * 2.6f
        val plateaDepth = 16f + (spec.standsLevel - 1) * 1.8f
        plateaMesh = MeshBuilder(36).apply {
            addStandWithBacking(
                innerX0 = 50f, innerZ0 = 37f,
                innerX1 = -50f, innerZ1 = 37f,
                outDirX = 0f, outDirZ = 1f,
                baseHeight = 1.4f, topHeight = plateaTop, depth = plateaDepth
            )
        }.build()

        // Auxiliary training pitch (visible behind East stand, upgraded at level 2+)
        miniPitchMesh = MeshBuilder(12).apply {
            addGroundRect(86f, -34f, 128f, -4f, 0.08f)
            if (spec.trainingLevel >= 3) {
                addGroundRect(86f, 8f, 120f, 32f, 0.08f)
            }
        }.build()

        // Solid architectural structures, roofs, floodlight towers, goals, cars, houses, park trees
        val sb = MeshBuilder(2400)
        // White corrugated South Platea roof (iconic in user's photo!)
        sb.addSlopedRoofPanel(
            -52f, plateaTop + 4.4f, 34f,
            52f, plateaTop + 4.4f, 34f,
            52f, plateaTop + 2.6f, 37f + plateaDepth + 1.5f,
            -52f, plateaTop + 2.6f, 37f + plateaDepth + 1.5f,
            thickness = 0.8f,
            topColor = 0xFFE6ECF5.toInt(),
            sideColor = 0xFF9FB0C8.toInt()
        )
        // Support steel columns along South Platea
        for (cx in -48..48 step 16) {
            sb.addBox(cx.toFloat(), (plateaTop + 2.2f) * 0.5f, 37f + plateaDepth, 0.85f, plateaTop + 2.2f, 0.85f, 0xFFE2E8F0.toInt())
        }
        // Corner/End roofs on higher Stands levels
        if (spec.standsLevel >= 4) {
            // West covered canopy
            sb.addSlopedRoofPanel(
                -53f - westDepth - 1f, westHeight + 2.5f, 36f,
                -53f, westHeight + 4.5f, 36f,
                -53f, westHeight + 4.5f, -36f,
                -53f - westDepth - 1f, westHeight + 2.5f, -36f,
                thickness = 0.7f,
                topColor = 0xFFDCE6F4.toInt(),
                sideColor = 0xFF1D4ED8.toInt()
            )
        }
        if (spec.standsLevel >= 5) {
            // Catedral 360° corner towers & East roof
            sb.addSlopedRoofPanel(
                54f, eastHeight + 4.5f, -36f,
                54f + eastDepth + 1f, eastHeight + 2.6f, -36f,
                54f + eastDepth + 1f, eastHeight + 2.6f, 36f,
                54f, eastHeight + 4.5f, 36f,
                thickness = 0.7f,
                topColor = 0xFFDCE6F4.toInt(),
                sideColor = 0xFF1D4ED8.toInt()
            )
            val corners = listOf(-56f to -38f, 56f to -38f, -56f to 38f, 56f to 38f)
            for ((cx, cz) in corners) {
                sb.addBox(cx, northHeight * 0.65f, cz, 16f, northHeight * 1.3f, 16f, 0xFF1A2F54.toInt(), 0xFFDCE6F4.toInt())
            }
        }

        // Goals (white posts, crossbars & translucent nets)
        addGoal(sb, -50.8f, faceDir = 1f)
        addGoal(sb, 50.8f, faceDir = -1f)

        // Authentic East Crest stand perimeter fence (alambrado olímpico) with blue base stanchions
        val fenceX = 53.9f
        val fenceTop = 5.4f
        val fenceBlue = 0xFF1D4ED8.toInt()
        val fenceSteel = 0xFFCBD5E1.toInt()
        // Low continuous navy concrete curb right behind goal
        sb.addBox(54.5f, 0.7f, 0f, 0.7f, 1.4f, 70f, 0xFF162C50.toInt())
        // Fence vertical poles + blue base cones spaced evenly just like the photo
        for (fz in -33..33 step 6) {
            val zf = fz.toFloat()
            sb.addBox(fenceX, fenceTop * 0.5f, zf, 0.16f, fenceTop, 0.16f, fenceSteel)
            sb.addBox(fenceX, 0.55f, zf, 0.42f, 1.1f, 0.42f, fenceBlue)
        }
        // Fence top & middle thin wire rails
        sb.addBox(fenceX, fenceTop, 0f, 0.12f, 0.14f, 67f, fenceSteel)
        sb.addBox(fenceX, fenceTop * 0.52f, 0f, 0.08f, 0.09f, 67f, fenceSteel)
        // Translucent dark mesh screen between goal and East Crest bleachers
        sb.addQuad(
            fenceX, 1.1f, -33.5f,
            fenceX, 1.1f, 33.5f,
            fenceX, fenceTop, 33.5f,
            fenceX, fenceTop, -33.5f,
            color = 0x1A1E293B
        )

        // Top rear wall thin masts / lightning rods matching the photo silhouette
        val eastBackX = 55f + eastDepth
        for (mz in floatArrayOf(-24f, -12f, 14f, 26f)) {
            sb.addBox(eastBackX - 0.5f, eastHeight + 1.8f, mz, 0.14f, 3.6f, 0.14f, 0xFF94A3B8.toInt())
            sb.addBox(eastBackX - 0.5f, eastHeight + 3.5f, mz, 0.14f, 0.12f, 1.6f, 0xFF94A3B8.toInt())
        }

        // Corner flags
        val flagColor = 0xFFF5B700.toInt()
        for (fx in floatArrayOf(-50.5f, 50.5f)) {
            for (fz in floatArrayOf(-32f, 32f)) {
                sb.addBox(fx, 1.0f, fz, 0.16f, 2.0f, 0.16f, 0xFFFFFFFF.toInt())
                sb.addBox(fx + 0.35f, 1.8f, fz, 0.7f, 0.45f, 0.08f, flagColor)
            }
        }

        // LED Perimeter advertising boards on pitch level 2+
        if (spec.pitchLevel >= 2) {
            val boardCol = if (spec.pitchLevel >= 3) 0xFF2563EB.toInt() else 0xFF1E3A8A.toInt()
            sb.addBox(0f, 0.75f, -34.6f, 102f, 1.5f, 0.6f, boardCol, 0xFF60A5FA.toInt())
            sb.addBox(0f, 0.75f, 34.6f, 94f, 1.5f, 0.6f, boardCol, 0xFF60A5FA.toInt())
            sb.addBox(53.4f, 0.75f, 0f, 0.6f, 1.5f, 68f, boardCol, 0xFF60A5FA.toInt())
            sb.addBox(-53.4f, 0.75f, 0f, 0.6f, 1.5f, 68f, boardCol, 0xFF60A5FA.toInt())
        }

        // Dugouts on South touchline
        sb.addBox(-11f, 1.1f, 35.6f, 8.5f, 2.2f, 2.4f, 0xFF0E1F3D.toInt(), 0xFFDCE6F4.toInt())
        sb.addBox(11f, 1.1f, 35.6f, 8.5f, 2.2f, 2.4f, 0xFF0E1F3D.toInt(), 0xFFDCE6F4.toInt())

        // Iconic white steel lattice floodlight towers (4+ towers growing with Lights upgrade!)
        val towerHeight = 28f + (spec.lightsLevel - 1) * 5.5f
        val towerCoords = mutableListOf(
            -58f to -40f,
            58f to -40f,
            -58f to 42f,
            58f to 42f
        )
        if (spec.lightsLevel >= 2) {
            towerCoords.add(-18f to -38f - northDepth - 4f)
            towerCoords.add(18f to -38f - northDepth - 4f)
        }
        val coneBuilder = MeshBuilder(96)
        val lampGlow = if (spec.lightingMode == LightingMode.NIGHT) 0xFFFFFFFF.toInt() else 0xFFFFF8DC.toInt()
        for ((tx, tz) in towerCoords) {
            sb.addBox(tx, towerHeight * 0.5f, tz, 1.9f, towerHeight, 1.9f, 0xFFE6EDF7.toInt())
            // Cross lattice bands
            for (h in 6 until towerHeight.toInt() step 6) {
                sb.addBox(tx, h.toFloat(), tz, 2.5f, 0.45f, 2.5f, 0xFFB8C7DC.toInt())
            }
            // Lamp rack housing
            val rackW = 4.6f + spec.lightsLevel * 1.1f
            val rackH = 2.6f + spec.lightsLevel * 0.55f
            sb.addBox(tx, towerHeight + 1.4f, tz, rackW, rackH, 1.8f, lampGlow, 0xFFE2E8F0.toInt())

            // Volumetric glowing light cones in Night / Sunset mode
            if (spec.lightingMode != LightingMode.DAY) {
                val coneAlpha = if (spec.lightingMode == LightingMode.NIGHT) 0x28FFF7C2 else 0x14FFD27D
                val dirX = -tx * 0.35f
                val dirZ = -tz * 0.35f
                coneBuilder.addQuad(
                    tx - 2f, towerHeight, tz - 2f,
                    tx + 2f, towerHeight, tz + 2f,
                    dirX + 18f, 0.2f, dirZ + 18f,
                    dirX - 18f, 0.2f, dirZ - 18f,
                    color = coneAlpha
                )
            }
        }

        // Training Complex buildings (visually expands behind East stand!)
        if (spec.trainingLevel >= 2) {
            // Modern CSIR Clubhouse / Gym
            sb.addBox(98f, 4.0f, 18f, 18f, 8f, 11f, 0xFFE8EEF5.toInt(), 0xFF1D4ED8.toInt())
            sb.addBox(98f, 3.2f, 12.2f, 14f, 3.2f, 0.6f, 0xFF38BDF8.toInt())
        }
        if (spec.trainingLevel >= 3) {
            // Academy mini-goals & floodlight poles
            sb.addBox(86.5f, 1.2f, 20f, 0.6f, 2.4f, 5.5f, 0xFFFFFFFF.toInt())
            sb.addBox(119.5f, 1.2f, 20f, 0.6f, 2.4f, 5.5f, 0xFFFFFFFF.toInt())
        }
        if (spec.trainingLevel >= 4) {
            // High-Performance Covered Dome!
            sb.addSphere(108f, 0f, 44f, 17f, 10.5f, 12f, 6, 10, 0xFFF1F5F9.toInt())
            sb.addBox(108f, 2.8f, 32f, 12f, 5.6f, 2.5f, 0xFF0E1F3D.toInt())
        }

        // Commercial & Park upgrades (Parking lot cars, Shop, LED Scoreboard, Museum!)
        val carColors = intArrayOf(0xFFFFFFFF.toInt(), 0xFF2563EB.toInt(), 0xFFCBD5E1.toInt(), 0xFFEF4444.toInt(), 0xFF1E293B.toInt())
        val numCars = 6 + spec.commercialLevel * 3
        for (i in 0 until numCars) {
            val row = i / 8
            val col = i % 8
            val cx = -42f + col * 11.5f
            val cz = 68f + row * 9.5f
            sb.addBox(cx, 0.9f, cz, 4.2f, 1.5f, 2.2f, carColors[i % carColors.size])
            sb.addBox(cx - 0.3f, 1.85f, cz, 2.1f, 0.9f, 1.8f, 0xFF334155.toInt())
        }
        if (spec.commercialLevel >= 2) {
            // Fan Shop & Ticket Plaza Pavilion
            sb.addBox(-34f, 2.8f, 58f, 14f, 5.6f, 7f, 0xFF0E1F3D.toInt(), 0xFFF5B700.toInt())
            sb.addBox(-34f, 2.2f, 54.4f, 10f, 2.8f, 0.5f, 0xFF38BDF8.toInt())
        }
        if (spec.commercialLevel >= 3) {
            // Giant LED Scoreboard Tower above East Crest Stand
            sb.addBox(56f + eastDepth * 0.65f, eastHeight + 4f, -14f, 1.4f, 8f, 1.4f, 0xFFCBD5E1.toInt())
            sb.addBox(56f + eastDepth * 0.65f, eastHeight + 4f, 14f, 1.4f, 8f, 1.4f, 0xFFCBD5E1.toInt())
            sb.addBox(56f + eastDepth * 0.65f, eastHeight + 10.5f, 0f, 1.8f, 7.6f, 30f, 0xFF0A162B.toInt(), 0xFF2563EB.toInt())
            sb.addBox(55.4f + eastDepth * 0.65f, eastHeight + 10.5f, 0f, 0.8f, 5.8f, 27f, 0xFF38BDF8.toInt())
        }
        if (spec.commercialLevel >= 4) {
            // Museum CSIR 1913 Pavilion
            sb.addBox(22f, 3.6f, 60f, 18f, 7.2f, 9f, 0xFFF8FAFC.toInt(), 0xFF0E1F3D.toInt())
            sb.addBox(22f, 3.6f, 55.3f, 12f, 4.2f, 0.6f, 0xFFF5B700.toInt())
        }

        // Surrounding Mendoza park trees (Parque General San Martín!)
        val treeList = listOf(
            Triple(-86f, 58f, 1.35f), Triple(-74f, 72f, 1.15f), Triple(-96f, 38f, 1.25f),
            Triple(-88f, 18f, 1.05f), Triple(-98f, -4f, 1.3f), Triple(-84f, -26f, 1.1f),
            Triple(78f, 64f, 1.45f), Triple(94f, 56f, 1.25f), Triple(112f, 68f, 1.3f),
            Triple(68f, 76f, 1.15f),
            Triple(106f, -58f, 1.25f), Triple(84f, -66f, 1.1f), Triple(58f, -78f, 1.2f),
            Triple(22f, -86f, 1.0f), Triple(-18f, -88f, 1.15f), Triple(-58f, -84f, 1.1f)
        )
        treeList.forEachIndexed { idx, (tx, tz, sc) ->
            sb.addTree(tx, tz, sc, idx)
        }

        // Neighborhood houses with terracotta roofs along NW edge (matching aerial photo!)
        val houseCoords = listOf(
            -110f to -64f, -92f to -76f, -124f to -46f, -108f to -92f,
            -74f to -98f, -132f to -78f
        )
        for ((hx, hz) in houseCoords) {
            sb.addBox(hx, 3.2f, hz, 12f, 6.4f, 10f, 0xFFEDE8DF.toInt())
            sb.addBox(hx, 7.0f, hz, 13.2f, 1.4f, 11.2f, 0xFFB85A3A.toInt(), 0xFFC96844.toInt())
        }

        // Packed crowd wearing CSIR club blues with heads & raised waving hands!
        // Split into 2 alternating jump/wave groups (A & B) and tangent axes (NS vs EW)
        // so fans jump asynchronously and wave both hands clearly above their heads!
        val crowdBuilderA = MeshBuilder(if (spec.isMatchDay) 14000 else 1200)
        val crowdBuilderB = MeshBuilder(if (spec.isMatchDay) 14000 else 16)
        val handsNSABuilder = MeshBuilder(if (spec.isMatchDay) 10000 else 16)
        val handsNSBBuilder = MeshBuilder(if (spec.isMatchDay) 10000 else 16)
        val handsEWABuilder = MeshBuilder(if (spec.isMatchDay) 8000 else 16)
        val handsEWBBuilder = MeshBuilder(if (spec.isMatchDay) 8000 else 16)
        val rng = Random(1913)
        val dotColors = intArrayOf(
            0xFF0E3A8A.toInt(), // deep CSIR marine blue
            0xFF1D4ED8.toInt(), // iconic royal blue
            0xFF2563EB.toInt(), // vibrant Lepra blue
            0xFF1E40AF.toInt(), // dark club blue
            0xFF3B82F6.toInt(), // bright stadium blue
            0xFF172554.toInt(), // rich midnight navy
            0xFF60A5FA.toInt()  // sky-blue shirt accent
        )
        val skinColors = intArrayOf(
            0xFFF1C9A5.toInt(),
            0xFFE2B088.toInt(),
            0xFFD09870.toInt(),
            0xFFC0865C.toInt(),
            0xFFF5D4B6.toInt()
        )
        val matchFill = if (spec.isMatchDay) 1.0f else spec.crowdFillRatio

        fun addMatchFan(
            fx: Float,
            fy: Float,
            fz: Float,
            faceAlongX: Boolean,
            shirtCol: Int,
            skinCol: Int,
            isGroupA: Boolean
        ) {
            val bodyDst = if (isGroupA) crowdBuilderA else crowdBuilderB
            val handsDst = when {
                faceAlongX && isGroupA -> handsEWABuilder
                faceAlongX -> handsEWBBuilder
                isGroupA -> handsNSABuilder
                else -> handsNSBBuilder
            }
            // Blue jersey torso (packed wide along the stand tangent)
            val torsoW = if (faceAlongX) 1.3f else 1.85f
            val torsoD = if (faceAlongX) 1.85f else 1.3f
            bodyDst.addBox(fx, fy, fz, torsoW, 1.55f, torsoD, shirtCol)
            // Natural skin-toned head right above torso
            bodyDst.addBox(fx, fy + 1.12f, fz, 0.72f, 0.72f, 0.72f, skinCol)
            // Raised arms & bright hands reaching high above the head (anchored cleanly to shoulders!)
            val shoulderOff = 0.68f
            val armH1 = 2.05f + rng.nextFloat() * 0.42f
            val armH2 = 2.05f + rng.nextFloat() * 0.42f
            val armColor = if (rng.nextInt(5) == 0) 0xFFFFFFFF.toInt() else skinCol
            if (faceAlongX) {
                handsDst.addBox(fx, fy + 0.18f + armH1 * 0.5f, fz - shoulderOff, 0.36f, armH1, 0.36f, armColor)
                handsDst.addBox(fx, fy + 0.18f + armH2 * 0.5f, fz + shoulderOff, 0.36f, armH2, 0.36f, armColor)
            } else {
                handsDst.addBox(fx - shoulderOff, fy + 0.18f + armH1 * 0.5f, fz, 0.36f, armH1, 0.36f, armColor)
                handsDst.addBox(fx + shoulderOff, fy + 0.18f + armH2 * 0.5f, fz, 0.36f, armH2, 0.36f, armColor)
            }
        }

        if (spec.isMatchDay) {
            // North Stand ("CSIR 1913") — completely full rows of jumping blue fans waving hands!
            val nRows = (8 + spec.standsLevel).coerceAtMost(12)
            for (r in 0 until nRows) {
                val t = (r + 0.45f) / nRows.toFloat()
                val fz = -36.8f - t * (northDepth - 1.8f)
                val fy = 2.1f + t * (northHeight - 2.0f)
                val step = 3.2f
                var fx = -51.5f
                while (fx <= 51.5f) {
                    val jitterX = (rng.nextFloat() - 0.5f) * 0.85f
                    val jitterZ = (rng.nextFloat() - 0.5f) * 0.4f
                    val col = dotColors[rng.nextInt(dotColors.size)]
                    val skin = skinColors[rng.nextInt(skinColors.size)]
                    addMatchFan(fx + jitterX, fy, fz + jitterZ, faceAlongX = false, col, skin, rng.nextBoolean())
                    fx += step
                }
            }
            // East End ("Popular del Escudo") — completely packed blue hinchada with hands up!
            val eRows = (7 + spec.standsLevel).coerceAtMost(11)
            for (r in 0 until eRows) {
                val t = (r + 0.42f) / eRows.toFloat()
                val fx = 55.8f + t * (eastDepth - 1.6f)
                val fy = 2.0f + t * (eastHeight - 1.9f)
                val step = 3.15f
                var fz = -33.0f
                while (fz <= 33.0f) {
                    val jitterZ = (rng.nextFloat() - 0.5f) * 0.8f
                    val jitterX = (rng.nextFloat() - 0.5f) * 0.4f
                    val col = dotColors[rng.nextInt(dotColors.size)]
                    val skin = skinColors[rng.nextInt(skinColors.size)]
                    addMatchFan(fx + jitterX, fy, fz + jitterZ, faceAlongX = true, col, skin, rng.nextBoolean())
                    fz += step
                }
            }
            // South Platea — completely full blue crowd jumping & waving!
            val sRows = (6 + spec.standsLevel).coerceAtMost(9)
            for (r in 0 until sRows) {
                val t = (r + 0.45f) / sRows.toFloat()
                val fz = 37.8f + t * (plateaDepth - 1.8f)
                val fy = 1.9f + t * (plateaTop - 2.0f)
                val step = 3.25f
                var fx = -48.0f
                while (fx <= 48.0f) {
                    val jitterX = (rng.nextFloat() - 0.5f) * 0.85f
                    val col = dotColors[rng.nextInt(dotColors.size)]
                    val skin = skinColors[rng.nextInt(skinColors.size)]
                    addMatchFan(fx + jitterX, fy, fz, faceAlongX = false, col, skin, rng.nextBoolean())
                    fx += step
                }
            }
            // West End Stand — packed blue terrace behind/around the tribuna camera!
            val wRows = (if (spec.standsLevel == 1) 4 else 7 + spec.standsLevel).coerceAtMost(10)
            for (r in 0 until wRows) {
                val t = (r + 0.45f) / wRows.toFloat()
                val fx = -55.8f - t * (westDepth - 1.4f)
                val fy = 1.7f + t * (westHeight - 1.6f)
                val step = 3.3f
                var fz = -33.0f
                while (fz <= 33.0f) {
                    val jitterZ = (rng.nextFloat() - 0.5f) * 0.8f
                    val col = dotColors[rng.nextInt(dotColors.size)]
                    val skin = skinColors[rng.nextInt(skinColors.size)]
                    addMatchFan(fx, fy, fz + jitterZ, faceAlongX = true, col, skin, rng.nextBoolean())
                    fz += step
                }
            }
        } else {
            val fansNorth = (80 * matchFill * (0.7f + spec.standsLevel * 0.16f)).toInt().coerceAtLeast(24)
            for (i in 0 until fansNorth) {
                val t = rng.nextFloat()
                val fx = -50f + rng.nextFloat() * 100f
                val fz = -37.2f - t * (northDepth - 3f)
                val fy = 2.0f + t * (northHeight - 2.2f)
                crowdBuilderA.addBox(fx, fy, fz, 1.4f, 1.6f, 1.4f, dotColors[i % dotColors.size])
            }
            val fansEast = (38 * matchFill * (0.7f + spec.standsLevel * 0.15f)).toInt().coerceAtLeast(12)
            for (i in 0 until fansEast) {
                val t = rng.nextFloat()
                val fx = 56.2f + t * (eastDepth - 3f)
                // Keep center clear in idle view so the iconic CSIR double-ring monogram stays crisp
                val sideSign = if (i % 2 == 0) -1f else 1f
                val fz = sideSign * (16.5f + rng.nextFloat() * 15.5f)
                val fy = 2.0f + t * (eastHeight - 2.2f)
                crowdBuilderA.addBox(fx, fy, fz, 1.4f, 1.6f, 1.4f, dotColors[(i + 1) % dotColors.size])
            }
            val fansSouth = (40 * matchFill).toInt().coerceAtLeast(12)
            for (i in 0 until fansSouth) {
                val t = rng.nextFloat()
                val fx = -46f + rng.nextFloat() * 92f
                val fz = 38.2f + t * (plateaDepth - 4f)
                val fy = 1.9f + t * (plateaTop - 2.4f)
                crowdBuilderA.addBox(fx, fy, fz, 1.3f, 1.5f, 1.3f, dotColors[(i + 2) % dotColors.size])
            }
        }

        // Configure EXACTLY 10 blue smoke flare emitters on EACH of the 4 stands (40 total!)
        val emittersList = ArrayList<Float>(40 * 3)
        fun addEmitter(x: Float, y: Float, z: Float) {
            emittersList.add(x)
            emittersList.add(y)
            emittersList.add(z)
        }
        // 1) East End ("Popular del Escudo") — 10 flares across the stand
        val eastZs = floatArrayOf(-30f, -23.3f, -16.7f, -10f, -3.3f, 3.3f, 10f, 16.7f, 23.3f, 30f)
        val eastTs = floatArrayOf(0.24f, 0.50f, 0.28f, 0.54f, 0.26f, 0.52f, 0.28f, 0.54f, 0.26f, 0.50f)
        for (i in 0 until 10) {
            val t = eastTs[i]
            addEmitter(55f + eastDepth * t, 1.5f + t * (eastHeight - 1.5f) + 1.4f, eastZs[i])
        }
        // 2) North Stand ("CSIR 1913") — 10 flares across the stand
        val northXs = floatArrayOf(-45f, -35f, -25f, -15f, -5f, 5f, 15f, 25f, 35f, 45f)
        val northTs = floatArrayOf(0.32f, 0.56f, 0.34f, 0.58f, 0.30f, 0.54f, 0.34f, 0.58f, 0.32f, 0.56f)
        for (i in 0 until 10) {
            val t = northTs[i]
            addEmitter(northXs[i], 1.6f + t * (northHeight - 1.6f) + 1.4f, -36f - northDepth * t)
        }
        // 3) South Platea — 10 flares across the stand (kept under roof overhang)
        val southXs = floatArrayOf(-42f, -32.7f, -23.3f, -14f, -4.7f, 4.7f, 14f, 23.3f, 32.7f, 42f)
        val southTs = floatArrayOf(0.24f, 0.44f, 0.26f, 0.46f, 0.24f, 0.44f, 0.26f, 0.46f, 0.24f, 0.44f)
        for (i in 0 until 10) {
            val t = southTs[i]
            addEmitter(southXs[i], 1.4f + t * (plateaTop - 1.4f) + 1.4f, 37f + plateaDepth * t)
        }
        // 4) West End Stand — 10 flares across the stand
        val westZs = floatArrayOf(-30f, -23.3f, -16.7f, -10f, -3.3f, 3.3f, 10f, 16.7f, 23.3f, 30f)
        val westTs = floatArrayOf(0.28f, 0.52f, 0.30f, 0.55f, 0.28f, 0.52f, 0.30f, 0.55f, 0.28f, 0.52f)
        for (i in 0 until 10) {
            val t = westTs[i]
            addEmitter(-55f - westDepth * t, 1.2f + t * (westHeight - 1.2f) + 1.4f, westZs[i])
        }
        flareEmitters = emittersList.toFloatArray()

        // === EXCLUSIVE BANNERS & TIRANTES ON THE EAST END ("POPULAR DEL ESCUDO") TRIBUNA ONLY ===
        eastSlopeDepth = eastDepth
        eastSlopeHeight = eastHeight
        northSlopeDepth = northDepth
        northSlopeHeight = northHeight

        // Iconic upper parapet banners across the top of the North Stand ("CSIR 1913") matching photo 2!
        val northBackZ = -36f - northDepth + 0.55f
        northTopBannerMesh = MeshBuilder(6).apply {
            addQuadUVs(
                -53.8f, northHeight - 0.15f, northBackZ, 0f, 1f,
                 53.8f, northHeight - 0.15f, northBackZ, 1f, 1f,
                 53.8f, northHeight + 4.15f, northBackZ, 1f, 0f,
                -53.8f, northHeight + 4.15f, northBackZ, 0f, 0f
            )
        }.build()

        // 1) Fixed top rear parapet banners: LA SUB 17 · BARRIO CACIQUE · 88 DE ABRIL
        eastBannerTopMesh = MeshBuilder(6).apply {
            addQuadUVs(
                eastBackX - 0.6f, eastHeight - 0.1f, -34f, 0f, 1f,
                eastBackX - 0.6f, eastHeight - 0.1f, 34f, 1f, 1f,
                eastBackX - 0.6f, eastHeight + 3.1f, 34f, 1f, 0f,
                eastBackX - 0.6f, eastHeight + 3.1f, -34f, 0f, 0f
            )
        }.build()

        // 2) Fixed lower fence banner behind the goal: "LOS CAUDILLOS DEL PARQUE"
        eastBannerLowerMesh = MeshBuilder(6).apply {
            addQuadUVs(
                fenceX - 0.18f, 0.9f, -33.2f, 0f, 1f,
                fenceX - 0.18f, 0.9f, 33.2f, 1f, 1f,
                fenceX - 0.18f, 3.65f, 33.2f, 1f, 0f,
                fenceX - 0.18f, 3.65f, -33.2f, 0f, 0f
            )
        }.build()

        // 3) Fixed small square hanging trapos on the upper fence right behind the goal
        eastMiniTraposMesh = MeshBuilder(6).apply {
            addQuadUVs(
                fenceX - 0.22f, 3.68f, -10.5f, 0f, 1f,
                fenceX - 0.22f, 3.68f, 10.5f, 1f, 1f,
                fenceX - 0.22f, 5.55f, 10.5f, 1f, 0f,
                fenceX - 0.22f, 5.55f, -10.5f, 0f, 0f
            )
        }.build()

        // Note: Upper ("LOS CAUDILLOS DEL PARQUE"), Middle ("MENDOZA [escudo] ARGENTINA"),
        // and the 8 long vertical tirantes are rebuilt dynamically every frame so on match days
        // they drape OVER the jumping hinchada and ripple as if the crowd is moving them!

        structureMesh = sb.build()
        lightsConeMesh = coneBuilder.build()
        crowdMesh = crowdBuilderA.build()
        crowdBodiesBMesh = if (spec.isMatchDay) crowdBuilderB.build() else null
        crowdHandsNSAMesh = if (spec.isMatchDay) handsNSABuilder.build() else null
        crowdHandsNSBMesh = if (spec.isMatchDay) handsNSBBuilder.build() else null
        crowdHandsEWAMesh = if (spec.isMatchDay) handsEWABuilder.build() else null
        crowdHandsEWBMesh = if (spec.isMatchDay) handsEWBBuilder.build() else null
        builtSpec = spec
    }

    private fun addGoal(sb: MeshBuilder, xLine: Float, faceDir: Float) {
        val w = 14.5f
        val h = 4.6f
        val depth = 3.2f
        val postColor = 0xFFFFFFFF.toInt()
        val backX = xLine - faceDir * depth
        // Uprights & crossbar
        sb.addBox(xLine, h * 0.5f, -w * 0.5f, 0.35f, h, 0.35f, postColor)
        sb.addBox(xLine, h * 0.5f, w * 0.5f, 0.35f, h, 0.35f, postColor)
        sb.addBox(xLine, h, 0f, 0.35f, 0.35f, w + 0.35f, postColor)
        // Translucent net back & sides
        val netColor = 0x66FFFFFF
        sb.addQuad(
            backX, 0f, -w * 0.5f,
            backX, 0f, w * 0.5f,
            backX, h, w * 0.5f,
            backX, h, -w * 0.5f,
            color = netColor
        )
        sb.addQuad(
            xLine, 0f, -w * 0.5f,
            backX, 0f, -w * 0.5f,
            backX, h, -w * 0.5f,
            xLine, h, -w * 0.5f,
            color = netColor
        )
        sb.addQuad(
            backX, 0f, w * 0.5f,
            xLine, 0f, w * 0.5f,
            xLine, h, w * 0.5f,
            backX, h, w * 0.5f,
            color = netColor
        )
        sb.addQuad(
            xLine, h, -w * 0.5f,
            xLine, h, w * 0.5f,
            backX, h, w * 0.5f,
            backX, h, -w * 0.5f,
            color = netColor
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        animTime += dt

        // Step live match simulation smoothly inside GL render loop
        matchState.step(dt)

        val spec = renderSpec
        rebuildIfNeeded(spec)

        // Smooth camera damping
        val damp = (dt * 7.5f).coerceIn(0f, 1f)
        currentYawDeg += (targetYawDeg - currentYawDeg) * damp
        currentPitchDeg += (targetPitchDeg - currentPitchDeg) * damp
        currentDistance += (targetDistance - currentDistance) * damp
        currentLookX += (targetLookX - currentLookX) * damp
        currentLookZ += (targetLookZ - currentLookZ) * damp

        // Lighting & atmosphere per Day / Sunset / Night preset
        val bgR: Float; val bgG: Float; val bgB: Float
        val lightDir: FloatArray
        val lightColor: FloatArray
        val ambientColor: FloatArray
        when (spec.lightingMode) {
            LightingMode.DAY -> {
                bgR = 0.44f; bgG = 0.67f; bgB = 0.89f
                lightDir = floatArrayOf(0.55f, 0.78f, 0.35f)
                lightColor = floatArrayOf(0.95f, 0.93f, 0.86f)
                ambientColor = floatArrayOf(0.42f, 0.48f, 0.58f)
            }
            LightingMode.SUNSET -> {
                bgR = 0.82f; bgG = 0.44f; bgB = 0.34f
                lightDir = floatArrayOf(-0.78f, 0.32f, 0.48f)
                lightColor = floatArrayOf(1.0f, 0.66f, 0.38f)
                ambientColor = floatArrayOf(0.38f, 0.28f, 0.38f)
            }
            LightingMode.NIGHT -> {
                bgR = 0.03f; bgG = 0.07f; bgB = 0.16f
                val boost = 0.22f + spec.lightsLevel * 0.16f
                lightDir = floatArrayOf(0.25f, 0.92f, 0.2f)
                lightColor = floatArrayOf(0.88f * boost, 0.94f * boost, 1.0f * boost)
                ambientColor = floatArrayOf(0.22f + spec.lightsLevel * 0.05f, 0.28f + spec.lightsLevel * 0.05f, 0.42f + spec.lightsLevel * 0.05f)
            }
        }

        GLES20.glClearColor(bgR, bgG, bgB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Orbital camera position
        val yawRad = Math.toRadians(currentYawDeg.toDouble())
        val pitchRad = Math.toRadians(currentPitchDeg.toDouble().coerceIn(6.5, 80.0))
        val camX = currentLookX + (currentDistance * cos(pitchRad) * sin(yawRad)).toFloat()
        val camY = (currentDistance * sin(pitchRad)).toFloat()
        val camZ = currentLookZ + (currentDistance * cos(pitchRad) * cos(yawRad)).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, currentLookX, 3f, currentLookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniform3fv(uLightDir, 1, lightDir, 0)
        GLES20.glUniform3fv(uLightColor, 1, lightColor, 0)
        GLES20.glUniform3fv(uAmbientColor, 1, ambientColor, 0)
        GLES20.glUniform3f(uCamPos, camX, camY, camZ)
        GLES20.glUniform1f(uSpecStrength, 0.08f)
        GLES20.glUniform3f(uFogColor, bgR, bgG, bgB)
        GLES20.glUniform2f(uFogRange, 180f, 380f)
        GLES20.glUniform1i(uUnlit, 0)

        // Draw static meshes with identity matrix
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)

        groundMesh?.let { drawMesh(it, texGround) }
        // Subtle pitch grass specular sheen from stadium sun/floodlights
        GLES20.glUniform1f(uSpecStrength, if (spec.lightingMode == LightingMode.NIGHT) 0.14f else 0.10f)
        pitchMesh?.let { drawMesh(it, texPitch) }
        GLES20.glUniform1f(uSpecStrength, 0.06f)
        miniPitchMesh?.let { drawMesh(it, texMiniPitch) }
        northStandMesh?.let { drawMesh(it, texNorthStand) }
        eastStandMesh?.let { drawMesh(it, texEastCrest) }
        westStandMesh?.let { drawMesh(it, texWestStand) }
        plateaMesh?.let { drawMesh(it, texPlatea) }
        structureMesh?.let { drawMesh(it, 0) }

        // Dynamic goal net ripple flash on goals
        netRippleMesh?.let { net ->
            val shakeAway = matchState.netShakeAway
            if (shakeAway > 0.01f) {
                val ripple = sin(animTime * 42f) * 0.45f * shakeAway
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, 54.0f + ripple, 0f, 0f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
                drawMesh(net, 0)
            }
            val shakeHome = matchState.netShakeHome
            if (shakeHome > 0.01f) {
                val ripple = sin(animTime * 42f) * 0.45f * shakeHome
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, -54.0f - ripple, 0f, 0f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
                drawMesh(net, 0)
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        }

        // Draw FIXED East End perimeter fence & top rear parapet banners + North Stand top banners
        eastBannerLowerMesh?.let { drawMesh(it, texBannerLower) }
        eastMiniTraposMesh?.let { drawMesh(it, texBannerMiniTrapos) }
        eastBannerTopMesh?.let { drawMesh(it, texBannerTop) }
        northTopBannerMesh?.let { drawMesh(it, texNorthTopBanners) }

        // Animated jumping blue crowd waving raised hands up in the air (stays strong even after flares vanish!)
        val matchLive = matchState.activeMatch && !matchState.hud.isPaused
        val baseJump = if (matchLive) 0.58f else 0f
        val energy = (matchState.crowdBounce * 1.15f).coerceAtLeast(baseJump)
        val jumpA = kotlin.math.abs(sin(animTime * 8.6f)) * energy * 1.05f
        val jumpB = kotlin.math.abs(sin(animTime * 9.2f + 1.65f)) * energy * 1.05f
        val waveA = if (matchLive) sin(animTime * 7.6f) * 0.30f else 0f
        val waveB = if (matchLive) sin(animTime * 8.2f + 2.1f) * 0.30f else 0f
        val pumpA = if (matchLive) kotlin.math.abs(sin(animTime * 10.4f + 0.5f)) * 0.48f else 0f
        val pumpB = if (matchLive) kotlin.math.abs(sin(animTime * 11.0f + 2.0f)) * 0.48f else 0f

        crowdMesh?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, jumpA, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            drawMesh(it, 0)
        }
        crowdBodiesBMesh?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, jumpB, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            drawMesh(it, 0)
        }
        // Raised hands waving left-to-right parallel to North & South stands
        crowdHandsNSAMesh?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, waveA, jumpA + pumpA, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            drawMesh(it, 0)
        }
        crowdHandsNSBMesh?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, waveB, jumpB + pumpB, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            drawMesh(it, 0)
        }
        // Raised hands waving side-to-side parallel to East & West stands
        crowdHandsEWAMesh?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, jumpA + pumpA, waveA)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            drawMesh(it, 0)
        }
        crowdHandsEWBMesh?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, jumpB + pumpB, waveB)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            drawMesh(it, 0)
        }

        // Dynamic East End banners & long vertical tirantes sitting OVER the jumping hinchada on match days!
        drawEastStandBannersOverCrowd(spec.isMatchDay, matchLive, energy)

        // Match-day giant "INDEPENDIENTE RIVADAVIA" telón (20s -> smoothly rises up -> reveals 4 stick flags!)
        if (spec.isMatchDay) {
            val tMatch = matchState.telonElapsedSeconds
            drawNorthStandTelonOverCrowd(matchLive, energy, tMatch)
            if (tMatch >= 20f) {
                drawNorthStickFlagsAndBearers(matchLive, energy, tMatch, jumpA)
            }
        }

        // Articulated animated 3D players with kits/dorsals & spinning pentagon football
        drawPlayersAndBall(lightDir, spec.lightingMode)

        // Volumetric additive floodlight beams in night / sunset mode
        if (spec.lightingMode != LightingMode.DAY) {
            lightsConeMesh?.let {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
                GLES20.glUniform1i(uUnlit, 1)
                GLES20.glDepthMask(false)
                drawMesh(it, 0)
                GLES20.glDepthMask(true)
                GLES20.glUniform1i(uUnlit, 0)
            }
        }

        // 15-second intense blue smoke flares (10 per stand = 40 total) that vanish after 15s
        val simPaused = matchState.activeMatch && matchState.hud.isPaused
        updateAndDrawBlueSmokeFlares(if (simPaused) 0f else dt, currentYawDeg, currentPitchDeg)
    }

    private fun writeBannerVertex(
        arr: FloatArray,
        offset: Int,
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        argb: Int
    ): Int {
        arr[offset] = x; arr[offset + 1] = y; arr[offset + 2] = z
        arr[offset + 3] = nx; arr[offset + 4] = ny; arr[offset + 5] = nz
        arr[offset + 6] = u; arr[offset + 7] = v
        arr[offset + 8] = ((argb ushr 16) and 0xFF) / 255f
        arr[offset + 9] = ((argb ushr 8) and 0xFF) / 255f
        arr[offset + 10] = (argb and 0xFF) / 255f
        arr[offset + 11] = ((argb ushr 24) and 0xFF) / 255f
        return offset + 12
    }

    private fun writeBannerQuad(
        arr: FloatArray,
        offset: Int,
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float,
        argb: Int
    ): Int {
        var o = offset
        o = writeBannerVertex(arr, o, x0, y0, z0, nx, ny, nz, u0, v0, argb)
        o = writeBannerVertex(arr, o, x1, y1, z1, nx, ny, nz, u1, v1, argb)
        o = writeBannerVertex(arr, o, x2, y2, z2, nx, ny, nz, u2, v2, argb)
        o = writeBannerVertex(arr, o, x0, y0, z0, nx, ny, nz, u0, v0, argb)
        o = writeBannerVertex(arr, o, x2, y2, z2, nx, ny, nz, u2, v2, argb)
        o = writeBannerVertex(arr, o, x3, y3, z3, nx, ny, nz, u3, v3, argb)
        return o
    }

    private fun drawDynamicBuffer(buf: java.nio.FloatBuffer, floats: FloatArray, vertexCount: Int, texId: Int) {
        if (vertexCount <= 0) return
        buf.position(0)
        buf.put(floats, 0, vertexCount * VertexData.STRIDE_FLOATS)
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(8)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        if (texId != 0) {
            GLES20.glUniform1i(uUseTex, 1)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(uTex, 0)
        } else {
            GLES20.glUniform1i(uUseTex, 0)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    private fun drawEastStandBannersOverCrowd(isMatchDay: Boolean, matchLive: Boolean, energy: Float) {
        val d = eastSlopeDepth
        val h = eastSlopeHeight - 1.5f
        val nLen = kotlin.math.hypot(d, h).coerceAtLeast(1e-4f)
        val nx = -h / nLen
        val ny = d / nLen

        // On match days, drape banners clearly OVER the jumping crowd's heads & raised hands!
        val crowdLiftX = if (isMatchDay) -1.55f else -0.35f
        val crowdLiftY = if (isMatchDay) 2.38f else 0.0f
        val bannerLiftX = if (isMatchDay) -1.78f else -1.05f
        val bannerLiftY = if (isMatchDay) 2.52f else 0.0f

        val waveAmp = if (matchLive) energy else 0.08f
        val white = 0xFFFFFFFF.toInt()

        fun slopeX(t: Float) = 55f + t * d
        fun slopeY(t: Float) = 1.5f + t * h

        // Reset model/MVP to identity for world-space dynamic cloth vertices
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)

        // 1) Long vertical tirantes (white, navy, sky-blue streamers) waving over the jumping hinchada
        val tirantePalette = intArrayOf(
            0xFFF1F5F9.toInt(),
            0xFF1E3A8A.toInt(),
            0xFF38BDF8.toInt(),
            0xFFF8FAFC.toInt()
        )
        val tiranteConfigs = listOf(
            Triple(-28f, -24f, 0),
            Triple(-22f, -19.5f, 1),
            Triple(-17f, -14.5f, 2),
            Triple(-12.5f, -10.5f, 3),
            Triple(10.5f, 12.5f, 3),
            Triple(14.5f, 17f, 2),
            Triple(19.5f, 22f, 1),
            Triple(24f, 28f, 0)
        )
        var tOff = 0
        val tSegs = eastTiranteSegs
        for (idx in tiranteConfigs.indices) {
            val (zBottom, zTop, colIdx) = tiranteConfigs[idx]
            val color = tirantePalette[colIdx % tirantePalette.size]
            val phase = idx * 0.95f
            for (s in 0 until tSegs) {
                val t0 = 0.06f + (s.toFloat() / tSegs) * 0.90f
                val t1 = 0.06f + ((s + 1).toFloat() / tSegs) * 0.90f
                val zMid0 = zBottom + (zTop - zBottom) * (s.toFloat() / tSegs)
                val zMid1 = zBottom + (zTop - zBottom) * ((s + 1).toFloat() / tSegs)
                val hw0 = 0.78f * (1f - 0.14f * (s.toFloat() / tSegs))
                val hw1 = 0.78f * (1f - 0.14f * ((s + 1).toFloat() / tSegs))

                val pin0 = if (isMatchDay) 1f - 0.55f * (s.toFloat() / tSegs) else 0.35f
                val pin1 = if (isMatchDay) 1f - 0.55f * ((s + 1).toFloat() / tSegs) else 0.35f

                val lift0 = if (matchLive) kotlin.math.abs(sin(animTime * 9.0f + phase + t0 * 5.2f)) * waveAmp * 1.15f * pin0 else 0f
                val lift1 = if (matchLive) kotlin.math.abs(sin(animTime * 9.0f + phase + t1 * 5.2f)) * waveAmp * 1.15f * pin1 else 0f
                val swayZ0 = sin(animTime * 6.4f + phase * 1.2f + t0 * 4.8f) * (if (matchLive) (0.34f + waveAmp * 0.44f) else 0.08f) * pin0
                val swayZ1 = sin(animTime * 6.4f + phase * 1.2f + t1 * 4.8f) * (if (matchLive) (0.34f + waveAmp * 0.44f) else 0.08f) * pin1
                val billowX0 = -kotlin.math.abs(sin(animTime * 8.2f + phase + t0 * 4.2f)) * (if (matchLive) waveAmp * 0.58f else 0.04f) * pin0
                val billowX1 = -kotlin.math.abs(sin(animTime * 8.2f + phase + t1 * 4.2f)) * (if (matchLive) waveAmp * 0.58f else 0.04f) * pin1

                val x0 = slopeX(t0) + crowdLiftX + billowX0
                val y0 = slopeY(t0) + crowdLiftY + lift0
                val x1 = slopeX(t1) + crowdLiftX + billowX1
                val y1 = slopeY(t1) + crowdLiftY + lift1
                tOff = writeBannerQuad(
                    eastTirantesFloats, tOff,
                    x0, y0, zMid0 - hw0 + swayZ0, 0f, 1f,
                    x0, y0, zMid0 + hw0 + swayZ0, 1f, 1f,
                    x1, y1, zMid1 + hw1 + swayZ1, 1f, 0f,
                    x1, y1, zMid1 - hw1 + swayZ1, 0f, 0f,
                    nx, ny, 0f, color
                )
            }
        }
        eastTirantesVerts = tOff / VertexData.STRIDE_FLOATS
        drawDynamicBuffer(eastTirantesBuf, eastTirantesFloats, eastTirantesVerts, 0)

        // 2) Upper long horizontal cloth banner: "LOS CAUDILLOS DEL PARQUE"
        fun renderHorizontalBanner(
            floats: FloatArray,
            buf: java.nio.FloatBuffer,
            segs: Int,
            lowT: Float,
            highT: Float,
            zStart: Float,
            zEnd: Float,
            phaseOffset: Float,
            texId: Int
        ): Int {
            var off = 0
            for (s in 0 until segs) {
                val u0 = s.toFloat() / segs
                val u1 = (s + 1).toFloat() / segs
                val z0 = zStart + (zEnd - zStart) * u0
                val z1 = zStart + (zEnd - zStart) * u1

                val lift0 = if (matchLive) {
                    kotlin.math.abs(sin(animTime * 8.6f + z0 * 0.19f + phaseOffset)) * waveAmp * 1.05f
                } else {
                    sin(animTime * 2.1f + z0 * 0.12f) * 0.08f
                }
                val lift1 = if (matchLive) {
                    kotlin.math.abs(sin(animTime * 8.6f + z1 * 0.19f + phaseOffset)) * waveAmp * 1.05f
                } else {
                    sin(animTime * 2.1f + z1 * 0.12f) * 0.08f
                }
                val bX0 = if (matchLive) sin(animTime * 6.8f + z0 * 0.25f + phaseOffset) * (0.22f + waveAmp * 0.34f) else 0f
                val bX1 = if (matchLive) sin(animTime * 6.8f + z1 * 0.25f + phaseOffset) * (0.22f + waveAmp * 0.34f) else 0f

                val lowX0 = slopeX(lowT) + bannerLiftX + bX0
                val lowX1 = slopeX(lowT) + bannerLiftX + bX1
                val highX0 = slopeX(highT) + bannerLiftX + bX0 * 0.72f
                val highX1 = slopeX(highT) + bannerLiftX + bX1 * 0.72f
                val lowY0 = slopeY(lowT) + bannerLiftY + lift0
                val lowY1 = slopeY(lowT) + bannerLiftY + lift1
                val highY0 = slopeY(highT) + bannerLiftY + lift0 * 0.75f
                val highY1 = slopeY(highT) + bannerLiftY + lift1 * 0.75f

                off = writeBannerQuad(
                    floats, off,
                    lowX0, lowY0, z0, u0, 1f,
                    lowX1, lowY1, z1, u1, 1f,
                    highX1, highY1, z1, u1, 0f,
                    highX0, highY0, z0, u0, 0f,
                    nx, ny, 0f, white
                )
            }
            val verts = off / VertexData.STRIDE_FLOATS
            drawDynamicBuffer(buf, floats, verts, texId)
            return verts
        }

        eastUpperBannerVerts = renderHorizontalBanner(
            eastUpperFloats, eastUpperBuf, eastUpperBannerSegs,
            lowT = 0.64f, highT = 0.84f, zStart = -29f, zEnd = 29f,
            phaseOffset = 0f, texId = texBannerUpper
        )
        eastMiddleBannerVerts = renderHorizontalBanner(
            eastMiddleFloats, eastMiddleBuf, eastMiddleBannerSegs,
            lowT = 0.34f, highT = 0.51f, zStart = -22f, zEnd = 22f,
            phaseOffset = 1.6f, texId = texBannerMiddle
        )
    }

    private fun drawNorthStandTelonOverCrowd(matchLive: Boolean, energy: Float, tMatch: Float) {
        // Stay fully down for 20s, then roll/rise upward cleanly over 5s (20s..25s)
        val retractRaw = ((tMatch - 20f) / 5.0f).coerceIn(0f, 1f)
        if (retractRaw >= 0.995f) return
        val retract = retractRaw * retractRaw * (3f - 2f * retractRaw) // smoothstep

        val d = northSlopeDepth
        val h = northSlopeHeight - 1.6f
        val nLen = kotlin.math.hypot(d, h).coerceAtLeast(1e-4f)
        // North stand faces +Z (pitch) and +Y (sky)
        val ny = d / nLen
        val nz = h / nLen

        // Drape cleanly OVER the jumping blue fans & raised hands on the North Stand ("CSIR 1913")
        val liftY = 2.48f
        val liftZ = 1.72f
        val fullLowT = 0.08f
        val highT = 0.78f
        val lowT = fullLowT + (highT - fullLowT) * retract
        val vBottom = 1f - retract // scroll texture upward cleanly as the telón rises
        val xStart = -51.5f
        val xEnd = 51.5f

        val waveAmp = if (matchLive) energy else 0.08f
        val white = 0xFFFFFFFF.toInt()
        fun slopeZ(t: Float) = -36f - t * d
        fun slopeY(t: Float) = 1.6f + t * h

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)

        var off = 0
        val segs = northTelonSegs
        for (s in 0 until segs) {
            val u0 = s.toFloat() / segs
            val u1 = (s + 1).toFloat() / segs
            val x0 = xStart + (xEnd - xStart) * u0
            val x1 = xStart + (xEnd - xStart) * u1

            val bLift0 = if (matchLive) {
                kotlin.math.abs(sin(animTime * 8.6f + x0 * 0.14f)) * waveAmp * 1.15f
            } else {
                sin(animTime * 2.0f + x0 * 0.10f) * 0.08f
            }
            val bLift1 = if (matchLive) {
                kotlin.math.abs(sin(animTime * 8.6f + x1 * 0.14f)) * waveAmp * 1.15f
            } else {
                sin(animTime * 2.0f + x1 * 0.10f) * 0.08f
            }
            val billowZ0 = if (matchLive) {
                sin(animTime * 6.8f + x0 * 0.19f) * (0.28f + waveAmp * 0.40f)
            } else 0f
            val billowZ1 = if (matchLive) {
                sin(animTime * 6.8f + x1 * 0.19f) * (0.28f + waveAmp * 0.40f)
            } else 0f

            val lowZ0 = slopeZ(lowT) + liftZ + billowZ0
            val lowZ1 = slopeZ(lowT) + liftZ + billowZ1
            val highZ0 = slopeZ(highT) + liftZ + billowZ0 * 0.72f
            val highZ1 = slopeZ(highT) + liftZ + billowZ1 * 0.72f
            val lowY0 = slopeY(lowT) + liftY + bLift0
            val lowY1 = slopeY(lowT) + liftY + bLift1
            val highY0 = slopeY(highT) + liftY + bLift0 * 0.72f
            val highY1 = slopeY(highT) + liftY + bLift1 * 0.72f

            // u0=0 at left (-X), u1=1 at right (+X) so text reads left-to-right from the pitch
            off = writeBannerQuad(
                northTelonFloats, off,
                x0, lowY0, lowZ0, u0, vBottom,
                x1, lowY1, lowZ1, u1, vBottom,
                x1, highY1, highZ1, u1, 0f,
                x0, highY0, highZ0, u0, 0f,
                0f, ny, nz, white
            )
        }
        val verts = off / VertexData.STRIDE_FLOATS
        drawDynamicBuffer(northTelonBuf, northTelonFloats, verts, texNorthTelon)
    }

    /**
     * Draws 4 dedicated fans in the North Stand ("CSIR 1913") holding and sweeping
     * 4 large "banderas de palo" left-to-right after the giant telón begins rising at 20s.
     */
    private fun drawNorthStickFlagsAndBearers(
        matchLive: Boolean,
        energy: Float,
        tMatch: Float,
        crowdJump: Float
    ) {
        val cBox = centeredBoxMesh ?: return
        val appearRaw = ((tMatch - 20f) / 1.6f).coerceIn(0f, 1f)
        val appear = appearRaw * appearRaw * (3f - 2f * appearRaw)
        val d = northSlopeDepth
        val h = northSlopeHeight - 1.6f
        val white = 0xFFFFFFFF.toInt()

        val flagXs = floatArrayOf(-33f, -11f, 11f, 33f)
        val flagTs = floatArrayOf(0.32f, 0.44f, 0.34f, 0.42f)
        val swingSpeeds = floatArrayOf(3.8f, 4.3f, 3.6f, 4.1f)
        val swingPhases = floatArrayOf(0.0f, 1.8f, 0.9f, 2.7f)

        for (i in 0 until 4) {
            val fx = flagXs[i]
            val t = flagTs[i]
            val fz = -36.0f - t * (d - 1.2f) + 0.9f
            val baseFy = 2.0f + t * h
            val fanJump = crowdJump * (0.85f + (i % 2) * 0.25f)
            val swingDeg = if (matchLive) {
                sin(animTime * swingSpeeds[i] + swingPhases[i]) * (28f + energy * 12f)
            } else {
                sin(animTime * 1.4f + swingPhases[i]) * 8f
            }
            val swingVel = if (matchLive) {
                cos(animTime * swingSpeeds[i] + swingPhases[i])
            } else 0f

            // 1) Draw the fan bearer (blue CSIR jersey, skin head, raised gripping arm)
            GLES20.glUniform1i(uUseTex, 0)
            drawSolidPart(cBox, fx, baseFy + 0.25f + fanJump, fz, 1.95f, 1.85f, 1.35f, 0xFF1D4ED8.toInt())
            drawSolidPart(cBox, fx, baseFy + 1.50f + fanJump, fz, 0.85f, 0.85f, 0.85f, 0xFFE6BE9E.toInt())
            // Raised arm holding pole sweeping slightly left-right
            val handX = fx + sin(Math.toRadians(swingDeg.toDouble())).toFloat() * 0.55f
            val handY = baseFy + 1.35f + fanJump
            val handZ = fz + 0.95f
            drawSolidPart(cBox, (fx + handX) * 0.5f, handY, fz + 0.55f, 0.44f, 1.45f, 0.44f, 0xFFE6BE9E.toInt())

            // 2) Draw tall flagpole & large waving stick flag attached to it, pivoted at fan's hands!
            val poleLen = 8.4f * appear
            val flagW = 7.4f * appear
            val flagH = 5.8f * appear

            Matrix.setIdentityM(rootMatrix, 0)
            Matrix.translateM(rootMatrix, 0, handX, handY, handZ)
            // Sweep smoothly left-to-right around Z axis facing the pitch!
            Matrix.rotateM(rootMatrix, 0, swingDeg, 0f, 0f, 1f)
            // Slight forward lean toward the pitch (+Z) so the flags float clearly above the crowd
            Matrix.rotateM(rootMatrix, 0, 12f, 1f, 0f, 0f)

            // Pole mesh (white/light timber stick)
            Matrix.setIdentityM(partMatrix, 0)
            Matrix.translateM(partMatrix, 0, 0f, poleLen * 0.5f, 0f)
            Matrix.scaleM(partMatrix, 0, 0.22f, poleLen, 0.22f)
            Matrix.multiplyMM(limbMatrix, 0, rootMatrix, 0, partMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, limbMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, limbMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform1i(uUseTex, 0)
            GLES20.glVertexAttrib4f(aColor, 0.94f, 0.91f, 0.84f, 1f)
            drawTexturedBoxSimple(cBox)

            // 4-segment fluttering cloth flag attached to the upper pole
            if (flagW > 0.25f) {
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, rootMatrix, 0)
                GLES20.glUniformMatrix4fv(uModel, 1, false, rootMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)

                val yTop = poleLen
                val yBot = (poleLen - flagH).coerceAtLeast(0.5f)
                val segs = 4
                var off = 0
                for (s in 0 until segs) {
                    val u0 = s.toFloat() / segs
                    val u1 = (s + 1).toFloat() / segs
                    val x0 = u0 * flagW
                    val x1 = u1 * flagW
                    val flutter0 = sin(animTime * 9.5f + swingPhases[i] + u0 * 4.5f) * 0.72f * u0 - swingVel * 0.95f * u0
                    val flutter1 = sin(animTime * 9.5f + swingPhases[i] + u1 * 4.5f) * 0.72f * u1 - swingVel * 0.95f * u1
                    val droop0 = -0.35f * u0 * u0
                    val droop1 = -0.35f * u1 * u1

                    off = writeBannerQuad(
                        stickFlagFloats, off,
                        x0, yBot + droop0, flutter0, u0, 1f,
                        x1, yBot + droop1, flutter1, u1, 1f,
                        x1, yTop + droop1, flutter1, u1, 0f,
                        x0, yTop + droop0, flutter0, u0, 0f,
                        0f, 0.15f, 0.98f, white
                    )
                }
                drawDynamicBuffer(stickFlagBuf, stickFlagFloats, off / VertexData.STRIDE_FLOATS, texStickFlags[i])
            }
        }
    }

    private fun drawSolidPart(
        mesh: VertexData,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        argb: Int
    ) {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, cz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform1i(uUseTex, 0)
        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glVertexAttrib4f(aColor, r, g, b, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawTexturedBoxSimple(mesh: VertexData) {
        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun updateAndDrawBlueSmokeFlares(dt: Float, yawDeg: Float, pitchDeg: Float) {
        val quad = billboardMesh ?: return
        val emitters = flareEmitters
        val numEmitters = emitters.size / 3
        if (numEmitters == 0) return

        val remaining = matchState.flareRemainingSeconds
        // Emit dense, intense saturated blue smoke puffs while the 15s timer is active
        if (remaining > 0f && dt > 0f) {
            val intensity = (remaining / 2.2f).coerceIn(0.35f, 1.0f)
            smokeSpawnAccum += dt * 112f * intensity
            val intenseBlueSmokePalette = intArrayOf(
                0xFF0038FF.toInt(), // electric stadium royal blue
                0xFF0A4DFF.toInt(), // vivid CSIR flare blue
                0xFF1D4ED8.toInt(), // iconic royal blue
                0xFF005CFF.toInt(), // bright saturated blue
                0xFF0A2EA8.toInt(), // deep cobalt blue
                0xFF1E40AF.toInt()  // rich club blue
            )
            while (smokeSpawnAccum >= 1f) {
                smokeSpawnAccum -= 1f
                val idx = smokeNextIdx
                smokeNextIdx = (smokeNextIdx + 1) % smokeCount
                val emIdx = smokeRng.nextInt(numEmitters) * 3
                smokeX[idx] = emitters[emIdx] + (smokeRng.nextFloat() - 0.5f) * 1.2f
                smokeY[idx] = emitters[emIdx + 1] + smokeRng.nextFloat() * 0.55f
                smokeZ[idx] = emitters[emIdx + 2] + (smokeRng.nextFloat() - 0.5f) * 1.4f
                smokeVx[idx] = -1.2f + (smokeRng.nextFloat() - 0.5f) * 2.0f
                smokeVy[idx] = 3.6f + smokeRng.nextFloat() * 3.1f
                smokeVz[idx] = 1.0f + (smokeRng.nextFloat() - 0.5f) * 2.4f
                smokeAge[idx] = 0f
                smokeLife[idx] = 3.2f + smokeRng.nextFloat() * 2.1f
                smokeSize0[idx] = 2.4f + smokeRng.nextFloat() * 1.4f
                smokeSize1[idx] = 11.8f + smokeRng.nextFloat() * 6.0f
                smokeColor[idx] = intenseBlueSmokePalette[smokeRng.nextInt(intenseBlueSmokePalette.size)]
            }
        }

        // Advance active particles (dissipate slightly faster after flares extinguish at 15s)
        val fadeMult = if (remaining > 0f) 1.0f else 1.65f
        var anyAlive = remaining > 0f
        for (i in 0 until smokeCount) {
            if (smokeAge[i] < smokeLife[i]) {
                anyAlive = true
                if (dt > 0f) {
                    smokeAge[i] += dt * fadeMult
                    smokeX[i] += smokeVx[i] * dt
                    smokeY[i] += smokeVy[i] * dt
                    smokeZ[i] += smokeVz[i] * dt
                    smokeVx[i] += (sin(animTime * 1.3f + i) * 0.65f) * dt
                    smokeVy[i] *= (1f - 0.14f * dt).coerceAtLeast(0.75f)
                }
            }
        }
        if (!anyAlive) return

        // Setup billboard rendering state (unlit, soft alpha, no depth write)
        GLES20.glUniform1i(uUnlit, 1)
        GLES20.glUniform1i(uUseTex, 1)
        GLES20.glDepthMask(false)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(uTex, 0)

        val buf = quad.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        GLES20.glDisableVertexAttribArray(aColor)

        // 1) Draw thick, saturated billowing blue smoke puffs
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texSmokePuff)
        for (i in 0 until smokeCount) {
            val age = smokeAge[i]
            val life = smokeLife[i]
            if (age >= life) continue
            val t = (age / life).coerceIn(0f, 1f)
            val sz = smokeSize0[i] + (smokeSize1[i] - smokeSize0[i]) * t
            val fadeIn = (t / 0.10f).coerceAtMost(1f)
            val fadeOut = (1f - t) * (1f - t * 0.35f)
            val alpha = (0.80f * fadeIn * fadeOut).coerceIn(0f, 1f)
            if (alpha < 0.015f) continue

            val col = smokeColor[i]
            val r = ((col ushr 16) and 0xFF) / 255f
            val g = ((col ushr 8) and 0xFF) / 255f
            val b = (col and 0xFF) / 255f
            GLES20.glVertexAttrib4f(aColor, r, g, b, alpha)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, smokeX[i], smokeY[i], smokeZ[i])
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -pitchDeg, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, sz, sz, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, quad.vertexCount)
        }

        // 2) Draw bright flickering electric-blue flare cores while active (disappear after 15s!)
        if (remaining > 0f) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFlareGlow)
            for (e in 0 until numEmitters) {
                val base = e * 3
                val flicker = 0.86f + 0.28f * sin(animTime * 21f + e * 2.1f)
                val coreSize = 3.5f * flicker * (remaining / 2.2f).coerceIn(0.45f, 1f)
                GLES20.glVertexAttrib4f(aColor, 0.35f, 0.72f, 1f, 0.96f)

                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, emitters[base], emitters[base + 1], emitters[base + 2])
                Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, -pitchDeg, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, coreSize, coreSize, 1f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, quad.vertexCount)
            }
        }

        GLES20.glDepthMask(true)
        GLES20.glUniform1i(uUnlit, 0)
    }

    private fun drawPlayersAndBall(lightDir: FloatArray, lightingMode: LightingMode) {
        val cBox = centeredBoxMesh ?: return
        val torsoMesh = texturedTorsoMesh ?: return
        val sphere = sphereMesh ?: return
        val ballMesh = footballMesh ?: return
        val shadow = shadowMesh ?: return
        val showMatch = matchState.activeMatch

        // Directional shadow projection vector along ground opposite light source
        val lLen = kotlin.math.hypot(lightDir[0], lightDir[2]).coerceAtLeast(0.05f)
        val shOffX = (-lightDir[0] / lightDir[1].coerceAtLeast(0.32f)) * 1.45f
        val shOffZ = (-lightDir[2] / lightDir[1].coerceAtLeast(0.32f)) * 1.45f
        val shAlpha = when (lightingMode) {
            LightingMode.DAY -> 0.52f
            LightingMode.SUNSET -> 0.44f
            LightingMode.NIGHT -> 0.34f
        }
        val shYaw = Math.toDegrees(kotlin.math.atan2(-lightDir[0].toDouble(), -lightDir[2].toDouble())).toFloat()

        // Draw dynamic soft shadows first (depth-write off for clean blending)
        GLES20.glUniform1i(uUnlit, 1)
        GLES20.glDepthMask(false)
        if (showMatch) {
            for (p in matchState.players) {
                val diving = p.diveTimer > 0f
                val stretch = if (diving) 1.75f else 1.25f
                drawGroundShadowDisc(
                    shadow,
                    x = p.x + shOffX * 0.65f,
                    z = p.z + shOffZ * 0.65f,
                    scaleX = if (diving) 1.85f else 1.0f,
                    scaleZ = stretch + (if (lLen > 0.3f) 0.4f else 0f),
                    yawDeg = shYaw,
                    alpha = shAlpha
                )
            }
        }
        // Height-aware football shadow
        val bx = matchState.ballX
        val by = matchState.ballY
        val bz = matchState.ballZ
        val ballHeight = (by - 0.5f).coerceAtLeast(0f)
        val ballShadowScale = (0.72f + ballHeight * 0.14f).coerceAtMost(1.75f)
        val ballShadowAlpha = (shAlpha * (1f - ballHeight * 0.08f)).coerceIn(0.14f, 0.58f)
        drawGroundShadowDisc(
            shadow,
            x = bx + shOffX * ballHeight * 0.42f,
            z = bz + shOffZ * ballHeight * 0.42f,
            scaleX = ballShadowScale,
            scaleZ = ballShadowScale,
            yawDeg = 0f,
            alpha = ballShadowAlpha
        )
        GLES20.glDepthMask(true)
        GLES20.glUniform1i(uUnlit, 0)

        // Subtle specular sheen for players' jerseys & boots
        GLES20.glUniform1f(uSpecStrength, 0.22f)

        if (showMatch) {
            for (p in matchState.players) {
                drawArticulatedPlayer(p, cBox, torsoMesh, sphere)
            }
        }

        // Crisp textured pentagon football with real velocity-driven rolling spin & leather specular!
        GLES20.glUniform1f(uSpecStrength, 0.42f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, bx, by, bz)
        if (kotlin.math.abs(matchState.ballSpinAngle) > 0.01f) {
            Matrix.rotateM(
                modelMatrix, 0,
                matchState.ballSpinAngle,
                matchState.ballSpinAxisX, 0f, matchState.ballSpinAxisZ
            )
        }
        Matrix.scaleM(modelMatrix, 0, 0.58f, 0.58f, 0.58f)
        drawMatrixMesh(ballMesh, modelMatrix, texFootball, 0xFFFFFFFF.toInt())
        GLES20.glUniform1f(uSpecStrength, 0.08f)
    }

    private fun drawArticulatedPlayer(
        p: com.example.game.SimPlayer,
        cBox: VertexData,
        torsoMesh: VertexData,
        sphere: VertexData
    ) {
        val speed = kotlin.math.hypot(p.vx, p.vz)
        val speedFactor = (speed / 13f).coerceIn(0f, 1.25f)
        val bob = if (speedFactor > 0.08f) kotlin.math.abs(sin(p.runPhase)) * 0.22f * speedFactor else 0f
        val celeJump = if (p.armRaise > 0.1f) kotlin.math.abs(sin(p.runPhase * 1.1f)) * 0.45f * p.armRaise else 0f

        // Alternating procedural running swing
        var leftLegDeg = sin(p.runPhase) * 38f * speedFactor
        var rightLegDeg = -leftLegDeg
        var leftArmDeg = -sin(p.runPhase) * 34f * speedFactor
        var rightArmDeg = -leftArmDeg
        var leanDeg = speedFactor * 12f

        // Procedural kick / pass swing: wind-up back (first 35%) then snap forward!
        if (p.kickTimer > 0f) {
            val kT = 1f - (p.kickTimer / com.example.game.MatchSimulationState.KICK_ANIM_DUR).coerceIn(0f, 1f)
            val swing = if (kT < 0.35f) {
                (kT / 0.35f) * 46f // leg winds back (-Z)
            } else {
                46f - ((kT - 0.35f) / 0.65f) * 108f // whips powerfully forward (+Z)
            }
            if (p.kickFoot >= 0) {
                rightLegDeg = swing
                leftArmDeg = swing * 0.48f
            } else {
                leftLegDeg = swing
                rightArmDeg = swing * 0.48f
            }
            leanDeg = 14f - kT * 10f
        }

        // Goalkeeper lateral dive stretch animation
        var diveRollDeg = 0f
        var diveLiftY = 0f
        if (p.isKeeper && p.diveTimer > 0f) {
            val dT = 1f - (p.diveTimer / com.example.game.MatchSimulationState.DIVE_ANIM_DUR).coerceIn(0f, 1f)
            val curve = sin(dT * Math.PI).toFloat()
            diveRollDeg = -p.diveDir * curve * 76f
            diveLiftY = curve * 1.25f
            leftArmDeg = -145f * curve
            rightArmDeg = -145f * curve
            leftLegDeg = 18f * curve
            rightLegDeg = -22f * curve
        } else if (p.armRaise > 0.05f) {
            // Goal celebration: both arms thrown high overhead pumping joyfully!
            val wave = sin(p.runPhase * 2.2f) * 14f
            leftArmDeg = -152f * p.armRaise + wave
            rightArmDeg = -152f * p.armRaise - wave
        }

        rebuildAwayJerseysIfNeeded()
        // Team uniform colors dynamically matched to selected Mendoza rival!
        val jerseyTex = if (p.isHome) {
            if (p.isKeeper) gkHomeJerseyTex else (homeJerseyTex[p.jerseyNumber] ?: homeJerseyTex[9] ?: 0)
        } else {
            if (p.isKeeper) gkAwayJerseyTex else (awayJerseyTex[p.jerseyNumber] ?: awayJerseyTex[9] ?: 0)
        }
        val sleeveColor = when {
            p.isHome && p.isKeeper -> 0xFFF5B700.toInt()
            !p.isHome && p.isKeeper -> 0xFF10B981.toInt()
            p.isHome -> 0xFF0E2A66.toInt()
            else -> matchState.opponentPrimaryColor
        }
        val shortsColor = when {
            p.isHome && p.isKeeper -> 0xFF0E2A66.toInt()
            !p.isHome && p.isKeeper -> 0xFF111827.toInt()
            p.isHome -> 0xFFF8FAFC.toInt()
            else -> matchState.opponentShortsColor
        }
        val sockColor = when {
            p.isHome && p.isKeeper -> 0xFFF5B700.toInt()
            !p.isHome && p.isKeeper -> 0xFF059669.toInt()
            p.isHome -> 0xFF1D4ED8.toInt()
            else -> if (matchState.opponentPrimaryColor == 0xFFFFFFFF.toInt()) {
                matchState.opponentSecondaryColor
            } else {
                matchState.opponentPrimaryColor
            }
        }
        val bootColor = 0xFF151921.toInt()
        val gloveColor = if (p.isHome) 0xFF38BDF8.toInt() else 0xFFF8FAFC.toInt()

        // Root player transform (THREE.Group equivalent)
        Matrix.setIdentityM(rootMatrix, 0)
        Matrix.translateM(rootMatrix, 0, p.x, bob + celeJump + diveLiftY, p.z)
        Matrix.rotateM(rootMatrix, 0, p.facingDeg, 0f, 1f, 0f)
        if (kotlin.math.abs(diveRollDeg) > 0.1f) {
            Matrix.translateM(rootMatrix, 0, 0f, 1.35f, 0f)
            Matrix.rotateM(rootMatrix, 0, diveRollDeg, 0f, 0f, 1f)
            Matrix.translateM(rootMatrix, 0, 0f, -1.35f, 0f)
        }
        if (kotlin.math.abs(leanDeg) > 0.1f) {
            Matrix.rotateM(rootMatrix, 0, leanDeg, 1f, 0f, 0f)
        }

        // 1) Torso with textured jersey & crisp dorsal number
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 2.38f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.96f, 1.18f, 0.56f)
        Matrix.multiplyMM(limbMatrix, 0, rootMatrix, 0, partMatrix, 0)
        drawMatrixMesh(torsoMesh, limbMatrix, jerseyTex, 0xFFFFFFFF.toInt())

        // 2) Shorts pelvis block
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 1.62f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.94f, 0.50f, 0.54f)
        Matrix.multiplyMM(limbMatrix, 0, rootMatrix, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, shortsColor)

        // 3) Neck + Head + Hair cap
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 3.06f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.24f, 0.22f, 0.24f)
        Matrix.multiplyMM(limbMatrix, 0, rootMatrix, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, p.skinColor)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 3.38f, 0.02f)
        Matrix.scaleM(partMatrix, 0, 0.34f, 0.37f, 0.34f)
        Matrix.multiplyMM(limbMatrix, 0, rootMatrix, 0, partMatrix, 0)
        drawMatrixMesh(sphere, limbMatrix, 0, p.skinColor)

        // Hair cap sitting neatly over top/back of head
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 3.51f, -0.05f)
        Matrix.scaleM(partMatrix, 0, 0.36f, 0.27f, 0.35f)
        Matrix.multiplyMM(limbMatrix, 0, rootMatrix, 0, partMatrix, 0)
        drawMatrixMesh(sphere, limbMatrix, 0, p.hairColor)

        // 4) Articulated Left & Right Legs (hip pivot -> thigh -> sock -> cuff -> boot)
        drawLeg(-0.24f, leftLegDeg, p.skinColor, shortsColor, sockColor, bootColor, cBox)
        drawLeg(0.24f, rightLegDeg, p.skinColor, shortsColor, sockColor, bootColor, cBox)

        // 5) Articulated Left & Right Arms (shoulder pivot -> sleeve -> forearm -> hand/glove)
        val handCol = if (p.isKeeper) gloveColor else p.skinColor
        val handScale = if (p.isKeeper) 1.38f else 1.0f
        drawArm(-0.62f, leftArmDeg, sleeveColor, p.skinColor, handCol, handScale, cBox, p.armRaise > 0.2f)
        drawArm(0.62f, rightArmDeg, sleeveColor, p.skinColor, handCol, handScale, cBox, p.armRaise > 0.2f)
    }

    private fun drawLeg(
        offsetX: Float,
        hipAngleDeg: Float,
        skinColor: Int,
        shortsColor: Int,
        sockColor: Int,
        bootColor: Int,
        cBox: VertexData
    ) {
        // Hip pivot transform
        val hip = FloatArray(16)
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, offsetX, 1.48f, 0f)
        Matrix.rotateM(partMatrix, 0, hipAngleDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(hip, 0, rootMatrix, 0, partMatrix, 0)

        // Short leg hem
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, -0.18f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.34f, 0.34f, 0.34f)
        Matrix.multiplyMM(limbMatrix, 0, hip, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, shortsColor)

        // Skin thigh / knee
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, -0.52f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.27f, 0.42f, 0.27f)
        Matrix.multiplyMM(limbMatrix, 0, hip, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, skinColor)

        // Team sock (medias)
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, -1.04f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.26f, 0.64f, 0.26f)
        Matrix.multiplyMM(limbMatrix, 0, hip, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, sockColor)

        // Football boot (botín) protruding slightly forward
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, -1.38f, 0.14f)
        Matrix.scaleM(partMatrix, 0, 0.28f, 0.20f, 0.54f)
        Matrix.multiplyMM(limbMatrix, 0, hip, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, bootColor)
    }

    private fun drawArm(
        offsetX: Float,
        shoulderAngleDeg: Float,
        sleeveColor: Int,
        skinColor: Int,
        handColor: Int,
        handScale: Float,
        cBox: VertexData,
        celebrating: Boolean
    ) {
        val outFlare = if (celebrating) {
            if (offsetX < 0f) -22f else 22f
        } else {
            if (offsetX < 0f) -7f else 7f
        }
        val shoulder = FloatArray(16)
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, offsetX, 2.86f, 0f)
        Matrix.rotateM(partMatrix, 0, outFlare, 0f, 0f, 1f)
        Matrix.rotateM(partMatrix, 0, shoulderAngleDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(shoulder, 0, rootMatrix, 0, partMatrix, 0)

        // Short jersey sleeve
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, -0.22f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.26f, 0.44f, 0.26f)
        Matrix.multiplyMM(limbMatrix, 0, shoulder, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, sleeveColor)

        // Forearm skin
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, -0.72f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.20f, 0.58f, 0.20f)
        Matrix.multiplyMM(limbMatrix, 0, shoulder, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, skinColor)

        // Hand or padded goalkeeper glove
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, -1.08f, 0f)
        Matrix.scaleM(partMatrix, 0, 0.22f * handScale, 0.22f * handScale, 0.22f * handScale)
        Matrix.multiplyMM(limbMatrix, 0, shoulder, 0, partMatrix, 0)
        drawMatrixMesh(cBox, limbMatrix, 0, handColor)
    }

    private fun drawGroundShadowDisc(
        mesh: VertexData,
        x: Float, z: Float,
        scaleX: Float, scaleZ: Float,
        yawDeg: Float,
        alpha: Float
    ) {
        Matrix.setIdentityM(shadowMatrix, 0)
        Matrix.translateM(shadowMatrix, 0, x, 0.02f, z)
        Matrix.rotateM(shadowMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(shadowMatrix, 0, scaleX, 1f, scaleZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, shadowMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, shadowMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)

        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glVertexAttrib4f(aColor, 1f, 1f, 1f, alpha)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texShadowDisc)
        GLES20.glUniform1i(uTex, 0)
        GLES20.glUniform1i(uUseTex, 1)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawMatrixMesh(
        mesh: VertexData,
        model: FloatArray,
        textureId: Int,
        tintColor: Int
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)

        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        GLES20.glDisableVertexAttribArray(aColor)
        val a = ((tintColor ushr 24) and 0xFF) / 255f
        val r = ((tintColor ushr 16) and 0xFF) / 255f
        val g = ((tintColor ushr 8) and 0xFF) / 255f
        val b = (tintColor and 0xFF) / 255f
        GLES20.glVertexAttrib4f(aColor, r, g, b, a)

        if (textureId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glUniform1i(uTex, 0)
            GLES20.glUniform1i(uUseTex, 1)
        } else {
            GLES20.glUniform1i(uUseTex, 0)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawMesh(mesh: VertexData, textureId: Int) {
        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        buf.position(8)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, VertexData.STRIDE_BYTES, buf)

        if (textureId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glUniform1i(uTex, 0)
            GLES20.glUniform1i(uUseTex, 1)
        } else {
            GLES20.glUniform1i(uUseTex, 0)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun buildProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERT_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            attribute vec4 aColor;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying vec4 vColor;
            varying float vDist;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vec4 clipPos = uMvp * vec4(aPos, 1.0);
                gl_Position = clipPos;
                vNormal = mat3(uModel) * aNormal;
                vWorldPos = worldPos.xyz;
                vUv = aUv;
                vColor = aColor;
                vDist = clipPos.w;
            }
        """

        private const val FRAG_SHADER = """
            precision mediump float;
            uniform int uUseTex;
            uniform int uUnlit;
            uniform sampler2D uTex;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uAmbientColor;
            uniform vec3 uCamPos;
            uniform float uSpecStrength;
            uniform vec3 uFogColor;
            uniform vec2 uFogRange;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying vec4 vColor;
            varying float vDist;
            void main() {
                vec4 base = vColor;
                if (uUseTex == 1) {
                    base *= texture2D(uTex, vUv);
                }
                if (uUnlit == 1) {
                    gl_FragColor = base;
                    return;
                }
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uLightDir);
                vec3 v = normalize(uCamPos - vWorldPos);
                vec3 h = normalize(l + v);
                float diff = max(dot(n, l), 0.0);
                float spec = pow(max(dot(n, h), 0.0), 26.0) * uSpecStrength;
                vec3 lit = base.rgb * (uAmbientColor + uLightColor * (diff * 0.85 + 0.15)) + uLightColor * spec;
                float fog = clamp((vDist - uFogRange.x) / (uFogRange.y - uFogRange.x), 0.0, 1.0);
                vec3 finalRgb = mix(lit, uFogColor, fog * 0.65);
                gl_FragColor = vec4(finalRgb, base.a);
            }
        """
    }
}

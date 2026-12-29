package com.example.game

import com.example.data.OpponentClub
import com.example.data.StadiumEconomy
import com.example.data.StadiumSave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class MatchMentality(val labelEs: String, val attackBias: Float, val defenseBias: Float) {
    DEFENSIVE("Defensivo", -0.22f, 0.24f),
    BALANCED("Equilibrado", 0f, 0f),
    ATTACKING("Ofensivo", 0.26f, -0.14f)
}

enum class MatchPhase {
    IDLE,
    LIVE,
    BIG_CHANCE,
    GOAL_CELEBRATION,
    FULL_TIME
}

enum class ShotAim(val labelEs: String, val targetZ: Float) {
    LEFT("Izquierda", -4.6f),
    CENTER("Centro", 0f),
    RIGHT("Derecha", 4.6f)
}

enum class PlayerAiState {
    DRIBBLE,
    SEEK_PASS,
    SHOOT,
    PRESS,
    OPEN_UP,
    GOALKEEPER,
    CELEBRATE
}

data class SimPlayer(
    val id: Int,
    val isHome: Boolean,
    val isKeeper: Boolean,
    val jerseyNumber: Int,
    val homeX: Float,
    val homeZ: Float,
    var x: Float,
    var z: Float,
    var vx: Float = 0f,
    var vz: Float = 0f,
    var facingDeg: Float = if (isHome) 90f else -90f,
    var runPhase: Float = 0f,
    var kickTimer: Float = 0f,
    var kickFoot: Int = 1,
    var diveTimer: Float = 0f,
    var diveDir: Float = 1f,
    var armRaise: Float = 0f,
    var aiState: PlayerAiState = if (isKeeper) PlayerAiState.GOALKEEPER else PlayerAiState.OPEN_UP,
    var tackleCooldown: Float = 0f,
    var decisionTimer: Float = 0.28f,
    val skinColor: Int = 0xFFE5B58A.toInt(),
    val hairColor: Int = 0xFF231811.toInt(),
    val celeOffsetX: Float = 0f,
    val celeOffsetZ: Float = 0f
)

data class MatchHudState(
    val phase: MatchPhase = MatchPhase.IDLE,
    val minute: Int = 0,
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val opponent: OpponentClub = StadiumEconomy.opponents.first(),
    val mentality: MatchMentality = MatchMentality.BALANCED,
    val speedMultiplier: Int = 1,
    val isPaused: Boolean = false,
    val possessionHome: Int = 52,
    val homeShots: Int = 0,
    val awayShots: Int = 0,
    val crowdSurgeCooldown: Float = 0f,
    val counterCooldown: Float = 0f,
    val pushCooldown: Float = 0f,
    val surgeActiveSeconds: Float = 0f,
    val commentary: String = "¡Preparado el Gargantini para el partido!",
    val bigChanceTimer: Float = 0f,
    val lastGoalHome: Boolean = true,
    val lastGoalScorer: String = "CSIR",
    val attendance: Int = 0,
    val revenue: Long = 0L,
    val expenses: Long = 0L,
    val netProfit: Long = 0L,
    val happinessDelta: Long = 0L,
    val summarySaved: Boolean = false,
    val flareRemainingSeconds: Float = 0f,
    val chantTitle: String = "",
    val chantRepLabel: String = "",
    val chantLine: String = "",
    val chantMuted: Boolean = false,
    val beatPulse: Float = 0f
)

class MatchSimulationState {
    // Pitch world coordinates: X in [-50.8, 50.8] (goal lines), Z in [-32.5, 32.5] (touchlines)
    val players = ArrayList<SimPlayer>(14)
    @Volatile var ballX: Float = 0f
    @Volatile var ballY: Float = 0.48f
    @Volatile var ballZ: Float = 0f
    var ballVx: Float = 0f
    var ballVy: Float = 0f
    var ballVz: Float = 0f
    @Volatile var ballSpinAngle: Float = 0f
    @Volatile var ballSpinAxisX: Float = 0f
    @Volatile var ballSpinAxisZ: Float = 1f
    @Volatile var crowdBounce: Float = 0f
    @Volatile var flareRemainingSeconds: Float = 0f
    @Volatile var telonElapsedSeconds: Float = 0f
    @Volatile var activeMatch: Boolean = false
    @Volatile var opponentPrimaryColor: Int = 0xFF0077CC.toInt()
    @Volatile var opponentSecondaryColor: Int = 0xFFFFFFFF.toInt()
    @Volatile var opponentStriped: Boolean = true
    @Volatile var opponentShortsColor: Int = 0xFFFFFFFF.toInt()
    @Volatile var netShakeHome: Float = 0f
    @Volatile var netShakeAway: Float = 0f

    private var elapsedMatchSeconds = 0f
    private var homePossessionTicks = 1
    private var totalPossessionTicks = 2
    private var celebrationTimer = 0f
    private var carrierId: Int = -1
    private var pickupGraceTimer = 0f
    private var ballIsShot = false
    private var shotByHome = true
    private var homeStrength = 65f
    private var awayStrength = 62f
    private var saveSnapshot: StadiumSave? = null
    private var currentOpponent: OpponentClub = StadiumEconomy.opponents.first()
    private var bigChanceActive = false
    private var bigChanceCountdown = 0f
    private var random = Random(System.currentTimeMillis())

    @Volatile
    var hud: MatchHudState = MatchHudState()
        private set

    init {
        resetFormation(kickoffHome = true)
    }

    private fun resetFormation(kickoffHome: Boolean) {
        val skinPalette = intArrayOf(
            0xFFF1C29B.toInt(),
            0xFFE2AD80.toInt(),
            0xFFC68A59.toInt(),
            0xFFF4CCB0.toInt(),
            0xFF9C6640.toInt()
        )
        val hairPalette = intArrayOf(
            0xFF1E140E.toInt(),
            0xFF3A2618.toInt(),
            0xFF121010.toInt(),
            0xFF5A3B22.toInt(),
            0xFF8C683B.toInt()
        )

        players.clear()
        // Home (CSIR) attacks toward +X (East End "Popular del Escudo")
        val homeSpecs = listOf(
            Triple(true, 1, -48.6f to 0f),
            Triple(false, 2, -31f to -14.5f),
            Triple(false, 4, -31f to 14.5f),
            Triple(false, 5, -14f to -19f),
            Triple(false, 10, -9f to 0f),
            Triple(false, 7, -14f to 19f),
            Triple(false, 9, if (kickoffHome) -1.5f to 0f else -5.5f to 5f)
        )
        // Away (ATM / rival) attacks toward -X
        val awaySpecs = listOf(
            Triple(true, 1, 48.6f to 0f),
            Triple(false, 2, 31f to -14.5f),
            Triple(false, 3, 31f to 14.5f),
            Triple(false, 6, 14f to -19f),
            Triple(false, 8, 9f to 0f),
            Triple(false, 11, 14f to 19f),
            Triple(false, 9, if (!kickoffHome) 1.5f to 0f else 5.5f to -5f)
        )

        homeSpecs.forEachIndexed { idx, (keeper, num, pos) ->
            players.add(
                SimPlayer(
                    id = idx,
                    isHome = true,
                    isKeeper = keeper,
                    jerseyNumber = num,
                    homeX = pos.first,
                    homeZ = pos.second,
                    x = pos.first,
                    z = pos.second,
                    facingDeg = 90f,
                    runPhase = idx * 0.85f,
                    skinColor = skinPalette[idx % skinPalette.size],
                    hairColor = hairPalette[(idx + 1) % hairPalette.size],
                    celeOffsetX = (idx - 3) * 1.4f,
                    celeOffsetZ = (idx % 3 - 1) * 1.8f
                )
            )
        }
        awaySpecs.forEachIndexed { idx, (keeper, num, pos) ->
            players.add(
                SimPlayer(
                    id = idx + 7,
                    isHome = false,
                    isKeeper = keeper,
                    jerseyNumber = num,
                    homeX = pos.first,
                    homeZ = pos.second,
                    x = pos.first,
                    z = pos.second,
                    facingDeg = -90f,
                    runPhase = idx * 0.95f,
                    skinColor = skinPalette[(idx + 2) % skinPalette.size],
                    hairColor = hairPalette[(idx + 3) % hairPalette.size],
                    celeOffsetX = (idx - 3) * 1.4f,
                    celeOffsetZ = (idx % 3 - 1) * 1.8f
                )
            )
        }

        ballX = 0f
        ballY = BALL_RADIUS
        ballZ = 0f
        ballVx = 0f
        ballVy = 0f
        ballVz = 0f
        ballIsShot = false
        carrierId = -1
    }

    fun startMatch(save: StadiumSave, opponent: OpponentClub) {
        saveSnapshot = save
        currentOpponent = opponent
        opponentPrimaryColor = opponent.primaryColor
        opponentSecondaryColor = opponent.secondaryColor
        opponentStriped = opponent.striped
        opponentShortsColor = opponent.shortsColor
        homeStrength = StadiumEconomy.squadRating(save).toFloat()
        awayStrength = opponent.rating.toFloat()
        elapsedMatchSeconds = 0f
        homePossessionTicks = 1
        totalPossessionTicks = 2
        celebrationTimer = 0f
        bigChanceActive = false
        bigChanceCountdown = 0f
        crowdBounce = 0.85f
        flareRemainingSeconds = FLARE_DURATION_SECONDS
        telonElapsedSeconds = 0f
        netShakeHome = 0f
        netShakeAway = 0f
        activeMatch = true
        resetFormation(kickoffHome = true)
        val capacity = StadiumEconomy.capacity(save)
        hud = MatchHudState(
            phase = MatchPhase.LIVE,
            minute = 0,
            opponent = opponent,
            attendance = capacity,
            flareRemainingSeconds = FLARE_DURATION_SECONDS,
            commentary = "¡Comienza el partido! CSIR 1913 vs ${opponent.name}."
        )
    }

    fun igniteBlueFlares(seconds: Float = FLARE_DURATION_SECONDS) {
        flareRemainingSeconds = seconds.coerceIn(0f, FLARE_DURATION_SECONDS)
        crowdBounce = 1.0f
        hud = hud.copy(
            flareRemainingSeconds = flareRemainingSeconds,
            commentary = "¡10 bengalas azules encendidas en cada tribuna!"
        )
    }

    fun stopMatch() {
        activeMatch = false
        bigChanceActive = false
        flareRemainingSeconds = 0f
        telonElapsedSeconds = 0f
        netShakeHome = 0f
        netShakeAway = 0f
        hud = MatchHudState(phase = MatchPhase.IDLE)
        resetFormation(kickoffHome = true)
    }

    fun setMentality(mentality: MatchMentality) {
        hud = hud.copy(
            mentality = mentality,
            commentary = "Táctica ajustada a ${mentality.labelEs}."
        )
    }

    fun setSpeed(multiplier: Int) {
        hud = hud.copy(speedMultiplier = multiplier.coerceIn(1, 4))
    }

    fun togglePause() {
        hud = hud.copy(isPaused = !hud.isPaused)
    }

    fun triggerCrowdSurge() {
        if (hud.phase != MatchPhase.LIVE || hud.crowdSurgeCooldown > 0f) return
        crowdBounce = 1.0f
        if (flareRemainingSeconds < 4f) {
            flareRemainingSeconds = FLARE_DURATION_SECONDS
        }
        hud = hud.copy(
            crowdSurgeCooldown = 16f,
            surgeActiveSeconds = 8f,
            flareRemainingSeconds = flareRemainingSeconds,
            commentary = "¡EXPLOTA LA TRIBUNA AZUL! Bengalas encendidas."
        )
    }

    fun triggerCounterAttack() {
        if (hud.phase != MatchPhase.LIVE || hud.counterCooldown > 0f) return
        val striker = players.firstOrNull { it.isHome && it.jerseyNumber == 9 } ?: players[6]
        // Launch fast striker break toward rival penalty box
        striker.x = striker.x.coerceAtLeast(18f)
        striker.z = (random.nextFloat() - 0.5f) * 14f
        ballX = striker.x + 1.4f
        ballZ = striker.z
        ballY = BALL_RADIUS
        ballVx = 14f; ballVy = 0f; ballVz = 0f
        ballIsShot = false
        carrierId = striker.id
        pickupGraceTimer = 1.0f
        striker.decisionTimer = 0.22f
        striker.kickTimer = KICK_ANIM_DUR
        hud = hud.copy(
            counterCooldown = 14f,
            commentary = "¡Contraataque letal de CSIR 1913!"
        )
        if (random.nextFloat() < 0.5f) {
            triggerBigChance()
        }
    }

    fun triggerTacticalPush() {
        if (hud.phase != MatchPhase.LIVE || hud.pushCooldown > 0f) return
        crowdBounce = 0.75f
        hud = hud.copy(
            pushCooldown = 18f,
            mentality = MatchMentality.ATTACKING,
            commentary = "¡Presión alta! Todo el equipo busca el gol."
        )
    }

    private fun triggerBigChance() {
        bigChanceActive = true
        bigChanceCountdown = 4.2f
        ballX = 33f
        ballZ = (random.nextFloat() - 0.5f) * 8f
        ballY = BALL_RADIUS
        ballVx = 0f; ballVy = 0f; ballVz = 0f
        carrierId = players.firstOrNull { it.isHome && it.jerseyNumber == 9 }?.id ?: 6
        hud = hud.copy(
            phase = MatchPhase.BIG_CHANCE,
            bigChanceTimer = bigChanceCountdown,
            commentary = "¡OPORTUNIDAD CLARA! Tocá hacia dónde patear."
        )
    }

    fun takeBigChanceShot(aim: ShotAim) {
        if (!bigChanceActive) return
        bigChanceActive = false
        val striker = players.firstOrNull { it.isHome && it.jerseyNumber == 9 }
        striker?.kickTimer = KICK_ANIM_DUR
        striker?.aiState = PlayerAiState.SHOOT

        val surgeBonus = if (hud.surgeActiveSeconds > 0f) 0.14f else 0f
        val ratingDelta = (homeStrength - awayStrength) / 60f
        val keeper = players.firstOrNull { !it.isHome && it.isKeeper }
        val keeperGuess = ShotAim.entries[random.nextInt(ShotAim.entries.size)]
        val beatKeeper = aim != keeperGuess
        val goalChance = (0.68f + (if (beatKeeper) 0.22f else -0.14f) + surgeBonus + ratingDelta)
            .coerceIn(0.38f, 0.94f)

        val shots = hud.homeShots + 1
        val targetZ = if (random.nextFloat() < goalChance) {
            aim.targetZ.coerceIn(-5.8f, 5.8f)
        } else {
            keeperGuess.targetZ
        }
        val dist = hypot(GOAL_LINE_X - ballX, targetZ - ballZ).coerceAtLeast(6f)
        val shotSpeed = 48f
        val tFlight = (dist / shotSpeed).coerceAtLeast(0.18f)
        val targetY = 1.15f + random.nextFloat() * 1.75f
        ballVx = ((GOAL_LINE_X - ballX) / dist) * shotSpeed
        ballVz = ((targetZ - ballZ) / dist) * shotSpeed
        ballVy = (((targetY - BALL_RADIUS) + 0.5f * GRAVITY * tFlight * tFlight) / tFlight).coerceIn(2.6f, 10.5f)
        ballIsShot = true
        shotByHome = true
        carrierId = -1

        if (keeper != null) {
            keeper.diveTimer = DIVE_ANIM_DUR
            keeper.diveDir = if (targetZ >= keeper.z) 1f else -1f
            if (beatKeeper) keeper.tackleCooldown = 0.85f
        }

        hud = hud.copy(
            phase = MatchPhase.LIVE,
            homeShots = shots,
            bigChanceTimer = 0f,
            commentary = "¡Remate de CSIR a la ${aim.labelEs.lowercase()}!"
        )
    }

    private fun scoreGoal(isHome: Boolean) {
        if (hud.phase == MatchPhase.GOAL_CELEBRATION) return
        celebrationTimer = 3.2f
        ballIsShot = false
        carrierId = -1

        if (isHome) {
            netShakeAway = 1.0f
            crowdBounce = 1.0f
            // Automatically light up / refresh 15-second blue smoke flares on every CSIR goal!
            flareRemainingSeconds = FLARE_DURATION_SECONDS
        } else {
            netShakeHome = 1.0f
            crowdBounce = 0.25f
        }

        // Damp ball neatly inside the goal net
        ballVx *= 0.15f
        ballVz *= 0.25f
        ballVy = 0.8f
        ballX = if (isHome) GOAL_LINE_X + 1.85f else -GOAL_LINE_X - 1.85f
        ballZ = ballZ.coerceIn(-GOAL_HALF_W + 1.1f, GOAL_HALF_W - 1.1f)
        ballY = ballY.coerceIn(BALL_RADIUS, 2.2f)

        // Scoring team sprints celebrating with both arms raised!
        for (p in players) {
            if (p.isHome == isHome) {
                p.aiState = PlayerAiState.CELEBRATE
            } else {
                p.aiState = if (p.isKeeper) PlayerAiState.GOALKEEPER else PlayerAiState.OPEN_UP
            }
        }

        val scorerClub = if (isHome) "CSIR 1913" else currentOpponent.shortCode
        hud = hud.copy(
            phase = MatchPhase.GOAL_CELEBRATION,
            homeScore = if (isHome) hud.homeScore + 1 else hud.homeScore,
            awayScore = if (!isHome) hud.awayScore + 1 else hud.awayScore,
            lastGoalHome = isHome,
            lastGoalScorer = scorerClub,
            bigChanceTimer = 0f,
            flareRemainingSeconds = flareRemainingSeconds,
            commentary = if (isHome) {
                "¡GOOOOOL DE CSIR 1913! ¡Explotan las bengalas azules!"
            } else {
                "¡Gol de ${currentOpponent.name}! A buscar el empate."
            }
        )
    }

    fun step(rawDeltaSeconds: Float) {
        val dt = rawDeltaSeconds.coerceIn(0f, 0.05f)
        crowdBounce = (crowdBounce - dt * 0.35f).coerceAtLeast(if (activeMatch) 0.58f else 0.02f)
        netShakeHome = (netShakeHome - dt * 1.4f).coerceAtLeast(0f)
        netShakeAway = (netShakeAway - dt * 1.4f).coerceAtLeast(0f)

        // Decay animation timers smoothly even in idle warm-up
        for (p in players) {
            if (p.kickTimer > 0f) p.kickTimer = (p.kickTimer - dt).coerceAtLeast(0f)
            if (p.diveTimer > 0f) p.diveTimer = (p.diveTimer - dt).coerceAtLeast(0f)
            if (p.tackleCooldown > 0f) p.tackleCooldown = (p.tackleCooldown - dt).coerceAtLeast(0f)
        }

        if (!activeMatch) {
            for (p in players) {
                p.runPhase += dt * 1.6f
                p.armRaise = (p.armRaise - dt * 3f).coerceAtLeast(0f)
            }
            return
        }

        val currentHud = hud
        if (currentHud.isPaused || currentHud.phase == MatchPhase.FULL_TIME) return

        // Real-time visual timer for the 20s North Stand telón -> retract -> 4 waving stick flags
        telonElapsedSeconds += dt

        if (currentHud.phase == MatchPhase.BIG_CHANCE) {
            bigChanceCountdown -= dt
            if (bigChanceCountdown <= 0f) {
                takeBigChanceShot(ShotAim.entries[random.nextInt(ShotAim.entries.size)])
            } else {
                hud = currentHud.copy(bigChanceTimer = bigChanceCountdown)
            }
            return
        }

        if (currentHud.phase == MatchPhase.GOAL_CELEBRATION) {
            celebrationTimer -= dt
            val goalSideX = if (currentHud.lastGoalHome) 38f else -38f
            val goalSideZ = if (currentHud.lastGoalHome) -25f else 25f
            for (p in players) {
                if (p.isHome == currentHud.lastGoalHome && !p.isKeeper) {
                    val tx = goalSideX + p.celeOffsetX
                    val tz = goalSideZ + p.celeOffsetZ
                    val dx = tx - p.x
                    val dz = tz - p.z
                    val d = hypot(dx, dz)
                    if (d > 1.2f) {
                        p.vx = (dx / d) * 11.5f
                        p.vz = (dz / d) * 11.5f
                        p.x = (p.x + p.vx * dt).coerceIn(-48f, 48f)
                        p.z = (p.z + p.vz * dt).coerceIn(-30f, 30f)
                        turnPlayerToward(p, dx, dz, dt * 10f)
                        p.runPhase += dt * 11f
                    } else {
                        p.vx = 0f; p.vz = 0f
                        p.runPhase += dt * 9f
                    }
                    p.armRaise = (p.armRaise + dt * 5f).coerceAtMost(1f)
                } else {
                    p.vx *= 0.88f; p.vz *= 0.88f
                    p.armRaise = (p.armRaise - dt * 3f).coerceAtLeast(0f)
                }
            }
            // Gently settle ball inside the net
            ballY = (ballY - dt * 3.5f).coerceAtLeast(BALL_RADIUS)
            ballX += ballVx * dt
            ballVx *= 0.88f

            if (celebrationTimer <= 0f) {
                resetFormation(kickoffHome = !currentHud.lastGoalHome)
                hud = currentHud.copy(
                    phase = MatchPhase.LIVE,
                    commentary = "Saque desde el círculo central en el Gargantini."
                )
            }
            return
        }

        val simDt = dt * currentHud.speedMultiplier
        elapsedMatchSeconds += simDt * 0.92f
        val minute = elapsedMatchSeconds.toInt().coerceIn(0, 90)
        flareRemainingSeconds = (flareRemainingSeconds - dt).coerceAtLeast(0f)

        val newCrowdCd = (currentHud.crowdSurgeCooldown - dt).coerceAtLeast(0f)
        val newCounterCd = (currentHud.counterCooldown - dt).coerceAtLeast(0f)
        val newPushCd = (currentHud.pushCooldown - dt).coerceAtLeast(0f)
        val newSurge = (currentHud.surgeActiveSeconds - dt).coerceAtLeast(0f)

        var newCommentary = currentHud.commentary
        var newHomeShots = currentHud.homeShots
        var newAwayShots = currentHud.awayShots

        // --- 1. REALISTIC 3D BALL PHYSICS ---
        val prevBallX = ballX
        val prevBallY = ballY
        val prevBallZ = ballZ
        ballX += ballVx * simDt
        ballY += ballVy * simDt
        ballZ += ballVz * simDt

        // Ball rolling spin derived from horizontal velocity
        val ballSpeedXZ = hypot(ballVx, ballVz)
        if (ballSpeedXZ > 0.15f) {
            ballSpinAngle = (ballSpinAngle + (ballSpeedXZ / BALL_RADIUS) * simDt * 57.2958f) % 360f
            // Perpendicular axis to velocity on XZ plane
            ballSpinAxisX = ballVz / ballSpeedXZ
            ballSpinAxisZ = -ballVx / ballSpeedXZ
        }

        // Gravity & turf bounce restitution
        if (ballY > BALL_RADIUS) {
            ballVy -= GRAVITY * simDt
        } else {
            ballY = BALL_RADIUS
            if (ballVy < -1.8f) {
                ballVy = -ballVy * 0.48f
                ballVx *= 0.92f
                ballVz *= 0.92f
            } else {
                ballVy = 0f
                val turfDrag = (1f - 1.55f * simDt).coerceAtLeast(0.35f)
                ballVx *= turfDrag
                ballVz *= turfDrag
            }
        }

        // --- 2. GOALPOST, CROSSBAR & AUTOMATIC GOAL LINE DETECTION ---
        val inGoalMouthZ = abs(ballZ) < GOAL_HALF_W - 0.30f
        val underCrossbar = ballY < GOAL_HEIGHT - 0.22f

        // Check goalpost / crossbar ricochet & interpolated goal-line detection (safe at 1x/2x/4x speed)
        for (goalSign in floatArrayOf(-1f, 1f)) {
            val gLine = goalSign * GOAL_LINE_X
            val crossedLine = if (goalSign > 0f) {
                ballX >= gLine
            } else {
                ballX <= gLine
            }
            if (crossedLine) {
                val denom = ballX - prevBallX
                val tCross = if (abs(denom) > 0.001f) ((gLine - prevBallX) / denom).coerceIn(0f, 1f) else 1f
                val crossZ = prevBallZ + (ballZ - prevBallZ) * tCross
                val crossY = prevBallY + (ballY - prevBallY) * tCross
                val hitLeftPost = abs(crossZ + GOAL_HALF_W) < 0.52f && crossY <= GOAL_HEIGHT + 0.22f
                val hitRightPost = abs(crossZ - GOAL_HALF_W) < 0.52f && crossY <= GOAL_HEIGHT + 0.22f
                val hitCrossbar = abs(crossZ) <= GOAL_HALF_W + 0.22f && abs(crossY - GOAL_HEIGHT) < 0.36f
                val crossInMouth = abs(crossZ) < GOAL_HALF_W - 0.28f && crossY < GOAL_HEIGHT - 0.20f

                if (hitLeftPost || hitRightPost || hitCrossbar) {
                    ballX = gLine - goalSign * 0.65f
                    ballVx = -ballVx * 0.62f
                    ballVz = ballVz * 0.78f + (if (hitLeftPost) 4f else if (hitRightPost) -4f else 0f)
                    ballVy = if (hitCrossbar) abs(ballVy) * 0.5f + 3.2f else ballVy * 0.65f
                    ballIsShot = false
                    newCommentary = if (hitCrossbar) "¡TRAVESAÑO! ¡Se salvó de milagro!" else "¡PALO! ¡Pegó en el poste!"
                } else if (crossInMouth || (inGoalMouthZ && underCrossbar)) {
                    ballZ = crossZ.coerceIn(-GOAL_HALF_W + 0.8f, GOAL_HALF_W - 0.8f)
                    ballY = crossY.coerceIn(BALL_RADIUS, GOAL_HEIGHT - 0.5f)
                    scoreGoal(isHome = goalSign > 0f)
                    return
                }
            }
        }

        // Touchlines & endlines bounce back into play
        if (ballZ > PITCH_HALF_Z) {
            ballZ = PITCH_HALF_Z; ballVz = -abs(ballVz) * 0.55f; ballIsShot = false
        } else if (ballZ < -PITCH_HALF_Z) {
            ballZ = -PITCH_HALF_Z; ballVz = abs(ballVz) * 0.55f; ballIsShot = false
        }
        if (ballX > GOAL_LINE_X && (!inGoalMouthZ || !underCrossbar)) {
            ballX = GOAL_LINE_X - 0.3f; ballVx = -abs(ballVx) * 0.45f; ballIsShot = false
        } else if (ballX < -GOAL_LINE_X && (!inGoalMouthZ || !underCrossbar)) {
            ballX = -GOAL_LINE_X + 0.3f; ballVx = abs(ballVx) * 0.45f; ballIsShot = false
        }

        // --- 3. IDENTIFY BALL CARRIER, CLOSEST PRESSING DEFENDERS & GOALKEEPERS ---
        pickupGraceTimer = (pickupGraceTimer - simDt).coerceAtLeast(0f)
        var carrier = players.firstOrNull { it.id == carrierId }
        if (carrier != null) {
            val dCarrier = hypot(ballX - carrier.x, ballZ - carrier.z)
            if (dCarrier > 3.9f || ballY > 2.6f) {
                carrierId = -1
                carrier = null
            }
        }

        // Allow ball interception / pickup by closest reachable player
        if (ballY < 3.6f) {
            var bestPickup: SimPlayer? = null
            var bestDist = 2.6f
            for (p in players) {
                if (p.tackleCooldown > 0f) continue
                // Never let outfield players block clean flying shots mid-air — only the goalkeeper can parry!
                if (ballIsShot && !p.isKeeper) continue
                val reach = if (p.isKeeper) 2.95f else 2.25f
                val d = hypot(ballX - p.x, ballZ - p.z)
                if (d < reach && d < bestDist) {
                    if (ballIsShot && p.isKeeper && p.isHome != shotByHome) {
                        val saveChance = if (p.isHome) {
                            (0.32f + currentHud.mentality.defenseBias * 0.25f + (homeStrength - awayStrength) / 180f)
                                .coerceIn(0.24f, 0.46f)
                        } else {
                            (0.22f + (awayStrength - homeStrength) / 220f)
                                .coerceIn(0.14f, 0.32f)
                        }
                        p.diveTimer = DIVE_ANIM_DUR
                        p.diveDir = if (ballZ >= p.z) 1f else -1f
                        if (random.nextFloat() < saveChance) {
                            val outDir = if (p.isHome) 1f else -1f
                            ballVx = outDir * (16f + random.nextFloat() * 8f)
                            ballVy = 3.2f + random.nextFloat() * 2.5f
                            ballVz = (random.nextFloat() - 0.5f) * 18f
                            ballIsShot = false
                            carrierId = -1
                            p.tackleCooldown = 0.9f
                            newCommentary = if (p.isHome) "¡ATAJADÓN del arquero de CSIR!" else "¡Tremenda volada del arquero rival!"
                        } else {
                            // Shot beats the diving keeper into the net!
                            p.tackleCooldown = 0.95f
                        }
                        continue
                    }

                    // Outfield tackle against opponent carrier (respecting receive grace shield)
                    if (carrier != null && p.id != carrier.id && p.isHome != carrier.isHome) {
                        if (pickupGraceTimer <= 0f && random.nextFloat() < 0.04f + simDt * 0.95f) {
                            carrier.tackleCooldown = 0.85f
                            bestPickup = p
                            bestDist = d
                        }
                    } else if (carrier == null && ballY < 2.2f) {
                        bestPickup = p
                        bestDist = d
                    }
                }
            }
            if (bestPickup != null) {
                carrier = bestPickup
                carrierId = bestPickup.id
                ballIsShot = false
                pickupGraceTimer = if (bestPickup.isHome) 0.78f else 0.58f
                bestPickup.decisionTimer = 0.24f + random.nextFloat() * 0.28f
            }
        }

        // Closest pressing outfield defender for each side
        val homePress = players.filter { it.isHome && !it.isKeeper }.minByOrNull { hypot(ballX - it.x, ballZ - it.z) }
        val awayPress = players.filter { !it.isHome && !it.isKeeper }.minByOrNull { hypot(ballX - it.x, ballZ - it.z) }

        if (carrier != null) {
            totalPossessionTicks++
            if (carrier.isHome) homePossessionTicks++
        }

        // Trigger proactive goalkeeper dive when a fast shot is flying into the penalty box
        if (ballIsShot) {
            val targetKeeper = players.firstOrNull { it.isKeeper && it.isHome != shotByHome }
            if (targetKeeper != null && targetKeeper.diveTimer <= 0f) {
                val threatDist = abs(targetKeeper.x - ballX)
                if (threatDist < 22f && abs(ballZ) < 10.5f) {
                    targetKeeper.diveTimer = DIVE_ANIM_DUR
                    targetKeeper.diveDir = if (ballZ >= targetKeeper.z) 1f else -1f
                }
            }
        }

        // --- 4. PLAYER AI STATE MACHINE & MOVEMENT ---
        val pushShift = currentHud.mentality.attackBias * 14f

        for (p in players) {
            p.armRaise = (p.armRaise - simDt * 3.5f).coerceAtLeast(0f)
            if (p.decisionTimer > 0f) p.decisionTimer = (p.decisionTimer - simDt).coerceAtLeast(0f)

            if (p.isKeeper) {
                p.aiState = PlayerAiState.GOALKEEPER
                val lineX = if (p.isHome) -48.6f else 48.6f
                val targetZ = (ballZ * 0.42f).coerceIn(-6.4f, 6.4f)
                val dx = lineX - p.x
                val dz = targetZ - p.z
                val d = hypot(dx, dz)
                val maxSpd = 12.5f
                if (d > 0.2f) {
                    p.vx = (dx / d) * maxSpd
                    p.vz = (dz / d) * maxSpd
                    p.x = (p.x + p.vx * simDt).coerceIn(-49.6f, 49.6f)
                    p.z = (p.z + p.vz * simDt).coerceIn(-7.0f, 7.0f)
                    p.runPhase += simDt * 6.5f
                } else {
                    p.vx = 0f; p.vz = 0f
                }
                // Keeper always faces the ball
                turnPlayerToward(p, ballX - p.x, ballZ - p.z, simDt * 11f)

                // Keeper distributes quickly if holding ball
                if (carrier?.id == p.id && p.decisionTimer <= 0f) {
                    val mate = findBestPassTarget(p)
                    if (mate != null) {
                        executePass(p, mate, lofted = true)
                    } else {
                        val outDir = if (p.isHome) 1f else -1f
                        ballVx = outDir * 24f; ballVy = 5.4f; ballVz = (random.nextFloat() - 0.5f) * 18f
                        p.kickTimer = KICK_ANIM_DUR
                        carrierId = -1
                    }
                    p.tackleCooldown = 0.5f
                    p.decisionTimer = 0.4f
                }
                continue
            }

            val isCarrier = carrier?.id == p.id
            val attackDir = if (p.isHome) 1f else -1f
            val goalX = attackDir * GOAL_LINE_X

            val targetX: Float
            val targetZ: Float
            val moveSpeed: Float

            when {
                isCarrier -> {
                    val distToGoal = hypot(goalX - p.x, -p.z)
                    val inBox = (if (p.isHome) p.x > 16f else p.x < -18f) && abs(p.z) < 23f
                    val pressured = players.any { !it.isKeeper && it.isHome != p.isHome && hypot(it.x - p.x, it.z - p.z) < 6.5f }

                    if (p.decisionTimer <= 0f) {
                        val ratingBoost = if (p.isHome) (homeStrength - awayStrength) / 220f else (awayStrength - homeStrength) / 220f
                        val surgeAdd = if (p.isHome && newSurge > 0f) 0.14f else 0f
                        val shootProb = if (p.isHome) {
                            (if (inBox) 0.86f else if (distToGoal < 42f) 0.58f else 0.0f) + ratingBoost + surgeAdd
                        } else {
                            (if (inBox) 0.72f else if (distToGoal < 36f) 0.40f else 0.0f) + ratingBoost
                        }
                        val bestMate = findBestPassTarget(p)

                        if (random.nextFloat() < shootProb) {
                            p.aiState = PlayerAiState.SHOOT
                            executeShot(p, goalX)
                            if (p.isHome) {
                                newHomeShots++
                                newCommentary = "¡REMATE DE CSIR Nº ${p.jerseyNumber}!"
                            } else {
                                newAwayShots++
                                newCommentary = "¡Disparo peligroso de ${currentOpponent.shortCode}!"
                            }
                            carrierId = -1
                            p.tackleCooldown = 0.55f
                        } else if (bestMate != null && (pressured || random.nextFloat() < 0.34f)) {
                            p.aiState = PlayerAiState.SEEK_PASS
                            executePass(p, bestMate, lofted = hypot(bestMate.x - p.x, bestMate.z - p.z) > 21f)
                            carrierId = -1
                            p.tackleCooldown = 0.45f
                        } else {
                            p.aiState = PlayerAiState.DRIBBLE
                        }
                        p.decisionTimer = 0.26f + random.nextFloat() * 0.28f
                    } else {
                        p.aiState = PlayerAiState.DRIBBLE
                    }

                    // Dribble decisively forward toward the rival goal
                    targetX = goalX - attackDir * 6f
                    targetZ = (p.z * 0.55f + sin(elapsedMatchSeconds * 0.9f + p.id) * 5f).coerceIn(-18f, 18f)
                    moveSpeed = if (p.isHome) {
                        if (newSurge > 0f) 17.0f else 15.2f
                    } else {
                        14.0f
                    }

                    if (carrierId == p.id) {
                        val rad = Math.toRadians(p.facingDeg.toDouble())
                        val fx = sin(rad).toFloat()
                        val fz = kotlin.math.cos(rad).toFloat()
                        val lead = 1.15f + 0.25f * abs(sin(p.runPhase))
                        ballX = p.x + fx * lead
                        ballZ = p.z + fz * lead
                        ballY = BALL_RADIUS
                        ballVx = p.vx * 0.95f
                        ballVz = p.vz * 0.95f
                    }
                }

                (p.isHome && p.id == homePress?.id && (carrier == null || !carrier.isHome)) ||
                    (!p.isHome && p.id == awayPress?.id && (carrier == null || carrier.isHome)) -> {
                    p.aiState = PlayerAiState.PRESS
                    targetX = ballX
                    targetZ = ballZ
                    moveSpeed = if (p.isHome) {
                        if (newSurge > 0f) 15.8f else 13.4f
                    } else {
                        12.6f
                    }
                }

                else -> {
                    p.aiState = PlayerAiState.OPEN_UP
                    val teamHasBall = carrier?.isHome == p.isHome
                    val tacticOffset = if (p.isHome) pushShift else -pushShift * 0.35f
                    val attackRun = if (teamHasBall) attackDir * 10.5f else -attackDir * 4.5f
                    val ballShiftX = (ballX - p.homeX) * 0.38f
                    val ballShiftZ = (ballZ - p.homeZ) * 0.28f
                    val waveZ = sin(elapsedMatchSeconds * 0.7f + p.id * 1.3f) * 3.8f
                    targetX = (p.homeX + tacticOffset + attackRun + ballShiftX).coerceIn(-44f, 44f)
                    targetZ = (p.homeZ + ballShiftZ + waveZ).coerceIn(-29f, 29f)
                    moveSpeed = if (p.isHome && newSurge > 0f) 14.5f else 12.6f
                }
            }

            val dx = targetX - p.x
            val dz = targetZ - p.z
            val d = hypot(dx, dz)
            if (d > 0.35f) {
                p.vx = (dx / d) * moveSpeed
                p.vz = (dz / d) * moveSpeed
                p.x = (p.x + p.vx * simDt).coerceIn(-49f, 49f)
                p.z = (p.z + p.vz * simDt).coerceIn(-31f, 31f)
                turnPlayerToward(p, p.vx, p.vz, simDt * 11f)
                val spdRatio = (moveSpeed / 12.5f).coerceIn(0.6f, 1.4f)
                p.runPhase += simDt * 8.8f * spdRatio
            } else {
                p.vx *= 0.8f
                p.vz *= 0.8f
                turnPlayerToward(p, ballX - p.x, ballZ - p.z, simDt * 7f)
            }
        }

        val possessionPct = (homePossessionTicks * 100 / totalPossessionTicks).coerceIn(25, 80)

        if (minute >= 90) {
            finalizeMatch(
                currentHud.copy(
                    minute = 90,
                    homeShots = newHomeShots,
                    awayShots = newAwayShots,
                    possessionHome = possessionPct,
                    crowdSurgeCooldown = 0f,
                    counterCooldown = 0f,
                    pushCooldown = 0f,
                    surgeActiveSeconds = 0f
                )
            )
            return
        }

        hud = currentHud.copy(
            minute = minute,
            homeShots = newHomeShots,
            awayShots = newAwayShots,
            possessionHome = possessionPct,
            crowdSurgeCooldown = newCrowdCd,
            counterCooldown = newCounterCd,
            pushCooldown = newPushCd,
            surgeActiveSeconds = newSurge,
            flareRemainingSeconds = flareRemainingSeconds,
            commentary = newCommentary
        )
    }

    private fun findBestPassTarget(passer: SimPlayer): SimPlayer? {
        val attackDir = if (passer.isHome) 1f else -1f
        var bestMate: SimPlayer? = null
        var bestScore = Float.NEGATIVE_INFINITY

        for (mate in players) {
            if (mate.id == passer.id || mate.isHome != passer.isHome || mate.isKeeper) continue
            val dist = hypot(mate.x - passer.x, mate.z - passer.z)
            if (dist < 6f || dist > 42f) continue
            val forwardGain = (mate.x - passer.x) * attackDir
            val nearestEnemy = players
                .filter { it.isHome != passer.isHome && !it.isKeeper }
                .minOfOrNull { hypot(it.x - mate.x, it.z - mate.z) } ?: 15f
            val score = forwardGain * 1.45f + nearestEnemy * 1.3f - dist * 0.22f
            if (score > bestScore) {
                bestScore = score
                bestMate = mate
            }
        }
        return bestMate
    }

    private fun executePass(passer: SimPlayer, target: SimPlayer, lofted: Boolean) {
        val dx = target.x + target.vx * 0.35f - ballX
        val dz = target.z + target.vz * 0.35f - ballZ
        val dist = hypot(dx, dz).coerceAtLeast(1f)
        val passSpeed = if (lofted) (20f + dist * 0.32f).coerceIn(22f, 34f) else (19f + dist * 0.26f).coerceIn(18f, 29f)
        ballVx = (dx / dist) * passSpeed
        ballVz = (dz / dist) * passSpeed
        ballVy = if (lofted) (5.2f + dist * 0.08f).coerceAtMost(8.2f) else 0.7f
        ballIsShot = false
        passer.kickTimer = KICK_ANIM_DUR
        passer.kickFoot = if (random.nextBoolean()) 1 else -1
        turnPlayerToward(passer, dx, dz, 1f)
    }

    private fun executeShot(shooter: SimPlayer, goalX: Float) {
        // Favor shooting to the far corner away from the rival goalkeeper!
        val keeper = players.firstOrNull { it.isKeeper && it.isHome != shooter.isHome }
        val farSide = if (keeper != null) {
            if (keeper.z >= 0f) -1f else 1f
        } else {
            if (random.nextBoolean()) 1f else -1f
        }
        val targetZ = farSide * (2.6f + random.nextFloat() * 3.0f)
        val dx = goalX - ballX
        val dz = targetZ - ballZ
        val dist = hypot(dx, dz).coerceAtLeast(4f)
        val shotSpeed = if (shooter.isHome) 45f + random.nextFloat() * 8f else 42f + random.nextFloat() * 8f
        val tFlight = (dist / shotSpeed).coerceAtLeast(0.16f)
        // Exact parabolic vertical launch so ball crosses safely inside the 4.6m crossbar!
        val targetY = 1.0f + random.nextFloat() * 1.95f
        ballVx = (dx / dist) * shotSpeed
        ballVz = (dz / dist) * shotSpeed
        ballVy = (((targetY - BALL_RADIUS) + 0.5f * GRAVITY * tFlight * tFlight) / tFlight).coerceIn(2.6f, 10.5f)
        ballIsShot = true
        shotByHome = shooter.isHome
        shooter.kickTimer = KICK_ANIM_DUR
        shooter.kickFoot = 1
        turnPlayerToward(shooter, dx, dz, 1f)
    }

    private fun turnPlayerToward(p: SimPlayer, dx: Float, dz: Float, blend: Float) {
        if (abs(dx) < 0.01f && abs(dz) < 0.01f) return
        val desired = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        var diff = desired - p.facingDeg
        while (diff > 180f) diff -= 360f
        while (diff < -180f) diff += 360f
        p.facingDeg += diff * blend.coerceIn(0f, 1f)
    }

    private fun finalizeMatch(baseHud: MatchHudState) {
        val save = saveSnapshot ?: StadiumSave()
        val won = baseHud.homeScore > baseHud.awayScore
        val drew = baseHud.homeScore == baseHud.awayScore
        val attendance = baseHud.attendance.coerceAtLeast(StadiumEconomy.estimatedAttendance(save))
        val ticketIncome = attendance * save.ticketPrice
        val concessionIncome = (attendance * StadiumEconomy.concessionPerFan(save)).toLong()
        val sponsorIncome = StadiumEconomy.sponsorBonus(save)
        val tvIncome = StadiumEconomy.tvBonus(save)
        val prizeBonus = when {
            won -> 28_000L + save.leagueTier * 14_000L
            drew -> 10_000L + save.leagueTier * 4_000L
            else -> 0L
        }
        val totalRevenue = ticketIncome + concessionIncome + sponsorIncome + tvIncome + prizeBonus
        val expenses = StadiumEconomy.maintenanceCost(save)
        val netProfit = totalRevenue - expenses
        val happinessDelta = when {
            won -> 6L
            drew -> 1L
            else -> -4L
        }
        crowdBounce = if (won) 1.0f else 0.25f

        val resultMsg = when {
            won -> "¡VICTORIA ${baseHud.homeScore}-${baseHud.awayScore}! Fiesta en la Catedral."
            drew -> "Empate ${baseHud.homeScore}-${baseHud.awayScore} en el Gargantini."
            else -> "Derrota ${baseHud.homeScore}-${baseHud.awayScore}. ¡A mejorar las instalaciones!"
        }
        hud = baseHud.copy(
            phase = MatchPhase.FULL_TIME,
            attendance = attendance,
            revenue = totalRevenue,
            expenses = expenses,
            netProfit = netProfit,
            happinessDelta = happinessDelta,
            commentary = resultMsg
        )
    }

    companion object {
        const val GOAL_LINE_X = 50.8f
        const val GOAL_HALF_W = 7.25f
        const val GOAL_HEIGHT = 4.6f
        const val PITCH_HALF_Z = 32.5f
        const val BALL_RADIUS = 0.56f
        const val GRAVITY = 19.2f
        const val KICK_ANIM_DUR = 0.34f
        const val DIVE_ANIM_DUR = 0.68f
        const val FLARE_DURATION_SECONDS = 15f
    }
}

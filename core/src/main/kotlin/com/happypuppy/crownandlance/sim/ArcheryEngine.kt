package com.happypuppy.crownandlance.sim

import kotlin.math.hypot
import kotlin.math.sin

enum class ArcheryHitRing(val label: String, val points: Int) {
    BULLSEYE("BULLSEYE!", 50),
    GOLD("INNER GOLD", 30),
    RED("RED RING", 20),
    BLUE("OUTER RING", 10),
    MISS("WIDE MISS", 0),
}

enum class ArcheryOutcome {
    IN_PROGRESS,
    VICTORY,
    COMPLETE,
}

data class ArcheryArrowFlight(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val progress: Float, // 0..1
    val active: Boolean,
)

data class ArcheryStuckArrow(
    val offsetX: Float,
    val offsetY: Float,
    val ring: ArcheryHitRing,
)

/**
 * Pure-Kotlin simulation for the Royal Archery Contest minigame (inspired by Robin Hood:
 * Defender of the Crown). Players aim with breath sway, compensate for shifting Sherwood
 * crosswinds, draw bowstring tension, and release arrows across 3 progressive ranges.
 */
class ArcheryEngine(
    val archerHouse: HouseId = HouseId.ASHFORD,
    val season: Season = Season.SPRING,
    val difficulty: Difficulty = Difficulty.KNIGHT,
    seed: Long = 9021L,
) {
    private val rng = SplitMix64(seed)
    private var accumulator = 0f

    var roundNumber: Int = 1 // 1 = Near, 2 = Wind Crossrange, 3 = Moving Target
        private set
    var arrowsRemaining: Int = TOTAL_ARROWS
        private set
    var totalScore: Int = 0
        private set

    val targetWinScore: Int = when (difficulty) {
        Difficulty.SQUIRE -> 110
        Difficulty.KNIGHT -> 140
        Difficulty.SOVEREIGN -> 170
    }

    // Aim reticule in normalized target arena [-140..140] x [-95..95]
    var aimX: Float = 0f
        private set
    var aimY: Float = 0f
        private set
    var swayX: Float = 0f
        private set
    var swayY: Float = 0f
        private set

    // Target center in arena (moves horizontally on Round 3)
    var targetOffsetX: Float = 0f
        private set
    var targetOffsetY: Float = 0f
        private set

    var windX: Float = 0f
        private set

    var isDrawing: Boolean = false
        private set
    var drawTension: Float = 0f // 0..1 (sweet spot 0.72..0.95)
        private set

    var activeArrow: ArcheryArrowFlight? = null
        private set
    val stuckArrows: MutableList<ArcheryStuckArrow> = ArrayList(TOTAL_ARROWS)

    var outcome: ArcheryOutcome = ArcheryOutcome.IN_PROGRESS
        private set
    var lastShotRing: ArcheryHitRing? = null
        private set
    var lastFeedback: String = "Drag to aim, hold DRAW & release to loose!"
        private set

    private var elapsed: Float = 0f

    val effectiveAimX: Float get() = aimX + swayX
    val effectiveAimY: Float get() = aimY + swayY

    val targetRadiusScale: Float
        get() = when (roundNumber) {
            1 -> 1.0f
            2 -> 0.88f
            else -> 0.80f
        }

    init {
        configureRound(1)
    }

    private fun configureRound(round: Int) {
        roundNumber = round
        targetOffsetX = 0f
        targetOffsetY = 0f
        windX = when (round) {
            1 -> if (season == Season.SUMMER) 0f else rng.nextFloatRange(-8f, 8f)
            2 -> rng.nextFloatRange(-22f, 22f)
            else -> rng.nextFloatRange(-26f, 26f)
        }
        if (round == 2 && kotlin.math.abs(windX) < 8f) {
            windX = if (windX >= 0f) 14f else -14f
        }
        stuckArrows.clear()
    }

    fun moveAim(dx: Float, dy: Float) {
        if (outcome != ArcheryOutcome.IN_PROGRESS) return
        aimX = (aimX + dx).coerceIn(-140f, 140f)
        aimY = (aimY + dy).coerceIn(-95f, 95f)
    }

    fun setAim(x: Float, y: Float) {
        if (outcome != ArcheryOutcome.IN_PROGRESS) return
        aimX = x.coerceIn(-140f, 140f)
        aimY = y.coerceIn(-95f, 95f)
    }

    fun beginDraw() {
        if (outcome != ArcheryOutcome.IN_PROGRESS || activeArrow?.active == true || arrowsRemaining <= 0) return
        isDrawing = true
    }

    fun releaseArrow(): Boolean {
        if (!isDrawing || outcome != ArcheryOutcome.IN_PROGRESS || activeArrow?.active == true || arrowsRemaining <= 0) {
            isDrawing = false
            return false
        }
        isDrawing = false
        val power = drawTension.coerceIn(0.30f, 1.0f)
        drawTension = 0f

        // Under-drawn shots drop low; wind pushes arrow horizontally proportionally to range
        val dropY = (1f - power) * -54f
        val windDriftX = windX * (0.75f + roundNumber * 0.25f)
        val landX = effectiveAimX + windDriftX
        val landY = effectiveAimY + dropY

        arrowsRemaining -= 1
        activeArrow = ArcheryArrowFlight(
            startX = 0f,
            startY = -125f,
            endX = landX,
            endY = landY,
            progress = 0f,
            active = true,
        )
        return true
    }

    /**
     * Quick fire helper (for explicit button tap when already aimed).
     */
    fun quickFireAtCurrentAim(): Boolean {
        if (outcome != ArcheryOutcome.IN_PROGRESS || activeArrow?.active == true || arrowsRemaining <= 0) return false
        isDrawing = true
        drawTension = if (drawTension >= 0.45f) drawTension else 0.88f
        return releaseArrow()
    }

    fun step(rawDt: Float): ArcheryHitRing? {
        if (outcome != ArcheryOutcome.IN_PROGRESS) return null
        val dt = rawDt.coerceIn(0f, 0.05f)
        accumulator += dt
        var landedRing: ArcheryHitRing? = null
        var substeps = 0
        while (accumulator >= STEP && substeps < 4 && outcome == ArcheryOutcome.IN_PROGRESS) {
            val ring = fixedTick(STEP)
            if (ring != null) landedRing = ring
            accumulator -= STEP
            substeps++
        }
        return landedRing
    }

    private fun fixedTick(dt: Float): ArcheryHitRing? {
        elapsed += dt

        // Breath sway (calmer while drawing cleanly, shakes if held too long past full draw)
        val baseSway = (14f - archerHouse.jousting * 0.7f).coerceIn(6f, 12f)
        val drawFactor = when {
            !isDrawing -> 1.0f
            drawTension < 0.96f -> 0.55f
            else -> 1.15f
        }
        swayX = sin(elapsed * 2.4f) * baseSway * drawFactor
        swayY = sin(elapsed * 3.7f) * baseSway * 0.65f * drawFactor

        // Round 3 moving target pendulum
        if (roundNumber == 3) {
            val moveSpeed = when (difficulty) {
                Difficulty.SQUIRE -> 1.25f
                Difficulty.KNIGHT -> 1.65f
                Difficulty.SOVEREIGN -> 2.05f
            }
            targetOffsetX = sin(elapsed * moveSpeed) * 76f
        }

        if (isDrawing) {
            drawTension = (drawTension + dt * 0.92f).coerceAtMost(1.0f)
        }

        val arrow = activeArrow
        if (arrow != null && arrow.active) {
            val nextProg = (arrow.progress + dt * 3.6f).coerceAtMost(1f)
            if (nextProg >= 1f) {
                activeArrow = arrow.copy(progress = 1f, active = false)
                return resolveArrowImpact(arrow.endX, arrow.endY)
            } else {
                activeArrow = arrow.copy(progress = nextProg)
            }
        }
        return null
    }

    fun evaluateRing(landX: Float, landY: Float): ArcheryHitRing {
        val dist = hypot(landX - targetOffsetX, landY - targetOffsetY)
        val s = targetRadiusScale
        return when {
            dist <= 15f * s -> ArcheryHitRing.BULLSEYE
            dist <= 30f * s -> ArcheryHitRing.GOLD
            dist <= 48f * s -> ArcheryHitRing.RED
            dist <= 68f * s -> ArcheryHitRing.BLUE
            else -> ArcheryHitRing.MISS
        }
    }

    private fun resolveArrowImpact(landX: Float, landY: Float): ArcheryHitRing {
        val ring = evaluateRing(landX, landY)
        lastShotRing = ring
        totalScore += ring.points
        stuckArrows.add(ArcheryStuckArrow(landX - targetOffsetX, landY - targetOffsetY, ring))
        lastFeedback = "${ring.label} (+${ring.points} pts) | Total: $totalScore"

        val arrowsUsed = TOTAL_ARROWS - arrowsRemaining
        if (arrowsRemaining <= 0) {
            outcome = if (totalScore >= targetWinScore) ArcheryOutcome.VICTORY else ArcheryOutcome.COMPLETE
            lastFeedback = if (outcome == ArcheryOutcome.VICTORY) {
                "TOURNAMENT CHAMPION! Score $totalScore / $targetWinScore!"
            } else {
                "Contest complete! Final Score: $totalScore (Goal: $targetWinScore)"
            }
        } else if (arrowsUsed == 2 && roundNumber == 1) {
            configureRound(2)
            lastFeedback = "${ring.label} (+${ring.points}) - Round 2: Crosswind!"
        } else if (arrowsUsed == 4 && roundNumber == 2) {
            configureRound(3)
            lastFeedback = "${ring.label} (+${ring.points}) - Round 3: Moving Target!"
        }
        return ring
    }

    fun goldPurseEarned(): Int = when {
        totalScore >= targetWinScore + 50 -> 35
        totalScore >= targetWinScore -> 24
        totalScore >= targetWinScore - 40 -> 12
        else -> 5
    }

    fun fameEarned(): Int = when {
        totalScore >= targetWinScore + 40 -> 2
        totalScore >= targetWinScore -> 1
        else -> 0
    }

    companion object {
        const val STEP = 1f / 60f
        const val TOTAL_ARROWS = 6
    }
}

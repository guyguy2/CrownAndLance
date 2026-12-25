package com.happypuppy.crownandlance.sim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class JoustSubPhase {
    CHARGE,
    AIM_IMPACT,
    ROUND_RESULT,
    MATCH_OVER,
}

enum class JoustHitZone(val label: String, val points: Int) {
    HELM_CREST("Helm Crest (Unhorsed!)", 3),
    SHIELD_BOSS("Shield Shatter", 2),
    PAULDRON("Glancing Blow", 1),
    MISS("Clean Miss", 0),
    HORSE_LOW("Foul! Low Lance", -1),
}

data class JoustRoundSummary(
    val roundNumber: Int,
    val playerZone: JoustHitZone,
    val rivalZone: JoustHitZone,
    val unhorsedVictory: Boolean,
    val message: String,
)

class JoustEngine(
    val playerHouse: HouseId,
    val rivalHouse: HouseId,
    val wager: JoustWager,
    val season: Season,
    seed: Long = 77L,
) {
    private val rng = SplitMix64(seed)
    private var accumulator = 0f

    var subPhase: JoustSubPhase = JoustSubPhase.CHARGE
        private set
    var roundNumber: Int = 1
        private set
    var playerScore: Int = 0
        private set
    var rivalScore: Int = 0
        private set

    var roundElapsed: Float = 0f
        private set
    var distanceNormalized: Float = 1f // 1.0 (far) -> 0.0 (impact)
        private set
    var chargeMomentum: Float = 1.0f
        private set

    // Aim coordinates in normalized target box [-100..100] around rival torso center (0, 0)
    var reticuleX: Float = 0f
        private set
    var reticuleY: Float = 0f
        private set
    var swayOffsetX: Float = 0f
        private set
    var swayOffsetY: Float = 0f
        private set

    var impactRingActive: Boolean = false
        private set
    var spurPulseActive: Boolean = false
        private set
    var lastSpurGood: Boolean? = null
        private set
    var lastRoundSummary: JoustRoundSummary? = null
        private set
    var matchWon: Boolean? = null
        private set
    var foulDisqualified: Boolean = false
        private set

    private var spamPenaltySway: Float = 0f
    private var lastSpurTapTime: Float = -10f
    private var strikePressedThisRound: Boolean = false

    val effectiveX: Float get() = reticuleX + swayOffsetX
    val effectiveY: Float get() = reticuleY + swayOffsetY

    val swayAmplitude: Float
        get() {
            val base = maxOf(6f, 24f - playerHouse.jousting * 1.8f)
            val traitScale = if (playerHouse == HouseId.IRONHORN) 0.65f else 1f
            return base * traitScale + spamPenaltySway
        }

    fun step(rawDt: Float) {
        if (subPhase == JoustSubPhase.ROUND_RESULT || subPhase == JoustSubPhase.MATCH_OVER) return
        val dt = rawDt.coerceIn(0f, 0.05f)
        accumulator += dt
        var substeps = 0
        while (accumulator >= STEP && substeps < MAX_SUBSTEPS &&
            subPhase != JoustSubPhase.ROUND_RESULT && subPhase != JoustSubPhase.MATCH_OVER
        ) {
            fixedTick(STEP)
            accumulator -= STEP
            substeps++
        }
    }

    private fun fixedTick(dt: Float) {
        roundElapsed += dt
        spamPenaltySway = (spamPenaltySway - dt * 4.5f).coerceAtLeast(0f)

        // Figure-eight sway
        val freq = 3.8f + chargeMomentum * 1.1f
        val amp = swayAmplitude
        swayOffsetX = sin(roundElapsed * freq) * amp
        swayOffsetY = sin(roundElapsed * freq * 2f) * amp * 0.55f

        // Spur cadence pulse every 0.42s during Charge
        val phaseInBeat = roundElapsed % SPUR_CADENCE_SECONDS
        spurPulseActive = roundElapsed < CHARGE_END_SECONDS &&
            (phaseInBeat <= SPUR_WINDOW_SECONDS || phaseInBeat >= SPUR_CADENCE_SECONDS - SPUR_WINDOW_SECONDS)

        if (roundElapsed < CHARGE_END_SECONDS) {
            subPhase = JoustSubPhase.CHARGE
            val t = (roundElapsed / CHARGE_END_SECONDS).coerceIn(0f, 1f)
            distanceNormalized = 1f - t * 0.75f
            impactRingActive = false
        } else if (roundElapsed < ROUND_IMPACT_END_SECONDS) {
            subPhase = JoustSubPhase.AIM_IMPACT
            val t = ((roundElapsed - CHARGE_END_SECONDS) / (ROUND_IMPACT_END_SECONDS - CHARGE_END_SECONDS)).coerceIn(0f, 1f)
            distanceNormalized = (0.25f * (1f - t)).coerceAtLeast(0f)
            impactRingActive = roundElapsed >= IMPACT_RING_START_SECONDS && roundElapsed <= IMPACT_RING_END_SECONDS
        } else {
            // Timed out without pressing Strike -> treat as late glancing/miss resolution
            resolveTilt(onTimeStrike = false)
        }
    }

    fun tapSpur(): Boolean {
        if (subPhase != JoustSubPhase.CHARGE) return false
        if (roundElapsed - lastSpurTapTime < 0.18f) {
            spamPenaltySway = (spamPenaltySway + 3.5f).coerceAtMost(12f)
            lastSpurGood = false
            return false
        }
        lastSpurTapTime = roundElapsed
        return if (spurPulseActive) {
            chargeMomentum = (chargeMomentum + 0.11f).coerceAtMost(MAX_MOMENTUM)
            lastSpurGood = true
            true
        } else {
            spamPenaltySway = (spamPenaltySway + 2.5f).coerceAtMost(12f)
            lastSpurGood = false
            false
        }
    }

    fun moveAim(dx: Float, dy: Float) {
        if (subPhase == JoustSubPhase.ROUND_RESULT || subPhase == JoustSubPhase.MATCH_OVER) return
        reticuleX = (reticuleX + dx).coerceIn(-85f, 85f)
        reticuleY = (reticuleY + dy).coerceIn(-85f, 85f)
    }

    fun setAim(x: Float, y: Float) {
        if (subPhase == JoustSubPhase.ROUND_RESULT || subPhase == JoustSubPhase.MATCH_OVER) return
        reticuleX = x.coerceIn(-85f, 85f)
        reticuleY = y.coerceIn(-85f, 85f)
    }

    fun pressStrike(): JoustRoundSummary? {
        if (subPhase != JoustSubPhase.AIM_IMPACT || strikePressedThisRound) return null
        strikePressedThisRound = true
        return resolveTilt(onTimeStrike = impactRingActive)
    }

    fun evaluateHitZone(x: Float, y: Float, onTime: Boolean): JoustHitZone {
        if (y < -42f && abs(x) < 42f) {
            return JoustHitZone.HORSE_LOW
        }
        if (!onTime) {
            val d = hypot(x, y)
            return if (d <= 22f) JoustHitZone.PAULDRON else JoustHitZone.MISS
        }
        val helmDist = hypot(x - HELM_CENTER_X, y - HELM_CENTER_Y)
        if (helmDist <= HELM_RADIUS) {
            return JoustHitZone.HELM_CREST
        }
        val shieldDist = hypot(x - SHIELD_CENTER_X, y - SHIELD_CENTER_Y)
        if (shieldDist <= SHIELD_RADIUS) {
            return if (shieldDist <= 7f && chargeMomentum >= 1.28f) {
                JoustHitZone.HELM_CREST
            } else {
                JoustHitZone.SHIELD_BOSS
            }
        }
        val pauldronDist = hypot(x - PAULDRON_CENTER_X, y - PAULDRON_CENTER_Y)
        if (pauldronDist <= PAULDRON_RADIUS) {
            return JoustHitZone.PAULDRON
        }
        return JoustHitZone.MISS
    }

    private fun resolveTilt(onTimeStrike: Boolean): JoustRoundSummary {
        accumulator = 0f
        val zone = evaluateHitZone(effectiveX, effectiveY, onTimeStrike)
        val rivalAccuracy = (0.35f + rivalHouse.jousting * 0.055f).coerceIn(0.25f, 0.85f)
        val rivalRoll = rng.nextFloat()
        val rivalZone = when {
            rivalRoll < rivalAccuracy * 0.14f -> JoustHitZone.HELM_CREST
            rivalRoll < rivalAccuracy * 0.65f -> JoustHitZone.SHIELD_BOSS
            rivalRoll < rivalAccuracy -> JoustHitZone.PAULDRON
            else -> JoustHitZone.MISS
        }

        if (zone == JoustHitZone.HORSE_LOW) {
            foulDisqualified = true
            matchWon = false
            subPhase = JoustSubPhase.MATCH_OVER
            val summary = JoustRoundSummary(roundNumber, zone, rivalZone, false, "Foul! Your lance struck the steed.")
            lastRoundSummary = summary
            return summary
        }

        val playerUnhorsedRival = zone == JoustHitZone.HELM_CREST
        val rivalUnhorsedPlayer = !playerUnhorsedRival && rivalZone == JoustHitZone.HELM_CREST

        if (playerUnhorsedRival) {
            playerScore += 3
            matchWon = true
            subPhase = JoustSubPhase.MATCH_OVER
            val summary = JoustRoundSummary(roundNumber, zone, rivalZone, true, "UNHORSED! Direct helm crest impact!")
            lastRoundSummary = summary
            return summary
        }
        if (rivalUnhorsedPlayer) {
            rivalScore += 3
            matchWon = false
            subPhase = JoustSubPhase.MATCH_OVER
            val summary = JoustRoundSummary(roundNumber, zone, rivalZone, false, "${rivalHouse.lordName} unhorses you!")
            lastRoundSummary = summary
            return summary
        }

        playerScore += zone.points
        rivalScore += rivalZone.points

        if (roundNumber >= MAX_ROUNDS || (roundNumber == 2 && abs(playerScore - rivalScore) >= 3)) {
            matchWon = playerScore >= rivalScore
            subPhase = JoustSubPhase.MATCH_OVER
        } else {
            subPhase = JoustSubPhase.ROUND_RESULT
        }

        val summary = JoustRoundSummary(
            roundNumber = roundNumber,
            playerZone = zone,
            rivalZone = rivalZone,
            unhorsedVictory = false,
            message = "Tilt $roundNumber: ${zone.label} vs ${rivalZone.label}",
        )
        lastRoundSummary = summary
        return summary
    }

    fun startNextRound(): Boolean {
        if (subPhase != JoustSubPhase.ROUND_RESULT || roundNumber >= MAX_ROUNDS) return false
        roundNumber += 1
        roundElapsed = 0f
        distanceNormalized = 1f
        chargeMomentum = 1.0f
        reticuleX = 0f
        reticuleY = 0f
        spamPenaltySway = 0f
        lastSpurGood = null
        lastSpurTapTime = -10f
        accumulator = 0f
        impactRingActive = false
        strikePressedThisRound = false
        subPhase = JoustSubPhase.CHARGE
        return true
    }

    companion object {
        const val STEP = 1f / 60f
        const val MAX_SUBSTEPS = 4
        const val MAX_ROUNDS = 3
        const val CHARGE_END_SECONDS = 2.2f
        const val IMPACT_RING_START_SECONDS = 3.05f
        const val IMPACT_RING_END_SECONDS = 3.40f
        const val ROUND_IMPACT_END_SECONDS = 3.60f
        const val SPUR_CADENCE_SECONDS = 0.42f
        const val SPUR_WINDOW_SECONDS = 0.11f
        const val MAX_MOMENTUM = 1.45f

        const val HELM_CENTER_X = 0f
        const val HELM_CENTER_Y = 34f
        const val HELM_RADIUS = 13f

        const val SHIELD_CENTER_X = -12f
        const val SHIELD_CENTER_Y = 2f
        const val SHIELD_RADIUS = 22f

        const val PAULDRON_CENTER_X = 20f
        const val PAULDRON_CENTER_Y = 14f
        const val PAULDRON_RADIUS = 18f
    }
}

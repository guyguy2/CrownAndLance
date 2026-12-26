package com.happypuppy.crownandlance.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Reusable zero-allocation output holder for articulated knight walk poses in the Raid duel.
 * Angles are in degrees in libGDX Y-up space (+ = counter-clockwise / swing downward limb right).
 */
class WalkPose {
    var backThighDeg: Float = 0f
    var backShinDeg: Float = 0f
    var backHipLiftY: Float = 0f
    var frontThighDeg: Float = 0f
    var frontShinDeg: Float = 0f
    var frontHipLiftY: Float = 0f
    var bodyBobY: Float = 0f
    var torsoLeanDeg: Float = 0f
    var shadowScaleX: Float = 1f
}

/**
 * Pure-Kotlin deterministic walk-cycle kinematics for fighting knights in [RaidEngine].
 * Advances walk phase proportionally to signed horizontal displacement so both forward and
 * backward steps match travel direction without foot sliding or wall-moonwalking.
 */
object RaidWalkKinematics {
    const val STRIDE_SIM_DISTANCE = 112f
    const val PHASE_PER_SIM_UNIT = (2.0 * PI / STRIDE_SIM_DISTANCE).toFloat()
    const val BLEND_IN_RATE = 12f
    const val BLEND_OUT_RATE = 9f

    const val MAX_THIGH_SWING_DEG = 28f
    const val BASE_KNEE_BEND_DEG = 6f
    const val MAX_KNEE_FLEX_DEG = 42f
    const val SWING_HIP_LIFT_WORLD = 6f
    const val BOB_AMPLITUDE_WORLD = 4.5f
    const val BOB_AMPLITUDE_REDUCED = 1.5f
    const val TORSO_LEAN_DEG = 3.5f
    const val TORSO_LEAN_REDUCED = 1.0f

    private const val TWO_PI = (2.0 * PI).toFloat()
    private const val PI_F = PI.toFloat()

    fun advancePhase(currentPhase: Float, deltaSimX: Float): Float {
        var next = currentPhase + deltaSimX * PHASE_PER_SIM_UNIT
        while (next >= TWO_PI) next -= TWO_PI
        while (next < 0f) next += TWO_PI
        return next
    }

    fun approachBlend(currentBlend: Float, target: Float, dt: Float): Float {
        if (dt <= 0f) return currentBlend.coerceIn(0f, 1f)
        val rate = if (target > currentBlend) BLEND_IN_RATE else BLEND_OUT_RATE
        val step = rate * dt
        return when {
            currentBlend < target -> (currentBlend + step).coerceAtMost(target)
            currentBlend > target -> (currentBlend - step).coerceAtLeast(target)
            else -> target
        }.coerceIn(0f, 1f)
    }

    fun computePose(
        walkPhase: Float,
        walkBlend: Float,
        velocityX: Float,
        facingSign: Float,
        neutralBackThighDeg: Float,
        neutralBackShinDeg: Float,
        neutralFrontThighDeg: Float,
        neutralFrontShinDeg: Float,
        reducedMotion: Boolean = false,
        out: WalkPose,
    ) {
        val blend = walkBlend.coerceIn(0f, 1f)
        if (blend <= 0.0001f) {
            out.backThighDeg = neutralBackThighDeg
            out.backShinDeg = neutralBackShinDeg
            out.backHipLiftY = 0f
            out.frontThighDeg = neutralFrontThighDeg
            out.frontShinDeg = neutralFrontShinDeg
            out.frontHipLiftY = 0f
            out.bodyBobY = 0f
            out.torsoLeanDeg = 0f
            out.shadowScaleX = 1f
            return
        }

        // Back leg (phase p)
        val backSwing = sin(walkPhase)
        val backLift = max(0f, cos(walkPhase))
        val targetBackThigh = backSwing * MAX_THIGH_SWING_DEG
        val targetBackShin = targetBackThigh * (0.55f + 0.45f * backLift) -
            facingSign * (BASE_KNEE_BEND_DEG + backLift * MAX_KNEE_FLEX_DEG)

        // Front leg (phase p + PI, opposite half-cycle)
        val frontPhase = walkPhase + PI_F
        val frontSwing = sin(frontPhase)
        val frontLift = max(0f, cos(frontPhase))
        val targetFrontThigh = frontSwing * MAX_THIGH_SWING_DEG
        val targetFrontShin = targetFrontThigh * (0.55f + 0.45f * frontLift) -
            facingSign * (BASE_KNEE_BEND_DEG + frontLift * MAX_KNEE_FLEX_DEG)

        out.backThighDeg = lerp(neutralBackThighDeg, targetBackThigh, blend)
        out.backShinDeg = lerp(neutralBackShinDeg, targetBackShin, blend)
        out.backHipLiftY = backLift * SWING_HIP_LIFT_WORLD * blend

        out.frontThighDeg = lerp(neutralFrontThighDeg, targetFrontThigh, blend)
        out.frontShinDeg = lerp(neutralFrontShinDeg, targetFrontShin, blend)
        out.frontHipLiftY = frontLift * SWING_HIP_LIFT_WORLD * blend

        val bobAmp = if (reducedMotion) BOB_AMPLITUDE_REDUCED else BOB_AMPLITUDE_WORLD
        out.bodyBobY = (1f - abs(backSwing)) * bobAmp * blend

        val dirSign = when {
            velocityX > 1f -> 1f
            velocityX < -1f -> -1f
            else -> 0f
        }
        val leanAmp = if (reducedMotion) TORSO_LEAN_REDUCED else TORSO_LEAN_DEG
        out.torsoLeanDeg = -dirSign * leanAmp * blend
        out.shadowScaleX = 1f + (abs(backSwing) - 0.5f) * 0.22f * blend
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

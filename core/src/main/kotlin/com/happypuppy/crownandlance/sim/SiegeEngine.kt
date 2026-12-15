package com.happypuppy.crownandlance.sim

import kotlin.math.cos
import kotlin.math.sin

enum class SiegeAmmoType(val label: String, val goldCost: Int) {
    BOULDER("Wall-Breaker Boulder", 0),
    FIRE_POT("Alchemical Fire Pot", 4),
    MORALE_VOLLEY("Brimstone Morale", 3),
}

enum class SiegeOutcome {
    IN_PROGRESS,
    BREACHED,
    MORALE_SURRENDER,
    OUT_OF_AMMO,
}

data class SiegeProjectileState(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val ammoType: SiegeAmmoType,
    val active: Boolean,
)

class SiegeEngine(
    val catapultCount: Int,
    val season: Season,
    val defenderGarrisonCount: Int,
    seed: Long = 880L,
) {
    private val rng = SplitMix64(seed)

    var outerWallHp: Int = 100
        private set
    var gatehouseHp: Int = 100
        private set
    var battlementHp: Int = 80
        private set
    var garrisonMorale: Int = 100
        private set
    var garrisonRemaining: Int = defenderGarrisonCount.coerceAtLeast(4)
        private set

    var ammoRemaining: Int = minOf(9, maxOf(4, catapultCount.coerceAtLeast(1) * 3))
        private set

    var selectedAmmo: SiegeAmmoType = SiegeAmmoType.BOULDER
    var aimAngleDeg: Float = 42f
        set(value) { field = value.coerceIn(18f, 74f) }
    var aimPower: Float = 72f
        set(value) { field = value.coerceIn(35f, 100f) }

    val wind: Float = when (season) {
        Season.SUMMER -> 0f
        Season.SPRING -> rng.nextFloatRange(-4f, 4f)
        Season.AUTUMN -> rng.nextFloatRange(-8f, 8f)
        Season.WINTER -> rng.nextFloatRange(-12f, 12f)
    }

    var projectile: SiegeProjectileState? = null
        private set
    var lastShotGhostX: Float? = null
        private set
    var lastShotGhostY: Float? = null
        private set
    var lastImpactMessage: String = "Adjust angle & power, then tap LOOSE!"
        private set
    var outcome: SiegeOutcome = SiegeOutcome.IN_PROGRESS
        private set

    var goldSpentOnSpecialAmmo: Int = 0
        private set

    val isKeepBreached: Boolean
        get() = outerWallHp <= 0 || gatehouseHp <= 0

    fun adjustAngle(delta: Float) {
        aimAngleDeg = (aimAngleDeg + delta).coerceIn(18f, 74f)
    }

    fun adjustPower(delta: Float) {
        aimPower = (aimPower + delta).coerceIn(35f, 100f)
    }

    fun fire(availableGold: Int): Boolean {
        if (outcome != SiegeOutcome.IN_PROGRESS) return false
        if (projectile?.active == true) return false
        if (ammoRemaining <= 0) return false
        if (availableGold < selectedAmmo.goldCost) {
            lastImpactMessage = "Need ${selectedAmmo.goldCost}g for ${selectedAmmo.label}!"
            return false
        }

        ammoRemaining -= 1
        goldSpentOnSpecialAmmo += selectedAmmo.goldCost

        val rad = Math.toRadians(aimAngleDeg.toDouble()).toFloat()
        val launchSpeed = 290f + aimPower * 4.2f
        projectile = SiegeProjectileState(
            x = CATAPULT_X,
            y = CATAPULT_Y,
            vx = cos(rad) * launchSpeed,
            vy = sin(rad) * launchSpeed,
            ammoType = selectedAmmo,
            active = true,
        )
        return true
    }

    /**
     * Sub-stepped 240 Hz integration (dt / 4) preventing wall tunneling even at 100% power.
     */
    fun step(rawDt: Float): Boolean {
        val p = projectile ?: return false
        if (!p.active) return false
        val clampedDt = rawDt.coerceIn(0f, 0.05f)
        val subDt = clampedDt / SUBSTEPS
        var cur = p
        for (i in 0 until SUBSTEPS) {
            val drag = if (cur.ammoType == SiegeAmmoType.FIRE_POT) 1.30f else 0.85f
            val nextVx = cur.vx + wind * WIND_ACCEL_SCALE * drag * subDt
            val nextVy = cur.vy - GRAVITY * subDt
            val nextX = cur.x + nextVx * subDt
            val nextY = cur.y + nextVy * subDt
            cur = cur.copy(x = nextX, y = nextY, vx = nextVx, vy = nextVy)

            val hitZone = detectZoneHit(cur.x, cur.y)
            if (hitZone != null) {
                applyImpact(cur, hitZone)
                return true
            }
            if (cur.y <= GROUND_Y || cur.x > WORLD_MAX_X || cur.x < 0f) {
                lastShotGhostX = cur.x.coerceIn(0f, WORLD_MAX_X)
                lastShotGhostY = GROUND_Y + 6f
                projectile = cur.copy(active = false)
                lastImpactMessage = if (cur.x < CASTLE_OUTER_WALL_X) "Short of the moat!" else "Overshot the keep!"
                checkAmmoExhausted()
                return true
            }
        }
        projectile = cur
        return false
    }

    private enum class CastleZone {
        OUTER_WALL,
        GATEHOUSE,
        BATTLEMENT,
    }

    private fun detectZoneHit(x: Float, y: Float): CastleZone? {
        if (x in CASTLE_OUTER_WALL_X..(CASTLE_OUTER_WALL_X + 54f) && y in GROUND_Y..(GROUND_Y + 145f)) {
            return CastleZone.OUTER_WALL
        }
        if (x in (CASTLE_OUTER_WALL_X + 54f)..(CASTLE_OUTER_WALL_X + 122f) && y in GROUND_Y..(GROUND_Y + 135f)) {
            return CastleZone.GATEHOUSE
        }
        if (x in (CASTLE_OUTER_WALL_X + 122f)..CASTLE_MAX_X && y in GROUND_Y..(GROUND_Y + 205f)) {
            return CastleZone.BATTLEMENT
        }
        return null
    }

    private fun applyImpact(cur: SiegeProjectileState, zone: CastleZone) {
        lastShotGhostX = cur.x
        lastShotGhostY = cur.y
        projectile = cur.copy(active = false)

        val springMudMult = if (season == Season.SPRING) 0.90f else 1.0f
        when (cur.ammoType) {
            SiegeAmmoType.BOULDER -> {
                val dmg = (rng.nextIntRange(34, 48) * springMudMult).toInt()
                when (zone) {
                    CastleZone.OUTER_WALL -> {
                        outerWallHp = (outerWallHp - dmg).coerceAtLeast(0)
                        gatehouseHp = (gatehouseHp - dmg / 4).coerceAtLeast(0)
                        lastImpactMessage = "Boulder smashes Outer Wall (-$dmg HP)!"
                    }
                    CastleZone.GATEHOUSE -> {
                        gatehouseHp = (gatehouseHp - dmg).coerceAtLeast(0)
                        outerWallHp = (outerWallHp - dmg / 4).coerceAtLeast(0)
                        lastImpactMessage = "Boulder splinters Gatehouse (-$dmg HP)!"
                    }
                    CastleZone.BATTLEMENT -> {
                        battlementHp = (battlementHp - dmg).coerceAtLeast(0)
                        garrisonMorale = (garrisonMorale - 18).coerceAtLeast(0)
                        lastImpactMessage = "Boulder rocks Battlement (-$dmg HP, -18 Morale)!"
                    }
                }
            }
            SiegeAmmoType.FIRE_POT -> {
                val pct = rng.nextFloatRange(0.18f, 0.28f)
                val killed = (garrisonRemaining * pct).toInt().coerceAtLeast(1)
                garrisonRemaining = (garrisonRemaining - killed).coerceAtLeast(0)
                garrisonMorale = (garrisonMorale - 22).coerceAtLeast(0)
                battlementHp = (battlementHp - 16).coerceAtLeast(0)
                lastImpactMessage = "Alchemical Fire engulfs defenders (-$killed troops, -22 Morale)!"
            }
            SiegeAmmoType.MORALE_VOLLEY -> {
                val masonry = (10 * springMudMult).toInt()
                outerWallHp = (outerWallHp - masonry).coerceAtLeast(0)
                garrisonMorale = (garrisonMorale - 32).coerceAtLeast(0)
                lastImpactMessage = "Brimstone shriek shakes garrison (-32 Morale)!"
            }
        }

        if (garrisonMorale <= 0 || garrisonRemaining <= 0) {
            outcome = SiegeOutcome.MORALE_SURRENDER
            lastImpactMessage = "Garrison throws down arms and surrenders!"
        } else if (isKeepBreached) {
            outcome = SiegeOutcome.BREACHED
            lastImpactMessage = "BREACH ACHIEVED! Ready to storm the keep!"
        } else {
            checkAmmoExhausted()
        }
    }

    private fun checkAmmoExhausted() {
        if (outcome == SiegeOutcome.IN_PROGRESS && ammoRemaining <= 0) {
            outcome = SiegeOutcome.OUT_OF_AMMO
        }
    }

    companion object {
        const val SUBSTEPS = 4 // 4 substeps per 60 Hz frame = 240 Hz integration
        const val GRAVITY = 280f
        const val WIND_ACCEL_SCALE = 3.2f
        const val CATAPULT_X = 110f
        const val CATAPULT_Y = 128f
        const val GROUND_Y = 88f
        const val CASTLE_OUTER_WALL_X = 640f
        const val CASTLE_MAX_X = 860f
        const val WORLD_MAX_X = 960f
    }
}

package com.happypuppy.crownandlance.sim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class BallistaBoltKind(val label: String, val speed: Float, val damage: Int, val piercing: Boolean) {
    HEAVY("HEAVY BOLT", 860f, 1, false),
    PIERCING("IRON PIERCE", 1040f, 2, true),
}

enum class BallistaEnemyKind(
    val label: String,
    val maxHp: Int,
    val speed: Float,
    val radiusX: Float,
    val radiusY: Float,
    val baseY: Float,
    val gateDamage: Int,
    val points: Int,
) {
    SHIELDMAN("Shield Vanguard", maxHp = 1, speed = 78f, radiusX = 24f, radiusY = 34f, baseY = 148f, gateDamage = 14, points = 100),
    BATTERING_RAM("Battering Ram", maxHp = 3, speed = 46f, radiusX = 46f, radiusY = 34f, baseY = 152f, gateDamage = 30, points = 240),
    SIEGE_TOWER("Archer Tower", maxHp = 2, speed = 34f, radiusX = 32f, radiusY = 58f, baseY = 198f, gateDamage = 22, points = 180),
}

enum class BallistaOutcome {
    IN_PROGRESS,
    VICTORY,
    DEFEAT,
}

data class BallistaBolt(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val kind: BallistaBoltKind,
    val active: Boolean,
    val hitsRemaining: Int,
    val hitTargetIds: Set<Int> = emptySet(),
)

data class BallistaTarget(
    val id: Int,
    val kind: BallistaEnemyKind,
    var x: Float,
    val y: Float,
    var hp: Int,
    val maxHp: Int,
    var active: Boolean = true,
    var hitFlashTimer: Float = 0f,
    var volleyTimer: Float = 4.5f,
)

/**
 * Pure-Kotlin simulation for the Ballista Defense minigame (zero libGDX / Android imports).
 * Defend the stone rampart gate with taut, fast low-arc heavy bolts, reload cadence, wind
 * deflection, piercing iron bolts, and advancing enemy waves (Shield Vanguards, Battering Rams,
 * and Archer Siege Towers).
 */
class BallistaEngine(
    val season: Season = Season.SPRING,
    val difficulty: Difficulty = Difficulty.KNIGHT,
    val isFortressDefense: Boolean = true,
    seed: Long = 3451L,
) {
    private val rng = SplitMix64(seed)
    private var accumulator = 0f
    private var nextTargetId = 1

    var aimAngleDeg: Float = 6f
        set(value) {
            field = value.coerceIn(MIN_ANGLE_DEG, MAX_ANGLE_DEG)
        }

    var tension: Float = 0.85f
        set(value) {
            field = value.coerceIn(0.45f, 1.0f)
        }

    var selectedBolt: BallistaBoltKind = BallistaBoltKind.HEAVY
    var piercingCooldown: Float = 0f
        private set

    var reloadTimer: Float = 0f
        private set

    var gateHp: Int = 100
        private set

    var wind: Float = initialWind()
        private set

    var waveNumber: Int = 1
        private set
    val totalWaves: Int = 2

    val totalTargetsToClear: Int = when (difficulty) {
        Difficulty.SQUIRE -> 9
        Difficulty.KNIGHT -> 11
        Difficulty.SOVEREIGN -> 13
    }

    var targetsSpawned: Int = 0
        private set
    var targetsDefeated: Int = 0
        private set
    var boltsFired: Int = 0
        private set
    var boltsHit: Int = 0
        private set
    var comboStreak: Int = 0
        private set
    var score: Int = 0
        private set

    var outcome: BallistaOutcome = BallistaOutcome.IN_PROGRESS
        private set

    var lastFeedback: String = "Drag to aim, tap fire! Hold the rampart!"
        private set

    val activeBolts: MutableList<BallistaBolt> = ArrayList(4)
    val targets: MutableList<BallistaTarget> = ArrayList(8)

    private var spawnTimer: Float = 0.35f
    private var elapsed: Float = 0f

    val canFire: Boolean
        get() = outcome == BallistaOutcome.IN_PROGRESS && reloadTimer <= 0f

    val piercingReady: Boolean
        get() = piercingCooldown <= 0f

    val reloadProgress: Float
        get() = (1f - reloadTimer / RELOAD_SECONDS).coerceIn(0f, 1f)

    val accuracyPercent: Int
        get() = if (boltsFired == 0) 100 else ((boltsHit * 100f) / boltsFired).toInt().coerceIn(0, 100)

    init {
        spawnNextTarget()
    }

    private fun initialWind(): Float = when (season) {
        Season.SUMMER -> 0f
        Season.SPRING -> rng.nextFloatRange(-3.5f, 3.5f)
        Season.AUTUMN -> rng.nextFloatRange(-6.5f, 6.5f)
        Season.WINTER -> rng.nextFloatRange(-8.5f, 8.5f)
    }

    fun adjustAimAngle(deltaDeg: Float) {
        aimAngleDeg += deltaDeg
    }

    fun aimAtWorldPoint(wx: Float, wy: Float) {
        val dx = (wx - BALLISTA_X).coerceAtLeast(40f)
        val dy = wy - BALLISTA_Y
        val angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
        aimAngleDeg = angleDeg
        val dist = hypot(dx, dy)
        tension = ((dist - 120f) / 620f).coerceIn(0.55f, 1.0f)
    }

    fun selectBolt(kind: BallistaBoltKind): Boolean {
        return when (kind) {
            BallistaBoltKind.HEAVY -> {
                selectedBolt = BallistaBoltKind.HEAVY
                true
            }
            BallistaBoltKind.PIERCING -> {
                if (piercingReady) {
                    selectedBolt = BallistaBoltKind.PIERCING
                    true
                } else {
                    false
                }
            }
        }
    }

    fun togglePiercingBolt(): Boolean {
        selectedBolt = if (selectedBolt == BallistaBoltKind.HEAVY && piercingReady) {
            BallistaBoltKind.PIERCING
        } else {
            BallistaBoltKind.HEAVY
        }
        return selectedBolt == BallistaBoltKind.PIERCING
    }

    fun fire(): Boolean {
        if (!canFire) return false
        val boltKind = if (selectedBolt == BallistaBoltKind.PIERCING && piercingReady) {
            piercingCooldown = PIERCING_COOLDOWN_SECONDS
            selectedBolt = BallistaBoltKind.HEAVY
            BallistaBoltKind.PIERCING
        } else {
            BallistaBoltKind.HEAVY
        }

        val speed = boltKind.speed * (0.72f + 0.28f * tension)
        val rad = Math.toRadians(aimAngleDeg.toDouble()).toFloat()
        activeBolts.add(
            BallistaBolt(
                x = BALLISTA_X + 34f,
                y = BALLISTA_Y + 6f,
                vx = cos(rad) * speed,
                vy = sin(rad) * speed,
                kind = boltKind,
                active = true,
                hitsRemaining = if (boltKind.piercing) 2 else 1,
            ),
        )
        boltsFired += 1
        reloadTimer = RELOAD_SECONDS
        return true
    }

    /**
     * Advances simulation with fixed 60 Hz steps and 4x projectile substeps (240 Hz).
     * Returns true if any target was hit or gate took damage on this step (for audio/haptic triggers).
     */
    fun step(rawDt: Float): BallistaStepEvents {
        if (outcome != BallistaOutcome.IN_PROGRESS) return BallistaStepEvents()
        val dt = rawDt.coerceIn(0f, 0.05f)
        accumulator += dt
        var hitTarget = false
        var destroyedTarget = false
        var gateDamaged = false
        var substeps = 0
        while (accumulator >= STEP && substeps < 4 && outcome == BallistaOutcome.IN_PROGRESS) {
            val ev = fixedTick(STEP)
            hitTarget = hitTarget || ev.hitTarget
            destroyedTarget = destroyedTarget || ev.destroyedTarget
            gateDamaged = gateDamaged || ev.gateDamaged
            accumulator -= STEP
            substeps++
        }
        return BallistaStepEvents(hitTarget, destroyedTarget, gateDamaged)
    }

    private fun fixedTick(dt: Float): BallistaStepEvents {
        elapsed += dt
        if (reloadTimer > 0f) reloadTimer = (reloadTimer - dt).coerceAtLeast(0f)
        if (piercingCooldown > 0f) piercingCooldown = (piercingCooldown - dt).coerceAtLeast(0f)

        var hitTarget = false
        var destroyedTarget = false
        var gateDamaged = false

        // Wave progression check
        val wave2Threshold = totalTargetsToClear / 2
        if (waveNumber == 1 && targetsDefeated >= wave2Threshold) {
            waveNumber = 2
            wind = when (season) {
                Season.SUMMER -> rng.nextFloatRange(-2.5f, 2.5f)
                else -> rng.nextFloatRange(-7.5f, 7.5f)
            }
            lastFeedback = "WAVE 2! Heavy Siege Rams incoming!"
        }

        // Spawn targets cleanly
        val aliveCount = targets.count { it.active }
        val maxConcurrent = if (waveNumber == 2) 4 else 3
        if (targetsSpawned < totalTargetsToClear && aliveCount < maxConcurrent) {
            spawnTimer -= dt
            if (spawnTimer <= 0f) {
                spawnNextTarget()
                val baseCadence = when (difficulty) {
                    Difficulty.SQUIRE -> 2.75f
                    Difficulty.KNIGHT -> 2.35f
                    Difficulty.SOVEREIGN -> 1.95f
                }
                spawnTimer = if (waveNumber == 2) baseCadence * 0.88f else baseCadence
            }
        }

        // Move targets & check gate breach
        val speedScale = when (difficulty) {
            Difficulty.SQUIRE -> 0.85f
            Difficulty.KNIGHT -> 1.0f
            Difficulty.SOVEREIGN -> 1.16f
        }
        for (i in targets.indices) {
            val t = targets[i]
            if (!t.active) continue
            if (t.hitFlashTimer > 0f) t.hitFlashTimer = (t.hitFlashTimer - dt).coerceAtLeast(0f)
            t.x -= t.kind.speed * speedScale * dt

            // Siege towers fire periodic harassing arrows if left standing mid-field
            if (t.kind == BallistaEnemyKind.SIEGE_TOWER && t.x < 720f && t.x > GATE_X + 60f) {
                t.volleyTimer -= dt
                if (t.volleyTimer <= 0f) {
                    t.volleyTimer = 4.6f
                    gateHp = (gateHp - 6).coerceAtLeast(0)
                    gateDamaged = true
                    lastFeedback = "Archer Tower volley hits rampart (-6 HP)!"
                }
            }

            if (t.x - t.kind.radiusX <= GATE_X) {
                t.active = false
                gateHp = (gateHp - t.kind.gateDamage).coerceAtLeast(0)
                gateDamaged = true
                comboStreak = 0
                lastFeedback = "${t.kind.label} slams the gate (-${t.kind.gateDamage} HP)!"
            }
        }

        // Sub-stepped bolt physics (240 Hz)
        val subDt = dt / BOLT_SUBSTEPS
        for (bIdx in activeBolts.indices) {
            var bolt = activeBolts[bIdx]
            if (!bolt.active) continue
            for (s in 0 until BOLT_SUBSTEPS) {
                val nextVx = bolt.vx + wind * WIND_ACCEL * subDt
                val nextVy = bolt.vy - GRAVITY * subDt
                val nextX = bolt.x + nextVx * subDt
                val nextY = bolt.y + nextVy * subDt
                bolt = bolt.copy(x = nextX, y = nextY, vx = nextVx, vy = nextVy)

                // Check collision against active targets
                for (tIdx in targets.indices) {
                    val target = targets[tIdx]
                    if (!target.active || target.id in bolt.hitTargetIds) continue
                    if (abs(bolt.x - target.x) <= target.kind.radiusX &&
                        abs(bolt.y - target.y) <= target.kind.radiusY
                    ) {
                        hitTarget = true
                        if (bolt.hitTargetIds.isEmpty()) {
                            boltsHit += 1
                            comboStreak += 1
                        }
                        val headshotBonus = bolt.y >= target.y + target.kind.radiusY * 0.35f
                        val dmg = bolt.kind.damage + if (headshotBonus) 1 else 0
                        target.hp = (target.hp - dmg).coerceAtLeast(0)
                        target.hitFlashTimer = 0.22f
                        val newHits = bolt.hitsRemaining - 1
                        bolt = bolt.copy(
                            hitsRemaining = newHits,
                            active = newHits > 0,
                            hitTargetIds = bolt.hitTargetIds + target.id,
                        )
                        if (target.hp <= 0) {
                            target.active = false
                            targetsDefeated += 1
                            destroyedTarget = true
                            val streakBonus = (comboStreak.coerceAtMost(6) - 1) * 25
                            val earned = target.kind.points + streakBonus + (if (headshotBonus) 40 else 0)
                            score += earned
                            lastFeedback = if (headshotBonus) {
                                "BULLSEYE! ${target.kind.label} shattered (+$earned)!"
                            } else {
                                "${target.kind.label} destroyed (+$earned)!"
                            }
                        } else {
                            score += 40
                            lastFeedback = "Bolt strikes ${target.kind.label} (${target.hp}/${target.maxHp} HP)!"
                        }
                        if (!bolt.active) break
                    }
                }
                if (!bolt.active) break

                if (bolt.y <= GROUND_Y || bolt.x > WORLD_MAX_X || bolt.x < 0f || bolt.y > 540f) {
                    if (bolt.hitTargetIds.isEmpty()) {
                        comboStreak = 0
                    }
                    bolt = bolt.copy(active = false)
                    break
                }
            }
            activeBolts[bIdx] = bolt
        }

        // Prune inactive bolts
        for (i in activeBolts.size - 1 downTo 0) {
            if (!activeBolts[i].active) activeBolts.removeAt(i)
        }

        // Evaluate win/loss
        if (gateHp <= 0) {
            outcome = BallistaOutcome.DEFEAT
            lastFeedback = "The rampart gate has fallen!"
        } else if (targetsSpawned >= totalTargetsToClear && targets.none { it.active }) {
            outcome = BallistaOutcome.VICTORY
            score += gateHp * 4
            lastFeedback = "ASSAULT SHATTERED! Rampart holds with $gateHp% HP!"
        }

        return BallistaStepEvents(hitTarget, destroyedTarget, gateDamaged)
    }

    private fun spawnNextTarget() {
        if (targetsSpawned >= totalTargetsToClear) return
        val roll = rng.nextFloat()
        val kind = when {
            waveNumber == 1 && targetsSpawned == 0 -> BallistaEnemyKind.SHIELDMAN
            waveNumber == 2 && roll < 0.36f -> BallistaEnemyKind.BATTERING_RAM
            roll < 0.25f -> BallistaEnemyKind.BATTERING_RAM
            roll < 0.58f -> BallistaEnemyKind.SIEGE_TOWER
            else -> BallistaEnemyKind.SHIELDMAN
        }
        val spawnX = WORLD_MAX_X - 24f + rng.nextFloatRange(0f, 36f)
        targets.add(
            BallistaTarget(
                id = nextTargetId++,
                kind = kind,
                x = spawnX,
                y = kind.baseY,
                hp = kind.maxHp,
                maxHp = kind.maxHp,
            ),
        )
        targetsSpawned += 1
    }

    companion object {
        const val STEP = 1f / 60f
        const val BOLT_SUBSTEPS = 4
        const val GRAVITY = 195f
        const val WIND_ACCEL = 4.2f
        const val RELOAD_SECONDS = 0.78f
        const val PIERCING_COOLDOWN_SECONDS = 4.5f
        const val MIN_ANGLE_DEG = -18f
        const val MAX_ANGLE_DEG = 36f
        const val BALLISTA_X = 112f
        const val BALLISTA_Y = 204f
        const val GATE_X = 178f
        const val GROUND_Y = 104f
        const val WORLD_MAX_X = 960f
    }
}

data class BallistaStepEvents(
    val hitTarget: Boolean = false,
    val destroyedTarget: Boolean = false,
    val gateDamaged: Boolean = false,
)

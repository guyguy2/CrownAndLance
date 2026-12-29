package com.happypuppy.crownandlance.sim

enum class BattleOrder(val label: String, val counterSummary: String) {
    CHARGE("CHARGE", "Beats VOLLEY"),
    SHIELD("SHIELD", "Beats CHARGE"),
    VOLLEY("VOLLEY", "Beats FLANK"),
    FLANK("FLANK", "Beats SHIELD"),
}

enum class FieldBattleOutcome {
    IN_PROGRESS,
    VICTORY,
    DEFEAT,
    RETREATED,
}

/**
 * Pure-Kotlin real-time tactical Field Battle simulation inspired by Defender of the Crown.
 * Opposing armies clash in real time while the player shifts tactical orders (rock-paper-scissors
 * counterplay against enemy formations) and sounds the Rally Horn at peak charge for decisive surges.
 */
class FieldBattleEngine(
    val attackerHouse: HouseId,
    val defenderHouse: HouseId?,
    val initialAttackerArmy: ArmyRoster,
    val initialDefenderArmy: ArmyRoster,
    val terrain: ShireTerrain = ShireTerrain.HEARTLAND,
    val difficulty: Difficulty = Difficulty.KNIGHT,
    seed: Long = 5150L,
) {
    private val rng = SplitMix64(seed)
    private var accumulator = 0f

    var attackerTroops: Float = initialAttackerArmy.totalUnits.coerceAtLeast(6).toFloat()
        private set
    val attackerMaxTroops: Float = attackerTroops

    var defenderTroops: Float = initialDefenderArmy.totalUnits.coerceAtLeast(5).toFloat()
        private set
    val defenderMaxTroops: Float = defenderTroops

    var attackerMorale: Float = 100f
        private set
    var defenderMorale: Float = 100f
        private set

    var playerOrder: BattleOrder = BattleOrder.CHARGE
        private set
    var enemyOrder: BattleOrder = BattleOrder.SHIELD
        private set

    // -1.0 (enemy pushing player back) .. 0.0 (center) .. +1.0 (player pushing enemy back)
    var frontlinePush: Float = 0f
        private set

    var rallyCharge: Float = 0.35f
        private set
    var rallyBurstTimer: Float = 0f
        private set

    var elapsed: Float = 0f
        private set
    private var enemyOrderTimer: Float = 3.2f
    private var clashTickTimer: Float = 0f

    var outcome: FieldBattleOutcome = FieldBattleOutcome.IN_PROGRESS
        private set

    var lastFeedback: String = "Counter enemy orders and sound the RALLY HORN!"
        private set

    val rallyReady: Boolean
        get() = outcome == FieldBattleOutcome.IN_PROGRESS && rallyCharge >= 1f

    val advantageLabel: String
        get() = when {
            counters(playerOrder, enemyOrder) -> "COUNTER BONUS!"
            counters(enemyOrder, playerOrder) -> "COUNTERED!"
            else -> "EVEN CLASH"
        }

    fun issueOrder(order: BattleOrder) {
        if (outcome != FieldBattleOutcome.IN_PROGRESS) return
        playerOrder = order
        lastFeedback = if (counters(playerOrder, enemyOrder)) {
            "${order.label} counters enemy ${enemyOrder.label}!"
        } else {
            "Army shifts to ${order.label}!"
        }
    }

    fun triggerRallyHorn(): Boolean {
        if (!rallyReady) return false
        rallyCharge = 0f
        rallyBurstTimer = RALLY_BURST_SECONDS
        attackerMorale = (attackerMorale + 14f).coerceAtMost(100f)
        defenderMorale = (defenderMorale - 12f).coerceAtLeast(0f)
        frontlinePush = (frontlinePush + 0.22f).coerceIn(-1f, 1f)
        lastFeedback = "RALLY HORN! Knights surge through enemy lines!"
        return true
    }

    fun retreat() {
        if (outcome != FieldBattleOutcome.IN_PROGRESS) return
        outcome = FieldBattleOutcome.RETREATED
        lastFeedback = "Sounded retreat to preserve remaining troops."
    }

    fun step(rawDt: Float): FieldBattleStepEvents {
        if (outcome != FieldBattleOutcome.IN_PROGRESS) return FieldBattleStepEvents()
        val dt = rawDt.coerceIn(0f, 0.05f)
        accumulator += dt
        var clashOccurred = false
        var enemyShifted = false
        var substeps = 0
        while (accumulator >= STEP && substeps < 4 && outcome == FieldBattleOutcome.IN_PROGRESS) {
            val ev = fixedTick(STEP)
            clashOccurred = clashOccurred || ev.clashOccurred
            enemyShifted = enemyShifted || ev.enemyShifted
            accumulator -= STEP
            substeps++
        }
        return FieldBattleStepEvents(clashOccurred, enemyShifted)
    }

    private fun fixedTick(dt: Float): FieldBattleStepEvents {
        elapsed += dt
        if (rallyBurstTimer > 0f) {
            rallyBurstTimer = (rallyBurstTimer - dt).coerceAtLeast(0f)
        }
        val counterBonus = counters(playerOrder, enemyOrder)
        val enemyCounterBonus = counters(enemyOrder, playerOrder)

        val rallyGainRate = if (counterBonus) 0.24f else 0.16f
        rallyCharge = (rallyCharge + rallyGainRate * dt).coerceAtMost(1f)

        var enemyShifted = false
        enemyOrderTimer -= dt
        if (enemyOrderTimer <= 0f) {
            enemyOrderTimer = when (difficulty) {
                Difficulty.SQUIRE -> rng.nextFloatRange(4.0f, 5.4f)
                Difficulty.KNIGHT -> rng.nextFloatRange(3.2f, 4.6f)
                Difficulty.SOVEREIGN -> rng.nextFloatRange(2.6f, 3.8f)
            }
            val nextOrders = BattleOrder.entries.filter { it != enemyOrder }
            enemyOrder = nextOrders[rng.nextInt(nextOrders.size)]
            enemyShifted = true
            lastFeedback = "Enemy shifts to ${enemyOrder.label}!"
        }

        // Compute live power per side
        val atkLeadMult = 1f + attackerHouse.leadership * 0.03f
        val defLeadMult = 1f + (defenderHouse?.leadership ?: 5) * 0.025f
        val atkKnightBoost = if (initialAttackerArmy.knights > 0 && terrain != ShireTerrain.MARSH) 1.12f else 1.0f
        val atkCounterMult = when {
            counterBonus -> 1.48f
            enemyCounterBonus -> 0.72f
            else -> 1.0f
        }
        val rallyMult = if (rallyBurstTimer > 0f) 1.42f else 1.0f
        val diffEnemyMult = when (difficulty) {
            Difficulty.SQUIRE -> 0.86f
            Difficulty.KNIGHT -> 1.0f
            Difficulty.SOVEREIGN -> 1.14f
        }

        val atkPower = (attackerTroops * 0.65f + 4f) * atkLeadMult * atkKnightBoost * atkCounterMult * rallyMult
        val defPower = (defenderTroops * 0.65f + 4f) * defLeadMult * diffEnemyMult * (if (enemyCounterBonus) 1.32f else 1.0f)

        // Apply continuous combat attrition & morale tug-of-war
        val baseRate = 0.22f
        val defLoss = (atkPower / (defPower + 10f)) * baseRate * 6.8f * dt
        val atkLoss = (defPower / (atkPower + 10f)) * baseRate * 5.6f * dt

        defenderTroops = (defenderTroops - defLoss).coerceAtLeast(0f)
        attackerTroops = (attackerTroops - atkLoss).coerceAtLeast(0f)

        val moraleDelta = ((atkPower - defPower) / (atkPower + defPower).coerceAtLeast(1f)) * 18f * dt
        if (moraleDelta >= 0f) {
            defenderMorale = (defenderMorale - moraleDelta - defLoss * 2.2f).coerceAtLeast(0f)
            attackerMorale = (attackerMorale + moraleDelta * 0.35f - atkLoss * 1.4f).coerceIn(0f, 100f)
        } else {
            attackerMorale = (attackerMorale + moraleDelta - atkLoss * 2.2f).coerceAtLeast(0f)
            defenderMorale = (defenderMorale - moraleDelta * 0.35f - defLoss * 1.4f).coerceIn(0f, 100f)
        }

        frontlinePush = (frontlinePush + ((atkPower - defPower) / (atkPower + defPower).coerceAtLeast(1f)) * 0.30f * dt)
            .coerceIn(-1f, 1f)

        var clashOccurred = false
        clashTickTimer += dt
        if (clashTickTimer >= 0.9f) {
            clashTickTimer = 0f
            clashOccurred = true
        }

        if (defenderTroops <= 0.5f || defenderMorale <= 0f) {
            outcome = FieldBattleOutcome.VICTORY
            lastFeedback = "VICTORY! Enemy line breaks and flees the field!"
        } else if (attackerTroops <= 0.5f || attackerMorale <= 0f) {
            outcome = FieldBattleOutcome.DEFEAT
            lastFeedback = "DEFEAT! Your army is forced from the field."
        }

        return FieldBattleStepEvents(clashOccurred, enemyShifted)
    }

    fun survivingAttackerRatio(): Float =
        (attackerTroops / attackerMaxTroops.coerceAtLeast(1f)).coerceIn(0.1f, 1f)

    companion object {
        const val STEP = 1f / 60f
        const val RALLY_BURST_SECONDS = 2.6f

        fun counters(a: BattleOrder, b: BattleOrder): Boolean = when (a) {
            BattleOrder.CHARGE -> b == BattleOrder.VOLLEY
            BattleOrder.SHIELD -> b == BattleOrder.CHARGE
            BattleOrder.VOLLEY -> b == BattleOrder.FLANK
            BattleOrder.FLANK -> b == BattleOrder.SHIELD
        }
    }
}

data class FieldBattleStepEvents(
    val clashOccurred: Boolean = false,
    val enemyShifted: Boolean = false,
)

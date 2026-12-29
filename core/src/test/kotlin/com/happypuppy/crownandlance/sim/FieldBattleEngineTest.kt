package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldBattleEngineTest {

    @Test
    fun tacticalOrderCounterCycleIsSymmetricAndComplete() {
        assertTrue(FieldBattleEngine.counters(BattleOrder.CHARGE, BattleOrder.VOLLEY))
        assertTrue(FieldBattleEngine.counters(BattleOrder.SHIELD, BattleOrder.CHARGE))
        assertTrue(FieldBattleEngine.counters(BattleOrder.VOLLEY, BattleOrder.FLANK))
        assertTrue(FieldBattleEngine.counters(BattleOrder.FLANK, BattleOrder.SHIELD))
        assertFalse(FieldBattleEngine.counters(BattleOrder.CHARGE, BattleOrder.SHIELD))
        assertFalse(FieldBattleEngine.counters(BattleOrder.CHARGE, BattleOrder.CHARGE))
    }

    @Test
    fun counteringEnemyAndUsingRallyHornWinsBalancedBattle() {
        val engine = FieldBattleEngine(
            attackerHouse = HouseId.ASHFORD,
            defenderHouse = HouseId.DREADSTONE,
            initialAttackerArmy = ArmyRoster(footmen = 10, knights = 2),
            initialDefenderArmy = ArmyRoster(footmen = 10, knights = 2),
            terrain = ShireTerrain.HEARTLAND,
            difficulty = Difficulty.KNIGHT,
            seed = 314L,
        )
        var ticks = 0
        while (engine.outcome == FieldBattleOutcome.IN_PROGRESS && ticks < 2400) {
            val counter = BattleOrder.entries.first { FieldBattleEngine.counters(it, engine.enemyOrder) }
            if (engine.playerOrder != counter) {
                engine.issueOrder(counter)
            }
            if (engine.rallyReady) {
                engine.triggerRallyHorn()
            }
            engine.step(1f / 60f)
            ticks++
        }
        assertEquals(FieldBattleOutcome.VICTORY, engine.outcome)
        assertTrue("Surviving ratio should be positive", engine.survivingAttackerRatio() > 0.1f)
    }

    @Test
    fun retreatEndsBattleImmediatelyWithoutDefeat() {
        val engine = FieldBattleEngine(
            attackerHouse = HouseId.ASHFORD,
            defenderHouse = HouseId.DREADSTONE,
            initialAttackerArmy = ArmyRoster(footmen = 8, knights = 1),
            initialDefenderArmy = ArmyRoster(footmen = 14, knights = 3),
            seed = 77L,
        )
        repeat(30) { engine.step(1f / 60f) }
        engine.retreat()
        assertEquals(FieldBattleOutcome.RETREATED, engine.outcome)
    }
}

package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BallistaEngineTest {

    @Test
    fun ballistaEngineStartsWithTargetAndFiresFastBoltWithReload() {
        val engine = BallistaEngine(season = Season.SUMMER, difficulty = Difficulty.KNIGHT, seed = 42L)
        assertEquals(BallistaOutcome.IN_PROGRESS, engine.outcome)
        assertEquals(100, engine.gateHp)
        assertTrue("Initial wave target should be spawned", engine.targets.isNotEmpty())
        assertTrue(engine.canFire)

        engine.aimAngleDeg = 4f
        assertTrue(engine.fire())
        assertEquals(1, engine.boltsFired)
        assertEquals(1, engine.activeBolts.size)
        assertFalse("Reload cadence should prevent immediate double fire", engine.canFire)

        // After reload duration passes, canFire becomes true again
        repeat(60) { engine.step(1f / 60f) }
        assertTrue(engine.canFire)
    }

    @Test
    fun directBoltShotHitsAdvancingTargetAndAwardsScore() {
        val engine = BallistaEngine(season = Season.SUMMER, difficulty = Difficulty.SQUIRE, seed = 101L)
        // Advance target closer to mid-range
        repeat(150) { engine.step(1f / 60f) }
        val target = engine.targets.first { it.active }
        engine.aimAtWorldPoint(target.x, target.y + 18f)
        assertTrue(engine.fire())

        var hitDetected = false
        repeat(90) {
            val ev = engine.step(1f / 60f)
            if (ev.hitTarget) hitDetected = true
        }
        assertTrue("Aimed bolt should hit advancing target", hitDetected)
        assertTrue("Score should increase on hit", engine.score > 0)
        assertTrue("Hit counter should increment", engine.boltsHit >= 1)
    }

    @Test
    fun piercingBoltTriggersCooldownAndDealsExtraDamage() {
        val engine = BallistaEngine(season = Season.SUMMER, difficulty = Difficulty.KNIGHT, seed = 77L)
        assertTrue(engine.isFortressDefense)
        assertTrue(engine.piercingReady)
        assertTrue(engine.selectBolt(BallistaBoltKind.PIERCING))
        assertEquals(BallistaBoltKind.PIERCING, engine.selectedBolt)
        assertTrue(engine.selectBolt(BallistaBoltKind.HEAVY))
        assertEquals(BallistaBoltKind.HEAVY, engine.selectedBolt)
        assertTrue(engine.togglePiercingBolt())
        assertEquals(BallistaBoltKind.PIERCING, engine.selectedBolt)

        assertTrue(engine.fire())
        assertFalse("Piercing bolt should go on cooldown after firing", engine.piercingReady)
        assertFalse("Selecting piercing while on cooldown returns false", engine.selectBolt(BallistaBoltKind.PIERCING))
        assertEquals(BallistaBoltKind.HEAVY, engine.selectedBolt)
        assertEquals(2, engine.activeBolts.first().hitsRemaining)
    }

    @Test
    fun enemyReachingGateDealsDamageAndCausesDefeatWhenGateFalls() {
        val engine = BallistaEngine(season = Season.SPRING, difficulty = Difficulty.SOVEREIGN, seed = 9L)
        var ticks = 0
        while (engine.outcome == BallistaOutcome.IN_PROGRESS && ticks < 4000) {
            engine.step(1f / 60f)
            ticks++
        }
        assertEquals(BallistaOutcome.DEFEAT, engine.outcome)
        assertEquals(0, engine.gateHp)
    }

    @Test
    fun ballistaSimulationIsDeterministicForSameSeed() {
        val a = BallistaEngine(season = Season.AUTUMN, difficulty = Difficulty.KNIGHT, seed = 888L)
        val b = BallistaEngine(season = Season.AUTUMN, difficulty = Difficulty.KNIGHT, seed = 888L)
        assertEquals(a.wind, b.wind, 0.0001f)
        a.aimAngleDeg = 8f
        b.aimAngleDeg = 8f
        a.fire()
        b.fire()
        repeat(120) {
            a.step(1f / 60f)
            b.step(1f / 60f)
        }
        assertEquals(a.score, b.score)
        assertEquals(a.gateHp, b.gateHp)
        assertEquals(a.targetsDefeated, b.targetsDefeated)
    }
}

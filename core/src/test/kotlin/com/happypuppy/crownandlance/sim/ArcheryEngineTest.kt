package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcheryEngineTest {

    @Test
    fun centeredFullDrawShotInCalmWindScoresBullseyeOrGold() {
        val engine = ArcheryEngine(
            archerHouse = HouseId.IRONHORN,
            season = Season.SUMMER,
            difficulty = Difficulty.KNIGHT,
            seed = 2026L,
        )
        assertEquals(0f, engine.windX, 0.001f)
        engine.beginDraw()
        // Build full draw tension
        repeat(70) { engine.step(1f / 60f) }
        // Cancel out current sway to aim dead center
        engine.setAim(-engine.swayX, -engine.swayY)
        assertTrue(engine.releaseArrow())

        var landed: ArcheryHitRing? = null
        repeat(40) {
            val r = engine.step(1f / 60f)
            if (r != null) landed = r
        }
        assertNotNull(landed)
        assertTrue("Expected BULLSEYE or GOLD, got $landed", landed == ArcheryHitRing.BULLSEYE || landed == ArcheryHitRing.GOLD)
        assertTrue(engine.totalScore >= 30)
        assertEquals(ArcheryEngine.TOTAL_ARROWS - 1, engine.arrowsRemaining)
    }

    @Test
    fun firingAllSixArrowsProgressesThroughThreeRoundsAndCompletes() {
        val engine = ArcheryEngine(
            archerHouse = HouseId.ASHFORD,
            season = Season.SPRING,
            difficulty = Difficulty.SQUIRE,
            seed = 55L,
        )
        val seenRounds = mutableSetOf<Int>()
        repeat(ArcheryEngine.TOTAL_ARROWS) {
            seenRounds.add(engine.roundNumber)
            engine.setAim(engine.targetOffsetX - engine.windX, 0f)
            assertTrue(engine.quickFireAtCurrentAim())
            repeat(40) { engine.step(1f / 60f) }
        }
        assertEquals(setOf(1, 2, 3), seenRounds)
        assertEquals(0, engine.arrowsRemaining)
        assertTrue(engine.outcome == ArcheryOutcome.VICTORY || engine.outcome == ArcheryOutcome.COMPLETE)
        assertTrue(engine.goldPurseEarned() >= 5)
    }
}

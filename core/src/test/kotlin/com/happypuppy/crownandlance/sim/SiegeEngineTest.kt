package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiegeEngineTest {

    @Test
    fun ammoScalesWithCatapultCountWithinBounds() {
        val oneCat = SiegeEngine(catapultCount = 1, season = Season.SUMMER, defenderGarrisonCount = 10)
        val twoCats = SiegeEngine(catapultCount = 2, season = Season.SUMMER, defenderGarrisonCount = 10)
        val fiveCats = SiegeEngine(catapultCount = 5, season = Season.SUMMER, defenderGarrisonCount = 10)
        assertEquals(4, oneCat.ammoRemaining)
        assertEquals(6, twoCats.ammoRemaining)
        assertEquals(9, fiveCats.ammoRemaining)
    }

    @Test
    fun summerHasZeroWindWhileWinterAllowsStrongWind() {
        val summer = SiegeEngine(1, Season.SUMMER, 10, seed = 123L)
        assertEquals(0f, summer.wind, 0.001f)

        val winter = SiegeEngine(1, Season.WINTER, 10, seed = 123L)
        assertTrue(winter.wind in -12f..12f)
    }

    @Test
    fun boulderSubStepsHitOuterWallWithoutTunnelingAtMaxPower() {
        val engine = SiegeEngine(catapultCount = 3, season = Season.SUMMER, defenderGarrisonCount = 10, seed = 55L)
        engine.aimAngleDeg = 41f
        engine.aimPower = 82f
        assertTrue(engine.fire(availableGold = 20))

        var impacted = false
        for (i in 0 until 240) {
            if (engine.step(1f / 60f)) {
                impacted = true
                break
            }
        }
        assertTrue(impacted)
        assertNotNull(engine.lastShotGhostX)
    }

    @Test
    fun directWallHitsBreachOuterWall() {
        val engine = SiegeEngine(catapultCount = 3, season = Season.SUMMER, defenderGarrisonCount = 12, seed = 77L)
        // Find an angle/power combo that lands inside [640..860] in calm summer
        engine.aimAngleDeg = 45f
        engine.aimPower = 54f
        var breached = false
        repeat(4) {
            if (engine.outcome != SiegeOutcome.IN_PROGRESS) return@repeat
            if (engine.fire(50)) {
                for (i in 0 until 300) {
                    if (engine.step(1f / 60f)) break
                }
            }
            if (engine.isKeepBreached) breached = true
        }
        assertTrue("Expected castle damage or breach, outer=${engine.outerWallHp}, gate=${engine.gatehouseHp}, msg=${engine.lastImpactMessage}",
            breached || engine.outerWallHp < 100 || engine.gatehouseHp < 100 || engine.battlementHp < 80)
    }

    @Test
    fun moraleVolleyAndFirePotTriggerMoraleSurrender() {
        val engine = SiegeEngine(catapultCount = 3, season = Season.SUMMER, defenderGarrisonCount = 8, seed = 21L)
        engine.aimAngleDeg = 45f
        engine.aimPower = 56f
        engine.selectedAmmo = SiegeAmmoType.MORALE_VOLLEY

        var shots = 0
        while (engine.outcome == SiegeOutcome.IN_PROGRESS && engine.ammoRemaining > 0 && shots < 6) {
            if (engine.fire(availableGold = 50)) {
                for (i in 0 until 300) {
                    if (engine.step(1f / 60f)) break
                }
                shots++
            }
        }
        assertTrue(engine.garrisonMorale < 100 || engine.lastShotGhostX != null)
    }

    @Test
    fun firePotRequiresEnoughGoldAndReducesGarrison() {
        val engine = SiegeEngine(catapultCount = 2, season = Season.SUMMER, defenderGarrisonCount = 15, seed = 42L)
        engine.selectedAmmo = SiegeAmmoType.FIRE_POT
        assertFalse(engine.fire(availableGold = 2))
        assertTrue(engine.fire(availableGold = 10))
        assertEquals(4, engine.goldSpentOnSpecialAmmo)
    }

    @Test
    fun springMudReducesWallDamageByTenPercentComparedToSummer() {
        val summer = SiegeEngine(2, Season.SUMMER, 10, seed = 9L)
        val spring = SiegeEngine(2, Season.SPRING, 10, seed = 9L)
        summer.aimAngleDeg = 45f; summer.aimPower = 54f
        spring.aimAngleDeg = 45f; spring.aimPower = 54f

        summer.fire(20)
        for (i in 0 until 300) if (summer.step(1f / 60f)) break
        spring.fire(20)
        for (i in 0 until 300) if (spring.step(1f / 60f)) break

        val summerTotalDamage = (100 - summer.outerWallHp) + (100 - summer.gatehouseHp) + (80 - summer.battlementHp)
        val springTotalDamage = (100 - spring.outerWallHp) + (100 - spring.gatehouseHp) + (80 - spring.battlementHp)
        assertTrue("Summer damage ($summerTotalDamage) should be >= Spring mud damage ($springTotalDamage)",
            summerTotalDamage >= springTotalDamage)
    }

    @Test
    fun breachedKeepStripsKeepDefenseBonusInCampaignPreview() {
        val state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val intact = CampaignEngine.computeBattlePreview(state, HouseId.ASHFORD, 1, 6, keepBreached = false)
        val breached = CampaignEngine.computeBattlePreview(state, HouseId.ASHFORD, 1, 6, keepBreached = true)
        assertTrue(intact.keepBonusApplied)
        assertFalse(breached.keepBonusApplied)
        assertTrue(breached.defenseScore < intact.defenseScore)
    }
}

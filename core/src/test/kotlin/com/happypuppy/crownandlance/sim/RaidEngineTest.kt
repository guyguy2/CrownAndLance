package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RaidEngineTest {

    @Test
    fun thornHas25PercentLongerParryWindowAndHigherRiposteMultiplier() {
        val ashford = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 40, Season.SUMMER, false, false)
        val thorn = RaidEngine(HouseId.THORN, HouseId.DREADSTONE, false, 40, Season.SUMMER, false, false)
        assertTrue(thorn.parryWindowSeconds > ashford.parryWindowSeconds * 1.25f)
        assertTrue(thorn.riposteDamageMultiplier > ashford.riposteDamageMultiplier)
    }

    @Test
    fun keepPresenceAddsBaronChampionAfterGuardCaptain() {
        val noKeep = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 40, Season.SUMMER, false, false)
        val withKeep = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, true, 40, Season.SUMMER, false, false)
        assertEquals(1, noKeep.enemies.size)
        assertEquals(2, withKeep.enemies.size)
        assertTrue(withKeep.enemies[1].isBaronChampion)
    }

    @Test
    fun vaultGuideAndScoutExtendAlarmLimit() {
        val base = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 40, Season.SUMMER, false, false)
        val scout = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 40, Season.SUMMER, true, false)
        val guide = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 40, Season.SUMMER, true, true)
        assertEquals(45f, base.alarmLimitSeconds, 0.01f)
        assertTrue(scout.alarmLimitSeconds > base.alarmLimitSeconds)
        assertEquals(scout.alarmLimitSeconds + 15f, guide.alarmLimitSeconds, 0.01f)
    }

    @Test
    fun directionalParryDuringTelegraphOpensRiposteWindow() {
        val engine = RaidEngine(HouseId.THORN, HouseId.DREADSTONE, false, 40, Season.SUMMER, false, false, seed = 9L)
        engine.moveInput = 1
        // Step until enemy enters TELEGRAPH within range
        var steps = 0
        while (steps < 300) {
            engine.step(1f / 60f)
            val enemy = engine.currentEnemy
            if (enemy != null && enemy.behavior == EnemyBehavior.TELEGRAPH && enemy.stateTimer <= engine.parryWindowSeconds) {
                break
            }
            steps++
        }
        val enemy = engine.currentEnemy
        assertNotNull(enemy)
        assertEquals(EnemyBehavior.TELEGRAPH, enemy!!.behavior)
        assertTrue(engine.attemptDirectionalParry(enemy.telegraphHeight))
        assertTrue(engine.riposteWindowTimer > 0f)
        assertEquals(EnemyBehavior.STAGGERED, enemy.behavior)
    }

    @Test
    fun autumnAndThornBoostTreasuryChestGold() {
        val summerAshford = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 60, Season.SUMMER, false, false)
        val autumnThorn = RaidEngine(HouseId.THORN, HouseId.DREADSTONE, false, 60, Season.AUTUMN, false, false)
        assertTrue(autumnThorn.chests[0].goldAmount > summerAshford.chests[0].goldAmount)
    }

    @Test
    fun defeatingDefendersUnlocksVaultLootAndNobleRescue() {
        val engine = RaidEngine(HouseId.THORN, HouseId.DREADSTONE, false, 50, Season.AUTUMN, false, false, seed = 15L)
        engine.moveInput = 1
        for (i in 0 until 90) engine.step(1f / 60f)
        engine.moveInput = 0
        // Slash until Guard Captain falls
        var tries = 0
        while (engine.stage == RaidStage.CORRIDOR_DUEL && tries < 25) {
            for (s in 0 until 20) engine.step(1f / 60f)
            engine.performSlash(DuelHeight.MID)
            tries++
        }
        assertEquals(RaidStage.VAULT_LOOTING, engine.stage)

        val loot = engine.openChest(0) + engine.openChest(1) + engine.openChest(2)
        assertTrue(loot > 0)
        assertTrue(engine.rescueCaptiveNoble())
        assertTrue(engine.triggerEscape())
        assertEquals(RaidStage.COMPLETE_ESCAPED, engine.stage)
    }

    @Test
    fun lettingAlarmExpireCatchesRaiderAndForfeitsLoot() {
        val engine = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 50, Season.SUMMER, false, false)
        // Step past 45 seconds
        for (i in 0 until 1000) engine.step(0.05f)
        assertEquals(RaidStage.COMPLETE_CAUGHT, engine.stage)
        assertEquals(0, engine.goldLooted)
        assertFalse(engine.triggerEscape())
    }

    @Test
    fun applyRaidOutcomeAwardsGoldFameAndFavorOnEscape() {
        val base = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val after = CampaignEngine.applyRaidOutcome(
            state = base,
            raider = HouseId.ASHFORD,
            target = HouseId.DREADSTONE,
            goldLooted = 22,
            nobleRescued = true,
            caughtByAlarm = false,
        )
        assertEquals(base.houses.getValue(HouseId.ASHFORD).gold + 22, after.houses.getValue(HouseId.ASHFORD).gold)
        assertEquals(base.houses.getValue(HouseId.ASHFORD).fame + 2, after.houses.getValue(HouseId.ASHFORD).fame)
        assertEquals(1, after.houses.getValue(HouseId.ASHFORD).favor)
    }
}

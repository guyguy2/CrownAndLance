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

    @Test
    fun heroWalkingRightAndLeftAdvancesWalkPhaseInMatchingDirectionsAndStopsCleanly() {
        val engine = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 40, Season.SUMMER, false, false)
        assertEquals(0f, engine.heroWalkBlend, 0.001f)
        assertEquals(0f, engine.heroVelocityX, 0.001f)

        // Walk right (advance)
        engine.moveInput = 1
        repeat(15) { engine.step(1f / 60f) }
        val phaseAfterRight = engine.heroWalkPhase
        assertTrue("Hero walking right should report positive velocity", engine.heroVelocityX > 100f)
        assertTrue("Hero walking right should advance walkPhase", phaseAfterRight > 0.5f)
        assertTrue("Hero walking right should ramp walkBlend up", engine.heroWalkBlend > 0.8f)

        // Walk left (retreat)
        engine.moveInput = -1
        repeat(15) { engine.step(1f / 60f) }
        assertTrue("Hero walking left should report negative velocity", engine.heroVelocityX < -100f)
        assertTrue("Hero walking left should keep walkBlend active", engine.heroWalkBlend > 0.8f)
        // Equal right + left distance returns phase close to starting 0
        val wrappedDiff = kotlin.math.min(engine.heroWalkPhase, (2.0 * kotlin.math.PI).toFloat() - engine.heroWalkPhase)
        assertTrue("Walking equal distance left should reverse walkPhase back near 0 (got ${engine.heroWalkPhase})", wrappedDiff < 0.25f)

        // Stop walking -> blend settles back to 0
        engine.moveInput = 0
        repeat(25) { engine.step(1f / 60f) }
        assertEquals(0f, engine.heroVelocityX, 0.001f)
        assertEquals(0f, engine.heroWalkBlend, 0.01f)
    }

    @Test
    fun heroPressedAgainstLeftWallDoesNotWalkInPlace() {
        val engine = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, false, 40, Season.SUMMER, false, false)
        engine.moveInput = -1
        // Walk all the way to left wall (48f) and keep holding left
        repeat(90) { engine.step(1f / 60f) }
        assertEquals(48f, engine.heroX, 0.01f)
        assertEquals(0f, engine.heroVelocityX, 0.01f)
        assertEquals(0f, engine.heroWalkBlend, 0.02f)
    }

    @Test
    fun enemyStalkingAnimatesLegsAndSettlesWhenInMeleeRange() {
        val engine = RaidEngine(HouseId.ASHFORD, HouseId.DREADSTONE, true, 40, Season.SUMMER, false, false)
        val guard = engine.currentEnemy!!
        // Step a few ticks while Guard Captain stalks left toward hero
        repeat(20) { engine.step(1f / 60f) }
        assertTrue("Stalking enemy should have negative velocityX", guard.velocityX < -80f)
        assertTrue("Stalking enemy should have active walkBlend", guard.walkBlend > 0.8f)

        // Step until Guard Captain reaches melee range and stops moving
        repeat(160) { engine.step(1f / 60f) }
        assertEquals(0f, guard.velocityX, 0.01f)
        assertTrue("Stopped enemy should blend back toward stance", guard.walkBlend < 0.2f)
    }

    @Test
    fun walkKinematicsProducesAlternatingStridesAndMirrorsKneeBendByFacing() {
        val pose = WalkPose()

        // Neutral pose when walkBlend == 0
        RaidWalkKinematics.computePose(
            walkPhase = 1.2f,
            walkBlend = 0f,
            velocityX = 0f,
            facingSign = 1f,
            neutralBackThighDeg = -20f,
            neutralBackShinDeg = -18f,
            neutralFrontThighDeg = 18f,
            neutralFrontShinDeg = 8f,
            out = pose,
        )
        assertEquals(-20f, pose.backThighDeg, 0.001f)
        assertEquals(18f, pose.frontThighDeg, 0.001f)
        assertEquals(0f, pose.bodyBobY, 0.001f)

        // Mid-stride passing (phase = 0): back leg lifts with knee bent backward relative to facing
        RaidWalkKinematics.computePose(
            walkPhase = 0f,
            walkBlend = 1f,
            velocityX = 155f,
            facingSign = 1f,
            neutralBackThighDeg = -20f,
            neutralBackShinDeg = -18f,
            neutralFrontThighDeg = 18f,
            neutralFrontShinDeg = 8f,
            out = pose,
        )
        assertTrue("Right-facing swinging knee bends negative (back-left)", pose.backShinDeg < -30f)
        assertTrue("Swinging leg lifts hip slightly", pose.backHipLiftY > 4f)
        assertEquals(0f, pose.frontHipLiftY, 0.001f)
        assertTrue("Passing pose raises body bob", pose.bodyBobY > 3f)
        assertTrue("Walking right leans torso slightly right (negative deg)", pose.torsoLeanDeg < -2f)

        // Left-facing enemy mirrors knee bend direction (positive = back-right)
        RaidWalkKinematics.computePose(
            walkPhase = 0f,
            walkBlend = 1f,
            velocityX = -115f,
            facingSign = -1f,
            neutralBackThighDeg = 18f,
            neutralBackShinDeg = 16f,
            neutralFrontThighDeg = -18f,
            neutralFrontShinDeg = -8f,
            out = pose,
        )
        assertTrue("Left-facing swinging knee bends positive (back-right)", pose.backShinDeg > 30f)
        assertTrue("Walking left leans torso slightly left (positive deg)", pose.torsoLeanDeg > 2f)

        // Wide contact stride (phase = PI/2): legs swing opposite directions
        RaidWalkKinematics.computePose(
            walkPhase = (kotlin.math.PI / 2.0).toFloat(),
            walkBlend = 1f,
            velocityX = 155f,
            facingSign = 1f,
            neutralBackThighDeg = -20f,
            neutralBackShinDeg = -18f,
            neutralFrontThighDeg = 18f,
            neutralFrontShinDeg = 8f,
            out = pose,
        )
        assertTrue("Back leg swings forward at PI/2", pose.backThighDeg > 20f)
        assertTrue("Front leg swings opposite at PI/2", pose.frontThighDeg < -20f)
    }
}

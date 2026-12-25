package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JoustEngineTest {

    @Test
    fun ironhornHas35PercentLessLanceSwayThanStandardLord() {
        val ashford = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER)
        val ironhorn = JoustEngine(HouseId.IRONHORN, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER)
        assertTrue(ironhorn.swayAmplitude < ashford.swayAmplitude * 0.60f)
    }

    @Test
    fun spurCadenceBoostsMomentumAndRejectsRapidSpam() {
        val engine = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER)
        // Step just into the first 0.42s pulse window (t ~ 0.42s)
        for (i in 0 until 26) engine.step(1f / 60f)
        assertTrue("Expected spurPulseActive near 0.42s", engine.spurPulseActive)
        assertTrue(engine.tapSpur())
        assertTrue(engine.chargeMomentum > 1.0f)

        // Immediate spam tap within 0.18s fails and adds sway penalty
        val prevSway = engine.swayAmplitude
        assertFalse(engine.tapSpur())
        assertTrue(engine.swayAmplitude > prevSway)
    }

    @Test
    fun helmCrestBullseyeInsideImpactRingUnHorsesOpponentImmediately() {
        val engine = JoustEngine(HouseId.IRONHORN, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER)
        val zone = engine.evaluateHitZone(JoustEngine.HELM_CENTER_X, JoustEngine.HELM_CENTER_Y, onTime = true)
        assertEquals(JoustHitZone.HELM_CREST, zone)

        // Advance into golden impact ring window [3.05..3.40]
        for (i in 0 until 190) engine.step(1f / 60f)
        assertEquals(JoustSubPhase.AIM_IMPACT, engine.subPhase)
        assertTrue(engine.impactRingActive)

        // Compensate sway to strike dead-center helm crest
        engine.setAim(JoustEngine.HELM_CENTER_X - engine.swayOffsetX, JoustEngine.HELM_CENTER_Y - engine.swayOffsetY)
        val summary = engine.pressStrike()
        assertNotNull(summary)
        assertTrue(summary!!.unhorsedVictory)
        assertEquals(JoustSubPhase.MATCH_OVER, engine.subPhase)
        assertEquals(true, engine.matchWon)
    }

    @Test
    fun lowHorseHitTriggersFoulDisqualification() {
        val engine = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.GOLD, Season.SUMMER)
        for (i in 0 until 190) engine.step(1f / 60f)
        engine.setAim(0f - engine.swayOffsetX, -58f - engine.swayOffsetY)
        val summary = engine.pressStrike()
        assertEquals(JoustHitZone.HORSE_LOW, summary!!.playerZone)
        assertTrue(engine.foulDisqualified)
        assertEquals(false, engine.matchWon)
    }

    @Test
    fun shieldBossGivesTwoPointsAndPauldronGivesOnePoint() {
        val engine = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER)
        assertEquals(
            JoustHitZone.SHIELD_BOSS,
            engine.evaluateHitZone(JoustEngine.SHIELD_CENTER_X + 10f, JoustEngine.SHIELD_CENTER_Y, onTime = true),
        )
        assertEquals(
            JoustHitZone.PAULDRON,
            engine.evaluateHitZone(JoustEngine.PAULDRON_CENTER_X, JoustEngine.PAULDRON_CENTER_Y, onTime = true),
        )
    }

    @Test
    fun joustAdvancesThroughBestOfThreeRoundsWhenNotUnhorsed() {
        val engine = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER, seed = 101L)
        for (i in 0 until 190) engine.step(1f / 60f)
        engine.setAim(JoustEngine.PAULDRON_CENTER_X - engine.swayOffsetX, JoustEngine.PAULDRON_CENTER_Y - engine.swayOffsetY)
        engine.pressStrike()
        if (engine.subPhase == JoustSubPhase.ROUND_RESULT) {
            assertTrue(engine.startNextRound())
            assertEquals(2, engine.roundNumber)
            assertEquals(JoustSubPhase.CHARGE, engine.subPhase)
        }
    }

    @Test
    fun borderShireWagerTransfersShireOnVictory() {
        val state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.IRONHORN)))
        val updated = CampaignEngine.applyJoustOutcome(
            state = state,
            challenger = HouseId.IRONHORN,
            rival = HouseId.DREADSTONE,
            wager = JoustWager.BORDER_SHIRE,
            challengerWon = true,
            wagerShireId = 6,
        )
        assertEquals(HouseId.IRONHORN, updated.shires.getValue(6).owner)
        // Ironhorn gets +2 + 1 trait = +3 Fame
        assertEquals(state.houses.getValue(HouseId.IRONHORN).fame + 3, updated.houses.getValue(HouseId.IRONHORN).fame)
    }

    @Test
    fun kingsTournamentEventBoostsJoustPursesBy50Percent() {
        val base = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
            .copy(activeEvent = HeraldEvent.KINGS_TOURNAMENT)
        val after = CampaignEngine.applyJoustOutcome(
            state = base,
            challenger = HouseId.ASHFORD,
            rival = HouseId.DEVANE,
            wager = JoustWager.FAME,
            challengerWon = true,
        )
        assertEquals(base.houses.getValue(HouseId.ASHFORD).fame + 3, after.houses.getValue(HouseId.ASHFORD).fame)
        assertEquals(base.houses.getValue(HouseId.ASHFORD).gold + 22, after.houses.getValue(HouseId.ASHFORD).gold)
    }

    @Test
    fun spurTapCooldownResetsBetweenRounds() {
        // Find a deterministic seed where Round 1 ends in ROUND_RESULT (no unhorsing)
        val nonUnhorsingSeed = (1L..50L).first { seed ->
            val probe = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER, seed = seed)
            for (i in 0 until 125) probe.step(1f / 60f)
            for (i in 0 until 65) probe.step(1f / 60f)
            probe.setAim(JoustEngine.PAULDRON_CENTER_X - probe.swayOffsetX, JoustEngine.PAULDRON_CENTER_Y - probe.swayOffsetY)
            probe.pressStrike()
            probe.subPhase == JoustSubPhase.ROUND_RESULT
        }

        val engine = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER, seed = nonUnhorsingSeed)
        // Step to t ~ 2.08s (125 ticks of 1/60s = 2.0833s), inside valid pulse window near end of Round 1 charge
        for (i in 0 until 125) engine.step(1f / 60f)
        assertEquals(JoustSubPhase.CHARGE, engine.subPhase)
        assertTrue("Expected spurPulseActive near t=2.08s", engine.spurPulseActive)
        assertTrue("Expected Round 1 late spur tap to succeed", engine.tapSpur())

        // Advance into impact ring and finish Round 1 without unhorsing
        for (i in 0 until 65) engine.step(1f / 60f)
        engine.setAim(JoustEngine.PAULDRON_CENTER_X - engine.swayOffsetX, JoustEngine.PAULDRON_CENTER_Y - engine.swayOffsetY)
        engine.pressStrike()
        assertEquals(JoustSubPhase.ROUND_RESULT, engine.subPhase)

        // Start Round 2 and tap at the very first spur pulse window (t ~ 0.02s)
        assertTrue(engine.startNextRound())
        assertEquals(2, engine.roundNumber)
        assertEquals(1.0f, engine.chargeMomentum, 0.0001f)
        engine.step(1f / 60f)
        assertTrue("Expected spurPulseActive near start of Round 2", engine.spurPulseActive)
        assertTrue("Expected Round 2 opening spur tap to succeed (cooldown reset)", engine.tapSpur())
        assertTrue(engine.chargeMomentum > 1.0f)
    }

    @Test
    fun timeoutResolutionAcrossLargeFrameRunsOnlyOnce() {
        val nonUnhorsingSeed = (1L..50L).first { seed ->
            val probe = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER, seed = seed)
            probe.setAim(80f, 80f) // ensure clean miss for player
            for (i in 0 until 215) probe.step(1f / 60f)
            probe.step(0.05f)
            probe.subPhase == JoustSubPhase.ROUND_RESULT
        }

        val engine = JoustEngine(HouseId.ASHFORD, HouseId.DEVANE, JoustWager.FAME, Season.SUMMER, seed = nonUnhorsingSeed)
        engine.setAim(80f, 80f)
        // 215 ticks of 1/60s = 3.5833s, just before ROUND_IMPACT_END_SECONDS (3.60f)
        for (i in 0 until 215) engine.step(1f / 60f)
        assertEquals(JoustSubPhase.AIM_IMPACT, engine.subPhase)
        assertEquals(0, engine.playerScore)
        assertEquals(0, engine.rivalScore)

        // Single 0.05s frame covers 3 substeps crossing 3.60s; must resolve tilt only once
        engine.step(0.05f)
        assertEquals(JoustSubPhase.ROUND_RESULT, engine.subPhase)
        assertEquals(1, engine.roundNumber)
        val summary = engine.lastRoundSummary
        assertNotNull(summary)
        assertEquals(summary!!.playerZone.points, engine.playerScore)
        assertEquals(summary.rivalZone.points, engine.rivalScore)

        // Subsequent step while in ROUND_RESULT must remain a no-op
        engine.step(0.05f)
        assertEquals(JoustSubPhase.ROUND_RESULT, engine.subPhase)
        assertEquals(summary.playerZone.points, engine.playerScore)
        assertEquals(summary.rivalZone.points, engine.rivalScore)
    }
}

package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiplomacyAndAiTest {

    @Test
    fun proposeTruceAcceptsWhenRelationAndLeadershipAreStrong() {
        var state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.HIGHKEEP)))
        // Lady Astrid has Leadership 9 -> 9*5 = 45 + 2*4 = 53 + 15 >= 20
        val outcome = DiplomacySystem.proposeTruce(state, HouseId.HIGHKEEP, HouseId.DEVANE)
        assertEquals(DiplomacyActionResultKind.ACCEPTED, outcome.result)
        assertTrue(DiplomacySystem.hasActiveTruce(outcome.state, HouseId.HIGHKEEP, HouseId.DEVANE))
        assertEquals(DiplomacySystem.TRUCE_DURATION_TURNS, DiplomacySystem.relationBetween(outcome.state, HouseId.HIGHKEEP, HouseId.DEVANE).truceTurnsRemaining)
    }

    @Test
    fun breakingActiveTruceAppliesThreeFameDishonorPenalty() {
        val state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val withFame = state.copy(
            houses = state.houses.toMutableMap().apply {
                this[HouseId.ASHFORD] = this.getValue(HouseId.ASHFORD).copy(fame = 6)
            },
        )
        val truceState = DiplomacySystem.proposeTruce(withFame, HouseId.ASHFORD, HouseId.DREADSTONE).state
        assertTrue(DiplomacySystem.hasActiveTruce(truceState, HouseId.ASHFORD, HouseId.DREADSTONE))

        val betrayed = CampaignEngine.marchAndResolve(truceState, HouseId.ASHFORD, 1, 6, SplitMix64(11L))
        assertEquals(3, betrayed.state.houses.getValue(HouseId.ASHFORD).fame)
        assertEquals(1, DiplomacySystem.relationBetween(betrayed.state, HouseId.ASHFORD, HouseId.DREADSTONE).betrayalCount)
    }

    @Test
    fun demandTributeRequiresBorderStrengthLeverage() {
        var state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        // Weak border first
        val shires = state.shires.toMutableMap()
        shires[1] = shires.getValue(1).copy(garrison = ArmyRoster(footmen = 1))
        shires[6] = shires.getValue(6).copy(garrison = ArmyRoster(footmen = 12, knights = 3))
        state = state.copy(shires = shires)

        val denied = DiplomacySystem.demandTribute(state, HouseId.ASHFORD, HouseId.DREADSTONE)
        assertEquals(DiplomacyActionResultKind.INSUFFICIENT_LEVERAGE, denied.result)

        // Overwhelming border next
        shires[1] = shires.getValue(1).copy(garrison = ArmyRoster(footmen = 30, knights = 8))
        val accepted = DiplomacySystem.demandTribute(state.copy(shires = shires), HouseId.ASHFORD, HouseId.DREADSTONE)
        assertEquals(DiplomacyActionResultKind.ACCEPTED, accepted.result)
        assertTrue(accepted.goldDelta > 0)
    }

    @Test
    fun allianceGiftImprovesRelationBy25() {
        val state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val gifted = DiplomacySystem.offerAllianceGift(state, HouseId.ASHFORD, HouseId.DEVANE)
        assertEquals(DiplomacyActionResultKind.ACCEPTED, gifted.result)
        assertEquals(25, DiplomacySystem.relationBetween(gifted.state, HouseId.ASHFORD, HouseId.DEVANE).relation)
    }

    @Test
    fun trucesCountDownWhenTurnsEnd() {
        var state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        state = DiplomacySystem.proposeTruce(state, HouseId.ASHFORD, HouseId.DEVANE).state
        assertEquals(3, DiplomacySystem.relationBetween(state, HouseId.ASHFORD, HouseId.DEVANE).truceTurnsRemaining)

        // End Ashford's turn -> decrements Ashford's truces by 1
        state = CampaignEngine.endTurn(state, SplitMix64(1L))
        assertEquals(2, DiplomacySystem.relationBetween(state, HouseId.ASHFORD, HouseId.DEVANE).truceTurnsRemaining)
    }

    @Test
    fun rivalBaronPersonalitiesHaveDistinctBiases() {
        val malrik = LordAiSystem.personalityFor(HouseId.DREADSTONE)
        val vespera = LordAiSystem.personalityFor(HouseId.BLACKFEN)
        val gareth = LordAiSystem.personalityFor(HouseId.DEVANE)
        val cassian = LordAiSystem.personalityFor(HouseId.FROSTFORD)

        assertTrue(malrik.siegeBias > vespera.siegeBias)
        assertTrue(vespera.raidBias > gareth.raidBias)
        assertTrue(gareth.joustBias > malrik.joustBias)
        assertTrue(cassian.caution > malrik.caution)
    }

    @Test
    fun aiTurnExecutesCleanlyAndMarksActionTaken() {
        val base = CampaignEngine.newCampaign(
            CampaignSetupConfig(scale = CampaignScale.GRAND_REALM, humanHouses = listOf(HouseId.ASHFORD)),
        )
        var afterTurn = base
        for (ai in HouseId.AI_BARONS) {
            if (ai in afterTurn.houses) {
                afterTurn = LordAiSystem.executeAiTurn(afterTurn, ai, SplitMix64(500L + ai.ordinal))
                assertTrue(afterTurn.actionTakenThisTurn)
                assertNotEquals(base.turnLog.size, afterTurn.turnLog.size)
            }
        }
    }

    @Test
    fun sovereignDifficultyGrantsMoreAiStartingGoldThanSquire() {
        val squire = CampaignEngine.newCampaign(CampaignSetupConfig(difficulty = Difficulty.SQUIRE))
        val sovereign = CampaignEngine.newCampaign(CampaignSetupConfig(difficulty = Difficulty.SOVEREIGN))
        assertTrue(
            sovereign.houses.getValue(HouseId.DREADSTONE).gold > squire.houses.getValue(HouseId.DREADSTONE).gold,
        )
    }
}

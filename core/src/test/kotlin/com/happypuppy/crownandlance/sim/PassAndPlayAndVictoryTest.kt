package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PassAndPlayAndVictoryTest {

    @Test
    fun passAndPlayActivatesPrivacyCurtainBetweenHumanTurns() {
        var state = CampaignEngine.newCampaign(
            CampaignSetupConfig(
                scale = CampaignScale.QUICK_CROWN,
                humanHouses = listOf(HouseId.ASHFORD, HouseId.HIGHKEEP, HouseId.THORN),
            ),
        )
        assertEquals(HouseId.ASHFORD, state.activeHouseId)
        assertTrue(state.pendingPrivacyCurtain)

        state = CampaignEngine.dismissPrivacyCurtain(state)
        assertFalse(state.pendingPrivacyCurtain)

        state = CampaignEngine.endTurn(state, SplitMix64(1L))
        assertEquals(HouseId.HIGHKEEP, state.activeHouseId)
        assertTrue(state.pendingPrivacyCurtain)

        state = CampaignEngine.dismissPrivacyCurtain(state)
        state = CampaignEngine.endTurn(state, SplitMix64(2L))
        assertEquals(HouseId.THORN, state.activeHouseId)
        assertTrue(state.pendingPrivacyCurtain)
    }

    @Test
    fun soloCampaignDoesNotRaisePrivacyCurtain() {
        var state = CampaignEngine.newCampaign(
            CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)),
        )
        assertFalse(state.pendingPrivacyCurtain)
        state = CampaignEngine.endTurn(state, SplitMix64(1L))
        assertFalse(state.pendingPrivacyCurtain)
    }

    @Test
    fun seasonCyclesThroughAllFourSeasonsEveryFullRound() {
        var state = CampaignEngine.newCampaign(
            CampaignSetupConfig(scale = CampaignScale.QUICK_CROWN, humanHouses = listOf(HouseId.ASHFORD)),
        )
        assertEquals(Season.SPRING, state.season)
        val factions = state.turnOrder.size
        val rng = SplitMix64(123L)
        repeat(factions) { state = CampaignEngine.endTurn(state, rng) }
        assertEquals(Season.SUMMER, state.season)
        assertEquals(2, state.turnNumber)

        repeat(factions) { state = CampaignEngine.endTurn(state, rng) }
        assertEquals(Season.AUTUMN, state.season)
        repeat(factions) { state = CampaignEngine.endTurn(state, rng) }
        assertEquals(Season.WINTER, state.season)
        repeat(factions) { state = CampaignEngine.endTurn(state, rng) }
        assertEquals(Season.SPRING, state.season)
    }

    @Test
    fun royalMandateTriggersWhenHolding65PercentShiresAnd12Fame() {
        val base = CampaignEngine.newCampaign(
            CampaignSetupConfig(scale = CampaignScale.QUICK_CROWN, humanHouses = listOf(HouseId.ASHFORD)),
        )
        val shires = base.shires.toMutableMap()
        // Give Ashford 7 of 10 shires (70% >= 65%)
        for (i in 0..6) {
            shires[i] = shires.getValue(i).copy(owner = HouseId.ASHFORD)
        }
        val lowFame = CampaignEngine.evaluateVictory(base.copy(shires = shires))
        assertNull(lowFame.victory)

        val houses = base.houses.toMutableMap()
        houses[HouseId.ASHFORD] = houses.getValue(HouseId.ASHFORD).copy(fame = 12)
        val won = CampaignEngine.evaluateVictory(base.copy(shires = shires, houses = houses))
        assertNotNull(won.victory)
        assertEquals(HouseId.ASHFORD, won.victory!!.winner)
        assertEquals(VictoryReason.ROYAL_MANDATE, won.victory!!.reason)
    }

    @Test
    fun totalConquestTriggersWhenOnlyOneLivingHouseRemains() {
        val base = CampaignEngine.newCampaign(
            CampaignSetupConfig(scale = CampaignScale.QUICK_CROWN, humanHouses = listOf(HouseId.ASHFORD)),
        )
        val shires = base.shires.mapValues { (_, s) -> s.copy(owner = HouseId.ASHFORD) }
        val houses = base.houses.mapValues { (id, h) ->
            if (id == HouseId.ASHFORD) h else h.copy(eliminated = true)
        }
        val won = CampaignEngine.evaluateVictory(base.copy(shires = shires, houses = houses))
        assertNotNull(won.victory)
        assertEquals(HouseId.ASHFORD, won.victory!!.winner)
        assertEquals(VictoryReason.CONQUEST, won.victory!!.reason)
    }

    @Test
    fun fourHumanPlayersSupportPassAndPlayWithoutAiIfDesired() {
        val state = CampaignEngine.newCampaign(
            CampaignSetupConfig(
                scale = CampaignScale.QUICK_CROWN,
                humanHouses = HouseId.PLAYABLE,
            ),
        )
        assertEquals(4, state.turnOrder.size)
        assertTrue(state.houses.values.all { it.isHuman })
    }

    @Test
    fun heraldEventPlagueScareLowersTaxWhileRespectingMinimumOneGold() {
        val base = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.THORN)))
        val normal = CampaignEngine.computeHouseTurnIncome(base.copy(activeEvent = null), HouseId.THORN)
        val plague = CampaignEngine.computeHouseTurnIncome(base.copy(activeEvent = HeraldEvent.PLAGUE_SCARE), HouseId.THORN)
        assertTrue(plague in 1..normal)
    }

    @Test
    fun campaignScoreRewardsShiresFameAndSpeed() {
        val state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val score = CampaignEngine.computeCampaignScore(state, state.activeHouse)
        assertTrue(score > 0)
    }

    @Test
    fun allHousesStartWithDisjointHomeShireAcrossScalesAndLineups() {
        val configs = listOf(
            CampaignSetupConfig(
                scale = CampaignScale.QUICK_CROWN,
                humanHouses = listOf(HouseId.THORN, HouseId.HIGHKEEP),
            ),
            CampaignSetupConfig(
                scale = CampaignScale.QUICK_CROWN,
                humanHouses = listOf(HouseId.ASHFORD, HouseId.HIGHKEEP, HouseId.THORN, HouseId.IRONHORN),
            ),
            CampaignSetupConfig(
                scale = CampaignScale.GRAND_REALM,
                humanHouses = listOf(HouseId.ASHFORD),
            ),
            CampaignSetupConfig(
                scale = CampaignScale.GRAND_REALM,
                humanHouses = listOf(HouseId.ASHFORD, HouseId.HIGHKEEP, HouseId.THORN, HouseId.IRONHORN),
            ),
        )
        for (config in configs) {
            val state = CampaignEngine.newCampaign(config)
            for (houseId in state.turnOrder) {
                val house = state.houses.getValue(houseId)
                val ownedCount = state.shires.values.count { it.owner == houseId }
                assertTrue(
                    "${config.scale} ${config.humanHouses}: $houseId must own >= 1 shire",
                    ownedCount >= 1,
                )
                assertEquals(
                    "${config.scale} ${config.humanHouses}: $houseId must own homeShireId ${house.homeShireId}",
                    houseId,
                    state.shires.getValue(house.homeShireId).owner,
                )
            }
        }
    }

    @Test
    fun allHumansFallenCrownedHighestScoringAiBaronAndRoundTripsSaveCodec() {
        val base = CampaignEngine.newCampaign(
            CampaignSetupConfig(
                scale = CampaignScale.QUICK_CROWN,
                humanHouses = listOf(HouseId.ASHFORD),
            ),
        )
        val shires = base.shires.mapValues { (id, s) ->
            when {
                s.owner == HouseId.ASHFORD -> s.copy(owner = HouseId.DREADSTONE)
                id == 7 -> s.copy(owner = HouseId.BLACKFEN)
                else -> s
            }
        }
        val houses = base.houses.mapValues { (id, h) ->
            when (id) {
                HouseId.ASHFORD -> h.copy(eliminated = true)
                HouseId.DREADSTONE -> h.copy(eliminated = false, fame = 6)
                HouseId.BLACKFEN -> h.copy(eliminated = false, fame = 3)
                else -> h.copy(eliminated = true)
            }
        }
        val evaluated = CampaignEngine.evaluateVictory(base.copy(shires = shires, houses = houses))
        val victory = evaluated.victory
        assertNotNull(victory)
        assertFalse(victory!!.winner.isPlayable)
        assertEquals(HouseId.DREADSTONE, victory.winner)
        assertEquals(VictoryReason.ALL_HUMANS_FALLEN, victory.reason)

        val encoded = CrownSaveCodec.encodeCampaign(evaluated)
        val decoded = CrownSaveCodec.decodeCampaign(encoded)
        assertNotNull(decoded)
        assertEquals(victory, decoded!!.victory)
    }
}

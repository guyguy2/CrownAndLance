package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldBattleAndSeasonTest {

    @Test
    fun knightStrengthDropsInMarshAndForest() {
        val army = ArmyRoster(footmen = 0, knights = 4, catapults = 0)
        val heartland = army.fieldStrength(ShireTerrain.HEARTLAND, leadership = 0)
        val marsh = army.fieldStrength(ShireTerrain.MARSH, leadership = 0)
        val forest = army.fieldStrength(ShireTerrain.FOREST, leadership = 0)
        assertEquals(14.0f, heartland, 0.01f)
        assertEquals(8.8f, marsh, 0.01f)
        assertEquals(8.8f, forest, 0.01f)
    }

    @Test
    fun leadershipBonusScalesFieldStrengthByThreePercentPerPoint() {
        val army = ArmyRoster(footmen = 10)
        val lowLead = army.fieldStrength(ShireTerrain.HEARTLAND, leadership = 5)
        val highLead = army.fieldStrength(ShireTerrain.HEARTLAND, leadership = 9)
        assertEquals(11.5f, lowLead, 0.01f)
        assertEquals(12.7f, highLead, 0.01f)
    }

    @Test
    fun briarwoodAmbushReducesEnemyStrengthBy25Percent() {
        val army = ArmyRoster(footmen = 20)
        val normal = army.fieldStrength(ShireTerrain.HEARTLAND, leadership = 0, ambushActive = false)
        val ambushed = army.fieldStrength(ShireTerrain.HEARTLAND, leadership = 0, ambushActive = true)
        assertEquals(normal * 0.75f, ambushed, 0.01f)
    }

    @Test
    fun winterIceEdgesOpenOnlyInWinter() {
        val topo = RealmMapCatalog.topology(CampaignScale.QUICK_CROWN)
        assertFalse(topo.areAdjacent(7, 8, Season.SPRING))
        assertFalse(topo.areAdjacent(7, 8, Season.SUMMER))
        assertFalse(topo.areAdjacent(7, 8, Season.AUTUMN))
        assertTrue(topo.areAdjacent(7, 8, Season.WINTER))
    }

    @Test
    fun springGivesLevyDiscountAndSummerGivesPlainsTax() {
        val springCost = CampaignEngine.footmanBatchCost(10, Season.SPRING)
        val summerCost = CampaignEngine.footmanBatchCost(10, Season.SUMMER)
        assertTrue(springCost < summerCost)

        val springState = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val summerState = springState.copy(season = Season.SUMMER, activeEvent = null)
        val springIncome = CampaignEngine.computeHouseTurnIncome(springState, HouseId.ASHFORD)
        val summerIncome = CampaignEngine.computeHouseTurnIncome(summerState, HouseId.ASHFORD)
        assertTrue(summerIncome > springIncome)
    }

    @Test
    fun winterIntactKeepAppliesMoralePenaltyAndKeepDefenseBonus() {
        var state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        // Make shire 6 owned by Dreadstone with a Keep (it already has one)
        val shire0 = state.shires.getValue(0)
        val shires = state.shires.toMutableMap()
        shires[0] = shire0.copy(garrison = ArmyRoster(footmen = 14, knights = 3))
        state = state.copy(season = Season.WINTER, shires = shires)

        val previewWinter = CampaignEngine.computeBattlePreview(state, HouseId.ASHFORD, 1, 6, keepBreached = false)
        val previewSummer = CampaignEngine.computeBattlePreview(state.copy(season = Season.SUMMER), HouseId.ASHFORD, 1, 6, keepBreached = false)

        assertTrue(previewWinter.keepBonusApplied)
        assertTrue(previewWinter.winterMoralePenalty)
        assertFalse(previewSummer.winterMoralePenalty)
        assertTrue(previewWinter.attackScore < previewSummer.attackScore)
    }

    @Test
    fun decisiveMarchCapturesShireAndGrantsFame() {
        var state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val shires = state.shires.toMutableMap()
        shires[1] = shires.getValue(1).copy(garrison = ArmyRoster(footmen = 22, knights = 5))
        state = state.copy(shires = shires)

        val result = CampaignEngine.marchAndResolve(state, HouseId.ASHFORD, 1, 3, SplitMix64(42L))
        assertTrue(result.success)
        assertTrue(result.battleOutcome!!.attackerWon)
        assertEquals(HouseId.ASHFORD, result.state.shires.getValue(3).owner)
        assertTrue(result.state.houses.getValue(HouseId.ASHFORD).fame > state.houses.getValue(HouseId.ASHFORD).fame)
    }

    @Test
    fun defeatingRivalLastShireEliminatesHouse() {
        var state = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val shires = state.shires.toMutableMap()
        shires[1] = shires.getValue(1).copy(garrison = ArmyRoster(footmen = 35, knights = 8))
        shires[7] = shires.getValue(7).copy(hasKeep = false, garrison = ArmyRoster(footmen = 2))
        state = state.copy(shires = shires)

        val result = CampaignEngine.marchAndResolve(state, HouseId.ASHFORD, 1, 7, SplitMix64(99L), keepBreached = true)
        assertTrue(result.battleOutcome!!.attackerWon)
        assertTrue(result.battleOutcome!!.defenderEliminated)
        assertTrue(result.state.houses.getValue(HouseId.BLACKFEN).eliminated)
    }

    @Test
    fun seasonWrapIncomeUsesNewSeasonAndEventForPlayerOne() {
        // Pick a seed where wrapping from Spring to Summer rolls null (calm) so +1g plains/coast bonus applies cleanly
        val calmSeed = (1L..100L).first { seed ->
            var probe = CampaignEngine.newCampaign(
                CampaignSetupConfig(scale = CampaignScale.QUICK_CROWN, humanHouses = listOf(HouseId.ASHFORD)),
            )
            val r = SplitMix64(seed)
            repeat(probe.turnOrder.size) { probe = CampaignEngine.endTurn(probe, r) }
            probe.season == Season.SUMMER && probe.activeEvent == null
        }

        var state = CampaignEngine.newCampaign(
            CampaignSetupConfig(scale = CampaignScale.QUICK_CROWN, humanHouses = listOf(HouseId.ASHFORD)),
        )
        val springIncome = CampaignEngine.computeHouseTurnIncome(state, HouseId.ASHFORD)
        val goldBeforeWrap = state.houses.getValue(HouseId.ASHFORD).gold
        val rng = SplitMix64(calmSeed)
        repeat(state.turnOrder.size) { state = CampaignEngine.endTurn(state, rng) }

        assertEquals(Season.SUMMER, state.season)
        assertEquals(HouseId.ASHFORD, state.activeHouseId)
        val expectedSummerIncome = CampaignEngine.computeHouseTurnIncome(state, HouseId.ASHFORD)
        val collected = state.houses.getValue(HouseId.ASHFORD).gold - goldBeforeWrap
        assertEquals(expectedSummerIncome, collected)
        assertTrue("Expected Summer income ($collected) > Spring income ($springIncome)", collected > springIncome)
    }

    @Test
    fun briarwoodSignalGrantsFavorToAllHumanHousesInTurnOrder() {
        val signalSeed = (1L..200L).first { seed ->
            var probe = CampaignEngine.newCampaign(
                CampaignSetupConfig(
                    scale = CampaignScale.QUICK_CROWN,
                    humanHouses = listOf(HouseId.ASHFORD, HouseId.HIGHKEEP),
                ),
            )
            val r = SplitMix64(seed)
            repeat(probe.turnOrder.size) { probe = CampaignEngine.endTurn(probe, r) }
            probe.activeEvent == HeraldEvent.BRIARWOOD_SIGNAL
        }

        var state = CampaignEngine.newCampaign(
            CampaignSetupConfig(
                scale = CampaignScale.QUICK_CROWN,
                humanHouses = listOf(HouseId.ASHFORD, HouseId.HIGHKEEP),
            ),
        )
        val p1FavorBefore = state.houses.getValue(HouseId.ASHFORD).favor
        val p2FavorBefore = state.houses.getValue(HouseId.HIGHKEEP).favor
        val rng = SplitMix64(signalSeed)

        // Complete full round to wrap into Briarwood Signal season on P1's turn
        repeat(state.turnOrder.size) { state = CampaignEngine.endTurn(state, rng) }
        assertEquals(HeraldEvent.BRIARWOOD_SIGNAL, state.activeEvent)
        assertEquals(HouseId.ASHFORD, state.activeHouseId)
        assertEquals(p1FavorBefore + 1, state.houses.getValue(HouseId.ASHFORD).favor)

        // Advance from P1 to P2 within the same Briarwood Signal season
        state = CampaignEngine.endTurn(state, rng)
        assertEquals(HeraldEvent.BRIARWOOD_SIGNAL, state.activeEvent)
        assertEquals(HouseId.HIGHKEEP, state.activeHouseId)
        assertEquals(p2FavorBefore + 1, state.houses.getValue(HouseId.HIGHKEEP).favor)
    }
}

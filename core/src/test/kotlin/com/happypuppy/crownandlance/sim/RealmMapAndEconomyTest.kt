package com.happypuppy.crownandlance.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealmMapAndEconomyTest {

    @Test
    fun quickCrownHas10ConnectedShires() {
        val topo = RealmMapCatalog.topology(CampaignScale.QUICK_CROWN)
        assertEquals(10, topo.nodes.size)
        val visited = bfsReachable(topo, 0, Season.SPRING)
        assertEquals(10, visited.size)
    }

    @Test
    fun grandRealmHas18ConnectedShires() {
        val topo = RealmMapCatalog.topology(CampaignScale.GRAND_REALM)
        assertEquals(18, topo.nodes.size)
        val visited = bfsReachable(topo, 0, Season.SPRING)
        assertEquals(18, visited.size)
    }

    @Test
    fun upkeepScalesWithFootmenAndKnights() {
        val roster = ArmyRoster(footmen = 16, knights = 5, catapults = 2)
        assertEquals(2 + 2, roster.upkeepGold())
    }

    @Test
    fun ashfordConnectedHeartlandYieldsTaxBonus() {
        val base = CampaignEngine.newCampaign(
            CampaignSetupConfig(scale = CampaignScale.QUICK_CROWN, humanHouses = listOf(HouseId.ASHFORD)),
        )
        // Shires 0 and 1 are both HEARTLAND and owned by Ashford, connected by bridge
        val income = CampaignEngine.computeHouseTurnIncome(base, HouseId.ASHFORD)
        assertTrue("Expected Ashford connected Heartland income >= 12, got $income", income >= 12)
    }

    @Test
    fun highkeepRaisesMaxLevyCapAndGarrisonDefense() {
        assertEquals(14, CampaignEngine.maxLevyCapForTurn(HouseId.HIGHKEEP))
        assertEquals(12, CampaignEngine.maxLevyCapForTurn(HouseId.ASHFORD))

        val state = CampaignEngine.newCampaign(
            CampaignSetupConfig(humanHouses = listOf(HouseId.HIGHKEEP)),
        )
        val homeId = state.houses.getValue(HouseId.HIGHKEEP).homeShireId
        val ok = CampaignEngine.recruitUnits(state, HouseId.HIGHKEEP, homeId, footmen = 14)
        assertTrue(ok.success)
        val over = CampaignEngine.recruitUnits(state, HouseId.HIGHKEEP, homeId, footmen = 15)
        assertFalse(over.success)
    }

    @Test
    fun stoneKeepCannotBeBuiltTwiceOnSameShire() {
        val state = CampaignEngine.newCampaign(
            CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)),
        )
        val homeId = state.houses.getValue(HouseId.ASHFORD).homeShireId
        // Home shire starts with a Keep
        val duplicate = CampaignEngine.buildStoneKeep(state, HouseId.ASHFORD, homeId)
        assertFalse(duplicate.success)

        // Second shire (id 1) starts without a Keep
        val built = CampaignEngine.buildStoneKeep(state, HouseId.ASHFORD, 1)
        assertTrue(built.success)
        assertTrue(built.state.shires.getValue(1).hasKeep)
    }

    @Test
    fun briarwoodScoutRespectsMaxTwoCap() {
        var state = CampaignEngine.newCampaign(
            CampaignSetupConfig(humanHouses = listOf(HouseId.HIGHKEEP)),
        )
        val s1 = CampaignEngine.hireBriarwoodScout(state, HouseId.HIGHKEEP)
        assertTrue(s1.success)
        val s2 = CampaignEngine.hireBriarwoodScout(s1.state, HouseId.HIGHKEEP)
        assertTrue(s2.success)
        val s3 = CampaignEngine.hireBriarwoodScout(s2.state, HouseId.HIGHKEEP)
        assertFalse(s3.success)
        assertEquals(2, s3.state.houses.getValue(HouseId.HIGHKEEP).scouts)
    }

    @Test
    fun briarwoodFavorPowersApplyExpectedEffects() {
        val state = CampaignEngine.newCampaign(
            CampaignSetupConfig(humanHouses = listOf(HouseId.THORN)),
        )
        // Thorn starts with 1 Favor
        val ambush = CampaignEngine.spendBriarwoodFavor(state, HouseId.THORN, BriarwoodPower.AMBUSH)
        assertTrue(ambush.success)
        assertTrue(ambush.state.houses.getValue(HouseId.THORN).ambushArmed)
        assertEquals(0, ambush.state.houses.getValue(HouseId.THORN).favor)

        // Cannot spend when 0 favor
        val empty = CampaignEngine.spendBriarwoodFavor(ambush.state, HouseId.THORN, BriarwoodPower.FOREST_LEVIES)
        assertFalse(empty.success)
    }

    @Test
    fun recruitRejectsEnemyShireAndInsufficientGold() {
        val state = CampaignEngine.newCampaign(
            CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)),
        )
        val enemy = CampaignEngine.recruitUnits(state, HouseId.ASHFORD, 6, footmen = 1)
        assertFalse(enemy.success)

        val broke = CampaignEngine.recruitUnits(state, HouseId.ASHFORD, 0, catapults = 5)
        assertFalse(broke.success)
    }

    private fun bfsReachable(topo: RealmTopology, start: Int, season: Season): Set<Int> {
        val seen = LinkedHashSet<Int>()
        val queue = ArrayDeque<Int>()
        seen.add(start)
        queue.add(start)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (n in topo.neighborsOf(cur, season)) {
                if (seen.add(n)) queue.add(n)
            }
        }
        return seen
    }
}

package com.happypuppy.crownandlance.sim

enum class AiActionKind {
    RECRUIT,
    FORTIFY,
    MARCH,
    JOUST,
    RAID,
    DIPLOMACY,
}

data class AiPersonality(
    val aggression: Float,
    val siegeBias: Float,
    val raidBias: Float,
    val joustBias: Float,
    val caution: Float,
)

data class AiDecision(
    val action: AiActionKind,
    val fromShireId: Int? = null,
    val targetShireId: Int? = null,
    val targetHouse: HouseId? = null,
    val summary: String,
)

object LordAiSystem {

    fun personalityFor(house: HouseId): AiPersonality = when (house) {
        HouseId.DREADSTONE -> AiPersonality(aggression = 1.30f, siegeBias = 1.65f, raidBias = 0.60f, joustBias = 0.55f, caution = 0.70f)
        HouseId.BLACKFEN -> AiPersonality(aggression = 1.00f, siegeBias = 0.70f, raidBias = 1.75f, joustBias = 0.65f, caution = 0.90f)
        HouseId.DEVANE -> AiPersonality(aggression = 0.90f, siegeBias = 0.75f, raidBias = 0.65f, joustBias = 1.85f, caution = 0.95f)
        HouseId.FROSTFORD -> AiPersonality(aggression = 0.75f, siegeBias = 0.95f, raidBias = 0.55f, joustBias = 0.80f, caution = 1.55f)
        else -> AiPersonality(aggression = 1.0f, siegeBias = 1.0f, raidBias = 1.0f, joustBias = 1.0f, caution = 1.0f)
    }

    fun chooseDecision(state: CampaignState, houseId: HouseId, rng: SplitMix64): AiDecision {
        val house = state.houses.getValue(houseId)
        val personality = personalityFor(houseId)
        val topo = RealmMapCatalog.topology(state.scale)
        val ownedShires = state.shires.values.filter { it.owner == houseId }
        if (ownedShires.isEmpty()) {
            return AiDecision(AiActionKind.RECRUIT, summary = "${houseId.displayName} regroups.")
        }

        val diffScale = state.difficulty.aiAggressionScale
        val canBuildKeep = house.gold >= UnitCosts.KEEP && ownedShires.any { !it.hasKeep }
        val marchCandidate = bestMarchCandidate(state, topo, houseId, personality)
        val raidTarget = bestRaidTarget(state, houseId)
        val joustTarget = bestJoustTarget(state, houseId)

        val scores = LinkedHashMap<AiActionKind, Float>()
        scores[AiActionKind.RECRUIT] = (if (house.gold >= 6) 24f else 8f) +
            (if (ownedShires.sumOf { it.garrison.totalUnits } < 14) 22f else 6f) +
            personality.siegeBias * 6f

        scores[AiActionKind.FORTIFY] = if (canBuildKeep) {
            20f * personality.caution + (if (ownedShires.none { it.hasKeep }) 18f else 4f)
        } else {
            -100f
        }

        scores[AiActionKind.MARCH] = if (marchCandidate != null) {
            (22f + marchCandidate.scoreBonus) * personality.aggression * diffScale
        } else {
            -100f
        }

        scores[AiActionKind.JOUST] = if (joustTarget != null) {
            24f * personality.joustBias + (if (state.activeEvent == HeraldEvent.KINGS_TOURNAMENT) 14f else 0f)
        } else {
            -100f
        }

        scores[AiActionKind.RAID] = if (raidTarget != null && house.woundedTurns == 0) {
            (22f + raidTarget.second * 0.25f) * personality.raidBias * diffScale
        } else {
            -100f
        }

        scores[AiActionKind.DIPLOMACY] = if (house.gold >= DiplomacySystem.TRUCE_COST_GOLD && ownedShires.size <= 2) {
            12f * personality.caution
        } else {
            2f
        }

        val chosen = scores.entries
            .map { (k, v) -> k to (v + rng.nextFloatRange(-3f, 3f)) }
            .maxBy { it.second }
            .first

        return when (chosen) {
            AiActionKind.MARCH -> if (marchCandidate != null) {
                AiDecision(
                    action = AiActionKind.MARCH,
                    fromShireId = marchCandidate.fromShireId,
                    targetShireId = marchCandidate.toShireId,
                    summary = "${houseId.lordName} marches from ${topo.node(marchCandidate.fromShireId).name} to ${topo.node(marchCandidate.toShireId).name}.",
                )
            } else {
                AiDecision(AiActionKind.RECRUIT, summary = "${houseId.lordName} musters troops.")
            }

            AiActionKind.FORTIFY -> {
                val target = ownedShires.firstOrNull { !it.hasKeep }?.nodeId
                AiDecision(
                    action = AiActionKind.FORTIFY,
                    targetShireId = target,
                    summary = "${houseId.lordName} raises a Stone Keep.",
                )
            }

            AiActionKind.JOUST -> AiDecision(
                action = AiActionKind.JOUST,
                targetHouse = joustTarget,
                summary = "${houseId.lordName} challenges ${joustTarget?.lordName ?: "rivals"} to a Grand Joust.",
            )

            AiActionKind.RAID -> AiDecision(
                action = AiActionKind.RAID,
                targetHouse = raidTarget?.first,
                summary = "${houseId.lordName} mounts a night raid on ${raidTarget?.first?.displayName ?: "a rival"}.",
            )

            AiActionKind.DIPLOMACY -> {
                val neighborOwner = ownedShires
                    .flatMap { topo.neighborsOf(it.nodeId, state.season) }
                    .mapNotNull { state.shires[it]?.owner }
                    .firstOrNull { it != houseId && !DiplomacySystem.hasActiveTruce(state, houseId, it) }
                AiDecision(
                    action = AiActionKind.DIPLOMACY,
                    targetHouse = neighborOwner,
                    summary = "${houseId.lordName} dispatches envoys.",
                )
            }

            AiActionKind.RECRUIT -> AiDecision(
                action = AiActionKind.RECRUIT,
                targetShireId = ownedShires.maxByOrNull { it.garrison.totalUnits }?.nodeId,
                summary = "${houseId.lordName} recruits levies and war gear.",
            )
        }
    }

    fun executeAiTurn(state: CampaignState, houseId: HouseId, rng: SplitMix64): CampaignState {
        var current = state
        val decision = chooseDecision(current, houseId, rng)
        val topo = RealmMapCatalog.topology(current.scale)
        val personality = personalityFor(houseId)

        // AI spends available gold smartly before or as part of its turn
        val homeId = current.shires.values.firstOrNull { it.owner == houseId && it.hasKeep }?.nodeId
            ?: current.shires.values.firstOrNull { it.owner == houseId }?.nodeId
        if (homeId != null && decision.action == AiActionKind.RECRUIT) {
            val h = current.houses.getValue(houseId)
            if (personality.siegeBias > 1.3f && h.gold >= UnitCosts.CATAPULT) {
                current = CampaignEngine.recruitUnits(current, houseId, homeId, catapults = 1).state
            }
            val h2 = current.houses.getValue(houseId)
            val knightsToBuy = (h2.gold / (UnitCosts.KNIGHT * 2)).coerceIn(0, 2)
            if (knightsToBuy > 0) {
                current = CampaignEngine.recruitUnits(current, houseId, homeId, knights = knightsToBuy).state
            }
            val h3 = current.houses.getValue(houseId)
            val footToBuy = h3.gold.coerceIn(0, 6)
            if (footToBuy > 0) {
                current = CampaignEngine.recruitUnits(current, houseId, homeId, footmen = footToBuy).state
            }
        }

        when (decision.action) {
            AiActionKind.FORTIFY -> {
                val shireId = decision.targetShireId
                if (shireId != null) {
                    current = CampaignEngine.buildStoneKeep(current, houseId, shireId).state
                }
            }

            AiActionKind.MARCH -> {
                val from = decision.fromShireId
                val to = decision.targetShireId
                if (from != null && to != null) {
                    val outcome = CampaignEngine.marchAndResolve(current, houseId, from, to, rng)
                    current = outcome.state
                }
            }

            AiActionKind.JOUST -> {
                val target = decision.targetHouse
                if (target != null) {
                    val actorHouse = current.houses.getValue(houseId)
                    val targetHouse = current.houses.getValue(target)
                    val winChance = (0.45f + (houseId.jousting - target.jousting) * 0.06f).coerceIn(0.2f, 0.85f)
                    val won = rng.nextFloat() < winChance
                    val rewardMult = if (current.activeEvent == HeraldEvent.KINGS_TOURNAMENT) 1.5f else 1.0f
                    val purse = (15 * rewardMult).toInt()
                    val fameGain = (2 * rewardMult).toInt()
                    val houses = current.houses.toMutableMap()
                    if (won) {
                        houses[houseId] = actorHouse.copy(gold = actorHouse.gold + purse, fame = actorHouse.fame + fameGain)
                        current = current.copy(
                            houses = houses,
                            turnLog = current.turnLog + "${houseId.lordName} wins a Grand Joust vs ${target.lordName} (+${fameGain} Fame).",
                        )
                    } else {
                        houses[target] = targetHouse.copy(gold = targetHouse.gold + purse, fame = targetHouse.fame + 1)
                        current = current.copy(
                            houses = houses,
                            turnLog = current.turnLog + "${houseId.lordName} tilts against ${target.lordName} and yields the purse.",
                        )
                    }
                }
            }

            AiActionKind.RAID -> {
                val target = decision.targetHouse
                if (target != null) {
                    val targetHouse = current.houses.getValue(target)
                    val actorHouse = current.houses.getValue(houseId)
                    val successChance = (0.38f + (houseId.swordplay - target.swordplay) * 0.06f).coerceIn(0.2f, 0.8f)
                    if (rng.nextFloat() < successChance && targetHouse.gold >= 6) {
                        val loot = (targetHouse.gold * 0.25f).toInt().coerceIn(4, 18)
                        val houses = current.houses.toMutableMap()
                        houses[houseId] = actorHouse.copy(gold = actorHouse.gold + loot)
                        houses[target] = targetHouse.copy(gold = (targetHouse.gold - loot).coerceAtLeast(0))
                        current = current.copy(
                            houses = houses,
                            turnLog = current.turnLog + "${houseId.lordName} raids ${target.displayName}'s vault for ${loot}g!",
                        )
                    } else {
                        current = current.copy(
                            turnLog = current.turnLog + "${houseId.lordName}'s raiders are repelled at ${target.displayName}'s walls.",
                        )
                    }
                }
            }

            AiActionKind.DIPLOMACY -> {
                val target = decision.targetHouse
                if (target != null) {
                    current = DiplomacySystem.proposeTruce(current, houseId, target).state
                }
            }

            AiActionKind.RECRUIT -> Unit
        }
        return current.copy(actionTakenThisTurn = true)
    }

    private data class MarchCandidate(
        val fromShireId: Int,
        val toShireId: Int,
        val scoreBonus: Float,
    )

    private fun bestMarchCandidate(
        state: CampaignState,
        topo: RealmTopology,
        houseId: HouseId,
        personality: AiPersonality,
    ): MarchCandidate? {
        var best: MarchCandidate? = null
        for (shire in state.shires.values) {
            if (shire.owner != houseId || shire.garrison.totalUnits <= 2) continue
            for (neighborId in topo.neighborsOf(shire.nodeId, state.season)) {
                val neighbor = state.shires.getValue(neighborId)
                if (neighbor.owner == houseId) continue
                if (neighbor.owner != null && DiplomacySystem.hasActiveTruce(state, houseId, neighbor.owner)) continue
                val preview = CampaignEngine.computeBattlePreview(state, houseId, shire.nodeId, neighborId)
                if (preview.requiresSiegeFirst && shire.garrison.catapults == 0 && personality.siegeBias < 1.2f) continue
                val ratio = preview.attackScore / preview.defenseScore.coerceAtLeast(1f)
                if (ratio < 0.85f * personality.caution) continue
                val bonus = (ratio - 1f) * 18f + (if (neighbor.owner == null) 14f else 6f) + topo.node(neighborId).baseTax
                if (best == null || bonus > best.scoreBonus) {
                    best = MarchCandidate(shire.nodeId, neighborId, bonus)
                }
            }
        }
        return best
    }

    private fun bestRaidTarget(state: CampaignState, houseId: HouseId): Pair<HouseId, Int>? =
        state.houses.values
            .filter { it.id != houseId && !it.eliminated && it.gold >= 12 && !DiplomacySystem.hasActiveTruce(state, houseId, it.id) }
            .maxByOrNull { it.gold }
            ?.let { it.id to it.gold }

    private fun bestJoustTarget(state: CampaignState, houseId: HouseId): HouseId? =
        state.houses.values
            .filter { it.id != houseId && !it.eliminated && !DiplomacySystem.hasActiveTruce(state, houseId, it.id) }
            .maxByOrNull { it.fame }
            ?.id
}

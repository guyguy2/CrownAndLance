package com.happypuppy.crownandlance.sim

enum class DiplomacyActionResultKind {
    ACCEPTED,
    REJECTED,
    INSUFFICIENT_GOLD,
    INSUFFICIENT_LEVERAGE,
    ALREADY_TRUCE,
    INVALID_TARGET,
}

data class DiplomacyOutcome(
    val state: CampaignState,
    val result: DiplomacyActionResultKind,
    val message: String,
    val goldDelta: Int = 0,
)

object DiplomacySystem {
    const val TRUCE_COST_GOLD = 10
    const val GIFT_COST_GOLD = 12
    const val TRUCE_DURATION_TURNS = 3
    const val TRUCE_BREAK_FAME_PENALTY = 3

    fun pairKey(a: HouseId, b: HouseId): String =
        if (a.ordinal <= b.ordinal) "${a.name}:${b.name}" else "${b.name}:${a.name}"

    fun relationBetween(state: CampaignState, a: HouseId, b: HouseId): DiplomacyRelation =
        state.diplomacy[pairKey(a, b)] ?: DiplomacyRelation()

    fun hasActiveTruce(state: CampaignState, a: HouseId, b: HouseId): Boolean =
        relationBetween(state, a, b).truceTurnsRemaining > 0

    fun proposeTruce(state: CampaignState, actor: HouseId, target: HouseId): DiplomacyOutcome {
        if (actor == target) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Cannot sign truce with yourself.")
        }
        val actorHouse = state.houses[actor] ?: return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Unknown actor.")
        val targetHouse = state.houses[target] ?: return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Unknown target.")
        if (targetHouse.eliminated) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "${target.displayName} is already vanquished.")
        }
        val rel = relationBetween(state, actor, target)
        if (rel.truceTurnsRemaining > 0) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.ALREADY_TRUCE, "Truce already active (${rel.truceTurnsRemaining} turns left).")
        }
        if (actorHouse.gold < TRUCE_COST_GOLD) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INSUFFICIENT_GOLD, "Need ${TRUCE_COST_GOLD}g to dispatch an envoy.")
        }

        val actorShires = state.shires.values.count { it.owner == actor }
        val targetShires = state.shires.values.count { it.owner == target }
        val threatScore = if (actorShires >= targetShires) 15 else 5
        val acceptanceScore = rel.relation + actor.leadership * 5 + actorHouse.fame * 4 + threatScore - rel.betrayalCount * 35
        val updatedHouses = state.houses.toMutableMap()
        updatedHouses[actor] = actorHouse.copy(gold = actorHouse.gold - TRUCE_COST_GOLD)

        return if (acceptanceScore >= 20 || targetHouse.isHuman) {
            val nextDiplomacy = state.diplomacy.toMutableMap()
            nextDiplomacy[pairKey(actor, target)] = rel.copy(
                relation = (rel.relation + 15).coerceIn(-100, 100),
                truceTurnsRemaining = TRUCE_DURATION_TURNS,
            )
            val msg = "${target.lordName} seals a ${TRUCE_DURATION_TURNS}-turn truce."
            DiplomacyOutcome(
                state = state.copy(
                    houses = updatedHouses,
                    diplomacy = nextDiplomacy,
                    turnLog = state.turnLog + msg,
                ),
                result = DiplomacyActionResultKind.ACCEPTED,
                message = msg,
                goldDelta = -TRUCE_COST_GOLD,
            )
        } else {
            val msg = "${target.lordName} spurns your envoy (score $acceptanceScore < 20)."
            DiplomacyOutcome(
                state = state.copy(houses = updatedHouses, turnLog = state.turnLog + msg),
                result = DiplomacyActionResultKind.REJECTED,
                message = msg,
                goldDelta = -TRUCE_COST_GOLD,
            )
        }
    }

    fun demandTribute(state: CampaignState, actor: HouseId, target: HouseId): DiplomacyOutcome {
        if (actor == target) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Invalid target.")
        }
        val actorHouse = state.houses[actor] ?: return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Unknown actor.")
        val targetHouse = state.houses[target] ?: return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Unknown target.")
        if (targetHouse.eliminated) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "${target.displayName} is vanquished.")
        }
        val topo = RealmMapCatalog.topology(state.scale)
        val actorBorderStrength = borderStrengthAgainst(state, topo, actor, target)
        val targetBorderStrength = borderStrengthAgainst(state, topo, target, actor)
        if (actorBorderStrength < maxOf(6f, targetBorderStrength * 1.6f)) {
            return DiplomacyOutcome(
                state,
                DiplomacyActionResultKind.INSUFFICIENT_LEVERAGE,
                "Need >= 1.6x bordering field strength to demand tribute.",
            )
        }
        val tribute = (targetHouse.gold * 0.25f).toInt().coerceAtLeast(if (targetHouse.gold >= 4) 4 else targetHouse.gold)
        val updatedHouses = state.houses.toMutableMap()
        updatedHouses[actor] = actorHouse.copy(gold = actorHouse.gold + tribute)
        updatedHouses[target] = targetHouse.copy(gold = (targetHouse.gold - tribute).coerceAtLeast(0))

        val rel = relationBetween(state, actor, target)
        val nextDiplomacy = state.diplomacy.toMutableMap()
        nextDiplomacy[pairKey(actor, target)] = rel.copy(relation = (rel.relation - 20).coerceIn(-100, 100))

        val msg = "${target.lordName} yields ${tribute}g tribute to ${actor.displayName}."
        return DiplomacyOutcome(
            state = state.copy(
                houses = updatedHouses,
                diplomacy = nextDiplomacy,
                turnLog = state.turnLog + msg,
            ),
            result = DiplomacyActionResultKind.ACCEPTED,
            message = msg,
            goldDelta = tribute,
        )
    }

    fun offerAllianceGift(state: CampaignState, actor: HouseId, target: HouseId): DiplomacyOutcome {
        if (actor == target) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Invalid target.")
        }
        val actorHouse = state.houses[actor] ?: return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Unknown actor.")
        val targetHouse = state.houses[target] ?: return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "Unknown target.")
        if (targetHouse.eliminated) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INVALID_TARGET, "${target.displayName} is vanquished.")
        }
        if (actorHouse.gold < GIFT_COST_GOLD) {
            return DiplomacyOutcome(state, DiplomacyActionResultKind.INSUFFICIENT_GOLD, "Need ${GIFT_COST_GOLD}g to send an alliance gift.")
        }
        val updatedHouses = state.houses.toMutableMap()
        updatedHouses[actor] = actorHouse.copy(gold = actorHouse.gold - GIFT_COST_GOLD)
        updatedHouses[target] = targetHouse.copy(gold = targetHouse.gold + GIFT_COST_GOLD / 2)

        val rel = relationBetween(state, actor, target)
        val nextDiplomacy = state.diplomacy.toMutableMap()
        nextDiplomacy[pairKey(actor, target)] = rel.copy(relation = (rel.relation + 25).coerceIn(-100, 100))
        val msg = "${actor.displayName} sends royal gifts to ${target.lordName} (+25 relation)."
        return DiplomacyOutcome(
            state = state.copy(
                houses = updatedHouses,
                diplomacy = nextDiplomacy,
                turnLog = state.turnLog + msg,
            ),
            result = DiplomacyActionResultKind.ACCEPTED,
            message = msg,
            goldDelta = -GIFT_COST_GOLD,
        )
    }

    fun recordTruceBetrayal(state: CampaignState, betrayer: HouseId, victim: HouseId): CampaignState {
        val rel = relationBetween(state, betrayer, victim)
        if (rel.truceTurnsRemaining <= 0) return state
        val nextDiplomacy = state.diplomacy.toMutableMap()
        for ((k, existing) in state.diplomacy) {
            if (k.contains(betrayer.name)) {
                val isPair = k == pairKey(betrayer, victim)
                nextDiplomacy[k] = existing.copy(
                    relation = (existing.relation - if (isPair) 45 else 15).coerceIn(-100, 100),
                    truceTurnsRemaining = if (isPair) 0 else existing.truceTurnsRemaining,
                    betrayalCount = existing.betrayalCount + if (isPair) 1 else 0,
                )
            }
        }
        val updatedHouses = state.houses.toMutableMap()
        val bState = updatedHouses.getValue(betrayer)
        updatedHouses[betrayer] = bState.copy(fame = (bState.fame - TRUCE_BREAK_FAME_PENALTY).coerceAtLeast(0))
        return state.copy(
            houses = updatedHouses,
            diplomacy = nextDiplomacy,
            turnLog = state.turnLog + "${betrayer.displayName} breaks truce with ${victim.displayName}! (-3 Fame)",
        )
    }

    fun tickTrucesForHouse(state: CampaignState, houseId: HouseId): CampaignState {
        var changed = false
        val nextDiplomacy = state.diplomacy.toMutableMap()
        for ((k, rel) in state.diplomacy) {
            if (k.startsWith("${houseId.name}:") || k.endsWith(":${houseId.name}")) {
                if (rel.truceTurnsRemaining > 0) {
                    nextDiplomacy[k] = rel.copy(truceTurnsRemaining = rel.truceTurnsRemaining - 1)
                    changed = true
                }
            }
        }
        return if (changed) state.copy(diplomacy = nextDiplomacy) else state
    }

    private fun borderStrengthAgainst(
        state: CampaignState,
        topo: RealmTopology,
        owner: HouseId,
        target: HouseId,
    ): Float {
        var best = 0f
        for ((shireId, shire) in state.shires) {
            if (shire.owner != owner) continue
            val touchesTarget = topo.neighborsOf(shireId, state.season).any { nId ->
                state.shires[nId]?.owner == target
            }
            if (touchesTarget) {
                val s = shire.garrison.fieldStrength(topo.node(shireId).terrain, owner.leadership)
                if (s > best) best = s
            }
        }
        return best
    }
}

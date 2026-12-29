package com.happypuppy.crownandlance.sim

data class CampaignMutationResult(
    val state: CampaignState,
    val success: Boolean,
    val message: String,
    val battleOutcome: BattleOutcome? = null,
)

object CampaignEngine {
    const val BASE_LEVY_CAP_PER_TURN = 12
    const val HIGHKEEP_EXTRA_LEVY_CAP = 2
    const val ROYAL_MANDATE_SHIRE_RATIO = 0.65f
    const val ROYAL_MANDATE_FAME = 12
    const val MAX_FAVOR = 3

    fun newCampaign(config: CampaignSetupConfig): CampaignState {
        val topo = RealmMapCatalog.topology(config.scale)
        val humanHouses = config.humanHouses.distinct().ifEmpty { listOf(HouseId.ASHFORD) }

        val activeFactions = LinkedHashSet<HouseId>(humanHouses)
        val targetFactionCount = if (config.scale == CampaignScale.QUICK_CROWN) 4 else 6
        for (ai in HouseId.AI_BARONS) {
            if (activeFactions.size >= targetFactionCount) break
            if (ai !in activeFactions) activeFactions.add(ai)
        }
        val turnOrder = activeFactions.toList()

        val shires = LinkedHashMap<Int, ShireState>(topo.nodes.size)
        for (node in topo.nodes) {
            shires[node.id] = ShireState(
                nodeId = node.id,
                owner = null,
                hasKeep = false,
                garrison = ArmyRoster(footmen = 4, knights = 1),
            )
        }

        val houses = LinkedHashMap<HouseId, HouseState>(turnOrder.size)
        val startingSlots = startingShiresFor(config.scale)
        val assignedByHouse = LinkedHashMap<HouseId, List<Int>>(turnOrder.size)

        // Pass 1: assign primary shires so no house can overwrite another house's home shire
        turnOrder.forEachIndexed { idx, houseId ->
            val isHuman = houseId in humanHouses
            val assignedIds = startingSlots[houseId]
                ?: listOf(topo.nodes[idx % topo.nodes.size].id)
            assignedByHouse[houseId] = assignedIds
            val primaryShireId = assignedIds.first()
            if (primaryShireId in shires) {
                val initialFoot = when (houseId) {
                    HouseId.HIGHKEEP -> 10
                    HouseId.DREADSTONE -> 9
                    else -> 8
                }
                val initialKnights = if (houseId == HouseId.IRONHORN) 3 else 2
                val initialCatapults = if (houseId == HouseId.DREADSTONE) 1 else 0
                shires[primaryShireId] = ShireState(
                    nodeId = primaryShireId,
                    owner = houseId,
                    hasKeep = true,
                    garrison = ArmyRoster(initialFoot, initialKnights, initialCatapults),
                )
            }
            val startGold = when (houseId) {
                HouseId.ASHFORD -> 45
                HouseId.HIGHKEEP -> 60
                HouseId.THORN -> 40
                HouseId.IRONHORN -> 35
                else -> 40 + config.difficulty.aiGoldBonus
            }
            val startFavor = if (houseId == HouseId.THORN) 1 else 0
            houses[houseId] = HouseState(
                id = houseId,
                isHuman = isHuman,
                playerIndex = if (isHuman) humanHouses.indexOf(houseId) else -1,
                gold = startGold,
                fame = 2,
                favor = startFavor,
                scouts = 0,
                homeShireId = primaryShireId,
            )
        }

        // Pass 2: assign secondary shires only if unoccupied
        for ((houseId, assignedIds) in assignedByHouse) {
            assignedIds.drop(1).forEach { shireId ->
                val existing = shires[shireId]
                if (existing != null && existing.owner == null) {
                    val initialFoot = when (houseId) {
                        HouseId.HIGHKEEP -> 10
                        HouseId.DREADSTONE -> 9
                        else -> 8
                    }
                    val initialKnights = if (houseId == HouseId.IRONHORN) 3 else 2
                    shires[shireId] = ShireState(
                        nodeId = shireId,
                        owner = houseId,
                        hasKeep = false,
                        garrison = ArmyRoster(initialFoot, initialKnights, 0),
                    )
                }
            }
        }

        // For Quick Crown 10-shire layout, assign Ashford's second central shire if Ashford is active
        if (config.scale == CampaignScale.QUICK_CROWN && HouseId.ASHFORD in houses) {
            shires[1] = shires.getValue(1).let {
                if (it.owner == null) it.copy(owner = HouseId.ASHFORD, garrison = ArmyRoster(6, 1)) else it
            }
        }

        val diplomacy = LinkedHashMap<String, DiplomacyRelation>()
        for (i in turnOrder.indices) {
            for (j in i + 1 until turnOrder.size) {
                diplomacy[DiplomacySystem.pairKey(turnOrder[i], turnOrder[j])] = DiplomacyRelation(relation = 0)
            }
        }

        val multiHuman = humanHouses.size > 1
        return CampaignState(
            scale = config.scale,
            difficulty = config.difficulty,
            seed = config.seed,
            turnNumber = 1,
            season = Season.SPRING,
            activeEvent = null,
            turnOrder = turnOrder,
            activeTurnIndex = 0,
            houses = houses,
            shires = shires,
            diplomacy = diplomacy,
            actionTakenThisTurn = false,
            turnLog = listOf("Year 1 Spring: Eldermere awaits a rightful sovereign."),
            victory = null,
            pendingPrivacyCurtain = multiHuman && houses.getValue(turnOrder.first()).isHuman,
        )
    }

    private fun startingShiresFor(scale: CampaignScale): Map<HouseId, List<Int>> = when (scale) {
        CampaignScale.QUICK_CROWN -> mapOf(
            HouseId.ASHFORD to listOf(0, 1),
            HouseId.HIGHKEEP to listOf(2),
            HouseId.THORN to listOf(3),
            HouseId.IRONHORN to listOf(4, 5),
            HouseId.DREADSTONE to listOf(6),
            HouseId.BLACKFEN to listOf(7),
            HouseId.DEVANE to listOf(8),
            HouseId.FROSTFORD to listOf(9),
        )
        CampaignScale.GRAND_REALM -> mapOf(
            HouseId.ASHFORD to listOf(0, 1),
            HouseId.HIGHKEEP to listOf(2, 5),
            HouseId.THORN to listOf(3),
            HouseId.IRONHORN to listOf(6, 7),
            HouseId.DREADSTONE to listOf(11),
            HouseId.BLACKFEN to listOf(15, 16),
            HouseId.DEVANE to listOf(13, 14),
            HouseId.FROSTFORD to listOf(12, 17),
        )
    }

    fun dismissPrivacyCurtain(state: CampaignState): CampaignState =
        state.copy(pendingPrivacyCurtain = false)

    fun levyCostFootman(season: Season): Int =
        if (season == Season.SPRING) 1 else UnitCosts.FOOTMAN

    fun footmanBatchCost(count: Int, season: Season): Int {
        if (count <= 0) return 0
        return if (season == Season.SPRING) {
            kotlin.math.ceil(count * UnitCosts.FOOTMAN * 0.85).toInt().coerceAtLeast(1)
        } else {
            count * UnitCosts.FOOTMAN
        }
    }

    fun knightCost(event: HeraldEvent?): Int =
        if (event == HeraldEvent.TRAVELING_ARMORY_SMITH) UnitCosts.KNIGHT - 1 else UnitCosts.KNIGHT

    fun maxLevyCapForTurn(houseId: HouseId): Int =
        BASE_LEVY_CAP_PER_TURN + if (houseId == HouseId.HIGHKEEP) HIGHKEEP_EXTRA_LEVY_CAP else 0

    fun recruitUnits(
        state: CampaignState,
        houseId: HouseId,
        shireId: Int,
        footmen: Int = 0,
        knights: Int = 0,
        catapults: Int = 0,
    ): CampaignMutationResult {
        if (footmen < 0 || knights < 0 || catapults < 0) {
            return CampaignMutationResult(state, false, "Negative recruitment is invalid.")
        }
        if (footmen == 0 && knights == 0 && catapults == 0) {
            return CampaignMutationResult(state, false, "Select units to muster.")
        }
        val house = state.houses[houseId] ?: return CampaignMutationResult(state, false, "Unknown House.")
        val shire = state.shires[shireId] ?: return CampaignMutationResult(state, false, "Unknown shire.")
        if (shire.owner != houseId) {
            return CampaignMutationResult(state, false, "You can only muster in a shire you hold.")
        }
        val levyCap = maxLevyCapForTurn(houseId)
        if (footmen > levyCap) {
            return CampaignMutationResult(state, false, "Max $levyCap levies per muster.")
        }
        val totalCost = footmanBatchCost(footmen, state.season) +
            knights * knightCost(state.activeEvent) +
            catapults * UnitCosts.CATAPULT
        if (house.gold < totalCost) {
            return CampaignMutationResult(state, false, "Need ${totalCost}g (have ${house.gold}g).")
        }
        val houses = state.houses.toMutableMap()
        houses[houseId] = house.copy(gold = house.gold - totalCost)
        val shires = state.shires.toMutableMap()
        shires[shireId] = shire.copy(
            garrison = shire.garrison.copy(
                footmen = shire.garrison.footmen + footmen,
                knights = shire.garrison.knights + knights,
                catapults = shire.garrison.catapults + catapults,
            ),
        )
        val topo = RealmMapCatalog.topology(state.scale)
        val msg = "${houseId.displayName} musters in ${topo.node(shireId).name} (-${totalCost}g)."
        return CampaignMutationResult(
            state = state.copy(houses = houses, shires = shires, turnLog = state.turnLog + msg),
            success = true,
            message = msg,
        )
    }

    fun buildStoneKeep(state: CampaignState, houseId: HouseId, shireId: Int): CampaignMutationResult {
        val house = state.houses[houseId] ?: return CampaignMutationResult(state, false, "Unknown House.")
        val shire = state.shires[shireId] ?: return CampaignMutationResult(state, false, "Unknown shire.")
        if (shire.owner != houseId) {
            return CampaignMutationResult(state, false, "You must hold this shire to fortify it.")
        }
        if (shire.hasKeep) {
            return CampaignMutationResult(state, false, "Shire already has a Stone Keep.")
        }
        if (house.gold < UnitCosts.KEEP) {
            return CampaignMutationResult(state, false, "Need ${UnitCosts.KEEP}g to raise a Stone Keep.")
        }
        val houses = state.houses.toMutableMap()
        houses[houseId] = house.copy(gold = house.gold - UnitCosts.KEEP, fame = house.fame + 1)
        val shires = state.shires.toMutableMap()
        shires[shireId] = shire.copy(hasKeep = true)
        val topo = RealmMapCatalog.topology(state.scale)
        val msg = "${houseId.displayName} erects a Stone Keep in ${topo.node(shireId).name} (+1 Fame)."
        return CampaignMutationResult(
            state = state.copy(houses = houses, shires = shires, turnLog = state.turnLog + msg),
            success = true,
            message = msg,
        )
    }

    fun hireBriarwoodScout(state: CampaignState, houseId: HouseId): CampaignMutationResult {
        val house = state.houses[houseId] ?: return CampaignMutationResult(state, false, "Unknown House.")
        if (house.scouts >= UnitCosts.MAX_SCOUTS) {
            return CampaignMutationResult(state, false, "Maximum ${UnitCosts.MAX_SCOUTS} Briarwood Scouts reached.")
        }
        if (house.gold < UnitCosts.SCOUT) {
            return CampaignMutationResult(state, false, "Need ${UnitCosts.SCOUT}g to hire a Briarwood Scout.")
        }
        val houses = state.houses.toMutableMap()
        houses[houseId] = house.copy(gold = house.gold - UnitCosts.SCOUT, scouts = house.scouts + 1)
        val msg = "${houseId.displayName} hires a Briarwood Scout."
        return CampaignMutationResult(
            state = state.copy(houses = houses, turnLog = state.turnLog + msg),
            success = true,
            message = msg,
        )
    }

    fun spendBriarwoodFavor(state: CampaignState, houseId: HouseId, power: BriarwoodPower): CampaignMutationResult {
        val house = state.houses[houseId] ?: return CampaignMutationResult(state, false, "Unknown House.")
        if (house.favor <= 0) {
            return CampaignMutationResult(state, false, "No Briarwood Favor available.")
        }
        val houses = state.houses.toMutableMap()
        val shires = state.shires.toMutableMap()
        when (power) {
            BriarwoodPower.AMBUSH -> {
                if (house.ambushArmed) {
                    return CampaignMutationResult(state, false, "Briarwood Ambush already armed.")
                }
                houses[houseId] = house.copy(favor = house.favor - 1, ambushArmed = true)
            }
            BriarwoodPower.VAULT_GUIDE -> {
                if (house.vaultGuideArmed) {
                    return CampaignMutationResult(state, false, "Vault Guide already armed.")
                }
                houses[houseId] = house.copy(favor = house.favor - 1, vaultGuideArmed = true)
            }
            BriarwoodPower.FOREST_LEVIES -> {
                val targetShire = shires.values.firstOrNull { it.nodeId == house.homeShireId && it.owner == houseId }
                    ?: shires.values.firstOrNull { it.owner == houseId }
                    ?: return CampaignMutationResult(state, false, "No held shire for levies.")
                houses[houseId] = house.copy(favor = house.favor - 1)
                shires[targetShire.nodeId] = targetShire.copy(
                    garrison = targetShire.garrison.copy(footmen = targetShire.garrison.footmen + 6),
                )
            }
        }
        val msg = "${houseId.displayName} calls upon Kestrel: ${power.label}."
        return CampaignMutationResult(
            state = state.copy(houses = houses, shires = shires, turnLog = state.turnLog + msg),
            success = true,
            message = msg,
        )
    }

    fun computeHouseTurnIncome(state: CampaignState, houseId: HouseId): Int {
        val topo = RealmMapCatalog.topology(state.scale)
        var grossTax = 0
        var upkeep = 0
        val ownedHeartlands = state.shires.values.filter {
            it.owner == houseId && topo.node(it.nodeId).terrain == ShireTerrain.HEARTLAND
        }
        val connectedHeartlandBonus = houseId == HouseId.ASHFORD && ownedHeartlands.any { hShire ->
            topo.neighborsOf(hShire.nodeId, state.season).any { nId ->
                state.shires[nId]?.owner == houseId && topo.node(nId).terrain == ShireTerrain.HEARTLAND
            }
        }

        for (shire in state.shires.values) {
            if (shire.owner != houseId) continue
            val node = topo.node(shire.nodeId)
            var tax = node.baseTax
            if (shire.hasKeep) tax += 2
            if (state.season == Season.SUMMER && (node.terrain == ShireTerrain.HEARTLAND || node.terrain == ShireTerrain.COAST)) {
                tax += 1
            }
            if (state.activeEvent == HeraldEvent.PLAGUE_SCARE) {
                tax = (tax - 1).coerceAtLeast(1)
            }
            if (connectedHeartlandBonus && node.terrain == ShireTerrain.HEARTLAND) {
                tax = kotlin.math.ceil(tax * 1.10).toInt()
            }
            grossTax += tax
            upkeep += shire.garrison.upkeepGold()
        }

        val harvestBonus = if (state.activeEvent == HeraldEvent.ROYAL_HARVEST_TAX &&
            state.shires.values.count { it.owner == houseId } >= 2
        ) 6 else 0

        return (grossTax + harvestBonus - upkeep).coerceAtLeast(1)
    }

    fun transferGarrison(
        state: CampaignState,
        houseId: HouseId,
        fromShireId: Int,
        toShireId: Int,
        ratio: Float = 0.75f,
    ): CampaignMutationResult {
        val topo = RealmMapCatalog.topology(state.scale)
        if (!topo.areAdjacent(fromShireId, toShireId, state.season)) {
            return CampaignMutationResult(state, false, "Shires are not connected this season.")
        }
        val from = state.shires.getValue(fromShireId)
        val to = state.shires.getValue(toShireId)
        if (from.owner != houseId || to.owner != houseId) {
            return CampaignMutationResult(state, false, "Both shires must belong to your House.")
        }
        val sendFoot = ((from.garrison.footmen * ratio).toInt()).coerceAtMost((from.garrison.footmen - 1).coerceAtLeast(0))
        val sendKnights = (from.garrison.knights * ratio).toInt()
        val sendCats = from.garrison.catapults
        if (sendFoot + sendKnights + sendCats <= 0) {
            return CampaignMutationResult(state, false, "Leave at least 1 garrison unit behind.")
        }
        val shires = state.shires.toMutableMap()
        shires[fromShireId] = from.copy(
            garrison = ArmyRoster(
                from.garrison.footmen - sendFoot,
                from.garrison.knights - sendKnights,
                from.garrison.catapults - sendCats,
            ),
        )
        shires[toShireId] = to.copy(
            garrison = ArmyRoster(
                to.garrison.footmen + sendFoot,
                to.garrison.knights + sendKnights,
                to.garrison.catapults + sendCats,
            ),
        )
        val msg = "${houseId.displayName} reinforces ${topo.node(toShireId).name} from ${topo.node(fromShireId).name}."
        return CampaignMutationResult(state.copy(shires = shires, turnLog = state.turnLog + msg), true, msg)
    }

    fun computeBattlePreview(
        state: CampaignState,
        attackerHouse: HouseId,
        fromShireId: Int,
        toShireId: Int,
        keepBreached: Boolean = false,
    ): BattlePreview {
        val topo = RealmMapCatalog.topology(state.scale)
        val fromShire = state.shires.getValue(fromShireId)
        val toShire = state.shires.getValue(toShireId)
        val targetNode = topo.node(toShireId)

        val sendingRoster = ArmyRoster(
            footmen = (fromShire.garrison.footmen - 1).coerceAtLeast(if (fromShire.garrison.knights == 0) 0 else 0),
            knights = fromShire.garrison.knights,
            catapults = fromShire.garrison.catapults,
        )
        var attackScore = sendingRoster.fieldStrength(targetNode.terrain, attackerHouse.leadership)
        val winterMoralePenalty = state.season == Season.WINTER && toShire.hasKeep && !keepBreached
        if (winterMoralePenalty) {
            attackScore *= 0.85f
        }

        val defHouse = toShire.owner
        val defLeadership = defHouse?.leadership ?: 4
        val ambushActive = state.houses[attackerHouse]?.ambushArmed == true
        var defenseScore = toShire.garrison.fieldStrength(targetNode.terrain, defLeadership, ambushActive)
        val keepBonusApplied = toShire.hasKeep && !keepBreached
        if (keepBonusApplied) {
            defenseScore *= 1.50f
        }
        if (defHouse == HouseId.HIGHKEEP) {
            defenseScore *= 1.15f
        }

        val requiresSiegeFirst = toShire.hasKeep && !keepBreached && toShire.owner != null
        val ratio = attackScore / defenseScore.coerceAtLeast(0.5f)
        val oddsLabel = when {
            requiresSiegeFirst && fromShire.garrison.catapults > 0 -> BattleOddsLabel.SIEGE_REQUIRED
            ratio >= 1.20f -> BattleOddsLabel.FAVORED
            ratio >= 0.85f -> BattleOddsLabel.EVEN
            else -> BattleOddsLabel.RISKY
        }
        return BattlePreview(
            fromShireId = fromShireId,
            toShireId = toShireId,
            attackScore = attackScore,
            defenseScore = defenseScore,
            keepBonusApplied = keepBonusApplied,
            winterMoralePenalty = winterMoralePenalty,
            ambushApplied = ambushActive,
            requiresSiegeFirst = requiresSiegeFirst,
            oddsLabel = oddsLabel,
        )
    }

    /**
     * Resolves an open-field battle or post-siege storming assault deterministically.
     */
    fun resolveFieldBattle(
        attackingArmy: ArmyRoster,
        defendingArmy: ArmyRoster,
        attackerHouse: HouseId,
        defenderHouse: HouseId?,
        terrain: ShireTerrain,
        season: Season,
        defenderHasIntactKeep: Boolean,
        ambushActive: Boolean,
        rng: SplitMix64,
    ): Pair<Boolean, Pair<ArmyRoster, ArmyRoster>> {
        var atkScore = attackingArmy.fieldStrength(terrain, attackerHouse.leadership)
        if (season == Season.WINTER && defenderHasIntactKeep) {
            atkScore *= 0.85f
        }
        var defScore = defendingArmy.fieldStrength(terrain, defenderHouse?.leadership ?: 4, ambushActive)
        if (defenderHasIntactKeep) {
            defScore *= 1.50f
        }
        if (defenderHouse == HouseId.HIGHKEEP) {
            defScore *= 1.15f
        }

        // Small deterministic tactical variance (+/- 6%)
        val atkRoll = atkScore * rng.nextFloatRange(0.94f, 1.06f)
        val defRoll = defScore * rng.nextFloatRange(0.94f, 1.06f)
        val attackerWon = atkRoll >= defRoll

        val atkLossRatio = if (attackerWon) {
            (defRoll / atkRoll.coerceAtLeast(1f) * 0.45f).coerceIn(0.10f, 0.55f)
        } else {
            (0.45f + (defRoll - atkRoll) / defRoll.coerceAtLeast(1f) * 0.35f).coerceIn(0.45f, 0.80f)
        }
        val defLossRatio = if (attackerWon) 1.0f else {
            (atkRoll / defRoll.coerceAtLeast(1f) * 0.50f).coerceIn(0.15f, 0.60f)
        }

        val atkCas = ArmyRoster(
            footmen = (attackingArmy.footmen * atkLossRatio).toInt(),
            knights = (attackingArmy.knights * atkLossRatio * 0.8f).toInt(),
            catapults = if (attackerWon) 0 else (attackingArmy.catapults * 0.5f).toInt(),
        )
        val defCas = ArmyRoster(
            footmen = (defendingArmy.footmen * defLossRatio).toInt(),
            knights = (defendingArmy.knights * defLossRatio).toInt(),
            catapults = (defendingArmy.catapults * defLossRatio).toInt(),
        )
        return attackerWon to (atkCas to defCas)
    }

    fun marchAndResolve(
        state: CampaignState,
        attackerHouse: HouseId,
        fromShireId: Int,
        toShireId: Int,
        rng: SplitMix64,
        keepBreached: Boolean = false,
        defenderMoraleSurrendered: Boolean = false,
    ): CampaignMutationResult {
        val topo = RealmMapCatalog.topology(state.scale)
        if (!topo.areAdjacent(fromShireId, toShireId, state.season)) {
            return CampaignMutationResult(state, false, "Target shire is not reachable this season.")
        }
        val fromShire = state.shires.getValue(fromShireId)
        val toShire = state.shires.getValue(toShireId)
        if (fromShire.owner != attackerHouse) {
            return CampaignMutationResult(state, false, "You do not control the origin shire.")
        }
        if (toShire.owner == attackerHouse) {
            return transferGarrison(state, attackerHouse, fromShireId, toShireId)
        }

        val attackingArmy = ArmyRoster(
            footmen = (fromShire.garrison.footmen - 1).coerceAtLeast(0),
            knights = fromShire.garrison.knights,
            catapults = fromShire.garrison.catapults,
        )
        if (attackingArmy.totalUnits <= 0) {
            return CampaignMutationResult(state, false, "Need more than 1 garrison unit to march out.")
        }

        var working = state
        val defenderHouse = toShire.owner
        if (defenderHouse != null && DiplomacySystem.hasActiveTruce(working, attackerHouse, defenderHouse)) {
            working = DiplomacySystem.recordTruceBetrayal(working, attackerHouse, defenderHouse)
        }

        val attackerState = working.houses.getValue(attackerHouse)
        val targetNode = topo.node(toShireId)
        val intactKeep = toShire.hasKeep && !keepBreached

        val (won, casualtiesPair) = if (defenderMoraleSurrendered) {
            true to (ArmyRoster() to toShire.garrison)
        } else {
            resolveFieldBattle(
                attackingArmy = attackingArmy,
                defendingArmy = toShire.garrison,
                attackerHouse = attackerHouse,
                defenderHouse = defenderHouse,
                terrain = targetNode.terrain,
                season = working.season,
                defenderHasIntactKeep = intactKeep,
                ambushActive = attackerState.ambushArmed,
                rng = rng,
            )
        }

        val (atkCas, defCas) = casualtiesPair
        val survivingAttackers = ArmyRoster(
            footmen = (attackingArmy.footmen - atkCas.footmen).coerceAtLeast(if (won) 1 else 0),
            knights = (attackingArmy.knights - atkCas.knights).coerceAtLeast(0),
            catapults = (attackingArmy.catapults - atkCas.catapults).coerceAtLeast(0),
        )

        val shires = working.shires.toMutableMap()
        val houses = working.houses.toMutableMap()
        houses[attackerHouse] = attackerState.copy(ambushArmed = false)

        val fameGained: Int
        var retreatedTo: Int? = null
        var defenderEliminated = false

        if (won) {
            shires[fromShireId] = fromShire.copy(
                garrison = ArmyRoster(
                    footmen = (fromShire.garrison.footmen - attackingArmy.footmen).coerceAtLeast(1),
                    knights = 0,
                    catapults = 0,
                ),
            )
            shires[toShireId] = toShire.copy(
                owner = attackerHouse,
                hasKeep = if (keepBreached) false else toShire.hasKeep,
                garrison = survivingAttackers,
            )
            fameGained = if (defenderHouse != null) 2 else 1
            houses[attackerHouse] = houses.getValue(attackerHouse).let {
                val favorGain = if (defenderHouse != null && !defenderHouse.isPlayable) 1 else 0
                it.copy(
                    fame = it.fame + fameGained,
                    favor = (it.favor + favorGain).coerceAtMost(MAX_FAVOR),
                )
            }

            if (defenderHouse != null) {
                val remainingDefenderShires = shires.values.filter { it.owner == defenderHouse }
                if (remainingDefenderShires.isEmpty()) {
                    defenderEliminated = true
                    houses[defenderHouse] = houses.getValue(defenderHouse).copy(eliminated = true)
                } else {
                    retreatedTo = remainingDefenderShires.first().nodeId
                    val defState = houses.getValue(defenderHouse)
                    if (defState.homeShireId == toShireId) {
                        houses[defenderHouse] = defState.copy(homeShireId = retreatedTo, woundedTurns = 1)
                    }
                }
            }
        } else {
            shires[fromShireId] = fromShire.copy(
                garrison = ArmyRoster(
                    footmen = ((fromShire.garrison.footmen - attackingArmy.footmen) + survivingAttackers.footmen).coerceAtLeast(1),
                    knights = survivingAttackers.knights,
                    catapults = survivingAttackers.catapults,
                ),
            )
            shires[toShireId] = toShire.copy(
                garrison = ArmyRoster(
                    footmen = (toShire.garrison.footmen - defCas.footmen).coerceAtLeast(1),
                    knights = (toShire.garrison.knights - defCas.knights).coerceAtLeast(0),
                    catapults = (toShire.garrison.catapults - defCas.catapults).coerceAtLeast(0),
                ),
            )
            fameGained = 0
        }

        val outcome = BattleOutcome(
            attackerWon = won,
            capturedShireId = toShireId,
            attackerCasualties = atkCas,
            defenderCasualties = defCas,
            fameGained = fameGained,
            lordRetreatedToShireId = retreatedTo,
            defenderEliminated = defenderEliminated,
            summary = if (won) {
                "${attackerHouse.displayName} captures ${targetNode.name}! (+${fameGained} Fame)"
            } else {
                "${attackerHouse.displayName} is repulsed at ${targetNode.name}."
            },
        )

        var updated = working.copy(
            houses = houses,
            shires = shires,
            actionTakenThisTurn = true,
            turnLog = working.turnLog + outcome.summary,
        )
        updated = evaluateVictory(updated)
        return CampaignMutationResult(updated, true, outcome.summary, outcome)
    }

    fun applyJoustOutcome(
        state: CampaignState,
        challenger: HouseId,
        rival: HouseId,
        wager: JoustWager,
        challengerWon: Boolean,
        foulDisqualified: Boolean = false,
        wagerShireId: Int? = null,
    ): CampaignState {
        val houses = state.houses.toMutableMap()
        val shires = state.shires.toMutableMap()
        val cHouse = houses.getValue(challenger)
        val rHouse = houses.getValue(rival)
        val eventMult = if (state.activeEvent == HeraldEvent.KINGS_TOURNAMENT) 1.5f else 1.0f

        var logMsg: String
        if (foulDisqualified) {
            houses[challenger] = cHouse.copy(fame = (cHouse.fame - 1).coerceAtLeast(0))
            logMsg = "${challenger.lordName} is disqualified for a foul strike! (-1 Fame)"
        } else if (challengerWon) {
            val ironhornBonus = if (challenger == HouseId.IRONHORN) 1 else 0
            when (wager) {
                JoustWager.FAME -> {
                    val fameGain = (2 * eventMult).toInt() + ironhornBonus
                    val goldGain = (15 * eventMult).toInt()
                    houses[challenger] = cHouse.copy(
                        fame = cHouse.fame + fameGain,
                        gold = cHouse.gold + goldGain,
                    )
                    logMsg = "${challenger.lordName} triumphs in Grand Joust! (+${fameGain} Fame, +${goldGain}g)"
                }
                JoustWager.GOLD -> {
                    val goldGain = (25 * eventMult).toInt()
                    houses[challenger] = cHouse.copy(
                        fame = cHouse.fame + 1 + ironhornBonus,
                        gold = cHouse.gold + goldGain,
                    )
                    houses[rival] = rHouse.copy(gold = (rHouse.gold - 15).coerceAtLeast(0))
                    logMsg = "${challenger.lordName} claims ${goldGain}g purse over ${rival.lordName}!"
                }
                JoustWager.BORDER_SHIRE -> {
                    val claimedId = wagerShireId ?: shires.values.firstOrNull { it.owner == rival }?.nodeId
                    if (claimedId != null) {
                        shires[claimedId] = shires.getValue(claimedId).copy(owner = challenger)
                        val rem = shires.values.count { it.owner == rival }
                        if (rem == 0) houses[rival] = rHouse.copy(eliminated = true)
                    }
                    houses[challenger] = cHouse.copy(fame = cHouse.fame + 2 + ironhornBonus)
                    logMsg = "${challenger.lordName} wins a border shire from ${rival.lordName} by lance!"
                }
            }
        } else {
            houses[rival] = rHouse.copy(fame = rHouse.fame + 1, gold = rHouse.gold + 12)
            if (wager == JoustWager.BORDER_SHIRE) {
                val lostId = shires.values.firstOrNull { it.owner == challenger && it.nodeId != cHouse.homeShireId }?.nodeId
                if (lostId != null) {
                    shires[lostId] = shires.getValue(lostId).copy(owner = rival)
                }
            }
            logMsg = "${rival.lordName} unhorses ${challenger.lordName} at the tilt!"
        }

        val updated = state.copy(
            houses = houses,
            shires = shires,
            actionTakenThisTurn = true,
            turnLog = state.turnLog + logMsg,
        )
        return evaluateVictory(updated)
    }

    fun applyRaidOutcome(
        state: CampaignState,
        raider: HouseId,
        target: HouseId,
        goldLooted: Int,
        nobleRescued: Boolean,
        caughtByAlarm: Boolean,
    ): CampaignState {
        val houses = state.houses.toMutableMap()
        val rHouse = houses.getValue(raider)
        val tHouse = houses.getValue(target)

        val actualGold = if (caughtByAlarm) 0 else goldLooted.coerceAtMost(tHouse.gold + 12)
        val stolenFromTarget = actualGold.coerceAtMost(tHouse.gold)
        val fameGain = if (nobleRescued && !caughtByAlarm) 2 else if (!caughtByAlarm && actualGold > 0) 1 else 0
        val favorGain = if (nobleRescued && !caughtByAlarm) 1 else 0

        houses[raider] = rHouse.copy(
            gold = rHouse.gold + actualGold,
            fame = rHouse.fame + fameGain,
            favor = (rHouse.favor + favorGain).coerceAtMost(MAX_FAVOR),
            vaultGuideArmed = false,
            woundedTurns = if (caughtByAlarm) 1 else rHouse.woundedTurns,
        )
        houses[target] = tHouse.copy(gold = (tHouse.gold - stolenFromTarget).coerceAtLeast(0))

        val msg = if (caughtByAlarm) {
            "${raider.lordName} is wounded escaping ${target.displayName}'s alarm!"
        } else {
            "${raider.lordName} loots ${actualGold}g from ${target.displayName}" +
                (if (nobleRescued) " and frees a captive noble (+1 Favor)!" else "!")
        }

        return evaluateVictory(
            state.copy(
                houses = houses,
                actionTakenThisTurn = true,
                turnLog = state.turnLog + msg,
            ),
        )
    }

    fun attackMinigameFor(state: CampaignState, fromShireId: Int, toShireId: Int): MinigameKind {
        val topo = RealmMapCatalog.topology(state.scale)
        val from = state.shires[fromShireId] ?: return MinigameKind.BATTLE
        val to = state.shires[toShireId] ?: return MinigameKind.BATTLE
        val targetNode = topo.node(toShireId)
        val edgeKind = topo.edgeKind(fromShireId, toShireId)
        return when {
            to.hasKeep && to.owner != null && from.garrison.catapults > 0 -> MinigameKind.SIEGE
            to.hasKeep && to.owner != null -> MinigameKind.BALLISTA
            edgeKind == EdgeKind.BRIDGE || targetNode.terrain == ShireTerrain.HIGHLAND || targetNode.terrain == ShireTerrain.COAST -> MinigameKind.BALLISTA
            else -> MinigameKind.BATTLE
        }
    }

    fun applyArcheryOutcome(
        state: CampaignState,
        archer: HouseId,
        goldEarned: Int,
        fameEarned: Int,
        score: Int,
        wonContest: Boolean,
    ): CampaignState {
        val houses = state.houses.toMutableMap()
        val house = houses.getValue(archer)
        houses[archer] = house.copy(
            gold = house.gold + goldEarned.coerceAtLeast(0),
            fame = house.fame + fameEarned.coerceAtLeast(0),
        )
        val msg = if (wonContest) {
            "${archer.lordName} wins the Royal Archery Contest ($score pts: +${goldEarned}g, +${fameEarned} Fame)!"
        } else {
            "${archer.lordName} competes in Royal Archery ($score pts: +${goldEarned}g)."
        }
        return evaluateVictory(
            state.copy(
                houses = houses,
                actionTakenThisTurn = true,
                turnLog = state.turnLog + msg,
            ),
        )
    }

    fun applyBallistaAttackOutcome(
        state: CampaignState,
        attackerHouse: HouseId,
        fromShireId: Int,
        toShireId: Int,
        victory: Boolean,
        gateHpRemaining: Int,
        rng: SplitMix64,
    ): CampaignMutationResult {
        if (!victory) {
            // Repulsed at the bridgehead: minor attacker losses, shire stays with defender
            val fromShire = state.shires.getValue(fromShireId)
            val lostFoot = (fromShire.garrison.footmen * 0.25f).toInt().coerceAtMost((fromShire.garrison.footmen - 1).coerceAtLeast(0))
            val shires = state.shires.toMutableMap()
            shires[fromShireId] = fromShire.copy(
                garrison = fromShire.garrison.copy(footmen = (fromShire.garrison.footmen - lostFoot).coerceAtLeast(1)),
            )
            val topo = RealmMapCatalog.topology(state.scale)
            val msg = "${attackerHouse.displayName}'s ballista assault on ${topo.node(toShireId).name} was repulsed."
            val updated = state.copy(
                shires = shires,
                actionTakenThisTurn = true,
                turnLog = state.turnLog + msg,
            )
            return CampaignMutationResult(updated, true, msg)
        }
        val bonusGold = (gateHpRemaining / 10).coerceIn(2, 10)
        val res = marchAndResolve(
            state = state,
            attackerHouse = attackerHouse,
            fromShireId = fromShireId,
            toShireId = toShireId,
            rng = rng,
            keepBreached = true,
            defenderMoraleSurrendered = true,
        )
        val houses = res.state.houses.toMutableMap()
        val h = houses.getValue(attackerHouse)
        houses[attackerHouse] = h.copy(gold = h.gold + bonusGold)
        val updated = evaluateVictory(res.state.copy(houses = houses))
        return res.copy(state = updated, message = "${res.message} (+${bonusGold}g spoils)")
    }

    fun applyFieldBattleOutcome(
        state: CampaignState,
        attackerHouse: HouseId,
        fromShireId: Int,
        toShireId: Int,
        outcome: FieldBattleOutcome,
        survivingRatio: Float,
        rng: SplitMix64,
    ): CampaignMutationResult {
        val topo = RealmMapCatalog.topology(state.scale)
        if (outcome == FieldBattleOutcome.VICTORY) {
            val res = marchAndResolve(
                state = state,
                attackerHouse = attackerHouse,
                fromShireId = fromShireId,
                toShireId = toShireId,
                rng = rng,
                keepBreached = false,
                defenderMoraleSurrendered = true,
            )
            // Scale surviving attackers cleanly by battle performance
            val fromOrig = state.shires.getValue(fromShireId)
            val shires = res.state.shires.toMutableMap()
            val captured = shires.getValue(toShireId)
            val keptFoot = ((fromOrig.garrison.footmen - 1).coerceAtLeast(1) * survivingRatio).toInt().coerceAtLeast(1)
            val keptKnights = (fromOrig.garrison.knights * survivingRatio).toInt().coerceAtLeast(0)
            shires[toShireId] = captured.copy(
                garrison = ArmyRoster(keptFoot, keptKnights, fromOrig.garrison.catapults),
            )
            val updated = evaluateVictory(res.state.copy(shires = shires))
            return res.copy(state = updated)
        }
        val fromShire = state.shires.getValue(fromShireId)
        val keepFactor = if (outcome == FieldBattleOutcome.RETREATED) survivingRatio.coerceIn(0.45f, 0.90f) else 0.35f
        val shires = state.shires.toMutableMap()
        shires[fromShireId] = fromShire.copy(
            garrison = ArmyRoster(
                footmen = (fromShire.garrison.footmen * keepFactor).toInt().coerceAtLeast(1),
                knights = (fromShire.garrison.knights * keepFactor).toInt().coerceAtLeast(0),
                catapults = fromShire.garrison.catapults,
            ),
        )
        val msg = if (outcome == FieldBattleOutcome.RETREATED) {
            "${attackerHouse.displayName} withdrew from ${topo.node(toShireId).name} in good order."
        } else {
            "${attackerHouse.displayName} was defeated on the field at ${topo.node(toShireId).name}."
        }
        val updated = state.copy(
            shires = shires,
            actionTakenThisTurn = true,
            turnLog = state.turnLog + msg,
        )
        return CampaignMutationResult(updated, true, msg)
    }

    fun evaluateVictory(state: CampaignState): CampaignState {
        if (state.victory != null) return state
        val totalShires = state.shires.size
        val livingHouses = state.houses.values.filter { !it.eliminated && state.shires.values.any { s -> s.owner == it.id } }

        if (livingHouses.size == 1) {
            val winner = livingHouses.first()
            return state.copy(
                victory = VictoryState(
                    winner = winner.id,
                    reason = VictoryReason.CONQUEST,
                    score = computeCampaignScore(state, winner),
                ),
            )
        }

        if (state.houses.values.any { it.isHuman } &&
            livingHouses.isNotEmpty() &&
            livingHouses.none { it.isHuman }
        ) {
            val winner = livingHouses.maxWith(
                compareBy<HouseState>(
                    { h -> state.shires.values.count { it.owner == h.id } },
                    { it.fame },
                    { it.gold },
                ),
            )
            return state.copy(
                victory = VictoryState(
                    winner = winner.id,
                    reason = VictoryReason.ALL_HUMANS_FALLEN,
                    score = computeCampaignScore(state, winner),
                ),
            )
        }

        for (house in livingHouses) {
            val held = state.shires.values.count { it.owner == house.id }
            val ratio = held.toFloat() / totalShires.toFloat()
            if (ratio >= ROYAL_MANDATE_SHIRE_RATIO && house.fame >= ROYAL_MANDATE_FAME) {
                return state.copy(
                    victory = VictoryState(
                        winner = house.id,
                        reason = VictoryReason.ROYAL_MANDATE,
                        score = computeCampaignScore(state, house),
                    ),
                )
            }
        }
        return state
    }

    fun computeCampaignScore(state: CampaignState, house: HouseState): Int {
        val shiresHeld = state.shires.values.count { it.owner == house.id }
        val speedBonus = (30 - state.turnNumber).coerceAtLeast(0) * 15
        return shiresHeld * 100 + house.fame * 40 + house.gold * 2 + speedBonus
    }

    fun endTurn(state: CampaignState, rng: SplitMix64): CampaignState {
        if (state.victory != null) return state

        var working = DiplomacySystem.tickTrucesForHouse(state, state.activeHouseId)

        // Advance to next non-eliminated house
        val order = working.turnOrder
        var nextIdx = (working.activeTurnIndex + 1) % order.size
        var wrappedSeason = nextIdx <= working.activeTurnIndex
        var guard = 0
        while (working.houses.getValue(order[nextIdx]).eliminated && guard < order.size) {
            val prev = nextIdx
            nextIdx = (nextIdx + 1) % order.size
            if (nextIdx <= prev) wrappedSeason = true
            guard++
        }

        var turnNumber = working.turnNumber
        var season = working.season
        var activeEvent = working.activeEvent

        if (wrappedSeason) {
            turnNumber += 1
            season = Season.entries[(season.ordinal + 1) % Season.entries.size]
            activeEvent = rollHeraldEvent(rng)
            working = working.copy(
                turnNumber = turnNumber,
                season = season,
                activeEvent = activeEvent,
            )
        }

        // Collect income for the upcoming active house & recover wounded state
        val upcomingId = order[nextIdx]
        val houses = working.houses.toMutableMap()
        val upcoming = houses.getValue(upcomingId)
        val income = computeHouseTurnIncome(working, upcomingId)
        houses[upcomingId] = upcoming.copy(
            gold = upcoming.gold + income,
            woundedTurns = (upcoming.woundedTurns - 1).coerceAtLeast(0),
            favor = if (working.activeEvent == HeraldEvent.BRIARWOOD_SIGNAL && upcoming.isHuman) {
                (upcoming.favor + 1).coerceAtMost(MAX_FAVOR)
            } else {
                upcoming.favor
            },
        )

        val humanCount = houses.values.count { it.isHuman && !it.eliminated }
        val showCurtain = humanCount > 1 && upcoming.isHuman && upcomingId != working.activeHouseId

        val logLine = if (wrappedSeason) {
            "Turn $turnNumber (${season.displayName}): ${activeEvent?.title ?: "Calm Season"} - ${upcomingId.displayName} collects +${income}g."
        } else {
            "${upcomingId.displayName} collects +${income}g."
        }

        return evaluateVictory(
            working.copy(
                turnNumber = turnNumber,
                season = season,
                activeEvent = activeEvent,
                activeTurnIndex = nextIdx,
                houses = houses,
                actionTakenThisTurn = false,
                pendingPrivacyCurtain = showCurtain,
                turnLog = (working.turnLog + logLine).takeLast(16),
            ),
        )
    }

    private fun rollHeraldEvent(rng: SplitMix64): HeraldEvent? {
        if (rng.nextFloat() < 0.30f) return null
        val events = HeraldEvent.entries
        return events[rng.nextInt(events.size)]
    }
}

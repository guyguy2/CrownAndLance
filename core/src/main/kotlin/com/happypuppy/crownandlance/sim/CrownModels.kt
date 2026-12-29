package com.happypuppy.crownandlance.sim

/**
 * Deterministic 64-bit SplitMix64 PRNG so simulation and tests are 100% reproducible
 * without touching java.util.Random or platform APIs.
 */
class SplitMix64(initialSeed: Long = 0x5EED_C0DE_1149L) {
    var state: Long = initialSeed
        private set

    fun nextLong(): Long {
        state += 0x9E3779B97F4A7C15UL.toLong()
        var z = state
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }

    fun nextIntRange(minInclusive: Int, maxInclusive: Int): Int {
        if (maxInclusive <= minInclusive) return minInclusive
        return minInclusive + nextInt(maxInclusive - minInclusive + 1)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216f
    }

    fun nextFloatRange(min: Float, max: Float): Float =
        min + (max - min) * nextFloat()
}

enum class HouseId(
    val displayName: String,
    val lordName: String,
    val crestName: String,
    val colorHex: String,
    val leadership: Int,
    val jousting: Int,
    val swordplay: Int,
    val traitSummary: String,
    val isPlayable: Boolean,
) {
    ASHFORD(
        displayName = "House Ashford",
        lordName = "Sir Rowan of Ashford",
        crestName = "Azure Stag",
        colorHex = "38BDF8",
        leadership = 7,
        jousting = 7,
        swordplay = 7,
        traitSummary = "+10% tax yield from connected Heartland shires",
        isPlayable = true,
    ),
    HIGHKEEP(
        displayName = "House Highkeep",
        lordName = "Lady Astrid of Highkeep",
        crestName = "Golden Falcon",
        colorHex = "F59E0B",
        leadership = 9,
        jousting = 6,
        swordplay = 5,
        traitSummary = "+15% garrison defense and +2 max levy cap",
        isPlayable = true,
    ),
    THORN(
        displayName = "House Thorn",
        lordName = "Alden Thornblade",
        crestName = "Emerald Boar",
        colorHex = "34D399",
        leadership = 5,
        jousting = 7,
        swordplay = 9,
        traitSummary = "+25% raid parry window and +25% chest loot",
        isPlayable = true,
    ),
    IRONHORN(
        displayName = "House Ironhorn",
        lordName = "Torin the Ironhorn",
        crestName = "Crimson Ram",
        colorHex = "FB7185",
        leadership = 6,
        jousting = 9,
        swordplay = 6,
        traitSummary = "35% less lance sway and +1 bonus Fame on joust win",
        isPlayable = true,
    ),
    DREADSTONE(
        displayName = "House Dreadstone",
        lordName = "Baron Malrik",
        crestName = "Iron Wolf",
        colorHex = "94A3B8",
        leadership = 8,
        jousting = 6,
        swordplay = 7,
        traitSummary = "Siege-focused conqueror who builds Catapults early",
        isPlayable = false,
    ),
    BLACKFEN(
        displayName = "House Blackfen",
        lordName = "Countess Vespera",
        crestName = "Silver Raven",
        colorHex = "818CF8",
        leadership = 6,
        jousting = 5,
        swordplay = 9,
        traitSummary = "Opportunistic raider targeting rich treasuries",
        isPlayable = false,
    ),
    DEVANE(
        displayName = "House de Vane",
        lordName = "Lord Gareth de Vane",
        crestName = "Bronze Lion",
        colorHex = "FB923C",
        leadership = 6,
        jousting = 9,
        swordplay = 6,
        traitSummary = "Glory-seeking rival champion of the Grand Joust",
        isPlayable = false,
    ),
    FROSTFORD(
        displayName = "House Frostford",
        lordName = "Margrave Cassian",
        crestName = "Frost Bear",
        colorHex = "67E8F9",
        leadership = 8,
        jousting = 7,
        swordplay = 6,
        traitSummary = "Defensive strategist fortifying mountain passes",
        isPlayable = false,
    );

    companion object {
        val PLAYABLE: List<HouseId> = entries.filter { it.isPlayable }
        val AI_BARONS: List<HouseId> = entries.filter { !it.isPlayable }
    }
}

enum class ShireTerrain(val label: String) {
    HEARTLAND("Heartland"),
    HIGHLAND("Highland"),
    COAST("Coast"),
    FOREST("Briarwood"),
    MARSH("Fen Marsh"),
}

enum class EdgeKind {
    LAND,
    BRIDGE,
    WINTER_ICE,
}

enum class Season(val displayName: String, val effectSummary: String) {
    SPRING("Spring", "+15% levy discount; mud reduces catapult wall damage 10%"),
    SUMMER("Summer", "+1g Plains/Coast tax; calm zero-wind Joust & Siege"),
    AUTUMN("Autumn", "+25% Raid chest gold; moderate crosswinds curve Siege arcs"),
    WINTER("Winter", "Frozen rivers open ice crossings; unbreached Keep assault -15% morale"),
}

enum class CampaignScale(val label: String, val shireCount: Int) {
    QUICK_CROWN("Quick Crown (10 Shires)", 10),
    GRAND_REALM("Grand Realm (18 Shires)", 18),
}

enum class Difficulty(val label: String, val aiGoldBonus: Int, val aiAggressionScale: Float) {
    SQUIRE("Squire", 0, 0.85f),
    KNIGHT("Knight", 2, 1.00f),
    SOVEREIGN("Sovereign", 5, 1.18f),
}

enum class MinigameKind(val title: String, val subtitle: String) {
    JOUST("Grand Joust", "Lance Tilt"),
    BALLISTA("Ballista Defense", "Rampart Bolt Barrage"),
    SIEGE("Fortress Siege", "Catapult Assault"),
    RAID("Castle Raid", "Sword Duel & Loot"),
    BATTLE("Field Battle", "Army Clash & Rally"),
    ARCHERY("Royal Archery", "Longbow Contest"),
}

enum class GamePhase {
    INTRO,
    TITLE,
    CAMPAIGN_SETUP,
    PASS_CURTAIN,
    REALM_MAP,
    VIGNETTE_JOUST,
    VIGNETTE_RAID,
    VIGNETTE_SIEGE,
    VIGNETTE_BALLISTA,
    VIGNETTE_BATTLE,
    VIGNETTE_ARCHERY,
    PAUSED,
    TURN_SUMMARY,
    CORONATION,
}

enum class HeraldEvent(val title: String, val description: String) {
    ROYAL_HARVEST_TAX("Royal Harvest Tax", "+6g treasury grant for every House holding 2+ shires."),
    PLAGUE_SCARE("Plague Scare", "Trade slows: shire taxes reduced by 1g this season (min 1g)."),
    TRAVELING_ARMORY_SMITH("Traveling Armory Smith", "Recruiting Heavy Knights costs 4g instead of 5g this turn."),
    BRIARWOOD_SIGNAL("Briarwood Signal", "Kestrel's freebowmen reward +1 Briarwood Favor to noble Houses."),
    KINGS_TOURNAMENT("King's Tournament", "Grand Joust Fame and Gold purses increased by +50% this turn."),
}

enum class BriarwoodPower(val label: String, val description: String) {
    AMBUSH("Briarwood Ambush", "-25% enemy field strength before your next battle."),
    VAULT_GUIDE("Vault Guide", "+15s alarm buffer on your next Castle Raid."),
    FOREST_LEVIES("Forest Levies", "+6 emergency Footmen in your home shire."),
}

object UnitCosts {
    const val FOOTMAN = 1
    const val KNIGHT = 5
    const val CATAPULT = 12
    const val SCOUT = 6
    const val KEEP = 18
    const val MAX_SCOUTS = 2
}

data class ArmyRoster(
    val footmen: Int = 0,
    val knights: Int = 0,
    val catapults: Int = 0,
) {
    val totalUnits: Int get() = footmen + knights + catapults

    fun fieldStrength(terrain: ShireTerrain, leadership: Int, ambushActive: Boolean = false): Float {
        val knightMult = if (terrain == ShireTerrain.MARSH || terrain == ShireTerrain.FOREST) 2.2f else 3.5f
        val raw = footmen * 1.0f + knights * knightMult + catapults * 1.0f
        val leadershipBonus = 1f + leadership * 0.03f
        val ambushScale = if (ambushActive) 0.75f else 1f
        return raw * leadershipBonus * ambushScale
    }

    fun upkeepGold(): Int = (footmen / 8) + (knights / 2)
}

data class Vec2Point(val x: Float, val y: Float)

data class ShireNode(
    val id: Int,
    val name: String,
    val terrain: ShireTerrain,
    val baseTax: Int,
    val centerX: Float,
    val centerY: Float,
    val polygon: List<Vec2Point>,
)

data class ShireEdge(
    val a: Int,
    val b: Int,
    val kind: EdgeKind,
)

data class ShireState(
    val nodeId: Int,
    val owner: HouseId?,
    val hasKeep: Boolean,
    val garrison: ArmyRoster,
)

data class HouseState(
    val id: HouseId,
    val isHuman: Boolean,
    val playerIndex: Int,
    val gold: Int,
    val fame: Int,
    val favor: Int,
    val scouts: Int,
    val ambushArmed: Boolean = false,
    val vaultGuideArmed: Boolean = false,
    val woundedTurns: Int = 0,
    val eliminated: Boolean = false,
    val homeShireId: Int,
)

data class DiplomacyRelation(
    val relation: Int = 0,
    val truceTurnsRemaining: Int = 0,
    val betrayalCount: Int = 0,
)

enum class BattleOddsLabel(val label: String) {
    FAVORED("Favored"),
    EVEN("Even"),
    RISKY("Risky"),
    SIEGE_REQUIRED("Siege Required"),
}

data class BattlePreview(
    val fromShireId: Int,
    val toShireId: Int,
    val attackScore: Float,
    val defenseScore: Float,
    val keepBonusApplied: Boolean,
    val winterMoralePenalty: Boolean,
    val ambushApplied: Boolean,
    val requiresSiegeFirst: Boolean,
    val oddsLabel: BattleOddsLabel,
)

data class BattleOutcome(
    val attackerWon: Boolean,
    val capturedShireId: Int,
    val attackerCasualties: ArmyRoster,
    val defenderCasualties: ArmyRoster,
    val fameGained: Int,
    val lordRetreatedToShireId: Int?,
    val defenderEliminated: Boolean,
    val summary: String,
)

data class VictoryState(
    val winner: HouseId,
    val reason: VictoryReason,
    val score: Int,
)

enum class VictoryReason(val label: String) {
    CONQUEST("Total Conquest of Eldermere"),
    ROYAL_MANDATE("Royal Mandate Coronation"),
    ALL_HUMANS_FALLEN("Rival Baron Claims the Throne"),
}

enum class JoustWager(val label: String) {
    FAME("Honor & Fame (+2 Fame, +15g)"),
    GOLD("Purse Wager (+25g)"),
    BORDER_SHIRE("Border Shire Wager"),
}

data class GameSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val confirmActions: Boolean = true,
    val autoFastForwardAi: Boolean = false,
    val joustQuickStrike: Boolean = false,
    val raidTapAssist: Boolean = false,
    val highContrastBorders: Boolean = true,
)

data class HallOfFameEntry(
    val houseId: HouseId,
    val scale: CampaignScale,
    val difficulty: Difficulty,
    val turns: Int,
    val fame: Int,
    val score: Int,
    val reason: VictoryReason,
)

data class CampaignSetupConfig(
    val scale: CampaignScale = CampaignScale.QUICK_CROWN,
    val difficulty: Difficulty = Difficulty.KNIGHT,
    val humanHouses: List<HouseId> = listOf(HouseId.ASHFORD),
    val seed: Long = 1149L,
)

data class CampaignState(
    val scale: CampaignScale,
    val difficulty: Difficulty,
    val seed: Long,
    val turnNumber: Int,
    val season: Season,
    val activeEvent: HeraldEvent?,
    val turnOrder: List<HouseId>,
    val activeTurnIndex: Int,
    val houses: Map<HouseId, HouseState>,
    val shires: Map<Int, ShireState>,
    val diplomacy: Map<String, DiplomacyRelation>,
    val actionTakenThisTurn: Boolean,
    val turnLog: List<String>,
    val victory: VictoryState? = null,
    val pendingPrivacyCurtain: Boolean = false,
) {
    val activeHouseId: HouseId get() = turnOrder[activeTurnIndex]
    val activeHouse: HouseState get() = houses.getValue(activeHouseId)
}

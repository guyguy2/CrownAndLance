package com.happypuppy.crownandlance.sim

import kotlin.math.pow

/**
 * Corruption-safe pure-Kotlin serialization for Crown & Lance campaign snapshots,
 * settings, Hall of Fame entries, and WCAG contrast verification helpers.
 */
object CrownSaveCodec {
    private const val MAGIC = "CLSAVE_V2"
    private const val MAGIC_V1 = "CLSAVE_V1"

    fun encodeSettings(s: GameSettings): String = listOf(
        s.soundEnabled,
        s.musicEnabled,
        s.hapticsEnabled,
        s.reducedMotion,
        s.confirmActions,
        s.autoFastForwardAi,
        s.joustQuickStrike,
        s.raidTapAssist,
        s.highContrastBorders,
    ).joinToString(",") { if (it) "1" else "0" }

    fun decodeSettings(raw: String?): GameSettings {
        if (raw.isNullOrBlank()) return GameSettings()
        val parts = raw.split(",")
        if (parts.size < 9) return GameSettings()
        fun bit(i: Int, default: Boolean): Boolean = when (parts.getOrNull(i)) {
            "1" -> true
            "0" -> false
            else -> default
        }
        return GameSettings(
            soundEnabled = bit(0, true),
            musicEnabled = bit(1, true),
            hapticsEnabled = bit(2, true),
            reducedMotion = bit(3, false),
            confirmActions = bit(4, true),
            autoFastForwardAi = bit(5, false),
            joustQuickStrike = bit(6, false),
            raidTapAssist = bit(7, false),
            highContrastBorders = bit(8, true),
        )
    }

    fun encodeHallOfFame(entries: List<HallOfFameEntry>): String =
        entries.take(10).joinToString(";") { e ->
            listOf(
                e.houseId.name,
                e.scale.name,
                e.difficulty.name,
                e.turns,
                e.fame,
                e.score,
                e.reason.name,
            ).joinToString("|")
        }

    fun decodeHallOfFame(raw: String?): List<HallOfFameEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = ArrayList<HallOfFameEntry>()
        for (row in raw.split(";")) {
            if (row.isBlank()) continue
            val p = row.split("|")
            if (p.size != 7) continue
            try {
                result.add(
                    HallOfFameEntry(
                        houseId = HouseId.valueOf(p[0]),
                        scale = CampaignScale.valueOf(p[1]),
                        difficulty = Difficulty.valueOf(p[2]),
                        turns = p[3].toInt(),
                        fame = p[4].toInt(),
                        score = p[5].toInt(),
                        reason = VictoryReason.valueOf(p[6]),
                    ),
                )
            } catch (_: Exception) {
                // Skip malformed entry cleanly
            }
        }
        return result.sortedByDescending { it.score }
    }

    fun encodeCampaign(state: CampaignState): String {
        val sb = StringBuilder(2048)
        sb.append(MAGIC).append('\n')
        sb.append(
            listOf(
                state.scale.name,
                state.difficulty.name,
                state.seed,
                state.turnNumber,
                state.season.name,
                state.activeEvent?.name ?: "NONE",
                state.activeTurnIndex,
                if (state.actionTakenThisTurn) "1" else "0",
                if (state.pendingPrivacyCurtain) "1" else "0",
            ).joinToString("|"),
        ).append('\n')

        sb.append(state.turnOrder.joinToString(",") { it.name }).append('\n')

        sb.append(
            state.turnOrder.joinToString(";") { hId ->
                val h = state.houses.getValue(hId)
                listOf(
                    h.id.name,
                    if (h.isHuman) "1" else "0",
                    h.playerIndex,
                    h.gold,
                    h.fame,
                    h.favor,
                    h.scouts,
                    if (h.ambushArmed) "1" else "0",
                    if (h.vaultGuideArmed) "1" else "0",
                    h.woundedTurns,
                    if (h.eliminated) "1" else "0",
                    h.homeShireId,
                ).joinToString(",")
            },
        ).append('\n')

        sb.append(
            state.shires.keys.sorted().joinToString(";") { id ->
                val s = state.shires.getValue(id)
                listOf(
                    s.nodeId,
                    s.owner?.name ?: "NONE",
                    if (s.hasKeep) "1" else "0",
                    s.garrison.footmen,
                    s.garrison.knights,
                    s.garrison.catapults,
                ).joinToString(",")
            },
        ).append('\n')

        sb.append(
            state.diplomacy.entries.joinToString(";") { (k, v) ->
                "$k,${v.relation},${v.truceTurnsRemaining},${v.betrayalCount}"
            },
        ).append('\n')

        val v = state.victory
        sb.append(if (v != null) "${v.winner.name},${v.reason.name},${v.score}" else "NONE")
        return sb.toString()
    }

    fun decodeCampaign(raw: String?): CampaignState? {
        if (raw.isNullOrBlank()) return null
        return try {
            val lines = raw.lines()
            if (lines.size < 7 || (lines[0] != MAGIC && lines[0] != MAGIC_V1)) return null

            val hdr = lines[1].split("|")
            if (hdr.size < 9) return null
            val scale = CampaignScale.valueOf(hdr[0])
            val difficulty = Difficulty.valueOf(hdr[1])
            val seed = hdr[2].toLong()
            val turnNumber = hdr[3].toInt().coerceAtLeast(1)
            val season = Season.valueOf(hdr[4])
            val activeEvent = if (hdr[5] == "NONE") null else HeraldEvent.valueOf(hdr[5])
            val activeTurnIndex = hdr[6].toInt()
            val actionTaken = hdr[7] == "1"
            val curtain = hdr[8] == "1"

            val turnOrder = lines[2].split(",").filter { it.isNotBlank() }.map { HouseId.valueOf(it) }
            if (turnOrder.isEmpty() || activeTurnIndex !in turnOrder.indices) return null

            val houses = LinkedHashMap<HouseId, HouseState>()
            for (item in lines[3].split(";")) {
                if (item.isBlank()) continue
                val p = item.split(",")
                if (p.size < 12) return null
                val id = HouseId.valueOf(p[0])
                houses[id] = HouseState(
                    id = id,
                    isHuman = p[1] == "1",
                    playerIndex = p[2].toInt(),
                    gold = p[3].toInt().coerceAtLeast(0),
                    fame = p[4].toInt().coerceAtLeast(0),
                    favor = p[5].toInt().coerceIn(0, CampaignEngine.MAX_FAVOR),
                    scouts = p[6].toInt().coerceIn(0, UnitCosts.MAX_SCOUTS),
                    ambushArmed = p[7] == "1",
                    vaultGuideArmed = p[8] == "1",
                    woundedTurns = p[9].toInt().coerceAtLeast(0),
                    eliminated = p[10] == "1",
                    homeShireId = p[11].toInt(),
                )
            }
            if (houses.size != turnOrder.size) return null

            val topo = RealmMapCatalog.topology(scale)
            val shires = LinkedHashMap<Int, ShireState>()
            for (item in lines[4].split(";")) {
                if (item.isBlank()) continue
                val p = item.split(",")
                if (p.size < 6) return null
                val id = p[0].toInt()
                shires[id] = ShireState(
                    nodeId = id,
                    owner = if (p[1] == "NONE") null else HouseId.valueOf(p[1]),
                    hasKeep = p[2] == "1",
                    garrison = ArmyRoster(
                        footmen = p[3].toInt().coerceAtLeast(0),
                        knights = p[4].toInt().coerceAtLeast(0),
                        catapults = p[5].toInt().coerceAtLeast(0),
                    ),
                )
            }
            if (shires.size != topo.nodes.size) return null

            val diplomacy = LinkedHashMap<String, DiplomacyRelation>()
            if (lines[5].isNotBlank()) {
                for (item in lines[5].split(";")) {
                    if (item.isBlank()) continue
                    val p = item.split(",")
                    if (p.size < 4) continue
                    diplomacy[p[0]] = DiplomacyRelation(
                        relation = p[1].toInt().coerceIn(-100, 100),
                        truceTurnsRemaining = p[2].toInt().coerceIn(0, DiplomacySystem.TRUCE_DURATION_TURNS),
                        betrayalCount = p[3].toInt().coerceAtLeast(0),
                    )
                }
            }

            val victory = if (lines[6] == "NONE" || lines[6].isBlank()) {
                null
            } else {
                val vp = lines[6].split(",")
                if (vp.size < 3) null else VictoryState(
                    winner = HouseId.valueOf(vp[0]),
                    reason = VictoryReason.valueOf(vp[1]),
                    score = vp[2].toInt(),
                )
            }

            CampaignState(
                scale = scale,
                difficulty = difficulty,
                seed = seed,
                turnNumber = turnNumber,
                season = season,
                activeEvent = activeEvent,
                turnOrder = turnOrder,
                activeTurnIndex = activeTurnIndex,
                houses = houses,
                shires = shires,
                diplomacy = diplomacy,
                actionTakenThisTurn = actionTaken,
                turnLog = listOf("Campaign resumed on Turn $turnNumber (${season.displayName})."),
                victory = victory,
                pendingPrivacyCurtain = curtain,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun relativeLuminance(hex: String): Double {
        val clean = hex.removePrefix("#")
        val r = clean.substring(0, 2).toInt(16) / 255.0
        val g = clean.substring(2, 4).toInt(16) / 255.0
        val b = clean.substring(4, 6).toInt(16) / 255.0
        fun lin(c: Double): Double = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    fun contrastRatio(hexA: String, hexB: String): Double {
        val l1 = relativeLuminance(hexA)
        val l2 = relativeLuminance(hexB)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }
}

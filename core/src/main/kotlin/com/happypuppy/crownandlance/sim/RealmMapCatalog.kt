package com.happypuppy.crownandlance.sim

data class RealmTopology(
    val scale: CampaignScale,
    val nodes: List<ShireNode>,
    val edges: List<ShireEdge>,
) {
    private val nodeMap: Map<Int, ShireNode> = nodes.associateBy { it.id }

    fun node(id: Int): ShireNode = nodeMap.getValue(id)

    fun neighborsOf(shireId: Int, season: Season): List<Int> {
        val result = ArrayList<Int>(6)
        for (e in edges) {
            if (e.kind == EdgeKind.WINTER_ICE && season != Season.WINTER) continue
            if (e.a == shireId) result.add(e.b)
            else if (e.b == shireId) result.add(e.a)
        }
        return result
    }

    fun areAdjacent(a: Int, b: Int, season: Season): Boolean {
        for (e in edges) {
            if (e.kind == EdgeKind.WINTER_ICE && season != Season.WINTER) continue
            if ((e.a == a && e.b == b) || (e.a == b && e.b == a)) return true
        }
        return false
    }

    fun edgeKind(a: Int, b: Int): EdgeKind? {
        for (e in edges) {
            if ((e.a == a && e.b == b) || (e.a == b && e.b == a)) return e.kind
        }
        return null
    }
}

/**
 * Hand-crafted strategic island graphs for Quick Crown (10 shires) and Grand Realm (18 shires).
 * Coordinates live in normalized [0..1] map space, evenly spaced across the full landscape
 * island viewport so crests, garrison badges, and names never overlap.
 */
object RealmMapCatalog {

    private fun hexPoly(cx: Float, cy: Float, rx: Float, ry: Float, wobble: Float = 0.010f): List<Vec2Point> =
        listOf(
            Vec2Point(cx - rx * 0.55f, cy + ry * 0.92f + wobble),
            Vec2Point(cx + rx * 0.50f, cy + ry * 0.96f),
            Vec2Point(cx + rx * 0.98f, cy + ry * 0.15f - wobble),
            Vec2Point(cx + rx * 0.62f, cy - ry * 0.88f),
            Vec2Point(cx - rx * 0.45f, cy - ry * 0.94f - wobble),
            Vec2Point(cx - rx * 0.96f, cy - ry * 0.10f + wobble),
        )

    val QUICK_CROWN: RealmTopology = RealmTopology(
        scale = CampaignScale.QUICK_CROWN,
        nodes = listOf(
            ShireNode(0, "Ashford Vale", ShireTerrain.HEARTLAND, 7, 0.30f, 0.52f, hexPoly(0.30f, 0.52f, 0.095f, 0.115f)),
            ShireNode(1, "Alderford", ShireTerrain.HEARTLAND, 6, 0.51f, 0.54f, hexPoly(0.51f, 0.54f, 0.095f, 0.115f)),
            ShireNode(2, "Highkeep Tor", ShireTerrain.HIGHLAND, 6, 0.18f, 0.78f, hexPoly(0.18f, 0.78f, 0.095f, 0.110f)),
            ShireNode(3, "Briarwood", ShireTerrain.FOREST, 5, 0.44f, 0.80f, hexPoly(0.44f, 0.80f, 0.095f, 0.110f)),
            ShireNode(4, "Ironhorn Crag", ShireTerrain.HIGHLAND, 6, 0.14f, 0.28f, hexPoly(0.14f, 0.28f, 0.095f, 0.115f)),
            ShireNode(5, "Dunmarsh", ShireTerrain.MARSH, 5, 0.41f, 0.21f, hexPoly(0.41f, 0.21f, 0.095f, 0.110f)),
            ShireNode(6, "Dreadstone", ShireTerrain.HIGHLAND, 7, 0.76f, 0.78f, hexPoly(0.76f, 0.78f, 0.095f, 0.115f)),
            ShireNode(7, "Blackfen", ShireTerrain.MARSH, 6, 0.82f, 0.48f, hexPoly(0.82f, 0.48f, 0.095f, 0.115f)),
            ShireNode(8, "Goldcoast", ShireTerrain.COAST, 8, 0.60f, 0.22f, hexPoly(0.60f, 0.22f, 0.095f, 0.110f)),
            ShireNode(9, "Frostford", ShireTerrain.COAST, 6, 0.84f, 0.20f, hexPoly(0.84f, 0.20f, 0.095f, 0.110f)),
        ),
        edges = listOf(
            ShireEdge(0, 1, EdgeKind.BRIDGE),
            ShireEdge(0, 2, EdgeKind.LAND),
            ShireEdge(0, 4, EdgeKind.LAND),
            ShireEdge(0, 5, EdgeKind.LAND),
            ShireEdge(1, 3, EdgeKind.LAND),
            ShireEdge(1, 6, EdgeKind.BRIDGE),
            ShireEdge(1, 7, EdgeKind.BRIDGE),
            ShireEdge(1, 8, EdgeKind.LAND),
            ShireEdge(2, 3, EdgeKind.LAND),
            ShireEdge(2, 4, EdgeKind.LAND),
            ShireEdge(3, 6, EdgeKind.LAND),
            ShireEdge(4, 5, EdgeKind.LAND),
            ShireEdge(5, 8, EdgeKind.BRIDGE),
            ShireEdge(6, 7, EdgeKind.LAND),
            ShireEdge(7, 8, EdgeKind.WINTER_ICE),
            ShireEdge(7, 9, EdgeKind.LAND),
            ShireEdge(8, 9, EdgeKind.LAND),
            ShireEdge(0, 8, EdgeKind.WINTER_ICE),
        ),
    )

    val GRAND_REALM: RealmTopology = RealmTopology(
        scale = CampaignScale.GRAND_REALM,
        nodes = listOf(
            ShireNode(0, "Ashford Vale", ShireTerrain.HEARTLAND, 8, 0.31f, 0.54f, hexPoly(0.31f, 0.54f, 0.072f, 0.090f)),
            ShireNode(1, "Royal Crossing", ShireTerrain.HEARTLAND, 7, 0.48f, 0.54f, hexPoly(0.48f, 0.54f, 0.072f, 0.090f)),
            ShireNode(2, "Highkeep Tor", ShireTerrain.HIGHLAND, 6, 0.16f, 0.80f, hexPoly(0.16f, 0.80f, 0.074f, 0.090f)),
            ShireNode(3, "Kingswood", ShireTerrain.FOREST, 5, 0.34f, 0.79f, hexPoly(0.34f, 0.79f, 0.072f, 0.090f)),
            ShireNode(4, "Briarwood Deep", ShireTerrain.FOREST, 5, 0.52f, 0.80f, hexPoly(0.52f, 0.80f, 0.072f, 0.090f)),
            ShireNode(5, "Westcliff", ShireTerrain.COAST, 7, 0.12f, 0.54f, hexPoly(0.12f, 0.54f, 0.072f, 0.090f)),
            ShireNode(6, "Ironhorn Crag", ShireTerrain.HIGHLAND, 6, 0.14f, 0.28f, hexPoly(0.14f, 0.28f, 0.074f, 0.092f)),
            ShireNode(7, "Thornmeadow", ShireTerrain.HEARTLAND, 7, 0.30f, 0.31f, hexPoly(0.30f, 0.31f, 0.070f, 0.088f)),
            ShireNode(8, "Dunmarsh", ShireTerrain.MARSH, 5, 0.46f, 0.30f, hexPoly(0.46f, 0.30f, 0.072f, 0.088f)),
            ShireNode(9, "Southport", ShireTerrain.COAST, 9, 0.28f, 0.12f, hexPoly(0.28f, 0.12f, 0.076f, 0.082f)),
            ShireNode(10, "Goldharbor", ShireTerrain.COAST, 9, 0.58f, 0.14f, hexPoly(0.58f, 0.14f, 0.076f, 0.082f)),
            ShireNode(11, "Dreadstone", ShireTerrain.HIGHLAND, 7, 0.70f, 0.81f, hexPoly(0.70f, 0.81f, 0.074f, 0.090f)),
            ShireNode(12, "Frostford", ShireTerrain.HIGHLAND, 6, 0.88f, 0.78f, hexPoly(0.88f, 0.78f, 0.074f, 0.090f)),
            ShireNode(13, "Vane's Reach", ShireTerrain.HEARTLAND, 7, 0.66f, 0.57f, hexPoly(0.66f, 0.57f, 0.072f, 0.088f)),
            ShireNode(14, "Silverbrook", ShireTerrain.HEARTLAND, 6, 0.86f, 0.55f, hexPoly(0.86f, 0.55f, 0.072f, 0.088f)),
            ShireNode(15, "Blackfen", ShireTerrain.MARSH, 6, 0.68f, 0.33f, hexPoly(0.68f, 0.33f, 0.072f, 0.088f)),
            ShireNode(16, "Ravenmere", ShireTerrain.MARSH, 5, 0.87f, 0.32f, hexPoly(0.87f, 0.32f, 0.072f, 0.088f)),
            ShireNode(17, "Eastwatch", ShireTerrain.COAST, 7, 0.80f, 0.13f, hexPoly(0.80f, 0.13f, 0.074f, 0.082f)),
        ),
        edges = listOf(
            ShireEdge(0, 1, EdgeKind.BRIDGE),
            ShireEdge(0, 3, EdgeKind.LAND),
            ShireEdge(0, 5, EdgeKind.LAND),
            ShireEdge(0, 7, EdgeKind.LAND),
            ShireEdge(1, 4, EdgeKind.LAND),
            ShireEdge(1, 8, EdgeKind.LAND),
            ShireEdge(1, 13, EdgeKind.BRIDGE),
            ShireEdge(2, 3, EdgeKind.LAND),
            ShireEdge(2, 5, EdgeKind.LAND),
            ShireEdge(3, 4, EdgeKind.LAND),
            ShireEdge(4, 11, EdgeKind.LAND),
            ShireEdge(5, 6, EdgeKind.LAND),
            ShireEdge(6, 7, EdgeKind.LAND),
            ShireEdge(6, 9, EdgeKind.LAND),
            ShireEdge(7, 8, EdgeKind.LAND),
            ShireEdge(7, 9, EdgeKind.LAND),
            ShireEdge(8, 9, EdgeKind.BRIDGE),
            ShireEdge(8, 10, EdgeKind.LAND),
            ShireEdge(8, 15, EdgeKind.WINTER_ICE),
            ShireEdge(9, 10, EdgeKind.WINTER_ICE),
            ShireEdge(10, 15, EdgeKind.LAND),
            ShireEdge(10, 17, EdgeKind.LAND),
            ShireEdge(11, 12, EdgeKind.LAND),
            ShireEdge(11, 13, EdgeKind.LAND),
            ShireEdge(12, 14, EdgeKind.LAND),
            ShireEdge(13, 14, EdgeKind.LAND),
            ShireEdge(13, 15, EdgeKind.BRIDGE),
            ShireEdge(14, 16, EdgeKind.LAND),
            ShireEdge(15, 16, EdgeKind.LAND),
            ShireEdge(15, 17, EdgeKind.LAND),
            ShireEdge(16, 17, EdgeKind.LAND),
            ShireEdge(4, 13, EdgeKind.WINTER_ICE),
        ),
    )

    fun topology(scale: CampaignScale): RealmTopology = when (scale) {
        CampaignScale.QUICK_CROWN -> QUICK_CROWN
        CampaignScale.GRAND_REALM -> GRAND_REALM
    }
}

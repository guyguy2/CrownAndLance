package com.happypuppy.crownandlance.input

import com.happypuppy.crownandlance.sim.ArcheryEngine
import com.happypuppy.crownandlance.sim.BallistaBoltKind
import com.happypuppy.crownandlance.sim.BallistaEngine
import com.happypuppy.crownandlance.sim.BattleOrder
import com.happypuppy.crownandlance.sim.CampaignState
import com.happypuppy.crownandlance.sim.DuelHeight
import com.happypuppy.crownandlance.sim.FieldBattleEngine
import com.happypuppy.crownandlance.sim.JoustEngine
import com.happypuppy.crownandlance.sim.JoustSubPhase
import com.happypuppy.crownandlance.sim.RaidEngine
import com.happypuppy.crownandlance.sim.RaidStage
import com.happypuppy.crownandlance.sim.RealmMapCatalog
import com.happypuppy.crownandlance.sim.SiegeAmmoType
import com.happypuppy.crownandlance.sim.SiegeEngine
import com.happypuppy.crownandlance.ui.HitRect
import com.happypuppy.crownandlance.ui.RealmMapLayout
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Multi-touch pointer-isolated touch handler for Realm Map (tap inspect + drag-to-march),
 * Grand Joust (left SPUR + right lance drag + STRIKE), Castle Raid (move/guard + swipe pad),
 * and Fortress Siege (ammo pills, steppers, sky drag aim, LOOSE!).
 */
class CrownInputController {
    // Map drag state
    var mapDragPointer: Int = -1
        private set
    var mapDragOriginShire: Int? = null
        private set
    var mapDragTargetShire: Int? = null
        private set

    // Joust pointer state
    private var joustAimPointer: Int = -1
    private var joustLastX: Float = 0f
    private var joustLastY: Float = 0f

    // Raid pointer state
    private var raidSwipePointer: Int = -1
    private var raidSwipeStartX: Float = 0f
    private var raidSwipeStartY: Float = 0f
    private var raidSwipeConsumed: Boolean = false
    private var raidMovePointer: Int = -1
    private var raidGuardPointer: Int = -1

    // Siege pointer state
    private var siegeDragPointer: Int = -1
    private var siegeLastX: Float = 0f
    private var siegeLastY: Float = 0f

    // Ballista pointer state
    private var ballistaAimPointer: Int = -1

    // Archery pointer state
    private var archeryAimPointer: Int = -1
    private var archeryDrawPointer: Int = -1
    private var archeryLastX: Float = 0f
    private var archeryLastY: Float = 0f

    fun clearAllPointers() {
        mapDragPointer = -1
        mapDragOriginShire = null
        mapDragTargetShire = null
        joustAimPointer = -1
        raidSwipePointer = -1
        raidMovePointer = -1
        raidGuardPointer = -1
        siegeDragPointer = -1
        ballistaAimPointer = -1
        archeryAimPointer = -1
        archeryDrawPointer = -1
    }

    fun hitTestShire(
        state: CampaignState,
        wx: Float,
        wy: Float,
        mapLayout: RealmMapLayout,
        radius: Float = 44f,
    ): Int? {
        val topo = RealmMapCatalog.topology(state.scale)
        var bestId: Int? = null
        var bestDist = radius
        for (node in topo.nodes) {
            val nx = mapLayout.mapToWorldX(node.centerX)
            val ny = mapLayout.mapToWorldY(node.centerY)
            val d = hypot(wx - nx, wy - ny)
            if (d <= bestDist) {
                bestDist = d
                bestId = node.id
            }
        }
        return bestId
    }

    fun onMapTouchDown(
        pointer: Int,
        wx: Float,
        wy: Float,
        state: CampaignState,
        mapLayout: RealmMapLayout,
        onShireSelected: (Int) -> Unit,
    ): Boolean {
        val hit = hitTestShire(state, wx, wy, mapLayout) ?: return false
        onShireSelected(hit)
        val shire = state.shires.getValue(hit)
        if (shire.owner == state.activeHouseId && !state.actionTakenThisTurn && shire.garrison.totalUnits > 1) {
            mapDragPointer = pointer
            mapDragOriginShire = hit
            mapDragTargetShire = null
        }
        return true
    }

    fun onMapTouchDragged(
        pointer: Int,
        wx: Float,
        wy: Float,
        state: CampaignState,
        mapLayout: RealmMapLayout,
    ): Boolean {
        if (pointer != mapDragPointer || mapDragOriginShire == null) return false
        val origin = mapDragOriginShire!!
        val hit = hitTestShire(state, wx, wy, mapLayout, radius = 48f)
        val topo = RealmMapCatalog.topology(state.scale)
        mapDragTargetShire = if (hit != null && hit != origin && topo.areAdjacent(origin, hit, state.season)) {
            hit
        } else {
            null
        }
        return true
    }

    fun onMapTouchUp(
        pointer: Int,
        onMarchDrop: (fromShireId: Int, toShireId: Int) -> Unit,
    ): Boolean {
        if (pointer != mapDragPointer) return false
        val origin = mapDragOriginShire
        val target = mapDragTargetShire
        mapDragPointer = -1
        mapDragOriginShire = null
        mapDragTargetShire = null
        if (origin != null && target != null) {
            onMarchDrop(origin, target)
        }
        return true
    }

    fun onJoustTouchDown(
        pointer: Int,
        wx: Float,
        wy: Float,
        engine: JoustEngine,
        spurRect: HitRect,
        strikeRect: HitRect,
        aimBox: HitRect,
        onSpur: (Boolean) -> Unit,
        onStrike: () -> Unit,
    ): Boolean {
        if (spurRect.contains(wx, wy)) {
            val good = engine.tapSpur()
            onSpur(good)
            return true
        }
        if (strikeRect.contains(wx, wy) && engine.subPhase == JoustSubPhase.AIM_IMPACT) {
            onStrike()
            return true
        }
        if (aimBox.contains(wx, wy) || joustAimPointer == -1) {
            joustAimPointer = pointer
            joustLastX = wx
            joustLastY = wy
            return true
        }
        return false
    }

    fun onJoustTouchDragged(pointer: Int, wx: Float, wy: Float, engine: JoustEngine): Boolean {
        if (pointer != joustAimPointer) return false
        val dx = (wx - joustLastX) * 0.85f
        val dy = (wy - joustLastY) * 0.85f
        joustLastX = wx
        joustLastY = wy
        engine.moveAim(dx, dy)
        return true
    }

    fun onJoustTouchUp(
        pointer: Int,
        engine: JoustEngine,
        quickStrikeOnRelease: Boolean,
        onStrike: () -> Unit,
    ): Boolean {
        if (pointer != joustAimPointer) return false
        joustAimPointer = -1
        if (quickStrikeOnRelease && engine.subPhase == JoustSubPhase.AIM_IMPACT) {
            onStrike()
        }
        return true
    }

    fun onRaidTouchDown(
        pointer: Int,
        wx: Float,
        wy: Float,
        engine: RaidEngine,
        retreatRect: HitRect,
        guardRect: HitRect,
        advanceRect: HitRect,
        swipePadRect: HitRect,
        escapeRect: HitRect,
        chestRects: List<HitRect>,
        nobleRect: HitRect,
        onChestLooted: (Int) -> Unit,
        onNobleRescued: () -> Unit,
        onEscaped: () -> Unit,
    ): Boolean {
        if (retreatRect.contains(wx, wy)) {
            raidMovePointer = pointer
            engine.moveInput = -1
            return true
        }
        if (advanceRect.contains(wx, wy)) {
            raidMovePointer = pointer
            engine.moveInput = 1
            return true
        }
        if (guardRect.contains(wx, wy)) {
            raidGuardPointer = pointer
            engine.isGuarding = true
            return true
        }
        if (engine.stage == RaidStage.VAULT_LOOTING) {
            chestRects.forEachIndexed { idx, rect ->
                if (rect.contains(wx, wy)) {
                    val loot = engine.openChest(idx)
                    if (loot > 0) onChestLooted(loot)
                    return true
                }
            }
            if (!engine.captiveNobleRescued && nobleRect.contains(wx, wy)) {
                if (engine.rescueCaptiveNoble()) onNobleRescued()
                return true
            }
            if (escapeRect.contains(wx, wy)) {
                if (engine.triggerEscape()) onEscaped()
                return true
            }
        }
        if (engine.stage == RaidStage.CORRIDOR_DUEL && swipePadRect.contains(wx, wy)) {
            raidSwipePointer = pointer
            raidSwipeStartX = wx
            raidSwipeStartY = wy
            raidSwipeConsumed = false
            return true
        }
        return false
    }

    fun onRaidTouchDragged(
        pointer: Int,
        wx: Float,
        wy: Float,
        engine: RaidEngine,
        onSlashOrParry: (parried: Boolean, attacked: Boolean) -> Unit,
    ): Boolean {
        if (pointer != raidSwipePointer || raidSwipeConsumed) return false
        val dx = wx - raidSwipeStartX
        val dy = wy - raidSwipeStartY
        if (hypot(dx, dy) < 14f) return true
        raidSwipeConsumed = true

        val height = when {
            dy > abs(dx) * 0.65f -> DuelHeight.HIGH
            dy < -abs(dx) * 0.65f -> DuelHeight.LOW
            else -> DuelHeight.MID
        }
        // Leftward swipe = parry focus; rightward/vertical = slash (which also clash-parries!)
        if (dx < -abs(dy) * 0.8f) {
            val parried = engine.attemptDirectionalParry(height)
            onSlashOrParry(parried, false)
        } else {
            val hit = engine.performSlash(height)
            onSlashOrParry(engine.riposteWindowTimer > 0f, hit)
        }
        return true
    }

    fun onRaidTouchUp(pointer: Int, engine: RaidEngine): Boolean {
        var handled = false
        if (pointer == raidMovePointer) {
            raidMovePointer = -1
            engine.moveInput = 0
            handled = true
        }
        if (pointer == raidGuardPointer) {
            raidGuardPointer = -1
            engine.isGuarding = false
            handled = true
        }
        if (pointer == raidSwipePointer) {
            raidSwipePointer = -1
            handled = true
        }
        return handled
    }

    fun onSiegeTouchDown(
        pointer: Int,
        wx: Float,
        wy: Float,
        engine: SiegeEngine,
        looseRect: HitRect,
        angleMinus: HitRect,
        anglePlus: HitRect,
        powerMinus: HitRect,
        powerPlus: HitRect,
        ammoRects: List<HitRect>,
        onFirePressed: () -> Unit,
        onAdjustClick: () -> Unit,
    ): Boolean {
        if (looseRect.contains(wx, wy)) {
            onFirePressed()
            return true
        }
        if (angleMinus.contains(wx, wy)) {
            engine.adjustAngle(-1f); onAdjustClick(); return true
        }
        if (anglePlus.contains(wx, wy)) {
            engine.adjustAngle(1f); onAdjustClick(); return true
        }
        if (powerMinus.contains(wx, wy)) {
            engine.adjustPower(-5f); onAdjustClick(); return true
        }
        if (powerPlus.contains(wx, wy)) {
            engine.adjustPower(5f); onAdjustClick(); return true
        }
        ammoRects.forEachIndexed { idx, r ->
            if (r.contains(wx, wy)) {
                engine.selectedAmmo = SiegeAmmoType.entries[idx]
                onAdjustClick()
                return true
            }
        }
        if (wy > 100f && wy < 430f) {
            siegeDragPointer = pointer
            siegeLastX = wx
            siegeLastY = wy
            return true
        }
        return false
    }

    fun onSiegeTouchDragged(pointer: Int, wx: Float, wy: Float, engine: SiegeEngine): Boolean {
        if (pointer != siegeDragPointer) return false
        val dx = wx - siegeLastX
        val dy = wy - siegeLastY
        siegeLastX = wx
        siegeLastY = wy
        engine.adjustPower(dx * 0.18f)
        engine.adjustAngle(dy * 0.18f)
        return true
    }

    fun onSiegeTouchUp(pointer: Int): Boolean {
        if (pointer != siegeDragPointer) return false
        siegeDragPointer = -1
        return true
    }

    fun onBallistaTouchDown(
        pointer: Int,
        wx: Float,
        wy: Float,
        engine: BallistaEngine,
        aimDownRect: HitRect,
        aimUpRect: HitRect,
        heavyBoltRect: HitRect,
        pierceRect: HitRect,
        fireRect: HitRect,
        onFire: () -> Unit,
        onAdjust: () -> Unit,
    ): Boolean {
        if (fireRect.contains(wx, wy)) {
            onFire()
            return true
        }
        if (aimDownRect.contains(wx, wy)) {
            engine.adjustAimAngle(-4f)
            onAdjust()
            return true
        }
        if (aimUpRect.contains(wx, wy)) {
            engine.adjustAimAngle(4f)
            onAdjust()
            return true
        }
        if (heavyBoltRect.contains(wx, wy)) {
            engine.selectBolt(BallistaBoltKind.HEAVY)
            onAdjust()
            return true
        }
        if (pierceRect.contains(wx, wy)) {
            engine.togglePiercingBolt()
            onAdjust()
            return true
        }
        if (wy > 92f && wy < 450f) {
            ballistaAimPointer = pointer
            engine.aimAtWorldPoint(wx, wy)
            return true
        }
        return false
    }

    fun onBallistaTouchDragged(pointer: Int, wx: Float, wy: Float, engine: BallistaEngine): Boolean {
        if (pointer != ballistaAimPointer) return false
        engine.aimAtWorldPoint(wx, wy)
        return true
    }

    fun onBallistaTouchUp(pointer: Int): Boolean {
        if (pointer != ballistaAimPointer) return false
        ballistaAimPointer = -1
        return true
    }

    fun onFieldBattleTouchDown(
        wx: Float,
        wy: Float,
        engine: FieldBattleEngine,
        orderRects: List<HitRect>,
        rallyRect: HitRect,
        retreatRect: HitRect,
        onOrderChanged: () -> Unit,
        onRallyHorn: () -> Unit,
        onRetreat: () -> Unit,
    ): Boolean {
        if (retreatRect.contains(wx, wy)) {
            engine.retreat()
            onRetreat()
            return true
        }
        if (rallyRect.contains(wx, wy)) {
            if (engine.triggerRallyHorn()) onRallyHorn()
            return true
        }
        orderRects.forEachIndexed { idx, r ->
            if (r.contains(wx, wy) && idx < BattleOrder.entries.size) {
                engine.issueOrder(BattleOrder.entries[idx])
                onOrderChanged()
                return true
            }
        }
        return false
    }

    fun onArcheryTouchDown(
        pointer: Int,
        wx: Float,
        wy: Float,
        engine: ArcheryEngine,
        drawFireRect: HitRect,
        aimBox: HitRect,
        onDrawStart: () -> Unit,
    ): Boolean {
        if (drawFireRect.contains(wx, wy)) {
            archeryDrawPointer = pointer
            engine.beginDraw()
            onDrawStart()
            return true
        }
        if (aimBox.contains(wx, wy) || wy > 96f) {
            archeryAimPointer = pointer
            archeryLastX = wx
            archeryLastY = wy
            return true
        }
        return false
    }

    fun onArcheryTouchDragged(pointer: Int, wx: Float, wy: Float, engine: ArcheryEngine): Boolean {
        if (pointer != archeryAimPointer) return false
        val dx = (wx - archeryLastX) * 0.90f
        val dy = (wy - archeryLastY) * 0.90f
        archeryLastX = wx
        archeryLastY = wy
        engine.moveAim(dx, dy)
        return true
    }

    fun onArcheryTouchUp(
        pointer: Int,
        engine: ArcheryEngine,
        onArrowLoosed: () -> Unit,
    ): Boolean {
        if (pointer == archeryDrawPointer) {
            archeryDrawPointer = -1
            if (engine.releaseArrow()) onArrowLoosed()
            return true
        }
        if (pointer == archeryAimPointer) {
            archeryAimPointer = -1
            return true
        }
        return false
    }
}

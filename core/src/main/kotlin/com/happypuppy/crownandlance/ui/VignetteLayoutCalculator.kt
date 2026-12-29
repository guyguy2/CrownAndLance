package com.happypuppy.crownandlance.ui

import com.happypuppy.crownandlance.SafeInsets

data class JoustLayout(
    val spur: ControlBounds,
    val strike: ControlBounds,
    val aimBox: ControlBounds,
    val pause: ControlBounds,
)

data class RaidLayout(
    val retreat: ControlBounds,
    val guard: ControlBounds,
    val advance: ControlBounds,
    val swipePad: ControlBounds,
    val escape: ControlBounds,
    val chests: List<ControlBounds>,
    val noble: ControlBounds,
    val tapHigh: ControlBounds,
    val tapMid: ControlBounds,
    val tapLow: ControlBounds,
    val pause: ControlBounds,
)

data class SiegeLayout(
    val ammo: List<ControlBounds>,
    val angleMinus: ControlBounds,
    val anglePlus: ControlBounds,
    val powerMinus: ControlBounds,
    val powerPlus: ControlBounds,
    val loose: ControlBounds,
    val pause: ControlBounds,
)

data class BallistaLayout(
    val aimDown: ControlBounds,
    val aimUp: ControlBounds,
    val heavyBolt: ControlBounds,
    val pierceToggle: ControlBounds,
    val fireBtn: ControlBounds,
    val pause: ControlBounds,
)

data class FieldBattleLayout(
    val orders: List<ControlBounds>,
    val rallyBtn: ControlBounds,
    val retreatBtn: ControlBounds,
    val pause: ControlBounds,
)

data class ArcheryLayout(
    val drawFireBtn: ControlBounds,
    val aimBox: ControlBounds,
    val pause: ControlBounds,
)

data class SettingsModalLayout(
    val card: ControlBounds,
    val closeBtn: ControlBounds,
    val titleCenterY: Float,
    val toggles: List<ControlBounds>,
    val resetBtn: ControlBounds,
)

data class RealmMapLayout(
    val isDualSide: Boolean,
    val mapArea: ControlBounds,
    val nodeBounds: ControlBounds,
    val headerCard: ControlBounds,
    val inspectCard: ControlBounds,
    val inspectCtaBtn: ControlBounds,
    val helpBtn: ControlBounds,
    val pauseBtn: ControlBounds,
    val musterBtn: ControlBounds,
    val joustBtn: ControlBounds,
    val raidBtn: ControlBounds,
    val archeryBtn: ControlBounds,
    val endTurnBtn: ControlBounds,
    val statusBanner: ControlBounds,
) {
    fun mapToWorldX(nx: Float): Float = nodeBounds.x + nx * nodeBounds.w
    fun mapToWorldY(ny: Float): Float = nodeBounds.y + ny * nodeBounds.h
}

/**
 * Pure-Kotlin safe-area-aware layout calculator for all vignette controls and the Settings modal.
 * Guarantees >= 64 world units (>= 48.7dp on 411dp-tall landscape phones) on every interactive
 * target, strict SafeInsets containment, and zero unintended overlap on 16:9 and wider viewports.
 */
object VignetteLayoutCalculator {
    const val MIN_TARGET = CrownUiControls.MIN_TOUCH_TARGET
    const val DUAL_SIDE_MIN_USABLE_WIDTH = 1040f
    private const val MIN_EDGE_X = 12f
    private const val MIN_EDGE_Y = 8f

    fun safeMinX(leftX: Float, safe: SafeInsets): Float = leftX + maxOf(MIN_EDGE_X, safe.left)
    fun safeMaxX(leftX: Float, worldW: Float, safe: SafeInsets): Float = leftX + worldW - maxOf(MIN_EDGE_X, safe.right)
    fun safeMinY(bottomY: Float, safe: SafeInsets): Float = bottomY + maxOf(MIN_EDGE_Y, safe.bottom)
    fun safeMaxY(bottomY: Float, worldH: Float, safe: SafeInsets): Float = bottomY + worldH - maxOf(MIN_EDGE_Y, safe.top)

    fun pauseButton(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets): ControlBounds {
        val maxX = safeMaxX(leftX, worldW, safe)
        val maxY = safeMaxY(bottomY, worldH, safe)
        val size = CrownUiControls.TOP_HUD_ICON_SIZE
        return ControlBounds(maxX - size, maxY - size, size, size)
    }

    fun computeJoust(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets): JoustLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)
        val maxY = safeMaxY(bottomY, worldH, safe)

        val spur = ControlBounds(minX, minY, 96f, 96f)
        val strikeW = 112f
        val strikeH = 72f
        val strike = ControlBounds(maxX - strikeW, minY + 12f, strikeW, strikeH)

        val aimW = 280f
        val aimH = 256f
        val aimX = (minX + maxX - aimW) * 0.5f
        val aimY = maxOf(144f, minY + 104f).coerceAtMost((maxY - aimH - 8f).coerceAtLeast(minY))
        val aimBox = ControlBounds(aimX, aimY, aimW, aimH)

        return JoustLayout(
            spur = spur,
            strike = strike,
            aimBox = aimBox,
            pause = pauseButton(leftX, bottomY, worldW, worldH, safe),
        )
    }

    fun computeRaid(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets): RaidLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)
        val maxY = safeMaxY(bottomY, worldH, safe)

        val dirW = 96f
        val dirH = MIN_TARGET
        val dirGap = 8f
        val retreat = ControlBounds(minX, minY, dirW, dirH)
        val guard = ControlBounds(retreat.right + dirGap, minY, dirW, dirH)
        val advance = ControlBounds(guard.right + dirGap, minY, dirW, dirH)

        val padX = advance.right + 12f
        val padW = (maxX - padX).coerceAtLeast(240f)
        val swipePad = ControlBounds(padX, minY, padW, 96f)

        val escapeW = 112f
        val escape = ControlBounds(maxX - escapeW, minY, escapeW, MIN_TARGET)

        // Anchor Raid Tap-Assist icon stack cleanly above swipePad & escape so zero overlap on 16:9
        val assistW = MIN_TARGET
        val assistH = MIN_TARGET
        val assistGap = 8f
        val assistX = maxX - assistW
        val tapLowY = swipePad.top + 8f
        val tapLow = ControlBounds(assistX, tapLowY, assistW, assistH)
        val tapMid = ControlBounds(assistX, tapLow.top + assistGap, assistW, assistH)
        val tapHigh = ControlBounds(assistX, tapMid.top + assistGap, assistW, assistH)

        val chestY = maxOf(165f, swipePad.top + 12f).coerceAtMost((maxY - 140f).coerceAtLeast(minY))
        val cx = (minX + maxX) * 0.5f
        val chest0X = (cx - 210f).coerceAtLeast(minX + 12f)
        val chests = listOf(
            ControlBounds(chest0X, chestY, MIN_TARGET, MIN_TARGET),
            ControlBounds(chest0X + 116f, chestY, MIN_TARGET, MIN_TARGET),
            ControlBounds(chest0X + 232f, chestY, MIN_TARGET, MIN_TARGET),
        )
        val nobleX = (chest0X + 348f).coerceAtMost(assistX - 104f)
        val nobleY = maxOf(160f, swipePad.top + 8f).coerceAtMost((maxY - 136f).coerceAtLeast(minY))
        val noble = ControlBounds(nobleX, nobleY, 92f, 128f)

        return RaidLayout(
            retreat = retreat,
            guard = guard,
            advance = advance,
            swipePad = swipePad,
            escape = escape,
            chests = chests,
            noble = noble,
            tapHigh = tapHigh,
            tapMid = tapMid,
            tapLow = tapLow,
            pause = pauseButton(leftX, bottomY, worldW, worldH, safe),
        )
    }

    fun computeSiege(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets): SiegeLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)

        val usableW = (maxX - minX).coerceAtLeast(800f)
        val btnH = MIN_TARGET
        val stepperW = MIN_TARGET
        val innerGap = CrownUiControls.MIN_GAP
        val groupGap = 10f

        // 4 steppers + 4 inner gaps + 3 group gaps
        val fixedW = stepperW * 4f + innerGap * 4f + groupGap * 3f
        val flexW = (usableW - fixedW).coerceAtLeast(420f)
        val looseW = (flexW * 0.28f).coerceIn(108f, 136f)
        val ammoEachW = ((flexW - looseW) / 3f).coerceIn(84f, 124f)
        val usedTotalW = ammoEachW * 3f + stepperW * 4f + looseW + innerGap * 4f + groupGap * 3f
        val extraGap = ((usableW - usedTotalW) / 3f).coerceAtLeast(0f)
        val spacedGroupGap = groupGap + extraGap

        val ammo0 = ControlBounds(minX, minY, ammoEachW, btnH)
        val ammo1 = ControlBounds(ammo0.right + innerGap, minY, ammoEachW, btnH)
        val ammo2 = ControlBounds(ammo1.right + innerGap, minY, ammoEachW, btnH)

        val angMinus = ControlBounds(ammo2.right + spacedGroupGap, minY, stepperW, btnH)
        val angPlus = ControlBounds(angMinus.right + innerGap, minY, stepperW, btnH)

        val pwrMinus = ControlBounds(angPlus.right + spacedGroupGap, minY, stepperW, btnH)
        val pwrPlus = ControlBounds(pwrMinus.right + innerGap, minY, stepperW, btnH)

        val loose = ControlBounds(maxX - looseW, minY, looseW, btnH)

        return SiegeLayout(
            ammo = listOf(ammo0, ammo1, ammo2),
            angleMinus = angMinus,
            anglePlus = angPlus,
            powerMinus = pwrMinus,
            powerPlus = pwrPlus,
            loose = loose,
            pause = pauseButton(leftX, bottomY, worldW, worldH, safe),
        )
    }

    fun computeBallista(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets): BallistaLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)
        val btnH = MIN_TARGET
        val gap = CrownUiControls.MIN_GAP

        val aimDown = ControlBounds(minX, minY, MIN_TARGET, btnH)
        val aimUp = ControlBounds(aimDown.right + gap, minY, MIN_TARGET, btnH)
        val heavyW = 80f
        val heavyBolt = ControlBounds(aimUp.right + 12f, minY, heavyW, btnH)
        val pierceW = 84f
        val pierceToggle = ControlBounds(heavyBolt.right + gap, minY, pierceW, btnH)
        val fireW = 116f
        val fireBtn = ControlBounds(maxX - fireW, minY, fireW, btnH)

        return BallistaLayout(
            aimDown = aimDown,
            aimUp = aimUp,
            heavyBolt = heavyBolt,
            pierceToggle = pierceToggle,
            fireBtn = fireBtn,
            pause = pauseButton(leftX, bottomY, worldW, worldH, safe),
        )
    }

    fun computeFieldBattle(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets): FieldBattleLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)
        val btnH = MIN_TARGET
        val gap = CrownUiControls.MIN_GAP

        val retreatW = MIN_TARGET
        val rallyW = 116f
        val retreatBtn = ControlBounds(minX, minY, retreatW, btnH)
        val rallyBtn = ControlBounds(maxX - rallyW, minY, rallyW, btnH)

        val ordersStartX = retreatBtn.right + 16f
        val ordersTotalW = (rallyBtn.x - 16f - ordersStartX).coerceAtLeast(360f)
        val orders = CrownUiControls.horizontalRowBounds(ordersStartX, minY, ordersTotalW, btnH, count = 4, gap = 12f)

        return FieldBattleLayout(
            orders = orders,
            rallyBtn = rallyBtn,
            retreatBtn = retreatBtn,
            pause = pauseButton(leftX, bottomY, worldW, worldH, safe),
        )
    }

    fun computeArchery(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, safe: SafeInsets): ArcheryLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)
        val maxY = safeMaxY(bottomY, worldH, safe)

        val drawW = 116f
        val drawH = 72f
        val drawFireBtn = ControlBounds(maxX - drawW, minY + 4f, drawW, drawH)

        val aimW = 460f
        val aimH = 260f
        val aimX = (minX + maxX - aimW) * 0.5f
        val aimY = maxOf(130f, minY + 86f).coerceAtMost((maxY - aimH - 12f).coerceAtLeast(minY))
        val aimBox = ControlBounds(aimX, aimY, aimW, aimH)

        return ArcheryLayout(
            drawFireBtn = drawFireBtn,
            aimBox = aimBox,
            pause = pauseButton(leftX, bottomY, worldW, worldH, safe),
        )
    }

    fun computeSettingsModal(
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        safe: SafeInsets,
    ): SettingsModalLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)
        val maxY = safeMaxY(bottomY, worldH, safe)

        val availW = (maxX - minX).coerceAtLeast(640f)
        val availH = (maxY - minY).coerceAtLeast(412f)
        val cardW = availW.coerceAtMost(856f)
        val cardH = availH.coerceAtMost(476f)
        val cardX = minX + (availW - cardW) * 0.5f
        val cardY = minY + (availH - cardH) * 0.5f
        val card = ControlBounds(cardX, cardY, cardW, cardH)

        val closeBtn = CrownUiControls.modalCloseBounds(card.x, card.y, card.w, card.h)
        val titleCenterY = closeBtn.centerY

        // 5-row x 2-col grid: slots 0..8 are the 9 settings toggles, slot 9 (col 1, row 4) is ABANDON SAVE
        val padX = 18f
        val colGap = 14f
        val colW = (card.w - padX * 2f - colGap) * 0.5f
        val rowH = MIN_TARGET
        val gridTop = closeBtn.y - 8f
        val gridBottom = card.y + 10f
        val gridAvailH = (gridTop - gridBottom).coerceAtLeast(rowH * 5f + 16f)
        val rowGap = ((gridAvailH - rowH * 5f) / 4f).coerceIn(4f, 12f)
        val totalGridH = rowH * 5f + rowGap * 4f
        val startTop = gridBottom + (gridAvailH + totalGridH) * 0.5f

        val toggles = ArrayList<ControlBounds>(9)
        for (idx in 0 until 9) {
            val col = idx % 2
            val row = idx / 2
            val x = card.x + padX + col * (colW + colGap)
            val y = startTop - rowH - row * (rowH + rowGap)
            toggles.add(ControlBounds(x, y, colW, rowH))
        }
        val resetBtn = ControlBounds(
            x = card.x + padX + (colW + colGap),
            y = startTop - rowH - 4 * (rowH + rowGap),
            w = colW,
            h = rowH,
        )

        return SettingsModalLayout(
            card = card,
            closeBtn = closeBtn,
            titleCenterY = titleCenterY,
            toggles = toggles,
            resetBtn = resetBtn,
        )
    }

    /**
     * Adaptive Realm Map layout:
     * - Wide phones (usable width >= 1040u, e.g. 19.5:9 / 20:9): dual-side docks (Lord + Shire Inspector
     *   on the left, Help/Pause + 5 turn actions on the right) with a full-height unobstructed center map.
     * - Narrower aspect ratios (16:9 phones and 4:3 iPads): right action dock + slim top bar + single
     *   bottom shire strip so 18-shire Grand Realm retains generous horizontal spacing.
     */
    fun computeRealmMap(
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        safe: SafeInsets,
    ): RealmMapLayout {
        val minX = safeMinX(leftX, safe)
        val maxX = safeMaxX(leftX, worldW, safe)
        val minY = safeMinY(bottomY, safe)
        val maxY = safeMaxY(bottomY, worldH, safe)
        val usableW = (maxX - minX).coerceAtLeast(640f)
        val usableH = (maxY - minY).coerceAtLeast(380f)
        val isDualSide = usableW >= DUAL_SIDE_MIN_USABLE_WIDTH

        // Right Action Dock (shared across all devices)
        val rightDockW = if (isDualSide) 164f else 156f
        val rightDockX = maxX - rightDockW
        val utilGap = CrownUiControls.MIN_GAP
        val utilW = (rightDockW - utilGap) * 0.5f
        val utilH = CrownUiControls.TOP_HUD_ICON_SIZE
        val utilY = maxY - utilH
        val helpBtn = ControlBounds(rightDockX, utilY, utilW, utilH)
        val pauseBtn = ControlBounds(rightDockX + utilW + utilGap, utilY, utilW, utilH)

        val btnH = MIN_TARGET
        val stackAvailH = (utilY - 10f - minY).coerceAtLeast(btnH * 5f + 32f)
        val rem = (stackAvailH - btnH * 5f).coerceAtLeast(32f)
        val actionGap = ((rem - 4f) / 4f).coerceIn(8f, 14f)
        val endTurnGap = (actionGap + 4f).coerceAtMost(rem - 3f * actionGap).coerceAtLeast(8f)

        val endTurnBtn = ControlBounds(rightDockX, minY, rightDockW, btnH)
        val archeryBtn = ControlBounds(rightDockX, endTurnBtn.top + endTurnGap, rightDockW, btnH)
        val raidBtn = ControlBounds(rightDockX, archeryBtn.top + actionGap, rightDockW, btnH)
        val joustBtn = ControlBounds(rightDockX, raidBtn.top + actionGap, rightDockW, btnH)
        val musterBtn = ControlBounds(rightDockX, joustBtn.top + actionGap, rightDockW, btnH)

        if (isDualSide) {
            val leftDockW = 224f
            val leftDockX = minX
            val headerH = 128f
            val headerCard = ControlBounds(leftDockX, maxY - headerH, leftDockW, headerH)
            val inspectH = 220f.coerceAtMost((headerCard.y - minY - 12f).coerceAtLeast(180f))
            val inspectCard = ControlBounds(leftDockX, minY, leftDockW, inspectH)
            val ctaPad = 10f
            val inspectCtaBtn = ControlBounds(
                inspectCard.x + ctaPad,
                inspectCard.y + ctaPad,
                leftDockW - ctaPad * 2f,
                MIN_TARGET,
            )

            val mapGap = 10f
            val mapX = leftDockX + leftDockW + mapGap
            val mapRight = rightDockX - mapGap
            val mapArea = ControlBounds(mapX, minY, (mapRight - mapX).coerceAtLeast(360f), usableH)
            val padX = 12f
            val padY = 14f
            val nodeBounds = ControlBounds(
                mapArea.x + padX,
                mapArea.y + padY,
                (mapArea.w - padX * 2f).coerceAtLeast(300f),
                (mapArea.h - padY * 2f).coerceAtLeast(200f),
            )
            val bannerW = (mapArea.w - 40f).coerceIn(280f, 520f)
            val statusBanner = ControlBounds(mapArea.centerX - bannerW * 0.5f, maxY - 38f, bannerW, 34f)

            return RealmMapLayout(
                isDualSide = true,
                mapArea = mapArea,
                nodeBounds = nodeBounds,
                headerCard = headerCard,
                inspectCard = inspectCard,
                inspectCtaBtn = inspectCtaBtn,
                helpBtn = helpBtn,
                pauseBtn = pauseBtn,
                musterBtn = musterBtn,
                joustBtn = joustBtn,
                raidBtn = raidBtn,
                archeryBtn = archeryBtn,
                endTurnBtn = endTurnBtn,
                statusBanner = statusBanner,
            )
        } else {
            val contentLeft = minX
            val contentRight = rightDockX - 10f
            val contentW = (contentRight - contentLeft).coerceAtLeast(360f)

            val headerH = 54f
            val headerCard = ControlBounds(contentLeft, maxY - headerH, contentW, headerH)

            val inspectH = MIN_TARGET
            val inspectCard = ControlBounds(contentLeft, minY, contentW, inspectH)
            val ctaW = 224f.coerceAtMost(contentW * 0.36f)
            val inspectCtaBtn = ControlBounds(inspectCard.right - ctaW, inspectCard.y, ctaW, MIN_TARGET)

            val mapY = inspectCard.top + 8f
            val mapTop = headerCard.y - 8f
            val mapArea = ControlBounds(contentLeft, mapY, contentW, (mapTop - mapY).coerceAtLeast(220f))
            val padX = 12f
            val padY = 10f
            val nodeBounds = ControlBounds(
                mapArea.x + padX,
                mapArea.y + padY,
                (mapArea.w - padX * 2f).coerceAtLeast(300f),
                (mapArea.h - padY * 2f).coerceAtLeast(180f),
            )
            val bannerW = (contentW - 40f).coerceIn(280f, 520f)
            val statusBanner = ControlBounds(mapArea.centerX - bannerW * 0.5f, headerCard.y - 40f, bannerW, 34f)

            return RealmMapLayout(
                isDualSide = false,
                mapArea = mapArea,
                nodeBounds = nodeBounds,
                headerCard = headerCard,
                inspectCard = inspectCard,
                inspectCtaBtn = inspectCtaBtn,
                helpBtn = helpBtn,
                pauseBtn = pauseBtn,
                musterBtn = musterBtn,
                joustBtn = joustBtn,
                raidBtn = raidBtn,
                archeryBtn = archeryBtn,
                endTurnBtn = endTurnBtn,
                statusBanner = statusBanner,
            )
        }
    }
}

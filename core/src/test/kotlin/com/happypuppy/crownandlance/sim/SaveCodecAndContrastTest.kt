package com.happypuppy.crownandlance.sim

import com.happypuppy.crownandlance.AppStoreLinks
import com.happypuppy.crownandlance.render.RealmMapPixmapRenderer
import com.happypuppy.crownandlance.ui.StartupSplashController
import com.happypuppy.crownandlance.ui.UiContrastPalette
import com.happypuppy.crownandlance.ui.UiTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SaveCodecAndContrastTest {

    @Test
    fun campaignSnapshotRoundTripsLosslessly() {
        var state = CampaignEngine.newCampaign(
            CampaignSetupConfig(
                scale = CampaignScale.GRAND_REALM,
                difficulty = Difficulty.SOVEREIGN,
                humanHouses = listOf(HouseId.ASHFORD, HouseId.IRONHORN),
                seed = 7777L,
            ),
        )
        state = CampaignEngine.dismissPrivacyCurtain(state)
        state = DiplomacySystem.offerAllianceGift(state, HouseId.ASHFORD, HouseId.DEVANE).state
        state = CampaignEngine.recruitUnits(state, HouseId.ASHFORD, 0, footmen = 3, knights = 1).state
        state = CampaignEngine.endTurn(state, SplitMix64(19L))

        val encoded = CrownSaveCodec.encodeCampaign(state)
        assertTrue("Expected CLSAVE_V2 header", encoded.startsWith("CLSAVE_V2\n"))
        val decoded = CrownSaveCodec.decodeCampaign(encoded)
        assertNotNull(decoded)
        assertEquals(state.scale, decoded!!.scale)
        assertEquals(state.difficulty, decoded.difficulty)
        assertEquals(state.seed, decoded.seed)
        assertEquals(state.turnNumber, decoded.turnNumber)
        assertEquals(state.season, decoded.season)
        assertEquals(state.activeTurnIndex, decoded.activeTurnIndex)
        assertEquals(state.pendingPrivacyCurtain, decoded.pendingPrivacyCurtain)
        assertEquals(state.houses, decoded.houses)
        assertEquals(state.shires, decoded.shires)
        assertEquals(state.diplomacy, decoded.diplomacy)

        // Legacy CLSAVE_V1 compatibility check
        val legacyV1 = encoded.replaceFirst("CLSAVE_V2", "CLSAVE_V1")
        val decodedV1 = CrownSaveCodec.decodeCampaign(legacyV1)
        assertNotNull("Legacy CLSAVE_V1 snapshots must still decode cleanly", decodedV1)
        assertEquals(state.shires, decodedV1!!.shires)
    }

    @Test
    fun allSimFilesHaveZeroGdxAndAndroidImports() {
        var dir: File = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }
        val simDir = File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/sim")
        val ktFiles = simDir.listFiles { f -> f.extension == "kt" } ?: emptyArray()
        assertTrue("Expected >= 10 sim/*.kt files", ktFiles.size >= 10)
        for (f in ktFiles) {
            val txt = f.readText()
            assertFalse("${f.name} must not import com.badlogic.gdx", txt.contains("import com.badlogic.gdx"))
            assertFalse("${f.name} must not import android.", txt.contains("import android."))
            assertFalse("${f.name} must not import androidx.", txt.contains("import androidx."))
        }
    }

    @Test
    fun corruptSaveStringsRecoverSafelyToNullOrDefaults() {
        assertNull(CrownSaveCodec.decodeCampaign(null))
        assertNull(CrownSaveCodec.decodeCampaign(""))
        assertNull(CrownSaveCodec.decodeCampaign("GARBAGE_DATA|123"))
        assertNull(CrownSaveCodec.decodeCampaign("CLSAVE_V1\nbroken|header"))

        val defaultSettings = CrownSaveCodec.decodeSettings("corrupt,bits")
        assertEquals(GameSettings(), defaultSettings)
        assertTrue(CrownSaveCodec.decodeHallOfFame("not|valid|row").isEmpty())
    }

    @Test
    fun settingsAndHallOfFameRoundTripCleanly() {
        val settings = GameSettings(
            soundEnabled = false,
            musicEnabled = true,
            hapticsEnabled = false,
            reducedMotion = true,
            confirmActions = false,
            autoFastForwardAi = true,
            joustQuickStrike = true,
            raidTapAssist = true,
            highContrastBorders = false,
        )
        val roundSettings = CrownSaveCodec.decodeSettings(CrownSaveCodec.encodeSettings(settings))
        assertEquals(settings, roundSettings)

        val entries = listOf(
            HallOfFameEntry(HouseId.ASHFORD, CampaignScale.QUICK_CROWN, Difficulty.KNIGHT, 9, 14, 1420, VictoryReason.ROYAL_MANDATE),
            HallOfFameEntry(HouseId.THORN, CampaignScale.GRAND_REALM, Difficulty.SOVEREIGN, 16, 18, 2100, VictoryReason.CONQUEST),
        )
        val decodedHof = CrownSaveCodec.decodeHallOfFame(CrownSaveCodec.encodeHallOfFame(entries))
        assertEquals(2, decodedHof.size)
        assertEquals(HouseId.THORN, decodedHof.first().houseId) // sorted descending by score
    }

    @Test
    fun optionADarkFirstPaletteMeetsWcagContrastFloors() {
        val hudBg = "11182C"
        val cardBg = "18223D"
        val textPrimary = "F8FAFC"
        val textSecondary = "94A3B8"
        val accentPrimary = "22D3EE"
        val accentWarn = "F59E0B"
        val accentDanger = "FB7185"
        val accentSuccess = "34D399"

        assertTrue(CrownSaveCodec.contrastRatio(textPrimary, hudBg) >= 12.0)
        assertTrue(CrownSaveCodec.contrastRatio(textSecondary, hudBg) >= 5.5)
        assertTrue(CrownSaveCodec.contrastRatio(textPrimary, cardBg) >= 10.0)
        assertTrue(CrownSaveCodec.contrastRatio(accentPrimary, hudBg) >= 4.5)
        assertTrue(CrownSaveCodec.contrastRatio(accentWarn, hudBg) >= 4.5)
        assertTrue(CrownSaveCodec.contrastRatio(accentDanger, hudBg) >= 4.5)
        assertTrue(CrownSaveCodec.contrastRatio(accentSuccess, hudBg) >= 4.5)
    }

    @Test
    fun allHouseBannerColorsMeetMinimumThreeToOneContrastOnDarkSurface() {
        val darkMapBg = "18223D"
        for (house in HouseId.entries) {
            val ratio = CrownSaveCodec.contrastRatio(house.colorHex, darkMapBg)
            assertTrue("${house.displayName} banner #${house.colorHex} contrast $ratio < 3.0", ratio >= 3.0)
        }
    }

    @Test
    fun splitMix64IsDeterministicAcrossIdenticalSeeds() {
        val a = SplitMix64(1149L)
        val b = SplitMix64(1149L)
        repeat(20) {
            assertEquals(a.nextLong(), b.nextLong())
        }
    }

    @Test
    fun startupSplashClampsDeltaAndSkipsCleanly() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        splash.step(5.0f, reducedMotion = false) // clamped to 0.05s
        assertTrue(splash.isActive)
        assertTrue(splash.skip())
        assertFalse(splash.isActive)
    }

    @Test
    fun appStoreLinksValidateAppleIdsAndBuildPlayUris() {
        assertEquals("https://guyguy2.github.io/CrownAndLance/privacy.html", AppStoreLinks.PRIVACY_POLICY_URL)
        assertTrue(AppStoreLinks.isValidAppleAppId("123456789"))
        assertFalse(AppStoreLinks.isValidAppleAppId("abc"))
        assertNull(AppStoreLinks.appleWriteReviewUrl(""))
        assertEquals(
            "https://apps.apple.com/app/id123456789?action=write-review",
            AppStoreLinks.appleWriteReviewUrl("123456789"),
        )
        assertEquals("market://details?id=com.happypuppy.crownandlance", AppStoreLinks.playStoreMarketUri("com.happypuppy.crownandlance"))
    }

    @Test
    fun heraldEventsModifyKnightCostAndHarvestTax() {
        assertEquals(4, CampaignEngine.knightCost(HeraldEvent.TRAVELING_ARMORY_SMITH))
        assertEquals(5, CampaignEngine.knightCost(null))

        val base = CampaignEngine.newCampaign(CampaignSetupConfig(humanHouses = listOf(HouseId.ASHFORD)))
        val normal = CampaignEngine.computeHouseTurnIncome(base.copy(activeEvent = null), HouseId.ASHFORD)
        val harvest = CampaignEngine.computeHouseTurnIncome(base.copy(activeEvent = HeraldEvent.ROYAL_HARVEST_TAX), HouseId.ASHFORD)
        assertEquals(normal + 6, harvest)
    }

    @Test
    fun typographyScaleEnforcesReadableMinimumsAndSafeAutoFit() {
        // Every UI text tier must stay clearly legible on 960x540 landscape phones (~412dp tall)
        assertTrue(UiTypography.capHeightWorld(UiTypography.HERO) >= 26f)
        assertTrue(UiTypography.capHeightWorld(UiTypography.TITLE) >= 20f)
        assertTrue(UiTypography.capHeightWorld(UiTypography.CTA) >= 17f)
        assertTrue(UiTypography.capHeightWorld(UiTypography.BUTTON) >= 15f)
        assertTrue(UiTypography.capHeightWorld(UiTypography.BODY) >= 14f)
        assertTrue(UiTypography.capHeightWorld(UiTypography.COMPACT) >= 12f)
        assertTrue(UiTypography.capHeightWorld(UiTypography.MAP_DENSE) >= 11f)

        // Calibration produces BASE_CAP_HEIGHT_WORLD regardless of native atlas glyph size
        val scale49 = UiTypography.computeFontScaleFactor(49f)
        assertEquals(UiTypography.BASE_CAP_HEIGHT_WORLD, 49f * scale49, 0.01f)

        // Auto-fit leaves fitting text untouched, scales down overflow, and enforces MIN_FIT_RATIO floor
        assertEquals(0.40f, UiTypography.fitScale(0.40f, 120f, 200f), 0.0001f)
        assertEquals(0.32f, UiTypography.fitScale(0.40f, 250f, 200f), 0.0001f)
        assertEquals(0.40f * UiTypography.MIN_FIT_RATIO, UiTypography.fitScale(0.40f, 600f, 200f), 0.0001f)

        // Brightened secondary slate (#CBD5E1) exceeds WCAG AAA contrast on dark HUD surface
        assertTrue(CrownSaveCodec.contrastRatio("CBD5E1", "11182C") >= 11.0)
    }

    @Test
    fun buttonInkHexForFillMeetsWcagContrastOnAllAccentAndSurfaceFills() {
        val brightAccents = listOf(
            UiContrastPalette.ACCENT_PRIMARY,
            UiContrastPalette.ACCENT_SUCCESS,
            UiContrastPalette.ACCENT_WARN,
            UiContrastPalette.ACCENT_DANGER,
        )
        for (fill in brightAccents) {
            val ink = UiContrastPalette.buttonInkHexForFill(fill)
            assertEquals("Expected dark ink on bright fill #$fill", UiContrastPalette.BG_CANVAS, ink)
            val ratio = CrownSaveCodec.contrastRatio(ink, fill)
            assertTrue("Contrast $ratio for #$ink on #$fill should be >= 4.5", ratio >= 4.5)
        }

        val darkSurfaces = listOf(
            UiContrastPalette.SURFACE_HUD,
            UiContrastPalette.SURFACE_ELEVATED,
        )
        for (fill in darkSurfaces) {
            val ink = UiContrastPalette.buttonInkHexForFill(fill)
            assertEquals("Expected light ink on dark fill #$fill", UiContrastPalette.TEXT_PRIMARY, ink)
            val ratio = CrownSaveCodec.contrastRatio(ink, fill)
            assertTrue("Contrast $ratio for #$ink on #$fill should be >= 4.5", ratio >= 4.5)
        }
    }

    @Test
    fun renderersEnforceContrastManagedTextureAndZeroPerFrameAllocations() {
        var dir: File = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }

        val contrastSrc = File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/ui/UiContrastPalette.kt").readText()
        assertFalse(
            "UiContrastPalette must not import libGDX",
            contrastSrc.contains("import com.badlogic.gdx"),
        )

        val vignetteSrc = File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/render/VignetteRenderers.kt").readText()
        assertFalse(
            "STRIKE active button must not restrict dark ink to impactRingActive",
            vignetteSrc.contains("if (strikeActive && engine.impactRingActive) GameUiPalette.BG_CANVAS"),
        )
        assertTrue(
            "STRIKE active button must use BG_CANVAS whenever strikeActive",
            vignetteSrc.contains("val strikeContentColor = if (strikeActive) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY"),
        )
        val renderBodyStart = vignetteSrc.indexOf("fun renderJoust(")
        assertTrue("Expected renderJoust in VignetteRenderers.kt", renderBodyStart >= 0)
        val renderBodies = vignetteSrc.substring(renderBodyStart)
        assertFalse("Render methods must not allocate Color(...)", renderBodies.contains("Color("))
        assertFalse("Render methods must not allocate HitRect(...)", renderBodies.contains("HitRect("))
        assertFalse("Render methods must not use String.format", renderBodies.contains(".format("))

        val mapRendererSrc = File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/render/CampaignMapRenderer.kt").readText()
        val mapRenderStart = mapRendererSrc.indexOf("fun render(")
        assertTrue("Expected render in CampaignMapRenderer.kt", mapRenderStart >= 0)
        val mapRenderBody = mapRendererSrc.substring(mapRenderStart)
        assertFalse("CampaignMapRenderer.render must not allocate Color(...)", mapRenderBody.contains("Color("))
        assertFalse("CampaignMapRenderer.render must not call Color.valueOf(...)", mapRenderBody.contains("Color.valueOf("))
        assertFalse("CampaignMapRenderer.render must not allocate HitRect(...)", mapRenderBody.contains("HitRect("))
        assertFalse("CampaignMapRenderer.render must not allocate a Set via toSet()", mapRenderBody.contains(".toSet()"))

        val pixmapSrc = File(dir, "core/src/main/kotlin/com/happypuppy/crownandlance/render/RealmMapPixmapRenderer.kt").readText()
        assertTrue(
            "RealmMapPixmapRenderer must build a managed PixmapTextureData texture",
            pixmapSrc.contains("PixmapTextureData(pm, null, false, false, true)"),
        )
        assertFalse(
            "RealmMapPixmapRenderer must not call draw(pm) on a managed Texture (throws GdxRuntimeException)",
            pixmapSrc.contains(".draw(pm"),
        )
        assertTrue("RealmMapPixmapRenderer must define invalidateTexture()", pixmapSrc.contains("fun invalidateTexture()"))
        assertFalse("RealmMapPixmapRenderer must not sort keys in computeSignature", pixmapSrc.contains(".sorted()"))
    }

    @Test
    fun realmMapSignatureTracksStateChangesAndInvalidateResetsCacheSafely() {
        val base = CampaignEngine.newCampaign(
            CampaignSetupConfig(
                scale = CampaignScale.QUICK_CROWN,
                difficulty = Difficulty.KNIGHT,
                humanHouses = listOf(HouseId.ASHFORD),
                seed = 42L,
            ),
        )
        val sigA = RealmMapPixmapRenderer.computeMapSignature(base, highContrastBorders = false)
        val sigARepeat = RealmMapPixmapRenderer.computeMapSignature(base, highContrastBorders = false)
        assertEquals(sigA, sigARepeat)

        val sigContrast = RealmMapPixmapRenderer.computeMapSignature(base, highContrastBorders = true)
        assertNotEquals(sigA, sigContrast)

        val nextSeason = if (base.season == Season.WINTER) Season.SPRING else Season.WINTER
        val sigSeason = RealmMapPixmapRenderer.computeMapSignature(base.copy(season = nextSeason), highContrastBorders = false)
        assertNotEquals(sigA, sigSeason)

        val mutatedShires = LinkedHashMap(base.shires)
        val firstShire = mutatedShires.getValue(0)
        val otherOwner = if (firstShire.owner == HouseId.ASHFORD) HouseId.HIGHKEEP else HouseId.ASHFORD
        mutatedShires[0] = firstShire.copy(owner = otherOwner)
        val sigOwner = RealmMapPixmapRenderer.computeMapSignature(base.copy(shires = mutatedShires), highContrastBorders = false)
        assertNotEquals(sigA, sigOwner)

        val renderer = RealmMapPixmapRenderer()
        assertFalse(renderer.hasCachedSignature)
        renderer.invalidateTexture()
        assertFalse(renderer.hasCachedSignature)
    }
}

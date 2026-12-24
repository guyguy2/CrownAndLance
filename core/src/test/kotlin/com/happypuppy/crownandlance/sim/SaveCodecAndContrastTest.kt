package com.happypuppy.crownandlance.sim

import com.happypuppy.crownandlance.AppStoreLinks
import com.happypuppy.crownandlance.ui.StartupSplashController
import com.happypuppy.crownandlance.ui.UiTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
}

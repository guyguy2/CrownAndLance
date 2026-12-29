package com.happypuppy.crownandlance.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.happypuppy.crownandlance.sim.HouseId

/**
 * Pre-sliced articulated sprite rig for Raid corridor duel knights.
 * All [TextureRegion]s reference a single packed `*_rig.png` texture so rendering a full
 * animated knight incurs only one texture bind and zero per-frame allocations.
 */
class KnightWalkRig(
    tex: Texture,
    val baseWidth: Float,
    val baseHeight: Float,
    val facingSign: Float,
    val bodyCenterX: Float,
    val pelvisYup: Float,
    val backHipX: Float,
    val backHipYup: Float,
    val backThighLen: Float,
    val neutralBackThighDeg: Float,
    val neutralBackShinDeg: Float,
    val frontHipX: Float,
    val frontHipYup: Float,
    val frontThighLen: Float,
    val neutralFrontThighDeg: Float,
    val neutralFrontShinDeg: Float,
    val hasBackCape: Boolean,
) {
    private val wInt: Int = baseWidth.toInt()
    private val hInt: Int = baseHeight.toInt()
    private val limbX0: Int = wInt * 2

    val torso: TextureRegion = TextureRegion(tex, 0, 0, wInt, hInt)
    val backCape: TextureRegion = TextureRegion(tex, wInt, 0, wInt, hInt)
    val backThigh: TextureRegion = TextureRegion(tex, limbX0, 0, LIMB_CELL_W, LIMB_CELL_H)
    val backShin: TextureRegion = TextureRegion(tex, limbX0 + LIMB_CELL_W, 0, LIMB_CELL_W, LIMB_CELL_H)
    val frontThigh: TextureRegion = TextureRegion(tex, limbX0, LIMB_CELL_H, LIMB_CELL_W, LIMB_CELL_H)
    val frontShin: TextureRegion = TextureRegion(tex, limbX0 + LIMB_CELL_W, LIMB_CELL_H, LIMB_CELL_W, LIMB_CELL_H)

    companion object {
        const val LIMB_CELL_W = 48
        const val LIMB_CELL_H = 64
        const val LIMB_ORIGIN_X = 24f
        const val LIMB_ORIGIN_Y = 50f // 64 - 14px top pivot
    }
}

/**
 * Centralized asset loader & disposer for all widescreen backdrops, alpha-cut 16-bit sprites,
 * action icon sprites, and the Happy Puppy logo. Call [dispose] from ApplicationAdapter.dispose().
 */
class CrownSprites {
    private val textures = LinkedHashMap<String, Texture>(64)

    val bgTitleKeep: Texture = load("sprites/bg_title_keep.png")
    val bgJoustLists: Texture = load("sprites/bg_joust_lists.png")
    val bgRaidHall: Texture = load("sprites/bg_raid_hall.png")
    val bgSiegeField: Texture = load("sprites/bg_siege_field.png")
    val bgCoronationThrone: Texture = load("sprites/bg_coronation_throne.png")
    val bgBallistaRampart: Texture = load("sprites/bg_ballista_rampart.png")
    val bgFieldBattle: Texture = load("sprites/bg_field_battle.png")
    val bgArcheryGlade: Texture = load("sprites/bg_archery_glade.png")

    val crestBriarwood: Texture = load("sprites/crest_briarwood.png")
    val mapKeepStone: Texture = load("sprites/map_keep_stone.png")
    val mapBannerArmy: Texture = load("sprites/map_banner_army.png")

    val joustKnightPlayer: Texture = load("sprites/joust_knight_player.png")
    val joustKnightRival: Texture = load("sprites/joust_knight_rival.png")
    val joustLanceFirstPerson: Texture = load("sprites/joust_lance_firstperson.png")
    val joustTargetShield: Texture = load("sprites/joust_target_shield.png")
    val joustTargetHelm: Texture = load("sprites/joust_target_helm.png")
    val joustShatterSplinters: Texture = load("sprites/joust_shatter_splinters.png")
    val joustSpurEmblem: Texture = load("sprites/joust_spur_emblem.png")

    val raidHeroIdle: Texture = load("sprites/raid_hero_idle.png")
    val raidHeroSlash: Texture = load("sprites/raid_hero_slash.png")
    val raidHeroParry: Texture = load("sprites/raid_hero_parry.png")
    val raidGuardStance: Texture = load("sprites/raid_guard_stance.png")
    val raidBaronStance: Texture = load("sprites/raid_baron_stance.png")
    val raidHeroIdleRig: KnightWalkRig = KnightWalkRig(
        tex = load("sprites/raid_hero_idle_rig.png"),
        baseWidth = 113f,
        baseHeight = 144f,
        facingSign = 1f,
        bodyCenterX = 42f,
        pelvisYup = 52f,
        backHipX = 28f,
        backHipYup = 48f,
        backThighLen = 22.2f,
        neutralBackThighDeg = -35.8f,
        neutralBackShinDeg = -18.4f,
        frontHipX = 53f,
        frontHipYup = 48f,
        frontThighLen = 18.7f,
        neutralFrontThighDeg = 15.5f,
        neutralFrontShinDeg = 11.3f,
        hasBackCape = false,
    )
    val raidHeroParryRig: KnightWalkRig = KnightWalkRig(
        tex = load("sprites/raid_hero_parry_rig.png"),
        baseWidth = 67f,
        baseHeight = 144f,
        facingSign = 1f,
        bodyCenterX = 36f,
        pelvisYup = 46f,
        backHipX = 22f,
        backHipYup = 42f,
        backThighLen = 15.7f,
        neutralBackThighDeg = -26.6f,
        neutralBackShinDeg = -11.3f,
        frontHipX = 48f,
        frontHipYup = 43f,
        frontThighLen = 15.8f,
        neutralFrontThighDeg = 18.4f,
        neutralFrontShinDeg = 7.4f,
        hasBackCape = true,
    )
    val raidGuardRig: KnightWalkRig = KnightWalkRig(
        tex = load("sprites/raid_guard_rig.png"),
        baseWidth = 91f,
        baseHeight = 144f,
        facingSign = -1f,
        bodyCenterX = 50f,
        pelvisYup = 46f,
        backHipX = 67f,
        backHipYup = 42f,
        backThighLen = 15.7f,
        neutralBackThighDeg = 26.6f,
        neutralBackShinDeg = 11.3f,
        frontHipX = 29f,
        frontHipYup = 41f,
        frontThighLen = 13.2f,
        neutralFrontThighDeg = -8.7f,
        neutralFrontShinDeg = -7.8f,
        hasBackCape = false,
    )
    val raidBaronRig: KnightWalkRig = KnightWalkRig(
        tex = load("sprites/raid_baron_rig.png"),
        baseWidth = 133f,
        baseHeight = 144f,
        facingSign = -1f,
        bodyCenterX = 72f,
        pelvisYup = 50f,
        backHipX = 86f,
        backHipYup = 46f,
        backThighLen = 17.0f,
        neutralBackThighDeg = 28.1f,
        neutralBackShinDeg = 17.8f,
        frontHipX = 53f,
        frontHipYup = 47f,
        frontThighLen = 16.2f,
        neutralFrontThighDeg = -21.8f,
        neutralFrontShinDeg = -7.1f,
        hasBackCape = true,
    )
    val raidChestClosed: Texture = load("sprites/raid_chest_closed.png")
    val raidChestOpen: Texture = load("sprites/raid_chest_open.png")
    val raidCaptiveNoble: Texture = load("sprites/raid_captive_noble.png")

    val siegeCatapultFrame: Texture = load("sprites/siege_catapult_frame.png")
    val siegeCatapultArm: Texture = load("sprites/siege_catapult_arm.png")
    val siegeKeepIntact: Texture = load("sprites/siege_keep_intact.png")
    val siegeKeepBreached: Texture = load("sprites/siege_keep_breached.png")
    val projBoulder: Texture = load("sprites/proj_boulder.png")
    val projFirepot: Texture = load("sprites/proj_firepot.png")

    val ballistaWeapon: Texture = load("sprites/ballista_weapon.png")
    val ballistaRam: Texture = load("sprites/ballista_ram.png")
    val ballistaTower: Texture = load("sprites/ballista_tower.png")
    val archeryTarget: Texture = load("sprites/archery_target.png")

    // Custom 16-bit graphical action & ammunition icon sprites
    val iconAmmoBoulder: Texture = load("sprites/icon_ammo_boulder.png")
    val iconAmmoFirepot: Texture = load("sprites/icon_ammo_firepot.png")
    val iconAmmoBrimstone: Texture = load("sprites/icon_ammo_brimstone.png")
    val iconFireCatapult: Texture = load("sprites/icon_fire_catapult.png")
    val iconBoltHeavy: Texture = load("sprites/icon_bolt_heavy.png")
    val iconBoltPierce: Texture = load("sprites/icon_bolt_pierce.png")
    val iconFireBallista: Texture = load("sprites/icon_fire_ballista.png")
    val iconOrderCharge: Texture = load("sprites/icon_order_charge.png")
    val iconOrderShield: Texture = load("sprites/icon_order_shield.png")
    val iconOrderVolley: Texture = load("sprites/icon_order_volley.png")
    val iconOrderFlank: Texture = load("sprites/icon_order_flank.png")
    val iconActionRallyHorn: Texture = load("sprites/icon_action_rally_horn.png")
    val iconActionBowDraw: Texture = load("sprites/icon_action_bow_draw.png")
    val iconActionLanceStrike: Texture = load("sprites/icon_action_lance_strike.png")
    val iconActionEscapeGate: Texture = load("sprites/icon_action_escape_gate.png")

    val happyPuppyLogo: Texture = load("images/happy_puppy_logo.png")

    private val houseCrests: Map<HouseId, Texture> = mapOf(
        HouseId.ASHFORD to load("sprites/crest_ashford.png"),
        HouseId.HIGHKEEP to load("sprites/crest_highkeep.png"),
        HouseId.THORN to load("sprites/crest_thorn.png"),
        HouseId.IRONHORN to load("sprites/crest_ironhorn.png"),
        HouseId.DREADSTONE to load("sprites/crest_dreadstone.png"),
        HouseId.BLACKFEN to load("sprites/crest_blackfen.png"),
        HouseId.DEVANE to load("sprites/crest_devane.png"),
        HouseId.FROSTFORD to load("sprites/crest_frostford.png"),
    )

    fun crestFor(houseId: HouseId): Texture = houseCrests.getValue(houseId)

    private fun load(path: String): Texture {
        val tex = Texture(Gdx.files.internal(path))
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        textures[path] = tex
        return tex
    }

    fun dispose() {
        for (tex in textures.values) {
            tex.dispose()
        }
        textures.clear()
    }
}

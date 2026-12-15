package com.happypuppy.crownandlance.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.happypuppy.crownandlance.sim.HouseId

/**
 * Centralized asset loader & disposer for all 5 widescreen backdrops, 32 alpha-cut 16-bit sprites,
 * and the Happy Puppy logo. Call [dispose] from ApplicationAdapter.dispose().
 */
class CrownSprites {
    private val textures = LinkedHashMap<String, Texture>(40)

    val bgTitleKeep: Texture = load("sprites/bg_title_keep.png")
    val bgJoustLists: Texture = load("sprites/bg_joust_lists.png")
    val bgRaidHall: Texture = load("sprites/bg_raid_hall.png")
    val bgSiegeField: Texture = load("sprites/bg_siege_field.png")
    val bgCoronationThrone: Texture = load("sprites/bg_coronation_throne.png")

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
    val raidChestClosed: Texture = load("sprites/raid_chest_closed.png")
    val raidChestOpen: Texture = load("sprites/raid_chest_open.png")
    val raidCaptiveNoble: Texture = load("sprites/raid_captive_noble.png")

    val siegeCatapultFrame: Texture = load("sprites/siege_catapult_frame.png")
    val siegeCatapultArm: Texture = load("sprites/siege_catapult_arm.png")
    val siegeKeepIntact: Texture = load("sprites/siege_keep_intact.png")
    val siegeKeepBreached: Texture = load("sprites/siege_keep_breached.png")
    val projBoulder: Texture = load("sprites/proj_boulder.png")
    val projFirepot: Texture = load("sprites/proj_firepot.png")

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

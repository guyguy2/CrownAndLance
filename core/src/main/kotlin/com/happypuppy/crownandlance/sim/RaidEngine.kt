package com.happypuppy.crownandlance.sim

import kotlin.math.abs

enum class DuelHeight {
    HIGH,
    MID,
    LOW,
}

enum class EnemyBehavior {
    IDLE,
    STALK,
    TELEGRAPH,
    STRIKE,
    RECOVER,
    STAGGERED,
}

enum class RaidStage {
    CORRIDOR_DUEL,
    VAULT_LOOTING,
    COMPLETE_ESCAPED,
    COMPLETE_CAUGHT,
}

data class RaidEnemy(
    val name: String,
    var x: Float,
    var hp: Int,
    val maxHp: Int,
    var stamina: Float,
    var behavior: EnemyBehavior = EnemyBehavior.STALK,
    var telegraphHeight: DuelHeight = DuelHeight.MID,
    var stateTimer: Float = 0.6f,
    val isBaronChampion: Boolean = false,
    var velocityX: Float = 0f,
    var walkPhase: Float = 0f,
    var walkBlend: Float = 0f,
)

data class VaultChest(
    val id: Int,
    val x: Float,
    var opened: Boolean = false,
    val goldAmount: Int,
)

class RaidEngine(
    val raiderHouse: HouseId,
    val targetHouse: HouseId,
    val targetHasKeep: Boolean,
    val targetTreasury: Int,
    val season: Season,
    val hasScout: Boolean,
    val vaultGuideActive: Boolean,
    seed: Long = 2026L,
) {
    private val rng = SplitMix64(seed)
    private var accumulator = 0f

    var stage: RaidStage = RaidStage.CORRIDOR_DUEL
        private set

    var heroX: Float = 130f
        private set
    var heroVelocityX: Float = 0f
        private set
    var heroWalkPhase: Float = 0f
        private set
    var heroWalkBlend: Float = 0f
        private set
    var heroHp: Int = 100
        private set
    var heroStamina: Float = 100f
        private set
    var isGuarding: Boolean = false
    var riposteWindowTimer: Float = 0f
        private set
    var heroSlashTimer: Float = 0f
        private set
    var heroSlashHeight: DuelHeight = DuelHeight.MID
        private set

    var alarmElapsed: Float = 0f
        private set
    val alarmLimitSeconds: Float = BASE_ALARM_SECONDS +
        (if (hasScout) BASE_ALARM_SECONDS * 0.15f else 0f) +
        (if (vaultGuideActive) 15f else 0f)

    val enemies: MutableList<RaidEnemy> = mutableListOf(
        RaidEnemy("Guard Captain", x = 390f, hp = 80, maxHp = 80, stamina = 100f),
    ).apply {
        if (targetHasKeep) {
            add(RaidEnemy("Baron Champion", x = 510f, hp = 110, maxHp = 110, stamina = 100f, isBaronChampion = true))
        }
    }
    var activeEnemyIndex: Int = 0
        private set

    val chests: MutableList<VaultChest>
    var captiveNobleRescued: Boolean = false
        private set
    var goldLooted: Int = 0
        private set

    var moveInput: Int = 0 // -1 retreat, 0 hold, +1 advance
    var lastCombatFeedback: String = "Duel the Guard Captain!"
        private set

    init {
        val basePerChest = ((targetTreasury * 0.18f).toInt().coerceIn(5, 16))
        val autumnMult = if (season == Season.AUTUMN) 1.25f else 1f
        val thornMult = if (raiderHouse == HouseId.THORN) 1.25f else 1f
        val chestGold = (basePerChest * autumnMult * thornMult).toInt().coerceAtLeast(5)
        chests = mutableListOf(
            VaultChest(0, 290f, false, chestGold),
            VaultChest(1, 380f, false, chestGold),
            VaultChest(2, 470f, false, chestGold + 2),
        )
    }

    val currentEnemy: RaidEnemy?
        get() = enemies.getOrNull(activeEnemyIndex)?.takeIf { it.hp > 0 }

    val parryWindowSeconds: Float
        get() {
            val base = 0.22f + raiderHouse.swordplay * 0.014f
            return if (raiderHouse == HouseId.THORN) base * 1.25f else base
        }

    val riposteDamageMultiplier: Float
        get() = (1.15f + raiderHouse.swordplay * 0.05f) * 1.8f

    val alarmProgress: Float
        get() = (alarmElapsed / alarmLimitSeconds).coerceIn(0f, 1f)

    fun step(rawDt: Float) {
        if (stage == RaidStage.COMPLETE_ESCAPED || stage == RaidStage.COMPLETE_CAUGHT) return
        val dt = rawDt.coerceIn(0f, 0.05f)
        accumulator += dt
        var substeps = 0
        while (accumulator >= STEP && substeps < 4) {
            fixedTick(STEP)
            accumulator -= STEP
            substeps++
        }
    }

    private fun fixedTick(dt: Float) {
        alarmElapsed += dt
        if (alarmElapsed >= alarmLimitSeconds) {
            stage = RaidStage.COMPLETE_CAUGHT
            goldLooted = 0
            lastCombatFeedback = "Castle bells sound! Caught by the garrison!"
            return
        }

        if (riposteWindowTimer > 0f) riposteWindowTimer = (riposteWindowTimer - dt).coerceAtLeast(0f)
        if (heroSlashTimer > 0f) heroSlashTimer = (heroSlashTimer - dt).coerceAtLeast(0f)

        val enemy = currentEnemy
        val dist = if (enemy != null) abs(enemy.x - heroX) else 999f

        // Hero movement & stamina regeneration
        val prevHeroX = heroX
        val speed = if (isGuarding) 85f else 155f
        if (moveInput != 0) {
            heroX = (heroX + moveInput * speed * dt).coerceIn(48f, CORRIDOR_WIDTH - 48f)
            if (enemy != null && heroX > enemy.x - 46f && stage == RaidStage.CORRIDOR_DUEL) {
                heroX = enemy.x - 46f
            }
        }
        val heroDx = heroX - prevHeroX
        heroVelocityX = if (dt > 0f) heroDx / dt else 0f
        if (abs(heroDx) > 0.001f) {
            heroWalkPhase = RaidWalkKinematics.advancePhase(heroWalkPhase, heroDx)
            heroWalkBlend = RaidWalkKinematics.approachBlend(heroWalkBlend, target = 1f, dt = dt)
        } else {
            heroWalkBlend = RaidWalkKinematics.approachBlend(heroWalkBlend, target = 0f, dt = dt)
        }
        val regenRate = if (dist > 95f) 26f else 11f
        if (!isGuarding) {
            heroStamina = (heroStamina + regenRate * dt).coerceAtMost(100f)
        } else {
            heroStamina = (heroStamina + 4f * dt).coerceAtMost(100f)
        }

        if (stage == RaidStage.CORRIDOR_DUEL && enemy != null) {
            tickEnemy(enemy, dt)
        }
    }

    private fun tickEnemy(enemy: RaidEnemy, dt: Float) {
        val prevEnemyX = enemy.x
        enemy.stateTimer -= dt
        val dist = enemy.x - heroX

        when (enemy.behavior) {
            EnemyBehavior.IDLE -> {
                if (enemy.stateTimer <= 0f) {
                    enemy.behavior = EnemyBehavior.STALK
                    enemy.stateTimer = 0.45f
                }
            }
            EnemyBehavior.STALK -> {
                if (dist > 78f) {
                    enemy.x -= 115f * dt
                } else if (enemy.stateTimer <= 0f) {
                    enemy.behavior = EnemyBehavior.TELEGRAPH
                    enemy.telegraphHeight = DuelHeight.entries[rng.nextInt(DuelHeight.entries.size)]
                    enemy.stateTimer = TELEGRAPH_DURATION
                }
            }
            EnemyBehavior.TELEGRAPH -> {
                if (enemy.stateTimer <= 0f) {
                    enemy.behavior = EnemyBehavior.STRIKE
                    enemy.stateTimer = 0.14f
                    executeEnemyStrike(enemy)
                }
            }
            EnemyBehavior.STRIKE -> {
                if (enemy.stateTimer <= 0f) {
                    enemy.behavior = EnemyBehavior.RECOVER
                    enemy.stateTimer = 0.55f
                }
            }
            EnemyBehavior.RECOVER, EnemyBehavior.STAGGERED -> {
                if (enemy.stateTimer <= 0f) {
                    enemy.behavior = EnemyBehavior.STALK
                    enemy.stateTimer = 0.35f
                }
            }
        }

        val enemyDx = enemy.x - prevEnemyX
        enemy.velocityX = if (dt > 0f) enemyDx / dt else 0f
        if (abs(enemyDx) > 0.001f) {
            enemy.walkPhase = RaidWalkKinematics.advancePhase(enemy.walkPhase, enemyDx)
            enemy.walkBlend = RaidWalkKinematics.approachBlend(enemy.walkBlend, target = 1f, dt = dt)
        } else {
            enemy.walkBlend = RaidWalkKinematics.approachBlend(enemy.walkBlend, target = 0f, dt = dt)
        }
    }

    private fun executeEnemyStrike(enemy: RaidEnemy) {
        if (abs(enemy.x - heroX) > 96f) {
            lastCombatFeedback = "${enemy.name} swings short!"
            return
        }
        val baseDamage = if (enemy.isBaronChampion) 22 else 16
        if (isGuarding && heroStamina >= GUARD_STAMINA_COST) {
            heroStamina = (heroStamina - GUARD_STAMINA_COST).coerceAtLeast(0f)
            val chip = (baseDamage * 0.30f).toInt().coerceAtLeast(2)
            heroHp = (heroHp - chip).coerceAtLeast(0)
            lastCombatFeedback = "Blocked! (-${chip} HP)"
        } else {
            heroHp = (heroHp - baseDamage).coerceAtLeast(0)
            lastCombatFeedback = "Struck by ${enemy.name}! (-${baseDamage} HP)"
        }
        if (heroHp <= 0) {
            stage = RaidStage.COMPLETE_CAUGHT
            goldLooted = 0
        }
    }

    fun attemptDirectionalParry(height: DuelHeight): Boolean {
        val enemy = currentEnemy ?: return false
        if (stage != RaidStage.CORRIDOR_DUEL) return false
        val inTelegraph = enemy.behavior == EnemyBehavior.TELEGRAPH && enemy.stateTimer <= parryWindowSeconds
        if (inTelegraph && enemy.telegraphHeight == height && abs(enemy.x - heroX) <= 105f) {
            enemy.behavior = EnemyBehavior.STAGGERED
            enemy.stateTimer = 0.75f
            enemy.stamina = (enemy.stamina - 35f).coerceAtLeast(0f)
            riposteWindowTimer = RIPOSTE_WINDOW_SECONDS
            lastCombatFeedback = "PARRY! Riposte open!"
            return true
        }
        lastCombatFeedback = "Parry mistimed!"
        return false
    }

    fun performSlash(height: DuelHeight): Boolean {
        if (stage != RaidStage.CORRIDOR_DUEL) return false
        val enemy = currentEnemy ?: return false
        if (heroStamina < SLASH_STAMINA_COST) {
            lastCombatFeedback = "Too winded! Retreat to catch breath."
            return false
        }
        heroStamina -= SLASH_STAMINA_COST
        heroSlashTimer = 0.24f
        heroSlashHeight = height

        // If enemy is mid-telegraph and height matches, also reward directional parry!
        if (enemy.behavior == EnemyBehavior.TELEGRAPH &&
            enemy.stateTimer <= parryWindowSeconds &&
            enemy.telegraphHeight == height &&
            abs(enemy.x - heroX) <= 105f
        ) {
            enemy.behavior = EnemyBehavior.STAGGERED
            enemy.stateTimer = 0.75f
            riposteWindowTimer = RIPOSTE_WINDOW_SECONDS
            lastCombatFeedback = "CLASH PARRY! Riposte ready!"
            return true
        }

        if (abs(enemy.x - heroX) > 105f) {
            lastCombatFeedback = "Out of reach - advance!"
            return false
        }

        val baseDmg = 18 + raiderHouse.swordplay
        val dmg = if (riposteWindowTimer > 0f) {
            riposteWindowTimer = 0f
            (baseDmg * riposteDamageMultiplier).toInt()
        } else if (enemy.behavior == EnemyBehavior.RECOVER || enemy.behavior == EnemyBehavior.STAGGERED) {
            (baseDmg * 1.25f).toInt()
        } else {
            (baseDmg * 0.75f).toInt()
        }

        enemy.hp = (enemy.hp - dmg).coerceAtLeast(0)
        lastCombatFeedback = "Hit ${enemy.name} for $dmg!"

        if (enemy.hp <= 0) {
            if (activeEnemyIndex + 1 < enemies.size) {
                activeEnemyIndex += 1
                lastCombatFeedback = "${enemy.name} falls! ${enemies[activeEnemyIndex].name} charges!"
            } else {
                stage = RaidStage.VAULT_LOOTING
                lastCombatFeedback = "Vault unlocked! Crack the chests and escape!"
            }
        }
        return true
    }

    fun openChest(chestId: Int): Int {
        if (stage != RaidStage.VAULT_LOOTING) return 0
        val chest = chests.firstOrNull { it.id == chestId && !it.opened } ?: return 0
        chest.opened = true
        goldLooted += chest.goldAmount
        lastCombatFeedback = "Looted +${chest.goldAmount}g!"
        return chest.goldAmount
    }

    fun rescueCaptiveNoble(): Boolean {
        if (stage != RaidStage.VAULT_LOOTING || captiveNobleRescued) return false
        captiveNobleRescued = true
        lastCombatFeedback = "Captive noble freed! (+2 Fame, +1 Briarwood Favor)"
        return true
    }

    fun triggerEscape(): Boolean {
        if (stage != RaidStage.VAULT_LOOTING) return false
        stage = RaidStage.COMPLETE_ESCAPED
        lastCombatFeedback = "Escaped into the night with ${goldLooted}g!"
        return true
    }

    companion object {
        const val STEP = 1f / 60f
        const val CORRIDOR_WIDTH = 640f
        const val BASE_ALARM_SECONDS = 45f
        const val TELEGRAPH_DURATION = 0.45f
        const val RIPOSTE_WINDOW_SECONDS = 0.65f
        const val SLASH_STAMINA_COST = 16f
        const val GUARD_STAMINA_COST = 10f
    }
}

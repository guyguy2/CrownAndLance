package com.happypuppy.crownandlance.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.crownandlance.HapticDriver
import com.happypuppy.crownandlance.HapticKind
import com.happypuppy.crownandlance.NoOpHapticDriver
import com.happypuppy.crownandlance.sim.GamePhase
import com.happypuppy.crownandlance.sim.GameSettings
import com.happypuppy.crownandlance.sim.SplitMix64

enum class MusicTrackId(val path: String) {
    TITLE_CORONATION("music/title_coronation.wav"),
    REALM_STRATEGY("music/realm_strategy.wav"),
    JOUST_TOURNEY("music/joust_tourney.wav"),
    RAID_STEALTH("music/raid_stealth.wav"),
    SIEGE_ASSAULT("music/siege_assault.wav"),
}

interface AudioBackend {
    fun loadSound(name: String, path: String): Boolean
    fun playSound(name: String, volume: Float, pitch: Float, pan: Float)
    fun loopSound(name: String, volume: Float): Long
    fun stopLoop(name: String, streamId: Long)
    fun stopAllSounds()
    fun loadMusic(track: MusicTrackId): Boolean
    fun playMusic(track: MusicTrackId, volume: Float)
    fun pauseAllMusic()
    fun nowMs(): Long
    fun dispose()
}

private class GdxAudioBackend : AudioBackend {
    private val sounds = HashMap<String, Sound>(28)
    private val tracks = HashMap<MusicTrackId, Music>(6)
    private var activeTrack: MusicTrackId? = null

    override fun loadSound(name: String, path: String): Boolean {
        val file = Gdx.files.internal(path)
        if (!file.exists()) return false
        sounds[name] = Gdx.audio.newSound(file)
        return true
    }

    override fun playSound(name: String, volume: Float, pitch: Float, pan: Float) {
        val sound = sounds[name] ?: return
        sound.play(volume, pitch.coerceIn(0.5f, 2.0f), pan.coerceIn(-1f, 1f))
    }

    override fun loopSound(name: String, volume: Float): Long {
        val sound = sounds[name] ?: return -1L
        return sound.loop(volume)
    }

    override fun stopLoop(name: String, streamId: Long) {
        val sound = sounds[name] ?: return
        if (streamId >= 0L) {
            sound.stop(streamId)
        } else {
            sound.stop()
        }
    }

    override fun stopAllSounds() {
        for (s in sounds.values) {
            s.stop()
        }
    }

    override fun loadMusic(track: MusicTrackId): Boolean {
        val file = Gdx.files.internal(track.path)
        if (!file.exists()) return false
        tracks[track] = Gdx.audio.newMusic(file).apply { isLooping = true }
        return true
    }

    override fun playMusic(track: MusicTrackId, volume: Float) {
        if (activeTrack != track) {
            activeTrack?.let { prev -> tracks[prev]?.pause() }
            activeTrack = track
        }
        val m = tracks[track] ?: return
        m.volume = volume
        if (!m.isPlaying) {
            m.play()
        }
    }

    override fun pauseAllMusic() {
        for (m in tracks.values) {
            if (m.isPlaying) m.pause()
        }
    }

    override fun nowMs(): Long = TimeUtils.millis()

    override fun dispose() {
        for (s in sounds.values) s.dispose()
        sounds.clear()
        for (m in tracks.values) m.dispose()
        tracks.clear()
        activeTrack = null
    }
}

class CrownAudioController(
    private val hapticDriver: HapticDriver = NoOpHapticDriver,
    private val backend: AudioBackend = GdxAudioBackend(),
) {
    private val rng = SplitMix64(4096L)
    private val loadedSfx = HashSet<String>(30)
    private val lastPlayedMs = HashMap<String, Long>(30)
    private val activeLoops = HashMap<String, Long>(4)

    var soundEnabled: Boolean = true
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) backend.pauseAllMusic()
        }
    var hapticsEnabled: Boolean = true
    var reducedMotion: Boolean = false

    private var trauma = 0f

    fun load() {
        loadedSfx.clear()
        for (name in REQUIRED_SFX) {
            if (backend.loadSound(name, "sfx/$name.wav")) {
                loadedSfx.add(name)
            }
        }
        for (name in MANAGED_LOOPS) {
            if (backend.loadSound(name, "sfx/$name.wav")) {
                loadedSfx.add(name)
            }
        }
        for (track in MusicTrackId.entries) {
            backend.loadMusic(track)
        }
    }

    fun applySettings(settings: GameSettings, systemReducedMotion: Boolean) {
        soundEnabled = settings.soundEnabled
        musicEnabled = settings.musicEnabled
        hapticsEnabled = settings.hapticsEnabled
        reducedMotion = settings.reducedMotion || systemReducedMotion
        if (!soundEnabled) {
            stopLoops()
        }
    }

    fun syncMusicAndLoops(phase: GamePhase, modalOpen: Boolean, splashActive: Boolean, joustCharging: Boolean, raidActive: Boolean) {
        if (splashActive || modalOpen || phase == GamePhase.PAUSED) {
            backend.pauseAllMusic()
            stopLoops()
            return
        }
        if (musicEnabled) {
            val target = when (phase) {
                GamePhase.INTRO, GamePhase.TITLE, GamePhase.CAMPAIGN_SETUP, GamePhase.CORONATION -> MusicTrackId.TITLE_CORONATION
                GamePhase.REALM_MAP, GamePhase.PASS_CURTAIN, GamePhase.TURN_SUMMARY -> MusicTrackId.REALM_STRATEGY
                GamePhase.VIGNETTE_JOUST -> MusicTrackId.JOUST_TOURNEY
                GamePhase.VIGNETTE_RAID -> MusicTrackId.RAID_STEALTH
                GamePhase.VIGNETTE_SIEGE, GamePhase.VIGNETTE_BALLISTA -> MusicTrackId.SIEGE_ASSAULT
                GamePhase.VIGNETTE_BATTLE -> MusicTrackId.JOUST_TOURNEY
                GamePhase.VIGNETTE_ARCHERY -> MusicTrackId.REALM_STRATEGY
                GamePhase.PAUSED -> MusicTrackId.REALM_STRATEGY
            }
            backend.playMusic(target, 0.36f)
        } else {
            backend.pauseAllMusic()
        }

        if (soundEnabled) {
            setLoopState("gallop_loop", (phase == GamePhase.VIGNETTE_JOUST && joustCharging) || phase == GamePhase.VIGNETTE_BATTLE, 0.36f)
            setLoopState("torch_wind_loop", (phase == GamePhase.VIGNETTE_RAID && raidActive) || phase == GamePhase.VIGNETTE_SIEGE || phase == GamePhase.VIGNETTE_BALLISTA, 0.28f)
        } else {
            stopLoops()
        }
    }

    private fun setLoopState(name: String, shouldRun: Boolean, volume: Float) {
        if (name !in loadedSfx) return
        val existing = activeLoops[name]
        if (shouldRun && existing == null) {
            val id = backend.loopSound(name, volume)
            if (id >= 0L) activeLoops[name] = id
        } else if (!shouldRun && existing != null) {
            backend.stopLoop(name, existing)
            activeLoops.remove(name)
        }
    }

    fun stopLoops() {
        for ((name, id) in activeLoops) {
            backend.stopLoop(name, id)
        }
        activeLoops.clear()
    }

    fun stopAll() {
        stopLoops()
        backend.stopAllSounds()
        backend.pauseAllMusic()
    }

    fun playSfx(
        name: String,
        volume: Float = 0.90f,
        cooldownMs: Long = 48L,
        pitchJitter: Float = 0.04f,
        pan: Float = 0f,
    ) {
        if (!soundEnabled || name !in loadedSfx) return
        val now = backend.nowMs()
        val prev = lastPlayedMs[name]
        if (prev != null && now - prev < cooldownMs) return
        lastPlayedMs[name] = now
        val pitch = if (pitchJitter > 0f) {
            (1f + (rng.nextFloat() * 2f - 1f) * pitchJitter).coerceIn(0.5f, 2.0f)
        } else {
            1f
        }
        backend.playSound(name, volume, pitch, pan.coerceIn(-1f, 1f))
    }

    fun playUiClick() {
        playSfx("ui_click", volume = 0.72f, cooldownMs = 45L, pitchJitter = 0.03f)
        haptic(HapticKind.UI_TAP)
    }

    fun haptic(kind: HapticKind) {
        if (hapticsEnabled) {
            hapticDriver.trigger(kind)
        }
    }

    fun addTrauma(amount: Float) {
        if (!reducedMotion) {
            trauma = (trauma + amount).coerceAtMost(1f)
        }
    }

    fun updateShake(dt: Float, outOffset: FloatArray) {
        if (reducedMotion || trauma <= 0.001f) {
            trauma = 0f
            outOffset[0] = 0f
            outOffset[1] = 0f
            return
        }
        val mag = trauma * trauma * 9f
        outOffset[0] = (rng.nextFloat() * 2f - 1f) * mag
        outOffset[1] = (rng.nextFloat() * 2f - 1f) * mag
        trauma = (trauma - dt * 2.5f).coerceAtLeast(0f)
    }

    fun dispose() {
        stopAll()
        loadedSfx.clear()
        backend.dispose()
    }

    companion object {
        val REQUIRED_SFX = listOf(
            "horn_rally",
            "march_drums",
            "gold_coins",
            "keep_built",
            "diplomacy_seal",
            "victory_fanfare",
            "spur_click",
            "lance_couch",
            "shield_shatter",
            "knight_unhorsed",
            "crowd_cheer",
            "sword_swing",
            "sword_parry_clang",
            "sword_hit_flesh",
            "guard_fall",
            "chest_unlock",
            "alarm_bell",
            "catapult_creak",
            "catapult_loose",
            "boulder_wall_crash",
            "firepot_whoosh",
            "wall_collapse",
            "ballista_loose",
            "ballista_hit",
            "bow_draw",
            "arrow_loose",
            "arrow_hit",
            "battle_charge",
            "ui_click",
        )

        val MANAGED_LOOPS = listOf(
            "gallop_loop",
            "torch_wind_loop",
        )
    }
}

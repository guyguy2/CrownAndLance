#!/usr/bin/env python3
"""
Synthesizes original 16-bit medieval music tracks (-6.0 dB peak),
22 foley SFX (-0.7 dB peak), and 2 managed loops (-4.0 dB peak)
as 22050 Hz 16-bit mono PCM .wav files for Crown & Lance.
"""

import math
import os
import struct
import wave
import numpy as np

SR = 22050
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "music")

os.makedirs(SFX_DIR, exist_ok=True)
os.makedirs(MUSIC_DIR, exist_ok=True)

RNG = np.random.default_rng(1149)


def write_wav(path: str, samples: np.ndarray, target_peak_db: float):
    peak = float(np.max(np.abs(samples)))
    if peak > 1e-8:
        target_amp = 10.0 ** (target_peak_db / 20.0)
        samples = samples * (target_amp / peak)
    pcm = np.clip(samples * 32767.0, -32768, 32767).astype(np.int16)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def midi_to_hz(note: int) -> float:
    return 440.0 * (2.0 ** ((note - 69) / 12.0))


def synth_brass(freq: float, dur: float, attack: float = 0.03) -> np.ndarray:
    n = int(SR * dur)
    t = np.arange(n) / SR
    mod = np.sin(2 * math.pi * freq * 2.0 * t) * (1.8 * np.exp(-3.5 * t) + 0.6)
    sig = np.sin(2 * math.pi * freq * t + mod) + 0.45 * np.sin(2 * math.pi * freq * 2.0 * t)
    env = np.minimum(1.0, t / max(0.004, attack)) * np.exp(-2.2 * np.maximum(0.0, t - dur * 0.35))
    fade = np.minimum(1.0, (dur - t) / 0.03)
    return sig * env * np.clip(fade, 0.0, 1.0)


def synth_lute(freq: float, dur: float) -> np.ndarray:
    n = int(SR * dur)
    t = np.arange(n) / SR
    sig = (
        np.sin(2 * math.pi * freq * t)
        + 0.50 * np.sin(2 * math.pi * freq * 2.0 * t) * np.exp(-6.0 * t)
        + 0.25 * np.sin(2 * math.pi * freq * 3.0 * t) * np.exp(-10.0 * t)
    )
    env = np.minimum(1.0, t / 0.005) * np.exp(-4.5 * t)
    return sig * env


def synth_drum(freq: float, dur: float, snare: bool = False) -> np.ndarray:
    n = int(SR * dur)
    t = np.arange(n) / SR
    f_env = freq * (1.0 + 1.4 * np.exp(-24.0 * t))
    phase = 2 * math.pi * np.cumsum(f_env) / SR
    body = np.sin(phase) * np.exp(-12.0 * t)
    if snare:
        noise = RNG.uniform(-1.0, 1.0, n) * np.exp(-18.0 * t)
        return 0.45 * body + 0.55 * noise
    return body


def render_track(bpm: float, length_beats: int, voice_events, drum_events=None) -> np.ndarray:
    beat_sec = 60.0 / bpm
    total_n = int(SR * length_beats * beat_sec)
    buf = np.zeros(total_n, dtype=np.float64)
    for beat, midi, dur_beats, kind, gain in voice_events:
        idx = int(beat * beat_sec * SR)
        dur = dur_beats * beat_sec
        hz = midi_to_hz(midi)
        if kind == "brass":
            note = synth_brass(hz, dur) * gain
        else:
            note = synth_lute(hz, dur) * gain
        end = min(total_n, idx + len(note))
        if idx < total_n:
            buf[idx:end] += note[: end - idx]
    if drum_events:
        for beat, kind, gain in drum_events:
            idx = int(beat * beat_sec * SR)
            hit = synth_drum(72.0 if kind == "kick" else 160.0, 0.18, snare=(kind == "snare")) * gain
            end = min(total_n, idx + len(hit))
            if idx < total_n:
                buf[idx:end] += hit[: end - idx]
    # Seamless loop crossfade tail
    xf = min(int(SR * 0.05), total_n // 10)
    buf[:xf] *= np.linspace(0.0, 1.0, xf)
    buf[-xf:] *= np.linspace(1.0, 0.0, xf)
    return buf


def generate_music():
    # 1. title_coronation.wav (D Dorian royal fanfare, 16 beats)
    lead = [
        (0.0, 62, 1.5, "brass", 0.7), (1.5, 69, 0.5, "brass", 0.6), (2.0, 67, 1.0, "brass", 0.65), (3.0, 65, 1.0, "brass", 0.65),
        (4.0, 64, 1.5, "brass", 0.7), (5.5, 62, 0.5, "brass", 0.6), (6.0, 60, 1.5, "brass", 0.7), (7.5, 62, 0.5, "brass", 0.6),
        (8.0, 69, 1.5, "brass", 0.75), (9.5, 72, 0.5, "brass", 0.7), (10.0, 74, 1.5, "brass", 0.8), (11.5, 72, 0.5, "brass", 0.7),
        (12.0, 69, 1.0, "brass", 0.7), (13.0, 67, 1.0, "brass", 0.65), (14.0, 62, 2.0, "brass", 0.75),
    ]
    arp = [(b * 0.5, 50 + ((b * 3) % 12), 0.7, "lute", 0.35) for b in range(32)]
    drums = [(b * 1.0, "kick" if b % 2 == 0 else "snare", 0.45) for b in range(16)]
    write_wav(os.path.join(MUSIC_DIR, "title_coronation.wav"), render_track(108, 16, lead + arp, drums), -6.0)

    # 2. realm_strategy.wav (Warm medieval lute & flute underscore, 16 beats)
    mel = [
        (0.0, 62, 1.5, "lute", 0.65), (1.5, 65, 0.5, "lute", 0.55), (2.0, 69, 1.5, "lute", 0.7), (3.5, 67, 0.5, "lute", 0.55),
        (4.0, 65, 1.0, "lute", 0.65), (5.0, 64, 1.0, "lute", 0.6), (6.0, 62, 2.0, "lute", 0.65),
        (8.0, 60, 1.5, "lute", 0.65), (9.5, 64, 0.5, "lute", 0.55), (10.0, 67, 1.5, "lute", 0.7), (11.5, 65, 0.5, "lute", 0.55),
        (12.0, 64, 1.0, "lute", 0.65), (13.0, 60, 1.0, "lute", 0.6), (14.0, 62, 2.0, "lute", 0.7),
    ]
    bass = [(b * 2.0, 50 if (b % 4) < 2 else 48, 1.8, "lute", 0.45) for b in range(8)]
    write_wav(os.path.join(MUSIC_DIR, "realm_strategy.wav"), render_track(92, 16, mel + bass), -6.0)

    # 3. joust_tourney.wav (Bright trumpet & snare march, 16 beats)
    joust_mel = [
        (0.0, 67, 0.75, "brass", 0.7), (0.75, 67, 0.25, "brass", 0.65), (1.0, 72, 1.0, "brass", 0.75), (2.0, 74, 1.0, "brass", 0.75), (3.0, 76, 1.0, "brass", 0.8),
        (4.0, 74, 1.0, "brass", 0.7), (5.0, 72, 1.0, "brass", 0.7), (6.0, 71, 1.0, "brass", 0.7), (7.0, 67, 1.0, "brass", 0.65),
        (8.0, 69, 1.0, "brass", 0.7), (9.0, 72, 1.0, "brass", 0.75), (10.0, 76, 1.0, "brass", 0.8), (11.0, 79, 1.0, "brass", 0.85),
        (12.0, 76, 1.0, "brass", 0.75), (13.0, 74, 1.0, "brass", 0.7), (14.0, 72, 2.0, "brass", 0.8),
    ]
    joust_drums = [(b * 0.5, "kick" if b % 4 == 0 else "snare", 0.48 if b % 2 == 0 else 0.25) for b in range(32)]
    write_wav(os.path.join(MUSIC_DIR, "joust_tourney.wav"), render_track(128, 16, joust_mel, joust_drums), -6.0)

    # 4. raid_stealth.wav (Tense minor pizzicato & low bass pulse, 16 beats)
    raid_notes = [(b * 0.5, [45, 48, 52, 53, 52, 48, 45, 44][b % 8], 0.42, "lute", 0.55) for b in range(32)]
    raid_top = [(b * 2.0 + 0.5, [69, 72, 68, 69][b % 4], 0.6, "lute", 0.45) for b in range(8)]
    raid_drums = [(b * 1.0, "kick", 0.35) for b in range(16)]
    write_wav(os.path.join(MUSIC_DIR, "raid_stealth.wav"), render_track(112, 16, raid_notes + raid_top, raid_drums), -6.0)

    # 5. siege_assault.wav (Heavy war-drums & low brass, 16 beats)
    siege_brass = [
        (0.0, 50, 2.0, "brass", 0.8), (2.0, 53, 2.0, "brass", 0.75),
        (4.0, 52, 2.0, "brass", 0.75), (6.0, 49, 2.0, "brass", 0.75),
        (8.0, 50, 1.5, "brass", 0.8), (9.5, 57, 0.5, "brass", 0.75), (10.0, 55, 2.0, "brass", 0.8),
        (12.0, 53, 2.0, "brass", 0.75), (14.0, 50, 2.0, "brass", 0.85),
    ]
    siege_drums = [(b * 0.5, "kick" if b % 2 == 0 else "snare", 0.65 if b % 4 == 0 else 0.35) for b in range(32)]
    write_wav(os.path.join(MUSIC_DIR, "siege_assault.wav"), render_track(96, 16, siege_brass, siege_drums), -6.0)


def sfx_sweep(f0: float, f1: float, dur: float, noise_mix: float = 0.0) -> np.ndarray:
    n = int(SR * dur)
    t = np.arange(n) / SR
    freqs = np.linspace(f0, f1, n)
    phase = 2 * math.pi * np.cumsum(freqs) / SR
    tone = np.sin(phase) + 0.35 * np.sin(2.0 * phase)
    if noise_mix > 0.0:
        tone = (1.0 - noise_mix) * tone + noise_mix * RNG.uniform(-1.0, 1.0, n)
    env = np.minimum(1.0, t / 0.008) * np.exp(-5.0 * t / max(0.05, dur))
    return tone * env


def sfx_chord(notes, dur: float, kind: str = "brass") -> np.ndarray:
    n = int(SR * dur)
    out = np.zeros(n, dtype=np.float64)
    step = dur / max(1, len(notes))
    for i, m in enumerate(notes):
        idx = int(i * step * 0.65 * SR)
        sig = synth_brass(midi_to_hz(m), dur - i * step * 0.4) if kind == "brass" else synth_lute(midi_to_hz(m), dur)
        end = min(n, idx + len(sig))
        if idx < n:
            out[idx:end] += sig[: end - idx]
    return out


def generate_sfx_and_loops():
    # Strategic & Heraldry (6) + ui_click
    write_wav(os.path.join(SFX_DIR, "horn_rally.wav"), sfx_chord([57, 62, 69], 0.55, "brass"), -0.7)
    write_wav(os.path.join(SFX_DIR, "march_drums.wav"), np.concatenate([synth_drum(90, 0.14, True), synth_drum(85, 0.14, False), synth_drum(95, 0.22, True)]), -0.7)
    write_wav(os.path.join(SFX_DIR, "gold_coins.wav"), sfx_chord([79, 83, 86, 91], 0.32, "lute"), -0.7)
    write_wav(os.path.join(SFX_DIR, "keep_built.wav"), sfx_sweep(140, 65, 0.36, 0.35) + 0.5 * sfx_chord([55, 62], 0.36, "brass"), -0.7)
    write_wav(os.path.join(SFX_DIR, "diplomacy_seal.wav"), sfx_chord([62, 66, 69, 74], 0.42, "lute"), -0.7)
    write_wav(os.path.join(SFX_DIR, "victory_fanfare.wav"), sfx_chord([62, 66, 69, 74, 78], 0.85, "brass"), -0.7)

    # Grand Joust (5)
    write_wav(os.path.join(SFX_DIR, "spur_click.wav"), sfx_sweep(950, 420, 0.08, 0.2), -0.7)
    write_wav(os.path.join(SFX_DIR, "lance_couch.wav"), sfx_sweep(220, 520, 0.18, 0.25), -0.7)
    write_wav(os.path.join(SFX_DIR, "shield_shatter.wav"), sfx_sweep(500, 110, 0.34, 0.65), -0.7)
    write_wav(os.path.join(SFX_DIR, "knight_unhorsed.wav"), sfx_sweep(260, 75, 0.48, 0.55) + 0.4 * sfx_chord([62, 69, 74], 0.48, "brass"), -0.7)
    t_crowd = np.arange(int(SR * 0.55)) / SR
    crowd = RNG.uniform(-1.0, 1.0, len(t_crowd)) * (0.4 + 0.6 * np.sin(math.pi * t_crowd / 0.55))
    write_wav(os.path.join(SFX_DIR, "crowd_cheer.wav"), crowd * 0.6 + 0.4 * sfx_chord([67, 71, 74], 0.55, "brass"), -0.7)

    # Castle Raid (6)
    write_wav(os.path.join(SFX_DIR, "sword_swing.wav"), sfx_sweep(680, 190, 0.14, 0.72), -0.7)
    t_parry = np.arange(int(SR * 0.28)) / SR
    parry = (np.sin(2 * math.pi * 1680 * t_parry) + 0.7 * np.sin(2 * math.pi * 2520 * t_parry)) * np.exp(-14.0 * t_parry)
    write_wav(os.path.join(SFX_DIR, "sword_parry_clang.wav"), parry + 0.2 * RNG.uniform(-1, 1, len(t_parry)) * np.exp(-30 * t_parry), -0.7)
    write_wav(os.path.join(SFX_DIR, "sword_hit_flesh.wav"), sfx_sweep(210, 70, 0.18, 0.50), -0.7)
    write_wav(os.path.join(SFX_DIR, "guard_fall.wav"), sfx_sweep(180, 58, 0.34, 0.45), -0.7)
    write_wav(os.path.join(SFX_DIR, "chest_unlock.wav"), sfx_chord([72, 76, 79, 84], 0.35, "lute"), -0.7)
    t_bell = np.arange(int(SR * 0.45)) / SR
    bell = (np.sin(2 * math.pi * 784 * t_bell) + 0.6 * np.sin(2 * math.pi * 1175 * t_bell) + 0.4 * np.sin(2 * math.pi * 1568 * t_bell)) * np.exp(-6.5 * t_bell)
    write_wav(os.path.join(SFX_DIR, "alarm_bell.wav"), bell, -0.7)

    # Fortress Siege (5)
    write_wav(os.path.join(SFX_DIR, "catapult_creak.wav"), sfx_sweep(140, 290, 0.26, 0.35), -0.7)
    write_wav(os.path.join(SFX_DIR, "catapult_loose.wav"), sfx_sweep(340, 120, 0.24, 0.45), -0.7)
    write_wav(os.path.join(SFX_DIR, "boulder_wall_crash.wav"), sfx_sweep(150, 42, 0.44, 0.65), -0.7)
    write_wav(os.path.join(SFX_DIR, "firepot_whoosh.wav"), sfx_sweep(420, 140, 0.38, 0.78), -0.7)
    write_wav(os.path.join(SFX_DIR, "wall_collapse.wav"), sfx_sweep(120, 38, 0.62, 0.75), -0.7)

    # Ballista Attack, Field Battle & Royal Archery (6)
    write_wav(os.path.join(SFX_DIR, "ballista_loose.wav"), sfx_sweep(560, 145, 0.19, 0.38) + 0.35 * synth_drum(130, 0.19, True), -0.7)
    write_wav(os.path.join(SFX_DIR, "ballista_hit.wav"), sfx_sweep(290, 68, 0.26, 0.62), -0.7)
    write_wav(os.path.join(SFX_DIR, "bow_draw.wav"), sfx_sweep(210, 380, 0.22, 0.28), -0.7)
    write_wav(os.path.join(SFX_DIR, "arrow_loose.wav"), sfx_sweep(880, 310, 0.13, 0.55), -0.7)
    write_wav(os.path.join(SFX_DIR, "arrow_hit.wav"), sfx_sweep(320, 110, 0.11, 0.42), -0.7)
    write_wav(os.path.join(SFX_DIR, "battle_charge.wav"), sfx_chord([57, 64, 69, 76], 0.52, "brass"), -0.7)

    # UI tap (bonus helper for crisp UI feedback)
    write_wav(os.path.join(SFX_DIR, "ui_click.wav"), sfx_sweep(620, 420, 0.055, 0.1), -0.7)

    # 2 Managed Loops (-4.0 dB peak)
    # gallop_loop.wav (3-beat hoof cadence)
    gallop = np.zeros(int(SR * 0.60), dtype=np.float64)
    for offset in (0.04, 0.17, 0.30):
        idx = int(offset * SR)
        hit = synth_drum(115, 0.09, snare=True)
        gallop[idx : idx + len(hit)] += hit
    write_wav(os.path.join(SFX_DIR, "gallop_loop.wav"), gallop, -4.0)

    # torch_wind_loop.wav (low ambient wind + subtle crackle)
    n_wind = int(SR * 1.6)
    t_w = np.arange(n_wind) / SR
    noise = RNG.uniform(-1.0, 1.0, n_wind)
    smooth = np.convolve(noise, np.ones(18) / 18.0, mode="same")
    mod = 0.65 + 0.35 * np.sin(2 * math.pi * t_w / 1.6)
    write_wav(os.path.join(SFX_DIR, "torch_wind_loop.wav"), smooth * mod, -4.0)


if __name__ == "__main__":
    generate_music()
    generate_sfx_and_loops()
    print("Generated audio into:", MUSIC_DIR, "and", SFX_DIR)

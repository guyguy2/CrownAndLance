#!/usr/bin/env python3
"""
Alpha-cuts #FF00FF magenta backgrounds (perimeter BFS + enclosed interior cutout pass + 2px despill),
resizes backdrops to 1024x576 (0.72x brightness + vignette) and sprites to target heights,
and composites a dark checkerboard (#1C1412 / #2C201C) contact sheet for visual QA.
"""

import glob
import math
import os
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/b898a8b5-9ad3-4658-9b36-dc85636d8dd0"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
CONTACT_PATH = os.path.join(ART_DIR, "scratch", "sprite_contact_sheet.png")

os.makedirs(OUT_DIR, exist_ok=True)
os.makedirs(os.path.dirname(CONTACT_PATH), exist_ok=True)

BACKDROPS = [
    "bg_title_keep",
    "bg_joust_lists",
    "bg_raid_hall",
    "bg_siege_field",
    "bg_coronation_throne",
]

SPRITES = {
    "crest_ashford": 64,
    "crest_highkeep": 64,
    "crest_thorn": 64,
    "crest_ironhorn": 64,
    "crest_dreadstone": 64,
    "crest_blackfen": 64,
    "crest_devane": 64,
    "crest_frostford": 64,
    "crest_briarwood": 64,
    "map_keep_stone": 48,
    "map_banner_army": 44,
    "joust_knight_player": 152,
    "joust_knight_rival": 152,
    "joust_lance_firstperson": 110,
    "joust_target_shield": 96,
    "joust_target_helm": 76,
    "joust_shatter_splinters": 64,
    "joust_spur_emblem": 48,
    "raid_hero_idle": 144,
    "raid_hero_slash": 144,
    "raid_hero_parry": 144,
    "raid_guard_stance": 144,
    "raid_baron_stance": 144,
    "raid_chest_closed": 56,
    "raid_chest_open": 56,
    "raid_captive_noble": 128,
    "siege_catapult_frame": 128,
    "siege_catapult_arm": 96,
    "siege_keep_intact": 220,
    "siege_keep_breached": 220,
    "proj_boulder": 28,
    "proj_firepot": 28,
}


def find_latest(name: str) -> str:
    matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.jpg")))
    if not matches:
        matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}.jpg")))
    if not matches:
        matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}*.png")))
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name}")
    return matches[-1]


def process_backdrop(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.72)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.30 * (nx * nx * 0.55 + ny * ny * 0.45), 0.55, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(name: str, target_h: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q = deque()

    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    # Enclosed interior pure-magenta pass
    r_ch, g_ch, b_ch = arr[:, :, 0].astype(np.int16), arr[:, :, 1].astype(np.int16), arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    # 2-pixel edge despill
    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if out.height > 0:
        nw = max(1, int(round(out.width * (target_h / float(out.height)))))
        out = out.resize((nw, target_h), Image.Resampling.LANCZOS)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def build_contact_sheet(bgs, sprites):
    cols = 6
    cell_w, cell_h = 220, 180
    total = len(bgs) + len(sprites)
    rows = (total + cols - 1) // cols
    sheet = Image.new("RGB", (cols * cell_w, rows * cell_h), (28, 20, 18))
    draw = ImageDraw.Draw(sheet)

    # Dark checkerboard across sheet
    sq = 16
    for y in range(0, sheet.height, sq):
        for x in range(0, sheet.width, sq):
            c = (28, 20, 18) if ((x // sq + y // sq) % 2 == 0) else (44, 32, 28)
            draw.rectangle([x, y, x + sq - 1, y + sq - 1], fill=c)

    items = [(n, im.resize((196, 110))) for n, im in bgs] + list(sprites)
    for idx, (name, im) in enumerate(items):
        r, c = divmod(idx, cols)
        x0, y0 = c * cell_w, r * cell_h
        # Fit inside 200x140
        scale = min(196.0 / max(1, im.width), 136.0 / max(1, im.height))
        rw = max(1, int(im.width * scale))
        rh = max(1, int(im.height * scale))
        thumb = im.resize((rw, rh), Image.Resampling.NEAREST if rh <= 64 else Image.Resampling.LANCZOS)
        px = x0 + (cell_w - rw) // 2
        py = y0 + (148 - rh) // 2
        if thumb.mode == "RGBA":
            sheet.paste(thumb, (px, py), thumb)
        else:
            sheet.paste(thumb, (px, py))
        draw.text((x0 + 8, y0 + 154), name[:28], fill=(248, 250, 252))
    sheet.save(CONTACT_PATH, optimize=True)
    print("Saved contact sheet:", CONTACT_PATH)


def main():
    bgs = []
    for name in BACKDROPS:
        try:
            bgs.append((name, process_backdrop(name)))
        except FileNotFoundError as e:
            print("SKIP:", e)
    sprites = []
    for name, h in SPRITES.items():
        try:
            sprites.append((name, process_sprite(name, h)))
        except FileNotFoundError as e:
            print("SKIP:", e)
    build_contact_sheet(bgs, sprites)
    print(f"Processed {len(bgs)} backdrops and {len(sprites)} sprites.")


if __name__ == "__main__":
    main()

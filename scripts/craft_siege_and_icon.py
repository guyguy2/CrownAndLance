#!/usr/bin/env python3
"""
Derives a crisp 16-bit pixel-art siege_keep_breached.png directly from siege_keep_intact.png
using its own masonry pixels for jagged stone fractures, rubble blocks, soot charring,
and subtle pixel-art embers, plus renders AppIcon-1024.png for iOS Assets.xcassets.
"""

import os
import numpy as np
from PIL import Image, ImageDraw

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SPRITES_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
IOS_ICON_PATH = os.path.join(REPO_ROOT, "ios", "data", "Assets.xcassets", "AppIcon.appiconset", "AppIcon-1024.png")


def build_breached_keep():
    intact_path = os.path.join(SPRITES_DIR, "siege_keep_intact.png")
    img = Image.open(intact_path).convert("RGBA")
    arr = np.array(img, dtype=np.uint8)
    orig = arr.copy()
    h, w, _ = arr.shape
    rng = np.random.default_rng(1149)

    # 1. Carve block-stepped craters into left wall (x: 10%..40%) & gatehouse (x: 42%..63%)
    # Step width 5px gives crisp medieval masonry block ledges instead of 1px spikes
    for bx in range(0, w, 5):
        nx = (bx + 2) / float(w)
        if 0.10 <= nx <= 0.41:
            t = (nx - 0.255) / 0.155
            cut_y = int((0.77 - 0.24 * (t * t) + rng.uniform(-0.02, 0.02)) * h)
        elif 0.42 <= nx <= 0.63:
            t = (nx - 0.52) / 0.11
            cut_y = int((0.68 - 0.16 * (t * t) + rng.uniform(-0.02, 0.02)) * h)
        else:
            continue
        for x in range(bx, min(w, bx + 5)):
            for y in range(0, min(h, cut_y)):
                arr[y, x] = (0, 0, 0, 0)
            for ey in range(max(0, cut_y), min(h, cut_y + 2)):
                if arr[ey, x, 3] > 0:
                    arr[ey, x, :3] = (32, 32, 38)

    # Remove any small detached floating flag/stone islands in the breach region
    from collections import deque
    visited = np.zeros((h, w), dtype=bool)
    for sy in range(h):
        for sx in range(w):
            if arr[sy, sx, 3] > 0 and not visited[sy, sx]:
                comp = []
                q = deque([(sy, sx)])
                visited[sy, sx] = True
                while q:
                    cy, cx = q.popleft()
                    comp.append((cy, cx))
                    for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                        ny, nx2 = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx2 < w and not visited[ny, nx2] and arr[ny, nx2, 3] > 0:
                            visited[ny, nx2] = True
                            q.append((ny, nx2))
                if len(comp) < 80:
                    for cy, cx in comp:
                        arr[cy, cx] = (0, 0, 0, 0)

    # 2. Add subtle radial soot charring around the two breaches
    for y in range(h):
        for x in range(w):
            if arr[y, x, 3] == 0:
                continue
            nx = x / float(w)
            ny = y / float(h)
            d1 = np.hypot((nx - 0.26) * 1.4, (ny - 0.72) * 1.8)
            d2 = np.hypot((nx - 0.52) * 1.6, (ny - 0.66) * 1.8)
            d = min(d1, d2)
            if d < 0.28:
                char = 0.52 + 0.48 * (d / 0.28)
                arr[y, x, 0] = int(arr[y, x, 0] * char)
                arr[y, x, 1] = int(arr[y, x, 1] * char * 0.94)
                arr[y, x, 2] = int(arr[y, x, 2] * char * 0.90)

    # 3. Scatter genuine sampled masonry stone chunks at the breach base (2x2..5x4 pixel blocks)
    stone_samples = []
    for sy in range(int(h * 0.65), int(h * 0.90)):
        for sx in range(int(w * 0.70), int(w * 0.88)):
            if orig[sy, sx, 3] > 200:
                stone_samples.append(tuple(int(c) for c in orig[sy, sx, :3]))

    for _ in range(55):
        bx = int(rng.uniform(0.11, 0.60) * w)
        by = int(rng.uniform(0.75, 0.95) * h)
        bw = int(rng.integers(3, 7))
        bh = int(rng.integers(2, 5))
        col = stone_samples[int(rng.integers(0, len(stone_samples)))]
        dark = (max(16, col[0] // 2), max(16, col[1] // 2), max(20, col[2] // 2), 255)
        fill = (col[0], col[1], col[2], 255)
        for dy in range(-1, bh + 1):
            for dx in range(-1, bw + 1):
                px, py = bx + dx, by + dy
                if 0 <= px < w and 0 <= py < h:
                    if dx == -1 or dx == bw or dy == -1 or dy == bh:
                        arr[py, px] = dark
                    else:
                        arr[py, px] = fill

    # 4. Tiny 16-bit ember pixels in the rubble
    for _ in range(18):
        ex = int(rng.uniform(0.16, 0.56) * w)
        ey = int(rng.uniform(0.74, 0.90) * h)
        if 0 <= ex < w - 1 and 0 <= ey < h - 1:
            arr[ey, ex] = (245, 158, 11, 255)
            arr[ey, ex + 1] = (234, 88, 12, 255)

    out = Image.fromarray(arr, mode="RGBA")
    out.save(os.path.join(SPRITES_DIR, "siege_keep_breached.png"), optimize=True)
    print("Crafted crisp pixel-art siege_keep_breached.png")


def build_ios_app_icon():
    size = 1024
    img = Image.new("RGB", (size, size), (11, 16, 32))
    draw = ImageDraw.Draw(img)
    draw.ellipse([96, 96, 928, 928], fill=(17, 24, 44), outline=(43, 58, 92), width=12)

    draw.line([(250, 770), (770, 250)], fill=(148, 163, 184), width=42)
    draw.line([(770, 770), (250, 250)], fill=(148, 163, 184), width=42)
    draw.polygon([(745, 220), (830, 190), (800, 275)], fill=(34, 211, 238))
    draw.polygon([(279, 220), (194, 190), (224, 275)], fill=(34, 211, 238))

    draw.polygon(
        [(360, 380), (664, 380), (664, 575), (512, 745), (360, 575)],
        fill=(24, 34, 61),
        outline=(245, 158, 11),
        width=20,
    )
    draw.polygon(
        [(348, 355), (380, 220), (455, 295), (512, 190), (569, 295), (644, 220), (676, 355)],
        fill=(245, 158, 11),
    )
    draw.polygon([(512, 465), (572, 535), (512, 625), (452, 535)], fill=(34, 211, 238))

    os.makedirs(os.path.dirname(IOS_ICON_PATH), exist_ok=True)
    img.save(IOS_ICON_PATH, optimize=True)


if __name__ == "__main__":
    build_breached_keep()
    build_ios_app_icon()

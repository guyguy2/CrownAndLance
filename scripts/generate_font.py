#!/usr/bin/env python3
"""Offline Pillow BMFont generator for Crown & Lance (`arcade_ui.fnt` + `arcade_ui.png`).

Generates a crisp 1024x1024 RGBA white glyph sheet (64px Inter Bold) covering ASCII 32..126
with tight vertical/horizontal glyph bounds (accurate libGDX capHeight & vertical centering)
and uniform tabular digit advances ('0'..'9') so HUD counters never jitter.
"""

from __future__ import annotations

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT_DIR = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT_DIR / "app" / "src" / "main" / "assets" / "fonts"
INTER_FONT = Path("/Users/guy/dev/android/android-hub/templates/ui-kit/fonts/inter_variable.ttf")
ATLAS_SIZE = 1024
FONT_SIZE = 64
PAD = 6


def load_bold_font() -> ImageFont.FreeTypeFont:
    if INTER_FONT.exists():
        font = ImageFont.truetype(str(INTER_FONT), size=FONT_SIZE)
        try:
            axes = font.get_variation_axes()
            coords = []
            for ax in axes:
                name = ax.get("name", b"")
                if isinstance(name, bytes):
                    name = name.decode("utf-8", errors="ignore")
                if "weight" in name.lower() or "wght" in name.lower():
                    coords.append(700)
                elif "optical" in name.lower() or "opsz" in name.lower():
                    coords.append(min(max(FONT_SIZE, ax["minimum"]), ax["maximum"]))
                else:
                    coords.append(ax["default"])
            if coords:
                font.set_variation_by_axes(coords)
        except Exception:
            pass
        return font
    return ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", size=FONT_SIZE)


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    font = load_bold_font()
    ascent, descent = font.getmetrics()
    line_height = ascent + descent + 4
    base_line = ascent

    atlas = Image.new("RGBA", (ATLAS_SIZE, ATLAS_SIZE), (255, 255, 255, 0))

    digit_adv = max(int(round(font.getlength(str(d)))) + 2 for d in range(10))

    # Render each glyph into a scratch canvas first and tight-crop to exact alpha bounds
    # so BMFont height/yoffset match actual ink (critical for libGDX capHeight & centering).
    scratch_w = FONT_SIZE * 2
    scratch_h = line_height + 24
    origin_x = 16
    origin_y = 8

    entries = []
    cx = PAD
    cy = PAD
    row_h = 0

    for code in range(32, 127):
        ch = chr(code)
        is_digit = 48 <= code <= 57
        raw_adv = digit_adv if is_digit else max(14, int(round(font.getlength(ch))) + 2)

        if ch == " ":
            entries.append((code, 0, 0, 0, 0, 0, 0, raw_adv))
            continue

        scratch = Image.new("RGBA", (scratch_w, scratch_h), (255, 255, 255, 0))
        sdraw = ImageDraw.Draw(scratch)
        if is_digit:
            ch_w = font.getlength(ch)
            dx = origin_x + (digit_adv - ch_w) * 0.5
        else:
            dx = origin_x
        sdraw.text((dx, origin_y), ch, font=font, fill=(255, 255, 255, 255))

        bbox = scratch.getbbox()
        if bbox is None:
            entries.append((code, 0, 0, 0, 0, 0, 0, raw_adv))
            continue

        # Expand 1px for linear texture filtering edge safety
        x0 = max(0, bbox[0] - 1)
        y0 = max(0, bbox[1] - 1)
        x1 = min(scratch_w, bbox[2] + 1)
        y1 = min(scratch_h, bbox[3] + 1)
        cropped = scratch.crop((x0, y0, x1, y1))
        gw, gh = cropped.size

        if cx + gw + PAD > ATLAS_SIZE:
            cx = PAD
            cy += row_h + PAD
            row_h = 0
        if cy + gh + PAD > ATLAS_SIZE:
            raise RuntimeError(f"Font atlas overflowed {ATLAS_SIZE}x{ATLAS_SIZE}")

        atlas.paste(cropped, (cx, cy))
        xoffset = x0 - origin_x
        yoffset = y0 - origin_y
        entries.append((code, cx, cy, gw, gh, xoffset, yoffset, raw_adv))
        cx += gw + PAD
        row_h = max(row_h, gh)

    png_path = OUT_DIR / "arcade_ui.png"
    fnt_path = OUT_DIR / "arcade_ui.fnt"
    atlas.save(png_path, optimize=True)

    lines = [
        f'info face="Inter" size={FONT_SIZE} bold=1 italic=0 charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing={PAD},{PAD} outline=0',
        f'common lineHeight={line_height} base={base_line} scaleW={ATLAS_SIZE} scaleH={ATLAS_SIZE} pages=1 packed=0 alphaChnl=0 redChnl=4 greenChnl=4 blueChnl=4',
        'page id=0 file="arcade_ui.png"',
        f"chars count={len(entries)}",
    ]
    for code, x, y, w, h, xo, yo, xa in entries:
        lines.append(
            f"char id={code} x={x} y={y} width={w} height={h} xoffset={xo} yoffset={yo} xadvance={xa} page=0 chnl=15"
        )
    fnt_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    x_entry = next(e for e in entries if e[0] == ord("X"))
    print(
        f"Generated {fnt_path} and {png_path} ({len(entries)} chars, lineHeight={line_height}, "
        f"base={base_line}, capX height={x_entry[4]} yoffset={x_entry[6]})"
    )


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""
Builds pixel-accurate articulated walk-rig sprite sheets from the existing Raid duel sprites
(`raid_hero_idle.png`, `raid_hero_parry.png`, `raid_guard_stance.png`, `raid_baron_stance.png`)
and renders a multi-frame walk-cycle QA contact sheet on the Raid corridor backdrop.

Each output `*_rig.png` is a compact horizontal atlas containing:
  1. Upper body torso (width = orig_w, height = 144) with legs cleanly masked below the hem
  2. Back cape/cloak layer (width = orig_w, height = 144) drawn behind the legs (empty if unused)
  3. Four straightened 48x64 limb cells packed to the right (2x2 grid, total +96px width):
       - Top-left:     backThigh  (hip pivot at local x=24, y_top=14)
       - Top-right:    backShin   (knee pivot at local x=24, y_top=14)
       - Bottom-left:  frontThigh (hip pivot at local x=24, y_top=14)
       - Bottom-right: frontShin  (knee pivot at local x=24, y_top=14)
"""

import math
import os
import numpy as np
from PIL import Image, ImageDraw

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SPRITE_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
QA_DIR = os.environ.get("QA_DIR", os.path.join(REPO_ROOT, "build", "rig-qa"))
os.makedirs(QA_DIR, exist_ok=True)

LIMB_W = 48
LIMB_H = 64
PIVOT_X = 24
PIVOT_Y_TOP = 14  # Y from top of 48x64 cell


def poly_mask(h: int, w: int, pts) -> np.ndarray:
    im = Image.new("L", (w, h), 0)
    ImageDraw.Draw(im).polygon(pts, fill=255)
    return np.array(im) > 0


def rect_mask(h: int, w: int, x0: int, y0: int, x1: int, y1: int) -> np.ndarray:
    m = np.zeros((h, w), dtype=bool)
    m[max(0, y0):min(h, y1), max(0, x0):min(w, x1)] = True
    return m


def extract_straightened_limb(
    src_rgba: np.ndarray,
    limb_mask: np.ndarray,
    pivot_xy: tuple[float, float],
    end_xy: tuple[float, float],
    extend_top_px: int = 0,
    cap_top_radius: float = 0.0,
    cap_bottom_radius: float = 0.0,
    bottom_xy: tuple[float, float] | None = None,
) -> tuple[Image.Image, float, float]:
    """
    Extracts masked pixels belonging to a limb segment, rotates them so the bone vector
    (pivot -> end) points straight down (+Y in image space), and places pivot at (PIVOT_X, PIVOT_Y_TOP).
    Returns (48x64 RGBA Image, neutral_angle_deg_yup, bone_length).
    Note on angle sign:
      In libGDX Y-up space, +deg rotates a downward vector (0, -1) to the RIGHT (+x).
      So if dx = end_x - pivot_x and dy = end_y - pivot_y (dy > 0 downward in image space),
      neutral_angle_deg_yup = +degrees(atan2(dx, dy)).
    """
    h, w, _ = src_rgba.shape
    px, py = pivot_xy
    ex, ey = end_xy
    dx = ex - px
    dy = ey - py
    bone_len = math.hypot(dx, dy)
    neutral_deg_yup = math.degrees(math.atan2(dx, dy))

    # Build isolated RGBA image of just the masked limb
    isolated = src_rgba.copy()
    isolated[~limb_mask] = 0

    # Sample into 48x64 cell with nearest/bilinear-safe inverse rotation around pivot
    # Wait: in image Y-down space, a bone at angle alpha from +Y has direction (sin(a), cos(a)).
    # To map a local point (lx, ly) relative to (PIVOT_X, PIVOT_Y_TOP) back to source coords:
    #   src_x = px + lx * cos(a) + ly * sin(a)
    #   src_y = py - lx * sin(a) + ly * cos(a)
    # Check: local (0, bone_len) -> (px + bone_len*sin(a), py + bone_len*cos(a)) = (ex, ey)! Exact!
    a = math.radians(neutral_deg_yup)
    ca, sa = math.cos(a), math.sin(a)

    yy, xx = np.mgrid[0:LIMB_H, 0:LIMB_W]
    lx = xx.astype(np.float32) - PIVOT_X
    ly = yy.astype(np.float32) - PIVOT_Y_TOP

    sx = px + lx * ca + ly * sa
    sy = py - lx * sa + ly * ca

    # Bilinear sample from isolated (premultiplied alpha to avoid dark halos)
    iso_f = isolated.astype(np.float32)
    alpha_f = iso_f[:, :, 3:4] / 255.0
    premul = np.concatenate([iso_f[:, :, :3] * alpha_f, iso_f[:, :, 3:4]], axis=2)

    x0 = np.floor(sx).astype(np.int32)
    y0 = np.floor(sy).astype(np.int32)
    fx = (sx - x0)[..., None]
    fy = (sy - y0)[..., None]

    def sample(ix, iy):
        valid = (ix >= 0) & (ix < w) & (iy >= 0) & (iy < h)
        cx = np.clip(ix, 0, w - 1)
        cy = np.clip(iy, 0, h - 1)
        val = premul[cy, cx]
        val[~valid] = 0
        return val

    p00 = sample(x0, y0)
    p10 = sample(x0 + 1, y0)
    p01 = sample(x0, y0 + 1)
    p11 = sample(x0 + 1, y0 + 1)
    interp = (
        p00 * (1 - fx) * (1 - fy)
        + p10 * fx * (1 - fy)
        + p01 * (1 - fx) * fy
        + p11 * fx * fy
    )

    out_a = interp[:, :, 3]
    out_rgb = np.zeros((LIMB_H, LIMB_W, 3), dtype=np.float32)
    nz = out_a > 1.0
    out_rgb[nz] = interp[nz, :3] / (out_a[nz, None] / 255.0)
    cell = np.zeros((LIMB_H, LIMB_W, 4), dtype=np.uint8)
    cell[:, :, :3] = np.clip(out_rgb, 0, 255).astype(np.uint8)
    cell[:, :, 3] = np.clip(out_a, 0, 255).astype(np.uint8)

    # Extend top of thigh/shin slightly upward along local -Y to tuck smoothly inside hip/knee joint
    if extend_top_px > 0:
        for col in range(LIMB_W):
            ys = np.where(cell[:, col, 3] >= 120)[0]
            if len(ys) == 0:
                continue
            top_y = int(ys[0])
            # Only extend rows near the pivot band
            if top_y <= PIVOT_Y_TOP + 6:
                sample_y = min(LIMB_H - 1, top_y + 1)
                src_px = cell[sample_y, col].copy()
                # Darken slightly for hip/knee shadow tuck
                tuck_rgb = np.clip(src_px[:3].astype(np.float32) * 0.82, 0, 255).astype(np.uint8)
                for dy_ext in range(1, extend_top_px + 1):
                    ty = top_y - dy_ext
                    if ty < 0:
                        break
                    # Taper horizontally near the cap
                    if cell[ty, col, 3] < 120:
                        cell[ty, col, :3] = tuck_rgb
                        cell[ty, col, 3] = 255

    # Soft rounded joint cap at top pivot (knee/hip) if requested
    if cap_top_radius > 0:
        # Sample median opaque color near pivot
        near = cell[max(0, PIVOT_Y_TOP - 2):min(LIMB_H, PIVOT_Y_TOP + 6), PIVOT_X - 6:PIVOT_X + 7]
        op = near[near[:, :, 3] > 180]
        if len(op) > 0:
            med_col = np.median(op[:, :3], axis=0) * 0.86
            dist2 = (xx - PIVOT_X) ** 2 + (yy - PIVOT_Y_TOP) ** 2
            cap = (dist2 <= cap_top_radius ** 2) & (cell[:, :, 3] < 180)
            cell[cap, :3] = np.clip(med_col, 0, 255).astype(np.uint8)
            cell[cap, 3] = 255

    if cap_bottom_radius > 0:
        by = PIVOT_Y_TOP + bone_len
        near = cell[max(0, int(by) - 6):min(LIMB_H, int(by) + 3), PIVOT_X - 6:PIVOT_X + 7]
        op = near[near[:, :, 3] > 180]
        if len(op) > 0:
            med_col = np.median(op[:, :3], axis=0) * 0.88
            dist2 = (xx - PIVOT_X) ** 2 + (yy - by) ** 2
            cap = (dist2 <= cap_bottom_radius ** 2) & (cell[:, :, 3] < 180)
            cell[cap, :3] = np.clip(med_col, 0, 255).astype(np.uint8)
            cell[cap, 3] = 255

    return Image.fromarray(cell, mode="RGBA"), neutral_deg_yup, bone_len


def build_rig(spec: dict) -> dict:
    src_path = os.path.join(SPRITE_DIR, spec["src"])
    src_im = Image.open(src_path).convert("RGBA")
    arr = np.array(src_im)
    h, w, _ = arr.shape

    back_thigh_mask = poly_mask(h, w, spec["back_thigh_poly"])
    back_shin_mask = poly_mask(h, w, spec["back_shin_poly"])
    front_thigh_mask = poly_mask(h, w, spec["front_thigh_poly"])
    front_shin_mask = poly_mask(h, w, spec["front_shin_poly"])
    back_cape_mask = poly_mask(h, w, spec["back_cape_poly"]) if spec.get("back_cape_poly") else np.zeros((h, w), dtype=bool)
    keep_torso_mask = poly_mask(h, w, spec["keep_torso_poly"]) if spec.get("keep_torso_poly") else np.zeros((h, w), dtype=bool)

    all_legs = (back_thigh_mask | back_shin_mask | front_thigh_mask | front_shin_mask) & (~keep_torso_mask)

    # Torso: original minus leg pixels and minus back_cape pixels
    torso_arr = arr.copy()
    torso_arr[all_legs | back_cape_mask] = 0
    torso_im = Image.fromarray(torso_arr, mode="RGBA")

    # Back cape: only back_cape_mask pixels
    cape_arr = np.zeros_like(arr)
    cape_arr[back_cape_mask] = arr[back_cape_mask]
    cape_im = Image.fromarray(cape_arr, mode="RGBA")

    # Exclude keep_torso_mask and back_cape_mask from limb masks so tunic hems, sword tips,
    # and cape edges stay strictly on the torso/cape layers and never rotate with the thighs!
    bt_clean = back_thigh_mask & (~keep_torso_mask) & (~back_cape_mask)
    bs_clean = back_shin_mask & (~keep_torso_mask) & (~back_cape_mask)
    ft_clean = front_thigh_mask & (~keep_torso_mask) & (~back_cape_mask)
    fs_clean = front_shin_mask & (~keep_torso_mask) & (~back_cape_mask)

    bt_im, bt_deg, bt_len = extract_straightened_limb(
        arr, bt_clean,
        spec["back_hip"], spec["back_knee"],
        extend_top_px=10, cap_top_radius=5.5, cap_bottom_radius=5.0,
    )
    bs_im, bs_deg, bs_len = extract_straightened_limb(
        arr, bs_clean,
        spec["back_knee"], spec["back_sole"],
        extend_top_px=3, cap_top_radius=5.0,
    )
    ft_im, ft_deg, ft_len = extract_straightened_limb(
        arr, ft_clean,
        spec["front_hip"], spec["front_knee"],
        extend_top_px=10, cap_top_radius=5.5, cap_bottom_radius=5.0,
    )
    fs_im, fs_deg, fs_len = extract_straightened_limb(
        arr, fs_clean,
        spec["front_knee"], spec["front_sole"],
        extend_top_px=3, cap_top_radius=5.0,
    )

    # Pack into single rig sheet: [torso (w x 144)] [backCape (w x 144)] [2x2 limb grid (96 x 128)]
    atlas_w = w * 2 + LIMB_W * 2
    atlas_h = h
    atlas = Image.new("RGBA", (atlas_w, atlas_h), (0, 0, 0, 0))
    atlas.paste(torso_im, (0, 0))
    atlas.paste(cape_im, (w, 0))
    limb_x0 = w * 2
    atlas.paste(bt_im, (limb_x0, 0))
    atlas.paste(bs_im, (limb_x0 + LIMB_W, 0))
    atlas.paste(ft_im, (limb_x0, LIMB_H))
    atlas.paste(fs_im, (limb_x0 + LIMB_W, LIMB_H))

    out_path = os.path.join(SPRITE_DIR, spec["out"])
    atlas.save(out_path, optimize=True)

    meta = {
        "name": spec["name"],
        "out": spec["out"],
        "w": w,
        "h": h,
        "facing": spec["facing"],
        "body_center_x": spec["body_center_x"],
        "pelvis_y_yup": h - spec["pelvis_y"],
        "back_hip_x": spec["back_hip"][0],
        "back_hip_y_yup": h - spec["back_hip"][1],
        "front_hip_x": spec["front_hip"][0],
        "front_hip_y_yup": h - spec["front_hip"][1],
        "bt_len": bt_len,
        "bt_deg": bt_deg,
        "bs_deg": bs_deg,
        "ft_len": ft_len,
        "ft_deg": ft_deg,
        "fs_deg": fs_deg,
        "torso": torso_im,
        "cape": cape_im,
        "bt": bt_im,
        "bs": bs_im,
        "ft": ft_im,
        "fs": fs_im,
    }
    print(
        f"{spec['name']:12s}: {atlas_w}x{atlas_h} | "
        f"backHip=({meta['back_hip_x']:.1f},{meta['back_hip_y_yup']:.1f}) len={bt_len:.1f} deg=({bt_deg:.1f},{bs_deg:.1f}) | "
        f"frontHip=({meta['front_hip_x']:.1f},{meta['front_hip_y_yup']:.1f}) len={ft_len:.1f} deg=({ft_deg:.1f},{fs_deg:.1f})"
    )
    return meta


def paste_rotated_yup(
    canvas: Image.Image,
    part: Image.Image,
    pivot_canvas_x: float,
    pivot_canvas_y_yup: float,
    pivot_part_x: float,
    pivot_part_y_top: float,
    angle_deg_yup: float,
):
    """Simulates libGDX SpriteBatch.draw(..., originX, originY, ..., rotation) on a PIL Y-down canvas."""
    ch = canvas.height
    # Convert canvas Y-up to Y-down
    cy_down = ch - pivot_canvas_y_yup
    # Rotate around center of an expanded canvas so pivot maps cleanly
    pad = 96
    tmp = Image.new("RGBA", (part.width + pad * 2, part.height + pad * 2), (0, 0, 0, 0))
    tmp.paste(part, (pad, pad))
    # PIL rotate(+angle) is counter-clockwise in image space, matching libGDX +angle CCW!
    rot = tmp.rotate(
        angle_deg_yup,
        resample=Image.Resampling.BILINEAR,
        center=(pad + pivot_part_x, pad + pivot_part_y_top),
    )
    dx = int(round(pivot_canvas_x - (pad + pivot_part_x)))
    dy = int(round(cy_down - (pad + pivot_part_y_top)))
    canvas.alpha_composite(rot, (dx, dy))


def compute_pose_py(phase: float, blend: float, vel_x: float, facing: float, meta: dict):
    if blend <= 0.0001:
        return (
            meta["bt_deg"], meta["bs_deg"], 0.0,
            meta["ft_deg"], meta["fs_deg"], 0.0,
            0.0, 0.0,
        )
    def lerp(a, b, t):
        return a + (b - a) * t

    b_swing = math.sin(phase)
    b_lift = max(0.0, math.cos(phase))
    t_bt = b_swing * 28.0
    t_bs = t_bt * (0.55 + 0.45 * b_lift) - facing * (6.0 + b_lift * 42.0)

    f_phase = phase + math.pi
    f_swing = math.sin(f_phase)
    f_lift = max(0.0, math.cos(f_phase))
    t_ft = f_swing * 28.0
    t_fs = t_ft * (0.55 + 0.45 * f_lift) - facing * (6.0 + f_lift * 42.0)

    bob = (1.0 - abs(b_swing)) * 4.5 * blend
    dir_sign = 1.0 if vel_x > 1.0 else (-1.0 if vel_x < -1.0 else 0.0)
    lean = -dir_sign * 3.5 * blend
    return (
        lerp(meta["bt_deg"], t_bt, blend),
        lerp(meta["bs_deg"], t_bs, blend),
        b_lift * 6.0 * blend,
        lerp(meta["ft_deg"], t_ft, blend),
        lerp(meta["fs_deg"], t_fs, blend),
        f_lift * 6.0 * blend,
        bob,
        lean,
    )


def render_knight_frame(meta: dict, phase: float, blend: float, vel_x: float) -> Image.Image:
    cw, ch = 176, 176
    floor_yup = 16.0
    origin_x = cw * 0.5 - meta["body_center_x"]
    frame = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))

    bt_deg, bs_deg, b_lift, ft_deg, fs_deg, f_lift, bob, lean = compute_pose_py(
        phase, blend, vel_x, meta["facing"], meta
    )

    # Ground shadow ellipse
    sd = ImageDraw.Draw(frame)
    sh_rx = 34.0 * (1.0 + (abs(math.sin(phase)) - 0.5) * 0.22 * blend)
    sh_y = ch - floor_yup
    sd.ellipse([cw * 0.5 - sh_rx, sh_y - 5, cw * 0.5 + sh_rx, sh_y + 7], fill=(8, 10, 18, 130))

    # 1. Back cape (behind legs)
    paste_rotated_yup(
        frame, meta["cape"],
        origin_x + meta["body_center_x"], floor_yup + meta["pelvis_y_yup"] + bob,
        meta["body_center_x"], meta["h"] - meta["pelvis_y_yup"],
        lean,
    )

    # 2. Back leg (thigh + shin)
    bh_x = origin_x + meta["back_hip_x"]
    bh_y = floor_yup + meta["back_hip_y_yup"] + b_lift + bob
    bk_x = bh_x + meta["bt_len"] * math.sin(math.radians(bt_deg))
    bk_y = bh_y - meta["bt_len"] * math.cos(math.radians(bt_deg))
    paste_rotated_yup(frame, meta["bt"], bh_x, bh_y, PIVOT_X, PIVOT_Y_TOP, bt_deg)
    paste_rotated_yup(frame, meta["bs"], bk_x, bk_y, PIVOT_X, PIVOT_Y_TOP, bs_deg)

    # 3. Front leg (thigh + shin)
    fh_x = origin_x + meta["front_hip_x"]
    fh_y = floor_yup + meta["front_hip_y_yup"] + f_lift + bob
    fk_x = fh_x + meta["ft_len"] * math.sin(math.radians(ft_deg))
    fk_y = fh_y - meta["ft_len"] * math.cos(math.radians(ft_deg))
    paste_rotated_yup(frame, meta["ft"], fh_x, fh_y, PIVOT_X, PIVOT_Y_TOP, ft_deg)
    paste_rotated_yup(frame, meta["fs"], fk_x, fk_y, PIVOT_X, PIVOT_Y_TOP, fs_deg)

    # 4. Torso (overlaps hips cleanly)
    paste_rotated_yup(
        frame, meta["torso"],
        origin_x + meta["body_center_x"], floor_yup + meta["pelvis_y_yup"] + bob,
        meta["body_center_x"], meta["h"] - meta["pelvis_y_yup"],
        lean,
    )
    return frame


def main():
    specs = [
        {
            "name": "hero_idle",
            "src": "raid_hero_idle.png",
            "out": "raid_hero_idle_rig.png",
            "facing": 1.0,
            "body_center_x": 42.0,
            "pelvis_y": 92.0,
            "back_hip": (28.0, 96.0),
            "back_knee": (15.0, 114.0),
            "back_sole": (6.0, 141.0),
            "front_hip": (53.0, 96.0),
            "front_knee": (58.0, 114.0),
            "front_sole": (63.0, 139.0),
            "keep_torso_poly": [(0, 0), (113, 0), (113, 94), (66, 94), (62, 98), (47, 94), (39, 98), (33, 100), (11, 95), (0, 95)],
            "back_thigh_poly": [(6, 93), (38, 93), (32, 116), (4, 116)],
            "back_shin_poly": [(0, 112), (28, 112), (20, 144), (0, 144)],
            "front_thigh_poly": [(44, 92), (70, 92), (70, 116), (46, 116)],
            "front_shin_poly": [(48, 112), (76, 112), (78, 144), (48, 144)],
        },
        {
            "name": "hero_parry",
            "src": "raid_hero_parry.png",
            "out": "raid_hero_parry_rig.png",
            "facing": 1.0,
            "body_center_x": 36.0,
            "pelvis_y": 98.0,
            "back_hip": (22.0, 102.0),
            "back_knee": (15.0, 116.0),
            "back_sole": (10.0, 141.0),
            "front_hip": (48.0, 101.0),
            "front_knee": (53.0, 116.0),
            "front_sole": (56.0, 139.0),
            # Green cape tail on left behind leg; keep scabbard between legs on torso
            "back_cape_poly": [(0, 86), (13, 86), (10, 114), (0, 114)],
            "keep_torso_poly": [(0, 0), (67, 0), (67, 96), (57, 101), (42, 101), (36, 117), (28, 117), (28, 104), (11, 101), (0, 96)],
            "back_thigh_poly": [(11, 99), (29, 99), (27, 117), (8, 117)],
            "back_shin_poly": [(2, 114), (26, 114), (22, 144), (2, 144)],
            "front_thigh_poly": [(40, 98), (61, 98), (61, 117), (43, 117)],
            "front_shin_poly": [(44, 114), (67, 114), (67, 144), (44, 144)],
        },
        {
            "name": "guard",
            "src": "raid_guard_stance.png",
            "out": "raid_guard_rig.png",
            "facing": -1.0,
            "body_center_x": 50.0,
            "pelvis_y": 98.0,
            "front_hip": (29.0, 103.0),
            "front_knee": (27.0, 116.0),
            "front_sole": (24.0, 138.0),
            "back_hip": (67.0, 102.0),
            "back_knee": (74.0, 116.0),
            "back_sole": (79.0, 141.0),
            # Keep sword blade + surcoat hem cleanly on torso layer
            "keep_torso_poly": [(0, 0), (91, 0), (91, 100), (78, 100), (62, 107), (56, 111), (42, 110), (24, 110), (19, 102), (0, 102)],
            "front_thigh_poly": [(18, 101), (41, 101), (39, 117), (18, 117)],
            "front_shin_poly": [(10, 113), (39, 113), (39, 143), (10, 143)],
            "back_thigh_poly": [(56, 100), (82, 100), (84, 117), (59, 117)],
            "back_shin_poly": [(60, 113), (88, 113), (90, 144), (63, 144)],
        },
        {
            "name": "baron",
            "src": "raid_baron_stance.png",
            "out": "raid_baron_rig.png",
            "facing": -1.0,
            "body_center_x": 72.0,
            "pelvis_y": 94.0,
            "front_hip": (53.0, 97.0),
            "front_knee": (47.0, 112.0),
            "front_sole": (44.0, 136.0),
            "back_hip": (86.0, 98.0),
            "back_knee": (94.0, 113.0),
            "back_sole": (103.0, 141.0),
            # Flowing crimson cape behind back leg
            "back_cape_poly": [(101, 74), (133, 74), (133, 129), (112, 129), (103, 112), (99, 102)],
            # Keep upper armor + crimson front tabard (x=58..84, y=82..126) in front of legs!
            "keep_torso_poly": [(0, 0), (133, 0), (133, 76), (102, 76), (98, 97), (83, 97), (83, 127), (58, 127), (58, 98), (38, 96), (0, 96)],
            "front_thigh_poly": [(38, 95), (60, 95), (58, 114), (38, 114)],
            "front_shin_poly": [(28, 109), (58, 109), (56, 140), (28, 140)],
            "back_thigh_poly": [(81, 96), (104, 96), (106, 115), (82, 115)],
            "back_shin_poly": [(84, 110), (113, 110), (114, 144), (86, 144)],
        },
    ]

    metas = [build_rig(s) for s in specs]

    # Build visual QA sheet: 5 rows x 7 columns (Neutral + 6 walk phases around 0..2*PI)
    rows_cfg = [
        ("Hero Idle (Walk Right ->)", metas[0], 155.0),
        ("Hero Idle (Walk Left <-)", metas[0], -155.0),
        ("Hero Guard (Walk Right ->)", metas[1], 85.0),
        ("Guard Captain (Stalk Left <-)", metas[2], -115.0),
        ("Baron Champion (Stalk Left <-)", metas[3], -115.0),
    ]
    phases = [
        ("Stance", 0.0, 0.0),
        ("p=0 (Lift)", 0.0, 1.0),
        ("p=60°", math.pi / 3, 1.0),
        ("p=120°", 2 * math.pi / 3, 1.0),
        ("p=180° (Opp)", math.pi, 1.0),
        ("p=240°", 4 * math.pi / 3, 1.0),
        ("p=300°", 5 * math.pi / 3, 1.0),
    ]

    cell_w, cell_h = 176, 196
    sheet = Image.new("RGB", (len(phases) * cell_w, len(rows_cfg) * cell_h), (20, 24, 34))
    draw = ImageDraw.Draw(sheet)

    # Draw corridor floor band across each row
    for r_idx, (row_label, meta, vel_x) in enumerate(rows_cfg):
        y0 = r_idx * cell_h
        # Dark hall backdrop gradient + floor line
        draw.rectangle([0, y0, sheet.width, y0 + cell_h - 1], fill=(24, 28, 40) if r_idx % 2 == 0 else (30, 34, 48))
        draw.line([(0, y0 + 180), (sheet.width, y0 + 180)], fill=(70, 82, 108), width=2)
        for c_idx, (p_label, phase, blend) in enumerate(phases):
            x0 = c_idx * cell_w
            f = render_knight_frame(meta, phase, blend, vel_x)
            sheet.paste(f, (x0, y0 + 20), f)
            lbl = row_label if c_idx == 0 else p_label
            draw.text((x0 + 8, y0 + 4), lbl, fill=(240, 215, 130) if c_idx == 0 else (180, 200, 225))

    qa_walk_path = os.path.join(QA_DIR, "raid_walk_qa.png")
    sheet.save(qa_walk_path)
    print("Saved QA walk contact sheet:", qa_walk_path)

    # Also save parts breakdown sheet on dark checkerboard
    parts_sheet = Image.new("RGB", (900, 4 * 164), (28, 20, 18))
    pdraw = ImageDraw.Draw(parts_sheet)
    sq = 12
    for y in range(0, parts_sheet.height, sq):
        for x in range(0, parts_sheet.width, sq):
            c = (28, 20, 18) if ((x // sq + y // sq) % 2 == 0) else (44, 32, 28)
            pdraw.rectangle([x, y, x + sq - 1, y + sq - 1], fill=c)
    for r_idx, meta in enumerate(metas):
        y0 = r_idx * 164 + 16
        pdraw.text((8, y0 - 14), meta["name"], fill=(248, 250, 252))
        parts_sheet.paste(meta["torso"], (8, y0), meta["torso"])
        parts_sheet.paste(meta["cape"], (160, y0), meta["cape"])
        parts_sheet.paste(meta["bt"], (320, y0 + 20), meta["bt"])
        parts_sheet.paste(meta["bs"], (380, y0 + 20), meta["bs"])
        parts_sheet.paste(meta["ft"], (440, y0 + 20), meta["ft"])
        parts_sheet.paste(meta["fs"], (500, y0 + 20), meta["fs"])
    qa_parts_path = os.path.join(QA_DIR, "raid_parts_qa.png")
    parts_sheet.save(qa_parts_path)
    print("Saved QA parts sheet:", qa_parts_path)


if __name__ == "__main__":
    main()

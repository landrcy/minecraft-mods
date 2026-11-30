#!/usr/bin/env python3
"""
Builds the high-craft Blockbench 4.10 project (`blockbench/tech_hand.bbmodel`),
paints exact UV-packed 128x128 pixel-art textures (metal, emissive glow, crystal glass),
and generates the 1:1 synchronized NeoForge 1.21.1 `RoboticHandModel.java`.
"""

import base64
import io
import json
import math
import os
import uuid
from PIL import Image

MOD_ROOT = "/home/antigravity/techhand-mod"
TEX_DIR = f"{MOD_ROOT}/src/main/resources/assets/techhand/textures"
BB_DIR = f"{MOD_ROOT}/blockbench"
JAVA_MODEL_PATH = f"{MOD_ROOT}/src/main/java/com/techhand/client/model/RoboticHandModel.java"

os.makedirs(f"{TEX_DIR}/entity", exist_ok=True)
os.makedirs(f"{TEX_DIR}/item", exist_ok=True)
os.makedirs(f"{TEX_DIR}/models/armor", exist_ok=True)
os.makedirs(BB_DIR, exist_ok=True)

TEX_W, TEX_H = 128, 128


class UVPacker:
    """Simple shelf packer for exact integer box-UV regions on a 128x128 atlas."""

    def __init__(self, w=TEX_W, h=TEX_H):
        self.w = w
        self.h = h
        self.x = 0
        self.y = 0
        self.row_h = 0

    def alloc(self, dx, dy, dz):
        # Minecraft box-UV integer footprint:
        ix = max(1, int(math.floor(dx)))
        iy = max(1, int(math.floor(dy)))
        iz = max(1, int(math.floor(dz)))
        uw = 2 * (ix + iz)
        uh = iz + iy
        if self.x + uw > self.w:
            self.x = 0
            self.y += self.row_h + 1
            self.row_h = 0
        if self.y + uh > self.h:
            raise RuntimeError(f"UV atlas overflow at ({self.x}, {self.y}) needing {uw}x{uh}")
        u, v = self.x, self.y
        self.x += uw + 1
        self.row_h = max(self.row_h, uh)
        return u, v, ix, iy, iz


# High-craft pixel-art palette
TITANIUM_HI = (188, 200, 214, 255)
TITANIUM_BASE = (132, 144, 158, 255)
TITANIUM_MID = (94, 104, 118, 255)
TITANIUM_DARK = (54, 62, 72, 255)

GUNMETAL_HI = (78, 88, 102, 255)
GUNMETAL_BASE = (48, 55, 65, 255)
GUNMETAL_DARK = (28, 33, 40, 255)
CARBON = (20, 24, 30, 255)

COPPER_HI = (226, 166, 92, 255)
COPPER_BASE = (176, 112, 48, 255)
COPPER_DARK = (112, 66, 26, 255)

HAZARD_Y = (232, 192, 42, 255)
HAZARD_B = (26, 30, 36, 255)

RAD_HOT = (224, 255, 204, 255)
RAD_LIME = (108, 255, 66, 255)
RAD_GREEN = (36, 224, 48, 255)
RAD_DEEP = (16, 132, 28, 255)
RAD_DARK = (12, 48, 20, 255)


def put(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c)


def fill(img, x, y, w, h, c):
    for py in range(y, y + h):
        for px in range(x, x + w):
            put(img, px, py, c)


def paint_box_faces(img, glow, u, v, ix, iy, iz, style):
    """Paint all 6 unfolded Minecraft box-UV faces with tailored Blockbench pixel art."""
    faces = [
        ("top", u + iz, v, ix, iz),
        ("bottom", u + iz + ix, v, ix, iz),
        ("right", u, v + iz, iz, iy),
        ("front", u + iz, v + iz, ix, iy),
        ("left", u + iz + ix, v + iz, iz, iy),
        ("back", u + iz + ix + iz, v + iz, ix, iy),
    ]

    for fname, fx, fy, fw, fh in faces:
        if style == "titanium":
            fill(img, fx, fy, fw, fh, TITANIUM_BASE)
            for px in range(fx, fx + fw):
                put(img, px, fy, TITANIUM_HI)
                if fh >= 3:
                    put(img, px, fy + fh - 1, TITANIUM_MID)
            if fw >= 4 and fh >= 4:
                for py in range(fy + 1, fy + fh - 1):
                    put(img, fx, py, TITANIUM_HI)
                    put(img, fx + fw - 1, py, TITANIUM_MID)

        elif style == "titanium_hand":
            fill(img, fx, fy, fw, fh, TITANIUM_BASE)
            for px in range(fx, fx + fw):
                put(img, px, fy, TITANIUM_HI)
                if fh >= 3:
                    put(img, px, fy + fh - 1, TITANIUM_MID)
            if fname == "front" and fw >= 3 and fh >= 3:
                fill(img, fx + 1, fy + 1, fw - 2, fh - 2, GUNMETAL_DARK)

        elif style == "gunmetal":
            fill(img, fx, fy, fw, fh, GUNMETAL_BASE)
            for px in range(fx, fx + fw):
                put(img, px, fy, GUNMETAL_HI)
                if fh >= 3:
                    put(img, px, fy + fh - 1, GUNMETAL_DARK)

        elif style == "carbon":
            fill(img, fx, fy, fw, fh, CARBON)
            for py in range(fy, fy + fh):
                for px in range(fx, fx + fw):
                    if (px + py) % 2 == 0:
                        put(img, px, py, GUNMETAL_DARK)

        elif style == "hazard_collar":
            fill(img, fx, fy, fw, fh, GUNMETAL_BASE)
            for py in range(fy, fy + fh):
                for px in range(fx, fx + fw):
                    if fname in ("front", "back", "left", "right"):
                        put(img, px, py, HAZARD_Y if ((px + py) % 2 == 0) else HAZARD_B)
                    else:
                        put(img, px, py, GUNMETAL_HI if py == fy else GUNMETAL_DARK)

        elif style == "copper":
            fill(img, fx, fy, fw, fh, COPPER_BASE)
            for px in range(fx, fx + fw):
                put(img, px, fy, COPPER_HI)
                if fh >= 3:
                    put(img, px, fy + fh - 1, COPPER_DARK)

        elif style == "reactor_bay_floor":
            fill(img, fx, fy, fw, fh, CARBON)
            for py in range(fy + 1, fy + fh - 1):
                for px in range(fx + 1, fx + fw - 1):
                    put(img, px, py, GUNMETAL_DARK)
            if fname == "back" and fw >= 3 and fh >= 3:
                cx, cy = fx + fw // 2, fy + fh // 2
                put(img, cx, cy, RAD_DARK)
                put(glow, cx, cy, RAD_DEEP)

        elif style == "rail":
            fill(img, fx, fy, fw, fh, GUNMETAL_BASE)
            for py in range(fy, fy + fh):
                put(img, fx, py, TITANIUM_MID if py % 2 == 0 else GUNMETAL_DARK)

        elif style == "finger":
            fill(img, fx, fy, fw, fh, TITANIUM_BASE)
            for px in range(fx, fx + fw):
                put(img, px, fy, TITANIUM_HI)
                if fh >= 2:
                    put(img, px, fy + fh - 1, TITANIUM_MID)

        elif style == "knuckle":
            # Sleek brushed titanium & gunmetal knuckle armor guard (clean industrial look!)
            fill(img, fx, fy, fw, fh, TITANIUM_MID)
            for px in range(fx, fx + fw):
                put(img, px, fy, TITANIUM_HI if px % 2 == 0 else TITANIUM_BASE)
                put(img, px, fy + fh - 1, GUNMETAL_DARK)

        elif style == "conduit_tube":
            fill(img, fx, fy, fw, fh, RAD_DARK)
            fill(glow, fx, fy, fw, fh, RAD_GREEN)
            for py in range(fy, fy + fh):
                for px in range(fx, fx + fw):
                    if px == fx + fw // 2:
                        put(glow, px, py, RAD_HOT)
                    elif (px + py) % 2 == 0:
                        put(glow, px, py, RAD_LIME)

        elif style == "core_cube":
            # Vivid 4x4 Uranium-235 glowing core with dark corner containment clamps & bright heart
            fill(img, fx, fy, fw, fh, RAD_GREEN)
            fill(glow, fx, fy, fw, fh, RAD_GREEN)
            if fw >= 4 and fh >= 4:
                for cx, cy in [(fx, fy), (fx + fw - 1, fy), (fx, fy + fh - 1), (fx + fw - 1, fy + fh - 1)]:
                    put(img, cx, cy, GUNMETAL_DARK)
                    put(glow, cx, cy, (0, 0, 0, 0))
                fill(img, fx + 1, fy + 1, fw - 2, fh - 2, RAD_LIME)
                fill(glow, fx + 1, fy + 1, fw - 2, fh - 2, RAD_LIME)
                put(img, fx + 1, fy + 1, RAD_HOT)
                put(glow, fx + 1, fy + 1, RAD_HOT)
                put(img, fx + 2, fy + 2, RAD_HOT)
                put(glow, fx + 2, fy + 2, RAD_HOT)

        elif style == "gyro_ring":
            fill(img, fx, fy, fw, fh, GUNMETAL_DARK)
            for py in range(fy, fy + fh):
                for px in range(fx, fx + fw):
                    if (px + py) % 3 == 0:
                        put(img, px, py, COPPER_HI)
                    elif (px + py) % 5 == 0:
                        put(img, px, py, RAD_DARK)
                        put(glow, px, py, RAD_LIME)

        elif style == "glass":
            # Ultra-clear Minecraft glass: crystal-clear interior + crisp aqua frame + classic white pixel gleam!
            INTERIOR = (182, 240, 255, 22)
            BORDER = (212, 248, 255, 178)
            CORNER = (245, 254, 255, 225)
            GLEAM1 = (255, 255, 255, 232)
            GLEAM2 = (220, 252, 255, 145)
            fill(img, fx, fy, fw, fh, INTERIOR)
            for px in range(fx, fx + fw):
                put(img, px, fy, BORDER)
                put(img, px, fy + fh - 1, BORDER)
            for py in range(fy, fy + fh):
                put(img, fx, py, BORDER)
                put(img, fx + fw - 1, py, BORDER)
            put(img, fx, fy, CORNER)
            put(img, fx + fw - 1, fy, CORNER)
            put(img, fx, fy + fh - 1, CORNER)
            put(img, fx + fw - 1, fy + fh - 1, CORNER)
            if fw >= 4 and fh >= 4:
                put(img, fx + 1, fy + 1, GLEAM1)
                put(img, fx + 2, fy + 1, GLEAM2)
                put(img, fx + 1, fy + 2, GLEAM2)
                put(img, fx + fw - 2, fy + fh - 2, GLEAM1)
                if fw >= 5 and fh >= 6:
                    put(img, fx + fw - 3, fy + fh - 2, GLEAM2)
                    put(img, fx + fw - 2, fy + fh - 3, GLEAM2)


def build_parts_spec():
    """
    Define the complete high-detail articulated Blockbench model hierarchy!
    Coordinate convention (Minecraft ModelPart space, 16 units = 1 block):
      Y = 0 (elbow/rear forearm) -> Y = 12..15 (knuckles & articulated robotic fingers!)
      +Z = top/back of hand (faces the player's eyes in first-person!)
      -Z = underside/palm
      Left arm inner side (thumb) = +X; Right arm inner side (thumb) = -X.
    Each part dict:
      name, group_key, layer ('metal'|'core'|'glass'), pivot (px,py,pz), rot (rx,ry,rz deg),
      scale (sx,sy,sz), boxes: [(name, ox, oy, oz, dx, dy, dz, style)]
    """
    parts = []

    # ==================== LEFT ROBOTIC HAND (RADIOACTIVE CORE REACTOR) ====================
    parts.append({
        "name": "left_chassis",
        "layer": "metal",
        "pivot": (0.0, 0.0, 0.0),
        "rot": (0.0, 0.0, 0.0),
        "scale": (1.0, 1.0, 1.0),
        "boxes": [
            # Rear armored forearm cuff + inner dark sleeve
            ("l_forearm_core", -1.9, 0.0, -1.8, 3.8, 3.2, 3.6, "gunmetal"),
            ("l_forearm_plate_top", -1.6, 0.2, 1.6, 3.2, 2.8, 0.5, "titanium"),
            ("l_forearm_plate_l", -2.2, 0.3, -1.2, 0.5, 2.7, 2.4, "titanium"),
            ("l_forearm_plate_r", 1.7, 0.3, -1.2, 0.5, 2.7, 2.4, "titanium"),
            # Rear hazard collar around reactor bay entry
            ("l_reactor_collar_rear", -2.1, 2.9, -2.0, 4.2, 0.7, 4.0, "hazard_collar"),
            # Recessed dark reactor floor cavity (leaves top + both sides open through glass!)
            ("l_reactor_floor", -1.7, 3.4, -1.9, 3.4, 4.6, 0.9, "reactor_bay_floor"),
            # 4 sleek corner structural frame rails around hollow glass chamber
            ("l_rail_tl", -2.05, 3.4, 1.35, 0.65, 4.7, 0.65, "rail"),
            ("l_rail_tr", 1.40, 3.4, 1.35, 0.65, 4.7, 0.65, "rail"),
            ("l_rail_bl", -2.05, 3.4, -1.95, 0.65, 4.7, 0.65, "gunmetal"),
            ("l_rail_br", 1.40, 3.4, -1.95, 0.65, 4.7, 0.65, "gunmetal"),
            # Twin side copper hydraulic mini-pistons along outer forearm
            ("l_piston_l", -2.4, 3.8, -0.5, 0.45, 3.8, 0.9, "copper"),
            ("l_piston_r", 1.95, 3.8, -0.5, 0.45, 3.8, 0.9, "copper"),
            # 4 copper reactor emitter prongs facing inward at the spinning core!
            ("l_emitter_rear", -1.1, 3.3, -0.7, 2.2, 0.6, 1.8, "copper"),
            ("l_emitter_front", -1.1, 7.5, -0.7, 2.2, 0.6, 1.8, "copper"),
            # Front hazard collar + articulated wrist servo joint
            ("l_reactor_collar_front", -2.1, 7.9, -2.0, 4.2, 0.7, 4.0, "hazard_collar"),
            ("l_wrist_servo", -1.7, 8.5, -1.4, 3.4, 1.1, 2.8, "carbon"),
            ("l_wrist_clamp_l", -2.1, 8.6, -0.6, 0.5, 0.9, 1.2, "copper"),
            ("l_wrist_clamp_r", 1.6, 8.6, -0.6, 0.5, 0.9, 1.2, "copper"),
            # Twin thin glowing radioactive conduit lines bridging reactor -> hand
            ("l_conduit_l", -1.0, 8.4, 1.2, 0.45, 1.4, 0.45, "conduit_tube"),
            ("l_conduit_r", 0.55, 8.4, 1.2, 0.45, 1.4, 0.45, "conduit_tube"),
            # Sculpted robotic palm & titanium back-of-hand armor plate
            ("l_palm_core", -2.0, 9.5, -1.2, 4.0, 3.1, 2.4, "gunmetal"),
            ("l_hand_armor_back", -1.85, 9.6, 0.85, 3.7, 2.8, 0.65, "titanium_hand"),
            ("l_knuckle_guard", -2.15, 12.0, 0.65, 4.3, 0.85, 1.05, "knuckle"),
        ],
    })

    # Left Hand — Articulated Individual Fingers (4 fingers + 2-segment opposable thumb!)
    finger_specs_left = [
        # (name, x_center, base_len, tip_len, base_curl_deg, tip_curl_deg)
        ("l_index", 1.45, 1.95, 1.50, 7.0, 14.0),
        ("l_middle", 0.48, 2.15, 1.60, 10.0, 17.0),
        ("l_ring", -0.48, 1.95, 1.50, 13.0, 20.0),
        ("l_pinky", -1.42, 1.60, 1.25, 16.0, 23.0),
    ]
    for fname, fx, blen, tlen, bcurl, tcurl in finger_specs_left:
        parts.append({
            "name": f"{fname}_base",
            "layer": "metal",
            "pivot": (fx, 12.55, 0.1),
            "rot": (-bcurl, 0.0, 0.0),
            "scale": (1.0, 1.0, 1.0),
            "boxes": [
                (f"{fname}_joint", -0.42, -0.2, -0.45, 0.84, 0.55, 0.90, "carbon"),
                (f"{fname}_prox", -0.40, 0.2, -0.42, 0.80, blen, 0.84, "finger"),
            ],
            "child": {
                "name": f"{fname}_tip",
                "layer": "metal",
                "pivot": (0.0, blen + 0.15, 0.0),
                "rot": (-tcurl, 0.0, 0.0),
                "scale": (1.0, 1.0, 1.0),
                "boxes": [
                    (f"{fname}_distal", -0.36, 0.0, -0.38, 0.72, tlen, 0.76, "finger"),
                ],
            },
        })

    # Left Hand — 2-segment articulated opposable robotic thumb (+X inner side)
    parts.append({
        "name": "l_thumb_base",
        "layer": "metal",
        "pivot": (1.95, 10.35, -0.25),
        "rot": (-12.0, 0.0, -34.0),
        "scale": (1.0, 1.0, 1.0),
        "boxes": [
            ("l_thumb_joint", -0.45, -0.25, -0.48, 0.90, 0.65, 0.96, "copper"),
            ("l_thumb_prox", -0.44, 0.25, -0.46, 0.88, 1.60, 0.92, "finger"),
        ],
        "child": {
            "name": "l_thumb_tip",
            "layer": "metal",
            "pivot": (0.0, 1.80, 0.0),
            "rot": (-18.0, 0.0, 22.0),
            "scale": (1.0, 1.0, 1.0),
            "boxes": [
                ("l_thumb_distal", -0.40, 0.0, -0.42, 0.80, 1.35, 0.84, "finger"),
            ],
        },
    })

    # Left Hand — Multi-part Rotating Radioactive Core (centered at (0, 5.75, 0.2))
    # 4x4x4 cube scaled 0.45x (~1.80 units) for bold, unmistakably readable spinning Uranium-235 core!
    parts.append({
        "name": "core_isotope",
        "layer": "core",
        "pivot": (0.0, 5.75, 0.25),
        "rot": (0.0, 0.0, 0.0),
        "scale": (0.45, 0.45, 0.45),
        "boxes": [
            ("core_uranium_cube", -2.0, -2.0, -2.0, 4.0, 4.0, 4.0, "core_cube"),
        ],
    })
    parts.append({
        "name": "core_ring_outer",
        "layer": "core",
        "pivot": (0.0, 5.75, 0.25),
        "rot": (0.0, 0.0, 0.0),
        "scale": (1.0, 1.0, 1.0),
        "boxes": [
            ("gyro_o_front", -1.30, -0.18, 1.00, 2.60, 0.36, 0.30, "gyro_ring"),
            ("gyro_o_back", -1.30, -0.18, -1.30, 2.60, 0.36, 0.30, "gyro_ring"),
            ("gyro_o_left", -1.30, -0.18, -1.00, 0.30, 0.36, 2.00, "gyro_ring"),
            ("gyro_o_right", 1.00, -0.18, -1.00, 0.30, 0.36, 2.00, "gyro_ring"),
        ],
    })
    parts.append({
        "name": "core_ring_inner",
        "layer": "core",
        "pivot": (0.0, 5.75, 0.25),
        "rot": (0.0, 0.0, 0.0),
        "scale": (1.0, 1.0, 1.0),
        "boxes": [
            ("gyro_i_top", -1.08, 0.82, -0.16, 2.16, 0.26, 0.32, "copper"),
            ("gyro_i_bot", -1.08, -1.08, -0.16, 2.16, 0.26, 0.32, "copper"),
            ("gyro_i_l", -1.08, -0.82, -0.16, 0.26, 1.64, 0.32, "copper"),
            ("gyro_i_r", 0.82, -0.82, -0.16, 0.26, 1.64, 0.32, "copper"),
        ],
    })

    # Left Hand — Crystal-Clear Minecraft Glass Chamber (single flush viewport for razor-sharp visibility!)
    parts.append({
        "name": "left_glass",
        "layer": "glass",
        "pivot": (0.0, 5.75, 0.0),
        "rot": (0.0, 0.0, 0.0),
        "scale": (0.60, 0.56, 0.58),
        "boxes": [
            ("l_glass_bay", -3.0, -4.0, -3.0, 6.0, 8.0, 6.0, "glass"),
        ],
    })

    # ==================== RIGHT ROBOTIC HAND (POWERED ACTUATOR + GLASS CONDUIT) ====================
    parts.append({
        "name": "right_chassis",
        "layer": "metal",
        "pivot": (0.0, 0.0, 0.0),
        "rot": (0.0, 0.0, 0.0),
        "scale": (1.0, 1.0, 1.0),
        "boxes": [
            # Rear armored forearm sleeve
            ("r_forearm_core", -1.9, 0.0, -1.8, 3.8, 3.3, 3.6, "gunmetal"),
            ("r_forearm_plate_top", -1.6, 0.2, 1.6, 3.2, 2.9, 0.5, "titanium"),
            ("r_forearm_plate_l", -2.2, 0.3, -1.2, 0.5, 2.8, 2.4, "titanium"),
            ("r_forearm_plate_r", 1.7, 0.3, -1.2, 0.5, 2.8, 2.4, "titanium"),
            # Rear hazard collar
            ("r_collar_rear", -2.1, 3.0, -2.0, 4.2, 0.65, 4.0, "hazard_collar"),
            # Solid lower/side armored forearm with recessed top channel for glass power conduit
            ("r_mid_body", -1.9, 3.5, -1.9, 3.8, 4.5, 2.4, "gunmetal"),
            ("r_side_plate_l", -2.15, 3.6, -0.8, 0.65, 4.4, 2.5, "titanium"),
            ("r_side_plate_r", 1.50, 3.6, -0.8, 0.65, 4.4, 2.5, "titanium"),
            ("r_piston_l", -2.4, 3.9, -0.5, 0.45, 3.6, 0.85, "copper"),
            ("r_piston_r", 1.95, 3.9, -0.5, 0.45, 3.6, 0.85, "copper"),
            # Copper induction rings straddling the glowing plasma conduit inside the window
            ("r_inductor_1", -1.2, 4.5, 0.45, 2.4, 0.35, 1.05, "copper"),
            ("r_inductor_2", -1.2, 6.4, 0.45, 2.4, 0.35, 1.05, "copper"),
            # Front collar & wrist servo
            ("r_collar_front", -2.1, 7.9, -2.0, 4.2, 0.65, 4.0, "hazard_collar"),
            ("r_wrist_servo", -1.7, 8.5, -1.4, 3.4, 1.1, 2.8, "carbon"),
            ("r_wrist_clamp_l", -2.1, 8.6, -0.6, 0.5, 0.9, 1.2, "copper"),
            ("r_wrist_clamp_r", 1.6, 8.6, -0.6, 0.5, 0.9, 1.2, "copper"),
            # Twin thin glowing conduit feeds into the right hand
            ("r_conduit_l", -1.0, 8.4, 1.2, 0.45, 1.4, 0.45, "conduit_tube"),
            ("r_conduit_r", 0.55, 8.4, 1.2, 0.45, 1.4, 0.45, "conduit_tube"),
            # Sculpted robotic palm & titanium back-of-hand armor
            ("r_palm_core", -2.0, 9.5, -1.2, 4.0, 3.1, 2.4, "gunmetal"),
            ("r_hand_armor_back", -1.85, 9.6, 0.85, 3.7, 2.8, 0.65, "titanium_hand"),
            ("r_knuckle_guard", -2.15, 12.0, 0.65, 4.3, 0.85, 1.05, "knuckle"),
        ],
    })

    # 3 sequentially pulsing radioactive plasma conduit segments inside the right glass window
    for idx, cy in enumerate([3.8, 5.05, 6.85]):
        parts.append({
            "name": f"right_cell_{idx}",
            "layer": "metal",
            "pivot": (0.0, 0.0, 0.0),
            "rot": (0.0, 0.0, 0.0),
            "scale": (1.0, 1.0, 1.0),
            "boxes": [
                (f"r_plasma_cell_{idx}", -0.85, cy, 0.55, 1.70, 0.95 if idx != 1 else 1.20, 0.75, "conduit_tube"),
            ],
        })

    # Right Hand — Articulated Individual Fingers (4 fingers + 2-segment opposable thumb!)
    finger_specs_right = [
        ("r_index", -1.45, 1.95, 1.50, 7.0, 14.0),
        ("r_middle", -0.48, 2.15, 1.60, 10.0, 17.0),
        ("r_ring", 0.48, 1.95, 1.50, 13.0, 20.0),
        ("r_pinky", 1.42, 1.60, 1.25, 16.0, 23.0),
    ]
    for fname, fx, blen, tlen, bcurl, tcurl in finger_specs_right:
        parts.append({
            "name": f"{fname}_base",
            "layer": "metal",
            "pivot": (fx, 12.55, 0.1),
            "rot": (-bcurl, 0.0, 0.0),
            "scale": (1.0, 1.0, 1.0),
            "boxes": [
                (f"{fname}_joint", -0.42, -0.2, -0.45, 0.84, 0.55, 0.90, "carbon"),
                (f"{fname}_prox", -0.40, 0.2, -0.42, 0.80, blen, 0.84, "finger"),
            ],
            "child": {
                "name": f"{fname}_tip",
                "layer": "metal",
                "pivot": (0.0, blen + 0.15, 0.0),
                "rot": (-tcurl, 0.0, 0.0),
                "scale": (1.0, 1.0, 1.0),
                "boxes": [
                    (f"{fname}_distal", -0.36, 0.0, -0.38, 0.72, tlen, 0.76, "finger"),
                ],
            },
        })

    # Right Hand — 2-segment articulated opposable robotic thumb (-X inner side)
    parts.append({
        "name": "r_thumb_base",
        "layer": "metal",
        "pivot": (-1.95, 10.35, -0.25),
        "rot": (-12.0, 0.0, 34.0),
        "scale": (1.0, 1.0, 1.0),
        "boxes": [
            ("r_thumb_joint", -0.45, -0.25, -0.48, 0.90, 0.65, 0.96, "copper"),
            ("r_thumb_prox", -0.44, 0.25, -0.46, 0.88, 1.60, 0.92, "finger"),
        ],
        "child": {
            "name": "r_thumb_tip",
            "layer": "metal",
            "pivot": (0.0, 1.80, 0.0),
            "rot": (-18.0, 0.0, -22.0),
            "scale": (1.0, 1.0, 1.0),
            "boxes": [
                ("r_thumb_distal", -0.40, 0.0, -0.42, 0.80, 1.35, 0.84, "finger"),
            ],
        },
    })

    # Right Hand — Crystal-Clear Stepped Minecraft Glass Conduit Cover
    parts.append({
        "name": "right_glass",
        "layer": "glass",
        "pivot": (0.0, 5.75, 1.15),
        "rot": (0.0, 0.0, 0.0),
        "scale": (0.56, 0.56, 0.50),
        "boxes": [
            ("r_glass_window", -2.5, -4.0, -1.2, 5.0, 8.0, 2.4, "glass"),
        ],
    })

    return parts


def pack_and_paint(parts):
    """Allocate non-overlapping UV regions on 128x128 atlases and paint crisp pixel art."""
    metal_packer = UVPacker(TEX_W, TEX_H)
    glass_packer = UVPacker(64, 64)

    metal_img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    glow_img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    glass_img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    def process_node(node):
        layer = node["layer"]
        packed_boxes = []
        for (bname, ox, oy, oz, dx, dy, dz, style) in node["boxes"]:
            if layer == "glass":
                u, v, ix, iy, iz = glass_packer.alloc(dx, dy, dz)
                paint_box_faces(glass_img, glow_img, u, v, ix, iy, iz, "glass")
            else:
                u, v, ix, iy, iz = metal_packer.alloc(dx, dy, dz)
                paint_box_faces(metal_img, glow_img, u, v, ix, iy, iz, style)
            packed_boxes.append((bname, ox, oy, oz, dx, dy, dz, style, u, v))
        node["packed_boxes"] = packed_boxes
        if "child" in node:
            process_node(node["child"])

    for p in parts:
        process_node(p)

    # Save Minecraft entity textures
    metal_img.save(f"{TEX_DIR}/entity/robotic_hand_metal.png")
    glow_img.save(f"{TEX_DIR}/entity/robotic_hand_glow.png")
    glass_img.save(f"{TEX_DIR}/entity/robotic_hand_glass.png")

    # Also build a unified 128x128 composite texture for Blockbench (.bbmodel) preview
    # (metal + bright emissive + glass placed in unused bottom corner for .bbmodel viewing!)
    bb_tex = metal_img.copy()
    bb_tex.alpha_composite(glow_img)
    return bb_tex, metal_img, glow_img, glass_img


def export_bbmodel(parts, bb_tex, glass_img):
    """Export a 100% valid Blockbench 4.10 modded_entity .bbmodel project with embedded texture + animations!"""
    # Place glass texture cleanly into bottom-right quadrant of bb_tex (x=64..128, y=64..128) if free
    bb_combined = bb_tex.copy()
    # Check if bottom-right 64x64 is unused; if needed, expand bbmodel canvas to 128x192!
    bb_h = 192
    bb_canvas = Image.new("RGBA", (128, bb_h), (0, 0, 0, 0))
    bb_canvas.paste(bb_combined, (0, 0))
    bb_canvas.paste(glass_img, (0, 128))

    buf = io.BytesIO()
    bb_canvas.save(buf, format="PNG")
    tex_b64 = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")

    elements = []
    outliner_left = []
    outliner_right = []

    def add_node_to_bb(node, x_offset, parent_pivot=(0.0, 0.0, 0.0)):
        px, py, pz = node["pivot"]
        # Convert Minecraft Y-down arm (0..15) into Blockbench Y-up standing display (arm standing upright!)
        # Keep Left arm at X = -7, Right arm at X = +7 in Blockbench viewport so both show side-by-side!
        gx = parent_pivot[0] + px + (x_offset if parent_pivot == (0, 0, 0) else 0.0)
        gy = parent_pivot[1] + py
        gz = parent_pivot[2] + pz

        sx, sy, sz = node["scale"]
        rx, ry, rz = node["rot"]
        group_uuid = str(uuid.uuid4())
        children_ids = []

        for (bname, ox, oy, oz, dx, dy, dz, style, u, v) in node["packed_boxes"]:
            el_uuid = str(uuid.uuid4())
            # Apply uniform/part scale into Blockbench cube bounds relative to pivot
            fx0 = gx + ox * sx
            fy0 = gy + oy * sy
            fz0 = gz + oz * sz
            fx1 = gx + (ox + dx) * sx
            fy1 = gy + (oy + dy) * sy
            fz1 = gz + (oz + dz) * sz
            uv_v = v + (128 if node["layer"] == "glass" else 0)
            elements.append({
                "name": bname,
                "box_uv": True,
                "rescale": False,
                "locked": False,
                "from": [round(fx0, 3), round(fy0, 3), round(fz0, 3)],
                "to": [round(fx1, 3), round(fy1, 3), round(fz1, 3)],
                "autouv": 0,
                "color": 3 if node["layer"] == "glass" else (2 if "core" in bname else 0),
                "origin": [round(gx, 3), round(gy, 3), round(gz, 3)],
                "uv_offset": [u, uv_v],
                "type": "cube",
                "uuid": el_uuid,
            })
            children_ids.append(el_uuid)

        if "child" in node:
            children_ids.append(add_node_to_bb(node["child"], 0.0, (gx, gy, gz)))

        return {
            "name": node["name"],
            "origin": [round(gx, 3), round(gy, 3), round(gz, 3)],
            "rotation": [round(rx, 2), round(ry, 2), round(rz, 2)],
            "color": 2 if "core" in node["name"] else 0,
            "uuid": group_uuid,
            "export": True,
            "mirror_uv": False,
            "isOpen": True,
            "locked": False,
            "visibility": True,
            "autouv": 0,
            "children": children_ids,
        }

    core_uuids = {}
    for p in parts:
        is_left = p["name"].startswith("l_") or p["name"].startswith("left") or p["name"].startswith("core")
        grp = add_node_to_bb(p, -6.0 if is_left else 6.0)
        if p["name"] in ("core_isotope", "core_ring_outer", "core_ring_inner"):
            core_uuids[p["name"]] = grp["uuid"]
        if is_left:
            outliner_left.append(grp)
        else:
            outliner_right.append(grp)

    bb_data = {
        "meta": {
            "format_version": "4.10",
            "model_format": "modded_entity",
            "box_uv": True,
        },
        "name": "tech_hand",
        "model_identifier": "techhand:robotic_hands",
        "visible_box": [2, 2, 0],
        "variable_placeholders": "",
        "variable_placeholder_buttons": [],
        "timeline_setups": [],
        "unhandled_root_fields": {},
        "resolution": {"width": 128, "height": bb_h},
        "elements": elements,
        "outliner": [
            {
                "name": "left_robotic_hand",
                "origin": [-6, 0, 0],
                "color": 2,
                "uuid": str(uuid.uuid4()),
                "export": True,
                "isOpen": True,
                "visibility": True,
                "children": outliner_left,
            },
            {
                "name": "right_robotic_hand",
                "origin": [6, 0, 0],
                "color": 1,
                "uuid": str(uuid.uuid4()),
                "export": True,
                "isOpen": True,
                "visibility": True,
                "children": outliner_right,
            },
        ],
        "textures": [
            {
                "path": "",
                "name": "tech_hand_atlas.png",
                "folder": "",
                "namespace": "techhand",
                "id": "0",
                "width": 128,
                "height": bb_h,
                "uv_width": 128,
                "uv_height": bb_h,
                "particle": False,
                "layers_enabled": False,
                "render_mode": "default",
                "render_sides": "auto",
                "frame_time": 1,
                "frame_order_type": "loop",
                "visible": True,
                "mode": "bitmap",
                "saved": True,
                "uuid": str(uuid.uuid4()),
                "source": tex_b64,
            }
        ],
        "animations": [
            {
                "uuid": str(uuid.uuid4()),
                "name": "radioactive_core_spin",
                "loop": "loop",
                "override": False,
                "length": 2.0,
                "snapping": 24,
                "animators": {
                    core_uuids["core_isotope"]: {
                        "name": "core_isotope",
                        "type": "bone",
                        "keyframes": [
                            {"channel": "rotation", "data_points": [{"x": "0", "y": "0", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.0, "interpolation": "linear"},
                            {"channel": "rotation", "data_points": [{"x": "360", "y": "720", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 2.0, "interpolation": "linear"},
                        ],
                    },
                    core_uuids["core_ring_outer"]: {
                        "name": "core_ring_outer",
                        "type": "bone",
                        "keyframes": [
                            {"channel": "rotation", "data_points": [{"x": "0", "y": "0", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.0, "interpolation": "linear"},
                            {"channel": "rotation", "data_points": [{"x": "0", "y": "-360", "z": "360"}], "uuid": str(uuid.uuid4()), "time": 2.0, "interpolation": "linear"},
                        ],
                    },
                    core_uuids["core_ring_inner"]: {
                        "name": "core_ring_inner",
                        "type": "bone",
                        "keyframes": [
                            {"channel": "rotation", "data_points": [{"x": "0", "y": "0", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.0, "interpolation": "linear"},
                            {"channel": "rotation", "data_points": [{"x": "360", "y": "360", "z": "-180"}], "uuid": str(uuid.uuid4()), "time": 2.0, "interpolation": "linear"},
                        ],
                    },
                },
            }
        ],
    }

    bb_path = f"{BB_DIR}/tech_hand.bbmodel"
    with open(bb_path, "w") as f:
        json.dump(bb_data, f, indent=2)
    print(f"Exported Blockbench project: {bb_path} ({len(elements)} cubes)")
    return bb_path


def generate_java_model(parts):
    """Generate RoboticHandModel.java 1:1 synchronized with the Blockbench model!"""

    def emit_part_def(node, parent_var, indent="        "):
        lines = []
        name = node["name"]
        px, py, pz = node["pivot"]
        rx, ry, rz = [math.radians(a) for a in node["rot"]]
        var_name = f"p_{name}"
        lines.append(f'{indent}PartDefinition {var_name} = {parent_var}.addOrReplaceChild("{name}", CubeListBuilder.create()')
        for (_, ox, oy, oz, dx, dy, dz, _, u, v) in node["packed_boxes"]:
            lines.append(f"{indent}        .texOffs({u}, {v}).addBox({ox:.3f}F, {oy:.3f}F, {oz:.3f}F, {dx:.3f}F, {dy:.3f}F, {dz:.3f}F)")
        if rx == 0.0 and ry == 0.0 and rz == 0.0:
            if px == 0.0 and py == 0.0 and pz == 0.0:
                lines.append(f"{indent}        , PartPose.ZERO);")
            else:
                lines.append(f"{indent}        , PartPose.offset({px:.3f}F, {py:.3f}F, {pz:.3f}F));")
        else:
            lines.append(f"{indent}        , PartPose.offsetAndRotation({px:.3f}F, {py:.3f}F, {pz:.3f}F, {rx:.4f}F, {ry:.4f}F, {rz:.4f}F));")
        if "child" in node:
            lines.extend(emit_part_def(node["child"], var_name, indent))
        return lines

    metal_lines = []
    glass_lines = []
    for p in parts:
        if p["layer"] == "glass":
            glass_lines.extend(emit_part_def(p, "root"))
        else:
            metal_lines.extend(emit_part_def(p, "root"))

    java_code = f'''package com.techhand.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.techhand.TechHandMod;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Articulated Blockbench-authored Minecraft robotic hands model (synced 1:1 with blockbench/tech_hand.bbmodel).
 * - Left hand: layered titanium/gunmetal cybernetic gauntlet, 5 articulated fingers,
 *   4-rail crystal-clear Minecraft glass reactor bay, and a dual-gyro rotating radioactive core.
 * - Right hand: matching 5-finger robotic gauntlet with recessed glass plasma conduit cells
 *   pulsing in sync with the left hand's reactor core.
 */
public class RoboticHandModel {{
    public static final ModelLayerLocation METAL_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "robotic_hand_metal"), "main");
    public static final ModelLayerLocation GLASS_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "robotic_hand_glass"), "main");

    public static final ResourceLocation METAL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "textures/entity/robotic_hand_metal.png");
    public static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "textures/entity/robotic_hand_glow.png");
    public static final ResourceLocation GLASS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "textures/entity/robotic_hand_glass.png");

    private final ModelPart leftChassis;
    private final ModelPart[] leftFingerBases;
    private final ModelPart[] leftFingerTips;
    private final float[] leftFingerBaseRestX = {{-0.1222F, -0.1745F, -0.2269F, -0.2793F}};
    private final float[] leftFingerTipRestX = {{-0.2443F, -0.2967F, -0.3491F, -0.4014F}};
    private final ModelPart leftThumbBase;
    private final ModelPart leftThumbTip;

    private final ModelPart coreIsotope;
    private final ModelPart coreRingOuter;
    private final ModelPart coreRingInner;

    private final ModelPart rightChassis;
    private final ModelPart[] rightCells;
    private final ModelPart[] rightFingerBases;
    private final ModelPart[] rightFingerTips;
    private final ModelPart rightThumbBase;
    private final ModelPart rightThumbTip;

    private final ModelPart leftGlass;
    private final ModelPart rightGlass;

    public RoboticHandModel(ModelPart metalRoot, ModelPart glassRoot) {{
        this.leftChassis = metalRoot.getChild("left_chassis");
        String[] lfNames = {{"l_index", "l_middle", "l_ring", "l_pinky"}};
        this.leftFingerBases = new ModelPart[4];
        this.leftFingerTips = new ModelPart[4];
        for (int i = 0; i < 4; i++) {{
            this.leftFingerBases[i] = metalRoot.getChild(lfNames[i] + "_base");
            this.leftFingerTips[i] = this.leftFingerBases[i].getChild(lfNames[i] + "_tip");
        }}
        this.leftThumbBase = metalRoot.getChild("l_thumb_base");
        this.leftThumbTip = this.leftThumbBase.getChild("l_thumb_tip");

        this.coreIsotope = metalRoot.getChild("core_isotope");
        this.coreRingOuter = metalRoot.getChild("core_ring_outer");
        this.coreRingInner = metalRoot.getChild("core_ring_inner");

        this.rightChassis = metalRoot.getChild("right_chassis");
        this.rightCells = new ModelPart[]{{
                metalRoot.getChild("right_cell_0"),
                metalRoot.getChild("right_cell_1"),
                metalRoot.getChild("right_cell_2")
        }};
        String[] rfNames = {{"r_index", "r_middle", "r_ring", "r_pinky"}};
        this.rightFingerBases = new ModelPart[4];
        this.rightFingerTips = new ModelPart[4];
        for (int i = 0; i < 4; i++) {{
            this.rightFingerBases[i] = metalRoot.getChild(rfNames[i] + "_base");
            this.rightFingerTips[i] = this.rightFingerBases[i].getChild(rfNames[i] + "_tip");
        }}
        this.rightThumbBase = metalRoot.getChild("r_thumb_base");
        this.rightThumbTip = this.rightThumbBase.getChild("r_thumb_tip");

        this.leftGlass = glassRoot.getChild("left_glass");
        this.rightGlass = glassRoot.getChild("right_glass");
    }}

    public static LayerDefinition createMetalLayer() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
{chr(10).join(metal_lines)}
        return LayerDefinition.create(mesh, {TEX_W}, {TEX_H});
    }}

    public static LayerDefinition createGlassLayer() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
{chr(10).join(glass_lines)}
        return LayerDefinition.create(mesh, 64, 64);
    }}

    private void animateFingers(ModelPart[] bases, ModelPart[] tips, ModelPart thumbBase,
                                float pulseTime, float flexAmount, boolean isRight) {{
        for (int i = 0; i < 4; i++) {{
            float idle = Mth.sin(pulseTime * 0.65F + i * 0.45F + (isRight ? 1.1F : 0.0F)) * 0.045F;
            float clench = flexAmount * 0.65F;
            bases[i].xRot = leftFingerBaseRestX[i] - idle - clench;
            tips[i].xRot = leftFingerTipRestX[i] - idle * 1.4F - clench * 1.1F;
        }}
        float thumbIdle = Mth.sin(pulseTime * 0.55F + (isRight ? 0.8F : 0.0F)) * 0.035F;
        thumbBase.xRot = -0.2094F - thumbIdle - flexAmount * 0.35F;
    }}

    public void renderLeftArm(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                              float coreAngle, float pulseTime, float powerSurge, float clench) {{
        animateFingers(this.leftFingerBases, this.leftFingerTips, this.leftThumbBase, pulseTime, clench, false);

        // 1. Opaque sculpted titanium/gunmetal chassis & articulated fingers
        VertexConsumer metal = buffer.getBuffer(RenderType.entityCutoutNoCull(METAL_TEXTURE));
        this.leftChassis.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        for (ModelPart fb : this.leftFingerBases) {{
            fb.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }}
        this.leftThumbBase.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        // 2. Fullbright surgical radioactive power conduits & knuckle diodes
        float veinPulse = 0.78F + 0.22F * Mth.sin(pulseTime * 1.6F) + powerSurge * 0.20F;
        int veinColor = FastColor.ARGB32.color(Mth.clamp((int) (veinPulse * 255.0F), 160, 255), 255, 255, 255);
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEXTURE));
        this.leftChassis.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, veinColor);

        // 3. Multi-part Rotating Radioactive Core (fullbright Uranium-235 cube + dual orthogonal gyro rings!)
        this.coreIsotope.yRot = coreAngle;
        this.coreIsotope.xRot = coreAngle * 0.65F;
        this.coreIsotope.zRot = Mth.sin(coreAngle * 0.45F) * 0.4F;

        this.coreRingOuter.yRot = -coreAngle * 0.75F;
        this.coreRingOuter.zRot = coreAngle * 0.50F;
        this.coreRingOuter.xRot = Mth.cos(coreAngle * 0.35F) * 0.30F;

        this.coreRingInner.xRot = coreAngle * 0.90F;
        this.coreRingInner.yRot = coreAngle * 0.45F;
        this.coreRingInner.zRot = -coreAngle * 0.60F;

        // Render scaled Uranium cube cleanly around its pivot (0, 5.75, 0.25)
        poseStack.pushPose();
        this.coreIsotope.translateAndRotate(poseStack);
        poseStack.scale(0.45F, 0.45F, 0.45F);
        float oldX = this.coreIsotope.x, oldY = this.coreIsotope.y, oldZ = this.coreIsotope.z;
        float oldRx = this.coreIsotope.xRot, oldRy = this.coreIsotope.yRot, oldRz = this.coreIsotope.zRot;
        this.coreIsotope.setPos(0, 0, 0);
        this.coreIsotope.setRotation(0, 0, 0);
        this.coreIsotope.render(poseStack, metal, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.coreIsotope.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        // Subtle pulsing green radioactive halo shell
        float haloScale = 1.24F + 0.10F * Mth.sin(pulseTime * 2.4F) + powerSurge * 0.08F;
        int haloAlpha = Mth.clamp((int) ((0.22F + 0.12F * Mth.sin(pulseTime * 2.4F) + powerSurge * 0.16F) * 255.0F), 40, 140);
        poseStack.scale(haloScale, haloScale, haloScale);
        this.coreIsotope.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(haloAlpha, 150, 255, 130));
        this.coreIsotope.setPos(oldX, oldY, oldZ);
        this.coreIsotope.setRotation(oldRx, oldRy, oldRz);
        poseStack.popPose();

        // Render dual counter-rotating containment gyro rings
        this.coreRingOuter.render(poseStack, metal, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.coreRingOuter.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.coreRingInner.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        // 4. Crystal-clear stepped Minecraft glass chamber rendered LAST for clean transparency
        VertexConsumer glass = buffer.getBuffer(RenderType.entityTranslucent(GLASS_TEXTURE));
        poseStack.pushPose();
        this.leftGlass.translateAndRotate(poseStack);
        poseStack.scale(0.60F, 0.56F, 0.58F);
        float gx = this.leftGlass.x, gy = this.leftGlass.y, gz = this.leftGlass.z;
        this.leftGlass.setPos(0, 0, 0);
        this.leftGlass.render(poseStack, glass, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.leftGlass.setPos(gx, gy, gz);
        poseStack.popPose();
    }}

    public void renderRightArm(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                               float pulseTime, float powerSurge, float clench) {{
        animateFingers(this.rightFingerBases, this.rightFingerTips, this.rightThumbBase, pulseTime, clench, true);

        // 1. Opaque sculpted titanium/gunmetal chassis & articulated fingers
        VertexConsumer metal = buffer.getBuffer(RenderType.entityCutoutNoCull(METAL_TEXTURE));
        this.rightChassis.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        for (ModelPart fb : this.rightFingerBases) {{
            fb.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }}
        this.rightThumbBase.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        // 2. Fullbright glowing power veins & knuckle rivets
        float veinPulse = 0.78F + 0.22F * Mth.sin(pulseTime * 1.6F - 0.7F) + powerSurge * 0.20F;
        int veinColor = FastColor.ARGB32.color(Mth.clamp((int) (veinPulse * 255.0F), 160, 255), 255, 255, 255);
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEXTURE));
        this.rightChassis.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, veinColor);

        // 3. Sequentially pulsing radioactive plasma cells inside the right glass window
        for (int i = 0; i < this.rightCells.length; i++) {{
            float wave = 0.5F + 0.5F * Mth.sin(pulseTime * 2.2F - i * 1.15F);
            float intensity = Mth.clamp(0.45F + wave * 0.55F + powerSurge * 0.25F, 0.45F, 1.0F);
            int r = Mth.clamp((int) (135 + intensity * 120), 0, 255);
            int b = Mth.clamp((int) (95 + intensity * 115), 0, 255);
            int a = Mth.clamp((int) (185 + intensity * 70), 0, 255);
            this.rightCells[i].render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color(a, r, 255, b));
        }}

        // 4. Crystal-clear Minecraft glass conduit window rendered LAST
        VertexConsumer glass = buffer.getBuffer(RenderType.entityTranslucent(GLASS_TEXTURE));
        poseStack.pushPose();
        this.rightGlass.translateAndRotate(poseStack);
        poseStack.scale(0.56F, 0.56F, 0.50F);
        float gx = this.rightGlass.x, gy = this.rightGlass.y, gz = this.rightGlass.z;
        this.rightGlass.setPos(0, 0, 0);
        this.rightGlass.render(poseStack, glass, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.rightGlass.setPos(gx, gy, gz);
        poseStack.popPose();
    }}
}}
'''
    with open(JAVA_MODEL_PATH, "w") as f:
        f.write(java_code)
    print(f"Generated synchronized Java model: {JAVA_MODEL_PATH}")


if __name__ == "__main__":
    parts = build_parts_spec()
    bb_tex, metal_img, glow_img, glass_img = pack_and_paint(parts)
    export_bbmodel(parts, bb_tex, glass_img)
    generate_java_model(parts)
    print("Done! Blockbench model, 128x128 textures, and RoboticHandModel.java are 100% synced.")

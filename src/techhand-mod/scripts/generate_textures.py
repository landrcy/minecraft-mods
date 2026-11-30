#!/usr/bin/env python3
"""Generate crisp Minecraft-style pixel-art textures for the Tech Hand mod."""

import os
from PIL import Image

BASE_DIR = "/home/antigravity/techhand-mod/src/main/resources/assets/techhand/textures"
os.makedirs(f"{BASE_DIR}/item", exist_ok=True)
os.makedirs(f"{BASE_DIR}/entity", exist_ok=True)
os.makedirs(f"{BASE_DIR}/models/armor", exist_ok=True)


def fill_rect(img, x, y, w, h, color):
    for py in range(y, y + h):
        for px in range(x, x + w):
            if 0 <= px < img.width and 0 <= py < img.height:
                img.putpixel((px, py), color)


def draw_beveled_metal(img, x, y, w, h, base=(62, 70, 80, 255), hi=(98, 108, 120, 255),
                       lo=(36, 41, 48, 255), rivet=(135, 146, 160, 255), conduit=None):
    """Draw a crisp Minecraft-style brushed gunmetal robotic panel."""
    fill_rect(img, x, y, w, h, base)
    # Subtle pixel noise / brushed metal texture
    for py in range(y, y + h):
        for px in range(x, x + w):
            n = ((px * 37 + py * 17) ^ (px * 13)) % 7
            r, g, b, a = base
            if n == 0:
                img.putpixel((px, py), (min(255, r + 10), min(255, g + 10), min(255, b + 12), a))
            elif n == 1:
                img.putpixel((px, py), (max(0, r - 9), max(0, g - 9), max(0, b - 10), a))

    # Top/left highlight, bottom/right shadow
    for px in range(x, x + w):
        img.putpixel((px, y), hi)
        img.putpixel((px, y + h - 1), lo)
    for py in range(y, y + h):
        img.putpixel((x, py), hi)
        img.putpixel((x + w - 1, py), lo)

    # Corner rivets if large enough
    if w >= 4 and h >= 4:
        img.putpixel((x + 1, y + 1), rivet)
        img.putpixel((x + w - 2, y + 1), rivet)
        img.putpixel((x + 1, y + h - 2), rivet)
        img.putpixel((x + w - 2, y + h - 2), rivet)

    if conduit:
        cx = x + w // 2
        for py in range(y + 1, y + h - 1):
            img.putpixel((cx, py), conduit)


def generate_robotic_hand_textures():
    """
    64x64 texture atlas for TechHandModel:
    UV Layout:
      (0,  0)  [16x8]:  Rear forearm casing (4x3x4 -> U=16, V=7)
      (0,  8)  [16x8]:  Hand / Fist casing (4x4x4 -> U=16, V=8)
      (0, 16)  [20x8]:  Wrist collar & knuckle bar (5x1x5 -> U=20, V=6)
      (0, 24)  [8x12]:  Corner frame rails (1x6x1 -> U=4, V=7)
      (16, 24) [16x6]:  Emitter cap rings (3x1x3 -> U=12, V=4)
      (32, 0)  [16x12]: Right mid-forearm body (4x5x3 -> U=14, V=8)
      (32, 16) [8x8]:   Robotic thumb (2x3x2 -> U=8, V=5)
      (48, 0)  [16x16]: Glowing energy cells / conduit tiles
    """
    metal = Image.new("RGBA", (64, 64), (48, 54, 62, 255))
    glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    DARK = (28, 32, 38, 255)
    BASE = (58, 66, 76, 255)
    LIGHT = (96, 108, 122, 255)
    STEEL = (130, 142, 156, 255)
    DARK_GREEN = (24, 64, 30, 255)
    GLOW_GREEN = (70, 255, 72, 255)
    GLOW_BRIGHT = (180, 255, 145, 255)
    GLOW_MID = (36, 210, 48, 255)

    # Fill entire metal canvas with clean gunmetal plate background first
    for py in range(64):
        for px in range(64):
            n = ((px * 29 + py * 19) ^ (py * 7)) % 5
            if n == 0:
                metal.putpixel((px, py), (64, 72, 82, 255))
            elif n == 1:
                metal.putpixel((px, py), (48, 55, 64, 255))
            else:
                metal.putpixel((px, py), BASE)

    # 1) Rear forearm casing (0,0) - 4x3x4 box: top/bottom (4..12, 0..4), sides (0..16, 4..7)
    draw_beveled_metal(metal, 4, 0, 4, 4, BASE, LIGHT, DARK, STEEL)
    draw_beveled_metal(metal, 8, 0, 4, 4, DARK, BASE, (18, 22, 26, 255), LIGHT)
    for i in range(4):
        sx = i * 4
        draw_beveled_metal(metal, sx, 4, 4, 3, BASE, LIGHT, DARK, STEEL)
        # Glowing power conduit strip running down center of each forearm face
        metal.putpixel((sx + 1, 4), DARK_GREEN)
        metal.putpixel((sx + 1, 5), DARK_GREEN)
        metal.putpixel((sx + 1, 6), DARK_GREEN)
        glow.putpixel((sx + 1, 5), GLOW_GREEN)
        glow.putpixel((sx + 1, 6), GLOW_MID)

    # 2) Hand / Fist casing (0,8) - 4x4x4 box: top/bottom (4..12, 8..12), sides (0..16, 12..16)
    draw_beveled_metal(metal, 4, 8, 4, 4, BASE, LIGHT, DARK, STEEL)
    # Palm / fingertip mechanical grid on bottom face (8..12, 8..12)
    draw_beveled_metal(metal, 8, 8, 4, 4, (44, 50, 58, 255), LIGHT, DARK, STEEL)
    metal.putpixel((9, 9), DARK_GREEN)
    metal.putpixel((10, 9), DARK_GREEN)
    glow.putpixel((9, 9), GLOW_BRIGHT)
    glow.putpixel((10, 9), GLOW_GREEN)

    for i in range(4):
        sx = i * 4
        draw_beveled_metal(metal, sx, 12, 4, 4, (64, 73, 84, 255), LIGHT, DARK, STEEL)
        # Articulated mechanical finger grooves near bottom (y=14,15)
        metal.putpixel((sx + 1, 15), DARK)
        metal.putpixel((sx + 2, 15), DARK)
        # Glowing radioactive power circuit line from wrist to knuckles
        metal.putpixel((sx + 1, 12), DARK_GREEN)
        metal.putpixel((sx + 1, 13), DARK_GREEN)
        glow.putpixel((sx + 1, 12), GLOW_GREEN)
        glow.putpixel((sx + 1, 13), GLOW_BRIGHT)

    # 3) Wrist collar & knuckle bar (0,16) - heavy dark titanium trim with neon diodes
    fill_rect(metal, 0, 16, 24, 8, (40, 46, 54, 255))
    for px in range(0, 24, 2):
        metal.putpixel((px, 16), LIGHT)
        metal.putpixel((px, 21), LIGHT)
    for px in range(1, 23, 4):
        metal.putpixel((px, 20), DARK_GREEN)
        glow.putpixel((px, 20), GLOW_GREEN)
        glow.putpixel((px + 1, 20), GLOW_BRIGHT)

    # 4) Corner structural frame rails (0,24) - crisp dark brushed steel rails
    fill_rect(metal, 0, 24, 8, 12, (46, 52, 60, 255))
    for py in range(24, 36):
        if py % 2 == 0:
            for px in range(0, 8):
                metal.putpixel((px, py), (72, 82, 94, 255))
    # Tiny status LEDs along the frame rails
    for py in (27, 30):
        glow.putpixel((1, py), GLOW_MID)
        glow.putpixel((3, py), GLOW_MID)

    # 5) Emitter cap rings (16,24) - reactor socket coils facing the core
    draw_beveled_metal(metal, 16, 24, 16, 8, (34, 40, 46, 255), STEEL, DARK, LIGHT)
    for px in range(18, 30):
        metal.putpixel((px, 25), DARK_GREEN)
        metal.putpixel((px, 26), DARK_GREEN)
        glow.putpixel((px, 25), GLOW_GREEN)
        if px % 2 == 0:
            glow.putpixel((px, 26), GLOW_BRIGHT)

    # 6) Right mid-forearm armored body (32,0)
    for i in range(4):
        draw_beveled_metal(metal, 32 + i * 4, 0, 4, 12, BASE, LIGHT, DARK, STEEL)
        metal.putpixel((32 + i * 4 + 1, 4), DARK_GREEN)
        metal.putpixel((32 + i * 4 + 1, 5), DARK_GREEN)
        metal.putpixel((32 + i * 4 + 1, 6), DARK_GREEN)
        glow.putpixel((32 + i * 4 + 1, 5), GLOW_GREEN)

    # 7) Robotic thumb (32,16)
    draw_beveled_metal(metal, 32, 16, 8, 8, (66, 74, 86, 255), STEEL, DARK, LIGHT)
    glow.putpixel((35, 19), GLOW_GREEN)

    # 8) Glowing energy conduit cells region (48,0) - bright radioactive power rod
    fill_rect(metal, 48, 0, 16, 16, (30, 160, 42, 255))
    fill_rect(glow, 48, 0, 16, 16, GLOW_GREEN)
    for py in range(16):
        for px in range(48, 64):
            if (px + py) % 3 == 0:
                glow.putpixel((px, py), GLOW_BRIGHT)
                metal.putpixel((px, py), (150, 255, 130, 255))
            elif (px - py) % 4 == 0:
                glow.putpixel((px, py), GLOW_MID)
                metal.putpixel((px, py), (22, 130, 32, 255))

    metal.save(f"{BASE_DIR}/entity/robotic_hand_metal.png")
    glow.save(f"{BASE_DIR}/entity/robotic_hand_glow.png")


def draw_glass_pane(img, x, y, w, h):
    """Draw a crisp UV-exact Minecraft-style translucent glass pane."""
    INTERIOR = (172, 232, 246, 54)
    BORDER = (212, 246, 255, 192)
    CORNER = (232, 252, 255, 220)
    GLEAM_HI = (255, 255, 255, 230)
    GLEAM_LO = (218, 250, 255, 150)
    GREEN_GLOW = (115, 255, 138, 86)

    fill_rect(img, x, y, w, h, INTERIOR)
    for px in range(x, x + w):
        img.putpixel((px, y), BORDER)
        img.putpixel((px, y + h - 1), BORDER)
    for py in range(y, y + h):
        img.putpixel((x, py), BORDER)
        img.putpixel((x + w - 1, py), BORDER)
    img.putpixel((x, y), CORNER)
    img.putpixel((x + w - 1, y), CORNER)
    img.putpixel((x, y + h - 1), CORNER)
    img.putpixel((x + w - 1, y + h - 1), CORNER)

    # Classic Minecraft diagonal white pixel gleam streaks
    if w >= 4 and h >= 5:
        img.putpixel((x + 1, y + 1), GLEAM_HI)
        img.putpixel((x + 2, y + 1), GLEAM_LO)
        img.putpixel((x + 1, y + 2), GLEAM_LO)
        img.putpixel((x + w - 2, y + h - 2), GLEAM_HI)
        if w >= 5 and h >= 6:
            img.putpixel((x + w - 3, y + h - 2), GLEAM_LO)
            img.putpixel((x + w - 2, y + h - 3), GLEAM_LO)
        # Subtle radioactive green reflection along inner glass edge
        img.putpixel((x + w // 2, y + h - 2), GREEN_GLOW)


def generate_glass_texture():
    """
    32x32 UV-exact Minecraft-style translucent glass texture:
      (0, 0):  left_glass box (6x9x6 scaled by 0.60 -> 3.6x5.4x3.6):
               top (6..12, 0..6), bottom (12..18, 0..6), 4 sides (0..24, 6..15)
      (0, 16): right_glass box (5x9x3 scaled by 0.52 -> 2.6x4.7x1.56):
               top (3..8, 16..19), bottom (8..13, 16..19), sides (0..16, 19..28)
    """
    img = Image.new("RGBA", (32, 32), (172, 232, 246, 54))

    # Left hand 4-sided glass reactor chamber (6x9x6 UV footprint at texOffs(0, 0))
    draw_glass_pane(img, 6, 0, 6, 6)    # top
    draw_glass_pane(img, 12, 0, 6, 6)   # bottom
    for i in range(4):
        draw_glass_pane(img, i * 6, 6, 6, 9)  # 4 side viewing panes!

    # Right hand recessed glass energy conduit cover (5x9x3 UV footprint at texOffs(0, 16))
    draw_glass_pane(img, 3, 16, 5, 3)   # top
    draw_glass_pane(img, 8, 16, 5, 3)   # bottom
    draw_glass_pane(img, 0, 19, 3, 9)   # right edge
    draw_glass_pane(img, 3, 19, 5, 9)   # front/top main window
    draw_glass_pane(img, 8, 19, 3, 9)   # left edge
    draw_glass_pane(img, 11, 19, 5, 9)  # back face

    img.save(f"{BASE_DIR}/entity/robotic_hand_glass.png")


def generate_radioactive_core_texture():
    """
    32x32 pixel-art texture for the rotating radioactive core & gyro rings!
      (0, 0):  core_cube (4x4x4 UV footprint, scaled to 0.44x inside the glass bay):
               gives EVERY single face of the spinning core a crisp 4x4 Minecraft pixel texture!
      (0, 16): counter-rotating dark-metal containment gyro ring with bright radioactive emitter tips.
    """
    img = Image.new("RGBA", (32, 32), (38, 235, 52, 255))

    CORE_WHITE = (232, 255, 210, 255)
    CORE_LIME = (128, 255, 88, 255)
    CORE_GREEN = (42, 228, 52, 255)
    CORE_DEEP = (14, 140, 26, 255)
    CORE_BAND = (8, 66, 16, 255)

    def draw_core_face(fx, fy):
        # 4x4 radioactive isotope block face
        fill_rect(img, fx, fy, 4, 4, CORE_GREEN)
        # Outer dark containment corner brackets so rotation is crisp and readable
        img.putpixel((fx + 0, fy + 0), CORE_BAND)
        img.putpixel((fx + 3, fy + 0), CORE_DEEP)
        img.putpixel((fx + 0, fy + 3), CORE_DEEP)
        img.putpixel((fx + 3, fy + 3), CORE_BAND)
        # Glowing bright radioactive heart in the 2x2 center
        img.putpixel((fx + 1, fy + 1), CORE_WHITE)
        img.putpixel((fx + 2, fy + 1), CORE_LIME)
        img.putpixel((fx + 1, fy + 2), CORE_LIME)
        img.putpixel((fx + 2, fy + 2), CORE_WHITE)

    # 4x4x4 box UV faces at texOffs(0, 0): top (4,0), bottom (8,0), sides (0,4),(4,4),(8,4),(12,4)
    draw_core_face(4, 0)
    draw_core_face(8, 0)
    for i in range(4):
        draw_core_face(i * 4, 4)

    # Bottom half (0..32, 16..32): Metallic gyro containment ring + glowing green tips
    GYRO_DARK = (30, 36, 42, 255)
    GYRO_METAL = (82, 92, 106, 255)
    for py in range(16, 32):
        for px in range(0, 32):
            if (px + py) % 4 == 0:
                img.putpixel((px, py), CORE_LIME)
            elif (px % 2 == 0) and (py % 2 == 0):
                img.putpixel((px, py), GYRO_METAL)
            else:
                img.putpixel((px, py), GYRO_DARK)

    img.save(f"{BASE_DIR}/entity/radioactive_core.png")


def generate_item_icon():
    """
    16x16 crisp Minecraft item icon for `techhand:tech_hand_rig`.
    Shows two robotic gauntlets connected by a glowing green radioactive conduit,
    with a glass chamber + bright green radioactive core in the left gauntlet!
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    OUTLINE = (22, 26, 32, 255)
    DARK = (44, 50, 58, 255)
    METAL = (82, 92, 104, 255)
    LIGHT = (132, 145, 160, 255)
    GLASS = (170, 238, 252, 235)
    GLASS_HI = (235, 252, 255, 255)
    CORE_HI = (220, 255, 185, 255)
    CORE = (64, 255, 68, 255)
    CORE_DARK = (24, 165, 36, 255)

    # Left robotic gauntlet (x=1..6, y=3..13) with glass core chamber!
    fill_rect(img, 1, 3, 6, 11, OUTLINE)
    fill_rect(img, 2, 4, 4, 9, METAL)
    # Fingers at top of left hand
    img.putpixel((2, 3), LIGHT)
    img.putpixel((4, 3), LIGHT)
    img.putpixel((5, 3), METAL)
    img.putpixel((2, 4), LIGHT)
    img.putpixel((5, 4), DARK)
    # Glass chamber with radioactive core inside left gauntlet (x=2..5, y=6..10)
    fill_rect(img, 2, 6, 4, 5, GLASS)
    img.putpixel((2, 6), GLASS_HI)
    img.putpixel((5, 10), GLASS_HI)
    fill_rect(img, 3, 7, 2, 3, CORE)
    img.putpixel((3, 7), CORE_HI)
    img.putpixel((4, 9), CORE_DARK)
    # Wrist cuff
    fill_rect(img, 2, 11, 4, 2, DARK)
    img.putpixel((3, 11), CORE)

    # Connecting radioactive power cable between left & right gauntlets
    img.putpixel((6, 9), CORE_DARK)
    img.putpixel((7, 10), CORE)
    img.putpixel((8, 10), CORE_HI)
    img.putpixel((9, 9), CORE)

    # Right robotic gauntlet (x=9..14, y=3..13) with glass energy conduit!
    fill_rect(img, 9, 3, 6, 11, OUTLINE)
    fill_rect(img, 10, 4, 4, 9, METAL)
    # Fingers at top of right hand
    img.putpixel((10, 3), METAL)
    img.putpixel((11, 3), LIGHT)
    img.putpixel((13, 3), LIGHT)
    img.putpixel((10, 4), DARK)
    img.putpixel((13, 4), LIGHT)
    # Glass power conduit stripe down right gauntlet (x=11..12, y=6..10)
    fill_rect(img, 11, 6, 2, 5, GLASS)
    img.putpixel((11, 6), GLASS_HI)
    img.putpixel((11, 7), CORE)
    img.putpixel((12, 8), CORE_HI)
    img.putpixel((11, 9), CORE)
    # Wrist cuff
    fill_rect(img, 10, 11, 4, 2, DARK)
    img.putpixel((12, 11), CORE)

    img.save(f"{BASE_DIR}/item/tech_hand_rig.png")


def generate_armor_layer_texture():
    """
    64x32 Minecraft standard armor_layer_1 texture for the Cybernetic Tech Rig chestplate.
    Draws a sleek dark-steel cybernetic chest harness with a glowing green conduit running
    from the left shoulder across the torso to the right shoulder (and leaves the lower arms
    clean so our custom 3D robotic hands + glass core layer shine in 3rd-person!).
    """
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))

    DARK = (32, 37, 44, 255)
    METAL = (66, 74, 86, 255)
    LIGHT = (112, 124, 138, 255)
    GREEN = (62, 245, 68, 255)
    GREEN_HI = (175, 255, 145, 255)
    GLASS = (165, 232, 246, 195)

    # Torso front/back/sides region in Minecraft armor_layer_1: (16..40, 16..32)
    # Front chestplate harness: (20..28, 20..32)
    draw_beveled_metal(img, 20, 20, 8, 10, METAL, LIGHT, DARK, LIGHT)
    # Diagonal radioactive power conduit across chest from left shoulder to right shoulder
    for i in range(6):
        px = 21 + i
        py = 22 + (i // 2)
        img.putpixel((px, py), GLASS)
        img.putpixel((px, py + 1), GREEN)
    img.putpixel((23, 24), GREEN_HI)
    img.putpixel((24, 24), GREEN_HI)

    # Back power-pack harness: (32..40, 20..32)
    draw_beveled_metal(img, 32, 20, 8, 10, DARK, METAL, (18, 22, 26, 255), LIGHT)
    fill_rect(img, 34, 22, 4, 5, GLASS)
    fill_rect(img, 35, 23, 2, 3, GREEN)
    img.putpixel((35, 23), GREEN_HI)

    # Side straps: (16..20, 20..28) and (28..32, 20..28)
    draw_beveled_metal(img, 16, 21, 4, 6, DARK, METAL, (20, 24, 28, 255), LIGHT)
    draw_beveled_metal(img, 28, 21, 4, 6, DARK, METAL, (20, 24, 28, 255), LIGHT)
    img.putpixel((18, 23), GREEN)
    img.putpixel((29, 23), GREEN)

    # Top shoulder straps: (20..28, 16..20)
    draw_beveled_metal(img, 20, 16, 8, 4, METAL, LIGHT, DARK, LIGHT)
    img.putpixel((21, 18), GREEN)
    img.putpixel((26, 18), GREEN)

    # Shoulder pauldrons only on arm UV top (40..56, 16..24) so lower arm is handled by 3D layer
    draw_beveled_metal(img, 44, 16, 4, 4, METAL, LIGHT, DARK, LIGHT)
    for i in range(4):
        draw_beveled_metal(img, 40 + i * 4, 20, 4, 4, METAL, LIGHT, DARK, LIGHT)
        img.putpixel((40 + i * 4 + 1, 22), GREEN)

    img.save(f"{BASE_DIR}/models/armor/cybernetic_layer_1.png")


if __name__ == "__main__":
    generate_robotic_hand_textures()
    generate_glass_texture()
    generate_radioactive_core_texture()
    generate_item_icon()
    generate_armor_layer_texture()
    print("Generated all Tech Hand textures successfully!")

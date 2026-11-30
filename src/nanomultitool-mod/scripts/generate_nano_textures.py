#!/usr/bin/env python3
"""Generates clean obsidian-black & glowing crimson textures for the Nano Multi-Tool NeoForge 1.21.1 mod."""
import math
import os
from PIL import Image, ImageDraw

ROOT = "/home/antigravity/nanomultitool-mod/src/main/resources/assets/nanomultitool/textures"


def make_entity_textures():
    os.makedirs(os.path.join(ROOT, "entity"), exist_ok=True)
    # Brushed obsidian carbon-fiber texture
    obs = Image.new("RGBA", (32, 32), (24, 26, 32, 255))
    for y in range(32):
        for x in range(32):
            v = 22 + ((x ^ y) % 5) * 2
            obs.putpixel((x, y), (v, v + 2, v + 7, 255))
    obs.save(os.path.join(ROOT, "entity", "nano_obsidian.png"))

    # Glowing crimson energy texture
    red = Image.new("RGBA", (32, 32), (255, 26, 40, 255))
    for y in range(32):
        for x in range(32):
            pulse = int(math.sin((x + y) * 0.4) * 18)
            red.putpixel((x, y), (255, max(10, 32 + pulse), max(20, 48 + pulse), 255))
    red.save(os.path.join(ROOT, "entity", "nano_crimson.png"))


def make_module_icons():
    os.makedirs(os.path.join(ROOT, "item"), exist_ok=True)

    # Nano Overdrive Core (32x32 glowing crimson core inside obsidian hex housing)
    core = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(core)
    d.polygon([(16, 3), (27, 9), (27, 23), (16, 29), (5, 23), (5, 9)], fill=(26, 28, 36, 255), outline=(195, 22, 38, 255))
    d.polygon([(16, 8), (22, 12), (22, 20), (16, 24), (10, 20), (10, 12)], fill=(255, 34, 48, 255))
    d.ellipse((13, 13, 19, 19), fill=(255, 195, 195, 255))
    core.save(os.path.join(ROOT, "item", "nano_overdrive_core.png"))

    # 5 MEGA Upgrade Module chips with crisp obsidian-crimson mini glyph
    glyphs = {
        "mega_pickaxe_module": [(9, 11, 23, 13), (15, 11, 17, 23)],
        "mega_shovel_module": [(12, 9, 20, 16), (15, 15, 17, 23)],
        "mega_axe_module": [(10, 10, 17, 17), (15, 10, 17, 23)],
        "mega_sword_module": [(15, 8, 17, 21), (11, 18, 21, 20), (15, 20, 17, 24)],
        "mega_bow_module": [(12, 9, 14, 23), (14, 9, 20, 12), (14, 20, 20, 23), (19, 12, 21, 20)],
    }
    for name, rects in glyphs.items():
        img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        dr = ImageDraw.Draw(img)
        dr.rectangle((5, 5, 27, 27), fill=(22, 24, 32, 255), outline=(72, 78, 94, 255))
        dr.rectangle((6, 6, 26, 26), outline=(225, 24, 40, 255))
        for r in rects:
            dr.rectangle(r, fill=(255, 42, 56, 255))
        img.save(os.path.join(ROOT, "item", f"{name}.png"))


if __name__ == "__main__":
    make_entity_textures()
    make_module_icons()
    print("Generated Nano Multi-Tool textures successfully.")

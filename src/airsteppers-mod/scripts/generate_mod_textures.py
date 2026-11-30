#!/usr/bin/env python3
"""Generates high-detail ethereal phantom wind textures (including seamless scrolling Breeze wind & emissive glow layers) for Air Steppers."""
import math
import os
from PIL import Image, ImageDraw

ROOT = "/home/antigravity/airsteppers-mod/src/main/resources/assets/airsteppers/textures"


def ensure_dirs():
    for sub in ("item", "entity", "models/armor"):
        os.makedirs(os.path.join(ROOT, sub), exist_ok=True)


def make_item_icon():
    """32x32 crisp ethereal silver-white winged Air Steppers boot icon."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()

    def rect(x0, y0, x1, y1, col):
        for y in range(y0, y1):
            for x in range(x0, x1):
                if 0 <= x < 32 and 0 <= y < 32:
                    px[x, y] = col

    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 16, y - 16)
            if 9.5 < d < 15.5:
                a = int((1.0 - (d - 9.5) / 6.0) * 52)
                px[x, y] = (165, 244, 255, a)

    outline = (28, 40, 54, 255)
    silver_hi = (245, 250, 255, 255)
    silver_mid = (204, 220, 236, 255)
    silver_sh = (132, 154, 178, 255)
    cyan_glow = (122, 245, 255, 255)
    cyan_core = (232, 255, 255, 255)
    wing_w = (238, 252, 255, 235)
    wing_c = (138, 238, 255, 215)

    rect(7, 8, 17, 26, outline)
    rect(7, 19, 27, 27, outline)
    rect(8, 9, 16, 25, silver_mid)
    rect(8, 20, 26, 26, silver_mid)
    rect(9, 9, 13, 24, silver_hi)
    rect(14, 9, 16, 24, silver_sh)
    rect(16, 20, 25, 22, silver_hi)
    rect(8, 24, 26, 26, (66, 86, 108, 255))
    rect(8, 13, 16, 15, cyan_glow)
    rect(10, 13, 14, 15, cyan_core)
    rect(9, 25, 24, 26, cyan_glow)

    for x0, y0, x1, y1, col in [
        (2, 4, 11, 7, wing_w),
        (1, 7, 9, 10, wing_c),
        (3, 10, 10, 13, wing_w),
        (4, 13, 9, 15, wing_c),
    ]:
        rect(x0, y0, x1, y1, col)
    for x, y in [(2, 18), (4, 19), (26, 15), (28, 14), (25, 11), (19, 6)]:
        px[x, y] = (208, 252, 255, 220)

    img.save(os.path.join(ROOT, "item", "air_steppers.png"))


def make_boots_textures():
    """64x64 base metallic silver-white armor texture + separate emissive glow/wing mask."""
    base = Image.new("RGBA", (64, 64), (214, 228, 242, 255))
    glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    db = ImageDraw.Draw(base)
    dg = ImageDraw.Draw(glow)

    # Brushed titanium/silver greave armor (0..22, 0..28)
    for y in range(28):
        for x in range(22):
            grain = int(math.sin(x * 0.55) * 6 + math.cos(y * 0.7) * 5)
            r = max(140, min(252, 222 + grain))
            g = max(155, min(255, 232 + grain))
            b = max(170, min(255, 244 + grain))
            base.putpixel((x, y), (r, g, b, 255))
    db.rectangle((0, 0, 21, 11), outline=(92, 114, 138, 255))
    db.line((0, 5, 21, 5), fill=(120, 142, 166, 255))

    # Glowing pale-cyan ankle turbine vent collar (0..22, 12..20)
    db.rectangle((0, 12, 22, 19), fill=(48, 72, 92, 255))
    dg.rectangle((0, 13, 22, 18), fill=(125, 245, 255, 235))
    for x in range(1, 22, 3):
        dg.line((x, 13, x, 18), fill=(242, 255, 255, 255))

    # Dark aerodynamic sole + glowing bottom air thruster (22..48, 0..24)
    db.rectangle((22, 0, 48, 10), fill=(52, 68, 86, 255))
    db.rectangle((24, 3, 46, 7), fill=(95, 210, 235, 255))
    dg.rectangle((24, 3, 46, 7), fill=(155, 250, 255, 240))
    db.rectangle((22, 10, 42, 24), fill=(172, 190, 210, 255))
    dg.rectangle((25, 13, 38, 19), fill=(135, 246, 255, 230))

    # Layered translucent feathered wind wing blades (0..52, 28..56)
    for y in range(28, 56):
        for x in range(52):
            fade = max(0.0, min(1.0, 1.0 - (y - 28) / 28.0))
            streak = 0.5 + 0.5 * math.sin((x * 0.45) - (y * 0.35))
            a = int((0.45 + 0.50 * fade) * (0.7 + 0.3 * streak) * 230)
            r = int(175 + fade * 78)
            g = int(240 + fade * 15)
            base.putpixel((x, y), (r, g, 255, a))
            glow.putpixel((x, y), (min(255, r + 20), 252, 255, int(a * 0.78)))

    base.save(os.path.join(ROOT, "entity", "air_steppers_boots.png"))
    glow.save(os.path.join(ROOT, "entity", "air_steppers_boots_glow.png"))


def make_wind_monster_textures():
    """128x128 ethereal phantom Wind Monster silhouette + pure-glow eyes mask."""
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    px = img.load()

    # Flowing misty translucent ghostly white/pale-cyan texture
    for y in range(128):
        for x in range(128):
            w1 = math.sin(x * 0.19 + y * 0.12) * 0.5 + 0.5
            w2 = math.sin(y * 0.29 - x * 0.14) * 0.5 + 0.5
            wisps = (w1 * 0.6 + w2 * 0.4)
            r = int(192 + wisps * 60)
            g = int(238 + wisps * 17)
            b = 255
            a = int(95 + wisps * 95)
            px[x, y] = (r, g, b, a)

    # Slightly crisper ghostly cowl mask shading (0..46, 0..22)
    for y in range(22):
        for x in range(46):
            w = math.sin(x * 0.24 + y * 0.18) * 0.5 + 0.5
            px[x, y] = (int(215 + w * 38), int(244 + w * 11), 255, int(155 + w * 65))

    # Pure luminous piercing eyes on separate RenderType.eyes texture (46..58, 14..20)
    de = ImageDraw.Draw(eyes)
    de.rectangle((45, 13, 60, 21), fill=(115, 252, 255, 255))
    de.rectangle((47, 15, 58, 19), fill=(248, 255, 255, 255))

    # Tapered bright spectral claws (94..126, 44..78)
    d = ImageDraw.Draw(img)
    for y in range(44, 78):
        t = (y - 44) / 34.0
        col = (int(248 - t * 92), int(255 - t * 10), 255, int(225 - t * 55))
        d.line((94, y, 126, y), fill=col)

    img.save(os.path.join(ROOT, "entity", "wind_monster.png"))
    eyes.save(os.path.join(ROOT, "entity", "wind_monster_eyes.png"))


def make_scrolling_wind_flow_texture():
    """128x128 SEAMLESS TILEABLE anime wind-current streak texture for RenderType.breezeWind & energySwirl."""
    W, H = 128, 128
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    tau = math.tau

    for y in range(H):
        ny = y / float(H)
        for x in range(W):
            nx = x / float(W)
            # Strictly periodic multi-octave flowing wind ribbons (tiles seamlessly in both U and V!)
            s1 = math.sin((ny * 3.0 + math.sin(nx * tau * 2.0) * 0.18) * tau)
            s2 = math.sin((ny * 6.0 - nx * 2.0 + math.cos(nx * tau * 3.0) * 0.12) * tau)
            s3 = math.sin((nx * 1.0 + ny * 4.0) * tau)
            ribbon1 = max(0.0, (s1 - 0.35) / 0.65) ** 1.6
            ribbon2 = max(0.0, (s2 - 0.45) / 0.55) ** 1.8
            mist = max(0.0, 0.5 + 0.5 * s3) * 0.22
            val = min(1.0, ribbon1 * 0.92 + ribbon2 * 0.68 + mist)

            # Soft glowing pale-cyan edges with razor-white streak cores
            core = max(0.0, (val - 0.55) / 0.45)
            r = int(150 + core * 105)
            g = int(238 + core * 17)
            b = 255
            a = int(min(255, val * 245))
            px[x, y] = (r, g, b, a)

    img.save(os.path.join(ROOT, "entity", "wind_swirl_flow.png"))


def make_wind_effects_texture():
    """64x64 soft streaked translucent white wind ribbon texture for base glowing cores."""
    img = Image.new("RGBA", (64, 64), (255, 255, 255, 255))
    px = img.load()
    for y in range(64):
        edge = math.sin((y / 63.0) * math.pi)
        for x in range(64):
            streak = 0.72 + 0.28 * math.sin((x / 64.0) * math.tau * 3.0 + (y / 64.0) * math.tau)
            a = int(min(255, max(38, (0.28 + 0.72 * (edge ** 0.75)) * streak * 255)))
            px[x, y] = (242, 253, 255, a)
    img.save(os.path.join(ROOT, "entity", "wind_effects.png"))


def make_armor_layers():
    """Transparent armor layer_1/layer_2 so custom 3D winged boots render cleanly without vanilla boxy overlap."""
    for idx in (1, 2):
        img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
        img.save(os.path.join(ROOT, "models", "armor", f"air_steppers_layer_{idx}.png"))


if __name__ == "__main__":
    ensure_dirs()
    make_item_icon()
    make_boots_textures()
    make_wind_monster_textures()
    make_scrolling_wind_flow_texture()
    make_wind_effects_texture()
    make_armor_layers()
    print("Generated upgraded seamless scrolling wind & emissive textures successfully.")

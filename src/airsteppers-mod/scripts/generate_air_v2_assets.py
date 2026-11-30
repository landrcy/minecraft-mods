#!/usr/bin/env python3
"""
Generates Air Steppers v2.0 assets:
1. Pure luminous WHITE & silver-mist textures (zero blue/cyan!) + sleek redesigned 32x32 winged boot icon
2. 10 custom synthesized Ogg Vorbis sound effects (.ogg) + sounds.json (zero vanilla wind-charge sounds!)
3. 3 custom registered particle textures + JSON definitions (wind_wisp, wind_slash_streak, ghost_mist)
"""
import json
import math
import os
import random
import struct
import subprocess
import wave
from PIL import Image, ImageDraw

RES_DIR = "/home/antigravity/airsteppers-mod/src/main/resources/assets/airsteppers"
for sub in ("textures/item", "textures/entity", "textures/models/armor", "textures/particle", "particles", "sounds"):
    os.makedirs(os.path.join(RES_DIR, sub), exist_ok=True)


def make_redesigned_boot_icon():
    """Sleek 32x32 winged aero-boots icon: sculpted silver-white silhouette with sweeping feathered wings."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    d = ImageDraw.Draw(img)

    # Soft radiant pure-white air halo behind the boot
    for y in range(32):
        for x in range(32):
            dist = math.hypot(x - 16.5, y - 16.5)
            if 6.0 < dist < 15.0:
                a = int((1.0 - abs(dist - 10.5) / 5.5) * 42)
                if a > 0:
                    px[x, y] = (242, 246, 252, a)

    dark = (36, 40, 48, 255)
    slate = (96, 104, 116, 255)
    silver = (196, 204, 214, 255)
    bright = (238, 242, 248, 255)
    pure = (255, 255, 255, 255)

    # Sweeping multi-feather pure-white wing with crisp dark outline so it pops in inventory!
    d.polygon([(2, 3), (14, 9), (12, 19), (5, 18), (0, 9)], fill=dark)
    d.polygon([(3, 4), (13, 9), (12, 12), (2, 7)], fill=pure)
    d.polygon([(2, 9), (12, 12), (11, 15), (3, 12)], fill=bright)
    d.polygon([(5, 14), (12, 15), (11, 17), (6, 17)], fill=silver)

    # Sleek tapered boot silhouette (angled dynamic aero shape, NOT a chunky L-block!)
    boot_outline = [(11, 8), (19, 8), (20, 18), (27, 21), (28, 25), (25, 27), (10, 27), (9, 21), (10, 12)]
    d.polygon(boot_outline, fill=dark)
    boot_body = [(12, 9), (18, 9), (19, 19), (26, 22), (26, 25), (11, 25), (10, 21), (11, 12)]
    d.polygon(boot_body, fill=silver)
    # Bright top highlights & sculpted shin plate
    d.polygon([(12, 9), (15, 9), (15, 24), (11, 24), (11, 13)], fill=bright)
    d.polygon([(17, 19), (25, 22), (24, 23), (17, 21)], fill=pure)
    # Dark aero sole + pure white glowing wind-emitter strip underneath!
    d.rectangle((10, 25, 26, 26), fill=dark)
    d.line((12, 26, 24, 26), fill=pure)
    # Glowing pure-white ankle air-vent collar
    d.line((11, 13, 18, 13), fill=dark)
    d.line((11, 14, 18, 14), fill=pure)
    d.line((11, 15, 18, 15), fill=slate)

    # Crisp wispy wind swoosh underneath & trailing right
    for x, y, a in [(5, 22, 180), (7, 23, 210), (8, 28, 175), (13, 29, 215), (19, 29, 235), (24, 28, 195), (28, 18, 185), (26, 15, 155)]:
        px[x, y] = (255, 255, 255, a)

    img.save(os.path.join(RES_DIR, "textures/item/air_steppers.png"))


def make_pure_white_textures():
    # 1. Pure silver-white sculpted boots + luminous white glow mask (NO blue!)
    base = Image.new("RGBA", (64, 64), (222, 226, 232, 255))
    glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    db = ImageDraw.Draw(base)
    dg = ImageDraw.Draw(glow)

    for y in range(28):
        for x in range(22):
            g = int(math.sin(x * 0.55) * 6 + math.cos(y * 0.7) * 5)
            v = max(165, min(252, 226 + g))
            base.putpixel((x, y), (v, v, min(255, v + 3), 255))
    db.rectangle((0, 0, 21, 11), outline=(95, 100, 110, 255))

    # Pure luminous white turbine vent collar
    db.rectangle((0, 12, 22, 19), fill=(58, 62, 70, 255))
    dg.rectangle((0, 13, 22, 18), fill=(246, 248, 255, 245))

    # Sole & heel thruster (dark titanium + pure white thruster glow)
    db.rectangle((22, 0, 48, 10), fill=(56, 60, 68, 255))
    dg.rectangle((24, 3, 46, 7), fill=(255, 255, 255, 245))
    db.rectangle((22, 10, 42, 24), fill=(192, 196, 204, 255))
    dg.rectangle((25, 13, 38, 19), fill=(248, 250, 255, 235))

    # Translucent pure-white feathered wings
    for y in range(28, 56):
        for x in range(52):
            fade = max(0.0, min(1.0, 1.0 - (y - 28) / 28.0))
            streak = 0.65 + 0.35 * math.sin(x * 0.4 - y * 0.3)
            a = int((0.45 + 0.50 * fade) * streak * 235)
            v = int(225 + fade * 30)
            base.putpixel((x, y), (v, v, min(255, v + 2), a))
            glow.putpixel((x, y), (255, 255, 255, int(a * 0.75)))

    base.save(os.path.join(RES_DIR, "textures/entity/air_steppers_boots.png"))
    glow.save(os.path.join(RES_DIR, "textures/entity/air_steppers_boots_glow.png"))

    # 2. Pure ghostly white / pale silver Wind Monster + piercing pure-white glowing eyes!
    wm = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    px = wm.load()
    for y in range(128):
        for x in range(128):
            w = (math.sin(x * 0.18 + y * 0.11) * 0.5 + 0.5) * 0.6 + (math.sin(y * 0.28 - x * 0.14) * 0.5 + 0.5) * 0.4
            v = int(218 + w * 37)
            a = int(85 + w * 95)
            px[x, y] = (v, v, min(255, v + 2), a)

    de = ImageDraw.Draw(eyes)
    de.rectangle((45, 13, 60, 21), fill=(255, 255, 255, 255))
    wm.save(os.path.join(RES_DIR, "textures/entity/wind_monster.png"))
    eyes.save(os.path.join(RES_DIR, "textures/entity/wind_monster_eyes.png"))

    # 3. Soft wispy PURE WHITE seamless flowing wind stream (NO harsh striped blue rings!)
    W, H = 128, 128
    flow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    fpx = flow.load()
    tau = math.tau
    for y in range(H):
        ny = y / float(H)
        for x in range(W):
            nx = x / float(W)
            # Soft silky wind mist with gentle periodic bright wisps (NO harsh thin concentric rings!)
            s1 = 0.5 + 0.5 * math.sin((ny * 2.0 + math.sin(nx * tau) * 0.15) * tau)
            s2 = 0.5 + 0.5 * math.sin((ny * 4.0 - nx * 1.0) * tau)
            mist = (s1 ** 1.4) * 0.65 + (s2 ** 2.2) * 0.35
            a = int(min(235, max(0, (mist - 0.12) * 260)))
            v = int(236 + mist * 19)
            fpx[x, y] = (v, v, min(255, v + 2), a)
    flow.save(os.path.join(RES_DIR, "textures/entity/wind_swirl_flow.png"))

    # 4. Soft pure-white core texture
    fx = Image.new("RGBA", (64, 64), (255, 255, 255, 255))
    fxp = fx.load()
    for y in range(64):
        edge = math.sin((y / 63.0) * math.pi)
        for x in range(64):
            a = int(min(255, max(28, (edge ** 0.7) * 245)))
            fxp[x, y] = (252, 253, 255, a)
    fx.save(os.path.join(RES_DIR, "textures/entity/wind_effects.png"))

    for idx in (1, 2):
        Image.new("RGBA", (64, 32), (0, 0, 0, 0)).save(os.path.join(RES_DIR, f"textures/models/armor/air_steppers_layer_{idx}.png"))


def write_ogg(samples, filename, sr=44100):
    wav_path = f"/tmp/air_{filename}.wav"
    ogg_path = os.path.join(RES_DIR, "sounds", f"{filename}.ogg")
    peak = max((abs(s) for s in samples), default=1.0)
    scale = 0.88 / max(peak, 1e-5)
    with wave.open(wav_path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        frames = bytearray()
        for s in samples:
            frames += struct.pack("<h", max(-32767, min(32767, int(s * scale * 32767))))
        wf.writeframes(frames)
    subprocess.run(["ffmpeg", "-y", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "5", ogg_path],
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=True)
    os.remove(wav_path)


def biquad_bp(noise, sr, f_curve, q_curve):
    """True 2nd-order resonant bandpass filter (constant-skirt/peak gain) for realistic howling & rushing wind."""
    n = len(noise)
    out = [0.0] * n
    x1 = x2 = y1 = y2 = 0.0
    for i in range(n):
        fc = max(45.0, min(sr * 0.42, f_curve[i]))
        Q = max(0.45, q_curve[i])
        w0 = math.tau * fc / sr
        cw = math.cos(w0)
        sw = math.sin(w0)
        alpha = sw / (2.0 * Q)
        b0 = alpha
        b1 = 0.0
        b2 = -alpha
        a0 = 1.0 + alpha
        a1 = -2.0 * cw
        a2 = 1.0 - alpha
        x0 = noise[i]
        y0 = (b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0
        x2, x1 = x1, x0
        y2, y1 = y1, y0
        out[i] = y0
    return out


def pink_noise(n, rng):
    """Smooth 1/f pink noise — the acoustic foundation of natural rushing wind."""
    b0 = b1 = b2 = b3 = b4 = b5 = b6 = 0.0
    out = [0.0] * n
    for i in range(n):
        w = rng.random() * 2.0 - 1.0
        b0 = 0.99886 * b0 + w * 0.0555179
        b1 = 0.99332 * b1 + w * 0.0750759
        b2 = 0.96900 * b2 + w * 0.1538520
        b3 = 0.86650 * b3 + w * 0.3104856
        b4 = 0.55000 * b4 + w * 0.5329522
        b5 = -0.7616 * b5 - w * 0.0168980
        out[i] = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362) * 0.14
        b6 = w * 0.115926
    return out


def wind_gust(sr, dur, f_lo, f_hi, q_lo, q_hi, attack, decay, rng, whistle=0.0):
    """Layered natural wind gust: low rushing air body + mid turbulent breeze + optional airy whistle."""
    n = int(sr * dur)
    pn = pink_noise(n, rng)
    wn = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    fc_body = [f_lo + (f_hi - f_lo) * (i / max(1, n - 1)) for i in range(n)]
    q_body = [q_lo + (q_hi - q_lo) * (i / max(1, n - 1)) for i in range(n)]
    body = biquad_bp(pn, sr, fc_body, q_body)

    fc_air = [min(6500.0, f * 2.4 + 420.0) for f in fc_body]
    q_air = [0.95] * n
    air = biquad_bp(wn, sr, fc_air, q_air)

    wh = [0.0] * n
    if whistle > 0.0:
        fc_w = [min(4200.0, f * 1.65) for f in fc_body]
        wh = biquad_bp(pn, sr, fc_w, [7.5] * n)

    out = [0.0] * n
    for i in range(n):
        u = i / max(1, n - 1)
        env = min(1.0, u / max(1e-4, attack)) * math.exp(-max(0.0, u - attack) * decay)
        # Organic subtle gust flutter
        flut = 0.86 + 0.14 * math.sin(u * math.tau * 3.5)
        out[i] = (body[i] * 1.45 + air[i] * 0.42 + wh[i] * whistle) * env * flut
    return out


def synth_air_sounds():
    sr = 44100
    rng = random.Random(202)

    # 1. air_jump.ogg: Crisp upward rushing gust of air ("fwoosh!") — pure organic wind!
    s = wind_gust(sr, 0.34, 340.0, 1450.0, 1.3, 2.2, attack=0.10, decay=4.6, rng=rng, whistle=0.22)
    write_ogg(s, "air_jump")

    # 2. hover_hum.ogg: Soft billowing breeze & swirling updraft wind
    s = wind_gust(sr, 0.58, 280.0, 620.0, 1.8, 2.8, attack=0.25, decay=2.1, rng=rng, whistle=0.35)
    write_ogg(s, "hover_hum")

    # 3. rocket_launch.ogg: Heavy pressure-wave wind burst erupting into roaring high-speed jet-stream gale!
    n = int(sr * 0.85)
    g1 = wind_gust(sr, 0.85, 190.0, 1280.0, 0.85, 1.9, attack=0.05, decay=2.4, rng=rng, whistle=0.38)
    g2 = wind_gust(sr, 0.85, 950.0, 320.0, 1.4, 1.1, attack=0.12, decay=2.2, rng=rng, whistle=0.25)
    write_ogg([g1[i] * 1.2 + g2[i] * 0.9 for i in range(n)], "rocket_launch")

    # 4. air_brake.ogg: Sharp decelerating wash of rushing air stopping dead
    s = wind_gust(sr, 0.32, 1650.0, 310.0, 1.6, 1.0, attack=0.08, decay=5.2, rng=rng, whistle=0.18)
    write_ogg(s, "air_brake")

    # 5. wind_lance.ogg: Fast sharp whipping air-cut ("whip-fshh!")
    s = wind_gust(sr, 0.28, 720.0, 2600.0, 1.5, 2.8, attack=0.06, decay=5.8, rng=rng, whistle=0.42)
    write_ogg(s, "wind_lance")

    # 6. crescent_slash.ogg: Huge sweeping hurricane gale blade tearing through the air!
    n = int(sr * 0.72)
    g1 = wind_gust(sr, 0.72, 1850.0, 290.0, 1.4, 2.2, attack=0.07, decay=2.9, rng=rng, whistle=0.55)
    g2 = wind_gust(sr, 0.72, 320.0, 1100.0, 1.0, 1.6, attack=0.05, decay=3.4, rng=rng, whistle=0.25)
    write_ogg([g1[i] + g2[i] * 0.95 for i in range(n)], "crescent_slash")

    # 7. ghost_emerge.ogg: Deep howling canyon-wind tempest rising like a phantom gale!
    n = int(sr * 1.05)
    pn = pink_noise(n, rng)
    fc1 = [180.0 + 420.0 * math.sin((i / n) * math.pi) for i in range(n)]
    fc2 = [340.0 + 780.0 * math.sin((i / n) * math.pi) for i in range(n)]
    low_howl = biquad_bp(pn, sr, fc1, [3.2] * n)
    hi_howl = biquad_bp(pn, sr, fc2, [6.5] * n)
    rush = wind_gust(sr, 1.05, 240.0, 920.0, 0.9, 1.6, attack=0.18, decay=1.8, rng=rng, whistle=0.3)
    write_ogg([(low_howl[i] * 1.3 + hi_howl[i] * 0.85 + rush[i]) * math.sin((i / n) * math.pi) for i in range(n)], "ghost_emerge")

    # 8. soul_rip.ogg: Eerie rushing inward draft + airy ghostly sigh
    n = int(sr * 0.65)
    g1 = wind_gust(sr, 0.65, 360.0, 1680.0, 2.4, 6.2, attack=0.32, decay=3.6, rng=rng, whistle=0.75)
    write_ogg(g1, "soul_rip")

    # 9. gale_blink.ogg: Crisp rapid directional air-dash / wind-step ("FWSHH!")
    s = wind_gust(sr, 0.26, 2100.0, 480.0, 1.3, 1.8, attack=0.05, decay=6.2, rng=rng, whistle=0.35)
    write_ogg(s, "gale_blink")

    # 10. cyclone_pull.ogg: Spinning tornado wind vortex sucking inward then erupting in an updraft roar!
    n = int(sr * 0.82)
    pn = pink_noise(n, rng)
    fc = [260.0 + 980.0 * ((i / n) ** 1.3) + 180.0 * math.sin(i / sr * 36.0) for i in range(n)]
    vort = biquad_bp(pn, sr, fc, [2.8] * n)
    rush = wind_gust(sr, 0.82, 220.0, 1200.0, 1.0, 1.8, attack=0.15, decay=2.0, rng=rng, whistle=0.45)
    write_ogg([(vort[i] * 1.2 + rush[i]) * (0.75 + 0.25 * math.sin(i / sr * 42.0)) for i in range(n)], "cyclone_pull")

    names = ("air_jump", "hover_hum", "rocket_launch", "air_brake", "wind_lance",
             "crescent_slash", "ghost_emerge", "soul_rip", "gale_blink", "cyclone_pull")
    sounds_json = {nm: {"subtitle": f"subtitles.airsteppers.{nm}", "sounds": [{"name": f"airsteppers:{nm}", "stream": False}]} for nm in names}
    with open(os.path.join(RES_DIR, "sounds.json"), "w") as f:
        json.dump(sounds_json, f, indent=2)
    print("Synthesized 10 authentic multi-band rushing-wind .ogg sounds + sounds.json.")


def make_custom_particles():
    # 1. wind_wisp.png (16x16 sleek curved pure-white anime wind curl)
    w = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    dw = ImageDraw.Draw(w)
    dw.arc((2, 2, 14, 14), start=20, end=230, fill=(255, 255, 255, 235), width=2)
    dw.arc((4, 4, 12, 12), start=45, end=210, fill=(235, 240, 248, 175), width=1)
    w.save(os.path.join(RES_DIR, "textures/particle/wind_wisp.png"))

    # 2. wind_slash_streak.png (16x16 razor-sharp pure white slash streak)
    sl = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    ds = ImageDraw.Draw(sl)
    ds.line((1, 14, 14, 1), fill=(235, 240, 248, 185), width=3)
    ds.line((2, 13, 13, 2), fill=(255, 255, 255, 255), width=1)
    sl.save(os.path.join(RES_DIR, "textures/particle/wind_slash_streak.png"))

    # 3. ghost_mist.png (16x16 soft luminous white spectral mist puff)
    gm = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    gpx = gm.load()
    for y in range(16):
        for x in range(16):
            dist = math.hypot(x - 7.5, y - 7.5)
            if dist < 7.5:
                a = int(((1.0 - dist / 7.5) ** 1.6) * 215)
                gpx[x, y] = (248, 250, 255, a)
    gm.save(os.path.join(RES_DIR, "textures/particle/ghost_mist.png"))

    for pname in ("wind_wisp", "wind_slash_streak", "ghost_mist"):
        with open(os.path.join(RES_DIR, "particles", f"{pname}.json"), "w") as f:
            json.dump({"textures": [f"airsteppers:{pname}"]}, f)
    print("Generated 3 custom pure-white Air Steppers particles & textures.")


if __name__ == "__main__":
    make_redesigned_boot_icon()
    make_pure_white_textures()
    synth_air_sounds()
    make_custom_particles()

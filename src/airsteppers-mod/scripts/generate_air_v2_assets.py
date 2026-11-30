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


def bandpass_noise(n, sr, f_start, f_end, rng):
    """Simple smooth swept resonant filtered noise for realistic crisp anime wind audio!"""
    out = [0.0] * n
    y1 = y2 = 0.0
    for i in range(n):
        u = i / max(1, n - 1)
        fc = f_start + (f_end - f_start) * u
        alpha = min(0.95, math.tau * fc / sr)
        x = rng.random() * 2.0 - 1.0
        # 1-pole LP minus 2nd LP = smooth resonant airy band!
        y1 += alpha * (x - y1)
        y2 += (alpha * 0.45) * (y1 - y2)
        out[i] = y1 - y2
    return out


def synth_air_sounds():
    sr = 44100
    rng = random.Random(101)

    # 1. air_jump.ogg: Crisp kinetic pressurized air-step snap-whoosh (0.28s, totally distinct from vanilla wind charge!)
    n = int(sr * 0.28)
    bn = bandpass_noise(n, sr, 950.0, 2900.0, rng)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        u = i / n
        f = 160.0 + 480.0 * math.exp(-t * 28.0)
        ph += math.tau * f / sr
        snap = math.sin(ph) * math.exp(-t * 22.0) * 0.65
        whoosh = bn[i] * math.sin(u * math.pi) * math.exp(-t * 6.0) * 2.4
        s.append(snap + whoosh)
    write_ogg(s, "air_jump")

    # 2. hover_hum.ogg: Soft airy levitation wind coil (0.45s)
    n = int(sr * 0.45)
    bn = bandpass_noise(n, sr, 500.0, 1400.0, rng)
    s = [bn[i] * math.sin((i / n) * math.pi) * 2.2 + math.sin(math.tau * (220 + 140 * (i / n)) * (i / sr)) * math.sin((i / n) * math.pi) * 0.22 for i in range(n)]
    write_ogg(s, "hover_hum")

    # 3. rocket_launch.ogg: Dramatic sonic white-air boom + supersonic rush (0.68s)
    n = int(sr * 0.68)
    bn = bandpass_noise(n, sr, 2800.0, 650.0, rng)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        f = 48.0 + 220.0 * math.exp(-t * 16.0)
        ph += math.tau * f / sr
        boom = math.tanh(math.sin(ph) * 1.9) * math.exp(-t * 5.8) * 0.88
        gale = bn[i] * math.exp(-t * 2.4) * 2.6
        s.append(boom + gale)
    write_ogg(s, "rocket_launch")

    # 4. air_brake.ogg: Crisp pressurized air-stop hiss (0.26s)
    n = int(sr * 0.26)
    bn = bandpass_noise(n, sr, 2400.0, 700.0, rng)
    s = [bn[i] * math.exp(-(i / sr) * 10.0) * 2.5 for i in range(n)]
    write_ogg(s, "air_brake")

    # 5. wind_lance.ogg: Razor whipping air dagger cut (0.24s)
    n = int(sr * 0.24)
    bn = bandpass_noise(n, sr, 1200.0, 3800.0, rng)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        f = 580.0 + 1800.0 * math.exp(-t * 24.0)
        ph += math.tau * f / sr
        s.append(bn[i] * math.exp(-t * 10.0) * 2.5 + math.sin(ph) * math.exp(-t * 19.0) * 0.55)
    write_ogg(s, "wind_lance")

    # 6. crescent_slash.ogg: Deep howling anime tempest crescent gale (0.62s)
    n = int(sr * 0.62)
    bn = bandpass_noise(n, sr, 2600.0, 520.0, rng)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        u = i / n
        f = 320.0 + 950.0 * math.exp(-t * 8.5)
        ph += math.tau * f / sr
        howl = math.sin(ph) * math.exp(-t * 4.5) * 0.52
        rip = bn[i] * (math.sin(u * math.pi) ** 0.55) * 2.8
        sub = math.sin(math.tau * 72.0 * t) * math.exp(-t * 6.5) * 0.55
        s.append(howl + rip + sub)
    write_ogg(s, "crescent_slash")

    # 7. ghost_emerge.ogg: Haunting echoing Wind Monster emergence roar! (0.95s)
    n = int(sr * 0.95)
    bn = bandpass_noise(n, sr, 420.0, 1900.0, rng)
    s = []
    ph1 = ph2 = 0.0
    for i in range(n):
        t = i / sr
        u = i / n
        f1 = 92.0 + 165.0 * math.sin(u * math.pi)
        f2 = f1 * 1.498
        ph1 += math.tau * f1 / sr
        ph2 += math.tau * f2 / sr
        env = math.sin(u * math.pi) ** 0.7
        roar = math.tanh((math.sin(ph1) + 0.6 * math.sin(ph2)) * 1.6) * env * 0.72
        gale = bn[i] * env * 2.4
        s.append(roar + gale)
    write_ogg(s, "ghost_emerge")

    # 8. soul_rip.ogg: Eerie wind vacuum inhale + crystalline spirit chime (0.58s)
    n = int(sr * 0.58)
    bn = bandpass_noise(n, sr, 600.0, 2600.0, rng)
    s = []
    for i in range(n):
        t = i / sr
        u = i / n
        chime = (math.sin(math.tau * 880.0 * t) + 0.5 * math.sin(math.tau * 1318.5 * t)) * math.exp(-t * 5.2) * 0.55
        suck = bn[i] * (u ** 1.2) * math.exp(-t * 3.0) * 2.1
        s.append(chime + suck)
    write_ogg(s, "soul_rip")

    # 9. gale_blink.ogg: Instant wind-step teleport snap (0.22s)
    n = int(sr * 0.22)
    bn = bandpass_noise(n, sr, 3400.0, 900.0, rng)
    s = [bn[i] * math.exp(-(i / sr) * 14.0) * 2.8 + math.sin(math.tau * 1420.0 * (i / sr)) * math.exp(-(i / sr) * 32.0) * 0.5 for i in range(n)]
    write_ogg(s, "gale_blink")

    # 10. cyclone_pull.ogg: Vortex spiral suction + sky-launch burst (0.72s)
    n = int(sr * 0.72)
    bn = bandpass_noise(n, sr, 450.0, 2400.0, rng)
    s = []
    for i in range(n):
        t = i / sr
        u = i / n
        mod = 0.65 + 0.35 * math.sin(t * 48.0)
        burst = math.sin(math.tau * 85.0 * (t - 0.36)) * math.exp(-(t - 0.36) * 10.0) * 0.85 if t >= 0.36 else 0.0
        s.append(bn[i] * mod * math.sin(u * math.pi) * 2.6 + burst)
    write_ogg(s, "cyclone_pull")

    names = ("air_jump", "hover_hum", "rocket_launch", "air_brake", "wind_lance",
             "crescent_slash", "ghost_emerge", "soul_rip", "gale_blink", "cyclone_pull")
    sounds_json = {nm: {"subtitle": f"subtitles.airsteppers.{nm}", "sounds": [{"name": f"airsteppers:{nm}", "stream": False}]} for nm in names}
    with open(os.path.join(RES_DIR, "sounds.json"), "w") as f:
        json.dump(sounds_json, f, indent=2)
    print("Synthesized 10 custom Air Steppers .ogg sounds + sounds.json.")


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

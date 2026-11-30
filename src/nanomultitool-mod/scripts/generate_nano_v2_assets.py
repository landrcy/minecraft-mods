#!/usr/bin/env python3
"""
Generates Nano Multi-Tool v2.0 assets:
1. Copies exact 256x256 nano_mega_diffuse.png & nano_mega_glow.png textures
2. Code-generates NanoMegaRigData.java directly from build_mega_multitool.py (EXACT 23 bones, 40 UV-mapped boxes, 12 poses!)
3. Synthesizes 7 custom sci-fi Ogg Vorbis sound effects (.ogg) + sounds.json
4. Generates 3 custom particle textures + particle JSON definitions
"""
import importlib.util
import json
import math
import os
import random
import shutil
import struct
import subprocess
import wave
from PIL import Image, ImageDraw

MOD_DIR = "/home/antigravity/nanomultitool-mod"
RES_DIR = os.path.join(MOD_DIR, "src/main/resources/assets/nanomultitool")
JAVA_CLIENT = os.path.join(MOD_DIR, "src/main/java/com/nanomultitool/client")

for d in ("textures/entity", "textures/particle", "particles", "sounds"):
    os.makedirs(os.path.join(RES_DIR, d), exist_ok=True)


def export_exact_rig_and_textures():
    spec = importlib.util.spec_from_file_location("mega_mod", "/home/antigravity/nano-multitool/build_mega_multitool.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)

    # Copy exact 256x256 textures from nano-multitool
    diffuse_dst = os.path.join(RES_DIR, "textures/entity/nano_mega_diffuse.png")
    glow_dst = os.path.join(RES_DIR, "textures/entity/nano_mega_glow.png")
    bloom_dst = os.path.join(RES_DIR, "textures/entity/nano_mega_bloom.png")
    shutil.copy("/home/antigravity/nano-multitool/nano_mega_diffuse.png", diffuse_dst)
    shutil.copy("/home/antigravity/nano-multitool/nano_mega_glow.png", glow_dst)

    # Generate soft additive crimson ambient bloom atlas (pure black background + Gaussian-blurred crimson glow!)
    from PIL import ImageFilter
    glow_im = Image.open(glow_dst).convert("RGBA")
    r_ch, g_ch, b_ch, a_ch = glow_im.split()
    # Premultiply onto black so RenderType.eyes (additive blend) adds pure luminous crimson halo with zero dark seams
    black_bg = Image.new("RGBA", glow_im.size, (0, 0, 0, 255))
    comp = Image.alpha_composite(black_bg, glow_im).convert("RGB")
    soft = comp.filter(ImageFilter.GaussianBlur(radius=2.2))
    wide = comp.filter(ImageFilter.GaussianBlur(radius=4.2))
    sp = soft.load()
    wp = wide.load()
    cp = comp.load()
    bloom_im = Image.new("RGBA", glow_im.size, (0, 0, 0, 255))
    bp = bloom_im.load()
    for y in range(glow_im.height):
        for x in range(glow_im.width):
            cr, cg, cb = cp[x, y]
            sr, sg, sb = sp[x, y]
            wr, wg, wb = wp[x, y]
            rr = min(255, int(cr * 0.55 + sr * 1.15 + wr * 0.85))
            gg = min(255, int(cg * 0.35 + sg * 0.45 + wg * 0.25))
            bb = min(255, int(cb * 0.40 + sb * 0.52 + wb * 0.32))
            bp[x, y] = (rr, gg, bb, 255)
    bloom_im.save(bloom_dst)
    print(f"Generated additive ambient bloom atlas: {bloom_dst}")

    # Reproduce exact UVPacker layout
    bones = mod.build_skeleton()
    packer = mod.UVPacker(mod.TEX_W, mod.TEX_H)
    bone_idx = {b["name"]: i for i, b in enumerate(bones)}

    lines = [
        "package com.nanomultitool.client;",
        "",
        "/**",
        " * AUTO-GENERATED exact 40-cube, 23-bone monolithic Blockbench rig & 256x256 UV layout",
        " * from build_mega_multitool.py so the in-game model is 100% identical to the showcase.",
        " */",
        "public final class NanoMegaRigData {",
        "    public static final float TEX_W = 256.0F;",
        "    public static final float TEX_H = 256.0F;",
        "",
        "    public record BoxDef(float x, float y, float z, float dx, float dy, float dz, int u, int v, int ix, int iy, int iz) {}",
        "    public record BoneDef(String name, int parentIndex, BoxDef[] boxes) {}",
        "",
        "    public static final int BONE_COUNT = " + str(len(bones)) + ";",
        "    public static final BoneDef[] BONES = new BoneDef[] {",
    ]

    for b in bones:
        pidx = -1 if b["parent"] is None else bone_idx[b["parent"]]
        box_strs = []
        for bname, x, y, z, dx, dy, dz, style in b["boxes"]:
            u, v, ix, iy, iz = packer.alloc(dx, dy, dz, res=2)
            box_strs.append(f"new BoxDef({x}F, {y}F, {z}F, {dx}F, {dy}F, {dz}F, {u}, {v}, {ix}, {iy}, {iz})")
        lines.append(f'        new BoneDef("{b["name"]}", {pidx}, new BoxDef[]{{' + ", ".join(box_strs) + "}),")
    lines.append("    };")
    lines.append("")

    # Export all 12 exact poses: 0..5 Base (pick, shovel, axe, sword, bow_idle, bow_drawn), 6..11 Mega
    pose_names = [
        "pickaxe", "shovel", "axe", "sword", "bow_idle", "bow_drawn",
        "mega_pickaxe", "mega_shovel", "mega_axe", "mega_sword", "mega_bow_idle", "mega_bow_drawn",
    ]
    all_poses = dict(mod.POSES)
    all_poses["mega_bow_idle"] = mod.make_bow_pose(0.0, mega=True)
    all_poses["mega_bow_drawn"] = mod.make_bow_pose(1.0, mega=True)

    lines.append("    // [poseIndex][boneIndex][9: px, py, pz, rx, ry, rz, sx, sy, sz]")
    lines.append("    public static final float[][][] POSES = new float[][][] {")
    for pname in pose_names:
        pmap = all_poses[pname]
        lines.append(f"        {{ // {pname}")
        for b in bones:
            vals = pmap[b["name"]]
            vstr = ", ".join(f"{float(v):.4f}F" for v in vals)
            lines.append(f"            {{{vstr}}},")
        lines.append("        },")
    lines.append("    };")
    lines.append("}")

    out_java = os.path.join(JAVA_CLIENT, "NanoMegaRigData.java")
    with open(out_java, "w") as f:
        f.write("\n".join(lines) + "\n")
    print(f"Generated exact 40-cube Java rig: {out_java}")


def write_ogg(samples, filename, sr=44100):
    wav_path = f"/tmp/{filename}.wav"
    ogg_path = os.path.join(RES_DIR, "sounds", f"{filename}.ogg")
    peak = max((abs(s) for s in samples), default=1.0)
    scale = 0.90 / max(peak, 1e-5)
    with wave.open(wav_path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        frames = bytearray()
        for s in samples:
            val = max(-32767, min(32767, int(s * scale * 32767)))
            frames += struct.pack("<h", val)
        wf.writeframes(frames)
    subprocess.run(["ffmpeg", "-y", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "6", ogg_path],
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=True)
    os.remove(wav_path)


def biquad_bp(samples, sr, f_func, q_val):
    """Time-varying resonant biquad bandpass filter for authentic metallic scrapes, servos & plasma blasts."""
    out = [0.0] * len(samples)
    x1 = x2 = y1 = y2 = 0.0
    for i, x in enumerate(samples):
        fc = max(45.0, min(sr * 0.44, f_func(i / sr)))
        w0 = math.tau * fc / sr
        cw = math.cos(w0)
        sw = math.sin(w0)
        alpha = sw / (2.0 * q_val)
        b0 = alpha
        b2 = -alpha
        a0 = 1.0 + alpha
        a1 = -2.0 * cw
        a2 = 1.0 - alpha
        y = (b0 * x + b2 * x2 - a1 * y1 - a2 * y2) / a0
        out[i] = y
        x2, x1 = x1, x
        y2, y1 = y1, y
    return out


def metal_clank(n, sr, hit_t, base_freq, decay=26.0, amp=1.0, rng=None):
    """Physical-modeling forged titanium/steel strike using real inharmonic plate modes + sharp impact transient."""
    modes = [
        (1.000, 1.00, 1.0),
        (1.483, 0.72, 1.2),
        (2.194, 0.65, 1.45),
        (2.756, 0.58, 1.7),
        (3.812, 0.44, 2.0),
        (5.404, 0.34, 2.4),
        (7.180, 0.22, 3.1),
    ]
    out = [0.0] * n
    start = int(hit_t * sr)
    for i in range(max(0, start), n):
        dt = (i - start) / sr
        if dt > 0.45:
            break
        v = 0.0
        for ratio, w, dmult in modes:
            v += math.sin(math.tau * base_freq * ratio * dt) * math.exp(-dt * decay * dmult) * w
        # Metallic impact transient crunch in first 6ms
        if dt < 0.009 and rng is not None:
            v += (rng.random() * 2.0 - 1.0) * math.exp(-dt * 420.0) * 1.45
        out[i] = v * amp
    return out


def comb_metal(samples, delay_samples, feedback=0.78):
    """Short feedback comb resonator turns noise/gears into cold forged steel sliding & locking."""
    out = [0.0] * len(samples)
    d = max(4, int(delay_samples))
    for i, x in enumerate(samples):
        prev = out[i - d] if i >= d else 0.0
        out[i] = x + prev * feedback
    return out


def synth_nano_sounds():
    sr = 44100
    rng = random.Random(77)

    # 1. morph_shift.ogg (0.54s): Heavy Iron-Man / Titanium exo-weapon mechanical reconfiguration + magnetic CLANK!
    n = int(sr * 0.54)
    raw_noise = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    # Metallic armor plate slide (narrow resonant bandpass sweeping through steel formant + comb resonance)
    slide_bp = biquad_bp(raw_noise, sr, lambda t: 620.0 + 1450.0 * (t / 0.38) if t < 0.38 else 420.0, 5.5)
    slide_steel = comb_metal(slide_bp, sr / 740.0, 0.72)
    # Industrial actuator motor whir (rich harmonically-saturated mechanical drive, NOT a toy sine!)
    servo = [0.0] * n
    ph = 0.0
    for i in range(n):
        t = i / sr
        if t < 0.38:
            u = t / 0.38
            f = 88.0 + 165.0 * (u ** 1.2)
            ph += math.tau * f / sr
            # Gritty saw/square-ish industrial motor wave
            saw = 2.0 * ((ph / math.tau) % 1.0) - 1.0
            env = math.sin(u * math.pi) * 0.42
            servo[i] = math.tanh(saw * 2.2) * env
    servo_filt = biquad_bp(servo, sr, lambda t: 380.0 + 620.0 * min(1.0, t / 0.36), 2.4)

    # Staggered titanium ratchet teeth clicks + HEAVY magnetic steel lock CLANK at 0.36s!
    clicks = [0.0] * n
    for ct, cf, dec, a in (
        (0.03, 980.0, 58.0, 0.55),
        (0.09, 1260.0, 62.0, 0.62),
        (0.16, 1140.0, 55.0, 0.68),
        (0.24, 1480.0, 52.0, 0.75),
        (0.35, 520.0, 20.0, 1.35),   # Heavy titanium breech SLAM!
        (0.37, 1340.0, 32.0, 0.90),  # Crisp metallic locking pin latch!
    ):
        c = metal_clank(n, sr, ct, cf, decay=dec, amp=a, rng=rng)
        for i in range(n):
            clicks[i] += c[i]

    s = [0.0] * n
    for i in range(n):
        t = i / sr
        slide_env = math.sin(min(1.0, t / 0.36) * math.pi) if t < 0.36 else 0.0
        # Sub-bass hydraulic lock thud at 0.35s
        thud = 0.0
        if t >= 0.35:
            dt = t - 0.35
            thud = math.sin(math.tau * (48.0 + 75.0 * math.exp(-dt * 30.0)) * dt) * math.exp(-dt * 14.0) * 1.15
        s[i] = math.tanh((slide_steel[i] * slide_env * 0.65 + servo_filt[i] * 0.95 + clicks[i] * 0.75 + thud) * 1.1)
    write_ogg(s, "morph_shift")

    # 2. charge_hum.ogg (0.55s): Deep industrial electromagnetic reactor core + metallic turbine spool
    n = int(sr * 0.55)
    raw = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    arc = biquad_bp(raw, sr, lambda t: 1800.0 + 1600.0 * (t / 0.55), 4.5)
    s = [0.0] * n
    ph1 = ph2 = ph3 = 0.0
    for i in range(n):
        t = i / sr
        u = i / n
        f0 = 58.0 + 68.0 * (u ** 1.4)
        ph1 += math.tau * f0 / sr
        ph2 += math.tau * (f0 * 2.01) / sr
        ph3 += math.tau * (f0 * 4.73) / sr  # Inharmonic metallic turbine overtone
        env = (u ** 0.55) * (1.0 - max(0.0, (u - 0.86) / 0.14))
        core = math.tanh((math.sin(ph1) * 0.85 + math.sin(ph2) * 0.55 + math.sin(ph3) * 0.28) * 1.8)
        s[i] = (core * 0.78 + arc[i] * 0.38) * env
    write_ogg(s, "charge_hum")

    # 3. nano_strike.ogg (0.42s): Heavy forged-titanium cleave + metallic steel ring + deep plasma impact
    n = int(sr * 0.42)
    raw = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    whoosh = biquad_bp(raw, sr, lambda t: 1650.0 * math.exp(-t * 9.5) + 260.0, 3.2)
    steel_whoosh = comb_metal(whoosh, sr / 510.0, 0.68)
    clang = metal_clank(n, sr, 0.015, 440.0, decay=18.0, amp=1.05, rng=rng)
    s = [0.0] * n
    ph = 0.0
    for i in range(n):
        t = i / sr
        f_sub = 44.0 + 115.0 * math.exp(-t * 26.0)
        ph += math.tau * f_sub / sr
        sub = math.sin(ph) * math.exp(-t * 10.5) * 1.15
        w_env = math.exp(-t * 11.0)
        s[i] = math.tanh((sub + steel_whoosh[i] * w_env * 0.9 + clang[i] * 0.65) * 1.15)
    write_ogg(s, "nano_strike")

    # 4. bow_draw.ogg (0.65s): Mechanical compound bow steel-cable tension ratchet + rail capacitor charge
    n = int(sr * 0.65)
    raw = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    cable = biquad_bp(raw, sr, lambda t: 480.0 + 1350.0 * (t / 0.65), 7.0)
    cable_metal = comb_metal(cable, sr / 310.0, 0.78)
    ratchets = [0.0] * n
    for k in range(7):
        ct = 0.04 + k * 0.075
        c = metal_clank(n, sr, ct, 920.0 + k * 140.0, decay=68.0, amp=0.45 + k * 0.05, rng=rng)
        for i in range(n):
            ratchets[i] += c[i]
    s = [0.0] * n
    ph = 0.0
    for i in range(n):
        t = i / sr
        u = i / n
        ph += math.tau * (72.0 + 135.0 * u) / sr
        hum = math.tanh(math.sin(ph) * 1.8) * (u ** 0.8) * 0.35
        env = math.sin(min(1.0, u * 1.05) * math.pi * 0.92)
        s[i] = (cable_metal[i] * env * 0.42 + ratchets[i] * 0.68 + hum)
    write_ogg(s, "bow_draw")

    # 5. bow_fire.ogg (0.36s): Sharp electromagnetic rail latch snap + steel string twang + supersonic crack
    n = int(sr * 0.36)
    raw = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    crack = biquad_bp(raw, sr, lambda t: 2800.0 * math.exp(-t * 22.0) + 420.0, 2.2)
    latch = metal_clank(n, sr, 0.0, 680.0, decay=34.0, amp=1.0, rng=rng)
    s = [0.0] * n
    ph = 0.0
    for i in range(n):
        t = i / sr
        f = 120.0 + 620.0 * math.exp(-t * 26.0)
        ph += math.tau * f / sr
        twang = math.tanh((math.sin(ph) + 0.55 * math.sin(ph * 2.13)) * 1.7) * math.exp(-t * 14.0)
        s[i] = math.tanh((twang * 0.85 + crack[i] * math.exp(-t * 15.0) * 1.2 + latch[i] * 0.72) * 1.1)
    write_ogg(s, "bow_fire")

    # 6. mega_bow_fire.ogg (0.68s): Massive railgun capacitor blast + heavy steel breech recoil CLANG + sub-bass shockwave
    n = int(sr * 0.68)
    raw = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    blast = biquad_bp(raw, sr, lambda t: 2600.0 * math.exp(-t * 12.0) + 210.0, 1.8)
    barrel_ring = metal_clank(n, sr, 0.005, 360.0, decay=11.0, amp=1.15, rng=rng)
    breech = metal_clank(n, sr, 0.14, 780.0, decay=28.0, amp=0.85, rng=rng)
    s = [0.0] * n
    ph = 0.0
    for i in range(n):
        t = i / sr
        f_sub = 38.0 + 185.0 * math.exp(-t * 20.0)
        ph += math.tau * f_sub / sr
        sub = math.tanh(math.sin(ph) * 2.2) * math.exp(-t * 5.8) * 1.25
        s[i] = math.tanh((sub + blast[i] * math.exp(-t * 6.5) * 1.35 + barrel_ring[i] * 0.68 + breech[i] * 0.55) * 1.15)
    write_ogg(s, "mega_bow_fire")

    # 7. mega_plasma_boom.ogg (0.95s): Deep industrial plasma detonation + metallic shatter resonance + seismic sub-bass
    n = int(sr * 0.95)
    raw = [rng.random() * 2.0 - 1.0 for _ in range(n)]
    roar = biquad_bp(raw, sr, lambda t: 920.0 * math.exp(-max(0.0, t - 0.05) * 5.5) + 125.0, 1.5)
    shatter = metal_clank(n, sr, 0.055, 290.0, decay=9.0, amp=1.0, rng=rng)
    s = [0.0] * n
    ph = 0.0
    for i in range(n):
        t = i / sr
        if t < 0.055:
            # Tight magnetic vacuum pressure drop (filtered noise, NO squeaky sine!)
            u = t / 0.055
            s[i] = roar[i] * (u ** 2) * 0.45
        else:
            dt = t - 0.055
            f = 34.0 + 135.0 * math.exp(-dt * 11.0)
            ph += math.tau * f / sr
            boom = math.tanh(math.sin(ph) * 2.4) * math.exp(-dt * 3.6) * 1.3
            s[i] = math.tanh((boom + roar[i] * math.exp(-dt * 3.8) * 1.35 + shatter[i] * 0.62) * 1.12)
    write_ogg(s, "mega_plasma_boom")

    sounds_json = {
        name: {"subtitle": f"subtitles.nanomultitool.{name}", "sounds": [{"name": f"nanomultitool:{name}", "stream": False}]}
        for name in ("morph_shift", "charge_hum", "nano_strike", "bow_draw", "bow_fire", "mega_bow_fire", "mega_plasma_boom")
    }
    with open(os.path.join(RES_DIR, "sounds.json"), "w") as f:
        json.dump(sounds_json, f, indent=2)
    print("Synthesized 7 heavy industrial metallic sci-fi .ogg sounds + sounds.json.")


def make_custom_particles():
    # 1. nano_shard.png (16x16 angular obsidian-crimson nanobot diamond)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(8, 1), (14, 8), (8, 15), (2, 8)], fill=(26, 28, 36, 245), outline=(255, 28, 52, 255))
    d.polygon([(8, 4), (11, 8), (8, 12), (5, 8)], fill=(255, 42, 62, 255))
    d.rectangle((7, 7, 8, 8), fill=(255, 195, 200, 255))
    img.save(os.path.join(RES_DIR, "textures/particle/nano_shard.png"))

    # 2. crimson_streak.png (16x16 sharp glowing diagonal crimson energy spark)
    img2 = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d2 = ImageDraw.Draw(img2)
    d2.line((2, 13, 13, 2), fill=(255, 22, 46, 220), width=4)
    d2.line((3, 12, 12, 3), fill=(255, 86, 102, 245), width=2)
    d2.line((5, 10, 10, 5), fill=(255, 220, 225, 255), width=1)
    img2.save(os.path.join(RES_DIR, "textures/particle/crimson_streak.png"))

    # 3. plasma_ring.png (32x32 crisp expanding crimson energy shockwave ring)
    img3 = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img3.load()
    for y in range(32):
        for x in range(32):
            dist = math.hypot(x - 15.5, y - 15.5)
            ring = math.exp(-((dist - 12.0) ** 2) / 3.2)
            inner = math.exp(-((dist - 12.0) ** 2) / 0.8)
            if ring > 0.06:
                r = 255
                g = int(26 + inner * 185)
                b = int(46 + inner * 165)
                a = int(min(255, ring * 255))
                px[x, y] = (r, g, b, a)
    img3.save(os.path.join(RES_DIR, "textures/particle/plasma_ring.png"))

    for pname in ("nano_shard", "crimson_streak", "plasma_ring"):
        with open(os.path.join(RES_DIR, "particles", f"{pname}.json"), "w") as f:
            json.dump({"textures": [f"nanomultitool:{pname}"]}, f)
    print("Generated 3 custom Nano Multi-Tool particle textures & JSONs.")


if __name__ == "__main__":
    export_exact_rig_and_textures()
    synth_nano_sounds()
    make_custom_particles()

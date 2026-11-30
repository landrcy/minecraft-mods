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
    shutil.copy("/home/antigravity/nano-multitool/nano_mega_diffuse.png", os.path.join(RES_DIR, "textures/entity/nano_mega_diffuse.png"))
    shutil.copy("/home/antigravity/nano-multitool/nano_mega_glow.png", os.path.join(RES_DIR, "textures/entity/nano_mega_glow.png"))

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
    scale = 0.88 / max(peak, 1e-5)
    with wave.open(wav_path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        frames = bytearray()
        for s in samples:
            val = max(-32767, min(32767, int(s * scale * 32767)))
            frames += struct.pack("<h", val)
        wf.writeframes(frames)
    subprocess.run(["ffmpeg", "-y", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "5", ogg_path],
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=True)
    os.remove(wav_path)


def synth_nano_sounds():
    sr = 44100
    rng = random.Random(42)

    # 1. morph_shift.ogg: Crisp magnetic nanobot reconfiguration + sleek metallic lock snap (0.34s)
    n = int(sr * 0.34)
    s = []
    phase = 0.0
    for i in range(n):
        t = i / sr
        u = i / n
        # Rising high-tech servo frequency sweep + crisp metallic lock click at u=0.68
        freq = 240.0 + 980.0 * (u ** 1.4) + 120.0 * math.sin(u * 45.0)
        phase += math.tau * freq / sr
        servo = (math.sin(phase) * 0.45 + math.sin(phase * 2.02) * 0.25) * math.sin(u * math.pi)
        # Micro magnetic clicks
        click = 0.0
        for ct, cf in ((0.06, 1850.0), (0.14, 2400.0), (0.23, 1320.0)):
            if t >= ct:
                dt = t - ct
                click += math.exp(-dt * 75.0) * math.sin(math.tau * cf * dt) * 0.75
        s.append(servo * 0.65 + click * 0.7)
    write_ogg(s, "morph_shift")

    # 2. charge_hum.ogg: Deep rising crimson plasma core charge whine (0.48s)
    n = int(sr * 0.48)
    s = []
    ph1 = ph2 = 0.0
    for i in range(n):
        u = i / n
        f1 = 110.0 + 340.0 * (u ** 1.6)
        f2 = f1 * 2.01
        ph1 += math.tau * f1 / sr
        ph2 += math.tau * f2 / sr
        env = (u ** 0.7) * (1.0 - max(0.0, (u - 0.85) / 0.15))
        buzz = math.tanh((math.sin(ph1) * 0.7 + math.sin(ph2) * 0.45) * 1.6)
        s.append(buzz * env * 0.65)
    write_ogg(s, "charge_hum")

    # 3. nano_strike.ogg: Heavy plasma-edged metallic cleave + sub-bass impact (0.38s)
    n = int(sr * 0.38)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        u = i / n
        # Sub-bass punch dropping 170 -> 42 Hz
        f_sub = 42.0 + 130.0 * math.exp(-t * 22.0)
        ph += math.tau * f_sub / sr
        sub = math.sin(ph) * math.exp(-t * 9.5) * 0.9
        # Sharp metallic plasma hiss
        noise = (rng.random() * 2.0 - 1.0) * math.exp(-t * 16.0) * math.sin(math.tau * 780.0 * t) * 0.7
        ring = math.sin(math.tau * 1140.0 * t) * math.exp(-t * 24.0) * 0.45
        s.append(sub + noise + ring)
    write_ogg(s, "nano_strike")

    # 4. bow_draw.ogg: Taut sci-fi laser bowstring tension whine (0.55s)
    n = int(sr * 0.55)
    s = []
    ph = 0.0
    for i in range(n):
        u = i / n
        freq = 320.0 + 620.0 * (u ** 1.3)
        ph += math.tau * freq / sr
        env = math.sin(u * math.pi * 0.85)
        s.append((math.sin(ph) * 0.5 + math.sin(ph * 1.5) * 0.3) * env * 0.55)
    write_ogg(s, "bow_draw")

    # 5. bow_fire.ogg: Sleek crimson plasma arrow zip-snap (0.30s)
    n = int(sr * 0.30)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        freq = 210.0 + 1650.0 * math.exp(-t * 24.0)
        ph += math.tau * freq / sr
        snap = math.sin(ph) * math.exp(-t * 14.0) * 0.85
        air = (rng.random() * 2.0 - 1.0) * math.exp(-t * 28.0) * 0.4
        s.append(snap + air)
    write_ogg(s, "bow_fire")

    # 6. mega_bow_fire.ogg: Heavy electromagnetic railbow cannon crack + high-voltage discharge (0.52s)
    n = int(sr * 0.52)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        freq = 65.0 + 2400.0 * math.exp(-t * 28.0)
        ph += math.tau * freq / sr
        crack = math.tanh(math.sin(ph) * 2.4) * math.exp(-t * 8.5) * 0.9
        sub = math.sin(math.tau * 52.0 * t) * math.exp(-t * 6.5) * 0.85
        spark = (rng.random() * 2.0 - 1.0) * math.exp(-t * 18.0) * 0.55
        s.append(crack + sub + spark)
    write_ogg(s, "mega_bow_fire")

    # 7. mega_plasma_boom.ogg: Custom sci-fi crimson shockwave implosion -> deep plasma burst (0.78s, NO vanilla explosion!)
    n = int(sr * 0.78)
    s = []
    ph = 0.0
    for i in range(n):
        t = i / sr
        if t < 0.09:
            # Brief vacuum suck-in chirp
            u = t / 0.09
            f = 900.0 - 700.0 * u
            s.append(math.sin(math.tau * f * t) * u * 0.55)
        else:
            dt = t - 0.09
            f = 38.0 + 185.0 * math.exp(-dt * 12.0)
            ph += math.tau * f / sr
            boom = math.tanh(math.sin(ph) * 2.1) * math.exp(-dt * 4.2) * 0.95
            shimmer = math.sin(math.tau * (420.0 + 180.0 * math.exp(-dt * 8.0)) * dt) * math.exp(-dt * 7.5) * 0.45
            crackle = (rng.random() * 2.0 - 1.0) * math.exp(-dt * 9.0) * 0.45
            s.append(boom + shimmer + crackle)
    write_ogg(s, "mega_plasma_boom")

    sounds_json = {
        name: {"subtitle": f"subtitles.nanomultitool.{name}", "sounds": [{"name": f"nanomultitool:{name}", "stream": False}]}
        for name in ("morph_shift", "charge_hum", "nano_strike", "bow_draw", "bow_fire", "mega_bow_fire", "mega_plasma_boom")
    }
    with open(os.path.join(RES_DIR, "sounds.json"), "w") as f:
        json.dump(sounds_json, f, indent=2)
    print("Synthesized 7 custom Nano Multi-Tool .ogg sounds + sounds.json.")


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

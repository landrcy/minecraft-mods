#!/usr/bin/env python3
"""
Air Steppers — Blockbench 4.10 Exporter (.bbmodel), 2x-Supersampled 3-Panel Showcase PNG,
and 30 FPS HD 1280x720 Action Preview Video (480 frames, minimalist zero-HUD-bar design).
"""
import base64
import io
import json
import math
import os
import struct
import subprocess
import uuid
from PIL import Image, ImageDraw, ImageFont

MOD_DIR = "/home/antigravity/airsteppers-mod"
BB_DIR = os.path.join(MOD_DIR, "blockbench")
ART_DIR = "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/d5ec5224-6a1b-45ad-b268-c2b2675275ec"
SCRATCH_DIR = os.path.join(ART_DIR, "scratch")
os.makedirs(BB_DIR, exist_ok=True)
os.makedirs(SCRATCH_DIR, exist_ok=True)

# ---------------------------------------------------------------------------
# 1. BLOCKBENCH 4.10 EXPORTER (.bbmodel)
# ---------------------------------------------------------------------------
def make_bb_cube(name, pos, size, rot=(0, 0, 0), origin=None, uv=(0, 0)):
    x0, y0, z0 = pos
    dx, dy, dz = size
    if origin is None:
        origin = [x0 + dx * 0.5, y0 + dy * 0.5, z0 + dz * 0.5]
    u, v = uv
    faces = {}
    for face in ("north", "east", "south", "west", "up", "down"):
        faces[face] = {"uv": [u, v, u + 8, v + 8], "texture": 0}
    return {
        "name": name,
        "box_uv": False,
        "rescale": False,
        "locked": False,
        "from": [round(x0, 3), round(y0, 3), round(z0, 3)],
        "to": [round(x0 + dx, 3), round(y0 + dy, 3), round(z0 + dz, 3)],
        "autouv": 0,
        "color": 0,
        "origin": [round(origin[0], 3), round(origin[1], 3), round(origin[2], 3)],
        "rotation": [round(rot[0], 2), round(rot[1], 2), round(rot[2], 2)],
        "faces": faces,
        "type": "cube",
        "uuid": str(uuid.uuid4()),
    }


def export_bbmodel(path, name, elements, groups, tex_img, animations):
    buf = io.BytesIO()
    tex_img.save(buf, format="PNG")
    b64 = base64.b64encode(buf.getvalue()).decode("ascii")
    w, h = tex_img.size
    proj = {
        "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
        "name": name,
        "model_identifier": name,
        "visible_box": [2, 3, 0],
        "variable_placeholders": "",
        "variable_placeholder_buttons": [],
        "timeline_setups": [],
        "unhandled_root_fields": {},
        "resolution": {"width": w, "height": h},
        "elements": elements,
        "outliner": groups,
        "textures": [
            {
                "path": f"{name}.png",
                "name": f"{name}.png",
                "folder": "",
                "namespace": "airsteppers",
                "id": "0",
                "particle": False,
                "render_mode": "default",
                "visible": True,
                "mode": "bitmap",
                "saved": True,
                "uuid": str(uuid.uuid4()),
                "source": f"data:image/png;base64,{b64}",
            }
        ],
        "animations": animations,
    }
    with open(path, "w") as f:
        json.dump(proj, f, indent=2)
    print(f"Exported Blockbench 4.10 model: {path} ({len(elements)} cubes)")


def build_boots_bbmodel():
    tex = Image.open(os.path.join(MOD_DIR, "src/main/resources/assets/airsteppers/textures/entity/air_steppers_boots.png")).convert("RGBA")
    elems = []
    groups = []
    for side_name, sx in (("left_boot", 3.2), ("right_boot", -3.2)):
        sign = 1.0 if sx > 0 else -1.0
        g_uuid = str(uuid.uuid4())
        children = []
        parts = [
            (f"{side_name}_cuff", (sx - 2.4, 2.0, -2.4), (4.8, 6.2, 4.8), (0, 0, 0), (2, 2)),
            (f"{side_name}_shin_plate", (sx - 2.2, 4.6, -2.75), (4.4, 3.8, 0.8), (0, 0, 0), (2, 2)),
            (f"{side_name}_vent_collar", (sx - 2.65, 5.4, -2.65), (5.3, 1.5, 5.3), (0, 0, 0), (2, 13)),
            (f"{side_name}_toe_cap", (sx - 2.2, 0.9, -3.7), (4.4, 2.6, 1.8), (0, 0, 0), (2, 2)),
            (f"{side_name}_sole_rim", (sx - 2.55, 0.0, -3.8), (5.1, 1.1, 6.6), (0, 0, 0), (24, 2)),
            (f"{side_name}_sole_glow", (sx - 1.9, -0.15, -3.1), (3.8, 0.4, 5.2), (0, 0, 0), (26, 4)),
            (f"{side_name}_heel_thruster", (sx - 1.6, 1.1, 2.2), (3.2, 3.8, 1.3), (0, 0, 0), (24, 12)),
            (f"{side_name}_ankle_guard_out", (sx + (2.1 if sign > 0 else -2.8), 2.4, -1.6), (0.7, 3.6, 3.2), (0, 0, 0), (4, 13)),
            (f"{side_name}_wing_primary", (sx + (2.45 if sign > 0 else -3.15), 4.0, 0.5), (0.7, 3.0, 5.0), (16, sign * 22, 0), (4, 30)),
            (f"{side_name}_wing_upper", (sx + (2.75 if sign > 0 else -3.35), 5.6, 2.4), (0.6, 2.4, 4.4), (24, sign * 26, 0), (16, 30)),
            (f"{side_name}_wing_tip", (sx + (3.0 if sign > 0 else -3.5), 7.2, 4.6), (0.5, 1.8, 3.2), (30, sign * 30, 0), (28, 30)),
            (f"{side_name}_wing_inner", (sx + (-2.95 if sign > 0 else 2.35), 4.2, 1.0), (0.6, 2.4, 3.6), (14, -sign * 16, 0), (28, 30)),
            (f"{side_name}_air_ring_f", (sx - 2.9, 1.5, -4.1), (5.8, 0.45, 0.45), (0, 0, 0), (6, 32)),
            (f"{side_name}_air_ring_b", (sx - 2.9, 1.5, 3.6), (5.8, 0.45, 0.45), (0, 0, 0), (6, 32)),
        ]
        for pname, p, s, r, uv in parts:
            c = make_bb_cube(pname, p, s, r, uv=uv)
            elems.append(c)
            children.append(c["uuid"])
        groups.append({
            "name": side_name,
            "origin": [sx, 0, 0],
            "color": 0,
            "uuid": g_uuid,
            "export": True,
            "isOpen": True,
            "visibility": True,
            "children": children,
        })

    anims = [
        {
            "uuid": str(uuid.uuid4()),
            "name": "idle_foot_bounce",
            "loop": "loop",
            "length": 0.8,
            "snapping": 24,
            "animators": {
                groups[0]["uuid"]: {
                    "name": "left_boot",
                    "type": "bone",
                    "keyframes": [
                        {"channel": "position", "data_points": [{"x": "0", "y": "0", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.0, "interpolation": "catmullrom"},
                        {"channel": "position", "data_points": [{"x": "0", "y": "2.2", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.4, "interpolation": "catmullrom"},
                        {"channel": "position", "data_points": [{"x": "0", "y": "0", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.8, "interpolation": "catmullrom"},
                    ],
                },
                groups[1]["uuid"]: {
                    "name": "right_boot",
                    "type": "bone",
                    "keyframes": [
                        {"channel": "position", "data_points": [{"x": "0", "y": "0.5", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.0, "interpolation": "catmullrom"},
                        {"channel": "position", "data_points": [{"x": "0", "y": "2.6", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.4, "interpolation": "catmullrom"},
                        {"channel": "position", "data_points": [{"x": "0", "y": "0.5", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.8, "interpolation": "catmullrom"},
                    ],
                },
            },
        }
    ]
    out1 = os.path.join(BB_DIR, "air_steppers_boots.bbmodel")
    out2 = os.path.join(ART_DIR, "air_steppers_boots.bbmodel")
    export_bbmodel(out1, "air_steppers_boots", elems, groups, tex, anims)
    export_bbmodel(out2, "air_steppers_boots", elems, groups, tex, anims)


def build_wind_monster_bbmodel():
    tex = Image.open(os.path.join(MOD_DIR, "src/main/resources/assets/airsteppers/textures/entity/wind_monster.png")).convert("RGBA")
    elems = []
    groups = []

    def add_group(gname, origin, spec_list):
        g_uuid = str(uuid.uuid4())
        ch = []
        for pname, p, s, r, uv in spec_list:
            c = make_bb_cube(pname, p, s, r, uv=uv)
            elems.append(c)
            ch.append(c["uuid"])
        groups.append({
            "name": gname,
            "origin": list(origin),
            "color": 3,
            "uuid": g_uuid,
            "export": True,
            "isOpen": True,
            "visibility": True,
            "children": ch,
        })
        return g_uuid

    add_group("monster_head", (0, 46, 0), [
        ("skull_cowl", (-6.0, 44.0, -5.5), (12.0, 10.5, 11.0), (0, 0, 0), (4, 4)),
        ("jaw_shroud", (-4.5, 41.5, -5.0), (9.0, 3.0, 7.0), (0, 0, 0), (46, 2)),
        ("eye_left", (1.4, 47.5, -5.8), (3.4, 1.9, 0.7), (0, 0, 0), (48, 15)),
        ("eye_right", (-4.8, 47.5, -5.8), (3.4, 1.9, 0.7), (0, 0, 0), (48, 15)),
        ("horn_l_base", (5.8, 51.0, -1.5), (3.6, 8.5, 4.0), (-14, 0, 18), (4, 24)),
        ("horn_l_tip", (8.2, 57.5, 1.2), (2.4, 7.5, 2.8), (-26, 0, 24), (4, 24)),
        ("horn_r_base", (-9.4, 51.0, -1.5), (3.6, 8.5, 4.0), (-14, 0, -18), (4, 24)),
        ("horn_r_tip", (-10.6, 57.5, 1.2), (2.4, 7.5, 2.8), (-26, 0, -24), (4, 24)),
        ("crown_crest", (-2.0, 54.0, -3.5), (4.0, 6.5, 8.5), (-10, 0, 0), (20, 24)),
    ])

    add_group("monster_torso_aura", (0, 26, 0), [
        ("shoulder_l", (10.5, 36.0, -6.5), (11.5, 9.5, 13.0), (0, 0, 10), (4, 40)),
        ("shoulder_l_fin", (16.5, 43.0, -3.5), (5.0, 7.5, 8.5), (-12, 0, 22), (50, 40)),
        ("shoulder_r", (-22.0, 36.0, -6.5), (11.5, 9.5, 13.0), (0, 0, -10), (4, 40)),
        ("shoulder_r_fin", (-21.5, 43.0, -3.5), (5.0, 7.5, 8.5), (-12, 0, -22), (50, 40)),
        ("rear_mantle", (-12.5, 18.0, 7.5), (25.0, 25.0, 4.0), (0, 0, 0), (4, 64)),
        ("rib_l_top", (10.5, 31.0, -5.0), (3.2, 3.8, 13.5), (0, -8, 0), (60, 64)),
        ("rib_r_top", (-13.7, 31.0, -5.0), (3.2, 3.8, 13.5), (0, 8, 0), (60, 64)),
        ("rib_l_mid", (9.5, 23.0, -4.0), (3.0, 3.4, 12.0), (0, -10, 0), (60, 64)),
        ("rib_r_mid", (-12.5, 23.0, -4.0), (3.0, 3.4, 12.0), (0, 10, 0), (60, 64)),
    ])

    for sname, sx in (("clawed_arm_left", 22.0), ("clawed_arm_right", -22.0)):
        sign = 1.0 if sx > 0 else -1.0
        add_group(sname, (sx, 32, -2), [
            (f"{sname}_forearm", (sx - 4.5, 18.0, -7.0), (9.0, 15.0, 9.0), (-24, 0, sign * 8), (82, 4)),
            (f"{sname}_palm", (sx - 5.0, 12.0, -11.5), (10.0, 7.0, 8.0), (-32, 0, sign * 6), (82, 30)),
            (f"{sname}_claw_1", (sx - 4.5, 3.0, -14.5), (2.2, 9.5, 2.4), (-20, 0, 0), (96, 48)),
            (f"{sname}_claw_2", (sx - 1.1, 1.5, -15.5), (2.2, 11.0, 2.4), (-22, 0, 0), (96, 48)),
            (f"{sname}_claw_3", (sx + 2.3, 3.0, -14.5), (2.2, 9.5, 2.4), (-20, 0, 0), (96, 48)),
            (f"{sname}_thumb", (sx + (-6.5 if sign > 0 else 4.2), 7.5, -14.0), (2.3, 7.5, 2.5), (-35, 0, -sign * 18), (108, 48)),
        ])

    vortex_uuid = add_group("vortex_tornado_base", (0, 8, 0), [
        ("vortex_u_f", (-11.0, 10.0, -11.0), (22.0, 3.8, 2.8), (0, 0, 0), (4, 94)),
        ("vortex_u_b", (-11.0, 10.0, 8.2), (22.0, 3.8, 2.8), (0, 0, 0), (4, 94)),
        ("vortex_u_l", (8.2, 10.0, -8.2), (2.8, 3.8, 16.4), (0, 0, 0), (54, 94)),
        ("vortex_u_r", (-11.0, 10.0, -8.2), (2.8, 3.8, 16.4), (0, 0, 0), (54, 94)),
        ("vortex_l_f", (-7.5, 3.0, -7.5), (15.0, 4.5, 2.4), (0, 0, 0), (4, 104)),
        ("vortex_l_b", (-7.5, 3.0, 5.1), (15.0, 4.5, 2.4), (0, 0, 0), (4, 104)),
        ("vortex_l_l", (5.1, 3.0, -5.1), (2.4, 4.5, 10.2), (0, 0, 0), (40, 104)),
        ("vortex_l_r", (-7.5, 3.0, -5.1), (2.4, 4.5, 10.2), (0, 0, 0), (40, 104)),
    ])

    anims = [
        {
            "uuid": str(uuid.uuid4()),
            "name": "wind_monster_vortex",
            "loop": "loop",
            "length": 1.6,
            "snapping": 24,
            "animators": {
                vortex_uuid: {
                    "name": "vortex_tornado_base",
                    "type": "bone",
                    "keyframes": [
                        {"channel": "rotation", "data_points": [{"x": "0", "y": "0", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 0.0, "interpolation": "linear"},
                        {"channel": "rotation", "data_points": [{"x": "0", "y": "360", "z": "0"}], "uuid": str(uuid.uuid4()), "time": 1.6, "interpolation": "linear"},
                    ],
                }
            },
        }
    ]
    out1 = os.path.join(BB_DIR, "wind_monster_avatar.bbmodel")
    out2 = os.path.join(ART_DIR, "wind_monster_avatar.bbmodel")
    export_bbmodel(out1, "wind_monster_avatar", elems, groups, tex, anims)
    export_bbmodel(out2, "wind_monster_avatar", elems, groups, tex, anims)


# ---------------------------------------------------------------------------
# 2. FAST C++ 3D VOXEL + TRANSLUCENT ETHEREAL WIND RASTERIZER
# ---------------------------------------------------------------------------
CPP_SRC = r"""
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <vector>

struct Vec3 {
    float x, y, z;
    Vec3 operator+(const Vec3& o) const { return {x + o.x, y + o.y, z + o.z}; }
    Vec3 operator-(const Vec3& o) const { return {x - o.x, y - o.y, z - o.z}; }
    Vec3 operator*(float s) const { return {x * s, y * s, z * s}; }
};

inline float dot(const Vec3& a, const Vec3& b) { return a.x*b.x + a.y*b.y + a.z*b.z; }
inline Vec3 cross(const Vec3& a, const Vec3& b) {
    return {a.y*b.z - a.z*b.y, a.z*b.x - a.x*b.z, a.x*b.y - a.y*b.x};
}
inline Vec3 normalize(const Vec3& v) {
    float l = std::sqrt(v.x*v.x + v.y*v.y + v.z*v.z);
    return l > 1e-6f ? Vec3{v.x/l, v.y/l, v.z/l} : Vec3{0, 1, 0};
}

inline Vec3 rotXYZ(Vec3 p, float rx, float ry, float rz) {
    // Z, then X, then Y
    float cz = std::cos(rz), sz = std::sin(rz);
    p = {p.x*cz - p.y*sz, p.x*sz + p.y*cz, p.z};
    float cx = std::cos(rx), sx = std::sin(rx);
    p = {p.x, p.y*cx - p.z*sx, p.y*sx + p.z*cx};
    float cy = std::cos(ry), sy = std::sin(ry);
    p = {p.x*cy + p.z*sy, p.y, -p.x*sy + p.z*cy};
    return p;
}

struct BoxCmd {
    float cx, cy, cz;
    float hx, hy, hz;
    float rx, ry, rz;
    uint8_t r, g, b, a;
    uint8_t emissive; // 1 = full bright glow
    uint8_t checker;  // 1 = subtle minecraft grass/stone voxel shading
    uint8_t pad0, pad1;
};

struct Tri {
    Vec3 p[3];
    float z[3];
    uint8_t r, g, b, a;
    float avgZ;
};

static void rasterTri(
    std::vector<uint8_t>& fb, std::vector<float>& zb,
    int W, int H, const Tri& t, bool blend
) {
    float minX = std::floor(std::min({t.p[0].x, t.p[1].x, t.p[2].x}));
    float maxX = std::ceil(std::max({t.p[0].x, t.p[1].x, t.p[2].x}));
    float minY = std::floor(std::min({t.p[0].y, t.p[1].y, t.p[2].y}));
    float maxY = std::ceil(std::max({t.p[0].y, t.p[1].y, t.p[2].y}));
    int x0 = std::max(0, (int)minX);
    int x1 = std::min(W - 1, (int)maxX);
    int y0 = std::max(0, (int)minY);
    int y1 = std::min(H - 1, (int)maxY);
    if (x0 > x1 || y0 > y1) return;

    float xA = t.p[0].x, yA = t.p[0].y;
    float xB = t.p[1].x, yB = t.p[1].y;
    float xC = t.p[2].x, yC = t.p[2].y;
    float area = (xB - xA)*(yC - yA) - (yB - yA)*(xC - xA);
    if (std::fabs(area) < 1e-4f) return;
    float invArea = 1.0f / area;

    float af = t.a / 255.0f;
    float iaf = 1.0f - af;

    for (int y = y0; y <= y1; y++) {
        float py = y + 0.5f;
        for (int x = x0; x <= x1; x++) {
            float px = x + 0.5f;
            float w0 = ((xB - px)*(yC - py) - (yB - py)*(xC - px)) * invArea;
            float w1 = ((xC - px)*(yA - py) - (yC - py)*(xA - px)) * invArea;
            float w2 = 1.0f - w0 - w1;
            if (w0 < -1e-4f || w1 < -1e-4f || w2 < -1e-4f) continue;

            float depth = w0*t.z[0] + w1*t.z[1] + w2*t.z[2];
            if (depth <= 0.12f) continue;
            int idx = y * W + x;
            if (depth >= zb[idx]) continue;

            int p3 = idx * 3;
            if (!blend) {
                zb[idx] = depth;
                fb[p3] = t.r;
                fb[p3+1] = t.g;
                fb[p3+2] = t.b;
            } else {
                fb[p3]   = (uint8_t)std::min(255.0f, fb[p3]   * iaf + t.r * af);
                fb[p3+1] = (uint8_t)std::min(255.0f, fb[p3+1] * iaf + t.g * af);
                fb[p3+2] = (uint8_t)std::min(255.0f, fb[p3+2] * iaf + t.b * af);
            }
        }
    }
}

int main() {
    while (true) {
        int32_t hdr[3]; // W, H, bgMode (0=studio dark, 1=mc sky, 2=dusk storm)
        if (std::fread(hdr, sizeof(int32_t), 3, stdin) != 3) break;
        int W = hdr[0], H = hdr[1], bgMode = hdr[2];
        float cam[7]; // camX, camY, camZ, lookX, lookY, lookZ, fovDeg
        if (std::fread(cam, sizeof(float), 7, stdin) != 7) break;
        int32_t nBoxes = 0;
        if (std::fread(&nBoxes, sizeof(int32_t), 1, stdin) != 1) break;

        std::vector<BoxCmd> boxes(nBoxes);
        if (nBoxes > 0 && std::fread(boxes.data(), sizeof(BoxCmd), nBoxes, stdin) != (size_t)nBoxes) break;

        std::vector<uint8_t> fb(W * H * 3);
        std::vector<float> zb(W * H, 1e9f);

        // Background gradient
        for (int y = 0; y < H; y++) {
            float f = (float)y / (float)H;
            uint8_t r, g, b;
            if (bgMode == 0) {
                // Studio dark slate-navy for ethereal white/cyan wind contrast
                r = (uint8_t)(12 + f * 12);
                g = (uint8_t)(18 + f * 18);
                b = (uint8_t)(28 + f * 24);
            } else if (bgMode == 1) {
                // Crisp Minecraft daylight sky
                r = (uint8_t)(95 + f * 75);
                g = (uint8_t)(152 + f * 62);
                b = (uint8_t)(235 + f * 18);
            } else {
                // Dramatic stormy twilight for V Wind Monster mode
                r = (uint8_t)(18 + f * 24);
                g = (uint8_t)(34 + f * 48);
                b = (uint8_t)(58 + f * 68);
            }
            for (int x = 0; x < W; x++) {
                int p3 = (y * W + x) * 3;
                fb[p3] = r; fb[p3+1] = g; fb[p3+2] = b;
            }
        }

        Vec3 camPos{cam[0], cam[1], cam[2]};
        Vec3 target{cam[3], cam[4], cam[5]};
        Vec3 fwd = normalize(target - camPos);
        Vec3 worldUp{0, 1, 0};
        if (std::fabs(dot(fwd, worldUp)) > 0.99f) worldUp = {0, 0, 1};
        Vec3 right = normalize(cross(fwd, worldUp));
        Vec3 up = cross(right, fwd);

        float fovRad = cam[6] * 3.14159265f / 180.0f;
        float focal = (H * 0.5f) / std::tan(fovRad * 0.5f);
        Vec3 sunDir = normalize({0.45f, 0.82f, 0.35f});

        static const int faceIdx[6][4] = {
            {0,1,2,3}, {5,4,7,6}, {4,0,3,7}, {1,5,6,2}, {3,2,6,7}, {4,5,1,0}
        };
        static const Vec3 faceNorm[6] = {
            {0,0,1}, {0,0,-1}, {-1,0,0}, {1,0,0}, {0,1,0}, {0,-1,0}
        };

        std::vector<Tri> opaqueTris;
        std::vector<Tri> transTris;
        opaqueTris.reserve(nBoxes * 12);
        transTris.reserve(nBoxes * 4);

        for (const auto& bx : boxes) {
            Vec3 local[8] = {
                {-bx.hx, -bx.hy,  bx.hz}, { bx.hx, -bx.hy,  bx.hz},
                { bx.hx,  bx.hy,  bx.hz}, {-bx.hx,  bx.hy,  bx.hz},
                {-bx.hx, -bx.hy, -bx.hz}, { bx.hx, -bx.hy, -bx.hz},
                { bx.hx,  bx.hy, -bx.hz}, {-bx.hx,  bx.hy, -bx.hz}
            };
            Vec3 vCam[8];
            Vec3 vScr[8];
            bool anyBehind = false;
            for (int i = 0; i < 8; i++) {
                Vec3 w = rotXYZ(local[i], bx.rx, bx.ry, bx.rz) + Vec3{bx.cx, bx.cy, bx.cz};
                Vec3 rel = w - camPos;
                float cz = dot(rel, fwd);
                float cx = dot(rel, right);
                float cy = dot(rel, up);
                vCam[i] = {cx, cy, cz};
                if (cz <= 0.15f) anyBehind = true;
                float invZ = 1.0f / std::max(0.15f, cz);
                vScr[i] = {W * 0.5f + cx * focal * invZ, H * 0.5f - cy * focal * invZ, cz};
            }
            if (anyBehind) continue;

            for (int f = 0; f < 6; f++) {
                Vec3 wn = rotXYZ(faceNorm[f], bx.rx, bx.ry, bx.rz);
                Vec3 fCenter = (vCam[faceIdx[f][0]] + vCam[faceIdx[f][2]]) * 0.5f;
                // Backface cull for opaque boxes
                Vec3 cNorm{dot(wn, right), dot(wn, up), dot(wn, fwd)};
                if (bx.a >= 250 && dot(cNorm, fCenter) > 0.0f) continue;

                float shade = 1.0f;
                if (!bx.emissive) {
                    float ndl = std::max(0.0f, dot(wn, sunDir));
                    float sky = 0.5f + 0.5f * wn.y;
                    shade = 0.42f + 0.46f * ndl + 0.18f * sky;
                }
                uint8_t cr = (uint8_t)std::min(255.0f, bx.r * shade);
                uint8_t cg = (uint8_t)std::min(255.0f, bx.g * shade);
                uint8_t cb = (uint8_t)std::min(255.0f, bx.b * shade);

                int i0 = faceIdx[f][0], i1 = faceIdx[f][1], i2 = faceIdx[f][2], i3 = faceIdx[f][3];
                Tri t1{{vScr[i0], vScr[i1], vScr[i2]}, {vCam[i0].z, vCam[i1].z, vCam[i2].z}, cr, cg, cb, bx.a, (vCam[i0].z+vCam[i1].z+vCam[i2].z)/3.0f};
                Tri t2{{vScr[i0], vScr[i2], vScr[i3]}, {vCam[i0].z, vCam[i2].z, vCam[i3].z}, cr, cg, cb, bx.a, (vCam[i0].z+vCam[i2].z+vCam[i3].z)/3.0f};
                if (bx.a >= 250) {
                    opaqueTris.push_back(t1);
                    opaqueTris.push_back(t2);
                } else {
                    transTris.push_back(t1);
                    transTris.push_back(t2);
                }
            }
        }

        for (const auto& t : opaqueTris) rasterTri(fb, zb, W, H, t, false);
        std::sort(transTris.begin(), transTris.end(), [](const Tri& a, const Tri& b) { return a.avgZ > b.avgZ; });
        for (const auto& t : transTris) rasterTri(fb, zb, W, H, t, true);

        std::fwrite(fb.data(), 1, fb.size(), stdout);
        std::fflush(stdout);
    }
    return 0;
}
"""

RENDERER_BIN = os.path.join(SCRATCH_DIR, "air_rasterizer")


def compile_renderer():
    cpp_path = os.path.join(SCRATCH_DIR, "air_rasterizer.cpp")
    with open(cpp_path, "w") as f:
        f.write(CPP_SRC)
    subprocess.run(["g++", "-O3", "-std=c++17", cpp_path, "-o", RENDERER_BIN], check=True)


def pack_box(cx, cy, cz, sx, sy, sz, color, rot=(0.0, 0.0, 0.0), emissive=0):
    r, g, b = color[:3]
    a = color[3] if len(color) > 3 else 255
    return struct.pack(
        "<fffffffffBBBBBBBB",
        float(cx), float(cy), float(cz),
        float(sx * 0.5), float(sy * 0.5), float(sz * 0.5),
        float(rot[0]), float(rot[1]), float(rot[2]),
        int(r), int(g), int(b), int(a), int(emissive), 0, 0, 0,
    )


def rot_pt(p, rx, ry, rz):
    x, y, z = p
    cz, sz = math.cos(rz), math.sin(rz)
    x, y = x * cz - y * sz, x * sz + y * cz
    cx, sx = math.cos(rx), math.sin(rx)
    y, z = y * cx - z * sx, y * sx + z * cx
    cy, sy = math.cos(ry), math.sin(ry)
    x, z = x * cy + z * sy, -x * sy + z * cy
    return (x, y, z)


def add_local_box(out, origin, prot, lpos, size, color, lrot=(0, 0, 0), emissive=0):
    rx, ry, rz = prot
    wx, wy, wz = rot_pt(lpos, rx, ry, rz)
    out.append(pack_box(
        origin[0] + wx, origin[1] + wy, origin[2] + wz,
        size[0], size[1], size[2],
        color,
        (rx + lrot[0], ry + lrot[1], rz + lrot[2]),
        emissive,
    ))


# ---------------------------------------------------------------------------
# 3. SCENE BUILDERS (BOOTS, PLAYER, ZOMBIE, WIND EFFECTS, WIND MONSTER)
# ---------------------------------------------------------------------------
def add_terrain(out, size_x=16, size_z=16, y_top=0.0):
    for gx in range(-size_x // 2, size_x // 2):
        for gz in range(-size_z // 2, size_z // 2):
            c = (78, 134, 62) if (gx + gz) % 2 == 0 else (68, 122, 54)
            out.append(pack_box(gx + 0.5, y_top - 0.5, gz + 0.5, 1.0, 1.0, 1.0, c))


def add_air_stepper_boot(out, origin, prot, is_left, flutter=0.0, scale=1.0):
    sign = 1.0 if is_left else -1.0
    s = scale
    silver_hi = (236, 244, 252)
    silver_mid = (194, 212, 228)
    sole_dark = (68, 86, 108)
    cyan_glow = (128, 245, 255)
    wing_w = (232, 250, 255, 205)
    wing_c = (145, 238, 255, 190)

    # Sculpted greave cuff, glowing turbine ankle collar, aero toe cap, sole + emitter, heel thruster
    add_local_box(out, origin, prot, (0, 0.24 * s, 0), (0.31 * s, 0.36 * s, 0.31 * s), silver_mid)
    add_local_box(out, origin, prot, (0, 0.31 * s, 0), (0.34 * s, 0.09 * s, 0.34 * s), cyan_glow, emissive=1)
    add_local_box(out, origin, prot, (0, 0.10 * s, 0.18 * s), (0.28 * s, 0.16 * s, 0.13 * s), silver_hi)
    add_local_box(out, origin, prot, (0, 0.03 * s, 0.05 * s), (0.33 * s, 0.07 * s, 0.44 * s), sole_dark)
    add_local_box(out, origin, prot, (0, 0.005 * s, 0.05 * s), (0.24 * s, 0.03 * s, 0.34 * s), cyan_glow, emissive=1)
    add_local_box(out, origin, prot, (0, 0.15 * s, -0.17 * s), (0.21 * s, 0.22 * s, 0.08 * s), silver_hi)

    # Swept translucent wind wings
    add_local_box(out, origin, prot, (sign * 0.20 * s, 0.28 * s, -0.16 * s), (0.05 * s, 0.20 * s, 0.34 * s), wing_w, (-0.28, sign * (0.35 + flutter), 0), emissive=1)
    add_local_box(out, origin, prot, (sign * 0.26 * s, 0.40 * s, -0.34 * s), (0.04 * s, 0.15 * s, 0.30 * s), wing_c, (-0.42, sign * (0.45 + flutter * 1.2), 0), emissive=1)
    add_local_box(out, origin, prot, (-sign * 0.18 * s, 0.26 * s, -0.18 * s), (0.04 * s, 0.15 * s, 0.22 * s), wing_c, (-0.24, -sign * (0.22 + flutter * 0.5), 0), emissive=1)


def add_wind_ring(out, center, radius, thickness, segs, color, rot=(0, 0, 0)):
    for i in range(segs):
        ang = (i / float(segs)) * math.tau
        ang2 = ((i + 1) / float(segs)) * math.tau
        mid = 0.5 * (ang + ang2)
        seg_len = 2.0 * radius * math.sin(math.pi / segs) * 1.12
        lx = math.cos(mid) * radius
        lz = math.sin(mid) * radius
        add_local_box(out, center, rot, (lx, 0.0, lz), (thickness, thickness, seg_len), color, (0.0, -mid, 0.0), emissive=1)


def add_player(out, pos, yaw=0.0, pitch=0.0, roll=0.0, t=0.0, bounce=0.0, flight=False, right_arm_raise=0.0, charge=0.0, monster=False):
    px, py, pz = pos[0], pos[1] + bounce, pos[2]
    skin = (218, 174, 142)
    hair = (52, 38, 30)
    tunic = (42, 56, 74)
    trim = (195, 228, 240)
    pants = (32, 42, 56)

    # Rotate around hip/torso center when Superman rocket flying
    pivot = (px, py + 0.95, pz)
    prot = (pitch, yaw, roll)
    flutter = math.sin(t * (14.0 if flight else 6.0)) * (0.22 if flight else 0.10)

    # Head
    add_local_box(out, pivot, prot, (0, 0.72, 0), (0.48, 0.48, 0.48), skin)
    add_local_box(out, pivot, prot, (0, 0.88, -0.02), (0.51, 0.20, 0.51), hair)
    # Eyes
    add_local_box(out, pivot, prot, (-0.11, 0.74, 0.245), (0.08, 0.06, 0.02), (165, 245, 255) if monster else (36, 44, 58), emissive=1 if monster else 0)
    add_local_box(out, pivot, prot, (0.11, 0.74, 0.245), (0.08, 0.06, 0.02), (165, 245, 255) if monster else (36, 44, 58), emissive=1 if monster else 0)
    # Torso
    add_local_box(out, pivot, prot, (0, 0.12, 0), (0.50, 0.72, 0.26), tunic)
    add_local_box(out, pivot, prot, (0, 0.44, 0.02), (0.52, 0.10, 0.29), trim)

    # Legs + Winged Air Steppers Boots
    leg_sw = 0.0 if flight else math.sin(t * 7.0) * 0.06
    for is_left, lx in ((True, 0.13), (False, -0.13)):
        add_local_box(out, pivot, prot, (lx, -0.45, 0), (0.24, 0.42, 0.24), pants)
        boot_local = rot_pt((lx, -0.95, leg_sw if is_left else -leg_sw), prot[0], prot[1], prot[2])
        add_air_stepper_boot(out, (pivot[0] + boot_local[0], pivot[1] + boot_local[1], pivot[2] + boot_local[2]), prot, is_left, flutter=flutter, scale=0.86)

    # Arms + Always-Active Flowing Wind Gusts across hands!
    if flight:
        # Superman extended arms forward!
        for is_left, ax in ((True, 0.34), (False, -0.34)):
            add_local_box(out, pivot, prot, (ax, 0.78, 0.08), (0.22, 0.70, 0.22), tunic)
            add_local_box(out, pivot, prot, (ax, 1.16, 0.08), (0.20, 0.18, 0.20), skin)
            hand_w = rot_pt((ax, 1.18, 0.08), prot[0], prot[1], prot[2])
            hc = (pivot[0] + hand_w[0], pivot[1] + hand_w[1], pivot[2] + hand_w[2])
            add_wind_ring(out, hc, 0.22, 0.045, 8, (235, 252, 255, 175), (0.4, t * 8.0, 0.2))
    else:
        # Left arm
        add_local_box(out, pivot, prot, (0.37, 0.10, 0.0), (0.22, 0.68, 0.22), tunic)
        add_local_box(out, pivot, prot, (0.37, -0.22, 0.0), (0.20, 0.18, 0.20), skin)
        # Right arm (raises forward when blasting/slicing/extending tendril)
        if right_arm_raise > 0.1:
            add_local_box(out, pivot, prot, (-0.37, 0.34, 0.34), (0.22, 0.22, 0.68), tunic)
            add_local_box(out, pivot, prot, (-0.37, 0.34, 0.68), (0.20, 0.20, 0.18), skin)
            r_hand_l = (-0.37, 0.34, 0.74)
        else:
            add_local_box(out, pivot, prot, (-0.37, 0.10, 0.0), (0.22, 0.68, 0.22), tunic)
            add_local_box(out, pivot, prot, (-0.37, -0.22, 0.0), (0.20, 0.18, 0.20), skin)
            r_hand_l = (-0.37, -0.24, 0.0)

        # Flowing wind gusts across BOTH hands always!
        for h_loc, is_r in (((0.37, -0.24, 0.0), False), (r_hand_l, True)):
            hw = rot_pt(h_loc, prot[0], prot[1], prot[2])
            hc = (pivot[0] + hw[0], pivot[1] + hw[1], pivot[2] + hw[2])
            rad = 0.21 + (charge * 0.14 if is_r else 0.0) + (0.06 if monster else 0.0)
            al = int(min(240, 145 + (charge * 90 if is_r else 0)))
            add_wind_ring(out, hc, rad, 0.045, 8, (236, 252, 255, al), (0.45, t * (7.0 + charge * 12.0), 0.3))
            add_wind_ring(out, hc, rad * 0.78, 0.035, 8, (150, 240, 255, al - 25), (-0.5, -t * 9.0, 0.5))
            if is_r and charge > 0.2:
                s = 0.09 + charge * 0.12
                out.append(pack_box(hc[0], hc[1], hc[2], s, s, s, (240, 254, 255, int(charge * 235)), (t * 6, t * 8, 0), emissive=1))


def add_zombie(out, pos, yaw=0.0, t=0.0, choked=False):
    px, py, pz = pos
    skin = (82, 134, 72)
    shirt = (42, 118, 128)
    pants = (48, 56, 112)
    pivot = (px, py + 0.95, pz)
    wiggle = math.sin(t * 22.0) * 0.14 if choked else 0.0
    prot = (0.12 if choked else 0.0, yaw, wiggle)

    add_local_box(out, pivot, prot, (0, 0.72, 0), (0.48, 0.48, 0.48), skin)
    add_local_box(out, pivot, prot, (-0.11, 0.74, 0.245), (0.08, 0.06, 0.02), (24, 30, 24))
    add_local_box(out, pivot, prot, (0.11, 0.74, 0.245), (0.08, 0.06, 0.02), (24, 30, 24))
    add_local_box(out, pivot, prot, (0, 0.12, 0), (0.50, 0.72, 0.26), shirt)
    for lx in (-0.13, 0.13):
        add_local_box(out, pivot, prot, (lx, -0.58, 0.08 if choked else 0.0), (0.24, 0.68, 0.24), pants, (0.25 if choked else 0.0, 0, 0))
    for ax in (-0.36, 0.36):
        if choked:
            add_local_box(out, pivot, prot, (ax, 0.46, 0.24), (0.21, 0.21, 0.56), skin, (-0.45, 0, 0))
        else:
            add_local_box(out, pivot, prot, (ax, 0.36, 0.32), (0.21, 0.21, 0.66), skin)


def add_spectral_wind_hand(out, pos, yaw, pitch, scale=1.0, clench=0.7, soul_tint=False):
    col_p = (132, 248, 255, 215) if soul_tint else (225, 250, 255, 195)
    col_f = (195, 253, 255, 225) if soul_tint else (244, 254, 255, 210)
    prot = (pitch, yaw, 0.0)
    s = scale
    add_local_box(out, pos, prot, (0, 0, 0), (0.44 * s, 0.22 * s, 0.44 * s), col_p, emissive=1)
    for f in range(5):
        fx = (f - 2) * 0.11 * s
        curl = 0.45 + clench * 0.85
        add_local_box(out, pos, prot, (fx, 0.04 * s, 0.28 * s), (0.085 * s, 0.085 * s, 0.30 * s), col_f, (curl, 0, 0), emissive=1)
        add_local_box(out, pos, prot, (fx, -0.10 * s, 0.44 * s), (0.07 * s, 0.07 * s, 0.24 * s), col_p, (curl * 1.65, 0, 0), emissive=1)


def add_wind_tendril(out, start, end, t, amplified=False, second_hand_prog=0.0, mob_throat=None):
    segs = 26
    dx, dy, dz = end[0] - start[0], end[1] - start[1], end[2] - start[2]
    dist = max(0.2, math.sqrt(dx * dx + dy * dy + dz * dz))
    fx, fy, fz = dx / dist, dy / dist, dz / dist
    # Right vector perpendicular to fwd
    rx, ry, rz = fz, 0.0, -fx
    rl = max(1e-4, math.hypot(rx, rz))
    rx, rz = rx / rl, rz / rl

    prev = start
    branch_pt = start
    r_base = 0.17 if amplified else 0.12
    for i in range(1, segs + 1):
        u = i / float(segs)
        env = math.sin(u * math.pi)
        amp = min(0.75, dist * 0.075) * env
        w1 = math.sin(u * 9.5 - t * 8.5) * amp
        w2 = math.cos(u * 7.5 - t * 6.5) * amp * 0.65
        pt = (
            start[0] + dx * u + rx * w1,
            start[1] + dy * u + w2,
            start[2] + dz * u + rz * w1,
        )
        if i == int(segs * 0.72):
            branch_pt = pt
        mid = ((prev[0] + pt[0]) * 0.5, (prev[1] + pt[1]) * 0.5, (prev[2] + pt[2]) * 0.5)
        seg_d = math.dist(prev, pt)
        syaw = math.atan2(pt[0] - prev[0], pt[2] - prev[2])
        spitch = -math.atan2(pt[1] - prev[1], max(1e-4, math.hypot(pt[0] - prev[0], pt[2] - prev[2])))
        w_rad = r_base * (1.2 - u * 0.3)
        out.append(pack_box(mid[0], mid[1], mid[2], w_rad, w_rad, seg_d * 1.15, (232, 252, 255, 195), (spitch, syaw, 0.0), emissive=1))
        if i % 5 == 0:
            add_wind_ring(out, pt, w_rad * 1.9, 0.045, 8, (165, 244, 255, 165), (0.7, t * 7.0 + i, 0.4))
        prev = pt

    yaw_end = math.atan2(dx, dz)
    pitch_end = -math.atan2(dy, max(1e-4, math.hypot(dx, dz)))
    add_spectral_wind_hand(out, end, yaw_end, pitch_end, scale=1.15 if amplified else 0.95, clench=0.85, soul_tint=False)

    # Second spectral hand emerging from tendril -> plunging down mob throat -> pulling glowing cyan Soul out!
    if mob_throat is not None and second_hand_prog > 0.02:
        p = second_hand_prog
        mouth = (mob_throat[0], mob_throat[1] + 0.14, mob_throat[2])
        deep = (mob_throat[0], mob_throat[1] - 0.18, mob_throat[2])
        if p < 0.5:
            q = p * 2.0
            ctrl = (mouth[0] - fx * 0.7, mouth[1] + 0.75, mouth[2] - fz * 0.7)
            a = tuple(branch_pt[k] * (1 - q) + ctrl[k] * q for k in range(3))
            b = tuple(ctrl[k] * (1 - q) + deep[k] * q for k in range(3))
            h2 = tuple(a[k] * (1 - q) + b[k] * q for k in range(3))
        else:
            q = (p - 0.5) * 2.0
            pull_out = (mouth[0] - fx * 1.15, mouth[1] + 0.85, mouth[2] - fz * 1.15)
            h2 = tuple(deep[k] * (1 - q) + pull_out[k] * q for k in range(3))

        p2_prev = branch_pt
        for k in range(1, 9):
            u2 = k / 8.0
            p2 = (
                branch_pt[0] * (1 - u2) + h2[0] * u2,
                branch_pt[1] * (1 - u2) + h2[1] * u2 + math.sin(u2 * math.pi) * 0.35,
                branch_pt[2] * (1 - u2) + h2[2] * u2,
            )
            mid2 = ((p2_prev[0] + p2[0]) * 0.5, (p2_prev[1] + p2[1]) * 0.5, (p2_prev[2] + p2[2]) * 0.5)
            d2 = math.dist(p2_prev, p2)
            y2 = math.atan2(p2[0] - p2_prev[0], p2[2] - p2_prev[2])
            pt2 = -math.atan2(p2[1] - p2_prev[1], max(1e-4, math.hypot(p2[0] - p2_prev[0], p2[2] - p2_prev[2])))
            out.append(pack_box(mid2[0], mid2[1], mid2[2], 0.11, 0.11, d2 * 1.18, (145, 248, 255, 215), (pt2, y2, 0.0), emissive=1))
            p2_prev = p2

        y_h2 = math.atan2(h2[0] - branch_pt[0], h2[2] - branch_pt[2])
        add_spectral_wind_hand(out, h2, y_h2, 0.2, scale=0.88, clench=0.95 if p > 0.45 else 0.3, soul_tint=True)
        if p >= 0.48:
            ss = 0.24 + (p - 0.48) * 0.34
            out.append(pack_box(h2[0], h2[1], h2[2], ss, ss * 1.25, ss, (135, 252, 255, 240), (t * 5, t * 7, 0), emissive=1))
            add_wind_ring(out, h2, ss * 1.6, 0.06, 10, (100, 244, 255, 210), (0.6, t * 9, 0.3))


def add_crescent_slice(out, center, yaw, pitch, width=4.0, depth=1.5, thick=0.22):
    segs = 14
    prot = (pitch, yaw, 0.16)
    for i in range(segs):
        u = ((i + 0.5) / float(segs)) * 2.0 - 1.0
        taper = max(0.15, 1.0 - u * u)
        lx = u * (width * 0.5)
        lz = taper * depth
        sw = (width / segs) * 1.22
        add_local_box(out, center, prot, (lx, 0.0, lz), (sw, thick * taper, 0.42 * taper), (245, 254, 255, 232), (0, -u * 0.65, 0), emissive=1)
        add_local_box(out, center, prot, (lx, 0.0, lz - 0.32), (sw * 1.05, thick * 0.6 * taper, 0.55 * taper), (150, 240, 255, 175), (0, -u * 0.65, 0), emissive=1)


def add_wind_monster(out, center, yaw=0.0, t=0.0, scale=1.0, arm_sweep=0.0):
    """Towering ~4.2-block Ethereal Phantom Wind Monster Colossus suspending the player in its chest."""
    cx, cy, cz = center
    hover = math.sin(t * 3.2) * 0.12
    origin = (cx, cy + hover, cz)
    prot = (0.0, yaw, 0.0)
    s = scale

    ghost_w = (225, 248, 255, 158)
    ghost_c = (152, 238, 255, 148)
    ghost_bright = (242, 254, 255, 198)
    eye_glow = (128, 254, 255, 255)

    # Horned spectral skull mask hovering above player
    add_local_box(out, origin, prot, (0, 2.75 * s, 0.05 * s), (0.95 * s, 0.85 * s, 0.88 * s), ghost_w, emissive=1)
    add_local_box(out, origin, prot, (0, 2.28 * s, 0.15 * s), (0.72 * s, 0.24 * s, 0.55 * s), ghost_c, emissive=1)
    # Glowing piercing cyan eyes
    add_local_box(out, origin, prot, (-0.24 * s, 2.78 * s, 0.50 * s), (0.26 * s, 0.14 * s, 0.08 * s), eye_glow, emissive=1)
    add_local_box(out, origin, prot, (0.24 * s, 2.78 * s, 0.50 * s), (0.26 * s, 0.14 * s, 0.08 * s), eye_glow, emissive=1)
    # Swept phantom horns & crown crest
    for sign in (-1.0, 1.0):
        add_local_box(out, origin, prot, (sign * 0.62 * s, 3.30 * s, -0.05 * s), (0.28 * s, 0.72 * s, 0.30 * s), ghost_bright, (-0.25, 0, -sign * 0.35), emissive=1)
        add_local_box(out, origin, prot, (sign * 0.86 * s, 3.85 * s, -0.25 * s), (0.18 * s, 0.60 * s, 0.22 * s), ghost_c, (-0.45, 0, -sign * 0.45), emissive=1)
    add_local_box(out, origin, prot, (0, 3.45 * s, 0.0 * s), (0.30 * s, 0.55 * s, 0.65 * s), ghost_c, (-0.2, 0, 0), emissive=1)

    # Broad hunched storm shoulders + rear shroud framing the suspended player in center!
    for sign in (-1.0, 1.0):
        add_local_box(out, origin, prot, (sign * 1.25 * s, 2.25 * s, 0.0), (0.95 * s, 0.75 * s, 1.05 * s), ghost_w, (0, 0, -sign * 0.18), emissive=1)
        add_local_box(out, origin, prot, (sign * 1.55 * s, 2.75 * s, -0.15 * s), (0.42 * s, 0.65 * s, 0.68 * s), ghost_c, (-0.22, 0, -sign * 0.36), emissive=1)
    add_local_box(out, origin, prot, (0, 1.55 * s, -0.78 * s), (2.0 * s, 1.95 * s, 0.32 * s), ghost_c, emissive=1)
    # Open ribcage wind bands curving around player
    for ry_off, rx_off in ((1.85, 1.08), (1.25, 0.96)):
        for sign in (-1.0, 1.0):
            add_local_box(out, origin, prot, (sign * rx_off * s, ry_off * s, 0.05 * s), (0.24 * s, 0.28 * s, 1.05 * s), ghost_bright, (0, sign * 0.15, 0), emissive=1)

    # Massive floating 3-clawed phantom forearms
    for sign in (-1.0, 1.0):
        sw = math.sin(t * 2.8 + sign) * 0.12 + arm_sweep
        ax = sign * 1.75 * s
        add_local_box(out, origin, prot, (ax, 1.45 * s, 0.55 * s + sw * 0.4), (0.68 * s, 1.15 * s, 0.68 * s), ghost_w, (0.42 + sw, 0, -sign * 0.15), emissive=1)
        add_local_box(out, origin, prot, (ax * 1.02, 0.95 * s, 1.10 * s + sw * 0.6), (0.76 * s, 0.52 * s, 0.65 * s), ghost_bright, (0.55 + sw, 0, 0), emissive=1)
        for ci, coff in enumerate((-0.26, 0.0, 0.26)):
            clen = 0.85 if ci == 1 else 0.72
            add_local_box(out, origin, prot, (ax * 1.02 + coff * s, 0.58 * s, 1.52 * s + sw * 0.7), (0.15 * s, clen * s, 0.18 * s), eye_glow, (0.85 + sw, 0, 0), emissive=1)

    # Swirling tornado vortex rings below suspended player!
    add_wind_ring(out, (origin[0], origin[1] + 0.55 * s, origin[2]), 1.15 * s, 0.18 * s, 14, (220, 248, 255, 165), (0.08, t * 4.5, 0.0))
    add_wind_ring(out, (origin[0], origin[1] + 0.12 * s, origin[2]), 0.82 * s, 0.16 * s, 12, (145, 240, 255, 160), (-0.06, -t * 6.0, 0.0))
    add_wind_ring(out, (origin[0], origin[1] + 1.50 * s, origin[2]), 1.65 * s, 0.11 * s, 16, (230, 252, 255, 115), (0.28, t * 3.2, -0.22))


# ---------------------------------------------------------------------------
# 4. RENDER 2X-SUPERSAMPLED 3-PANEL SHOWCASE PNG
# ---------------------------------------------------------------------------
def render_frame(proc, W, H, bg_mode, cam_pos, look_at, fov, boxes):
    hdr = struct.pack("<iii", W, H, bg_mode)
    cam = struct.pack("<fffffff", cam_pos[0], cam_pos[1], cam_pos[2], look_at[0], look_at[1], look_at[2], fov)
    cnt = struct.pack("<i", len(boxes))
    proc.stdin.write(hdr + cam + cnt + b"".join(boxes))
    proc.stdin.flush()
    raw = proc.stdout.read(W * H * 3)
    return Image.frombytes("RGB", (W, H), raw)


def render_showcase(proc):
    PW, PH = 640, 680
    SS = 2

    # Panel 1: Hero Closeup of the Air Steppers Winged Aero Boots
    b1 = []
    add_air_stepper_boot(b1, (-0.58, 0.30, 0.0), (0.06, 0.52, 0.0), is_left=False, flutter=0.14, scale=1.75)
    add_air_stepper_boot(b1, (0.62, 0.52, -0.10), (-0.06, -0.38, 0.0), is_left=True, flutter=0.18, scale=1.75)
    add_wind_ring(b1, (0.02, 0.05, 0.0), 1.38, 0.075, 16, (232, 252, 255, 175), (0.0, 0.4, 0.0))
    add_wind_ring(b1, (0.02, 0.28, 0.0), 1.66, 0.055, 16, (145, 240, 255, 135), (0.14, -0.6, 0.08))
    p1 = render_frame(proc, PW * SS, PH * SS, 0, (1.85, 1.85, 4.45), (0.02, 0.72, -0.12), 36.0, b1).resize((PW, PH), Image.Resampling.LANCZOS)

    # Panel 2: 20-Block Snaking Wind Tendril Choking Mob + 2nd Hand Ripping Soul
    b2 = []
    add_terrain(b2, 16, 16, 0.0)
    add_player(b2, (-2.15, 0.0, 0.2), yaw=1.48, t=2.2, right_arm_raise=1.0)
    mob_pos = (1.95, 0.85, -0.1)
    add_zombie(b2, mob_pos, yaw=-1.55, t=2.2, choked=True)
    throat = (mob_pos[0], mob_pos[1] + 1.45, mob_pos[2])
    add_wind_tendril(b2, (-1.40, 1.28, 0.18), throat, t=2.2, amplified=False, second_hand_prog=0.82, mob_throat=throat)
    add_wind_ring(b2, (mob_pos[0], mob_pos[1] + 0.1, mob_pos[2]), 0.72, 0.06, 12, (220, 248, 255, 140), (0, 0.8, 0))
    p2 = render_frame(proc, PW * SS, PH * SS, 1, (0.0, 3.1, 9.6), (-0.05, 1.35, 0.0), 40.0, b2).resize((PW, PH), Image.Resampling.LANCZOS)

    # Panel 3: [V] Towering Ethereal Wind Monster Colossus (Player Suspended Inside Core!)
    b3 = []
    add_terrain(b3, 16, 16, 0.0)
    add_player(b3, (0.0, 0.65, 0.0), yaw=0.25, t=3.5, monster=True)
    add_wind_monster(b3, (0.0, 0.15, 0.0), yaw=0.25, t=3.5, scale=1.02, arm_sweep=0.05)
    p3 = render_frame(proc, PW * SS, PH * SS, 2, (2.65, 2.95, 8.2), (0.0, 2.05, 0.0), 42.0, b3).resize((PW, PH), Image.Resampling.LANCZOS)

    canvas = Image.new("RGB", (PW * 3, PH + 100), (10, 15, 24))
    canvas.paste(p1, (0, 56))
    canvas.paste(p2, (PW, 56))
    canvas.paste(p3, (PW * 2, 56))

    draw = ImageDraw.Draw(canvas)
    try:
        font_title = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
        font_sub = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 14)
    except Exception:
        font_title = ImageFont.load_default()
        font_sub = ImageFont.load_default()

    draw.text((24, 16), "AIR STEPPERS MOD  //  ETHEREAL PHANTOM WIND EDITION (NEOFORGE 1.21.1)", fill=(225, 250, 255), font=font_title)
    draw.line((0, 55, PW * 3, 55), fill=(72, 168, 195), width=2)
    draw.line((PW, 56, PW, PH + 100), fill=(42, 84, 108), width=2)
    draw.line((PW * 2, 56, PW * 2, PH + 100), fill=(42, 84, 108), width=2)

    labels = [
        ("AIR STEPPERS WINGED BOOTS", "Silver-white aero greaves, glowing vents & F5 foot bounce"),
        ("20-BLOCK WIND TENDRIL + SOUL RIP", "Chokes mobs & 2nd spectral hand pulls Soul from throat"),
        ("[V] ETHEREAL WIND MONSTER", "Towering clawed wind colossus suspending you in its core"),
    ]
    for i, (t1, t2) in enumerate(labels):
        ox = i * PW + 20
        draw.text((ox, PH + 62), t1, fill=(155, 245, 255), font=font_sub)
        draw.text((ox, PH + 80), t2, fill=(185, 205, 220), font=font_sub)

    out_png = os.path.join(ART_DIR, "air_steppers_showcase.png")
    canvas.save(out_png)
    print(f"Saved 2x-supersampled showcase: {out_png}")


# ---------------------------------------------------------------------------
# 5. RENDER 30 FPS HD 1280x720 ACTION PREVIEW VIDEO (MINIMALIST — NO HUD BARS!)
# ---------------------------------------------------------------------------
def render_action_video(proc):
    W, H = 1280, 720
    FPS = 30
    TOTAL = 480  # 16.0 seconds
    out_mp4 = os.path.join(ART_DIR, "air_steppers_action.mp4")

    try:
        font_cap = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 20)
        font_hint = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 14)
    except Exception:
        font_cap = ImageFont.load_default()
        font_hint = ImageFont.load_default()

    ffmpeg = subprocess.Popen(
        [
            "ffmpeg", "-y",
            "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS),
            "-i", "pipe:0",
            "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "18", "-preset", "fast",
            out_mp4,
        ],
        stdin=subprocess.PIPE,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )

    print(f"Rendering {TOTAL} HD 1280x720 Air Steppers action frames (minimalist, zero HUD bars)...")
    for f in range(TOTAL):
        t = f / float(FPS)
        boxes = []
        bg_mode = 1
        title = ""
        subtitle = ""

        # SCENE 1 (0..71): F5 Idle Foot Bounce + Continuous Hand Wind Gusts
        if f < 72:
            u = f / 71.0
            add_terrain(boxes, 16, 16, 0.0)
            bounce = abs(math.sin(t * 7.8)) * 0.24
            add_player(boxes, (0.0, 0.0, 0.0), yaw=0.35 + math.sin(u * math.pi) * 0.45, t=t, bounce=bounce)
            # Soft white bounce air puff ring on each foot tap
            puff = (t * 2.5) % 1.0
            add_wind_ring(boxes, (0.0, 0.06, 0.0), 0.35 + puff * 0.65, 0.055, 12, (235, 252, 255, int((1.0 - puff) * 185)))
            cam = (2.2 * math.sin(u * 0.9 - 0.3), 1.65, 4.1)
            look = (0.0, 0.95, 0.0)
            title = "AIR STEPPERS  //  F5 IDLE BOUNCE & HAND GUSTS"
            subtitle = "Rhythmic foot bounce on equip + constant ethereal gusts across both hands"

        # SCENE 2 (72..185): Mid-Air Wind-Charge Double Jump -> Brief Float -> Superman Rocket -> Clean Stop
        elif f < 186:
            sf = f - 72
            add_terrain(boxes, 26, 20, 0.0)
            if sf < 26:
                # Jump up + mid-air Wind-Charge Double Jump bounce!
                p = sf / 25.0
                if sf < 10:
                    py = 1.6 * (sf / 10.0)
                    px = -5.0 + sf * 0.14
                else:
                    q = (sf - 10) / 15.0
                    py = 1.6 + 2.6 * math.sin(q * math.pi * 0.5)
                    px = -3.6 + q * 1.4
                    # Expanding Wind Charge burst ring at double-jump apex!
                    rr = 0.4 + q * 2.2
                    add_wind_ring(boxes, (-3.6, 1.65, 0.0), rr, 0.11, 14, (242, 254, 255, int((1.0 - q) * 220)))
                    add_wind_ring(boxes, (-3.6, 1.65, 0.0), rr * 0.72, 0.09, 12, (150, 242, 255, int((1.0 - q) * 180)))
                add_player(boxes, (px, py, 0.0), yaw=1.57, t=t)
                cam = (px - 1.5, py + 1.4, 7.6)
                look = (px + 0.8, py + 0.8, 0.0)
                title = "DOUBLE JUMP  //  WIND CHARGE BOUNCE"
                subtitle = "Press Jump in mid-air for an instant wind-charge boost"
            elif sf < 48:
                # Hold Jump: Brief slow ethereal float down before rocket ignition!
                q = (sf - 26) / 21.0
                px = -2.2 + q * 0.6
                py = 4.2 - q * 0.45
                add_player(boxes, (px, py, 0.0), yaw=1.57, pitch=0.18 + q * 0.35, t=t)
                add_wind_ring(boxes, (px, py + 0.85, 0.0), 1.35 - q * 0.65, 0.08, 14, (220, 250, 255, int(130 + q * 100)), (0.3, t * 8, 0.2))
                cam = (px - 1.2, py + 1.2, 7.2)
                look = (px + 1.0, py + 0.7, 0.0)
                title = "HOLD JUMP  //  ETHEREAL FLOAT..."
                subtitle = "Gentle slow float builds pressure before sudden rocket ignition"
            elif sf < 94:
                # SUDDEN SUPERMAN ROCKET FLIGHT with banking tilt & sonic wind rings!
                q = (sf - 48) / 45.0
                px = -1.6 + q * 11.5
                py = 3.75 + math.sin(q * math.pi) * 1.15
                pz = math.sin(q * math.pi * 1.6) * 1.4
                bank = math.cos(q * math.pi * 1.6) * 0.48
                add_player(boxes, (px, py, pz), yaw=1.57, pitch=1.48, roll=bank, t=t, flight=True)
                # Sonic wind rings trailing behind Superman flight!
                for ri in range(4):
                    ph = ((t * 3.8 + ri * 0.25) % 1.0)
                    rx = px - 0.7 - ph * 4.5
                    add_wind_ring(boxes, (rx, py + 0.85, pz), 0.55 + ph * 1.25, 0.09, 14, (238, 252, 255, int((1.0 - ph) * 215)), (0.0, 0.0, 1.57))
                cam = (px - 2.6, py + 1.9, pz + 7.2)
                look = (px + 1.2, py + 0.8, pz)
                title = "SUPERMAN ROCKET FLIGHT"
                subtitle = "Full 3D high-speed flight following where you look with smooth banking tilt"
            else:
                # Release Jump -> Instant crisp air-brake stop!
                q = (sf - 94) / 19.0
                px = 9.9 + (1.0 - (1.0 - q) ** 2) * 0.75
                py = 3.75 - q * 0.25
                add_player(boxes, (px, py, 0.0), yaw=1.57, pitch=max(0.0, 1.45 * (1.0 - q * 1.3)), t=t)
                add_wind_ring(boxes, (px + 0.65, py + 0.9, 0.0), 0.55 + q * 1.15, 0.09, 14, (240, 252, 255, int((1.0 - q) * 200)), (0, 0, 1.57))
                cam = (px - 2.0, py + 1.6, 6.8)
                look = (px + 0.4, py + 0.85, 0.0)
                title = "RELEASE JUMP  //  CRISP AIR-BRAKE STOP"
                subtitle = "Letting go of Jump brings rocket flight to an immediate controlled stop"

        # SCENE 3 (186..293): Left-Click Quick Air Blast (breaks glass/leaves) -> Charged Crescent Wind Slice (carves stone/wood!)
        elif f < 294:
            sf = f - 186
            add_terrain(boxes, 20, 16, 0.0)
            glass_broken = sf >= 26
            wall_sliced = sf >= 82

            # Fragile Glass & Leaves obstacle at x = 0.5
            if not glass_broken:
                for gy in range(3):
                    for gz in (-1, 0, 1):
                        col = (180, 232, 248, 140) if gy < 2 else (56, 128, 48, 255)
                        boxes.append(pack_box(0.5, gy + 0.5, gz, 0.35 if gy < 2 else 0.95, 0.96, 0.96, col))
            elif sf < 44:
                q = (sf - 26) / 18.0
                for si in range(12):
                    ang = si * 1.1
                    boxes.append(pack_box(0.5 + q * (1.8 + (si % 3)), 0.8 + (si % 3) * 0.7 - q * q * 0.8, math.sin(ang) * (0.8 + q * 1.4), 0.28, 0.28, 0.28, (188, 236, 252, int((1 - q) * 210)), (q * 6, q * 5, 0)))

            # Heavier Stone & Oak Wood wall at x = 4.2
            for wy in range(4):
                for wz in (-2, -1, 0, 1, 2):
                    if wall_sliced and wy in (1, 2) and abs(wz) <= 1:
                        continue
                    col = (132, 136, 142) if (wy + wz) % 2 == 0 else (124, 94, 58)
                    boxes.append(pack_box(4.2, wy + 0.5, wz, 0.98, 0.98, 0.98, col))
            if wall_sliced and sf < 104:
                q = (sf - 82) / 22.0
                for si in range(14):
                    boxes.append(pack_box(4.2 + q * (2.5 + si * 0.25), 1.5 + (si % 2) * 0.9 - q * q * 1.2, ((si % 5) - 2) * 0.65, 0.35, 0.35, 0.35, (136, 140, 146), (q * 7, q * 6, 0)))

            if sf < 36:
                # Quick Left-Click Visible White Air Blast!
                add_player(boxes, (-3.6, 0.0, 0.0), yaw=1.57, t=t, right_arm_raise=1.0)
                if sf >= 6 and sf < 34:
                    q = (sf - 6) / 27.0
                    bx = -2.6 + q * 4.8
                    boxes.append(pack_box(bx, 1.32, 0.0, 0.44, 0.44, 0.44, (248, 254, 255, 235), (t * 14, t * 18, 0), emissive=1))
                    add_wind_ring(boxes, (bx, 1.32, 0.0), 0.55, 0.09, 12, (195, 245, 255, 195), (0.4, t * 12, 1.57))
                title = "LEFT-CLICK  //  WHITE AIR BLAST"
                subtitle = "Visible wind projectile shatters glass & foliage and knocks back mobs"
            elif sf < 66:
                # Diegetic Hand Swirl Charge (ZERO HUD charge bar!)
                q = (sf - 36) / 29.0
                add_player(boxes, (-3.6, 0.0, 0.0), yaw=1.57, t=t, right_arm_raise=1.0, charge=q)
                title = "HOLD LEFT-CLICK  //  DIEGETIC WIND CHARGE"
                subtitle = "Minimalist — no charge bar; hand wind spirals tighten until slice is ready"
            else:
                # Massive Glowing Crescent Wind Slice carving through stone & oak!
                add_player(boxes, (-3.6, 0.0, 0.0), yaw=1.57, t=t, right_arm_raise=1.0)
                q = (sf - 66) / 38.0
                sx = -2.4 + q * 9.8
                add_crescent_slice(boxes, (sx, 1.55, 0.0), yaw=1.57, pitch=0.0, width=4.1, depth=1.5, thick=0.24)
                title = "RELEASE  //  CRESCENT WIND SLICE"
                subtitle = "Wide crescent blade carves cleanly through wood, dirt, and stone"

            cam = (0.2, 3.6, 8.8)
            look = (0.6, 1.4, 0.0)

        # SCENE 4 (294..401): 20-Block Snaking Wind Tendril -> Block Grab/Throw + Mob Choke & Throat Soul Extraction!
        elif f < 402:
            sf = f - 294
            add_terrain(boxes, 22, 16, 0.0)
            add_player(boxes, (-4.2, 0.0, 0.2), yaw=1.52, t=t, right_arm_raise=1.0)

            if sf < 42:
                # Snaking tendril scroll-extends, grabs a stone block & hurls it!
                p = sf / 41.0
                if sf < 26:
                    q = sf / 25.0
                    bx = 1.6 + math.sin(q * math.pi) * 2.2  # Scroll extend!
                    by = 0.5 + math.sin(q * math.pi * 0.5) * 1.45
                    add_wind_tendril(boxes, (-3.45, 1.28, 0.18), (bx, by, 0.0), t=t)
                    boxes.append(pack_box(bx, by, 0.0, 0.92, 0.92, 0.92, (132, 138, 146), (0, t * 2.5, 0)))
                else:
                    q = (sf - 26) / 15.0
                    bx = 1.6 + q * 7.2
                    by = 1.95 - q * q * 1.1
                    boxes.append(pack_box(bx, by, 0.0, 0.92, 0.92, 0.92, (132, 138, 146), (q * 7, q * 9, 0)))
                    add_wind_ring(boxes, (bx, by, 0.0), 0.85, 0.10, 12, (230, 252, 255, 180), (0, t * 9, 1.57))
                cam = (-0.6, 3.3, 8.6)
                look = (0.2, 1.35, 0.0)
                title = "RIGHT-CLICK + SCROLL  //  20-BLOCK WIND TENDRIL"
                subtitle = "Scroll while holding right-click to extend/retract, grab blocks & hurl them"
            else:
                # Grabbing Zombie -> Choke -> 2nd Spectral Hand Down Throat -> Ripping Glowing Soul Back to Player!
                q = (sf - 42) / 65.0
                mob_y = 0.95 + math.sin(t * 4.5) * 0.12
                mob_pos = (2.6, mob_y, -0.1)
                add_zombie(boxes, mob_pos, yaw=-1.57, t=t, choked=True)
                throat = (mob_pos[0], mob_pos[1] + 1.45, mob_pos[2])

                if q < 0.72:
                    prog = max(0.0, (q - 0.12) / 0.60)
                    add_wind_tendril(boxes, (-3.45, 1.28, 0.18), throat, t=t, second_hand_prog=prog, mob_throat=throat)
                    title = "MOB CHOKE  //  DUAL-HAND SOUL EXTRACTION"
                    subtitle = "2nd spectral wind hand emerges down the mob's throat to rip out its Soul"
                else:
                    # Ripped Soul curves back into the player -> heals & surges Wind Monster energy!
                    s_q = (q - 0.72) / 0.28
                    add_wind_tendril(boxes, (-3.45, 1.28, 0.18), throat, t=t)
                    sx = throat[0] * (1 - s_q) + (-4.2) * s_q
                    sy = throat[1] * (1 - s_q) + 1.25 * s_q + math.sin(s_q * math.pi) * 1.45
                    sz = throat[2] * (1 - s_q) + 0.2 * s_q
                    boxes.append(pack_box(sx, sy, sz, 0.36, 0.44, 0.36, (135, 252, 255, 245), (t * 8, t * 11, 0), emissive=1))
                    add_wind_ring(boxes, (sx, sy, sz), 0.62, 0.08, 12, (110, 245, 255, 215), (0.6, t * 12, 0.3))
                    title = "SOUL ABSORBED  //  HEALS & FUELS [V] FORM"
                    subtitle = "Extracted Soul flies back into you — massive soul-rip damage + regen"
                cam = (-0.5, 3.1, 8.2)
                look = (-0.3, 1.55, 0.0)

        # SCENE 5 (402..479): Press [V] -> Towering Ethereal Wind Monster Colossus Overdrive!
        else:
            sf = f - 402
            u = sf / 77.0
            bg_mode = 2
            add_terrain(boxes, 22, 18, 0.0)
            grow = min(1.0, sf / 18.0)
            ease = 1.0 - (1.0 - grow) ** 3

            # Eruption rings on [V] activation
            if sf < 24:
                p = sf / 23.0
                add_wind_ring(boxes, (0.0, 1.4, 0.0), 0.6 + p * 3.8, 0.15, 16, (150, 246, 255, int((1 - p) * 230)))

            arm_sw = math.sin(max(0.0, (sf - 32) / 14.0) * math.pi) * 0.65 if 32 <= sf <= 46 else 0.0
            add_player(boxes, (0.0, 0.68 * ease, 0.0), yaw=0.45, t=t, monster=True, right_arm_raise=1.0 if sf >= 34 else 0.0)
            add_wind_monster(boxes, (0.0, 0.12, 0.0), yaw=0.45, t=t, scale=0.25 + 0.90 * ease, arm_sweep=arm_sw)

            # Amplified Super Crescent Wind Slice unleashed from the Wind Monster!
            if sf >= 38:
                sq = (sf - 38) / 39.0
                s_dist = 1.6 + sq * 9.5
                sx = math.sin(0.45) * s_dist
                sz = math.cos(0.45) * s_dist
                add_crescent_slice(boxes, (sx, 1.85, sz), yaw=0.45, pitch=0.0, width=6.2, depth=2.1, thick=0.34)

            cam = (3.1 + math.sin(u * 1.4) * 2.2, 3.4, 9.0)
            look = (0.4, 2.15, 0.4)
            title = "PRESS [V]  //  ETHEREAL WIND MONSTER COLOSSUS"
            subtitle = "Towering ghostly aura suspends you inside — every ability amplified"

        img = render_frame(proc, W, H, bg_mode, cam, look, 44.0, boxes)
        draw = ImageDraw.Draw(img)
        # Minimalist clean corner caption only (ZERO HUD charge bars!)
        draw.rectangle((18, 16, 675, 74), fill=(8, 14, 22))
        draw.rectangle((18, 16, 675, 74), outline=(110, 232, 255), width=2)
        draw.text((32, 24), title, fill=(225, 252, 255), font=font_cap)
        draw.text((32, 50), subtitle, fill=(170, 220, 238), font=font_hint)

        ffmpeg.stdin.write(img.tobytes())

    ffmpeg.stdin.close()
    ffmpeg.wait()
    print(f"Encoded HD Action Preview Video: {out_mp4}")


def main():
    build_boots_bbmodel()
    build_wind_monster_bbmodel()
    compile_renderer()
    proc = subprocess.Popen(
        [RENDERER_BIN],
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
    )
    try:
        render_showcase(proc)
        render_action_video(proc)
    finally:
        proc.stdin.close()
        proc.wait()


if __name__ == "__main__":
    main()

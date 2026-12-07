#!/usr/bin/env python3
"""
Ports Official Jbip [1.8] Beaconators (v0.8a) from MC 1.8 -> MC 26.3:
- Rewrites all 497 command blocks in the MC 26.3-upgraded region files
- Scopes selectors to finlandia:beaconators (tag=finlandia_beaconators / map bounding box)
- Renames colliding objective `time` -> `bc_time` and team `spectator` -> `bc_spectator`
- Uses Mc263Tool patch-mca to write lossless MC 26.3 .mca files
- Generates beaconators:reset_players function & clean scoreboard metadata JSON
"""
import json
import pathlib
import re
import shutil
import subprocess

AUDIT_MCA = pathlib.Path("/home/antigravity/realms-imports/audit/beaconators_mca.jsonl")
AUDIT_SB = pathlib.Path("/home/antigravity/realms-imports/audit/beaconators_scoreboard.json")
SRC_WORLD = pathlib.Path("/home/antigravity/realms-imports/run-beaconators/world/dimensions/minecraft/overworld")
DST_MAP = pathlib.Path("/home/antigravity/realms-imports/staged/maps/beaconators")
DST_DP = pathlib.Path("/home/antigravity/realms-imports/staged/data/beaconators")
PATCH_FILE = pathlib.Path("/home/antigravity/realms-imports/audit/beaconators_patches.json")
CP_FILE = pathlib.Path("/home/antigravity/realms-imports/mc263.cp")

TAG = "finlandia_beaconators"
BC_BOX = "distance=0.."

BC_OBJECTIVES = [
    "killRow", "Beacons", "2coins", "coins", "bc_time", "double", "haste",
    "Pig", "jump", "flame", "Beacon2", "Kills", "timer", "coin", "speed",
    "Beacon3", "Beacon1", "spectator", "secret", "grapin", "Death", "Ocelot",
]

EFFECT_MAP = {
    "1": "minecraft:speed",
    "3": "minecraft:haste",
    "5": "minecraft:strength",
    "8": "minecraft:jump_boost",
    "10": "minecraft:regeneration",
    "11": "minecraft:resistance",
    "14": "minecraft:invisibility",
    "19": "minecraft:poison",
    "22": "minecraft:absorption",
    "23": "minecraft:saturation",
}

ENCH_MAP = {
    0: "minecraft:protection",
    2: "minecraft:feather_falling",
    3: "minecraft:blast_protection",
    4: "minecraft:projectile_protection",
    7: "minecraft:thorns",
    16: "minecraft:sharpness",
    19: "minecraft:knockback",
    20: "minecraft:fire_aspect",
    48: "minecraft:power",
    49: "minecraft:punch",
}

ATTR_MAP = {
    "generic.attackDamage": "minecraft:attack_damage",
    "generic.maxHealth": "minecraft:max_health",
    "generic.knockbackResistance": "minecraft:knockback_resistance",
    "generic.movementSpeed": "minecraft:movement_speed",
}

OP_MAP = {0: "add_value", 1: "add_multiplied_base", 2: "add_multiplied_total"}

NUM_ITEM_MAP = {
    258: "minecraft:iron_axe",
    262: "minecraft:arrow",
    272: "minecraft:stone_sword",
    299: "minecraft:leather_chestplate",
    300: "minecraft:leather_leggings",
    301: "minecraft:leather_boots",
    302: "minecraft:chainmail_helmet",
    303: "minecraft:chainmail_chestplate",
    304: "minecraft:chainmail_leggings",
    306: "minecraft:iron_helmet",
    309: "minecraft:iron_boots",
    322: "minecraft:golden_apple",
    368: "minecraft:ender_pearl",
    373: "minecraft:potion",
}

PARTICLE_MAP = {
    "fireworksSpark": "minecraft:firework",
    "explode": "minecraft:poof",
    "largeexplode": "minecraft:explosion_emitter",
    "flame": "minecraft:flame",
    "lava": "minecraft:lava",
}

SOUND_MAP = {
    "mob.enderdragon.growl": "minecraft:entity.ender_dragon.growl",
    "mob.zombie.woodbreak": "minecraft:entity.zombie.attack_wooden_door",
}

ENTITY_MAP = {
    "FallingSand": "minecraft:falling_block",
    "WitherSkull": "minecraft:wither_skull",
    "Pig": "minecraft:pig",
    "Ozelot": "minecraft:ocelot",
    "Cow": "minecraft:cow",
    "Snowball": "minecraft:snowball",
}

GAMEMODE_MAP = {
    "0": "survival",
    "1": "creative",
    "2": "adventure",
    "3": "spectator",
}


def rename_obj(name: str) -> str:
    return "bc_time" if name == "time" else name


def rename_team(val: str) -> str:
    if val == "spectator":
        return "bc_spectator"
    if val == "!spectator":
        return "!bc_spectator"
    return val


def convert_block(block: str, meta: str | None = None) -> str:
    b = block.replace("minecraft:", "")
    m = meta if meta is not None else "0"
    if b == "stone":
        return {
            "0": "minecraft:stone",
            "5": "minecraft:andesite",
            "6": "minecraft:polished_andesite",
        }.get(m, "minecraft:stone")
    if b == "stonebrick":
        return {
            "0": "minecraft:stone_bricks",
            "2": "minecraft:cracked_stone_bricks",
        }.get(m, "minecraft:stone_bricks")
    if b == "unpowered_repeater":
        # 1.8 meta 3 => facing=east, delay=1
        facing = {"0": "south", "1": "west", "2": "north", "3": "east"}.get(m, "east")
        return f"minecraft:repeater[facing={facing},delay=1]"
    if b == "gravel":
        return "minecraft:gravel"
    if b == "barrier":
        return "minecraft:barrier"
    if b == "air":
        return "minecraft:air"
    return f"minecraft:{b}"


def convert_selector(sel_raw: str, extra_nbt: str | None = None, force_limit_one: bool = False) -> str:
    """Convert a 1.8 selector (e.g. @a[3,147,-8,25], @p[score_coin_min=2,r=6], @e[name=unknown]) to MC 26.3."""
    if not sel_raw.startswith("@"):
        return sel_raw
    sel_type = sel_raw[1]
    args_str = ""
    if len(sel_raw) > 2 and sel_raw[2] == "[" and sel_raw.endswith("]"):
        args_str = sel_raw[3:-1]

    parts = [p.strip() for p in args_str.split(",") if p.strip()] if args_str else []

    out_args = []
    scores_min = {}
    scores_max = {}
    r_min = None
    r_max = None
    lvl_min = None
    lvl_max = None
    positional = []

    for p in parts:
        if "=" not in p:
            positional.append(p)
            continue
        k, v = p.split("=", 1)
        k = k.strip()
        v = v.strip()
        if k == "r":
            r_max = v
        elif k == "rm":
            r_min = v
        elif k == "m":
            neg = v.startswith("!")
            gv = v[1:] if neg else v
            gm = GAMEMODE_MAP.get(gv, gv)
            out_args.append(f"gamemode={'!' if neg else ''}{gm}")
        elif k == "l":
            lvl_max = v
        elif k == "lm":
            lvl_min = v
        elif k.startswith("score_") and k.endswith("_min"):
            obj = rename_obj(k[len("score_") : -len("_min")])
            scores_min[obj] = v
        elif k.startswith("score_"):
            obj = rename_obj(k[len("score_") :])
            scores_max[obj] = v
        elif k == "team":
            out_args.append(f"team={rename_team(v)}")
        elif k == "type":
            neg = v.startswith("!")
            tv = v[1:] if neg else v
            tv = ENTITY_MAP.get(tv, tv if ":" in tv else f"minecraft:{tv.lower()}")
            out_args.append(f"type={'!' if neg else ''}{tv}")
        elif k == "name" and v == "unknown" and sel_type == "e":
            # 1.8 fishing bobber hack!
            out_args.append("type=minecraft:fishing_bobber")
        else:
            out_args.append(f"{k}={v}")

    # Positional 1.8 coords [x,y,z] or [x,y,z,r]
    if len(positional) >= 3:
        out_args.append(f"x={positional[0]}")
        out_args.append(f"y={positional[1]}")
        out_args.append(f"z={positional[2]}")
        if len(positional) >= 4 and r_max is None:
            r_max = positional[3]

    if r_min is not None or r_max is not None:
        if r_min is not None and r_max is not None:
            out_args.append(f"distance={r_min}..{r_max}")
        elif r_min is not None:
            out_args.append(f"distance={r_min}..")
        else:
            out_args.append(f"distance=..{r_max}")

    if lvl_min is not None or lvl_max is not None:
        if lvl_min is not None and lvl_max is not None:
            out_args.append(f"level={lvl_min}..{lvl_max}")
        elif lvl_min is not None:
            out_args.append(f"level={lvl_min}..")
        else:
            out_args.append(f"level=..{lvl_max}")

    all_score_objs = sorted(set(scores_min) | set(scores_max))
    if all_score_objs:
        sc_items = []
        for obj in all_score_objs:
            mn = scores_min.get(obj)
            mx = scores_max.get(obj)
            if mn is not None and mx is not None:
                sc_items.append(f"{obj}={mn}" if mn == mx else f"{obj}={mn}..{mx}")
            elif mn is not None:
                sc_items.append(f"{obj}={mn}..")
            else:
                # In 1.8 score_time=1200 meant <=1200; wait: for Beaconators timer thresholds it checks exact or <=
                sc_items.append(f"{obj}=..{mx}")
        out_args.append("scores={" + ",".join(sc_items) + "}")

    if extra_nbt:
        out_args.append(f"nbt={extra_nbt}")

    # Scope to finlandia:beaconators!
    if sel_type in ("a", "p", "r"):
        if f"tag={TAG}" not in out_args:
            out_args.insert(0, f"tag={TAG}")
    elif sel_type == "e":
        has_local = any(a.startswith(("distance=", "dx=", "x=")) for a in out_args)
        if not has_local:
            out_args.insert(0, BC_BOX)

    if force_limit_one and not any(a.startswith("limit=") for a in out_args):
        out_args.append("limit=1")
        if not any(a.startswith("sort=") for a in out_args):
            out_args.append("sort=nearest")

    return f"@{sel_type}[{','.join(out_args)}]" if out_args else f"@{sel_type}"


def clean_text_component(raw_json_str: str) -> str:
    """Parse lenient 1.8 JSON/SNBT tellraw/title text component into valid MC 26.3 JSON."""
    s = raw_json_str.strip()
    # Quote unquoted keys like {text:"...",color:gray}
    # Step 1: quote unquoted object keys
    s = re.sub(r'([{\[,]\s*)([a-zA-Z_][a-zA-Z0-9_]*)(\s*:)', r'\1"\2"\3', s)
    # Step 2: quote unquoted simple color values like "color":gray
    s = re.sub(r'("color"\s*:\s*)([a-z_]+)([}\],])', r'\1"\2"\3', s)
    obj = json.loads(s)

    def fix_node(node):
        if isinstance(node, list):
            return [fix_node(x) for x in node]
        if not isinstance(node, dict):
            return node
        out = {}
        for k, v in node.items():
            if k in ("bold", "italic", "underlined", "strikethrough", "obfuscated"):
                if isinstance(v, str):
                    out[k] = v.lower() == "true"
                else:
                    out[k] = bool(v)
            elif k == "color":
                if isinstance(v, str) and v.strip():
                    out[k] = v.strip()
                # Drop empty "color":"" which fails in MC 26.3!
            elif k == "selector":
                out[k] = convert_selector(v)
            elif k == "clickEvent" and isinstance(v, dict):
                act = v.get("action", "")
                val = v.get("value", "")
                if act == "open_url":
                    out["click_event"] = {"action": "open_url", "url": val}
                elif act == "run_command":
                    out["click_event"] = {"action": "run_command", "command": val}
                elif act == "suggest_command":
                    out["click_event"] = {"action": "suggest_command", "command": val}
            elif k == "hoverEvent" and isinstance(v, dict):
                act = v.get("action", "")
                val = v.get("value", "")
                if act == "show_text":
                    out["hover_event"] = {"action": "show_text", "value": fix_node(val)}
            elif k == "extra":
                out["extra"] = [fix_node(x) for x in v]
            else:
                out[k] = fix_node(v)
        return out

    fixed = fix_node(obj)
    return json.dumps(fixed, ensure_ascii=False, separators=(",", ":"))


def snbt_quote(s: str) -> str:
    return json.dumps(s, ensure_ascii=False)


def convert_give_item(item_raw: str, count: str, damage: str, nbt_str: str | None) -> str:
    """Convert 1.8 /give item + damage + NBT into MC 26.3 item[components] count."""
    item = item_raw.replace("minecraft:", "")
    dmg = int(damage) if damage.isdigit() else 0
    comps = []

    # Item renames by meta
    if item == "stained_glass_pane" and dmg == 11:
        item = "blue_stained_glass_pane"
    elif item == "spawn_egg":
        # Fire Spell! Use pig_spawn_egg spawning a harmless marker so minecraft.used:minecraft.pig_spawn_egg triggers!
        item = "pig_spawn_egg"
        comps.append('minecraft:entity_data={id:"minecraft:marker"}')
    elif item == "fishing_rod" and dmg > 0:
        comps.append(f"minecraft:damage={dmg}")

    if nbt_str:
        # Parse 1.8 NBT fields cleanly via regex (all Beaconators /give NBTs are flat & regular)
        # 1. Unbreakable
        if re.search(r'\bUnbreakable\s*:\s*1\b', nbt_str):
            comps.append("minecraft:unbreakable={}")

        # 2. display.Name
        m_name = re.search(r'Name\s*:\s*"([^"]*)"', nbt_str)
        if m_name:
            name_val = m_name.group(1)
            comps.append(f"minecraft:custom_name={snbt_quote(name_val)}")

        # 3. display.Lore
        m_lore = re.search(r'Lore\s*:\s*\[([^\]]*)\]', nbt_str)
        if m_lore:
            lore_lines = re.findall(r'"([^"]*)"', m_lore.group(1))
            if lore_lines:
                comps.append("minecraft:lore=[" + ",".join(snbt_quote(l) for l in lore_lines) + "]")

        # 4. ench:[{id:X,lvl:Y},...]
        m_ench = re.search(r'\bench\s*:\s*\[([^\]]*)\]', nbt_str)
        if m_ench:
            enchs = []
            for em in re.finditer(r'\{[^}]*id\s*:\s*(\d+)[^}]*lvl\s*:\s*(\d+)[^}]*\}', m_ench.group(1)):
                eid = int(em.group(1))
                lvl = int(em.group(2))
                ename = ENCH_MAP.get(eid)
                if ename:
                    enchs.append(f'"{ename}":{lvl}')
            if enchs:
                comps.append("minecraft:enchantments={" + ",".join(enchs) + "}")

        # 5. StoredEnchantments (used on Glasses of Truth solely for glint!)
        if "StoredEnchantments" in nbt_str:
            comps.append("minecraft:enchantment_glint_override=true")

        # 6. CanDestroy:["minecraft:beacon"]
        m_cd = re.search(r'CanDestroy\s*:\s*\[([^\]]*)\]', nbt_str)
        if m_cd:
            blocks = re.findall(r'"([^"]+)"', m_cd.group(1))
            if blocks:
                preds = ",".join(f'{{blocks:"{b}"}}' for b in blocks)
                comps.append(f"minecraft:can_break=[{preds}]")

        # 7. CanPlaceOn:["minecraft:diamond_block"]
        m_cp = re.search(r'CanPlaceOn\s*:\s*\[([^\]]*)\]', nbt_str)
        if m_cp:
            blocks = re.findall(r'"([^"]+)"', m_cp.group(1))
            if blocks:
                preds = ",".join(f'{{blocks:"{b}"}}' for b in blocks)
                comps.append(f"minecraft:can_place_on=[{preds}]")

        # 8. AttributeModifiers
        m_attr = re.search(r'AttributeModifiers\s*:\s*\[([^\]]*)\]', nbt_str)
        if m_attr:
            mods = []
            for idx, am in enumerate(re.finditer(r'\{([^}]*)\}', m_attr.group(1))):
                body = am.group(1)
                aname_m = re.search(r'AttributeName\s*:\s*"?([a-zA-Z0-9_.]+)"?', body)
                amt_m = re.search(r'Amount\s*:\s*(-?[0-9.]+)', body)
                op_m = re.search(r'Operation\s*:\s*(\d+)', body)
                if aname_m and amt_m:
                    aid = ATTR_MAP.get(aname_m.group(1), aname_m.group(1))
                    amt = amt_m.group(1)
                    op = OP_MAP.get(int(op_m.group(1)) if op_m else 0, "add_value")
                    # Pick appropriate slot so armor buffs apply when worn and weapons when held
                    slot = "any"
                    if "helmet" in item:
                        slot = "head"
                    elif "chestplate" in item:
                        slot = "chest"
                    elif "leggings" in item:
                        slot = "legs"
                    elif "boots" in item:
                        slot = "feet"
                    elif aid == "minecraft:attack_damage":
                        slot = "mainhand"
                    mod_id = f"beaconators:mod_{item}_{idx}"
                    mods.append(f'{{type:"{aid}",id:"{mod_id}",amount:{amt},operation:"{op}",slot:"{slot}"}}')
            if mods:
                comps.append("minecraft:attribute_modifiers=[" + ",".join(mods) + "]")

        # 9. HideFlags
        m_hf = re.search(r'HideFlags\s*:\s*(\d+)', nbt_str)
        if m_hf:
            hf = int(m_hf.group(1))
            hidden = []
            if hf & 1:
                hidden.append('"minecraft:enchantments"')
            if hf & 2:
                hidden.append('"minecraft:attribute_modifiers"')
            if hf & 4:
                hidden.append('"minecraft:unbreakable"')
            if hf & 8:
                hidden.append('"minecraft:can_break"')
            if hf & 16:
                hidden.append('"minecraft:can_place_on"')
            if hidden:
                comps.append("minecraft:tooltip_display={hidden_components:[" + ",".join(hidden) + "]}")

    comp_str = "[" + ",".join(comps) + "]" if comps else ""
    return f"minecraft:{item}{comp_str} {count}"


def convert_chest_setblock(x: str, y: str, z: str, nbt_str: str) -> str:
    """Convert 1.8 setblock x y z chest 0 replace {Items:[:{Count:1,Slot:1,id:368,Damage:0},...]} to MC 26.3."""
    items = []
    for im in re.finditer(r'\{([^}]*)\}', nbt_str):
        body = im.group(1)
        cnt_m = re.search(r'Count\s*:\s*(\d+)', body)
        slot_m = re.search(r'Slot\s*:\s*(\d+)', body)
        id_m = re.search(r'id\s*:\s*(\d+)', body)
        dmg_m = re.search(r'Damage\s*:\s*(\d+)', body)
        if not (cnt_m and slot_m and id_m):
            continue
        cnt = int(cnt_m.group(1))
        slot = int(slot_m.group(1))
        iid = int(id_m.group(1))
        dmg = int(dmg_m.group(1)) if dmg_m else 0
        if iid == 373:
            if dmg == 16428:
                items.append(
                    f'{{Slot:{slot}b,id:"minecraft:splash_potion",count:{cnt},'
                    f'components:{{"minecraft:potion_contents":{{potion:"minecraft:strong_harming"}}}}}}'
                )
            elif dmg == 8227:
                items.append(
                    f'{{Slot:{slot}b,id:"minecraft:potion",count:{cnt},'
                    f'components:{{"minecraft:potion_contents":{{potion:"minecraft:long_fire_resistance"}}}}}}'
                )
            else:
                items.append(f'{{Slot:{slot}b,id:"minecraft:potion",count:{cnt}}}')
        else:
            iname = NUM_ITEM_MAP.get(iid, "minecraft:apple")
            items.append(f'{{Slot:{slot}b,id:"{iname}",count:{cnt}}}')
    return f"setblock {x} {y} {z} minecraft:chest{{Items:[{','.join(items)}]}} replace"


def convert_command(raw_cmd: str) -> str:
    cmd = raw_cmd.strip()
    if not cmd:
        return ""
    if cmd.startswith("/"):
        cmd = cmd[1:].strip()

    # Incomplete unused command block from Jbip
    if cmd == "execute @e[type=Snowball] ~ ~-1 ~":
        return ""

    # 1. execute <sel> ~ ~ ~ <subcmd>
    m_exec = re.match(r'^execute\s+(@[a-z](?:\[[^\]]*\])?)\s+(~\S*\s+~\S*\s+~\S*)\s+(.+)$', cmd)
    if m_exec:
        sel_raw, coords, sub = m_exec.group(1), m_exec.group(2), m_exec.group(3).strip()
        sel_263 = convert_selector(sel_raw)
        sub_263 = convert_command(sub)
        if not sub_263:
            return ""
        # Fix tp <target> @e[type=minecraft:wither_skull] needing limit=1
        if coords == "~ ~ ~":
            return f"execute as {sel_263} at @s run {sub_263}"
        return f"execute as {sel_263} at @s positioned {coords} run {sub_263}"

    # 2. testfor <sel> [nbt]
    m_tf = re.match(r'^testfor\s+(@[a-z](?:\[[^\]]*\])?)(?:\s+(\{.*\}))?$', cmd)
    if m_tf:
        sel_raw = m_tf.group(1)
        nbt = m_tf.group(2)
        if nbt == "{inGround:1b}" and "name=unknown" in sel_raw:
            nbt = "{OnGround:1b}"
        return f"execute if entity {convert_selector(sel_raw, extra_nbt=nbt)}"

    # 3. testforblock x y z block [meta]
    m_tfb = re.match(r'^testforblock\s+(\S+\s+\S+\s+\S+)\s+(\S+)(?:\s+(\d+))?$', cmd)
    if m_tfb:
        return f"execute if block {m_tfb.group(1)} {convert_block(m_tfb.group(2), m_tfb.group(3))}"

    # 4. blockdata x y z {nbt}
    m_bd = re.match(r'^blockdata\s+(\S+\s+\S+\s+\S+)\s+(\{.*\})$', cmd)
    if m_bd:
        return f"data merge block {m_bd.group(1)} {m_bd.group(2)}"

    # 5. setblock chest with 1.8 Items
    m_chest = re.match(r'^setblock\s+(\S+)\s+(\S+)\s+(\S+)\s+chest\s+0\s+replace\s+(\{.*\})$', cmd)
    if m_chest:
        return convert_chest_setblock(m_chest.group(1), m_chest.group(2), m_chest.group(3), m_chest.group(4))

    # 6. setblock x y z block [meta] [mode]
    m_sb = re.match(r'^setblock\s+(\S+\s+\S+\s+\S+)\s+(\S+)(?:\s+(\d+))?(?:\s+(replace|keep|destroy))?$', cmd)
    if m_sb:
        blk = convert_block(m_sb.group(2), m_sb.group(3))
        mode = f" {m_sb.group(4)}" if m_sb.group(4) else ""
        return f"setblock {m_sb.group(1)} {blk}{mode}"

    # 7. Fix Jbip's 4 broken 1-coord fill commands: fill x y z stonebrick 2 replace
    m_fill_typo = re.match(r'^fill\s+(\S+\s+\S+\s+\S+)\s+(stonebrick)\s+(\d+)\s+replace$', cmd)
    if m_fill_typo:
        return f"setblock {m_fill_typo.group(1)} {convert_block(m_fill_typo.group(2), m_fill_typo.group(3))} replace"

    # 8. fill x1 y1 z1 x2 y2 z2 block [meta] [replace [filter] [filter_meta]]
    m_fill = re.match(
        r'^fill\s+(\S+\s+\S+\s+\S+\s+\S+\s+\S+\s+\S+)\s+(\S+)(?:\s+(\d+))?(?:\s+replace(?:\s+(\S+)(?:\s+(\d+))?)?)?$',
        cmd,
    )
    if m_fill:
        coords = m_fill.group(1)
        blk = convert_block(m_fill.group(2), m_fill.group(3))
        if m_fill.group(4):
            filt = convert_block(m_fill.group(4), m_fill.group(5))
            return f"fill {coords} {blk} replace {filt}"
        return f"fill {coords} {blk} replace"

    # 9. scoreboard teams join/leave
    m_tj = re.match(r'^scoreboard\s+teams\s+join\s+(\S+)\s+(.+)$', cmd)
    if m_tj:
        return f"team join {rename_team(m_tj.group(1))} {convert_selector(m_tj.group(2).strip())}"
    m_tl = re.match(r'^scoreboard\s+teams\s+leave\s+(.+)$', cmd)
    if m_tl:
        return f"team leave {convert_selector(m_tl.group(1).strip())}"

    # 10. scoreboard players reset @a -> safe function resetting ONLY Beaconators objectives!
    if cmd == "scoreboard players reset @a":
        return "function beaconators:reset_players"

    # 11. scoreboard players <add|set|remove|reset> <target> [obj] [val]
    m_sp = re.match(r'^scoreboard\s+players\s+(add|set|remove|reset)\s+(\S+)(?:\s+(\S+))?(?:\s+(\S+))?$', cmd)
    if m_sp:
        op, target, obj, val = m_sp.group(1), m_sp.group(2), m_sp.group(3), m_sp.group(4)
        target_263 = convert_selector(target) if target.startswith("@") else target
        if op == "reset":
            if obj:
                return f"scoreboard players reset {target_263} {rename_obj(obj)}"
            return f"scoreboard players reset {target_263}"
        return f"scoreboard players {op} {target_263} {rename_obj(obj)} {val}"

    # 12. gamemode 2/3 <sel>
    m_gm = re.match(r'^gamemode\s+(\S+)\s+(.+)$', cmd)
    if m_gm:
        gm = GAMEMODE_MAP.get(m_gm.group(1), m_gm.group(1))
        return f"gamemode {gm} {convert_selector(m_gm.group(2).strip())}"

    # 13. xp <N>L <sel>
    m_xp = re.match(r'^xp\s+(-?\d+)L\s+(.+)$', cmd)
    if m_xp:
        amt = int(m_xp.group(1))
        sel = convert_selector(m_xp.group(2).strip())
        if amt < 0:
            return f"xp set {sel} 0 levels"
        return f"xp add {sel} {amt} levels"

    # 14. effect <sel> <num_id> <dur> [amp] [hide]
    m_eff = re.match(r'^effect\s+(@[a-z](?:\[[^\]]*\])?)\s+(\d+)\s+(\d+)(?:\s+(\d+))?(?:\s+(true|false))?$', cmd)
    if m_eff:
        sel = convert_selector(m_eff.group(1))
        eid = EFFECT_MAP[m_eff.group(2)]
        dur = m_eff.group(3)
        amp = m_eff.group(4) or "0"
        hide = m_eff.group(5) or "false"
        return f"effect give {sel} {eid} {dur} {amp} {hide}"

    # 15. playsound <sound> <sel>
    m_ps = re.match(r'^playsound\s+(\S+)\s+(.+)$', cmd)
    if m_ps:
        snd = SOUND_MAP.get(m_ps.group(1), m_ps.group(1))
        return f"playsound {snd} master {convert_selector(m_ps.group(2).strip())}"

    # 16. particle <name> <x y z dx dy dz speed count> [sel]
    m_pt = re.match(r'^particle\s+(\S+)\s+(\S+\s+\S+\s+\S+\s+\S+\s+\S+\s+\S+\s+\S+\s+\S+)(?:\s+(@[a-z](?:\[[^\]]*\])?))?$', cmd)
    if m_pt:
        pname = PARTICLE_MAP.get(m_pt.group(1), f"minecraft:{m_pt.group(1)}")
        rest = m_pt.group(2)
        if m_pt.group(3):
            return f"particle {pname} {rest} normal {convert_selector(m_pt.group(3))}"
        return f"particle {pname} {rest} normal @a[tag={TAG}]"

    # 17. tellraw <sel> <json>
    m_tr = re.match(r'^tellraw\s+(@[a-z](?:\[[^\]]*\])?)\s+(.+)$', cmd)
    if m_tr:
        return f"tellraw {convert_selector(m_tr.group(1))} {clean_text_component(m_tr.group(2))}"

    # 18. title <sel> <title|subtitle> <json>
    m_ti = re.match(r'^title\s+(@[a-z](?:\[[^\]]*\])?)\s+(title|subtitle)\s+(.+)$', cmd)
    if m_ti:
        return f"title {convert_selector(m_ti.group(1))} {m_ti.group(2)} {clean_text_component(m_ti.group(3))}"

    # 19. give <sel> <item> [count] [damage] [{nbt}]
    m_give = re.match(r'^give\s+(@[a-z](?:\[[^\]]*\])?)\s+(\S+)(?:\s+(\d+))?(?:\s+(\d+))?(?:\s+(\{.*\}))?$', cmd)
    if m_give:
        sel = convert_selector(m_give.group(1))
        item_spec = convert_give_item(
            m_give.group(2),
            m_give.group(3) or "1",
            m_give.group(4) or "0",
            m_give.group(5),
        )
        return f"give {sel} {item_spec}"

    # 20. clear <sel> [item] [data] [maxCount] [{nbt}]
    m_clr = re.match(r'^clear\s+(@[a-z](?:\[[^\]]*\])?)(?:\s+(\S+))?(?:\s+(\d+))?(?:\s+(\d+))?(?:\s+(\{.*\}))?$', cmd)
    if m_clr:
        sel = convert_selector(m_clr.group(1))
        item = m_clr.group(2)
        if not item:
            return f"clear {sel}"
        item = item.replace("minecraft:", "")
        if item == "spawn_egg":
            item = "pig_spawn_egg"
        nbt = m_clr.group(5)
        max_cnt = m_clr.group(4)
        # Note: in `clear @a[team=Defenseur,score_flame_min=1] spawn_egg 1`, 3rd token was data/count in 1.8
        if item == "pig_spawn_egg" and not max_cnt:
            max_cnt = "1"
        comp = ""
        if nbt:
            mn = re.search(r'Name\s*:\s*"([^"]*)"', nbt)
            if mn:
                comp = f'[minecraft:custom_name={snbt_quote(mn.group(1))}]'
        cnt_part = f" {max_cnt}" if max_cnt else ""
        return f"clear {sel} minecraft:{item}{comp}{cnt_part}"

    # 21. tp <sel> <dest...>
    m_tp_ent = re.match(r'^tp\s+(@[a-z](?:\[[^\]]*\])?)\s+(@[a-z](?:\[[^\]]*\])?)$', cmd)
    if m_tp_ent:
        return f"tp {convert_selector(m_tp_ent.group(1))} {convert_selector(m_tp_ent.group(2), force_limit_one=True)}"
    m_tp = re.match(r'^tp\s+(@[a-z](?:\[[^\]]*\])?)\s+(.+)$', cmd)
    if m_tp:
        dest = m_tp.group(2).strip()
        # Clamp 1.8 pitch=177 to 0 so player isn't upside down
        toks = dest.split()
        if len(toks) == 5 and toks[4] == "177":
            toks[4] = "0"
            dest = " ".join(toks)
        return f"tp {convert_selector(m_tp.group(1))} {dest}"

    # 22. spawnpoint <sel> <x y z>
    m_spwn = re.match(r'^spawnpoint\s+(@[a-z](?:\[[^\]]*\])?)\s+(.+)$', cmd)
    if m_spwn:
        return f"spawnpoint {convert_selector(m_spwn.group(1))} {m_spwn.group(2)}"

    # 23. kill <sel>
    m_kill = re.match(r'^kill\s+(@[a-z](?:\[[^\]]*\])?)$', cmd)
    if m_kill:
        return f"kill {convert_selector(m_kill.group(1))}"

    # 24. summon <Entity> <x y z> {nbt}
    if cmd.startswith("summon Pig "):
        return (
            'summon minecraft:pig 14 132 -15 {'
            'CustomName:"Bonus pig",'
            'equipment:{head:{id:"minecraft:iron_helmet",count:1,components:{"minecraft:custom_name":"Pig\'s hat","minecraft:enchantments":{"minecraft:protection":2}}}},'
            'drop_chances:{head:1.0f},'
            'attributes:[{id:"minecraft:max_health",base:100.0},{id:"minecraft:knockback_resistance",base:1.0},{id:"minecraft:movement_speed",base:0.0}],'
            'Health:100.0f}'
        )
    if cmd.startswith("summon Ozelot "):
        return (
            'summon minecraft:ocelot 14 132 -15 {'
            'CustomName:"Bonus ocelot",'
            'attributes:[{id:"minecraft:max_health",base:50.0},{id:"minecraft:knockback_resistance",base:1.0},{id:"minecraft:movement_speed",base:0.4}],'
            'Health:50.0f}'
        )
    if cmd.startswith("summon Cow "):
        return (
            'summon minecraft:cow 43 58 43 {'
            'Invulnerable:1b,CustomName:"Salted",CustomNameVisible:1b,'
            'attributes:[{id:"minecraft:max_health",base:1000.0},{id:"minecraft:knockback_resistance",base:1.0},{id:"minecraft:movement_speed",base:0.0}],'
            'Health:1000.0f}'
        )
    if cmd.startswith("summon WitherSkull "):
        return "summon minecraft:wither_skull ~ ~ ~ {NoGravity:1b,Motion:[0.0d,0.0d,0.0d]}"

    # 25. weather / time
    if cmd.startswith(("weather ", "time ")):
        return cmd

    raise ValueError(f"Unhandled Beaconators command: {cmd}")


def main():
    patches = {}
    total = 0
    with open(AUDIT_MCA, encoding="utf-8") as f:
        for line in f:
            o = json.loads(line)
            if o["kind"] != "command_block":
                continue
            total += 1
            new_cmd = convert_command(o["Command"])
            key = f"{o['x']},{o['y']},{o['z']}"
            patches[key] = {"Command": new_cmd}

    PATCH_FILE.write_text(json.dumps(patches, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"Converted ALL {total} Beaconators 1.8 command blocks -> MC 26.3 cleanly!")

    # Patch upgraded MC 26.3 region files via Mc263Tool
    if DST_MAP.exists():
        shutil.rmtree(DST_MAP)
    DST_MAP.mkdir(parents=True, exist_ok=True)
    cp = CP_FILE.read_text().strip()
    subprocess.run(
        [
            "/usr/lib/jvm/java-25-openjdk-amd64/bin/java",
            "-Xmx2G",
            "-cp",
            f"/home/antigravity/realms-imports:{cp}",
            "Mc263Tool",
            "patch-mca",
            str(SRC_WORLD / "region"),
            str(DST_MAP / "region"),
            str(PATCH_FILE),
        ],
        check=True,
    )
    if (SRC_WORLD / "entities").exists():
        shutil.copytree(SRC_WORLD / "entities", DST_MAP / "entities")

    # Remap any Beaconators map artworks by +2000 so they never collide with Arbalist or Island Fall!
    subprocess.run(
        [
            "/usr/lib/jvm/java-25-openjdk-amd64/bin/java",
            "-Xmx2G",
            "-cp",
            f"/home/antigravity/realms-imports:{cp}",
            "Mc263Tool",
            "remap-maps",
            str(DST_MAP / "entities"),
            str(DST_MAP / "region"),
            str(SRC_WORLD.parent.parent.parent / "data" / "minecraft" / "maps"),
            str(DST_MAP / "maps"),
            "2000",
        ],
        check=True,
    )

    # Emit beaconators:reset_players function (resets ONLY Beaconators' 22 objectives on Beaconators players!)
    fn_dir = DST_DP / "function"
    fn_dir.mkdir(parents=True, exist_ok=True)
    reset_lines = [f"scoreboard players reset @a[tag={TAG}] {obj}" for obj in BC_OBJECTIVES]
    (fn_dir / "reset_players.mcfunction").write_text("\n".join(reset_lines) + "\n", encoding="utf-8")

    # Emit clean MC 26.3 scoreboard seed JSON for RealMapInstaller
    raw_sb = AUDIT_SB.read_text(encoding="utf-8")
    sb_data = json.loads(raw_sb[raw_sb.find('{"'):])
    data = sb_data.get("data", sb_data)
    clean_objs = []
    for o in data.get("Objectives", []):
        name = rename_obj(o["Name"])
        crit = o.get("CriteriaName") or "dummy"
        if name == "flame":
            crit = "minecraft.used:minecraft.pig_spawn_egg"
        clean_objs.append({
            "Name": name,
            "CriteriaName": crit,
            "DisplayName": o.get("DisplayName", name),
        })
    clean_teams = []
    for t in data.get("Teams", []):
        tcopy = dict(t)
        tcopy["Name"] = rename_team(t["Name"])
        tcopy["Players"] = []
        clean_teams.append(tcopy)
    (DST_MAP / "scoreboard_seed.json").write_text(
        json.dumps({"Objectives": clean_objs, "Teams": clean_teams, "PlayerScores": []}, indent=2),
        encoding="utf-8",
    )
    print(f"Beaconators staged at {DST_MAP} with {len(clean_objs)} objectives & {len(clean_teams)} teams.")


if __name__ == "__main__":
    main()

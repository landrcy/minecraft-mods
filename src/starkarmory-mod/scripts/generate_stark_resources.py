#!/usr/bin/env python3
"""
Generates all Minecraft 26.3 Forge resource & data JSON files for Stark Armory:
- assets/starkarmory/items/*.json (MC 26.3 Client Item Definitions)
- assets/starkarmory/models/item/*.json
- assets/starkarmory/blockstates/suit_display_stand.json
- assets/starkarmory/models/block/suit_display_stand.json
- assets/starkarmory/equipment/invisible.json + transparent equipment textures
- assets/starkarmory/lang/en_us.json
- data/starkarmory/recipe/*.json (MC 26.3 clean survival recipes)
- data/starkarmory/loot_table/blocks/suit_display_stand.json
- data/minecraft/tags/block/mineable/pickaxe.json
"""

import json
import os
from PIL import Image

MOD_ID = "starkarmory"
RES = "/home/antigravity/landrcy/minecraft-mods/src/starkarmory-mod/src/main/resources"
ASSETS = f"{RES}/assets/{MOD_ID}"
DATA = f"{RES}/data/{MOD_ID}"

for d in (
    f"{ASSETS}/items",
    f"{ASSETS}/models/item",
    f"{ASSETS}/models/block",
    f"{ASSETS}/blockstates",
    f"{ASSETS}/equipment",
    f"{ASSETS}/textures/entity/equipment/humanoid",
    f"{ASSETS}/textures/entity/equipment/humanoid_leggings",
    f"{ASSETS}/lang",
    f"{DATA}/recipe",
    f"{DATA}/loot_table/blocks",
    f"{RES}/data/minecraft/tags/block/mineable",
):
    os.makedirs(d, exist_ok=True)


def write_json(path, obj):
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)


# 1. Transparent vanilla equipment asset so our articulated 3D Blockbench suit layer owns 100% of rendering
empty = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
empty.save(f"{ASSETS}/textures/entity/equipment/humanoid/empty.png")
empty.save(f"{ASSETS}/textures/entity/equipment/humanoid_leggings/empty.png")

write_json(f"{ASSETS}/equipment/invisible.json", {
    "layers": {
        "humanoid": [{"texture": f"{MOD_ID}:empty"}],
        "humanoid_leggings": [{"texture": f"{MOD_ID}:empty"}],
    }
})

# 2. Item definitions & item models
FLAT_ITEMS = [
    "mark46_helmet",
    "mark46_chestplate",
    "mark46_leggings",
    "mark46_boots",
    "mark50_arc_housing",
    "mark85_arc_housing",
    "arc_reactor_core",
    "gold_titanium_ingot",
]

for item in FLAT_ITEMS:
    write_json(f"{ASSETS}/items/{item}.json", {
        "model": {
            "type": "minecraft:model",
            "model": f"{MOD_ID}:item/{item}",
        }
    })
    write_json(f"{ASSETS}/models/item/{item}.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": f"{MOD_ID}:item/{item}"},
    })

# Suit Display Stand block item, block model & blockstate
write_json(f"{ASSETS}/items/suit_display_stand.json", {
    "model": {
        "type": "minecraft:model",
        "model": f"{MOD_ID}:block/suit_display_stand",
    }
})

write_json(f"{ASSETS}/models/block/suit_display_stand.json", {
    "parent": "minecraft:block/block",
    "textures": {
        "top": f"{MOD_ID}:block/suit_display_stand_top",
        "side": f"{MOD_ID}:block/suit_display_stand_side",
        "particle": f"{MOD_ID}:block/suit_display_stand_side",
    },
    "elements": [
        {
            "from": [1, 0, 1],
            "to": [15, 3, 15],
            "faces": {
                "down":  {"uv": [1, 1, 15, 15], "texture": "#side"},
                "up":    {"uv": [1, 1, 15, 15], "texture": "#top"},
                "north": {"uv": [1, 13, 15, 16], "texture": "#side"},
                "south": {"uv": [1, 13, 15, 16], "texture": "#side"},
                "west":  {"uv": [1, 13, 15, 16], "texture": "#side"},
                "east":  {"uv": [1, 13, 15, 16], "texture": "#side"},
            },
        },
        {
            "from": [5, 3, 13],
            "to": [11, 16, 15],
            "faces": {
                "up":    {"uv": [5, 13, 11, 15], "texture": "#side"},
                "north": {"uv": [5, 0, 11, 13], "texture": "#side"},
                "south": {"uv": [5, 0, 11, 13], "texture": "#side"},
                "west":  {"uv": [13, 0, 15, 13], "texture": "#side"},
                "east":  {"uv": [13, 0, 15, 13], "texture": "#side"},
            },
        },
    ],
})

write_json(f"{ASSETS}/blockstates/suit_display_stand.json", {
    "variants": {
        "facing=north": {"model": f"{MOD_ID}:block/suit_display_stand"},
        "facing=east":  {"model": f"{MOD_ID}:block/suit_display_stand", "y": 90},
        "facing=south": {"model": f"{MOD_ID}:block/suit_display_stand", "y": 180},
        "facing=west":  {"model": f"{MOD_ID}:block/suit_display_stand", "y": 270},
    }
})

# 3. Clean survival crafting recipes (MC 26.3 format)
write_json(f"{DATA}/recipe/gold_titanium_ingot.json", {
    "type": "minecraft:crafting_shaped",
    "category": "misc",
    "pattern": ["IGI", "GIG", "IGI"],
    "key": {"I": "minecraft:iron_ingot", "G": "minecraft:gold_ingot"},
    "result": {"id": f"{MOD_ID}:gold_titanium_ingot", "count": 4},
})

write_json(f"{DATA}/recipe/arc_reactor_core.json", {
    "type": "minecraft:crafting_shaped",
    "category": "misc",
    "pattern": [" R ", "GDG", " R "],
    "key": {
        "R": "minecraft:redstone",
        "G": f"{MOD_ID}:gold_titanium_ingot",
        "D": "minecraft:diamond",
    },
    "result": {"id": f"{MOD_ID}:arc_reactor_core", "count": 1},
})

write_json(f"{DATA}/recipe/mark46_helmet.json", {
    "type": "minecraft:crafting_shaped",
    "category": "equipment",
    "pattern": ["TTT", "TCT", "   "],
    "key": {"T": f"{MOD_ID}:gold_titanium_ingot", "C": "minecraft:redstone_block"},
    "result": {"id": f"{MOD_ID}:mark46_helmet"},
})

write_json(f"{DATA}/recipe/mark46_chestplate.json", {
    "type": "minecraft:crafting_shaped",
    "category": "equipment",
    "pattern": ["T T", "TAT", "TTT"],
    "key": {"T": f"{MOD_ID}:gold_titanium_ingot", "A": f"{MOD_ID}:arc_reactor_core"},
    "result": {"id": f"{MOD_ID}:mark46_chestplate"},
})

write_json(f"{DATA}/recipe/mark46_leggings.json", {
    "type": "minecraft:crafting_shaped",
    "category": "equipment",
    "pattern": ["TTT", "T T", "T T"],
    "key": {"T": f"{MOD_ID}:gold_titanium_ingot"},
    "result": {"id": f"{MOD_ID}:mark46_leggings"},
})

write_json(f"{DATA}/recipe/mark46_boots.json", {
    "type": "minecraft:crafting_shaped",
    "category": "equipment",
    "pattern": ["   ", "T T", "R R"],
    "key": {"T": f"{MOD_ID}:gold_titanium_ingot", "R": "minecraft:redstone_block"},
    "result": {"id": f"{MOD_ID}:mark46_boots"},
})

write_json(f"{DATA}/recipe/mark50_arc_housing.json", {
    "type": "minecraft:crafting_shaped",
    "category": "equipment",
    "pattern": ["TNT", "DAD", "TTT"],
    "key": {
        "T": f"{MOD_ID}:gold_titanium_ingot",
        "N": "minecraft:netherite_ingot",
        "D": "minecraft:diamond",
        "A": f"{MOD_ID}:arc_reactor_core",
    },
    "result": {"id": f"{MOD_ID}:mark50_arc_housing"},
})

write_json(f"{DATA}/recipe/mark85_arc_housing.json", {
    "type": "minecraft:crafting_shaped",
    "category": "equipment",
    "pattern": ["GNG", "MAM", "GTG"],
    "key": {
        "G": "minecraft:gold_block",
        "N": "minecraft:nether_star",
        "M": f"{MOD_ID}:mark50_arc_housing",
        "A": f"{MOD_ID}:arc_reactor_core",
        "T": f"{MOD_ID}:gold_titanium_ingot",
    },
    "result": {"id": f"{MOD_ID}:mark85_arc_housing"},
})

write_json(f"{DATA}/recipe/suit_display_stand.json", {
    "type": "minecraft:crafting_shaped",
    "category": "misc",
    "pattern": [" G ", "IAI", "SSS"],
    "key": {
        "G": "minecraft:glass",
        "I": "minecraft:iron_ingot",
        "A": f"{MOD_ID}:arc_reactor_core",
        "S": "minecraft:smooth_stone",
    },
    "result": {"id": f"{MOD_ID}:suit_display_stand"},
})

# Loot table & pickaxe mineable tag for Display Stand
write_json(f"{DATA}/loot_table/blocks/suit_display_stand.json", {
    "type": "minecraft:block",
    "pools": [{
        "rolls": 1,
        "entries": [{"type": "minecraft:item", "name": f"{MOD_ID}:suit_display_stand"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}],
    }],
})

write_json(f"{RES}/data/minecraft/tags/block/mineable/pickaxe.json", {
    "replace": False,
    "values": [f"{MOD_ID}:suit_display_stand"],
})

# 4. Localization (en_us.json)
write_json(f"{ASSETS}/lang/en_us.json", {
    f"itemGroup.{MOD_ID}.main": "Stark Armory (Fisk Iron Man)",
    f"item.{MOD_ID}.mark46_helmet": "Iron Man (Mark 46) Helmet",
    f"item.{MOD_ID}.mark46_chestplate": "Iron Man (Mark 46) Chestplate",
    f"item.{MOD_ID}.mark46_leggings": "Iron Man (Mark 46) Leggings",
    f"item.{MOD_ID}.mark46_boots": "Iron Man (Mark 46) Boots",
    f"item.{MOD_ID}.mark50_arc_housing": "Iron Man (Mark 50) Arc Reactor Housing",
    f"item.{MOD_ID}.mark85_arc_housing": "Iron Man (Mark 85) Arc Reactor Housing",
    f"item.{MOD_ID}.arc_reactor_core": "Arc Reactor Core",
    f"item.{MOD_ID}.gold_titanium_ingot": "Gold-Titanium Alloy Ingot",
    f"block.{MOD_ID}.suit_display_stand": "Hall of Armor Display Stand",
    f"entity.{MOD_ID}.iron_man_sentry": "Iron Man (Mark 46) Sentry",
    f"entity.{MOD_ID}.repulsor_bolt": "Repulsor Energy Bolt",
    f"key.categories.{MOD_ID}": "Stark Armory (Iron Man)",
    f"key.{MOD_ID}.ability_primary": "Suit Ability 1 (Repulsor / Cannon / Beam)",
    f"key.{MOD_ID}.ability_secondary": "Suit Ability 2 (Nano Blade / Shield)",
    f"key.{MOD_ID}.ability_hover": "Suit Ability 3 (Toggle Hover Mode)",
    f"key.{MOD_ID}.ability_transform": "Suit Ability 5 (Nanite Transform / Sentry Mode)",
    f"key.{MOD_ID}.mask_toggle": "Toggle Helmet Faceplate",
    f"subtitles.{MOD_ID}.repulsor_aim": "Repulsor charges",
    f"subtitles.{MOD_ID}.repulsor_fire": "Repulsor fires",
    f"subtitles.{MOD_ID}.crab_cannon_fire": "Crab Cannon blasts",
    f"subtitles.{MOD_ID}.unibeam_charge": "Arc Reactor charges",
    f"subtitles.{MOD_ID}.unibeam_fire": "Repulsor Beam roars",
    f"subtitles.{MOD_ID}.faceplate_open": "Faceplate opens",
    f"subtitles.{MOD_ID}.faceplate_close": "Faceplate locks shut",
    f"subtitles.{MOD_ID}.nanite_equip": "Nanotech armor deploys",
    f"subtitles.{MOD_ID}.nanite_retract": "Nanotech armor retracts",
    f"subtitles.{MOD_ID}.nano_weapon_deploy": "Nano weapon deploys",
    f"subtitles.{MOD_ID}.thruster_boost": "Thrusters boost",
    f"subtitles.{MOD_ID}.thruster_hover": "Hover thrusters hum",
    f"subtitles.{MOD_ID}.superhero_landing": "Superhero landing impact",
    f"subtitles.{MOD_ID}.sentry_eject": "Suit Sentry Mode engaged",
    f"subtitles.{MOD_ID}.armor_deflect": "Armor deflects projectile",
})

print("SUCCESS: Generated all MC 26.3 JSON assets, recipes, equipment, loot table, and lang files!")

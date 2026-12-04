"""Writes every JSON asset for the new materials / ores / recipes (26.3 data layout)."""
import json
import os

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
A = os.path.join(ROOT, "assets", "mccomputer")
D = os.path.join(ROOT, "data")

ORES = ["tin_ore", "deepslate_tin_ore", "bauxite_ore", "deepslate_bauxite_ore"]

ITEMS = {
    # id: (zh, en)
    "raw_tin": ("粗锡", "Raw Tin"),
    "raw_aluminum": ("粗铝", "Raw Aluminum"),
    "tin_ingot": ("锡锭", "Tin Ingot"),
    "aluminum_ingot": ("铝锭", "Aluminum Ingot"),
    "silica_sand": ("硅砂", "Silica Sand"),
    "silicon_wafer": ("硅片", "Silicon Wafer"),
    "copper_wire": ("铜线", "Copper Wire"),
    "plastic_sheet": ("塑料板", "Plastic Sheet"),
    "pcb": ("电路板", "Circuit Board"),
    "chip": ("芯片", "Chip"),
    "heatsink": ("散热片", "Heatsink"),
    "magnet": ("磁铁", "Magnet"),
    "advanced_cpu": ("高性能处理器", "Advanced CPU"),
    "advanced_ram": ("高性能内存", "Advanced RAM"),
    "advanced_gpu": ("独立显卡", "Advanced GPU"),
    "advanced_motherboard": ("高性能主板", "Advanced Motherboard"),
    "advanced_hdd": ("固态硬盘", "Advanced SSD"),
}

ORE_LANG = {
    "tin_ore": ("锡矿石", "Tin Ore"),
    "deepslate_tin_ore": ("深层锡矿石", "Deepslate Tin Ore"),
    "bauxite_ore": ("铝土矿石", "Bauxite Ore"),
    "deepslate_bauxite_ore": ("深层铝土矿石", "Deepslate Bauxite Ore"),
}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def item_assets():
    for name in list(ITEMS) + ORES:
        write(os.path.join(A, "items", name + ".json"),
              {"model": {"type": "minecraft:model", "model": "mccomputer:" + ("block/" if name in ORES else "item/") + name}})
    for name in ITEMS:
        write(os.path.join(A, "models", "item", name + ".json"),
              {"parent": "minecraft:item/generated",
               "textures": {"layer0": "mccomputer:item/" + name}})
    for name in ORES:
        write(os.path.join(A, "blockstates", name + ".json"),
              {"variants": {"": {"model": "mccomputer:block/" + name}}})
        write(os.path.join(A, "models", "block", name + ".json"),
              {"parent": "minecraft:block/cube_all",
               "textures": {"all": "mccomputer:block/" + name}})
        write(os.path.join(A, "models", "item", name + ".json"),
              {"parent": "mccomputer:block/" + name})


def lang():
    for file_name, index in (("zh_cn.json", 0), ("en_us.json", 1)):
        path = os.path.join(A, "lang", file_name)
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        for name, pair in ITEMS.items():
            data["item.mccomputer." + name] = pair[index]
        for name, pair in ORE_LANG.items():
            data["block.mccomputer." + name] = pair[index]
        with open(path, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2, ensure_ascii=False)
            f.write("\n")


def recipes():
    r = os.path.join(D, "mccomputer", "recipe")

    def shaped(name, pattern, key, result, count=1):
        body = {"type": "minecraft:crafting_shaped", "category": "misc",
                "key": key, "pattern": pattern,
                "result": {"id": "mccomputer:" + result}}
        if count != 1:
            body["result"]["count"] = count
        write(os.path.join(r, name + ".json"), body)

    def shapeless(name, ingredients, result, count=1):
        body = {"type": "minecraft:crafting_shapeless", "category": "misc",
                "ingredients": ingredients, "result": {"id": "mccomputer:" + result}}
        if count != 1:
            body["result"]["count"] = count
        write(os.path.join(r, name + ".json"), body)

    def cooking(kind, name, ingredient, result, time, xp, group):
        write(os.path.join(r, name + ".json"),
              {"type": "minecraft:" + kind, "category": "misc", "cookingtime": time,
               "experience": xp, "group": group,
               "ingredient": ingredient, "result": {"id": "mccomputer:" + result}})

    for metal, raw in (("tin", "raw_tin"), ("aluminum", "raw_aluminum")):
        cooking("smelting", metal + "_ingot_from_smelting_" + raw, "mccomputer:" + raw,
                metal + "_ingot", 200, 0.7, metal + "_ingot")
        cooking("blasting", metal + "_ingot_from_blasting_" + raw, "mccomputer:" + raw,
                metal + "_ingot", 100, 0.7, metal + "_ingot")

    # silicon comes out of plain sand plus a little nether quartz: no third ore needed
    shapeless("silica_sand", ["minecraft:sand", "minecraft:sand", "minecraft:sand",
                              "minecraft:sand", "minecraft:quartz"], "silica_sand", 4)
    cooking("smelting", "silicon_wafer_from_smelting_silica_sand", "mccomputer:silica_sand",
            "silicon_wafer", 200, 0.3, "silicon_wafer")
    shapeless("copper_wire", ["minecraft:copper_ingot"], "copper_wire", 4)
    shapeless("plastic_sheet_from_coal", ["minecraft:slime_ball", "minecraft:coal"], "plastic_sheet", 2)
    shapeless("plastic_sheet_from_charcoal", ["minecraft:slime_ball", "minecraft:charcoal"], "plastic_sheet", 2)

    # electronics
    shaped("pcb", ["WCW", "PPP"],
           {"W": "mccomputer:copper_wire", "C": "minecraft:copper_ingot", "P": "mccomputer:plastic_sheet"},
           "pcb")
    shaped("chip", [" W ", "GSG", " P "],
           {"W": "mccomputer:copper_wire", "G": "minecraft:gold_nugget",
            "S": "mccomputer:silicon_wafer", "P": "mccomputer:plastic_sheet"},
           "chip")
    shaped("heatsink", ["AAA"],
           {"A": "mccomputer:aluminum_ingot"}, "heatsink", 2)
    shaped("magnet", [" R ", "RIR", " R "],
           {"R": "minecraft:redstone", "I": "minecraft:iron_ingot"}, "magnet")

    # the five base parts (advanced versions are shop-only and have no recipe)
    shaped("motherboard", ["PPP", "CSC", "WCW"],
           {"P": "mccomputer:pcb", "C": "mccomputer:chip",
            "S": "mccomputer:silicon_wafer", "W": "mccomputer:copper_wire"},
           "motherboard")
    shaped("cpu", [" H ", "CSC", " P "],
           {"H": "mccomputer:heatsink", "C": "mccomputer:chip",
            "S": "mccomputer:silicon_wafer", "P": "mccomputer:pcb"},
           "cpu")
    shaped("ram", ["SCS", "WCW", " P "],
           {"S": "mccomputer:silicon_wafer", "C": "mccomputer:chip",
            "W": "mccomputer:copper_wire", "P": "mccomputer:pcb"},
           "ram")
    shaped("gpu", ["H H", "CCC", " P "],
           {"H": "mccomputer:heatsink", "C": "mccomputer:chip", "P": "mccomputer:pcb"},
           "gpu")
    shaped("hdd", ["AAA", "MPM"],
           {"A": "mccomputer:aluminum_ingot", "M": "mccomputer:magnet", "P": "mccomputer:pcb"},
           "hdd")


def loot():
    for name, raw in (("tin_ore", "raw_tin"), ("deepslate_tin_ore", "raw_tin"),
                      ("bauxite_ore", "raw_aluminum"), ("deepslate_bauxite_ore", "raw_aluminum")):
        write(os.path.join(D, "mccomputer", "loot_table", "blocks", name + ".json"),
              {"type": "minecraft:block",
               "pools": [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
                   {"type": "minecraft:item", "condition": "minecraft:tool/can_silk_touch",
                    "name": "mccomputer:" + name},
                   {"type": "minecraft:item", "name": "mccomputer:" + raw,
                    "modifier": [{"type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune",
                                  "formula": "minecraft:ore_drops"},
                                 {"type": "minecraft:explosion_decay"}]},
               ]}]}],
               "random_sequence": "mccomputer:blocks/" + name})


def worldgen():
    for name, size, count, low, high in (("tin", 9, 14, -16, 120), ("bauxite", 8, 12, -8, 96)):
        write(os.path.join(D, "mccomputer", "worldgen", "feature", "ore_" + name + ".json"),
              {"type": "minecraft:ore", "discard_chance_on_air_exposure": 0.0, "size": size,
               "targets": [
                   {"state": "mccomputer:" + name + "_ore",
                    "target": {"predicate_type": "minecraft:tag_match",
                               "tag": "minecraft:stone_ore_replaceables"}},
                   {"state": "mccomputer:deepslate_" + name + "_ore",
                    "target": {"predicate_type": "minecraft:tag_match",
                               "tag": "minecraft:deepslate_ore_replaceables"}},
               ]})
        write(os.path.join(D, "mccomputer", "worldgen", "placed_feature", "ore_" + name + ".json"),
              {"feature": "mccomputer:ore_" + name, "placement": [
                  {"type": "minecraft:count", "count": count},
                  {"type": "minecraft:in_square"},
                  {"type": "minecraft:height_range", "height": {
                      "type": "minecraft:uniform",
                      "min_inclusive": {"absolute": low},
                      "max_inclusive": {"absolute": high}}},
                  {"type": "minecraft:biome"},
              ]})


def tags():
    write(os.path.join(D, "minecraft", "tags", "block", "mineable", "pickaxe.json"),
          {"values": ["mccomputer:" + n for n in ORES]})
    write(os.path.join(D, "minecraft", "tags", "block", "needs_stone_tool.json"),
          {"values": ["mccomputer:" + n for n in ORES]})
    write(os.path.join(D, "c", "tags", "item", "ores.json"),
          {"values": ["mccomputer:" + n for n in ORES]})
    write(os.path.join(D, "c", "tags", "item", "ingots.json"),
          {"values": ["mccomputer:tin_ingot", "mccomputer:aluminum_ingot"]})


if __name__ == "__main__":
    item_assets()
    lang()
    recipes()
    loot()
    worldgen()
    tags()
    print("assets written")
